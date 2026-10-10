package com.mxw01.printpro.printer;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.util.concurrent.TimeUnit;

/**
 * WorkManager: PowerfulBackgroundService'in "sigorta"sıdır.
 * Servis herhangi bir sebeple ölürse WorkManager yeniden başlatır.
 * Periyodik olarak 15 dakikada bir "servis canlı mı?" kontrolü yapar.
 */
public class PrinterWorkManager {
    private static final String TAG = "PrinterWorkManager";
    private static final String WORK_NAME_PERIODIC = "powerful_service_watchdog";
    private static final String WORK_NAME_IMMEDIATE = "powerful_service_start";

    /**
     * 15 dakikada bir çalışan watchdog - minimum Android WorkManager periyodu
     * Servisi canlı tutar, çökerse yeniden başlatır
     */
    public static void schedulePeriodicWatch(Context context) {
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();

        PeriodicWorkRequest watchdogWork =
                new PeriodicWorkRequest.Builder(PowerfulServiceWorker.class, 15, TimeUnit.MINUTES)
                        .setConstraints(constraints)
                        .build();

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME_PERIODIC,
                ExistingPeriodicWorkPolicy.KEEP, // zaten varsa dokunma
                watchdogWork
        );

        Log.d(TAG, "✅ Periyodik watchdog planlandı (15 dk)");
    }
    
    /**
     * ✅ Periyodik watchdog'u iptal et (servis durdurulduğunda)
     * Bu sayede servis durdurulduktan sonra WorkManager yeniden başlatmaz
     */
    public static void cancelPeriodicWatch(Context context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME_PERIODIC);
        Log.d(TAG, "✅ Periyodik watchdog iptal edildi - Servis yeniden başlatılmayacak");
    }

    /**
     * Hemen bir kerelik çalıştır (boot sonrası için)
     */
    public static void scheduleImmediateWork(Context context) {
        OneTimeWorkRequest immediateWork =
                new OneTimeWorkRequest.Builder(PowerfulServiceWorker.class)
                        .build();

        WorkManager.getInstance(context).enqueueUniqueWork(
                WORK_NAME_IMMEDIATE,
                ExistingWorkPolicy.REPLACE,
                immediateWork
        );

        Log.d(TAG, "✅ Anlık başlatma işi planlandı");
    }

    /**
     * Asıl işçi sınıfı - PowerfulBackgroundService'i kontrol edip yeniden başlatır
     */
    public static class PowerfulServiceWorker extends Worker {
        public PowerfulServiceWorker(@NonNull Context context, @NonNull WorkerParameters params) {
            super(context, params);
        }

        @NonNull
        @Override
        public Result doWork() {
            try {
                Log.d(TAG, "🔍 WorkManager: Servis durumu kontrol ediliyor...");

                Context context = getApplicationContext();
                
                // Servis çalışıyor mu kontrol et
                boolean isRunning = isServiceRunning(context);
                
                if (!isRunning) {
                    Log.w(TAG, "⚠️ Servis çalışmıyor! Yeniden başlatılıyor...");
                    
                    // Servisi yeniden başlat
                    Intent serviceIntent = new Intent(context, PowerfulBackgroundService.class);
                    serviceIntent.setAction(PowerfulBackgroundService.ACTION_START);
                    
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(serviceIntent);
                    } else {
                        context.startService(serviceIntent);
                    }
                    
                    Log.d(TAG, "✅ Servis yeniden başlatıldı");
                } else {
                    Log.d(TAG, "✅ Servis zaten çalışıyor");
                }

                return Result.success();
            } catch (Exception e) {
                Log.e(TAG, "❌ WorkManager hatası: " + e.getMessage());
                return Result.retry(); // başarısız olursa tekrar dene
            }
        }
        
        /**
         * Servis çalışıyor mu kontrol et
         */
        private boolean isServiceRunning(Context context) {
            // SharedPreferences'tan servis durumunu kontrol et
            return context.getSharedPreferences(
                PowerfulBackgroundService.PREF_NAME, 
                Context.MODE_PRIVATE
            ).getBoolean(PowerfulBackgroundService.KEY_ENABLED, false);
        }
    }
}
