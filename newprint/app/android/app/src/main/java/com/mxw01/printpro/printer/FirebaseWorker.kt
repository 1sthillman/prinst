package com.mxw01.printpro.printer

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.work.Worker
import androidx.work.WorkerParameters

/**
 * FirebaseWorker - WorkManager ile periyodik kontrol
 * 
 * Doze mode'da bile çalışır
 * Sistem tarafından garantili
 */
class FirebaseWorker(
    context: Context,
    params: WorkerParameters
) : Worker(context, params) {

    companion object {
        private const val TAG = "FirebaseWorker"
    }

    override fun doWork(): Result {
        Log.d(TAG, "🔄 WorkManager çalışıyor - Servis kontrolü")
        
        try {
            // Servis çalışıyor mu kontrol et
            val prefs = applicationContext.getSharedPreferences(
                PowerfulBackgroundService.PREF_NAME,
                Context.MODE_PRIVATE
            )
            val shouldBeRunning = prefs.getBoolean(PowerfulBackgroundService.KEY_ENABLED, false)
            
            if (shouldBeRunning) {
                Log.d(TAG, "✅ Servis çalışmalı - Başlatılıyor")
                
                // Servisi başlat
                val intent = Intent(applicationContext, PowerfulBackgroundService::class.java)
                intent.action = PowerfulBackgroundService.ACTION_START
                
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    applicationContext.startForegroundService(intent)
                } else {
                    applicationContext.startService(intent)
                }
                
                Log.d(TAG, "✅ Servis başlatıldı")
            } else {
                Log.d(TAG, "ℹ️ Servis devre dışı")
            }
            
            return Result.success()
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ Worker hatası: ${e.message}", e)
            return Result.retry()
        }
    }
}
