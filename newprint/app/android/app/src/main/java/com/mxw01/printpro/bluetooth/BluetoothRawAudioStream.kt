package com.mxw01.printpro.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.util.Log
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val TAG = "BluetoothRawAudioStream"

/**
 * Raw Bluetooth A2DP audio stream.
 *
 * Sistem A2DP profilini KULLANMADAN BT hoparlöre ses gönderir:
 *   Audio dosyası/URL → PCM decode → SBC encode → RTP wrap → L2CAP socket
 *
 * Sistem routing değişmez → diğer uygulamalar telefon hoparlörünü kullanır.
 *
 * Minimum API: 23 (MediaCodec + BluetoothSocket)
 * L2CAP createInsecureL2capSocket: API 29+, altında reflection kullanılır.
 */
@SuppressLint("MissingPermission")
class BluetoothRawAudioStream(private val context: Context) {

    // ──────────────────────────────────────────────────────────────────────────
    // State
    // ──────────────────────────────────────────────────────────────────────────

    sealed class StreamState {
        object Idle : StreamState()
        object Connecting : StreamState()
        data class Connected(val deviceName: String, val sbcConfig: SbcConfig) : StreamState()
        object Playing : StreamState()
        object Completed : StreamState()
        data class Error(val message: String) : StreamState()
    }

    private val _state = MutableStateFlow<StreamState>(StreamState.Idle)
    val state: StateFlow<StreamState> = _state.asStateFlow()

    // ──────────────────────────────────────────────────────────────────────────
    // Internal
    // ──────────────────────────────────────────────────────────────────────────

    private var currentSession: AvdtpSession? = null
    private var currentDevice: BluetoothDevice? = null
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var playJob: Job? = null

    // ──────────────────────────────────────────────────────────────────────────
    // Public API
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * BT cihazına bağlan (AVDTP handshake + SBC config negotiation).
     * Bağlantı kalıcıdır — birden fazla ses için tekrar bağlanma gerekmez.
     */
    suspend fun connect(device: BluetoothDevice) = withContext(Dispatchers.IO) {
        if (currentSession != null && currentDevice?.address == device.address) {
            Log.d(TAG, "Already connected to ${device.address}")
            return@withContext
        }

        disconnect()
        _state.value = StreamState.Connecting
        Log.d(TAG, "Connecting to ${device.name} (${device.address})")

        try {
            val session = AvdtpSession(device)
            val negotiated = session.connect()

            currentSession = session
            currentDevice = device

            val name = try { device.name ?: device.address } catch (e: SecurityException) { device.address }
            _state.value = StreamState.Connected(name, negotiated.sbcConfig)
            Log.d(TAG, "Connected! SBC config: ${negotiated.sbcConfig}")
        } catch (e: Exception) {
            Log.e(TAG, "Connection failed: ${e.message}", e)
            _state.value = StreamState.Error("Bağlantı hatası: ${e.message}")
            throw e
        }
    }

    /**
     * URL'den ses dosyasını indir, decode et ve BT hoparlörden çal.
     * MP3, AAC, OGG, FLAC, WAV desteklenir (MediaExtractor + MediaCodec pipeline).
     */
    suspend fun playUrl(url: String) {
        val session = currentSession ?: throw IllegalStateException("Not connected")
        cancelPlayback()

        playJob = scope.launch {
            _state.value = StreamState.Playing
            try {
                Log.d(TAG, "Downloading audio from $url")
                val audioData = downloadToByteArray(url)

                Log.d(TAG, "Decoding ${audioData.size} bytes to PCM")
                val (pcmSamples, sampleRate, channels) = decodeAudioToPcm(audioData)

                val sbcConfig = currentSession?.negotiated?.sbcConfig
                    ?: SbcConfig.MEDIUM_QUALITY

                Log.d(TAG, "Streaming PCM: ${pcmSamples.size} samples, $sampleRate Hz, $channels ch")
                streamPcmOverBt(session, pcmSamples, sampleRate, channels, sbcConfig)

                _state.value = StreamState.Completed
            } catch (e: CancellationException) {
                Log.d(TAG, "Playback cancelled")
                _state.value = currentSession?.let {
                    val n = try { currentDevice?.name ?: "" } catch (ex: Exception) { "" }
                    StreamState.Connected(n, it.negotiated?.sbcConfig ?: SbcConfig.MEDIUM_QUALITY)
                } ?: StreamState.Idle
            } catch (e: Exception) {
                Log.e(TAG, "Playback error: ${e.message}", e)
                _state.value = StreamState.Error("Oynatma hatası: ${e.message}")
            }
        }

        playJob?.join()
    }

