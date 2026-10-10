import { registerPlugin } from '@capacitor/core';

export interface NetworkKeepAlivePlugin {
  acquireWifiLock(): Promise<void>;
  releaseWifiLock(): Promise<void>;
  isHeld(): Promise<{ held: boolean }>;
}

const NetworkKeepAlive = registerPlugin<NetworkKeepAlivePlugin>('NetworkKeepAlive', {
  web: () => ({
    acquireWifiLock: async () => {
      console.log('🌐 Web: WiFi lock simulated');
    },
    releaseWifiLock: async () => {
      console.log('🌐 Web: WiFi lock release simulated');
    },
    isHeld: async () => {
      return { held: false };
    },
  }),
});

export default NetworkKeepAlive;
