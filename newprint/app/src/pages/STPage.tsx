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
import { db, auth, signInAsGuest } from '@/lib/firebase';
import { onAuthStateChanged } from 'firebase/auth';
import { useApp } from '@/context/AppContext';
import { useBluetooth } from '@/hooks/useBluetooth';
import { usePrintRenderer } from '@/hooks/usePrintRenderer';
import { useFirebaseListener } from '@/hooks/useFirebaseListener';
import { usePowerfulService } from '@/hooks/usePowerfulService';
import { LocalNotifications } from '@capacitor/local-notifications';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { 
  ArrowLeft, Printer, Power, PowerOff, 
  Loader2, CheckCircle2, XCircle, Clock,
  Image as ImageIcon, AlertCircle, Play, Square, Target,
  Bluetooth, BluetoothOff, RefreshCw
} from 'lucide-react';
import { cn } from '@/lib/utils';

interface Donation {
  id: string;
  donorName: string;
  amount: number;
  message?: string;
  missionId?: string;
  missionTitle?: string;  // ✅ Mission Title eklendi
  audioBase64?: string;  // ✅ Ses dosyası (base64)
  audioDuration?: number;  // ✅ Ses süresi (saniye)
  audioPackageId?: string;  // ✅ Ses paketi ID'si
  imageBase64?: string;
  editedImageBase64?: string;
  bannerText?: string;
  isBanner?: boolean;  // ✅ Pankart mı?
  status: 'pending' | 'printing' | 'completed' | 'error';
  createdAt: string;
  printedAt?: string;
  errorMessage?: string;
}

