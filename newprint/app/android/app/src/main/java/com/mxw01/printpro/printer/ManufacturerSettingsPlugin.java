package com.mxw01.printpro.printer;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;

import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * Manufacturer Settings Plugin
 * 
 * Üretici özel ayarlarını yönetir (Xiaomi, Huawei, Samsung, vb.)
 * Kullanıcıyı doğru ayar sayfasına yönlendirir
 * 
 * Desteklenen Üreticiler:
 * - Xiaomi/Redmi (MIUI) - Autostart, Battery Saver
 * - Huawei/Honor (EMUI) - Protected Apps
 * - Samsung (One UI) - Sleeping Apps
 * - Oppo/Realme (ColorOS) - Startup Manager
 * - Vivo (FuntouchOS) - Background Control
 * - OnePlus (OxygenOS) - Battery Optimization
 * 
 * @author PrintPro Team
 * @version 1.0
 */
@CapacitorPlugin(name = "ManufacturerSettings")
public class ManufacturerSettingsPlugin extends Plugin {
    
    private static final String TAG = "ManufacturerSettings";
    
    /**
     * Cihaz üreticisini al
     * 
     * @param call Capacitor plugin call
     * @return { manufacturer: string, model: string, brand: string }
     */
    @PluginMethod
    public void getManufacturer(PluginCall call) {
        String manufacturer = Build.MANUFACTURER.toLowerCase();
        String model = Build.MODEL;
        String brand = Build.BRAND.toLowerCase();
        
        JSObject result = new JSObject();
        result.put("manufacturer", manufacturer);
        result.put("model", model);
        result.put("brand", brand);
        result.put("apiLevel", Build.VERSION.SDK_INT);
        
        Log.d(TAG, "Manufacturer: " + manufacturer + ", Model: " + model + ", Brand: " + brand);
        call.resolve(result);
    }
    
    /**
     * Üretici özel ayarlar sayfasını aç
     * 
     * Her üretici için farklı intent kullanır
     * Başarısız olursa generic settings'e fallback yapar
     * 
     * @param call Capacitor plugin call
     */
    @PluginMethod
    public void openManufacturerSettings(PluginCall call) {
        String manufacturer = Build.MANUFACTURER.toLowerCase();
        Context context = getContext();
        String packageName = context.getPackageName();
        
        Intent intent = null;
        String settingsType = "unknown";
        
        try {
            switch (manufacturer) {
                case "xiaomi":
                case "redmi":
                    // MIUI - Autostart Manager
                    settingsType = "xiaomi_autostart";
                    intent = new Intent();
                    intent.setComponent(new ComponentName(
                        "com.miui.securitycenter",
                        "com.miui.permcenter.autostart.AutoStartManagementActivity"
                    ));
                    break;
                    
                case "huawei":
                case "honor":
                    // EMUI - Protected Apps
                    settingsType = "huawei_protected";
                    intent = new Intent();
                    intent.setComponent(new ComponentName(
                        "com.huawei.systemmanager",
                        "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"
                    ));
                    break;
                    
                case "samsung":
                    // One UI - App Battery Settings
                    settingsType = "samsung_battery";
                    intent = new Intent();
                    intent.setAction("android.settings.APPLICATION_DETAILS_SETTINGS");
                    intent.setData(Uri.parse("package:" + packageName));
                    break;
                    
                case "oppo":
                case "realme":
                    // ColorOS - Startup Manager
                    settingsType = "oppo_startup";
                    intent = new Intent();
                    intent.setComponent(new ComponentName(
                        "com.coloros.safecenter",
                        "com.coloros.safecenter.permission.startup.StartupAppListActivity"
                    ));
                    break;
                    
                case "vivo":
                    // FuntouchOS - Background Control
                    settingsType = "vivo_background";
                    intent = new Intent();
                    intent.setComponent(new ComponentName(
                        "com.vivo.permissionmanager",
                        "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"
                    ));
                    break;
                    
                case "oneplus":
                    // OxygenOS - Battery Optimization
                    settingsType = "oneplus_battery";
                    intent = new Intent();
                    intent.setComponent(new ComponentName(
                        "com.oneplus.security",
                        "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"
                    ));
                    break;
                    
                case "asus":
                    // ZenUI - Auto-start Manager
                    settingsType = "asus_autostart";
                    intent = new Intent();
                    intent.setComponent(new ComponentName(
                        "com.asus.mobilemanager",
                        "com.asus.mobilemanager.autostart.AutoStartActivity"
                    ));
                    break;
                    
                case "nokia":
                    // Nokia - Battery Optimization
                    settingsType = "nokia_battery";
                    intent = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
                    break;
                    
                default:
                    // Generic - Battery Optimization Settings
                    settingsType = "generic_battery";
                    intent = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
                    break;
            }
            
            if (intent != null) {
                getActivity().startActivity(intent);
                
                JSObject result = new JSObject();
                result.put("opened", true);
                result.put("settingsType", settingsType);
                result.put("manufacturer", manufacturer);
                
                Log.d(TAG, "Settings açıldı: " + settingsType);
                call.resolve(result);
            } else {
                call.reject("Intent oluşturulamadı");
            }
            
        } catch (Exception e) {
            Log.w(TAG, "Üretici özel settings açılamadı: " + e.getMessage());
            
            // Fallback 1: App Details Settings
            try {
                Intent fallback = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                fallback.setData(Uri.parse("package:" + packageName));
                getActivity().startActivity(fallback);
                
                JSObject result = new JSObject();
                result.put("opened", true);
                result.put("settingsType", "fallback_app_details");
                result.put("manufacturer", manufacturer);
                result.put("fallback", true);
                
                Log.d(TAG, "Fallback settings açıldı");
                call.resolve(result);
                
            } catch (Exception e2) {
                Log.e(TAG, "Fallback settings de açılamadı: " + e2.getMessage());
                call.reject("Settings açılamadı: " + e2.getMessage());
            }
        }
    }
    
