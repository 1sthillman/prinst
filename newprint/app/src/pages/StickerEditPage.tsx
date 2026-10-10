// ============================================
// MXW01 Print Pro - Çıkartma Düzenleme Sayfası
// ============================================

import { useState, useEffect } from 'react';
import { useNavigate, useLocation } from 'react-router-dom';
import { useApp } from '@/context/AppContext';
import { Button } from '@/components/ui/button';
import { Card } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Slider } from '@/components/ui/slider';
import { ArrowLeft, Check } from 'lucide-react';
import { generateId } from '@/lib/utils';
import { toast } from 'sonner';
import type { Template } from '@/types';

export default function StickerEditPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const { dispatch } = useApp();
  
  // Template location state'ten gelir
  const template = location.state?.template as Template | undefined;
  
  const [variables, setVariables] = useState<Record<string, string>>({});
  const [fontSize, setFontSize] = useState(28);
  
  useEffect(() => {
    if (!template) {
      toast.error('Şablon bulunamadı');
      navigate('/templates');
      return;
    }
    
    // Varsayılan değerleri ayarla
    const defaultVars: Record<string, string> = {};
    template.variables.forEach(v => {
      defaultVars[v.name] = v.defaultValue || '';
    });
    setVariables(defaultVars);
  }, [template, navigate]);
  
  if (!template) {
    return null;
  }
  
  const handleSave = () => {
    // Şablondaki job'ları kopyala ve değişkenleri uygula
    const jobs = template.jobs.map((job, index) => {
      const newJob = { ...job };
      
      // Metin job'larında değişkenleri değiştir
      if (newJob.type === 'text' && newJob.content) {
        const content = newJob.content as any;
        let text = content.text || '';
        
        // Tüm değişkenleri değiştir ({{variable}} formatında)
        Object.keys(variables).forEach(key => {
          const value = variables[key];
          const placeholder = `{{${key}}}`;
          text = text.replace(new RegExp(placeholder, 'g'), value);
        });
        
        newJob.content = {
          ...content,
          text,
          fontSize,
        };
      }
      
      // Box job'larında da değişkenleri değiştir
      if (newJob.type === 'box' && newJob.content) {
        const content = newJob.content as any;
        let text = content.text || '';
        
        // Tüm değişkenleri değiştir
        Object.keys(variables).forEach(key => {
          const value = variables[key];
          const placeholder = `{{${key}}}`;
          text = text.replace(new RegExp(placeholder, 'g'), value);
        });
        
        newJob.content = {
          ...content,
          text,
        };
      }
      
      return {
        ...newJob,
        id: generateId(),
        createdAt: Date.now(),
        updatedAt: Date.now(),
        order: index,
      };
    });
    
    // Job'ları ekle
    jobs.forEach(job => {
      dispatch({ type: 'JOB_ADD', payload: job });
    });
    
    toast.success('Çıkartma eklendi');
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
            <h1 className="text-lg font-semibold">{template.name}</h1>
          </div>
          <Button onClick={handleSave}>
            <Check className="w-4 h-4 mr-2" />
            Kaydet
          </Button>
        </div>
      </header>

      <main className="p-4 space-y-6">
        {/* Önizleme */}
        <Card className="p-4">
          <Label className="mb-3 block">Önizleme</Label>
          <div className="flex flex-col items-center justify-center bg-white rounded-lg p-6 border gap-3">
            {/* Emoji göster */}
            {(() => {
              const emojiJob = template.jobs.find(j => j.type === 'text' && j.name === 'Emoji');
              const emojiText = emojiJob ? (emojiJob.content as any)?.text : template.name.split(' ')[0];
              
              return (
                <div className="text-8xl">
                  {emojiText}
                </div>
              );
            })()}
            
            {/* Mesaj önizlemesi */}
            <div className="text-center">
              <p className="text-lg font-bold">
                {variables.message || 'Mesajını Yaz!'}
              </p>
            </div>
          </div>
        </Card>

        {/* Değişkenler */}
        {template.variables.map((variable) => (
          <Card key={variable.name} className="p-4">
            <Label className="mb-2 block">{variable.label}</Label>
            <Input
              value={variables[variable.name] || ''}
              onChange={(e) => setVariables({ ...variables, [variable.name]: e.target.value })}
              placeholder={variable.defaultValue}
              maxLength={20}
            />
            <p className="text-xs text-muted-foreground mt-1">
              {variable.required ? 'Zorunlu' : 'Opsiyonel'}
            </p>
          </Card>
        ))}

        {/* Font Boyutu */}
        <Card className="p-4">
          <Label className="mb-3 block">Font Boyutu: {fontSize}px</Label>
          <Slider
            value={[fontSize]}
            onValueChange={([v]) => setFontSize(v)}
            min={16}
            max={48}
            step={2}
          />
        </Card>

        {/* Bilgi */}
        <Card className="p-4 bg-muted/50">
          <p className="text-sm text-muted-foreground">
            {template.description}
          </p>
          {template.variables.length > 0 && (
            <p className="text-xs text-muted-foreground mt-2">
              💡 Metni düzenleyip "Kaydet" butonuna basın
            </p>
          )}
        </Card>
      </main>
    </div>
  );
}
