package com.mxw01.printpro.printer;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * Bluetooth cihaz adresini kaydetmek için basit plugin
 */
@CapacitorPlugin(name = "BluetoothPrefs")
public class BluetoothPrefsPlugin extends Plugin {

    private static final String TAG = "BluetoothPrefsPlugin";
    private static final String PREFS_NAME = "CapacitorStorage";
    private static final String KEY_DEVICE_ADDRESS = "last_device_address";

    @PluginMethod
    public void saveDeviceAddress(PluginCall call) {
        String address = call.getString("address");
        
        if (address == null || address.isEmpty()) {
            call.reject("Address is required");
            return;
        }
        
        try {
            Context context = getContext();
            SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            prefs.edit().putString(KEY_DEVICE_ADDRESS, address).apply();
            
            Log.d(TAG, "✅ Cihaz adresi kaydedildi: " + address);
            
            JSObject result = new JSObject();
            result.put("success", true);
            result.put("address", address);
            call.resolve(result);
            
        } catch (Exception e) {
            Log.e(TAG, "❌ Kaydetme hatası: " + e.getMessage());
            call.reject("Failed to save address: " + e.getMessage());
        }
    }
    
    @PluginMethod
    public void getDeviceAddress(PluginCall call) {
        try {
            Context context = getContext();
            SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            String address = prefs.getString(KEY_DEVICE_ADDRESS, null);
            
            JSObject result = new JSObject();
            result.put("address", address);
            call.resolve(result);
            
        } catch (Exception e) {
            Log.e(TAG, "❌ Okuma hatası: " + e.getMessage());
            call.reject("Failed to get address: " + e.getMessage());
        }
    }
}
