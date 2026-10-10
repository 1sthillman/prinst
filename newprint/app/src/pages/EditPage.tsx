// ============================================
// MXW01 Print Pro - Genel Düzenleme Sayfası
// ============================================

import { useState, useEffect } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { useApp } from '@/context/AppContext';
import { Button } from '@/components/ui/button';
import { Card } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Textarea } from '@/components/ui/textarea';
import { Slider } from '@/components/ui/slider';
import { Switch } from '@/components/ui/switch';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { ArrowLeft, Check, Trash2 } from 'lucide-react';
import { generateId } from '@/lib/utils';
import { toast } from 'sonner';
import type { PrintJob } from '@/types';

export default function EditPage() {
  const navigate = useNavigate();
  const { type, id } = useParams();
  const { state, dispatch, deleteJob } = useApp();
  
  const existingJob = id ? state.jobs.find(j => j.id === id) : null;
  const isNew = !existingJob;
  
  // Form state
  const [name, setName] = useState(existingJob?.name || '');
  const [content, setContent] = useState<any>(existingJob?.content || getDefaultContent(type || ''));
  
  useEffect(() => {
    if (existingJob) {
      setName(existingJob.name);
      setContent(existingJob.content);
    }
  }, [existingJob]);
  
  const handleSave = () => {
    if (!name.trim()) {
      toast.error('Lütfen bir isim girin');
      return;
    }
    
    const jobData: PrintJob = {
      id: existingJob?.id || generateId(),
      type: type as any,
      name: name.trim(),
      content,
      createdAt: existingJob?.createdAt || Date.now(),
      updatedAt: Date.now(),
      order: existingJob?.order || state.jobs.length,
    };
    
    if (isNew) {
      dispatch({ type: 'JOB_ADD', payload: jobData });
      toast.success('İçerik eklendi');
    } else {
      dispatch({ type: 'JOB_UPDATE', payload: { id: jobData.id, updates: jobData } });
      toast.success('İçerik güncellendi');
    }
    
    navigate('/');
  };
  
  const handleDelete = async () => {
    if (!existingJob) return;
    if (confirm('Bu içeriği silmek istediğinize emin misiniz?')) {
      await deleteJob(existingJob.id);
      toast.success('İçerik silindi');
      navigate('/');
    }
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
            <h1 className="text-lg font-semibold">
              {isNew ? 'Yeni ' : 'Düzenle: '}{getTypeName(type || '')}
            </h1>
          </div>
          <div className="flex items-center gap-2">
            {!isNew && (
              <Button variant="destructive" size="icon" onClick={handleDelete}>
                <Trash2 className="w-4 h-4" />
              </Button>
            )}
            <Button onClick={handleSave}>
              <Check className="w-4 h-4 mr-2" />
              Kaydet
            </Button>
          </div>
        </div>
      </header>

      <main className="p-4 space-y-4">
        {/* İsim */}
        <Card className="p-4">
          <Label>İsim</Label>
          <Input
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder="İçerik ismi"
            className="mt-2"
          />
        </Card>

        {/* Tip-specific fields */}
        {renderTypeFields(type || '', content, setContent)}
      </main>
    </div>
  );
}

function getTypeName(type: string): string {
  const names: Record<string, string> = {
    text: 'Metin',
    qr: 'QR Kod',
    barcode: 'Barkod',
    table: 'Tablo',
    separator: 'Ayırıcı',
    box: 'Kutu',
    banner: 'Pankart',
    postit: 'Post-it',
    feed: 'Boşluk',
  };
  return names[type] || type;
}

function getDefaultContent(type: string): any {
  switch (type) {
    case 'text':
      return { text: 'Yazı yazın...', fontSize: 24, align: 'left', bold: false };
    case 'qr':
      return { data: 'https://example.com', size: 200, align: 'center' };
    case 'barcode':
      return { data: '123456789012', format: 'code128', height: 80, showText: true, align: 'center' };
    case 'table':
      return {
        rows: [
          ['Ürün', 'Adet', 'Fiyat'],
          ['Ürün A', '2', '50₺'],
        ],
        colWidths: [50, 25, 25],
        headerRow: true,
        border: true,
      };
    case 'separator':
      return { style: 'dashed' };
    case 'box':
      return { text: 'Kutu içindeki metin', fontSize: 20, boxStyle: 'single', align: 'center', padding: 10 };
    case 'banner':
      return { text: 'PANKART', fontSize: 100, direction: 'btt', bold: true, border: false };
    case 'postit':
      return { text: 'Not...', color: 'yellow', fontSize: 18 };
    case 'feed':
      return { lines: 3 };
    default:
      return {};
  }
}

