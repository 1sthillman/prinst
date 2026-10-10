# 🎯 YouTube Chat Bot - Tam Kapsamlı Sistem

## ✅ Tüm Özellikler

### 📱 Link Girişi
- YouTube canlı yayın linkini gir
- Otomatik video ID extraction
- Desteklenen formatlar:
  - `https://www.youtube.com/watch?v=VIDEO_ID`
  - `https://youtu.be/VIDEO_ID`
  - `VIDEO_ID` (sadece 11 karakter)

### 🎬 WebView Sistemi
- Gerçek YouTube chat sayfası
- JavaScript injection ile monitoring
- Otomatik cookie extraction
- Giriş yapınca cookie'ler kaydedilir

### 🤖 Komut Sistemi
- Otomatik komut algılama
- Cooldown sistemi
- Mod/Owner kontrolü
- Özelleştirilebilir yanıtlar

### 💬 Chat Monitoring
- Gerçek zamanlı mesaj yakalama
- Duplicate mesaj kontrolü
- Mod/Owner badge algılama
- Mesaj sayacı

### 📤 Mesaj Gönderme
- JavaScript ile direkt gönderim
- Otomatik input manipulation
- Hata kontrolü
- Başarı bildirimi

---

## 🚀 Kullanım

### 1. Link Gir
```
https://www.youtube.com/watch?v=dQw4w9WgXcQ
```

### 2. Bot'u Başlat
Butona tıkla → WebView açılır

### 3. Giriş Yap
YouTube hesabınla giriş yap

### 4. Chat Açılır
Otomatik olarak chat sayfası yüklenir

### 5. Bot Çalışır
Komutlara otomatik yanıt verir!

---

## 🔧 Teknik Detaylar

### WebView Activity

```kotlin
class YouTubeChatBotWebViewActivity {
    // UI Components
    - EditText: URL input
    - Button: Load chat
    - TextView: Status
    - WebView: Chat display
    
    // Core Functions
    - extractVideoId(): Link'ten ID çıkar
    - loadChatFromUrl(): Chat'i yükle
    - startChatMonitoring(): JavaScript inject
    - handleChatBotMessage(): Mesaj işle
    - sendMessage(): Yanıt gönder
}
```

### JavaScript Injection

```javascript
// Chat observer
const observer = new MutationObserver((mutations) => {
    // Yeni mesaj geldi
    const author = node.querySelector('#author-name').textContent;
    const message = node.querySelector('#message').textContent;
    const isMod = node.querySelector('[type="moderator"]') !== null;
    
    // Android'e gönder
    console.log('[CHATBOT] MESSAGE: ' + JSON.stringify({
        author, message, isMod, isOwner, timestamp
    }));
});

// Chat container'ı izle
observer.observe(chatContainer, { childList: true, subtree: true });

// Mesaj gönder
window.sendChatMessage = function(text) {
    const input = document.querySelector('#input');
    input.textContent = text;
    button.click();
};
```

### Komut İşleme

```kotlin
commandEngine.process(chatMessage) { response ->
    sendMessage(response)
    true
}
```

---

## 📊 Akış Diyagramı

```
┌─────────────────────────────────────────┐
│  Kullanıcı YouTube Link Girer          │
└──────────────┬──────────────────────────┘
               │
               ▼
┌─────────────────────────────────────────┐
│  extractVideoId()                       │
│  • watch?v= → VIDEO_ID                  │
│  • youtu.be/ → VIDEO_ID                 │
│  • Sadece ID → VIDEO_ID                 │
└──────────────┬──────────────────────────┘
               │
               ▼
┌─────────────────────────────────────────┐
│  WebView Chat URL Yükle                 │
│  youtube.com/live_chat?v=VIDEO_ID       │
└──────────────┬──────────────────────────┘
               │
               ▼
┌─────────────────────────────────────────┐
│  onPageFinished()                       │
│  • Cookie'leri kaydet                   │
│  • JavaScript inject                    │
└──────────────┬──────────────────────────┘
               │
               ▼
┌─────────────────────────────────────────┐
│  MutationObserver Başlat                │
│  • Chat container'ı izle                │
│  • Yeni mesajları yakala                │
└──────────────┬──────────────────────────┘
               │
               ▼
┌─────────────────────────────────────────┐
│  Mesaj Geldi                            │
│  • Author, message, badges parse        │
│  • Console.log ile Android'e gönder     │
└──────────────┬──────────────────────────┘
               │
               ▼
┌─────────────────────────────────────────┐
│  handleChatBotMessage()                 │
│  • JSON parse                           │
│  • Duplicate kontrolü                   │
│  • YouTubeChatMessage oluştur           │
└──────────────┬──────────────────────────┘
               │
               ▼
┌─────────────────────────────────────────┐
│  CommandEngine.process()                │
│  • Komut mu kontrol et                  │
│  • Cooldown kontrolü                    │
│  • Mod kontrolü                         │
│  • Yanıt oluştur                        │
└──────────────┬──────────────────────────┘
               │
               ▼
┌─────────────────────────────────────────┐
│  sendMessage()                          │
│  • JavaScript ile input'a yaz           │
│  • Button'a tıkla                       │
│  • Başarı kontrolü                      │
└─────────────────────────────────────────┘
```

---

## 🎮 Varsayılan Komutlar

