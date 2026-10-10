// ============================================
// MXW01 Print Pro - Ana Sayfa (Düzeltilmiş)
// ============================================

import { useState, useEffect, useRef } from 'react';
import { useNavigate } from 'react-router-dom';
import { useApp } from '@/context/AppContext';
import { useBluetooth } from '@/hooks/useBluetooth';
import { usePrintRenderer } from '@/hooks/usePrintRenderer';
import { Button } from '@/components/ui/button';
import { 
  Printer, Bluetooth, BluetoothOff, Play, Trash2, 
  GripVertical, Plus, Settings, AlertCircle,
  ChevronRight, Image, Type, QrCode, Barcode, Table,
  Minus, Square, Scroll, StickyNote, Layers, Sun, Moon,
  Eye, EyeOff, RefreshCw
} from 'lucide-react';
import { cn, formatDate } from '@/lib/utils';
import { PIXEL_WIDTH } from '@/lib/constants';
import type { PrintJob } from '@/types';

// İş tipi ikonları
const jobTypeIcons: Record<string, React.ElementType> = {
  text: Type,
  image: Image,
  qr: QrCode,
  barcode: Barcode,
  table: Table,
  separator: Minus,
  box: Square,
  banner: Scroll,
  sticker: Layers,
  postit: StickyNote,
  feed: Minus,
  template: Layers,
};

// İş tipi isimleri
const jobTypeNames: Record<string, string> = {
  text: 'Metin',
  image: 'Görsel',
  qr: 'QR Kod',
  barcode: 'Barkod',
  table: 'Tablo',
  separator: 'Ayırıcı',
  box: 'Kutu',
  banner: 'Pankart',
  sticker: 'Çıkartma',
  postit: 'Post-it',
  feed: 'Boşluk',
  template: 'Şablon',
};

