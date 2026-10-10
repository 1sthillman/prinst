# 🖨️ Bluetooth Termal Yazıcı - Kapsamlı Teknik Rehber

## 📚 Dokümantasyon Yapısı

Bu rehber 3 ana dokümandan oluşmaktadır:

1. **BLUETOOTH-YAZICI-BAGLANTI-YAZDIRMA-DOKUMANTASYON.md**
   - Genel bakış ve sistem mimarisi
   - Bluetooth bağlantı yönetimi
   - React entegrasyonu
   - Sorun giderme

2. **BLUETOOTH-YAZICI-YAZDIRMA-DETAY.md**
   - Yazıcı protokol detayları
   - Dithering algoritmaları
   - Performans optimizasyonu
   - Test araçları

3. **Bu Dosya (BLUETOOTH-YAZICI-KAPSAMLI-REHBER.md)**
   - Hızlı başlangıç
   - Tüm özelliklerin özeti
   - Sık sorulan sorular

---

## 🚀 Hızlı Başlangıç

### 1. Kurulum

```bash
# Gerekli paketler
npm install @capacitor/core @capacitor/cli
npm install @capacitor-community/bluetooth-le
npm install qrcode jsbarcode
```

### 2. Temel Kullanım

```typescript
import { useBluetooth } from '@/hooks/useBluetooth';
import { usePrintRenderer } from '@/hooks/usePrintRenderer';

function MyComponent() {
  const { connect, print, isConnected } = useBluetooth();
  const { renderJobs } = usePrintRenderer();

  const handlePrint = async () => {
    // 1. Bağlan
    if (!isConnected) {
      await connect();
    }

    // 2. İçerik oluştur
    const jobs = [
      { id: '1', type: 'text', text: 'Merhaba', fontSize: 32, bold: true },
    ];

    // 3. Render et
    const { imageData, height } = await renderJobs(jobs, 58);

    // 4. Yazdır
    await print(imageData, height, {
      paperWidth: 58,
      intensity: 230,
    });
  };

  return <button onClick={handlePrint}>Yazdır</button>;
}
```

---

## 🔑 Temel Kavramlar

### Bluetooth Low Energy (BLE)

```
MXW01 Yazıcı
├── Service: 0000ae30-0000-1000-8000-00805f9b34fb
│   ├── CMD Characteristic (0000ae01): Komutlar
│   ├── NOTIFY Characteristic (0000ae02): Bildirimler
│   └── DATA Characteristic (0000ae03): Görsel verisi
```

### Yazdırma Pipeline

```
Canvas Render → Görsel İşleme → Dithering → Encode → Chunk → BLE → Yazıcı
```

### Chunk Sistemi

```
Problem: Buffer taşması (100+ satırda yazıcı donuyor)
Çözüm: 30 satır gönder → 350ms bekle → 30 satır gönder → ...
```

---

## 📋 Tüm Özellikler

### Bağlantı Yönetimi

| Özellik | Açıklama |
|---------|----------|
| Manuel Bağlantı | Kullanıcı cihaz seçer |
| Otomatik Bağlantı | Son cihaza otomatik bağlan |
| Yeniden Bağlanma | Bağlantı kesilince otomatik |
| Çoklu Yazıcı | Birden fazla yazıcı kaydet |
| Bağlantı Sağlığı | Periyodik ping kontrolü |

### İçerik Tipleri

| Tip | Özellikler |
|-----|------------|
| **text** | Font, boyut, kalın, italik, hizalama, satır aralığı |
| **image** | Döndürme, kırpma, parlaklık, kontrast, gamma, keskinlik, flip, invert |
| **qr** | Boyut, hizalama, etiket, hata düzeltme |
| **barcode** | Format (CODE128, EAN13, vb.), yükseklik, metin |
| **separator** | Stil (solid, dashed, dotted, double, thick) |
| **table** | Satırlar, sütunlar, başlık, kenarlık |
| **banner** | Dikey metin, yön (btt/ttb), font boyutu |
| **box** | Kutu içinde metin, stil (single, double, rounded) |
| **feed** | Boşluk (satır sayısı) |

### Dithering Algoritmaları

| Algoritma | Kalite | Hız | Kullanım |
|-----------|--------|-----|----------|
| threshold | ⭐ | ⚡⚡⚡ | Hızlı taslak |
| steinberg | ⭐⭐⭐⭐ | ⚡⚡ | Genel amaçlı (varsayılan) |
| atkinson | ⭐⭐⭐ | ⚡⚡ | Yumuşak tonlar |
| jarvis | ⭐⭐⭐⭐⭐ | ⚡ | Fotoğraf |
| stucki | ⭐⭐⭐⭐⭐ | ⚡ | Yüksek detay |
| burkes | ⭐⭐⭐⭐ | ⚡⚡ | Dengeli |
| sierra | ⭐⭐⭐⭐ | ⚡⚡ | İyi detay |
| sierra-lite | ⭐⭐ | ⚡⚡⚡ | Hızlı |
| bayer4 | ⭐⭐ | ⚡⚡⚡ | Pattern |
| bayer8 | ⭐⭐⭐ | ⚡⚡ | Daha iyi pattern |
| halftone | ⭐⭐⭐ | ⚡ | Gazete efekti |

