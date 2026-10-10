import { registerPlugin } from '@capacitor/core';

export interface ChatBotPlugin {
  /**
   * WebView ile chat bot aç (eski yöntem)
   */
  openChatBot(): Promise<{ success: boolean }>;
  
  /**
   * YouTube oturum açma sayfasını aç
   */
  openLoginPage(): Promise<{ success: boolean }>;
  
  /**
   * Chat bot servisini başlat (Headless WebView)
   */
  startService(options?: { botId?: string; botName?: string; videoId?: string; accountId?: string }): Promise<{ success: boolean; botId?: string; accountId?: string }>;
  
  /**
   * Chat bot servisini durdur
   */
  stopService(options?: { botId?: string; accountId?: string }): Promise<{ success: boolean; botId?: string }>;
  
  /**
   * Servisin çalışıp çalışmadığını kontrol et
   */
  isServiceRunning(): Promise<{ isRunning: boolean }>;
  
  /**
   * YouTube video ID'sini ayarla
   */
  setVideoId(options: { videoId: string; botId?: string }): Promise<{ success: boolean }>;
  
  /**
   * Kayıtlı video ID'sini al
   */
  getVideoId(options?: { botId?: string }): Promise<{ videoId: string }>;
  
  /**
   * YouTube cookie'lerini kaydet
   */
  saveCookies(options: { cookies: string }): Promise<{ success: boolean }>;
  
  /**
   * Kayıtlı cookie'lerin durumunu kontrol et
   */
  getCookies(): Promise<{ hasCookies: boolean; isValid: boolean }>;
  
  /**
   * Komut ekle
   */
  addCommand(options: {
    trigger: string;
    response: string;
    triggerType: string;
    cooldownSeconds: number;
    modOnly: boolean;
  }): Promise<{ success: boolean }>;
  
  /**
   * Komut sil
   */
  removeCommand(options: { trigger: string }): Promise<{ success: boolean }>;
  
  /**
   * Tüm komutları al
   */
  getCommands(options?: { botId?: string }): Promise<{ commands: string }>;
  
  /**
   * Tüm komutları senkronize et
   */
  syncCommands(options: { commands: string; botId?: string }): Promise<{ success: boolean }>;
  
  /**
   * Zamanlanmış mesajları senkronize et
   */
  syncScheduledMessages(options: { messages: string; botId?: string }): Promise<{ success: boolean }>;
  
  /**
   * Zamanlanmış mesajları al
   */
  getScheduledMessages(options?: { botId?: string }): Promise<{ messages: string }>;
  
  /**
   * Bağış yanıtlarını senkronize et
   */
  syncDonationResponses(options: { responses: string; botId?: string }): Promise<{ success: boolean }>;
  
  /**
   * Bağış yanıtlarını al
   */
  getDonationResponses(options?: { botId?: string }): Promise<{ responses: string }>;
  
  /**
   * Tüm aktif botlara manuel mesaj gönder
   */
  sendBroadcastMessage(options: { message: string }): Promise<{ success: boolean; message: string }>;
  
  /**
   * Hesap girişi için AccountLoginActivity'yi aç
   */
  loginAccount(options: { accountId: string }): Promise<{ success: boolean; accountId: string }>;
  
  /**
   * Hesabın giriş yapıp yapmadığını kontrol et
   */
  isAccountLoggedIn(options: { accountId: string }): Promise<{ 
    loggedIn: boolean; 
    accountId: string; 
    loginTime: number;
    cookieLength?: number;
    hasValidCookie?: boolean;
    hasCookies?: boolean;
  }>;
  
  /**
   * Hesaptan çıkış yap (cookie'leri temizle)
   */
  logoutAccount(options: { accountId: string }): Promise<{ success: boolean }>;
  
  // Account management
  getAccounts(): Promise<{ accounts: string }>;
  addAccount(options: { name: string }): Promise<{ success: boolean; accountId: string; accountName: string }>;
  removeAccount(options: { accountId: string }): Promise<{ success: boolean }>;
}

const ChatBot = registerPlugin<ChatBotPlugin>('ChatBot', {
  web: () => import('./chatBot.web').then(m => new m.ChatBotWeb()),
});

export default ChatBot;
