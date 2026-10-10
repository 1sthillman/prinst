package com.mxw01.printpro.printer;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.Log;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * Battery Optimization Plugin
 * 
 * Doze mode'dan muaf tutma için battery optimization whitelist yönetimi
 * 
 * Özellikler:
 * - Whitelist durumu kontrolü
 * - Kullanıcıdan whitelist izni isteme
 * - Battery settings sayfasını açma
 * 
 * @author PrintPro Team
 * @version 1.0
 */
@CapacitorPlugin(name = "BatteryOptimization")
public class BatteryOptimizationPlugin extends Plugin {
    
    private static final String TAG = "BatteryOptimization";
    
    /**
     * Uygulamanın battery optimization whitelist'te olup olmadığını kontrol et
     * 
     * @param call Capacitor plugin call
     * @return { whitelisted: boolean }
     */
    @PluginMethod
    public void isWhitelisted(PluginCall call) {
        try {
            Context context = getContext();
            PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
            String packageName = context.getPackageName();
            
            boolean whitelisted = false;
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                whitelisted = pm.isIgnoringBatteryOptimizations(packageName);
            } else {
                // Android 6.0 öncesi Doze mode yok
                whitelisted = true;
            }
            
            Log.d(TAG, "Whitelist durumu: " + whitelisted);
            
            JSObject result = new JSObject();
            result.put("whitelisted", whitelisted);
            result.put("apiLevel", Build.VERSION.SDK_INT);
            call.resolve(result);
            
        } catch (Exception e) {
            Log.e(TAG, "isWhitelisted hatası: " + e.getMessage());
            call.reject("Whitelist kontrolü başarısız: " + e.getMessage());
        }
    }
    
    /**
     * Kullanıcıdan battery optimization whitelist izni iste
     * 
     * Sistem dialog'u açar, kullanıcı onaylarsa whitelist'e eklenir
     * 
     * @param call Capacitor plugin call
     */
    @PluginMethod
    public void requestWhitelist(PluginCall call) {
        try {
            Context context = getContext();
            PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
            String packageName = context.getPackageName();
            
            // Zaten whitelist'te mi?
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                if (pm.isIgnoringBatteryOptimizations(packageName)) {
                    Log.d(TAG, "Zaten whitelist'te");
                    JSObject result = new JSObject();
                    result.put("whitelisted", true);
                    result.put("alreadyWhitelisted", true);
                    call.resolve(result);
                    return;
                }
            }
            
            // Whitelist izni iste
            Intent intent = new Intent();
            intent.setAction(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
            intent.setData(Uri.parse("package:" + packageName));
            
            Log.d(TAG, "Whitelist izni isteniyor...");
            getActivity().startActivity(intent);
            
            // Not: Sonuç asenkron gelir, kullanıcı dialog'u kapattıktan sonra
            // isWhitelisted() ile kontrol edilmeli
            JSObject result = new JSObject();
            result.put("requested", true);
            call.resolve(result);
            
        } catch (Exception e) {
            Log.e(TAG, "requestWhitelist hatası: " + e.getMessage());
            call.reject("Whitelist isteği başarısız: " + e.getMessage());
        }
    }
    
    /**
     * Battery optimization settings sayfasını aç
     * 
     * Kullanıcı manuel olarak whitelist'e ekleyebilir
     * 
     * @param call Capacitor plugin call
     */
    @PluginMethod
    public void openBatterySettings(PluginCall call) {
        try {
            Intent intent = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
            getActivity().startActivity(intent);
            
            Log.d(TAG, "Battery settings açıldı");
            call.resolve();
            
        } catch (Exception e) {
            Log.e(TAG, "openBatterySettings hatası: " + e.getMessage());
            
            // Fallback: Uygulama detay sayfası
            try {
                Intent fallback = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                fallback.setData(Uri.parse("package:" + getContext().getPackageName()));
                getActivity().startActivity(fallback);
                
                JSObject result = new JSObject();
                result.put("fallback", true);
                call.resolve(result);
                
            } catch (Exception e2) {
                call.reject("Settings açılamadı: " + e2.getMessage());
            }
        }
    }
    
    /**
     * Uygulama detay settings sayfasını aç
     * 
     * @param call Capacitor plugin call
     */
    @PluginMethod
    public void openAppSettings(PluginCall call) {
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.parse("package:" + getContext().getPackageName()));
            getActivity().startActivity(intent);
            
            Log.d(TAG, "App settings açıldı");
            call.resolve();
            
        } catch (Exception e) {
            Log.e(TAG, "openAppSettings hatası: " + e.getMessage());
            call.reject("App settings açılamadı: " + e.getMessage());
        }
    }
    
    /**
     * Cihaz bilgilerini al (debug için)
     * 
     * @param call Capacitor plugin call
     * @return { manufacturer, model, apiLevel, hasDozeModeSupport }
     */
    @PluginMethod
    public void getDeviceInfo(PluginCall call) {
        JSObject info = new JSObject();
        info.put("manufacturer", Build.MANUFACTURER);
        info.put("model", Build.MODEL);
        info.put("apiLevel", Build.VERSION.SDK_INT);
        info.put("hasDozeModeSupport", Build.VERSION.SDK_INT >= Build.VERSION_CODES.M);
        
        Log.d(TAG, "Device info: " + info.toString());
        call.resolve(info);
    }
}
