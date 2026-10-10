import { useState, useCallback, useEffect } from 'react';
import { registerPlugin, Capacitor } from '@capacitor/core';

interface PowerfulServicePlugin {
  startService(): Promise<{ success: boolean }>;
  stopService(): Promise<{ success: boolean }>;
  isRunning(): Promise<{ isRunning: boolean }>;
}

const PowerfulService = registerPlugin<PowerfulServicePlugin>('PowerfulService', {
  web: async () => {
    return {
      startService: async () => {
        console.log('[PowerfulService] Web platform - no service needed');
        return { success: true };
      },
      stopService: async () => {
        console.log('[PowerfulService] Web platform - no service to stop');
        return { success: true };
      },
      isRunning: async () => {
        console.log('[PowerfulService] Web platform - always false');
        return { isRunning: false };
      },
    };
  },
});

export function usePowerfulService() {
  const [isRunning, setIsRunning] = useState(false);
  const [isLoading, setIsLoading] = useState(false);
  const isNative = Capacitor.isNativePlatform();

  // Servis durumunu kontrol et
  const checkStatus = useCallback(async () => {
    if (!isNative) return;
    
    try {
      const result = await PowerfulService.isRunning();
      setIsRunning(result.isRunning);
    } catch (error) {
      console.error('[PowerfulService] Status check error:', error);
    }
  }, [isNative]);

  // Başlangıçta durumu kontrol et
  useEffect(() => {
    checkStatus();
  }, [checkStatus]);

  const start = useCallback(async () => {
    if (!isNative) {
      console.log('[PowerfulService] Web platform - skipping');
      setIsRunning(true);
      return { success: true };
    }
    
    setIsLoading(true);
    
    try {
      console.log('[PowerfulService] 🚀 Güçlü servis başlatılıyor...');
      const result = await PowerfulService.startService();
      console.log('[PowerfulService] ✅ Servis başlatıldı:', result);
      setIsRunning(true);
      return result;
    } catch (error) {
      console.error('[PowerfulService] ❌ Başlatma hatası:', error);
      throw error;
    } finally {
      setIsLoading(false);
    }
  }, [isNative]);

  const stop = useCallback(async () => {
    if (!isNative) {
      console.log('[PowerfulService] Web platform - skipping');
      setIsRunning(false);
      return { success: true };
    }
    
    setIsLoading(true);
    
    try {
      console.log('[PowerfulService] ⏹️ Servis durduruluyor...');
      await PowerfulService.stopService();
      console.log('[PowerfulService] ✅ Servis durduruldu');
      setIsRunning(false);
    } catch (error) {
      console.error('[PowerfulService] ❌ Durdurma hatası:', error);
      throw error;
    } finally {
      setIsLoading(false);
    }
  }, [isNative]);

  return {
    isRunning,
    isLoading,
    isNative,
    start,
    stop,
    checkStatus,
  };
}
