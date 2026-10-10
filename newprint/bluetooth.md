// ============================================
// GLOBAL BLUETOOTH MANAGER - WINDOW LEVEL!
// React'ten tamamen bağımsız, tüm sayfalarda çalışır!
// ============================================

import { BleClient, numbersToDataView } from '@capacitor-community/bluetooth-le';
import { Capacitor } from '@capacitor/core';
import type { PrinterSettings } from '@/types';

const SERVICE_UUID   = '0000ae30-0000-1000-8000-00805f9b34fb';
const CMD_CHAR_UUID  = '0000ae01-0000-1000-8000-00805f9b34fb';
const DATA_CHAR_UUID = '0000ae03-0000-1000-8000-00805f9b34fb';

// ─── CHUNK AYARLARI ──────────────────────────────────────────────────────────
// Kaç satırda bir yazıcıya "nefes" aldırıyoruz?
// Çok büyük → buffer taşar, çok küçük → çok yavaş
const CHUNK_SIZE     = 30;   // satır sayısı
const CHUNK_PAUSE_MS = 350;  // ms — yazıcının buffer'ı boşaltması için
const ROW_DELAY_MS   = 20;   // her satır arası minimum bekleme

// ─────────────────────────────────────────────────────────────────────────────

declare global {
  interface Window {
    __BLUETOOTH_STATE__: {
      deviceId: string | null;
      deviceName: string | null;
      isConnected: boolean;
      isInitialized: boolean;
      listeners: Set<() => void>;
    };
  }
}

if (typeof window !== 'undefined' && !window.__BLUETOOTH_STATE__) {
  window.__BLUETOOTH_STATE__ = {
    deviceId: null,
    deviceName: null,
    isConnected: false,
    isInitialized: false,
    listeners: new Set(),
  };
}

const hexToBytes = (hex: string): number[] => {
  const bytes: number[] = [];
  for (let i = 0; i < hex.length; i += 2) {
    bytes.push(parseInt(hex.substr(i, 2), 16));
  }
  return bytes;
};

const sleep = (ms: number) => new Promise<void>(r => setTimeout(r, ms));

const notifyListeners = () => {
  window.__BLUETOOTH_STATE__.listeners.forEach(l => { try { l(); } catch { /* ignore */ } });
};

export const subscribeToBluetoothState = (listener: () => void): (() => void) => {
  window.__BLUETOOTH_STATE__.listeners.add(listener);
  return () => window.__BLUETOOTH_STATE__.listeners.delete(listener);
};

export const getBluetoothState = () => ({
  deviceId  : window.__BLUETOOTH_STATE__.deviceId,
  deviceName: window.__BLUETOOTH_STATE__.deviceName,
  isConnected: window.__BLUETOOTH_STATE__.isConnected,
});

export const initializeBLE = async (): Promise<void> => {
  if (window.__BLUETOOTH_STATE__.isInitialized) return;
  if (!Capacitor.isNativePlatform()) return;
  await BleClient.initialize();
  window.__BLUETOOTH_STATE__.isInitialized = true;
  console.log('✓ BLE initialized');
};

export const sendCommand = async (hexCmd: string, delayMs = 300): Promise<void> => {
  if (!window.__BLUETOOTH_STATE__.deviceId) throw new Error('Yazıcı bağlı değil');
  const bytes = hexToBytes(hexCmd);
  await BleClient.writeWithoutResponse(
    window.__BLUETOOTH_STATE__.deviceId,
    SERVICE_UUID,
    CMD_CHAR_UUID,
    numbersToDataView(bytes)
  );
  if (delayMs > 0) await sleep(delayMs);
};

export const connectBluetooth = async (): Promise<boolean> => {
  if (!Capacitor.isNativePlatform()) throw new Error('Sadece mobil cihazlarda çalışır');

  await initializeBLE();
  const enabled = await BleClient.isEnabled();
  if (!enabled) await BleClient.requestEnable();

  const device = await BleClient.requestDevice({
    namePrefix: 'MXW01',
    optionalServices: [SERVICE_UUID],
  });

  await BleClient.connect(device.deviceId, (deviceId) => {
    console.warn('⚠️ Disconnected:', deviceId);
    window.__BLUETOOTH_STATE__.deviceId   = null;
    window.__BLUETOOTH_STATE__.deviceName = null;
    window.__BLUETOOTH_STATE__.isConnected = false;
    notifyListeners();
  });

  await sleep(1500);

  window.__BLUETOOTH_STATE__.deviceId   = device.deviceId;
  window.__BLUETOOTH_STATE__.deviceName = device.name || 'MXW01';
  window.__BLUETOOTH_STATE__.isConnected = true;
  localStorage.setItem('lastConnectedDevice', device.deviceId);
  console.log('✓ Connected:', device.deviceId);
  notifyListeners();
  return true;
};

export const autoConnectBluetooth = async (): Promise<boolean> => {
  if (!Capacitor.isNativePlatform()) return false;
  const lastDeviceId = localStorage.getItem('lastConnectedDevice');
  if (!lastDeviceId) return false;

  try {
    await initializeBLE();
    await BleClient.connect(lastDeviceId, (deviceId) => {
      console.warn('⚠️ Disconnected:', deviceId);
      window.__BLUETOOTH_STATE__.deviceId   = null;
      window.__BLUETOOTH_STATE__.deviceName = null;
      window.__BLUETOOTH_STATE__.isConnected = false;
      notifyListeners();
    });
    await sleep(1500);
    window.__BLUETOOTH_STATE__.deviceId   = lastDeviceId;
    window.__BLUETOOTH_STATE__.deviceName = 'MXW01';
    window.__BLUETOOTH_STATE__.isConnected = true;
    notifyListeners();
    console.log('✓ Auto-connected');
    return true;
  } catch (e) {
    localStorage.removeItem('lastConnectedDevice');
    return false;
  }
};

