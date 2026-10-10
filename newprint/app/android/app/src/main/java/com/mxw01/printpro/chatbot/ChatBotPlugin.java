package com.mxw01.printpro.chatbot;

import android.content.Intent;
import android.util.Log;
import com.getcapacitor.*;
import com.getcapacitor.annotation.CapacitorPlugin;
import org.json.JSONException;

@CapacitorPlugin(name = "ChatBot")
public class ChatBotPlugin extends Plugin {
    
    private static final String TAG = "ChatBotPlugin";
    private ChatBotDatabase database;
    
    @Override
    public void load() {
        super.load();
        database = new ChatBotDatabase(getContext());
        Log.d(TAG, "✓ ChatBot Plugin loaded with database support");
    }
    
    /**
     * YouTube oturum açma sayfasını aç
     */
    @PluginMethod
    public void openLoginPage(PluginCall call) {
        try {
            Intent intent = new Intent(getContext(), com.mxw01.printpro.chatbot.BrowserLoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(intent);
            
            JSObject ret = new JSObject();
            ret.put("success", true);
            call.resolve(ret);
            
            Log.d(TAG, "✅ Oturum açma sayfası açıldı");
            
        } catch (Exception e) {
            Log.e(TAG, "openLoginPage hatası: " + e.getMessage(), e);
            call.reject("Oturum açma sayfası açılamadı: " + e.getMessage());
        }
    }
    
    /**
     * Botu başlat
     * @param botId Bot ID (örn: "bot1", "bot2" ... "bot8")
     * @param botName Bot adı (örn: "St", "Sthillman2" ...)
     * @param videoId YouTube video ID (11 karakter)
     * @param accountId Hesap ID (account_1, account_2, account_3)
     */
    @PluginMethod
    public void startService(PluginCall call) {
        String botId = call.getString("botId", "default");
        String botName = call.getString("botName", "Bot");
        String videoId = call.getString("videoId", "");
        String accountId = call.getString("accountId", botId);
        
        Log.d(TAG, "startService çağrıldı:");
        Log.d(TAG, "  botId: " + botId);
        Log.d(TAG, "  botName: " + botName);
        Log.d(TAG, "  videoId: " + videoId);
        Log.d(TAG, "  accountId: " + accountId);
        
        // Eğer videoId boşsa, SharedPreferences'tan oku
        if (videoId.isEmpty()) {
            videoId = getContext().getSharedPreferences("chatbot_prefs", 0)
                .getString("video_id_" + botId, "");
            Log.d(TAG, "  videoId (SharedPreferences'tan): " + videoId);
        }
        
        if (videoId.isEmpty()) {
            call.reject("Video ID boş olamaz");
            return;
        }
        
        try {
            // ✅ accountId'den sayıyı çıkar (account_1 -> 1, account_5 -> 5)
            int accountNumber = 1;
            try {
                String numStr = accountId.replace("account_", "");
                accountNumber = Integer.parseInt(numStr);
                if (accountNumber < 1 || accountNumber > 10) {
                    call.reject("Hesap numarası 1-10 arasında olmalı");
                    return;
                }
            } catch (Exception e) {
                Log.w(TAG, "accountId parse hatası, varsayılan 1 kullanılıyor: " + e.getMessage());
                accountNumber = 1;
            }
            
            // ✅ Dinamik olarak service class'ını seç
            Class<?> serviceClass;
            switch (accountNumber) {
                case 1: serviceClass = HeadlessWebViewBotAccount1.class; break;
                case 2: serviceClass = HeadlessWebViewBotAccount2.class; break;
                case 3: serviceClass = HeadlessWebViewBotAccount3.class; break;
                case 4: serviceClass = HeadlessWebViewBotAccount4.class; break;
                case 5: serviceClass = HeadlessWebViewBotAccount5.class; break;
                case 6: serviceClass = HeadlessWebViewBotAccount6.class; break;
                case 7: serviceClass = HeadlessWebViewBotAccount7.class; break;
                case 8: serviceClass = HeadlessWebViewBotAccount8.class; break;
                case 9: serviceClass = HeadlessWebViewBotAccount9.class; break;
                case 10: serviceClass = HeadlessWebViewBotAccount10.class; break;
                default:
                    call.reject("Desteklenmeyen hesap numarası: " + accountNumber);
                    return;
            }
            
            // ✅ Her accountId için unique action ile başlat
            Intent intent = new Intent(getContext(), serviceClass);
            intent.setAction(HeadlessWebViewChatBotService.ACTION_START + "_" + accountId);
            intent.putExtra("botId", botId);
            intent.putExtra("botName", botName);
            intent.putExtra("videoId", videoId);
            intent.putExtra("accountId", accountId);
            
            getContext().startForegroundService(intent);
            
            JSObject ret = new JSObject();
            ret.put("success", true);
            ret.put("botId", botId);
            ret.put("accountId", accountId);
            call.resolve(ret);
            
            Log.d(TAG, "✅ Bot başlatıldı (HeadlessWebView): " + botName + " (" + botId + ") - Account: " + accountId);
            
        } catch (Exception e) {
            Log.e(TAG, "startService hatası: " + e.getMessage(), e);
            call.reject("Service başlatma hatası: " + e.getMessage());
        }
    }
    
    /**
     * Botu durdur
     */
    @PluginMethod
    public void stopService(PluginCall call) {
        String botId = call.getString("botId", "default");
        String accountId = call.getString("accountId", botId);
        
        Log.d(TAG, "stopService çağrıldı: " + botId + " (account: " + accountId + ")");
        
        try {
            // ✅ accountId'den sayıyı çıkar
            int accountNumber = 1;
            try {
                String numStr = accountId.replace("account_", "");
                accountNumber = Integer.parseInt(numStr);
                if (accountNumber < 1 || accountNumber > 10) {
                    call.reject("Hesap numarası 1-10 arasında olmalı");
                    return;
                }
            } catch (Exception e) {
                Log.w(TAG, "accountId parse hatası, varsayılan 1 kullanılıyor: " + e.getMessage());
                accountNumber = 1;
            }
            
            // ✅ Dinamik olarak service class'ını seç
            Class<?> serviceClass;
            switch (accountNumber) {
                case 1: serviceClass = HeadlessWebViewBotAccount1.class; break;
                case 2: serviceClass = HeadlessWebViewBotAccount2.class; break;
                case 3: serviceClass = HeadlessWebViewBotAccount3.class; break;
                case 4: serviceClass = HeadlessWebViewBotAccount4.class; break;
                case 5: serviceClass = HeadlessWebViewBotAccount5.class; break;
                case 6: serviceClass = HeadlessWebViewBotAccount6.class; break;
                case 7: serviceClass = HeadlessWebViewBotAccount7.class; break;
                case 8: serviceClass = HeadlessWebViewBotAccount8.class; break;
                case 9: serviceClass = HeadlessWebViewBotAccount9.class; break;
                case 10: serviceClass = HeadlessWebViewBotAccount10.class; break;
                default:
                    call.reject("Desteklenmeyen hesap numarası: " + accountNumber);
                    return;
            }
            
            // ✅ HeadlessWebViewChatBotService'i durdur - unique action ile
            Intent intent = new Intent(getContext(), serviceClass);
            intent.setAction(HeadlessWebViewChatBotService.ACTION_STOP + "_" + accountId);
            intent.putExtra("botId", botId);
            intent.putExtra("accountId", accountId);
            
            getContext().startService(intent);
            
            JSObject ret = new JSObject();
            ret.put("success", true);
            ret.put("botId", botId);
            call.resolve(ret);
            
            Log.d(TAG, "✅ Bot durduruldu: " + botId);
            
        } catch (Exception e) {
            Log.e(TAG, "stopService hatası: " + e.getMessage(), e);
            call.reject("Service durdurma hatası: " + e.getMessage());
        }
    }
    
    /**
     * Tüm botları durdur
     */
    @PluginMethod
    public void stopAllServices(PluginCall call) {
        Log.d(TAG, "stopAllServices çağrıldı");
        
        try {
            Intent intent = new Intent(getContext(), MultiChatBotService.class);
            intent.setAction(MultiChatBotService.ACTION_STOP_ALL);
            
            getContext().startService(intent);
            
            JSObject ret = new JSObject();
            ret.put("success", true);
            call.resolve(ret);
            
            Log.d(TAG, "✅ Tüm botlar durduruldu");
            
        } catch (Exception e) {
            Log.e(TAG, "stopAllServices hatası: " + e.getMessage(), e);
            call.reject("Tüm botları durdurma hatası: " + e.getMessage());
        }
    }
    
    /**
     * Tüm botlara aynı mesajı gönder (broadcast)
     */
    @PluginMethod
    public void sendBroadcastMessage(PluginCall call) {
        String message = call.getString("message", "");
        
        Log.d(TAG, "sendBroadcastMessage çağrıldı: " + message);
        
        if (message.isEmpty()) {
            call.reject("Mesaj boş olamaz");
            return;
        }
        
        try {
            // ✅ Tüm HeadlessWebViewChatBotService'lere broadcast gönder
            Intent broadcastIntent = new Intent("com.mxw01.printpro.SEND_MANUAL_MESSAGE");
            broadcastIntent.putExtra("message", message);
            getContext().sendBroadcast(broadcastIntent);
            
            JSObject ret = new JSObject();
            ret.put("success", true);
            ret.put("message", message);
            call.resolve(ret);
            
            Log.d(TAG, "✅ Broadcast mesaj gönderildi: " + message);
            
        } catch (Exception e) {
            Log.e(TAG, "sendBroadcastMessage hatası: " + e.getMessage(), e);
            call.reject("Broadcast hatası: " + e.getMessage());
        }
    }
    
    /**
     * Video ID kaydet (bot ID'ye göre)
     */
    @PluginMethod
    public void setVideoId(PluginCall call) {
        String botId = call.getString("botId", "default");
        String videoId = call.getString("videoId", "");
        
        if (videoId.isEmpty()) {
            call.reject("Video ID boş olamaz");
            return;
        }
        
        try {
            getContext().getSharedPreferences("chatbot_prefs", 0)
                .edit()
                .putString("video_id_" + botId, videoId)
                .apply();
            
            JSObject ret = new JSObject();
            ret.put("success", true);
            ret.put("botId", botId);
            ret.put("videoId", videoId);
            call.resolve(ret);
            
            Log.d(TAG, "✅ Video ID kaydedildi: " + videoId + " (bot: " + botId + ")");
            
        } catch (Exception e) {
            Log.e(TAG, "setVideoId hatası: " + e.getMessage(), e);
            call.reject("Video ID kaydetme hatası: " + e.getMessage());
        }
    }
    
    /**
     * Cookie'leri kaydet
     */
    @PluginMethod
    public void saveCookies(PluginCall call) {
        String cookies = call.getString("cookies", "");
        
        if (cookies.isEmpty()) {
            call.reject("Cookie'ler boş olamaz");
            return;
        }
        
        try {
            YoutubeCookies yt = YoutubeCookiesKt.parseCookieString(cookies);
            CookieStore store = new CookieStore(new java.io.File(getContext().getFilesDir(), "yt_cookies.json"));
            store.save(yt);
            
            JSObject ret = new JSObject();
            ret.put("success", true);
            ret.put("hasSAPISID", yt.getSapisid() != null && !yt.getSapisid().isEmpty());
            call.resolve(ret);
            
            Log.d(TAG, "✅ Cookie'ler kaydedildi");
            
        } catch (Exception e) {
            Log.e(TAG, "saveCookies hatası: " + e.getMessage(), e);
            call.reject("Cookie kaydetme hatası: " + e.getMessage());
        }
    }
    
    /**
     * Cookie durumunu kontrol et
     */
    @PluginMethod
    public void getCookies(PluginCall call) {
        try {
            CookieStore store = new CookieStore(new java.io.File(getContext().getFilesDir(), "yt_cookies.json"));
            YoutubeCookies cookies = store.load();
            
            JSObject ret = new JSObject();
            ret.put("hasCookies", cookies != null);
            ret.put("isValid", cookies != null && cookies.isValid());
            call.resolve(ret);
            
        } catch (Exception e) {
            Log.e(TAG, "getCookies hatası: " + e.getMessage(), e);
            call.reject("Cookie okuma hatası: " + e.getMessage());
        }
    }
    
    /**
     * Komutları senkronize et (botId'ye göre) - SQLite database kullanır
     */
    @PluginMethod
    public void syncCommands(PluginCall call) {
        String botId = call.getString("botId", "default");
        String commandsJson = call.getString("commands", "{}");
        
        try {
            // ✅ Database'e kaydet
            database.saveCommands(botId, commandsJson);
            
            // ✅ Dosyaya da yaz (backward compatibility)
            java.io.File commandsFile = new java.io.File(getContext().getFilesDir(), "commands_" + botId + ".json");
            java.io.FileWriter writer = new java.io.FileWriter(commandsFile);
            writer.write(commandsJson);
            writer.close();
            
            Log.d(TAG, "✅ Komutlar kaydedildi (DB + File): " + botId);
            
            JSObject ret = new JSObject();
            ret.put("success", true);
            ret.put("botId", botId);
            call.resolve(ret);
            
        } catch (Exception e) {
            Log.e(TAG, "syncCommands hatası: " + e.getMessage(), e);
            call.reject("Komut senkronizasyon hatası: " + e.getMessage());
        }
    }
    
    /**
     * Komutları oku (botId'ye göre) - SQLite database'den okur
     */
    @PluginMethod
    public void getCommands(PluginCall call) {
        String botId = call.getString("botId", "default");
        
        try {
            // ✅ Database'den oku
            String commandsJson = database.getCommands(botId);
            
            JSObject ret = new JSObject();
            ret.put("success", true);
            ret.put("botId", botId);
            ret.put("commands", commandsJson);
            call.resolve(ret);
            
            Log.d(TAG, "✅ Komutlar okundu (DB): " + botId);
            
        } catch (Exception e) {
            Log.e(TAG, "getCommands hatası: " + e.getMessage(), e);
            call.reject("Komut okuma hatası: " + e.getMessage());
        }
    }
    
    /**
     * Zamanlanmış mesajları senkronize et - SQLite database kullanır
     */
    @PluginMethod
    public void syncScheduledMessages(PluginCall call) {
        String botId = call.getString("botId", "default");
        String messagesJson = call.getString("messages", "[]");
        
        try {
            // ✅ Database'e kaydet
            database.saveScheduledMessages(botId, messagesJson);
            
            JSObject ret = new JSObject();
            ret.put("success", true);
            ret.put("botId", botId);
            call.resolve(ret);
            
            Log.d(TAG, "✅ Zamanlanmış mesajlar kaydedildi (DB): " + botId);
            
        } catch (Exception e) {
            Log.e(TAG, "syncScheduledMessages hatası: " + e.getMessage(), e);
            call.reject("Zamanlanmış mesaj senkronizasyon hatası: " + e.getMessage());
        }
    }
    
    /**
     * Zamanlanmış mesajları oku - SQLite database'den okur
     */
    @PluginMethod
    public void getScheduledMessages(PluginCall call) {
        String botId = call.getString("botId", "default");
        
        try {
            // ✅ Database'den oku
            String messagesJson = database.getScheduledMessages(botId);
            
            JSObject ret = new JSObject();
            ret.put("success", true);
            ret.put("botId", botId);
            ret.put("messages", messagesJson);
            call.resolve(ret);
            
            Log.d(TAG, "✅ Zamanlanmış mesajlar okundu (DB): " + botId);
            
        } catch (Exception e) {
            Log.e(TAG, "getScheduledMessages hatası: " + e.getMessage(), e);
            call.reject("Zamanlanmış mesaj okuma hatası: " + e.getMessage());
        }
    }
    
    /**
     * Bağış yanıtlarını senkronize et - SQLite database kullanır
     */
    @PluginMethod
    public void syncDonationResponses(PluginCall call) {
        String botId = call.getString("botId", "default");
        String responsesJson = call.getString("responses", "[]");
        
        try {
            // ✅ Database'e kaydet
            database.saveDonationResponses(botId, responsesJson);
            
            JSObject ret = new JSObject();
            ret.put("success", true);
            ret.put("botId", botId);
            call.resolve(ret);
            
            Log.d(TAG, "✅ Bağış yanıtları kaydedildi (DB): " + botId);
            
        } catch (Exception e) {
            Log.e(TAG, "syncDonationResponses hatası: " + e.getMessage(), e);
            call.reject("Bağış yanıtı senkronizasyon hatası: " + e.getMessage());
        }
    }
    
    /**
     * Bağış yanıtlarını oku - SQLite database'den okur
     */
    @PluginMethod
    public void getDonationResponses(PluginCall call) {
        String botId = call.getString("botId", "default");
        
        try {
            // ✅ Database'den oku
            String responsesJson = database.getDonationResponses(botId);
            
            JSObject ret = new JSObject();
            ret.put("success", true);
            ret.put("botId", botId);
            ret.put("responses", responsesJson);
            call.resolve(ret);
            
            Log.d(TAG, "✅ Bağış yanıtları okundu (DB): " + botId);
            
        } catch (Exception e) {
            Log.e(TAG, "getDonationResponses hatası: " + e.getMessage(), e);
            call.reject("Bağış yanıtı okuma hatası: " + e.getMessage());
        }
    }
    
    /**
     * Video ID oku
     */
    @PluginMethod
    public void getVideoId(PluginCall call) {
        String botId = call.getString("botId", "default");
        
        try {
            String videoId = getContext().getSharedPreferences("chatbot_prefs", 0)
                .getString("video_id_" + botId, "");
            
            JSObject ret = new JSObject();
            ret.put("success", true);
            ret.put("botId", botId);
            ret.put("videoId", videoId);
            call.resolve(ret);
            
        } catch (Exception e) {
            Log.e(TAG, "getVideoId hatası: " + e.getMessage(), e);
            call.reject("Video ID okuma hatası: " + e.getMessage());
        }
    }
    
    /**
     * Service durumunu kontrol et
     */
    @PluginMethod
    public void isServiceRunning(PluginCall call) {
        String botId = call.getString("botId", "default");
        
        try {
            // Service çalışıyor mu kontrol et (basit implementasyon)
            boolean isRunning = false; // TODO: Gerçek kontrol eklenebilir
            
            JSObject ret = new JSObject();
            ret.put("success", true);
            ret.put("botId", botId);
            ret.put("isRunning", isRunning);
            call.resolve(ret);
            
        } catch (Exception e) {
            Log.e(TAG, "isServiceRunning hatası: " + e.getMessage(), e);
            call.reject("Service durum kontrolü hatası: " + e.getMessage());
        }
    }
    
    /**
     * Hesap girişi için AccountLoginActivity'yi aç
     */
    @PluginMethod
    public void loginAccount(PluginCall call) {
        String accountId = call.getString("accountId", "default");
        
        try {
            // ✅ accountId'den sayıyı çıkar, dinamik seç
            int accountNumber = 1;
            try {
                accountNumber = Integer.parseInt(accountId.replace("account_", ""));
                if (accountNumber < 1 || accountNumber > 10) accountNumber = 1;
            } catch (Exception e) {
                accountNumber = 1;
            }
            
            Class<?> activityClass;
            switch (accountNumber) {
                case 1:  activityClass = AccountLoginActivity1.class; break;
                case 2:  activityClass = AccountLoginActivity2.class; break;
                case 3:  activityClass = AccountLoginActivity3.class; break;
                case 4:  activityClass = AccountLoginActivity4.class; break;
                case 5:  activityClass = AccountLoginActivity5.class; break;
                case 6:  activityClass = AccountLoginActivity6.class; break;
                case 7:  activityClass = AccountLoginActivity7.class; break;
                case 8:  activityClass = AccountLoginActivity8.class; break;
                case 9:  activityClass = AccountLoginActivity9.class; break;
                case 10: activityClass = AccountLoginActivity10.class; break;
                default: activityClass = AccountLoginActivity1.class; break;
            }
            
            Intent intent = new Intent(getContext(), activityClass);
            intent.putExtra("accountId", accountId);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(intent);
            
            JSObject ret = new JSObject();
            ret.put("success", true);
            ret.put("accountId", accountId);
            call.resolve(ret);
            
            Log.d(TAG, "✅ Account login activity açıldı: " + accountId + " (Activity" + accountNumber + ")");
            
        } catch (Exception e) {
            Log.e(TAG, "loginAccount hatası: " + e.getMessage(), e);
            call.reject("Account login hatası: " + e.getMessage());
        }
    }
    
    /**
     * Hesabın giriş yapıp yapmadığını kontrol et
     */
    @PluginMethod
    public void isAccountLoggedIn(PluginCall call) {
        String accountId = call.getString("accountId", "default");
        
        try {
            // ✅ MODE_MULTI_PROCESS kullan - process'ler arası paylaşım için
            android.content.SharedPreferences prefs = getContext()
                .getSharedPreferences("chatbot_accounts", android.content.Context.MODE_MULTI_PROCESS);
            
            // ✅ Hem flag hem de cookie varlığını kontrol et
            boolean loggedInFlag = prefs.getBoolean("logged_in_" + accountId, false);
            String cookies = prefs.getString("yt_cookies_" + accountId, null);
            long loginTime = prefs.getLong("login_time_" + accountId, 0);
            
            // ✅ Cookie içinde SSID veya SID varsa gerçekten giriş yapılmış demektir
            boolean hasValidCookie = cookies != null && (
                cookies.contains("SID=") ||
                cookies.contains("SSID=") ||
                cookies.contains("HSID=")
            );
            
            // Cookie varsa VE geçerli YouTube cookie'si içeriyorsa giriş yapılmış sayılır
            boolean loggedIn = loggedInFlag && hasValidCookie;
            
            JSObject ret = new JSObject();
            ret.put("loggedIn", loggedIn);
            ret.put("accountId", accountId);
            ret.put("loginTime", loginTime);
            ret.put("hasCookies", cookies != null && !cookies.isEmpty());
            ret.put("hasValidCookie", hasValidCookie);
            ret.put("cookieLength", cookies != null ? cookies.length() : 0);
            call.resolve(ret);
            
            Log.d(TAG, "Account login durumu: " + accountId + " = " + loggedIn + " (flag=" + loggedInFlag + ", hasValidCookie=" + hasValidCookie + ", cookies=" + (cookies != null ? cookies.length() + " chars" : "null") + ")");
            
        } catch (Exception e) {
            Log.e(TAG, "isAccountLoggedIn hatası: " + e.getMessage(), e);
            call.reject("Account login kontrol hatası: " + e.getMessage());
        }
    }
    
    @PluginMethod
    public void logoutAccount(PluginCall call) {
        String accountId = call.getString("accountId", "default");
        
        try {
            // ✅ MODE_MULTI_PROCESS kullan - SharedPreferences'tan sil
            getContext()
                .getSharedPreferences("chatbot_accounts", android.content.Context.MODE_MULTI_PROCESS)
                .edit()
                .remove("logged_in_" + accountId)
                .remove("login_time_" + accountId)
                .remove("yt_cookies_" + accountId)
                .commit(); // ← apply() yerine commit() - senkron silme!
            
            // ✅ WebView storage dizinini sil
            String suffix = "bot_" + accountId;
            java.io.File dataDir = getContext().getDataDir();
            java.io.File webviewDir = new java.io.File(dataDir, "app_webview_" + suffix);
            
            if (webviewDir.exists()) {
                deleteRecursive(webviewDir);
                Log.d(TAG, "✓ WebView storage silindi: " + webviewDir.getPath());
            }
            
            JSObject ret = new JSObject();
            ret.put("success", true);
            call.resolve(ret);
            
            Log.d(TAG, "✅ Hesap çıkışı yapıldı: " + accountId);
            
        } catch (Exception e) {
            Log.e(TAG, "logoutAccount hatası: " + e.getMessage(), e);
            call.reject("Çıkış hatası: " + e.getMessage());
        }
    }
    
    private void deleteRecursive(java.io.File file) {
        if (file.isDirectory()) {
            java.io.File[] children = file.listFiles();
            if (children != null) {
                for (java.io.File child : children) {
                    deleteRecursive(child);
                }
            }
        }
        file.delete();
    }
    
    // ==================== ACCOUNT MANAGEMENT ====================
    
    @PluginMethod
    public void getAccounts(PluginCall call) {
        try {
            String accountsJson = database.getAccounts();
            JSObject ret = new JSObject();
            ret.put("accounts", accountsJson);
            call.resolve(ret);
            Log.d(TAG, "✓ Accounts retrieved");
        } catch (Exception e) {
            Log.e(TAG, "getAccounts error: " + e.getMessage(), e);
            call.reject("Failed to get accounts: " + e.getMessage());
        }
    }
    
    @PluginMethod
    public void addAccount(PluginCall call) {
        try {
            String accountName = call.getString("name", "Yeni Hesap");
            int nextNum = database.getNextAccountNumber();
            String accountId = "account_" + nextNum;
            
            database.saveAccount(accountId, accountName, nextNum);
            
            JSObject ret = new JSObject();
            ret.put("success", true);
            ret.put("accountId", accountId);
            ret.put("accountName", accountName);
            call.resolve(ret);
            
            Log.d(TAG, "✓ Account added: " + accountId + " - " + accountName);
        } catch (Exception e) {
            Log.e(TAG, "addAccount error: " + e.getMessage(), e);
            call.reject("Failed to add account: " + e.getMessage());
        }
    }
    
    @PluginMethod
    public void removeAccount(PluginCall call) {
        try {
            String accountId = call.getString("accountId");
            if (accountId == null) {
                call.reject("accountId is required");
                return;
            }
            
            database.deleteAccount(accountId);
            
            JSObject ret = new JSObject();
            ret.put("success", true);
            call.resolve(ret);
            
            Log.d(TAG, "✓ Account removed: " + accountId);
        } catch (Exception e) {
            Log.e(TAG, "removeAccount error: " + e.getMessage(), e);
            call.reject("Failed to remove account: " + e.getMessage());
        }
    }

}
