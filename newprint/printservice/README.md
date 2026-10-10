# 🖨️ Yazıcı Arka Plan Servisi

## Mimari - Koruma Katmanları

```
┌─────────────────────────────────────────────────────┐
│  KATMAN 4: WorkManager (Native Java)                │
│  → 15 dakikada bir "servis canlı mı?" kontrol       │
│  → Boot'tan sonra servisi yeniden başlatır          │
├─────────────────────────────────────────────────────┤
│  KATMAN 3: Foreground Service (Native Java)         │
│  → Kalıcı bildirim = sistem öldüremez               │
│  → foregroundServiceType: connectedDevice           │
├─────────────────────────────────────────────────────┤
│  KATMAN 2: BluetoothManager (TypeScript)            │
│  → Bağlantı kopunca exponential backoff ile retry  │
│  → onDeviceDisconnected eventi ile anında algılar  │
├─────────────────────────────────────────────────────┤
│  KATMAN 1: FirebaseListener (TypeScript)            │
│  → .info/connected ile bağlantı izlenir             │
│  → Kopunca 3s sonra yeniden listener kurulur        │
└─────────────────────────────────────────────────────┘
```

## Kurulum

### 1. Bağımlılıkları yükle
```bash
npm install
cd android && ./gradlew clean
```

### 2. AndroidManifest.xml'i güncelle
`android/app/src/main/AndroidManifest.xml` dosyasındaki tüm izinlerin mevcut olduğunu doğrula.

### 3. Java dosyalarını yerleştir
Bu 3 Java dosyasını `android/app/src/main/java/com/PAKET_ADIN/` klasörüne kopyala:
- `BootReceiver.java`
- `PrinterWorkManager.java`
- `PrinterServiceBridge.java`

### 4. MainApplication.java'ya modülü ekle
```java
// MainApplication.java → getPackages() metoduna ekle:
packages.add(new PrinterServiceBridgePackage());
```

### 5. Yazıcı adresini güncelle
`src/services/PrinterService.ts` içindeki `PRINTER_DEVICE_ADDRESS` sabitini kendi yazıcının Bluetooth MAC adresiyle değiştir.

### 6. Firebase path'ini güncelle
`src/services/FirebaseListener.ts` içindeki `FIREBASE_PATH` sabitini güncelle.

## Nasıl Çalışır?

### Uygulama açıkken:
- Tüm servisler ön planda çalışır
- UI durumu 2 saniyede bir güncellenir

### Uygulama arka planda / ekran kilitliyken:
- **Foreground Service** devreye girer
- Bildirim çubuğunda "Yazıcı Servisi Aktif" görünür
- Firebase ve Bluetooth dinlemesi devam eder
- Baskı işlemleri normal şekilde çalışır

### Bağlantı koptuğunda:
- **Bluetooth koptu:** Exponential backoff ile yeniden bağlanır (5s, 10s, 20s, 40s, max 60s)
- **Firebase koptu:** 3 saniye sonra listener yeniden kurulur
- **Servis öldürüldü:** WorkManager 15 dakika içinde yeniden başlatır

### Telefon yeniden başladığında:
- **BootReceiver** tetiklenir
- **WorkManager** hemen bir iş planlar
- Servis otomatik başlar

## Güç Hiyerarşisi

| Önlem | Koruduğu Senaryo |
|-------|-----------------|
| Foreground Service | Normal arka plan öldürmesi |
| WakeLock | Uyku modunda CPU durması |
| WorkManager | Servis çökmesi, zorla kapatma |
| BootReceiver | Telefon yeniden başlatma |
| Battery Whitelist | Agresif pil optimizasyonu |
| Exponential Backoff | Geçici bağlantı kesintileri |
