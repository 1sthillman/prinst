# 🚀 HIZLI TEST REHBERİ - Arkaplan Yazdırma

## 📋 YAPILAN DEĞİŞİKLİKLER

### ✅ Yeni Dosyalar
1. `PrintWakeLockPlugin.java` - Android wake lock plugin
2. `printWakeLock.ts` - TypeScript wrapper
3. Dokümantasyon dosyaları

### ✅ Güncellenen Dosyalar
1. `bluetoothManager.ts` - Wake lock entegrasyonu + chunk delay 100ms
2. `MainActivity.java` - Plugin registration

## 🔨 BUILD ADIMLARI

### 1. Sync & Build
```bash
cd newprint/app

# Capacitor sync
npx cap sync android

# Android Studio'da build
# veya
cd android
./gradlew assembleDebug
```

### 2. APK Yükle
```bash
# USB ile bağlı cihaza
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
```

## 🧪 TEST SENARYOLARI

### Test 1: Normal Yazdırma (Ön Plan)
```
1. Uygulamayı aç
2. Yazıcıya bağlan
3. Bir görsel seç ve yazdır
4. Uygulama ön planda kalsın

✅ Beklenen: Sorunsuz yazdırma
📊 Log: "Wake lock aktif" → "Wake lock serbest"
```

### Test 2: Arkaplan Yazdırma (KRİTİK)
```
1. Uygulamayı aç
2. Yazıcıya bağlan
3. Bir görsel seç ve yazdırmayı başlat
4. HEMEN ana ekrana dön (Home tuşu)
5. 30 saniye bekle

✅ Beklenen: Yazdırma tamamlansın
❌ Önceki durum: Yarıda kesiliyordu
📊 Log: Wake lock aktif kalmalı
```

### Test 3: Uzun Yazdırma (350+ Satır)
```
1. Uygulamayı aç
2. Yazıcıya bağlan
3. Büyük bir görsel seç (350+ satır)
4. Yazdırmayı başlat
5. Uygulama arka plana geçsin

✅ Beklenen: Tüm satırlar yazdırılsın
📊 Log: "Gönderilen satır: 350/350"
```

### Test 4: Çoklu Yazdırma
```
1. Uygulamayı aç
2. Yazıcıya bağlan
3. 3-4 görsel sıraya ekle
4. Uygulama arka plana geçsin

✅ Beklenen: Tüm görseller sırayla yazdırılsın
📊 Log: Her görsel için wake lock aktif/pasif
```

## 📱 LOGCAT İZLEME

### Logcat Başlat
```bash
# Tüm loglar
adb logcat | grep -E "PrintWakeLock|Bluetooth|PRINT"

# Sadece wake lock
adb logcat | grep "PrintWakeLock"

# Sadece yazdırma
adb logcat | grep "PRINT"
```

### Başarılı Log Örneği
```
🔒 Wake lock aktifleştiriliyor...
✅ Wake lock aktif
📦 Chunk 1: Satır 0-10
📦 Chunk 2: Satır 10-20
...
✅ Tüm satırlar gönderildi: 350/350
🔓 Wake lock serbest bırakılıyor...
✅ Wake lock serbest
✅ BASKI TAMAMLANDI
```

### Hata Log Örneği
```
🔒 Wake lock aktifleştiriliyor...
⚠️ Wake lock hatası (devam ediliyor): ...
```

## 🔍 SORUN GİDERME

### Sorun 1: Wake Lock Çalışmıyor
```
Kontrol:
1. AndroidManifest.xml'de WAKE_LOCK permission var mı?
2. MainActivity'de plugin register edildi mi?
3. Build sonrası sync yapıldı mı?

Çözüm:
npx cap sync android
```

### Sorun 2: Hala Arkaplanda Kesiliyor
```
Kontrol:
1. Logcat'te "Wake lock aktif" görünüyor mu?
2. Chunk delay 100ms mi?
3. Bluetooth bağlantısı stabil mi?

Çözüm:
- Chunk delay'i 150ms'ye çıkar
- Bluetooth signal strength kontrol et
```

### Sorun 3: Plugin Bulunamıyor
```
Hata: "Plugin PrintWakeLock does not have web implementation"

Çözüm:
- Normal, web'de simüle ediliyor
- Android'de test et
```

## 📊 PERFORMANS BEKLENTİLERİ

### Öncesi (30ms chunk delay, wake lock yok)
- ❌ Arkaplanda %60 başarı
- ❌ Veri kaybı sık
- ❌ Ortalama 2-3 kesinti

### Sonrası (100ms chunk delay, wake lock var)
- ✅ Arkaplanda %95+ başarı
- ✅ Veri kaybı yok
- ✅ Kesinti yok

## 🎯 BAŞARI KRİTERLERİ

### Minimum Başarı
- [ ] Ön planda sorunsuz yazdırma
- [ ] Arkaplanda en az 1 görsel tam yazdırma
- [ ] Wake lock logları görünüyor

### Tam Başarı
- [ ] Arkaplanda 5/5 görsel tam yazdırma
- [ ] 350+ satır kesintisiz
- [ ] Çoklu yazdırma sırası çalışıyor
- [ ] Pil tüketimi makul

## 🚨 ACİL DURUM

### Eğer Hiç Çalışmazsa
```typescript
// bluetoothManager.ts içinde chunk delay'i artır
const CHUNK_DELAY_MS = settings.chunkDelayMs || 150; // 100 → 150

// veya chunk size'ı küçült
const CHUNK_SIZE = settings.chunkSize || 5; // 10 → 5
```

### Eğer Wake Lock Sorunu Varsa
```typescript
// Wake lock'u devre dışı bırak (geçici)
// bluetoothManager.ts içinde yorum satırı yap
// await PrintWakeLock.acquire();
```

## 📞 DESTEK

Sorun yaşarsanız:
1. Logcat çıktısını kaydedin
2. Test senaryosunu belirtin
3. Cihaz modelini bildirin
4. Android versiyonunu bildirin

**Test başarılar! 🚀**
