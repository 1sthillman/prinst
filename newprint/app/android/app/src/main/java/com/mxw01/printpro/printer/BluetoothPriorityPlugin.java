package com.mxw01.printpro.printer;

import android.bluetooth.BluetoothGatt;
import android.util.Log;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * Bluetooth Priority Plugin
 * 
 * GATT connection priority yönetimi
 * Yazdırma performansını optimize eder
 * 
 * Priority Seviyeleri:
 * - HIGH: 11.25-15ms interval (yazdırma için ideal)
 * - BALANCED: 30-50ms interval (normal kullanım)
 * - LOW_POWER: 100-125ms interval (pil tasarrufu)
 * 
 * Kullanım:
 * 1. Yazdırma başlamadan önce HIGH
 * 2. Yazdırma bitince BALANCED
 * 
 * @author PrintPro Team
 * @version 1.0
 */
@CapacitorPlugin(name = "BluetoothPriority")
public class BluetoothPriorityPlugin extends Plugin {
    
    private static final String TAG = "BluetoothPriority";
    
    /**
     * Connection priority'yi HIGH'a çek
     * 
     * Yazdırma başlamadan önce çağrılmalı
     * Maksimum hız ve minimum latency sağlar
     * 
     * @param call Capacitor plugin call
     * @return { success: boolean, priority: string }
     */
    @PluginMethod
    public void setHighPriority(PluginCall call) {
        try {
            String deviceId = call.getString("deviceId");
            
            if (deviceId == null || deviceId.isEmpty()) {
                call.reject("Device ID gerekli");
                return;
            }
            
            // BLE Client'tan GATT instance al
            BluetoothGatt gatt = getGattInstance(deviceId);
            
            if (gatt == null) {
                call.reject("GATT instance bulunamadı. Cihaz bağlı mı?");
                return;
            }
            
            // CONNECTION_PRIORITY_HIGH:
            // - Min interval: 11.25ms
            // - Max interval: 15ms
            // - Latency: 0
            // - Timeout: 20s
            boolean success = gatt.requestConnectionPriority(
                BluetoothGatt.CONNECTION_PRIORITY_HIGH
            );
            
            if (success) {
                Log.d(TAG, "✅ Connection priority HIGH set for: " + deviceId);
            } else {
                Log.w(TAG, "⚠️ Connection priority HIGH request failed");
            }
            
            JSObject result = new JSObject();
            result.put("success", success);
            result.put("priority", "HIGH");
            result.put("deviceId", deviceId);
            
            call.resolve(result);
            
        } catch (Exception e) {
            Log.e(TAG, "❌ setHighPriority error: " + e.getMessage());
            call.reject("Priority ayarlama hatası: " + e.getMessage());
        }
    }
    
    /**
     * Connection priority'yi BALANCED'a çek
     * 
     * Yazdırma bitince çağrılmalı
     * Pil tasarrufu sağlar
     * 
     * @param call Capacitor plugin call
     * @return { success: boolean, priority: string }
     */
    @PluginMethod
    public void setBalancedPriority(PluginCall call) {
        try {
            String deviceId = call.getString("deviceId");
            
            if (deviceId == null || deviceId.isEmpty()) {
                call.reject("Device ID gerekli");
                return;
            }
            
            BluetoothGatt gatt = getGattInstance(deviceId);
            
            if (gatt == null) {
                call.reject("GATT instance bulunamadı");
                return;
            }
            
            // CONNECTION_PRIORITY_BALANCED:
            // - Min interval: 30ms
            // - Max interval: 50ms
            // - Latency: 0
            // - Timeout: 20s
            boolean success = gatt.requestConnectionPriority(
                BluetoothGatt.CONNECTION_PRIORITY_BALANCED
            );
            
            if (success) {
                Log.d(TAG, "✅ Connection priority BALANCED set for: " + deviceId);
            } else {
                Log.w(TAG, "⚠️ Connection priority BALANCED request failed");
            }
            
            JSObject result = new JSObject();
            result.put("success", success);
            result.put("priority", "BALANCED");
            result.put("deviceId", deviceId);
            
            call.resolve(result);
            
        } catch (Exception e) {
            Log.e(TAG, "❌ setBalancedPriority error: " + e.getMessage());
            call.reject("Priority ayarlama hatası: " + e.getMessage());
        }
    }
    
