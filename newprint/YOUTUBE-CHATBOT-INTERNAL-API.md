# YouTube Chat Bot - Internal API (InnerTube) Sistemi

## Genel Bakış
YouTube Internal API (InnerTube) kullanarak tamamen ücretsiz, OAuth gerektirmeyen, API key limiti olmayan bir chat bot sistemi.

## Özellikler
- ✅ Tamamen ücretsiz
- ✅ OAuth gerektirmez
- ✅ API key gerektirmez (public API key kullanılır)
- ✅ Kota limiti yok
- ✅ WebView sorunları yok
- ✅ Mesaj okuma (polling ile 5 saniyede bir)
- ✅ Mesaj gönderme (SAPISID cookie ile)
- ✅ Komut sistemi (Streamer.bot tarzı)
- ✅ Cooldown sistemi
- ✅ Kullanıcı istatistikleri
- ✅ Spam koruması

## Nasıl Çalışır?

### 1. Mesaj Okuma (Ücretsiz - Sınırsız)
```
Video ID → HTML Parse → Continuation Token → Polling (5 saniye)
```

1. Video ID'den YouTube sayfasını aç
2. HTML'den `ytInitialData` parse et
3. `continuation` token'ı al
4. Internal API'ye continuation ile istek at
5. Mesajları al ve yeni continuation'ı kaydet
6. 5 saniye bekle ve tekrarla

### 2. Mesaj Gönderme (SAPISID Cookie Gerekli)
```
SAPISID Cookie → SAPISIDHASH → Internal API → Mesaj Gönder
```

1. YouTube'dan SAPISID cookie'sini al
2. SAPISIDHASH oluştur: `SHA1(timestamp + " " + SAPISID + " " + origin)`
3. Authorization header'ı ekle: `SAPISIDHASH <timestamp>_<hash>`
4. Internal API'ye POST isteği at

## Dosya Yapısı

### YouTubeInternalApi.kt
- `getInitialContinuation(videoId)`: Video ID'den continuation ve live chat ID al
- `getChatMessages(continuation)`: Mesajları oku
- `sendMessage(liveChatId, message)`: Mesaj gönder
- `generateSapisidHash(sapisid)`: SAPISIDHASH oluştur

### ChatBotService.kt
- Arka plan servisi
- Polling mekanizması (5 saniyede bir)
- Komut işleme
- Foreground notification

### ChatBotViewModel.kt
- UI state yönetimi
- Komut listesi
- Kullanıcı istatistikleri
- Cooldown yönetimi

### ChatBotPlugin.java
- Capacitor plugin
- `startService()`: Servisi başlat
- `stopService()`: Servisi durdur
- `setVideoId(videoId)`: Video ID ayarla
- `getVideoId()`: Video ID al

### ChatBotModels.kt
- Data sınıfları
- Enum'lar
- Extension fonksiyonlar

## Kullanım

### 1. Video ID Ayarla
```typescript
import { ChatBot } from './plugins/ChatBot';

await ChatBot.setVideoId({ videoId: 'YOUR_VIDEO_ID' });
```

### 2. Servisi Başlat
```typescript
await ChatBot.startService();
```

### 3. Servisi Durdur
```typescript
await ChatBot.stopService();
```

### 4. Servis Durumunu Kontrol Et
```typescript
const { isRunning } = await ChatBot.isServiceRunning();
```

## Komut Sistemi

### Komut Türleri
- `EXACT_MATCH`: Tam eşleşme (!komut)
- `CONTAINS`: İçerir (merhaba)
- `STARTS_WITH`: İle başlar (!)
- `REGEX`: Regex pattern
- `KEYWORD_LIST`: Anahtar kelime listesi (teşekkür,sağol,thanks)

### Koşullar
- `NONE`: Koşul yok
- `MODERATOR_ONLY`: Sadece moderatörler
- `MEMBER_ONLY`: Sadece üyeler
- `VERIFIED_ONLY`: Sadece onaylı hesaplar
- `NEW_VIEWER`: Yeni izleyiciler (< 3 mesaj)
- `REGULAR_VIEWER`: Düzenli izleyiciler (>= 10 mesaj)
- `FIRST_TIME_CHATTER`: İlk kez yazanlar

### Değişkenler
- `{user}`: Kullanıcı adı
- `{message}`: Mesaj içeriği
- `{time}`: Saat (HH:mm)
- `{messageCount}`: Kullanıcının toplam mesaj sayısı
- `{random1-100}`: 1-100 arası rastgele sayı
- `{viewerCount}`: İzleyici sayısı

### Örnek Komutlar
```kotlin
ChatCommand(
    id = "1",
    trigger = "!merhaba",
    response = "Merhaba {user}! Hoş geldin!",
    triggerType = TriggerType.EXACT_MATCH,
    condition = CommandCondition.NONE,
    enabled = true,
    cooldown = 5000L
)

ChatCommand(
    id = "2",
    trigger = "teşekkür,sağol,thanks",
    response = "Rica ederim {user}!",
    triggerType = TriggerType.KEYWORD_LIST,
    condition = CommandCondition.NONE,
    enabled = true,
    cooldown = 10000L
)
```

## Cooldown Sistemi
- Global cooldown: 2 saniye (tüm komutlar için)
- Komut cooldown: Komut bazlı (varsayılan 5 saniye)
- Kullanıcı cooldown: Kullanıcı bazlı (varsayılan 10 saniye)
- Moderatör bypass: Moderatörler cooldown'dan muaf

## Spam Koruması
- Dakikada maksimum mesaj sayısı (varsayılan 20)
- Kullanıcı bazlı takip
- Otomatik engelleme

## Limitler
- Mesaj okuma: Sınırsız (ücretsiz)
- Mesaj gönderme: SAPISID cookie gerekli
- Polling aralığı: 5 saniye (önerilen)
- Rate limiting: Komut bazlı cooldown

## Notlar
- Video canlı yayında olmalı
- Video ID doğru olmalı
- Mesaj göndermek için SAPISID cookie gerekli (şu an sadece okuma çalışıyor)
- SAPISID cookie almak için kullanıcının YouTube'da oturum açmış olması gerekir

## Sonraki Adımlar
1. UI oluştur (video ID girişi, komut editörü)
2. SAPISID cookie alma mekanizması ekle (WebView veya manuel)
3. Test et
4. APK build et

## Test
```bash
# Logları izle
adb logcat -s YouTubeInternalApi:V ChatMonitor:V ChatBot:V ChatBotVM:V
```

## Avantajlar
- WebView OAuth sorunları yok
- Tamamen ücretsiz
- Sınırsız mesaj okuma
- Güvenilir
- Kolay kullanım

## Dezavantajlar
- Mesaj göndermek için SAPISID cookie gerekli
- Unofficial API (YouTube değiştirebilir)
- Rate limiting gerekebilir
