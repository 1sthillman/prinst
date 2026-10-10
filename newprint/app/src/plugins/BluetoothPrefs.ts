import { registerPlugin } from '@capacitor/core';

export interface BluetoothPrefsPlugin {
  saveDeviceAddress(options: { address: string }): Promise<{ success: boolean; address: string }>;
  getDeviceAddress(): Promise<{ address: string | null }>;
}

const BluetoothPrefs = registerPlugin<BluetoothPrefsPlugin>('BluetoothPrefs', {
  web: async () => {
    return {
      saveDeviceAddress: async (options: { address: string }) => {
        console.log('[BluetoothPrefs] Web - saving to localStorage:', options.address);
        localStorage.setItem('last_device_address', options.address);
        return { success: true, address: options.address };
      },
      getDeviceAddress: async () => {
        const address = localStorage.getItem('last_device_address');
        return { address };
      },
    };
  },
});

export { BluetoothPrefs };
