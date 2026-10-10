# 🖨️ Printer Service Kurulumu Tamamlandı

## ✅ Yapılan İşlemler

### 1. Kotlin Dosyaları Oluşturuldu
- ✅ `PrinterForegroundService.kt` - Ana arkaplan servisi
- ✅ `PrintQueueObserver.kt` - Dosya izleme
- ✅ `ImageConverter.kt` - ESC/POS dönüştürücü
- ✅ `PrinterServiceModule.kt` - React Native köprüsü (kullanılmadı)
- ✅ `PrinterServicePackage.kt` - React Native package (kullanılmadı)
- ✅ `PrinterServicePlugin.java` - **Capacitor Plugin** (KULLANILDI)

### 2. AndroidManifest.xml Güncellendi
- ✅ Foreground Service eklendi
- ✅ Tüm gerekli izinler eklendi:
  - Bluetooth (CONNECT, SCAN)
  - Foreground Service (CONNECTED_DEVICE)
  - Storage (READ_MEDIA_IMAGES)
  - Battery Optimization
  - Wake Lock

### 3. Build Configuration
- ✅ `build.gradle` - Kotlin Coroutines dependency eklendi

### 4. TypeScript Hook
- ✅ `usePrinterService.ts` - Capacitor plugin wrapper

## 📱 Kullanım

### STPage'de Kullanım

```typescript
import { usePrinterService } from '@/hooks/usePrinterService';

// Hook'u kullan
const { 
  status,           // 'CONNECTED' | 'CONNECTING' | 'DISCONNECTED' vb.
  isRunning,        // Servis çalışıyor mu?
  start,            // Servisi başlat
  stop,             // Servisi durdur
  fetchPairedDevices, // Eşleştirilmiş cihazları getir
  pairedDevices     // Cihaz listesi
} = usePrinterService();

// Servisi başlat
await start('AA:BB:CC:DD:EE:FF'); // Yazıcı MAC adresi

// Servisi durdur
await stop();

// Cihazları listele
const devices = await fetchPairedDevices();
```

### Otomatik Yazdırma Mantığı

1. **Servis Başlatılır**: Bluetooth yazıcıya bağlanır
2. **Klasör İzlenir**: `/storage/emulated/0/PrintQueue`
3. **Yeni Dosya Gelir**: JPG/PNG dosyası
4. **Otomatik Yazdırılır**: ESC/POS'a dönüştürülüp yazıcıya gönderilir
5. **Dosya Silinir**: Başarılı yazdırmadan sonra

## 🔧 Entegrasyon Adımları (STPage)

### 1. Hook'u Import Et
```typescript
import { usePrinterService, getStatusLabel } from '@/hooks/usePrinterService';
```

### 2. Hook'u Kullan
```typescript
const printerService = usePrinterService();
```

### 3. Bluetooth Bağlantısı Yerine Servis Kullan
```typescript
// Eski: useBluetooth().connect()
// Yeni: printerService.start(macAddress)

const handleStartService = async () => {
  try {
    // Önce eşleştirilmiş cihazları getir
    const devices = await printerService.fetchPairedDevices();
    
    // İlk MXW01 cihazını bul
    const mxw01 = devices.find(d => d.name?.includes('MXW01'));
    
    if (mxw01) {
      await printerService.start(mxw01.address);
      showToast('success', 'Arkaplan servisi başlatıldı');
    } else {
      showToast('error', 'MXW01 yazıcı bulunamadı');
    }
  } catch (error) {
    showToast('error', 'Servis başlatılamadı');
  }
};
```

### 4. Yazdırma İşlemi
Artık dosyaları `/storage/emulated/0/PrintQueue` klasörüne kaydetmek yeterli:

```typescript
// Render edilen görüntüyü kaydet
const canvas = await renderJobs(...);
canvas.toBlob(async (blob) => {
  if (!blob) return;
  
  // Dosyayı PrintQueue klasörüne kaydet
  const fileName = `donation-${Date.now()}.jpg`;
  const filePath = `/storage/emulated/0/PrintQueue/${fileName}`;
  
  // Capacitor Filesystem ile kaydet
  await Filesystem.writeFile({
    path: filePath,
    data: await blobToBase64(blob),
    directory: Directory.ExternalStorage
  });
  
  // Servis otomatik yazdıracak!
});
```

## 🎯 Avantajlar

1. **Arkaplan Çalışma**: Uygulama kapatılsa bile yazdırma devam eder
2. **Otomatik Yeniden Bağlanma**: Bluetooth kesilirse 10sn sonra tekrar bağlanır
3. **Kuyruk Sistemi**: Birden fazla dosya sırayla yazdırılır
4. **Battery Optimization**: Sistem servisi öldürmez
5. **Foreground Service**: Kullanıcı bildirimde görebilir

## ⚠️ Önemli Notlar

1. **İlk Kullanımda İzinler**: Bluetooth, Storage, Battery Optimization izinleri gerekli
2. **Yazıcı Eşleştirme**: Yazıcı Android Settings'ten eşleştirilmeli
3. **Klasör Oluşturma**: `/storage/emulated/0/PrintQueue` klasörü otomatik oluşturulur
4. **Dosya Formatı**: Sadece JPG ve PNG desteklenir
5. **Yazıcı Genişliği**: `ImageConverter.kt` içinde 384px (58mm) olarak ayarlı

## 🔍 Test

```bash
# Logları izle
adb logcat -s PrinterFGService PrinterServicePlugin PrintQueueObserver ImageConverter

# Test dosyası gönder
adb push test.jpg /storage/emulated/0/PrintQueue/test.jpg
```

## 📊 Durum Kodları

- `IDLE`: Servis başlatılmadı
- `CONNECTING`: Yazıcıya bağlanıyor
- `CONNECTED`: Yazıcı bağlı, hazır
- `DISCONNECTED`: Bağlantı kesildi, yeniden denenecek
- `PRINTING:filename`: Dosya yazdırılıyor
- `PRINT_SUCCESS:filename`: Yazdırma başarılı
- `PRINT_FAILED:filename`: Yazdırma başarısız
- `STOPPED`: Servis durduruldu

## 🚀 Sonraki Adımlar

1. STPage'de UI güncellemesi yapılacak
2. Servis başlat/durdur butonları eklenecek
3. Durum göstergesi eklenecek
4. Otomatik yazdırma toggle'ı servis ile entegre edilecek
5. Yazdırma işlemi dosya kaydetme şeklinde değiştirilecek

## 📝 Yapılacaklar

- [ ] STPage UI'ını güncelle
- [ ] Servis kontrollerini ekle
- [ ] Dosya kaydetme fonksiyonu ekle
- [ ] Test et
- [ ] Dokümante et
