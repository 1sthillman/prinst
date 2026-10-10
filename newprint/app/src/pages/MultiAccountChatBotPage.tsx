import React, { useState, useEffect } from 'react';
import { ArrowLeft, Bot, Square, LogIn, Settings, Plus, Trash2, Send } from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import ChatBot from '@/plugins/chatBot';
import { cn } from '@/lib/utils';

interface Account {
  id: string;
  name: string;
  isLoggedIn: boolean;
  isRunning: boolean;
  messageCount: number;
}

const MultiAccountChatBotPage: React.FC = () => {
  const navigate = useNavigate();
  const [youtubeUrl, setYoutubeUrl] = useState('');
  const [accounts, setAccounts] = useState<Account[]>([]);
  const [loadingAccounts, setLoadingAccounts] = useState<Record<string, boolean>>({});
  const [manualMessage, setManualMessage] = useState('');
  const [sendingMessage, setSendingMessage] = useState(false);
  const [startingAll, setStartingAll] = useState(false);

  useEffect(() => {
    loadData();
    
    // ✅ Giriş durumunu periyodik kontrol et
    const interval = setInterval(() => {
      // Sadece accounts varsa kontrol et
      setAccounts(prev => {
        if (prev.length === 0) return prev;
        
        // Her hesabın login durumunu async kontrol et
        Promise.all(
          prev.map(async (account) => {
            try {
              const { loggedIn } = await ChatBot.isAccountLoggedIn({ accountId: account.id });
              return { ...account, isLoggedIn: loggedIn };
            } catch (error) {
              return account;
            }
          })
        ).then(updated => setAccounts(updated));
        
        return prev; // Önce mevcut state'i döndür
      });
    }, 3000); // Her 3 saniyede kontrol et
    
    return () => clearInterval(interval);
  }, []); // ← Boş dependency array, sadece mount'ta çalışır

  const loadData = async () => {
    try {
      // Database'den hesapları yükle
      const { accounts: accountsJson } = await ChatBot.getAccounts();
      
      console.log('🔍 getAccounts response:', accountsJson);
      
      // ✅ Boş veya hatalı JSON'u yakala
      if (!accountsJson) {
        console.log('❌ accountsJson is null/undefined');
        setAccounts([]);
        return;
      }
      
      const parsed = JSON.parse(accountsJson);
      console.log('🔍 Parsed accounts:', parsed);
      
      if (!Array.isArray(parsed)) {
        console.log('❌ parsed is not an array:', typeof parsed);
        setAccounts([]);
        return;
      }
      
      if (parsed.length === 0) {
        console.log('⚠️ parsed array is empty');
        setAccounts([]);
        return;
      }
      
      // Video ID'yi yükle (ilk hesaptan)
      if (parsed.length > 0) {
        const { videoId } = await ChatBot.getVideoId({ botId: parsed[0].id });
        if (videoId) {
          setYoutubeUrl(`https://www.youtube.com/watch?v=${videoId}`);
        }
      }
      
      // ✅ Login durumlarını kontrol et ve TEK SEFERDE state'i güncelle
      const accountsWithStatus = await Promise.all(
        parsed.map(async (acc: any) => {
          try {
            const { loggedIn } = await ChatBot.isAccountLoggedIn({ accountId: acc.id });
            return {
              id: acc.id,
              name: acc.name,
              isLoggedIn: loggedIn,
              isRunning: false,
              messageCount: 0
            };
          } catch (error) {
            console.error(`Login check error for ${acc.id}:`, error);
            return {
              id: acc.id,
              name: acc.name,
              isLoggedIn: false,
              isRunning: false,
              messageCount: 0
            };
          }
        })
      );
      
      console.log('✅ Setting accounts with login status:', accountsWithStatus);
      setAccounts(accountsWithStatus);
      
    } catch (error) {
      console.error('❌ loadData error:', error);
      // Hata olsa bile UI'ı boşaltma
      toast.error('Hesaplar yüklenemedi');
    }
  };

  const addAccount = async () => {
    try {
      const accountNum = accounts.length + 1;
      const result = await ChatBot.addAccount({ 
        name: `Hesap ${accountNum}` 
      });
      
      // ✅ result.accountName yerine result'tan al
      toast.success(`${result.accountName || result.accountId} eklendi`);
      
      // Database'den tüm hesapları tekrar yükle
      await loadData();
    } catch (error: any) {
      toast.error('Hesap eklenemedi: ' + error.message);
      console.error('addAccount error:', error);
    }
  };

  const removeAccount = async (accountId: string) => {
    const account = accounts.find(a => a.id === accountId);
    if (!account) return;

    // Çalışıyorsa durdur
    if (account.isRunning) {
      try {
        await ChatBot.stopService({ botId: accountId, accountId });
      } catch (e) {
        console.error('Stop error:', e);
      }
    }

    // Giriş yapmışsa çıkış yap
    if (account.isLoggedIn) {
      try {
        await ChatBot.logoutAccount({ accountId });
      } catch (e) {
        console.error('Logout error:', e);
      }
    }

    // Database'den sil
    try {
      await ChatBot.removeAccount({ accountId });
      const newAccounts = accounts.filter(a => a.id !== accountId);
      setAccounts(newAccounts);
      toast.success(`${account.name} silindi`);
    } catch (error: any) {
      toast.error('Hesap silinemedi: ' + error.message);
    }
  };

  const handleLoginAccount = async (accountId: string) => {
    setLoadingAccounts(prev => ({ ...prev, [accountId]: true }));
    try {
      await ChatBot.loginAccount({ accountId });
      toast.success('Giriş sayfası açıldı - Giriş yapın');
      
      // Kullanıcı giriş yapana kadar bekle, 30 saniye timeout
      let attempts = 0;
      const check = setInterval(async () => {
        attempts++;
        try {
          const { loggedIn } = await ChatBot.isAccountLoggedIn({ accountId });
          if (loggedIn) {
            setAccounts(prev => prev.map(a => 
              a.id === accountId ? { ...a, isLoggedIn: true } : a
            ));
            setLoadingAccounts(prev => ({ ...prev, [accountId]: false }));
            toast.success(`${accountId} giriş tamamlandı!`);
            clearInterval(check);
          }
        } catch (e) {
          console.error('Login check error:', e);
        }
        
        if (attempts >= 10) { // 30 saniye
          setLoadingAccounts(prev => ({ ...prev, [accountId]: false }));
          clearInterval(check);
        }
      }, 3000);
    } catch (error: any) {
      setLoadingAccounts(prev => ({ ...prev, [accountId]: false }));
      toast.error('Giriş hatası: ' + error.message);
    }
  };
  
  const handleLogoutAccount = async (accountId: string) => {
    try {
      await ChatBot.logoutAccount({ accountId });
      setAccounts(prev => prev.map(a => 
        a.id === accountId ? { ...a, isLoggedIn: false } : a
      ));
      toast.success(`${accountId} çıkış yapıldı`);
    } catch (error: any) {
      toast.error('Çıkış hatası: ' + error.message);
    }
  };

  const handleToggleBot = async (accountId: string, isRunning: boolean) => {
    if (!youtubeUrl.trim()) {
      toast.error('YouTube linki gerekli');
      return;
    }

    const account = accounts.find(a => a.id === accountId);
    if (!account?.isLoggedIn) {
      toast.error('Önce hesaba giriş yapın');
      return;
    }

    const videoId = extractVideoId(youtubeUrl);
    if (!videoId) {
      toast.error('Geçersiz YouTube linki');
      return;
    }

    try {
      if (isRunning) {
        // Durdur
        await ChatBot.stopService({ botId: accountId, accountId: accountId });
        setAccounts(prev => prev.map(a => 
          a.id === accountId ? { ...a, isRunning: false, messageCount: 0 } : a
        ));
        toast.success(`${account.name} durduruldu`);
      } else {
        // Başlat
        await ChatBot.setVideoId({ videoId, botId: accountId });
        await ChatBot.startService({ 
          botId: accountId,
          accountId: accountId,
          videoId 
        });
        setAccounts(prev => prev.map(a => 
          a.id === accountId ? { ...a, isRunning: true } : a
        ));
        toast.success(`${account.name} başlatıldı`);
      }
    } catch (error: any) {
      toast.error('Hata: ' + error.message);
    }
  };

  const extractVideoId = (url: string): string | null => {
    if (!url.includes('/') && !url.includes('?') && url.length === 11) {
      return url;
    }

    let match = url.match(/[?&]v=([a-zA-Z0-9_-]{11})/);
    if (match) return match[1];

    match = url.match(/youtu\.be\/([a-zA-Z0-9_-]{11})/);
    if (match) return match[1];

    match = url.match(/embed\/([a-zA-Z0-9_-]{11})/);
    if (match) return match[1];

    match = url.match(/live\/([a-zA-Z0-9_-]{11})/);
    if (match) return match[1];

    return null;
  };

  const handleStopAll = async () => {
    try {
      await Promise.all(
        accounts.filter(a => a.isRunning).map(a => 
          ChatBot.stopService({ botId: a.id, accountId: a.id })
        )
      );
      setAccounts(prev => prev.map(a => ({ ...a, isRunning: false, messageCount: 0 })));
      toast.success('Tüm botlar durduruldu');
    } catch (error: any) {
      toast.error('Durdurma hatası: ' + error.message);
    }
  };

  const handleSendManualMessage = async () => {
    if (!manualMessage.trim()) {
      toast.error('Mesaj boş olamaz');
      return;
    }

    if (runningCount === 0) {
      toast.error('Önce en az bir bot başlatın');
      return;
    }

    setSendingMessage(true);
    try {
      await ChatBot.sendBroadcastMessage({ message: manualMessage.trim() });
      toast.success(`Mesaj ${runningCount} bota gönderildi`);
      setManualMessage('');
    } catch (error: any) {
      toast.error('Mesaj gönderilemedi: ' + error.message);
    } finally {
      setSendingMessage(false);
    }
  };

  const handleToggleAll = async (shouldStart: boolean) => {
    if (!youtubeUrl.trim()) {
      toast.error('YouTube linki gerekli');
      return;
    }

    const loggedInAccounts = accounts.filter(a => a.isLoggedIn);
    if (loggedInAccounts.length === 0) {
      toast.error('Önce en az bir hesaba giriş yapın');
      return;
    }

    setStartingAll(true);
    
    if (shouldStart) {
      // Her bir bot'u sırayla başlat (switch'leri otomatik toggle et)
      for (const account of loggedInAccounts) {
        if (!account.isRunning) {
          await handleToggleBot(account.id, false);
          // Kısa bir gecikme ekle ki kullanıcı switch'lerin açıldığını görsün
          await new Promise(resolve => setTimeout(resolve, 300));
        }
      }
      toast.success(`${loggedInAccounts.length} bot başlatıldı`);
    } else {
      // Her bir bot'u sırayla durdur (switch'leri otomatik toggle et)
      const runningAccounts = accounts.filter(a => a.isRunning);
      for (const account of runningAccounts) {
        await handleToggleBot(account.id, true);
        // Kısa bir gecikme ekle ki kullanıcı switch'lerin kapandığını görsün
        await new Promise(resolve => setTimeout(resolve, 300));
      }
      toast.success('Tüm botlar durduruldu');
    }
    
    setStartingAll(false);
  };

  const insertPlaceholder = (placeholder: string) => {
    setManualMessage(prev => prev + placeholder);
  };

  const runningCount = accounts.filter(a => a.isRunning).length;

  return (
    <div className="min-h-screen bg-background pb-20">
      {/* Header */}
      <div className="sticky top-0 z-40 bg-background/95 backdrop-blur-lg border-b">
        <div className="flex items-center justify-between p-4">
          <div className="flex items-center gap-3">
            <button
              onClick={() => navigate(-1)}
              className="p-2 hover:bg-accent rounded-xl transition-colors"
            >
              <ArrowLeft className="w-5 h-5" />
            </button>
            <div className="flex items-center gap-2">
              <Bot className="w-6 h-6 text-purple-500" />
              <h1 className="text-xl font-bold">Çoklu Bot Kontrol</h1>
            </div>
          </div>
          
          {runningCount > 0 && (
            <button
              onClick={handleStopAll}
              className="px-4 py-2 bg-red-500 hover:bg-red-600 text-white rounded-xl text-sm font-medium transition-colors flex items-center gap-2"
            >
              <Square className="w-4 h-4" />
              Hepsini Durdur
            </button>
          )}
        </div>
      </div>

      <div className="p-4 space-y-4">
        {/* YouTube URL */}
        <div className="bg-card rounded-2xl p-4 border space-y-3">
          <label className="text-sm font-medium text-muted-foreground">
            YouTube Canlı Yayın URL
          </label>
          <input
            type="text"
            value={youtubeUrl}
            onChange={(e) => setYoutubeUrl(e.target.value)}
            placeholder="https://www.youtube.com/watch?v=..."
            className="w-full px-4 py-3 bg-background border rounded-xl focus:outline-none focus:ring-2 focus:ring-primary"
          />
          <p className="text-xs text-muted-foreground">
            Tüm botlar bu yayına bağlanacak
          </p>
        </div>

        {/* Tümünü Başlat Switch */}
        {accounts.filter(a => a.isLoggedIn).length > 1 && (
          <div className="bg-card rounded-2xl p-4 border">
            <div className="flex items-center justify-between">
              <div>
                <h3 className="font-medium">Tümünü Başlat</h3>
                <p className="text-sm text-muted-foreground mt-1">
                  {accounts.filter(a => a.isLoggedIn).length} giriş yapmış hesap
                </p>
              </div>
              <button
                onClick={() => handleToggleAll(runningCount === 0)}
                disabled={startingAll}
                className={cn(
                  "relative w-14 h-8 rounded-full transition-colors disabled:opacity-50",
                  runningCount > 0 ? "bg-green-500" : "bg-muted"
                )}
              >
                <div className={cn(
                  "absolute top-1 w-6 h-6 bg-white rounded-full shadow-md transition-transform",
                  runningCount > 0 ? "translate-x-7" : "translate-x-1"
                )} />
              </button>
            </div>
          </div>
        )}

        {/* Status Summary */}
        {runningCount > 0 && (
          <div className="bg-green-500/10 border border-green-500/20 rounded-2xl p-4">
            <p className="text-sm text-green-600 dark:text-green-400 font-medium">
              ✅ {runningCount} bot aktif çalışıyor
            </p>
          </div>
        )}

        {/* Manuel Mesaj Gönderme */}
        {runningCount > 0 && (
          <div className="bg-card rounded-2xl p-4 border space-y-3">
            <label className="text-sm font-medium text-muted-foreground">
              Manuel Mesaj Gönder
            </label>
            
            {/* Placeholder Buttons */}
            <div className="flex gap-2 flex-wrap">
              <button
                onClick={() => insertPlaceholder('{user}')}
                className="px-3 py-1 bg-blue-500/10 text-blue-600 dark:text-blue-400 rounded-lg text-sm hover:bg-blue-500/20 transition-colors"
              >
                + {'{user}'}
              </button>
              <button
                onClick={() => insertPlaceholder('{amount}')}
                className="px-3 py-1 bg-green-500/10 text-green-600 dark:text-green-400 rounded-lg text-sm hover:bg-green-500/20 transition-colors"
              >
                + {'{amount}'}
              </button>
            </div>
            
            <div className="flex gap-2">
              <input
                type="text"
                value={manualMessage}
                onChange={(e) => setManualMessage(e.target.value)}
                onKeyPress={(e) => e.key === 'Enter' && !sendingMessage && handleSendManualMessage()}
                placeholder="Örn: Teşekkürler {user}! {amount} TL bağış için sağol!"
                disabled={sendingMessage}
                className="flex-1 px-4 py-3 bg-background border rounded-xl focus:outline-none focus:ring-2 focus:ring-primary disabled:opacity-50"
              />
              <button
                onClick={handleSendManualMessage}
                disabled={sendingMessage || !manualMessage.trim()}
                className="px-6 py-3 bg-primary text-primary-foreground rounded-xl font-medium hover:bg-primary/90 transition-colors disabled:opacity-50 disabled:cursor-not-allowed flex items-center gap-2"
              >
                <Send className="w-4 h-4" />
                {sendingMessage ? 'Gönderiliyor...' : 'Gönder'}
              </button>
            </div>
            <p className="text-xs text-muted-foreground">
              💬 {runningCount} aktif bot bu mesajı gönderecek • {'{user}'} ve {'{amount}'} otomatik değiştirilir
            </p>
          </div>
        )}

        {/* Accounts List */}
        <div className="space-y-3">
          <div className="flex items-center justify-between px-1">
            <h2 className="text-lg font-semibold">Hesaplar</h2>
            <button
              onClick={addAccount}
              className="flex items-center gap-2 px-3 py-2 bg-primary text-primary-foreground rounded-xl text-sm font-medium hover:bg-primary/90 transition-colors"
            >
              <Plus className="w-4 h-4" />
              Hesap Ekle
            </button>
          </div>
          
          {accounts.map((account) => (
            <div
              key={account.id}
              className={cn(
                "bg-card rounded-2xl p-4 border transition-all",
                account.isRunning && "border-green-500/50 bg-green-500/5"
              )}
            >
              <div className="flex items-center justify-between mb-3">
                <div className="flex items-center gap-3">
                  <div className={cn(
                    "w-10 h-10 rounded-full flex items-center justify-center",
                    account.isRunning ? "bg-green-500/20" : "bg-muted"
                  )}>
                    <Bot className={cn(
                      "w-5 h-5",
                      account.isRunning ? "text-green-600" : "text-muted-foreground"
                    )} />
                  </div>
                  <div>
                    <h3 className="font-medium">{account.name}</h3>
                    <div className="flex items-center gap-2 mt-0.5">
                      {account.isLoggedIn ? (
                        <span className="text-xs text-green-600 dark:text-green-400 flex items-center gap-1">
                          <div className="w-1.5 h-1.5 bg-green-500 rounded-full" />
                          Giriş yapıldı
                        </span>
                      ) : (
                        <span className="text-xs text-yellow-600 dark:text-yellow-400 flex items-center gap-1">
                          <div className="w-1.5 h-1.5 bg-yellow-500 rounded-full" />
                          Giriş gerekli
                        </span>
                      )}
                      {account.isRunning && (
                        <span className="text-xs text-muted-foreground">
                          • {account.messageCount} mesaj
                        </span>
                      )}
                    </div>
                  </div>
                </div>

                {/* Toggle Switch */}
                <button
                  onClick={() => handleToggleBot(account.id, account.isRunning)}
                  disabled={!account.isLoggedIn && !account.isRunning}
                  className={cn(
                    "relative w-14 h-8 rounded-full transition-colors disabled:opacity-50",
                    account.isRunning ? "bg-green-500" : "bg-muted"
                  )}
                >
                  <div className={cn(
                    "absolute top-1 w-6 h-6 bg-white rounded-full shadow-md transition-transform",
                    account.isRunning ? "translate-x-7" : "translate-x-1"
                  )} />
                </button>
              </div>

              {/* Actions */}
              <div className="flex gap-2">
                {!account.isLoggedIn ? (
                  <button
                    onClick={() => handleLoginAccount(account.id)}
                    disabled={loadingAccounts[account.id]}
                    className="flex-1 py-2 px-4 bg-blue-500 hover:bg-blue-600 text-white rounded-xl text-sm font-medium transition-colors flex items-center justify-center gap-2 disabled:opacity-50"
                  >
                    <LogIn className="w-4 h-4" />
                    {loadingAccounts[account.id] ? 'Bekleniyor...' : 'Giriş Yap'}
                  </button>
                ) : (
                  <button
                    onClick={() => handleLogoutAccount(account.id)}
                    className="flex-1 py-2 px-4 bg-red-500/10 hover:bg-red-500/20 text-red-600 rounded-xl text-sm font-medium transition-colors flex items-center justify-center gap-2"
                  >
                    Çıkış Yap
                  </button>
                )}
                
                <button
                  onClick={() => navigate(`/chatbot/${account.id}`)}
                  className="py-2 px-4 bg-secondary hover:bg-secondary/80 text-secondary-foreground rounded-xl text-sm font-medium transition-colors flex items-center justify-center gap-2"
                >
                  <Settings className="w-4 h-4" />
                  Ayarlar
                </button>
                
                {accounts.length > 1 && (
                  <button
                    onClick={() => removeAccount(account.id)}
                    disabled={account.isRunning}
                    className="py-2 px-3 bg-red-500/10 hover:bg-red-500/20 text-red-600 rounded-xl text-sm font-medium transition-colors disabled:opacity-50"
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                )}
              </div>
            </div>
          ))}
        </div>

        {/* Info */}
        <div className="bg-blue-500/10 border border-blue-500/20 rounded-2xl p-4">
          <p className="text-sm text-blue-600 dark:text-blue-400">
            💡 İstediğiniz kadar hesap ekleyebilirsiniz. Her hesap ayrı process'te çalışır.
          </p>
        </div>
      </div>
    </div>
  );
};

export default MultiAccountChatBotPage;
