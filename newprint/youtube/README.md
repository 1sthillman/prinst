# YouTube Chat Bot - Android

Streamer.bot tarzı bir YouTube canlı yayın chat botu, ama **çok daha güçlü ve özelleştirilebilir**. API kullanmadan, Google OAuth ve WebView teknolojisi ile çalışır.

## 🎯 Temel Özellikler

### Streamer.bot'tan Farkları
- ✅ **API Key yok** - Sadece Google ile giriş
- ✅ **Rate limit yok** - Normal kullanıcı gibi davranır
- ✅ **Arka planda çalışır** - Foreground Service ile 7/24 aktif
- ✅ **Çok daha kapsamlı komut sistemi**
- ✅ **Android native** - Mobil cihazlarda çalışır
- ✅ **Tamamen özelleştirilebilir**

### Gelişmiş Komut Sistemi

#### 5 Farklı Tetikleyici Tipi
1. **Tam Eşleşme** - `!komut` → sadece bu mesaja yanıt
2. **İçerir** - `merhaba` → "merhaba nasılsın" gibi mesajlara da yanıt
3. **İle Başlar** - `!` → tüm ! ile başlayan komutlara yanıt
4. **Regex Pattern** - Karmaşık pattern eşleştirme
5. **Anahtar Kelime Listesi** - `teşekkür,sağol,thanks` → hepsine ayrı yanıt

#### 8 Koşul Tipi
- ✅ Koşul yok (herkese yanıt)
- 🛡️ Sadece moderatörler
- 💎 Sadece üyeler (membership)
- ✓ Sadece onaylı hesaplar
- 👶 Yeni izleyiciler (< 3 mesaj)
- 👨‍💼 Düzenli izleyiciler (>= 10 mesaj)
- 🎉 İlk kez yazanlar
- ⚙️ Özel koşul (expression)

#### Değişkenler
```
{user} - Kullanıcı adı
{message} - Mesaj içeriği
{time} - Şu anki saat
{messageCount} - Kullanıcının toplam mesaj sayısı
{random1-100} - 1-100 arası rastgele sayı
{viewerCount} - Aktif izleyici sayısı
```

Örnek:
```
Tetikleyici: !şans
Yanıt: {user}, bugün şansın: {random1-100}/100! 🎲
```

### Spam Koruması ve Cooldown Sistemi

- **Global Cooldown** - Tüm mesajlar arası minimum süre (varsayılan 2 saniye)
- **Komut Cooldown** - Her komut için ayrı cooldown (ayarlanabilir)
- **Kullanıcı Cooldown** - Her kullanıcı için minimum bekleme süresi
- **Moderatör Bypass** - Moderatörler cooldown'dan muaf
- **Spam Algılama** - Dakikada X mesajdan fazla yazanları engelle

### Background Service
- 📱 **Uygulama kapalıyken bile çalışır**
- 🔋 **Battery optimization bypass** (kullanıcı izni ile)
- 🔄 **Otomatik yeniden başlatma** (crash durumunda)
- 🚀 **Boot'ta otomatik başlama** (opsiyonel)
- 📊 **Persistent notification** ile sürekli kontrol

## 🚀 Kurulum ve Kullanım

### 1. Gradle Bağımlılıkları

```gradle
dependencies {
    // Compose
    implementation "androidx.compose.ui:ui:1.5.4"
    implementation "androidx.compose.material3:material3:1.1.2"
    implementation "androidx.compose.ui:ui-tooling-preview:1.5.4"
    implementation "androidx.activity:activity-compose:1.8.1"
    
    // Lifecycle
    implementation "androidx.lifecycle:lifecycle-viewmodel-compose:2.6.2"
    implementation "androidx.lifecycle:lifecycle-runtime-compose:2.6.2"
    
    // WebView
    implementation "androidx.webkit:webkit:1.8.0"
    
    // Gson
    implementation "com.google.code.gson:gson:2.10.1"
    
    // Coroutines
    implementation "org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3"
    
    // Room Database (opsiyonel - komutları kaydetmek için)
    // implementation "androidx.room:room-runtime:2.6.0"
    // kapt "androidx.room:room-compiler:2.6.0"
    // implementation "androidx.room:room-ktx:2.6.0"
}
```

### 2. İlk Çalıştırma

