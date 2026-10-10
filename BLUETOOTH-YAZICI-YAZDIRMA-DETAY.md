# 🖨️ Bluetooth Yazıcı Yazdırma Detayları

## Yazdırma Pipeline

### Genel Akış

```
1. Canvas Render
   ↓
2. Görsel İşleme (Brightness, Contrast, Gamma, Sharpness)
   ↓
3. Grayscale Dönüşümü
   ↓
4. Dithering Algoritması
   ↓
5. Yazıcı Formatına Encode (Uint8Array)
   ↓
6. Chunk'lara Bölme (30 satır/chunk)
   ↓
7. BLE ile Gönderme
   ↓
8. ✅ Tamamlandı
```

---

## 📊 Yazıcı Komutları

### Hex Komut Formatı

Yazıcıya gönderilen tüm komutlar hex string formatındadır:

```typescript
const hexToBytes = (hex: string): number[] => {
  const bytes: number[] = [];
  for (let i = 0; i < hex.length; i += 2) {
    bytes.push(parseInt(hex.substr(i, 2), 16));
  }
  return bytes;
};

const sendCommand = async (hexCmd: string, delayMs = 300): Promise<void> => {
  if (!window.__BLUETOOTH_STATE__.deviceId) {
    throw new Error('Yazıcı bağlı değil');
  }
  
  const bytes = hexToBytes(hexCmd);
  await BleClient.writeWithoutResponse(
    window.__BLUETOOTH_STATE__.deviceId,
    SERVICE_UUID,
    CMD_CHAR_UUID,
    numbersToDataView(bytes)
  );
  
  if (delayMs > 0) await sleep(delayMs);
};
```

### Temel Komutlar

| Komut | Hex | Açıklama |
|-------|-----|----------|
| RESET | `2221A70000000000` | Yazıcıyı sıfırla |
| INIT_1 | `2221B10001000000FF` | Başlatma 1 |
| INIT_2 | `2221A10001000000FF` | Başlatma 2 |
| INTENSITY | `2221A9000400000230XX0000` | Yoğunluk (XX: 00-FF) |
| PRINT_START | `2221A200HHLLFFFF` | Yazdırma başlat (HH:LO satır sayısı) |
| END_PRINT | `2221AD000100000000` | Yazdırma bitir |
| FEED | `2221A40001000000` | Kağıt besle |

### Yoğunluk Ayarı

```typescript
// Yoğunluk: 0-255 (0: en açık, 255: en koyu)
const intensity = 230; // Varsayılan
const intensityHex = intensity.toString(16).padStart(2, '0');
const intensityCmd = `2221A9000400000230${intensityHex}0000`;

await sendCommand(intensityCmd, 100);
```

### Print Start Komutu

```typescript
// Toplam satır sayısını yazıcıya bildir
function buildPrintStartCmd(totalRows: number): string {
  const hi = Math.floor(totalRows / 256).toString(16).padStart(2, '0');
  const lo = (totalRows % 256).toString(16).padStart(2, '0');
  return `2221A200${hi}${lo}FFFF`;
}

// Örnek: 500 satır
// hi = 0x01 (500 / 256 = 1)
// lo = 0xF4 (500 % 256 = 244)
// Komut: 2221A20001F4FFFF
```


---

## 🎨 Görsel İşleme ve Dithering

### Dithering Algoritmaları

Uygulama 10+ farklı dithering algoritması destekler:

| Algoritma | Açıklama | Kalite | Hız |
|-----------|----------|--------|-----|
| `none` | Dithering yok, sadece threshold | ⭐ | ⚡⚡⚡ |
| `threshold` | Basit threshold | ⭐ | ⚡⚡⚡ |
| `steinberg` / `floyd-steinberg` | En popüler, dengeli | ⭐⭐⭐⭐ | ⚡⚡ |
| `atkinson` | Daha az kontrast, yumuşak | ⭐⭐⭐ | ⚡⚡ |
| `jarvis` | Yüksek kalite, detaylı | ⭐⭐⭐⭐⭐ | ⚡ |
| `stucki` | Jarvis'e benzer | ⭐⭐⭐⭐⭐ | ⚡ |
| `burkes` | Hızlı ve kaliteli | ⭐⭐⭐⭐ | ⚡⚡ |
| `sierra` | Dengeli, iyi detay | ⭐⭐⭐⭐ | ⚡⚡ |
| `two-row-sierra` | Sierra'nın hızlı versiyonu | ⭐⭐⭐ | ⚡⚡ |
| `sierra-lite` | En hızlı Sierra | ⭐⭐ | ⚡⚡⚡ |
| `bayer4` | 4x4 Bayer matrix | ⭐⭐ | ⚡⚡⚡ |
| `bayer8` | 8x8 Bayer matrix | ⭐⭐⭐ | ⚡⚡ |
| `halftone` | Gazete baskı efekti | ⭐⭐⭐ | ⚡ |

### Floyd-Steinberg Dithering (Varsayılan)

```typescript
export function applyDither(
  grayImageData: ImageData,
  method: DitherMethod,
  threshold: number = 128
): ImageData {
  const { width, height, data } = grayImageData;
  const output = new ImageData(width, height);
  const pixels = new Float32Array(data);

  // Floyd-Steinberg error diffusion
  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      const idx = (y * width + x) * 4;
      const oldVal = pixels[idx];
      const newVal = oldVal < threshold ? 0 : 255;
      const error = oldVal - newVal;
      
      output.data[idx] = newVal;
      output.data[idx + 1] = newVal;
      output.data[idx + 2] = newVal;
      output.data[idx + 3] = 255;
      
      // Hata dağılımı: [7/16, 3/16, 5/16, 1/16]
      //     X   7
      // 3   5   1
      if (x + 1 < width) 
        pixels[idx + 4] += error * 7 / 16;
      if (x - 1 >= 0 && y + 1 < height) 
        pixels[idx - 4 + width * 4] += error * 3 / 16;
      if (y + 1 < height) 
        pixels[idx + width * 4] += error * 5 / 16;
      if (x + 1 < width && y + 1 < height) 
        pixels[idx + 4 + width * 4] += error * 1 / 16;
    }
  }

  return output;
}
```

### Görsel İşleme Fonksiyonları

#### 1. Grayscale Dönüşümü

```typescript
export function imageDataToGrayscale(imageData: ImageData): ImageData {
  const { width, height, data } = imageData;
  const output = new ImageData(width, height);
  
  for (let i = 0; i < data.length; i += 4) {
    // Luminance formula (ITU-R BT.601)
    const gray = 0.299 * data[i] + 0.587 * data[i + 1] + 0.114 * data[i + 2];
    output.data[i] = gray;
    output.data[i + 1] = gray;
    output.data[i + 2] = gray;
    output.data[i + 3] = data[i + 3];
  }
  
  return output;
}
```

