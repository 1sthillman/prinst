package com.mxw01.printpro.printer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

/**
 * BootReceiver - Telefon açılınca servisi otomatik başlatır
 */
class BootReceiver : BroadcastReceiver() {

    companion object { 
        private const val TAG = "BootReceiver" 
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        Log.d(TAG, "Boot event: $action")

        if (action !in listOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON"
        )) return

        // Önceki ayarları kontrol et
        val prefs = context.getSharedPreferences(
            FirebaseListenerService.PREF_NAME, 
            Context.MODE_PRIVATE
        )
        val wasEnabled = prefs.getBoolean(FirebaseListenerService.KEY_ENABLED, false)

        if (wasEnabled) {
            Log.d(TAG, "Servis otomatik başlatılıyor (boot sonrası)")

            val serviceIntent = Intent(context, FirebaseListenerService::class.java)
            serviceIntent.action = FirebaseListenerService.ACTION_START

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }

            Log.d(TAG, "✅ Servis başlatıldı")
        } else {
            Log.d(TAG, "Servis devre dışıydı, başlatılmadı")
        }
    }
}
