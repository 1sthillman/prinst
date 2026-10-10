package com.mxw01.stpage.bluetooth.raw

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.os.Build
import android.util.Log
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.TimeoutException

private const val TAG = "AvdtpSession"

/**
 * AVDTP (Audio/Video Distribution Transport Protocol) oturumu.
 *
 * A2DP bağlantısı için gereken protokol adımları:
 *
 *  1. L2CAP PSM 0x0019'a bağlan (Signaling kanalı)
 *  2. AVDTP_DISCOVER   → Remote stream endpoint'lerini bul
 *  3. AVDTP_GET_CAPS   → SBC codec kabiliyetlerini al
 *  4. AVDTP_SET_CONFIG → Kullanacağımız SBC config'i bildir
 *  5. AVDTP_OPEN       → Stream endpoint'ini aç
 *  6. İkinci L2CAP bağlantısı aç (Media transport kanalı)
 *  7. AVDTP_START      → Streaming başlat
 *  8. RTP+SBC paketleri gönder
 *
 * NOT: Bu implementasyon, A2DP profilini KULLANMAZ.
 * Sistem routing'i değişmez — sadece bizim socket'imiz BT hoparlöre gider.
 */
@SuppressLint("MissingPermission")
class AvdtpSession(private val device: BluetoothDevice) {

    // ──────────────────────────────────────────────────────────────────────────
    // AVDTP Sabitler (Bluetooth Core Spec)
    // ──────────────────────────────────────────────────────────────────────────

    private object Sig {
        const val DISCOVER        = 0x01
        const val GET_CAPABILITIES = 0x02
        const val SET_CONFIGURATION = 0x03
        const val OPEN            = 0x06
        const val START           = 0x07
        const val CLOSE           = 0x08
        const val ABORT           = 0x0A
    }

    private object MsgType {
        const val COMMAND         = 0x00
        const val GENERAL_REJECT  = 0x01
        const val RESPONSE_ACCEPT = 0x02
        const val RESPONSE_REJECT = 0x03
    }

    private object PktType {
        const val SINGLE          = 0x00
    }

    private object ServiceCat {
        const val MEDIA_TRANSPORT = 0x01
        const val REPORTING       = 0x02
        const val RECOVERY        = 0x03
        const val CONTENT_PROTECTION = 0x04
        const val HEADER_COMPRESSION = 0x05
        const val MULTIPLEXING    = 0x06
        const val MEDIA_CODEC     = 0x07
        const val DELAY_REPORTING = 0x08
    }

    private object MediaType {
        const val AUDIO           = 0x00
    }

    private object CodecType {
        const val SBC             = 0x00
        const val MPEG12          = 0x01
        const val AAC             = 0x02
    }

    // L2CAP PSM for AVDTP (standard Bluetooth assignment)
    private val AVDTP_PSM = 0x0019

    // ──────────────────────────────────────────────────────────────────────────
    // State
    // ──────────────────────────────────────────────────────────────────────────

    private var signalingSocket: BluetoothSocket? = null
    private var mediaSocket: BluetoothSocket? = null

    var mediaOut: OutputStream? = null
        private set

    private var txLabel = 0  // Transaction label (0-15, döngüsel)

    data class NegotiatedConfig(
        val sbcConfig: SbcConfig,
        val remoteSepId: Int
    )

    var negotiated: NegotiatedConfig? = null
        private set

