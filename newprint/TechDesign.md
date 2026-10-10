# MXW01 Pro Yazıcı Sistemi - Teknik Tasarım

## 1. Mimari

### 1.1 Teknoloji Yığını
- **Framework**: React + TypeScript + Vite
- **Stil**: Tailwind CSS 3.4.19
- **UI Bileşenleri**: shadcn/ui (40+ hazır bileşen)
- **Animasyon**: GSAP + ScrollTrigger
- **Kaydırma**: Lenis (Smooth Scroll)
- **Simgeler**: Lucide React
- **Durum Yönetimi**: React Context + useReducer

### 1.2 Dosya Yapısı
```
src/
├── components/
│   ├── ui/                    # shadcn/ui bileşenleri
│   ├── layout/
│   │   ├── Header.tsx         # Üst navigasyon
│   │   ├── Sidebar.tsx        # İçerik tipleri kenar çubuğu
│   │   └── Footer.tsx         # Alt bilgi
│   ├── sections/
│   │   ├── Hero.tsx           # Ana hero bölümü
│   │   ├── Features.tsx       # Özellikler şeridi
│   │   ├── About.tsx          # Hakkında (yatay kaydırma)
│   │   ├── Showcase.tsx       # Ürün vitrini (3D galeri)
│   │   ├── FeaturesAcc.tsx    # Özellikler akordeon
│   │   ├── FAQ.tsx            # SSS bölümü
│   │   ├── Contact.tsx        # İletişim formu
│   │   └── Blog.tsx           # Blog mozaik
│   ├── preview/
│   │   ├── PrintPreview.tsx   # Yazdırma önizlemesi
│   │   └── CanvasRenderer.tsx # Canvas render motoru
│   ├── editors/
│   │   ├── JobEditor.tsx      # İş düzenleyici
│   │   ├── TextEditor.tsx     # Metin düzenleyici
│   │   ├── ImageEditor.tsx    # Görsel düzenleyici
│   │   ├── QREditor.tsx       # QR kod düzenleyici
│   │   ├── BarcodeEditor.tsx  # Barkod düzenleyici
│   │   ├── TableEditor.tsx    # Tablo düzenleyici
│   │   └── BoxEditor.tsx      # Kutu düzenleyici
│   └── shared/
│       ├── AnimatedCard.tsx   # Animasyonlu kart
│       ├── GlitchImage.tsx    # Glitch efekti görüntü
│       └── FloatingLabel.tsx  # Yüzen etiket input
├── hooks/
│   ├── usePrintRenderer.ts    # Görsel işleme motoru
│   ├── useBLEPrinter.ts       # Bluetooth yazıcı hook
│   ├── useLenis.ts            # Smooth scroll hook
│   ├── useScrollAnimation.ts  # Kaydırma animasyonları
│   └── use3DTilt.ts           # 3D eğim efekti
├── lib/
│   ├── utils.ts               # Yardımcı fonksiyonlar
│   ├── dithering.ts           # Dithering algoritmaları
│   └── bluetooth.ts           # Bluetooth protokolü
├── types/
│   └── index.ts               # TypeScript tipleri
├── context/
│   └── PrinterContext.tsx     # Yazıcı durum yönetimi
├── styles/
│   └── animations.css         # Özel animasyonlar
└── App.tsx                    # Ana uygulama
```

## 2. Bileşen Tasarımı

### 2.1 Hero Bölümü
```typescript
interface HeroProps {
  title: string;
  subtitle: string;
  description: string;
  ctaText: string;
  backgroundImage: string;
  productImage: string;
}
```

**Animasyonlar:**
- Arka plan: Opakite + Ölçek (1.2x → 1x, 1.2s)
- Başlık: Karakter parçalanması (Y: 100% → 0%, 1.0s)
- Ürün: 3D Dönüş + Kayma (Z: -500px → 0, RotY: 15deg → 0, 1.4s)
- UI: Sırayla kayma (Y: 20px → 0, 0.8s)

### 2.2 Features Şeridi
```typescript
interface FeaturesStripProps {
  items: string[];
  speed: number; // px/saniye
}
```

**Animasyonlar:**
- Sonsuz yatay kaydırma (50px/s)
- Hız çarpanı (kaydırma hızına bağlı)

### 2.3 About Bölümü (Yatay Kaydırma)
```typescript
interface AboutProps {
  title: string;
  description: string;
  images: string[];
}
```

**Animasyonlar:**
- Dikey kaydırma → Yatay transform
- Görüntü paralaksı (farklı hızlar)
- Röntgen taraması efekti

