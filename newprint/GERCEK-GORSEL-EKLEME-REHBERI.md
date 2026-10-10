# Gerçek Sticker Görselleri Ekleme Rehberi

## Sorun
SVG ile manuel çizim yerine internetten profesyonel kawaii sticker görselleri kullanmak istiyorsun. Haklısın!

## Çözüm: 3 Yöntem

### YÖNTEM 1: URL'leri Güncelle (EN KOLAY) ⭐

`newprint/app/src/lib/stickerUrls.ts` dosyasını aç ve URL'leri değiştir:

```typescript
export const STICKER_URLS = {
  donut: 'BURAYA_DONUT_GORSELININ_URL_SI',
  burger: 'BURAYA_BURGER_GORSELININ_URL_SI',
  // ... diğerleri
};
```

**Nereden URL bulacaksın?**

1. **PNGWing** - https://www.pngwing.com/en/search?q=kawaii+food
   - Sağ tık → "Resmin adresini kopyala"
   - Örnek: `https://w7.pngwing.com/pngs/123/456/kawaii-donut.png`

2. **PNGTree** - https://pngtree.com/so/kawaii
   - "Free Download" → URL'yi kopyala
   - Örnek: `https://png.pngtree.com/png-clipart/kawaii-food.png`

3. **Freepik** - https://www.freepik.com/search?format=search&query=kawaii+stickers
   - İndir → Yükle → URL al

### YÖNTEM 2: Görselleri İndir ve Base64'e Çevir

#### Adım 1: Görselleri İndir

**En İyi Siteler:**
- https://www.flaticon.com/free-stickers/kawaii-food (183+ sticker)
- https://www.pngall.com/kawaii-png/ (Transparent PNG)
- https://www.cleanpng.com/free/kawaii.html (1,243+ PNG)
- https://www.pngmart.com/image/tag/kawaii (Yüksek kalite)

#### Adım 2: Base64'e Çevir

**Online Araç:**
1. https://www.base64-image.de/ sitesine git
2. PNG dosyasını yükle
3. "Copy image" butonuna tıkla
4. `data:image/png;base64,iVBORw0KG...` şeklinde string kopyalanacak

**Komut Satırı (Daha Hızlı):**
```bash
# Windows PowerShell
$bytes = [System.IO.File]::ReadAllBytes("donut.png")
$base64 = [Convert]::ToBase64String($bytes)
Write-Output "data:image/png;base64,$base64"

# Linux/Mac
base64 -w 0 donut.png | sed 's/^/data:image\/png;base64,/'
```

#### Adım 3: stickerAssets.ts'ye Yapıştır

`newprint/app/src/lib/stickerAssets.ts` dosyasını aç:

```typescript
export const STICKER_ASSETS = {
  donut: 'data:image/png;base64,iVBORw0KGgoAAAANS...',  // Buraya yapıştır
  burger: 'data:image/png;base64,iVBORw0KGgoAAAANS...',
  // ... diğerleri
};
```

### YÖNTEM 3: Toplu İndirme Scripti (PROFESYONEL)

Bir Node.js script yazıp tüm görselleri otomatik indir ve base64'e çevir:

```javascript
// download-stickers.js
const fs = require('fs');
const https = require('https');

const stickers = {
  donut: 'https://www.pngall.com/wp-content/uploads/5/Donut-PNG-Image.png',
  burger: 'https://www.pngall.com/wp-content/uploads/2016/04/Hamburger-Free-Download-PNG.png',
  // ... diğer URL'ler
};

async function downloadAndConvert() {
  const result = {};
  
  for (const [key, url] of Object.entries(stickers)) {
    console.log(`Downloading ${key}...`);
    
    const data = await new Promise((resolve, reject) => {
      https.get(url, (res) => {
        const chunks = [];
        res.on('data', chunk => chunks.push(chunk));
        res.on('end', () => resolve(Buffer.concat(chunks)));
        res.on('error', reject);
      });
    });
    
    result[key] = `data:image/png;base64,${data.toString('base64')}`;
    console.log(`✓ ${key} converted`);
  }
  
  // stickerAssets.ts dosyasını oluştur
  const content = `export const STICKER_ASSETS = ${JSON.stringify(result, null, 2)};`;
  fs.writeFileSync('src/lib/stickerAssets.ts', content);
  console.log('✓ stickerAssets.ts created!');
}

downloadAndConvert();
```

Çalıştır:
```bash
node download-stickers.js
```

## Önerilen Görseller (20 Adet)

### Yiyecekler (7):
1. 🍩 Donut - https://www.pngall.com/donut-png
2. 🍔 Burger - https://www.pngall.com/hamburger-png
3. 🍕 Pizza - https://www.pngall.com/pizza-png
4. ☕ Coffee - https://www.pngall.com/coffee-png
5. 🍦 Ice Cream - https://www.pngall.com/ice-cream-png
6. 🍰 Cake - https://www.pngall.com/cake-png
7. 🍪 Cookie - https://www.pngall.com/cookie-png

### Hayvanlar (6):
8. 🐱 Cat - https://www.pngall.com/cat-png
9. 🐶 Dog - https://www.pngall.com/dog-png
10. 🐻 Bear - https://www.pngall.com/bear-png
11. 🐰 Rabbit - https://www.pngall.com/rabbit-png
12. 🦄 Unicorn - https://www.pngall.com/unicorn-png
13. 🐼 Panda - https://www.pngall.com/panda-png

### Emoji & Objeler (7):
14. ❤️ Heart - https://www.pngall.com/heart-png
15. ⭐ Star - https://www.pngall.com/star-png
16. 🌈 Rainbow - https://www.pngall.com/rainbow-png
17. ☁️ Cloud - https://www.pngall.com/cloud-png
18. 🌸 Flower - https://www.pngall.com/flower-png
19. 🎁 Gift - https://www.pngall.com/gift-png
20. 🎈 Balloon - https://www.pngall.com/balloon-png

## Hızlı Test

1. Bir görsel URL'i bul (örn: donut)
2. `stickerUrls.ts` dosyasında URL'yi güncelle
3. Build et:
```bash
cd newprint/app
npm run build
npx cap sync android
```
4. Test et!

## Önemli Notlar

- ✅ Görseller transparent background olmalı (PNG)
- ✅ Boyut: 512x512 veya 1024x1024 ideal
- ✅ Dosya boyutu: Max 200KB (her görsel için)
- ✅ Format: PNG (SVG değil, çünkü yazdırıcı PNG'yi daha iyi işliyor)
- ✅ Lisans: Free for personal use (ticari kullanım için premium)

## Yardım

Eğer görselleri bulamıyorsan veya indirmekte zorlanıyorsan:
1. Bana hangi görselleri istediğini söyle
2. Ben sana direkt URL'leri veririm
3. Sen sadece kopyala-yapıştır yaparsın

Örnek:
"Donut, burger, pizza, coffee, cat, dog görselleri lazım"
→ Ben sana 6 tane direkt URL veririm
→ Sen `stickerUrls.ts` dosyasına yapıştırırsın
→ Bitti!
