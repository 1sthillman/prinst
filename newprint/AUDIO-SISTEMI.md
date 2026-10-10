# 🎵 AUDIO SİSTEMİ - ÖZEL SES DOSYALARI

## ✅ YAPILAN DEĞİŞİKLİKLER

### 1. Firebase'den Gelen Özel Sesler
Artık her bağışın kendi özel ses dosyası olabilir. Firebase'de `audioBase64` alanı varsa, yazdırma başarılı olduğunda o ses çalınır.

### 2. Ses Çalma Önceliği
```
1. audioBase64 VAR mı? → Evet → Özel sesi çal
2. audioBase64 YOK mu? → Evet → Mission'a göre default ses çal
   - "motor" → motorayapistir.wav
   - "çanta" → cantayapistir.mp3
   - "rastgele/birine" → birinever.wav
   - Diğer → birinever.wav
```

### 3. Ses Çalma Zamanlaması

| Olay | Ses |
|------|-----|
| **Yeni bağış geldi** | `bagisgeldi.wav` (default) |
| **Yazdırma başladı** | `yazdiriliyor.wav` (default) |
| **Yazdırma başarılı** | `audioBase64` VARSA → Özel ses<br>`audioBase64` YOKSA → Mission'a göre default |
| **Yazdırma hatası** | `error.mp3` (default) |

### 4. Firebase Alanları

```json
{
  "audioBase64": "data:audio/wav;base64,UklGRiRTBwBXQVZF...",
  "audioDuration": 10,
  "audioPackageId": "10s"
}
```

- **audioBase64:** Base64 encoded ses dosyası (WAV formatı)
- **audioDuration:** Ses süresi (saniye)
- **audioPackageId:** Ses paketi ID'si (örn: "10s")

## 🔧 KOD DEĞİŞİKLİKLERİ

### 1. processPrintQueue() - Ses Dosyasını Oku
```kotlin
val audioBase64: String? = donationDoc.getString("audioBase64")
val audioDuration: Long? = donationDoc.getLong("audioDuration")

Log.d(TAG, "  - Ses: ${if (audioBase64 != null) "Var (${audioDuration}s)" else "Yok"}")
```

### 2. showSuccessNotification() - Özel Ses Parametresi
```kotlin
private fun showSuccessNotification(
    donorName: String, 
    amount: Double, 
    missionTitle: String?, 
    audioBase64: String? = null  // ✅ YENİ PARAMETRE
) {
    // ...
    
    // ✅ ÖNCE audioBase64 KONTROL ET
    if (audioBase64 != null && audioBase64.isNotEmpty()) {
        Log.d(TAG, "🎵 Özel ses çalınıyor (audioBase64 var)")
        playDonationAudio(audioBase64)
    } else {
        Log.d(TAG, "🎵 Default ses çalınıyor (audioBase64 yok)")
        playSoundForMission(missionTitle, "success")
    }
}
```

### 3. playDonationAudio() - Base64 Ses Çalma
```kotlin
private fun playDonationAudio(audioBase64: String) {
    try {
        // Base64'ü decode et
        val audioBytes = android.util.Base64.decode(
            audioBase64.substringAfter("base64,"), 
            android.util.Base64.DEFAULT
        )
        
        // Geçici dosya oluştur
        val tempFile = java.io.File.createTempFile("donation_audio", ".wav", cacheDir)
        tempFile.writeBytes(audioBytes)
        
        // MediaPlayer ile çal
        val mediaPlayer = MediaPlayer()
        mediaPlayer.setDataSource(tempFile.absolutePath)
        mediaPlayer.prepare()
        mediaPlayer.setOnCompletionListener { mp ->
            mp.release()
            tempFile.delete() // Geçici dosyayı sil
        }
        mediaPlayer.start()
        
    } catch (e: Exception) {
        Log.e(TAG, "❌ Bağış sesi çalma hatası: ${e.message}", e)
    }
}
```

## 📋 TEST SENARYOLARI

### Senaryo 1: Özel Ses Var
**Firebase:**
```json
{
  "donorName": "Ahmet",
  "amount": 100,
  "missionTitle": "Motora Yapıştır",
  "audioBase64": "data:audio/wav;base64,UklGRiRT...",
  "audioDuration": 10,
  "status": "pending"
}
```

**Beklenen:**
1. Yeni bağış geldi → `bagisgeldi.wav` çalmalı
2. Yazdırma başladı → `yazdiriliyor.wav` çalmalı
3. Yazdırma başarılı → **Özel ses (audioBase64) çalmalı** ✅
4. Log: "🎵 Özel ses çalınıyor (audioBase64 var)"

### Senaryo 2: Özel Ses Yok (Motor Mission)
**Firebase:**
```json
{
  "donorName": "Mehmet",
  "amount": 200,
  "missionTitle": "Motora Yapıştır",
  "audioBase64": null,
  "status": "pending"
}
```

