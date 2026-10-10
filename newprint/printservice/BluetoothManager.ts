// src/services/BluetoothManager.ts
import { NativeEventEmitter, NativeModules } from 'react-native';
import { PrinterStatus } from '../types/printer.types';

const RECONNECT_INTERVAL_MS = 5000;  // 5 saniyede bir yeniden dene
const MAX_RECONNECT_ATTEMPTS = 999;  // Sonsuz deneme (pratikte)

/**
 * Bluetooth bağlantısını yöneten sınıf.
 * Bağlantı koptuğunda otomatik yeniden bağlanır.
 * Exponential backoff ile sistemi yormaz.
 */
export class BluetoothManager {
  private targetAddress: string | null = null;
  private status: PrinterStatus = { connected: false };
  private reconnectTimer: ReturnType<typeof setTimeout> | null = null;
  private reconnectAttempts = 0;
  private isDestroyed = false;
  private onStatusChange: (status: PrinterStatus) => void;

  // Bu kütüphaneyi kullanıyoruz: react-native-bluetooth-classic
  // veya react-native-thermal-printer (yazıcıya göre değişir)
  private BT = NativeModules.RNBluetoothClassic;
  private emitter = new NativeEventEmitter(NativeModules.RNBluetoothClassic);

  constructor(onStatusChange: (status: PrinterStatus) => void) {
    this.onStatusChange = onStatusChange;
    this.setupListeners();
  }

  private setupListeners(): void {
    // Bağlantı kesilince otomatik yeniden bağlan
    this.emitter.addListener('onDeviceDisconnected', (event: any) => {
      if (event.address === this.targetAddress) {
        console.log('[BT] Bağlantı koptu! Yeniden bağlanılıyor...');
        this.status = { connected: false, deviceAddress: this.targetAddress };
        this.onStatusChange(this.status);
        this.scheduleReconnect();
      }
    });

    this.emitter.addListener('onDeviceConnected', (event: any) => {
      console.log('[BT] Bağlantı kuruldu:', event.name);
      this.reconnectAttempts = 0;
      this.clearReconnectTimer();
      this.status = {
        connected: true,
        deviceName: event.name,
        deviceAddress: event.address,
        lastConnected: Date.now(),
      };
      this.onStatusChange(this.status);
    });
  }

  async connect(deviceAddress: string): Promise<boolean> {
    this.targetAddress = deviceAddress;
    return this.attemptConnect();
  }

  private async attemptConnect(): Promise<boolean> {
    if (this.isDestroyed || !this.targetAddress) return false;

    try {
      console.log(`[BT] Bağlanılıyor... (Deneme: ${this.reconnectAttempts + 1})`);
      const device = await this.BT.connectToDevice(this.targetAddress);

      if (device) {
        console.log('[BT] Başarıyla bağlandı:', device.name);
        this.status = {
          connected: true,
          deviceName: device.name,
          deviceAddress: device.address,
          lastConnected: Date.now(),
        };
        this.onStatusChange(this.status);
        this.reconnectAttempts = 0;
        return true;
      }
    } catch (error: any) {
      console.error('[BT] Bağlantı hatası:', error.message);
    }

    this.status = { connected: false, deviceAddress: this.targetAddress };
    this.onStatusChange(this.status);
    this.scheduleReconnect();
    return false;
  }

  private scheduleReconnect(): void {
    if (this.isDestroyed || this.reconnectAttempts >= MAX_RECONNECT_ATTEMPTS) return;

    this.clearReconnectTimer();

    // Exponential backoff: 5s, 10s, 20s... max 60s
    const delay = Math.min(
      RECONNECT_INTERVAL_MS * Math.pow(2, Math.min(this.reconnectAttempts, 5)),
      60000
    );

    console.log(`[BT] ${delay / 1000}s sonra yeniden bağlanılacak...`);
    this.reconnectAttempts++;

    this.reconnectTimer = setTimeout(() => {
      this.attemptConnect();
    }, delay);
  }

  private clearReconnectTimer(): void {
    if (this.reconnectTimer) {
      clearTimeout(this.reconnectTimer);
      this.reconnectTimer = null;
    }
  }

  /**
   * Yazıcıya ham veri gönder
   */
  async sendData(data: Uint8Array): Promise<boolean> {
    if (!this.status.connected || !this.targetAddress) {
      console.warn('[BT] Bağlı değil, veri gönderilemedi');
      return false;
    }

    try {
      await this.BT.writeToDevice(this.targetAddress, data);
      return true;
    } catch (error: any) {
      console.error('[BT] Veri gönderme hatası:', error.message);
      this.scheduleReconnect();
      return false;
    }
  }

  isConnected(): boolean {
    return this.status.connected;
  }

  destroy(): void {
    this.isDestroyed = true;
    this.clearReconnectTimer();
    this.emitter.removeAllListeners('onDeviceDisconnected');
    this.emitter.removeAllListeners('onDeviceConnected');
  }
}