export default function STPage() {
  const navigate = useNavigate();
  const { state, showToast } = useApp();
  
  // BLUETOOTH - ANASAYFA GİBİ GLOBAL BAĞLANTI
  const { 
    isConnected, 
    isConnecting, 
    connect,
    print: printFunction,
    autoConnect
  } = useBluetooth();
  
  // DEBUG: Log connection state
  console.log('🟢 ST PAGE RENDER - isConnected:', isConnected);
  console.log('🟢 ST PAGE - window state:', (window as any).__BLUETOOTH_STATE__);
  
  // FIREBASE LISTENER - Sadece arkaplanda canlı tutar (kullanılmıyor artık)
  const { start: startListener } = useFirebaseListener();
  
  // GÜÇLÜ ARKA PLAN SERVİSİ - Native Firebase ile
  const { isRunning: powerfulServiceRunning, start: startPowerfulService, stop: stopPowerfulService } = usePowerfulService();
  
  const { renderJobs } = usePrintRenderer();
  
  // Auto-connect on mount - ANASAYFA GİBİ
  useEffect(() => {
    console.log('=== ST PAGE AUTO-CONNECT EFFECT ===');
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
  
  // State
  const [autoPrintEnabled, setAutoPrintEnabled] = useState(false);
  const [donations, setDonations] = useState<Donation[]>([]);
  const [activeFilter, setActiveFilter] = useState<'all' | 'pending' | 'completed' | 'error'>('all');
  const [printQueue, setPrintQueue] = useState<string[]>([]);
  const [currentlyPrinting, setCurrentlyPrinting] = useState<string | null>(null);
  const [viewingImage, setViewingImage] = useState<string | null>(null);
  const [playingAudio, setPlayingAudio] = useState<string | null>(null); // ✅ Çalan ses ID'si
  const audioRef = useRef<HTMLAudioElement | null>(null); // ✅ Audio element ref
  const [stats, setStats] = useState({
    total: 0,
    pending: 0,
    completed: 0,
    errors: 0
  });
  
  const abortPrintRef = useRef(false);
  
  const filteredDonations = activeFilter === 'all' 
    ? donations 
    : donations.filter(d => d.status === activeFilter);
  
  const isPrintingRef = useRef(false);
  const unsubscribeRef = useRef<(() => void) | null>(null);

  // ✅ BİLDİRİM FONKSİYONLARI - SES İLE
  const showSuccessNotification = async (donorName: string, amount: number) => {
    try {
      // İzin kontrolü
      const permission = await LocalNotifications.checkPermissions();
      if (permission.display !== 'granted') {
        await LocalNotifications.requestPermissions();
      }
      
      await LocalNotifications.schedule({
        notifications: [
          {
            title: '✅ Yazdırma Başarılı',
            body: `${donorName} - ${amount} ₺ yazdırıldı`,
            id: Date.now(),
            sound: 'default', // ✅ SES
            smallIcon: 'ic_stat_icon_config_sample',
            iconColor: '#00FF00',
            extra: {
              type: 'success'
            }
          }
        ]
      });
      
      console.log('✅ Başarı bildirimi gösterildi (SES ile)');
    } catch (error) {
      console.error('❌ Bildirim hatası:', error);
    }
  };
  
  const showErrorNotification = async (donorName: string, errorMessage: string) => {
    try {
      // İzin kontrolü
      const permission = await LocalNotifications.checkPermissions();
      if (permission.display !== 'granted') {
        await LocalNotifications.requestPermissions();
      }
      
      await LocalNotifications.schedule({
        notifications: [
          {
            title: '❌ Yazdırma Hatası',
            body: `${donorName} - ${errorMessage}`,
            id: Date.now(),
            sound: 'default', // ✅ SES (alarm gibi)
            smallIcon: 'ic_stat_icon_config_sample',
            iconColor: '#FF0000',
            extra: {
              type: 'error'
            }
          }
        ]
      });
      
      console.log('❌ Hata bildirimi gösterildi (SES ile)');
    } catch (error) {
      console.error('❌ Bildirim hatası:', error);
    }
  };

  // ✅ SES ÇALMA FONKSİYONU - YÜKSEK KALİTE
  const playAudio = (audioBase64: string, duration: number) => {
    try {
      console.log('🎵 Ses çalınıyor...', { duration });
      
      // Eğer zaten bir ses çalıyorsa durdur
      if (audioRef.current) {
        audioRef.current.pause();
        audioRef.current = null;
        setPlayingAudio(null);
      }
      
      // Yeni audio element oluştur
      const audio = new Audio(audioBase64);
      audioRef.current = audio;
      
      // ✅ SES KALİTESİ AYARLARI
      audio.preservesPitch = true;  // Pitch koruması (ses tonunu koru)
      audio.volume = 1.0;  // Maksimum ses seviyesi
      
      // ✅ PRELOAD - Sesi tamamen yükle (buffer)
      audio.preload = 'auto';
      
      // Ses bittiğinde temizle
      audio.onended = () => {
        console.log('🎵 Ses tamamlandı');
        audioRef.current = null;
        setPlayingAudio(null);
      };
      
      // Hata durumunda temizle
      audio.onerror = (event: string | Event) => {
        console.error('❌ Ses çalma hatası:', event);
        if (typeof event !== 'string') {
          console.error('Audio error details:', {
            error: (event.target as HTMLAudioElement)?.error,
            networkState: audio.networkState,
            readyState: audio.readyState
          });
        }
        audioRef.current = null;
        setPlayingAudio(null);
        showToast('error', 'Ses çalınamadı');
      };
      
      // ✅ YÜKLEME DURUMU - Ses tamamen yüklendiğinde çal
      audio.oncanplaythrough = () => {
        console.log('✅ Ses tamamen yüklendi, çalınıyor...');
      };
      
      // Sesi çal
      audio.play()
        .then(() => {
          console.log('✅ Ses başlatıldı');
          console.log('📊 Audio bilgileri:', {
            duration: audio.duration,
            volume: audio.volume,
            playbackRate: audio.playbackRate,
            preservesPitch: audio.preservesPitch
          });
          setPlayingAudio(audioBase64);
        })
        .catch((error) => {
          console.error('❌ Ses başlatma hatası:', error);
          showToast('error', 'Ses çalınamadı');
        });
      
    } catch (error) {
      console.error('❌ playAudio hatası:', error);
      showToast('error', 'Ses çalınamadı');
    }
  };

  // Anonymous Auth - ST operatörü için otomatik giriş
  useEffect(() => {
    const unsubscribe = onAuthStateChanged(auth, async (user) => {
      if (!user) {
        console.log('[STPage] 🔐 Kullanıcı yok, anonymous giriş yapılıyor...');
        try {
          const anonUser = await signInAsGuest();
          console.log('[STPage] ✅ Anonymous giriş başarılı:', anonUser.user.uid);
        } catch (error) {
          console.error('[STPage] ❌ Anonymous giriş hatası:', error);
          // Sessizce devam et - silme işlemi rules'da zaten açık
        }
      } else {
        console.log('[STPage] ✅ Kullanıcı mevcut:', user.isAnonymous ? 'Anonymous' : user.email, user.uid);
      }
    });
    
    return () => unsubscribe();
  }, []);

  // Load settings
  useEffect(() => {
    const saved = localStorage.getItem('stAutoPrintEnabled');
    if (saved) setAutoPrintEnabled(saved === 'true');
    
    const savedListener = localStorage.getItem('stListenerEnabled');
    if (savedListener === 'true') {
      startListener().catch(console.error);
    }
  }, [startListener]);

  // Firebase Listener
  useEffect(() => {
    console.log('=== ST PAGE: Firebase listener kuruluyor ===');
    
    const q = query(collection(db, 'donations'), limit(50));
    
    const unsubscribe = onSnapshot(q, 
      (snapshot) => {
        console.log(`✅ Firebase snapshot: ${snapshot.docs.length} belge`);
        
        if (snapshot.empty) {
          setDonations([]);
          setStats({ total: 0, pending: 0, completed: 0, errors: 0 });
          return;
        }
        
        const donationsData: Donation[] = [];
        const newPendingIds: string[] = [];
        
        snapshot.forEach((doc) => {
          const data = doc.data();
          
          const donation: Donation = {
            id: doc.id,
            donorName: data.donorName || 'Anonim',
            amount: data.amount || 0,
            message: data.message,
            missionId: data.missionId,
            missionTitle: data.missionTitle,  // ✅ Mission Title eklendi
            imageBase64: data.imageBase64,
            editedImageBase64: data.editedImageBase64,
            bannerText: data.bannerText,
            status: data.status || 'pending',
            createdAt: data.createdAt || new Date().toISOString(),
            printedAt: data.printedAt,
            errorMessage: data.errorMessage,
            // ✅ SES ALANLARI
            audioBase64: data.audioBase64,
            audioDuration: data.audioDuration,
            audioPackageId: data.audioPackageId,
            isBanner: data.isBanner || false
          };
          
          donationsData.push(donation);
          
          // ✅ SADECE "pending" OLANLAR KUYRUĞA EKLENSİN (manuel yazdırma için)
          if (donation.status === 'pending' && 
              (donation.editedImageBase64 || donation.imageBase64 || donation.bannerText)) {
            newPendingIds.push(donation.id);
          }
          
          // ✅ ARKAPLAN SERVİSİ "printing" YAPTI, REACT YAZDIRACAK
          // Manuel yazdırma "printing" kullanmıyor, sadece arkaplan servisi kullanıyor
          if (donation.status === 'printing' && 
              (donation.editedImageBase64 || donation.imageBase64 || donation.bannerText)) {
            newPendingIds.push(donation.id);
          }
        });
        
        donationsData.sort((a, b) => 
          new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime()
        );
        
        setDonations(donationsData);
        
        setPrintQueue(prev => {
          const combined = [...prev, ...newPendingIds];
          return Array.from(new Set(combined));
        });
        
        setStats({
          total: donationsData.length,
          pending: donationsData.filter(d => d.status === 'pending').length,
          completed: donationsData.filter(d => d.status === 'completed').length,
          errors: donationsData.filter(d => d.status === 'error').length
        });
      }, 
      (error) => {
        console.error('❌ FIREBASE ERROR:', error);
        showToast('error', `Firebase hatası: ${error.message}`);
      }
    );
    
    unsubscribeRef.current = unsubscribe;
    return () => unsubscribe();
  }, [showToast]);

  // Auto-print processor - SAĞLAM KUYRUK SİSTEMİ - ANASAYFA GİBİ GLOBAL BLE
  useEffect(() => {
    // ✅ ARKAPLAN SERVİSİ ÇALIŞIYORSA STPage OTOMATIK YAZDIRMA YAPMASIN
    // Sadece arkaplan servisi yazdırsın (çakışma olmasın)
    if (powerfulServiceRunning) {
      console.log('⏭️ [STPage] Arkaplan servisi çalışıyor, otomatik yazdırma atlanıyor');
      return;
    }
    
    // Otomatik yazdırma kapalıysa veya bağlantı yoksa işlem yapma
    if (!autoPrintEnabled || !isConnected) {
      return;
    }
    
    // Zaten bir yazdırma devam ediyorsa bekle
    if (isPrintingRef.current) {
      return;
    }
    
    // Kuyruk boşsa yapacak bir şey yok
    if (printQueue.length === 0) {
      return;
    }
    
    const processPrintQueue = async () => {
      const donationId = printQueue[0];
      const donation = donations.find(d => d.id === donationId);
      
      if (!donation) {
        console.log('⚠️ Bağış bulunamadı, kuyruktan çıkarılıyor:', donationId);
        setPrintQueue(prev => prev.slice(1));
        return;
      }
      
      // ✅ İLK YAZDIRMADA CİHAZ ADRESİNİ KAYDET
      try {
        const { BluetoothPrefs } = await import('@/plugins/BluetoothPrefs');
        const { address } = await BluetoothPrefs.getDeviceAddress();
        
        if (!address) {
          const deviceId = (window as any).__BLUETOOTH_STATE__?.deviceId;
          if (deviceId) {
            await BluetoothPrefs.saveDeviceAddress({ address: deviceId });
            console.log('✅ [AUTO-PRINT] Cihaz adresi kaydedildi:', deviceId);
          }
        }
      } catch (e) {
        console.error('[AUTO-PRINT] Cihaz adresi kaydetme hatası:', e);
      }
      
      console.log(`\n━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━`);
      console.log(`🖨️  YAZDIRMA BAŞLIYOR`);
      console.log(`━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━`);
      console.log(`👤 Bağışçı: ${donation.donorName}`);
      console.log(`💰 Miktar: ${donation.amount} ₺`);
      console.log(`📋 Kuyrukta kalan: ${printQueue.length - 1}`);
      console.log(`━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n`);
      
      // Flag'leri set et
      isPrintingRef.current = true;
      abortPrintRef.current = false;
      setCurrentlyPrinting(donationId);
      
      try {
        // ADIM 1: Status'u "printing" yap
        console.log('📝 [1/5] Status güncelleniyor: printing');
        await updateDoc(doc(db, 'donations', donationId), {
          status: 'printing',
          updatedAt: serverTimestamp()
        });
        
        // ADIM 2: YAZDIRMA
        console.log('🖨️  [2/5] Yazdırma başlıyor...');
        await printDonation(donation);
        
        // ADIM 3: Abort kontrolü
        if (abortPrintRef.current) {
          console.log('🛑 [3/5] Kullanıcı tarafından durduruldu');
          // Status zaten pending'e çevrildi, sadece throw et
          throw new Error('Durduruldu');
        }
        console.log('✅ [3/5] Yazdırma tamamlandı');
        
        // ADIM 4: Yazıcının işini bitirmesi için bekle
        console.log('⏳ [4/5] Yazıcı bekleniyor (5 saniye)...');
        await new Promise(r => setTimeout(r, 5000));
        
        // ADIM 5: Status'u "completed" yap
        console.log('📝 [5/5] Status güncelleniyor: completed');
        await updateDoc(doc(db, 'donations', donationId), {
          status: 'completed',
          printedAt: new Date().toISOString(),
          updatedAt: serverTimestamp()
        });
        
        console.log('✅ YAZDIRMA TAMAMLANDI\n');
        showToast('success', `${donation.donorName} yazdırıldı`);
        
        // ✅ BAŞARI BİLDİRİMİ - SES İLE
        await showSuccessNotification(donation.donorName, donation.amount);
        
      } catch (error) {
        console.error('❌ YAZDIRMA HATASI:', error);
        const errorMsg = error instanceof Error ? error.message : 'Bilinmeyen hata';
        
        // Hata durumunda status'u "error" yap
        try {
          await updateDoc(doc(db, 'donations', donationId), {
            status: 'error',
            errorMessage: errorMsg,
            updatedAt: serverTimestamp()
          });
        } catch (updateError) {
          console.error('❌ Status güncelleme hatası:', updateError);
        }
        
        showToast('error', `Hata: ${errorMsg}`);
        
        // ✅ HATA BİLDİRİMİ - SES İLE
        await showErrorNotification(donation.donorName, errorMsg);
        
      } finally {
        // ADIM 6: Temizlik
        console.log('🧹 Temizlik yapılıyor...');
        
        // State'leri temizle
        isPrintingRef.current = false;
        setCurrentlyPrinting(null);
        abortPrintRef.current = false;
        
        // Kuyruktan çıkar
        setPrintQueue(prev => {
          const newQueue = prev.slice(1);
          console.log(`📋 Kuyruktan çıkarıldı. Kalan: ${newQueue.length}`);
          return newQueue;
        });
        
        // Bir sonraki yazdırma için bekleme
        if (printQueue.length > 1) {
          console.log('⏳ Bir sonraki yazdırma için 3 saniye bekleniyor...\n');
          await new Promise(r => setTimeout(r, 3000));
        } else {
          console.log('✓ Kuyruk boş\n');
        }
      }
    };
    
    processPrintQueue();
  }, [autoPrintEnabled, isConnected, printQueue, showToast]); // donations kaldırıldı - gereksiz re-render'a sebep oluyor

  // Print donation - ST AYARLARI İLE - KOTLİN BLE
  const printDonation = async (donation: Donation) => {
    console.log('🎯 printDonation çağrıldı:', {
      id: donation.id,
      donorName: donation.donorName,
      amount: donation.amount,
      bannerText: donation.bannerText,
      hasEditedImage: !!donation.editedImageBase64,
      hasImage: !!donation.imageBase64,
      message: donation.message,
      isConnected: isConnected
    });
    
    // ✅ KRİTİK: editedImageBase64 kullan (imageBase64 DEĞİL)
    const imageData = donation.editedImageBase64;
    const bannerText = donation.bannerText?.trim();
    
    // ✅ DOĞRU MANTIK: editedImageBase64 > bannerText
    // 1. Öncelik: editedImageBase64 (görsel)
    // 2. Alternatif: bannerText (pankart)
    
    if (!imageData && !bannerText) {
      throw new Error('Ne görsel (editedImageBase64) ne de pankart (bannerText) bulunamadı');
    }
    
    // ST ayarlarını al
    const stSettings = state.stSettings.imagePrintSettings;
    console.log('📐 ST Ayarları:', stSettings);
    
    // ✅ GÖRSEL ÖNCE - Görsel varsa SADECE görseli yazdır
    if (imageData) {
      console.log('🖼️ GÖRSEL yazdırılıyor (editedImageBase64) - Pankart atlanıyor');
      console.log('🔶 REACT BLE ile yazdırılıyor (anasayfa gibi)...');
      
      // React BLE bağlı değilse hata ver
      if (!isConnected) {
        throw new Error('Yazıcı bağlı değil. Lütfen önce Bluetooth bağlantısı yapın.');
      }
      
      // ✅ ANASAYFA GİBİ: Görseli job olarak render et
      const imageJob = [{
        id: `donation-image-${donation.id}`,
        type: 'image' as const,
        name: `Bağış Görseli`,
        imageData: imageData,
        createdAt: Date.now(),
        updatedAt: Date.now(),
        order: 0
      }];
      
      console.log('🎨 Görsel render ediliyor...');
      const { imageData: renderedBytes, height: renderedHeight } = await renderJobs(
        imageJob, 
        state.printerSettings.paperWidth,
        {
          ditherAlgorithm: stSettings.ditherAlgorithm,
          threshold: stSettings.threshold
        }
      );
      
      console.log(`📊 Render tamamlandı: ${renderedBytes.length} byte, ${renderedHeight} satır`);
      console.log('🖨️  Yazdırılıyor...');
      
      // Yazdır - REACT BLE ile
      const success = await printFunction(
        renderedBytes, 
        renderedHeight, 
        state.printerSettings, 
        false // skipFeed=false (kağıt ilerlet)
      );
      
      if (!success) {
        throw new Error('Görsel yazdırma başarısız');
      }
      
      console.log('✅ Görsel yazdırma tamamlandı');
      return; // Görsel yazdırıldı, bitir
    }
    
    // ✅ PANKART - Sadece görsel yoksa pankart yazdır
    if (bannerText) {
      // React BLE bağlı değilse hata ver
      if (!isConnected) {
        throw new Error('Yazıcı bağlı değil. Lütfen önce Bluetooth bağlantısı yapın.');
      }
      
      console.log(`📢 PANKART yazdırılıyor: "${bannerText}" (${bannerText.length} harf)`);
      console.log('🔶 REACT BLE kullanılıyor (Kotlin BLE pankart desteklemiyor)');
      
      const letters = bannerText.split('');
      
      // ✅ HER HARFI TEK TEK YAZDIR - ANASAYFA GİBİ
      for (let index = 0; index < letters.length; index++) {
        const letter = letters[index];
        const isLastLetter = index === letters.length - 1;
        
        console.log(`\n━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━`);
        console.log(`📝 HARF ${index + 1}/${letters.length}: "${letter}"`);
        console.log(`━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━`);
        
        // Her harf için ayrı job oluştur
        const letterJob = [{
          id: `donation-banner-${donation.id}-letter-${index}`,
          type: 'banner' as const,
          name: `Pankart Harf ${index + 1}`,
          text: letter,
          fontSize: 100,
          align: 'center',
          bold: true,
          border: false,
          direction: 'btt',  // Bottom to Top (aşağıdan yukarı)
          marginTop: 0,
          marginBottom: 0,
          createdAt: Date.now(),
          updatedAt: Date.now(),
          order: 0
        }];
        
        try {
          // Harfi render et
          console.log(`🎨 Harf "${letter}" render ediliyor...`);
          const { imageData: letterBytes, height: letterHeight } = await renderJobs(
            letterJob, 
            state.printerSettings.paperWidth,
            {
              ditherAlgorithm: stSettings.ditherAlgorithm,
              threshold: stSettings.threshold
            }
          );
          
          console.log(`📊 Render tamamlandı: ${letterBytes.length} byte, ${letterHeight} satır`);
          
          // ✅ KRİTİK: skipFeed parametresi
          // Son harf DEĞİLSE skipFeed=true (harfler arası boşluk olmasın)
          // Son harf İSE skipFeed=false (kağıt kesme için feed yap)
          const skipFeed = !isLastLetter;
          
          console.log(`🖨️  Harf "${letter}" yazdırılıyor... (skipFeed: ${skipFeed})`);
          
          // Yazdır
          const success = await printFunction(
            letterBytes, 
            letterHeight, 
            state.printerSettings, 
            skipFeed
          );
          
          if (!success) {
            console.error(`❌ Harf "${letter}" yazdırılamadı!`);
            throw new Error(`Harf "${letter}" yazdırılamadı`);
          }
          
          console.log(`✅ Harf "${letter}" başarıyla yazdırıldı`);
          
          // ✅ HARFLER ARASI BEKLEME - Yazıcının işini bitirmesi için
          // Son harf değilse daha uzun bekle (6 saniye)
          // Son harf ise kısa bekle (2 saniye)
          const delayMs = isLastLetter ? 2000 : 6000;
          console.log(`⏳ ${delayMs}ms bekleniyor...\n`);
          await new Promise(r => setTimeout(r, delayMs));
          
        } catch (error) {
          console.error(`❌ Harf "${letter}" render/print hatası:`, error);
          // Hata olsa bile devam et (diğer harfleri yazdırmaya çalış)
          await new Promise(r => setTimeout(r, 1000));
        }
      }
      
      console.log('\n━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━');
      console.log('✅ PANKART TAMAMLANDI');
      console.log(`📊 Toplam ${letters.length} harf yazdırıldı`);
      console.log('━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n');
      
      return; // Pankart yazdırıldı, bitir
    }
  };

  // ✅ SES ÇALMA FONKSİYONU - YÜKSEK KALİTE
  const handlePlayAudio = (donationId: string, audioBase64: string) => {
    try {
      // Zaten çalıyorsa durdur
      if (playingAudio === donationId && audioRef.current) {
        audioRef.current.pause();
        audioRef.current = null;
        setPlayingAudio(null);
        return;
      }
      
      // Başka bir ses çalıyorsa durdur
      if (audioRef.current) {
        audioRef.current.pause();
        audioRef.current = null;
      }
      
      // Yeni ses çal
      const audio = new Audio(audioBase64);
      audioRef.current = audio;
      setPlayingAudio(donationId);
      
      // ✅ SES KALİTESİ AYARLARI
      audio.preservesPitch = true;  // Pitch koruması (ses tonunu koru)
      audio.volume = 1.0;  // Maksimum ses seviyesi
      audio.preload = 'auto';  // Sesi tamamen yükle
      
      audio.onended = () => {
        setPlayingAudio(null);
        audioRef.current = null;
      };
      
      audio.onerror = (event: string | Event) => {
        console.error('Ses çalma hatası:', event);
        if (typeof event !== 'string') {
          console.error('Audio error details:', {
            error: (event.target as HTMLAudioElement)?.error,
            networkState: audio.networkState,
            readyState: audio.readyState
          });
        }
        showToast('error', 'Ses çalınamadı');
        setPlayingAudio(null);
        audioRef.current = null;
      };
      
      // ✅ YÜKLEME DURUMU
      audio.oncanplaythrough = () => {
        console.log('✅ Ses tamamen yüklendi');
      };
      
      audio.play().catch(err => {
        console.error('Ses başlatma hatası:', err);
        showToast('error', 'Ses başlatılamadı');
        setPlayingAudio(null);
        audioRef.current = null;
      });
      
    } catch (error) {
      console.error('Ses çalma hatası:', error);
      showToast('error', 'Ses çalma hatası');
      setPlayingAudio(null);
    }
  };

  // Manual print - ANASAYFA GİBİ GLOBAL BLE
  const handleManualPrint = async (donation: Donation) => {
    if (!isConnected) {
      showToast('warning', 'Lütfen önce yazıcıya bağlanın');
      return;
    }
    
    try {
      setCurrentlyPrinting(donation.id);
      
      // ✅ MANUEL YAZDIRMA: Status'u "printing" YAPMA
      // Çünkü auto-print useEffect "printing" görünce tekrar yazdırır
      // Sadece yazdır ve direkt "completed" yap
      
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

  // Delete donation - GÜÇLENDİRİLMİŞ
  const handleDeleteDonation = async (donationId: string) => {
    if (!confirm('Bu bağışı silmek istediğinize emin misiniz?')) return;
    
    console.log('[DELETE] ━━━━━━━━━━━━━━━━━━━━━━━━━━━━');
    console.log('[DELETE] Silme işlemi başlatılıyor');
    console.log('[DELETE] Donation ID:', donationId);
    console.log('[DELETE] Auth durumu:', auth.currentUser ? 'Giriş yapılmış' : 'Giriş YOK');
    if (auth.currentUser) {
      console.log('[DELETE] User ID:', auth.currentUser.uid);
      console.log('[DELETE] Anonymous:', auth.currentUser.isAnonymous);
    }
    
    try {
      // Önce kuyruktan çıkar (eğer varsa)
      setPrintQueue(prev => prev.filter(id => id !== donationId));
      
      // Eğer şu an yazdırılıyorsa durdur
      if (currentlyPrinting === donationId) {
        console.log('[DELETE] Bu bağış şu an yazdırılıyor, durdurulacak');
        abortPrintRef.current = true;
        isPrintingRef.current = false;
        setCurrentlyPrinting(null);
      }
      
      // Firebase'den sil
      console.log('[DELETE] Firebase deleteDoc çağrılıyor...');
      await deleteDoc(doc(db, 'donations', donationId));
      
      console.log('[DELETE] ✅ Bağış başarıyla silindi');
      console.log('[DELETE] ━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n');
      showToast('success', 'Bağış silindi');
      
    } catch (error: any) {
      console.error('[DELETE] ❌ SİLME HATASI');
      console.error('[DELETE] Error object:', error);
      console.error('[DELETE] Error code:', error?.code);
      console.error('[DELETE] Error message:', error?.message);
      console.error('[DELETE] Error name:', error?.name);
      console.error('[DELETE] ━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n');
      
      // Hata mesajını kullanıcıya göster
      const errorMsg = error?.code === 'permission-denied' 
        ? 'İzin hatası - Firestore rules kontrol edilmeli'
        : error?.message || 'Bilinmeyen hata';
      
      showToast('error', `Silme hatası: ${errorMsg}`);
    }
  };
  
  // Stop current print - donationId parametresi ile
  const handleStopPrint = async (donationId: string) => {
    if (!confirm('Yazdırmayı durdurmak istediğinize emin misiniz?')) return;
    
    console.log('🛑 DURDUR butonuna basıldı, donationId:', donationId);
    
    // Abort flag'ini set et
    abortPrintRef.current = true;
    
    // Status'u "pending"e geri al (tekrar yazdırılabilir)
    try {
      await updateDoc(doc(db, 'donations', donationId), {
        status: 'pending',
        updatedAt: serverTimestamp()
      });
      
      console.log('✅ Status pending olarak güncellendi');
      
      // Eğer bu bağış şu an yazdırılıyorsa, state'i temizle
      if (currentlyPrinting === donationId) {
        isPrintingRef.current = false;
        setCurrentlyPrinting(null);
        setPrintQueue(prev => prev.filter(id => id !== donationId));
      }
      
      showToast('info', 'Yazdırma durduruldu');
    } catch (error) {
      console.error('❌ Status güncelleme hatası:', error);
      showToast('error', 'Durdurma hatası');
    }
  };
  
  // Reset all stuck printing statuses
  const handleResetAllPrinting = async () => {
    const printingDonations = donations.filter(d => d.status === 'printing');
    
    if (printingDonations.length === 0) {
      showToast('info', 'Takılı yazdırma yok');
      return;
    }
    
    if (!confirm(`${printingDonations.length} adet "yazdırılıyor" durumundaki bağışı sıfırlamak ister misiniz?`)) {
      return;
    }
    
    console.log('🔄 Tüm printing statusları sıfırlanıyor...');
    
    try {
      const promises = printingDonations.map(d => 
        updateDoc(doc(db, 'donations', d.id), {
          status: 'pending',
          errorMessage: 'Sıfırlandı',
          updatedAt: serverTimestamp()
        })
      );
      
      await Promise.all(promises);
      
      // State'leri temizle
      isPrintingRef.current = false;
      setCurrentlyPrinting(null);
      setPrintQueue([]);
      abortPrintRef.current = false;
      
      console.log('✅ Tüm statuslar sıfırlandı');
      showToast('success', `${printingDonations.length} bağış sıfırlandı`);
    } catch (error) {
      console.error('❌ Sıfırlama hatası:', error);
      showToast('error', 'Sıfırlama hatası');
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

  // Status helpers
  const getStatusIcon = (status: string) => {
    switch (status) {
      case 'completed': return <CheckCircle2 className="w-4 h-4 text-green-500" />;
      case 'printing': return <Loader2 className="w-4 h-4 text-blue-500 animate-spin" />;
      case 'error': return <XCircle className="w-4 h-4 text-red-500" />;
      default: return <Clock className="w-4 h-4 text-orange-500" />;
    }
  };

  const getStatusText = (status: string) => {
    switch (status) {
      case 'completed': return 'Yazdırıldı';
      case 'printing': return 'Yazdırılıyor';
      case 'error': return 'Hata';
      default: return 'Bekliyor';
    }
  };

  return (
    <div className="min-h-screen bg-background pb-20">
      {/* Header */}
      <header className="sticky top-0 z-10 bg-background/95 backdrop-blur border-b">
        <div className="p-4 flex items-center justify-between">
          <div className="flex items-center gap-3">
            <button onClick={() => navigate('/')} className="p-2 rounded-lg hover:bg-muted transition-colors">
              <ArrowLeft className="w-5 h-5" />
            </button>
            <div>
              <h1 className="text-xl font-bold">ST Otomatik Yazdırma</h1>
              <p className="text-xs text-muted-foreground">
                Gerçek Zamanlı Firebase
              </p>
            </div>
          </div>
          
          <div className="flex items-center gap-2">
            {/* Bluetooth durumu - ANASAYFA GİBİ */}
            <button
              onClick={connect}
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
            
            {/* Sıfırlama butonu - takılı printing statusları için */}
            {donations.some(d => d.status === 'printing') && (
              <button
                onClick={handleResetAllPrinting}
                className="p-2 rounded-lg bg-yellow-500/10 text-yellow-600 hover:bg-yellow-500/20 transition-colors"
                title="Takılı yazdırmaları sıfırla"
              >
                <XCircle className="w-5 h-5" />
              </button>
            )}
            
            <button
              onClick={toggleAutoPrint}
              className={cn(
                "p-3 rounded-lg transition-all",
                autoPrintEnabled 
                  ? "bg-green-500 text-white shadow-lg shadow-green-500/20" 
                  : "bg-muted text-muted-foreground"
              )}
            >
              {autoPrintEnabled ? <Power className="w-5 h-5" /> : <PowerOff className="w-5 h-5" />}
            </button>
          </div>
        </div>
      </header>

      <main className="p-4 space-y-6">
        {/* Güçlü Arka Plan Servisi */}
        <Card className={cn(
          "border-2 transition-all",
          powerfulServiceRunning 
            ? "border-green-500 bg-gradient-to-br from-green-50 to-emerald-50 dark:from-green-950/20 dark:to-emerald-950/20" 
            : "border-gray-200 dark:border-gray-800"
        )}>
          <CardContent className="p-5">
            <div className="flex items-start justify-between gap-4">
              <div className="flex-1">
                <div className="flex items-center gap-3 mb-2">
                  <div className={cn(
                    "w-3 h-3 rounded-full transition-all",
                    powerfulServiceRunning 
                      ? "bg-green-500 shadow-lg shadow-green-500/50 animate-pulse" 
                      : "bg-gray-300 dark:bg-gray-600"
                  )} />
                  <h3 className="font-semibold text-lg">
                    {powerfulServiceRunning ? 'Arka Plan Servisi Aktif' : 'Arka Plan Servisi'}
                  </h3>
                </div>
                
                <p className="text-sm text-muted-foreground mb-3">
                  {powerfulServiceRunning 
                    ? 'Native Firebase ile uygulama kapalıyken bile çalışır' 
                    : 'Uygulama kapalıyken otomatik yazdırma için gerekli'}
                </p>
                
                {powerfulServiceRunning && (
                  <div className="flex flex-wrap gap-2">
                    <span className="inline-flex items-center gap-1 px-2 py-1 rounded-md bg-green-100 dark:bg-green-900/30 text-green-700 dark:text-green-300 text-xs font-medium">
                      <CheckCircle2 className="w-3 h-3" />
                      Bildirim Sesi
                    </span>
                    <span className="inline-flex items-center gap-1 px-2 py-1 rounded-md bg-green-100 dark:bg-green-900/30 text-green-700 dark:text-green-300 text-xs font-medium">
                      <CheckCircle2 className="w-3 h-3" />
                      Otomatik Yazdırma
                    </span>
                    <span className="inline-flex items-center gap-1 px-2 py-1 rounded-md bg-green-100 dark:bg-green-900/30 text-green-700 dark:text-green-300 text-xs font-medium">
                      <CheckCircle2 className="w-3 h-3" />
                      Kilitleme Ekranı
                    </span>
                  </div>
                )}
              </div>
              
              <button
                onClick={async () => {
                  if (powerfulServiceRunning) {
                    await stopPowerfulService();
                    showToast('info', 'Servis durduruldu');
                  } else {
                    try {
                      await startPowerfulService();
                      showToast('success', 'Servis başlatıldı');
                    } catch (error) {
                      showToast('error', `Hata: ${error}`);
                    }
                  }
                }}
                className={cn(
                  "px-4 py-2 rounded-lg font-medium transition-all flex items-center gap-2 whitespace-nowrap",
                  powerfulServiceRunning 
                    ? "bg-red-500 hover:bg-red-600 text-white shadow-md" 
                    : "bg-green-500 hover:bg-green-600 text-white shadow-md"
                )}
              >
                {powerfulServiceRunning ? (
                  <>
                    <Square className="w-4 h-4" />
                    Durdur
                  </>
                ) : (
                  <>
                    <Play className="w-4 h-4" />
                    Başlat
                  </>
                )}
              </button>
            </div>
          </CardContent>
        </Card>

        {/* Connection Status - SADECE BAĞLI DEĞİLSE GÖSTER */}
        {!isConnected && (
          <Card className="border-orange-500/50 bg-orange-500/10">
            <CardContent className="p-4">
              <div className="flex items-center gap-3">
                <AlertCircle className="w-5 h-5 text-orange-500" />
                <div>
                  <p className="font-medium text-orange-700 dark:text-orange-400">
                    Yazıcı Bağlı Değil
                  </p>
                  <p className="text-sm text-orange-600 dark:text-orange-500">
                    Yukarıdaki Bluetooth butonundan yazıcıya bağlanın
                  </p>
                </div>
              </div>
            </CardContent>
          </Card>
        )}

        {/* Stats */}
        <div className="grid grid-cols-4 gap-3">
          <Card 
            className={cn("cursor-pointer transition-all", activeFilter === 'all' && "ring-2 ring-primary")}
            onClick={() => setActiveFilter('all')}
          >
            <CardContent className="p-3 text-center">
              <p className="text-2xl font-bold">{stats.total}</p>
              <p className="text-xs text-muted-foreground">Toplam</p>
            </CardContent>
          </Card>
          <Card 
            className={cn("cursor-pointer transition-all", activeFilter === 'pending' && "ring-2 ring-orange-500")}
            onClick={() => setActiveFilter('pending')}
          >
            <CardContent className="p-3 text-center">
              <p className="text-2xl font-bold text-orange-500">{stats.pending}</p>
              <p className="text-xs text-muted-foreground">Bekleyen</p>
            </CardContent>
          </Card>
          <Card 
            className={cn("cursor-pointer transition-all", activeFilter === 'completed' && "ring-2 ring-green-500")}
            onClick={() => setActiveFilter('completed')}
          >
            <CardContent className="p-3 text-center">
              <p className="text-2xl font-bold text-green-500">{stats.completed}</p>
              <p className="text-xs text-muted-foreground">Tamamlanan</p>
            </CardContent>
          </Card>
          <Card 
            className={cn("cursor-pointer transition-all", activeFilter === 'error' && "ring-2 ring-red-500")}
            onClick={() => setActiveFilter('error')}
          >
            <CardContent className="p-3 text-center">
              <p className="text-2xl font-bold text-red-500">{stats.errors}</p>
              <p className="text-xs text-muted-foreground">Hata</p>
            </CardContent>
          </Card>
        </div>

        {/* Auto-print Status - ANASAYFA GİBİ GLOBAL BLE */}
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
            <CardTitle>Bağışlar</CardTitle>
          </CardHeader>
          <CardContent>
            {filteredDonations.length === 0 ? (
              <div className="text-center py-8 text-muted-foreground">
                <p>Bağış bulunamadı</p>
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
                      {/* ✅ SES DOSYASI VARSA PLAY BUTONU */}
                      {donation.audioBase64 ? (
                        <button
                          onClick={() => handlePlayAudio(donation.id, donation.audioBase64!)}
                          className={cn(
                            "w-16 h-16 rounded-lg flex items-center justify-center flex-shrink-0 transition-all",
                            playingAudio === donation.id 
                              ? "bg-blue-500 hover:bg-blue-600" 
                              : "bg-gradient-to-br from-blue-500 to-purple-500 hover:from-blue-600 hover:to-purple-600"
                          )}
                        >
                          {playingAudio === donation.id ? (
                            <Square className="w-8 h-8 text-white" />
                          ) : (
                            <Play className="w-8 h-8 text-white fill-white" />
                          )}
                        </button>
                      ) : (donation.editedImageBase64 || donation.imageBase64) ? (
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
                        
                        {donation.missionTitle && (
                          <div className="flex items-center gap-1.5 mb-2">
                            <Target className="w-3.5 h-3.5 text-blue-600 dark:text-blue-400" />
                            <p className="text-sm text-blue-600 dark:text-blue-400 font-medium">
                              {donation.missionTitle}
                            </p>
                          </div>
                        )}
                        
                        {donation.bannerText && (
                          <p className="text-sm font-medium text-purple-600 dark:text-purple-400 mb-2">
                            📢 Pankart: {donation.bannerText}
                          </p>
                        )}
                        
                        {/* ✅ SES ÇALMA BUTONU (eğer ses varsa) */}
                        {donation.audioBase64 && donation.audioDuration && (
                          <button
                            onClick={() => playAudio(donation.audioBase64!, donation.audioDuration!)}
                            className="flex items-center gap-1.5 mb-2 px-3 py-1.5 bg-blue-100 dark:bg-blue-900/30 hover:bg-blue-200 dark:hover:bg-blue-900/50 rounded-lg transition-colors"
                          >
                            <Play className="w-4 h-4 text-blue-600 dark:text-blue-400" />
                            <span className="text-sm text-blue-600 dark:text-blue-400 font-medium">
                              Sesli Mesaj ({donation.audioDuration}s)
                            </span>
                          </button>
                        )}
                        
                        <div className="flex items-center justify-between gap-2">
                          <div className="flex items-center gap-2">
                            {getStatusIcon(donation.status)}
                            <span className="text-sm">{getStatusText(donation.status)}</span>
                          </div>
                          
                          <div className="flex items-center gap-2">
                            {donation.status === 'printing' ? (
                              // Yazdırılıyor durumunda DURDUR butonu
                              <Button
                                size="sm"
                                variant="outline"
                                className="text-orange-500 hover:bg-orange-500 hover:text-white"
                                onClick={() => handleStopPrint(donation.id)}
                              >
                                <Square className="w-4 h-4 mr-1" />
                                Durdur
                              </Button>
                            ) : (donation.editedImageBase64 || donation.imageBase64 || donation.bannerText) ? (
                              // Yazdırılabilir içerik varsa YAZDIR butonu
                              <Button
                                size="sm"
                                variant="outline"
                                onClick={() => handleManualPrint(donation)}
                                disabled={currentlyPrinting !== null || !isConnected}
                              >
                                <Printer className="w-4 h-4 mr-1" />
                                Yazdır
                              </Button>
                            ) : null}
                            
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
