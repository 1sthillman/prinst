package com.mxw01.printpro.printer;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanResult;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.core.app.ActivityCompat;

import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Native BLE Plugin - Kotlin BLE engine'i React'ten kontrol etmek için
 */
@CapacitorPlugin(name = "NativeBLE")
public class NativeBLEPlugin extends Plugin {
    
    private static final String TAG = "NativeBLEPlugin";
    private static NativeBLEPrintEngine bleEngine;
    
    // BLE Scanner
    private BluetoothLeScanner bleScanner;
    private Map<String, BluetoothDevice> discoveredDevices = new HashMap<>();
    private Handler scanHandler = new Handler(Looper.getMainLooper());
    private boolean isScanning = false;
    
    @Override
    public void load() {
        super.load();
        if (bleEngine == null) {
            bleEngine = new NativeBLEPrintEngine(getContext());
            bleEngine.initialize();
            Log.d(TAG, "✅ Native BLE Engine başlatıldı");
        }
        
        // BLE Scanner başlat
        BluetoothManager bluetoothManager = (BluetoothManager) getContext().getSystemService(Context.BLUETOOTH_SERVICE);
        if (bluetoothManager != null) {
            BluetoothAdapter bluetoothAdapter = bluetoothManager.getAdapter();
            if (bluetoothAdapter != null) {
                bleScanner = bluetoothAdapter.getBluetoothLeScanner();
                Log.d(TAG, "✅ BLE Scanner hazır");
            }
        }
    }
    
    /**
     * Yazıcıya BLE ile bağlan
     */
    @PluginMethod
    public void connect(PluginCall call) {
        String deviceAddress = call.getString("deviceAddress");
        
        if (deviceAddress == null || deviceAddress.isEmpty()) {
            call.reject("Device address gerekli");
            return;
        }
        
        Log.d(TAG, "🔌 Bağlanılıyor: " + deviceAddress);
        
        // Coroutine'i thread'de çalıştır
        new Thread(() -> {
            try {
                // Kotlin suspend fonksiyonunu çağır
                kotlinx.coroutines.BuildersKt.runBlocking(
                    kotlinx.coroutines.Dispatchers.getIO(),
                    (scope, continuation) -> bleEngine.connect(deviceAddress, continuation)
                );
                
                JSObject result = new JSObject();
                result.put("success", true);
                result.put("deviceAddress", deviceAddress);
                call.resolve(result);
                
            } catch (Exception e) {
                Log.e(TAG, "❌ Bağlantı hatası: " + e.getMessage());
                call.reject("Bağlantı hatası: " + e.getMessage());
            }
        }).start();
    }
    
    /**
     * Bağlantıyı kes
     */
    @PluginMethod
    public void disconnect(PluginCall call) {
        try {
            bleEngine.disconnect();
            Log.d(TAG, "✅ Bağlantı kesildi");
            
            JSObject result = new JSObject();
            result.put("success", true);
            call.resolve(result);
            
        } catch (Exception e) {
            Log.e(TAG, "❌ Disconnect hatası: " + e.getMessage());
            call.reject("Disconnect hatası: " + e.getMessage());
        }
    }
    
    /**
     * Bağlantı durumunu kontrol et
     */
    @PluginMethod
    public void isConnected(PluginCall call) {
        boolean connected = bleEngine.isConnected();
        
        JSObject result = new JSObject();
        result.put("connected", connected);
        call.resolve(result);
    }
    
    /**
     * Test yazdırma - ORTA UZUNLUKTA TEST İÇERİĞİ
     */
    @PluginMethod
    public void printTest(PluginCall call) {
        new Thread(() -> {
            try {
                // ✅ ORTA UZUNLUKTA TEST İÇERİĞİ - Makul bir test
                StringBuilder testContent = new StringBuilder();
                
                testContent.append("═══════════════════════════════════════\n");
                testContent.append("    UZUN İÇERİK YAZDIRMA TESTİ\n");
                testContent.append("═══════════════════════════════════════\n\n");
                
                testContent.append("Bu test, yazıcının orta uzunlukta\n");
                testContent.append("içerikleri yazdırıp yazdıramadığını\n");
                testContent.append("kontrol eder.\n\n");
                
                testContent.append("───────────────────────────────────────\n\n");
                
                // 15 blok x 5 satır = 75 satır içerik
                for (int i = 1; i <= 15; i++) {
                    testContent.append(String.format("Blok %02d:\n", i));
                    testContent.append("Bu orta uzunlukta bir test içeriğidir.\n");
                    testContent.append("Yazıcının buffer'ını test ediyoruz.\n");
                    testContent.append("Bluetooth bağlantısı stabil kalmalı.\n\n");
                }
                
                testContent.append("───────────────────────────────────────\n\n");
                
                testContent.append("Eğer bu satırı görüyorsanız,\n");
                testContent.append("yazıcı BAŞARIYLA tüm içeriği\n");
                testContent.append("yazdırdı!\n\n");
                
                testContent.append("✅ TEST TAMAMLANDI\n");
                testContent.append("Toplam ~80 satır yazdırıldı\n\n");
                
                testContent.append("═══════════════════════════════════════\n");
                
                Log.d(TAG, "🧪 Test içeriği yazdırılıyor: " + testContent.length() + " karakter");
                
                kotlinx.coroutines.BuildersKt.runBlocking(
                    kotlinx.coroutines.Dispatchers.getIO(),
                    (scope, continuation) -> bleEngine.printText(testContent.toString(), continuation)
                );
                
                JSObject result = new JSObject();
                result.put("success", true);
                call.resolve(result);
                
            } catch (Exception e) {
                Log.e(TAG, "❌ Test yazdırma hatası: " + e.getMessage());
                call.reject("Test yazdırma hatası: " + e.getMessage());
            }
        }).start();
    }
    