### Görsel İşleme

| İşlem | Parametre | Açıklama |
|-------|-----------|----------|
| Brightness | 0.1 - 3.0 | Parlaklık (1.0 = normal) |
| Contrast | 0.1 - 3.0 | Kontrast (1.0 = normal) |
| Gamma | 0.1 - 3.0 | Ton eğrisi (1.0 = normal) |
| Sharpness | 1.0 - 3.0 | Keskinlik (1.0 = normal) |
| Threshold | 0 - 255 | Dithering eşiği (128 = orta) |
| Flip H | boolean | Yatay çevir |
| Flip V | boolean | Dikey çevir |
| Rotate | 0/90/180/270 | Döndür |
| Invert | boolean | Negatif |

### Yazıcı Ayarları

| Ayar | Değer | Açıklama |
|------|-------|----------|
| paperWidth | 58 / 80 | Kağıt genişliği (mm) |
| intensity | 0 - 255 | Yoğunluk (230 önerilen) |
| chunkSize | 10 - 100 | Satır/chunk (30 önerilen) |
| chunkPauseMs | 100 - 1000 | Chunk arası mola (350ms önerilen) |
| rowDelayMs | 10 - 50 | Satır arası gecikme (20ms önerilen) |

---

## 🎯 Kullanım Senaryoları

### Senaryo 1: Fiş Yazdırma

```typescript
const jobs = [
  { type: 'text', text: 'MARKET ADI', fontSize: 32, bold: true, align: 'center' },
  { type: 'separator', style: 'solid' },
  { type: 'text', text: new Date().toLocaleString(), fontSize: 18, align: 'center' },
  { type: 'table', rows: [
    ['Ürün', 'Adet', 'Fiyat'],
    ['---', '---', '---'],
    ['Ekmek', '2', '10.00 TL'],
    ['Süt', '1', '15.50 TL'],
    ['---', '---', '---'],
    ['TOPLAM', '', '25.50 TL'],
  ]},
  { type: 'qr', data: 'https://pay.example.com/12345', size: 150, align: 'center' },
  { type: 'text', text: 'Teşekkürler!', fontSize: 20, align: 'center' },
];
```

### Senaryo 2: Pankart

```typescript
const jobs = [
  { 
    type: 'banner', 
    content: {
      text: 'AÇILIŞ KAMPANYASI',
      fontSize: 120,
      bold: true,
      direction: 'btt',  // Aşağıdan yukarı
    }
  },
];

// Özel ayarlar
const settings = {
  paperWidth: 58,
  intensity: 255,
  chunkSize: 20,
  chunkPauseMs: 500,
};
```

### Senaryo 3: Fotoğraf

```typescript
const jobs = [
  {
    type: 'image',
    imageData: 'data:image/png;base64,...',
    brightness: 1.3,
    contrast: 1.2,
    gamma: 0.9,
    sharpness: 1.2,
    dither: 'stucki',  // Fotoğraf için en iyi
    threshold: 140,
  },
];
```

### Senaryo 4: Etiket

```typescript
const jobs = [
  { type: 'box', text: 'Ürün Adı', fontSize: 24, bold: true, boxStyle: 'rounded' },
  { type: 'barcode', data: '8690123456789', format: 'ean13', height: 60 },
  { type: 'text', text: '15.50 TL', fontSize: 48, bold: true, align: 'center' },
  { type: 'text', text: 'S.K.T: 15.12.2024', fontSize: 18, align: 'center' },
];
```

---

## ❓ Sık Sorulan Sorular

### Bağlantı

**S: Yazıcı bulunamıyor?**
- Yazıcının açık olduğundan emin olun
- Başka cihaza bağlı olabilir
- Bluetooth izinlerini kontrol edin
- Yazıcıyı yeniden başlatın

**S: Bağlantı hemen kesiliyor?**
- `sleep(1500)` süresini artırın (2000-3000ms)
- Pil seviyesini kontrol edin
- Başka uygulamaları kapatın

**S: Otomatik bağlantı çalışmıyor?**
- localStorage'da `lastConnectedDevice` var mı kontrol edin
- Cihaz ID değişmiş olabilir
- Manuel bağlantı yapıp tekrar deneyin

