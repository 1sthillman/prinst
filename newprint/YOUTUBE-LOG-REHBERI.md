# 📋 YouTube Monitor - Log Rehberi

## Logları Görüntüleme

### Android Studio Logcat
1. Android Studio'yu aç
2. Logcat sekmesine git
3. Filtre ekle: `YouTubeMonitor` veya `YouTubeScraper`

### ADB Komut Satırı
```bash
# Tüm YouTube logları
adb logcat | grep -i "youtube"

# Sadece YouTubeMonitor
adb logcat | grep "YouTubeMonitor"

# Sadece YouTubeScraper
adb logcat | grep "YouTubeScraper"

# Hata logları
adb logcat *:E | grep -i "youtube"
```

---

## 📊 Log Mesajları

### 🚀 Başlangıç
```
YouTubeMonitor: 🚀 Monitoring başladı - URL: [url]
YouTubeMonitor: 📋 Parse sonucu - valid: true, videoId: [id]
```

### 🔍 Video ID Bulma
```
YouTubeScraper: 🔍 findLiveVideoId başladı
YouTubeScraper: ✓ Video ID direkt bulundu: [id]
```
veya
```
YouTubeScraper: 🔍 Handle ile aranıyor: @[handle]
YouTubeScraper: 📍 Redirect takip ediliyor: [url]
YouTubeScraper: ✓ Final URL: [url]
YouTubeScraper: ✓ Video ID bulundu: [id]
```

### 📥 Sayfa Verisi Alma
```
YouTubeScraper: 📥 fetchPageData başladı - videoId: [id]
YouTubeScraper: 🌐 HTTP GET: [url]
YouTubeScraper: ✓ HTTP başarılı - body uzunluk: [size]
YouTubeScraper: ✓ HTML alındı - uzunluk: [size]
YouTubeScraper: ✓ ytInitialData parse edildi
YouTubeScraper: ✓ Innertube key: [key]
YouTubeScraper: ✓ Client version: [version]
YouTubeScraper: ✓ Continuation token alındı: [token]...
```

### ✅ Başarılı Bağlantı
```
YouTubeMonitor: ✓ Video ID: [id]
YouTubeMonitor: ✓ Page data alındı - continuation: [token]...
YouTubeMonitor: ✓ Session başlatıldı: [sessionId]
```

### 💰 Super Chat Bulundu
```
YouTubeMonitor: 💰 [count] Super Chat bulundu
```

---

## ❌ Hata Mesajları ve Çözümleri

### 1. "Geçersiz YouTube URL'i"
```
YouTubeMonitor: ❌ Geçersiz URL
```
**Sebep:** URL parse edilemedi  
**Çözüm:** Desteklenen formatlardan birini kullanın:
- `https://youtube.com/watch?v=VIDEO_ID`
- `https://youtu.be/VIDEO_ID`
- `https://youtube.com/@handle/live`
- `https://youtube.com/channel/CHANNEL_ID/live`

### 2. "Aktif canlı yayın bulunamadı"
```
YouTubeMonitor: ❌ Video ID bulunamadı
YouTubeScraper: ❌ Final URL'den video ID çıkarılamadı
```
**Sebep:** Kanal şu anda canlı yayında değil  
**Çözüm:** 
- Kanalın canlı yayında olduğundan emin olun
- `/live` URL'sini deneyin
- Direkt video URL'si kullanın

### 3. "Chat verileri alınamadı"
```
YouTubeMonitor: ❌ Page data alınamadı
YouTubeScraper: ❌ HTML alınamadı
```
**Sebep:** İnternet bağlantısı yok veya YouTube erişilemiyor  
**Çözüm:**
- İnternet bağlantısını kontrol edin
- VPN kullanıyorsanız kapatın
- YouTube'un erişilebilir olduğunu kontrol edin

### 4. "Live chat continuation bulunamadı"
```
YouTubeScraper: ❌ Live chat continuation bulunamadı - Canlı yayın aktif değil veya chat kapalı
```
**Sebep:** Canlı chat kapalı veya yayın aktif değil  
**Çözüm:**
- Yayının gerçekten canlı olduğundan emin olun
- Chat'in açık olduğunu kontrol edin
- Replay değil, LIVE yayın olmalı

