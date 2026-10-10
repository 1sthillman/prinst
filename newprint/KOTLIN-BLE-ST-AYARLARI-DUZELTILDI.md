# ✅ KOTLIN BLE ST AYARLARI DÜZELTİLDİ

## 🐛 SORUN

ST Page'de Kotlin BLE ile yazdırırken ayarları değiştiriyordunuz (yoğunluk, satır gecikmesi, chunk gecikmesi) ama hiçbir şey değişmiyordu. Yazdırma çok yavaş oluyordu.

## 🔍 KÖK NEDEN

STPage.tsx'te Kotlin BLE'ye **YANLIŞ AYARLAR** geçiriliyordu:

### Önceki Kod (YANLIŞ):
```typescript
// ❌ ANA SAYFA AYARLARI kullanılıyor (state.printerSettings)
const intensity = Math.round((state.printerSettings.intensity / 160) * 255);
const rowDelayMs = state.printerSettings.rowDelayMs || 0;
const chunkDelayMs = state.printerSettings.chunkDelayMs || 30;
```

### Sorun:
- `state.printerSettings` → **Ana sayfadaki genel ayarlar**
- `state.stSettings` → **ST Page'e özel ayarlar**

ST Page'de kullanıcı ayarları değiştirdiğinde `state.stSettings` güncelleniyor ama Kotlin BLE `state.printerSettings` kullanıyordu!

### Sonuç:
- ST ayarlarını değiştiriyorsunuz → Hiçbir etki yok
- Kotlin BLE hep aynı ayarlarla yazdırıyor
- Yavaş yazdırma (çünkü default ayarlar kullanılıyor)

## ✅ ÇÖZÜM

ST Page'de Kotlin BLE'ye **ST AYARLARINI** geçirdik:

### Yeni Kod (DOĞRU):
```typescript
// ✅ ST AYARLARDAN AL - ST Page'e özel ayarlar!
const stSettings = state.stSettings.imagePrintSettings;
const intensity = Math.round((stSettings.density / 100) * 255); // 0-100 → 0-255
const rowDelayMs = stSettings.rowDelayMs || 0;
const chunkDelayMs = stSettings.chunkDelayMs || 0;

console.log('📊 ST Ayarları:', { 
  density: stSettings.density,
  intensity, 
  rowDelayMs, 
  chunkDelayMs,
  threshold: stSettings.threshold 
});

const result = await NativeBLE.printImage({ 
  base64Image: imageData,
  intensity: intensity,
  rowDelayMs: rowDelayMs,
  chunkDelayMs: chunkDelayMs
});
```

## 📊 AYAR KARŞILAŞTIRMASI

### Ana Sayfa Ayarları (state.printerSettings):
```typescript
{
  intensity: 0-160,        // Ana sayfa yoğunluk skalası
  rowDelayMs: number,      // Ana sayfa satır gecikmesi
  chunkDelayMs: number,    // Ana sayfa chunk gecikmesi
  paperWidth: 384,
  // ... diğer genel ayarlar
}
```

### ST Ayarları (state.stSettings.imagePrintSettings):
```typescript
{
  density: 0-100,          // ST yoğunluk skalası (farklı!)
  rowDelayMs: number,      // ST satır gecikmesi
  chunkDelayMs: number,    // ST chunk gecikmesi
  threshold: 128,          // ST threshold
  ditherAlgorithm: string, // ST dithering
  // ... diğer ST ayarları
}
```

## 🔄 DÖNÜŞÜMLER

### Yoğunluk (Density/Intensity):
```typescript
// Ana Sayfa: 0-160 → 0-255
const intensity = Math.round((state.printerSettings.intensity / 160) * 255);

// ST Page: 0-100 → 0-255
const intensity = Math.round((stSettings.density / 100) * 255);
```

### Satır Gecikmesi (Row Delay):
```typescript
// Direkt kullanılıyor (her iki sayfada da aynı)
const rowDelayMs = stSettings.rowDelayMs || 0;
```

### Chunk Gecikmesi (Chunk Delay):
```typescript
// Direkt kullanılıyor (her iki sayfada da aynı)
const chunkDelayMs = stSettings.chunkDelayMs || 0;
```

## 🎯 ETKİ