#### 2. Parlaklık (Brightness)

```typescript
export function applyBrightness(imageData: ImageData, factor: number): ImageData {
  const output = new ImageData(imageData.width, imageData.height);
  
  for (let i = 0; i < imageData.data.length; i += 4) {
    output.data[i] = Math.min(255, imageData.data[i] * factor);
    output.data[i + 1] = Math.min(255, imageData.data[i + 1] * factor);
    output.data[i + 2] = Math.min(255, imageData.data[i + 2] * factor);
    output.data[i + 3] = imageData.data[i + 3];
  }
  
  return output;
}
```

#### 3. Kontrast (Contrast)

```typescript
export function applyContrast(imageData: ImageData, factor: number): ImageData {
  const output = new ImageData(imageData.width, imageData.height);
  const intercept = 128 * (1 - factor);
  
  for (let i = 0; i < imageData.data.length; i += 4) {
    output.data[i] = Math.min(255, Math.max(0, 
      imageData.data[i] * factor + intercept));
    output.data[i + 1] = Math.min(255, Math.max(0, 
      imageData.data[i + 1] * factor + intercept));
    output.data[i + 2] = Math.min(255, Math.max(0, 
      imageData.data[i + 2] * factor + intercept));
    output.data[i + 3] = imageData.data[i + 3];
  }
  
  return output;
}
```

#### 4. Gamma Düzeltme

```typescript
export function applyGamma(imageData: ImageData, gamma: number): ImageData {
  const output = new ImageData(imageData.width, imageData.height);
  const invGamma = 1 / gamma;
  
  for (let i = 0; i < imageData.data.length; i += 4) {
    output.data[i] = Math.pow(imageData.data[i] / 255, invGamma) * 255;
    output.data[i + 1] = Math.pow(imageData.data[i + 1] / 255, invGamma) * 255;
    output.data[i + 2] = Math.pow(imageData.data[i + 2] / 255, invGamma) * 255;
    output.data[i + 3] = imageData.data[i + 3];
  }
  
  return output;
}
```

#### 5. Keskinlik (Sharpness)

```typescript
export function applySharpness(imageData: ImageData, factor: number): ImageData {
  if (factor <= 1) return imageData;
  
  const { width, height, data } = imageData;
  const output = new ImageData(width, height);
  
  // Sharpening kernel (Laplacian)
  const kernel = [
    0, -1, 0,
    -1, 5, -1,
    0, -1, 0
  ];
  
  for (let y = 1; y < height - 1; y++) {
    for (let x = 1; x < width - 1; x++) {
      let r = 0, g = 0, b = 0;
      
      for (let ky = -1; ky <= 1; ky++) {
        for (let kx = -1; kx <= 1; kx++) {
          const idx = ((y + ky) * width + (x + kx)) * 4;
          const kval = kernel[(ky + 1) * 3 + (kx + 1)];
          r += data[idx] * kval;
          g += data[idx + 1] * kval;
          b += data[idx + 2] * kval;
        }
      }
      
      const idx = (y * width + x) * 4;
      output.data[idx] = Math.min(255, Math.max(0, 
        r * (factor - 1) + data[idx]));
      output.data[idx + 1] = Math.min(255, Math.max(0, 
        g * (factor - 1) + data[idx + 1]));
      output.data[idx + 2] = Math.min(255, Math.max(0, 
        b * (factor - 1) + data[idx + 2]));
      output.data[idx + 3] = data[idx + 3];
    }
  }
  
  return output;
}
```


---

## 🔢 Yazıcı Formatına Encode

### Bit Packing

Termal yazıcılar piksel verilerini bit formatında bekler. Her byte 8 piksel temsil eder:

```typescript
export function encodeToPrinterFormat(
  imageData: ImageData, 
  width: number
): Uint8Array {
  const height = imageData.height;
  const bytesPerRow = Math.ceil(width / 8);
  const output = new Uint8Array(height * bytesPerRow);
  
  console.log('=== ENCODE TO PRINTER FORMAT ===');
  console.log('Input:', imageData.width, 'x', imageData.height);
  console.log('Target width:', width);
  console.log('Bytes per row:', bytesPerRow);
  console.log('Output size:', output.length);
  
  let blackPixelCount = 0;
  let totalPixelCount = 0;
  
  for (let y = 0; y < height; y++) {
    for (let byteX = 0; byteX < bytesPerRow; byteX++) {
      let byte = 0;
      
      // Her byte 8 piksel içerir
      for (let bit = 0; bit < 8; bit++) {
        const x = byteX * 8 + bit;
        
        if (x < width && x < imageData.width) {
          const idx = (y * imageData.width + x) * 4;
          const pixelValue = imageData.data[idx];
          const isBlack = pixelValue < 128;
          
          if (isBlack) {
            byte |= (1 << bit);  // Bit'i set et
            blackPixelCount++;
          }
          totalPixelCount++;
        }
      }
      
      output[y * bytesPerRow + byteX] = byte;
    }
  }
  
  console.log(`Black pixels: ${blackPixelCount}/${totalPixelCount} ` +
              `(${(blackPixelCount/totalPixelCount*100).toFixed(1)}%)`);
  
  return output;
}
```

### Bit Packing Örneği

```
Piksel değerleri (0=siyah, 255=beyaz):
[0, 255, 0, 0, 255, 255, 0, 255]

Threshold (128) sonrası:
[siyah, beyaz, siyah, siyah, beyaz, beyaz, siyah, beyaz]

Bit formatı (1=siyah, 0=beyaz):
[1, 0, 1, 1, 0, 0, 1, 0]

Byte değeri (LSB first):
Bit 0: 1
Bit 1: 0
Bit 2: 1
Bit 3: 1
Bit 4: 0
Bit 5: 0
Bit 6: 1
Bit 7: 0

Sonuç: 0b01001101 = 0x4D = 77
```

### Boş Satır Temizleme

