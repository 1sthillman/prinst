import { useState, useCallback, useRef, useEffect } from 'react';
import { BleClient, numbersToDataView } from '@capacitor-community/bluetooth-le';
import type { PrinterSettings } from '@/types';

export type PaperWidth = 58 | 80;

export interface ConnectionStatus {
  connected: boolean;
  deviceName?: string;
  error?: string;
}

const SERVICE_UUID = '0000ae30-0000-1000-8000-00805f9b34fb';
const CMD_CHAR_UUID = '0000ae01-0000-1000-8000-00805f9b34fb';
const DATA_CHAR_UUID = '0000ae03-0000-1000-8000-00805f9b34fb';

// GLOBAL STATE - Sayfa değişince bağlantı kopmasın!
let globalDeviceId: string | null = null;
let globalIsConnected = false;
let bleInitialized = false;

// Helper function to convert hex string to byte array
const hexToBytes = (hex: string): number[] => {
  const bytes: number[] = [];
  for (let i = 0; i < hex.length; i += 2) {
    bytes.push(parseInt(hex.substr(i, 2), 16));
  }
  return bytes;
};

// GLOBAL BLE INITIALIZATION - Sadece bir kez çalışır
const initializeBLE = async () => {
  if (bleInitialized) {
    console.log('BLE already initialized');
    return;
  }
  
  try {
    await BleClient.initialize();
    bleInitialized = true;
    console.log('✓ BLE Client initialized (GLOBAL)');
  } catch (error) {
    console.error('BLE initialization error:', error);
    throw error;
  }
};

