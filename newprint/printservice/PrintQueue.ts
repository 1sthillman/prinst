// src/utils/PrintQueue.ts
import { PrintJob } from '../types/printer.types';

const MAX_RETRY = 3;
const RETRY_DELAY_MS = 5000;

/**
 * Thread-safe baskı kuyruğu.
 * Aynı anda sadece 1 iş çalışır, diğerleri sıraya girer.
 */
export class PrintQueue {
  private queue: PrintJob[] = [];
  private isProcessing = false;
  private onProcess: (job: PrintJob) => Promise<boolean>;

  constructor(onProcess: (job: PrintJob) => Promise<boolean>) {
    this.onProcess = onProcess;
  }

  add(job: PrintJob): void {
    // Aynı ID zaten kuyruktaysa ekleme
    const exists = this.queue.some(j => j.id === job.id);
    if (exists) return;

    this.queue.push(job);
    console.log(`[Queue] Eklendi: ${job.id} | Toplam: ${this.queue.length}`);
    this.processNext();
  }

  private async processNext(): Promise<void> {
    if (this.isProcessing || this.queue.length === 0) return;

    this.isProcessing = true;
    const job = this.queue[0];

    try {
      console.log(`[Queue] İşleniyor: ${job.id}`);
      const success = await this.onProcess(job);

      if (success) {
        this.queue.shift(); // başarılıysa kuyruktan çıkar
        console.log(`[Queue] Tamamlandı: ${job.id}`);
      } else {
        this.handleFailure(job);
      }
    } catch (error) {
      console.error(`[Queue] Hata: ${job.id}`, error);
      this.handleFailure(job);
    } finally {
      this.isProcessing = false;

      // Kuyruğa başka iş varsa devam et
      if (this.queue.length > 0) {
        setTimeout(() => this.processNext(), 500);
      }
    }
  }

  private handleFailure(job: PrintJob): void {
    job.retryCount = (job.retryCount || 0) + 1;

    if (job.retryCount >= MAX_RETRY) {
      console.warn(`[Queue] Max retry aşıldı, atılıyor: ${job.id}`);
      this.queue.shift();
    } else {
      console.warn(`[Queue] Retry ${job.retryCount}/${MAX_RETRY}: ${job.id}`);
      // Kuyruğun başından çıkar, sonuna koy
      this.queue.shift();
      this.queue.push({ ...job });
      // Biraz bekleyip tekrar dene
      setTimeout(() => this.processNext(), RETRY_DELAY_MS);
    }
  }

  getLength(): number {
    return this.queue.length;
  }

  clear(): void {
    this.queue = [];
    this.isProcessing = false;
  }
}
