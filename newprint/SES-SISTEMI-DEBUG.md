# 🎵 SES SİSTEMİ DEBUG VERSİYONU

## ✅ YAPILAN DEĞİŞİKLİKLER

### 1. Detaylı Log Eklendi
Her ses çalma işleminde detaylı log eklendi:
- Hangi ses tipi çalıyor (donation, printing, success, error)
- Hangi mission için çalıyor
- Hangi ses dosyası seçildi

### 2. Mission Kontrolü İyileştirildi
"Rastgele Birine Ver" mission'ı için özel kontrol eklendi:

```kotlin
when {
    missionTitle?.contains("motor", ignoreCase = true) == true -> {
        Log.d(TAG, "🎵 Mission: MOTOR → motorayapistir.wav")
        R.raw.motorayapistir
    }
    missionTitle?.contains("çanta", ignoreCase = true) == true -> {
        Log.d(TAG, "🎵 Mission: ÇANTA → cantayapistir.mp3")
        R.raw.cantayapistir
    }
    missionTitle?.contains("canta", ignoreCase = true) == true -> {
        Log.d(TAG, "🎵 Mission: CANTA → cantayapistir.mp3")
        R.raw.cantayapistir
    }
    missionTitle?.contains("rastgele", ignoreCase = true) == true || 
    missionTitle?.contains("birine", ignoreCase = true) == true -> {
        Log.d(TAG, "🎵 Mission: RASTGELE/BİRİNE → birinever.wav")
        R.raw.birinever
    }
    else -> {
        Log.d(TAG, "🎵 Mission: DİĞER ($missionTitle) → birinever.wav (default)")
        R.raw.birinever // Default başarı sesi
    }
}
```

## 🎵 SES EŞLEŞTİRMESİ

### Mission'a Göre Sesler (Başarılı Yazdırma)

| Mission Title | Kontrol | Ses Dosyası | Açıklama |
|--------------|---------|-------------|----------|
| "Motora Yapıştır" | `contains("motor")` | `motorayapistir.wav` | Motor mission'ı için özel ses |
| "Çantaya Yapıştır" | `contains("çanta")` veya `contains("canta")` | `cantayapistir.mp3` | Çanta mission'ı için özel ses |
| "Rastgele Birine Ver" | `contains("rastgele")` veya `contains("birine")` | `birinever.wav` | Rastgele mission'ı için özel ses |
| Diğer | - | `birinever.wav` | Default başarı sesi |

### Bildirim Tiplerine Göre Sesler

| Bildirim Tipi | Ses Dosyası | Ne Zaman Çalıyor |
|--------------|-------------|------------------|
| **Yeni Bağış** | `bagisgeldi.wav` | Firestore'da yeni bağış eklendi |
| **Yazdırılıyor** | `yazdiriliyor.wav` | Yazdırma işlemi başladı |
| **Başarılı** | Mission'a göre (yukarıdaki tablo) | Yazdırma başarıyla tamamlandı |
| **Hata** | `error.mp3` | Yazdırma hatası oluştu |

## 📋 SES DOSYALARI

### Android Res Klasörü
`app/android/app/src/main/res/raw/`
- ✅ `bagisgeldi.wav` (1.8 MB)
- ✅ `birinever.wav` (1.8 MB)
- ✅ `cantayapistir.mp3` (1.0 MB)
- ✅ `error.mp3` (966 KB)
- ✅ `motorayapistir.wav` (1.3 MB)
- ✅ `yazdiriliyor.wav` (1.2 MB)

### Orijinal Ses Klasörü
`asset/`
- ✅ `bağısgeldi.wav`
- ✅ `birinever.wav`
- ✅ `cantayapıstır.mp3`
- ✅ `error.mp3`
- ✅ `motorayapıstır.wav`
- ✅ `yazdiriliyor.wav`

## 🔍 DEBUG LOGLARI

APK'yı yükledikten sonra logcat'te şu logları göreceksin:

```
🎵 Ses tipi: DONATION → bagisgeldi.wav
🎵 Ses çalınıyor: soundType=donation, mission=Çantaya Yapıştır, resId=...

🎵 Ses tipi: PRINTING → yazdiriliyor.wav
🎵 Ses çalınıyor: soundType=printing, mission=Çantaya Yapıştır, resId=...

🎵 Mission: ÇANTA → cantayapistir.mp3
🎵 Ses çalınıyor: soundType=success, mission=Çantaya Yapıştır, resId=...
🎵 Ses tamamlandı ve serbest bırakıldı
```

## 📱 TEST SENARYOLARI

### 1. Çantaya Yapıştır Mission
1. Yeni bağış geldiğinde → `bagisgeldi.wav` çalmalı
2. Yazdırma başladığında → `yazdiriliyor.wav` çalmalı
3. Yazdırma başarılı olduğunda → `cantayapistir.mp3` çalmalı

### 2. Motora Yapıştır Mission
1. Yeni bağış geldiğinde → `bagisgeldi.wav` çalmalı
2. Yazdırma başladığında → `yazdiriliyor.wav` çalmalı
3. Yazdırma başarılı olduğunda → `motorayapistir.wav` çalmalı

### 3. Rastgele Birine Ver Mission
1. Yeni bağış geldiğinde → `bagisgeldi.wav` çalmalı
2. Yazdırma başladığında → `yazdiriliyor.wav` çalmalı
3. Yazdırma başarılı olduğunda → `birinever.wav` çalmalı

### 4. Hata Durumu
1. Yazdırma hatası olduğunda → `error.mp3` çalmalı

## 🚀 KURULUM

1. Eski uygulamayı kaldır
2. `printpro-ses-debug.apk` dosyasını yükle
3. Gerekli izinleri ver
4. Arkaplan servisini başlat
5. Test bağışları gönder
6. Logcat'te sesleri kontrol et:
   ```bash
   adb logcat | grep "PowerfulBgService"
   ```

## ⚠️ DİKKAT

- Sesler 2 saniye aralıkla çalıyor (üst üste binmesin diye)
- Her ses çalma işlemi loglanıyor
- Mission title case-insensitive kontrol ediliyor (büyük/küçük harf fark etmez)
- Türkçe karakterler hem "ç" hem "c" olarak kontrol ediliyor

## 📊 BEKLENEN SONUÇ

Her mission için doğru ses çalmalı:
- ✅ "Çantaya Yapıştır" → cantayapistir.mp3
- ✅ "Motora Yapıştır" → motorayapistir.wav
- ✅ "Rastgele Birine Ver" → birinever.wav
- ✅ Diğer mission'lar → birinever.wav (default)

Loglar'da hangi sesin çaldığını görebilirsin!
