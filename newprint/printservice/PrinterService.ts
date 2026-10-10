// src/services/PrinterService.ts
import { AppState, AppStateStatus, NativeEventEmitter, NativeModules, Platform } from 'react-native';
import ForegroundService from '@supersami/rn-foreground-service';
import { BluetoothManager } from './BluetoothManager';
import { FirebaseListener } from './FirebaseListener';
import { PrintQueue } from '../utils/PrintQueue';
import { PrintJob, ServiceStatus } from '../types/printer.types';

const PRINTER_DEVICE_ADDRESS = 'XX:XX:XX:XX:XX:XX'; // kendi yazıcı adresini yaz
const HEARTBEAT_INTERVAL_MS = 30000; // 30 saniyede bir "ben buradayım" logu

/**
 * ANA SERVİS ORKESTRATÖRü
 * 
 * Bu sınıf tüm alt servisleri yönetir:
 * - Foreground Service (sistem tarafından öldürülmeyi engeller)
 * - BluetoothManager (yazıcı bağlantısı + auto-reconnect)
 * - FirebaseListener (yeni işleri dinler)
 * - PrintQueue (sıralı, güvenli baskı)
 * - AppState listener (arka/ön plan geçişlerini izler)
 * - Heartbeat (30s'de bir sağlık logu)
 * - WorkManager bridge (native watchdog)
 */
export class PrinterService {
  private static instance: PrinterService | null = null;

  private bluetoothManager: BluetoothManager;
  private firebaseListener: FirebaseListener;
  private printQueue: PrintQueue;
  private heartbeatTimer: ReturnType<typeof setInterval> | null = null;
  private appStateSubscription: any = null;
  private nativeBridgeSubscription: any = null;
  private isRunning = false;

  private status: ServiceStatus = {
    running: false,
    firebaseConnected: false,
    printerConnected: false,
    queueLength: 0,
  };

  // Singleton pattern - tek instance
  static getInstance(): PrinterService {
    if (!PrinterService.instance) {
      PrinterService.instance = new PrinterService();
    }
    return PrinterService.instance;
  }

  private constructor() {
    // Bluetooth manager - bağlantı kopunca auto-reconnect
    this.bluetoothManager = new BluetoothManager(printerStatus => {
      this.status.printerConnected = printerStatus.connected;
      this.logStatus();
    });

    // Firebase listener - yeni iş gelince queue'ya ekle
    this.firebaseListener = new FirebaseListener(
      (job: PrintJob) => {
        console.log('[Service] Firebase\'den yeni iş:', job.id);
        this.printQueue.add(job);
        this.status.queueLength = this.printQueue.getLength();
        this.updateNotification();
      },
      (connected: boolean) => {
        this.status.firebaseConnected = connected;
        this.logStatus();
      }
    );

    // Baskı kuyruğu - her işi işle
    this.printQueue = new PrintQueue(async (job: PrintJob) => {
      return this.processPrintJob(job);
    });
  }

  /**
   * ============ SERVİSİ BAŞLAT ============
   */
  async start(): Promise<void> {
    if (this.isRunning) {
      console.log('[Service] Zaten çalışıyor');
      return;
    }

    console.log('[Service] ========= BAŞLATIYOR =========');

    // 1. FOREGROUND SERVICE'İ BAŞLAT (en kritik adım)
    await this.startForegroundService();

    // 2. Bluetooth bağlantısını kur
    await this.bluetoothManager.connect(PRINTER_DEVICE_ADDRESS);

    // 3. Firebase dinleyiciyi başlat
    this.firebaseListener.start();

    // 4. AppState listener - arka plana geçince de çalışmaya devam
    this.setupAppStateListener();

    // 5. Native WorkManager köprüsünü kur
    this.setupNativeBridge();

    // 6. Heartbeat - düzenli sağlık logu
    this.startHeartbeat();

    // 7. Native tarafa "hazırım" sinyali gönder (WorkManager başlasın)
    if (NativeModules.PrinterServiceBridge) {
      NativeModules.PrinterServiceBridge.serviceReady();
    }

    this.isRunning = true;
    this.status.running = true;
    console.log('[Service] ========= HAZIR =========');
  }

  /**
   * Foreground Service başlat - sistem bunu öldüremez
   */
  private async startForegroundService(): Promise<void> {
    try {
      // Android 13+ bildirim izni iste
      await ForegroundService.start({
        id: 1001,
        title: 'Yazıcı Servisi Aktif',
        message: 'Firebase bekleniyor...',
        icon: 'ic_printer_notification',
        importance: 'low', // sessiz bildirim (kullanıcıyı rahatsız etme)
        visibility: 'public',
        // Uygulama kapansa da servis devam eder
        foregroundServiceType: 'connectedDevice',
      });

      console.log('[Service] Foreground Service başlatıldı');
    } catch (error) {
      console.error('[Service] Foreground Service hatası:', error);
      throw error;
    }
  }

  /**
   * Asıl baskı işlemi
   */
  private async processPrintJob(job: PrintJob): Promise<boolean> {
    console.log('[Service] Yazdırılıyor:', job.id);

    if (!this.bluetoothManager.isConnected()) {
      console.warn('[Service] Yazıcı bağlı değil, bekleniyor...');
      // 10 saniye bekle, yazıcı bağlanırsa devam et
      await new Promise(resolve => setTimeout(resolve, 10000));

      if (!this.bluetoothManager.isConnected()) {
        await this.firebaseListener.markAsFailed(job.id, 'Yazıcı bağlı değil');
        return false;
      }
    }

    try {
      // Görseli indir
      const imageData = await this.downloadImage(job.imageUrl);

      // ESC/POS komutlarına çevir ve gönder
      const escPosData = await this.prepareEscPos(imageData);
      const success = await this.bluetoothManager.sendData(escPosData);

      if (success) {
        await this.firebaseListener.markAsDone(job.id);
        this.status.queueLength = this.printQueue.getLength();
        this.updateNotification();
        console.log('[Service] Baskı tamamlandı:', job.id);
        return true;
      } else {
        return false;
      }
    } catch (error: any) {
      console.error('[Service] Baskı hatası:', error.message);
      await this.firebaseListener.markAsFailed(job.id, error.message);
      return false;
    }
  }

