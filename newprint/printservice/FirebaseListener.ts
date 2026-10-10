// src/services/FirebaseListener.ts
import database from '@react-native-firebase/database';
import storage from '@react-native-firebase/storage';
import { PrintJob } from '../types/printer.types';

const FIREBASE_PATH = '/print_jobs'; // kendi path'ini yaz
const RECONNECT_DELAY_MS = 3000;

/**
 * Firebase Realtime Database dinleyicisi.
 * Bağlantı koptuğunda otomatik yeniden bağlanır.
 * "pending" durumundaki işleri dinler.
 */
export class FirebaseListener {
  private listenerRef: any = null;
  private isDestroyed = false;
  private onNewJob: (job: PrintJob) => void;
  private onConnectionChange: (connected: boolean) => void;
  private reconnectTimer: ReturnType<typeof setTimeout> | null = null;

  constructor(
    onNewJob: (job: PrintJob) => void,
    onConnectionChange: (connected: boolean) => void
  ) {
    this.onNewJob = onNewJob;
    this.onConnectionChange = onConnectionChange;
  }

  start(): void {
    console.log('[Firebase] Dinleyici başlatılıyor...');
    this.setupConnectionMonitor();
    this.attachListener();
  }

  /**
   * Firebase bağlantı durumunu izle
   */
  private setupConnectionMonitor(): void {
    database()
      .ref('.info/connected')
      .on('value', snapshot => {
        const connected = snapshot.val() === true;
        console.log(`[Firebase] Bağlantı: ${connected ? 'VAR' : 'YOK'}`);
        this.onConnectionChange(connected);

        if (!connected && !this.isDestroyed) {
          // Bağlantı kopunca listener'ı yeniden kur
          this.scheduleReattach();
        }
      });
  }

  /**
   * Yeni baskı işlerini dinle
   */
  private attachListener(): void {
    if (this.listenerRef) {
      this.listenerRef.off(); // önce eskiyi temizle
    }

    this.listenerRef = database()
      .ref(FIREBASE_PATH)
      .orderByChild('status')
      .equalTo('pending');

    this.listenerRef.on(
      'child_added',
      async (snapshot: any) => {
        const data = snapshot.val();
        const key = snapshot.key;

        if (!data || !key) return;

        console.log('[Firebase] Yeni baskı işi:', key);

        const job: PrintJob = {
          id: key,
          imageUrl: data.imageUrl,
          createdAt: data.createdAt || Date.now(),
          status: 'pending',
          retryCount: 0,
        };

        // Eğer URL'den resim indirmek gerekiyorsa:
        if (data.storagePath) {
          try {
            const url = await storage().ref(data.storagePath).getDownloadURL();
            job.imageUrl = url;
          } catch (err) {
            console.error('[Firebase] Storage URL alınamadı:', err);
          }
        }

        this.onNewJob(job);

        // Firebase'de durumu "processing" yap (çift tetiklemeyi önler)
        await database()
          .ref(`${FIREBASE_PATH}/${key}/status`)
          .set('processing');
      },
      (error: Error) => {
        console.error('[Firebase] Listener hatası:', error.message);
        this.scheduleReattach();
      }
    );
  }

  /**
   * Baskı işini tamamlandı olarak işaretle
   */
  async markAsDone(jobId: string): Promise<void> {
    try {
      await database().ref(`${FIREBASE_PATH}/${jobId}`).update({
        status: 'done',
        completedAt: Date.now(),
      });
    } catch (err) {
      console.error('[Firebase] Durum güncellenemedi:', err);
    }
  }

  /**
   * Baskı işini hatalı olarak işaretle
   */
  async markAsFailed(jobId: string, reason: string): Promise<void> {
    try {
      await database().ref(`${FIREBASE_PATH}/${jobId}`).update({
        status: 'failed',
        failReason: reason,
        failedAt: Date.now(),
      });
    } catch (err) {
      console.error('[Firebase] Hata durumu kaydedilemedi:', err);
    }
  }

  private scheduleReattach(): void {
    if (this.isDestroyed) return;

    if (this.reconnectTimer) clearTimeout(this.reconnectTimer);

    this.reconnectTimer = setTimeout(() => {
      console.log('[Firebase] Listener yeniden kuruluyor...');
      this.attachListener();
    }, RECONNECT_DELAY_MS);
  }

  stop(): void {
    this.isDestroyed = true;
    if (this.listenerRef) {
      this.listenerRef.off();
      this.listenerRef = null;
    }
    if (this.reconnectTimer) {
      clearTimeout(this.reconnectTimer);
    }
    database().ref('.info/connected').off();
    console.log('[Firebase] Dinleyici durduruldu');
  }
}
