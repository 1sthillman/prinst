// ============================================
// YouTube Canlı Yayın İzleyici Sayfası
// ============================================

import { useState, useEffect } from 'react';
import { ArrowLeft, Play, Square, Youtube, TrendingUp, DollarSign, Users, X, Plus, Volume2, Settings, ChevronDown, ChevronUp, Bot } from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import YouTubeMonitor from '@/lib/youtubeMonitor';
import SoundPicker from '@/plugins/soundPicker';
import { Capacitor } from '@capacitor/core';
import { cn } from '@/lib/utils';
import { db } from '@/lib/firebase';
import { doc, getDoc, updateDoc, increment, addDoc, collection, setDoc, serverTimestamp } from 'firebase/firestore';
import { auth } from '@/lib/firebase';
import { useApp } from '@/context/AppContext';

// Metin vurgulama komponenti
function HighlightText({ text, highlight }: { text: string; highlight: string }) {
  if (!highlight.trim()) return <>{text}</>;
  
  const regex = new RegExp(`(${highlight.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')})`, 'gi');
  const parts = text.split(regex);
  
  return (
    <>
      {parts.map((part, index) => 
        regex.test(part) ? (
          <span key={index} className="bg-yellow-200 dark:bg-yellow-800 px-1 rounded">
            {part}
          </span>
        ) : (
          part
        )
      )}
    </>
  );
}

interface SuperChatEvent {
  id: string;
  authorName: string;
  amountTL: number;
  amountDisplay: string;
  message: string;
  timestamp: Date;
}

interface NormalChatEvent {
  id: string;
  authorName: string;
  authorChannelId?: string;
  message: string;
  avatarUrl?: string;
  timestamp: Date;
  isMember?: boolean;
  isRenewal?: boolean;
}

