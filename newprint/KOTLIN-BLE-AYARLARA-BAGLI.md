# ═══════════════════════════════════════════════════════════
# KOTLIN BLE - AYARLARA BAĞLI!
# ═══════════════════════════════════════════════════════════

## 🎯 AMAÇ

Kotlin BLE artık ayarlardaki değerlere bağlı!
Ana sayfadaki BLE ile AYNI ayarları kullanıyor.

## ✅ YAPILAN DEĞİŞİKLİKLER

### 1. STPage.tsx - Ayarları Kotlin BLE'ye Geçir

```typescript
// ✅ AYARLARDAN AL - Ana sayfadaki BLE ile aynı ayarlar!
const intensity = Math.round((state.printerSettings.intensity / 160) * 255); // 0-160 → 0-255
const rowDelayMs = state.printerSettings.rowDelayMs || 0;
const chunkDelayMs = state.printerSettings.chunkDelayMs || 30;

console.log('📊 Ayarlar:', { intensity, rowDelayMs, chunkDelayMs });

const result = await NativeBLE.printImage({ 
  base64Image: imageData,
  intensity: intensity,
  rowDelayMs: rowDelayMs,
  chunkDelayMs: chunkDelayMs
});
```

### 2. nativeBLE.ts - TypeScript Type Güncellendi

```typescript
export interface NativeBLEPlugin {
  printImage(options: { 
    base64Image: string; 
    intensity?: number; 
    rowDelayMs?: number; 
    chunkDelayMs?: number  // ✅ YENİ!
  }): Promise<{ success: boolean }>;
}
```

### 3. NativeBLEPlugin.java - Parametreler Eklendi

```java
@PluginMethod
public void printImage(PluginCall call) {
    String base64Image = call.getString("base64Image");
    Integer intensity = call.getInt("intensity", 112);
    Integer rowDelayMs = call.getInt("rowDelayMs", 0);
    Integer chunkDelayMs = call.getInt("chunkDelayMs", 30);  // ✅ YENİ!
    
    Log.d(TAG, "🖼️ Görsel yazdırılıyor");
    Log.d(TAG, "  intensity: " + intensity);
    Log.d(TAG, "  rowDelayMs: " + rowDelayMs);
    Log.d(TAG, "  chunkDelayMs: " + chunkDelayMs);
    
    // ...
}
```

## 📊 AYARLAR

Kotlin BLE artık şu ayarları kullanıyor:

| Ayar | Kaynak | Açıklama |
|------|--------|----------|
| **intensity** | `state.printerSettings.intensity` | Baskı yoğunluğu (0-160 → 0-255) |
| **rowDelayMs** | `state.printerSettings.rowDelayMs` | Satır gecikmesi (ms) |
| **chunkDelayMs** | `state.printerSettings.chunkDelayMs` | Chunk gecikmesi (ms) |

### Ayarları Değiştirme

1. **Ayarlar** sayfasına git
2. **Yazıcı Ayarları** bölümünde:
   - **Baskı Yoğunluğu**: 48-160 arası (varsayılan: 93)
   - **Satır Gecikmesi**: 5-100ms arası (varsayılan: 15ms)
   - **Chunk Gecikmesi**: 10-100ms arası (varsayılan: 30ms)
3. Ayarlar otomatik kaydedilir
4. Kotlin BLE bu ayarları kullanır!

## 🎉 SONUÇ

✅ Kotlin BLE artık ayarlara bağlı
✅ Ana sayfadaki BLE ile aynı ayarlar
✅ Ayarlardan intensity, rowDelay, chunkDelay alınıyor
✅ Kullanıcı istediği gibi ayarlayabilir!

## 🧪 TEST

1. **Ayarlar** sayfasına git
2. **Baskı Yoğunluğu**'nu değiştir (örn: 120)
3. **Chunk Gecikmesi**'ni değiştir (örn: 50ms)
4. **ST Page**'e git
5. Kotlin BLE ile yazdır
6. Logları kontrol et - ayarların kullanıldığını göreceksin!

```
NativeBLEPlugin: 🖼️ Görsel yazdırılıyor
NativeBLEPlugin:   intensity: 191
NativeBLEPlugin:   rowDelayMs: 15
NativeBLEPlugin:   chunkDelayMs: 50
```

## 📝 NOT

**chunkDelayMs** şu anda Kotlin BLE'de kullanılmıyor (adaptive chunk management var).
Ama gelecekte kullanılabilir, bu yüzden parametre olarak geçiriliyor.

Eğer chunk delay'i manuel kontrol etmek istersen, Kotlin BLE'deki adaptive chunk
management'ı kapatıp sabit delay kullanabilirsin.
