// ============================================
// MXW01 Print Pro - Ayarlar Sayfası (Düzeltilmiş)
// ============================================

import { useState, useEffect } from 'react';
import { 
  Printer, Palette, Database, 
  Info, ChevronRight, Bluetooth, BluetoothOff,
  Volume2, Trash2, RefreshCw, Check, AlertCircle,
  Sun, Moon, Monitor, Download, Upload, Smartphone
} from 'lucide-react';
import { Card } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Switch } from '@/components/ui/switch';
import { Label } from '@/components/ui/label';
import { Slider } from '@/components/ui/slider';
import { Separator } from '@/components/ui/separator';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { useApp } from '@/context/AppContext';
import { useBluetooth } from '@/hooks/useBluetooth';
import { INTENSITY, LANGUAGES, THEMES } from '@/lib/constants';
import { toast } from 'sonner';
import { cn } from '@/lib/utils';
import { exportAllData, importAllData, clearAllData, getDatabaseSize } from '@/lib/database';

export default function SettingsPage() {
  const { state, updatePrinterSettings, updateAppSettings, updateSTSettings, setTheme } = useApp();
  
  // BLUETOOTH CONTEXT - Global bağlantı!
  const { 
    isConnected, 
    isConnecting, 
    connect, 
    disconnect
  } = useBluetooth();
  
  const [clearDialogOpen, setClearDialogOpen] = useState(false);
  const [importDialogOpen, setImportDialogOpen] = useState(false);
  const [exportDialogOpen, setExportDialogOpen] = useState(false);
  const [dbSize, setDbSize] = useState<{ jobs: number; templates: number; history: number; settings: number; total: number } | null>(null);
  const [exportData, setExportData] = useState('');
  const [importData, setImportData] = useState('');

  // Veritabanı boyutunu hesapla
  useEffect(() => {
    const calcSize = async () => {
      const size = await getDatabaseSize();
      setDbSize(size);
    };
    calcSize();
  }, []);

  // Tüm verileri temizle
  const handleClearAll = async () => {
    await clearAllData();
    setClearDialogOpen(false);
    toast.success('Tüm veriler temizlendi');
    window.location.reload();
  };

  // Verileri dışa aktar
  const handleExport = async () => {
    const data = await exportAllData();
    setExportData(data);
    setExportDialogOpen(true);
  };

  // Verileri içe aktar
  const handleImport = async () => {
    if (!importData.trim()) {
      toast.error('Lütfen veri yapıştırın');
      return;
    }
    
    const success = await importAllData(importData);
    if (success) {
      toast.success('Veriler içe aktarıldı');
      setImportDialogOpen(false);
      window.location.reload();
    } else {
      toast.error('Veri formatı geçersiz');
    }
  };

  // Bluetooth bağlan
  const handleConnect = async () => {
    if (isConnected) {
      await disconnect();
      toast.success('Bağlantı kesildi');
    } else {
      const success = await connect();
      if (success) {
        toast.success('Yazıcıya bağlandı');
      }
    }
  };

  // Otomatik bağlan
  const handleAutoConnect = async () => {
    toast.info('Önceki cihaza bağlanılıyor...');
    
    try {
      const { autoConnectBluetooth } = await import('@/lib/bluetoothManager');
      const success = await autoConnectBluetooth();
      
      if (!success) {
        toast.error('Otomatik bağlantı başarısız');
      }
    } catch (error) {
      toast.error('Otomatik bağlantı başarısız');
    }
  };

  const settingSections = [
    {
      id: 'printer',
      title: 'Yazıcı Ayarları',
      icon: Printer,
      items: [
        {
          id: 'paperWidth',
          label: 'Kağıt Genişliği',
          description: 'Yazıcı kağıt genişliği',
          control: (
            <Select
              value={String(state.printerSettings.paperWidth)}
              onValueChange={(v) => updatePrinterSettings({ paperWidth: Number(v) as 58 | 80 })}
            >
              <SelectTrigger className="w-32">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="58">58mm (384px)</SelectItem>
                <SelectItem value="80">80mm (576px)</SelectItem>
              </SelectContent>
            </Select>
          ),
        },
        {
          id: 'intensity',
          label: 'Baskı Yoğunluğu',
          description: 'Yazdırma koyuluğu (48-160)',
          control: (
            <div className="w-40">
              <Slider
                value={[state.printerSettings.intensity]}
                onValueChange={([v]) => updatePrinterSettings({ intensity: v })}
                min={INTENSITY.LIGHT}
                max={INTENSITY.DARK}
                step={1}
              />
              <p className="text-xs text-center mt-1 text-muted-foreground">
                {state.printerSettings.intensity}
              </p>
            </div>
          ),
        },
        {
          id: 'rowDelay',
          label: 'Satır Gecikmesi',
          description: 'Yazdırma hızı (ms)',
          control: (
            <div className="w-40">
              <Slider
                value={[state.printerSettings.rowDelayMs]}
                onValueChange={([v]) => updatePrinterSettings({ rowDelayMs: v })}
                min={5}
                max={100}
                step={5}
              />
              <p className="text-xs text-center mt-1 text-muted-foreground">
                {state.printerSettings.rowDelayMs}ms
              </p>
            </div>
          ),
        },
        {
          id: 'autoFeed',
          label: 'Otomatik Besleme',
          description: 'Yazdırmadan sonra kağıt ilerlet',
          control: (
            <Switch
              checked={state.printerSettings.autoFeed}
              onCheckedChange={(v) => updatePrinterSettings({ autoFeed: v })}
            />
          ),
        },
        {
          id: 'feedLines',
          label: 'Besleme Satırı',
          description: 'Kağıt ilerletme miktarı',
          control: (
            <Select
              value={String(state.printerSettings.feedLines)}
              onValueChange={(v) => updatePrinterSettings({ feedLines: Number(v) })}
            >
              <SelectTrigger className="w-24">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="1">1 satır</SelectItem>
                <SelectItem value="2">2 satır</SelectItem>
                <SelectItem value="3">3 satır</SelectItem>
                <SelectItem value="5">5 satır</SelectItem>
                <SelectItem value="10">10 satır</SelectItem>
              </SelectContent>
            </Select>
          ),
        },
        {
          id: 'chunkSize',
          label: 'Chunk Boyutu',
          description: 'Her chunk\'ta kaç satır gönderilsin (5-20)',
          control: (
            <div className="w-40">
              <Slider
                value={[state.printerSettings.chunkSize]}
                onValueChange={([v]) => updatePrinterSettings({ chunkSize: v })}
                min={5}
                max={20}
                step={1}
              />
              <p className="text-xs text-center mt-1 text-muted-foreground">
                {state.printerSettings.chunkSize} satır
              </p>
            </div>
          ),
        },
        {
          id: 'chunkDelay',
          label: 'Chunk Gecikmesi',
          description: 'Her chunk arası bekleme (10-100ms)',
          control: (
            <div className="w-40">
              <Slider
                value={[state.printerSettings.chunkDelayMs]}
                onValueChange={([v]) => updatePrinterSettings({ chunkDelayMs: v })}
                min={10}
                max={100}
                step={5}
              />
              <p className="text-xs text-center mt-1 text-muted-foreground">
                {state.printerSettings.chunkDelayMs}ms
              </p>
            </div>
          ),
        },
      ],
    },
    {
      id: 'st-print',
      title: 'ST Sayfa Yazdırma Ayarları',
      icon: Smartphone,
      items: [
        {
          id: 'st-row-delay',
          label: 'Satır Gecikmesi',
          description: 'Görsel yazdırırken her satır arası bekleme süresi',
          control: (
            <div className="w-40">
              <Slider
                value={[state.stSettings.imagePrintSettings.rowDelayMs]}
                onValueChange={([v]) => {
                  updateSTSettings({
                    imagePrintSettings: {
                      ...state.stSettings.imagePrintSettings,
                      rowDelayMs: v
                    }
                  });
                }}
                min={0}
                max={50}
                step={1}
              />
              <p className="text-xs text-center mt-1 text-muted-foreground">
                {state.stSettings.imagePrintSettings.rowDelayMs}ms
              </p>
            </div>
          ),
        },
        {
          id: 'st-chunk-delay',
          label: 'Chunk Gecikmesi',
          description: 'Her chunk arası bekleme süresi (0=maksimum hız, riskli)',
          control: (
            <div className="w-40">
              <Slider
                value={[state.stSettings.imagePrintSettings.chunkDelayMs || 30]}
                onValueChange={([v]) => {
                  updateSTSettings({
                    imagePrintSettings: {
                      ...state.stSettings.imagePrintSettings,
                      chunkDelayMs: v
                    }
                  });
                }}
                min={0}
                max={100}
                step={5}
              />
              <p className="text-xs text-center mt-1 text-muted-foreground">
                {state.stSettings.imagePrintSettings.chunkDelayMs || 30}ms
              </p>
            </div>
          ),
        },
        {
          id: 'st-density',
          label: 'Baskı Yoğunluğu',
          description: 'Görsellerin baskı koyuluğu (0-100)',
          control: (
            <div className="w-40">
              <Slider
                value={[state.stSettings.imagePrintSettings.density]}
                onValueChange={([v]) => {
                  updateSTSettings({
                    imagePrintSettings: {
                      ...state.stSettings.imagePrintSettings,
                      density: v
                    }
                  });
                }}
                min={0}
                max={100}
                step={5}
              />
              <p className="text-xs text-center mt-1 text-muted-foreground">
                {state.stSettings.imagePrintSettings.density}%
              </p>
            </div>
          ),
        },
        {
          id: 'st-threshold',
          label: 'Dithering Eşiği',
          description: 'Siyah-beyaz dönüşüm eşiği (0-255)',
          control: (
            <div className="w-40">
              <Slider
                value={[state.stSettings.imagePrintSettings.threshold]}
                onValueChange={([v]) => {
                  updateSTSettings({
                    imagePrintSettings: {
                      ...state.stSettings.imagePrintSettings,
                      threshold: v
                    }
                  });
                }}
                min={0}
                max={255}
                step={5}
              />
              <p className="text-xs text-center mt-1 text-muted-foreground">
                {state.stSettings.imagePrintSettings.threshold}
              </p>
            </div>
          ),
        },
        {
          id: 'st-dither',
          label: 'Dithering Algoritması',
          description: 'Görsel kalitesi için algoritma seçimi',
          control: (
            <Select
              value={state.stSettings.imagePrintSettings.ditherAlgorithm}
              onValueChange={(v) => {
                updateSTSettings({
                  imagePrintSettings: {
                    ...state.stSettings.imagePrintSettings,
                    ditherAlgorithm: v as any
                  }
                });
              }}
            >
              <SelectTrigger className="w-48">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="none">Yok (Dithering Kullanma)</SelectItem>
                <SelectItem value="floyd-steinberg">Floyd-Steinberg (En İyi)</SelectItem>
                <SelectItem value="atkinson">Atkinson</SelectItem>
                <SelectItem value="jarvis">Jarvis</SelectItem>
                <SelectItem value="stucki">Stucki</SelectItem>
                <SelectItem value="burkes">Burkes</SelectItem>
                <SelectItem value="sierra">Sierra</SelectItem>
                <SelectItem value="two-row-sierra">Two-Row Sierra</SelectItem>
                <SelectItem value="sierra-lite">Sierra Lite (Hızlı)</SelectItem>
              </SelectContent>
            </Select>
          ),
        },
      ],
    },
    {
      id: 'appearance',
      title: 'Görünüm',
      icon: Palette,
      items: [
        {
          id: 'theme',
          label: 'Tema',
          description: 'Uygulama teması',
          control: (
            <Select
              value={state.theme}
              onValueChange={(v) => setTheme(v as 'dark' | 'light' | 'auto')}
            >
              <SelectTrigger className="w-32">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                {THEMES.map(t => (
                  <SelectItem key={t.value} value={t.value}>
                    <div className="flex items-center gap-2">
                      {t.value === 'dark' && <Moon className="w-4 h-4" />}
                      {t.value === 'light' && <Sun className="w-4 h-4" />}
                      {t.value === 'auto' && <Monitor className="w-4 h-4" />}
                      {t.label}
                    </div>
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          ),
        },
        {
          id: 'language',
          label: 'Dil',
          description: 'Uygulama dili',
          control: (
            <Select
              value={state.appSettings.language}
              onValueChange={(v) => updateAppSettings({ language: v as 'tr' | 'en' })}
            >
              <SelectTrigger className="w-32">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                {LANGUAGES.map(l => (
                  <SelectItem key={l.value} value={l.value}>{l.label}</SelectItem>
                ))}
              </SelectContent>
            </Select>
          ),
        },
      ],
    },
    {
      id: 'sound',
      title: 'Ses ve Titreşim',
      icon: Volume2,
      items: [
        {
          id: 'soundEnabled',
          label: 'Ses Efektleri',
          description: 'İşlem sesleri çal',
          control: (
            <Switch
              checked={state.printerSettings.soundEnabled}
              onCheckedChange={(v) => updatePrinterSettings({ soundEnabled: v })}
            />
          ),
        },
        {
          id: 'vibrationEnabled',
          label: 'Titreşim',
          description: 'Dokunsal geri bildirim',
          control: (
            <Switch
              checked={state.printerSettings.vibrationEnabled}
              onCheckedChange={(v) => updatePrinterSettings({ vibrationEnabled: v })}
            />
          ),
        },
      ],
    },
  ];

  return (
    <div className="min-h-screen bg-background pb-20">
      {/* Header */}
      <header className="sticky top-0 z-10 bg-background/95 backdrop-blur border-b">
        <div className="p-4">
          <h1 className="text-xl font-bold">Ayarlar</h1>
        </div>
      </header>

      <main className="p-4 space-y-6">
        {/* Bluetooth Bağlantı Kartı */}
        <Card className={cn(
          "p-4",
          isConnected ? "border-green-500/50 bg-green-500/5" : ""
        )}>
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-3">
              <div className={cn(
                "w-12 h-12 rounded-xl flex items-center justify-center",
                isConnected ? "bg-green-500 text-white" : "bg-muted text-muted-foreground"
              )}>
                {isConnected ? <Bluetooth className="w-6 h-6" /> : <BluetoothOff className="w-6 h-6" />}
              </div>
              <div>
                <p className="font-medium">
                  {isConnected ? 'Bağlı' : 'Bağlı Değil'}
                </p>
                <p className="text-sm text-muted-foreground">
                  {isConnected 
                    ? 'MXW01'
                    : 'Yazıcıya bağlanın'
                  }
                </p>
              </div>
            </div>
            <div className="flex items-center gap-2">
              {!isConnected && (
                <Button 
                  variant="outline" 
                  size="sm"
                  onClick={handleAutoConnect}
                  disabled={isConnecting}
                >
                  <RefreshCw className="w-4 h-4 mr-1" />
                  Oto
                </Button>
              )}
              <Button 
                onClick={handleConnect}
                disabled={isConnecting}
                variant={isConnected ? 'destructive' : 'default'}
              >
                {isConnecting ? (
                  <RefreshCw className="w-4 h-4 mr-1 animate-spin" />
                ) : isConnected ? (
                  <>
                    <Check className="w-4 h-4 mr-1" />
                    Bağlı
                  </>
                ) : (
                  <>
                    <Bluetooth className="w-4 h-4 mr-1" />
                    Bağlan
                  </>
                )}
              </Button>
            </div>
          </div>
          
          {!isConnected && (
            <div className="mt-4 p-3 bg-blue-500/10 rounded-lg flex items-start gap-2">
              <AlertCircle className="w-5 h-5 text-blue-500 flex-shrink-0 mt-0.5" />
              <p className="text-sm text-muted-foreground">
                Yazıcının açık ve eşleştirme modunda olduğundan emin olun. 
                "Bağlan" butonuna tıklayarak MXW01 cihazlarını tarayın.
              </p>
            </div>
          )}
          

        </Card>

        {/* Ayar Bölümleri */}
        {settingSections.map((section) => {
          const Icon = section.icon;
          return (
            <div key={section.id}>
              <div className="flex items-center gap-2 mb-3">
                <Icon className="w-4 h-4 text-muted-foreground" />
                <h2 className="text-sm font-semibold text-muted-foreground uppercase tracking-wide">
                  {section.title}
                </h2>
              </div>
              <Card>
                {section.items.map((item, index) => (
                  <div key={item.id}>
                    <div className="p-4 flex items-center justify-between">
                      <div>
                        <Label className="font-medium">{item.label}</Label>
                        <p className="text-sm text-muted-foreground">
                          {item.description}
                        </p>
                      </div>
                      {item.control}
                    </div>
                    {index < section.items.length - 1 && <Separator />}
                  </div>
                ))}
              </Card>
            </div>
          );
        })}

        {/* Data Management */}
        <div>
          <div className="flex items-center gap-2 mb-3">
            <Database className="w-4 h-4 text-muted-foreground" />
            <h2 className="text-sm font-semibold text-muted-foreground uppercase tracking-wide">
              Veri Yönetimi
            </h2>
          </div>
          <Card className="space-y-2">
            {/* Export */}
            <button 
              className="w-full p-4 flex items-center justify-between hover:bg-muted/50 transition-colors"
              onClick={handleExport}
            >
              <div className="flex items-center gap-3">
                <Download className="w-5 h-5 text-muted-foreground" />
                <div className="text-left">
                  <p className="font-medium">Verileri Dışa Aktar</p>
                  <p className="text-sm text-muted-foreground">
                    Tüm verileri JSON olarak indir
                  </p>
                </div>
              </div>
              <ChevronRight className="w-5 h-5 text-muted-foreground" />
            </button>
            
            <Separator />
            
            {/* Import */}
            <button 
              className="w-full p-4 flex items-center justify-between hover:bg-muted/50 transition-colors"
              onClick={() => setImportDialogOpen(true)}
            >
              <div className="flex items-center gap-3">
                <Upload className="w-5 h-5 text-muted-foreground" />
                <div className="text-left">
                  <p className="font-medium">Verileri İçe Aktar</p>
                  <p className="text-sm text-muted-foreground">
                    JSON verilerini yükle
                  </p>
                </div>
              </div>
              <ChevronRight className="w-5 h-5 text-muted-foreground" />
            </button>
            
            <Separator />
            
            {/* Database Info */}
            <div className="p-4">
              <div className="flex items-center gap-3 mb-3">
                <Smartphone className="w-5 h-5 text-muted-foreground" />
                <div>
                  <p className="font-medium">Veritabanı Boyutu</p>
                </div>
              </div>
              {dbSize && (
                <div className="grid grid-cols-2 gap-2 text-sm">
                  <div className="flex justify-between">
                    <span className="text-muted-foreground">İşler:</span>
                    <span>{(dbSize.jobs / 1024).toFixed(1)} KB</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-muted-foreground">Şablonlar:</span>
                    <span>{(dbSize.templates / 1024).toFixed(1)} KB</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-muted-foreground">Geçmiş:</span>
                    <span>{(dbSize.history / 1024).toFixed(1)} KB</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-muted-foreground">Toplam:</span>
                    <span className="font-medium">{(dbSize.total / 1024).toFixed(1)} KB</span>
                  </div>
                </div>
              )}
            </div>
            
            <Separator />
            
            {/* Clear All */}
            <Dialog open={clearDialogOpen} onOpenChange={setClearDialogOpen}>
              <button 
                className="w-full p-4 flex items-center justify-between text-destructive hover:bg-destructive/5 transition-colors"
                onClick={() => setClearDialogOpen(true)}
              >
                <div className="flex items-center gap-3">
                  <Trash2 className="w-5 h-5" />
                  <div className="text-left">
                    <p className="font-medium">Tüm Verileri Temizle</p>
                    <p className="text-sm text-muted-foreground">
                      İşler, geçmiş ve şablonlar silinecek
                    </p>
                  </div>
                </div>
                <ChevronRight className="w-5 h-5" />
              </button>
              <DialogContent>
                <DialogHeader>
                  <DialogTitle>Tüm Verileri Temizle</DialogTitle>
                  <DialogDescription>
                    Bu işlem geri alınamaz. Tüm işler, geçmiş ve şablonlar kalıcı olarak silinecek.
                  </DialogDescription>
                </DialogHeader>
                <DialogFooter>
                  <Button variant="outline" onClick={() => setClearDialogOpen(false)}>
                    İptal
                  </Button>
                  <Button variant="destructive" onClick={handleClearAll}>
                    <Trash2 className="w-4 h-4 mr-2" />
                    Temizle
                  </Button>
                </DialogFooter>
              </DialogContent>
            </Dialog>
          </Card>
        </div>

        {/* About */}
        <Card className="p-4">
          <div className="flex items-center gap-3">
            <Info className="w-5 h-5 text-muted-foreground" />
            <div>
              <p className="font-medium">MXW01 Print Pro</p>
              <p className="text-sm text-muted-foreground">Versiyon 2.0.0</p>
            </div>
          </div>
        </Card>
      </main>

      {/* Export Dialog */}
      <Dialog open={exportDialogOpen} onOpenChange={setExportDialogOpen}>
        <DialogContent className="max-w-lg">
          <DialogHeader>
            <DialogTitle>Verileri Dışa Aktar</DialogTitle>
            <DialogDescription>
              Aşağıdaki verileri kopyalayın ve güvenli bir yerde saklayın.
            </DialogDescription>
          </DialogHeader>
          <textarea
            value={exportData}
            readOnly
            className="w-full h-64 p-3 text-xs font-mono bg-muted rounded-md resize-none"
          />
          <DialogFooter>
            <Button 
              onClick={() => {
                navigator.clipboard.writeText(exportData);
                toast.success('Panoya kopyalandı');
              }}
            >
              Kopyala
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* Import Dialog */}
      <Dialog open={importDialogOpen} onOpenChange={setImportDialogOpen}>
        <DialogContent className="max-w-lg">
          <DialogHeader>
            <DialogTitle>Verileri İçe Aktar</DialogTitle>
            <DialogDescription>
              Daha önce dışa aktarılan verileri yapıştırın.
            </DialogDescription>
          </DialogHeader>
          <textarea
            value={importData}
            onChange={(e) => setImportData(e.target.value)}
            placeholder="JSON verilerini buraya yapıştırın..."
            className="w-full h-64 p-3 text-xs font-mono bg-muted rounded-md resize-none"
          />
          <DialogFooter>
            <Button variant="outline" onClick={() => setImportDialogOpen(false)}>
              İptal
            </Button>
            <Button onClick={handleImport}>
              <Upload className="w-4 h-4 mr-2" />
              İçe Aktar
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