export default function YouTubePage() {
  const navigate = useNavigate();
  const { state, dispatch } = useApp();
  const [url, setUrl] = useState(state.youtube.url);
  const [recentChats, setRecentChats] = useState<SuperChatEvent[]>([]);
  const [normalChats, setNormalChats] = useState<NormalChatEvent[]>([]);
  const [showAddBalance, setShowAddBalance] = useState(false);
  const [selectedUser, setSelectedUser] = useState<{name: string, channelId?: string} | null>(null);
  const [manualAmount, setManualAmount] = useState('');
  const [showSettings, setShowSettings] = useState(false);
  const [membershipPrice, setMembershipPrice] = useState(15);
  const [selectedSound, setSelectedSound] = useState('donation_sound.mp3');
  const [searchQuery, setSearchQuery] = useState('');
  const [filteredChats, setFilteredChats] = useState<NormalChatEvent[]>([]);
  const [showActiveUsers, setShowActiveUsers] = useState(true);

  // Global state'ten YouTube durumunu al
  const { isMonitoring, status, totalToday, countToday } = state.youtube;

  // URL'yi global state ile senkronize et
  useEffect(() => {
    if (state.youtube.url && state.youtube.url !== url) {
      setUrl(state.youtube.url);
    }
  }, [state.youtube.url]);

  // URL değiştiğinde global state'i güncelle
  const handleUrlChange = (newUrl: string) => {
    setUrl(newUrl);
  };

  // Chat arama fonksiyonu
  const handleSearchChange = (query: string) => {
    setSearchQuery(query);
    
    if (query.trim() === '') {
      setFilteredChats(normalChats);
    } else {
      const filtered = normalChats.filter(chat =>
        chat.authorName.toLowerCase().includes(query.toLowerCase()) ||
        chat.message.toLowerCase().includes(query.toLowerCase())
      );
      setFilteredChats(filtered);
    }
  };

  // Hızlı kullanıcı arama
  const getUniqueUsers = () => {
    const userMap = new Map();
    normalChats.forEach(chat => {
      if (chat.authorChannelId && !userMap.has(chat.authorName)) {
        userMap.set(chat.authorName, {
          name: chat.authorName,
          channelId: chat.authorChannelId,
          avatarUrl: chat.avatarUrl,
          messageCount: 1,
          lastMessage: chat.timestamp
        });
      } else if (userMap.has(chat.authorName)) {
        const user = userMap.get(chat.authorName);
        user.messageCount++;
        if (chat.timestamp > user.lastMessage) {
          user.lastMessage = chat.timestamp;
        }
      }
    });
    return Array.from(userMap.values()).sort((a, b) => b.messageCount - a.messageCount);
  };

  // Kullanıcıya hızlı erişim
  const handleQuickUserSelect = (userName: string) => {
    setSearchQuery(userName);
    handleSearchChange(userName);
  };

  // Normal chat'ler değiştiğinde filtrelenmiş listeyi güncelle
  useEffect(() => {
    if (searchQuery.trim() === '') {
      setFilteredChats(normalChats);
    } else {
      const filtered = normalChats.filter(chat =>
        chat.authorName.toLowerCase().includes(searchQuery.toLowerCase()) ||
        chat.message.toLowerCase().includes(searchQuery.toLowerCase())
      );
      setFilteredChats(filtered);
    }
  }, [normalChats, searchQuery]);

  useEffect(() => {
    // Event listeners
    YouTubeMonitor.addListener('youtubeStatus', (data) => {
      dispatch({ type: 'YOUTUBE_UPDATE_STATUS', payload: data.status });
    });

    YouTubeMonitor.addListener('youtubeSuperChat', (data) => {
      dispatch({ 
        type: 'YOUTUBE_UPDATE_STATS', 
        payload: { 
          totalToday: data.totalToday, 
          countToday: data.countToday 
        } 
      });
      
      const newChat: SuperChatEvent = {
        id: Date.now().toString(),
        authorName: data.authorName,
        amountTL: data.amountTL,
        amountDisplay: data.amountDisplay,
        message: data.message,
        timestamp: new Date(),
      };
      
      setRecentChats(prev => [newChat, ...prev].slice(0, 10));
      
      toast.success(`${data.authorName}: ${data.amountDisplay}`, {
        description: data.message || 'Yeni Super Chat!',
      });
    });

    YouTubeMonitor.addListener('youtubeNormalChat', (data: any) => {
      const newChat: NormalChatEvent = {
        id: data.id,
        authorName: data.authorName,
        authorChannelId: data.authorChannelId,
        message: data.message,
        avatarUrl: data.avatarUrl,
        timestamp: new Date(),
        isMember: data.isMember || false,
        isRenewal: data.isRenewal || false
      };
      
      // Smooth ekleme için setTimeout kullan
      setTimeout(() => {
        setNormalChats(prev => {
          const updated = [newChat, ...prev].slice(0, 50);
          return updated;
        });
      }, 100);
    });

    YouTubeMonitor.addListener('youtubeError', (data) => {
      dispatch({ type: 'YOUTUBE_SET_ERROR', payload: data.error });
      toast.error('YouTube Hatası', {
        description: data.error,
      });
      dispatch({ type: 'YOUTUBE_STOP_MONITORING' });
    });

    return () => {
      YouTubeMonitor.removeAllListeners();
    };
  }, [dispatch]);

  const handleStart = async () => {
    if (!url.trim()) {
      toast.error('YouTube URL\'si gerekli');
      return;
    }

    try {
      dispatch({ type: 'YOUTUBE_START_MONITORING', payload: url.trim() });
      const result = await YouTubeMonitor.startMonitoring({ url: url.trim() });
      if (result.success) {
        toast.success('YouTube izleyici başlatıldı');
      } else {
        dispatch({ type: 'YOUTUBE_STOP_MONITORING' });
        toast.error(result.message);
      }
    } catch (error: any) {
      dispatch({ type: 'YOUTUBE_STOP_MONITORING' });
      toast.error('Başlatma hatası', {
        description: error.message,
      });
    }
  };

  const handleStop = async () => {
    try {
      const result = await YouTubeMonitor.stopMonitoring();
      if (result.success) {
        dispatch({ type: 'YOUTUBE_STOP_MONITORING' });
        toast.success('YouTube izleyici durduruldu');
      }
    } catch (error: any) {
      toast.error('Durdurma hatası', {
        description: error.message,
      });
    }
  };

  // Manuel bakiye ekleme fonksiyonu
  const handleManualAddBalance = async () => {
    if (!selectedUser || !manualAmount) return;
    
    try {
      const amount = parseFloat(manualAmount);
      if (isNaN(amount) || amount <= 0) {
        toast.error('Geçerli bir tutar girin');
        return;
      }

      const currentUser = auth.currentUser;
      if (!currentUser) {
        toast.error('Giriş yapmanız gerekiyor');
        return;
      }

      // Transaction kaydet
      await addDoc(collection(db, 'transactions'), {
        userId: currentUser.uid,
        type: 'manual_youtube_addition',
        amount: amount,
        credits: 0,
        description: `Manuel ekleme - ${selectedUser.name}`,
        timestamp: serverTimestamp(),
        addedBy: currentUser.email || 'unknown',
        youtubeUser: selectedUser.name,
        youtubeChannelId: selectedUser.channelId
      });

      // Kullanıcı bakiyesini güncelle
      const userRef = doc(db, 'users', currentUser.uid);
      await updateDoc(userRef, {
        balance: increment(amount),
        lastManualAddition: serverTimestamp()
      });

      toast.success(`${selectedUser.name} kullanıcısına ${amount} TL eklendi`);
      setShowAddBalance(false);
      setSelectedUser(null);
      setManualAmount('');
    } catch (error) {
      console.error('Manuel bakiye ekleme hatası:', error);
      toast.error('Bakiye eklenirken hata oluştu');
    }
  };

  // Ses değiştirme fonksiyonu
  const handleChangeDonationSound = async () => {
    try {
      const result = await SoundPicker.pickSoundFile();
      
      if (result.path) {
        console.log('Seçilen dosya:', result);
        
        // Seçilen sesi assets'e kopyala
        const copyResult = await SoundPicker.copySoundToAssets({
          sourcePath: result.path,
          fileName: 'donation_sound.mp3'
        });
        
        if (copyResult.success) {
          setSelectedSound('custom');
          
          // Capacitor Preferences'a kaydet
          const { Preferences } = await import('@capacitor/preferences');
          await Preferences.set({
            key: 'selectedSound',
            value: 'custom'
          });
          
          toast.success(`Bildirim sesi değiştirildi: ${result.name}`);
        } else {
          toast.error('Ses dosyası kopyalanamadı');
        }
      }
    } catch (error: any) {
      console.error('Ses seçme hatası:', error);
      toast.error('Ses seçilirken hata oluştu: ' + error.message);
    }
  };

  // Hazır ses seçme fonksiyonu
  const handleSelectPresetSound = async (soundFile: string) => {
    try {
      console.log(`Hazır ses seçiliyor: ${soundFile}`);
      
      const copyResult = await SoundPicker.copySoundToAssets({
        sourcePath: soundFile, // Direkt dosya adını gönder
        fileName: 'donation_sound.mp3'
      });
      
      if (copyResult.success) {
        setSelectedSound(soundFile);
        
        // Capacitor Preferences'a kaydet
        const { Preferences } = await import('@capacitor/preferences');
        await Preferences.set({
          key: 'selectedSound',
          value: soundFile
        });
        
        toast.success(`Bildirim sesi değiştirildi: ${soundFile.replace('.mp3', '').replace(/-/g, ' ')}`);
      } else {
        toast.error('Ses dosyası kopyalanamadı');
      }
    } catch (error: any) {
      console.error('Hazır ses seçme hatası:', error);
      toast.error('Ses seçilirken hata oluştu: ' + error.message);
    }
  };

  // Üyelik fiyatı kaydetme
  const handleSaveMembershipPrice = async () => {
    try {
      // LocalStorage'a kaydet
      localStorage.setItem('membershipPrice', membershipPrice.toString());
      
      // Capacitor Preferences ile Android'e de kaydet
      const { Preferences } = await import('@capacitor/preferences');
      await Preferences.set({
        key: 'membershipPrice',
        value: membershipPrice.toString()
      });
      
      toast.success(`Üyelik fiyatı ${membershipPrice} TL olarak kaydedildi`);
    } catch (error) {
      console.error('Üyelik fiyatı kaydetme hatası:', error);
      toast.error('Üyelik fiyatı kaydedilemedi');
    }
  };

  // Sayfa yüklendiğinde üyelik fiyatını yükle
  useEffect(() => {
    const loadMembershipPrice = async () => {
      try {
        // Önce localStorage'dan dene
        const savedPrice = localStorage.getItem('membershipPrice');
        if (savedPrice) {
          setMembershipPrice(parseInt(savedPrice));
        } else {
          // Capacitor Preferences'tan dene
          const { Preferences } = await import('@capacitor/preferences');
          const result = await Preferences.get({ key: 'membershipPrice' });
          if (result.value) {
            const price = parseInt(result.value);
            setMembershipPrice(price);
            localStorage.setItem('membershipPrice', price.toString());
          }
        }
      } catch (error) {
        console.error('Üyelik fiyatı yükleme hatası:', error);
      }
    };
    
    loadMembershipPrice();
  }, []);

  return (
    <div className="min-h-screen bg-background pb-20">
      {/* Header */}
      <div className="sticky top-0 z-40 bg-background/95 backdrop-blur-lg border-b">
        <div className="flex items-center gap-3 p-4">
          <button
            onClick={() => navigate(-1)}
            className="p-2 hover:bg-accent rounded-xl transition-colors"
          >
            <ArrowLeft className="w-5 h-5" />
          </button>
          <div className="flex items-center gap-2">
            <Youtube className="w-6 h-6 text-red-500" />
            <h1 className="text-xl font-bold">YouTube Canlı Yayın</h1>
          </div>
        </div>
      </div>

      <div className="p-4 space-y-4">
        {/* URL Input */}
        <div className="bg-card rounded-2xl p-4 border space-y-3">
          <label className="text-sm font-medium text-muted-foreground">
            YouTube Canlı Yayın URL
          </label>
          <input
            type="text"
            value={url}
            onChange={(e) => handleUrlChange(e.target.value)}
            placeholder="https://youtube.com/@kanal/live"
            disabled={isMonitoring}
            className="w-full px-4 py-3 bg-background border rounded-xl focus:outline-none focus:ring-2 focus:ring-primary disabled:opacity-50"
          />
          <p className="text-xs text-muted-foreground">
            Video URL, @handle veya kanal URL'si girebilirsiniz
          </p>
        </div>

        {/* Control Button */}
        <button
          onClick={isMonitoring ? handleStop : handleStart}
          disabled={!isMonitoring && !url.trim()}
          className={cn(
            "w-full py-4 rounded-2xl font-semibold flex items-center justify-center gap-2 transition-all",
            isMonitoring
              ? "bg-red-500 hover:bg-red-600 text-white"
              : "bg-primary hover:bg-primary/90 text-primary-foreground disabled:opacity-50"
          )}
        >
          {isMonitoring ? (
            <>
              <Square className="w-5 h-5" />
              Durdur
            </>
          ) : (
            <>
              <Play className="w-5 h-5" />
              Başlat
            </>
          )}
        </button>

        {/* Chat Bot Button */}
        {Capacitor.isNativePlatform() && (
          <button
            onClick={() => navigate('/chatbot-control')}
            className="w-full py-4 rounded-2xl font-semibold flex items-center justify-center gap-2 transition-all bg-purple-500 hover:bg-purple-600 text-white"
          >
            <Bot className="w-5 h-5" />
            Chat Bot Ayarlari
          </button>
        )}

        {/* Settings Section */}
        <div className="bg-card border rounded-2xl overflow-hidden">
          <button
            onClick={() => setShowSettings(!showSettings)}
            className="w-full p-4 flex items-center justify-between hover:bg-accent/50 transition-colors"
          >
            <div className="flex items-center gap-2">
              <Settings className="w-4 h-4" />
              <span className="font-medium">Ayarlar</span>
            </div>
            {showSettings ? <ChevronUp className="w-4 h-4" /> : <ChevronDown className="w-4 h-4" />}
          </button>
          
          {showSettings && (
            <div className="border-t p-4 space-y-4 animate-fade-in-up">
              {/* Membership Price Setting */}
              <div>
                <label className="text-sm font-medium text-muted-foreground mb-2 block">
                  Üyelik Fiyatı (TL)
                </label>
                <div className="flex gap-2">
                  <input
                    type="number"
                    value={membershipPrice}
                    onChange={(e) => setMembershipPrice(parseInt(e.target.value) || 15)}
                    min="1"
                    max="1000"
                    className="flex-1 px-3 py-2 bg-background border rounded-xl focus:outline-none focus:ring-2 focus:ring-primary"
                  />
                  <button
                    onClick={handleSaveMembershipPrice}
                    className="px-4 py-2 bg-primary text-primary-foreground rounded-xl hover:bg-primary/90 transition-colors"
                  >
                    Kaydet
                  </button>
                </div>
                <p className="text-xs text-muted-foreground mt-1">
                  Üyelik yenileme durumunda eklenecek tutar
                </p>
              </div>

              {/* Sound Selection */}
              <div>
                <label className="text-sm font-medium text-muted-foreground mb-2 block">
                  Bildirim Sesi
                </label>
                
                {/* Preset Sounds */}
                <div className="space-y-2 mb-3">
                  <p className="text-xs text-muted-foreground">Hazır Sesler:</p>
                  <div className="grid grid-cols-2 gap-2">
                    {[
                      { file: 'moneyismoney.mp3', name: 'Money is Money' },
                      { file: 'maykıl.mp3', name: 'Maykıl' },
                      { file: 'nice-ass-amigo.mp3', name: 'Nice Ass' },
                      { file: 'follower-sound-stream.mp3', name: 'Follower' },
                      { file: 'cig-kofteci-ali-usta-limon-sever-misin-cocuk-adam_WEB6l6K.mp3', name: 'Limon Sever' },
                      { file: 'umidi-noluyo-lan_EdvjXSc.mp3', name: 'Noluyo Lan' }
                    ].map((sound) => (
                      <button
                        key={sound.file}
                        onClick={() => handleSelectPresetSound(sound.file)}
                        className={`p-2 text-xs rounded-lg border transition-colors ${
                          selectedSound === sound.file 
                            ? 'bg-primary text-primary-foreground border-primary' 
                            : 'bg-background hover:bg-accent border-border'
                        }`}
                      >
                        {sound.name}
                      </button>
                    ))}
                  </div>
                </div>

                {/* Custom Sound Upload */}
                <button
                  onClick={handleChangeDonationSound}
                  className="w-full py-2 bg-secondary hover:bg-secondary/80 text-secondary-foreground rounded-xl font-medium flex items-center justify-center gap-2 transition-all"
                >
                  <Volume2 className="w-4 h-4" />
                  Kendi Ses Dosyamı Yükle
                </button>
              </div>
            </div>
          )}
        </div>

        {/* Status */}
        {status && (
          <div className="bg-blue-500/10 border border-blue-500/20 rounded-2xl p-4">
            <p className="text-sm text-blue-600 dark:text-blue-400 font-medium">
              {status}
            </p>
          </div>
        )}

        {/* Stats */}
        {isMonitoring && (
          <div className="grid grid-cols-3 gap-3">
            <div className="bg-gradient-to-br from-green-500/10 to-green-600/10 border border-green-500/20 rounded-2xl p-4">
              <div className="flex items-center gap-2 mb-2">
                <DollarSign className="w-4 h-4 text-green-600" />
                <span className="text-xs text-muted-foreground">Toplam</span>
              </div>
              <p className="text-xl font-bold text-green-600">
                ₺{totalToday.toFixed(2)}
              </p>
            </div>

            <div className="bg-gradient-to-br from-blue-500/10 to-blue-600/10 border border-blue-500/20 rounded-2xl p-4">
              <div className="flex items-center gap-2 mb-2">
                <Users className="w-4 h-4 text-blue-600" />
                <span className="text-xs text-muted-foreground">Bağış</span>
              </div>
              <p className="text-xl font-bold text-blue-600">
                {countToday}
              </p>
            </div>

            <div className="bg-gradient-to-br from-purple-500/10 to-purple-600/10 border border-purple-500/20 rounded-2xl p-4">
              <div className="flex items-center gap-2 mb-2">
                <TrendingUp className="w-4 h-4 text-purple-600" />
                <span className="text-xs text-muted-foreground">Ort.</span>
              </div>
              <p className="text-xl font-bold text-purple-600">
                ₺{countToday > 0 ? (totalToday / countToday).toFixed(2) : '0.00'}
              </p>
            </div>
          </div>
        )}

        {/* Recent Super Chats */}
        {recentChats.length > 0 && (
          <div className="space-y-3">
            <h2 className="text-lg font-semibold">Son Bagislar</h2>
            <div className="space-y-2">
              {recentChats.map((chat, index) => (
                <div
                  key={chat.id}
                  className="bg-card border rounded-2xl p-4 space-y-2 animate-bounce-in hover:shadow-md transition-all duration-200 cursor-pointer hover:bg-accent/30 group"
                  style={{ animationDelay: `${index * 100}ms` }}
                  onClick={() => {
                    setSelectedUser({ name: chat.authorName, channelId: chat.authorName });
                    setShowAddBalance(true);
                  }}
                >
                  <div className="flex items-center justify-between">
                    <span className="font-semibold group-hover:text-primary transition-colors">{chat.authorName}</span>
                    <div className="flex items-center gap-2">
                      <span className="text-sm font-bold text-green-600">
                        {chat.amountDisplay}
                      </span>
                      {chat.message.includes('[Super Sticker]') && (
                        <span className="text-xs bg-purple-500/10 text-purple-600 px-2 py-1 rounded-full animate-fade-in-up">
                          Sticker
                        </span>
                      )}
                      {chat.message.includes('[Üyelik Hediyesi]') && (
                        <span className="text-xs bg-blue-500/10 text-blue-600 px-2 py-1 rounded-full animate-fade-in-up">
                          Üyelik
                        </span>
                      )}
                      {!chat.message.includes('[') && (
                        <span className="text-xs bg-yellow-500/10 text-yellow-600 px-2 py-1 rounded-full animate-fade-in-up">
                          Super Chat
                        </span>
                      )}
                      <span className="text-xs bg-green-500/10 text-green-600 px-1.5 py-0.5 rounded-full opacity-0 group-hover:opacity-100 transition-opacity">
                        Tıkla
                      </span>
                    </div>
                  </div>
                  {chat.message && !chat.message.startsWith('[') && (
                    <p className="text-sm text-muted-foreground">{chat.message}</p>
                  )}
                  <p className="text-xs text-muted-foreground">
                    {chat.timestamp.toLocaleTimeString('tr-TR')}
                  </p>
                </div>
              ))}
            </div>
          </div>
        )}

        {/* Normal Chat Messages */}
        {normalChats.length > 0 && (
          <div className="space-y-3">
            <div className="flex items-center justify-between">
              <h2 className="text-lg font-semibold">Canli Chat</h2>
              <span className="text-xs text-muted-foreground bg-muted px-2 py-1 rounded-full">
                {searchQuery ? `${filteredChats.length}/${normalChats.length}` : `${normalChats.length} mesaj`}
              </span>
            </div>
            
            {/* Arama Çubuğu */}
            <div className="relative">
              <input
                type="text"
                value={searchQuery}
                onChange={(e) => handleSearchChange(e.target.value)}
                placeholder="Kullanici adi veya mesaj ara..."
                className="w-full px-4 py-2 pl-10 bg-background border rounded-xl focus:outline-none focus:ring-2 focus:ring-primary text-sm"
              />
              <svg 
                className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-muted-foreground" 
                fill="none" 
                viewBox="0 0 24 24" 
                stroke="currentColor"
              >
                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z" />
              </svg>
              {searchQuery && (
                <button
                  onClick={() => handleSearchChange('')}
                  className="absolute right-3 top-1/2 -translate-y-1/2 text-muted-foreground hover:text-foreground"
                >
                  <svg className="w-4 h-4" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                    <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M6 18L18 6M6 6l12 12" />
                  </svg>
                </button>
              )}
            </div>

            {/* Hızlı Kullanıcı Erişimi - Collapsible */}
            {!searchQuery && getUniqueUsers().length > 0 && (
              <div className="space-y-2">
                <button
                  onClick={() => setShowActiveUsers(!showActiveUsers)}
                  className="flex items-center justify-between w-full text-sm font-medium text-muted-foreground hover:text-foreground transition-colors"
                >
                  <span>Aktif Kullanicilar ({getUniqueUsers().length})</span>
                  <svg 
                    className={`w-4 h-4 transition-transform duration-200 ${showActiveUsers ? 'rotate-180' : ''}`}
                    fill="none" 
                    viewBox="0 0 24 24" 
                    stroke="currentColor"
                  >
                    <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M19 9l-7 7-7-7" />
                  </svg>
                </button>
                
                <div className={`overflow-hidden transition-all duration-300 ease-in-out ${
                  showActiveUsers ? 'max-h-96 opacity-100' : 'max-h-0 opacity-0'
                }`}>
                  <div className="flex flex-wrap gap-2 pt-2">
                    {getUniqueUsers().slice(0, 8).map((user, index) => (
                      <div
                        key={user.name}
                        className="animate-fade-in-up"
                        style={{ animationDelay: `${index * 50}ms` }}
                      >
                        <button
                          onClick={() => handleQuickUserSelect(user.name)}
                          className="flex items-center gap-2 px-3 py-1.5 bg-muted hover:bg-accent rounded-lg text-sm transition-all duration-200 hover:scale-105 hover:shadow-sm"
                        >
                          {user.avatarUrl && (
                            <img 
                              src={user.avatarUrl} 
                              alt={user.name}
                              className="w-4 h-4 rounded-full"
                            />
                          )}
                          <span className="font-medium">{user.name}</span>
                          <span className="text-xs text-muted-foreground bg-background px-1.5 py-0.5 rounded-full transition-colors">
                            {user.messageCount}
                          </span>
                        </button>
                      </div>
                    ))}
                  </div>
                </div>
              </div>
            )}

            {/* Arama Sonuçları */}
            {searchQuery && filteredChats.length === 0 && (
              <div className="text-center py-8 text-muted-foreground">
                <svg className="w-12 h-12 mx-auto mb-2 opacity-50" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z" />
                </svg>
                <p className="text-sm">"{searchQuery}" icin sonuc bulunamadi</p>
              </div>
            )}
            
            {/* Chat Listesi */}
            <div className="max-h-96 overflow-y-auto space-y-2 custom-scrollbar smooth-scroll">
              {(searchQuery ? filteredChats : normalChats).map((chat, index) => (
                <div
                  key={chat.id}
                  className="bg-card border rounded-xl p-3 hover:bg-accent/50 transition-all duration-200 cursor-pointer group animate-slide-in-right hover:scale-[1.02] hover:shadow-sm"
                  style={{ animationDelay: `${index * 30}ms` }}
                  onClick={() => {
                    if (chat.authorChannelId) {
                      setSelectedUser({ name: chat.authorName, channelId: chat.authorChannelId });
                      setShowAddBalance(true);
                    } else {
                      toast.info('Bu kullanici icin kanal ID bulunamadi');
                    }
                  }}
                >
                  <div className="flex items-start gap-3">
                    {chat.avatarUrl && (
                      <img 
                        src={chat.avatarUrl} 
                        alt={chat.authorName}
                        className="w-8 h-8 rounded-full flex-shrink-0 transition-transform duration-200 group-hover:scale-110"
                      />
                    )}
                    <div className="flex-1 min-w-0">
                      <div className="flex items-center gap-2 mb-1">
                        <span className="font-medium text-sm text-primary group-hover:text-primary/80 transition-colors duration-200">
                          {searchQuery ? (
                            <HighlightText text={chat.authorName} highlight={searchQuery} />
                          ) : (
                            chat.authorName
                          )}
                        </span>
                        <span className="text-xs text-muted-foreground transition-colors duration-200">
                          {chat.timestamp.toLocaleTimeString('tr-TR')}
                        </span>
                        {chat.authorChannelId && (
                          <span className="text-xs bg-green-500/10 text-green-600 px-1.5 py-0.5 rounded-full transition-all duration-200 group-hover:bg-green-500/20">
                            Tikla
                          </span>
                        )}
                      </div>
                      <p className="text-sm text-muted-foreground break-words leading-relaxed transition-colors duration-200">
                        {searchQuery ? (
                          <HighlightText text={chat.message} highlight={searchQuery} />
                        ) : (
                          chat.message
                        )}
                      </p>
                    </div>
                  </div>
                </div>
              ))}
            </div>
            
            <div className="text-xs text-muted-foreground text-center p-2 bg-muted/50 rounded-xl">
              Kullanicilara tikla bakiye ve kredi ekle
            </div>
          </div>
        )}

        {/* Add Balance Modal */}
        {showAddBalance && selectedUser && (
          <AddBalanceModal
            user={selectedUser}
            onClose={() => {
              setShowAddBalance(false);
              setSelectedUser(null);
              setManualAmount('');
            }}
            onAddBalance={handleManualAddBalance}
            amount={manualAmount}
            setAmount={setManualAmount}
          />
        )}

        {/* Info */}
        <div className="bg-muted/50 rounded-2xl p-4 space-y-2">
          <h3 className="font-semibold text-sm">Nasil Calisir?</h3>
          <ul className="text-xs text-muted-foreground space-y-1">
            <li>YouTube canli yayin URL'sini girin</li>
            <li>Baslat butonuna tiklayin</li>
            <li>Super Chat, Super Sticker ve Uyelik Hediyeleri otomatik bakiyenize eklenir</li>
            <li>Normal chat mesajlarina tiklayarak kullanicilara bakiye ekleyin</li>
            <li>Tum dunya para birimleri desteklenir</li>
            <li>1 Uyelik = 15 TL olarak hesaplanir</li>
            <li>Bagis geldiginde bildirim sesi calar</li>
            <li>API key gerektirmez, tamamen ucretsiz</li>
          </ul>
        </div>
      </div>
    </div>
  );
}