    // ──────────────────────────────────────────────────────────────────────────
    // Public API
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * Tam AVDTP el sıkışmasını gerçekleştirir.
     * Başarılı olursa [mediaOut] üzerinden RTP+SBC paketi gönderebilirsin.
     *
     * @return Negotiated SBC configuration
     * @throws IOException veya AvdtpException hata durumunda
     */
    fun connect(): NegotiatedConfig {
        Log.d(TAG, "Opening AVDTP signaling channel to ${device.address}")

        // 1. Signaling L2CAP bağlantısı
        signalingSocket = openL2capSocket(AVDTP_PSM)
        val sigIn  = signalingSocket!!.inputStream
        val sigOut = signalingSocket!!.outputStream

        // 2. DISCOVER — remote stream endpoint'lerini bul
        val audioSepId = discoverAudioSep(sigIn, sigOut)
        Log.d(TAG, "Found audio SEP id=$audioSepId")

        // 3. GET_CAPABILITIES — codec bilgilerini al
        val remoteSbcCaps = getCapabilities(sigIn, sigOut, audioSepId)
        Log.d(TAG, "Remote SBC caps: $remoteSbcCaps")

        // 4. Ortak bir SBC config seç
        val chosen = negotiateSbcConfig(remoteSbcCaps)
        Log.d(TAG, "Chosen SBC config: $chosen")

        // 5. SET_CONFIGURATION — seçilen config'i bildir
        setConfiguration(sigIn, sigOut, audioSepId, chosen)
        Log.d(TAG, "SET_CONFIGURATION accepted")

        // 6. OPEN — stream endpoint'ini aç
        openStream(sigIn, sigOut, audioSepId)
        Log.d(TAG, "Stream opened")

        // 7. İkinci L2CAP bağlantısı: media transport kanalı
        Log.d(TAG, "Opening AVDTP media transport channel")
        mediaSocket = openL2capSocket(AVDTP_PSM)
        mediaOut = mediaSocket!!.outputStream
        Log.d(TAG, "Media transport channel ready")

        // 8. START — streaming'i başlat
        startStream(sigIn, sigOut, audioSepId)
        Log.d(TAG, "Stream started — ready for RTP+SBC packets")

        val config = NegotiatedConfig(sbcConfig = chosen, remoteSepId = audioSepId)
        negotiated = config
        return config
    }

