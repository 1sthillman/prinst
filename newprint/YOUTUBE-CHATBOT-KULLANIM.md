# YouTube Chat Bot - Kullanım Rehberi

## Hızlı Başlangıç

### 1. Video ID'yi Ayarla
Canlı yayın yapan videonun ID'sini ayarla:

```typescript
import { ChatBot } from './plugins/ChatBot';

// Video URL: https://www.youtube.com/watch?v=ABC123XYZ
// Video ID: ABC123XYZ

await ChatBot.setVideoId({ videoId: 'ABC123XYZ' });
```

### 2. Servisi Başlat
```typescript
await ChatBot.startService();
```

### 3. Logları İzle
```bash
adb logcat -s YouTubeInternalApi:V ChatMonitor:V ChatBot:V ChatBotVM:V
```

## Komut Ekleme

### Basit Komut
```kotlin
ChatCommand(
    id = "1",
    trigger = "!merhaba",
    response = "Merhaba {user}! Hoş geldin!",
    triggerType = TriggerType.EXACT_MATCH,
    condition = CommandCondition.NONE,
    enabled = true,
    cooldown = 5000L // 5 saniye
)
```

### Anahtar Kelime Listesi
```kotlin
ChatCommand(
    id = "2",
    trigger = "teşekkür,teşekkürler,sağol,thanks",
    response = "Rica ederim {user}!",
    triggerType = TriggerType.KEYWORD_LIST,
    condition = CommandCondition.NONE,
    enabled = true,
    cooldown = 10000L
)
```

### Moderatör Komutu
```kotlin
ChatCommand(
    id = "3",
    trigger = "!ban",
    response = "Kullanıcı banlandı!",
    triggerType = TriggerType.STARTS_WITH,
    condition = CommandCondition.MODERATOR_ONLY,
    enabled = true,
    cooldown = 0L // Cooldown yok
)
```

### Yeni İzleyici Karşılama
```kotlin
ChatCommand(
    id = "4",
    trigger = ".*", // Her mesaj
    response = "Hoş geldin {user}! İlk mesajın için teşekkürler!",
    triggerType = TriggerType.REGEX,
    condition = CommandCondition.FIRST_TIME_CHATTER,
    enabled = true,
    cooldown = 0L,
    singleTrigger = true // Sadece bir kez tetikle
)
```

## Değişkenler

### Kullanılabilir Değişkenler
- `{user}`: Kullanıcı adı
- `{message}`: Mesaj içeriği
- `{time}`: Saat (HH:mm)
- `{messageCount}`: Kullanıcının toplam mesaj sayısı
- `{random1-100}`: 1-100 arası rastgele sayı
- `{viewerCount}`: İzleyici sayısı

### Örnek Kullanım
```kotlin
response = "Merhaba {user}! Saat {time}. Bu senin {messageCount}. mesajın!"
// Çıktı: "Merhaba Ahmet! Saat 14:30. Bu senin 5. mesajın!"
```

## Cooldown Sistemi

### Global Cooldown
Tüm komutlar için minimum bekleme süresi:
```kotlin
settings.globalCooldown = 2000L // 2 saniye
```

### Komut Cooldown
Her komut için ayrı cooldown:
```kotlin
command.cooldown = 5000L // 5 saniye
```

### Kullanıcı Cooldown
Her kullanıcı için minimum bekleme süresi:
```kotlin
settings.perUserCooldown = 10000L // 10 saniye
```

### Moderatör Bypass
Moderatörler cooldown'dan muaf:
```kotlin
settings.enableModeratorBypass = true
```

## Spam Koruması

### Dakikada Maksimum Mesaj
```kotlin
settings.maxMessagesPerMinute = 20
settings.enableSpamProtection = true
```

## Test Senaryoları

### 1. Mesaj Okuma Testi
```bash
# Logları izle
adb logcat -s ChatMonitor:V

# Beklenen çıktı:
# ChatMonitor: Mesaj alindi: Ahmet: Merhaba!
# ChatMonitor: Mesaj alindi: Mehmet: Nasılsın?
```

### 2. Komut Testi
```bash
# Chat'e "!merhaba" yaz
# Beklenen çıktı:
# ChatBot: Komut kontrol ediliyor: !merhaba (enabled: true)
# ChatBot: Tetikleyici: true
# ChatBot: Kosul: true
# ChatBot: Cooldown: true
# ChatBot: ✓ TUM KONTROLLER GECTI - Yanit gonderiliyor!
```

