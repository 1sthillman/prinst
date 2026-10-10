/**
 * CONNECTION HEALTH MONITOR
 * Bağlantı sağlığını sürekli izler
 * RSSI, packet loss, latency takibi
 */

export interface ConnectionHealth {
  status: 'excellent' | 'good' | 'fair' | 'poor' | 'critical';
  rssi: number;
  packetLoss: number;
  latency: number;
  recommendation: string;
  shouldReduceChunkSize: boolean;
  shouldReconnect: boolean;
}

export class ConnectionHealthMonitor {
  private rssi: number = -65;
  private sentPackets: number = 0;
  private failedPackets: number = 0;
  private latencyMeasurements: number[] = [];
  
  /**
   * Bağlantı sağlığını kontrol et
   */
  async checkHealth(deviceId: string): Promise<ConnectionHealth> {
    // RSSI oku (sinyal gücü)
    this.rssi = await this.readRSSI(deviceId);
    
    // Packet loss hesapla
    const packetLoss = this.calculatePacketLoss();
    
    // Latency hesapla
    const latency = this.calculateAverageLatency();
    
    // Durum belirle
    let status: ConnectionHealth['status'];
    let recommendation: string;
    let shouldReduceChunkSize = false;
    let shouldReconnect = false;
    
    if (this.rssi > -60 && packetLoss < 0.01 && latency < 50) {
      status = 'excellent';
      recommendation = '✅ Mükemmel bağlantı - Chunk size artırılabilir';
    } else if (this.rssi > -70 && packetLoss < 0.05 && latency < 100) {
      status = 'good';
      recommendation = '✅ İyi bağlantı - Normal devam';
    } else if (this.rssi > -80 && packetLoss < 0.1 && latency < 200) {
      status = 'fair';
      recommendation = '⚠️ Orta bağlantı - Chunk size azaltılmalı';
      shouldReduceChunkSize = true;
    } else if (this.rssi > -90 && packetLoss < 0.2 && latency < 500) {
      status = 'poor';
      recommendation = '⚠️ Zayıf bağlantı - Yazıcıya yaklaş!';
      shouldReduceChunkSize = true;
    } else {
      status = 'critical';
      recommendation = '❌ Kritik bağlantı - Yeniden bağlanılıyor...';
      shouldReconnect = true;
    }
    
    console.log('📊 CONNECTION HEALTH:', {
      status,
      rssi: this.rssi,
      packetLoss: (packetLoss * 100).toFixed(2) + '%',
      latency: latency.toFixed(0) + 'ms',
      recommendation,
    });
    
    return {
      status,
      rssi: this.rssi,
      packetLoss,
      latency,
      recommendation,
      shouldReduceChunkSize,
      shouldReconnect,
    };
  }
  
  /**
   * RSSI oku (sinyal gücü)
   * -30 dBm: Mükemmel
   * -60 dBm: İyi
   * -70 dBm: Orta
   * -80 dBm: Zayıf
   * -90 dBm: Çok zayıf
   */
  private async readRSSI(_deviceId: string): Promise<number> {
    try {
      // BLE Client'tan RSSI oku
      // const rssi = await BleClient.readRSSI(deviceId);
      // return rssi;
      
      // Şimdilik simüle et (gerçek implementasyon için BLE plugin gerekli)
      return this.rssi;
    } catch (error) {
      console.warn('⚠️ RSSI okunamadı:', error);
      return -75; // Orta değer
    }
  }
  
  /**
   * Packet loss hesapla
   */
  private calculatePacketLoss(): number {
    if (this.sentPackets === 0) return 0;
    return this.failedPackets / this.sentPackets;
  }
  
  /**
   * Ortalama latency hesapla
   */
  private calculateAverageLatency(): number {
    if (this.latencyMeasurements.length === 0) return 0;
    
    const sum = this.latencyMeasurements.reduce((a, b) => a + b, 0);
    return sum / this.latencyMeasurements.length;
  }
  
  /**
   * Başarılı paket gönderimi kaydet
   */
  recordSuccess(latency: number): void {
    this.sentPackets++;
    
    // Latency kaydet (son 10 ölçüm)
    this.latencyMeasurements.push(latency);
    if (this.latencyMeasurements.length > 10) {
      this.latencyMeasurements.shift();
    }
  }
  
  /**
   * Başarısız paket gönderimi kaydet
   */
  recordFailure(): void {
    this.sentPackets++;
    this.failedPackets++;
  }
  
  /**
   * İstatistikleri sıfırla
   */
  reset(): void {
    this.sentPackets = 0;
    this.failedPackets = 0;
    this.latencyMeasurements = [];
  }
}
