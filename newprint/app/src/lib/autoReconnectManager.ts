/**
 * AUTO-RECONNECT MANAGER
 * Bağlantı kopunca otomatik yeniden bağlanır
 * Exponential backoff ile akıllı bekleme
 */

import { BleClient } from '@capacitor-community/bluetooth-le';

const sleep = (ms: number) => new Promise<void>(r => setTimeout(r, ms));

export class AutoReconnectManager {
  private reconnectAttempts: number = 0;
  private maxReconnectAttempts: number = 5;
  private isReconnecting: boolean = false;
  private reconnectCallback?: () => void;
  
  /**
   * Reconnect callback ayarla
   */
  setReconnectCallback(callback: () => void): void {
    this.reconnectCallback = callback;
  }
  
  /**
   * Bağlantı kopması durumunda otomatik yeniden bağlan
   */
  async handleDisconnect(deviceId: string): Promise<boolean> {
    if (this.isReconnecting) {
      console.log('⚠️ Zaten reconnect işlemi devam ediyor');
      return false;
    }
    
    this.isReconnecting = true;
    console.log('━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━');
    console.log('🔄 BAĞLANTI KOPTU - OTOMATİK YENİDEN BAĞLANILIYOR');
    console.log('━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━');
    
    while (this.reconnectAttempts < this.maxReconnectAttempts) {
      try {
        this.reconnectAttempts++;
        
        // Exponential backoff: 1s, 2s, 4s, 8s, 10s (max)
        const delay = Math.min(1000 * Math.pow(2, this.reconnectAttempts - 1), 10000);
        
        console.log(`⏳ Reconnect denemesi ${this.reconnectAttempts}/${this.maxReconnectAttempts}`);
        console.log(`   Bekleme süresi: ${delay}ms`);
        
        await sleep(delay);
        
        console.log('🔌 Yeniden bağlanılıyor...');
        
        // Yeniden bağlan
        await BleClient.connect(deviceId, (disconnectedDeviceId) => {
          console.log('⚠️ Cihaz tekrar koptu:', disconnectedDeviceId);
          // Tekrar reconnect başlat
          this.handleDisconnect(disconnectedDeviceId);
        });
        
        console.log('✅ YENİDEN BAĞLANTI BAŞARILI!');
        console.log('━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━');
        
        // Başarılı reconnect sonrası callback çağır
        if (this.reconnectCallback) {
          this.reconnectCallback();
        }
        
        // Sayaçları sıfırla
        this.reconnectAttempts = 0;
        this.isReconnecting = false;
        
        return true;
        
      } catch (error) {
        console.error(`❌ Reconnect başarısız (${this.reconnectAttempts}/${this.maxReconnectAttempts}):`, error);
        
        if (this.reconnectAttempts >= this.maxReconnectAttempts) {
          console.error('━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━');
          console.error('❌ MAKSİMUM RECONNECT DENEMESİ AŞILDI');
          console.error('   Lütfen manuel olarak yeniden bağlanın');
          console.error('━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━');
          break;
        }
      }
    }
    
    this.isReconnecting = false;
    return false;
  }
  
  /**
   * Reconnect durumunu kontrol et
   */
  isReconnectingNow(): boolean {
    return this.isReconnecting;
  }
  
  /**
   * Reconnect sayacını sıfırla
   */
  reset(): void {
    this.reconnectAttempts = 0;
    this.isReconnecting = false;
  }
  
  /**
   * Maksimum deneme sayısını ayarla
   */
  setMaxAttempts(max: number): void {
    this.maxReconnectAttempts = max;
  }
}
