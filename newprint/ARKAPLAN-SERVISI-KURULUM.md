# 📱 GÜÇLÜ ARKA PLAN SERVİSİ - Kurulum Rehberi

## 🎯 AMAÇ

Uygulama kapalıyken ve kilitleme ekranında bile:
- Yeni bağışları dinle
- Otomatik yazdır
- Farklı seslerle bildir (yeni bağış, başarı, hata)

## ⚙️ KURULUM ADIMLARI

### 1. Pil Optimizasyonunu Kapat (ÇOK ÖNEMLİ!)

**Neden?** Android, pil tasarrufu için arka plan uygulamalarını öldürür. Bu ayar servisi korur.

**Nasıl?**
1. Ayarlar → Uygulamalar → PrintPro
2. Pil → Pil kullanımı
3. "Sınırsız" seçeneğini seç

**Alternatif yol:**
1. Ayarlar → Pil → Pil optimizasyonu
2. "Tüm uygulamalar" → PrintPro
3. "Optimize etme" seçeneğini kapat

**Kontrol:**
```bash
adb shell dumpsys deviceidle whitelist | grep printpro
```

### 2. Otomatik Başlatmayı Aç

**Xiaomi/MIUI:**
1. Güvenlik → İzinler → Otomatik başlatma
2. PrintPro → Aç

**Huawei/EMUI:**
1. Ayarlar → Uygulamalar → PrintPro
2. Başlatma → Manuel yönet
3. Otomatik başlatma → Aç
4. İkincil başlatma → Aç
5. Arka planda çalış → Aç

**Samsung:**
1. Ayarlar → Uygulamalar → PrintPro
2. Pil → Arka plan kullanımı sınırları
3. "Sınırsız" seçeneğini seç

### 3. Bildirimleri Aç

**Android 13+:**
1. Ayarlar → Bildirimler → PrintPro
2. Tüm bildirimlere izin ver

**Bildirim Kanalları:**
- Arka Plan Servisi (sessiz, sürekli)
- Yazdırma Başarılı (bildirim sesi)
- Yazdırma Hatası (alarm sesi)

### 4. Bluetooth İzinlerini Ver

**Android 12+:**
1. Ayarlar → Uygulamalar → PrintPro → İzinler
2. Yakındaki cihazlar → İzin ver

**Android 11 ve altı:**
1. Konum → İzin ver (Bluetooth için gerekli)

## 🚀 SERVİSİ BAŞLATMA

### Uygulama İçinden
1. ST sayfasına git
2. "Güçlü Arka Plan Servisi" kartını bul
3. "Başlat" butonuna bas
4. Bildirim çubuğunda "🔥 Güçlü Arka Plan Servisi" görünecek

### Manuel (ADB)
```bash
adb shell am start-foreground-service com.mxw01.printpro/.printer.PowerfulBackgroundService
```

## ✅ KONTROL

### Servis Çalışıyor mu?
```bash
adb shell dumpsys activity services | grep PowerfulBackgroundService
```

Çıktı:
```
ServiceRecord{...} com.mxw01.printpro/.printer.PowerfulBackgroundService
```

### Logları İzle
```bash
adb logcat PowerfulBgService:D *:S
```

Görmek istediğiniz:
```
✅ WakeLock alındı (PARTIAL_WAKE_LOCK, süresiz)
✅ Pil optimizasyonu KAPALI - Servis korunuyor
✅ Firestore dinleyici kuruldu
✅ Dinleniyor
```

### Bildirim Çubuğunda
```
🔥 Güçlü Arka Plan Servisi
✅ Dinleniyor
```

## 🔔 BİLDİRİM SESLERİ

### Yeni Bağış
- **Ses**: Standart bildirim sesi
- **Titreşim**: Çift (300ms + 300ms)
- **Mesaj**: "💰 Yeni Bağış! - Ahmet - 50 ₺"