    /**
     * Raw PCM (ShortArray) doğrudan BT hoparlörden çal.
     * Asset'ten decode edilmiş ses verileri için kullanılır.
     */
    suspend fun playPcm(
        pcm: ShortArray,
        sampleRate: Int = 44100,
        channels: Int = 2
    ) {
        val session = currentSession ?: throw IllegalStateException("Not connected")
        cancelPlayback()

        playJob = scope.launch {
            _state.value = StreamState.Playing
            try {
                val sbcConfig = session.negotiated?.sbcConfig ?: SbcConfig.MEDIUM_QUALITY
                streamPcmOverBt(session, pcm, sampleRate, channels, sbcConfig)
                _state.value = StreamState.Completed
            } catch (e: CancellationException) {
                // normal
            } catch (e: Exception) {
                _state.value = StreamState.Error(e.message ?: "Hata")
            }
        }
        playJob?.join()
    }

    fun cancelPlayback() {
        playJob?.cancel()
        playJob = null
    }

    fun disconnect() {
        cancelPlayback()
        try { currentSession?.close() } catch (e: Exception) { /* ignore */ }
        currentSession = null
        currentDevice = null
        _state.value = StreamState.Idle
    }

    fun release() {
        disconnect()
        scope.cancel()
    }

    // ──────────────────────────────────────────────────────────────────────────
    // PCM → SBC → RTP → L2CAP Streaming Pipeline
    // ──────────────────────────────────────────────────────────────────────────

    private suspend fun streamPcmOverBt(
        session: AvdtpSession,
        pcm: ShortArray,
        sourceSampleRate: Int,
        sourceChannels: Int,
        sbcConfig: SbcConfig
    ) {
        val mediaOut = session.mediaOut
            ?: throw IllegalStateException("Media output stream not available")

        val encoder = SbcEncoder(sbcConfig)
        val rtpBuilder = RtpSbcPacketBuilder()

        // PCM'i gerekirse resample/downmix et
        val normalizedPcm = normalizePcm(pcm, sourceSampleRate, sourceChannels, sbcConfig)

        val frameSize = encoder.samplesPerFrame  // samples (not bytes)
        val totalFrames = normalizedPcm.size / frameSize

        Log.d(TAG, "Streaming $totalFrames SBC frames, ${encoder.config}")

        // Frame batch boyutu — BT MTU'ya sığacak kadar
        val batchSize = 5  // ~5 frame per RTP packet (tipik MTU 895 byte için)
        val frameBuf = mutableListOf<ByteArray>()

        val startTime = System.nanoTime()
        var framesPlayed = 0L

        for (i in 0 until totalFrames) {
            // Check if coroutine is still active
            yield()

            val offset = i * frameSize
            val chunk = ShortArray(frameSize) { j ->
                if (offset + j < normalizedPcm.size) normalizedPcm[offset + j] else 0
            }

            val sbcFrame = encoder.encodeFrame(chunk)
            frameBuf.add(sbcFrame)

            if (frameBuf.size >= batchSize || i == totalFrames - 1) {
                rtpBuilder.writeFramesBatched(
                    output = mediaOut,
                    allFrames = frameBuf.toList(),
                    samplesPerFrame = encoder.samplesPerFrame / encoder.channels
                )
                framesPlayed += frameBuf.size
                frameBuf.clear()

                // Real-time pacing — hoparlörün tüketim hızına eşitle
                pacePlayback(
                    framesPlayed = framesPlayed,
                    samplesPerFrame = (encoder.samplesPerFrame / encoder.channels).toLong(),
                    sampleRate = sbcConfig.sampleRate.toLong(),
                    startTimeNs = startTime
                )
            }
        }

        Log.d(TAG, "Streaming complete: $framesPlayed frames sent")
    }

