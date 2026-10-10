// ============================================
// MXW01 Print Pro - Bluetooth İşlemleri (Düzeltilmiş)
// ============================================

import { SERVICE_UUID, CMD_CHAR_UUID, DATA_CHAR_UUID, COMMANDS } from './constants';
import type { BLEDevice, PrinterSettings } from '@/types';

// Global Bluetooth tipleri
declare global {
  interface Navigator {
    bluetooth: {
      requestDevice(options: {
        filters?: Array<{ namePrefix?: string; services?: string[] }>;
        optionalServices?: string[];
        acceptAllDevices?: boolean;
      }): Promise<BluetoothDevice>;
      getAvailability(): Promise<boolean>;
    };
  }

  interface BluetoothDevice {
    id: string;
    name: string | null;
    gatt?: {
      connected: boolean;
      connect(): Promise<BluetoothRemoteGATTServer>;
    };
    addEventListener(type: string, listener: EventListener): void;
    removeEventListener(type: string, listener: EventListener): void;
  }

  interface BluetoothRemoteGATTServer {
    connected: boolean;
    device: BluetoothDevice;
    disconnect(): void;
    getPrimaryService(uuid: string): Promise<BluetoothRemoteGATTService>;
  }

  interface BluetoothRemoteGATTService {
    getCharacteristic(uuid: string): Promise<BluetoothRemoteGATTCharacteristic>;
  }

  interface BluetoothRemoteGATTCharacteristic {
    uuid: string;
    writeValueWithoutResponse(value: ArrayBuffer | DataView): Promise<void>;
    writeValueWithResponse(value: ArrayBuffer | DataView): Promise<void>;
    readValue(): Promise<DataView>;
  }
}

// Hex string'i byte array'e çevir
export const hexToBytes = (hex: string): Uint8Array => {
  const bytes = new Uint8Array(hex.length / 2);
  for (let i = 0; i < hex.length; i += 2) {
    bytes[i / 2] = parseInt(hex.substring(i, i + 2), 16);
  }
  return bytes;
};

// Yoğunluk komutu oluştur
export const createIntensityCommand = (intensity: number): string => {
  const intensityHex = intensity.toString(16).padStart(2, '0');
  return `2221A9000400000230${intensityHex}0000`;
};

// Gecikme fonksiyonu
export const delay = (ms: number): Promise<void> => {
  return new Promise(resolve => setTimeout(resolve, ms));
};

// Bluetooth desteği kontrolü
export const isBluetoothSupported = (): boolean => {
  return typeof navigator !== 'undefined' && 'bluetooth' in navigator;
};

// Bluetooth kullanılabilirliğini kontrol et
export const isBluetoothAvailable = async (): Promise<boolean> => {
  if (!isBluetoothSupported()) return false;
  try {
    return await navigator.bluetooth.getAvailability();
  } catch {
    return false;
  }
};

// Bluetooth cihazı ara - DÜZELTİLMİŞ VERSION
export const scanForDevices = async (
  namePrefix: string = 'MXW01',
  acceptAllDevices: boolean = false
): Promise<BluetoothDevice> => {
  if (!isBluetoothSupported()) {
    throw new Error('Bluetooth desteklenmiyor. Lütfen Chrome tarayıcı kullanın.');
  }

  const isAvailable = await isBluetoothAvailable();
  if (!isAvailable) {
    throw new Error('Bluetooth kullanılamıyor. Lütfen Bluetooth\'u açın.');
  }

  try {
    // Kullanıcıya cihaz seçim penceresi göster
    const options: {
      filters?: Array<{ namePrefix?: string; services?: string[] }>;
      optionalServices?: string[];
      acceptAllDevices?: boolean;
    } = acceptAllDevices 
      ? { 
          acceptAllDevices: true,
          optionalServices: [SERVICE_UUID, '000018f0-0000-1000-8000-00805f9b34fb']
        }
      : { 
          filters: [{ namePrefix }],
          optionalServices: [SERVICE_UUID, '000018f0-0000-1000-8000-00805f9b34fb']
        };

    const device = await navigator.bluetooth.requestDevice(options);
    return device;
  } catch (error) {
    if (error instanceof Error) {
      if (error.name === 'NotFoundError') {
        throw new Error('Cihaz bulunamadı veya seçilmedi');
      }
      if (error.name === 'SecurityError') {
        throw new Error('Güvenlik hatası - HTTPS gereklidir');
      }
      if (error.name === 'NotAllowedError') {
        throw new Error('İzin reddedildi');
      }
      throw error;
    }
    throw new Error('Bilinmeyen hata');
  }
};

