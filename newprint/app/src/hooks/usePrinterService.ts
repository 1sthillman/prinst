import { useState, useEffect, useCallback } from 'react';
import { registerPlugin } from '@capacitor/core';

interface PrinterServicePlugin {
  startService(options: { bluetoothAddress: string; watchDirectory?: string }): Promise<void>;
  stopService(): Promise<void>;
  getPairedDevices(): Promise<{ devices: BluetoothDevice[] }>;
  requestBatteryOptimizationExemption(): Promise<void>;
  isBatteryOptimizationIgnored(): Promise<{ ignored: boolean }>;
  addListener(eventName: string, listenerFunc: (data: any) => void): Promise<any>;
  removeAllListeners(): Promise<void>;
}

export interface BluetoothDevice {
  name: string;
  address: string;
  type: number;
}

export type PrinterStatus =
  | 'IDLE'
  | 'CONNECTING'
  | 'CONNECTED'
  | 'DISCONNECTED'
  | 'PRINTING'
  | 'STOPPED'
  | string;

export interface PrinterServiceHook {
  status: PrinterStatus;
  isRunning: boolean;
  isBatteryExempt: boolean;
  pairedDevices: BluetoothDevice[];
  start: (bluetoothAddress: string, watchDir?: string) => Promise<void>;
  stop: () => Promise<void>;
  fetchPairedDevices: () => Promise<BluetoothDevice[]>;
  requestBatteryExemption: () => Promise<void>;
}

const PrinterService = registerPlugin<PrinterServicePlugin>('PrinterService');

const DEFAULT_WATCH_DIR = '/storage/emulated/0/PrintQueue';

export function usePrinterService(): PrinterServiceHook {
  const [status, setStatus] = useState<PrinterStatus>('IDLE');
  const [isRunning, setIsRunning] = useState(false);
  const [isBatteryExempt, setIsBatteryExempt] = useState(false);
  const [pairedDevices, setPairedDevices] = useState<BluetoothDevice[]>([]);

  useEffect(() => {
    // Listener ekle - değişkene atamaya gerek yok
    PrinterService.addListener('printerStatusChanged', (data: { status: string }) => {
      console.log('[PrinterService] Durum:', data.status);
      setStatus(data.status);

      if (data.status === 'STOPPED' || data.status === 'IDLE') {
        setIsRunning(false);
      } else if (
        data.status === 'CONNECTED' ||
        data.status === 'CONNECTING' ||
        data.status === 'DISCONNECTED' ||
        data.status.startsWith('PRINTING')
      ) {
        setIsRunning(true);
      }
    });

    PrinterService.isBatteryOptimizationIgnored().then((result) => {
      setIsBatteryExempt(result.ignored);
    });

    return () => {
      PrinterService.removeAllListeners();
    };
  }, []);

  const start = useCallback(async (
    bluetoothAddress: string,
    watchDir: string = DEFAULT_WATCH_DIR
  ): Promise<void> => {
    const macRegex = /^([0-9A-Fa-f]{2}:){5}([0-9A-Fa-f]{2})$/;
    if (!macRegex.test(bluetoothAddress)) {
      throw new Error(`Geçersiz Bluetooth MAC adresi: ${bluetoothAddress}`);
    }

    console.log('[PrinterService] Başlatılıyor:', bluetoothAddress);
    setStatus('CONNECTING');
    setIsRunning(true);

    await PrinterService.startService({
      bluetoothAddress,
      watchDirectory: watchDir,
    });

    const exempt = await PrinterService.isBatteryOptimizationIgnored();
    if (!exempt.ignored) {
      console.log('[PrinterService] Pil optimizasyonu muafiyeti öneriliyor');
    }
  }, []);

  const stop = useCallback(async (): Promise<void> => {
    console.log('[PrinterService] Durduruluyor');
    await PrinterService.stopService();
    setStatus('STOPPED');
    setIsRunning(false);
  }, []);

  const fetchPairedDevices = useCallback(async (): Promise<BluetoothDevice[]> => {
    try {
      const result = await PrinterService.getPairedDevices();
      setPairedDevices(result.devices);
      return result.devices;
    } catch (e: any) {
      console.error('[PrinterService] Cihaz listesi alınamadı:', e.message);
      return [];
    }
  }, []);

  const requestBatteryExemption = useCallback(async (): Promise<void> => {
    await PrinterService.requestBatteryOptimizationExemption();
  }, []);

  return {
    status,
    isRunning,
    isBatteryExempt,
    pairedDevices,
    start,
    stop,
    fetchPairedDevices,
    requestBatteryExemption,
  };
}

export function getStatusLabel(status: PrinterStatus): string {
  if (status === 'CONNECTED')    return '🟢 Yazıcı Bağlı';
  if (status === 'CONNECTING')   return '🟡 Bağlanıyor…';
  if (status === 'DISCONNECTED') return '🔴 Bağlantı Kesildi';
  if (status === 'STOPPED')      return '⚫ Servis Kapalı';
  if (status === 'IDLE')         return '⚪ Bekleniyor';
  if (status.startsWith('PRINTING'))      return '🖨️ Yazdırılıyor…';
  if (status.startsWith('PRINT_SUCCESS')) return '✅ Yazdırıldı';
  if (status.startsWith('PRINT_FAILED'))  return '❌ Yazdırma Başarısız';
  return status;
}

export function getStatusColor(status: PrinterStatus): string {
  if (status === 'CONNECTED')              return '#22C55E';
  if (status === 'CONNECTING')             return '#EAB308';
  if (status === 'DISCONNECTED')           return '#EF4444';
  if (status.startsWith('PRINTING'))       return '#3B82F6';
  if (status.startsWith('PRINT_SUCCESS'))  return '#22C55E';
  if (status.startsWith('PRINT_FAILED'))   return '#EF4444';
  return '#6B7280';
}
