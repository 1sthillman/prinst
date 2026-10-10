import { registerPlugin } from '@capacitor/core';

export interface BluetoothPriorityPlugin {
  /**
   * Connection priority'yi HIGH'a çek
   * Yazdırma başlamadan önce çağrılmalı
   * 
   * HIGH Priority:
   * - Min interval: 11.25ms
   * - Max interval: 15ms
   * - Latency: 0
   * - Timeout: 20s
   * 
   * @param options { deviceId: string }
   * @returns { success: boolean, priority: string, deviceId: string }
   */
  setHighPriority(options: { deviceId: string }): Promise<{
    success: boolean;
    priority: string;
    deviceId: string;
  }>;
  
  /**
   * Connection priority'yi BALANCED'a çek
   * Yazdırma bitince çağrılmalı (pil tasarrufu)
   * 
   * BALANCED Priority:
   * - Min interval: 30ms
   * - Max interval: 50ms
   * - Latency: 0
   * - Timeout: 20s
   * 
   * @param options { deviceId: string }
   * @returns { success: boolean, priority: string, deviceId: string }
   */
  setBalancedPriority(options: { deviceId: string }): Promise<{
    success: boolean;
    priority: string;
    deviceId: string;
  }>;
  
  /**
   * Connection priority'yi LOW_POWER'a çek
   * Maksimum pil tasarrufu (yazdırma için önerilmez)
   * 
   * LOW_POWER Priority:
   * - Min interval: 100ms
   * - Max interval: 125ms
   * - Latency: 2
   * - Timeout: 20s
   * 
   * @param options { deviceId: string }
   * @returns { success: boolean, priority: string, deviceId: string }
   */
  setLowPowerPriority(options: { deviceId: string }): Promise<{
    success: boolean;
    priority: string;
    deviceId: string;
  }>;
  
  /**
   * MTU (Maximum Transmission Unit) boyutunu artır
   * Daha büyük MTU = Daha hızlı veri transferi
   * 
   * Varsayılan: 23 bytes
   * Maksimum: 512 bytes
   * 
   * @param options { deviceId: string, mtu?: number }
   * @returns { requested: boolean, mtu: number, deviceId: string }
   */
  requestMtu(options: { deviceId: string; mtu?: number }): Promise<{
    requested: boolean;
    mtu: number;
    deviceId: string;
  }>;
}

const BluetoothPriority = registerPlugin<BluetoothPriorityPlugin>('BluetoothPriority', {
  web: () => ({
    setHighPriority: async (options: { deviceId: string }) => {
      console.log('🌐 Web: Bluetooth priority HIGH simulated', options);
      return {
        success: true,
        priority: 'HIGH',
        deviceId: options.deviceId,
      };
    },
    setBalancedPriority: async (options: { deviceId: string }) => {
      console.log('🌐 Web: Bluetooth priority BALANCED simulated', options);
      return {
        success: true,
        priority: 'BALANCED',
        deviceId: options.deviceId,
      };
    },
    setLowPowerPriority: async (options: { deviceId: string }) => {
      console.log('🌐 Web: Bluetooth priority LOW_POWER simulated', options);
      return {
        success: true,
        priority: 'LOW_POWER',
        deviceId: options.deviceId,
      };
    },
    requestMtu: async (options: { deviceId: string; mtu?: number }) => {
      console.log('🌐 Web: MTU request simulated', options);
      return {
        requested: true,
        mtu: options.mtu || 512,
        deviceId: options.deviceId,
      };
    },
  }),
});

export default BluetoothPriority;