// Add Balance Modal Component
function AddBalanceModal({ 
  user, 
  onClose,
  onAddBalance,
  amount,
  setAmount
}: { 
  user: { name: string; channelId?: string }; 
  onClose: () => void;
  onAddBalance?: () => void;
  amount?: string;
  setAmount?: (value: string) => void;
}) {
  const [localAmount, setLocalAmount] = useState('');
  const [credits, setCredits] = useState('');
  const [loading, setLoading] = useState(false);
  const [userExists, setUserExists] = useState<boolean | null>(null);

  const currentAmount = amount !== undefined ? amount : localAmount;
  const currentSetAmount = setAmount || setLocalAmount;
  const [userInfo, setUserInfo] = useState<any>(null);

  useEffect(() => {
    checkUserExists();
  }, [user.channelId]);

  const checkUserExists = async () => {
    if (!user.channelId) return;
    
    try {
      // Firebase'de kullaniciyi channelId ile ara
      const userDoc = await getDoc(doc(db, 'users', user.channelId));
      const exists = userDoc.exists();
      setUserExists(exists);
      
      if (exists) {
        const userData = userDoc.data();
        setUserInfo(userData);
      }
    } catch (error) {
      console.error('User check error:', error);
      setUserExists(false);
    }
  };

  const handleAddBalance = async () => {
    if (!user.channelId) {
      toast.error('Kanal ID bulunamadi');
      return;
    }

    const balanceAmount = parseFloat(currentAmount || '0');
    const creditAmount = parseInt(credits);

    if (!balanceAmount && !creditAmount) {
      toast.error('Bakiye veya kredi miktari girin');
      return;
    }

    if (balanceAmount && (balanceAmount <= 0 || balanceAmount > 10000)) {
      toast.error('Bakiye 0-10000 TL arasinda olmali');
      return;
    }

    if (creditAmount && (creditAmount <= 0 || creditAmount > 1000)) {
      toast.error('Kredi 0-1000 arasinda olmali');
      return;
    }

    setLoading(true);

    try {
      const userRef = doc(db, 'users', user.channelId);
      
      // Eger kullanici yoksa olustur
      if (!userExists) {
        await setDoc(userRef, {
          displayName: user.name,
          channelId: user.channelId,
          balance: balanceAmount || 0,
          credits: creditAmount || 0,
          createdAt: new Date(),
          createdBy: 'youtube_admin',
          isActive: true
        });
      } else {
        // Varsa guncelle
        const updates: any = {};
        if (balanceAmount > 0) {
          updates.balance = increment(balanceAmount);
        }
        if (creditAmount > 0) {
          updates.credits = increment(creditAmount);
        }
        await updateDoc(userRef, updates);
      }

      // Transaction log
      await addDoc(collection(db, 'transactions'), {
        userId: user.channelId,
        type: 'youtube_manual_add',
        amount: balanceAmount || 0,
        credits: creditAmount || 0,
        description: `YouTube Chat'ten manuel ekleme - ${user.name}`,
        timestamp: new Date(),
        addedBy: 'youtube_admin',
        userCreated: !userExists
      });

      const successMsg = userExists 
        ? `${user.name} kullanicisina ${balanceAmount ? `${balanceAmount} TL` : ''} ${creditAmount ? `${creditAmount} kredi` : ''} eklendi`
        : `${user.name} kullanicisi olusturuldu ve ${balanceAmount ? `${balanceAmount} TL` : ''} ${creditAmount ? `${creditAmount} kredi` : ''} eklendi`;
      
      toast.success(successMsg);
      onClose();
    } catch (error: any) {
      console.error('Add balance error:', error);
      toast.error('Bakiye eklenirken hata olustu: ' + error.message);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="fixed inset-0 bg-black/50 flex items-center justify-center z-50 p-4">
      <div className="bg-background rounded-2xl p-6 w-full max-w-md max-h-[90vh] overflow-y-auto">
        <div className="flex items-center justify-between mb-4">
          <h3 className="text-lg font-semibold">Bakiye & Kredi Ekle</h3>
          <button
            onClick={onClose}
            className="p-2 hover:bg-accent rounded-xl transition-colors"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        <div className="space-y-4">
          <div>
            <label className="text-sm font-medium text-muted-foreground">
              Kullanici
            </label>
            <div className="flex items-center gap-2 mt-1">
              <span className="font-medium">{user.name}</span>
              {userExists === true && (
                <span className="text-xs bg-green-500/10 text-green-600 px-2 py-1 rounded-full">
                  Kayitli
                </span>
              )}
              {userExists === false && (
                <span className="text-xs bg-orange-500/10 text-orange-600 px-2 py-1 rounded-full">
                  Yeni
                </span>
              )}
            </div>
            {userInfo && (
              <div className="mt-2 text-xs text-muted-foreground space-y-1">
                <div>Mevcut Bakiye: {userInfo.balance || 0} TL</div>
                <div>Mevcut Kredi: {userInfo.credits || 0}</div>
              </div>
            )}
          </div>

          {userExists === false && (
            <div className="bg-blue-500/10 border border-blue-500/20 rounded-xl p-3">
              <p className="text-sm text-blue-600">
                Bu kullanici henuz uygulamaya kayit olmamis. Yeni profil olusturulacak ve bakiye eklenecek.
              </p>
            </div>
          )}

          <div>
            <label className="text-sm font-medium text-muted-foreground">
              Bakiye (TL)
            </label>
            <input
              type="number"
              value={currentAmount}
              onChange={(e) => currentSetAmount(e.target.value)}
              placeholder="0.00"
              min="0"
              max="10000"
              step="0.01"
              className="w-full px-4 py-3 bg-background border rounded-xl focus:outline-none focus:ring-2 focus:ring-primary mt-1"
            />
          </div>

          <div>
            <label className="text-sm font-medium text-muted-foreground">
              Kredi
            </label>
            <input
              type="number"
              value={credits}
              onChange={(e) => setCredits(e.target.value)}
              placeholder="0"
              min="0"
              max="1000"
              step="1"
              className="w-full px-4 py-3 bg-background border rounded-xl focus:outline-none focus:ring-2 focus:ring-primary mt-1"
            />
          </div>

          <div className="flex gap-3 pt-4">
            <button
              onClick={onClose}
              className="flex-1 py-3 border rounded-xl font-medium hover:bg-accent transition-colors"
            >
              Iptal
            </button>
            <button
              onClick={onAddBalance || handleAddBalance}
              disabled={loading || (!currentAmount && !credits)}
              className="flex-1 py-3 bg-primary text-primary-foreground rounded-xl font-medium hover:bg-primary/90 disabled:opacity-50 disabled:cursor-not-allowed flex items-center justify-center gap-2"
            >
              {loading ? (
                <div className="w-4 h-4 border-2 border-current border-t-transparent rounded-full animate-spin" />
              ) : (
                <Plus className="w-4 h-4" />
              )}
              {userExists ? 'Ekle' : 'Olustur & Ekle'}
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}