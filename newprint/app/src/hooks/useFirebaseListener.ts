import { useState, useCallback } from 'react';
import { registerPlugin, Capacitor } from '@capacitor/core';

interface FirebaseListenerPlugin {
  startService(): Promise<{ success: boolean }>;
  stopService(): Promise<{ success: boolean }>;
  requestBatteryOptimization(): Promise<{ success: boolean; message?: string }>;
}

const FirebaseListener = registerPlugin<FirebaseListenerPlugin>('FirebaseListener', {
  web: async () => {
    // Web fallback - does nothing
    return {
      startService: async () => {
        console.log('[FirebaseListener] Web platform - no service needed');
        return { success: true };
      },
      stopService: async () => {
        console.log('[FirebaseListener] Web platform - no service to stop');
        return { success: true };
      },
      requestBatteryOptimization: async () => {
        console.log('[FirebaseListener] Web platform - no battery optimization');
        return { success: false, message: 'Web platform' };
      },
    };
  },
});

export function useFirebaseListener() {
  const [isRunning, setIsRunning] = useState(false);
  const isNative = Capacitor.isNativePlatform();

  const start = useCallback(async () => {
    try {
      console.log('[FirebaseListener] 🔵 startService çağrılıyor... (isNative:', isNative, ')');
      
      if (!isNative) {
        console.log('[FirebaseListener] ⚠️ Web platformda - servis gerekmiyor');
        setIsRunning(true);
        return { success: true };
      }
      
      const result = await FirebaseListener.startService();
      console.log('[FirebaseListener] 🔵 startService sonucu:', result);
      setIsRunning(true);
      console.log('[FirebaseListener] ✅ Servis başlatıldı');
      return result;
    } catch (error) {
      console.error('[FirebaseListener] ❌ Başlatma hatası:', error);
      alert(`Servis başlatma hatası: ${error}`);
      throw error;
    }
  }, [isNative]);

  const stop = useCallback(async () => {
    try {
      if (!isNative) {
        console.log('[FirebaseListener] ⚠️ Web platformda - servis yok');
        setIsRunning(false);
        return { success: true };
      }
      
      await FirebaseListener.stopService();
      setIsRunning(false);
      console.log('[FirebaseListener] ⏹️ Servis durduruldu');
    } catch (error) {
      console.error('[FirebaseListener] ❌ Durdurma hatası:', error);
      throw error;
    }
  }, [isNative]);

  const requestBatteryOptimization = useCallback(async () => {
    try {
      if (!isNative) {
        console.log('[FirebaseListener] ⚠️ Web platformda - pil optimizasyonu yok');
        return { success: false, message: 'Web platform' };
      }
      
      const result = await FirebaseListener.requestBatteryOptimization();
      console.log('[FirebaseListener] 🔋 Pil optimizasyonu sonucu:', result);
      return result;
    } catch (error) {
      console.error('[FirebaseListener] ❌ Pil optimizasyonu hatası:', error);
      throw error;
    }
  }, [isNative]);

  return {
    isRunning,
    isNative,
    start,
    stop,
    requestBatteryOptimization,
  };
}