    /**
     * Gerekli ayarların listesini al
     * 
     * Her üretici için yapılması gereken ayarları döndürür
     * 
     * @param call Capacitor plugin call
     * @return { manufacturer: string, settings: string[], instructions: string }
     */
    @PluginMethod
    public void getRequiredSettings(PluginCall call) {
        String manufacturer = Build.MANUFACTURER.toLowerCase();
        JSArray settings = new JSArray();
        String instructions = "";
        boolean needsManualSetup = false;
        
        switch (manufacturer) {
            case "xiaomi":
            case "redmi":
                settings.put("Autostart: Açık");
                settings.put("Battery Saver: Sınırsız");
                settings.put("Memory Optimization: Kapalı (Developer Options)");
                instructions = "MIUI cihazlarda arkaplanda çalışma için bu ayarlar kritik. " +
                              "Autostart kapalıysa uygulama arka planda kapanır.";
                needsManualSetup = true;
                break;
                
            case "huawei":
            case "honor":
                settings.put("Protected Apps: Aktif");
                settings.put("Launch: Manuel yönetim kapalı");
                settings.put("Battery: Sınırsız");
                instructions = "EMUI cihazlarda Protected Apps listesine eklenmezse " +
                              "uygulama arka planda otomatik kapanır.";
                needsManualSetup = true;
                break;
                
            case "samsung":
                settings.put("Sleeping Apps: Listeden çıkar");
                settings.put("Deep Sleeping Apps: Listeden çıkar");
                settings.put("Battery: Sınırsız");
                settings.put("Background: İzin ver");
                instructions = "Samsung cihazlarda Sleeping Apps listesinde olmamalı. " +
                              "Battery optimization kapalı olmalı.";
                needsManualSetup = true;
                break;
                
            case "oppo":
            case "realme":
                settings.put("Startup Manager: İzin ver");
                settings.put("Battery: Sınırsız");
                settings.put("Background Freeze: Kapalı");
                instructions = "ColorOS cihazlarda Startup Manager'da izin verilmezse " +
                              "uygulama yeniden başlatılamaz.";
                needsManualSetup = true;
                break;
                
            case "vivo":
                settings.put("Background Control: İzin ver");
                settings.put("Battery: Yüksek pil tüketimi");
                settings.put("Auto-launch: Açık");
                instructions = "Vivo cihazlarda Background Control izni kritik. " +
                              "Kapalıysa arka plan işlemleri durur.";
                needsManualSetup = true;
                break;
                
            case "oneplus":
                settings.put("Battery Optimization: Kapalı");
                settings.put("Advanced Optimization: Kapalı");
                instructions = "OnePlus cihazlarda Advanced Optimization kapalı olmalı.";
                needsManualSetup = true;
                break;
                
            case "asus":
                settings.put("Auto-start Manager: İzin ver");
                settings.put("Battery: Sınırsız");
                instructions = "Asus cihazlarda Auto-start Manager'da izin gerekli.";
                needsManualSetup = true;
                break;
                
            case "nokia":
                settings.put("Battery Optimization: Kapalı");
                instructions = "Nokia cihazlarda battery optimization kapalı olmalı.";
                needsManualSetup = true;
                break;
                
            default:
                settings.put("Battery Optimization: Kapalı");
                settings.put("Background: İzin ver");
                instructions = "Arkaplanda kesintisiz çalışma için battery optimization kapalı olmalı.";
                needsManualSetup = false;
                break;
        }
        
        JSObject result = new JSObject();
        result.put("manufacturer", manufacturer);
        result.put("settings", settings);
        result.put("instructions", instructions);
        result.put("needsManualSetup", needsManualSetup);
        result.put("settingsCount", settings.length());
        
        Log.d(TAG, "Required settings: " + manufacturer + " - " + settings.length() + " ayar");
        call.resolve(result);
    }
    
