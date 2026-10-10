Projeyi detaylıca inceledim. Çok önemli bir noktaya parmak bastın. Şu an mevcut sistemin mimarisini anlayıp, çoklu bot + çoklu hesap sorununu kapsamlı analiz edeyim.Detaylı analizi yapıyorum. Mevcut mimarinin güçlü ve zayıf noktalarını, çoklu hesap sorununu ve en sağlam çözüm yolunu görselleştireceğim.

Önce şu an ne var ve sorun nerede ona bakalım:

Mevcut sistemde her `HeadlessWebViewChatBotService` örneği ayrı bir bot çalıştırıyor. Ama kritik problem şu: **WebView'lar aynı CookieManager'ı paylaşıyor.** Yani Bot A'nın YouTube girişi, Bot B'nin oturumunu eziyor. Birden fazla hesapla aynı anda çalışmak için bunu çözmek gerekiyor.Şimdi 3 çözüm yolunu karşılaştıralım:Şimdi tam mimarinin nasıl kurulacağını gösterelim:Şimdi tam implementasyonu yazayım. Bu kritik parçalar:

---

## Yapılması Gereken Değişiklikler

### 1. En Kritik Değişiklik — WebView İzolasyonu

Mevcut `HeadlessWebViewChatBotService.kt`'deki `createHeadlessWebView` fonksiyonuna şu satırı eklemen gerekiyor:

```kotlin
// Android 7.0+ (API 26 zaten hedefliyorsun)
private fun createHeadlessWebView(videoId: String) {
    val params = WindowManager.LayoutParams(1, 1, ...)
    params.x = -10000
    params.y = -10000

    webView = WebView(this).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        
        // ✅ KRİTİK: Her botId için ayrı storage dizini
        // Bu satır tüm cookie izolasyon sorununu çözer
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            settings.setDataDirectorySuffix("bot_$botId")
        }
        
        addJavascriptInterface(AndroidInterface(), "AndroidInterface")
        loadUrl("https://www.youtube.com/live_chat?is_popout=1&v=$videoId")
    }
    
    windowManager.addView(webViewContainer, params)
}
```

`setDataDirectorySuffix("bot_$botId")` tek satır — bu her bota `app_webview_bot_hesapA`, `app_webview_bot_hesapB` gibi tamamen ayrı dizinler verir. Cookies, localStorage, session storage hepsi izole olur.

> **Not:** `botId` hesap bazlı olmalı. Yani aynı hesaptan birden fazla yayın botu açmak istersen `accountId` + `botId` kombinasyonu kullan: `"acc_${accountId}_bot_${botId}"` gibi.

---

### 2. Yeni Veri Modeli — Account + Bot Ayrımı

```typescript
// types/chatbot.ts

interface Account {
  id: string;           // "acc_GoogleHesapA"
  name: string;         // "Kanal Adı"
  displayName: string;  // UI'da gösterilecek
  dataDirSuffix: string; // "bot_acc_GoogleHesapA" — WebView storage
  isLoggedIn: boolean;
  createdAt: number;
}

interface BotProfile {
  id: string;           // "bot_001"
  accountId: string;    // hangi hesapla çalışıyor
  videoId: string;      // hangi yayın
  name: string;
  isRunning: boolean;
  commands: Command[];
  scheduledMessages: ScheduledMessage[];
  donationResponses: DonationResponse[];
}
```

---

### 3. Yeni Capacitor Plugin Metotları

`chatBot.ts`'e eklenecekler:

```typescript
export interface ChatBotPlugin {
  // Mevcut metodlar...
  startBot(options: { botId: string; videoId: string }): Promise<{ success: boolean }>;
  stopBot(options: { botId: string }): Promise<{ success: boolean }>;
  
  // Yeni: Hesap yönetimi
  createAccount(options: { accountId: string; accountName: string }): Promise<{ success: boolean }>;
  loginAccount(options: { accountId: string }): Promise<{ success: boolean; loginUrl: string }>;
  isAccountLoggedIn(options: { accountId: string }): Promise<{ loggedIn: boolean }>;
  listAccounts(): Promise<{ accounts: string }>; // JSON
  
  // Yeni: Bot profili
  createBotProfile(options: { 
    botId: string; 
    accountId: string; 
    videoId: string; 
    name: string 
  }): Promise<{ success: boolean }>;
  listBotProfiles(): Promise<{ profiles: string }>;
}
```

