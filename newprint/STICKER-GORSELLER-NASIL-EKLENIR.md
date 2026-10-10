# Sticker Görselleri Nasıl Eklenir

## Adım 1: Görselleri İndir

Aşağıdaki sitelerden ücretsiz kawaii sticker görselleri indirebilirsin:

### Önerilen Siteler:
1. **Flaticon** - https://www.flaticon.com/free-stickers/kawaii-food
   - 183+ kawaii food sticker (SVG, PNG)
   - Ücretsiz hesap gerekli

2. **PNGAll** - https://www.pngall.com/kawaii-png/
   - Transparent PNG görseller
   - Doğrudan indirebilirsin

3. **PNGMart** - https://www.pngmart.com/image/tag/kawaii
   - Yüksek kaliteli PNG
   - Transparent background

4. **CleanPNG** - https://www.cleanpng.com/free/kawaii.html
   - 1,243+ kawaii PNG
   - Ücretsiz

## Adım 2: Görselleri Base64'e Çevir

İndirdiğin PNG/SVG dosyalarını base64'e çevir:

### Online Araçlar:
- https://www.base64-image.de/
- https://base64.guru/converter/encode/image
- https://codebeautify.org/image-to-base64-converter

### Komut Satırı (Node.js):
```bash
node -e "const fs = require('fs'); const img = fs.readFileSync('donut.png'); console.log('data:image/png;base64,' + img.toString('base64'));"
```

## Adım 3: stickerAssets.ts Dosyasını Güncelle

`newprint/app/src/lib/stickerAssets.ts` dosyasını aç ve base64 stringlerini yapıştır:

```typescript
export const STICKER_ASSETS = {
  donut: 'data:image/png;base64,iVBORw0KGgoAAAANS...',  // Buraya yapıştır
  burger: 'data:image/png;base64,iVBORw0KGgoAAAANS...',
  // ... diğerleri
};
```

## Adım 4: Build ve Test

```bash
cd newprint/app
npm run build
npx cap sync android
cd android
./gradlew assembleDebug
```

## Önerilen Görseller

İndirmen gereken kawaii sticker kategorileri:

### Yiyecekler (10 adet):
- 🍩 Donut (pembe, sprinkles)
- 🍔 Hamburger (gülen yüz)
- 🍕 Pizza dilimi
- ☕ Kahve fincanı
- 🍦 Dondurma külahı
- 🍰 Pasta dilimi
- 🍪 Kurabiye
- 🍓 Çilek
- 🍌 Muz
- 🍉 Karpuz

### Hayvanlar (10 adet):
- 🐱 Kedi
- 🐶 Köpek
- 🐻 Ayı
- 🐰 Tavşan
- 🦄 Unicorn
- 🐼 Panda
- 🐨 Koala
- 🦊 Tilki
- 🐸 Kurbağa
- 🐧 Penguen

### Emoji & Objeler (10 adet):
- ❤️ Kalp
- ⭐ Yıldız
- 🌈 Gökkuşağı
- ☁️ Bulut
- 🌸 Çiçek
- 🎀 Fiyonk
- 💎 Elmas
- 🎈 Balon
- 🎁 Hediye
- 🌙 Ay

## Hızlı Başlangıç

Eğer hemen test etmek istiyorsan, şu sitelere git:

1. https://www.pngall.com/donut-png - Donut görseli indir
2. https://www.base64-image.de/ - Base64'e çevir
3. `stickerAssets.ts` dosyasına yapıştır
4. Build et ve test et

## Not

- Görseller transparent background olmalı (PNG)
- Boyut: 512x512 veya 1024x1024 ideal
- Dosya boyutu: Max 200KB (her görsel için)
- Format: PNG veya SVG
