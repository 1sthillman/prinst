// ============================================
// MXW01 Print Pro - Çıkartma Şablonları
// Professional, Interactive Sticker Templates
// ============================================

import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Plus, Sparkles } from 'lucide-react';
import { Card } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { DEFAULT_TEMPLATES, TEMPLATE_CATEGORIES } from '@/lib/templates';

export default function TemplatesPage() {
  const navigate = useNavigate();
  const [selectedCategory, setSelectedCategory] = useState('Tümü');

  // Kategoriye göre filtrele
  const filteredTemplates = selectedCategory === 'Tümü'
    ? DEFAULT_TEMPLATES
    : DEFAULT_TEMPLATES.filter(t => t.category === selectedCategory);

  return (
    <div className="min-h-screen bg-background pb-20">
      {/* Header */}
      <header className="sticky top-0 z-10 bg-background/95 backdrop-blur border-b">
        <div className="p-4">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2">
              <Sparkles className="w-5 h-5 text-primary" />
              <h1 className="text-xl font-bold">Çıkartma Şablonları</h1>
            </div>
            <Button size="sm" onClick={() => navigate('/add')}>
              <Plus className="w-4 h-4 mr-1" />
              Yeni
            </Button>
          </div>
        </div>
      </header>

      <main className="p-4">
        {/* Bilgilendirme */}
        <Card className="p-4 mb-4 bg-gradient-to-br from-primary/10 to-primary/5">
          <div className="text-center">
            <p className="text-sm text-muted-foreground">
              ✨ {filteredTemplates.length} profesyonel çıkartma şablonu - Hepsini düzenleyebilirsin!
            </p>
          </div>
        </Card>

        {/* Kategori filtreleri */}
        <div className="flex gap-2 overflow-x-auto pb-2 mb-4 scrollbar-hide">
          {TEMPLATE_CATEGORIES.map((category) => (
            <button
              key={category}
              onClick={() => setSelectedCategory(category)}
              className={`px-4 py-2 rounded-full text-sm font-medium whitespace-nowrap transition-all ${
                selectedCategory === category
                  ? 'bg-primary text-primary-foreground'
                  : 'bg-muted text-muted-foreground hover:bg-muted/80'
              }`}
            >
              {category}
            </button>
          ))}
        </div>

        {/* Şablon Grid - 2 sütunlu */}
        <div className="grid grid-cols-2 gap-3">
          {filteredTemplates.map((template) => {
            // İlk text job'dan emoji'yi al
            const firstTextJob = template.jobs.find(j => j.type === 'text' && j.name === 'Emoji');
            const emojiText = firstTextJob ? (firstTextJob.content as any)?.text : template.name.split(' ')[0];
            
            return (
              <Card
                key={template.id}
                onClick={() => navigate('/edit/sticker', { state: { template } })}
                className="overflow-hidden cursor-pointer hover:shadow-lg transition-all active:scale-95"
              >
                {/* Önizleme alanı */}
                <div className="aspect-square bg-gradient-to-br from-muted/50 to-muted flex items-center justify-center p-4 relative">
                  <div className="text-7xl">
                    {emojiText}
                  </div>
                </div>
                
                {/* Bilgi */}
                <div className="p-3">
                  <h3 className="font-semibold text-sm mb-1">{template.name}</h3>
                  <p className="text-xs text-muted-foreground line-clamp-2">
                    {template.description}
                  </p>
                </div>
              </Card>
            );
          })}
        </div>

        {/* Boş durum */}
        {filteredTemplates.length === 0 && (
          <Card className="p-8 text-center">
            <p className="text-muted-foreground mb-4">
              Bu kategoride şablon bulunamadı
            </p>
            <Button onClick={() => setSelectedCategory('Tümü')}>
              Tüm Şablonları Göster
            </Button>
          </Card>
        )}

        {/* Alt bilgi */}
        <Card className="p-4 mt-6 bg-muted/50">
          <p className="text-xs text-muted-foreground text-center">
            💡 İpucu: Şablonları seç, metni düzenle ve hemen yazdır!
            Kendi içeriğini oluşturmak için "Yeni" butonunu kullan.
          </p>
        </Card>
      </main>
    </div>
  );
}