---

### 4. `ChatBotPlugin.java`'ya Eklenecekler

```java
@PluginMethod
public void loginAccount(PluginCall call) {
    String accountId = call.getString("accountId", "default");
    
    // Giriş için WebView aç (görünür pencere!)
    Intent intent = new Intent(getContext(), AccountLoginActivity.class);
    intent.putExtra("accountId", accountId);
    // AccountLoginActivity: tam ekran WebView, YouTube login, 
    // giriş tamamlanınca cookie dataDirSuffix'e kaydedilmiş olur
    getContext().startActivity(intent);
    
    JSObject ret = new JSObject();
    ret.put("success", true);
    call.resolve(ret);
}

@PluginMethod
public void isAccountLoggedIn(PluginCall call) {
    String accountId = call.getString("accountId", "default");
    String suffix = "bot_" + accountId;
    
    // O suffix'in cookie dosyasını kontrol et
    File cookieFile = new File(
        getContext().getDir("webview_" + suffix, Context.MODE_PRIVATE),
        "Cookies"
    );
    
    // Ya da WebView ile kontrol et: youtube.com/logout sayfasına bak
    boolean loggedIn = cookieFile.exists() && cookieFile.length() > 1000;
    
    JSObject ret = new JSObject();
    ret.put("loggedIn", loggedIn);
    call.resolve(ret);
}

@PluginMethod
public void startBot(PluginCall call) {
    String botId = call.getString("botId", "default");
    String videoId = call.getString("videoId", "");
    String accountId = call.getString("accountId", botId); // ← Yeni parametre
    
    Intent intent = new Intent(getContext(), HeadlessWebViewChatBotService.class);
    intent.setAction(HeadlessWebViewChatBotService.ACTION_START);
    intent.putExtra("botId", botId);
    intent.putExtra("videoId", videoId);
    intent.putExtra("accountId", accountId); // ← Yeni
    
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        getContext().startForegroundService(intent);
    } else {
        getContext().startService(intent);
    }
    
    JSObject ret = new JSObject();
    ret.put("success", true);
    call.resolve(ret);
}
```

---

### 5. Yeni `AccountLoginActivity.kt`

Bu en önemli yeni dosya. Kullanıcının her hesap için bir kez giriş yapmasını sağlar:

```kotlin
package com.mxw01.printpro.chatbot

import android.app.Activity
import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.CookieManager

class AccountLoginActivity : Activity() {
    private lateinit var webView: WebView
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val accountId = intent.getStringExtra("accountId") ?: "default"
        val suffix = "bot_$accountId"
        
        webView = WebView(this)
        
        // Bu hesabın storage'ı
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            webView.settings.setDataDirectorySuffix(suffix)
        }
        
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                // YouTube'a giriş tamamlandı mı kontrol et
                if (url.contains("youtube.com") && 
                    !url.contains("accounts.google.com") &&
                    !url.contains("signin")) {
                    
                    // Giriş başarılı, cookies otomatik kaydedildi
                    val prefs = getSharedPreferences("chatbot_accounts", MODE_PRIVATE)
                    prefs.edit().putBoolean("logged_in_$accountId", true).apply()
                    
                    setResult(RESULT_OK)
                    finish()
                }
            }
        }
        
        setContentView(webView)
        
        // YouTube giriş sayfasına yönlendir
        webView.loadUrl("https://accounts.google.com/signin/v2/identifier?service=youtube")
    }
    
    override fun onDestroy() {
        super.onDestroy()
        webView.destroy()
    }
}
```