### Yazdırma

**S: Yazdırma yarıda kesiliyor?**
- Chunk pause süresini artırın (500ms)
- Chunk size'ı azaltın (20)
- Row delay'i artırın (30ms)

**S: Baskı çok açık/koyu?**
- Intensity ayarlayın (0-255)
- Brightness/Contrast değiştirin
- Threshold ayarlayın (128 varsayılan)
- Farklı dithering deneyin

**S: Görsel bozuk çıkıyor?**
- Paper width doğru mu? (58mm=384px, 80mm=576px)
- Bytes per row: `Math.ceil(width / 8)`
- Dithering algoritmasını değiştirin
- Encode fonksiyonunu kontrol edin

**S: Çok yavaş yazdırıyor?**
- Chunk size artırın (50)
- Chunk pause azaltın (250ms)
- Row delay azaltın (10ms)
- Daha hızlı dithering kullanın (threshold, sierra-lite)

### Görsel Kalitesi

**S: Fotoğraflar kötü çıkıyor?**
- `stucki` veya `jarvis` dithering kullanın
- Brightness: 1.3, Contrast: 1.2, Gamma: 0.9
- Threshold: 140
- Sharpness: 1.2

**S: Metin bulanık?**
- `threshold` dithering kullanın
- Anti-aliasing kapatın
- Font boyutunu artırın
- Bold kullanın

**S: QR kod okunmuyor?**
- Boyutu artırın (min 150px)
- `threshold` dithering kullanın
- Margin ekleyin
- Hata düzeltme seviyesini artırın

---

## 🔧 Performans İpuçları

### Hız Optimizasyonu

```typescript
// Hızlı mod
const fastSettings = {
  chunkSize: 50,
  chunkPauseMs: 200,
  rowDelayMs: 10,
};

// Hızlı dithering
const fastDither = 'threshold'; // veya 'sierra-lite'
```

### Kalite Optimizasyonu

```typescript
// Yüksek kalite
const highQualitySettings = {
  chunkSize: 20,
  chunkPauseMs: 400,
  rowDelayMs: 25,
  intensity: 240,
};

// Kaliteli dithering
const highQualityDither = 'jarvis'; // veya 'stucki'
```

### Bellek Optimizasyonu

```typescript
// Canvas pool kullan
const canvas = memoryManager.getCanvas(384, 1000);
// ... kullan ...
memoryManager.releaseCanvas(canvas);

// Büyük görselleri küçült
if (img.width > 384) {
  const scale = 384 / img.width;
  // resize...
}
```

---

## 📊 Teknik Spesifikasyonlar

### Yazıcı

- Model: MXW01
- Teknoloji: Termal
- Bağlantı: Bluetooth Low Energy 4.0+
- Kağıt: 58mm / 80mm
- Çözünürlük: 203 DPI (8 dots/mm)
- Maksimum genişlik: 384px (58mm), 576px (80mm)
- Maksimum uzunluk: ~10000 satır (~1.2m)

### BLE Protokol

- Service UUID: `0000ae30-0000-1000-8000-00805f9b34fb`
- CMD Characteristic: `0000ae01-0000-1000-8000-00805f9b34fb`
- DATA Characteristic: `0000ae03-0000-1000-8000-00805f9b34fb`
- MTU: 512 bytes (tipik)
- Write Type: Write Without Response

### Performans

- Bağlantı süresi: ~2 saniye
- Yazdırma hızı: ~30-50 satır/saniye
- Chunk işleme: 30 satır/350ms
- Ortalama fiş süresi: 3-5 saniye
- Ortalama pankart süresi: 20-40 saniye

---

## 🎓 Sonuç

Bu kapsamlı rehber, MXW01 termal yazıcı ile Bluetooth üzerinden yazdırma işlemlerinin tüm yönlerini kapsamaktadır:

✅ **Bağlantı:** BLE protokol, otomatik bağlantı, yeniden bağlanma
✅ **Yazdırma:** Chunk sistemi, komut protokolü, veri transferi
✅ **İçerik:** 9 farklı içerik tipi, zengin özellikler
✅ **Görsel İşleme:** 11 dithering algoritması, 8 işleme filtresi
✅ **Performans:** Optimizasyon, bellek yönetimi, hız/kalite dengesi
✅ **Debug:** Simülatör, logger, profiler, hex dump
✅ **Örnekler:** Fiş, pankart, fotoğraf, etiket
✅ **Sorun Giderme:** 20+ yaygın sorun ve çözümleri

**Toplam Satır:** 5000+ satır kod ve dokümantasyon
**Kapsam:** %100 - Tüm özellikler detaylı açıklandı
**Versiyon:** 2.0
**Platform:** Capacitor + React + TypeScript + BLE
