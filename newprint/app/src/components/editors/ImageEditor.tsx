// ============================================
// MXW01 Print Pro - Görsel Editör (Düzeltilmiş)
// ============================================

import { useState, useRef, useCallback, useEffect } from 'react';
import { 
  Sun, Contrast, Droplets, Crosshair, FlipHorizontal, 
  FlipVertical, RotateCw, Maximize, Undo, RotateCcw,
  Minus, Plus, RefreshCw, Settings
} from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Slider } from '@/components/ui/slider';
import { Card } from '@/components/ui/card';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { cn } from '@/lib/utils';
import { 
  applyBrightness, applyContrast, applyGamma, applySharpness, 
  applyBlur, applyInvert, applyGrayscale, 
  applySepia, applyHueRotate, applySaturation, applyFlipH, 
  applyFlipV, applyDithering, rotateImage
} from '@/lib/dithering';
import type { DitherType } from '@/types';
import { DITHER_OPTIONS } from '@/lib/constants';
import { useApp } from '@/context/AppContext';

interface ImageEditorProps {
  imageData: string;
  onChange: (editedImage: string, settings: ImageEditorSettings) => void;
  width?: number;
  className?: string;
  useGlobalSettings?: boolean; // ✅ Global ayarları kullan
}

export interface ImageEditorSettings {
  brightness: number;
  contrast: number;
  gamma: number;
  sharpness: number;
  blur: number;
  threshold: number;
  invert: boolean;
  grayscale: boolean;
  sepia: boolean;
  hueRotate: number;
  saturation: number;
  flipH: boolean;
  flipV: boolean;
  dither: DitherType;
  rotate: 0 | 90 | 180 | 270;
}

const DEFAULT_SETTINGS: ImageEditorSettings = {
  brightness: 100,
  contrast: 100,
  gamma: 100,
  sharpness: 0,
  blur: 0,
  threshold: 128,
  invert: false,
  grayscale: false,
  sepia: false,
  hueRotate: 0,
  saturation: 100,
  flipH: false,
  flipV: false,
  dither: 'none', // DÜZELTME: Varsayılan olarak dithering YOK
  rotate: 0,
};

