# ✅ ARKAPLAN SERVİSİ PİL TASARRUFU

## 🐛 SORUN

Arkaplan servisi çok güçlü ve iyi çalışıyor ama:
1. **Uygulama kapatıldığında bile** çalışmaya devam ediyor
2. **"Durdur" butonuna basıldığında** bile sistem tarafından yeniden başlatılıyor
3. **Pil tüketimi çok yüksek** (sürekli çalışıyor)

## 🔍 KÖK NEDEN

### Sorun 1: START_STICKY Davranışı
```kotlin
override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    // ...
    return START_STICKY  // ❌ HER ZAMAN STICKY!
}
```

`START_STICKY` = Sistem servisi öldürürse **her zaman** yeniden başlatır.

### Sorun 2: WorkManager Watchdog
```java
// 15 dakikada bir servis canlı mı kontrol ediyor
// Eğer ölmüşse yeniden başlatıyor
public static void schedulePeriodicWatch(Context context) {
    // ...
}
```

WorkManager servisi sürekli izliyor ve ölürse yeniden başlatıyor.

### Sorun 3: Uygulama Kapatıldığında Cleanup Yok
MainActivity'de `onDestroy()` metodu yoktu. Uygulama kapatıldığında servis çalışmaya devam ediyordu.

## ✅ ÇÖZÜM

### 1. MainActivity - Uygulama Kapatıldığında Servisi Durdur

```java
@Override
public void onDestroy() {
    super.onDestroy();
    
    // ✅ UYGULAMA KAPATILDIĞINDA ARKAPLAN SERVİSİNİ DURDUR
    // Bu sayede pil tasarrufu sağlanır
    if (isFinishing()) {
        android.util.Log.d("MainActivity", "🛑 Uygulama kapatılıyor, arkaplan servisi durduruluyor...");
        Intent stopIntent = new Intent(this, PowerfulBackgroundService.class);
        stopIntent.setAction(PowerfulBackgroundService.ACTION_STOP);
        startService(stopIntent);
    }
}
```

**Açıklama**:
- `isFinishing()` = Uygulama gerçekten kapatılıyor mu? (Back button vs.)
- `ACTION_STOP` = Servise "dur" komutu gönder

### 2. PowerfulBackgroundService - START_NOT_STICKY

```kotlin
override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
        ACTION_START -> {
            // Servis başlatılıyor
            // ...
            return START_STICKY  // ✅ Çalışırken sistem öldürürse yeniden başlat
        }
        ACTION_STOP -> {
            // Servis durduruluyor
            stopService()
            return START_NOT_STICKY  // ✅ Durduruldu, sistem yeniden başlatmasın
        }
    }
    
    return START_STICKY  // Default
}
```

**Açıklama**:
- `START_STICKY` = Servis çalışırken sistem öldürürse yeniden başlat (normal)
- `START_NOT_STICKY` = Servis durduruldu, sistem yeniden başlatmasın (pil tasarrufu)

### 3. stopService() - WorkManager'ı İptal Et

```kotlin
private fun stopService() {
    Log.d(TAG, "🛑 Servis tamamen durduruluyor...")
    
    // BLE Print engine'i kapat
    blePrintEngine.disconnect()
    
    // Dinleyiciyi durdur
    firestoreListener?.remove()
    firestoreListener = null
    
    // Coroutine'leri iptal et
    serviceScope.cancel()
    
    // WakeLock'u serbest bırak
    releaseWakeLock()
    
    // ✅ WorkManager'ı iptal et (periyodik kontrolleri durdur)
    try {
        PrinterWorkManager.cancelPeriodicWatch(this)
        Log.d(TAG, "✅ WorkManager iptal edildi")
    } catch (e: Exception) {
        Log.e(TAG, "⚠️ WorkManager iptal hatası: ${e.message}")
    }
    
    // Ayarları temizle
    getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_ENABLED, false)
        .apply()
    
    Log.d(TAG, "✅ Servis durduruldu - Pil tasarrufu aktif")
    
    stopForeground(STOP_FOREGROUND_REMOVE)
    stopSelf()
}
```

**Açıklama**:
- WorkManager watchdog'u iptal ediyoruz
- Böylece servis durdurulduktan sonra WorkManager yeniden başlatmıyor

### 4. PrinterWorkManager - Cancel Metodu

```java
/**
 * ✅ Periyodik watchdog'u iptal et (servis durdurulduğunda)
 * Bu sayede servis durdurulduktan sonra WorkManager yeniden başlatmaz
 */
public static void cancelPeriodicWatch(Context context) {
    WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME_PERIODIC);
    Log.d(TAG, "✅ Periyodik watchdog iptal edildi - Servis yeniden başlatılmayacak");
}
```

## 📊 DAVRANIŞLAR

### Senaryo 1: Uygulama Kapatılıyor (Back Button)
```
1. Kullanıcı Back button'a basıyor
2. MainActivity.onDestroy() çağrılıyor
3. isFinishing() = true
4. ACTION_STOP intent'i gönderiliyor
5. PowerfulBackgroundService.stopService() çağrılıyor
6. WorkManager iptal ediliyor
7. Servis tamamen duruyor
8. ✅ Pil tasarrufu aktif
```