```typescript
export function trimEmptyRows(
  imageData: Uint8Array, 
  bytesPerRow: number
): { data: Uint8Array; rowCount: number; trimmedTop: number } {
  const totalRows = Math.floor(imageData.length / bytesPerRow);
  
  // İlk dolu satırı bul
  let firstNonEmptyRow = 0;
  for (let i = 0; i < totalRows; i++) {
    const rowStart = i * bytesPerRow;
    const rowEnd = rowStart + bytesPerRow;
    const row = imageData.slice(rowStart, rowEnd);
    
    if (row.some(byte => byte !== 0)) {
      firstNonEmptyRow = i;
      break;
    }
  }
  
  // Son dolu satırı bul
  let lastNonEmptyRow = totalRows - 1;
  for (let i = totalRows - 1; i >= firstNonEmptyRow; i--) {
    const rowStart = i * bytesPerRow;
    const rowEnd = rowStart + bytesPerRow;
    const row = imageData.slice(rowStart, rowEnd);
    
    if (row.some(byte => byte !== 0)) {
      lastNonEmptyRow = i;
      break;
    }
  }
  
  // Margin ekle (üst: 5 satır, alt: 10 satır)
  const marginTop = 5;
  const marginBottom = 10;
  
  const startRow = Math.max(0, firstNonEmptyRow - marginTop);
  const endRow = Math.min(totalRows - 1, lastNonEmptyRow + marginBottom);
  const newRowCount = endRow - startRow + 1;
  
  // Temizlenmiş veriyi çıkar
  const trimmedData = imageData.slice(
    startRow * bytesPerRow, 
    (endRow + 1) * bytesPerRow
  );
  
  console.log(`Trimmed: ${totalRows} -> ${newRowCount} rows`);
  
  return {
    data: trimmedData,
    rowCount: newRowCount,
    trimmedTop: firstNonEmptyRow - marginTop
  };
}
```


---

## 📦 Chunk Sistemi (Buffer Taşması Önleme)

### Problem

Eski sistemde tüm satırlar art arda gönderiliyordu:

```
satır1 → satır2 → satır3 → ... → satır500
```

Yazıcının buffer'ı dolunca (genellikle ~100 satır sonra) yazıcı SUSUYORDU ve veri kaybı oluşuyordu.

### Çözüm: Chunk Sistemi

Yeni sistemde satırlar chunk'lara bölünür ve her chunk arası yazıcıya "nefes alma" molası verilir:

```
[satır 1-30] → 350ms bekle
[satır 31-60] → 350ms bekle
[satır 61-90] → 350ms bekle
...
```

### Chunk Parametreleri

```typescript
const CHUNK_SIZE     = 30;   // Kaç satır per chunk
const CHUNK_PAUSE_MS = 350;  // Chunk arası mola (ms)
const ROW_DELAY_MS   = 20;   // Her satır arası minimum bekleme (ms)
```

### Pankart Modu

200+ satırlık uzun baskılar için daha uzun molalar:

```typescript
const isBanner = actualRowCount > 200;
const chunkPause = isBanner ? 500 : 350;  // Pankart: 500ms, Normal: 350ms
```

### Ana Yazdırma Fonksiyonu

```typescript
export const printBluetooth = async (
  imageData: Uint8Array,
  rowCount: number,
  settings: PrinterSettings,
  onProgress?: (progress: number) => void
): Promise<boolean> => {
  const deviceId = window.__BLUETOOTH_STATE__.deviceId;
  if (!deviceId) throw new Error('Yazıcı bağlı değil');

  const actualRowCount = Math.floor(rowCount);
  const paperWidthPx   = settings.paperWidth === 58 ? 384 : 576;
  const bytesPerRow    = Math.ceil(paperWidthPx / 8);

  // Pankart modu kontrolü
  const isBanner   = actualRowCount > 200;
  const chunkSize  = settings.chunkSize    ?? CHUNK_SIZE;
  const chunkPause = settings.chunkPauseMs ?? (isBanner ? 500 : CHUNK_PAUSE_MS);
  const rowDelay   = Math.max(ROW_DELAY_MS, settings.rowDelayMs ?? ROW_DELAY_MS);

  console.log(`🖨️ ${isBanner ? '📜 PANKART' : '📄 NORMAL'} — ${actualRowCount} satır`);
  console.log(`Chunk: ${chunkSize}, Mola: ${chunkPause}ms, Satır delay: ${rowDelay}ms`);

  try {
    // ── 1. Yazıcıyı sıfırla ve hazırla ───────────────────────────────────
    console.log('Yazıcı hazırlanıyor...');
    await sendCommand('2221A70000000000', 200);  // RESET
    await sendCommand('2221B10001000000FF', 200); // INIT_1
    await sendCommand('2221A10001000000FF', 200); // INIT_2

    // ── 2. Yoğunluk ayarla ───────────────────────────────────────────────
    const intensityHex = settings.intensity.toString(16).padStart(2, '0');
    await sendCommand(`2221A9000400000230${intensityHex}0000`, 100);

    // ── 3. PRINT START — toplam satır sayısını bildir ────────────────────
    const printStartCmd = buildPrintStartCmd(actualRowCount);
    console.log(`PRINT START: ${printStartCmd} (${actualRowCount} satır)`);
    await sendCommand(printStartCmd, 200);

    // ── 4. Chunk döngüsü ─────────────────────────────────────────────────
    let sentRows = 0;

    while (sentRows < actualRowCount) {
      const chunkEnd    = Math.min(sentRows + chunkSize, actualRowCount);
      const chunkNum    = Math.floor(sentRows / chunkSize) + 1;
      const totalChunks = Math.ceil(actualRowCount / chunkSize);

      console.log(`📦 Chunk ${chunkNum}/${totalChunks}: satır ${sentRows}–${chunkEnd - 1}`);

      // Bu chunk'taki satırları gönder
      for (let i = sentRows; i < chunkEnd; i++) {
        const rowStart = i * bytesPerRow;
        let   row      = imageData.slice(rowStart, rowStart + bytesPerRow);

        // Eksik byte varsa doldur
        if (row.length < bytesPerRow) {
          const padded = new Uint8Array(bytesPerRow);
          padded.set(row);
          row = padded;
        }

        // DATA karakteristiğine yaz
        await BleClient.writeWithoutResponse(
          deviceId,
          SERVICE_UUID,
          DATA_CHAR_UUID,
          numbersToDataView(Array.from(row))
        );

        // Satır arası kısa bekleme
        await sleep(rowDelay);
      }

      sentRows = chunkEnd;

      // İlerleme bildir
      const percent = Math.round((sentRows / actualRowCount) * 100);
      if (onProgress) onProgress(Math.min(percent, 99));
      console.log(`✓ Chunk tamamlandı — %${percent}`);

      // ★ KRİTİK: Chunk arası mola — YAZICININ NEFES ALMASI İÇİN! ★
      if (sentRows < actualRowCount) {
        console.log(`⏸️ Mola: ${chunkPause}ms`);
        await sleep(chunkPause);
      }
    }

    // ── 5. Bitir ──────────────────────────────────────────────────────────
    console.log('Baskı bitiriliyor...');
    await sleep(300);
    await sendCommand('2221AD000100000000', 200); // END PRINT
    await sendCommand('2221A40001000000',   100); // FEED

    console.log('✅ Baskı tamamlandı');
    if (onProgress) onProgress(100);
    return true;

  } catch (error) {
    console.error('❌ PRINT ERROR:', error);

    // Hata durumunda yazıcıyı sıfırla
    try {
      await sendCommand('2221A70000000000', 200);
    } catch {
      // Reset başarısız olabilir
    }

    throw error;
  }
};
```

