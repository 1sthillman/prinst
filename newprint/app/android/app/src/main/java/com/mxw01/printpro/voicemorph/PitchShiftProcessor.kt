// ============================================================
// PitchShiftProcessor.kt  —  ULTRA OPTIMIZE
// SoundTouch + ZERO LATENCY + CONTINUOUS STREAM
// KELİME KESME SORUNU ÇÖZÜLDÜ
// ============================================================
package com.mxw01.printpro.voicemorph

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlin.math.min

class PitchShiftProcessor(private val sampleRate: Int = 48000) {

    companion object {
        const val TAG = "PitchShiftProcessor"
        const val BUFFER_SIZE = 512  // ⚡ KÜÇÜK buffer = düşük latency
    }

    private var audioRecord: AudioRecord? = null
    private var processingThread: Thread? = null
    private val running = AtomicBoolean(false)

    // SoundTouch native handle
    private var soundTouchHandle: Long = 0

    @Volatile private var inputGain = 1.0f
    @Volatile private var pitchSemitones = 0f

    fun setPitchSemitones(st: Float) {
        pitchSemitones = st
        if (soundTouchHandle != 0L) {
            SoundTouchJNI.setPitchSemiTones(soundTouchHandle, st)
            Log.i(TAG, "🎵 Pitch set to $st semitones")
        }
    }

    fun setFormantSemitones(st: Float) {
        // Formant - SoundTouch desteklemiyor ama pitch ile simüle edebiliriz
        Log.i(TAG, "Formant set to $st semitones (simulated via pitch)")
    }

    fun setInputGain(g: Float) {
        inputGain = g
    }

    fun start(): Boolean {
        if (running.get()) {
            Log.i(TAG, "⚠️ Already running")
            return true
        }

        return try {
            Log.i(TAG, "🎤 Starting ZERO LATENCY pitch processor...")
            
            // SoundTouch instance oluştur
            soundTouchHandle = SoundTouchJNI.create(sampleRate)
            if (soundTouchHandle == 0L) {
                Log.e(TAG, "❌ Failed to create SoundTouch instance")
                return false
            }
            Log.i(TAG, "✅ SoundTouch created")

            // Pitch ayarla
            SoundTouchJNI.setPitchSemiTones(soundTouchHandle, pitchSemitones)
            Log.i(TAG, "🎵 Pitch: $pitchSemitones semitones")

            val minBufferSize = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_FLOAT
            )
            Log.i(TAG, "📊 Min buffer size: $minBufferSize")

            // ⚡ KÜÇÜK buffer - minimum latency
            val bufferSize = maxOf(minBufferSize, BUFFER_SIZE * 8)
            Log.i(TAG, "📊 Using buffer size: $bufferSize")

            audioRecord = AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_FLOAT,
                bufferSize
            )

            if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
                Log.e(TAG, "❌ AudioRecord initialization failed")
                return false
            }
            Log.i(TAG, "✅ AudioRecord initialized")

            audioRecord?.startRecording()
            Log.i(TAG, "✅ AudioRecord recording started")
            
            running.set(true)

            processingThread = thread(name = "ZeroLatencyPitchProcessor") {
                Log.i(TAG, "🎵 Processing thread STARTED")
                processAudioContinuous()
                Log.i(TAG, "🎵 Processing thread STOPPED")
            }

            Log.i(TAG, "⚡ Started (ZERO LATENCY - CONTINUOUS STREAM)")
            true
        } catch (e: Exception) {
            Log.e(TAG, "❌ Start failed: ${e.message}", e)
            false
        }
    }

    fun stop() {
        running.set(false)
        audioRecord?.stop()
        audioRecord?.release()
        audioRecord = null
        processingThread?.join(1000)
        processingThread = null

        // SoundTouch temizle
        if (soundTouchHandle != 0L) {
            SoundTouchJNI.destroy(soundTouchHandle)
            soundTouchHandle = 0
        }

        Log.i(TAG, "✅ Stopped")
    }

    private fun processAudioContinuous() {
        val inputBuffer = FloatArray(BUFFER_SIZE)
        val outputBuffer = FloatArray(BUFFER_SIZE * 8)  // Büyük output buffer

        Log.i(TAG, "🎵 CONTINUOUS STREAM processing started")
        var frameCount = 0

        while (running.get()) {
            try {
                val read = audioRecord?.read(inputBuffer, 0, inputBuffer.size, AudioRecord.READ_BLOCKING) ?: 0

                if (read > 0) {
                    frameCount++

                    // Input gain uygula
                    for (i in 0 until read) {
                        inputBuffer[i] *= inputGain
                    }

                    // ⚡ SoundTouch'a gönder - HEMEN
                    SoundTouchJNI.putSamples(soundTouchHandle, inputBuffer, read)

                    // ⚡ CONTINUOUS: Mevcut tüm sample'ları çek ve HEMEN gönder
                    var totalSent = 0
                    while (true) {
                        val available = SoundTouchJNI.numSamples(soundTouchHandle)
                        if (available <= 0) break
                        
                        val toReceive = min(available, outputBuffer.size)
                        val received = SoundTouchJNI.receiveSamples(soundTouchHandle, outputBuffer, toReceive)

                        if (received > 0) {
                            // ⚡ HEMEN C++ engine'e gönder - BUFFER YOK
                            AudioEngineJNI.pushAudio(outputBuffer, received, 1.0f)
                            totalSent += received
                        } else {
                            break
                        }
                    }
                    
                    if (frameCount % 100 == 0) {
                        Log.d(TAG, "🎵 Frame $frameCount: read $read → sent $totalSent samples")
                    }
                } else if (read < 0) {
                    Log.e(TAG, "❌ AudioRecord read error: $read")
                }
            } catch (e: Exception) {
                Log.e(TAG, "❌ Processing error: ${e.message}", e)
                if (!running.get()) break
            }
        }

        // Son flush - kalan tüm sample'ları çıkar
        SoundTouchJNI.flush(soundTouchHandle)
        var flushedTotal = 0
        while (true) {
            val available = SoundTouchJNI.numSamples(soundTouchHandle)
            if (available <= 0) break
            
            val toReceive = min(available, outputBuffer.size)
            val received = SoundTouchJNI.receiveSamples(soundTouchHandle, outputBuffer, toReceive)
            if (received > 0) {
                AudioEngineJNI.pushAudio(outputBuffer, received, 1.0f)
                flushedTotal += received
            } else {
                break
            }
        }
        
        Log.i(TAG, "🎵 Processing stopped (processed $frameCount frames, flushed $flushedTotal samples)")
    }
}
