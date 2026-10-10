import { registerPlugin } from '@capacitor/core';

export interface BatteryOptimizationPlugin {
  /**
   * Uygulamanın battery optimization whitelist'te olup olmadığını kontrol et
   * @returns { whitelisted: boolean, apiLevel: number }
   */
  isWhitelisted(): Promise<{ whitelisted: boolean; apiLevel: number }>;
  
  /**
   * Kullanıcıdan battery optimization whitelist izni iste
   * Sistem dialog'u açar
   * @returns { requested: boolean, whitelisted?: boolean, alreadyWhitelisted?: boolean }
   */
  requestWhitelist(): Promise<{ 
    requested: boolean; 
    whitelisted?: boolean; 
    alreadyWhitelisted?: boolean 
  }>;
  
  /**
   * Battery optimization settings sayfasını aç
   * Kullanıcı manuel olarak whitelist'e ekleyebilir
   */
  openBatterySettings(): Promise<void>;
  
  /**
   * Uygulama detay settings sayfasını aç
   */
  openAppSettings(): Promise<void>;
  
  /**
   * Cihaz bilgilerini al (debug için)
   * @returns { manufacturer: string, model: string, apiLevel: number, hasDozeModeSupport: boolean }
   */
  getDeviceInfo(): Promise<{
    manufacturer: string;
    model: string;
    apiLevel: number;
    hasDozeModeSupport: boolean;
  }>;
}

const BatteryOptimization = registerPlugin<BatteryOptimizationPlugin>('BatteryOptimization', {
  web: () => ({
    isWhitelisted: async () => {
      console.log('🌐 Web: Battery optimization not applicable');
      return { whitelisted: true, apiLevel: 0 };
    },
    requestWhitelist: async () => {
      console.log('🌐 Web: Battery optimization request simulated');
      return { requested: true, whitelisted: true };
    },
    openBatterySettings: async () => {
      console.log('🌐 Web: Battery settings not available');
    },
    openAppSettings: async () => {
      console.log('🌐 Web: App settings not available');
    },
    getDeviceInfo: async () => {
      return {
        manufacturer: 'Web',
        model: 'Browser',
        apiLevel: 0,
        hasDozeModeSupport: false,
      };
    },
  }),
});

export default BatteryOptimization;