    /**
     * Real-time audio pacing.
     * SBC encoder sistem saatinden bağımsız çalıştığı için hoparlör buffer'ını
     * doldurmamak adına gönderimi ses hızına eşitleriz.
     */
    private suspend fun pacePlayback(
        framesPlayed: Long,
        samplesPerFrame: Long,
        sampleRate: Long,
        startTimeNs: Long
    ) {
        val expectedElapsedNs = framesPlayed * samplesPerFrame * 1_000_000_000L / sampleRate
        val actualElapsedNs = System.nanoTime() - startTimeNs
        val sleepNs = expectedElapsedNs - actualElapsedNs

        if (sleepNs > 1_000_000L) {  // > 1ms
            delay(sleepNs / 1_000_000L)
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // PCM Normalizasyon (Resample + Downmix)
    // ──────────────────────────────────────────────────────────────────────────

    private fun normalizePcm(
        pcm: ShortArray,
        sourceSampleRate: Int,
        sourceChannels: Int,
        targetConfig: SbcConfig
    ): ShortArray {
        var result = pcm

        // Channel normalizasyonu
        result = when {
            sourceChannels == 1 && !targetConfig.isMono -> monoToStereo(result)
            sourceChannels == 2 && targetConfig.isMono  -> stereoToMono(result)
            else -> result
        }

        // Sample rate normalizasyonu (linear interpolation)
        if (sourceSampleRate != targetConfig.sampleRate) {
            result = resample(result, sourceSampleRate, targetConfig.sampleRate, if (targetConfig.isMono) 1 else 2)
        }

        return result
    }

    private fun monoToStereo(mono: ShortArray): ShortArray {
        val stereo = ShortArray(mono.size * 2)
        for (i in mono.indices) {
            stereo[i * 2] = mono[i]
            stereo[i * 2 + 1] = mono[i]
        }
        return stereo
    }

    private fun stereoToMono(stereo: ShortArray): ShortArray {
        val mono = ShortArray(stereo.size / 2)
        for (i in mono.indices) {
            mono[i] = ((stereo[i * 2].toInt() + stereo[i * 2 + 1].toInt()) / 2).toShort()
        }
        return mono
    }

    private fun resample(
        input: ShortArray,
        fromRate: Int,
        toRate: Int,
        channels: Int
    ): ShortArray {
        if (fromRate == toRate) return input
        val ratio = fromRate.toDouble() / toRate.toDouble()
        val outputFrames = (input.size / channels / ratio).toInt()
        val output = ShortArray(outputFrames * channels)

        for (outFrame in 0 until outputFrames) {
            val inFrame = outFrame * ratio
            val inIdx = inFrame.toInt().coerceIn(0, input.size / channels - 2)
            val frac = inFrame - inIdx

            for (ch in 0 until channels) {
                val a = input[inIdx * channels + ch].toInt()
                val b = input[(inIdx + 1) * channels + ch].toInt()
                output[outFrame * channels + ch] = (a + (b - a) * frac).toInt().toShort()
            }
        }
        return output
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Audio Decode (MediaExtractor + MediaCodec → PCM)
    // ──────────────────────────────────────────────────────────────────────────

    private data class PcmResult(
        val samples: ShortArray,
        val sampleRate: Int,
        val channels: Int
    )

    private fun decodeAudioToPcm(audioData: ByteArray): PcmResult {
        val extractor = MediaExtractor()
        val inputBuffer = ByteBuffer.wrap(audioData)

        // ByteBuffer'dan MediaExtractor'e set et (API 23+)
        // Geçici file yaklaşımı: byte array'i temp file'a yaz
        val tempFile = java.io.File.createTempFile("btaudio_", ".tmp", context.cacheDir)
        try {
            tempFile.writeBytes(audioData)
            extractor.setDataSource(tempFile.absolutePath)

            var audioTrack = -1
            var format: MediaFormat? = null

            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrack = i
                    format = fmt
                    break
                }
            }

            if (audioTrack < 0 || format == null) {
                throw IllegalArgumentException("No audio track found")
            }

            extractor.selectTrack(audioTrack)

            val mime = format.getString(MediaFormat.KEY_MIME)!!
            val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

            val codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val pcmOutput = ByteArrayOutputStream()
            val bufInfo = MediaCodec.BufferInfo()
            var eos = false

            while (!eos) {
                // Input
                val inIdx = codec.dequeueInputBuffer(10_000)
                if (inIdx >= 0) {
                    val buf = codec.getInputBuffer(inIdx)!!
                    val size = extractor.readSampleData(buf, 0)
                    if (size < 0) {
                        codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        eos = true
                    } else {
                        codec.queueInputBuffer(inIdx, 0, size, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }

                // Output
                val outIdx = codec.dequeueOutputBuffer(bufInfo, 10_000)
                if (outIdx >= 0) {
                    val buf = codec.getOutputBuffer(outIdx)!!
                    val chunk = ByteArray(bufInfo.size)
                    buf.get(chunk)
                    pcmOutput.write(chunk)
                    codec.releaseOutputBuffer(outIdx, false)

                    if (bufInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                }
            }

            codec.stop()
            codec.release()
            extractor.release()

            // ByteArray → ShortArray (little-endian PCM 16-bit)
            val pcmBytes = pcmOutput.toByteArray()
            val shortBuf = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            val shorts = ShortArray(shortBuf.remaining())
            shortBuf.get(shorts)

            return PcmResult(shorts, sampleRate, channels)

        } finally {
            tempFile.delete()
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // HTTP Download
    // ──────────────────────────────────────────────────────────────────────────

    private fun downloadToByteArray(url: String): ByteArray {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 30_000
        return try {
            connection.inputStream.use { it.readBytes() }
        } finally {
            connection.disconnect()
        }
    }
}