    /**
     * Görsel yazdırma - AYARLARLA!
     */
    @PluginMethod
    public void printImage(PluginCall call) {
        String base64Image = call.getString("base64Image");
        Integer intensity = call.getInt("intensity", 112);
        Integer rowDelayMs = call.getInt("rowDelayMs", 0);
        Integer chunkDelayMs = call.getInt("chunkDelayMs", 30);
        Boolean skipDithering = call.getBoolean("skipDithering", false);  // ✅ YENİ PARAMETRE
        
        if (base64Image == null || base64Image.isEmpty()) {
            call.reject("base64Image gerekli");
            return;
        }
        
        Log.d(TAG, "🖼️ Görsel yazdırılıyor");
        Log.d(TAG, "  intensity: " + intensity);
        Log.d(TAG, "  rowDelayMs: " + rowDelayMs);
        Log.d(TAG, "  chunkDelayMs: " + chunkDelayMs);
        Log.d(TAG, "  skipDithering: " + skipDithering);
        
        new Thread(() -> {
            try {
                kotlinx.coroutines.BuildersKt.runBlocking(
                    kotlinx.coroutines.Dispatchers.getIO(),
                    (scope, continuation) -> bleEngine.printImage(base64Image, intensity, rowDelayMs, chunkDelayMs, skipDithering, continuation)
                );
                
                JSObject result = new JSObject();
                result.put("success", true);
                call.resolve(result);
                
            } catch (Exception e) {
                Log.e(TAG, "❌ Görsel yazdırma hatası: " + e.getMessage());
                call.reject("Görsel yazdırma hatası: " + e.getMessage());
            }
        }).start();
    }
    
    /**
     * BLE cihazlarını tara (MXW01 yazıcıları)
     */
    @PluginMethod
    public void scanDevices(PluginCall call) {
        if (bleScanner == null) {
            call.reject("BLE Scanner başlatılamadı");
            return;
        }
        
        // İzin kontrolü
        if (ActivityCompat.checkSelfPermission(getContext(), Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
            call.reject("BLUETOOTH_SCAN izni gerekli");
            return;
        }
        
        if (isScanning) {
            call.reject("Tarama zaten devam ediyor");
            return;
        }
        
        Log.d(TAG, "🔍 BLE tarama başlatılıyor...");
        
        discoveredDevices.clear();
        isScanning = true;
        
        ScanCallback scanCallback = new ScanCallback() {
            @Override
            public void onScanResult(int callbackType, ScanResult result) {
                BluetoothDevice device = result.getDevice();
                String deviceName = device.getName();
                String deviceAddress = device.getAddress();
                
                // Sadece MXW01 yazıcıları
                if (deviceName != null && deviceName.startsWith("MXW01")) {
                    if (!discoveredDevices.containsKey(deviceAddress)) {
                        discoveredDevices.put(deviceAddress, device);
                        Log.d(TAG, "📱 Cihaz bulundu: " + deviceName + " (" + deviceAddress + ")");
                    }
                }
            }
            
            @Override
            public void onScanFailed(int errorCode) {
                Log.e(TAG, "❌ Tarama hatası: " + errorCode);
                isScanning = false;
            }
        };
        
        // Taramayı başlat
        bleScanner.startScan(scanCallback);
        
        // 10 saniye sonra durdur
        scanHandler.postDelayed(() -> {
            if (ActivityCompat.checkSelfPermission(getContext(), Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED) {
                bleScanner.stopScan(scanCallback);
                isScanning = false;
                
                Log.d(TAG, "✅ Tarama tamamlandı, " + discoveredDevices.size() + " cihaz bulundu");
                
                // Sonuçları döndür
                JSArray devicesArray = new JSArray();
                for (Map.Entry<String, BluetoothDevice> entry : discoveredDevices.entrySet()) {
                    JSObject deviceObj = new JSObject();
                    deviceObj.put("deviceId", entry.getKey());
                    deviceObj.put("name", entry.getValue().getName());
                    devicesArray.put(deviceObj);
                }
                
                JSObject result = new JSObject();
                result.put("devices", devicesArray);
                call.resolve(result);
            }
        }, 10000);
    }
    
    /**
     * Taramayı durdur
     */
    @PluginMethod
    public void stopScan(PluginCall call) {
        if (!isScanning) {
            call.resolve();
            return;
        }
        
        if (ActivityCompat.checkSelfPermission(getContext(), Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED) {
            if (bleScanner != null) {
                // Callback'i durdur (handler'daki timeout'u iptal et)
                scanHandler.removeCallbacksAndMessages(null);
                isScanning = false;
                Log.d(TAG, "🛑 Tarama durduruldu");
            }
        }
        
        call.resolve();
    }
}
