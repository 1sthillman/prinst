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
    name = "FirebaseListener",
    permissions = {
        @Permission(strings = { Manifest.permission.POST_NOTIFICATIONS }, alias = "notifications")
    }
)
public class FirebaseListenerPlugin extends Plugin {

    private static final String TAG = "FirebaseListenerPlugin";

    @PluginMethod
    public void startService(PluginCall call) {
        Log.d(TAG, "startService çağrıldı");
        
        // Android 13+ için bildirim izni kontrolü
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(getContext(), Manifest.permission.POST_NOTIFICATIONS) 
                != PackageManager.PERMISSION_GRANTED) {
                Log.w(TAG, "POST_NOTIFICATIONS izni yok, isteniyor...");
                requestPermissionForAlias("notifications", call, "notificationPermissionCallback");
                return;
            }
        }
        
        startServiceInternal(call);
    }
    
    @PermissionCallback
    private void notificationPermissionCallback(PluginCall call) {
        if (getPermissionState("notifications") == com.getcapacitor.PermissionState.GRANTED) {
            Log.d(TAG, "✅ Bildirim izni verildi");
            startServiceInternal(call);
        } else {
            Log.e(TAG, "❌ Bildirim izni reddedildi");
            call.reject("Bildirim izni gerekli - Ayarlar'dan manuel olarak verin");
        }
    }
    
    private void startServiceInternal(PluginCall call) {
        Context context = getContext();
        Intent intent = new Intent(context, FirebaseListenerService.class);
        intent.setAction(FirebaseListenerService.ACTION_START);

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent);
            } else {
                context.startService(intent);
            }
            
            Log.d(TAG, "✅ Servis başlatıldı");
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
        Log.d(TAG, "stopService çağrıldı");
        
        Context context = getContext();
        Intent intent = new Intent(context, FirebaseListenerService.class);
        intent.setAction(FirebaseListenerService.ACTION_STOP);
        context.startService(intent);

        JSObject result = new JSObject();
        result.put("success", true);
        call.resolve(result);
    }
    
    @PluginMethod
    public void requestBatteryOptimization(PluginCall call) {
        Log.d(TAG, "requestBatteryOptimization çağrıldı");
        
        try {
            Context context = getContext();
            Intent intent = new Intent();
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                intent.setAction(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                intent.setData(android.net.Uri.parse("package:" + context.getPackageName()));
                
                // Activity context gerekli
                if (getActivity() != null) {
                    getActivity().startActivity(intent);
                    Log.d(TAG, "✅ Pil optimizasyonu ayarları açıldı");
                    
                    JSObject result = new JSObject();
                    result.put("success", true);
                    call.resolve(result);
                } else {
                    Log.e(TAG, "❌ Activity bulunamadı");
                    call.reject("Activity bulunamadı");
                }
            } else {
                Log.d(TAG, "Android 6.0 altı - pil optimizasyonu yok");
                JSObject result = new JSObject();
                result.put("success", false);
                result.put("message", "Android 6.0+ gerekli");
                call.resolve(result);
            }
        } catch (Exception e) {
            Log.e(TAG, "❌ Pil optimizasyonu hatası: " + e.getMessage());
            call.reject("Ayarlar açılamadı: " + e.getMessage());
        }
    }
}
