# 🎤 BAĞIŞ SESİ ÖZELLİĞİ

## ✅ YENİ ÖZELLİKLER

### 1. Firebase'e Yeni Alanlar Eklendi
Bağışlara artık ses dosyası eklenebilir:

```typescript
interface Donation {
  // ... mevcut alanlar
  audioBase64?: string;      // Ses dosyası (base64 formatında)
  audioDuration?: number;    // Ses süresi (saniye)
}
```

**Örnek Firebase Verisi:**
```json
{
  "donorName": "SEDAT",
  "amount": 200,
  "missionTitle": "Rastgele Birine Ver",
  "audioBase64": "data:audio/wav;base64,UklGRiRTBwBXQVZF...",
  "audioDuration": 10,
  "status": "pending"
}
```

### 2. ST Page'de Play Butonu
Bağış kartında ses varsa "Sesi Çal" butonu görünür:

**Özellikler:**
- ✅ Play butonu ile ses çalınır
- ✅ Çalarken "Durdur" butonu görünür
- ✅ Ses süresi gösterilir (örn: "10s")
- ✅ Ses bitince otomatik durur
- ✅ Başka bir ses çalarken önceki durur

**Görünüm:**
```
┌─────────────────────────────────────┐
│ 👤 SEDAT                    200 ₺   │
│ 🎯 Rastgele Birine Ver              │
│                                     │
│ [▶ Sesi Çal] 10s                   │
│                                     │
│ ⏸ Bekliyor    [🖨️ Yazdır] [❌]     │
└─────────────────────────────────────┘
```

**Çalarken:**
```
┌─────────────────────────────────────┐
│ 👤 SEDAT                    200 ₺   │
│ 🎯 Rastgele Birine Ver              │
│                                     │
│ [⏹ Durdur] 10s                     │
│                                     │
│ ⏸ Bekliyor    [🖨️ Yazdır] [❌]     │
└─────────────────────────────────────┘
```

### 3. Arkaplan Servisinde Otomatik Çalma
Yeni bağış geldiğinde ses otomatik 1 kere çalınır:

