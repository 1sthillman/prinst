package com.mxw01.printpro.printer;

import android.content.Context;
import android.net.wifi.WifiManager;
import android.util.Log;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * Network Keep Alive Plugin - WiFi bağlantısını aktif tutar
 * Bluetooth stabilitesine dolaylı olarak yardımcı olur
 */
@CapacitorPlugin(name = "NetworkKeepAlive")
public class NetworkKeepAlivePlugin extends Plugin {
    
    private static final String TAG = "NetworkKeepAlive";
    private WifiManager.WifiLock wifiLock;
    
    /**
     * WiFi lock'u aktifleştir
     * Yazdırma başlamadan önce çağrılmalı
     */
    @PluginMethod
    public void acquireWifiLock(PluginCall call) {
        try {
            Context context = getContext();
            WifiManager wifiManager = (WifiManager) context.getApplicationContext()
                .getSystemService(Context.WIFI_SERVICE);
            
            if (wifiLock == null) {
                // WIFI_MODE_FULL_HIGH_PERF: Maksimum performans
                wifiLock = wifiManager.createWifiLock(
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF,
                    "PrintApp::WifiLock"
                );
            }
            
            if (!wifiLock.isHeld()) {
                wifiLock.acquire();
                Log.d(TAG, "✅ WiFi lock aktifleştirildi");
            } else {
                Log.d(TAG, "⚠️ WiFi lock zaten aktif");
            }
            
            call.resolve();
            
        } catch (Exception e) {
            Log.e(TAG, "❌ WiFi lock hatası: " + e.getMessage());
            call.reject("WiFi lock hatası: " + e.getMessage());
        }
    }
    
    /**
     * WiFi lock'u serbest bırak
     * Yazdırma bitince çağrılmalı
     */
    @PluginMethod
    public void releaseWifiLock(PluginCall call) {
        try {
            if (wifiLock != null && wifiLock.isHeld()) {
                wifiLock.release();
                Log.d(TAG, "✅ WiFi lock serbest bırakıldı");
            } else {
                Log.d(TAG, "⚠️ WiFi lock zaten serbest");
            }
            
            call.resolve();
            
        } catch (Exception e) {
            Log.e(TAG, "❌ WiFi lock serbest bırakma hatası: " + e.getMessage());
            call.reject("WiFi lock serbest bırakma hatası: " + e.getMessage());
        }
    }
    
    /**
     * WiFi lock durumunu kontrol et
     */
    @PluginMethod
    public void isHeld(PluginCall call) {
        boolean held = wifiLock != null && wifiLock.isHeld();
        JSObject result = new JSObject();
        result.put("held", held);
        call.resolve(result);
    }
    
    /**
     * Plugin destroy edildiğinde WiFi lock'u temizle
     */
    @Override
    protected void handleOnDestroy() {
        if (wifiLock != null && wifiLock.isHeld()) {
            wifiLock.release();
            wifiLock = null;
            Log.d(TAG, "🧹 Plugin destroy - WiFi lock temizlendi");
        }
        super.handleOnDestroy();
    }
}
