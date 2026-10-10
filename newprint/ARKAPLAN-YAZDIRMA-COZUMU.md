# 🔧 ARKAPLAN YAZDIRMA SORUNU - ÇÖZÜM

## 🔴 SORUN
Uygulama arka plana geçince Bluetooth yazdırma yarıda kesiliyor veya takıla takıla yazdırıyor.

## 🎯 NEDEN OLUYOR?

### 1. Android Doze Mode
- Uygulama arka plana geçince Android enerji tasarrufu için Bluetooth'u askıya alıyor
- CPU throttling yapılıyor
- Network/Bluetooth bağlantıları kesiliyor

### 2. Chunk Delay Problemi
- 30ms chunk delay çok kısa olabilir
- Yazıcının buffer'ı dolup taşıyor
- Veri kaybı oluyor

### 3. Foreground Service Eksikliği
- Yazdırma işlemi sırasında foreground service aktif değil
- Android işlemi düşük öncelikli görüyor

## ✅ ÇÖZÜM

### 1. Foreground Service ile Yazdırma
```typescript
// Yazdırma başlamadan önce foreground service başlat
await startPrintForegroundService();

// Yazdır
await printBluetooth(...);

// Yazdırma bitince service'i durdur
await stopPrintForegroundService();
```

### 2. Wake Lock Kullan
```java
// Android tarafında
PowerManager powerManager = (PowerManager) getSystemService(POWER_SERVICE);
WakeLock wakeLock = powerManager.newWakeLock(
    PowerManager.PARTIAL_WAKE_LOCK,
    "PrintApp::PrintWakeLock"
);
wakeLock.acquire(10*60*1000L); // 10 dakika
```

### 3. Chunk Delay'i Artır
```typescript
// 30ms yerine 50-100ms kullan
const CHUNK_DELAY_MS = 100; // Daha güvenli
```

### 4. Bluetooth Connection Priority
```java
// Android tarafında - Bağlantı önceliğini yükselt
bluetoothGatt.requestConnectionPriority(
    BluetoothGatt.CONNECTION_PRIORITY_HIGH
);
```

## 🚀 UYGULAMA PLANI

### Adım 1: Print Foreground Service Oluştur
- Yazdırma sırasında bildirim göster
- Wake lock tut
- Bluetooth bağlantısını koru

### Adım 2: Bluetooth Manager'ı Güncelle
- Chunk delay'i artır (100ms)
- Her chunk'tan sonra ACK bekle
- Retry mekanizması ekle

### Adım 3: Capacitor Plugin Ekle
- Native foreground service kontrolü
- Wake lock yönetimi
- Bluetooth priority ayarı

## 📊 BEKLENEN SONUÇ
- ✅ Arkaplanda kesintisiz yazdırma
- ✅ Veri kaybı yok
- ✅ Stabil Bluetooth bağlantısı
- ✅ Kullanıcı bilgilendirmesi (bildirim)
