// ============================================================
// VoiceChangerService.kt  —  Foreground Service
// ============================================================
package com.mxw01.printpro.voicemorph

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat

class VoiceChangerService : Service() {

    companion object {
        const val TAG = "VoiceChangerService"
        const val CHANNEL_ID = "VoiceMorphChannel"
        const val NOTIFICATION_ID = 1001
    }

    private val binder = LocalBinder()
    private var pitchProcessor: PitchShiftProcessor? = null
    private var isProcessing = false

    inner class LocalBinder : Binder() {
        fun getService(): VoiceChangerService = this@VoiceChangerService
    }

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "Service created")
        createNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, createNotification())
        return START_STICKY
    }

    fun startProcessing(preset: ProPreset): Boolean {
        if (isProcessing) return true

        try {
            // C++ engine başlat
            if (!AudioEngineJNI.create()) {
                Log.e(TAG, "Failed to create audio engine")
                return false
            }

            if (!AudioEngineJNI.start()) {
                Log.e(TAG, "Failed to start audio engine")
                AudioEngineJNI.destroy()
                return false
            }

            // Preset parametrelerini uygula
            applyPreset(preset)

            // TarsosDSP pitch processor başlat
            pitchProcessor = PitchShiftProcessor().apply {
                setPitchSemitones(preset.pitch)
                setFormantSemitones(preset.formant)
                setInputGain(1.0f)
                if (!start()) {
                    Log.e(TAG, "Failed to start pitch processor")
                    AudioEngineJNI.stop()
                    AudioEngineJNI.destroy()
                    return false
                }
            }

            // Engine'i aktif et
            AudioEngineJNI.setActive(true)
            isProcessing = true
            Log.i(TAG, "Processing started with preset: ${preset.name}")
            return true

        } catch (e: Exception) {
            Log.e(TAG, "Start processing failed: ${e.message}")
            stopProcessing()
            return false
        }
    }

    fun stopProcessing() {
        if (!isProcessing) return

        try {
            AudioEngineJNI.setActive(false)
            pitchProcessor?.stop()
            pitchProcessor = null
            AudioEngineJNI.stop()
            AudioEngineJNI.destroy()
            isProcessing = false
            Log.i(TAG, "Processing stopped")
        } catch (e: Exception) {
            Log.e(TAG, "Stop processing failed: ${e.message}")
        }
    }

    fun applyPreset(preset: ProPreset) {
        try {
            // Pitch processor parametreleri
            pitchProcessor?.setPitchSemitones(preset.pitch)
            pitchProcessor?.setFormantSemitones(preset.formant)

            // C++ engine parametreleri
            AudioEngineJNI.setParam("robotize", preset.robotize)
            AudioEngineJNI.setParam("distortion", preset.distortion)
            AudioEngineJNI.setParam("reverb", preset.reverb)
            AudioEngineJNI.setParam("echo", preset.echo)
            AudioEngineJNI.setParam("bitcrush", preset.bitcrush)
            AudioEngineJNI.setParam("chorus", preset.chorus)
            AudioEngineJNI.setParam("eqLow", preset.eqLow)
            AudioEngineJNI.setParam("eqLowMid", preset.eqLowMid)
            AudioEngineJNI.setParam("eqMid", preset.eqMid)
            AudioEngineJNI.setParam("eqHiMid", preset.eqHighMid)
            AudioEngineJNI.setParam("eqHigh", preset.eqHigh)
            AudioEngineJNI.setParam("noiseGate", preset.noiseGate)
            AudioEngineJNI.setParam("volume", preset.outputGain)

            Log.i(TAG, "Preset applied: ${preset.name}")
        } catch (e: Exception) {
            Log.e(TAG, "Apply preset failed: ${e.message}")
        }
    }

    fun updateParam(key: String, value: Float) {
        try {
            when (key) {
                "pitch" -> pitchProcessor?.setPitchSemitones(value)
                "formant" -> pitchProcessor?.setFormantSemitones(value)
                "inputGain" -> pitchProcessor?.setInputGain(value)
                else -> AudioEngineJNI.setParam(key, value)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Update param failed: ${e.message}")
        }
    }

    fun getInputLevel(): Float = AudioEngineJNI.getInputLevel()
    fun getOutputLevel(): Float = AudioEngineJNI.getOutputLevel()
    fun isActive(): Boolean = isProcessing

    override fun onDestroy() {
        stopProcessing()
        
        // ✅ BİLDİRİMİ KALDIR
        stopForeground(true)
        
        super.onDestroy()
        Log.i(TAG, "Service destroyed")
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Voice Morph",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Voice morphing is active"
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Voice Morph Active")
            .setContentText("Voice effects are running")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }
}