### Önceki Durum:
```
1. ST Page'de ayarları değiştiriyorsunuz
2. state.stSettings güncelleniyor
3. Kotlin BLE yazdırıyor
4. ❌ state.printerSettings kullanılıyor (eski ayarlar)
5. ❌ Hiçbir değişiklik yok
6. ❌ Yavaş yazdırma
```

### Yeni Durum:
```
1. ST Page'de ayarları değiştiriyorsunuz
2. state.stSettings güncelleniyor
3. Kotlin BLE yazdırıyor
4. ✅ state.stSettings kullanılıyor (yeni ayarlar)
5. ✅ Ayarlar anında etkili oluyor
6. ✅ Hızlı/yavaş yazdırma kontrolü sizde
```

## 🧪 TEST

### Test 1: Yoğunluk Değişimi
```
1. ST Page'de "Yoğunluk" ayarını 50'ye düşür
2. Bir bağış yazdır (Kotlin BLE ile)
3. ✅ Açık renk yazdırmalı (düşük yoğunluk)
4. "Yoğunluk" ayarını 100'e çıkar
5. Tekrar yazdır
6. ✅ Koyu renk yazdırmalı (yüksek yoğunluk)
```

### Test 2: Satır Gecikmesi
```
1. ST Page'de "Satır Gecikmesi" ayarını 0ms yap
2. Bir bağış yazdır
3. ✅ Hızlı yazdırmalı
4. "Satır Gecikmesi" ayarını 50ms yap
5. Tekrar yazdır
6. ✅ Yavaş yazdırmalı (her satır arası 50ms bekliyor)
```

### Test 3: Chunk Gecikmesi
```
1. ST Page'de "Chunk Gecikmesi" ayarını 0ms yap
2. Bir bağış yazdır
3. ✅ Maksimum hız
4. "Chunk Gecikmesi" ayarını 100ms yap
5. Tekrar yazdır
6. ✅ Daha yavaş (her chunk arası 100ms bekliyor)
```

## 📝 LOG KONTROLÜ

### Önceki Loglar (YANLIŞ):
```
📊 Ayarlar: { 
  intensity: 112,      // state.printerSettings'ten (sabit)
  rowDelayMs: 0,       // state.printerSettings'ten (sabit)
  chunkDelayMs: 30     // state.printerSettings'ten (sabit)
}
```

### Yeni Loglar (DOĞRU):
```
📊 ST Ayarları: { 
  density: 80,         // state.stSettings'ten (değişken)
  intensity: 204,      // 80/100 * 255 = 204
  rowDelayMs: 15,      // state.stSettings'ten (değişken)
  chunkDelayMs: 20,    // state.stSettings'ten (değişken)
  threshold: 128       // state.stSettings'ten
}
```

## 🔍 NEDEN YAVAŞTI?

Önceki kodda:
```typescript
const chunkDelayMs = state.printerSettings.chunkDelayMs || 30;
```

Bu **sabit 30ms** chunk delay kullanıyordu. Her chunk arası 30ms bekliyordu.

Yeni kodda:
```typescript
const chunkDelayMs = stSettings.chunkDelayMs || 0;
```

ST ayarlarından geliyor. Eğer 0ms ise **maksimum hız**!

## 📦 DOSYALAR

**Değiştirilen Dosya**:
- `newprint/app/src/pages/STPage.tsx`

**Değişiklik**:
- `state.printerSettings` → `state.stSettings.imagePrintSettings`
- Intensity dönüşümü: `(intensity / 160) * 255` → `(density / 100) * 255`

**APK**:
- `newprint/printpro-FIXED.apk`

## 🚀 SONUÇ

Artık ST Page'de ayarları değiştirdiğinizde Kotlin BLE anında tepki veriyor! Yoğunluk, satır gecikmesi ve chunk gecikmesi ayarları çalışıyor.

## 💡 ÖNERİ

Hızlı yazdırma için:
- Yoğunluk: 70-80
- Satır Gecikmesi: 0ms
- Chunk Gecikmesi: 0ms

Kaliteli yazdırma için:
- Yoğunluk: 90-100
- Satır Gecikmesi: 10-20ms
- Chunk Gecikmesi: 20-50ms
