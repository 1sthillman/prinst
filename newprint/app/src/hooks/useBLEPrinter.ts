// ============================================
// MXW01 Print Pro - Bluetooth Printer Hook (Düzeltilmiş)
// ============================================

import { useState, useRef, useCallback, useEffect } from 'react';
import type { PrinterSettings, BLEDevice } from '@/types';
import { 
  scanForDevices, 
  connectToDevice, 
  getCharacteristics, 
  initializePrinter, 
  finalizePrinter, 
  printImage, 
  disconnectDevice, 
  toBLEDevice,
  isBluetoothSupported,
  isBluetoothAvailable,
  saveLastConnectedDevice,
  getLastConnectedDevice,
  requestPermissions,
} from '@/lib/bluetooth';
import { BYTES_PER_ROW } from '@/lib/constants';
import { toast } from 'sonner';

interface UseBLEPrinterReturn {
  isConnected: boolean;
  device: BLEDevice | null;
  isConnecting: boolean;
  isPrinting: boolean;
  progress: number;
  error: string | null;
  connect: (acceptAllDevices?: boolean) => Promise<boolean>;
  disconnect: () => void;
  print: (imageData: Uint8Array, height: number) => Promise<void>;
  autoConnect: () => Promise<boolean>;
  requestBluetoothPermissions: () => Promise<boolean>;
}

