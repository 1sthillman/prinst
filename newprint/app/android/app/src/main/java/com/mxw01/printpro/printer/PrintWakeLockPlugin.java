package com.mxw01.printpro.printer;

import android.content.Context;
import android.os.PowerManager;
import android.util.Log;

import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * Wake Lock Plugin - Yazdırma sırasında CPU'yu aktif tutar
 * Arkaplanda Bluetooth bağlantısının kesilmesini önler
 */
@CapacitorPlugin(name = "PrintWakeLock")
public class PrintWakeLockPlugin extends Plugin {
    
    private static final String TAG = "PrintWakeLock";
    private PowerManager.WakeLock wakeLock;
    
    /**
     * Wake lock'u aktifleştir
     * Yazdırma başlamadan önce çağrılmalı
     */
    @PluginMethod
    public void acquire(PluginCall call) {
        try {
            // Zaten aktifse önce serbest bırak
            if (wakeLock != null && wakeLock.isHeld()) {
                wakeLock.release();
                Log.d(TAG, "Eski wake lock serbest bırakıldı");
            }
            
            Context context = getContext();
            PowerManager powerManager = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
            
            // PARTIAL_WAKE_LOCK: CPU aktif, ekran kapanabilir
            wakeLock = powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "PrintApp::PrintWakeLock"
            );
            
            // 10 dakika timeout (güvenlik için)
            wakeLock.acquire(10 * 60 * 1000L);
            
            Log.d(TAG, "✅ Wake lock aktifleştirildi");
            call.resolve();
            
        } catch (Exception e) {
            Log.e(TAG, "❌ Wake lock hatası: " + e.getMessage());
            call.reject("Wake lock hatası: " + e.getMessage());
        }
    }
    
    /**
     * Wake lock'u serbest bırak
     * Yazdırma bitince çağrılmalı
     */
    @PluginMethod
    public void release(PluginCall call) {
        try {
            if (wakeLock != null && wakeLock.isHeld()) {
                wakeLock.release();
                wakeLock = null;
                Log.d(TAG, "✅ Wake lock serbest bırakıldı");
            } else {
                Log.d(TAG, "⚠️ Wake lock zaten serbest");
            }
            
            call.resolve();
            
        } catch (Exception e) {
            Log.e(TAG, "❌ Wake lock serbest bırakma hatası: " + e.getMessage());
            call.reject("Wake lock serbest bırakma hatası: " + e.getMessage());
        }
    }
    
    /**
     * FULL Wake lock'u aktifleştir - CPU + Ekran aktif
     * Kilitli ekranda bile çalışır!
     */
    @PluginMethod
    public void acquireFullWakeLock(PluginCall call) {
        try {
            // Zaten aktifse önce serbest bırak
            if (wakeLock != null && wakeLock.isHeld()) {
                wakeLock.release();
                Log.d(TAG, "Eski wake lock serbest bırakıldı");
            }
            
            Context context = getContext();
            PowerManager powerManager = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
            
            // FULL_WAKE_LOCK: CPU + Ekran aktif (kilitli ekranda bile!)
            wakeLock = powerManager.newWakeLock(
                PowerManager.FULL_WAKE_LOCK | 
                PowerManager.ACQUIRE_CAUSES_WAKEUP |
                PowerManager.ON_AFTER_RELEASE,
                "PrintApp::FullWakeLock"
            );
            
            // 10 dakika timeout (güvenlik için)
            wakeLock.acquire(10 * 60 * 1000L);
            
            Log.d(TAG, "✅ FULL Wake lock aktifleştirildi - Ekran açık kalacak");
            call.resolve();
            
        } catch (Exception e) {
            Log.e(TAG, "❌ Full wake lock hatası: " + e.getMessage());
            call.reject("Full wake lock hatası: " + e.getMessage());
        }
    }
    
    /**
     * Wake lock durumunu kontrol et
     */
    @PluginMethod
    public void isHeld(PluginCall call) {
        boolean held = wakeLock != null && wakeLock.isHeld();
        call.resolve(new com.getcapacitor.JSObject().put("held", held));
    }
    
    /**
     * Plugin destroy edildiğinde wake lock'u temizle
     */
    @Override
    protected void handleOnDestroy() {
        if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
            wakeLock = null;
            Log.d(TAG, "🧹 Plugin destroy - wake lock temizlendi");
        }
        super.handleOnDestroy();
    }
}
