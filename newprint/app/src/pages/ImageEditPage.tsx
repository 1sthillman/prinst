// ============================================
// MXW01 Print Pro - Görsel Düzenleme Sayfası
// ============================================

import { useState, useRef, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { useApp } from '@/context/AppContext';
import { Button } from '@/components/ui/button';
import { Card } from '@/components/ui/card';
import { Slider } from '@/components/ui/slider';
import { Label } from '@/components/ui/label';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import {
  ArrowLeft, Upload, RotateCw, FlipHorizontal, FlipVertical,
  Check, Image as ImageIcon
} from 'lucide-react';
import { generateId } from '@/lib/utils';
import { toast } from 'sonner';

export default function ImageEditPage() {
  const navigate = useNavigate();
  const { dispatch } = useApp();
  const fileInputRef = useRef<HTMLInputElement>(null);
  const canvasRef = useRef<HTMLCanvasElement>(null);
  
  const [imageData, setImageData] = useState<string | null>(null);
  const [originalImage, setOriginalImage] = useState<HTMLImageElement | null>(null);
  
  // Düzenleme ayarları
  const [brightness, setBrightness] = useState(100);
  const [contrast, setContrast] = useState(100);
  const [threshold, setThreshold] = useState(128);
  const [rotate, setRotate] = useState<0 | 90 | 180 | 270>(0);
  const [flipH, setFlipH] = useState(false);
  const [flipV, setFlipV] = useState(false);
  const [invert, setInvert] = useState(false);
  const [dither, setDither] = useState<'steinberg' | 'atkinson' | 'floyd' | 'none'>('steinberg');
  
  // Dosya seç
  const handleFileSelect = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    
    if (!file.type.startsWith('image/')) {
      toast.error('Lütfen bir görsel dosyası seçin');
      return;
    }
    
    const reader = new FileReader();
    reader.onload = (event) => {
      const img = new Image();
      img.onload = () => {
        setOriginalImage(img);
        setImageData(event.target?.result as string);
        toast.success('Görsel yüklendi');
      };
      img.src = event.target?.result as string;
    };
    reader.readAsDataURL(file);
  };
  
  // Canvas'ı güncelle
  useEffect(() => {
    if (!originalImage || !canvasRef.current) return;
    
    const canvas = canvasRef.current;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;
    
    // Canvas boyutunu ayarla
    const maxWidth = 384; // 58mm yazıcı genişliği
    const scale = maxWidth / originalImage.width;
    canvas.width = maxWidth;
    canvas.height = originalImage.height * scale;
    
    // Temizle
    ctx.clearRect(0, 0, canvas.width, canvas.height);
    
    // Filtreleri uygula
    ctx.filter = `brightness(${brightness}%) contrast(${contrast}%)`;
    
    // Çiz
    ctx.save();
    
    // Döndürme ve çevirme
    if (rotate !== 0 || flipH || flipV) {
      ctx.translate(canvas.width / 2, canvas.height / 2);
      
      if (rotate !== 0) {
        ctx.rotate((rotate * Math.PI) / 180);
      }
      
      ctx.scale(flipH ? -1 : 1, flipV ? -1 : 1);
      ctx.translate(-canvas.width / 2, -canvas.height / 2);
    }
    
    ctx.drawImage(originalImage, 0, 0, canvas.width, canvas.height);
    ctx.restore();
    
    // Ters çevir
    if (invert) {
      const imageData = ctx.getImageData(0, 0, canvas.width, canvas.height);
      for (let i = 0; i < imageData.data.length; i += 4) {
        imageData.data[i] = 255 - imageData.data[i];
        imageData.data[i + 1] = 255 - imageData.data[i + 1];
        imageData.data[i + 2] = 255 - imageData.data[i + 2];
      }
      ctx.putImageData(imageData, 0, 0);
    }
    
  }, [originalImage, brightness, contrast, rotate, flipH, flipV, invert]);
  
  // Kaydet
  const handleSave = () => {
    if (!canvasRef.current) {
      toast.error('Lütfen önce bir görsel yükleyin');
      return;
    }
    
    const finalImageData = canvasRef.current.toDataURL('image/png');
    
    const newJob = {
      id: generateId(),
      type: 'image' as const,
      name: 'Görsel',
      content: {
        imageData: finalImageData,
        brightness: brightness / 100,
        contrast: contrast / 100,
        threshold,
        rotate,
        flipH,
        flipV,
        invert,
        dither,
        fitToWidth: true,
        align: 'center',
      },
      createdAt: Date.now(),
      updatedAt: Date.now(),
      order: 0,
    };
    
    dispatch({ type: 'JOB_ADD', payload: newJob });
    toast.success('Görsel eklendi');
    navigate('/');
  };
  
  return (
    <div className="min-h-screen bg-background pb-20">
      {/* Header */}
      <header className="sticky top-0 z-10 bg-background/95 backdrop-blur border-b">
        <div className="flex items-center justify-between p-4">
          <div className="flex items-center gap-3">
            <Button variant="ghost" size="icon" onClick={() => navigate(-1)}>
              <ArrowLeft className="w-5 h-5" />
            </Button>
            <h1 className="text-lg font-semibold">Görsel Düzenle</h1>
          </div>
          <Button onClick={handleSave} disabled={!imageData}>
            <Check className="w-4 h-4 mr-2" />
            Kaydet
          </Button>
        </div>
      </header>

      <main className="p-4 space-y-6">
        {/* Görsel yükleme */}
        {!imageData && (
          <Card className="p-8">
            <div className="flex flex-col items-center gap-4">
              <div className="w-20 h-20 bg-muted rounded-2xl flex items-center justify-center">
                <ImageIcon className="w-10 h-10 text-muted-foreground" />
              </div>
              <div className="text-center">
                <h3 className="font-semibold mb-2">Görsel Yükle</h3>
                <p className="text-sm text-muted-foreground mb-4">
                  JPG, PNG veya GIF formatında görsel seçin
                </p>
              </div>
              <Button onClick={() => fileInputRef.current?.click()}>
                <Upload className="w-4 h-4 mr-2" />
                Dosya Seç
              </Button>
              <input
                ref={fileInputRef}
                type="file"
                accept="image/*"
                onChange={handleFileSelect}
                className="hidden"
              />
            </div>
          </Card>
        )}

        {/* Önizleme */}
        {imageData && (
          <>
            <Card className="p-4">
              <div className="flex justify-center bg-muted/30 rounded-lg p-4">
                <canvas
                  ref={canvasRef}
                  className="max-w-full h-auto border border-border rounded"
                />
              </div>
            </Card>

            {/* Hızlı işlemler */}
            <Card className="p-4">
              <Label className="mb-3 block">Hızlı İşlemler</Label>
              <div className="grid grid-cols-4 gap-2">
                <Button
                  variant="outline"
                  size="sm"
                  onClick={() => setRotate((prev) => ((prev + 90) % 360) as 0 | 90 | 180 | 270)}
                >
                  <RotateCw className="w-4 h-4" />
                </Button>
                <Button
                  variant="outline"
                  size="sm"
                  onClick={() => setFlipH(!flipH)}
                  className={flipH ? 'bg-primary text-primary-foreground' : ''}
                >
                  <FlipHorizontal className="w-4 h-4" />
                </Button>
                <Button
                  variant="outline"
                  size="sm"
                  onClick={() => setFlipV(!flipV)}
                  className={flipV ? 'bg-primary text-primary-foreground' : ''}
                >
                  <FlipVertical className="w-4 h-4" />
                </Button>
                <Button
                  variant="outline"
                  size="sm"
                  onClick={() => fileInputRef.current?.click()}
                >
                  <Upload className="w-4 h-4" />
                </Button>
              </div>
            </Card>

            {/* Parlaklık */}
            <Card className="p-4">
              <Label className="mb-3 block">Parlaklık: {brightness}%</Label>
              <Slider
                value={[brightness]}
                onValueChange={([v]) => setBrightness(v)}
                min={0}
                max={200}
                step={1}
              />
            </Card>

            {/* Kontrast */}
            <Card className="p-4">
              <Label className="mb-3 block">Kontrast: {contrast}%</Label>
              <Slider
                value={[contrast]}
                onValueChange={([v]) => setContrast(v)}
                min={0}
                max={200}
                step={1}
              />
            </Card>

            {/* Eşik */}
            <Card className="p-4">
              <Label className="mb-3 block">Siyah-Beyaz Eşiği: {threshold}</Label>
              <Slider
                value={[threshold]}
                onValueChange={([v]) => setThreshold(v)}
                min={0}
                max={255}
                step={1}
              />
            </Card>

            {/* Dithering */}
            <Card className="p-4">
              <Label className="mb-3 block">Dithering Algoritması</Label>
              <Select value={dither} onValueChange={(v: any) => setDither(v)}>
                <SelectTrigger>
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="steinberg">Floyd-Steinberg (Önerilen)</SelectItem>
                  <SelectItem value="atkinson">Atkinson</SelectItem>
                  <SelectItem value="floyd">Floyd</SelectItem>
                  <SelectItem value="none">Yok</SelectItem>
                </SelectContent>
              </Select>
            </Card>

            {/* Ters çevir */}
            <Card className="p-4">
              <div className="flex items-center justify-between">
                <Label>Renkleri Ters Çevir</Label>
                <Button
                  variant="outline"
                  size="sm"
                  onClick={() => setInvert(!invert)}
                  className={invert ? 'bg-primary text-primary-foreground' : ''}
                >
                  {invert ? 'Açık' : 'Kapalı'}
                </Button>
              </div>
            </Card>
          </>
        )}
      </main>

      <input
        ref={fileInputRef}
        type="file"
        accept="image/*"
        onChange={handleFileSelect}
        className="hidden"
      />
    </div>
  );
}