  private async downloadImage(url: string): Promise<string> {
    const response = await fetch(url);
    const blob = await response.blob();
    return new Promise((resolve, reject) => {
      const reader = new FileReader();
      reader.onload = () => resolve(reader.result as string);
      reader.onerror = reject;
      reader.readAsDataURL(blob);
    });
  }

  /**
   * Görseli ESC/POS yazıcı formatına çevir
   * Kendi yazıcı kütüphanene göre değiştir
   */
  private async prepareEscPos(imageBase64: string): Promise<Uint8Array> {
    // react-native-thermal-printer veya benzeri kütüphane kullan
    // Bu örnek ham ESC/POS bytes üretir:
    const ESC = 0x1b;
    const GS = 0x1d;

    const initBytes = new Uint8Array([
      ESC, 0x40,       // Initialize printer
      ESC, 0x61, 0x01, // Center align
    ]);

    // Gerçek uygulamanda image → raster data dönüşümü yapılır
    // react-native-esc-pos-encoder veya benzeri kullan
    const feedBytes = new Uint8Array([
      0x0A, 0x0A, 0x0A, // 3 line feed
      GS, 0x56, 0x42, 0x00, // Cut paper
    ]);

    const combined = new Uint8Array(initBytes.length + feedBytes.length);
    combined.set(initBytes, 0);
    combined.set(feedBytes, initBytes.length);
    return combined;
  }

  /**
   * Ön plan / arka plan geçişlerini izle
   */
  private setupAppStateListener(): void {
    this.appStateSubscription = AppState.addEventListener(
      'change',
      (nextState: AppStateStatus) => {
        console.log('[Service] App state:', nextState);

        if (nextState === 'background' || nextState === 'inactive') {
          // Arka plana geçince foreground service devreye girer
          // Ekstra bir şey yapmana gerek yok
          console.log('[Service] Arka planda, Foreground Service koruyor...');
        } else if (nextState === 'active') {
          // Ön plana gelince sağlık kontrolü yap
          this.healthCheck();
        }
      }
    );
  }

  /**
   * Native WorkManager'dan gelen RESTART_SERVICE eventini dinle
   */
  private setupNativeBridge(): void {
    if (!NativeModules.PrinterServiceBridge) return;

    const emitter = new NativeEventEmitter(NativeModules.PrinterServiceBridge);
    this.nativeBridgeSubscription = emitter.addListener(
      'RESTART_SERVICE',
      () => {
        console.log('[Service] WorkManager restart sinyali alındı');
        this.healthCheck();
      }
    );
  }

  /**
   * Sağlık kontrolü - her 30 saniyede bir ve uygulama açılınca
   */
  private async healthCheck(): Promise<void> {
    console.log('[Service] Sağlık kontrolü...');

    // Bluetooth bağlı mı?
    if (!this.bluetoothManager.isConnected()) {
      console.warn('[Service] Yazıcı bağlı değil, yeniden bağlanılıyor...');
      await this.bluetoothManager.connect(PRINTER_DEVICE_ADDRESS);
    }

    // Kuyruk kontrolü
    this.status.queueLength = this.printQueue.getLength();
    this.updateNotification();
  }

  /**
   * Foreground Service bildirimini güncelle
   */
  private updateNotification(): void {
    const qLen = this.printQueue.getLength();
    const btStatus = this.status.printerConnected ? '✓ Yazıcı bağlı' : '⚠ Yazıcı bekleniyor';
    const fbStatus = this.status.firebaseConnected ? '✓ Firebase bağlı' : '⚠ Firebase bekleniyor';

    ForegroundService.update({
      id: 1001,
      title: 'Yazıcı Servisi Aktif',
      message: `${btStatus} | ${fbStatus}${qLen > 0 ? ` | Kuyruk: ${qLen}` : ''}`,
    });
  }

  private startHeartbeat(): void {
    this.heartbeatTimer = setInterval(() => {
      console.log(
        `[Service] 💓 HEARTBEAT | ` +
        `Firebase: ${this.status.firebaseConnected ? '✓' : '✗'} | ` +
        `Yazıcı: ${this.status.printerConnected ? '✓' : '✗'} | ` +
        `Kuyruk: ${this.printQueue.getLength()}`
      );
      this.status.lastActivity = Date.now();
    }, HEARTBEAT_INTERVAL_MS);
  }

  private logStatus(): void {
    console.log(
      `[Service] Status | Firebase: ${this.status.firebaseConnected} | ` +
      `Yazıcı: ${this.status.printerConnected}`
    );
    this.updateNotification();
  }

  getStatus(): ServiceStatus {
    return { ...this.status };
  }

  /**
   * Servisi durdur (genellikle çağrılmaz, sadece geliştirme için)
   */
  async stop(): Promise<void> {
    console.log('[Service] Durduruluyor...');
    this.isRunning = false;

    if (this.heartbeatTimer) clearInterval(this.heartbeatTimer);
    if (this.appStateSubscription) this.appStateSubscription.remove();
    if (this.nativeBridgeSubscription) this.nativeBridgeSubscription.remove();

    this.firebaseListener.stop();
    this.bluetoothManager.destroy();
    this.printQueue.clear();

    await ForegroundService.stop();
    console.log('[Service] Durduruldu');
  }
}