// Cihaza bağlan
export const connectToDevice = async (
  device: BluetoothDevice
): Promise<BluetoothRemoteGATTServer> => {
  if (!device.gatt) {
    throw new Error('GATT desteklenmiyor');
  }

  try {
    const server = await device.gatt.connect();
    return server;
  } catch (error) {
    throw new Error('Bağlantı başarısız: ' + (error instanceof Error ? error.message : 'Bilinmeyen hata'));
  }
};

// Karakteristikleri al
export const getCharacteristics = async (
  server: BluetoothRemoteGATTServer
): Promise<{
  cmdChar: BluetoothRemoteGATTCharacteristic;
  dataChar: BluetoothRemoteGATTCharacteristic;
}> => {
  try {
    const service = await server.getPrimaryService(SERVICE_UUID);
    const cmdChar = await service.getCharacteristic(CMD_CHAR_UUID);
    const dataChar = await service.getCharacteristic(DATA_CHAR_UUID);
    return { cmdChar, dataChar };
  } catch (error) {
    throw new Error('Karakteristikler alınamadı: ' + (error instanceof Error ? error.message : 'Bilinmeyen hata'));
  }
};

// Komut gönder
export const sendCommand = async (
  characteristic: BluetoothRemoteGATTCharacteristic,
  command: string,
  waitMs: number = 100
): Promise<void> => {
  const bytes = hexToBytes(command);
  const dataView = new DataView(bytes.buffer);
  await characteristic.writeValueWithoutResponse(dataView);
  if (waitMs > 0) {
    await delay(waitMs);
  }
};

// Veri gönder
export const sendData = async (
  characteristic: BluetoothRemoteGATTCharacteristic,
  data: Uint8Array
): Promise<void> => {
  const dataView = new DataView(data.buffer);
  await characteristic.writeValueWithoutResponse(dataView);
};

// Yazıcıyı hazırla
export const initializePrinter = async (
  cmdChar: BluetoothRemoteGATTCharacteristic,
  settings: PrinterSettings
): Promise<void> => {
  // Reset
  await sendCommand(cmdChar, COMMANDS.RESET, 200);
  // Prepare
  await sendCommand(cmdChar, COMMANDS.PREPARE, 200);
  // Init
  await sendCommand(cmdChar, COMMANDS.INIT, 200);
  // Intensity
  const intensityCmd = createIntensityCommand(settings.intensity);
  await sendCommand(cmdChar, intensityCmd, 100);
};

// Yazdırmayı bitir
export const finalizePrinter = async (
  cmdChar: BluetoothRemoteGATTCharacteristic,
  settings: PrinterSettings
): Promise<void> => {
  // End print
  await sendCommand(cmdChar, COMMANDS.END_PRINT, 200);
  // Feed
  if (settings.autoFeed) {
    await sendCommand(cmdChar, COMMANDS.FEED, 100);
  }
  // Cut
  if (settings.cutPaper) {
    await sendCommand(cmdChar, COMMANDS.CUT, 200);
  }
  // Beep
  if (settings.soundEnabled) {
    await sendCommand(cmdChar, COMMANDS.BEEP, 100);
  }
};

// Görüntüyü yazdır
export const printImage = async (
  dataChar: BluetoothRemoteGATTCharacteristic,
  imageData: Uint8Array,
  bytesPerRow: number,
  rowDelayMs: number
): Promise<void> => {
  const rowCount = Math.floor(imageData.length / bytesPerRow);

  for (let i = 0; i < rowCount; i++) {
    const row = imageData.slice(i * bytesPerRow, (i + 1) * bytesPerRow);
    await sendData(dataChar, row);
    await delay(rowDelayMs);
  }
};