    /**
     * Üreticinin agresif battery optimization kullanıp kullanmadığını kontrol et
     * 
     * @param call Capacitor plugin call
     * @return { aggressive: boolean, manufacturer: string, severity: string }
     */
    @PluginMethod
    public void isAggressiveManufacturer(PluginCall call) {
        String manufacturer = Build.MANUFACTURER.toLowerCase();
        boolean aggressive = false;
        String severity = "low";
        
        switch (manufacturer) {
            case "xiaomi":
            case "redmi":
                aggressive = true;
                severity = "critical";
                break;
                
            case "huawei":
            case "honor":
                aggressive = true;
                severity = "critical";
                break;
                
            case "oppo":
            case "realme":
                aggressive = true;
                severity = "high";
                break;
                
            case "vivo":
                aggressive = true;
                severity = "high";
                break;
                
            case "oneplus":
                aggressive = true;
                severity = "medium";
                break;
                
            case "samsung":
                aggressive = true;
                severity = "medium";
                break;
                
            case "asus":
                aggressive = true;
                severity = "medium";
                break;
                
            default:
                aggressive = false;
                severity = "low";
                break;
        }
        
        JSObject result = new JSObject();
        result.put("aggressive", aggressive);
        result.put("manufacturer", manufacturer);
        result.put("severity", severity);
        
        Log.d(TAG, "Aggressive check: " + manufacturer + " - " + severity);
        call.resolve(result);
    }
    
    /**
     * Tüm battery settings sayfalarını aç (fallback)
     * 
     * @param call Capacitor plugin call
     */
    @PluginMethod
    public void openAllBatterySettings(PluginCall call) {
        try {
            Intent intent = new Intent(Settings.ACTION_SETTINGS);
            getActivity().startActivity(intent);
            
            Log.d(TAG, "Generic settings açıldı");
            call.resolve();
            
        } catch (Exception e) {
            Log.e(TAG, "Settings açılamadı: " + e.getMessage());
            call.reject("Settings açılamadı: " + e.getMessage());
        }
    }
}
