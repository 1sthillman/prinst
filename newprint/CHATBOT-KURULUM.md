# YouTube Chat Bot Kurulum Kılavuzu

## 🎯 Özellikler

✅ **API Gerektirmez** - YouTube OAuth veya API key yok  
✅ **Cookie Tabanlı** - Sadece tarayıcı cookie'leri  
✅ **Arka Plan Servisi** - Uygulama kapalıyken bile çalışır  
✅ **Otomatik Komutlar** - !discord, !sosyal gibi komutlar  
✅ **Cooldown Sistemi** - Spam koruması  
✅ **Mod Desteği** - Moderatör/owner kontrolü  

## 📦 Kurulum

### 1. Dosyalar Eklendi

```
chatbot/
├── YoutubeCookies.kt          # Cookie yönetimi
├── SapisidHasher.kt           # Kimlik doğrulama
├── InnerTubeClient.kt         # YouTube API client
├── CommandEngine.kt           # Komut motoru
├── InnerTubeChatBotService.kt # Arka plan servisi
└── ChatBotPlugin.java         # Capacitor plugin (güncellendi)
```

### 2. AndroidManifest.xml

Servis zaten eklendi:
```xml
<service
    android:name="com.mxw01.printpro.chatbot.InnerTubeChatBotService"
    android:exported="false"
    android:stopWithTask="false"
    android:foregroundServiceType="specialUse" />
```

### 3. Dependencies

Zaten mevcut (build.gradle):
```gradle
implementation "com.squareup.okhttp3:okhttp:4.12.0"
implementation "com.google.code.gson:gson:2.10.1"
implementation "org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3"
```

## 🚀 Kullanım

### Adım 1: Cookie'leri Al

1. Chrome'da youtube.com'a giriş yap
2. F12 → Console
3. Şunu çalıştır:
```javascript
copy(document.cookie);
```
4. Clipboard'a kopyalandı

### Adım 2: Uygulamada Ayarla

```typescript
import ChatBot from '../plugins/chatbot';

// Cookie'leri kaydet
await ChatBot.saveCookies({ 
  cookies: "SID=xxx; HSID=yyy; SAPISID=zzz; ..." 
});

// Video ID'yi ayarla
await ChatBot.setVideoId({ videoId: 'dQw4w9WgXcQ' });

// Bot'u başlat
await ChatBot.startService();
```

### Adım 3: Kontrol Et

```typescript
// Durum kontrolü
const { isRunning } = await ChatBot.isServiceRunning();
const { hasCookies, isValid } = await ChatBot.getCookies();

console.log('Bot çalışıyor:', isRunning);
console.log('Cookie geçerli:', isValid);
```

## 🎮 Komutlar

### Varsayılan Komutlar

| Komut | Yanıt | Cooldown | Mod Only |
|-------|-------|----------|----------|
| !discord | "Sunucumuza katılın → discord.gg/örnek" | 30s | ❌ |
| !sosyal | "Instagram/Twitter: @kanaladı" | 30s | ❌ |
| !komutlar | "Komutlar: !discord !sosyal !yayın" | 10s | ❌ |
| !yayın | "Yayın saatleri: Hafta içi 21:00" | 60s | ❌ |
| !hype | "HYPE! 🔥🔥🔥" | 5s | ❌ |
| !mod | "Mod başvurusu için DM atın" | 60s | ❌ |

### Komut Ekleme

`commands.json` dosyasını düzenle veya kod ile:

```kotlin
val commandEngine = CommandEngine(context)

commandEngine.add(Command(
    trigger = "!website",
    response = "Websitemiz: https://example.com",
    cooldownSeconds = 30,
    modOnly = false,
    enabled = true
))
```

## 🔧 Teknik Detaylar

### Nasıl Çalışır?

