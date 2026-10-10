package com.printerapp;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import com.facebook.react.bridge.ReactApplicationContext;
import com.facebook.react.bridge.ReactContextBaseJavaModule;
import com.facebook.react.bridge.ReactMethod;
import com.facebook.react.modules.core.DeviceEventManagerModule;

/**
 * React Native ↔ Native köprüsü.
 * JS tarafı bu modül üzerinden native servisi kontrol eder.
 */
public class PrinterServiceBridge extends ReactContextBaseJavaModule {
    private static final String TAG = "PrinterServiceBridge";
    private static ReactApplicationContext reactContext;

    public PrinterServiceBridge(ReactApplicationContext context) {
        super(context);
        reactContext = context;
    }

    @Override
    public String getName() {
        return "PrinterServiceBridge";
    }

    /**
     * WorkManager bu metodu çağırarak JS tarafını uyarır
     */
    public static void restartIfDead(Context context) {
        if (reactContext != null) {
            // JS tarafına event gönder
            sendEventToJS("RESTART_SERVICE", "WorkManager tarafından tetiklendi");
        }
    }

    /**
     * JS tarafından çağrılır - "ben hazırım" sinyali
     */
    @ReactMethod
    public void serviceReady() {
        Log.d(TAG, "JS tarafı hazır, WorkManager planlanıyor...");
        PrinterWorkManager.schedulePeriodicWatch(reactContext);
    }

    /**
     * JS tarafına olay gönder
     */
    public static void sendEventToJS(String eventName, String data) {
        if (reactContext != null && reactContext.hasActiveCatalystInstance()) {
            reactContext
                    .getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter.class)
                    .emit(eventName, data);
        }
    }
}
