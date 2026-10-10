import { registerPlugin } from '@capacitor/core';

export interface PrintWakeLockPlugin {
  /**
   * Wake lock'u aktifleştir (PARTIAL - CPU aktif, ekran kapanabilir)
   * Yazdırma başlamadan önce çağrılmalı
   */
  acquire(): Promise<void>;
  
  /**
   * FULL Wake lock'u aktifleştir (CPU + Ekran aktif)
   * Kilitli ekranda bile çalışır!
   */
  acquireFullWakeLock(): Promise<void>;
  
  /**
   * Wake lock'u serbest bırak
   * Yazdırma bitince çağrılmalı
   */
  release(): Promise<void>;
  
  /**
   * Wake lock durumunu kontrol et
   */
  isHeld(): Promise<{ held: boolean }>;
}

const PrintWakeLock = registerPlugin<PrintWakeLockPlugin>('PrintWakeLock', {
  web: () => ({
    acquire: async () => {
      console.log('🌐 Web: Wake lock simulated');
    },
    acquireFullWakeLock: async () => {
      console.log('🌐 Web: Full wake lock simulated');
    },
    release: async () => {
      console.log('🌐 Web: Wake lock release simulated');
    },
    isHeld: async () => ({ held: false }),
  }),
});

export default PrintWakeLock;
