import { registerPlugin } from '@capacitor/core';

export interface ManufacturerSettingsPlugin {
  /**
   * Cihaz üreticisini al
   * @returns { manufacturer: string, model: string, brand: string, apiLevel: number }
   */
  getManufacturer(): Promise<{
    manufacturer: string;
    model: string;
    brand: string;
    apiLevel: number;
  }>;
  
  /**
   * Üretici özel ayarlar sayfasını aç
   * Her üretici için farklı intent kullanır
   * @returns { opened: boolean, settingsType: string, manufacturer: string, fallback?: boolean }
   */
  openManufacturerSettings(): Promise<{
    opened: boolean;
    settingsType: string;
    manufacturer: string;
    fallback?: boolean;
  }>;
  
  /**
   * Gerekli ayarların listesini al
   * @returns { manufacturer: string, settings: string[], instructions: string, needsManualSetup: boolean, settingsCount: number }
   */
  getRequiredSettings(): Promise<{
    manufacturer: string;
    settings: string[];
    instructions: string;
    needsManualSetup: boolean;
    settingsCount: number;
  }>;
  
  /**
   * Üreticinin agresif battery optimization kullanıp kullanmadığını kontrol et
   * @returns { aggressive: boolean, manufacturer: string, severity: 'low' | 'medium' | 'high' | 'critical' }
   */
  isAggressiveManufacturer(): Promise<{
    aggressive: boolean;
    manufacturer: string;
    severity: 'low' | 'medium' | 'high' | 'critical';
  }>;
  
  /**
   * Tüm battery settings sayfalarını aç (fallback)
   */
  openAllBatterySettings(): Promise<void>;
}

const ManufacturerSettings = registerPlugin<ManufacturerSettingsPlugin>('ManufacturerSettings', {
  web: () => ({
    getManufacturer: async () => {
      console.log('🌐 Web: Manufacturer detection not available');
      return {
        manufacturer: 'web',
        model: 'browser',
        brand: 'web',
        apiLevel: 0,
      };
    },
    openManufacturerSettings: async () => {
      console.log('🌐 Web: Manufacturer settings not available');
      return {
        opened: false,
        settingsType: 'web',
        manufacturer: 'web',
      };
    },
    getRequiredSettings: async () => {
      console.log('🌐 Web: Required settings not applicable');
      return {
        manufacturer: 'web',
        settings: [],
        instructions: 'Web platformunda ayar gerekmez',
        needsManualSetup: false,
        settingsCount: 0,
      };
    },
    isAggressiveManufacturer: async () => {
      console.log('🌐 Web: Aggressive check not applicable');
      return {
        aggressive: false,
        manufacturer: 'web',
        severity: 'low',
      };
    },
    openAllBatterySettings: async () => {
      console.log('🌐 Web: Battery settings not available');
    },
  }),
});

export default ManufacturerSettings;