### 2.4 Showcase (3D Galeri)
```typescript
interface ShowcaseProps {
  products: {
    id: string;
    name: string;
    image: string;
  }[];
}
```

**Animasyonlar:**
- 3D Coverflow efekti
- Aktif kart: rotateY(0deg), scale(1.1)
- Pasif kart: rotateY(45deg), opacity(0.5)

### 2.5 Features Accordion
```typescript
interface FeatureItem {
  id: string;
  title: string;
  description: string;
  image: string;
}
```

**Animasyonlar:**
- Genişleme: height 0 → auto
- Görüntü: scale(1.2) → scale(1.0)
- İkon: 180deg dönüş

### 2.6 FAQ
```typescript
interface FAQItem {
  question: string;
  answer: string;
}
```

**Animasyonlar:**
- Hover: X: 20px, renk kırmızı
- Cevap: Yazı makinesi efekti

### 2.7 Contact Form
```typescript
interface ContactFormProps {
  onSubmit: (data: FormData) => void;
}
```

**Animasyonlar:**
- Giriş: RotX: 90deg → 0deg
- Input: Floating label
- Button: Loading spinner

### 2.8 Blog Mozaik
```typescript
interface BlogPost {
  id: string;
  title: string;
  image: string;
  size: 'large' | 'small';
}
```

**Animasyonlar:**
- Paralaks Y (farklı hızlar)
- Hover: S/B → Renkli

## 3. Animasyon Stratejisi

### 3.1 GSAP ScrollTrigger Kurulumu
```typescript
// useScrollAnimation.ts
import { useEffect, useRef } from 'react';
import gsap from 'gsap';
import { ScrollTrigger } from 'gsap/ScrollTrigger';

gsap.registerPlugin(ScrollTrigger);

export const useScrollAnimation = () => {
  const containerRef = useRef<HTMLDivElement>(null);
  
  useEffect(() => {
    const ctx = gsap.context(() => {
      // Hero fade out
      gsap.to('.hero-content', {
        scrollTrigger: {
          trigger: '.hero',
          start: 'top top',
          end: '50% top',
          scrub: true,
        },
        opacity: 0,
        filter: 'blur(10px)',
      });
      
      // About horizontal scroll
      gsap.to('.about-track', {
        scrollTrigger: {
          trigger: '.about',
          start: 'top top',
          end: '+=300%',
          pin: true,
          scrub: 1,
        },
        x: '-200vw',
      });
    }, containerRef);
    
    return () => ctx.revert();
  }, []);
  
  return containerRef;
};
```

### 3.2 Lenis Smooth Scroll
```typescript
// useLenis.ts
import { useEffect } from 'react';
import Lenis from '@studio-freight/lenis';

export const useLenis = () => {
  useEffect(() => {
    const lenis = new Lenis({
      duration: 1.2,
      easing: (t) => Math.min(1, 1.001 - Math.pow(2, -10 * t)),
      orientation: 'vertical',
      gestureOrientation: 'vertical',
      smoothWheel: true,
    });
    
    function raf(time: number) {
      lenis.raf(time);
      requestAnimationFrame(raf);
    }
    
    requestAnimationFrame(raf);
    
    return () => lenis.destroy();
  }, []);
};
```

### 3.3 3D Tilt Efekti
```typescript
// use3DTilt.ts
import { useRef, useEffect } from 'react';
import gsap from 'gsap';

export const use3DTilt = (maxTilt: number = 10) => {
  const elementRef = useRef<HTMLDivElement>(null);
  
  useEffect(() => {
    const element = elementRef.current;
    if (!element) return;
    
    const handleMouseMove = (e: MouseEvent) => {
      const rect = element.getBoundingClientRect();
      const centerX = rect.left + rect.width / 2;
      const centerY = rect.top + rect.height / 2;
      
      const rotateX = ((e.clientY - centerY) / (rect.height / 2)) * -maxTilt;
      const rotateY = ((e.clientX - centerX) / (rect.width / 2)) * maxTilt;
      
      gsap.to(element, {
        rotateX,
        rotateY,
        duration: 0.3,
        ease: 'power2.out',
      });
    };
    
    const handleMouseLeave = () => {
      gsap.to(element, {
        rotateX: 0,
        rotateY: 0,
        duration: 0.5,
        ease: 'power2.out',
      });
    };
    
    element.addEventListener('mousemove', handleMouseMove);
    element.addEventListener('mouseleave', handleMouseLeave);
    
    return () => {
      element.removeEventListener('mousemove', handleMouseMove);
      element.removeEventListener('mouseleave', handleMouseLeave);
    };
  }, [maxTilt]);
  
  return elementRef;
};
```

