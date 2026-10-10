import { registerPlugin } from '@capacitor/core';

export interface BLEDevice {
  deviceId: string;
  name: string;
}

export interface NativeBLEPlugin {
  connect(options: { deviceAddress: string }): Promise<{ success: boolean; deviceAddress: string }>;
  disconnect(): Promise<{ success: boolean }>;
  isConnected(): Promise<{ connected: boolean }>;
  printTest(): Promise<{ success: boolean }>;
  printImage(options: { base64Image: string; intensity?: number; rowDelayMs?: number; chunkDelayMs?: number; skipDithering?: boolean }): Promise<{ success: boolean }>;
  scanDevices(): Promise<{ devices: BLEDevice[] }>;
  stopScan(): Promise<void>;
}

const NativeBLE = registerPlugin<NativeBLEPlugin>('NativeBLE', {
  web: () => ({
    connect: async () => {
      console.log('🌐 Web: Native BLE not available');
      return { success: false, deviceAddress: '' };
    },
    disconnect: async () => {
      console.log('🌐 Web: Native BLE not available');
      return { success: false };
    },
    isConnected: async () => {
      console.log('🌐 Web: Native BLE not available');
      return { connected: false };
    },
    printTest: async () => {
      console.log('🌐 Web: Native BLE not available');
      return { success: false };
    },
    printImage: async () => {
      console.log('🌐 Web: Native BLE not available');
      return { success: false };
    },
    scanDevices: async () => {
      console.log('🌐 Web: Native BLE not available');
      return { devices: [] };
    },
    stopScan: async () => {
      console.log('🌐 Web: Native BLE not available');
    },
  }),
});

export default NativeBLE;