### Chunk Sistemi Avantajları

✅ Buffer taşması önlenir
✅ Uzun baskılarda veri kaybı olmaz
✅ Yazıcı kararlı çalışır
✅ Pankart baskıları sorunsuz tamamlanır
✅ Progress tracking daha doğru



---

## 🔬 Yazıcı Protokol Detayları

### GATT Servis Yapısı

```
MXW01 Termal Yazıcı GATT Profili
│
├── Service: 0000ae30-0000-1000-8000-00805f9b34fb
│   │
│   ├── Characteristic: 0000ae01 (CMD - Komut Kanalı)
│   │   ├── Properties: WRITE_WITHOUT_RESPONSE
│   │   ├── Max Length: 20 bytes
│   │   └── Usage: Yazıcı kontrol komutları
│   │
│   ├── Characteristic: 0000ae02 (Notify - Bildirim)
│   │   ├── Properties: NOTIFY
│   │   └── Usage: Yazıcı durum bildirimleri
│   │
│   └── Characteristic: 0000ae03 (DATA - Veri Kanalı)
│       ├── Properties: WRITE_WITHOUT_RESPONSE
│       ├── Max Length: 512 bytes (MTU'ya bağlı)
│       └── Usage: Görsel veri transferi
```

### Komut Protokol Formatı

```
Komut Yapısı (8 byte):
┌────────┬────────┬────────┬────────┬────────┬────────┬────────┬────────┐
│ Byte 0 │ Byte 1 │ Byte 2 │ Byte 3 │ Byte 4 │ Byte 5 │ Byte 6 │ Byte 7 │
├────────┼────────┼────────┼────────┼────────┼────────┼────────┼────────┤
│  0x22  │  0x21  │  CMD   │  LEN   │ PARAM1 │ PARAM2 │ PARAM3 │ PARAM4 │
└────────┴────────┴────────┴────────┴────────┴────────┴────────┴────────┘

Header: 0x2221 (sabit)
CMD: Komut ID
LEN: Parametre uzunluğu
PARAM: Komut parametreleri
```

### Tüm Komut Listesi

```typescript
const PRINTER_COMMANDS = {
  // Sistem Komutları
  RESET:        '2221A70000000000',  // Yazıcıyı sıfırla
  GET_STATUS:   '2221A80000000000',  // Durum sorgula
  GET_VERSION:  '2221A60000000000',  // Firmware versiyonu
  
  // Başlatma Komutları
  INIT_1:       '2221B10001000000FF',
  INIT_2:       '2221A10001000000FF',
  
  // Yazdırma Komutları
  PRINT_START:  '2221A200HHLLFFFF',  // HH:LO = satır sayısı
  PRINT_END:    '2221AD000100000000',
  FEED:         '2221A40001000000',  // Kağıt besle
  FEED_LINES:   '2221A40001000000NN', // NN satır besle
  
  // Ayar Komutları
  SET_INTENSITY: '2221A9000400000230XX0000', // XX = yoğunluk (00-FF)
  SET_SPEED:     '2221AA0001000000SS',       // SS = hız (01-05)
  SET_DENSITY:   '2221AB0001000000DD',       // DD = yoğunluk (01-03)
  
  // Gelişmiş Komutlar
  PARTIAL_CUT:   '2221AC000100000000',  // Kısmi kesim
  FULL_CUT:      '2221AC000100000001',  // Tam kesim
  BEEP:          '2221AF0001000000',    // Bip sesi
  LED_ON:        '2221B00001000000',    // LED aç
  LED_OFF:       '2221B00000000000',    // LED kapat
};
```

### Komut Gönderme Detayları

```typescript
export const sendCommandWithRetry = async (
  hexCmd: string,
  delayMs: number = 300,
  maxRetries: number = 3
): Promise<void> => {
  let lastError: Error | null = null;
  
  for (let attempt = 1; attempt <= maxRetries; attempt++) {
    try {
      const deviceId = window.__BLUETOOTH_STATE__.deviceId;
      if (!deviceId) throw new Error('Yazıcı bağlı değil');
      
      const bytes = hexToBytes(hexCmd);
      
      logger.debug(`Sending command (attempt ${attempt}/${maxRetries})`, {
        command: hexCmd,
        bytes: bytes.length,
      });
      
      await BleClient.writeWithoutResponse(
        deviceId,
        SERVICE_UUID,
        CMD_CHAR_UUID,
        numbersToDataView(bytes)
      );
      
      if (delayMs > 0) await sleep(delayMs);
      
      logger.debug('Command sent successfully');
      return;
      
    } catch (error) {
      lastError = error as Error;
      logger.warn(`Command failed (attempt ${attempt}/${maxRetries})`, error);
      
      if (attempt < maxRetries) {
        await sleep(500); // Retry delay
      }
    }
  }
  
  throw lastError || new Error('Command failed after retries');
};
```

---

## 🎨 Gelişmiş Dithering Teknikleri

### Dithering Karşılaştırması

```typescript
// Test görselinde farklı algoritmaları karşılaştır
async function compareDitheringAlgorithms(
  imageData: ImageData
): Promise<Map<string, ImageData>> {
  const algorithms: DitherMethod[] = [
    'threshold',
    'steinberg',
    'atkinson',
    'jarvis',
    'stucki',
    'burkes',
    'sierra',
    'sierra-lite',
    'bayer4',
    'bayer8',
    'halftone',
  ];
  
  const results = new Map<string, ImageData>();
  
  for (const algorithm of algorithms) {
    const gray = imageDataToGrayscale(imageData);
    const dithered = applyDither(gray, algorithm, 128);
    results.set(algorithm, dithered);
  }
  
  return results;
}
```

### Adaptif Threshold

