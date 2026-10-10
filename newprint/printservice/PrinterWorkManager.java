package com.printerapp;

import android.content.Context;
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
 * WorkManager: Foreground Service'in "sigorta"sıdır.
 * Servis herhangi bir sebeple ölürse WorkManager yeniden başlatır.
 * Periyodik olarak 15 dakikada bir "servis canlı mı?" kontrolü yapar.
 */
public class PrinterWorkManager {
    private static final String TAG = "PrinterWorkManager";
    private static final String WORK_NAME_PERIODIC = "printer_service_watchdog";
    private static final String WORK_NAME_IMMEDIATE = "printer_service_start";

    /**
     * 15 dakikada bir çalışan watchdog - minimum Android WorkManager periyodu
     * Servisi canlı tutar, çökerse yeniden başlatır
     */
    public static void schedulePeriodicWatch(Context context) {
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();

        PeriodicWorkRequest watchdogWork =
                new PeriodicWorkRequest.Builder(PrinterServiceWorker.class, 15, TimeUnit.MINUTES)
                        .setConstraints(constraints)
                        .build();

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME_PERIODIC,
                ExistingPeriodicWorkPolicy.KEEP, // zaten varsa dokunma
                watchdogWork
        );

        Log.d(TAG, "Periyodik watchdog planlandı (15 dk)");
    }

    /**
     * Hemen bir kerelik çalıştır (boot sonrası için)
     */
    public static void scheduleImmediateWork(Context context) {
        OneTimeWorkRequest immediateWork =
                new OneTimeWorkRequest.Builder(PrinterServiceWorker.class)
                        .build();

        WorkManager.getInstance(context).enqueueUniqueWork(
                WORK_NAME_IMMEDIATE,
                ExistingWorkPolicy.REPLACE,
                immediateWork
        );

        Log.d(TAG, "Anlık başlatma işi planlandı");
    }

    /**
     * Asıl işçi sınıfı - React Native event bridge üzerinden JS tarafını tetikler
     */
    public static class PrinterServiceWorker extends Worker {
        public PrinterServiceWorker(@NonNull Context context, @NonNull WorkerParameters params) {
            super(context, params);
        }

        @NonNull
        @Override
        public Result doWork() {
            try {
                Log.d(TAG, "WorkManager: Servis durumu kontrol ediliyor...");

                // ForegroundService hala çalışıyor mu kontrol et
                // Çalışmıyorsa React Native modülü üzerinden yeniden başlat
                Context context = getApplicationContext();

                // Foreground service'i yeniden tetikle
                // Bu, JS tarafındaki PrinterService.restart() ile eşleşir
                PrinterServiceBridge.restartIfDead(context);

                return Result.success();
            } catch (Exception e) {
                Log.e(TAG, "WorkManager hatası: " + e.getMessage());
                return Result.retry(); // başarısız olursa tekrar dene
            }
        }
    }
}
