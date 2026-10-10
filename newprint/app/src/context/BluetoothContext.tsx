// ============================================
// BLUETOOTH CONTEXT - WRAPPER FOR GLOBAL MANAGER
// ============================================

import React, { createContext, useContext, useState, useCallback, useEffect, type ReactNode } from 'react';
import { 
  getBluetoothState,
  subscribeToBluetoothState,
  initializeBLE,
  connectBluetooth,
  disconnectBluetooth,
  printBluetooth,
  autoConnectBluetooth,
} from '@/lib/bluetoothManager';
import type { PrinterSettings } from '@/types';
import { toast } from 'sonner';

interface BluetoothContextType {
  isConnected: boolean;
  deviceName: string | null;
  isConnecting: boolean;
  isPrinting: boolean;
  progress: number;
  error: string | null;
  connect: () => Promise<boolean>;
  disconnect: () => Promise<void>;
  print: (imageData: Uint8Array, rowCount: number, settings: PrinterSettings) => Promise<boolean>;
  autoConnect: () => Promise<boolean>;
}

const BluetoothContext = createContext<BluetoothContextType | undefined>(undefined);

export const BluetoothProvider: React.FC<{ children: ReactNode }> = ({ children }) => {
  // Local state - synced with global state
  const [isConnected, setIsConnected] = useState(() => getBluetoothState().isConnected);
  const [deviceName, setDeviceName] = useState(() => getBluetoothState().deviceName);
  const [isConnecting, setIsConnecting] = useState(false);
  const [isPrinting, setIsPrinting] = useState(false);
  const [progress, setProgress] = useState(0);
  const [error, setError] = useState<string | null>(null);

  // Sync with global state
  useEffect(() => {
    console.log('🔄 BluetoothContext mounted, subscribing to global state');
    
    const syncState = () => {
      const state = getBluetoothState();
      console.log('🔄 Syncing state from global:', state);
      setIsConnected(state.isConnected);
      setDeviceName(state.deviceName);
    };

    // Initial sync
    syncState();

    // Subscribe to changes
    const unsubscribe = subscribeToBluetoothState(syncState);

    return () => {
      console.log('🔄 BluetoothContext unmounting, unsubscribing');
      unsubscribe();
    };
  }, []);

  // Initialize BLE on mount
  useEffect(() => {
    const init = async () => {
      try {
        await initializeBLE();
        
        // Auto-connect if available
        const state = getBluetoothState();
        if (!state.isConnected) {
          const lastDeviceId = localStorage.getItem('lastConnectedDevice');
          if (lastDeviceId) {
            console.log('Found last device, attempting auto-connect...');
            setTimeout(() => autoConnect(), 1000);
          }
        }
      } catch (error) {
        console.error('BLE init error:', error);
      }
    };

    init();
  }, []);

  // Connect
  const connect = useCallback(async (): Promise<boolean> => {
    setIsConnecting(true);
    setError(null);

    try {
      const success = await connectBluetooth();
      if (success) {
        toast.success(`${getBluetoothState().deviceName} bağlandı`);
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
  }, []);

  // Auto-connect
  const autoConnect = useCallback(async (): Promise<boolean> => {
    setIsConnecting(true);

    try {
      const success = await autoConnectBluetooth();
      if (success) {
        toast.success('Yazıcı otomatik bağlandı');
      }
      return success;
    } catch (error) {
      console.error('Auto-connect error:', error);
      return false;
    } finally {
      setIsConnecting(false);
    }
  }, []);

  // Disconnect
  const disconnect = useCallback(async (): Promise<void> => {
    try {
      await disconnectBluetooth();
      toast.info('Bağlantı kesildi');
    } catch (error) {
      console.error('Disconnect error:', error);
    }
  }, []);

  // Print
  const print = useCallback(async (
    imageData: Uint8Array,
    rowCount: number,
    settings: PrinterSettings
  ): Promise<boolean> => {
    if (!getBluetoothState().isConnected) {
      toast.error('Yazıcı bağlı değil');
      throw new Error('Yazıcı bağlı değil');
    }

    setIsPrinting(true);
    setProgress(0);

    try {
      const success = await printBluetooth(imageData, rowCount, settings, (p) => {
        setProgress(p);
      });
      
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

  const value = React.useMemo(
    () => ({
      isConnected,
      deviceName,
      isConnecting,
      isPrinting,
      progress,
      error,
      connect,
      disconnect,
      print,
      autoConnect,
    }),
    [
      isConnected,
      deviceName,
      isConnecting,
      isPrinting,
      progress,
      error,
      connect,
      disconnect,
      print,
      autoConnect,
    ]
  );

  return (
    <BluetoothContext.Provider value={value}>
      {children}
    </BluetoothContext.Provider>
  );
};

export const useBluetooth = (): BluetoothContextType => {
  const context = useContext(BluetoothContext);
  if (context === undefined) {
    throw new Error('useBluetooth must be used within a BluetoothProvider');
  }
  
  // Debug: Log when hook is called
  useEffect(() => {
    console.log('🔵 useBluetooth hook called, isConnected:', context.isConnected);
  }, [context.isConnected]);
  
  return context;
};
