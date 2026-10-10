package com.mxw01.printpro.voicemorph;

import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;

import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;

@CapacitorPlugin(
    name = "VoiceMorph",
    permissions = {
        @Permission(strings = {Manifest.permission.RECORD_AUDIO}, alias = "microphone")
    }
)
public class VoiceMorphPlugin extends Plugin {
    private static final String TAG = "VoiceMorphPlugin";
    
    private VoiceChangerService service;
    private boolean bound = false;
    private Handler handler = new Handler(Looper.getMainLooper());
    private Runnable levelUpdateRunnable;

    private final ServiceConnection connection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            VoiceChangerService.LocalBinder localBinder = (VoiceChangerService.LocalBinder) binder;
            service = localBinder.getService();
            bound = true;
            Log.i(TAG, "Service connected");
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            service = null;
            bound = false;
            Log.i(TAG, "Service disconnected");
        }
    };

    @Override
    public void load() {
        super.load();
        // ✅ OTOMATİK BAŞLATMA KALDIRILDI
        // Servis sadece kullanıcı "Başlat" butonuna bastığında başlayacak
        // bindService(); // KALDIRILDI
        startLevelUpdates();
    }

    @Override
    protected void handleOnDestroy() {
        stopLevelUpdates();
        unbindService();
        super.handleOnDestroy();
    }

    @PluginMethod
    public void startProcessing(PluginCall call) {
        String effectId = call.getString("initialEffect", "robot");
        
        try {
            // ✅ SERVİS DURDURULMUŞSA YENİDEN BAŞLAT
            if (service == null || !bound) {
                bindService();
                // Servise bağlanması için kısa bir süre bekle
                Thread.sleep(500);
            }
            
            ProPreset preset = ProPresets.INSTANCE.findById(effectId);
            if (preset == null) {
                preset = ProPresets.INSTANCE.getALL().get(0);
            }
            
            boolean success = service != null && service.startProcessing(preset);
            if (success) {
                JSObject result = new JSObject();
                result.put("success", true);
                result.put("message", "Voice processing started");
                call.resolve(result);
            } else {
                JSObject result = new JSObject();
                result.put("success", false);
                result.put("message", "Failed to start voice processing");
                call.resolve(result);
            }
        } catch (Exception e) {
            Log.e(TAG, "startProcessing error: " + e.getMessage());
            JSObject result = new JSObject();
            result.put("success", false);
            result.put("message", "Start error: " + e.getMessage());
            call.resolve(result);
        }
    }

    @PluginMethod
    public void stopProcessing(PluginCall call) {
        try {
            if (service != null) {
                service.stopProcessing();
            }
            
            // ✅ SERVİSİ TAMAMEN DURDUR VE BİLDİRİMİ KALDIR
            Context context = getContext();
            Intent intent = new Intent(context, VoiceChangerService.class);
            context.stopService(intent);
            
            // Bağlantıyı kes
            if (bound) {
                context.unbindService(connection);
                bound = false;
            }
            
            // Servisi null yap
            service = null;
            
            Log.i(TAG, "Service stopped and notification removed");
            
            JSObject result = new JSObject();
            result.put("success", true);
            call.resolve(result);
        } catch (Exception e) {
            Log.e(TAG, "stopProcessing error: " + e.getMessage());
            JSObject result = new JSObject();
            result.put("success", false);
            call.resolve(result);
        }
    }

    @PluginMethod
    public void setEffect(PluginCall call) {
        String effectId = call.getString("effectId");
        if (effectId == null) {
            JSObject result = new JSObject();
            result.put("success", false);
            call.resolve(result);
            return;
        }

        try {
            ProPreset preset = ProPresets.INSTANCE.findById(effectId);
            if (preset != null && service != null) {
                service.applyPreset(preset);
                JSObject result = new JSObject();
                result.put("success", true);
                call.resolve(result);
            } else {
                JSObject result = new JSObject();
                result.put("success", false);
                call.resolve(result);
            }
        } catch (Exception e) {
            Log.e(TAG, "setEffect error: " + e.getMessage());
            JSObject result = new JSObject();
            result.put("success", false);
            call.resolve(result);
        }
    }

    @PluginMethod
    public void updateParam(PluginCall call) {
        String key = call.getString("key");
        Float value = call.getFloat("value");
        
        if (key == null || value == null) {
            JSObject result = new JSObject();
            result.put("success", false);
            call.resolve(result);
            return;
        }

        try {
            if (service != null) {
                service.updateParam(key, value);
            }
            JSObject result = new JSObject();
            result.put("success", true);
            call.resolve(result);
        } catch (Exception e) {
            Log.e(TAG, "updateParam error: " + e.getMessage());
            JSObject result = new JSObject();
            result.put("success", false);
            call.resolve(result);
        }
    }

    @PluginMethod
    public void getInputLevel(PluginCall call) {
        try {
            float level = service != null ? service.getInputLevel() : 0f;
            JSObject result = new JSObject();
            result.put("level", level);
            call.resolve(result);
        } catch (Exception e) {
            Log.e(TAG, "getInputLevel error: " + e.getMessage());
            JSObject result = new JSObject();
            result.put("level", 0);
            call.resolve(result);
        }
    }

    @PluginMethod
    public void getOutputLevel(PluginCall call) {
        try {
            float level = service != null ? service.getOutputLevel() : 0f;
            JSObject result = new JSObject();
            result.put("level", level);
            call.resolve(result);
        } catch (Exception e) {
            Log.e(TAG, "getOutputLevel error: " + e.getMessage());
            JSObject result = new JSObject();
            result.put("level", 0);
            call.resolve(result);
        }
    }

    @PluginMethod
    public void requestPermission(PluginCall call) {
        if (getPermissionState("microphone") != PermissionState.GRANTED) {
            requestPermissionForAlias("microphone", call, "permissionCallback");
        } else {
            JSObject result = new JSObject();
            result.put("granted", true);
            call.resolve(result);
        }
    }

    @PermissionCallback
    private void permissionCallback(PluginCall call) {
        JSObject result = new JSObject();
        result.put("granted", getPermissionState("microphone") == PermissionState.GRANTED);
        call.resolve(result);
    }

    @PluginMethod
    public void getPresets(PluginCall call) {
        try {
            JSArray presets = new JSArray();
            for (ProPreset preset : ProPresets.INSTANCE.getALL()) {
                JSObject obj = new JSObject();
                obj.put("id", preset.getId());
                obj.put("name", preset.getName());
                obj.put("category", preset.getCategory());
                obj.put("description", preset.getDescription());
                obj.put("accentHex", preset.getAccentHex());
                presets.put(obj);
            }
            
            JSObject result = new JSObject();
            result.put("presets", presets);
            call.resolve(result);
        } catch (Exception e) {
            Log.e(TAG, "getPresets error: " + e.getMessage());
            JSObject result = new JSObject();
            result.put("success", false);
            call.resolve(result);
        }
    }

    @PluginMethod
    public void isActive(PluginCall call) {
        try {
            boolean active = service != null && service.isActive();
            JSObject result = new JSObject();
            result.put("active", active);
            call.resolve(result);
        } catch (Exception e) {
            Log.e(TAG, "isActive error: " + e.getMessage());
            JSObject result = new JSObject();
            result.put("active", false);
            call.resolve(result);
        }
    }

    private void bindService() {
        try {
            Context context = getContext();
            Intent intent = new Intent(context, VoiceChangerService.class);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent);
            } else {
                context.startService(intent);
            }
            context.bindService(intent, connection, Context.BIND_AUTO_CREATE);
        } catch (Exception e) {
            Log.e(TAG, "bindService error: " + e.getMessage());
        }
    }

    private void unbindService() {
        try {
            if (bound) {
                getContext().unbindService(connection);
                bound = false;
            }
        } catch (Exception e) {
            Log.e(TAG, "unbindService error: " + e.getMessage());
        }
    }

    private void startLevelUpdates() {
        levelUpdateRunnable = new Runnable() {
            @Override
            public void run() {
                try {
                    if (service != null) {
                        float inputLevel = service.getInputLevel();
                        float outputLevel = service.getOutputLevel();

                        JSObject data = new JSObject();
                        data.put("input", inputLevel);
                        data.put("output", outputLevel);
                        notifyListeners("audioLevels", data);
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Level update error: " + e.getMessage());
                }
                handler.postDelayed(this, 100); // 10 Hz
            }
        };
        handler.post(levelUpdateRunnable);
    }

    private void stopLevelUpdates() {
        if (levelUpdateRunnable != null) {
            handler.removeCallbacks(levelUpdateRunnable);
            levelUpdateRunnable = null;
        }
    }
}
