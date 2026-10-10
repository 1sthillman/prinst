package com.printerapp;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

/**
 * Telefon yeniden başladığında uygulamayı otomatik başlatan Receiver.
 * AndroidManifest'te BOOT_COMPLETED ile kayıtlı.
 */
public class BootReceiver extends BroadcastReceiver {
    private static final String TAG = "PrinterBootReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        Log.d(TAG, "Boot event alındı: " + action);

        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || "android.intent.action.QUICKBOOT_POWERON".equals(action)
                || "android.intent.action.MY_PACKAGE_REPLACED".equals(action)) {

            Log.d(TAG, "Yazıcı servisi boot'tan başlatılıyor...");

            Intent serviceIntent = new Intent(context, MainActivity.class);
            serviceIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            serviceIntent.putExtra("autoStart", true);

            // Android 10+ arka plandan Activity başlatamaz, WorkManager tetikle
            PrinterWorkManager.scheduleImmediateWork(context);
        }
    }
}
