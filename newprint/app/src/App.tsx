// ============================================
// MXW01 Print Pro - Ana Uygulama (Düzeltilmiş)
// ============================================

import { useEffect } from 'react';
import { BrowserRouter, Routes, Route, useLocation } from 'react-router-dom';
import { Toaster } from 'sonner';
import { AppProvider, useApp } from '@/context/AppContext';
import HomePage from '@/pages/HomePage';
import AddPage from '@/pages/AddPage';
import EditPage from '@/pages/EditPage';
import ImageEditPage from '@/pages/ImageEditPage';
import StickerEditPage from '@/pages/StickerEditPage';
import TemplatesPage from '@/pages/TemplatesPage';
import STPage from '@/pages/STPage';
import SettingsPage from '@/pages/SettingsPage';
import YouTubePage from '@/pages/YouTubePage';
import ChatBotControlPage from '@/pages/ChatBotControlPage';
import MultiAccountChatBotPage from '@/pages/MultiAccountChatBotPage';
import VoiceMorphPage from '@/pages/VoiceMorphPage';
import BottomNav from '@/components/BottomNav';
import { cn } from '@/lib/utils';
import { toast } from 'sonner';
import { initializeBLE } from '@/lib/bluetoothManager';

// Tema yöneticisi
function ThemeManager() {
  const { state } = useApp();
  
  useEffect(() => {
    const root = document.documentElement;
    const isDark = state.theme === 'dark' || 
      (state.theme === 'auto' && window.matchMedia('(prefers-color-scheme: dark)').matches);
    
    if (isDark) {
      root.classList.add('dark');
      root.classList.remove('light');
    } else {
      root.classList.add('light');
      root.classList.remove('dark');
    }
    
    // Meta theme-color güncelle
    const metaThemeColor = document.querySelector('meta[name="theme-color"]');
    if (metaThemeColor) {
      metaThemeColor.setAttribute('content', isDark ? '#09090b' : '#ffffff');
    }
  }, [state.theme]);
  
  return null;
}

// BLE Initializer - Uygulama açılınca BLE'yi başlat
function BLEInitializer() {
  useEffect(() => {
    const init = async () => {
      try {
        await initializeBLE();
        console.log('✓ BLE initialized on app start');
      } catch (error) {
        console.error('BLE init error:', error);
      }
    };
    
    init();
  }, []);
  
  return null;
}

// Bluetooth kontrolü (sadece web için)
function BluetoothCheck() {
  useEffect(() => {
    // Capacitor kullanıyorsak (native), bu kontrolü atlayalım
    import('@capacitor/core').then(({ Capacitor }) => {
      if (Capacitor.isNativePlatform()) {
        // Native platform, Bluetooth kontrolü gerekmiyor
        return;
      }
      
      // Web platform için Bluetooth kontrolü
      const checkBluetooth = async () => {
        if ('bluetooth' in navigator) {
          try {
            // @ts-ignore - getAvailability
            const available = await navigator.bluetooth.getAvailability?.();
            if (!available) {
              toast.warning('Bluetooth kullanılamıyor. Lütfen Bluetooth\'u açın.', {
                duration: 5000,
              });
            }
          } catch (error) {
            console.log('Bluetooth check error:', error);
          }
        } else {
          toast.error('Tarayıcınız Bluetooth desteklemiyor. Chrome kullanın.', {
            duration: 10000,
          });
        }
      };

      checkBluetooth();
    });
  }, []);
  
  return null;
}

// Yükleme ekranı
function LoadingScreen() {
  return (
    <div className="fixed inset-0 bg-background flex items-center justify-center z-50">
      <div className="flex flex-col items-center gap-4">
        <div className="w-16 h-16 bg-gradient-to-br from-red-500 to-red-600 rounded-2xl flex items-center justify-center animate-pulse">
          <svg className="w-8 h-8 text-white" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M17 17h2a2 2 0 002-2v-4a2 2 0 00-2-2H5a2 2 0 00-2 2v4a2 2 0 002 2h2m2 4h6a2 2 0 002-2v-4a2 2 0 00-2-2H9a2 2 0 00-2 2v4a2 2 0 002 2zm8-12V5a2 2 0 00-2-2H9a2 2 0 00-2 2v4h10z" />
          </svg>
        </div>
        <p className="text-lg font-semibold">MXW01 Print Pro</p>
        <p className="text-sm text-muted-foreground">Yükleniyor...</p>
      </div>
    </div>
  );
}

// Ana içerik
function AppContent() {
  const { isInitialized } = useApp();
  const location = useLocation();
  
  // Alt navigasyonu gizle (düzenleme sayfalarında)
  const showBottomNav = !location.pathname.includes('/edit') && 
                        !location.pathname.includes('/template-editor');

  if (!isInitialized) {
    return <LoadingScreen />;
  }

  return (
    <div className={cn(
      "min-h-screen bg-background text-foreground",
      "transition-colors duration-300"
    )}>
      <ThemeManager />
      <BLEInitializer />
      <BluetoothCheck />
      
      <Routes>
        <Route path="/" element={<HomePage />} />
        <Route path="/add" element={<AddPage />} />
        <Route path="/edit/image" element={<ImageEditPage />} />
        <Route path="/edit/sticker" element={<StickerEditPage />} />
        <Route path="/edit/:type" element={<EditPage />} />
        <Route path="/edit/:type/:id" element={<EditPage />} />
        <Route path="/templates" element={<TemplatesPage />} />
        <Route path="/st" element={<STPage />} />
        <Route path="/youtube" element={<YouTubePage />} />
        <Route path="/chatbot-control" element={<ChatBotControlPage />} />
        <Route path="/chatbot/:accountId" element={<ChatBotControlPage />} />
        <Route path="/multi-chatbot" element={<MultiAccountChatBotPage />} />
        <Route path="/voicemorph" element={<VoiceMorphPage />} />
        <Route path="/settings" element={<SettingsPage />} />
      </Routes>
      
      {showBottomNav && <BottomNav />}
      
      <Toaster 
        position="top-center" 
        richColors 
        closeButton
        toastOptions={{
          style: {
            fontSize: '14px',
          },
        }}
      />
    </div>
  );
}

function App() {
  return (
    <AppProvider>
      <BrowserRouter>
        <AppContent />
      </BrowserRouter>
    </AppProvider>
  );
}

export default App;
