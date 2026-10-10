# 🔊 AUDIO FOCUS SİSTEMİ - KESİNTİSİZ SES ÇALMA

## ❌ SORUN
Sesli bağış çalarken bildirim sesleri devreye giriyor ve bağış sesi yarıda kesiliyor. Kullanıcı sesi tam olarak duyamıyor.

## ✅ ÇÖZÜM: AUDIO FOCUS

Android'de **Audio Focus** sistemi, hangi uygulamanın ses çalma önceliğine sahip olduğunu yönetir. Audio Focus alındığında:

- ✅ Diğer uygulamalar ses seviyesini düşürür veya durdurur
- ✅ Bildirim sesleri bağış sesini kesmez
- ✅ Ses kesintisiz çalar
- ✅ Ses bittiğinde focus otomatik bırakılır

## 🎯 YAPILAN DEĞİŞİKLİKLER

### 1. Import'lar Eklendi
```kotlin
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
```

### 2. Bağış Sesi Çalma - Audio Focus ile

#### `playDonationAudio()` Fonksiyonu

```kotlin
// ✅ AUDIO MANAGER
val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager

// ✅ AUDIO FOCUS REQUEST (Android 8.0+)
val audioFocusRequest = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
        )
        .setOnAudioFocusChangeListener { focusChange ->
            when (focusChange) {
                AudioManager.AUDIOFOCUS_LOSS -> {
                    // Kalıcı kayıp - durdur
                    mediaPlayer.pause()
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    // Geçici kayıp - duraklat
                    mediaPlayer.pause()
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    // Ses seviyesini düşür ama devam et
                    mediaPlayer.setVolume(0.3f, 0.3f)
                }
                AudioManager.AUDIOFOCUS_GAIN -> {
                    // Odak geri geldi - devam et
                    mediaPlayer.setVolume(1.0f, 1.0f)
                    if (!mediaPlayer.isPlaying) {
                        mediaPlayer.start()
                    }
                }
            }
        }
        .build()
} else {
    null
}

// ✅ AUDIO FOCUS AL
val focusResult = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioFocusRequest != null) {
    audioManager.requestAudioFocus(audioFocusRequest)
} else {
    @Suppress("DEPRECATION")
    audioManager.requestAudioFocus(
        null,
        AudioManager.STREAM_MUSIC,
        AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
    )
}

// ✅ AUDIO ATTRIBUTES - Yüksek öncelik
if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
    mediaPlayer.setAudioAttributes(
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
    )
}

// ✅ SES SEVİYESİ - Maksimum
mediaPlayer.setVolume(1.0f, 1.0f)

// ✅ SES BİTTİĞİNDE FOCUS BIRAK
mediaPlayer.setOnCompletionListener { mp ->
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioFocusRequest != null) {
        audioManager.abandonAudioFocusRequest(audioFocusRequest)
    } else {
        @Suppress("DEPRECATION")
        audioManager.abandonAudioFocus(null)
    }
    mp.release()
}
```

### 3. Mission Sesleri - Audio Focus ile

#### `playSoundForMission()` Fonksiyonu

```kotlin
// ✅ AUDIO MANAGER
val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager

// ✅ AUDIO FOCUS REQUEST (Bildirim sesi için)
val audioFocusRequest = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()
} else {
    null
}

// ✅ AUDIO FOCUS AL
val focusResult = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioFocusRequest != null) {
    audioManager.requestAudioFocus(audioFocusRequest)
} else {
    @Suppress("DEPRECATION")
    audioManager.requestAudioFocus(
        null,
        AudioManager.STREAM_NOTIFICATION,
        AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
    )
}
```

## 📊 AUDIO FOCUS TİPLERİ

### 1. `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`
- **Kullanım**: Kısa süreli sesler (bildirimler, mission sesleri)
- **Davranış**: Diğer sesler devam eder ama ses seviyesi düşer
- **Örnek**: "Motor yapıştır" sesi

### 2. `AUDIOFOCUS_GAIN_TRANSIENT`
- **Kullanım**: Orta süreli sesler
- **Davranış**: Diğer sesler duraklat
- **Örnek**: Kısa müzik parçaları

### 3. `AUDIOFOCUS_GAIN`
- **Kullanım**: Uzun süreli sesler (müzik çalar)
- **Davranış**: Diğer sesler tamamen durdurulur
- **Örnek**: Müzik uygulamaları

## 🎵 AUDIO FOCUS DEĞİŞİKLİKLERİ

### `AUDIOFOCUS_LOSS`
- **Anlamı**: Kalıcı kayıp (başka uygulama müzik çalmaya başladı)
- **Aksiyon**: Sesi durdur

### `AUDIOFOCUS_LOSS_TRANSIENT`
- **Anlamı**: Geçici kayıp (telefon çalıyor)
- **Aksiyon**: Sesi duraklat, focus geri gelince devam et

### `AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK`
- **Anlamı**: Kısa bildirim (WhatsApp mesajı)
- **Aksiyon**: Ses seviyesini düşür (%30), devam et

### `AUDIOFOCUS_GAIN`
- **Anlamı**: Focus geri geldi
- **Aksiyon**: Ses seviyesini normale çevir (%100), devam et

## 🔧 AUDIO ATTRIBUTES

### Bağış Sesi (Media)
```kotlin
AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_MEDIA)
    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
    .build()
```

### Mission Sesi (Notification)
```kotlin
AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
    .build()
```

## 📱 ANDROID VERSİYON DESTEĞİ

### Android 8.0+ (API 26+)
- Modern `AudioFocusRequest` API kullanılır
- Daha detaylı kontrol
- Listener ile dinamik yönetim

### Android 7.1 ve Altı (API 25-)
- Eski `requestAudioFocus()` API kullanılır
- Temel focus yönetimi
- `@Suppress("DEPRECATION")` ile uyarı bastırılır

## 🎯 SONUÇ

Artık sesli bağışlar çalarken:

✅ Bildirim sesleri bağış sesini **KESMİYOR**
✅ Ses **TAM OLARAK** duyuluyor
✅ Ses bittiğinde focus **OTOMATİK** bırakılıyor
✅ Diğer uygulamalarla **UYUMLU** çalışıyor

## 📝 LOG MESAJLARI

```
🎤 Bağış sesi çalınıyor...
✅ Audio focus alındı - Bildirimler sesi kesmeyecek!
🎤 Bağış sesi başlatıldı (123456 bytes) - AUDIO FOCUS AKTİF
🎤 Bağış sesi tamamlandı
✅ Audio focus bırakıldı
🎤 Dosya silindi ve kaynaklar temizlendi
```

## ⚠️ DİKKAT

- Audio Focus **MUTLAKA** bırakılmalı (abandon)
- Aksi halde diğer uygulamalar ses çalamaz
- `onCompletion` ve `onError` listener'larında focus bırakılıyor