```typescript
// Görsel içeriğine göre otomatik threshold belirleme
export function calculateAdaptiveThreshold(imageData: ImageData): number {
  const { data } = imageData;
  let sum = 0;
  let count = 0;
  
  // Ortalama parlaklık hesapla
  for (let i = 0; i < data.length; i += 4) {
    sum += data[i]; // Grayscale olduğu varsayılıyor
    count++;
  }
  
  const average = sum / count;
  
  // Histogram analizi
  const histogram = new Array(256).fill(0);
  for (let i = 0; i < data.length; i += 4) {
    histogram[data[i]]++;
  }
  
  // Otsu's method ile optimal threshold
  let maxVariance = 0;
  let optimalThreshold = 128;
  
  for (let t = 0; t < 256; t++) {
    let w0 = 0, w1 = 0;
    let sum0 = 0, sum1 = 0;
    
    for (let i = 0; i < t; i++) {
      w0 += histogram[i];
      sum0 += i * histogram[i];
    }
    
    for (let i = t; i < 256; i++) {
      w1 += histogram[i];
      sum1 += i * histogram[i];
    }
    
    if (w0 === 0 || w1 === 0) continue;
    
    const mean0 = sum0 / w0;
    const mean1 = sum1 / w1;
    const variance = w0 * w1 * Math.pow(mean0 - mean1, 2);
    
    if (variance > maxVariance) {
      maxVariance = variance;
      optimalThreshold = t;
    }
  }
  
  logger.info('Adaptive threshold calculated', {
    average,
    optimal: optimalThreshold,
  });
  
  return optimalThreshold;
}
```

### Hibrit Dithering

```typescript
// Farklı bölgelerde farklı algoritmalar kullan
export function applyHybridDither(
  imageData: ImageData,
  threshold: number = 128
): ImageData {
  const { width, height } = imageData;
  const output = new ImageData(width, height);
  
  // Görsel içeriğini analiz et
  const regions = analyzeImageRegions(imageData);
  
  for (const region of regions) {
    const { x, y, w, h, type } = region;
    
    // Bölge tipine göre algoritma seç
    let algorithm: DitherMethod;
    switch (type) {
      case 'text':
        algorithm = 'threshold'; // Metin için keskin
        break;
      case 'photo':
        algorithm = 'jarvis';    // Fotoğraf için detaylı
        break;
      case 'line-art':
        algorithm = 'atkinson';  // Çizim için yumuşak
        break;
      default:
        algorithm = 'steinberg'; // Varsayılan
    }
    
    // Bölgeyi dither et
    const regionData = extractRegion(imageData, x, y, w, h);
    const dithered = applyDither(regionData, algorithm, threshold);
    
    // Sonucu birleştir
    mergeRegion(output, dithered, x, y);
  }
  
  return output;
}
```

---

## 🚀 Performans Optimizasyonu

### Web Worker ile Paralel İşleme

```typescript
// worker.ts
self.onmessage = (e: MessageEvent) => {
  const { type, data } = e.data;
  
  switch (type) {
    case 'dither':
      const { imageData, algorithm, threshold } = data;
      const result = applyDither(imageData, algorithm, threshold);
      self.postMessage({ type: 'dither-complete', result });
      break;
      
    case 'encode':
      const { dithered, width } = data;
      const encoded = encodeToPrinterFormat(dithered, width);
      self.postMessage({ type: 'encode-complete', result: encoded });
      break;
  }
};

// Ana thread
const worker = new Worker('worker.ts');

worker.onmessage = (e: MessageEvent) => {
  const { type, result } = e.data;
  
  if (type === 'dither-complete') {
    // Dithering tamamlandı
    worker.postMessage({
      type: 'encode',
      data: { dithered: result, width: 384 },
    });
  } else if (type === 'encode-complete') {
    // Encode tamamlandı, yazdır
    printBluetooth(result, rowCount, settings);
  }
};

// İşlemi başlat
worker.postMessage({
  type: 'dither',
  data: { imageData, algorithm: 'steinberg', threshold: 128 },
});
```

### Canvas Optimizasyonu

```typescript
// OffscreenCanvas kullanımı (destekleniyorsa)
const createOptimizedCanvas = (width: number, height: number) => {
  if (typeof OffscreenCanvas !== 'undefined') {
    return new OffscreenCanvas(width, height);
  }
  
  const canvas = document.createElement('canvas');
  canvas.width = width;
  canvas.height = height;
  return canvas;
};

// Render optimizasyonu
const renderWithOptimization = (ctx: CanvasRenderingContext2D) => {
  // Hardware acceleration
  ctx.imageSmoothingEnabled = false;
  ctx.imageSmoothingQuality = 'low';
  
  // Batch rendering
  ctx.save();
  // ... render işlemleri ...
  ctx.restore();
};
```

### Bellek Yönetimi

```typescript
class MemoryManager {
  private canvasPool: HTMLCanvasElement[] = [];
  private maxPoolSize = 5;
  
  getCanvas(width: number, height: number): HTMLCanvasElement {
    // Pool'dan uygun canvas al
    const canvas = this.canvasPool.find(c => 
      c.width >= width && c.height >= height
    );
    
    if (canvas) {
      this.canvasPool = this.canvasPool.filter(c => c !== canvas);
      return canvas;
    }
    
    // Yeni canvas oluştur
    const newCanvas = document.createElement('canvas');
    newCanvas.width = width;
    newCanvas.height = height;
    return newCanvas;
  }
  
  releaseCanvas(canvas: HTMLCanvasElement) {
    if (this.canvasPool.length < this.maxPoolSize) {
      // Canvas'ı temizle ve pool'a ekle
      const ctx = canvas.getContext('2d');
      ctx?.clearRect(0, 0, canvas.width, canvas.height);
      this.canvasPool.push(canvas);
    } else {
      // Pool dolu, canvas'ı serbest bırak
      canvas.width = 0;
      canvas.height = 0;
    }
  }
  
  clearPool() {
    this.canvasPool.forEach(canvas => {
      canvas.width = 0;
      canvas.height = 0;
    });
    this.canvasPool = [];
  }
}

export const memoryManager = new MemoryManager();
```

---

## 🧪 Test ve Debug Araçları

### Yazdırma Simülatörü

