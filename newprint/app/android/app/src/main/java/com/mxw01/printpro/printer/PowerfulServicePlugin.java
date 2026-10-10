package com.mxw01.printpro.printer;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;
import androidx.core.content.ContextCompat;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;

@CapacitorPlugin(
    name = "PowerfulService",
    permissions = {
        @Permission(strings = { Manifest.permission.POST_NOTIFICATIONS }, alias = "notifications")
    }
)
public class PowerfulServicePlugin extends Plugin {

    private static final String TAG = "PowerfulServicePlugin";

    @PluginMethod
    public void startService(PluginCall call) {
        Log.d(TAG, "🚀 startService çağrıldı");
        
        // Android 13+ için bildirim izni kontrolü
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(getContext(), Manifest.permission.POST_NOTIFICATIONS) 
                != PackageManager.PERMISSION_GRANTED) {
                Log.w(TAG, "⚠️ POST_NOTIFICATIONS izni yok, isteniyor...");
                requestPermissionForAlias("notifications", call, "notificationPermissionCallback");
                return;
            }
        }
        
        startServiceInternal(call);
        
        // ✅ WorkManager'ı başlat - Periyodik kontrol
        schedulePeriodicWork();
    }
    
    /**
     * WorkManager ile periyodik servis kontrolü
     * Her 15 dakikada bir servisi kontrol eder
     */
    private void schedulePeriodicWork() {
        try {
            androidx.work.WorkManager workManager = androidx.work.WorkManager.getInstance(getContext());
            
            // Periyodik work request (minimum 15 dakika)
            androidx.work.PeriodicWorkRequest workRequest = 
                new androidx.work.PeriodicWorkRequest.Builder(
                    com.mxw01.printpro.printer.FirebaseWorker.class,
                    15, // 15 dakika
                    java.util.concurrent.TimeUnit.MINUTES
                )
                .setConstraints(
                    new androidx.work.Constraints.Builder()
                        .setRequiresBatteryNotLow(false) // Pil düşükken de çalış
                        .setRequiresCharging(false) // Şarjda olmasa da çalış
                        .build()
                )
                .build();
            
            // Unique work - Aynı anda sadece bir tane
            workManager.enqueueUniquePeriodicWork(
                "firebase_service_check",
                androidx.work.ExistingPeriodicWorkPolicy.KEEP,
                workRequest
            );
            
            Log.d(TAG, "✅ WorkManager periyodik kontrol başlatıldı");
            
        } catch (Exception e) {
            Log.e(TAG, "❌ WorkManager başlatma hatası: " + e.getMessage());
        }
    }
    
    @PermissionCallback
    private void notificationPermissionCallback(PluginCall call) {
        if (getPermissionState("notifications") == com.getcapacitor.PermissionState.GRANTED) {
            Log.d(TAG, "✅ Bildirim izni verildi");
            startServiceInternal(call);
        } else {
            Log.e(TAG, "❌ Bildirim izni reddedildi");
            call.reject("Bildirim izni gerekli");
        }
    }
    
    private void startServiceInternal(PluginCall call) {
        Context context = getContext();
        Intent intent = new Intent(context, PowerfulBackgroundService.class);
        intent.setAction(PowerfulBackgroundService.ACTION_START);

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent);
            } else {
                context.startService(intent);
            }
            
            Log.d(TAG, "✅ Güçlü servis başlatıldı");
            JSObject result = new JSObject();
            result.put("success", true);
            call.resolve(result);
        } catch (Exception e) {
            Log.e(TAG, "❌ Servis başlatma hatası: " + e.getMessage());
            call.reject("Servis başlatılamadı: " + e.getMessage());
        }
    }

    @PluginMethod
    public void stopService(PluginCall call) {
        Log.d(TAG, "⏹️ stopService çağrıldı");
        
        Context context = getContext();
        Intent intent = new Intent(context, PowerfulBackgroundService.class);
        intent.setAction(PowerfulBackgroundService.ACTION_STOP);
        context.startService(intent);
        
        // ✅ WorkManager'ı durdur
        try {
            androidx.work.WorkManager.getInstance(context)
                .cancelUniqueWork("firebase_service_check");
            Log.d(TAG, "✅ WorkManager durduruldu");
        } catch (Exception e) {
            Log.e(TAG, "❌ WorkManager durdurma hatası: " + e.getMessage());
        }

        JSObject result = new JSObject();
        result.put("success", true);
        call.resolve(result);
    }
    
    @PluginMethod
    public void isRunning(PluginCall call) {
        // SharedPreferences'tan kontrol et
        boolean isRunning = getContext()
            .getSharedPreferences(PowerfulBackgroundService.PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(PowerfulBackgroundService.KEY_ENABLED, false);
        
        JSObject result = new JSObject();
        result.put("isRunning", isRunning);
        call.resolve(result);
    }
}