export default function HomePage() {
  const navigate = useNavigate();
  const { state, deleteJob, reorderJobs, selectJob, showToast, setTheme, clearJobs } = useApp();
  
  // BLUETOOTH CONTEXT - Global bağlantı!
  const { 
    isConnected, 
    isConnecting, 
    progress: bleProgress,
    connect,
    print: printFunction,
    autoConnect
  } = useBluetooth();
  
  // DEBUG: Log connection state
  console.log('🟢 HOME PAGE RENDER - isConnected:', isConnected);
  console.log('🟢 HOME PAGE - window state:', window.__BLUETOOTH_STATE__);
  
  const [previewCanvas, setPreviewCanvas] = useState<HTMLCanvasElement | null>(null);
  const [isGeneratingPreview, setIsGeneratingPreview] = useState(false);
  const [isPrinting, setIsPrinting] = useState(false);
  const [draggedItem, setDraggedItem] = useState<string | null>(null);
  const [showMobilePreview, setShowMobilePreview] = useState(false);
  const previewContainerRef = useRef<HTMLDivElement>(null);
  
  // Print renderer hook
  const { renderJobs } = usePrintRenderer();

  // Auto-connect on mount
  useEffect(() => {
    console.log('=== AUTO-CONNECT EFFECT ===');
    console.log('isConnected:', isConnected);
    
    if (isConnected) {
      console.log('Already connected, skipping auto-connect');
      return;
    }
    
    const tryAutoConnect = async () => {
      console.log('Attempting auto-connect...');
      try {
        const success = await autoConnect();
        if (success) {
          console.log('✓ Auto-connect successful');
          showToast('success', 'Yazıcıya otomatik bağlandı');
        } else {
          console.log('❌ Auto-connect failed');
        }
      } catch (error) {
        console.error('Auto-connect error:', error);
      }
    };
    
    // Hızlı başlat - 1000ms
    const timer = setTimeout(tryAutoConnect, 1000);
    return () => clearTimeout(timer);
  }, []); // Only run once on mount

  // Önizlemeyi güncelle
  useEffect(() => {
    const generatePreview = async () => {
      if (state.jobs.length === 0) {
        setPreviewCanvas(null);
        return;
      }

      setIsGeneratingPreview(true);
      try {
        // Canvas oluştur
        const canvas = document.createElement('canvas');
        const ctx = canvas.getContext('2d');
        if (!ctx) return;

        const width = PIXEL_WIDTH[state.printerSettings.paperWidth];
        let currentY = 0;

        // Her iş için yüksekliği hesapla
        const jobHeights: number[] = [];
        for (const job of state.jobs) {
          const height = await calculateJobHeight(job, width);
          jobHeights.push(height);
        }

        const totalHeight = jobHeights.reduce((sum, h) => sum + h, 0) + 40; // Padding

        canvas.width = width;
        canvas.height = totalHeight;

        // Beyaz arka plan
        ctx.fillStyle = '#ffffff';
        ctx.fillRect(0, 0, canvas.width, canvas.height);

        // Her işi çiz
        for (let i = 0; i < state.jobs.length; i++) {
          const job = state.jobs[i];
          try {
            await renderJobToCanvas(ctx, job, 0, currentY, width);
          } catch (err) {
            console.warn('Preview render error for job:', job.id, err);
            // Job render hatası - atla ve devam et
          }
          currentY += jobHeights[i];
        }

        setPreviewCanvas(canvas);
      } catch (error) {
        console.error('Önizleme hatası:', error);
        // CORS veya başka hata - önizlemeyi gösterme
        setPreviewCanvas(null);
      } finally {
        setIsGeneratingPreview(false);
      }
    };

    const timeout = setTimeout(generatePreview, 100);
    return () => clearTimeout(timeout);
  }, [state.jobs, state.printerSettings]);

  // İş yüksekliğini hesapla
  const calculateJobHeight = async (job: PrintJob, width: number): Promise<number> => {
    switch (job.type) {
      case 'text': {
        const content = job.content as { text?: string; fontSize?: number; lineSpacing?: number };
        const lines = (content.text || '').split('\n').length;
        const fontSize = content.fontSize || 24;
        const lineSpacing = content.lineSpacing || 1.2;
        return lines * fontSize * lineSpacing + 20;
      }
      case 'image': {
        const content = job.content as { imageData?: string; scale?: number };
        if (!content.imageData) return 100;
        return new Promise<number>((resolve) => {
          const img = document.createElement('img');
          img.crossOrigin = 'anonymous';  // CORS fix
          img.onload = () => {
            const scale = (content.scale || 1) * (width / img.width);
            resolve(img.height * scale + 20);
          };
          img.onerror = () => resolve(100);
          img.src = content.imageData || '';
        });
      }
      case 'qr':
        return 200;
      case 'barcode':
        return 120;
      case 'separator':
        return 30;
      case 'box':
        return 100;
      case 'banner':
        return 80;
      case 'feed': {
        const content = job.content as { lines?: number };
        return (content.lines || 1) * 16;
      }
      default:
        return 50;
    }
  };

  // İşi canvas'a çiz
  const renderJobToCanvas = async (
    ctx: CanvasRenderingContext2D,
    job: PrintJob,
    x: number,
    y: number,
    width: number
  ): Promise<void> => {
    const content = job.content as Record<string, unknown>;
    
    switch (job.type) {
      case 'text': {
        const text = (content.text || '') as string;
        const fontSize = (content.fontSize || 24) as number;
        const align = (content.align || 'left') as string;
        const bold = content.bold as boolean;
        
        ctx.font = `${bold ? 'bold' : 'normal'} ${fontSize}px Arial`;
        ctx.fillStyle = '#000000';
        ctx.textAlign = align as CanvasTextAlign;
        
        const lines = text.split('\n');
        let currentY = y + fontSize;
        
        for (const line of lines) {
          let textX = x + 10;
          if (align === 'center') textX = width / 2;
          if (align === 'right') textX = width - 10;
          
          ctx.fillText(line, textX, currentY);
          currentY += fontSize * 1.2;
        }
        break;
      }
      
      case 'image': {
        const imageData = content.imageData as string;
        if (imageData) {
          await new Promise<void>((resolve) => {
            const img = document.createElement('img');
            img.crossOrigin = 'anonymous';  // CORS fix
            img.onload = () => {
              const scale = width / img.width;
              const height = img.height * scale;
              ctx.drawImage(img, x, y, width, height);
              resolve();
            };
            img.onerror = () => resolve();
            img.src = imageData;
          });
        }
        break;
      }
      
      case 'qr': {
        const size = (content.size || 150) as number;
        const qrX = x + (width - size) / 2;
        
        ctx.fillStyle = '#000000';
        ctx.fillRect(qrX, y, size, size);
        ctx.fillStyle = '#ffffff';
        ctx.fillRect(qrX + 10, y + 10, size - 20, size - 20);
        
        // Basit QR deseni
        ctx.fillStyle = '#000000';
        for (let i = 0; i < 5; i++) {
          for (let j = 0; j < 5; j++) {
            if ((i + j) % 2 === 0) {
              ctx.fillRect(qrX + 20 + i * 20, y + 20 + j * 20, 15, 15);
            }
          }
        }
        break;
      }
      
      case 'barcode': {
        const barcodeData = (content.data || '') as string;
        const barHeight = (content.height || 60) as number;
        const barX = x + 20;
        const barWidth = width - 40;
        
        ctx.fillStyle = '#000000';
        // Basit barkod çubukları
        for (let i = 0; i < barWidth; i += 4) {
          if (i % 8 === 0) {
            ctx.fillRect(barX + i, y, 2, barHeight);
          }
        }
        
        // Barkod metni
        ctx.font = '14px Arial';
        ctx.fillStyle = '#000000';
        ctx.textAlign = 'center';
        ctx.fillText(barcodeData, x + width / 2, y + barHeight + 15);
        break;
      }
      
      case 'separator': {
        const style = (content.style || 'solid') as string;
        ctx.strokeStyle = '#000000';
        ctx.lineWidth = 2;
        
        if (style === 'dashed') {
          ctx.setLineDash([10, 5]);
        } else if (style === 'dotted') {
          ctx.setLineDash([2, 4]);
        }
        
        ctx.beginPath();
        ctx.moveTo(x + 20, y + 15);
        ctx.lineTo(x + width - 20, y + 15);
        ctx.stroke();
        ctx.setLineDash([]);
        break;
      }
      
      case 'box': {
        const boxText = (content.text || '') as string;
        const boxFontSize = (content.fontSize || 20) as number;
        
        ctx.strokeStyle = '#000000';
        ctx.lineWidth = 2;
        ctx.strokeRect(x + 20, y, width - 40, 80);
        
        ctx.font = `${boxFontSize}px Arial`;
        ctx.fillStyle = '#000000';
        ctx.textAlign = 'center';
        ctx.fillText(boxText, x + width / 2, y + 45);
        break;
      }
      
      case 'feed': {
        // Boşluk - bir şey çizme
        break;
      }
    }
  };

  // Sürükle-bırak başlat
  const handleDragStart = (e: React.DragEvent, jobId: string) => {
    setDraggedItem(jobId);
    e.dataTransfer.effectAllowed = 'move';
  };

  // Sürükle-bırak bırak
  const handleDragOver = (e: React.DragEvent, targetId: string) => {
    e.preventDefault();
    if (!draggedItem || draggedItem === targetId) return;

    const newJobs = [...state.jobs];
    const draggedIndex = newJobs.findIndex(j => j.id === draggedItem);
    const targetIndex = newJobs.findIndex(j => j.id === targetId);

    if (draggedIndex === -1 || targetIndex === -1) return;

    const [removed] = newJobs.splice(draggedIndex, 1);
    newJobs.splice(targetIndex, 0, removed);

    reorderJobs(newJobs);
  };

  // Sürükle-bırak bitir
  const handleDragEnd = () => {
    setDraggedItem(null);
  };

  // İşi sil
  const handleDelete = async (id: string, e: React.MouseEvent) => {
    e.stopPropagation();
    await deleteJob(id);
    showToast('success', 'İçerik silindi');
  };

  // İşi düzenle
  const handleEdit = (job: PrintJob) => {
    selectJob(job.id);
    navigate(`/edit/${job.type}/${job.id}`);
  };

  // Yazdırmaya başla
  const handlePrint = async () => {
    console.log('=== PRINT BUTTON CLICKED ===');
    console.log('isConnected:', isConnected);
    console.log('jobs.length:', state.jobs.length);
    
    if (state.jobs.length === 0) {
      showToast('error', 'Yazdırılacak içerik yok');
      return;
    }
    
    if (!isConnected) {
      console.log('❌ Not connected, navigating to settings');
      showToast('warning', 'Lütfen önce yazıcıya bağlanın');
      navigate('/settings');
      return;
    }
    
    setIsPrinting(true);
    showToast('info', 'Yazdırma başlıyor...');
    
    try {
      console.log('🖨️ YAZDIRMA BAŞLIYOR - TÜM İŞLER');
      console.log('📋 Toplam iş sayısı:', state.jobs.length);
      
      // TÜM İŞLERİ YAZDIR - Banner ayırma yok
      const { imageData, height } = await renderJobs(
        state.jobs, 
        state.printerSettings.paperWidth,
        {
          ditherAlgorithm: 'steinberg',  // HomePage için default
          threshold: 128
        }
      );
      
      console.log(`✅ Render tamamlandı: ${height}px yükseklik, ${imageData.length} bytes`);
      
      // Yazdır
      const success = await printFunction(imageData, height, state.printerSettings);
      
      if (!success) {
        throw new Error('Yazdırma başarısız');
      }
      
      console.log('✅ Yazdırma tamamlandı');
      showToast('success', 'Yazdırma tamamlandı');
    } catch (error) {
      console.error('❌ Print error:', error);
      const errorMsg = error instanceof Error ? error.message : 'Bilinmeyen hata';
      showToast('error', 'Yazdırma hatası: ' + errorMsg);
      
      // If connection error, reset connection state
      if (errorMsg.includes('bağlı değil') || errorMsg.includes('kesildi')) {
        console.log('Connection lost, will need to reconnect');
      }
    } finally {
      setIsPrinting(false);
    }
  };

  // Tümünü temizle
  const handleClearAll = async () => {
    if (state.jobs.length === 0) return;
    if (confirm('Tüm içerikleri silmek istediğinize emin misiniz?')) {
      await clearJobs();
      showToast('success', 'Tüm içerikler silindi');
    }
  };

  // Bluetooth bağlan
  const handleConnect = async () => {
    const success = await connect();
    if (success) {
      showToast('success', 'Yazıcıya bağlandı');
    }
  };

  // Temayı değiştir
  const toggleTheme = () => {
    const newTheme = state.theme === 'dark' ? 'light' : 'dark';
    setTheme(newTheme);
  };

  return (
    <div className="flex flex-col h-full bg-background">
      {/* Header */}
      <header className="flex items-center justify-between px-4 py-3 bg-card border-b">
        <div className="flex items-center gap-3">
          <div className="w-10 h-10 bg-gradient-to-br from-red-500 to-red-600 rounded-xl flex items-center justify-center shadow-lg shadow-red-500/20">
            <Printer className="w-5 h-5 text-white" />
          </div>
          <div>
            <h1 className="text-lg font-bold text-foreground">MXW01 Print Pro</h1>
            <p className="text-xs text-muted-foreground">
              {state.jobs.length} içerik • {state.printerSettings.paperWidth}mm
            </p>
          </div>
        </div>
        
        <div className="flex items-center gap-2">
          {/* Tema değiştir */}
          <button
            onClick={toggleTheme}
            className="p-2 rounded-lg bg-muted text-muted-foreground hover:bg-muted/80 transition-all"
          >
            {state.theme === 'dark' ? <Sun className="w-5 h-5" /> : <Moon className="w-5 h-5" />}
          </button>
          
          {/* Bluetooth durumu */}
          <button
            onClick={handleConnect}
            disabled={isConnecting}
            className={cn(
              "flex items-center gap-2 px-3 py-2 rounded-lg transition-all",
              isConnected 
                ? "bg-green-500/20 text-green-500" 
                : "bg-muted text-muted-foreground hover:bg-muted/80"
            )}
          >
            {isConnecting ? (
              <RefreshCw className="w-5 h-5 animate-spin" />
            ) : isConnected ? (
              <Bluetooth className="w-5 h-5" />
            ) : (
              <BluetoothOff className="w-5 h-5" />
            )}
            <span className="text-sm font-medium hidden sm:block">
              {isConnecting ? 'Bağlanıyor...' : isConnected ? 'Bağlı' : 'Bağlan'}
            </span>
          </button>
          
          {/* Ayarlar */}
          <button
            onClick={() => navigate('/settings')}
            className="p-2 rounded-lg bg-muted text-muted-foreground hover:bg-muted/80 transition-all"
          >
            <Settings className="w-5 h-5" />
          </button>
        </div>
      </header>

      {/* Ana içerik */}
      <div className="flex-1 flex flex-col lg:flex-row overflow-hidden">
        {/* Sol panel - İçerik listesi */}
        <div className="flex-1 flex flex-col min-h-0 border-r">
          {/* Liste başlığı */}
          <div className="flex items-center justify-between px-4 py-3 bg-muted/50 border-b">
            <h2 className="text-sm font-semibold text-foreground">İçerik Listesi</h2>
            <div className="flex items-center gap-2">
              {/* Mobil önizleme toggle */}
              <button
                onClick={() => setShowMobilePreview(!showMobilePreview)}
                className="lg:hidden p-2 rounded-lg bg-muted text-muted-foreground"
              >
                {showMobilePreview ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
              </button>
              {state.jobs.length > 0 && (
                <button
                  onClick={handleClearAll}
                  className="text-xs text-destructive hover:text-destructive/80 flex items-center gap-1"
                >
                  <Trash2 className="w-3 h-3" />
                  <span className="hidden sm:inline">Tümünü Sil</span>
                </button>
              )}
            </div>
          </div>

          {/* İçerik listesi */}
          <div className="flex-1 overflow-y-auto p-4 space-y-2">
            {state.jobs.length === 0 ? (
              <div className="flex flex-col items-center justify-center h-full text-muted-foreground">
                <div className="w-20 h-20 bg-muted rounded-2xl flex items-center justify-center mb-4">
                  <Plus className="w-10 h-10" />
                </div>
                <p className="text-lg font-medium mb-2">Henüz içerik yok</p>
                <p className="text-sm text-muted-foreground mb-4">Yazdırmak için içerik ekleyin</p>
                <Button
                  onClick={() => navigate('/add')}
                  className="bg-red-500 hover:bg-red-600"
                >
                  <Plus className="w-4 h-4 mr-2" />
                  İçerik Ekle
                </Button>
              </div>
            ) : (
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                {state.jobs.map((job, index) => {
                  const Icon = jobTypeIcons[job.type] || Type;
                  return (
                    <div
                      key={job.id}
                      draggable
                      onDragStart={(e) => handleDragStart(e, job.id)}
                      onDragOver={(e) => handleDragOver(e, job.id)}
                      onDragEnd={handleDragEnd}
                      onClick={() => handleEdit(job)}
                      className={cn(
                        "group flex items-center gap-3 p-3 rounded-xl bg-card border hover:border-primary/50 hover:bg-muted/50 transition-all cursor-pointer",
                        draggedItem === job.id && "opacity-50"
                      )}
                    >
                      {/* Sürükleme tutacağı */}
                      <div className="text-muted-foreground group-hover:text-foreground">
                        <GripVertical className="w-5 h-5" />
                      </div>

                      {/* İkon */}
                      <div className="w-10 h-10 bg-muted rounded-lg flex items-center justify-center">
                        <Icon className="w-5 h-5 text-muted-foreground" />
                      </div>

                      {/* İçerik bilgisi */}
                      <div className="flex-1 min-w-0">
                        <div className="flex items-center gap-2">
                          <span className="text-sm font-medium text-foreground truncate">
                            {job.name}
                          </span>
                          <span className="text-xs px-2 py-0.5 bg-muted rounded text-muted-foreground">
                            {jobTypeNames[job.type]}
                          </span>
                        </div>
                        <p className="text-xs text-muted-foreground">
                          {formatDate(job.updatedAt)}
                        </p>
                      </div>

                      {/* Sıra numarası */}
                      <div className="w-6 h-6 bg-muted rounded-full flex items-center justify-center text-xs font-medium text-muted-foreground">
                        {index + 1}
                      </div>

                      {/* Sil butonu */}
                      <button
                        onClick={(e) => handleDelete(job.id, e)}
                        className="p-2 rounded-lg text-muted-foreground hover:text-destructive hover:bg-destructive/10 transition-all opacity-0 group-hover:opacity-100"
                      >
                        <Trash2 className="w-4 h-4" />
                      </button>

                      {/* Düzenle ikonu */}
                      <ChevronRight className="w-4 h-4 text-muted-foreground" />
                    </div>
                  );
                })}
              </div>
            )}
          </div>

          {/* Alt butonlar */}
          <div className="p-4 border-t bg-muted/50">
            <div className="flex gap-2">
              <Button
                onClick={() => navigate('/add')}
                variant="outline"
                className="flex-1"
              >
                <Plus className="w-4 h-4 mr-2" />
                Ekle
              </Button>
              <Button
                onClick={handlePrint}
                disabled={state.jobs.length === 0 || isPrinting || !isConnected}
                className="flex-[2] bg-red-500 hover:bg-red-600 disabled:opacity-50"
              >
                {isPrinting ? (
                  <>
                    <RefreshCw className="w-4 h-4 mr-2 animate-spin" />
                    Yazdırılıyor... {bleProgress}%
                  </>
                ) : (
                  <>
                    <Play className="w-4 h-4 mr-2" />
                    Yazdır
                  </>
                )}
              </Button>
            </div>
          </div>
        </div>

        {/* Sağ panel - Önizleme (Desktop + Mobile) */}
        <div 
          ref={previewContainerRef}
          className={cn(
            "hidden lg:flex flex-col w-[400px] bg-muted/30",
            showMobilePreview && "!flex fixed inset-0 z-50 bg-background"
          )}
        >
          {/* Header */}
          <div className="flex items-center justify-between px-4 py-3 bg-card border-b">
            <h2 className="text-sm font-semibold text-foreground">Önizleme</h2>
            <div className="flex items-center gap-2">
              {isGeneratingPreview && (
                <span className="text-xs text-muted-foreground flex items-center gap-1">
                  <RefreshCw className="w-3 h-3 animate-spin" />
                  <span className="hidden sm:inline">Güncelleniyor...</span>
                </span>
              )}
              {showMobilePreview && (
                <Button variant="ghost" size="sm" onClick={() => setShowMobilePreview(false)}>
                  Kapat
                </Button>
              )}
            </div>
          </div>

          {/* Preview Content */}
          <div className="flex-1 overflow-auto p-4 flex justify-center items-start bg-muted/20">
            {previewCanvas ? (
              <div className="w-full max-w-md">
                {/* Kağıt görünümü */}
                <div 
                  className="bg-white shadow-2xl mx-auto rounded-sm overflow-hidden"
                  style={{
                    width: '100%',
                    maxWidth: `${PIXEL_WIDTH[state.printerSettings.paperWidth] / 2}px`,
                  }}
                >
                  <img
                    src={previewCanvas.toDataURL()}
                    alt="Önizleme"
                    className="w-full h-auto"
                    style={{ 
                      imageRendering: 'auto',
                      display: 'block'
                    }}
                  />
                </div>
                
                {/* Bilgi */}
                <div className="mt-4 text-center space-y-1">
                  <p className="text-xs text-muted-foreground">
                    {previewCanvas.height}px yükseklik
                  </p>
                  <p className="text-xs text-muted-foreground">
                    {state.printerSettings.paperWidth}mm kağıt genişliği
                  </p>
                  <p className="text-xs text-muted-foreground">
                    {state.jobs.length} içerik
                  </p>
                </div>
              </div>
            ) : (
              <div className="flex flex-col items-center justify-center h-full text-muted-foreground">
                <AlertCircle className="w-12 h-12 mb-3 opacity-50" />
                <p className="text-sm">Önizleme için içerik ekleyin</p>
                <p className="text-xs mt-2 opacity-70">Alt menüden "Ekle" butonunu kullanın</p>
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
