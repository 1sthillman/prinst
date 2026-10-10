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

const CHUNK_SIZE     = 30;
const CHUNK_PAUSE_MS = 300;
const ROW_DELAY_MS   = 20;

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
  window.__BLUETOOTH_STATE__.listeners.forEach(l => {
    try { l(); } catch { /* ignore */ }
  });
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
  notifyListeners();
  console.log('✓ Connected:', device.deviceId);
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
  } catch {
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

// ─── YARDIMCI: Print start komutu oluştur ────────────────────────────────────
// Yazıcıya "toplam X satır basacaksın" diyoruz.
// Format: 2221A2 00 [HI] [LO] FFFF
// Örnek 500 satır: hi=0x01, lo=0xF4
function buildPrintStartCmd(totalRows: number): string {
  const hi = Math.floor(totalRows / 256).toString(16).padStart(2, '0');
  const lo = (totalRows % 256).toString(16).padStart(2, '0');
  return `2221A200${hi}${lo}FFFF`;
}

// ─── ANA YAZDIR ──────────────────────────────────────────────────────────────
export const printBluetooth = async (
  imageData: Uint8Array,
  rowCount: number,
  settings: PrinterSettings,
  onProgress?: (progress: number) => void
): Promise<boolean> => {
  const deviceId = window.__BLUETOOTH_STATE__.deviceId;
  if (!deviceId) throw new Error('Yazıcı bağlı değil');

  const actualRowCount = Math.floor(rowCount);
  const paperWidthPx   = settings.paperWidth === 58 ? 384 : 576;
  const bytesPerRow    = Math.ceil(paperWidthPx / 8);

  const isBanner   = actualRowCount > 200;
  const chunkSize  = settings.chunkSize    ?? CHUNK_SIZE;
  const chunkPause = settings.chunkPauseMs ?? (isBanner ? 400 : CHUNK_PAUSE_MS);
  const rowDelay   = Math.max(ROW_DELAY_MS, settings.rowDelayMs ?? ROW_DELAY_MS);

  console.log(`🖨️ ${isBanner ? '📜 PANKART' : '📄 NORMAL'} — ${actualRowCount} satır`);

  try {
    // ── 1. Yazıcıyı sıfırla ve hazırla ───────────────────────────────────
    await sendCommand('2221A70000000000', 200);
    await sendCommand('2221B10001000000FF', 200);
    await sendCommand('2221A10001000000FF', 200);

    // ── 2. Yoğunluk ───────────────────────────────────────────────────────
    const intensityHex = settings.intensity.toString(16).padStart(2, '0');
    await sendCommand(`2221A9000400000230${intensityHex}0000`, 100);

    // ── 3. PRINT START — toplam satır sayısını yazıcıya bildir ────────────
    // Bu kritik! Yazıcı "kaç satır bekleyeceğini" bu komutla öğreniyor.
    const printStartCmd = buildPrintStartCmd(actualRowCount);
    console.log(`PRINT START komutu: ${printStartCmd} (${actualRowCount} satır)`);
    await sendCommand(printStartCmd, 200);

    // ── 4. Satırları chunk'lar halinde gönder ─────────────────────────────
    let sentRows = 0;

    while (sentRows < actualRowCount) {
      const chunkEnd    = Math.min(sentRows + chunkSize, actualRowCount);
      const chunkNum    = Math.floor(sentRows / chunkSize) + 1;
      const totalChunks = Math.ceil(actualRowCount / chunkSize);

      console.log(`📦 Chunk ${chunkNum}/${totalChunks}: satır ${sentRows}–${chunkEnd - 1}`);

      for (let i = sentRows; i < chunkEnd; i++) {
        const start = i * bytesPerRow;
        let   row   = imageData.slice(start, start + bytesPerRow);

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

        await sleep(rowDelay);
      }

      sentRows = chunkEnd;

      const percent = Math.round((sentRows / actualRowCount) * 100);
      if (onProgress) onProgress(Math.min(percent, 99));
      console.log(`✓ %${percent} — ${sentRows}/${actualRowCount} satır`);

      // Chunk arası mola
      if (sentRows < actualRowCount) {
        console.log(`⏸️ Mola ${chunkPause}ms`);
        await sleep(chunkPause);
      }
    }

    // ── 5. Bitir ──────────────────────────────────────────────────────────
    await sleep(300);
    await sendCommand('2221AD000100000000', 200); // END PRINT
    await sendCommand('2221A40001000000',   100); // FEED

    console.log('✅ Baskı tamamlandı');
    if (onProgress) onProgress(100);
    return true;

  } catch (error) {
    console.error('❌ PRINT ERROR:', error);
    try { await sendCommand('2221A70000000000', 200); } catch { /* ignore */ }
    throw error;
  }
};