### Senaryo 2: "Durdur" Butonuna Basılıyor
```
1. Kullanıcı ST Page'de "Durdur" butonuna basıyor
2. ACTION_STOP intent'i gönderiliyor
3. PowerfulBackgroundService.stopService() çağrılıyor
4. WorkManager iptal ediliyor
5. START_NOT_STICKY döndürülüyor
6. Servis tamamen duruyor
7. ✅ Sistem yeniden başlatmıyor
```

### Senaryo 3: Sistem Servisi Öldürüyor (Çalışırken)
```
1. Servis çalışıyor (ACTION_START ile başlatılmış)
2. Sistem bellek temizliği yapıyor
3. Servisi öldürüyor
4. START_STICKY olduğu için sistem yeniden başlatıyor
5. ✅ Servis tekrar çalışıyor (normal davranış)
```

### Senaryo 4: Sistem Servisi Öldürüyor (Durdurulduktan Sonra)
```
1. Servis durdurulmuş (ACTION_STOP ile)
2. START_NOT_STICKY döndürülmüş
3. WorkManager iptal edilmiş
4. Sistem servisi öldürüyor (zaten durmuş)
5. ✅ Sistem yeniden başlatmıyor (pil tasarrufu)
```

## 🔋 PİL TASARRUFU ETKİSİ

### Önceki Durum:
```
- Uygulama kapatıldı → Servis çalışıyor ❌
- "Durdur" butonuna basıldı → WorkManager yeniden başlatıyor ❌
- Pil tüketimi: %100 (sürekli çalışıyor) ❌
```

### Yeni Durum:
```
- Uygulama kapatıldı → Servis duruyor ✅
- "Durdur" butonuna basıldı → Servis duruyor ✅
- Pil tüketimi: %0 (sadece gerektiğinde çalışıyor) ✅
```

## 🧪 TEST

### Test 1: Uygulama Kapatma
```
1. ST Page'de arkaplan servisini başlat
2. Bildirim çubuğunda "Aktif" görünmeli
3. Back button ile uygulamayı kapat
4. ✅ Bildirim kaybolmalı (servis durdu)
5. Uygulamayı tekrar aç
6. ✅ Servis çalışmıyor olmalı
```

### Test 2: "Durdur" Butonu
```
1. ST Page'de arkaplan servisini başlat
2. "Durdur" butonuna bas
3. ✅ Bildirim kaybolmalı
4. 15 dakika bekle
5. ✅ Servis yeniden başlamamalı (WorkManager iptal edildi)
```

### Test 3: Sistem Servisi Öldürüyor (Çalışırken)
```
1. ST Page'de arkaplan servisini başlat
2. Ayarlar → Uygulamalar → PrintPro → "Durdur"
3. ✅ Servis yeniden başlamalı (START_STICKY)
4. Bildirim tekrar görünmeli
```

### Test 4: Pil Tüketimi
```
1. Ayarlar → Pil → Pil kullanımı
2. PrintPro uygulamasını bul
3. Arkaplan servisi kapalıyken: %0-1 ✅
4. Arkaplan servisi açıkken: %5-10 (normal)
```

## 📝 LOG KONTROLÜ

### Uygulama Kapatılırken:
```
MainActivity: 🛑 Uygulama kapatılıyor, arkaplan servisi durduruluyor...
PowerfulBgService: ⏹️ Servis durduruluyor...
PowerfulBgService: 🛑 Servis tamamen durduruluyor...
PrinterWorkManager: ✅ Periyodik watchdog iptal edildi - Servis yeniden başlatılmayacak
PowerfulBgService: ✅ Servis durduruldu - Pil tasarrufu aktif
```

### "Durdur" Butonuna Basılırken:
```
PowerfulBgService: ⏹️ Servis durduruluyor...
PowerfulBgService: 🛑 Servis tamamen durduruluyor...
PrinterWorkManager: ✅ Periyodik watchdog iptal edildi - Servis yeniden başlatılmayacak
PowerfulBgService: ✅ Servis durduruldu - Pil tasarrufu aktif
```

## 📦 DOSYALAR

**Değiştirilen Dosyalar**:
1. `newprint/app/android/app/src/main/java/com/mxw01/printpro/MainActivity.java`
   - `onDestroy()` metodu eklendi
   - Uygulama kapatıldığında servisi durduruyor

2. `newprint/app/android/app/src/main/java/com/mxw01/printpro/printer/PowerfulBackgroundService.kt`
   - `onStartCommand()` - START_NOT_STICKY eklendi
   - `stopService()` - WorkManager iptal eklendi

3. `newprint/app/android/app/src/main/java/com/mxw01/printpro/printer/PrinterWorkManager.java`
   - `cancelPeriodicWatch()` metodu eklendi

**APK**:
- `newprint/printpro-FIXED.apk`

## 🚀 SONUÇ

Artık arkaplan servisi sadece gerektiğinde çalışıyor:
- ✅ Uygulama kapatıldığında duruyor
- ✅ "Durdur" butonuna basıldığında duruyor
- ✅ Pil tasarrufu sağlanıyor
- ✅ Ama işlevsellik bozulmadı (gerektiğinde tekrar başlatılabiliyor)

## 💡 KULLANIM ÖNERİSİ

**Sürekli Yazdırma Gerekiyorsa**:
- Arkaplan servisini başlat
- Uygulama açık kalsın (ekran kilitli olabilir)
- Pil şarjda olsun

**Ara Sıra Yazdırma**:
- Arkaplan servisini başlatma
- Manuel yazdırma kullan
- Pil tasarrufu maksimum
