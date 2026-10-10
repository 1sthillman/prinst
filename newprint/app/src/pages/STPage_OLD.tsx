// ST Page - Real-time Auto Print System with Background Service
import { useState, useEffect, useRef } from 'react';
import { useNavigate } from 'react-router-dom';
import { 
  collection, 
  query, 
  limit,
  onSnapshot,
  doc,
  updateDoc,
  deleteDoc,
  serverTimestamp
} from 'firebase/firestore';
import { db } from '@/lib/firebase';
import { useApp } from '@/context/AppContext';
import { useBluetooth } from '@/hooks/useBluetooth';
import { usePrintRenderer } from '@/hooks/usePrintRenderer';
import { usePrinterService, getStatusLabel, getStatusColor } from '@/hooks/usePrinterService';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { 
  ArrowLeft, Printer, Power, PowerOff, 
  Loader2, CheckCircle2, XCircle, Clock,
  Image as ImageIcon, AlertCircle, RefreshCw, Play, Square, Settings
} from 'lucide-react';
import { cn } from '@/lib/utils';

interface Donation {
  id: string;
  donorName: string;
  amount: number;
  message?: string;
  imageBase64?: string;
  editedImageBase64?: string;
  bannerText?: string;
  status: 'pending' | 'printing' | 'completed' | 'error';
  createdAt: string;
  printedAt?: string;
  errorMessage?: string;
}

const PRINT_QUEUE_DIR = '/storage/emulated/0/PrintQueue';