export const useBLEPrinter = (settings: PrinterSettings): UseBLEPrinterReturn => {
  const [isConnected, setIsConnected] = useState(false);
  const [device, setDevice] = useState<BLEDevice | null>(null);
  const [isConnecting, setIsConnecting] = useState(false);
  const [isPrinting, setIsPrinting] = useState(false);
  const [progress, setProgress] = useState(0);
  const [error, setError] = useState<string | null>(null);

  const serverRef = useRef<BluetoothRemoteGATTServer | null>(null);
  const cmdCharRef = useRef<BluetoothRemoteGATTCharacteristic | null>(null);
  const dataCharRef = useRef<BluetoothRemoteGATTCharacteristic | null>(null);
  const deviceRef = useRef<BluetoothDevice | null>(null);

  // Bağlantı durumunu kontrol et
  useEffect(() => {
    const checkConnection = async () => {
      if (serverRef.current && !serverRef.current.connected) {
        setIsConnected(false);
        setDevice(null);
      }
    };

    const interval = setInterval(checkConnection, 2000);
    return () => clearInterval(interval);
  }, []);

  // Bağlan - DÜZELTİLMİŞ
  const connect = useCallback(async (acceptAllDevices: boolean = false): Promise<boolean> => {
    // Bluetooth desteğini kontrol et
    if (!isBluetoothSupported()) {
      const msg = 'Bluetooth desteklenmiyor. Lütfen Chrome tarayıcı kullanın.';
      setError(msg);
      toast.error(msg);
      return false;
    }

    const isAvailable = await isBluetoothAvailable();
    if (!isAvailable) {
      const msg = 'Bluetooth kullanılamıyor. Lütfen Bluetooth\'u açın.';
      setError(msg);
      toast.error(msg);
      return false;
    }

    setIsConnecting(true);
    setError(null);

    try {
      // Cihazı ara - BU GERÇEKTEN CİHAZ SEÇİM PENCERESİ AÇACAK
      const bluetoothDevice = await scanForDevices('MXW01', acceptAllDevices);
      deviceRef.current = bluetoothDevice;
      
      toast.info('Cihaza bağlanılıyor...');
      
      // Bağlan
      const server = await connectToDevice(bluetoothDevice);
      serverRef.current = server;
      
      // Karakteristikleri al
      const { cmdChar, dataChar } = await getCharacteristics(server);
      
      // Ref'lere kaydet
      cmdCharRef.current = cmdChar;
      dataCharRef.current = dataChar;
      
      // State güncelle
      const bleDevice = toBLEDevice(bluetoothDevice);
      setDevice(bleDevice);
      setIsConnected(true);
      
      // Son bağlanan cihazı kaydet
      await saveLastConnectedDevice({
        deviceId: bleDevice.deviceId,
        deviceName: bleDevice.name,
      });
      
      toast.success(`"${bleDevice.name}" bağlandı`);
      
      // Bağlantı kesildiğinde
      bluetoothDevice.addEventListener('gattserverdisconnected', () => {
        setIsConnected(false);
        setDevice(null);
        serverRef.current = null;
        cmdCharRef.current = null;
        dataCharRef.current = null;
        toast.warning('Bağlantı kesildi');
      });
      
      return true;
    } catch (err) {
      const message = err instanceof Error ? err.message : 'Bağlantı hatası';
      setError(message);
      toast.error(message);
      setIsConnected(false);
      return false;
    } finally {
      setIsConnecting(false);
    }
  }, []);

  // Otomatik bağlan (önceki cihaza)
  const autoConnect = useCallback(async (): Promise<boolean> => {
    if (!isBluetoothSupported()) return false;

    const lastDevice = await getLastConnectedDevice();
    if (!lastDevice) return false;

    setIsConnecting(true);
    setError(null);

    try {
      // @ts-expect-error - getDevices experimental API
      const devices = await navigator.bluetooth.getDevices?.() || [];
      const bluetoothDevice = devices.find((d: BluetoothDevice) => d.id === lastDevice.deviceId);
      
      if (bluetoothDevice && bluetoothDevice.gatt) {
        toast.info('Önceki cihaza bağlanılıyor...');
        
        const server = await bluetoothDevice.gatt.connect();
        serverRef.current = server;
        
        const { cmdChar, dataChar } = await getCharacteristics(server);
        cmdCharRef.current = cmdChar;
        dataCharRef.current = dataChar;
        
        const bleDevice = toBLEDevice(bluetoothDevice);
        setDevice(bleDevice);
        setIsConnected(true);
        
        toast.success(`"${bleDevice.name}" otomatik bağlandı`);
        
        bluetoothDevice.addEventListener('gattserverdisconnected', () => {
          setIsConnected(false);
          setDevice(null);
          serverRef.current = null;
          cmdCharRef.current = null;
          dataCharRef.current = null;
        });
        
        return true;
      }
      
      return false;
    } catch (err) {
      console.log('Otomatik bağlantı başarısız:', err);
      return false;
    } finally {
      setIsConnecting(false);
    }
  }, []);

  // İzin iste
  const requestBluetoothPermissions = useCallback(async (): Promise<boolean> => {
    try {
      const perms = await requestPermissions();
      if (perms.bluetooth) {
        toast.success('Bluetooth izni verildi');
        return true;
      }
      return false;
    } catch (err) {
      toast.error('İzin alınamadı');
      return false;
    }
  }, []);

  // Bağlantıyı kes
  const disconnect = useCallback((): void => {
    disconnectDevice(serverRef.current);
    setIsConnected(false);
    setDevice(null);
    serverRef.current = null;
    cmdCharRef.current = null;
    dataCharRef.current = null;
    toast.info('Bağlantı kesildi');
  }, []);

  // Yazdır
  const print = useCallback(async (
    imageData: Uint8Array,
    _height: number
  ): Promise<void> => {
    if (!isConnected || !cmdCharRef.current || !dataCharRef.current) {
      toast.error('Yazıcı bağlı değil');
      throw new Error('Yazıcı bağlı değil');
    }

    setIsPrinting(true);
    setProgress(0);
    setError(null);

    try {
      toast.info('Yazdırma başlıyor...');
      
      // Yazıcıyı hazırla
      await initializePrinter(cmdCharRef.current, settings);
      
      // Veriyi yazdır
      const bytesPerRow = BYTES_PER_ROW[settings.paperWidth];
      const rowCount = Math.floor(imageData.length / bytesPerRow);
      
      for (let i = 0; i < rowCount; i += 10) {
        const chunk = imageData.slice(i * bytesPerRow, Math.min((i + 10) * bytesPerRow, imageData.length));
        await printImage(dataCharRef.current, chunk, bytesPerRow, settings.rowDelayMs);
        setProgress(Math.round((i / rowCount) * 100));
      }
      
      // Yazdırmayı bitir
      await finalizePrinter(cmdCharRef.current, settings);
      setProgress(100);
      
      toast.success('Yazdırma tamamlandı');
      
    } catch (err) {
      const message = err instanceof Error ? err.message : 'Yazdırma hatası';
      setError(message);
      toast.error(message);
      throw err;
    } finally {
      setIsPrinting(false);
    }
  }, [isConnected, settings]);

  return {
    isConnected,
    device,
    isConnecting,
    isPrinting,
    progress,
    error,
    connect,
    disconnect,
    print,
    autoConnect,
    requestBluetoothPermissions,
  };
};
