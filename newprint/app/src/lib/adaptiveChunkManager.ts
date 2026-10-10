/**
 * ADAPTIVE CHUNK MANAGER
 * Bağlantı kalitesine göre chunk size otomatik ayarlar
 * Güçlü bağlantı: Büyük chunk (hızlı)
 * Zayıf bağlantı: Küçük chunk (stabil)
 */

export class AdaptiveChunkManager {
  private chunkSize: number = 10; // Başlangıç: 10 satır
  private successRate: number = 1.0;
  private failureCount: number = 0;
  private successCount: number = 0;
  
  private readonly MIN_CHUNK_SIZE = 5;
  private readonly MAX_CHUNK_SIZE = 20;
  private readonly ADJUSTMENT_THRESHOLD = 3; // 3 başarı/başarısızlıktan sonra ayarla
  
  /**
   * Mevcut chunk size'ı al
   */
  getChunkSize(): number {
    return this.chunkSize;
  }
  
  /**
   * Chunk size'ı ayarla
   */
  private adjustChunkSize(): void {
    const oldSize = this.chunkSize;
    
    if (this.successRate < 0.8) {
      // Başarı oranı düşükse chunk size'ı küçült
      this.chunkSize = Math.max(this.MIN_CHUNK_SIZE, this.chunkSize - 2);
      console.log(`📉 Chunk size azaltıldı: ${oldSize} → ${this.chunkSize} (Başarı: ${(this.successRate * 100).toFixed(1)}%)`);
      
    } else if (this.successRate > 0.95 && this.chunkSize < this.MAX_CHUNK_SIZE) {
      // Başarı oranı yüksekse chunk size'ı artır
      this.chunkSize = Math.min(this.MAX_CHUNK_SIZE, this.chunkSize + 2);
      console.log(`📈 Chunk size artırıldı: ${oldSize} → ${this.chunkSize} (Başarı: ${(this.successRate * 100).toFixed(1)}%)`);
    }
  }
  
  /**
   * Başarılı chunk gönderimi kaydet
   */
  recordSuccess(): void {
    this.successCount++;
    
    // Başarı oranını güncelle (exponential moving average)
    this.successRate = this.successRate * 0.9 + 0.1;
    
    // Başarısızlık sayacını sıfırla
    this.failureCount = 0;
    
    // Yeterli başarı varsa chunk size'ı artırmayı dene
    if (this.successCount >= this.ADJUSTMENT_THRESHOLD) {
      this.adjustChunkSize();
      this.successCount = 0;
    }
  }
  
  /**
   * Başarısız chunk gönderimi kaydet
   */
  recordFailure(): void {
    this.failureCount++;
    
    // Başarı oranını güncelle
    this.successRate = this.successRate * 0.9;
    
    // Başarı sayacını sıfırla
    this.successCount = 0;
    
    // Yeterli başarısızlık varsa chunk size'ı küçült
    if (this.failureCount >= this.ADJUSTMENT_THRESHOLD) {
      this.adjustChunkSize();
      this.failureCount = 0;
    }
  }
  
  /**
   * Bağlantı sağlığına göre chunk size'ı zorla ayarla
   */
  forceAdjustByHealth(health: 'excellent' | 'good' | 'fair' | 'poor' | 'critical'): void {
    const oldSize = this.chunkSize;
    
    switch (health) {
      case 'excellent':
        this.chunkSize = this.MAX_CHUNK_SIZE;
        break;
      case 'good':
        this.chunkSize = 15;
        break;
      case 'fair':
        this.chunkSize = 10;
        break;
      case 'poor':
        this.chunkSize = 7;
        break;
      case 'critical':
        this.chunkSize = this.MIN_CHUNK_SIZE;
        break;
    }
    
    if (oldSize !== this.chunkSize) {
      console.log(`🔧 Chunk size bağlantı sağlığına göre ayarlandı: ${oldSize} → ${this.chunkSize} (${health})`);
    }
  }
  
  /**
   * İstatistikleri al
   */
  getStats(): {
    chunkSize: number;
    successRate: number;
    failureCount: number;
    successCount: number;
  } {
    return {
      chunkSize: this.chunkSize,
      successRate: this.successRate,
      failureCount: this.failureCount,
      successCount: this.successCount,
    };
  }
  
  /**
   * İstatistikleri sıfırla
   */
  reset(): void {
    this.chunkSize = 10;
    this.successRate = 1.0;
    this.failureCount = 0;
    this.successCount = 0;
  }
}