| Komut | Yanıt | Cooldown | Mod Only |
|-------|-------|----------|----------|
| !discord | "Sunucumuza katılın → discord.gg/örnek" | 30s | ❌ |
| !sosyal | "Instagram/Twitter: @kanaladı" | 30s | ❌ |
| !komutlar | "Komutlar: !discord !sosyal !yayın" | 10s | ❌ |
| !yayın | "Yayın saatleri: Hafta içi 21:00" | 60s | ❌ |
| !hype | "HYPE! 🔥🔥🔥" | 5s | ❌ |
| !mod | "Mod başvurusu için DM atın" | 60s | ❌ |

---

## 🔍 Özellik Detayları

### Video ID Extraction

```kotlin
fun extractVideoId(input: String): String? {
    // Sadece ID
    if (!input.contains("/") && input.length == 11) {
        return input
    }
    
    // watch?v=VIDEO_ID
    val watchRegex = Regex("""[?&]v=([a-zA-Z0-9_-]{11})""")
    watchRegex.find(input)?.let { return it.groupValues[1] }
    
    // youtu.be/VIDEO_ID
    val shortRegex = Regex("""youtu\.be/([a-zA-Z0-9_-]{11})""")
    shortRegex.find(input)?.let { return it.groupValues[1] }
    
    return null
}
```

### Duplicate Kontrolü

```kotlin
private val seenMessages = mutableSetOf<String>()

val messageId = "${timestamp}_${author}_${text}".hashCode().toString()
if (messageId in seenMessages) return
seenMessages.add(messageId)

// Bellek temizliği
if (seenMessages.size > 1000) {
    val toRemove = seenMessages.take(500)
    seenMessages.removeAll(toRemove.toSet())
}
```

### Status Updates

```kotlin
private fun updateStatus(status: String) {
    runOnUiThread {
        statusText.text = status
    }
}

// Kullanım
updateStatus("✅ Chat yüklendi, bot başlatılıyor...")
updateStatus("🤖 Bot aktif! Komutlar dinleniyor...")
updateStatus("💬 Gönderildi: $text")
```

---

## 🐛 Hata Yönetimi

### Chat Container Bulunamadı

```javascript
function attachObserver() {
    const chatContainer = document.querySelector('#items');
    if (chatContainer) {
        observer.observe(chatContainer, { childList: true });
        return true;
    }
    return false;
}

// Hemen dene
if (!attachObserver()) {
    // 2 saniye sonra tekrar
    setTimeout(() => {
        if (!attachObserver()) {
            console.error('[CHATBOT] Chat container not found');
        }
    }, 2000);
}
```

### Mesaj Gönderme Hatası

```kotlin
webView.evaluateJavascript(script) { result ->
    if (result == "true") {
        // Başarılı
        Toast.makeText(this, "💬 $text", Toast.LENGTH_SHORT).show()
    } else {
        // Hata
        Log.e("ChatBot", "Message send failed: $result")
    }
}
```

---

## 📱 UI Bileşenleri

### URL Input
```kotlin
EditText(this).apply {
    hint = "YouTube canlı yayın linki"
    setSingleLine()
}
```

### Load Button
```kotlin
Button(this).apply {
    text = "🎬 Chat'i Aç"
    setOnClickListener { loadChatFromUrl() }
}
```

### Status Text
```kotlin
TextView(this).apply {
    text = "YouTube canlı yayın linkini girin"
    setPadding(8, 8, 8, 8)
}
```

### WebView
```kotlin
WebView(this).apply {
    settings.javaScriptEnabled = true
    settings.domStorageEnabled = true
    addJavascriptInterface(ChatBotInterface(), "AndroidChatBot")
}
```

---

## 🎯 Avantajlar

### ✅ Kullanıcı Dostu
- Link gir → Başlat
- Tek ekranda her şey
- Görsel feedback
- Hata mesajları

### ✅ Güvenilir
- Gerçek YouTube chat
- Duplicate kontrolü
- Hata yönetimi
- Bellek optimizasyonu

### ✅ Esnek
- Özelleştirilebilir komutlar
- Mod kontrolü
- Cooldown sistemi
- Kolay genişletilebilir

### ✅ Performanslı
- JavaScript injection
- Efficient DOM monitoring
- Bellek temizliği
- Minimal overhead

---

## 🔮 Gelecek Özellikler

- [ ] Komut editörü (UI'dan ekle/düzenle)
- [ ] Chat geçmişi görüntüleme
- [ ] Regex komut desteği
- [ ] Özel yanıt şablonları
- [ ] İstatistikler
- [ ] Çoklu hesap
- [ ] Super Chat algılama
- [ ] Emoji/Sticker desteği

---

## 📚 Dosya Yapısı

```
chatbot/
├── YouTubeChatBotWebViewActivity.kt  # Ana activity
├── CommandEngine.kt                   # Komut motoru
├── YouTubeCookieManager.kt           # Cookie yönetimi
├── YoutubeCookies.kt                 # Cookie model
├── InnerTubeClient.kt                # API client (arka plan)
└── ChatBotPlugin.java                # Capacitor plugin
```

---

## 🎉 Sonuç

Artık tam kapsamlı bir YouTube chat bot sistemi var:

1. ✅ Link gir
2. ✅ Bot başlat
3. ✅ Giriş yap
4. ✅ Chat aç
5. ✅ Komutlar çalışır!

**Hepsi tek ekranda, süper basit!** 🚀