export const disconnectBluetooth = async (): Promise<void> => {
  if (window.__BLUETOOTH_STATE__.deviceId) {
    try { await BleClient.disconnect(window.__BLUETOOTH_STATE__.deviceId); } catch { /* ignore */ }
  }
  window.__BLUETOOTH_STATE__.deviceId   = null;
  window.__BLUETOOTH_STATE__.deviceName = null;
  window.__BLUETOOTH_STATE__.isConnected = false;
  notifyListeners();
};

// ─── ANA YAZDIR FONKSİYONU ───────────────────────────────────────────────────
/**
 * CHUNK SİSTEMİ:
 *
 * Eski kod → tüm satırları art arda gönderiyordu:
 *   satır1 satır2 satır3 ... satır500  (yazıcı buffer dolunca SUSUYORDU)
 *
 * Yeni kod → 30 satır gönder, 350ms dur, 30 satır gönder, 350ms dur...
 *   [satır 1-30] → 350ms bekle
 *   [satır 31-60] → 350ms bekle
 *   [satır 61-90] → 350ms bekle
 *   ...
 *   Yazıcı her molada buffer'ı boşaltır, bir daha dolar, sorun olmaz.
 */
export const printBluetooth = async (
  imageData: Uint8Array,
  rowCount: number,
  settings: PrinterSettings,
  onProgress?: (progress: number) => void
): Promise<boolean> => {
  const deviceId = window.__BLUETOOTH_STATE__.deviceId;
  console.log('🖨️ PRINT START — deviceId:', deviceId);

  if (!deviceId) throw new Error('Yazıcı bağlı değil');

  const actualRowCount = Math.floor(rowCount);
  const paperWidthPx   = settings.paperWidth === 58 ? 384 : 576;
  const bytesPerRow    = Math.ceil(paperWidthPx / 8);

  // Pankart modu: 200+ satır daha uzun mola alır
  const isBanner   = actualRowCount > 200;
  const chunkSize  = settings.chunkSize    ?? CHUNK_SIZE;
  const chunkPause = settings.chunkPauseMs ?? (isBanner ? 500 : CHUNK_PAUSE_MS);
  const rowDelay   = Math.max(ROW_DELAY_MS, settings.rowDelayMs ?? ROW_DELAY_MS);

  console.log(`${isBanner ? '📜 PANKART' : '📄 NORMAL'} modu`);
  console.log(`Satır: ${actualRowCount}, Chunk: ${chunkSize}, Mola: ${chunkPause}ms`);

  try {
    // ── Yazıcıyı hazırla (ESKİ FORMAT KORUNDU) ────────────────────────────
    console.log('Yazıcı hazırlanıyor...');
    await sendCommand('2221A70000000000', 200);
    await sendCommand('2221B10001000000FF', 200);
    await sendCommand('2221A10001000000FF', 200);

    const intensityCmd = `2221A9000400000230${settings.intensity.toString(16).padStart(2, '0')}0000`;
    await sendCommand(intensityCmd, 100);

    // ── CHUNK DÖNGÜSÜ ──────────────────────────────────────────────────────
    let sentRows = 0;

    while (sentRows < actualRowCount) {
      const chunkEnd  = Math.min(sentRows + chunkSize, actualRowCount);
      const chunkNum  = Math.floor(sentRows / chunkSize) + 1;
      const totalChunks = Math.ceil(actualRowCount / chunkSize);

      console.log(`📦 Chunk ${chunkNum}/${totalChunks}: satır ${sentRows}–${chunkEnd - 1}`);

      // Bu chunk'taki satırları gönder
      for (let i = sentRows; i < chunkEnd; i++) {
        const rowStart = i * bytesPerRow;
        const rowEnd   = rowStart + bytesPerRow;
        let   row      = imageData.slice(rowStart, rowEnd);

        // Eksik byte varsa doldur
        if (row.length < bytesPerRow) {
          const padded = new Uint8Array(bytesPerRow);
          padded.set(row);
          row = padded;
        }

        await BleClient.writeWithoutResponse(
          deviceId,
          SERVICE_UUID,
          DATA_CHAR_UUID,
          numbersToDataView(Array.from(row))
        );

        // Satır arası kısa bekleme
        await sleep(rowDelay);
      }

      sentRows = chunkEnd;

      // İlerleme bildir
      const percent = Math.round((sentRows / actualRowCount) * 100);
      if (onProgress) onProgress(Math.min(percent, 99));
      console.log(`✓ Chunk tamamlandı — %${percent}`);

      // Chunk arası mola — YAZICININ NEFES ALMASI İÇİN KRİTİK!
      if (sentRows < actualRowCount) {
        console.log(`⏸️ Mola: ${chunkPause}ms`);
        await sleep(chunkPause);
      }
    }

    // ── Bitir ─────────────────────────────────────────────────────────────
    console.log('Baskı bitiriliyor...');
    await sleep(300);
    await sendCommand('2221AD000100000000', 200);  // END PRINT
    await sendCommand('2221A40001000000',   100);  // FEED

    console.log('✅ Baskı tamamlandı');
    if (onProgress) onProgress(100);
    return true;

  } catch (error) {
    console.error('❌ PRINT ERROR:', error);

    try {
      await sendCommand('2221A70000000000', 200);
    } catch { /* reset başarısız olabilir */ }

    throw error;
  }
};