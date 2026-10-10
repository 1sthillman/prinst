package com.mxw01.printpro;

import android.app.Application;
import com.mxw01.printpro.bluetooth.BluetoothSpeakerManager;

public class MainApplication extends Application {
    
    @Override
    public void onCreate() {
        super.onCreate();
        
        // WebView debugging - ChatBot için (BuildConfig yerine direkt true)
        android.webkit.WebView.setWebContentsDebuggingEnabled(true);
        
        // ✅ Bluetooth Speaker Manager'ı başlat
        BluetoothSpeakerManager.getInstance(this).initialize();
    }
}