function renderTypeFields(type: string, content: any, setContent: (c: any) => void) {
  const update = (key: string, value: any) => {
    setContent({ ...content, [key]: value });
  };
  
  switch (type) {
    case 'text':
      return (
        <>
          <Card className="p-4">
            <Label>Metin</Label>
            <Textarea
              value={content.text || ''}
              onChange={(e) => update('text', e.target.value)}
              placeholder="Yazınızı girin..."
              rows={6}
              className="mt-2"
            />
          </Card>
          
          <Card className="p-4">
            <Label>Font Boyutu: {content.fontSize || 24}px</Label>
            <Slider
              value={[content.fontSize || 24]}
              onValueChange={([v]) => update('fontSize', v)}
              min={8}
              max={72}
              step={1}
              className="mt-2"
            />
          </Card>
          
          <Card className="p-4">
            <Label>Hizalama</Label>
            <Select value={content.align || 'left'} onValueChange={(v) => update('align', v)}>
              <SelectTrigger className="mt-2">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="left">Sola</SelectItem>
                <SelectItem value="center">Ortala</SelectItem>
                <SelectItem value="right">Sağa</SelectItem>
              </SelectContent>
            </Select>
          </Card>
          
          <Card className="p-4">
            <div className="flex items-center justify-between">
              <Label>Kalın</Label>
              <Switch checked={content.bold || false} onCheckedChange={(v) => update('bold', v)} />
            </div>
          </Card>
        </>
      );
      
    case 'qr':
      return (
        <>
          <Card className="p-4">
            <Label>QR Kod Verisi</Label>
            <Input
              value={content.data || ''}
              onChange={(e) => update('data', e.target.value)}
              placeholder="https://example.com"
              className="mt-2"
            />
          </Card>
          
          <Card className="p-4">
            <Label>Boyut: {content.size || 200}px</Label>
            <Slider
              value={[content.size || 200]}
              onValueChange={([v]) => update('size', v)}
              min={100}
              max={300}
              step={10}
              className="mt-2"
            />
          </Card>
          
          <Card className="p-4">
            <Label>Etiket (Opsiyonel)</Label>
            <Input
              value={content.label || ''}
              onChange={(e) => update('label', e.target.value)}
              placeholder="QR Kod Açıklaması"
              className="mt-2"
            />
          </Card>
        </>
      );
      
    case 'barcode':
      return (
        <>
          <Card className="p-4">
            <Label>Barkod Verisi</Label>
            <Input
              value={content.data || ''}
              onChange={(e) => update('data', e.target.value)}
              placeholder="123456789012"
              className="mt-2"
            />
          </Card>
          
          <Card className="p-4">
            <Label>Format</Label>
            <Select value={content.format || 'code128'} onValueChange={(v) => update('format', v)}>
              <SelectTrigger className="mt-2">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="code128">Code 128</SelectItem>
                <SelectItem value="ean13">EAN-13</SelectItem>
                <SelectItem value="ean8">EAN-8</SelectItem>
                <SelectItem value="upc">UPC</SelectItem>
              </SelectContent>
            </Select>
          </Card>
          
          <Card className="p-4">
            <Label>Yükseklik: {content.height || 80}px</Label>
            <Slider
              value={[content.height || 80]}
              onValueChange={([v]) => update('height', v)}
              min={40}
              max={120}
              step={10}
              className="mt-2"
            />
          </Card>
          
          <Card className="p-4">
            <div className="flex items-center justify-between">
              <Label>Metni Göster</Label>
              <Switch checked={content.showText !== false} onCheckedChange={(v) => update('showText', v)} />
            </div>
          </Card>
        </>
      );
      
    case 'banner':
      return (
        <>
          <Card className="p-4">
            <Label>Pankart Metni</Label>
            <Input
              value={content.text || ''}
              onChange={(e) => update('text', e.target.value)}
              placeholder="PANKART YAZISI"
              className="mt-2"
            />
          </Card>
          
          <Card className="p-4">
            <Label>Font Boyutu: {content.fontSize || 100}px</Label>
            <Slider
              value={[content.fontSize || 100]}
              onValueChange={([v]) => update('fontSize', v)}
              min={50}
              max={200}
              step={10}
              className="mt-2"
            />
          </Card>
          
          <Card className="p-4">
            <Label>Yön</Label>
            <Select value={content.direction || 'btt'} onValueChange={(v) => update('direction', v)}>
              <SelectTrigger className="mt-2">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="btt">Aşağıdan Yukarı ↑</SelectItem>
                <SelectItem value="ttb">Yukarıdan Aşağı ↓</SelectItem>
              </SelectContent>
            </Select>
          </Card>
          
          <Card className="p-4">
            <div className="flex items-center justify-between">
              <Label>Kalın</Label>
              <Switch checked={content.bold !== false} onCheckedChange={(v) => update('bold', v)} />
            </div>
          </Card>
          
          <Card className="p-4">
            <div className="flex items-center justify-between">
              <Label>Kenarlık</Label>
              <Switch checked={content.border || false} onCheckedChange={(v) => update('border', v)} />
            </div>
          </Card>
        </>
      );
      
    case 'box':
      return (
        <>
          <Card className="p-4">
            <Label>Kutu Metni</Label>
            <Textarea
              value={content.text || ''}
              onChange={(e) => update('text', e.target.value)}
              placeholder="Kutu içindeki metin"
              rows={4}
              className="mt-2"
            />
          </Card>
          
          <Card className="p-4">
            <Label>Font Boyutu: {content.fontSize || 20}px</Label>
            <Slider
              value={[content.fontSize || 20]}
              onValueChange={([v]) => update('fontSize', v)}
              min={12}
              max={48}
              step={2}
              className="mt-2"
            />
          </Card>
          
          <Card className="p-4">
            <Label>Kutu Stili</Label>
            <Select value={content.boxStyle || 'single'} onValueChange={(v) => update('boxStyle', v)}>
              <SelectTrigger className="mt-2">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="single">Tek Çizgi</SelectItem>
                <SelectItem value="double">Çift Çizgi</SelectItem>
                <SelectItem value="rounded">Yuvarlak</SelectItem>
              </SelectContent>
            </Select>
          </Card>
        </>
      );
      
    case 'postit':
      return (
        <>
          <Card className="p-4">
            <Label>Not</Label>
            <Textarea
              value={content.text || ''}
              onChange={(e) => update('text', e.target.value)}
              placeholder="Notunuzu yazın..."
              rows={6}
              className="mt-2"
            />
          </Card>
          
          <Card className="p-4">
            <Label>Renk</Label>
            <Select value={content.color || 'yellow'} onValueChange={(v) => update('color', v)}>
              <SelectTrigger className="mt-2">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="yellow">Sarı</SelectItem>
                <SelectItem value="pink">Pembe</SelectItem>
                <SelectItem value="blue">Mavi</SelectItem>
                <SelectItem value="green">Yeşil</SelectItem>
                <SelectItem value="orange">Turuncu</SelectItem>
              </SelectContent>
            </Select>
          </Card>
          
          <Card className="p-4">
            <Label>Font Boyutu: {content.fontSize || 18}px</Label>
            <Slider
              value={[content.fontSize || 18]}
              onValueChange={([v]) => update('fontSize', v)}
              min={12}
              max={32}
              step={2}
              className="mt-2"
            />
          </Card>
        </>
      );
      
    case 'separator':
      return (
        <Card className="p-4">
          <Label>Stil</Label>
          <Select value={content.style || 'dashed'} onValueChange={(v) => update('style', v)}>
            <SelectTrigger className="mt-2">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              <SelectItem value="solid">Düz Çizgi</SelectItem>
              <SelectItem value="dashed">Kesik Çizgi</SelectItem>
              <SelectItem value="dotted">Noktalı</SelectItem>
              <SelectItem value="double">Çift Çizgi</SelectItem>
              <SelectItem value="thick">Kalın Çizgi</SelectItem>
            </SelectContent>
          </Select>
        </Card>
      );
      
    case 'feed':
      return (
        <Card className="p-4">
          <Label>Satır Sayısı: {content.lines || 3}</Label>
          <Slider
            value={[content.lines || 3]}
            onValueChange={([v]) => update('lines', v)}
            min={1}
            max={10}
            step={1}
            className="mt-2"
          />
        </Card>
      );
      
    default:
      return null;
  }
}