### 5. "HTTP hatası"
```
YouTubeScraper: ❌ HTTP hatası: [code] [message]
```
**Sebep:** YouTube sunucusu hata döndü  
**Çözüm:**
- 403: Erişim engellendi - VPN deneyin
- 404: Video bulunamadı - URL'yi kontrol edin
- 429: Rate limit - Biraz bekleyin
- 500: YouTube sunucu hatası - Daha sonra deneyin

### 6. "Bağlantı kesildi"
```
YouTubeMonitor: ⚠️ Poll başarısız - retry: [count]/5
YouTubeMonitor: ❌ Max retry aşıldı, yeniden bağlanılıyor...
```
**Sebep:** Geçici bağlantı sorunu  
**Çözüm:**
- Otomatik yeniden bağlanma denenir
- İnternet bağlantısını kontrol edin
- 5 denemeden sonra servis durur

---

## 🔧 Debug İpuçları

### 1. URL Testi
Önce URL'nin geçerli olduğunu test edin:
```
YouTubeMonitor: 📋 Parse sonucu - valid: [true/false]
```

### 2. Video ID Kontrolü
Video ID'nin bulunup bulunmadığını kontrol edin:
```
YouTubeScraper: ✓ Video ID bulundu: [id]
```

### 3. HTML Boyutu
HTML alındıysa boyutu kontrol edin (normal: 500KB+):
```
YouTubeScraper: ✓ HTML alındı - uzunluk: [size]
```

### 4. Continuation Token
Token alındıysa chat aktif demektir:
```
YouTubeScraper: ✓ Continuation token alındı: [token]...
```

### 5. Session ID
Session başladıysa Firebase bağlantısı çalışıyor:
```
YouTubeMonitor: ✓ Session başlatıldı: [sessionId]
```

---

## 📱 Uygulama İçi Loglar

Uygulama arayüzünde gösterilen mesajlar:

1. **"URL çözümleniyor..."** → URL parse ediliyor
2. **"Canlı chat yükleniyor..."** → Video ID bulundu, sayfa verisi alınıyor
3. **"Bağlandı ✓ İzleniyor..."** → Başarılı, chat izleniyor
4. **"Yeniden bağlandı ✓"** → Bağlantı kesildi ama yeniden bağlandı

Hata mesajları:
- **"Geçersiz YouTube URL'i"**
- **"Aktif canlı yayın bulunamadı"**
- **"Chat verileri alınamadı"**
- **"Bağlantı kesildi (X deneme)"**

---

## 🎯 Test Senaryoları

### Senaryo 1: Başarılı Bağlantı
```
✓ URL parse edildi
✓ Video ID bulundu
✓ HTML alındı
✓ ytInitialData parse edildi
✓ Continuation token alındı
✓ Session başlatıldı
→ İzleme başladı
```

### Senaryo 2: Canlı Yayın Yok
```
✓ URL parse edildi
✓ Redirect takip edildi
✓ Final URL alındı
❌ Video ID çıkarılamadı
→ "Aktif canlı yayın bulunamadı"
```

### Senaryo 3: Chat Kapalı
```
✓ URL parse edildi
✓ Video ID bulundu
✓ HTML alındı
✓ ytInitialData parse edildi
❌ Continuation token bulunamadı
→ "Chat verileri alınamadı"
```

### Senaryo 4: İnternet Yok
```
✓ URL parse edildi
✓ Video ID bulundu
❌ HTTP GET başarısız
→ "Chat verileri alınamadı"
```

---

## 🛠️ Sorun Giderme Adımları

1. **Logları kontrol et** → Hangi aşamada hata oluyor?
2. **URL'yi test et** → Tarayıcıda açılıyor mu?
3. **Canlı yayın kontrolü** → Gerçekten LIVE mı?
4. **Chat kontrolü** → Chat açık mı?
5. **İnternet kontrolü** → Bağlantı var mı?
6. **Firebase kontrolü** → Kullanıcı giriş yapmış mı?

---

## 📞 Destek

Sorun devam ediyorsa:
1. Logları kaydedin
2. Kullanılan URL'yi not edin
3. Hata mesajını kopyalayın
4. Cihaz ve Android versiyonunu belirtin