## 4. Yazıcı Sistemi Entegrasyonu

### 4.1 TypeScript Tipleri
```typescript
// types/index.ts

export type PrintJobType = 
  | 'text' 
  | 'image' 
  | 'qr' 
  | 'barcode' 
  | 'table' 
  | 'separator' 
  | 'banner' 
  | 'box' 
  | 'feed';

export interface PrintJob {
  id: string;
  type: PrintJobType;
  content: unknown;
  settings?: Record<string, unknown>;
}

export interface PrinterSettings {
  deviceAddress?: string;
  paperWidth: 58 | 80;
  intensity: number;
  rowDelayMs: number;
  savePreview: boolean;
  printJobByJob: boolean;
}

export interface TextJob {
  text: string;
  fontSize: number | 'auto';
  bold?: boolean;
  italic?: boolean;
  align?: 'left' | 'center' | 'right';
  lineSpacing?: number;
  textColor?: string;
  background?: string;
  marginTop?: number;
  marginBottom?: number;
}

export interface ImageJob {
  imageData: string;
  crop?: {
    x: number;
    y: number;
    width: number;
    height: number;
  };
  rotate?: 0 | 90 | 180 | 270;
  orientation?: 'portrait' | 'landscape' | 'square' | 'auto';
  brightness?: number;
  contrast?: number;
  gamma?: number;
  sharpness?: number;
  flipH?: boolean;
  flipV?: boolean;
  invert?: boolean;
  dither?: 'steinberg' | 'atkinson' | 'floyd';
  threshold?: number;
  marginTop?: number;
  marginBottom?: number;
}

export interface QRJob {
  data: string;
  size: number;
  align?: 'left' | 'center' | 'right';
  label?: string;
  marginTop?: number;
  marginBottom?: number;
}

export interface BarcodeJob {
  data: string;
  format: 'code128' | 'ean13' | 'ean8' | 'upc' | 'itf14';
  height: number;
  showText?: boolean;
  align?: 'left' | 'center' | 'right';
  marginTop?: number;
  marginBottom?: number;
}

export interface TableJob {
  rows: string[][];
  colWidths: number[];
  headerRow?: boolean;
  border?: boolean;
  fontSize?: number;
  marginTop?: number;
  marginBottom?: number;
}

export interface SeparatorJob {
  style: 'solid' | 'dashed' | 'dotted' | 'double' | 'thick';
  marginTop?: number;
  marginBottom?: number;
}

export interface BannerJob {
  text: string;
  fontSize: number;
  bold?: boolean;
  direction: 'ttb' | 'btt';
  background?: string;
  textColor?: string;
  border?: boolean;
  marginTop?: number;
  marginBottom?: number;
}

export interface BoxJob {
  text: string;
  fontSize?: number;
  bold?: boolean;
  align?: 'left' | 'center' | 'right';
  padding?: number;
  boxStyle: 'single' | 'double' | 'rounded';
  lineSpacing?: number;
  marginTop?: number;
  marginBottom?: number;
}

export interface FeedJob {
  lines: number;
}
```

### 4.2 Bluetooth Protokolü
```typescript
// lib/bluetooth.ts

export const SERVICE_UUID = '0000ae30-0000-1000-8000-00805f9b34fb';
export const CMD_CHAR_UUID = '0000ae01-0000-1000-8000-00805f9b34fb';
export const DATA_CHAR_UUID = '0000ae03-0000-1000-8000-00805f9b34fb';

export const COMMANDS = {
  RESET: '2221A70000000000',
  PREPARE: '2221B10001000000FF',
  INIT: '2221A10001000000FF',
  END_PRINT: '2221AD000100000000',
  FEED: '2221A40001000000',
};

export const INTENSITY = {
  LIGHT: 0x30,
  NORMAL: 0x5D,
  DARK: 0xA0,
};

export const PAPER_WIDTH = {
  MM58: 58,
  MM80: 80,
};

export const PIXEL_WIDTH = {
  [PAPER_WIDTH.MM58]: 384,
  [PAPER_WIDTH.MM80]: 576,
};

export const BYTES_PER_ROW = {
  [PAPER_WIDTH.MM58]: 48,
  [PAPER_WIDTH.MM80]: 72,
};
```

