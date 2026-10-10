// ============================================
// USE BLUETOOTH HOOK - DIRECT WINDOW ACCESS!
// Context bypass - doğrudan global state'i okuyor!
// ============================================

import { useState, useEffect, useCallback } from 'react';
import { 
  getBluetoothState,
  subscribeToBluetoothState,
  connectBluetooth,
  disconnectBluetooth,
  printBluetooth,
  autoConnectBluetooth,
} from '@/lib/bluetoothManager';
import type { PrinterSettings } from '@/types';
import { toast } from 'sonner';

export const useBluetooth = () => {
  // CRITICAL: Force re-render counter
  const [, setUpdateCounter] = useState(0);
  const forceUpdate = useCallback(() => {
    setUpdateCounter(prev => prev + 1);
  }, []);

  // Local state - synced with global
  const [isConnecting, setIsConnecting] = useState(false);
  const [isPrinting, setIsPrinting] = useState(false);
  const [progress, setProgress] = useState(0);
  const [error, setError] = useState<string | null>(null);

  // CRITICAL: Subscribe to global state changes
  useEffect(() => {
    console.log('🔵 useBluetooth mounted, subscribing...');
    
    const unsubscribe = subscribeToBluetoothState(() => {
      console.log('🔔 State changed, forcing update...');
      forceUpdate();
    });

    // Force initial update
    forceUpdate();

    return () => {
      console.log('🔵 useBluetooth unmounting, unsubscribing...');
      unsubscribe();
    };
  }, [forceUpdate]);

  // CRITICAL: Read directly from window on every render!
  const state = getBluetoothState();
  
  console.log('🔵 useBluetooth render, state:', state);

  // Connect
  const connect = useCallback(async (): Promise<boolean> => {
    setIsConnecting(true);
    setError(null);

    try {
      const success = await connectBluetooth();
      if (success) {
        const state = getBluetoothState();
        toast.success(`${state.deviceName} bağlandı`);
        forceUpdate(); // Force re-render
      }
      return success;
    } catch (error) {
      const errorMsg = error instanceof Error ? error.message : 'Bağlantı hatası';
      
      let userError = errorMsg;
      if (errorMsg.includes('cancelled') || errorMsg.includes('User')) {
        userError = 'Cihaz seçimi iptal edildi';
      } else if (errorMsg.includes('not found')) {
        userError = 'MXW01 yazıcı bulunamadı';
      } else if (errorMsg.includes('disabled')) {
        userError = 'Bluetooth kapalı';
      }

      setError(userError);
      toast.error(userError);
      return false;
    } finally {
      setIsConnecting(false);
    }
  }, [forceUpdate]);

  // Auto-connect
  const autoConnect = useCallback(async (): Promise<boolean> => {
    setIsConnecting(true);

    try {
      const success = await autoConnectBluetooth();
      if (success) {
        toast.success('Yazıcı otomatik bağlandı');
        forceUpdate(); // Force re-render
      }
      return success;
    } catch (error) {
      console.error('Auto-connect error:', error);
      return false;
    } finally {
      setIsConnecting(false);
    }
  }, [forceUpdate]);

  // Disconnect
  const disconnect = useCallback(async (): Promise<void> => {
    try {
      await disconnectBluetooth();
      toast.info('Bağlantı kesildi');
      forceUpdate(); // Force re-render
    } catch (error) {
      console.error('Disconnect error:', error);
    }
  }, [forceUpdate]);

  // Print
  const print = useCallback(async (
    imageData: Uint8Array,
    rowCount: number,
    settings: PrinterSettings,
    skipFeed?: boolean  // FEED komutunu atla - harfler arası boşluk olmasın
  ): Promise<boolean> => {
    const currentState = getBluetoothState();
    if (!currentState.isConnected) {
      toast.error('Yazıcı bağlı değil');
      throw new Error('Yazıcı bağlı değil');
    }

    setIsPrinting(true);
    setProgress(0);

    try {
      const success = await printBluetooth(imageData, rowCount, settings, (p) => {
        setProgress(p);
      }, skipFeed);
      
      if (success) {
        toast.success('Yazdırma tamamlandı');
      }
      
      setTimeout(() => setProgress(0), 1000);
      return success;
    } catch (error) {
      const errorMsg = error instanceof Error ? error.message : 'Yazdırma hatası';
      toast.error(errorMsg);
      throw error;
    } finally {
      setIsPrinting(false);
    }
  }, []);

  return {
    isConnected: state.isConnected,
    deviceName: state.deviceName,
    isConnecting,
    isPrinting,
    progress,
    error,
    connect,
    disconnect,
    print,
    autoConnect,
  };
};