1. **Uygulamayı aç**
2. **Google ile giriş yap** - YouTube Studio sayfası açılacak
3. **Canlı yayınınıza gidin** - Chat URL'i otomatik tespit edilecek
4. **Komutlarınızı ekleyin** - Ayarlar menüsünden
5. **Bot'u başlatın** - Üstteki "BAŞLAT" butonuna basın
6. **Arka plana atın** - Foreground Service devam edecek

### 3. Google OAuth ve Chat URL

#### Otomatik Yöntem
- Uygulama otomatik olarak YouTube Studio'yu açar
- Giriş yaptıktan sonra canlı yayınınızın chat'ine yönlendirir
- URL otomatik kaydedilir

#### Manuel Yöntem
```kotlin
// YouTubeChatBotViewModel.kt içinde
fun getChatUrl(): String {
    // Video ID'nizi buraya girin
    return "https://www.youtube.com/live_chat?is_popout=1&v=YOUR_VIDEO_ID"
}
```

Video ID'nizi bulmak için:
1. Canlı yayınınızı açın
2. URL'deki `v=` sonrasındaki kodu alın
   - Örnek: `youtube.com/watch?v=dQw4w9WgXcQ` → `dQw4w9WgXcQ`

## 📋 Örnek Komutlar

### 1. Basit Merhaba Komutu
```
Tetikleyici: !merhaba
Tip: Tam Eşleşme
Koşul: Yok
Yanıt: Merhaba {user}! Hoş geldin! 👋
Cooldown: 5000ms
```

### 2. Teşekkür Yanıtı (Çoklu Anahtar Kelime)
```
Tetikleyici: teşekkür,teşekkürler,sağol,thanks,thx
Tip: Anahtar Kelime Listesi
Koşul: Yok
Yanıt: Rica ederim {user}! ❤️
Cooldown: 10000ms
```

### 3. Moderatör Özel Komutu
```
Tetikleyici: !temizle
Tip: Tam Eşleşme
Koşul: Sadece Moderatörler
Yanıt: Chat temizleniyor...
Cooldown: 30000ms
```

### 4. İlk Kez Gelenlere Otomatik Karşılama
```
Tetikleyici: .*
Tip: Regex
Koşul: İlk Kez Yazanlar
Yanıt: Hoş geldin {user}! İlk kez mi geldin? 🎉
Cooldown: 0ms
Tek Tetikleme: Aktif
```

### 5. Şans Oyunu
```
Tetikleyici: !şans
Tip: Tam Eşleşme
Koşul: Yok
Yanıt: {user}, bugün şansın: {random1-100}/100! 🎲
Min Gecikme: 500ms
Max Gecikme: 2000ms
Cooldown: 15000ms
```

### 6. Düzenli İzleyici Ödülü
```
Tetikleyici: !vip
Tip: Tam Eşleşme
Koşul: Düzenli İzleyiciler
Yanıt: {user} bir efsane! {messageCount} mesajla kanalın en sadık izleyicilerinden! 👑
Cooldown: 60000ms
```

## ⚙️ Gelişmiş Ayarlar

### Spam Koruması
```kotlin
BotSettings(
    globalCooldown = 2000L,           // 2 saniye (minimum mesaj arası)
    perUserCooldown = 10000L,         // 10 saniye (kullanıcı başına)
    maxMessagesPerMinute = 20,        // Dakikada max 20 mesaj
    enableSpamProtection = true,      // Spam korumasını aç
    enableModeratorBypass = true,     // Mod'lar spam korumasından muaf
    enableMemberPriority = true       // Üyelere öncelik ver
)
```

### Komut Önceliklendirme
```kotlin
// Yüksek öncelikli komutlar önce işlenir
ChatCommand(
    trigger = "spam",
    response = "Spam yapmayın!",
    priority = 100,  // Yüksek öncelik
    singleTrigger = true  // Bu tetiklendiyse diğer komutlar atlanır
)
```

### Rastgele Gecikme (İnsan Gibi Davranma)
```kotlin
ChatCommand(
    trigger = "!merhaba",
    response = "Merhaba!",
    minDelay = 500L,   // Min 0.5 saniye
    maxDelay = 3000L   // Max 3 saniye
    // Bot mesajı 0.5-3 saniye arasında rastgele bir sürede gönderir
)
```