    /**
     * Connection priority'yi LOW_POWER'a çek
     * 
     * Maksimum pil tasarrufu için
     * Yazdırma için önerilmez
     * 
     * @param call Capacitor plugin call
     * @return { success: boolean, priority: string }
     */
    @PluginMethod
    public void setLowPowerPriority(PluginCall call) {
        try {
            String deviceId = call.getString("deviceId");
            
            if (deviceId == null || deviceId.isEmpty()) {
                call.reject("Device ID gerekli");
                return;
            }
            
            BluetoothGatt gatt = getGattInstance(deviceId);
            
            if (gatt == null) {
                call.reject("GATT instance bulunamadı");
                return;
            }
            
            // CONNECTION_PRIORITY_LOW_POWER:
            // - Min interval: 100ms
            // - Max interval: 125ms
            // - Latency: 2
            // - Timeout: 20s
            boolean success = gatt.requestConnectionPriority(
                BluetoothGatt.CONNECTION_PRIORITY_LOW_POWER
            );
            
            Log.d(TAG, "Connection priority LOW_POWER set: " + success);
            
            JSObject result = new JSObject();
            result.put("success", success);
            result.put("priority", "LOW_POWER");
            result.put("deviceId", deviceId);
            
            call.resolve(result);
            
        } catch (Exception e) {
            Log.e(TAG, "❌ setLowPowerPriority error: " + e.getMessage());
            call.reject("Priority ayarlama hatası: " + e.getMessage());
        }
    }
    
    /**
     * BLE Client'tan GATT instance al
     * 
     * NOT: Bu fonksiyon @capacitor-community/bluetooth-le plugin'inin
     * internal GATT instance'ına erişmeye çalışır.
     * 
     * Eğer erişilemezse, alternatif yöntem:
     * 1. Custom BLE manager kullan
     * 2. GATT instance'ı global olarak sakla
     * 3. Reflection kullan (önerilmez)
     * 
     * @param deviceId Device ID
     * @return BluetoothGatt instance veya null
     */
    private BluetoothGatt getGattInstance(String deviceId) {
        // TODO: BLE Client'tan GATT instance al
        // Bu kısım @capacitor-community/bluetooth-le plugin'inin
        // implementasyonuna bağlı
        
        // Geçici çözüm: Global GATT map kullan
        // return BluetoothGattManager.getInstance().getGatt(deviceId);
        
        Log.w(TAG, "⚠️ GATT instance retrieval not implemented yet");
        Log.w(TAG, "⚠️ Bu özellik için custom BLE manager gerekli");
        
        return null;
    }
    
    /**
     * MTU (Maximum Transmission Unit) boyutunu artır
     * 
     * Varsayılan: 23 bytes
     * Maksimum: 512 bytes
     * 
     * Daha büyük MTU = Daha hızlı veri transferi
     * 
     * @param call Capacitor plugin call with { deviceId: string, mtu: number }
     * @return { requested: boolean, mtu: number }
     */
    @PluginMethod
    public void requestMtu(PluginCall call) {
        try {
            String deviceId = call.getString("deviceId");
            Integer mtu = call.getInt("mtu", 512); // Default 512
            
            if (deviceId == null || deviceId.isEmpty()) {
                call.reject("Device ID gerekli");
                return;
            }
            
            if (mtu < 23 || mtu > 512) {
                call.reject("MTU 23-512 arasında olmalı");
                return;
            }
            
            BluetoothGatt gatt = getGattInstance(deviceId);
            
            if (gatt == null) {
                call.reject("GATT instance bulunamadı");
                return;
            }
            
            boolean success = gatt.requestMtu(mtu);
            
            Log.d(TAG, "MTU request: " + mtu + " bytes - " + (success ? "Success" : "Failed"));
            
            JSObject result = new JSObject();
            result.put("requested", success);
            result.put("mtu", mtu);
            result.put("deviceId", deviceId);
            
            call.resolve(result);
            
        } catch (Exception e) {
            Log.e(TAG, "❌ requestMtu error: " + e.getMessage());
            call.reject("MTU request hatası: " + e.getMessage());
        }
    }
}
