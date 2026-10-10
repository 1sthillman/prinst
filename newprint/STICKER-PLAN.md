# Çıkartma Sistemi - Doğru Yol

## Sorunlar
1. ❌ SVG çizimleri çok basit ve kötü
2. ❌ Ana sayfada önizleme sadece metin gösteriyor
3. ❌ Çıkartma görseli yazdırılmıyor

## Çözüm

### Yaklaşım 1: Gerçek Görsel Dosyaları (ÖNERİLEN)
- Ücretsiz, lisanslı görseller kullan
- Kaynaklar: Unsplash, Pexels, Freepik (free)
- Her çıkartma = Görsel + Metin overlay
- Şablon yapısı:
  ```
  jobs: [
    { type: 'image', imageData: 'base64...' },  // Çıkartma görseli
    { type: 'text', text: 'METIN' }              // Üzerine metin
  ]
  ```

### Yaklaşım 2: Canvas ile Oluştur
- Canvas'ta görsel + metin birleştir
- Tek image olarak kaydet
- Daha performanslı

## Uygulama

### Adım 1: Görsel Toplama
- Modern çıkartma görselleri bul
- PNG formatında, şeffaf arka plan
- 384px genişlik (yazıcı boyutu)
- Base64'e çevir

### Adım 2: Şablon Yapısını Değiştir
```typescript
{
  id: 'sticker-cute-cat',
  name: '🐱 Sevimli Kedi',
  thumbnail: 'base64_thumbnail',
  jobs: [
    {
      type: 'image',
      content: {
        imageData: 'base64_full_image',  // Tam çıkartma görseli
        fitToWidth: true,
      }
    }
  ]
}
```

### Adım 3: Düzenlenebilir Metin (Opsiyonel)
Kullanıcı metin eklemek isterse:
```typescript
jobs: [
  { type: 'image', ... },
  { type: 'text', content: { text: 'CUSTOM TEXT', ... } }
]
```

## Lisanslama
- ✅ Unsplash: Ücretsiz, ticari kullanım OK
- ✅ Pexels: Ücretsiz, ticari kullanım OK
- ✅ Freepik (Free): Attribution gerekli
- ❌ Google Images: Telif hakkı riski

## Sonuç
Gerçek görsel dosyaları kullanarak profesyonel çıkartmalar oluşturacağız.
