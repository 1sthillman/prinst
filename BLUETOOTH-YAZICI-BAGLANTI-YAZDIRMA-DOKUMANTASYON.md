# 🖨️ Bluetooth Termal Yazıcı Bağlantı ve Yazdırma Sistemi

## 📋 İçindekiler

1. [Genel Bakış](#genel-bakış)
2. [Sistem Mimarisi](#sistem-mimarisi)
3. [Bluetooth Bağlantı Yönetimi](#bluetooth-bağlantı-yönetimi)
4. [Yazdırma Pipeline](#yazdırma-pipeline)
5. [Görsel İşleme ve Dithering](#görsel-işleme-ve-dithering)
6. [Yazıcı Komutları](#yazıcı-komutları)
7. [Chunk Sistemi](#chunk-sistemi)
8. [Entegrasyon Rehberi](#entegrasyon-rehberi)
9. [Sorun Giderme](#sorun-giderme)

---

## 🎯 Genel Bakış

Bu uygulama, MXW01 termal yazıcıya Bluetooth Low Energy (BLE) üzerinden bağlanarak metin, görsel, QR kod, barkod ve diğer içerikleri yazdırır.

### Temel Özellikler

- ✅ BLE (Bluetooth Low Energy) bağlantı yönetimi
- ✅ Otomatik yeniden bağlanma
- ✅ Global state yönetimi (React'ten bağımsız)
- ✅ Chunk-based yazdırma (buffer taşması önleme)
- ✅ Gelişmiş dithering algoritmaları (10+ algoritma)
- ✅ Görsel işleme (parlaklık, kontrast, gamma, keskinlik)
- ✅ Metin, QR, barkod, tablo, banner desteği
- ✅ 58mm ve 80mm kağıt genişliği desteği
- ✅ Real-time yazdırma progress tracking


### Kullanım Senaryosu

```
Kullanıcı Yazdır Butonuna Basar
         ↓
Canvas'ta İçerik Render Edilir
         ↓
Görsel İşleme (Brightness, Contrast, vb.)
         ↓
Dithering Algoritması Uygulanır
         ↓
Yazıcı Formatına Encode Edilir (Uint8Array)
         ↓
Chunk'lara Bölünür (30 satır/chunk)
         ↓
BLE ile Yazıcıya Gönderilir
         ↓
Her Chunk Arası 300-500ms Mola
         ↓
✅ Yazdırma Tamamlandı
```

---

## 🏗️ Sistem Mimarisi

### Katman Yapısı

```
┌─────────────────────────────────────────────────────────┐
│                    UI Layer (React)                      │
│              useBluetooth Hook                           │
└────────────────────────┬────────────────────────────────┘
                         │
┌────────────────────────▼────────────────────────────────┐
│              Global Bluetooth Manager                    │
│           (window.__BLUETOOTH_STATE__)                   │
│         React'ten Bağımsız State Yönetimi                │
└────────┬───────────────────────────────┬────────────────┘
         │                               │
┌────────▼──────────────┐   ┌───────────▼────────────────┐
│  BLE Connection       │   │   Print Renderer           │
│  Management           │   │   (Canvas + Dithering)     │
│  (Capacitor BLE)      │   │                            │
└───────────────────────┘   └────────────────────────────┘
         │                               │
         └───────────────┬───────────────┘
                         │
┌────────────────────────▼────────────────────────────────┐
│              MXW01 Termal Yazıcı                         │
│   GATT Service: 0000ae30-0000-1000-8000-00805f9b34fb    │
└─────────────────────────────────────────────────────────┘
```


---

## 🔌 Bluetooth Bağlantı Yönetimi

### Global State Yapısı

Bluetooth bağlantı durumu React'ten tamamen bağımsız, `window` objesinde global olarak saklanır:

```typescript
interface BluetoothState {
  deviceId: string | null;        // BLE cihaz ID'si
  deviceName: string | null;      // Yazıcı adı (MXW01)
  isConnected: boolean;           // Bağlantı durumu
  isInitialized: boolean;         // BLE başlatıldı mı?
  listeners: Set<() => void>;     // State değişiklik dinleyicileri
}

// Global state
window.__BLUETOOTH_STATE__ = {
  deviceId: null,
  deviceName: null,
  isConnected: false,
  isInitialized: false,
  listeners: new Set(),
};
```

### BLE Servis ve Karakteristikler

```typescript
const SERVICE_UUID   = '0000ae30-0000-1000-8000-00805f9b34fb';
const CMD_CHAR_UUID  = '0000ae01-0000-1000-8000-00805f9b34fb';  // Komut kanalı
const DATA_CHAR_UUID = '0000ae03-0000-1000-8000-00805f9b34fb';  // Veri kanalı
```

### Bağlantı Fonksiyonları

#### 1. BLE Başlatma

```typescript
export const initializeBLE = async (): Promise<void> => {
  if (window.__BLUETOOTH_STATE__.isInitialized) return;
  if (!Capacitor.isNativePlatform()) return;
  
  await BleClient.initialize();
  window.__BLUETOOTH_STATE__.isInitialized = true;
  console.log('✓ BLE initialized');
};
```

#### 2. Yazıcıya Bağlanma

```typescript
export const connectBluetooth = async (): Promise<boolean> => {
  if (!Capacitor.isNativePlatform()) {
    throw new Error('Sadece mobil cihazlarda çalışır');
  }

  // BLE'yi başlat
  await initializeBLE();
  
  // Bluetooth açık mı kontrol et
  const enabled = await BleClient.isEnabled();
  if (!enabled) await BleClient.requestEnable();

  // Cihaz seçimi (MXW01 prefix'li cihazları göster)
  const device = await BleClient.requestDevice({
    namePrefix: 'MXW01',
    optionalServices: [SERVICE_UUID],
  });

  // Bağlan ve disconnect callback'i ayarla
  await BleClient.connect(device.deviceId, (deviceId) => {
    console.warn('⚠️ Disconnected:', deviceId);
    window.__BLUETOOTH_STATE__.deviceId   = null;
    window.__BLUETOOTH_STATE__.deviceName = null;
    window.__BLUETOOTH_STATE__.isConnected = false;
    notifyListeners();
  });

  // Bağlantı stabilizasyonu için bekle
  await sleep(1500);

  // State'i güncelle
  window.__BLUETOOTH_STATE__.deviceId   = device.deviceId;
  window.__BLUETOOTH_STATE__.deviceName = device.name || 'MXW01';
  window.__BLUETOOTH_STATE__.isConnected = true;
  
  // Son bağlanan cihazı kaydet (otomatik bağlantı için)
  localStorage.setItem('lastConnectedDevice', device.deviceId);
  
  notifyListeners();
  console.log('✓ Connected:', device.deviceId);
  return true;
};
```


#### 3. Otomatik Bağlanma

```typescript
export const autoConnectBluetooth = async (): Promise<boolean> => {
  if (!Capacitor.isNativePlatform()) return false;
  
  // Son bağlanan cihaz ID'sini al
  const lastDeviceId = localStorage.getItem('lastConnectedDevice');
  if (!lastDeviceId) return false;

  try {
    await initializeBLE();
    
    // Direkt cihaz ID'si ile bağlan
    await BleClient.connect(lastDeviceId, (deviceId) => {
      console.warn('⚠️ Disconnected:', deviceId);
      window.__BLUETOOTH_STATE__.deviceId   = null;
      window.__BLUETOOTH_STATE__.deviceName = null;
      window.__BLUETOOTH_STATE__.isConnected = false;
      notifyListeners();
    });
    
    await sleep(1500);
    
    window.__BLUETOOTH_STATE__.deviceId   = lastDeviceId;
    window.__BLUETOOTH_STATE__.deviceName = 'MXW01';
    window.__BLUETOOTH_STATE__.isConnected = true;
    notifyListeners();
    
    console.log('✓ Auto-connected');
    return true;
  } catch (e) {
    // Otomatik bağlantı başarısız, kaydı temizle
    localStorage.removeItem('lastConnectedDevice');
    return false;
  }
};
```

#### 4. Bağlantıyı Kesme

```typescript
export const disconnectBluetooth = async (): Promise<void> => {
  if (window.__BLUETOOTH_STATE__.deviceId) {
    try {
      await BleClient.disconnect(window.__BLUETOOTH_STATE__.deviceId);
    } catch {
      // Disconnect hatası göz ardı edilir
    }
  }
  
  window.__BLUETOOTH_STATE__.deviceId   = null;
  window.__BLUETOOTH_STATE__.deviceName = null;
  window.__BLUETOOTH_STATE__.isConnected = false;
  notifyListeners();
};
```

#### 5. State Dinleyicileri

```typescript
// Listener ekleme
export const subscribeToBluetoothState = (
  listener: () => void
): (() => void) => {
  window.__BLUETOOTH_STATE__.listeners.add(listener);
  
  // Unsubscribe fonksiyonu döndür
  return () => window.__BLUETOOTH_STATE__.listeners.delete(listener);
};

// Tüm listener'ları bilgilendir
const notifyListeners = () => {
  window.__BLUETOOTH_STATE__.listeners.forEach(listener => {
    try {
      listener();
    } catch {
      // Listener hatası göz ardı edilir
    }
  });
};

// State'i oku
export const getBluetoothState = () => ({
  deviceId  : window.__BLUETOOTH_STATE__.deviceId,
  deviceName: window.__BLUETOOTH_STATE__.deviceName,
  isConnected: window.__BLUETOOTH_STATE__.isConnected,
});
```


### React Hook Entegrasyonu

```typescript
export const useBluetooth = () => {
  // Force re-render için counter
  const [, setUpdateCounter] = useState(0);
  const forceUpdate = useCallback(() => {
    setUpdateCounter(prev => prev + 1);
  }, []);

  // Local state
  const [isConnecting, setIsConnecting] = useState(false);
  const [isPrinting, setIsPrinting] = useState(false);
  const [progress, setProgress] = useState(0);
  const [error, setError] = useState<string | null>(null);

  // Global state'i dinle
  useEffect(() => {
    console.log('🔵 useBluetooth mounted, subscribing...');
    
    const unsubscribe = subscribeToBluetoothState(() => {
      console.log('🔔 State changed, forcing update...');
      forceUpdate();
    });

    forceUpdate(); // İlk render
    
    return () => {
      console.log('🔵 useBluetooth unmounting, unsubscribing...');
      unsubscribe();
    };
  }, [forceUpdate]);

  // Her render'da global state'i oku
  const state = getBluetoothState();

  // Bağlan
  const connect = useCallback(async (): Promise<boolean> => {
    setIsConnecting(true);
    setError(null);

    try {
      const success = await connectBluetooth();
      if (success) {
        const state = getBluetoothState();
        toast.success(`${state.deviceName} bağlandı`);
        forceUpdate();
      }
      return success;
    } catch (error) {
      const errorMsg = error instanceof Error ? error.message : 'Bağlantı hatası';
      
      // Kullanıcı dostu hata mesajları
      let userError = errorMsg;
      if (errorMsg.includes('cancelled') || errorMsg.includes('User')) {
        userError = 'Cihaz seçimi iptal edildi';
      } else if (errorMsg.includes('not found')) {
        userError = 'MXW01 yazıcı bulunamadı';
      } else if (errorMsg.includes('disabled')) {
        userError = 'Bluetooth kapalı';
      }

      setError(userError);
      toast.error(userError);
      return false;
    } finally {
      setIsConnecting(false);
    }
  }, [forceUpdate]);

  // Yazdır
  const print = useCallback(async (
    imageData: Uint8Array,
    rowCount: number,
    settings: PrinterSettings
  ): Promise<boolean> => {
    const currentState = getBluetoothState();
    if (!currentState.isConnected) {
      toast.error('Yazıcı bağlı değil');
      throw new Error('Yazıcı bağlı değil');
    }

    setIsPrinting(true);
    setProgress(0);

    try {
      const success = await printBluetooth(
        imageData, 
        rowCount, 
        settings, 
        (p) => setProgress(p)
      );
      
      if (success) {
        toast.success('Yazdırma tamamlandı');
      }
      
      setTimeout(() => setProgress(0), 1000);
      return success;
    } catch (error) {
      const errorMsg = error instanceof Error ? error.message : 'Yazdırma hatası';
      toast.error(errorMsg);
      throw error;
    } finally {
      setIsPrinting(false);
    }
  }, []);

  return {
    isConnected: state.isConnected,
    deviceName: state.deviceName,
    isConnecting,
    isPrinting,
    progress,
    error,
    connect,
    disconnect,
    print,
    autoConnect,
  };
};
```


---

## 🎨 Render Sistemi

### Desteklenen İçerik Tipleri

| Tip | Açıklama | Özellikler |
|-----|----------|------------|
| `text` | Metin | Font boyutu, kalın, italik, hizalama, satır aralığı |
| `image` | Görsel | Döndürme, kırpma, parlaklık, kontrast, gamma, keskinlik, flip, invert |
| `qr` | QR Kod | Boyut, hizalama, etiket |
| `barcode` | Barkod | Format (CODE128, EAN13, vb.), yükseklik, metin gösterimi |
| `separator` | Ayırıcı | Stil (solid, dashed, dotted, double, thick) |
| `table` | Tablo | Satırlar, sütun genişlikleri, başlık, kenarlık |
| `banner` | Pankart | Dikey metin, yön (btt/ttb), font boyutu, kalın |
| `box` | Kutu | Metin kutusu, stil (single, double, rounded) |
| `feed` | Boşluk | Satır sayısı |

### Örnek Job Yapısı

```typescript
const jobs: PrintJob[] = [
  {
    id: '1',
    type: 'text',
    text: 'Merhaba Dünya',
    fontSize: 32,
    bold: true,
    align: 'center',
  },
  {
    id: '2',
    type: 'separator',
    style: 'dashed',
  },
  {
    id: '3',
    type: 'image',
    imageData: 'data:image/png;base64,...',
    brightness: 1.2,
    contrast: 1.1,
    dither: 'steinberg',
  },
  {
    id: '4',
    type: 'qr',
    data: 'https://example.com',
    size: 200,
    align: 'center',
  },
];
```

---

## 📱 Entegrasyon Rehberi

### 1. Capacitor Kurulumu

```bash
npm install @capacitor/core @capacitor/cli
npm install @capacitor-community/bluetooth-le
```

### 2. Capacitor Config

```typescript
// capacitor.config.ts
import { CapacitorConfig } from '@capacitor/cli';

const config: CapacitorConfig = {
  appId: 'com.yourapp.id',
  appName: 'Your App',
  webDir: 'dist',
  plugins: {
    BluetoothLe: {
      displayStrings: {
        scanning: "Cihazlar aranıyor...",
        cancel: "İptal",
        availableDevices: "Mevcut Cihazlar",
        noDeviceFound: "Cihaz bulunamadı"
      }
    }
  }
};

export default config;
```

### 3. Android Manifest İzinleri

```xml
<!-- android/app/src/main/AndroidManifest.xml -->
<manifest>
    <!-- Bluetooth izinleri -->
    <uses-permission android:name="android.permission.BLUETOOTH" />
    <uses-permission android:name="android.permission.BLUETOOTH_ADMIN" />
    <uses-permission android:name="android.permission.BLUETOOTH_SCAN" />
    <uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />
    
    <!-- Android 12+ için -->
    <uses-permission android:name="android.permission.BLUETOOTH_SCAN"
        android:usesPermissionFlags="neverForLocation" />
    
    <application>
        ...
    </application>
</manifest>
```

### 4. Kullanım Örneği

```typescript
import { useBluetooth } from '@/hooks/useBluetooth';
import { usePrintRenderer } from '@/hooks/usePrintRenderer';

function PrintPage() {
  const { 
    isConnected, 
    deviceName, 
    connect, 
    disconnect, 
    print, 
    isPrinting, 
    progress 
  } = useBluetooth();
  
  const { renderJobs } = usePrintRenderer();

  const handlePrint = async () => {
    // 1. İçeriği render et
    const jobs = [
      { id: '1', type: 'text', text: 'Test Baskı', fontSize: 32, bold: true },
      { id: '2', type: 'separator', style: 'solid' },
    ];

    const { imageData, height } = await renderJobs(jobs, 58, {
      ditherAlgorithm: 'steinberg',
      threshold: 128,
    });

    // 2. Yazdır
    await print(imageData, height, {
      paperWidth: 58,
      intensity: 230,
      chunkSize: 30,
      chunkPauseMs: 350,
      rowDelayMs: 20,
    });
  };

  return (
    <div>
      {!isConnected ? (
        <button onClick={connect}>Yazıcıya Bağlan</button>
      ) : (
        <>
          <p>Bağlı: {deviceName}</p>
          <button onClick={disconnect}>Bağlantıyı Kes</button>
          <button onClick={handlePrint} disabled={isPrinting}>
            {isPrinting ? `Yazdırılıyor... %${progress}` : 'Yazdır'}
          </button>
        </>
      )}
    </div>
  );
}
```


---

## 🐛 Sorun Giderme

### 1. Yazıcı Bulunamıyor

**Semptom:** `requestDevice()` çağrıldığında MXW01 görünmüyor.

**Çözümler:**
- ✅ Yazıcının açık olduğundan emin olun
- ✅ Yazıcı başka bir cihaza bağlı olabilir (disconnect edin)
- ✅ Bluetooth izinlerinin verildiğini kontrol edin
- ✅ Android Bluetooth ayarlarından yazıcıyı "unut" ve tekrar eşleştirin
- ✅ Yazıcıyı yeniden başlatın (kapatıp açın)

```typescript
// Debug: Tüm cihazları listele
const devices = await BleClient.requestDevice({
  // namePrefix kaldırın, tüm cihazları görmek için
  optionalServices: [SERVICE_UUID],
});
```

### 2. Bağlantı Hemen Kesiliyor

**Semptom:** Bağlantı kurulur ama 1-2 saniye sonra disconnect oluyor.

**Çözümler:**
- ✅ `sleep(1500)` bekleme süresini artırın (2000-3000ms)
- ✅ Yazıcı pil seviyesini kontrol edin
- ✅ Yazıcı firmware'ini güncelleyin
- ✅ Başka uygulamalar yazıcıyı kullanıyor olabilir (kapatın)

```typescript
// Daha uzun stabilizasyon süresi
await BleClient.connect(device.deviceId, disconnectCallback);
await sleep(3000);  // 1500 → 3000
```

### 3. Yazdırma Yarıda Kesiliyor

**Semptom:** İlk 50-100 satır yazdırılıyor, sonra duruyor.

**Çözümler:**
- ✅ Chunk pause süresini artırın (350ms → 500ms)
- ✅ Chunk size'ı azaltın (30 → 20)
- ✅ Row delay'i artırın (20ms → 30ms)
- ✅ Yazıcı buffer'ı dolmuş olabilir, chunk sistemi aktif mi kontrol edin

```typescript
const settings: PrinterSettings = {
  paperWidth: 58,
  intensity: 230,
  chunkSize: 20,        // 30 → 20
  chunkPauseMs: 500,    // 350 → 500
  rowDelayMs: 30,       // 20 → 30
};
```

### 4. Baskı Çok Açık/Koyu

**Semptom:** Görsel çok soluk veya çok koyu çıkıyor.

**Çözümler:**
- ✅ Intensity değerini ayarlayın (0-255)
- ✅ Brightness/Contrast ayarlarını değiştirin
- ✅ Dithering threshold'unu ayarlayın
- ✅ Farklı dithering algoritması deneyin

```typescript
// Daha koyu baskı
const settings = {
  intensity: 255,  // Maksimum yoğunluk
};

// Görsel işleme
const jobs = [{
  type: 'image',
  imageData: '...',
  brightness: 1.3,   // Daha parlak
  contrast: 1.2,     // Daha kontrastlı
  threshold: 140,    // Daha koyu (varsayılan: 128)
}];
```

### 5. Görsel Bozuk Çıkıyor

**Semptom:** Görsel çizgili, yamuk veya bozuk.

**Çözümler:**
- ✅ Encode fonksiyonunda bit packing doğru mu kontrol edin
- ✅ Paper width doğru mu? (58mm = 384px, 80mm = 576px)
- ✅ Bytes per row hesaplaması: `Math.ceil(width / 8)`
- ✅ Dithering algoritmasını değiştirin

```typescript
// Debug: Encode çıktısını kontrol et
const encoded = encodeToPrinterFormat(imageData, 384);
console.log('First 20 bytes:', 
  Array.from(encoded.slice(0, 20))
    .map(b => '0x' + b.toString(16).padStart(2, '0'))
    .join(', ')
);
```

### 6. BLE Write Hatası

**Semptom:** `writeWithoutResponse` başarısız oluyor.

**Çözümler:**
- ✅ Characteristic UUID'leri doğru mu kontrol edin
- ✅ Service UUID doğru mu?
- ✅ Cihaz bağlı mı? (`isConnected` kontrolü)
- ✅ Data boyutu MTU limitini aşıyor olabilir (genellikle 512 byte)

```typescript
// MTU kontrolü
const mtu = await BleClient.getMtu(deviceId);
console.log('MTU:', mtu);

// Veri boyutu kontrolü
if (row.length > mtu - 3) {
  console.warn('Data too large for MTU!');
}
```

### 7. Memory Leak

**Semptom:** Uygulama zamanla yavaşlıyor, bellek kullanımı artıyor.

**Çözümler:**
- ✅ Canvas'ları temizleyin
- ✅ ImageData objelerini release edin
- ✅ Listener'ları unsubscribe edin
- ✅ useEffect cleanup fonksiyonlarını ekleyin

```typescript
useEffect(() => {
  const unsubscribe = subscribeToBluetoothState(listener);
  
  return () => {
    unsubscribe();  // Cleanup
  };
}, []);

// Canvas temizleme
const canvas = document.createElement('canvas');
// ... kullan ...
canvas.width = 0;
canvas.height = 0;
```

### 8. Progress Tracking Çalışmıyor

**Semptom:** Progress bar güncellenmiyor.

**Çözümler:**
- ✅ `onProgress` callback'i doğru mu?
- ✅ State güncellemesi yapılıyor mu?
- ✅ Chunk döngüsünde progress hesaplaması doğru mu?

```typescript
// Progress callback
const success = await printBluetooth(
  imageData, 
  rowCount, 
  settings, 
  (progress) => {
    console.log('Progress:', progress);
    setProgress(progress);  // State güncelle
  }
);
```

---

## 📊 Performans İpuçları

### 1. Dithering Algoritması Seçimi

- **Hızlı baskı:** `sierra-lite`, `threshold`
- **Dengeli:** `steinberg` (varsayılan)
- **Yüksek kalite:** `jarvis`, `stucki`

### 2. Chunk Optimizasyonu

```typescript
// Kısa baskılar (< 100 satır)
chunkSize: 50
chunkPauseMs: 250

// Orta baskılar (100-200 satır)
chunkSize: 30
chunkPauseMs: 350

// Uzun baskılar (200+ satır)
chunkSize: 20
chunkPauseMs: 500
```

### 3. Görsel Optimizasyonu

```typescript
// Büyük görselleri önce küçült
const maxWidth = 384;  // 58mm
if (img.width > maxWidth) {
  // Canvas ile resize et
  const scale = maxWidth / img.width;
  const newHeight = img.height * scale;
  // ...
}
```

---

## 📚 Ek Kaynaklar

### Resmi Dokümantasyon

- [Capacitor BLE Plugin](https://github.com/capacitor-community/bluetooth-le)
- [Web Bluetooth API](https://developer.mozilla.org/en-US/docs/Web/API/Web_Bluetooth_API)
- [Canvas API](https://developer.mozilla.org/en-US/docs/Web/API/Canvas_API)

### Dithering Algoritmaları

- [Floyd-Steinberg Dithering](https://en.wikipedia.org/wiki/Floyd%E2%80%93Steinberg_dithering)
- [Ordered Dithering](https://en.wikipedia.org/wiki/Ordered_dithering)
- [Error Diffusion](https://en.wikipedia.org/wiki/Error_diffusion)

---

## 📝 Özet

Bu dokümantasyon, MXW01 termal yazıcıya Bluetooth Low Energy üzerinden bağlanma ve yazdırma işlemlerini detaylı olarak açıklamaktadır.

### Temel Noktalar

✅ **Global State Yönetimi:** React'ten bağımsız, window-level state
✅ **BLE Bağlantı:** Capacitor BLE plugin ile native bağlantı
✅ **Chunk Sistemi:** Buffer taşması önleme, kararlı yazdırma
✅ **Gelişmiş Dithering:** 10+ algoritma, yüksek kalite
✅ **Görsel İşleme:** Brightness, contrast, gamma, sharpness
✅ **Çoklu İçerik:** Text, image, QR, barcode, table, banner
✅ **Progress Tracking:** Real-time yazdırma ilerlemesi
✅ **Hata Yönetimi:** Otomatik retry, kullanıcı dostu mesajlar

---

**Son Güncelleme:** 2024
**Versiyon:** 2.0
**Platform:** Capacitor + React + TypeScript


---

## 🔧 İleri Seviye Konular

### Otomatik Yeniden Bağlanma

Bağlantı kesildiğinde otomatik yeniden bağlanma mekanizması:

```typescript
let reconnectAttempts = 0;
const MAX_RECONNECT_ATTEMPTS = 3;
const RECONNECT_DELAY = 2000;

const handleDisconnect = async (deviceId: string) => {
  console.warn('⚠️ Disconnected:', deviceId);
  
  window.__BLUETOOTH_STATE__.deviceId = null;
  window.__BLUETOOTH_STATE__.deviceName = null;
  window.__BLUETOOTH_STATE__.isConnected = false;
  notifyListeners();
  
  // Otomatik yeniden bağlanma dene
  if (reconnectAttempts < MAX_RECONNECT_ATTEMPTS) {
    reconnectAttempts++;
    console.log(`🔄 Reconnect attempt ${reconnectAttempts}/${MAX_RECONNECT_ATTEMPTS}`);
    
    await sleep(RECONNECT_DELAY);
    
    try {
      const success = await autoConnectBluetooth();
      if (success) {
        reconnectAttempts = 0;
        toast.success('Yazıcı yeniden bağlandı');
      }
    } catch (error) {
      console.error('Reconnect failed:', error);
    }
  } else {
    toast.error('Yazıcı bağlantısı kesildi');
    reconnectAttempts = 0;
  }
};
```

### Bağlantı Durumu İzleme

```typescript
// Bağlantı sağlığını periyodik kontrol et
const startConnectionHealthCheck = () => {
  const interval = setInterval(async () => {
    const state = getBluetoothState();
    
    if (state.isConnected && state.deviceId) {
      try {
        // Basit bir komut gönder (ping)
        await sendCommand('2221A70000000000', 100);
        console.log('✓ Connection healthy');
      } catch (error) {
        console.error('❌ Connection lost');
        // Disconnect callback tetiklenecek
      }
    }
  }, 30000); // Her 30 saniyede bir
  
  return () => clearInterval(interval);
};
```

### Çoklu Yazıcı Desteği

```typescript
interface PrinterDevice {
  id: string;
  name: string;
  lastConnected: number;
}

const savedPrinters: PrinterDevice[] = JSON.parse(
  localStorage.getItem('savedPrinters') || '[]'
);

export const savePrinter = (device: BluetoothDevice) => {
  const printer: PrinterDevice = {
    id: device.deviceId,
    name: device.name || 'MXW01',
    lastConnected: Date.now(),
  };
  
  const existing = savedPrinters.findIndex(p => p.id === device.deviceId);
  if (existing >= 0) {
    savedPrinters[existing] = printer;
  } else {
    savedPrinters.push(printer);
  }
  
  localStorage.setItem('savedPrinters', JSON.stringify(savedPrinters));
};

export const getSavedPrinters = (): PrinterDevice[] => {
  return savedPrinters.sort((a, b) => b.lastConnected - a.lastConnected);
};

export const connectToSavedPrinter = async (printerId: string): Promise<boolean> => {
  try {
    await initializeBLE();
    await BleClient.connect(printerId, handleDisconnect);
    await sleep(1500);
    
    window.__BLUETOOTH_STATE__.deviceId = printerId;
    window.__BLUETOOTH_STATE__.deviceName = 'MXW01';
    window.__BLUETOOTH_STATE__.isConnected = true;
    notifyListeners();
    
    return true;
  } catch (error) {
    console.error('Connect to saved printer failed:', error);
    return false;
  }
};
```

---

## 📐 Kağıt Boyutları ve Çözünürlük

### Desteklenen Kağıt Genişlikleri

| Kağıt | Genişlik (mm) | Piksel | Bytes/Row | Açıklama |
|-------|---------------|--------|-----------|----------|
| 58mm | 58 | 384 | 48 | Standart fiş yazıcısı |
| 80mm | 80 | 576 | 72 | Geniş format |

### Piksel Hesaplaması

```typescript
// DPI: 203 (8 dots/mm)
const DPI = 203;
const MM_PER_INCH = 25.4;

// 58mm kağıt
const width58mm = Math.floor((58 / MM_PER_INCH) * DPI);  // 384 piksel

// 80mm kağıt
const width80mm = Math.floor((80 / MM_PER_INCH) * DPI);  // 576 piksel

// Bytes per row
const bytesPerRow58 = Math.ceil(384 / 8);  // 48 byte
const bytesPerRow80 = Math.ceil(576 / 8);  // 72 byte
```

### Maksimum Baskı Uzunluğu

```typescript
// Teorik maksimum (yazıcı belleği)
const MAX_ROWS_THEORETICAL = 65535;  // 16-bit limit

// Pratik maksimum (test edilmiş)
const MAX_ROWS_PRACTICAL = 10000;    // ~1.2 metre

// Önerilen maksimum (kararlı)
const MAX_ROWS_RECOMMENDED = 5000;   // ~60 cm
```

---

## 🎯 Yazdırma Kalitesi Optimizasyonu

### Görsel Ön İşleme Pipeline

```typescript
async function preprocessImage(
  imageData: ImageData,
  settings: ImageSettings
): Promise<ImageData> {
  let processed = imageData;
  
  // 1. Brightness (parlaklık)
  if (settings.brightness !== 1) {
    processed = applyBrightness(processed, settings.brightness);
  }
  
  // 2. Contrast (kontrast)
  if (settings.contrast !== 1) {
    processed = applyContrast(processed, settings.contrast);
  }
  
  // 3. Gamma (ton eğrisi)
  if (settings.gamma !== 1) {
    processed = applyGamma(processed, settings.gamma);
  }
  
  // 4. Sharpness (keskinlik)
  if (settings.sharpness > 1) {
    processed = applySharpness(processed, settings.sharpness);
  }
  
  // 5. Flip/Rotate
  if (settings.flipH) processed = flipHorizontal(processed);
  if (settings.flipV) processed = flipVertical(processed);
  if (settings.rotate) processed = rotateImage(processed, settings.rotate);
  
  // 6. Grayscale
  processed = imageDataToGrayscale(processed);
  
  // 7. Invert (negatif)
  if (settings.invert) {
    processed = invertImage(processed);
  }
  
  // 8. Dithering
  processed = applyDither(
    processed, 
    settings.dither || 'steinberg',
    settings.threshold || 128
  );
  
  return processed;
}
```

### Kalite Profilleri

```typescript
const QUALITY_PROFILES = {
  draft: {
    dither: 'threshold',
    threshold: 128,
    brightness: 1.0,
    contrast: 1.0,
    gamma: 1.0,
    sharpness: 1.0,
  },
  normal: {
    dither: 'steinberg',
    threshold: 128,
    brightness: 1.1,
    contrast: 1.1,
    gamma: 1.0,
    sharpness: 1.0,
  },
  high: {
    dither: 'jarvis',
    threshold: 128,
    brightness: 1.2,
    contrast: 1.2,
    gamma: 0.9,
    sharpness: 1.2,
  },
  photo: {
    dither: 'stucki',
    threshold: 140,
    brightness: 1.3,
    contrast: 1.3,
    gamma: 0.85,
    sharpness: 1.3,
  },
};
```

### Metin Render Optimizasyonu

```typescript
// Metin için özel ayarlar
const TEXT_RENDER_SETTINGS = {
  // Anti-aliasing kapalı (daha keskin)
  imageSmoothingEnabled: false,
  
  // Font rendering
  textRendering: 'optimizeLegibility',
  
  // Subpixel rendering kapalı
  fontSmooth: 'never',
};

// Canvas context ayarları
ctx.imageSmoothingEnabled = false;
ctx.textRendering = 'optimizeLegibility';
ctx.font = 'bold 32px system-ui, -apple-system, sans-serif';
```

---

## 🔒 Güvenlik ve İzinler

### Android İzin Yönetimi

```typescript
import { Capacitor } from '@capacitor/core';
import { PermissionStatus } from '@capacitor/core';

export const checkBluetoothPermissions = async (): Promise<boolean> => {
  if (!Capacitor.isNativePlatform()) return true;
  
  try {
    // Android 12+ için yeni izinler
    if (Capacitor.getPlatform() === 'android') {
      const permissions = [
        'android.permission.BLUETOOTH_SCAN',
        'android.permission.BLUETOOTH_CONNECT',
      ];
      
      // İzin kontrolü (native kod gerekli)
      // Bu kısım native plugin ile yapılmalı
      return true;
    }
    
    return true;
  } catch (error) {
    console.error('Permission check failed:', error);
    return false;
  }
};

export const requestBluetoothPermissions = async (): Promise<boolean> => {
  // Capacitor'da izin isteme
  // Native plugin gerekli
  return true;
};
```

### Veri Güvenliği

```typescript
// Hassas veri yazdırma önleme
export const sanitizePrintData = (text: string): string => {
  // Kredi kartı numarası maskeleme
  text = text.replace(/\b\d{4}[\s-]?\d{4}[\s-]?\d{4}[\s-]?\d{4}\b/g, 
    (match) => match.slice(0, 4) + ' **** **** ' + match.slice(-4));
  
  // Telefon numarası maskeleme
  text = text.replace(/\b\d{3}[\s-]?\d{3}[\s-]?\d{4}\b/g,
    (match) => '***-***-' + match.slice(-4));
  
  return text;
};

// Yazdırma geçmişi şifreleme
export const encryptPrintHistory = (data: any): string => {
  // Basit base64 encoding (production'da gerçek şifreleme kullanın)
  return btoa(JSON.stringify(data));
};

export const decryptPrintHistory = (encrypted: string): any => {
  return JSON.parse(atob(encrypted));
};
```

---

## 📊 Yazdırma İstatistikleri ve Loglama

### İstatistik Toplama

```typescript
interface PrintStats {
  totalPrints: number;
  totalRows: number;
  totalBytes: number;
  averagePrintTime: number;
  successRate: number;
  lastPrintDate: number;
}

const stats: PrintStats = JSON.parse(
  localStorage.getItem('printStats') || 
  '{"totalPrints":0,"totalRows":0,"totalBytes":0,"averagePrintTime":0,"successRate":100,"lastPrintDate":0}'
);

export const updatePrintStats = (
  rowCount: number,
  byteCount: number,
  printTime: number,
  success: boolean
) => {
  stats.totalPrints++;
  stats.totalRows += rowCount;
  stats.totalBytes += byteCount;
  
  // Moving average
  stats.averagePrintTime = 
    (stats.averagePrintTime * (stats.totalPrints - 1) + printTime) / stats.totalPrints;
  
  // Success rate
  const successCount = Math.round(stats.successRate * (stats.totalPrints - 1) / 100);
  stats.successRate = ((successCount + (success ? 1 : 0)) / stats.totalPrints) * 100;
  
  stats.lastPrintDate = Date.now();
  
  localStorage.setItem('printStats', JSON.stringify(stats));
};

export const getPrintStats = (): PrintStats => stats;
```

### Detaylı Loglama

```typescript
enum LogLevel {
  DEBUG = 0,
  INFO = 1,
  WARN = 2,
  ERROR = 3,
}

class PrintLogger {
  private logs: Array<{
    timestamp: number;
    level: LogLevel;
    message: string;
    data?: any;
  }> = [];
  
  private maxLogs = 1000;
  
  log(level: LogLevel, message: string, data?: any) {
    this.logs.push({
      timestamp: Date.now(),
      level,
      message,
      data,
    });
    
    // Limit log size
    if (this.logs.length > this.maxLogs) {
      this.logs.shift();
    }
    
    // Console output
    const prefix = ['🔍', 'ℹ️', '⚠️', '❌'][level];
    console.log(`${prefix} [${new Date().toISOString()}] ${message}`, data || '');
  }
  
  debug(message: string, data?: any) {
    this.log(LogLevel.DEBUG, message, data);
  }
  
  info(message: string, data?: any) {
    this.log(LogLevel.INFO, message, data);
  }
  
  warn(message: string, data?: any) {
    this.log(LogLevel.WARN, message, data);
  }
  
  error(message: string, data?: any) {
    this.log(LogLevel.ERROR, message, data);
  }
  
  getLogs(level?: LogLevel) {
    if (level !== undefined) {
      return this.logs.filter(log => log.level >= level);
    }
    return this.logs;
  }
  
  exportLogs(): string {
    return JSON.stringify(this.logs, null, 2);
  }
  
  clearLogs() {
    this.logs = [];
  }
}

export const logger = new PrintLogger();
```

### Kullanım Örneği

```typescript
export const printBluetooth = async (
  imageData: Uint8Array,
  rowCount: number,
  settings: PrinterSettings,
  onProgress?: (progress: number) => void
): Promise<boolean> => {
  const startTime = Date.now();
  logger.info('Print started', { rowCount, settings });
  
  try {
    // ... yazdırma kodu ...
    
    const printTime = Date.now() - startTime;
    logger.info('Print completed', { printTime, rowCount });
    updatePrintStats(rowCount, imageData.length, printTime, true);
    
    return true;
  } catch (error) {
    logger.error('Print failed', { error, rowCount });
    updatePrintStats(rowCount, imageData.length, Date.now() - startTime, false);
    throw error;
  }
};
```