```typescript
class PrintSimulator {
  private canvas: HTMLCanvasElement;
  private ctx: CanvasRenderingContext2D;
  
  constructor(paperWidth: 58 | 80) {
    this.canvas = document.createElement('canvas');
    this.canvas.width = paperWidth === 58 ? 384 : 576;
    this.canvas.height = 1000; // Başlangıç yüksekliği
    
    const ctx = this.canvas.getContext('2d');
    if (!ctx) throw new Error('Canvas context failed');
    this.ctx = ctx;
    
    // Kağıt arka planı
    this.ctx.fillStyle = '#f5f5f5';
    this.ctx.fillRect(0, 0, this.canvas.width, this.canvas.height);
  }
  
  simulatePrint(imageData: Uint8Array, rowCount: number) {
    const bytesPerRow = Math.ceil(this.canvas.width / 8);
    
    // Canvas yüksekliğini ayarla
    if (rowCount > this.canvas.height) {
      this.canvas.height = rowCount;
    }
    
    // Her satırı çiz
    for (let y = 0; y < rowCount; y++) {
      for (let x = 0; x < this.canvas.width; x++) {
        const byteIndex = y * bytesPerRow + Math.floor(x / 8);
        const bitIndex = x % 8;
        const byte = imageData[byteIndex];
        const isBlack = (byte & (1 << bitIndex)) !== 0;
        
        this.ctx.fillStyle = isBlack ? '#000' : '#fff';
        this.ctx.fillRect(x, y, 1, 1);
      }
    }
    
    return this.canvas;
  }
  
  exportImage(): string {
    return this.canvas.toDataURL('image/png');
  }
}

// Kullanım
const simulator = new PrintSimulator(58);
const canvas = simulator.simulatePrint(imageData, rowCount);
document.body.appendChild(canvas);
```

### Hex Dump Görüntüleyici

```typescript
function hexDump(data: Uint8Array, bytesPerLine: number = 16): string {
  let output = '';
  
  for (let i = 0; i < data.length; i += bytesPerLine) {
    // Offset
    output += i.toString(16).padStart(8, '0') + '  ';
    
    // Hex bytes
    for (let j = 0; j < bytesPerLine; j++) {
      if (i + j < data.length) {
        output += data[i + j].toString(16).padStart(2, '0') + ' ';
      } else {
        output += '   ';
      }
      
      if (j === 7) output += ' '; // Orta boşluk
    }
    
    output += ' |';
    
    // ASCII representation
    for (let j = 0; j < bytesPerLine && i + j < data.length; j++) {
      const byte = data[i + j];
      output += (byte >= 32 && byte <= 126) ? String.fromCharCode(byte) : '.';
    }
    
    output += '|\n';
  }
  
  return output;
}

// Kullanım
console.log('=== IMAGE DATA HEX DUMP ===');
console.log(hexDump(imageData.slice(0, 256)));
```

### Performans Profiler

```typescript
class PerformanceProfiler {
  private marks: Map<string, number> = new Map();
  private measures: Array<{
    name: string;
    duration: number;
    timestamp: number;
  }> = [];
  
  mark(name: string) {
    this.marks.set(name, performance.now());
  }
  
  measure(name: string, startMark: string, endMark?: string) {
    const start = this.marks.get(startMark);
    const end = endMark ? this.marks.get(endMark) : performance.now();
    
    if (start === undefined) {
      console.warn(`Start mark "${startMark}" not found`);
      return;
    }
    
    const duration = (end || performance.now()) - start;
    
    this.measures.push({
      name,
      duration,
      timestamp: Date.now(),
    });
    
    logger.debug(`⏱️ ${name}: ${duration.toFixed(2)}ms`);
  }
  
  getReport(): string {
    let report = '=== PERFORMANCE REPORT ===\n\n';
    
    const grouped = new Map<string, number[]>();
    
    for (const measure of this.measures) {
      if (!grouped.has(measure.name)) {
        grouped.set(measure.name, []);
      }
      grouped.get(measure.name)!.push(measure.duration);
    }
    
    for (const [name, durations] of grouped) {
      const avg = durations.reduce((a, b) => a + b, 0) / durations.length;
      const min = Math.min(...durations);
      const max = Math.max(...durations);
      
      report += `${name}:\n`;
      report += `  Count: ${durations.length}\n`;
      report += `  Avg: ${avg.toFixed(2)}ms\n`;
      report += `  Min: ${min.toFixed(2)}ms\n`;
      report += `  Max: ${max.toFixed(2)}ms\n\n`;
    }
    
    return report;
  }
  
  clear() {
    this.marks.clear();
    this.measures = [];
  }
}

export const profiler = new PerformanceProfiler();

// Kullanım
profiler.mark('render-start');
await renderJobs(jobs, 58);
profiler.mark('render-end');
profiler.measure('Render Time', 'render-start', 'render-end');

profiler.mark('dither-start');
const dithered = applyDither(imageData, 'steinberg', 128);
profiler.mark('dither-end');
profiler.measure('Dither Time', 'dither-start', 'dither-end');

console.log(profiler.getReport());
```



---

## 💡 Pratik Kullanım Örnekleri

### Örnek 1: Basit Fiş Yazdırma

```typescript
async function printReceipt(
  storeName: string,
  items: Array<{ name: string; price: number; qty: number }>,
  total: number
) {
  const jobs: PrintJob[] = [
    // Logo/Başlık
    {
      id: '1',
      type: 'text',
      text: storeName,
      fontSize: 32,
      bold: true,
      align: 'center',
      marginTop: 10,
      marginBottom: 10,
    },
    
    // Ayırıcı
    {
      id: '2',
      type: 'separator',
      style: 'solid',
    },
    
    // Tarih/Saat
    {
      id: '3',
      type: 'text',
      text: new Date().toLocaleString('tr-TR'),
      fontSize: 18,
      align: 'center',
      marginBottom: 10,
    },
    
    // Ürünler tablosu
    {
      id: '4',
      type: 'table',
      rows: [
        ['Ürün', 'Adet', 'Fiyat'],
        ['---', '---', '---'],
        ...items.map(item => [
          item.name,
          item.qty.toString(),
          `${item.price.toFixed(2)} TL`,
        ]),
        ['---', '---', '---'],
        ['TOPLAM', '', `${total.toFixed(2)} TL`],
      ],
      colWidths: [0.5, 0.2, 0.3],
      fontSize: 18,
      border: false,
    },
    
    // QR Kod (ödeme linki)
    {
      id: '5',
      type: 'qr',
      data: `https://pay.example.com/receipt/${Date.now()}`,
      size: 150,
      align: 'center',
      label: 'Ödeme için QR kodu okutun',
      marginTop: 15,
    },
    
    // Teşekkür mesajı
    {
      id: '6',
      type: 'text',
      text: 'Teşekkür ederiz!',
      fontSize: 20,
      align: 'center',
      marginTop: 15,
      marginBottom: 10,
    },
  ];
  
  const { imageData, height } = await renderJobs(jobs, 58);
  await print(imageData, height, {
    paperWidth: 58,
    intensity: 230,
  });
}

