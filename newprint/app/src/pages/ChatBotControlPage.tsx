import React, { useState, useEffect } from 'react';
import { ArrowLeft, Play, Square, Bot, ChevronDown, ChevronUp, Plus, X, Search, Clock, DollarSign, MessageSquare, Settings, Users } from 'lucide-react';
import { useNavigate, useParams } from 'react-router-dom';
import { toast } from 'sonner';
import ChatBot from '@/plugins/chatBot';
import { cn } from '@/lib/utils';

interface Command {
  id: string;
  trigger: string;
  response: string;
  triggerType: 'exact' | 'contains' | 'starts_with' | 'regex';
  cooldownSeconds: number;
  modOnly: boolean;
  enabled: boolean;
}

interface ScheduledMessage {
  id: string;
  message: string;
  intervalSeconds: number;
  enabled: boolean;
  lastSentMs: number;
}

interface DonationResponse {
  id: string;
  type: 'superchat' | 'supersticker' | 'membership' | 'membership_gift' | 'membership_renewal';
  minAmount: number;
  response: string;
  enabled: boolean;
}

const ChatBotControlPage: React.FC = () => {
  const navigate = useNavigate();
  const { accountId } = useParams<{ accountId?: string }>();
  const [youtubeUrl, setYoutubeUrl] = useState('');
  const [isServiceRunning, setIsServiceRunning] = useState(false);
  
  // Account management
  const [currentAccountId, setCurrentAccountId] = useState(accountId || 'default');
  const [isAccountLoggedIn, setIsAccountLoggedIn] = useState(false);
  
  // Collapsible sections
  const [showCommands, setShowCommands] = useState(true);
  const [showScheduled, setShowScheduled] = useState(false);
  const [showDonations, setShowDonations] = useState(false);
  
  // Commands
  const [commands, setCommands] = useState<Command[]>([]);
  const [showAddCommand, setShowAddCommand] = useState(false);
  const [editingCommand, setEditingCommand] = useState<Command | null>(null);
  const [searchQuery, setSearchQuery] = useState('');
  const [newTrigger, setNewTrigger] = useState('');
  const [newResponse, setNewResponse] = useState('');
  const [newType, setNewType] = useState<'exact' | 'contains' | 'starts_with' | 'regex'>('exact');
  const [newCooldown, setNewCooldown] = useState(10);
  const [newModOnly, setNewModOnly] = useState(false);
  
  // Scheduled messages
  const [scheduledMessages, setScheduledMessages] = useState<ScheduledMessage[]>([]);
  const [showAddScheduled, setShowAddScheduled] = useState(false);
  const [editingScheduled, setEditingScheduled] = useState<ScheduledMessage | null>(null);
  const [newScheduledMessage, setNewScheduledMessage] = useState('');
  const [newScheduledInterval, setNewScheduledInterval] = useState(60);
  const [newScheduledUnit, setNewScheduledUnit] = useState<'seconds' | 'minutes' | 'hours'>('minutes');
  
  // Donation responses
  const [donationResponses, setDonationResponses] = useState<DonationResponse[]>([]);
  const [showAddDonation, setShowAddDonation] = useState(false);
  const [editingDonation, setEditingDonation] = useState<DonationResponse | null>(null);
  const [newDonationType, setNewDonationType] = useState<'superchat' | 'supersticker' | 'membership' | 'membership_gift' | 'membership_renewal'>('superchat');
  const [newDonationMinAmount, setNewDonationMinAmount] = useState(0);
  const [newDonationResponse, setNewDonationResponse] = useState('');

  useEffect(() => {
    loadData();
  }, []);

  useEffect(() => {
    checkAccountLogin();
  }, [currentAccountId]);

  const checkAccountLogin = async () => {
    try {
      const { loggedIn } = await ChatBot.isAccountLoggedIn({ accountId: currentAccountId });
      setIsAccountLoggedIn(loggedIn);
    } catch (error) {
      console.error('Check account login error:', error);
      setIsAccountLoggedIn(false);
    }
  };

  const loadData = async () => {
    try {
      const { videoId } = await ChatBot.getVideoId({ botId: currentAccountId });
      if (videoId) {
        setYoutubeUrl(`https://www.youtube.com/watch?v=${videoId}`);
      }
      
      const { isRunning } = await ChatBot.isServiceRunning();
      setIsServiceRunning(isRunning);
      
      await Promise.all([
        loadCommands(),
        loadScheduledMessages(),
        loadDonationResponses()
      ]);
    } catch (error) {
      console.error('Load error:', error);
    }
  };

  const loadCommands = async () => {
    try {
      const { commands: commandsJson } = await ChatBot.getCommands({ botId: currentAccountId });
      
      if (commandsJson) {
        // JSON string'i parse et
        const commandsObj = JSON.parse(commandsJson);
        const commandsArray: Command[] = [];
        
        // Object'i array'e çevir
        for (const trigger in commandsObj) {
          const cmd = commandsObj[trigger];
          commandsArray.push({
            id: trigger,
            trigger: cmd.trigger,
            response: cmd.response,
            triggerType: cmd.triggerType || 'exact',
            cooldownSeconds: cmd.cooldownSeconds || 10,
            modOnly: cmd.modOnly || false,
            enabled: cmd.enabled !== false
          });
        }
        
        setCommands(commandsArray);
      } else {
        // ✅ Varsayılan komutlar ekle
        const defaultCommands: Command[] = [
          {
            id: '!komutlar',
            trigger: '!komutlar',
            response: 'Mevcut komutlar: !discord, !instagram, !youtube',
            triggerType: 'exact',
            cooldownSeconds: 30,
            modOnly: false,
            enabled: true
          },
          {
            id: '!discord',
            trigger: '!discord',
            response: 'Discord sunucumuza katıl: discord.gg/example',
            triggerType: 'exact',
            cooldownSeconds: 60,
            modOnly: false,
            enabled: true
          },
          {
            id: '!instagram',
            trigger: '!instagram',
            response: 'Instagram: @example',
            triggerType: 'exact',
            cooldownSeconds: 60,
            modOnly: false,
            enabled: true
          }
        ];
        setCommands(defaultCommands);
        await syncCommandsToAndroid(defaultCommands);
      }
    } catch (error) {
      console.error('Load commands error:', error);
    }
  };

  const loadScheduledMessages = async () => {
    try {
      const { messages: messagesJson } = await ChatBot.getScheduledMessages({ botId: currentAccountId });
      if (messagesJson) {
        const messagesArray = JSON.parse(messagesJson);
        setScheduledMessages(messagesArray);
      }
    } catch (error) {
      console.error('Load scheduled messages error:', error);
    }
  };

  const loadDonationResponses = async () => {
    try {
      const { responses: responsesJson } = await ChatBot.getDonationResponses({ botId: currentAccountId });
      if (responsesJson) {
        const responsesArray = JSON.parse(responsesJson);
        setDonationResponses(responsesArray);
      } else {
        // ✅ Varsayılan bağış yanıtları ekle
        const defaultResponses: DonationResponse[] = [
          {
            id: 'superchat_10',
            type: 'superchat',
            minAmount: 10,
            response: 'Teşekkürler {user}! {amount} TL Super Chat için çok sağol! ❤️',
            enabled: true
          },
          {
            id: 'superchat_50',
            type: 'superchat',
            minAmount: 50,
            response: 'Vay be {user}! {amount} TL Super Chat! Çok teşekkür ederim! 🎉',
            enabled: true
          },
          {
            id: 'superchat_100',
            type: 'superchat',
            minAmount: 100,
            response: 'EFSANE! {user} {amount} TL Super Chat attı! Kralsın! 👑',
            enabled: true
          },
          {
            id: 'membership',
            type: 'membership',
            minAmount: 0,
            response: 'Hoş geldin {user}! Üye olduğun için teşekkürler! 🎊',
            enabled: true
          },
          {
            id: 'supersticker',
            type: 'supersticker',
            minAmount: 0,
            response: 'Teşekkürler {user}! {amount} TL Super Sticker için sağol! 🎨',
            enabled: true
          }
        ];
        setDonationResponses(defaultResponses);
        await syncDonationResponsesToAndroid(defaultResponses);
      }
    } catch (error) {
      console.error('Load donation responses error:', error);
    }
  };

  const syncCommandsToAndroid = async (newCommands: Command[]) => {
    try {
      const commandsObj: any = {};
      newCommands.forEach(cmd => {
        commandsObj[cmd.trigger] = {
          trigger: cmd.trigger,
          response: cmd.response,
          triggerType: cmd.triggerType,
          cooldownSeconds: cmd.cooldownSeconds,
          modOnly: cmd.modOnly,
          enabled: cmd.enabled,
          lastUsedMs: 0
        };
      });
      
      await ChatBot.syncCommands({ commands: JSON.stringify(commandsObj), botId: currentAccountId });
      setCommands(newCommands);
      toast.success('Komutlar kaydedildi');
    } catch (error) {
      console.error('Sync commands error:', error);
      toast.error('Komutlar kaydedilemedi');
    }
  };

  const syncScheduledMessagesToAndroid = async (messages: ScheduledMessage[]) => {
    try {
      await ChatBot.syncScheduledMessages({ messages: JSON.stringify(messages), botId: currentAccountId });
      setScheduledMessages(messages);
      toast.success('Zamanlanmış mesajlar kaydedildi');
    } catch (error) {
      console.error('Sync scheduled messages error:', error);
      toast.error('Zamanlanmış mesajlar kaydedilemedi');
    }
  };

  const syncDonationResponsesToAndroid = async (responses: DonationResponse[]) => {
    try {
      await ChatBot.syncDonationResponses({ responses: JSON.stringify(responses), botId: currentAccountId });
      setDonationResponses(responses);
      toast.success('Bağış yanıtları kaydedildi');
    } catch (error) {
      console.error('Sync donation responses error:', error);
      toast.error('Bağış yanıtları kaydedilemedi');
    }
  };

  const handleStartBot = async () => {
    if (!youtubeUrl.trim()) {
      toast.error('YouTube linki gerekli');
      return;
    }

    if (!isAccountLoggedIn) {
      toast.error('Önce hesaba giriş yapın');
      return;
    }

    const videoId = extractVideoId(youtubeUrl);
    if (!videoId) {
      toast.error('Geçersiz YouTube linki');
      return;
    }

    try {
      await ChatBot.setVideoId({ videoId, botId: currentAccountId });
      await ChatBot.startService({ 
        botId: currentAccountId,
        accountId: currentAccountId,
        videoId 
      });
      setIsServiceRunning(true);
      toast.success('Chat Bot başlatıldı');
    } catch (error: any) {
      toast.error('Başlatma hatası: ' + error.message);
    }
  };

  const handleStopBot = async () => {
    try {
      await ChatBot.stopService({ botId: currentAccountId });
      setIsServiceRunning(false);
      toast.success('Bot durduruldu');
    } catch (error: any) {
      toast.error('Durdurma hatası: ' + error.message);
    }
  };

  const handleLoginAccount = async () => {
    try {
      await ChatBot.loginAccount({ accountId: currentAccountId });
      toast.success('Giriş sayfası açıldı - Lütfen Google hesabınızla giriş yapın');
      
      // ✅ Yeni: Her 3 saniyede bir kontrol et, 2 dakika boyunca
      let attempts = 0;
      const interval = setInterval(async () => {
        attempts++;
        try {
          const { loggedIn } = await ChatBot.isAccountLoggedIn({ 
            accountId: currentAccountId 
          });
          if (loggedIn) {
            setIsAccountLoggedIn(true);
            toast.success('Giriş başarılı!');
            clearInterval(interval);
          }
        } catch (error) {
          console.error('Check login error:', error);
        }
        if (attempts >= 40) clearInterval(interval); // 2 dakika sonra bırak
      }, 3000);
      
    } catch (error: any) {
      toast.error('Giriş hatası: ' + error.message);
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

    match = url.match(/shorts\/([a-zA-Z0-9_-]{11})/);
    if (match) return match[1];

    match = url.match(/\/v\/([a-zA-Z0-9_-]{11})/);
    if (match) return match[1];

    return null;
  };

  // Command handlers
  const handleAddCommand = async () => {
    if (!newTrigger.trim() || !newResponse.trim()) {
      toast.error('Trigger ve response boş olamaz');
      return;
    }

    const newCommand: Command = {
      id: Date.now().toString(),
      trigger: newTrigger.trim(),
      response: newResponse.trim(),
      triggerType: newType,
      cooldownSeconds: newCooldown,
      modOnly: newModOnly,
      enabled: true
    };

    await syncCommandsToAndroid([...commands, newCommand]);
    resetCommandForm();
  };

  const handleUpdateCommand = async () => {
    if (!editingCommand) return;

    const updated = commands.map(cmd => 
      cmd.id === editingCommand.id
        ? { ...cmd, trigger: newTrigger.trim(), response: newResponse.trim(), triggerType: newType, cooldownSeconds: newCooldown, modOnly: newModOnly }
        : cmd
    );
    await syncCommandsToAndroid(updated);
    resetCommandForm();
  };

  const handleDeleteCommand = async (id: string) => {
    const updated = commands.filter(cmd => cmd.id !== id);
    await syncCommandsToAndroid(updated);
  };

  const handleToggleCommand = async (id: string) => {
    const updated = commands.map(cmd =>
      cmd.id === id ? { ...cmd, enabled: !cmd.enabled } : cmd
    );
    await syncCommandsToAndroid(updated);
  };

  const handleEditCommand = (cmd: Command) => {
    setEditingCommand(cmd);
    setNewTrigger(cmd.trigger);
    setNewResponse(cmd.response);
    setNewType(cmd.triggerType);
    setNewCooldown(cmd.cooldownSeconds);
    setNewModOnly(cmd.modOnly);
    setShowAddCommand(true);
  };

  const resetCommandForm = () => {
    setEditingCommand(null);
    setNewTrigger('');
    setNewResponse('');
    setNewType('exact');
    setNewCooldown(10);
    setNewModOnly(false);
    setShowAddCommand(false);
  };

  // Scheduled message handlers
  const handleAddScheduledMessage = async () => {
    if (!newScheduledMessage.trim()) {
      toast.error('Mesaj boş olamaz');
      return;
    }
    
    let intervalSeconds = newScheduledInterval;
    if (newScheduledUnit === 'minutes') intervalSeconds *= 60;
    else if (newScheduledUnit === 'hours') intervalSeconds *= 3600;
    
    const newMsg: ScheduledMessage = {
      id: Date.now().toString(),
      message: newScheduledMessage.trim(),
      intervalSeconds,
      enabled: true,
      lastSentMs: 0
    };
    
    await syncScheduledMessagesToAndroid([...scheduledMessages, newMsg]);
    resetScheduledForm();
  };

  const handleUpdateScheduledMessage = async () => {
    if (!editingScheduled) return;
    
    let intervalSeconds = newScheduledInterval;
    if (newScheduledUnit === 'minutes') intervalSeconds *= 60;
    else if (newScheduledUnit === 'hours') intervalSeconds *= 3600;
    
    const updated = scheduledMessages.map(msg =>
      msg.id === editingScheduled.id
        ? { ...msg, message: newScheduledMessage.trim(), intervalSeconds }
        : msg
    );
    await syncScheduledMessagesToAndroid(updated);
    resetScheduledForm();
  };

  const handleDeleteScheduledMessage = async (id: string) => {
    const updated = scheduledMessages.filter(msg => msg.id !== id);
    await syncScheduledMessagesToAndroid(updated);
  };

  const handleToggleScheduledMessage = async (id: string) => {
    const updated = scheduledMessages.map(msg =>
      msg.id === id ? { ...msg, enabled: !msg.enabled } : msg
    );
    await syncScheduledMessagesToAndroid(updated);
  };

  const handleEditScheduledMessage = (msg: ScheduledMessage) => {
    setEditingScheduled(msg);
    setNewScheduledMessage(msg.message);
    
    let interval = msg.intervalSeconds;
    let unit: 'seconds' | 'minutes' | 'hours' = 'seconds';
    
    if (interval % 3600 === 0) {
      interval = interval / 3600;
      unit = 'hours';
    } else if (interval % 60 === 0) {
      interval = interval / 60;
      unit = 'minutes';
    }
    
    setNewScheduledInterval(interval);
    setNewScheduledUnit(unit);
    setShowAddScheduled(true);
  };

  const resetScheduledForm = () => {
    setEditingScheduled(null);
    setNewScheduledMessage('');
    setNewScheduledInterval(60);
    setNewScheduledUnit('minutes');
    setShowAddScheduled(false);
  };

  const formatInterval = (seconds: number): string => {
    if (seconds < 60) return `${seconds}s`;
    if (seconds < 3600) return `${Math.floor(seconds / 60)}dk`;
    return `${Math.floor(seconds / 3600)}sa`;
  };

  // Donation response handlers
  const handleAddDonationResponse = async () => {
    if (!newDonationResponse.trim()) {
      toast.error('Yanıt boş olamaz');
      return;
    }
    
    const newResp: DonationResponse = {
      id: Date.now().toString(),
      type: newDonationType,
      minAmount: newDonationMinAmount,
      response: newDonationResponse.trim(),
      enabled: true
    };
    
    await syncDonationResponsesToAndroid([...donationResponses, newResp]);
    resetDonationForm();
  };

  const handleUpdateDonationResponse = async () => {
    if (!editingDonation) return;
    
    const updated = donationResponses.map(resp =>
      resp.id === editingDonation.id
        ? { ...resp, type: newDonationType, minAmount: newDonationMinAmount, response: newDonationResponse.trim() }
        : resp
    );
    await syncDonationResponsesToAndroid(updated);
    resetDonationForm();
  };

  const handleDeleteDonationResponse = async (id: string) => {
    const updated = donationResponses.filter(resp => resp.id !== id);
    await syncDonationResponsesToAndroid(updated);
  };

  const handleToggleDonationResponse = async (id: string) => {
    const updated = donationResponses.map(resp =>
      resp.id === id ? { ...resp, enabled: !resp.enabled } : resp
    );
    await syncDonationResponsesToAndroid(updated);
  };

  const handleEditDonationResponse = (resp: DonationResponse) => {
    setEditingDonation(resp);
    setNewDonationType(resp.type);
    setNewDonationMinAmount(resp.minAmount);
    setNewDonationResponse(resp.response);
    setShowAddDonation(true);
  };

  const resetDonationForm = () => {
    setEditingDonation(null);
    setNewDonationType('superchat');
    setNewDonationMinAmount(0);
    setNewDonationResponse('');
    setShowAddDonation(false);
  };

  const getDonationTypeLabel = (type: string): string => {
    switch (type) {
      case 'superchat': return 'Super Chat';
      case 'supersticker': return 'Super Sticker';
      case 'membership': return 'Uyelik';
      case 'membership_gift': return 'Uyelik Hediyesi';
      case 'membership_renewal': return 'Uyelik Yenileme';
      default: return type;
    }
  };

  const getTriggerTypeLabel = (type: string) => {
    switch (type) {
      case 'exact': return 'Tam Eslesme';
      case 'contains': return 'Icerir';
      case 'starts_with': return 'Baslar';
      case 'regex': return 'Regex';
      default: return type;
    }
  };

  const filteredCommands = commands.filter(cmd =>
    cmd.trigger.toLowerCase().includes(searchQuery.toLowerCase()) ||
    cmd.response.toLowerCase().includes(searchQuery.toLowerCase())
  );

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
              <h1 className="text-xl font-bold">Chat Bot Control</h1>
            </div>
          </div>
          
          <button
            onClick={() => navigate('/multi-chatbot')}
            className="p-2 hover:bg-accent rounded-xl transition-colors"
            title="Çoklu Bot Kontrol"
          >
            <Users className="w-5 h-5 text-purple-500" />
          </button>
        </div>
      </div>

      <div className="p-4 space-y-4">
        {/* Account Selector & Status */}
        <div className="bg-card rounded-2xl p-4 border space-y-3">
          <label className="text-sm font-medium text-muted-foreground">
            Hesap Seçimi
          </label>
          
          <div className="flex gap-2">
            <select
              value={currentAccountId}
              onChange={(e) => setCurrentAccountId(e.target.value)}
              disabled={isServiceRunning}
              className="flex-1 px-4 py-3 bg-background border rounded-xl focus:outline-none focus:ring-2 focus:ring-primary disabled:opacity-50"
            >
              <option value="default">Varsayılan Hesap</option>
              <option value="account_1">Hesap 1</option>
              <option value="account_2">Hesap 2</option>
              <option value="account_3">Hesap 3</option>
            </select>
            
            {isAccountLoggedIn ? (
              <div className="px-4 py-3 bg-green-500/10 border border-green-500/20 rounded-xl flex items-center gap-2">
                <div className="w-2 h-2 bg-green-500 rounded-full animate-pulse" />
                <span className="text-sm text-green-600 dark:text-green-400 font-medium">Giriş Yapıldı</span>
              </div>
            ) : (
              <button
                onClick={handleLoginAccount}
                disabled={isServiceRunning}
                className="px-4 py-3 bg-blue-500 hover:bg-blue-600 text-white rounded-xl font-medium transition-colors disabled:opacity-50 flex items-center gap-2 whitespace-nowrap"
              >
                <svg className="w-5 h-5" fill="currentColor" viewBox="0 0 24 24">
                  <path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z"/>
                </svg>
                Giriş Yap
              </button>
            )}
          </div>
          
          {!isAccountLoggedIn && (
            <div className="bg-yellow-500/10 border border-yellow-500/20 rounded-xl p-3">
              <p className="text-sm text-yellow-600 dark:text-yellow-400">
                ⚠️ Bu hesap için YouTube girişi yapılmamış. Botu başlatmadan önce giriş yapın.
              </p>
            </div>
          )}
        </div>
        
        {/* URL Input & Control */}
        <div className="bg-card rounded-2xl p-4 border space-y-3">
          <label className="text-sm font-medium text-muted-foreground">
            YouTube Canli Yayin URL
          </label>
          <input
            type="text"
            value={youtubeUrl}
            onChange={(e) => setYoutubeUrl(e.target.value)}
            placeholder="https://www.youtube.com/watch?v=..."
            disabled={isServiceRunning}
            className="w-full px-4 py-3 bg-background border rounded-xl focus:outline-none focus:ring-2 focus:ring-primary disabled:opacity-50"
          />
          
          <button
            onClick={isServiceRunning ? handleStopBot : handleStartBot}
            disabled={(!isServiceRunning && !youtubeUrl.trim()) || (!isServiceRunning && !isAccountLoggedIn)}
            className={cn(
              "w-full py-4 rounded-2xl font-semibold flex items-center justify-center gap-2 transition-all",
              isServiceRunning
                ? "bg-red-500 hover:bg-red-600 text-white"
                : "bg-primary hover:bg-primary/90 text-primary-foreground disabled:opacity-50"
            )}
          >
            {isServiceRunning ? (
              <>
                <Square className="w-5 h-5" />
                Botu Durdur
              </>
            ) : (
              <>
                <Play className="w-5 h-5" />
                Botu Baslat
              </>
            )}
          </button>
          
          {isServiceRunning && (
            <div className="bg-green-500/10 border border-green-500/20 rounded-xl p-3">
              <p className="text-sm text-green-600 dark:text-green-400 font-medium">
                ✅ Bot aktif - Hesap: {currentAccountId}
              </p>
            </div>
          )}
        </div>

        {/* Commands Section */}
        <div className="bg-card border rounded-2xl overflow-hidden">
          <button
            onClick={() => setShowCommands(!showCommands)}
            className="w-full p-4 flex items-center justify-between hover:bg-accent/50 transition-colors"
          >
            <div className="flex items-center gap-2">
              <MessageSquare className="w-4 h-4" />
              <span className="font-medium">Komutlar</span>
              <span className="text-xs text-muted-foreground bg-muted px-2 py-0.5 rounded-full">
                {commands.length}
              </span>
            </div>
            {showCommands ? <ChevronUp className="w-4 h-4" /> : <ChevronDown className="w-4 h-4" />}
          </button>
          
          {showCommands && (
            <div className="border-t p-4 space-y-3 animate-fade-in-up">
              {/* Search & Add Button */}
              <div className="flex gap-2">
                <div className="relative flex-1">
                  <Search className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-muted-foreground" />
                  <input
                    type="text"
                    value={searchQuery}
                    onChange={(e) => setSearchQuery(e.target.value)}
                    placeholder="Komut ara..."
                    className="w-full pl-10 pr-4 py-2 bg-background border rounded-xl focus:outline-none focus:ring-2 focus:ring-primary text-sm"
                  />
                </div>
                <button
                  onClick={() => setShowAddCommand(!showAddCommand)}
                  className="px-4 py-2 bg-primary text-primary-foreground rounded-xl hover:bg-primary/90 transition-colors flex items-center gap-2"
                >
                  {showAddCommand ? <X className="w-4 h-4" /> : <Plus className="w-4 h-4" />}
                </button>
              </div>

              {/* Add/Edit Form */}
              {showAddCommand && (
                <div className="bg-muted/50 rounded-xl p-4 space-y-3 animate-fade-in-up">
                  <h3 className="font-medium text-sm">
                    {editingCommand ? 'Komutu Duzenle' : 'Yeni Komut Ekle'}
                  </h3>
                  
                  <div className="grid grid-cols-2 gap-3">
                    <div>
                      <label className="text-xs text-muted-foreground mb-1 block">Tetikleyici</label>
                      <input
                        type="text"
                        value={newTrigger}
                        onChange={(e) => setNewTrigger(e.target.value)}
                        placeholder="merhaba"
                        className="w-full px-3 py-2 bg-background border rounded-lg focus:outline-none focus:ring-2 focus:ring-primary text-sm"
                      />
                    </div>
                    <div>
                      <label className="text-xs text-muted-foreground mb-1 block">Tip</label>
                      <select
                        value={newType}
                        onChange={(e) => setNewType(e.target.value as any)}
                        className="w-full px-3 py-2 bg-background border rounded-lg focus:outline-none focus:ring-2 focus:ring-primary text-sm"
                      >
                        <option value="exact">Tam Eslesme</option>
                        <option value="contains">Icerir</option>
                        <option value="starts_with">Baslar</option>
                        <option value="regex">Regex</option>
                      </select>
                    </div>
                  </div>

                  <div>
                    <label className="text-xs text-muted-foreground mb-1 block">Yanit</label>
                    <textarea
                      value={newResponse}
                      onChange={(e) => setNewResponse(e.target.value)}
                      placeholder="Merhaba! Hos geldin!"
                      className="w-full px-3 py-2 bg-background border rounded-lg focus:outline-none focus:ring-2 focus:ring-primary text-sm"
                      rows={2}
                    />
                  </div>

                  <div className="grid grid-cols-2 gap-3">
                    <div>
                      <label className="text-xs text-muted-foreground mb-1 block">Cooldown (sn)</label>
                      <input
                        type="number"
                        value={newCooldown}
                        onChange={(e) => setNewCooldown(parseInt(e.target.value) || 0)}
                        className="w-full px-3 py-2 bg-background border rounded-lg focus:outline-none focus:ring-2 focus:ring-primary text-sm"
                        min="0"
                      />
                    </div>
                    <div className="flex items-end">
                      <label className="flex items-center gap-2 cursor-pointer">
                        <input
                          type="checkbox"
                          checked={newModOnly}
                          onChange={(e) => setNewModOnly(e.target.checked)}
                          className="w-4 h-4 rounded border-gray-300"
                        />
                        <span className="text-sm">Sadece Mod</span>
                      </label>
                    </div>
                  </div>

                  <div className="flex gap-2">
                    <button
                      onClick={editingCommand ? handleUpdateCommand : handleAddCommand}
                      className="flex-1 py-2 bg-primary text-primary-foreground rounded-lg hover:bg-primary/90 transition-colors text-sm font-medium"
                    >
                      {editingCommand ? 'Guncelle' : 'Ekle'}
                    </button>
                    <button
                      onClick={resetCommandForm}
                      className="px-4 py-2 bg-secondary text-secondary-foreground rounded-lg hover:bg-secondary/80 transition-colors text-sm"
                    >
                      Iptal
                    </button>
                  </div>
                </div>
              )}

              {/* Commands List */}
              <div className="space-y-2">
                {filteredCommands.length === 0 ? (
                  <div className="text-center py-8 text-muted-foreground">
                    <p className="text-sm">
                      {searchQuery ? 'Sonuc bulunamadi' : 'Henuz komut eklenmemis'}
                    </p>
                  </div>
                ) : (
                  filteredCommands.map((cmd, index) => (
                    <div
                      key={cmd.id}
                      className={cn(
                        "bg-background border rounded-xl p-3 space-y-2 transition-all animate-fade-in-up",
                        !cmd.enabled && "opacity-50"
                      )}
                      style={{ animationDelay: `${index * 50}ms` }}
                    >
                      <div className="flex items-start justify-between gap-2">
                        <div className="flex-1 min-w-0">
                          <div className="flex items-center gap-2 mb-1">
                            <span className="font-medium text-sm truncate">{cmd.trigger}</span>
                            <span className="text-xs bg-muted px-2 py-0.5 rounded-full whitespace-nowrap">
                              {getTriggerTypeLabel(cmd.triggerType)}
                            </span>
                            {cmd.modOnly && (
                              <span className="text-xs bg-blue-500/10 text-blue-600 px-2 py-0.5 rounded-full whitespace-nowrap">
                                Mod
                              </span>
                            )}
                          </div>
                          <p className="text-xs text-muted-foreground line-clamp-2">{cmd.response}</p>
                          <p className="text-xs text-muted-foreground mt-1">
                            Cooldown: {cmd.cooldownSeconds}s
                          </p>
                        </div>
                        <div className="flex items-center gap-1">
                          <button
                            onClick={() => handleToggleCommand(cmd.id)}
                            className={cn(
                              "p-1.5 rounded-lg transition-colors",
                              cmd.enabled ? "bg-green-500/10 text-green-600" : "bg-muted text-muted-foreground"
                            )}
                          >
                            <div className="w-3 h-3 rounded-full border-2" />
                          </button>
                          <button
                            onClick={() => handleEditCommand(cmd)}
                            className="p-1.5 hover:bg-accent rounded-lg transition-colors"
                          >
                            <Settings className="w-4 h-4" />
                          </button>
                          <button
                            onClick={() => handleDeleteCommand(cmd.id)}
                            className="p-1.5 hover:bg-red-500/10 text-red-600 rounded-lg transition-colors"
                          >
                            <X className="w-4 h-4" />
                          </button>
                        </div>
                      </div>
                    </div>
                  ))
                )}
              </div>
            </div>
          )}
        </div>

        {/* Scheduled Messages Section */}
        <div className="bg-card border rounded-2xl overflow-hidden">
          <button
            onClick={() => setShowScheduled(!showScheduled)}
            className="w-full p-4 flex items-center justify-between hover:bg-accent/50 transition-colors"
          >
            <div className="flex items-center gap-2">
              <Clock className="w-4 h-4" />
              <span className="font-medium">Zamanlanmis Mesajlar</span>
              <span className="text-xs text-muted-foreground bg-muted px-2 py-0.5 rounded-full">
                {scheduledMessages.length}
              </span>
            </div>
            {showScheduled ? <ChevronUp className="w-4 h-4" /> : <ChevronDown className="w-4 h-4" />}
          </button>
          
          {showScheduled && (
            <div className="border-t p-4 space-y-3 animate-fade-in-up">
              <button
                onClick={() => setShowAddScheduled(!showAddScheduled)}
                className="w-full py-2 bg-primary text-primary-foreground rounded-xl hover:bg-primary/90 transition-colors flex items-center justify-center gap-2 text-sm font-medium"
              >
                {showAddScheduled ? <X className="w-4 h-4" /> : <Plus className="w-4 h-4" />}
                {showAddScheduled ? 'Iptal' : 'Yeni Mesaj Ekle'}
              </button>

              {showAddScheduled && (
                <div className="bg-muted/50 rounded-xl p-4 space-y-3 animate-fade-in-up">
                  <h3 className="font-medium text-sm">
                    {editingScheduled ? 'Mesaji Duzenle' : 'Yeni Zamanlanmis Mesaj'}
                  </h3>
                  
                  <div>
                    <label className="text-xs text-muted-foreground mb-1 block">Mesaj</label>
                    <textarea
                      value={newScheduledMessage}
                      onChange={(e) => setNewScheduledMessage(e.target.value)}
                      placeholder="Discord sunucumuza katilin! discord.gg/example"
                      className="w-full px-3 py-2 bg-background border rounded-lg focus:outline-none focus:ring-2 focus:ring-primary text-sm"
                      rows={2}
                    />
                  </div>

                  <div className="grid grid-cols-2 gap-3">
                    <div>
                      <label className="text-xs text-muted-foreground mb-1 block">Aralik</label>
                      <input
                        type="number"
                        value={newScheduledInterval}
                        onChange={(e) => setNewScheduledInterval(parseInt(e.target.value) || 1)}
                        className="w-full px-3 py-2 bg-background border rounded-lg focus:outline-none focus:ring-2 focus:ring-primary text-sm"
                        min="1"
                      />
                    </div>
                    <div>
                      <label className="text-xs text-muted-foreground mb-1 block">Birim</label>
                      <select
                        value={newScheduledUnit}
                        onChange={(e) => setNewScheduledUnit(e.target.value as any)}
                        className="w-full px-3 py-2 bg-background border rounded-lg focus:outline-none focus:ring-2 focus:ring-primary text-sm"
                      >
                        <option value="seconds">Saniye</option>
                        <option value="minutes">Dakika</option>
                        <option value="hours">Saat</option>
                      </select>
                    </div>
                  </div>

                  <div className="flex gap-2">
                    <button
                      onClick={editingScheduled ? handleUpdateScheduledMessage : handleAddScheduledMessage}
                      className="flex-1 py-2 bg-primary text-primary-foreground rounded-lg hover:bg-primary/90 transition-colors text-sm font-medium"
                    >
                      {editingScheduled ? 'Guncelle' : 'Ekle'}
                    </button>
                    <button
                      onClick={resetScheduledForm}
                      className="px-4 py-2 bg-secondary text-secondary-foreground rounded-lg hover:bg-secondary/80 transition-colors text-sm"
                    >
                      Iptal
                    </button>
                  </div>
                </div>
              )}

              <div className="space-y-2">
                {scheduledMessages.length === 0 ? (
                  <div className="text-center py-8 text-muted-foreground">
                    <p className="text-sm">Henuz zamanlanmis mesaj eklenmemis</p>
                  </div>
                ) : (
                  scheduledMessages.map((msg, index) => (
                    <div
                      key={msg.id}
                      className={cn(
                        "bg-background border rounded-xl p-3 space-y-2 transition-all animate-fade-in-up",
                        !msg.enabled && "opacity-50"
                      )}
                      style={{ animationDelay: `${index * 50}ms` }}
                    >
                      <div className="flex items-start justify-between gap-2">
                        <div className="flex-1 min-w-0">
                          <div className="flex items-center gap-2 mb-1">
                            <Clock className="w-3 h-3 text-muted-foreground" />
                            <span className="text-xs bg-muted px-2 py-0.5 rounded-full">
                              {formatInterval(msg.intervalSeconds)}
                            </span>
                          </div>
                          <p className="text-sm line-clamp-2">{msg.message}</p>
                        </div>
                        <div className="flex items-center gap-1">
                          <button
                            onClick={() => handleToggleScheduledMessage(msg.id)}
                            className={cn(
                              "p-1.5 rounded-lg transition-colors",
                              msg.enabled ? "bg-green-500/10 text-green-600" : "bg-muted text-muted-foreground"
                            )}
                          >
                            <div className="w-3 h-3 rounded-full border-2" />
                          </button>
                          <button
                            onClick={() => handleEditScheduledMessage(msg)}
                            className="p-1.5 hover:bg-accent rounded-lg transition-colors"
                          >
                            <Settings className="w-4 h-4" />
                          </button>
                          <button
                            onClick={() => handleDeleteScheduledMessage(msg.id)}
                            className="p-1.5 hover:bg-red-500/10 text-red-600 rounded-lg transition-colors"
                          >
                            <X className="w-4 h-4" />
                          </button>
                        </div>
                      </div>
                    </div>
                  ))
                )}
              </div>
            </div>
          )}
        </div>

        {/* Donation Responses Section */}
        <div className="bg-card border rounded-2xl overflow-hidden">
          <button
            onClick={() => setShowDonations(!showDonations)}
            className="w-full p-4 flex items-center justify-between hover:bg-accent/50 transition-colors"
          >
            <div className="flex items-center gap-2">
              <DollarSign className="w-4 h-4" />
              <span className="font-medium">Bagis Yanitlari</span>
              <span className="text-xs text-muted-foreground bg-muted px-2 py-0.5 rounded-full">
                {donationResponses.length}
              </span>
            </div>
            {showDonations ? <ChevronUp className="w-4 h-4" /> : <ChevronDown className="w-4 h-4" />}
          </button>
          
          {showDonations && (
            <div className="border-t p-4 space-y-3 animate-fade-in-up">
              <button
                onClick={() => setShowAddDonation(!showAddDonation)}
                className="w-full py-2 bg-primary text-primary-foreground rounded-xl hover:bg-primary/90 transition-colors flex items-center justify-center gap-2 text-sm font-medium"
              >
                {showAddDonation ? <X className="w-4 h-4" /> : <Plus className="w-4 h-4" />}
                {showAddDonation ? 'Iptal' : 'Yeni Yanit Ekle'}
              </button>

              {showAddDonation && (
                <div className="bg-muted/50 rounded-xl p-4 space-y-3 animate-fade-in-up">
                  <h3 className="font-medium text-sm">
                    {editingDonation ? 'Yaniti Duzenle' : 'Yeni Bagis Yaniti'}
                  </h3>
                  
                  <div className="grid grid-cols-2 gap-3">
                    <div>
                      <label className="text-xs text-muted-foreground mb-1 block">Bagis Tipi</label>
                      <select
                        value={newDonationType}
                        onChange={(e) => setNewDonationType(e.target.value as any)}
                        className="w-full px-3 py-2 bg-background border rounded-lg focus:outline-none focus:ring-2 focus:ring-primary text-sm"
                      >
                        <option value="superchat">Super Chat</option>
                        <option value="supersticker">Super Sticker</option>
                        <option value="membership">Uyelik</option>
                        <option value="membership_gift">Uyelik Hediyesi</option>
                        <option value="membership_renewal">Uyelik Yenileme</option>
                      </select>
                    </div>
                    <div>
                      <label className="text-xs text-muted-foreground mb-1 block">Min Tutar (TL)</label>
                      <input
                        type="number"
                        value={newDonationMinAmount}
                        onChange={(e) => setNewDonationMinAmount(parseFloat(e.target.value) || 0)}
                        className="w-full px-3 py-2 bg-background border rounded-lg focus:outline-none focus:ring-2 focus:ring-primary text-sm"
                        min="0"
                        step="0.01"
                      />
                    </div>
                  </div>

                  <div>
                    <label className="text-xs text-muted-foreground mb-1 block">
                      Yanit Mesaji (Placeholder: {'{user}'}, {'{amount}'})
                    </label>
                    <textarea
                      value={newDonationResponse}
                      onChange={(e) => setNewDonationResponse(e.target.value)}
                      placeholder="@{user} BAGISIN ICIN TESEKKURLER! {amount}"
                      className="w-full px-3 py-2 bg-background border rounded-lg focus:outline-none focus:ring-2 focus:ring-primary text-sm"
                      rows={2}
                    />
                  </div>

                  <div className="flex gap-2">
                    <button
                      onClick={editingDonation ? handleUpdateDonationResponse : handleAddDonationResponse}
                      className="flex-1 py-2 bg-primary text-primary-foreground rounded-lg hover:bg-primary/90 transition-colors text-sm font-medium"
                    >
                      {editingDonation ? 'Guncelle' : 'Ekle'}
                    </button>
                    <button
                      onClick={resetDonationForm}
                      className="px-4 py-2 bg-secondary text-secondary-foreground rounded-lg hover:bg-secondary/80 transition-colors text-sm"
                    >
                      Iptal
                    </button>
                  </div>
                </div>
              )}

              <div className="space-y-2">
                {donationResponses.length === 0 ? (
                  <div className="text-center py-8 text-muted-foreground">
                    <p className="text-sm">Henuz bagis yaniti eklenmemis</p>
                  </div>
                ) : (
                  donationResponses.map((resp, index) => (
                    <div
                      key={resp.id}
                      className={cn(
                        "bg-background border rounded-xl p-3 space-y-2 transition-all animate-fade-in-up",
                        !resp.enabled && "opacity-50"
                      )}
                      style={{ animationDelay: `${index * 50}ms` }}
                    >
                      <div className="flex items-start justify-between gap-2">
                        <div className="flex-1 min-w-0">
                          <div className="flex items-center gap-2 mb-1">
                            <span className="text-xs bg-muted px-2 py-0.5 rounded-full">
                              {getDonationTypeLabel(resp.type)}
                            </span>
                            {resp.minAmount > 0 && (
                              <span className="text-xs bg-green-500/10 text-green-600 px-2 py-0.5 rounded-full">
                                ≥{resp.minAmount} TL
                              </span>
                            )}
                          </div>
                          <p className="text-sm line-clamp-2">{resp.response}</p>
                        </div>
                        <div className="flex items-center gap-1">
                          <button
                            onClick={() => handleToggleDonationResponse(resp.id)}
                            className={cn(
                              "p-1.5 rounded-lg transition-colors",
                              resp.enabled ? "bg-green-500/10 text-green-600" : "bg-muted text-muted-foreground"
                            )}
                          >
                            <div className="w-3 h-3 rounded-full border-2" />
                          </button>
                          <button
                            onClick={() => handleEditDonationResponse(resp)}
                            className="p-1.5 hover:bg-accent rounded-lg transition-colors"
                          >
                            <Settings className="w-4 h-4" />
                          </button>
                          <button
                            onClick={() => handleDeleteDonationResponse(resp.id)}
                            className="p-1.5 hover:bg-red-500/10 text-red-600 rounded-lg transition-colors"
                          >
                            <X className="w-4 h-4" />
                          </button>
                        </div>
                      </div>
                    </div>
                  ))
                )}
              </div>
            </div>
          )}
        </div>

        {/* Info Section */}
        <div className="bg-muted/30 rounded-2xl p-4 space-y-2">
          <h3 className="font-medium text-sm">Bilgi</h3>
          <ul className="text-xs text-muted-foreground space-y-1">
            <li>• Bot arka planda calisir, uygulama kapali olsa bile aktif kalir</li>
            <li>• Bagis yanitlari icin YouTube Monitor Service de aktif olmalidir</li>
            <li>• Zamanlanmis mesajlar sadece bot aktifken gonderilir</li>
            <li>• Tum ayarlar otomatik kaydedilir</li>
          </ul>
        </div>
      </div>
    </div>
  );
};

export default ChatBotControlPage;