1. **Cookie'ler** → SAPISID, SID gibi kimlik bilgileri
2. **SAPISIDHASH** → Her istek için SHA1 hash üretilir
3. **InnerTube API** → YouTube'un iç API'si kullanılır
4. **Polling** → 3 saniyede bir yeni mesajlar kontrol edilir
5. **Komut İşleme** → ! ile başlayan mesajlar otomatik yanıtlanır

### SAPISIDHASH Algoritması

```kotlin
timestamp = System.currentTimeMillis() / 1000
toHash = "$timestamp $SAPISID https://www.youtube.com"
sha1 = SHA1(toHash)
header = "SAPISIDHASH ${timestamp}_${sha1}"
```

### API Endpoint'leri

```
GET  https://www.youtube.com/watch?v={videoId}
     → ytInitialData içinden continuation token

POST https://www.youtube.com/youtubei/v1/live_chat/get_live_chat
     → Chat mesajlarını çek

POST https://www.youtube.com/youtubei/v1/live_chat/send_message
     → Chat'e mesaj gönder
```

## 🐛 Sorun Giderme

### "Cookie'ler geçersiz"

**Çözüm:**
- SAPISID ve SID cookie'lerinin kopyalandığından emin ol
- YouTube'da oturum açık olduğunu kontrol et
- Cookie'leri yeniden kopyala

### "Canlı yayın bulunamadı"

**Çözüm:**
- Video ID'nin doğru olduğunu kontrol et
- Yayının aktif olduğunu kontrol et
- Chat'in açık olduğunu kontrol et

### "Mesaj gönderilemedi"

**Çözüm:**
- Protobuf params encoding gerekebilir
- Chrome DevTools → Network → live_chat/send_message
- Gerçek params değerini yakala

### Rate Limiting (429 hatası)

**Çözüm:**
- Polling aralığını 3 saniyeden daha sık yapma
- Mesaj gönderme sıklığını azalt
- YouTube rate limit uygular

## 📱 UI Entegrasyonu

React component örneği:

```typescript
import ChatBotPage from './pages/ChatBotPage';

// Route ekle
<Route path="/chatbot" component={ChatBotPage} />
```

Component özellikleri:
- ✅ Cookie kurulum arayüzü
- ✅ Video ID ayarlama
- ✅ Başlat/Durdur butonları
- ✅ Durum göstergesi
- ✅ Bilgilendirme kartları

## 🔒 Güvenlik

### Cookie Güvenliği

- Cookie'ler cihazda `yt_cookies.json` dosyasında saklanır
- Şifrelenmemiş (Android internal storage zaten korumalı)
- Uygulama silinirse cookie'ler de silinir

### SAPISIDHASH

- Her istek için yeni hash
- Timestamp içerir (replay attack koruması)
- Cookie çalınsa bile hash gerekli

### Rate Limiting

- YouTube otomatik rate limit uygular
- Çok sık istek = 429 hatası
- 3 saniye polling önerilir

## ⚠️ Sınırlamalar

| Özellik | Durum | Açıklama |
|---------|-------|----------|
| Chat okuma | ✅ | Tam destek |
| Mesaj gönderme | ⚠️ | Protobuf params gerekebilir |
| Moderasyon | ❌ | Mod yetkisi gerekir |
| Emoji/Sticker | ⚠️ | Kısıtlı destek |
| Super Chat | ❌ | Desteklenmiyor |
| Cookie ömrü | ⚠️ | 1-2 yıl (yenileme gerekebilir) |

## 📚 Ek Kaynaklar

- `YOUTUBE-CHATBOT-INNERTUBE.md` - Detaylı teknik dokümantasyon
- `ChatBotPage.tsx` - React component örneği
- `InnerTubeClient.kt` - API client implementasyonu

## 🎉 Başarılı Kurulum

Bot başarıyla kuruldu! Şimdi:

1. ✅ Cookie'leri kopyala
2. ✅ Video ID'yi ayarla
3. ✅ Bot'u başlat
4. ✅ Chat'te !komutlar yaz

Bot otomatik olarak yanıt verecek! 🤖