// Kullanım
await printReceipt('Örnek Market', [
  { name: 'Ekmek', price: 5.00, qty: 2 },
  { name: 'Süt', price: 15.50, qty: 1 },
  { name: 'Yumurta', price: 25.00, qty: 1 },
], 50.50);
```

### Örnek 2: Pankart Yazdırma

```typescript
async function printBanner(text: string, direction: 'btt' | 'ttb' = 'btt') {
  const jobs: PrintJob[] = [
    {
      id: '1',
      type: 'banner',
      content: {
        text,
        bold: true,
        direction,
        fontSize: 120,
        background: 'white',
        textColor: 'black',
        border: false,
        marginTop: 0,
        marginBottom: 0,
      },
    },
  ];
  
  const { imageData, height } = await renderJobs(jobs, 58);
  
  // Pankart için özel ayarlar
  await print(imageData, height, {
    paperWidth: 58,
    intensity: 255,      // Maksimum yoğunluk
    chunkSize: 20,       // Daha küçük chunk
    chunkPauseMs: 500,   // Daha uzun mola
    rowDelayMs: 30,      // Daha yavaş
  });
}

// Kullanım
await printBanner('AÇILIŞ KAMPANYASI', 'btt');
```

### Örnek 3: Fotoğraf Yazdırma

```typescript
async function printPhoto(imageUrl: string) {
  // Görseli yükle
  const img = await loadImage(imageUrl);
  
  // Canvas'a çiz
  const canvas = document.createElement('canvas');
  canvas.width = 384; // 58mm
  canvas.height = Math.round((384 / img.width) * img.height);
  
  const ctx = canvas.getContext('2d');
  if (!ctx) throw new Error('Canvas context failed');
  
  ctx.drawImage(img, 0, 0, canvas.width, canvas.height);
  const imageData = ctx.getImageData(0, 0, canvas.width, canvas.height);
  
  const jobs: PrintJob[] = [
    {
      id: '1',
      type: 'image',
      imageData: canvas.toDataURL(),
      brightness: 1.3,
      contrast: 1.2,
      gamma: 0.9,
      sharpness: 1.2,
      dither: 'stucki',  // Fotoğraf için en iyi
      threshold: 140,
      marginTop: 10,
      marginBottom: 10,
    },
  ];
  
  const { imageData: printData, height } = await renderJobs(jobs, 58, {
    ditherAlgorithm: 'stucki',
    threshold: 140,
  });
  
  await print(printData, height, {
    paperWidth: 58,
    intensity: 240,
  });
}

// Yardımcı fonksiyon
function loadImage(url: string): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const img = new Image();
    img.onload = () => resolve(img);
    img.onerror = reject;
    img.src = url;
  });
}
```

### Örnek 4: Etiket Yazdırma

```typescript
async function printLabel(
  productName: string,
  barcode: string,
  price: number,
  expiryDate: string
) {
  const jobs: PrintJob[] = [
    // Ürün adı
    {
      id: '1',
      type: 'box',
      text: productName,
      fontSize: 24,
      bold: true,
      align: 'center',
      boxStyle: 'rounded',
      padding: 8,
      marginTop: 5,
      marginBottom: 5,
    },
    
    // Barkod
    {
      id: '2',
      type: 'barcode',
      data: barcode,
      format: 'ean13',
      height: 60,
      showText: true,
      align: 'center',
      marginBottom: 5,
    },
    
    // Fiyat (büyük)
    {
      id: '3',
      type: 'text',
      text: `${price.toFixed(2)} TL`,
      fontSize: 48,
      bold: true,
      align: 'center',
      marginBottom: 5,
    },
    
    // Son kullanma tarihi
    {
      id: '4',
      type: 'text',
      text: `S.K.T: ${expiryDate}`,
      fontSize: 18,
      align: 'center',
      marginBottom: 5,
    },
  ];
  
  const { imageData, height } = await renderJobs(jobs, 58);
  await print(imageData, height, {
    paperWidth: 58,
    intensity: 230,
  });
}

