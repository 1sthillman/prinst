package com.mxw01.printpro.youtube;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.google.firebase.auth.FirebaseAuth;

@CapacitorPlugin(name = "YouTubeMonitor")
public class YouTubeMonitorPlugin extends Plugin {

    private BroadcastReceiver statusReceiver;
    private BroadcastReceiver superChatReceiver;
    private BroadcastReceiver normalChatReceiver;
    private BroadcastReceiver errorReceiver;

    @Override
    public void load() {
        super.load();
        registerReceivers();
    }

    @Override
    protected void handleOnDestroy() {
        unregisterReceivers();
        super.handleOnDestroy();
    }

    @PluginMethod
    public void startMonitoring(PluginCall call) {
        String url = call.getString("url");
        if (url == null || url.isEmpty()) {
            call.reject("URL gerekli");
            return;
        }

        // Kullanıcı ID'si opsiyonel - giriş yapmadan da çalışabilir
        String userId = FirebaseAuth.getInstance().getCurrentUser() != null
                ? FirebaseAuth.getInstance().getCurrentUser().getUid()
                : null;

        Intent intent = new Intent(getContext(), YouTubeLiveMonitorService.class);
        intent.setAction(YouTubeLiveMonitorService.ACTION_START);
        intent.putExtra(YouTubeLiveMonitorService.EXTRA_URL, url);
        if (userId != null) {
            intent.putExtra(YouTubeLiveMonitorService.EXTRA_USER_ID, userId);
        }

        getContext().startForegroundService(intent);

        JSObject ret = new JSObject();
        ret.put("success", true);
        ret.put("message", "YouTube izleyici başlatıldı");
        call.resolve(ret);
    }

    @PluginMethod
    public void stopMonitoring(PluginCall call) {
        Intent intent = new Intent(getContext(), YouTubeLiveMonitorService.class);
        intent.setAction(YouTubeLiveMonitorService.ACTION_STOP);
        getContext().startService(intent);

        JSObject ret = new JSObject();
        ret.put("success", true);
        ret.put("message", "YouTube izleyici durduruldu");
        call.resolve(ret);
    }

    private void registerReceivers() {
        Context context = getContext();

        // Status receiver
        statusReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                String status = intent.getStringExtra("status");
                JSObject data = new JSObject();
                data.put("status", status);
                notifyListeners("youtubeStatus", data);
            }
        };
        context.registerReceiver(statusReceiver,
                new IntentFilter(YouTubeLiveMonitorService.BROADCAST_STATUS));

        // SuperChat receiver
        superChatReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                JSObject data = new JSObject();
                data.put("authorName", intent.getStringExtra("author_name"));
                data.put("amountTL", intent.getDoubleExtra("amount_tl", 0.0));
                data.put("amountDisplay", intent.getStringExtra("amount_display"));
                data.put("message", intent.getStringExtra("message"));
                data.put("totalToday", intent.getDoubleExtra("total_today", 0.0));
                data.put("countToday", intent.getIntExtra("count_today", 0));
                data.put("newBalance", intent.getDoubleExtra("new_balance", 0.0));
                notifyListeners("youtubeSuperChat", data);
            }
        };
        context.registerReceiver(superChatReceiver,
                new IntentFilter(YouTubeLiveMonitorService.BROADCAST_SUPERCHAT));

        // Normal Chat receiver
        normalChatReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                JSObject data = new JSObject();
                data.put("id", intent.getStringExtra("id"));
                data.put("authorName", intent.getStringExtra("author_name"));
                data.put("authorChannelId", intent.getStringExtra("author_channel_id"));
                data.put("message", intent.getStringExtra("message"));
                data.put("avatarUrl", intent.getStringExtra("avatar_url"));
                data.put("timestamp", intent.getStringExtra("timestamp"));
                notifyListeners("youtubeNormalChat", data);
            }
        };
        context.registerReceiver(normalChatReceiver,
                new IntentFilter(YouTubeLiveMonitorService.BROADCAST_NORMALCHAT));

        // Error receiver
        errorReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                String error = intent.getStringExtra("error");
                JSObject data = new JSObject();
                data.put("error", error);
                notifyListeners("youtubeError", data);
            }
        };
        context.registerReceiver(errorReceiver,
                new IntentFilter(YouTubeLiveMonitorService.BROADCAST_ERROR));
    }

    private void unregisterReceivers() {
        Context context = getContext();
        if (statusReceiver != null) {
            context.unregisterReceiver(statusReceiver);
        }
        if (superChatReceiver != null) {
            context.unregisterReceiver(superChatReceiver);
        }
        if (normalChatReceiver != null) {
            context.unregisterReceiver(normalChatReceiver);
        }
        if (errorReceiver != null) {
            context.unregisterReceiver(errorReceiver);
        }
    }
}
