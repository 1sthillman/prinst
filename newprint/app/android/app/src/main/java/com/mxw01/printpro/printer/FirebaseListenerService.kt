package com.mxw01.printpro.printer

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.*
import android.util.Log
import androidx.core.app.NotificationCompat

/**
 * FirebaseListenerService - GÜÇLENDİRİLMİŞ Foreground Service
 * 
 * Özellikler:
 * - WAKE_LOCK: CPU'yu uyanık tutar
 * - START_STICKY: Sistem öldürürse yeniden başlatır
 * - Doze whitelist: Pil tasarrufu modunda bile çalışır
 * - BootReceiver: Telefon açılınca otomatik başlar
 */
class FirebaseListenerService : Service() {

    companion object {
        private const val TAG = "FirebaseListener"
        private const val CHANNEL_ID = "firebase_listener_channel"
        private const val NOTIFICATION_ID = 2001
        
        const val ACTION_START = "com.mxw01.printpro.FIREBASE_START"
        const val ACTION_STOP = "com.mxw01.printpro.FIREBASE_STOP"
        
        // SharedPreferences
        const val PREF_NAME = "firebase_listener_prefs"
        const val KEY_ENABLED = "service_enabled"
    }
    
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "Servis oluşturuldu")
        createNotificationChannel()
        acquireWakeLock()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                Log.d(TAG, "Servis başlatıldı - Firebase listener aktif")
                startForeground(NOTIFICATION_ID, buildNotification())
                
                // Ayarları kaydet
                getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(KEY_ENABLED, true)
                    .apply()
            }
            ACTION_STOP -> {
                Log.d(TAG, "Servis durduruluyor")
                
                // Ayarları temizle
                getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(KEY_ENABLED, false)
                    .apply()
                
                releaseWakeLock()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        
        // START_STICKY: Sistem öldürürse yeniden başlat
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        Log.d(TAG, "Servis yok ediliyor")
        releaseWakeLock()
        super.onDestroy()
    }
    
    /**
     * WAKE_LOCK - CPU'yu uyanık tutar
     * Ekran kapalıyken bile Firebase listener çalışır
     */
    private fun acquireWakeLock() {
        try {
            val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "FirebaseListener::WakeLock"
            ).apply {
                // ✅ SINIRSIZ WAKE_LOCK - Servis durdurulana kadar aktif
                acquire()
                Log.d(TAG, "✅ WakeLock alındı (sınırsız)")
            }
        } catch (e: Exception) {
            Log.e(TAG, "WakeLock hatası: ${e.message}")
        }
    }
    
    private fun releaseWakeLock() {
        try {
            wakeLock?.let {
                if (it.isHeld) {
                    it.release()
                    Log.d(TAG, "WakeLock serbest bırakıldı")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "WakeLock release hatası: ${e.message}")
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Firebase Dinleyici",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Arka planda Firebase dinleme servisi"
                setShowBadge(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setSound(null, null)
                enableVibration(false)
                enableLights(false)
            }
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = packageManager
            .getLaunchIntentForPackage(packageName)
            ?.let { PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE) }

        val stopIntent = Intent(this, FirebaseListenerService::class.java)
            .apply { action = ACTION_STOP }
        val stopPending = PendingIntent.getService(
            this, 0, stopIntent, PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("🔥 Firebase Aktif")
            .setContentText("Yeni bağışlar otomatik yazdırılıyor")
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(android.R.drawable.ic_delete, "Durdur", stopPending)
            .build()
    }
}