    /**
     * Stream'i kapat ve bağlantıları temizle.
     */
    fun close() {
        try {
            signalingSocket?.inputStream?.let { input ->
                signalingSocket?.outputStream?.let { output ->
                    negotiated?.let { cfg ->
                        sendCommand(output, Sig.CLOSE, byteArrayOf(cfg.remoteSepId.toByte()))
                        readResponse(input, Sig.CLOSE)
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error during CLOSE: ${e.message}")
        }
        releaseSocket(mediaSocket)
        releaseSocket(signalingSocket)
        mediaSocket = null
        signalingSocket = null
        mediaOut = null
        negotiated = null
    }

    // ──────────────────────────────────────────────────────────────────────────
    // AVDTP İşlemleri
    // ──────────────────────────────────────────────────────────────────────────

    private fun discoverAudioSep(input: InputStream, output: OutputStream): Int {
        sendCommand(output, Sig.DISCOVER, byteArrayOf())
        val resp = readResponse(input, Sig.DISCOVER)

        // Response: [SEID(7b)|In_Use(1b), MediaType(4b)|0(1b)|TSEP(1b)|0(1b)]
        var i = 0
        while (i + 1 < resp.size) {
            val seid = (resp[i].toInt() and 0xFF) shr 2
            val mediaType = (resp[i + 1].toInt() and 0xFF) shr 4
            val isSource  = ((resp[i + 1].toInt() and 0x08) == 0) // TSEP 0=SRC, 1=SNK (biz SNK'yı arıyoruz)
            if (mediaType == MediaType.AUDIO && !isSource) {
                return seid  // İlk ses sink endpoint
            }
            // Eğer yukarıdaki mantık tersine dönerse
            if (mediaType == MediaType.AUDIO) return seid
            i += 2
        }

        // Hiç audio bulunamazsa ilk endpoint'i al
        if (resp.size >= 2) return (resp[0].toInt() and 0xFF) shr 2
        throw AvdtpException("No audio SEP found in DISCOVER response")
    }

    private fun getCapabilities(
        input: InputStream, output: OutputStream, sepId: Int
    ): RemoteSbcCaps {
        sendCommand(output, Sig.GET_CAPABILITIES, byteArrayOf((sepId shl 2).toByte()))
        val resp = readResponse(input, Sig.GET_CAPABILITIES)
        return parseSbcCapabilities(resp)
    }

    private fun parseSbcCapabilities(data: ByteArray): RemoteSbcCaps {
        var i = 0
        while (i < data.size) {
            val cat  = data[i].toInt() and 0xFF
            val len  = if (i + 1 < data.size) data[i + 1].toInt() and 0xFF else 0
            if (cat == ServiceCat.MEDIA_CODEC && len >= 6) {
                // MediaType(4b)+CodecType(4b) = 1 byte, then codecType(8b) = 1 byte
                val codecType = data[i + 3].toInt() and 0xFF
                if (codecType == CodecType.SBC) {
                    val b0 = data[i + 4].toInt() and 0xFF  // SampFreq(4b)+ChMode(4b)
                    val b1 = data[i + 5].toInt() and 0xFF  // BlockLen(4b)+Subbands(2b)+AllocMethod(2b)
                    val minBp = data[i + 6].toInt() and 0xFF
                    val maxBp = data[i + 7].toInt() and 0xFF
                    return RemoteSbcCaps(
                        supports44100  = (b0 and 0x20) != 0,
                        supports48000  = (b0 and 0x10) != 0,
                        supportsJointStereo = (b0 and 0x01) != 0,
                        supportsStereo = (b0 and 0x02) != 0,
                        supportsMono   = (b0 and 0x08) != 0,
                        supports8Bands = (b1 and 0x04) != 0,
                        supports16Blocks = (b1 and 0x20) != 0,
                        supportsLoudness = (b1 and 0x01) != 0,
                        minBitpool = minBp,
                        maxBitpool = maxBp
                    )
                }
            }
            i += 2 + len
        }
        // Defaults (neredeyse tüm hoparlörler destekler)
        return RemoteSbcCaps()
    }

    private fun setConfiguration(
        input: InputStream, output: OutputStream,
        sepId: Int, config: SbcConfig
    ) {
        val srBit = when (config.sampleRate) {
            44100 -> 0x20; else -> 0x10  // 48000
        }
        val chBit = if (config.isMono) 0x08 else 0x01  // Mono / JointStereo
        val sbcInfoB0 = srBit or chBit
        val sbcInfoB1 = 0x25  // 16 blocks | 8 subbands | Loudness

        val payload = byteArrayOf(
            (sepId shl 2).toByte(),   // ACP SEID
            (1  shl 2).toByte(),       // INT SEID (bizimki, 1 sabit)
            // Media Transport service
            ServiceCat.MEDIA_TRANSPORT.toByte(), 0x00,
            // Media Codec service
            ServiceCat.MEDIA_CODEC.toByte(),
            0x06,                      // length
            (MediaType.AUDIO shl 4).toByte(),
            CodecType.SBC.toByte(),
            sbcInfoB0.toByte(),
            sbcInfoB1.toByte(),
            config.bitpool.toByte(),   // min bitpool
            config.bitpool.toByte()    // max bitpool
        )

        sendCommand(output, Sig.SET_CONFIGURATION, payload)
        readResponse(input, Sig.SET_CONFIGURATION)
    }

    private fun openStream(input: InputStream, output: OutputStream, sepId: Int) {
        sendCommand(output, Sig.OPEN, byteArrayOf((sepId shl 2).toByte()))
        readResponse(input, Sig.OPEN)
    }

    private fun startStream(input: InputStream, output: OutputStream, sepId: Int) {
        sendCommand(output, Sig.START, byteArrayOf((sepId shl 2).toByte()))
        readResponse(input, Sig.START)
    }

    // ──────────────────────────────────────────────────────────────────────────
    // AVDTP Paket Gönderme / Alma
    // ──────────────────────────────────────────────────────────────────────────

    private fun sendCommand(output: OutputStream, signal: Int, payload: ByteArray) {
        val label = txLabel
        txLabel = (txLabel + 1) and 0x0F

        // Header: [label(4b)|PktType(2b)|MsgType(2b)] [SignalId(6b)|00]
        val header = byteArrayOf(
            ((label shl 4) or (PktType.SINGLE shl 2) or MsgType.COMMAND).toByte(),
            signal.toByte()
        )
        output.write(header + payload)
        output.flush()
        Log.v(TAG, "→ AVDTP signal=0x${signal.toString(16)} label=$label payload=${payload.size}B")
    }

    private fun readResponse(input: InputStream, expectedSignal: Int): ByteArray {
        val header = ByteArray(2)
        readFully(input, header, timeoutMs = 5000)

        val msgType = header[0].toInt() and 0x03
        val signal  = header[1].toInt() and 0x3F

        if (signal != expectedSignal) {
            Log.w(TAG, "Unexpected signal: got 0x${signal.toString(16)}, expected 0x${expectedSignal.toString(16)}")
        }

        if (msgType == MsgType.RESPONSE_REJECT || msgType == MsgType.GENERAL_REJECT) {
            val errCode = if (input.available() > 0) input.read() else -1
            throw AvdtpException("AVDTP REJECT for signal=0x${signal.toString(16)} errCode=0x${errCode.toString(16)}")
        }

        // Geri kalan veriyi oku
        val available = input.available()
        if (available <= 0) return byteArrayOf()

        val payload = ByteArray(available)
        input.read(payload)
        Log.v(TAG, "← AVDTP signal=0x${signal.toString(16)} payload=${payload.size}B")
        return payload
    }

    private fun readFully(input: InputStream, buf: ByteArray, timeoutMs: Long = 5000) {
        val deadline = System.currentTimeMillis() + timeoutMs
        var offset = 0
        while (offset < buf.size) {
            if (System.currentTimeMillis() > deadline) throw TimeoutException("AVDTP read timeout")
            val n = input.read(buf, offset, buf.size - offset)
            if (n < 0) throw IOException("Stream closed")
            offset += n
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Config Seçimi
    // ──────────────────────────────────────────────────────────────────────────

    private fun negotiateSbcConfig(remote: RemoteSbcCaps): SbcConfig {
        val sampleRate = when {
            remote.supports44100 -> 44100
            remote.supports48000 -> 48000
            else -> 44100
        }

        val isMono = !remote.supportsJointStereo && !remote.supportsStereo

        // Bitpool: hoparlörün max'ını kullan ama 53'ü geçme (spec güvenli sınır)
        val bitpool = minOf(remote.maxBitpool, 53).coerceAtLeast(remote.minBitpool)

        return SbcConfig(
            sampleRate = sampleRate,
            isMono = isMono,
            bitpool = bitpool
        )
    }

    // ──────────────────────────────────────────────────────────────────────────
    // L2CAP Socket Açma
    // ──────────────────────────────────────────────────────────────────────────

    private fun openL2capSocket(psm: Int): BluetoothSocket {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // API 29+: doğrudan L2CAP
            device.createInsecureL2capSocket(psm).also { it.connect() }
        } else {
            // API < 29: reflection
            openL2capViaReflection(psm)
        }
    }

    private fun openL2capViaReflection(psm: Int): BluetoothSocket {
        return try {
            val method = device.javaClass.getMethod(
                "createL2capSocket", Int::class.javaPrimitiveType
            )
            val socket = method.invoke(device, psm) as BluetoothSocket
            socket.connect()
            socket
        } catch (e: Exception) {
            throw IOException("Cannot open L2CAP socket via reflection: ${e.message}", e)
        }
    }

    private fun releaseSocket(socket: BluetoothSocket?) {
        try { socket?.close() } catch (e: Exception) { /* ignore */ }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Data Classes
    // ──────────────────────────────────────────────────────────────────────────

    data class RemoteSbcCaps(
        val supports44100: Boolean = true,
        val supports48000: Boolean = true,
        val supportsJointStereo: Boolean = true,
        val supportsStereo: Boolean = true,
        val supportsMono: Boolean = true,
        val supports8Bands: Boolean = true,
        val supports16Blocks: Boolean = true,
        val supportsLoudness: Boolean = true,
        val minBitpool: Int = 2,
        val maxBitpool: Int = 53
    )

    class AvdtpException(message: String) : IOException(message)
}
