package com.mxw01.printpro;

import android.content.Intent;
import android.os.Bundle;
import com.getcapacitor.BridgeActivity;
import com.mxw01.printpro.printer.FirebaseListenerPlugin;
import com.mxw01.printpro.printer.PowerfulServicePlugin;
import com.mxw01.printpro.printer.BluetoothPrefsPlugin;
import com.mxw01.printpro.printer.PrintWakeLockPlugin;
import com.mxw01.printpro.printer.BatteryOptimizationPlugin;
import com.mxw01.printpro.printer.ManufacturerSettingsPlugin;
import com.mxw01.printpro.printer.BluetoothPriorityPlugin;
import com.mxw01.printpro.printer.NetworkKeepAlivePlugin;
import com.mxw01.printpro.printer.NativeBLEPlugin;
import com.mxw01.printpro.printer.PowerfulBackgroundService;
import com.mxw01.printpro.youtube.YouTubeMonitorPlugin;
import com.mxw01.printpro.sound.SoundPickerPlugin;
import com.mxw01.printpro.chatbot.ChatBotPlugin;
import com.mxw01.printpro.voicemorph.VoiceMorphPlugin;
import java.util.ArrayList;

public class MainActivity extends BridgeActivity {
    
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(FirebaseListenerPlugin.class);
        registerPlugin(PowerfulServicePlugin.class);
        registerPlugin(BluetoothPrefsPlugin.class);
        registerPlugin(PrintWakeLockPlugin.class);
        registerPlugin(BatteryOptimizationPlugin.class);
        registerPlugin(ManufacturerSettingsPlugin.class);
        registerPlugin(BluetoothPriorityPlugin.class);
        registerPlugin(NetworkKeepAlivePlugin.class);
        registerPlugin(NativeBLEPlugin.class);
        registerPlugin(YouTubeMonitorPlugin.class);
        registerPlugin(SoundPickerPlugin.class);
        registerPlugin(ChatBotPlugin.class);
        registerPlugin(VoiceMorphPlugin.class);
        super.onCreate(savedInstanceState);
    }
    
    @Override
    public void onDestroy() {
        super.onDestroy();
        
        // ✅ UYGULAMA KAPATILDIĞINDA ARKAPLAN SERVİSİNİ DURDUR
        // Bu sayede pil tasarrufu sağlanır
        if (isFinishing()) {
            android.util.Log.d("MainActivity", "🛑 Uygulama kapatılıyor, arkaplan servisi durduruluyor...");
            Intent stopIntent = new Intent(this, PowerfulBackgroundService.class);
            stopIntent.setAction(PowerfulBackgroundService.ACTION_STOP);
            startService(stopIntent);
        }
    }
}