## 🛡️ Battery Optimization ve Arka Plan

### Doze Mode'dan Kurtulma

Android Doze mode arka plan service'leri durdurabilir. Bunu engellemek için:

```kotlin
// MainActivity'de
ChatBotUtils.requestIgnoreBatteryOptimization(this)
```

Kullanıcıya şu mesaj gösterilir:
> "Bu uygulamanın arka planda çalışması için pil optimizasyonunu devre dışı bırakın"

### MIUI/EMUI/OneUI İçin Özel Ayarlar

Xiaomi, Huawei, Samsung gibi üreticilerin özel battery yönetim sistemleri var:

#### Xiaomi (MIUI)
1. Ayarlar → Uygulamalar → Chatbot
2. Pil tasarrufu → Kısıtlama yok
3. Otomatik başlatma → Açık
4. Arka planda çalış → İzin ver

#### Huawei (EMUI)
1. Ayarlar → Pil → Uygulama başlatma
2. Chatbot → Manuel yönet
3. Otomatik başlat, Arkaplanda çalış, İkincil başlat → Hepsi açık

#### Samsung (OneUI)
1. Ayarlar → Uygulamalar → Chatbot
2. Pil → Pil kullanımını optimize etme → Kapalı

## 🔍 WebView Debugging

Geliştirme sırasında chat sayfasını incelemek için:

```kotlin
// ChatBotApplication.kt
override fun onCreate() {
    super.onCreate()
    
    if (BuildConfig.DEBUG) {
        WebView.setWebContentsDebuggingEnabled(true)
    }
}
```

Chrome'da:
1. `chrome://inspect` adresine git
2. Cihazınızı seç
3. WebView instance'ını bul
4. "Inspect" butonuna bas
5. Console ve Network sekmelerini kullan

## 📊 JavaScript Chat Monitoring Açıklaması

### Nasıl Çalışıyor?

1. **MutationObserver** - YouTube'un chat DOM'unu izler
2. **Yeni mesaj geldiğinde** - JavaScript callback tetiklenir
3. **Mesaj parse edilir** - Yazar, içerik, rozet bilgileri
4. **Android'e gönderilir** - `AndroidBridge.onChatMessage(json)`
5. **Kotlin işler** - Komutlar kontrol edilir, yanıt gönderilir

### Inject Edilen Script

```javascript
// Chat container'ı bul
const chatContainer = document.querySelector('yt-live-chat-item-list-renderer');

// Yeni mesajları izle
const observer = new MutationObserver((mutations) => {
    mutations.forEach((mutation) => {
        mutation.addedNodes.forEach((node) => {
            if (node.tagName === 'YT-LIVE-CHAT-TEXT-MESSAGE-RENDERER') {
                // Mesaj bilgilerini al
                const author = node.querySelector('#author-name')?.textContent;
                const message = node.querySelector('#message')?.textContent;
                
                // Android'e gönder
                AndroidBridge.onChatMessage(JSON.stringify({
                    author, message, timestamp: Date.now()
                }));
            }
        });
    });
});

observer.observe(chatContainer, { childList: true, subtree: true });
```

### Mesaj Gönderme

```javascript
window.sendChatMessage = function(text) {
    const input = document.querySelector('#input');
    const button = document.querySelector('#send-button button');
    
    input.value = text;
    input.dispatchEvent(new Event('input', { bubbles: true }));
    setTimeout(() => button.click(), 100);
};
```

## 🐛 Sorun Giderme

### Chat Mesajları Algılanmıyor

**Neden:** YouTube DOM yapısı değişmiş olabilir

**Çözüm:**
1. Chrome'da `chrome://inspect` ile WebView'ı aç
2. Console'da şunu çalıştır:
   ```javascript
   document.querySelector('yt-live-chat-item-list-renderer')
   ```
3. `null` dönüyorsa selector yanlış - YouTube sayfasını incele
4. Doğru selector'ı bulup koda ekle

### Mesaj Gönderilmiyor

**Neden:** Input veya button selector'ı değişmiş

**Çözüm:**
1. Chat input alanına sağ tıkla → Inspect
2. Input'un selector'ını kopyala
3. `sendChatMessage` fonksiyonunu güncelle

### Service Duruyor

**Neden:** Battery optimization veya RAM temizleme