### Yazdırma Başarılı
- **Ses**: Standart bildirim sesi
- **Titreşim**: Çift (300ms + 300ms)
- **Mesaj**: "✅ Yazdırma Başarılı - Ahmet - 50 ₺ yazdırıldı"

### Yazdırma Hatası
- **Ses**: Alarm sesi (daha yüksek)
- **Titreşim**: Üçlü (500ms + 500ms + 500ms)
- **Mesaj**: "❌ Yazdırma Hatası - Ahmet - Yazıcıya bağlanılamadı"

## 🧪 TEST SENARYOLARI

### Test 1: Kilitleme Ekranında
1. Servisi başlat
2. Telefonu kilitle
3. Firebase'e test bağışı ekle
4. Beklenen:
   - Bildirim sesi çalar
   - Ekranda bildirim görünür
   - Yazdırma başlar
   - Başarı/hata bildirimi gelir

### Test 2: Uygulama Kapalıyken
1. Servisi başlat
2. Uygulamayı kapat (swipe ile)
3. Firebase'e test bağışı ekle
4. Beklenen:
   - Aynı davranış (Test 1 gibi)

### Test 3: Telefon Yeniden Başlatma
1. Servisi başlat
2. Telefonu yeniden başlat
3. Beklenen:
   - Servis otomatik başlar
   - Bildirim çubuğunda görünür

### Test 4: Hata Durumu
1. Bluetooth'u kapat
2. Firebase'e test bağışı ekle
3. Beklenen:
   - Alarm sesi çalar
   - "❌ Yazdırma Hatası" bildirimi

## ⚠️ SORUN GİDERME

### Servis Duruyor
**Sebep**: Pil optimizasyonu açık
**Çözüm**: Adım 1'i tekrar yap

### Bildirim Gelmiyor
**Sebep**: Bildirim izni yok
**Çözüm**: Adım 3'ü tekrar yap

### Bluetooth Bağlanamıyor
**Sebep**: Bluetooth izni yok
**Çözüm**: Adım 4'ü tekrar yap

### Telefon Yeniden Başlatınca Çalışmıyor
**Sebep**: Otomatik başlatma kapalı
**Çözüm**: Adım 2'yi tekrar yap

### Loglar
```bash
# Tüm logları göster
adb logcat PowerfulBgService:D Capacitor:D *:S

# Sadece hataları göster
adb logcat PowerfulBgService:E *:S

# Bluetooth loglarını da göster
adb logcat PowerfulBgService:D BluetoothGatt:D *:S
```

## 📊 PERFORMANS

### Pil Kullanımı
- **WakeLock**: Minimal CPU kullanımı
- **Foreground Service**: Sistem koruması
- **Tahmini**: %2-5 pil/gün (idle durumda)

### Bellek Kullanımı
- **Servis**: ~20-30 MB
- **Firebase**: ~10-15 MB
- **Toplam**: ~30-45 MB

### Ağ Kullanımı
- **Firebase Snapshot**: Gerçek zamanlı (WebSocket)
- **Tahmini**: ~1-2 MB/gün

## 🎯 ÖNEMLİ NOTLAR

1. **Pil optimizasyonu MUTLAKA kapatılmalı** - En önemli adım!
2. **Bildirim sesleri farklı** - Başarı ve hata ayırt edilebilir
3. **Kilitleme ekranında çalışır** - PARTIAL_WAKE_LOCK sayesinde
4. **Otomatik yeniden başlar** - START_STICKY + BootReceiver
5. **Hata durumunda devam eder** - Bir hata tüm kuyruğu durdurmaz

## 🚀 SONUÇ

Kurulum tamamlandığında:
- ✅ Uygulama kapalıyken çalışır
- ✅ Kilitleme ekranında çalışır
- ✅ Telefon yeniden başlatınca otomatik başlar
- ✅ 3 farklı bildirim sesi (yeni bağış, başarı, hata)
- ✅ Pil dostu (optimize edilmiş)
- ✅ Güvenilir (sistem korumalı)

**Test et ve kullan!** 🎉