### 3. Cooldown Testi
```bash
# Chat'e 2 kez "!merhaba" yaz (5 saniye içinde)
# İlk mesaj: Yanıt gelir
# İkinci mesaj: Cooldown nedeniyle yanıt gelmez
```

## Sorun Giderme

### Video ID Bulunamadı
```
ChatMonitor: Video ID bulunamadi
```
Çözüm: `ChatBot.setVideoId()` ile video ID'yi ayarla

### Live Chat Bulunamadı
```
YouTubeInternalApi: Live chat bulunamadi - video canli degil olabilir
```
Çözüm: Video canlı yayında olmalı

### Continuation Token Alınamadı
```
YouTubeInternalApi: Continuation token alinamadi
```
Çözüm: Video ID'yi kontrol et, video canlı olmalı

### Mesaj Gönderilemedi
```
ChatMonitor: Live chat ID bulunamadi
```
Çözüm: Video ID'yi ayarla ve servisi yeniden başlat

### SAPISID Cookie Bulunamadı
```
YouTubeInternalApi: SAPISID cookie bulunamadi
```
Not: Şu an sadece mesaj okuma çalışıyor, mesaj gönderme için SAPISID cookie gerekli

## Performans

### Polling Aralığı
Varsayılan: 5 saniye
```kotlin
delay(5000) // 5 saniye bekle
```

### Hata Durumunda Bekleme
Varsayılan: 10 saniye
```kotlin
delay(10000) // Hata durumunda 10 saniye bekle
```

### Rate Limiting
Mesajlar arası rastgele gecikme:
```kotlin
command.minDelay = 500L  // Minimum 0.5 saniye
command.maxDelay = 2000L // Maksimum 2 saniye
```

## Öneriler

### 1. Cooldown Ayarları
- Global cooldown: 2-5 saniye
- Komut cooldown: 5-30 saniye
- Kullanıcı cooldown: 10-60 saniye

### 2. Spam Koruması
- Dakikada maksimum 20 mesaj
- Moderatör bypass aktif

### 3. Komut Öncelikleri
- Moderatör komutları: Yüksek öncelik
- Genel komutlar: Normal öncelik
- Karşılama mesajları: Düşük öncelik

### 4. Polling Aralığı
- Normal: 5 saniye
- Yoğun chat: 3 saniye
- Düşük aktivite: 10 saniye

## Örnek Komut Seti

```kotlin
// Karşılama
ChatCommand(
    id = "welcome",
    trigger = ".*",
    response = "Hoş geldin {user}!",
    triggerType = TriggerType.REGEX,
    condition = CommandCondition.FIRST_TIME_CHATTER,
    enabled = true,
    cooldown = 0L,
    singleTrigger = true
)

// Teşekkür
ChatCommand(
    id = "thanks",
    trigger = "teşekkür,teşekkürler,sağol,thanks,thx",
    response = "Rica ederim {user}!",
    triggerType = TriggerType.KEYWORD_LIST,
    condition = CommandCondition.NONE,
    enabled = true,
    cooldown = 10000L
)

// Komutlar
ChatCommand(
    id = "commands",
    trigger = "!komutlar",
    response = "Kullanılabilir komutlar: !merhaba, !info, !social",
    triggerType = TriggerType.EXACT_MATCH,
    condition = CommandCondition.NONE,
    enabled = true,
    cooldown = 30000L
)

// Sosyal Medya
ChatCommand(
    id = "social",
    trigger = "!social",
    response = "Twitter: @example | Instagram: @example",
    triggerType = TriggerType.EXACT_MATCH,
    condition = CommandCondition.NONE,
    enabled = true,
    cooldown = 60000L
)

// Moderatör Komutu
ChatCommand(
    id = "clear",
    trigger = "!clear",
    response = "Chat temizlendi!",
    triggerType = TriggerType.EXACT_MATCH,
    condition = CommandCondition.MODERATOR_ONLY,
    enabled = true,
    cooldown = 0L
)
```

## Notlar
- Video canlı yayında olmalı
- Video ID doğru olmalı
- Mesaj okuma tamamen ücretsiz ve sınırsız
- Mesaj gönderme şu an çalışmıyor (SAPISID cookie gerekli)
- Polling 5 saniyede bir yapılır
- Cooldown sistemi spam'i önler