**Çözüm:**
1. Battery optimization'ı kapat
2. Üretici ayarlarını kontrol et (MIUI, EMUI)
3. `onDestroy()` metodunda restart logic ekle:
   ```kotlin
   override fun onTaskRemoved(rootIntent: Intent?) {
       super.onTaskRemoved(rootIntent)
       // Restart service
       val intent = Intent(this, ChatBotService::class.java)
       startForegroundService(intent)
   }
   ```

### Cookie/Session Kayboluyor

**Neden:** WebView cache temizleniyor

**Çözüm:**
```kotlin
CookieManager.getInstance().apply {
    setAcceptCookie(true)
    setAcceptThirdPartyCookies(webView, true)
    
    // Cookie'leri kaydet
    flush()
}
```

## 🚀 İleri Seviye Özellikler

### 1. Özel Koşul Expression'ları

```kotlin
// Custom condition evaluator
fun evaluateCustomCondition(expression: String, context: Map<String, Any>): Boolean {
    // Örnek: "messageCount > 5 && isMember"
    
    // Bu kısmı genişletebilirsiniz:
    // - Lua interpreter
    // - JavaScript engine (Rhino)
    // - Custom DSL parser
}
```

### 2. Komut Zincirleme

```kotlin
ChatCommand(
    trigger = "!chain1",
    response = "İlk komut",
    onComplete = { executeCommand("!chain2") }
)
```

### 3. Harici API Entegrasyonu

```kotlin
ChatCommand(
    trigger = "!hava",
    response = "{user}, {city} için hava durumu: {weather}",
    apiCall = { message ->
        // HTTP request
        val weather = weatherApi.get(message.city)
        mapOf("weather" to weather)
    }
)
```

### 4. AI Yanıtları (ChatGPT/Claude Entegrasyonu)

```kotlin
ChatCommand(
    trigger = "!sor",
    response = "{aiResponse}",
    aiEnabled = true,
    apiCall = { message ->
        val question = message.message.removePrefix("!sor").trim()
        val response = claudeApi.ask(question)
        mapOf("aiResponse" to response)
    }
)
```

### 5. Kullanıcı Seviye Sistemi

```kotlin
fun getUserLevel(username: String): String {
    val stats = userStatsMap[username] ?: return "Yeni"
    
    return when {
        stats.messageCount < 10 -> "Yeni 🌱"
        stats.messageCount < 50 -> "Üye 🏅"
        stats.messageCount < 100 -> "Düzenli 👑"
        else -> "Efsane ⭐"
    }
}

// Komutta kullanım
ChatCommand(
    trigger = "!seviye",
    response = "{user}, seviyeniz: {level}",
    variables = { message ->
        mapOf("level" to getUserLevel(message.author))
    }
)
```

## 📈 Performans ve Optimizasyon

### Memory Leak Önleme

```kotlin
override fun onDestroy() {
    super.onDestroy()
    
    // WebView'ı temizle
    webView?.apply {
        clearHistory()
        clearCache(true)
        onPause()
        removeAllViews()
        destroy()
    }
    webView = null
    
    // Coroutine'leri iptal et
    serviceScope.cancel()
}
```

### Message History Temizleme

```kotlin
// Her 1 saatte bir eski mesajları temizle
viewModelScope.launch {
    while (isActive) {
        delay(3600000) // 1 saat
        
        val cutoff = System.currentTimeMillis() - 86400000 // 24 saat
        messageHistory.values.forEach { list ->
            list.removeAll { it.timestamp < cutoff }
        }
    }
}
```

## 📝 Lisans ve Yasal Uyarılar

⚠️ **UYARI**: Bu uygulama eğitim amaçlıdır. YouTube'un ToS'unu ihlal edebilir.

- ❌ Spam yapmayın
- ❌ Rate limiting'i aşmayın  
- ❌ Başkalarının chat deneyimini bozmayın
- ✅ Kendi kanalınızda, etik kurallar çerçevesinde kullanın

YouTube, hesabınızı askıya alabilir veya kapatabilir.

## 🤝 Katkıda Bulunma

Pull request'ler memnuniyetle karşılanır!

## 📧 İletişim

Sorularınız için GitHub Issues kullanın.

---

**Not**: Streamer.bot gibi ama çok daha güçlü! 🚀
