import { useNavigate } from 'react-router-dom';
import { 
  Type, Image, QrCode, Barcode, Table, Scroll, 
  Square, Sticker, StickyNote, Minus, Space, ArrowLeft 
} from 'lucide-react';
import { Card } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { ADD_MENU_ITEMS } from '@/lib/constants';
import { useApp } from '@/context/AppContext';
import { generateId } from '@/lib/utils';
import { toast } from 'sonner';

const iconMap: Record<string, React.ElementType> = {
  Type,
  Image,
  QrCode,
  Barcode,
  Table,
  Scroll,
  Square,
  Sticker,
  StickyNote,
  Minus,
  Space,
};

export default function AddPage() {
  const navigate = useNavigate();
  const { dispatch } = useApp();

  const handleSelectType = (type: string) => {
    const id = generateId();
    const now = Date.now();

    let newJob;
    switch (type) {
      case 'text':
        newJob = {
          id,
          type: 'text' as const,
          name: 'Yeni Metin',
          content: {
            text: 'Yazı yazın...',
            fontSize: 24,
            align: 'left',
            bold: false,
            italic: false,
            underline: false,
          },
          createdAt: now,
          updatedAt: now,
          order: 0,
        };
        break;
      case 'image':
        // Görsel için özel düzenleme sayfasına git
        navigate('/edit/image');
        return;
      case 'qr':
        newJob = {
          id,
          type: 'qr' as const,
          name: 'QR Kod',
          content: {
            data: 'https://example.com',
            size: 200,
            align: 'center',
            errorCorrectionLevel: 'M',
          },
          createdAt: now,
          updatedAt: now,
          order: 0,
        };
        break;
      case 'barcode':
        newJob = {
          id,
          type: 'barcode' as const,
          name: 'Barkod',
          content: {
            data: '123456789012',
            format: 'code128',
            height: 80,
            showText: true,
            align: 'center',
          },
          createdAt: now,
          updatedAt: now,
          order: 0,
        };
        break;
      case 'table':
        newJob = {
          id,
          type: 'table' as const,
          name: 'Tablo',
          content: {
            rows: [
              ['Ürün', 'Adet', 'Fiyat'],
              ['Ürün A', '2', '50₺'],
              ['Ürün B', '1', '100₺'],
            ],
            colWidths: [50, 25, 25],
            headerRow: true,
            border: true,
            zebra: false,
          },
          createdAt: now,
          updatedAt: now,
          order: 0,
        };
        break;
      case 'banner':
        newJob = {
          id,
          type: 'banner' as const,
          name: 'Pankart',
          content: {
            text: 'PANKART',
            fontSize: 100,  // Büyük font
            direction: 'btt',  // Aşağıdan yukarı (STPage gibi)
            bold: true,
            background: '#ffffff',
            textColor: '#000000',
            border: false,
            marginTop: 0,  // Boşluk yok
            marginBottom: 0,  // Boşluk yok
          },
          createdAt: now,
          updatedAt: now,
          order: 0,
        };
        break;
      case 'box':
        newJob = {
          id,
          type: 'box' as const,
          name: 'Kutu',
          content: {
            text: 'Kutu içindeki metin',
            fontSize: 20,
            boxStyle: 'single',
            align: 'center',
            padding: 10,
          },
          createdAt: now,
          updatedAt: now,
          order: 0,
        };
        break;
      case 'separator':
        newJob = {
          id,
          type: 'separator' as const,
          name: 'Ayırıcı',
          content: {
            style: 'dashed',
            thickness: 1,
          },
          createdAt: now,
          updatedAt: now,
          order: 0,
        };
        break;
      case 'feed':
        newJob = {
          id,
          type: 'feed' as const,
          name: 'Boşluk',
          content: {
            lines: 3,
          },
          createdAt: now,
          updatedAt: now,
          order: 0,
        };
        break;
      default:
        return;
    }

    dispatch({ type: 'JOB_ADD', payload: newJob });
    toast.success(`${newJob.name} eklendi`);
    navigate('/');
  };

  return (
    <div className="min-h-screen bg-background pb-20">
      {/* Header */}
      <header className="sticky top-0 z-10 bg-background/95 backdrop-blur border-b">
        <div className="flex items-center gap-3 p-4">
          <Button variant="ghost" size="icon" onClick={() => navigate('/')}>
            <ArrowLeft className="w-5 h-5" />
          </Button>
          <h1 className="text-lg font-semibold">İçerik Ekle</h1>
        </div>
      </header>

      {/* Content Grid */}
      <main className="p-4">
        <div className="grid grid-cols-3 gap-3">
          {ADD_MENU_ITEMS.map((item) => {
            const Icon = iconMap[item.icon] || Type;
            return (
              <Card
                key={item.id}
                className="p-4 flex flex-col items-center gap-3 cursor-pointer
                         hover:scale-105 hover:shadow-lg transition-all duration-200
                         active:scale-95 border-2 border-transparent hover:border-primary/20"
                onClick={() => handleSelectType(item.id)}
              >
                <div className={`w-12 h-12 rounded-xl ${item.color} flex items-center justify-center shadow-md`}>
                  <Icon className="w-6 h-6 text-white" />
                </div>
                <span className="text-sm font-medium text-center">{item.label}</span>
              </Card>
            );
          })}
        </div>

        {/* Info Card */}
        <Card className="mt-6 p-4 bg-muted/50">
          <p className="text-sm text-muted-foreground text-center">
            Eklemek istediğiniz içerik türünü seçin. 
            Her tür için özelleştirilebilir seçenekler mevcuttur.
          </p>
        </Card>
      </main>
    </div>
  );
}
