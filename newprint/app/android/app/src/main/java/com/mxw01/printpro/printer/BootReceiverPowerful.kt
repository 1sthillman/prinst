package com.mxw01.printpro.printer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

/**
 * BootReceiver - Telefon açılınca GÜÇLÜ servisi otomatik başlatır
 */
class BootReceiverPowerful : BroadcastReceiver() {

    companion object { 
        private const val TAG = "BootReceiverPowerful" 
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        Log.d(TAG, "🔄 Boot event: $action")

        if (action !in listOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON"
        )) return

        // Güçlü servis ayarlarını kontrol et
        val prefs = context.getSharedPreferences(
            PowerfulBackgroundService.PREF_NAME, 
            Context.MODE_PRIVATE
        )
        val wasEnabled = prefs.getBoolean(PowerfulBackgroundService.KEY_ENABLED, false)

        if (wasEnabled) {
            Log.d(TAG, "🚀 Güçlü servis otomatik başlatılıyor (boot sonrası)")

            // ✅ WorkManager ile başlat (daha güvenilir)
            PrinterWorkManager.scheduleImmediateWork(context)
            
            // Ayrıca direkt servisi de başlat
            val serviceIntent = Intent(context, PowerfulBackgroundService::class.java)
            serviceIntent.action = PowerfulBackgroundService.ACTION_START

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(serviceIntent)
                } else {
                    context.startService(serviceIntent)
                }
                Log.d(TAG, "✅ Güçlü servis başlatıldı")
            } catch (e: Exception) {
                Log.e(TAG, "❌ Servis başlatma hatası: ${e.message}", e)
            }
        } else {
            Log.d(TAG, "ℹ️ Güçlü servis devre dışıydı, başlatılmadı")
        }
    }
}