// Kullanım
await printLabel('Organik Süt', '8690123456789', 15.50, '15.12.2024');
```

---

## ⚠️ Edge Cases ve Özel Durumlar

### 1. Çok Uzun Metin

```typescript
// Otomatik sayfa bölme
async function printLongText(text: string, maxRowsPerPage: number = 1000) {
  const jobs: PrintJob[] = [{
    id: '1',
    type: 'text',
    text,
    fontSize: 20,
  }];
  
  const { imageData, height } = await renderJobs(jobs, 58);
  
  if (height > maxRowsPerPage) {
    // Sayfalara böl
    const pages = Math.ceil(height / maxRowsPerPage);
    const bytesPerRow = Math.ceil(384 / 8);
    
    for (let page = 0; page < pages; page++) {
      const startRow = page * maxRowsPerPage;
      const endRow = Math.min((page + 1) * maxRowsPerPage, height);
      const pageRows = endRow - startRow;
      
      const pageData = imageData.slice(
        startRow * bytesPerRow,
        endRow * bytesPerRow
      );
      
      console.log(`Printing page ${page + 1}/${pages}`);
      await print(pageData, pageRows, {
        paperWidth: 58,
        intensity: 230,
      });
      
      // Sayfalar arası bekleme
      if (page < pages - 1) {
        await sleep(2000);
      }
    }
  } else {
    await print(imageData, height, {
      paperWidth: 58,
      intensity: 230,
    });
  }
}
```

### 2. Düşük Pil Durumu

```typescript
// Pil seviyesine göre ayar
async function printWithBatteryOptimization(
  imageData: Uint8Array,
  rowCount: number
) {
  // Pil seviyesini kontrol et (native plugin gerekli)
  const batteryLevel = await getBatteryLevel();
  
  let settings: PrinterSettings;
  
  if (batteryLevel < 20) {
    // Düşük pil: Hızlı mod
    settings = {
      paperWidth: 58,
      intensity: 200,      // Daha düşük yoğunluk
      chunkSize: 50,       // Daha büyük chunk
      chunkPauseMs: 200,   // Daha kısa mola
      rowDelayMs: 10,      // Daha hızlı
    };
    toast.warning('Düşük pil - Hızlı mod aktif');
  } else {
    // Normal mod
    settings = {
      paperWidth: 58,
      intensity: 230,
      chunkSize: 30,
      chunkPauseMs: 350,
      rowDelayMs: 20,
    };
  }
  
  await print(imageData, rowCount, settings);
}
```

### 3. Bağlantı Kesintisi Sırasında Yazdırma

```typescript
// Yazdırma sırasında bağlantı kesilirse devam et
async function printWithReconnect(
  imageData: Uint8Array,
  rowCount: number,
  settings: PrinterSettings
) {
  const bytesPerRow = Math.ceil((settings.paperWidth === 58 ? 384 : 576) / 8);
  const chunkSize = settings.chunkSize || 30;
  let sentRows = 0;
  
  while (sentRows < rowCount) {
    try {
      // Bağlantı kontrolü
      if (!getBluetoothState().isConnected) {
        toast.info('Bağlantı kesildi, yeniden bağlanılıyor...');
        await autoConnectBluetooth();
        await sleep(2000);
      }
      
      // Chunk gönder
      const chunkEnd = Math.min(sentRows + chunkSize, rowCount);
      const chunkData = imageData.slice(
        sentRows * bytesPerRow,
        chunkEnd * bytesPerRow
      );
      
      await sendChunk(chunkData, chunkEnd - sentRows, settings);
      
      sentRows = chunkEnd;
      
    } catch (error) {
      logger.error('Chunk send failed', { sentRows, error });
      
      // Yeniden bağlan ve devam et
      await sleep(1000);
      await autoConnectBluetooth();
      await sleep(2000);
    }
  }
}
```

### 4. Çok Büyük Görsel

```typescript
// Büyük görselleri otomatik küçült
async function printLargeImage(imageUrl: string) {
  const img = await loadImage(imageUrl);
  
  const maxWidth = 384;  // 58mm
  const maxHeight = 5000; // ~60cm
  
  let width = img.width;
  let height = img.height;
  
  // Genişlik kontrolü
  if (width > maxWidth) {
    const scale = maxWidth / width;
    width = maxWidth;
    height = Math.round(height * scale);
  }
  
  // Yükseklik kontrolü
  if (height > maxHeight) {
    const scale = maxHeight / height;
    height = maxHeight;
    width = Math.round(width * scale);
  }
  
  // Resize
  const canvas = document.createElement('canvas');
  canvas.width = width;
  canvas.height = height;
  
  const ctx = canvas.getContext('2d');
  if (!ctx) throw new Error('Canvas context failed');
  
  // High quality resize
  ctx.imageSmoothingEnabled = true;
  ctx.imageSmoothingQuality = 'high';
  ctx.drawImage(img, 0, 0, width, height);
  
  const jobs: PrintJob[] = [{
    id: '1',
    type: 'image',
    imageData: canvas.toDataURL(),
    brightness: 1.2,
    contrast: 1.1,
    dither: 'steinberg',
  }];
  
  const { imageData, height: printHeight } = await renderJobs(jobs, 58);
  await print(imageData, printHeight, {
    paperWidth: 58,
    intensity: 230,
  });
}
```

### 5. Özel Karakter Desteği

```typescript
// Türkçe karakterler ve emoji desteği
function sanitizeText(text: string): string {
  // Emoji'leri kaldır (yazıcı desteklemiyor)
  text = text.replace(/[\u{1F600}-\u{1F64F}]/gu, '');
  text = text.replace(/[\u{1F300}-\u{1F5FF}]/gu, '');
  text = text.replace(/[\u{1F680}-\u{1F6FF}]/gu, '');
  text = text.replace(/[\u{2600}-\u{26FF}]/gu, '');
  
  // Türkçe karakterler korunur
  // ğ, ü, ş, ı, ö, ç, Ğ, Ü, Ş, İ, Ö, Ç
  
  return text;
}

async function printTextWithSpecialChars(text: string) {
  const sanitized = sanitizeText(text);
  
  const jobs: PrintJob[] = [{
    id: '1',
    type: 'text',
    text: sanitized,
    fontSize: 24,
  }];
  
  const { imageData, height } = await renderJobs(jobs, 58);
  await print(imageData, height, {
    paperWidth: 58,
    intensity: 230,
  });
}
```

---

## 📈 Gelecek Geliştirmeler

### Planlanan Özellikler

1. **Çoklu Yazıcı Yönetimi**
   - Birden fazla yazıcıya aynı anda bağlanma
   - Yazıcı grupları oluşturma
   - Load balancing

2. **Yazdırma Kuyruğu**
   - Offline yazdırma desteği
   - Öncelik sıralaması
   - Otomatik retry mekanizması

3. **Şablon Sistemi**
   - Hazır fiş şablonları
   - Özelleştirilebilir tasarımlar
   - Şablon paylaşımı

4. **Cloud Entegrasyonu**
   - Firebase ile senkronizasyon
   - Uzaktan yazdırma
   - Yazdırma geçmişi yedekleme

5. **Gelişmiş Görsel İşleme**
   - AI-powered dithering
   - Otomatik görsel iyileştirme
   - Renk profili desteği

---

## 📚 Referanslar ve Kaynaklar

### Teknik Dokümantasyon

- [Bluetooth Low Energy Specification](https://www.bluetooth.com/specifications/specs/core-specification/)
- [GATT Services](https://www.bluetooth.com/specifications/specs/gatt-specification-supplement/)
- [Capacitor BLE Plugin API](https://github.com/capacitor-community/bluetooth-le)

### Dithering Algoritmaları

- Floyd-Steinberg: [Wikipedia](https://en.wikipedia.org/wiki/Floyd%E2%80%93Steinberg_dithering)
- Atkinson: [Ditherpunk](https://surma.dev/things/ditherpunk/)
- Ordered Dithering: [Research Paper](https://www.cs.princeton.edu/courses/archive/fall00/cs426/papers/dither.pdf)

### Canvas ve Görsel İşleme

- [MDN Canvas API](https://developer.mozilla.org/en-US/docs/Web/API/Canvas_API)
- [Image Processing Algorithms](https://www.imageprocessingplace.com/)

---

## 🎓 Sonuç

Bu dokümantasyon, MXW01 termal yazıcı ile Bluetooth üzerinden yazdırma işlemlerinin tüm teknik detaylarını kapsamaktadır. Chunk sistemi, dithering algoritmaları, görsel işleme, performans optimizasyonu ve edge case'ler detaylı olarak açıklanmıştır.

### Önemli Noktalar

✅ **Chunk Sistemi:** Buffer taşmasını önler, kararlı yazdırma sağlar
✅ **Dithering:** 10+ algoritma, her içerik tipi için optimize edilmiş
✅ **BLE Protokol:** GATT servisleri, komut yapısı, veri transferi
✅ **Performans:** Web Worker, Canvas optimizasyonu, bellek yönetimi
✅ **Debug Araçları:** Simülatör, hex dump, profiler
✅ **Edge Cases:** Uzun metin, düşük pil, bağlantı kesintisi
✅ **Pratik Örnekler:** Fiş, pankart, fotoğraf, etiket yazdırma

**Versiyon:** 2.0  
**Son Güncelleme:** 2024  
**Platform:** Capacitor + TypeScript + BLE