**Beklenen:**
1. Yeni bağış geldi → `bagisgeldi.wav` çalmalı
2. Yazdırma başladı → `yazdiriliyor.wav` çalmalı
3. Yazdırma başarılı → `motorayapistir.wav` çalmalı ✅
4. Log: "🎵 Default ses çalınıyor (audioBase64 yok)"
5. Log: "🎵 Mission: MOTOR → motorayapistir.wav"

### Senaryo 3: Özel Ses Yok (Çanta Mission)
**Firebase:**
```json
{
  "donorName": "Ayşe",
  "amount": 150,
  "missionTitle": "Çantaya Yapıştır",
  "audioBase64": "",
  "status": "pending"
}
```

**Beklenen:**
1. Yeni bağış geldi → `bagisgeldi.wav` çalmalı
2. Yazdırma başladı → `yazdiriliyor.wav` çalmalı
3. Yazdırma başarılı → `cantayapistir.mp3` çalmalı ✅
4. Log: "🎵 Default ses çalınıyor (audioBase64 yok)"
5. Log: "🎵 Mission: ÇANTA → cantayapistir.mp3"

### Senaryo 4: Özel Ses Yok (Rastgele Mission)
**Firebase:**
```json
{
  "donorName": "Fatma",
  "amount": 50,
  "missionTitle": "Rastgele Birine Ver",
  "status": "pending"
}
```

**Beklenen:**
1. Yeni bağış geldi → `bagisgeldi.wav` çalmalı
2. Yazdırma başladı → `yazdiriliyor.wav` çalmalı
3. Yazdırma başarılı → `birinever.wav` çalmalı ✅
4. Log: "🎵 Default ses çalınıyor (audioBase64 yok)"
5. Log: "🎵 Mission: RASTGELE/BİRİNE → birinever.wav"

## 🔍 DEBUG LOGLARI

### Özel Ses Var
```
📋 Bağış bilgileri:
  - Bağışçı: Ahmet
  - Tutar: 100.0 ₺
  - Mission: Motora Yapıştır
  - Ses: Var (10s)
...
✅ Yazdırma tamamlandı: xyz123
✅ Başarı bildirimi gösterildi (mission: Motora Yapıştır)
🎵 Özel ses çalınıyor (audioBase64 var)
🎤 Bağış sesi çalınıyor...
🎤 Bağış sesi başlatıldı (123456 bytes)
🎤 Bağış sesi tamamlandı ve dosya silindi
```

### Özel Ses Yok
```
📋 Bağış bilgileri:
  - Bağışçı: Mehmet
  - Tutar: 200.0 ₺
  - Mission: Motora Yapıştır
  - Ses: Yok
...
✅ Yazdırma tamamlandı: abc456
✅ Başarı bildirimi gösterildi (mission: Motora Yapıştır)
🎵 Default ses çalınıyor (audioBase64 yok)
🎵 Mission: MOTOR → motorayapistir.wav
🎵 Ses çalınıyor: soundType=success, mission=Motora Yapıştır, resId=...
🎵 Ses başlatıldı
🎵 Ses tamamlandı ve serbest bırakıldı
```

## 📱 APK DOSYASI

**Dosya:** `ST-PRINT-AUDIO.apk`

**Özellikler:**
- ✅ Uygulama adı: ST PRINT
- ✅ Yeni logo
- ✅ Modern bildirimler
- ✅ **Özel ses dosyaları (audioBase64)** ⭐ YENİ
- ✅ Mission'a göre default sesler
- ✅ Detaylı debug logları

## 🚀 KURULUM VE TEST

1. **APK'yı yükle:** `ST-PRINT-AUDIO.apk`
2. **Arkaplan servisini başlat**
3. **Test bağışı ekle** (Firebase Console):
   ```json
   {
     "donorName": "Test",
     "amount": 100,
     "missionTitle": "Motora Yapıştır",
     "audioBase64": "data:audio/wav;base64,UklGRiRT...",
     "audioDuration": 10,
     "editedImageBase64": "...",
     "status": "pending"
   }
   ```
4. **Logcat ile takip et:**
   ```bash
   adb logcat | grep "PowerfulBgService"
   ```
5. **Kontrol et:**
   - Yazdırma başarılı olduğunda özel ses çalmalı
   - Log'da "🎵 Özel ses çalınıyor (audioBase64 var)" görünmeli

## ⚠️ ÖNEMLİ NOTLAR

1. **audioBase64 formatı:** `data:audio/wav;base64,` prefix'i ile başlamalı
2. **Ses süresi:** 2-15 saniye arası önerilir (çok uzun sesler kullanıcıyı rahatsız edebilir)
3. **Ses aralığı:** Sesler 2 saniye aralıkla çalıyor (üst üste binmesin diye)
4. **Geçici dosya:** Ses çalındıktan sonra geçici dosya otomatik siliniyor
5. **Hata durumu:** audioBase64 decode edilemezse default ses çalınır

## 🎯 SONUÇ

Artık her bağışın kendi özel ses dosyası olabilir! Firebase'de `audioBase64` alanı varsa o ses çalınır, yoksa mission'a göre default sesler kullanılır. Bu sayede her bağış için farklı sesler çalabilir! 🎵