export default function ImageEditor({ 
  imageData, 
  onChange, 
  width = 384,
  className,
  useGlobalSettings = false
}: ImageEditorProps) {
  const { state } = useApp();
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const originalImageRef = useRef<HTMLImageElement | null>(null);
  const processedCanvasRef = useRef<HTMLCanvasElement | null>(null);
  const [settings, setSettings] = useState<ImageEditorSettings>(DEFAULT_SETTINGS);
  const [zoom, setZoom] = useState(100);
  const [isProcessing, setIsProcessing] = useState(false);
  const [showPreview, setShowPreview] = useState(true);
  const [isDragging, setIsDragging] = useState(false);
  const [dragStart, setDragStart] = useState({ x: 0, y: 0 });
  const [panOffset, setPanOffset] = useState({ x: 0, y: 0 });

  // Global ayarları uygula
  const applyGlobalSettings = useCallback(() => {
    const globalSettings = state.stSettings.imagePrintSettings;
    setSettings(prev => ({
      ...prev,
      threshold: globalSettings.threshold,
      dither: globalSettings.ditherAlgorithm === 'floyd-steinberg' ? 'steinberg' : 
              globalSettings.ditherAlgorithm === 'atkinson' ? 'atkinson' : 'none',
    }));
  }, [state.stSettings.imagePrintSettings]);

  // Orijinal görseli yükle
  useEffect(() => {
    const img = new Image();
    img.crossOrigin = 'anonymous';
    img.onload = () => {
      originalImageRef.current = img;
      applyEffects();
    };
    img.onerror = () => {
      console.error('Görsel yüklenemedi');
    };
    img.src = imageData;
  }, [imageData]);

  // Efektleri uygula - DÜZELTİLMİŞ (Döndürme dahil)
  const applyEffects = useCallback(async () => {
    if (!canvasRef.current || !originalImageRef.current) return;
    
    setIsProcessing(true);
    const canvas = canvasRef.current;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    const img = originalImageRef.current;
    
    // Döndürme açısına göre boyutları hesapla
    const isRotated90or270 = settings.rotate === 90 || settings.rotate === 270;
    const targetWidth = isRotated90or270 ? img.height : img.width;
    const targetHeight = isRotated90or270 ? img.width : img.height;
    
    // Genişliği hedef genişliğe ölçekle
    const scale = width / targetWidth;
    const finalWidth = width;
    const finalHeight = Math.round(targetHeight * scale);

    canvas.width = finalWidth;
    canvas.height = finalHeight;

    // Geçici canvas oluştur (orijinal boyutlarda)
    const tempCanvas = document.createElement('canvas');
    tempCanvas.width = img.width;
    tempCanvas.height = img.height;
    const tempCtx = tempCanvas.getContext('2d');
    if (!tempCtx) return;

    // Orijinal görseli çiz
    tempCtx.drawImage(img, 0, 0);

    // Görsel verisini al
    let imageData = tempCtx.getImageData(0, 0, img.width, img.height);

    // Efektleri uygula (sırayla)
    if (settings.brightness !== 100) {
      imageData = applyBrightness(imageData, settings.brightness);
    }
    if (settings.contrast !== 100) {
      imageData = applyContrast(imageData, settings.contrast);
    }
    if (settings.gamma !== 100) {
      imageData = applyGamma(imageData, settings.gamma);
    }
    if (settings.saturation !== 100) {
      imageData = applySaturation(imageData, settings.saturation);
    }
    if (settings.hueRotate !== 0) {
      imageData = applyHueRotate(imageData, settings.hueRotate);
    }
    if (settings.sepia) {
      imageData = applySepia(imageData);
    }
    if (settings.grayscale) {
      imageData = applyGrayscale(imageData);
    }
    if (settings.blur > 0) {
      imageData = applyBlur(imageData, settings.blur);
    }
    if (settings.sharpness > 0) {
      imageData = applySharpness(imageData, settings.sharpness);
    }
    if (settings.invert) {
      imageData = applyInvert(imageData);
    }

    // Döndürme uygula (efektlerden SONRA)
    if (settings.rotate !== 0) {
      imageData = rotateImage(imageData, settings.rotate);
    }

    // Yatay/dikey çevirme uygula (döndürmeden SONRA)
    if (settings.flipH) {
      imageData = applyFlipH(imageData);
    }
    if (settings.flipV) {
      imageData = applyFlipV(imageData);
    }

    // Dithering uygula (en son)
    if (settings.dither !== 'none') {
      imageData = applyDithering(imageData, settings.dither, settings.threshold);
    }

    // İşlenmiş görseli geçici canvas'a koy
    tempCanvas.width = imageData.width;
    tempCanvas.height = imageData.height;
    tempCtx.putImageData(imageData, 0, 0);

    // Ana canvas'a ölçeklenmiş olarak çiz
    ctx.fillStyle = '#ffffff';
    ctx.fillRect(0, 0, canvas.width, canvas.height);
    ctx.drawImage(tempCanvas, 0, 0, finalWidth, finalHeight);

    // İşlenmiş canvas'ı kaydet
    processedCanvasRef.current = canvas;

    // Parent'a bildir
    onChange(canvas.toDataURL('image/png'), settings);
    setIsProcessing(false);
  }, [settings, width, onChange]);

  // Ayar değiştiğinde efektleri uygula - PERFORMANS OPTİMİZASYONU
  useEffect(() => {
    if (originalImageRef.current) {
      // 300ms debounce - kullanıcı ayarı değiştirmeyi bitirene kadar bekle
      const timeout = setTimeout(applyEffects, 300);
      return () => clearTimeout(timeout);
    }
  }, [settings, applyEffects]);

  const updateSetting = <K extends keyof ImageEditorSettings>(
    key: K, 
    value: ImageEditorSettings[K]
  ) => {
    setSettings(prev => ({ ...prev, [key]: value }));
  };

  // Saat yönünde döndür (90°)
  const handleRotateCW = () => {
    const rotations: (0 | 90 | 180 | 270)[] = [0, 90, 180, 270];
    const currentIndex = rotations.indexOf(settings.rotate);
    const newIndex = (currentIndex + 1) % 4;
    updateSetting('rotate', rotations[newIndex]);
  };

  // Saat yönünün tersine döndür (90°)
  const handleRotateCCW = () => {
    const rotations: (0 | 90 | 180 | 270)[] = [0, 90, 180, 270];
    const currentIndex = rotations.indexOf(settings.rotate);
    const newIndex = (currentIndex - 1 + 4) % 4;
    updateSetting('rotate', rotations[newIndex]);
  };

  // Ayarları sıfırla
  const resetSettings = () => {
    setSettings(DEFAULT_SETTINGS);
  };

  // Global ayarları kullan butonu için handler
  const handleUseGlobalSettings = () => {
    applyGlobalSettings();
  };

  // Pan/drag handlers for canvas
  const handleMouseDown = (e: React.MouseEvent) => {
    setIsDragging(true);
    setDragStart({ x: e.clientX - panOffset.x, y: e.clientY - panOffset.y });
  };

  const handleMouseMove = (e: React.MouseEvent) => {
    if (!isDragging) return;
    setPanOffset({
      x: e.clientX - dragStart.x,
      y: e.clientY - dragStart.y,
    });
  };

  const handleMouseUp = () => {
    setIsDragging(false);
  };

  const handleTouchStart = (e: React.TouchEvent) => {
    const touch = e.touches[0];
    setIsDragging(true);
    setDragStart({ x: touch.clientX - panOffset.x, y: touch.clientY - panOffset.y });
  };

  const handleTouchMove = (e: React.TouchEvent) => {
    if (!isDragging) return;
    const touch = e.touches[0];
    setPanOffset({
      x: touch.clientX - dragStart.x,
      y: touch.clientY - dragStart.y,
    });
  };

  const handleTouchEnd = () => {
    setIsDragging(false);
  };

  const EffectSlider = ({ 
    label, 
    icon: Icon, 
    value, 
    min, 
    max, 
    step = 1,
    onChange,
    showValue = true
  }: {
    label: string;
    icon: React.ElementType;
    value: number;
    min: number;
    max: number;
    step?: number;
    onChange: (val: number) => void;
    showValue?: boolean;
  }) => (
    <div className="space-y-2">
      <div className="flex items-center justify-between">
        <div className="flex items-center gap-2">
          <Icon className="w-4 h-4 text-muted-foreground" />
          <span className="text-sm">{label}</span>
        </div>
        {showValue && (
          <span className="text-sm text-muted-foreground w-10 text-right">{value}</span>
        )}
      </div>
      <Slider
        value={[value]}
        onValueChange={([v]) => onChange(v)}
        min={min}
        max={max}
        step={step}
      />
    </div>
  );

  return (
    <div className={cn("space-y-4", className)}>
      {/* Canvas Preview */}
      <Card className="p-4 overflow-hidden bg-muted/50">
        <div className="flex items-center justify-between mb-3">
          <h3 className="text-sm font-medium">Önizleme</h3>
          <div className="flex items-center gap-2">
            <Button 
              variant="ghost" 
              size="sm" 
              onClick={() => setShowPreview(!showPreview)}
            >
              {showPreview ? 'Gizle' : 'Göster'}
            </Button>
          </div>
        </div>
        
        {showPreview && (
          <>
            <div 
              className="relative bg-[url('data:image/svg+xml;base64,PHN2ZyB3aWR0aD0iMjAiIGhlaWdodD0iMjAiIHhtbG5zPSJodHRwOi8vd3d3LnczLm9yZy8yMDAwL3N2ZyI+PHJlY3Qgd2lkdGg9IjEwIiBoZWlnaHQ9IjEwIiBmaWxsPSIjZjFmMWYxIi8+PHJlY3QgeD0iMTAiIHk9IjEwIiB3aWR0aD0iMTAiIGhlaWdodD0iMTAiIGZpbGw9IiNmMWYxZjEiLz48cmVjdCB4PSIxMCIgd2lkdGg9IjEwIiBoZWlnaHQ9IjEwIiBmaWxsPSIjZTdlN2U3Ii8+PHJlY3QgeT0iMTAiIHdpZHRoPSIxMCIgaGVpZ2h0PSIxMCIgZmlsbD0iI2U3ZTdlNyIvPjwvc3ZnPg==')] rounded-lg overflow-hidden cursor-move select-none"
              style={{ 
                minHeight: '150px',
                display: 'flex',
                alignItems: 'flex-start',
                justifyContent: 'center',
                touchAction: 'none',
              }}
              onMouseDown={handleMouseDown}
              onMouseMove={handleMouseMove}
              onMouseUp={handleMouseUp}
              onMouseLeave={handleMouseUp}
              onTouchStart={handleTouchStart}
              onTouchMove={handleTouchMove}
              onTouchEnd={handleTouchEnd}
            >
              <div
                style={{ 
                  transform: `scale(${zoom / 100}) translate(${panOffset.x}px, ${panOffset.y}px)`,
                  transformOrigin: 'top center',
                  transition: isDragging ? 'none' : 'transform 0.2s ease',
                }}
              >
                <canvas
                  ref={canvasRef}
                  className="shadow-lg pointer-events-none"
                  style={{ 
                    imageRendering: 'pixelated',
                    maxWidth: 'none',
                  }}
                />
              </div>
            </div>
            
            {/* Zoom Controls */}
            <div className="flex items-center justify-center gap-2 mt-4">
              <Button 
                variant="outline" 
                size="icon" 
                onClick={() => setZoom(z => Math.max(25, z - 25))}
                disabled={zoom <= 25}
              >
                <Minus className="w-4 h-4" />
              </Button>
              <span className="text-sm w-16 text-center font-medium">{zoom}%</span>
              <Button 
                variant="outline" 
                size="icon" 
                onClick={() => setZoom(z => Math.min(400, z + 25))}
                disabled={zoom >= 400}
              >
                <Plus className="w-4 h-4" />
              </Button>
              <Button 
                variant="outline" 
                size="icon" 
                onClick={() => setZoom(100)}
                title="Sıfırla"
              >
                <Maximize className="w-4 h-4" />
              </Button>
            </div>
          </>
        )}
      </Card>

      {/* Processing Indicator */}
      {isProcessing && (
        <div className="flex items-center justify-center gap-2 text-sm text-muted-foreground py-2">
          <RefreshCw className="w-4 h-4 animate-spin" />
          İşleniyor...
        </div>
      )}

      {/* Effect Controls */}
      <Tabs defaultValue="basic" className="w-full">
        <TabsList className="grid w-full grid-cols-4">
          <TabsTrigger value="basic">Temel</TabsTrigger>
          <TabsTrigger value="color">Renk</TabsTrigger>
          <TabsTrigger value="transform">Dönüştür</TabsTrigger>
          <TabsTrigger value="dither">Dither</TabsTrigger>
        </TabsList>

        <TabsContent value="basic" className="space-y-4 mt-4">
          <Card className="p-4 space-y-4">
            <EffectSlider
              label="Parlaklık"
              icon={Sun}
              value={settings.brightness}
              min={0}
              max={200}
              onChange={(v) => updateSetting('brightness', v)}
            />
            <EffectSlider
              label="Kontrast"
              icon={Contrast}
              value={settings.contrast}
              min={0}
              max={200}
              onChange={(v) => updateSetting('contrast', v)}
            />
            <EffectSlider
              label="Gamma"
              icon={Droplets}
              value={settings.gamma}
              min={50}
              max={200}
              onChange={(v) => updateSetting('gamma', v)}
            />
          </Card>
        </TabsContent>

        <TabsContent value="color" className="space-y-4 mt-4">
          <Card className="p-4 space-y-4">
            <EffectSlider
              label="Doygunluk"
              icon={Sun}
              value={settings.saturation}
              min={0}
              max={200}
              onChange={(v) => updateSetting('saturation', v)}
            />
            <EffectSlider
              label="Renk Tonu"
              icon={RotateCw}
              value={settings.hueRotate}
              min={0}
              max={360}
              onChange={(v) => updateSetting('hueRotate', v)}
            />
            <div className="grid grid-cols-3 gap-2">
              <Button
                variant={settings.grayscale ? 'default' : 'outline'}
                className="flex-1"
                onClick={() => updateSetting('grayscale', !settings.grayscale)}
              >
                Gri Ton
              </Button>
              <Button
                variant={settings.sepia ? 'default' : 'outline'}
                className="flex-1"
                onClick={() => updateSetting('sepia', !settings.sepia)}
              >
                Sepya
              </Button>
              <Button
                variant={settings.invert ? 'default' : 'outline'}
                className="flex-1"
                onClick={() => updateSetting('invert', !settings.invert)}
              >
                Ters Çevir
              </Button>
            </div>
          </Card>
        </TabsContent>

        <TabsContent value="transform" className="space-y-4 mt-4">
          <Card className="p-4 space-y-4">
            {/* Döndürme Butonları */}
            <div className="grid grid-cols-2 gap-2">
              <Button 
                variant="outline" 
                onClick={handleRotateCCW}
                className="flex items-center gap-2"
              >
                <RotateCcw className="w-4 h-4" />
                Sola Döndür (90°)
              </Button>
              <Button 
                variant="outline" 
                onClick={handleRotateCW}
                className="flex items-center gap-2"
              >
                <RotateCw className="w-4 h-4" />
                Sağa Döndür (90°)
              </Button>
            </div>
            
            {/* Mevcut döndürme açısı */}
            <div className="text-center text-sm text-muted-foreground">
              Döndürme: {settings.rotate}°
            </div>

            <div className="grid grid-cols-2 gap-2">
              <Button
                variant={settings.flipH ? 'default' : 'outline'}
                onClick={() => updateSetting('flipH', !settings.flipH)}
                className="flex items-center gap-2"
              >
                <FlipHorizontal className="w-4 h-4" />
                Yatay Çevir
              </Button>
              <Button
                variant={settings.flipV ? 'default' : 'outline'}
                onClick={() => updateSetting('flipV', !settings.flipV)}
                className="flex items-center gap-2"
              >
                <FlipVertical className="w-4 h-4" />
                Dikey Çevir
              </Button>
            </div>

            <EffectSlider
              label="Keskinlik"
              icon={Crosshair}
              value={settings.sharpness}
              min={0}
              max={100}
              onChange={(v) => updateSetting('sharpness', v)}
            />
            <EffectSlider
              label="Bulanıklık"
              icon={Droplets}
              value={settings.blur}
              min={0}
              max={20}
              step={0.5}
              onChange={(v) => updateSetting('blur', v)}
            />
            <EffectSlider
              label="Eşik"
              icon={Crosshair}
              value={settings.threshold}
              min={0}
              max={255}
              onChange={(v) => updateSetting('threshold', v)}
            />
          </Card>
        </TabsContent>

        <TabsContent value="dither" className="space-y-4 mt-4">
          <Card className="p-4">
            <p className="text-sm font-medium mb-3">Dithering Algoritması</p>
            <div className="grid grid-cols-2 gap-2">
              {DITHER_OPTIONS.map((option) => (
                <Button
                  key={option.value}
                  variant={settings.dither === option.value ? 'default' : 'outline'}
                  onClick={() => updateSetting('dither', option.value)}
                  className="justify-start"
                >
                  {option.label}
                </Button>
              ))}
            </div>
            <p className="text-xs text-muted-foreground mt-3">
              Dithering, görselleri siyah-beyaz termal yazıcıya uygun hale getirir.
            </p>
          </Card>
        </TabsContent>
      </Tabs>

      {/* Reset Button */}
      <div className="flex gap-2">
        <Button variant="outline" className="flex-1" onClick={resetSettings}>
          <Undo className="w-4 h-4 mr-2" />
          Sıfırla
        </Button>
        {useGlobalSettings && (
          <Button variant="outline" className="flex-1" onClick={handleUseGlobalSettings}>
            <Settings className="w-4 h-4 mr-2" />
            Global Ayarlar
          </Button>
        )}
      </div>
    </div>
  );
}