### 4.3 Dithering Algoritmaları
```typescript
// lib/dithering.ts

export const applyFloydSteinberg = (
  imageData: ImageData,
  threshold: number = 128
): ImageData => {
  const data = new Uint8ClampedArray(imageData.data);
  const width = imageData.width;
  const height = imageData.height;
  
  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      const idx = (y * width + x) * 4;
      const oldPixel = data[idx];
      const newPixel = oldPixel < threshold ? 0 : 255;
      const error = oldPixel - newPixel;
      
      data[idx] = data[idx + 1] = data[idx + 2] = newPixel;
      
      // Distribute error
      if (x + 1 < width) {
        data[idx + 4] += (error * 7) / 16;
      }
      if (x - 1 >= 0 && y + 1 < height) {
        data[idx - 4 + width * 4] += (error * 3) / 16;
      }
      if (y + 1 < height) {
        data[idx + width * 4] += (error * 5) / 16;
      }
      if (x + 1 < width && y + 1 < height) {
        data[idx + 4 + width * 4] += (error * 1) / 16;
      }
    }
  }
  
  return new ImageData(data, width, height);
};

export const applyAtkinson = (
  imageData: ImageData,
  threshold: number = 128
): ImageData => {
  const data = new Uint8ClampedArray(imageData.data);
  const width = imageData.width;
  const height = imageData.height;
  
  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      const idx = (y * width + x) * 4;
      const oldPixel = data[idx];
      const newPixel = oldPixel < threshold ? 0 : 255;
      const error = Math.floor((oldPixel - newPixel) / 8);
      
      data[idx] = data[idx + 1] = data[idx + 2] = newPixel;
      
      // Distribute error (Atkinson pattern)
      const offsets = [
        [1, 0], [2, 0],
        [-1, 1], [0, 1], [1, 1],
        [0, 2]
      ];
      
      for (const [dx, dy] of offsets) {
        const nx = x + dx;
        const ny = y + dy;
        if (nx >= 0 && nx < width && ny >= 0 && ny < height) {
          const nIdx = (ny * width + nx) * 4;
          data[nIdx] += error;
        }
      }
    }
  }
  
  return new ImageData(data, width, height);
};

export const imageDataToGrayscale = (imageData: ImageData): ImageData => {
  const data = new Uint8ClampedArray(imageData.data);
  
  for (let i = 0; i < data.length; i += 4) {
    const r = data[i];
    const g = data[i + 1];
    const b = data[i + 2];
    const gray = 0.299 * r + 0.587 * g + 0.114 * b;
    data[i] = data[i + 1] = data[i + 2] = gray;
  }
  
  return new ImageData(data, imageData.width, imageData.height);
};

export const encodeToPrinterFormat = (
  imageData: ImageData,
  width: number
): Uint8Array => {
  const bytesPerRow = Math.ceil(width / 8);
  const height = imageData.height;
  const output = new Uint8Array(height * bytesPerRow);
  
  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      const pixelIndex = (y * width + x) * 4;
      const isBlack = imageData.data[pixelIndex] < 128;
      
      if (isBlack) {
        const byteIndex = y * bytesPerRow + Math.floor(x / 8);
        const bitIndex = 7 - (x % 8);
        output[byteIndex] |= 1 << bitIndex;
      }
    }
  }
  
  return output;
};
```

## 5. Performans Optimizasyonu

### 5.1 Canvas Optimizasyonu
- `will-change: transform` kullanımı
- Offscreen canvas ile çift tamponlama
- RequestAnimationFrame ile render döngüsü

### 5.2 Bluetooth Optimizasyonu
- Satır bazlı veri gönderimi (15ms gecikme)
- Buffer yönetimi
- Hata yeniden deneme mekanizması

### 5.3 Animasyon Optimizasyonu
- GSAP context ile temizlik
- ScrollTrigger batch kullanımı
- `prefers-reduced-motion` desteği

## 6. Erişilebilirlik

### 6.1 Klavye Navigasyonu
- Tüm etkileşimli elemanlar klavye erişilebilir
- Focus göstergeleri
- Escape ile kapatma

### 6.2 Ekran Okuyucu
- ARIA etiketleri
- Alt metinler
- Canlı bölgeler (live regions)

### 6.3 Hareket Redüksiyonu
```css
@media (prefers-reduced-motion: reduce) {
  *, *::before, *::after {
    animation-duration: 0.01ms !important;
    animation-iteration-count: 1 !important;
    transition-duration: 0.01ms !important;
  }
}
```

## 7. Güvenlik

### 7.1 Bluetooth Güvenliği
- Kullanıcı onayı ile bağlantı
- Şifreli iletişim (BLE varsayılan)
- Bağlantı zaman aşımı

### 7.2 Veri Güvenliği
- Yerel depolama şifreleme
- XSS koruması
- CSP başlıkları