// BLEDevice'dan BluetoothDevice'a dönüştür
export const toBLEDevice = (device: BluetoothDevice): BLEDevice => ({
  deviceId: device.id,
  name: device.name || 'Bilinmeyen Cihaz',
  connected: device.gatt?.connected || false,
});

// Bağlantı durumunu kontrol et
export const checkConnection = async (
  server: BluetoothRemoteGATTServer
): Promise<boolean> => {
  try {
    return server.connected;
  } catch {
    return false;
  }
};

// Bağlantıyı kes
export const disconnectDevice = (
  server: BluetoothRemoteGATTServer | null
): void => {
  if (server && server.connected) {
    server.disconnect();
  }
};

// Daha önce bağlanılan cihazı yeniden bağla
export const reconnectToDevice = async (
  deviceId: string
): Promise<{ device: BluetoothDevice; server: BluetoothRemoteGATTServer } | null> => {
  if (!isBluetoothSupported()) return null;

  try {
    // @ts-expect-error - getDevices experimental API
    const devices = await navigator.bluetooth.getDevices?.() || [];
    const device = devices.find((d: BluetoothDevice) => d.id === deviceId);
    
    if (device && device.gatt) {
      const server = await device.gatt.connect();
      return { device, server };
    }
    return null;
  } catch {
    return null;
  }
};

// İzinleri kontrol et
export const checkPermissions = async (): Promise<{
  bluetooth: boolean;
  location: boolean;
}> => {
  const result = {
    bluetooth: false,
    location: false,
  };

  try {
    if ('permissions' in navigator) {
      const bluetoothPermission = await navigator.permissions.query({
        name: 'bluetooth' as PermissionName,
      });
      result.bluetooth = bluetoothPermission.state === 'granted';
    }
  } catch {
    // Bluetooth izni desteklenmiyor
  }

  try {
    if ('permissions' in navigator) {
      const locationPermission = await navigator.permissions.query({
        name: 'geolocation',
      });
      result.location = locationPermission.state === 'granted';
    }
  } catch {
    // Konum izni desteklenmiyor
  }

  return result;
};

// İzin iste - DÜZELTİLMİŞ
export const requestPermissions = async (): Promise<{
  bluetooth: boolean;
  location: boolean;
}> => {
  const result = {
    bluetooth: false,
    location: false,
  };

  // Bluetooth izni - cihaz seçimi yaparak
  try {
    if (isBluetoothSupported()) {
      await navigator.bluetooth.requestDevice({
        acceptAllDevices: true,
        optionalServices: [SERVICE_UUID],
      });
      result.bluetooth = true;
    }
  } catch {
    result.bluetooth = false;
  }

  // Konum izni
  try {
    await new Promise<void>((resolve, reject) => {
      navigator.geolocation.getCurrentPosition(
        () => resolve(),
        () => reject(),
        { timeout: 5000, enableHighAccuracy: false }
      );
    });
    result.location = true;
  } catch {
    result.location = false;
  }

  return result;
};

// Hata mesajını formatla
export const formatError = (error: unknown): string => {
  if (error instanceof Error) {
    return error.message;
  }
  if (typeof error === 'string') {
    return error;
  }
  return 'Bilinmeyen hata';
};

// Son bağlanan cihazı kaydet
export const saveLastConnectedDevice = async (device: { deviceId: string; deviceName: string } | null): Promise<void> => {
  try {
    if (device) {
      localStorage.setItem('mxw01_last_device', JSON.stringify(device));
    } else {
      localStorage.removeItem('mxw01_last_device');
    }
  } catch {
    // Storage hatası
  }
};

// Son bağlanan cihazı getir
export const getLastConnectedDevice = async (): Promise<{ deviceId: string; deviceName: string } | null> => {
  try {
    const stored = localStorage.getItem('mxw01_last_device');
    if (stored) {
      return JSON.parse(stored);
    }
  } catch {
    // Storage hatası
  }
  return null;
};