export default function STPage() {
  const navigate = useNavigate();
  const { state, showToast } = useApp();
  
  // BLUETOOTH CONTEXT - Global bağlantı (fallback için)
  const { 
    isConnected,
    print: printFunction
  } = useBluetooth();
  
  // PRINTER SERVICE - Arka plan yazdırma servisi
  const {
    status: serviceStatus,
    isRunning: serviceRunning,
    isBatteryExempt,
    pairedDevices,
    start: startService,
    stop: stopService,
    fetchPairedDevices,
    requestBatteryExemption
  } = usePrinterService();
  
  // DEBUG: Log connection state
  console.log('🔴 ST PAGE RENDER - isConnected:', isConnected);
  console.log('🔴 ST PAGE - Service Status:', serviceStatus, 'Running:', serviceRunning);
  
  const { renderJobs } = usePrintRenderer();
  
  // State
  const [autoPrintEnabled, setAutoPrintEnabled] = useState(false);
  const [donations, setDonations] = useState<Donation[]>([]);
  const [activeFilter, setActiveFilter] = useState<'all' | 'pending' | 'completed' | 'error'>('all');
  const [printQueue, setPrintQueue] = useState<string[]>([]);
  const [currentlyPrinting, setCurrentlyPrinting] = useState<string | null>(null);
  const [stats, setStats] = useState({
    total: 0,
    pending: 0,
    completed: 0,
    errors: 0
  });
  
  // Printer Service State
  const [selectedDevice, setSelectedDevice] = useState<string | null>(null);
  const [showDeviceSelector, setShowDeviceSelector] = useState(false);
  const [isLoadingDevices, setIsLoadingDevices] = useState(false);
  
  // Compute filtered donations directly (no separate state)
  const filteredDonations = activeFilter === 'all' 
    ? donations 
    : donations.filter(d => d.status === activeFilter);
  
  // Refs
  const isPrintingRef = useRef(false);
  const unsubscribeRef = useRef<(() => void) | null>(null);

  // Load settings from localStorage
  useEffect(() => {
    const savedAutoPrint = localStorage.getItem('stAutoPrintEnabled');
    if (savedAutoPrint) {
      setAutoPrintEnabled(savedAutoPrint === 'true');
    }
    
    const savedDevice = localStorage.getItem('stSelectedDevice');
    if (savedDevice) {
      setSelectedDevice(savedDevice);
    }
  }, []);
  
  // Load paired devices on mount
  useEffect(() => {
    loadDevices();
  }, []);
  
  const loadDevices = async () => {
    setIsLoadingDevices(true);
    try {
      await fetchPairedDevices();
    } finally {
      setIsLoadingDevices(false);
    }
  };
  
  // Toggle background service
  const toggleBackgroundService = async () => {
    if (serviceRunning) {
      await stopService();
      showToast('info', 'Arka plan servisi durduruldu');
    } else {
      if (!selectedDevice) {
        showToast('warning', 'Lütfen önce bir yazıcı seçin');
        setShowDeviceSelector(true);
        return;
      }
      
      try {
        await startService(selectedDevice, PRINT_QUEUE_DIR);
        showToast('success', 'Arka plan servisi başlatıldı - Uygulama kapalıyken bile yazdırabilir');
        
        // Battery optimization uyarısı
        if (!isBatteryExempt) {
          setTimeout(() => {
            if (confirm('Arka plan servisinin kesintisiz çalışması için pil optimizasyonu muafiyeti gerekli. Ayarları açmak ister misiniz?')) {
              requestBatteryExemption();
            }
          }, 2000);
        }
      } catch (error) {
        console.error('Service start error:', error);
        showToast('error', 'Servis başlatılamadı');
      }
    }
  };

  // Real-time listener for new donations
  useEffect(() => {
    console.log('=== ST PAGE: Setting up Firebase listener ===');
    console.log('Firebase db:', db);
    
    // SIMPLE QUERY - No orderBy to avoid index issues
    const q = query(
      collection(db, 'donations'),
      limit(50)
    );
    
    console.log('Query created (no orderBy)');
    
    const unsubscribe = onSnapshot(q, 
      (snapshot) => {
        console.log(`✅ Firebase snapshot received: ${snapshot.docs.length} documents`);
        
        if (snapshot.empty) {
          console.warn('⚠️ Snapshot is EMPTY - no donations in Firebase');
          setDonations([]);
          setStats({ total: 0, pending: 0, completed: 0, errors: 0 });
          return;
        }
        
        const donationsData: Donation[] = [];
        const newPendingIds: string[] = [];
        
        snapshot.forEach((doc) => {
          const data = doc.data();
          console.log(`📄 Document ${doc.id}:`, {
            donorName: data.donorName,
            amount: data.amount,
            status: data.status,
            hasImage: !!data.imageBase64 || !!data.editedImageBase64
          });
          
          const donation: Donation = {
            id: doc.id,
            donorName: data.donorName || 'Anonim',
            amount: data.amount || 0,
            message: data.message,
            imageBase64: data.imageBase64,
            editedImageBase64: data.editedImageBase64,
            bannerText: data.bannerText,
            status: data.status || 'pending',
            createdAt: data.createdAt || new Date().toISOString(),
            printedAt: data.printedAt,
            errorMessage: data.errorMessage
          };
          
          donationsData.push(donation);
          
          // Pending: editedImageBase64 veya imageBase64 veya bannerText olmalı
          if (donation.status === 'pending' && (donation.editedImageBase64 || donation.imageBase64 || donation.bannerText)) {
            newPendingIds.push(donation.id);
          }
        });
        
        // Sort by createdAt manually
        donationsData.sort((a, b) => {
          return new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime();
        });
        
        console.log('✅ Total donations:', donationsData.length);
        console.log('✅ Pending with images:', newPendingIds.length);
        console.log('📦 ALL DONATIONS:', donationsData);
        console.log('📦 SAMPLE DONATION:', donationsData[0]);
        
        setDonations(donationsData);
        
        // Update queue with new pending donations
        setPrintQueue(prev => {
          const combined = [...prev, ...newPendingIds];
          return Array.from(new Set(combined));
        });
        
        // Calculate stats
        const stats = {
          total: donationsData.length,
          pending: donationsData.filter(d => d.status === 'pending').length,
          completed: donationsData.filter(d => d.status === 'completed').length,
          errors: donationsData.filter(d => d.status === 'error').length
        };
        setStats(stats);
        
        console.log('Stats:', stats);
        console.log('Print queue:', newPendingIds.length, 'new items');
        console.log('=== ST PAGE: Listener setup complete ===');
      }, 
    (error) => {
      console.error('❌ FIREBASE ERROR:', error);
      console.error('Error code:', error.code);
      console.error('Error message:', error.message);
      console.error('Error stack:', error.stack);
      
      // Show user-friendly error
      let errorMsg = 'Firebase bağlantı hatası';
      if (error.code === 'permission-denied') {
        errorMsg = 'Firebase izin hatası - Firestore rules kontrol et';
      } else if (error.code === 'unavailable') {
        errorMsg = 'Firebase bağlantısı yok - İnternet kontrol et';
      } else if (error.message.includes('index')) {
        errorMsg = 'Firebase index hatası - Index oluştur';
      }
      
      showToast('error', errorMsg);
      setDonations([]);
      setStats({ total: 0, pending: 0, completed: 0, errors: 0 });
    });
    
    unsubscribeRef.current = unsubscribe;
    
    return () => {
      console.log('=== ST PAGE: Cleaning up Firebase listener ===');
      if (unsubscribeRef.current) {
        unsubscribeRef.current();
      }
    };
  }, [showToast]);

  // Auto-print processor
  useEffect(() => {
    if (!autoPrintEnabled || !isConnected) {
      console.log('Auto-print disabled or not connected');
      return;
    }
    
    if (isPrintingRef.current) {
      console.log('Already printing, skipping');
      return;
    }
    
    if (printQueue.length === 0) {
      console.log('Print queue empty');
      return;
    }
    
    const processPrintQueue = async () => {
      const donationId = printQueue[0];
      const donation = donations.find(d => d.id === donationId);
      
      if (!donation || !donation.imageBase64) {
        console.log('Donation not found or no image, removing from queue');
        setPrintQueue(prev => prev.slice(1));
        return;
      }
      
      console.log(`=== AUTO-PRINTING: ${donation.donorName} (${donation.amount} ₺) ===`);
      
      isPrintingRef.current = true;
      setCurrentlyPrinting(donationId);
      
      try {
        // Update status to printing
        await updateDoc(doc(db, 'donations', donationId), {
          status: 'printing',
          updatedAt: serverTimestamp()
        });
        
        // Print the image
        await printDonation(donation);
        
        // Update status to completed
        await updateDoc(doc(db, 'donations', donationId), {
          status: 'completed',
          printedAt: new Date().toISOString(),
          updatedAt: serverTimestamp()
        });
        
        console.log('✓ Print completed');
        showToast('success', `${donation.donorName} bağışı yazdırıldı`);
        
      } catch (error) {
        console.error('✗ Print error:', error);
        const errorMsg = error instanceof Error ? error.message : 'Bilinmeyen hata';
        
        // Update status to error
        await updateDoc(doc(db, 'donations', donationId), {
          status: 'error',
          errorMessage: errorMsg,
          updatedAt: serverTimestamp()
        });
        
        showToast('error', `Yazdırma hatası: ${errorMsg}`);
      } finally {
        isPrintingRef.current = false;
        setCurrentlyPrinting(null);
        
        // Remove from queue
        setPrintQueue(prev => prev.slice(1));
      }
    };
    
    processPrintQueue();
  }, [autoPrintEnabled, isConnected, printQueue, donations, showToast]);

  // Print donation function
  const printDonation = async (donation: Donation) => {
    console.log('🖨️ printDonation called for:', donation.donorName);
    
    // Öncelik: editedImageBase64 > imageBase64 > bannerText
    const imageData = donation.editedImageBase64 || donation.imageBase64;
    const hasBanner = donation.bannerText && donation.bannerText.trim();
    
    console.log('🖨️ editedImageBase64 exists:', !!donation.editedImageBase64);
    console.log('🖨️ imageBase64 exists:', !!donation.imageBase64);
    console.log('🖨️ bannerText exists:', !!hasBanner);
    console.log('🖨️ Using imageData:', !!imageData);
    
    if (!imageData && !hasBanner) {
      throw new Error('Görsel veya pankart bulunamadı');
    }
    
    console.log('Creating print jobs for donation...');
    
    // Eğer pankart varsa, HER HARFİ AYRI RENDER ve AYRI YAZDIR
    if (hasBanner && donation.bannerText) {
      const letters = donation.bannerText.split('');
      
      console.log(`📝 Banner text: "${donation.bannerText}" (${letters.length} letters)`);
      
      for (let index = 0; index < letters.length; index++) {
        const letter = letters[index];
        const letterJob = [{
          id: `donation-banner-${donation.id}-letter-${index}`,
          type: 'banner' as const,
          name: `Pankart Harf ${index + 1}`,
          text: letter,
          fontSize: 100,  // KÜÇÜK YAZI - yazıcı buffer'ına sığsın (100 satır limit)
          align: 'center',
          bold: true,
          border: false,
          direction: 'btt',  // TERS DEĞİL - bottom to top
          marginTop: 0,  // HİÇ BOŞLUK YOK
          marginBottom: 0,  // HİÇ BOŞLUK YOK
          createdAt: Date.now(),
          updatedAt: Date.now(),
          order: 0
        }];
        
        console.log(`🔤 Rendering letter ${index + 1}/${letters.length}: "${letter}"`);
        
        // Her harfi ayrı render et
        const { imageData: letterBytes, height: letterHeight } = await renderJobs(letterJob, state.printerSettings.paperWidth);
        
        console.log(`  Letter "${letter}": ${letterHeight}px, ${letterBytes.length} bytes`);
        
        // Son harf mi kontrol et
        const isLastLetter = index === letters.length - 1;
        
        // Her harfi ayrı yazdır - Son harf dışında FEED atla
        const success = await printFunction(letterBytes, letterHeight, state.printerSettings, !isLastLetter);
        if (!success) {
          throw new Error(`Harf "${letter}" yazdırılamadı`);
        }
        
        console.log(`  ✅ Letter "${letter}" printed successfully (skipFeed=${!isLastLetter})`);
        
        // HARFLER ARASI BEKLEME - Yazıcı tamamen bitirsin
        const waitTime = 6000;  // 6 saniye bekle - daha hızlı
        
        console.log(`  ⏳ Waiting ${waitTime}ms for printer to finish letter "${letter}"`);
        await new Promise(r => setTimeout(r, waitTime));
      }
      
      console.log(`✅ All ${letters.length} letters printed successfully`);
      return; // Harfler yazdırıldı, fonksiyondan çık
    }
    
    // Sadece görsel varsa (pankart yoksa)
    const printJobs = [];
    if (imageData) {
      printJobs.push({
        id: `donation-image-${donation.id}`,
        type: 'image' as const,
        name: 'Bağış Görseli',
        imageData: imageData,
        dither: 'steinberg',
        threshold: 128,
        marginTop: 0,  // 0mm boşluk
        marginBottom: 30,
        createdAt: Date.now(),
        updatedAt: Date.now(),
        order: 0
      });
    }
    
    // Render
    const { imageData: printBytes, height: canvasHeight } = await renderJobs(printJobs, state.printerSettings.paperWidth);
    const paperWidthPx = state.printerSettings.paperWidth === 58 ? 384 : 576;
    const bytesPerRow = Math.ceil(paperWidthPx / 8);
    const rowCount = canvasHeight; // DOĞRU: Canvas yüksekliğini kullan!
    
    console.log(`📏 Canvas height: ${canvasHeight}px`);
    console.log(`📦 Printer data: ${printBytes.length} bytes`);
    console.log(`📄 Row count: ${rowCount} rows`);
    console.log(`🧮 Expected bytes: ${rowCount * bytesPerRow} (actual: ${printBytes.length})`);
    
    // Print
    const success = await printFunction(printBytes, rowCount, state.printerSettings);
    if (!success) {
      throw new Error('Yazdırma başarısız');
    }
  };

  // Delete donation
  const handleDeleteDonation = async (donationId: string) => {
    if (!confirm('Bu bağışı silmek istediğinize emin misiniz?')) {
      return;
    }
    
    try {
      // Firebase'den tamamen sil
      await deleteDoc(doc(db, 'donations', donationId));
      
      showToast('success', 'Bağış silindi');
    } catch (error) {
      console.error('Delete error:', error);
      showToast('error', 'Silme hatası');
    }
  };

  // View image
  const [viewingImage, setViewingImage] = useState<string | null>(null);

  // Manual print
  const handleManualPrint = async (donation: Donation) => {
    if (!isConnected) {
      showToast('warning', 'Lütfen önce yazıcıya bağlanın');
      navigate('/settings');
      return;
    }
    
    const hasContent = donation.editedImageBase64 || donation.imageBase64 || donation.bannerText;
    if (!hasContent) {
      showToast('error', 'Görsel veya pankart bulunamadı');
      return;
    }
    
    try {
      setCurrentlyPrinting(donation.id);
      
      await updateDoc(doc(db, 'donations', donation.id), {
        status: 'printing',
        updatedAt: serverTimestamp()
      });
      
      await printDonation(donation);
      
      await updateDoc(doc(db, 'donations', donation.id), {
        status: 'completed',
        printedAt: new Date().toISOString(),
        updatedAt: serverTimestamp()
      });
      
      showToast('success', 'Yazdırma tamamlandı');
      
    } catch (error) {
      console.error('Print error:', error);
      const errorMsg = error instanceof Error ? error.message : 'Bilinmeyen hata';
      
      await updateDoc(doc(db, 'donations', donation.id), {
        status: 'error',
        errorMessage: errorMsg,
        updatedAt: serverTimestamp()
      });
      
      showToast('error', `Yazdırma hatası: ${errorMsg}`);
    } finally {
      setCurrentlyPrinting(null);
    }
  };

  // Toggle auto-print
  const toggleAutoPrint = () => {
    const newValue = !autoPrintEnabled;
    setAutoPrintEnabled(newValue);
    localStorage.setItem('stAutoPrintEnabled', String(newValue));
    
    if (newValue) {
      showToast('success', 'Otomatik yazdırma aktif');
    } else {
      showToast('info', 'Otomatik yazdırma kapalı');
    }
  };

  // Get status icon
  const getStatusIcon = (status: string) => {
    switch (status) {
      case 'completed':
        return <CheckCircle2 className="w-4 h-4 text-green-500" />;
      case 'printing':
        return <Loader2 className="w-4 h-4 text-blue-500 animate-spin" />;
      case 'error':
        return <XCircle className="w-4 h-4 text-red-500" />;
      default:
        return <Clock className="w-4 h-4 text-orange-500" />;
    }
  };

  // Get status text
  const getStatusText = (status: string) => {
    switch (status) {
      case 'completed':
        return 'Yazdırıldı';
      case 'printing':
        return 'Yazdırılıyor';
      case 'error':
        return 'Hata';
      default:
        return 'Bekliyor';
    }
  };

  // DEBUG: Log render state
  console.log('🎨 RENDER - donations:', donations.length, 'filteredDonations:', filteredDonations.length, 'activeFilter:', activeFilter);

  return (
    <div className="min-h-screen bg-background pb-20">
      {/* Header */}
      <header className="sticky top-0 z-10 bg-background/95 backdrop-blur border-b">
        <div className="p-4 flex items-center justify-between">
          <div className="flex items-center gap-3">
            <button
              onClick={() => navigate('/')}
              className="p-2 rounded-lg hover:bg-muted transition-colors"
            >
              <ArrowLeft className="w-5 h-5" />
            </button>
            <div>
              <h1 className="text-xl font-bold">ST Otomatik Yazdırma</h1>
              <p className="text-xs text-muted-foreground">
                Gerçek Zamanlı Firebase Entegrasyonu
              </p>
            </div>
          </div>
          
          {/* Auto-print toggle */}
          <button
            onClick={toggleAutoPrint}
            className={cn(
              "p-3 rounded-lg transition-all",
              autoPrintEnabled 
                ? "bg-green-500 text-white shadow-lg shadow-green-500/20" 
                : "bg-muted text-muted-foreground"
            )}
          >
            {autoPrintEnabled ? (
              <Power className="w-5 h-5" />
            ) : (
              <PowerOff className="w-5 h-5" />
            )}
          </button>
        </div>
      </header>

      <main className="p-4 space-y-6">
        {/* Background Service Status */}
        <Card className={cn(
          "border-2",
          serviceRunning && "border-blue-500 bg-blue-500/5"
        )}>
          <CardContent className="p-4">
            <div className="flex items-center justify-between mb-3">
              <div>
                <p className="font-medium flex items-center gap-2">
                  <span className={cn(
                    "w-2 h-2 rounded-full",
                    serviceRunning ? "bg-blue-500 animate-pulse" : "bg-gray-400"
                  )} />
                  Arka Plan Servisi
                </p>
                <p className="text-sm text-muted-foreground">
                  {serviceRunning 
                    ? 'Uygulama kapalıyken bile yazdırabilir' 
                    : 'Servis kapalı - Sadece uygulama açıkken yazdırır'}
                </p>
              </div>
              <button
                onClick={toggleBackgroundService}
                disabled={!selectedDevice && !serviceRunning}
                className={cn(
                  "p-2 rounded-lg transition-all",
                  serviceRunning 
                    ? "bg-red-500 text-white hover:bg-red-600" 
                    : "bg-blue-500 text-white hover:bg-blue-600",
                  !selectedDevice && !serviceRunning && "opacity-50 cursor-not-allowed"
                )}
              >
                {serviceRunning ? (
                  <Square className="w-5 h-5" />
                ) : (
                  <Play className="w-5 h-5" />
                )}
              </button>
            </div>
            
            {serviceRunning && (
              <div className="pt-3 border-t">
                <p className="text-sm" style={{ color: getStatusColor(serviceStatus) }}>
                  {getStatusLabel(serviceStatus)}
                </p>
                {selectedDevice && (
                  <p className="text-xs text-muted-foreground mt-1">
                    Cihaz: {pairedDevices.find(d => d.address === selectedDevice)?.name || selectedDevice}
                  </p>
                )}
              </div>
            )}
            
            {!serviceRunning && (
              <div className="pt-3 border-t">
                <div className="flex items-center justify-between">
                  <p className="text-sm text-muted-foreground">
                    {selectedDevice 
                      ? `Seçili: ${pairedDevices.find(d => d.address === selectedDevice)?.name || 'Bilinmeyen'}` 
                      : 'Yazıcı seçilmedi'}
                  </p>
                  <button
                    onClick={() => setShowDeviceSelector(!showDeviceSelector)}
                    className="text-sm text-blue-500 hover:text-blue-600 flex items-center gap-1"
                  >
                    <Settings className="w-4 h-4" />
                    {showDeviceSelector ? 'Gizle' : 'Seç'}
                  </button>
                </div>
                
                {showDeviceSelector && (
                  <div className="mt-3 space-y-2">
                    <div className="flex items-center justify-between mb-2">
                      <p className="text-sm font-medium">Eşleştirilmiş Cihazlar</p>
                      <button
                        onClick={loadDevices}
                        disabled={isLoadingDevices}
                        className="text-sm text-blue-500 hover:text-blue-600"
                      >
                        {isLoadingDevices ? (
                          <Loader2 className="w-4 h-4 animate-spin" />
                        ) : (
                          <RefreshCw className="w-4 h-4" />
                        )}
                      </button>
                    </div>
                    
                    {pairedDevices.length === 0 ? (
                      <p className="text-sm text-muted-foreground text-center py-2">
                        Eşleştirilmiş cihaz bulunamadı
                      </p>
                    ) : (
                      <div className="space-y-1">
                        {pairedDevices.map((device) => (
                          <button
                            key={device.address}
                            onClick={() => {
                              setSelectedDevice(device.address);
                              localStorage.setItem('stSelectedDevice', device.address);
                              showToast('success', `${device.name} seçildi`);
                            }}
                            className={cn(
                              "w-full p-2 rounded-lg text-left transition-all",
                              selectedDevice === device.address
                                ? "bg-blue-500 text-white"
                                : "bg-muted hover:bg-muted/80"
                            )}
                          >
                            <p className="text-sm font-medium">{device.name}</p>
                            <p className="text-xs opacity-70">{device.address}</p>
                          </button>
                        ))}
                      </div>
                    )}
                  </div>
                )}
              </div>
            )}
          </CardContent>
        </Card>

        {/* Connection Status */}
        {!isConnected && !serviceRunning && (
          <Card className="border-orange-500/50 bg-orange-500/10">
            <CardContent className="p-4">
              <div className="flex items-center gap-3">
                <AlertCircle className="w-5 h-5 text-orange-500" />
                <div>
                  <p className="font-medium text-orange-700 dark:text-orange-400">
                    Yazıcı Bağlı Değil
                  </p>
                  <p className="text-sm text-orange-600 dark:text-orange-500">
                    Arka plan servisi veya direkt bağlantı gerekli
                  </p>
                </div>
                <Button
                  size="sm"
                  onClick={() => navigate('/settings')}
                  className="ml-auto"
                >
                  Bağlan
                </Button>
              </div>
            </CardContent>
          </Card>
        )}

        {/* Stats */}
        <div className="grid grid-cols-4 gap-3">
          <Card 
            className={cn(
              "cursor-pointer transition-all",
              activeFilter === 'all' && "ring-2 ring-primary"
            )}
            onClick={() => setActiveFilter('all')}
          >
            <CardContent className="p-3 text-center">
              <p className="text-2xl font-bold">{stats.total}</p>
              <p className="text-xs text-muted-foreground">Toplam</p>
            </CardContent>
          </Card>
          <Card 
            className={cn(
              "cursor-pointer transition-all",
              activeFilter === 'pending' && "ring-2 ring-orange-500"
            )}
            onClick={() => setActiveFilter('pending')}
          >
            <CardContent className="p-3 text-center">
              <p className="text-2xl font-bold text-orange-500">{stats.pending}</p>
              <p className="text-xs text-muted-foreground">Bekleyen</p>
            </CardContent>
          </Card>
          <Card 
            className={cn(
              "cursor-pointer transition-all",
              activeFilter === 'completed' && "ring-2 ring-green-500"
            )}
            onClick={() => setActiveFilter('completed')}
          >
            <CardContent className="p-3 text-center">
              <p className="text-2xl font-bold text-green-500">{stats.completed}</p>
              <p className="text-xs text-muted-foreground">Tamamlanan</p>
            </CardContent>
          </Card>
          <Card 
            className={cn(
              "cursor-pointer transition-all",
              activeFilter === 'error' && "ring-2 ring-red-500"
            )}
            onClick={() => setActiveFilter('error')}
          >
            <CardContent className="p-3 text-center">
              <p className="text-2xl font-bold text-red-500">{stats.errors}</p>
              <p className="text-xs text-muted-foreground">Hata</p>
            </CardContent>
          </Card>
        </div>

        {/* Auto-print Status */}
        <Card className={cn(
          "border-2",
          autoPrintEnabled && isConnected && "border-green-500 bg-green-500/5",
          autoPrintEnabled && !isConnected && "border-orange-500 bg-orange-500/5",
          !autoPrintEnabled && "border-muted"
        )}>
          <CardContent className="p-4">
            <div className="flex items-center justify-between">
              <div>
                <p className="font-medium">Otomatik Yazdırma</p>
                <p className="text-sm text-muted-foreground">
                  {autoPrintEnabled && isConnected && 'Aktif - Yeni bağışlar otomatik yazdırılıyor'}
                  {autoPrintEnabled && !isConnected && 'Bekliyor - Yazıcı bağlantısı gerekli'}
                  {!autoPrintEnabled && 'Kapalı - Manuel yazdırma modu'}
                </p>
              </div>
              <div className={cn(
                "w-3 h-3 rounded-full",
                autoPrintEnabled && isConnected && "bg-green-500 animate-pulse",
                autoPrintEnabled && !isConnected && "bg-orange-500",
                !autoPrintEnabled && "bg-gray-400"
              )} />
            </div>
            
            {printQueue.length > 0 && (
              <div className="mt-3 pt-3 border-t">
                <p className="text-sm text-muted-foreground">
                  Kuyrukta {printQueue.length} bağış bekliyor
                </p>
              </div>
            )}
          </CardContent>
        </Card>

        {/* Donations List */}
        <Card>
          <CardHeader>
            <CardTitle>
              Bağışlar
              {activeFilter !== 'all' && (
                <span className="ml-2 text-sm font-normal text-muted-foreground">
                  ({activeFilter === 'pending' && 'Bekleyen'}
                  {activeFilter === 'completed' && 'Tamamlanan'}
                  {activeFilter === 'error' && 'Hatalı'})
                </span>
              )}
            </CardTitle>
          </CardHeader>
          <CardContent>
            {filteredDonations.length === 0 ? (
              <div className="text-center py-8 text-muted-foreground">
                <p>
                  {activeFilter === 'all' && 'Henüz bağış yok'}
                  {activeFilter === 'pending' && 'Bekleyen bağış yok'}
                  {activeFilter === 'completed' && 'Tamamlanan bağış yok'}
                  {activeFilter === 'error' && 'Hatalı bağış yok'}
                </p>
                <p className="text-xs mt-2">
                  Firebase'den {donations.length} bağış alındı
                </p>
              </div>
            ) : (
              <div className="space-y-3">
                {filteredDonations.map((donation) => (
                  <div
                    key={donation.id}
                    className={cn(
                      "p-4 rounded-lg border transition-all",
                      currentlyPrinting === donation.id && "ring-2 ring-blue-500 bg-blue-500/5",
                      donation.status === 'completed' && "bg-green-500/5 border-green-500/20",
                      donation.status === 'error' && "bg-red-500/5 border-red-500/20"
                    )}
                  >
                    <div className="flex items-start gap-3">
                      {/* Image Preview or Banner */}
                      {(donation.editedImageBase64 || donation.imageBase64) ? (
                        <div 
                          className="w-16 h-16 rounded-lg overflow-hidden bg-muted flex-shrink-0 cursor-pointer hover:ring-2 hover:ring-primary transition-all"
                          onClick={() => setViewingImage(donation.editedImageBase64 || donation.imageBase64!)}
                        >
                          <img
                            src={donation.editedImageBase64 || donation.imageBase64}
                            alt="Bağış görseli"
                            className="w-full h-full object-cover"
                          />
                        </div>
                      ) : donation.bannerText ? (
                        <div className="w-16 h-16 rounded-lg bg-gradient-to-br from-purple-500 to-pink-500 flex items-center justify-center flex-shrink-0">
                          <span className="text-white text-2xl font-bold">T</span>
                        </div>
                      ) : (
                        <div className="w-16 h-16 rounded-lg bg-muted flex items-center justify-center flex-shrink-0">
                          <ImageIcon className="w-6 h-6 text-muted-foreground" />
                        </div>
                      )}
                      
                      {/* Info */}
                      <div className="flex-1 min-w-0">
                        <div className="flex items-start justify-between gap-2 mb-1">
                          <div>
                            <p className="font-medium truncate">{donation.donorName}</p>
                            <p className="text-sm text-muted-foreground">
                              {new Date(donation.createdAt).toLocaleString('tr-TR')}
                            </p>
                          </div>
                          <p className="text-lg font-bold text-green-600 whitespace-nowrap">
                            {donation.amount.toFixed(2)} ₺
                          </p>
                        </div>
                        
                        {donation.message && (
                          <p className="text-sm text-muted-foreground italic mb-2">
                            "{donation.message}"
                          </p>
                        )}
                        
                        {donation.bannerText && (
                          <p className="text-sm font-medium text-purple-600 dark:text-purple-400 mb-2">
                            📢 Pankart: {donation.bannerText}
                          </p>
                        )}
                        
                        <div className="flex items-center justify-between gap-2">
                          <div className="flex items-center gap-2">
                            {getStatusIcon(donation.status)}
                            <span className="text-sm">{getStatusText(donation.status)}</span>
                          </div>
                          
                          <div className="flex items-center gap-2">
                            {/* Manual print button - Görsel veya pankart varsa göster */}
                            {donation.status !== 'printing' && (donation.editedImageBase64 || donation.imageBase64 || donation.bannerText) && (
                              <Button
                                size="sm"
                                variant="outline"
                                onClick={() => handleManualPrint(donation)}
                                disabled={currentlyPrinting !== null || !isConnected}
                              >
                                <Printer className="w-4 h-4 mr-1" />
                                Yazdır
                              </Button>
                            )}
                            
                            {/* Delete button */}
                            <Button
                              size="sm"
                              variant="outline"
                              className="text-red-500 hover:bg-red-500 hover:text-white"
                              onClick={() => handleDeleteDonation(donation.id!)}
                            >
                              <XCircle className="w-4 h-4" />
                            </Button>
                          </div>
                        </div>
                        
                        {donation.errorMessage && (
                          <p className="text-xs text-red-500 mt-2">
                            Hata: {donation.errorMessage}
                          </p>
                        )}
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </CardContent>
        </Card>
      </main>
      
      {/* Image Viewer Modal */}
      {viewingImage && (
        <div 
          className="fixed inset-0 z-50 bg-black/90 flex items-center justify-center p-4"
          onClick={() => setViewingImage(null)}
        >
          <div className="relative max-w-4xl max-h-[90vh] w-full">
            <button
              onClick={() => setViewingImage(null)}
              className="absolute top-4 right-4 p-2 rounded-full bg-white/10 hover:bg-white/20 transition-colors"
            >
              <XCircle className="w-6 h-6 text-white" />
            </button>
            <img
              src={viewingImage}
              alt="Bağış görseli"
              className="w-full h-full object-contain"
              onClick={(e) => e.stopPropagation()}
            />
          </div>
        </div>
      )}
    </div>
  );
}