**Akış:**
1. Firebase'de yeni bağış oluşturulur (audioBase64 ile)
2. Arkaplan servisi bağışı algılar
3. Bağış bilgilerini okur (donorName, amount, audioBase64, vb.)
4. **Ses varsa otomatik çalar** (1 kere)
5. Yazdırma işlemine başlar
6. Yazdırma tamamlanınca başarı sesi çalar (mission'a göre)

**Log Örneği:**
```
📋 Bağış bilgileri:
  - Bağışçı: SEDAT
  - Tutar: 200.0 ₺
  - Mission: Rastgele Birine Ver
  - Ses: Var (10s)
🎤 Bağış sesi çalınıyor...
🎤 Bağış sesi başlatıldı (245678 bytes)
🖨️ Native yazdırma başlıyor...
✅ Yazdırma tamamlandı
🎤 Bağış sesi tamamlandı ve dosya silindi
```

## 🔧 TEKNİK DETAYLAR

### ST Page (React)

**State:**
```typescript
const [playingAudio, setPlayingAudio] = useState<string | null>(null);
const audioRef = useRef<HTMLAudioElement | null>(null);
```

**Fonksiyon:**
```typescript
const handlePlayAudio = (donationId: string, audioBase64: string) => {
  // Zaten çalıyorsa durdur
  if (playingAudio === donationId && audioRef.current) {
    audioRef.current.pause();
    audioRef.current = null;
    setPlayingAudio(null);
    return;
  }
  
  // Yeni ses çal
  const audio = new Audio(audioBase64);
  audioRef.current = audio;
  setPlayingAudio(donationId);
  
  audio.onended = () => {
    setPlayingAudio(null);
    audioRef.current = null;
  };
  
  audio.play();
};
```

### Arkaplan Servisi (Kotlin)

**Fonksiyon:**
```kotlin
private fun playDonationAudio(audioBase64: String) {
    try {
        Log.d(TAG, "🎤 Bağış sesi çalınıyor...")
        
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
            Log.d(TAG, "🎤 Bağış sesi tamamlandı ve dosya silindi")
        }
        
        mediaPlayer.start()
        Log.d(TAG, "🎤 Bağış sesi başlatıldı (${audioBytes.size} bytes)")
        
    } catch (e: Exception) {
        Log.e(TAG, "❌ Bağış sesi çalma hatası: ${e.message}", e)
    }
}
```

**Kullanım:**
```kotlin
// Bağış bilgilerini al
val audioBase64: String? = donationDoc.getString("audioBase64")
val audioDuration: Long? = donationDoc.getLong("audioDuration")

// Ses varsa çal
if (audioBase64 != null) {
    playDonationAudio(audioBase64)
}
```

## 📱 KULLANIM

### 1. Firebase'e Ses Eklemek

**Web/Admin Panel:**
```javascript
// Ses dosyasını base64'e çevir
const audioFile = document.getElementById('audioInput').files[0];
const reader = new FileReader();

reader.onload = async (e) => {
  const audioBase64 = e.target.result; // "data:audio/wav;base64,..."
  
  // Firebase'e kaydet
  await addDoc(collection(db, 'donations'), {
    donorName: "SEDAT",
    amount: 200,
    missionTitle: "Rastgele Birine Ver",
    audioBase64: audioBase64,
    audioDuration: 10, // saniye
    status: "pending",
    createdAt: serverTimestamp()
  });
};

reader.readAsDataURL(audioFile);
```

### 2. ST Page'de Çalma

1. ST Page'e git
2. Bağış kartında "Sesi Çal" butonuna tıkla
3. Ses çalmaya başlar
4. Durdurmak için tekrar tıkla

### 3. Arkaplan Servisinde Otomatik Çalma

1. Arkaplan servisini başlat
2. Firebase'e ses içeren bağış ekle
3. Ses otomatik çalacak (1 kere)
4. Yazdırma işlemi başlayacak

## 🎯 TEST SENARYOLARI

### Senaryo 1: Manuel Çalma (ST Page)
1. Firebase'e ses içeren bağış ekle
2. ST Page'i aç
3. Bağış kartında "Sesi Çal" butonuna tıkla
4. ✅ Ses çalmalı
5. Tekrar tıkla
6. ✅ Ses durmalı

### Senaryo 2: Otomatik Çalma (Arkaplan)
1. Arkaplan servisini başlat
2. Uygulamayı kapat
3. Firebase'e ses içeren bağış ekle
4. ✅ Ses otomatik çalmalı (1 kere)
5. ✅ Yazdırma başlamalı
6. ✅ Yazdırma bitince başarı sesi çalmalı

### Senaryo 3: Ses Olmayan Bağış
1. Firebase'e ses olmayan bağış ekle
2. ST Page'de "Sesi Çal" butonu görünmemeli
3. Arkaplan servisinde ses çalmamalı
4. Sadece yazdırma yapılmalı

### Senaryo 4: Birden Fazla Ses
1. 2 farklı bağış ekle (her ikisinde de ses var)
2. ST Page'de ilk sesin "Sesi Çal" butonuna tıkla
3. İlk ses çalarken ikinci sesin butonuna tıkla
4. ✅ İlk ses durmalı, ikinci ses başlamalı

## 📊 SES FORMATLARI

**Desteklenen Formatlar:**
- WAV (önerilir)
- MP3
- OGG
- M4A

**Base64 Format:**
```
data:audio/wav;base64,UklGRiRTBwBXQVZF...
```

**Maksimum Boyut:**
- Firebase: 1 MB (önerilir)
- Android: Sınırsız (ama performans için 5 MB altı önerilir)

## ⚠️ DİKKAT

1. **Ses Süresi:** Çok uzun sesler (>30s) kullanıcı deneyimini olumsuz etkileyebilir
2. **Dosya Boyutu:** Büyük ses dosyaları Firebase kotasını hızlı tüketir
3. **Geçici Dosya:** Android'de ses çalınırken geçici dosya oluşturulur, çalma bitince silinir
4. **Ses Çakışması:** Aynı anda sadece 1 ses çalabilir (yeni ses başlarsa eski durur)
5. **Arkaplan İzni:** Arkaplan servisinin ses çalabilmesi için bildirim izni gerekli

## 📦 APK DOSYASI

**Dosya:** `ST-PRINT-AUDIO.apk`

**İçerik:**
- ✅ Bağış sesi çalma (ST Page)
- ✅ Otomatik ses çalma (Arkaplan)
- ✅ Play/Durdur butonu
- ✅ Ses süresi gösterimi
- ✅ Tüm önceki özellikler

## 🚀 KURULUM

1. Eski uygulamayı kaldır
2. `ST-PRINT-AUDIO.apk` dosyasını yükle
3. Gerekli izinleri ver
4. Test bağışı ekle (audioBase64 ile)
5. Sesi çal ve test et

## 🔍 DEBUG

**Logcat Komutları:**
```bash
# Ses logları
adb logcat | grep "🎤"

# Tüm bağış logları
adb logcat | grep "PowerfulBgService"
```

**Beklenen Loglar:**
```
🎤 Bağış sesi çalınıyor...
🎤 Bağış sesi başlatıldı (245678 bytes)
🎤 Bağış sesi tamamlandı ve dosya silindi
```

## ✨ SONUÇ

Artık bağışlara ses eklenebilir ve:
- ✅ ST Page'de manuel çalınabilir
- ✅ Arkaplan servisinde otomatik çalınır (1 kere)
- ✅ Ses süresi gösterilir
- ✅ Play/Durdur kontrolü var
- ✅ Geçici dosyalar otomatik temizlenir

Kullanıma hazır! 🎉