`AndroidManifest.xml`'e ekle:
```xml
<activity 
    android:name=".chatbot.AccountLoginActivity"
    android:exported="false"
    android:theme="@style/AppTheme" />
```

---

### 6. `HeadlessWebViewChatBotService.kt` Değişikliği

`onStartCommand`'da `accountId`'yi al:

```kotlin
override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    botId = intent?.getStringExtra("botId") ?: "default"
    videoId = intent?.getStringExtra("videoId") ?: ""
    accountId = intent?.getStringExtra("accountId") ?: botId // ← Yeni
    
    startForeground(botId.hashCode(), createNotification())
    startHeadlessWebView(videoId)
    
    return START_STICKY
}

private fun createHeadlessWebView(videoId: String) {
    val params = WindowManager.LayoutParams(
        1, 1,
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else
            WindowManager.LayoutParams.TYPE_PHONE,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT
    )
    params.x = -10000
    params.y = -10000
    
    webView = WebView(this).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        
        // ✅ İZOLASYON BURADA
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            settings.setDataDirectorySuffix("bot_$accountId")
        }
        
        addJavascriptInterface(AndroidInterface(), "AndroidInterface")
        loadUrl("https://www.youtube.com/live_chat?is_popout=1&v=$videoId")
    }
    
    val container = FrameLayout(this)
    container.addView(webView)
    windowManager.addView(container, params)
}
```

---

### 7. UI Tarafı — Hesap + Bot Yönetim Akışı

```typescript
// ChatBotControlPage.tsx — yeni akış

// ADIM 1: Hesap oluştur / giriş yaptır (bir kez)
const handleAddAccount = async () => {
  const accountId = `acc_${Date.now()}`;
  await ChatBot.createAccount({ accountId, accountName: "Yeni Hesap" });
  await ChatBot.loginAccount({ accountId }); 
  // → AccountLoginActivity açılır, kullanıcı giriş yapar
  // → cookies /bots/acc_xxx/ dizinine kaydedilir
};

// ADIM 2: Bot profili oluştur (aynı hesaptan birden fazla bot olabilir)
const handleCreateBot = async (accountId: string, videoId: string) => {
  const botId = `bot_${Date.now()}`;
  await ChatBot.createBotProfile({
    botId,
    accountId,  // hangi hesap
    videoId,    // hangi yayın
    name: "Bot 1"
  });
};

// ADIM 3: Botu başlat
const handleStartBot = async (botProfile: BotProfile) => {
  await ChatBot.startBot({
    botId: botProfile.id,
    accountId: botProfile.accountId, // ← Hesap bilgisi geçiyor
    videoId: botProfile.videoId,
  });
};
```

---

## Özet: Ne Değişti, Ne Eklendi

Mevcut kodun **%90'ı** aynı kalıyor. Kritik değişiklikler çok az:

`HeadlessWebViewChatBotService.kt`'de tek satır eklemesi `settings.setDataDirectorySuffix("bot_$accountId")` — cookie izolasyonunun tamamı bu.

`startBot` intent'ine `accountId` parametresi eklenmesi.

Yeni `AccountLoginActivity.kt` dosyası — kullanıcı her hesap için bir kez görünür WebView'da giriş yapar, cookies kalıcı olarak kaydedilir.

`ChatBotPlugin.java`'ya `loginAccount`, `isAccountLoggedIn`, `createBotProfile` metodları.

`ChatBotDatabase.kt`'ye `accounts` ve `bot_profiles` tabloları.

Bir hesap birden fazla yayında bot olarak çalışabilir (aynı suffix → cookies paylaşılır, sorun olmaz). Farklı hesaplar tamamen izole çalışır. Aynı telefondan kaç hesap istersen, her biri kendi oturumunu korur.

Kod yazmamı istediğin belirli bir dosya var mı? Tam olarak `AccountLoginActivity`, `BotProfileManager`, ya da UI tarafının tamamını yazabilirim.