export function useNativeBLEPrinter() {
  const [status, setStatus] = useState<ConnectionStatus>({ 
    connected: globalIsConnected 
  });
  const [progress, setProgress] = useState(0);
  const [permissions, setPermissions] = useState({ bluetooth: false, location: false });
  const abortRef = useRef(false);

  useEffect(() => {
    // BLE'yi başlat (sadece ilk kez)
    initializeBLE().then(() => {
      checkPermissions();
      
      // Global state'ten bağlantı durumunu al
      if (globalIsConnected && globalDeviceId) {
        console.log('Restoring connection state:', globalDeviceId);
        setStatus({ connected: true, deviceName: 'MXW01' });
      }
    });
  }, []);

  const checkPermissions = useCallback(async () => {
    try {
      const enabled = await BleClient.isEnabled();
      setPermissions({ bluetooth: enabled, location: enabled });
      return { bluetooth: enabled, location: enabled };
    } catch (error) {
      console.error('Permission check error:', error);
      return { bluetooth: false, location: false };
    }
  }, []);

  const resetConnection = useCallback(() => {
    console.log('⚠️ RESET CONNECTION CALLED');
    globalDeviceId = null;
    globalIsConnected = false;
    setStatus({ connected: false });
    setProgress(0);
  }, []);

  const sendCommand = useCallback(async (hexCmd: string, delayMs: number = 300): Promise<void> => {
    if (!globalDeviceId) {
      throw new Error('Yazıcı bağlı değil');
    }

    const bytes = hexToBytes(hexCmd);
    const dataView = numbersToDataView(bytes);

    try {
      await BleClient.writeWithoutResponse(
        globalDeviceId,
        SERVICE_UUID,
        CMD_CHAR_UUID,
        dataView
      );
    } catch (e) {
      console.error('Command write error:', e);
      throw new Error('Komut gönderilemedi');
    }

    if (delayMs > 0) {
      await new Promise(r => setTimeout(r, delayMs));
    }
  }, []);

  const print = useCallback(async (
    imageData: Uint8Array,
    rowCount: number,
    settings: PrinterSettings
  ): Promise<boolean> => {
    console.log('🖨️ PRINT START');
    console.log('Global Device ID:', globalDeviceId);
    console.log('Global Connected:', globalIsConnected);
    
    if (!globalDeviceId) {
      throw new Error('Yazıcı bağlı değil');
    }

    const actualRowCount = Math.floor(rowCount);
    const paperWidthPx = settings.paperWidth === 58 ? 384 : 576;
    const bytesPerRow = Math.ceil(paperWidthPx / 8);

    console.log(`Rows: ${actualRowCount}, BytesPerRow: ${bytesPerRow}`);
    console.log(`Total data: ${imageData.length} bytes`);
    console.log(`Expected: ${actualRowCount * bytesPerRow} bytes`);

    try {
      abortRef.current = false;
      setProgress(0);

      // Reset and prepare
      console.log('Preparing printer...');
      await sendCommand('2221A70000000000', 200);
      await sendCommand('2221B10001000000FF', 200);
      await sendCommand('2221A10001000000FF', 200);

      // Intensity
      const intensityCmd = `2221A9000400000230${settings.intensity.toString(16).padStart(2, '0')}0000`;
      await sendCommand(intensityCmd, 100);

      console.log('Sending data...');

      // Send all rows - CRITICAL: Tüm satırları gönder!
      const rowDelay = settings.rowDelayMs || 15;
      for (let i = 0; i < actualRowCount; i++) {
        if (abortRef.current) {
          console.log('Print aborted by user');
          throw new Error('Yazdırma iptal edildi');
        }

        const rowStart = i * bytesPerRow;
        const rowEnd = rowStart + bytesPerRow;
        const row = imageData.slice(rowStart, rowEnd);
        
        // CRITICAL: Satır eksikse padding ekle
        if (row.length < bytesPerRow) {
          console.warn(`Row ${i} is short: ${row.length}/${bytesPerRow}, padding...`);
          const paddedRow = new Uint8Array(bytesPerRow);
          paddedRow.set(row);
          const dataView = numbersToDataView(Array.from(paddedRow));
          await BleClient.writeWithoutResponse(
            globalDeviceId,
            SERVICE_UUID,
            DATA_CHAR_UUID,
            dataView
          );
        } else {
          const dataView = numbersToDataView(Array.from(row));
          await BleClient.writeWithoutResponse(
            globalDeviceId,
            SERVICE_UUID,
            DATA_CHAR_UUID,
            dataView
          );
        }

        await new Promise(r => setTimeout(r, rowDelay));

        if (i % 50 === 0) {
          const percent = Math.round(((i + 1) / actualRowCount) * 100);
          setProgress(percent);
          console.log(`Progress: ${percent}% (${i + 1}/${actualRowCount})`);
        }
      }

      console.log('✓ All data sent, finishing...');
      await new Promise(r => setTimeout(r, 300));

      // End print
      console.log('Sending END PRINT...');
      await sendCommand('2221AD000100000000', 200);

      // Small feed
      console.log('Sending FEED...');
      await sendCommand('2221A40001000000', 100);

      console.log('✓ Print completed successfully');
      setProgress(100);
      
      // Reset progress after a moment
      setTimeout(() => setProgress(0), 1000);
      
      return true;
    } catch (error) {
      console.error('✗ PRINT ERROR:', error);
      setProgress(0);
      
      // Try to reset printer
      try {
        console.log('Attempting printer reset...');
        await sendCommand('2221A70000000000', 200);
        console.log('✓ Printer reset successful');
      } catch (e) {
        console.error('✗ Reset failed:', e);
      }

      throw error;
    }
  }, [sendCommand]);

  const connect = useCallback(async (): Promise<boolean> => {
    try {
      setStatus({ connected: false, error: undefined });

      const enabled = await BleClient.isEnabled();
      if (!enabled) {
        await BleClient.requestEnable();
      }

      console.log('Scanning for MXW01 devices...');
      const device = await BleClient.requestDevice({
        namePrefix: 'MXW01',
        optionalServices: [SERVICE_UUID],
      });

      console.log('Device selected:', device.name || device.deviceId);

      // CRITICAL: Disconnect callback - SADECE LOG, resetConnection ÇAĞIRMA!
      await BleClient.connect(device.deviceId, (deviceId) => {
        console.log('⚠️ Device disconnected callback:', deviceId);
        // SADECE global state'i güncelle, UI'ı tetikleme
        globalIsConnected = false;
        globalDeviceId = null;
      });

      await new Promise(r => setTimeout(r, 1500));

      // GLOBAL STATE'e kaydet
      globalDeviceId = device.deviceId;
      globalIsConnected = true;
      
      // Save device ID for auto-connect
      try {
        localStorage.setItem('lastConnectedDevice', device.deviceId);
        console.log('Device ID saved for auto-connect');
      } catch (e) {
        console.error('Failed to save device ID:', e);
      }
      
      setStatus({ connected: true, deviceName: device.name || 'MXW01' });
      console.log('✓ Connected (GLOBAL)');
      return true;
    } catch (error) {
      const errorMsg = error instanceof Error ? error.message : 'Bağlantı hatası';
      console.error('BLE Connection Error:', error);

      let userError = errorMsg;
      if (errorMsg.includes('cancelled') || errorMsg.includes('User')) {
        userError = 'Cihaz seçimi iptal edildi';
      } else if (errorMsg.includes('not found')) {
        userError = 'MXW01 yazıcı bulunamadı';
      } else if (errorMsg.includes('disabled')) {
        userError = 'Bluetooth kapalı';
      }

      setStatus({ connected: false, error: userError });
      resetConnection();
      return false;
    }
  }, [resetConnection]);

  const disconnect = useCallback(async () => {
    abortRef.current = true;

    if (globalDeviceId) {
      try {
        await BleClient.disconnect(globalDeviceId);
        console.log('✓ Disconnected');
      } catch (e) {
        console.error('Disconnect error:', e);
      }
    }

    resetConnection();
  }, [resetConnection]);

  const requestLocationPermission = useCallback(async (): Promise<boolean> => {
    try {
      const enabled = await BleClient.isEnabled();
      if (!enabled) {
        await BleClient.requestEnable();
      }
      await checkPermissions();
      return true;
    } catch (error) {
      console.error('Permission request error:', error);
      return false;
    }
  }, [checkPermissions]);

  const autoConnect = useCallback(async (): Promise<boolean> => {
    const lastDeviceId = localStorage.getItem('lastConnectedDevice');
    if (!lastDeviceId) {
      console.log('No previous device found');
      return false;
    }

    try {
      console.log('Auto-connecting to:', lastDeviceId);
      
      // CRITICAL: Disconnect callback - SADECE LOG
      await BleClient.connect(lastDeviceId, (deviceId) => {
        console.log('⚠️ Device disconnected callback:', deviceId);
        globalIsConnected = false;
        globalDeviceId = null;
      });

      await new Promise(r => setTimeout(r, 1500));

      globalDeviceId = lastDeviceId;
      globalIsConnected = true;
      setStatus({ connected: true, deviceName: 'MXW01' });
      console.log('✓ Auto-connected (GLOBAL)');
      return true;
    } catch (error) {
      console.error('Auto-connect failed:', error);
      localStorage.removeItem('lastConnectedDevice');
      return false;
    }
  }, []);

  return {
    status,
    progress,
    permissions,
    connect,
    disconnect,
    print,
    autoConnect,
    isConnected: globalIsConnected,
    device: globalDeviceId,
    requestLocationPermission,
  };
}
