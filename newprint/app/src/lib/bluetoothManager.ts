// ============================================
// GLOBAL BLUETOOTH MANAGER - WINDOW LEVEL!
// React'ten tamamen bağımsız, tüm sayfalarda çalışır!
// ============================================

import { BleClient, numbersToDataView } from '@capacitor-community/bluetooth-le';
import { Capacitor } from '@capacitor/core';
import type { PrinterSettings } from '@/types';
import PrintWakeLock from '@/plugins/printWakeLock';
import BluetoothPriority from '@/plugins/bluetoothPriority';
import NetworkKeepAlive from '@/plugins/networkKeepAlive';
import { ConnectionHealthMonitor } from './connectionHealthMonitor';
import { AdaptiveChunkManager } from './adaptiveChunkManager';
import { AutoReconnectManager } from './autoReconnectManager';

const SERVICE_UUID = '0000ae30-0000-1000-8000-00805f9b34fb';
const CMD_CHAR_UUID = '0000ae01-0000-1000-8000-00805f9b34fb';
const DATA_CHAR_UUID = '0000ae03-0000-1000-8000-00805f9b34fb';

// GLOBAL STATE - WINDOW LEVEL!
declare global {
  interface Window {
    __BLUETOOTH_STATE__: {
      deviceId: string | null;
      deviceName: string | null;
      isConnected: boolean;
      isInitialized: boolean;
      listeners: Set<() => void>;
    };
  }
}

// Initialize global state
if (typeof window !== 'undefined' && !window.__BLUETOOTH_STATE__) {
  window.__BLUETOOTH_STATE__ = {
    deviceId: null,
    deviceName: null,
    isConnected: false,
    isInitialized: false,
    listeners: new Set(),
  };
}

// ═══════════════════════════════════════════════════════════
// ULTRA GÜÇLÜ BAĞLANTI YÖNETİMİ
// ═══════════════════════════════════════════════════════════

// Global managers
const healthMonitor = new ConnectionHealthMonitor();
const chunkManager = new AdaptiveChunkManager();
const reconnectManager = new AutoReconnectManager();

// Helper function
const hexToBytes = (hex: string): number[] => {
  const bytes: number[] = [];
  for (let i = 0; i < hex.length; i += 2) {
    bytes.push(parseInt(hex.substring(i, i + 2), 16));
  }
  return bytes;
};

const sleep = (ms: number) => new Promise<void>(r => setTimeout(r, ms));

// ═══════════════════════════════════════════════════════════
// RETRY MEKANİZMASI - Exponential Backoff
// ═══════════════════════════════════════════════════════════

/**
 * Komut gönderimi retry mekanizması ile
 * Hata durumunda exponential backoff ile tekrar dener
 * 
 * @param hexCmd Hex komut
 * @param maxRetries Maksimum deneme sayısı (default: 3)
 * @param baseDelay Başlangıç delay (ms) (default: 100)
 * @param delayMs Komut sonrası delay (ms) (default: 300)
 */
async function sendCommandWithRetry(
  hexCmd: string,
  maxRetries: number = 3,
  baseDelay: number = 100,
  delayMs: number = 300
): Promise<void> {
  let lastError: Error | null = null;
  
  for (let attempt = 0; attempt < maxRetries; attempt++) {
    try {
      await sendCommand(hexCmd, delayMs);
      return; // Başarılı
    } catch (error) {
      lastError = error as Error;
      
      if (attempt < maxRetries - 1) {
        // Exponential backoff: 100ms, 200ms, 400ms
        const delay = baseDelay * Math.pow(2, attempt);
        console.log(`⚠️ Komut retry ${attempt + 1}/${maxRetries} after ${delay}ms`);
        await sleep(delay);
      }
    }
  }
  
  // Tüm denemeler başarısız
  console.error(`❌ Komut başarısız (${maxRetries} deneme): ${hexCmd}`);
  throw lastError;
}

// Notify all listeners
const notifyListeners = () => {
  console.log('🔔 Notifying listeners, isConnected:', window.__BLUETOOTH_STATE__.isConnected);
  window.__BLUETOOTH_STATE__.listeners.forEach(listener => {
    try {
      listener();
    } catch (error) {
      console.error('Listener error:', error);
    }
  });
};

// Subscribe to state changes
export const subscribeToBluetoothState = (listener: () => void): (() => void) => {
  window.__BLUETOOTH_STATE__.listeners.add(listener);
  console.log('📡 Listener added, total:', window.__BLUETOOTH_STATE__.listeners.size);
  
  // Return unsubscribe function
  return () => {
    window.__BLUETOOTH_STATE__.listeners.delete(listener);
    console.log('📡 Listener removed, total:', window.__BLUETOOTH_STATE__.listeners.size);
  };
};

// Get current state
export const getBluetoothState = () => {
  return {
    deviceId: window.__BLUETOOTH_STATE__.deviceId,
    deviceName: window.__BLUETOOTH_STATE__.deviceName,
    isConnected: window.__BLUETOOTH_STATE__.isConnected,
  };
};

// Initialize BLE
export const initializeBLE = async (): Promise<void> => {
  if (window.__BLUETOOTH_STATE__.isInitialized) {
    console.log('BLE already initialized');
    return;
  }

  if (!Capacitor.isNativePlatform()) {
    console.log('Not native platform, skipping BLE init');
    return;
  }

  try {
    await BleClient.initialize();
    window.__BLUETOOTH_STATE__.isInitialized = true;
    console.log('✓ BLE initialized (GLOBAL)');
  } catch (error) {
    console.error('BLE initialization error:', error);
    throw error;
  }
};

// Send command
export const sendCommand = async (hexCmd: string, delayMs: number = 300): Promise<void> => {
  if (!window.__BLUETOOTH_STATE__.deviceId) {
    throw new Error('Yazıcı bağlı değil');
  }

  const bytes = hexToBytes(hexCmd);
  const dataView = numbersToDataView(bytes);

  try {
    await BleClient.writeWithoutResponse(
      window.__BLUETOOTH_STATE__.deviceId,
      SERVICE_UUID,
      CMD_CHAR_UUID,
      dataView
    );
  } catch (e) {
    console.error('Command write error:', e);
    throw new Error('Komut gönderilemedi');
  }

  if (delayMs > 0) {
    await new Promise(r => setTimeout(r, delayMs));
  }
};

// Connect
export const connectBluetooth = async (): Promise<boolean> => {
  if (!Capacitor.isNativePlatform()) {
    throw new Error('Sadece mobil cihazlarda çalışır');
  }

  try {
    await initializeBLE();

    const enabled = await BleClient.isEnabled();
    if (!enabled) {
      await BleClient.requestEnable();
    }

    console.log('Scanning for MXW01 devices...');
    const device = await BleClient.requestDevice({
      namePrefix: 'MXW01',
      optionalServices: [SERVICE_UUID],
    });

    console.log('Device selected:', device.name || device.deviceId);

    // CRITICAL: Disconnect callback - OTOMATIK RECONNECT!
    await BleClient.connect(device.deviceId, async (deviceId) => {
      console.log('⚠️ Device disconnected:', deviceId);
      
      // Global state güncelle
      window.__BLUETOOTH_STATE__.deviceId = null;
      window.__BLUETOOTH_STATE__.deviceName = null;
      window.__BLUETOOTH_STATE__.isConnected = false;
      notifyListeners();
      
      // OTOMATIK RECONNECT BAŞLAT
      console.log('🔄 Otomatik reconnect başlatılıyor...');
      const reconnected = await reconnectManager.handleDisconnect(deviceId);
      
      if (reconnected) {
        // Reconnect başarılı - global state güncelle
        window.__BLUETOOTH_STATE__.deviceId = deviceId;
        window.__BLUETOOTH_STATE__.deviceName = device.name || 'MXW01';
        window.__BLUETOOTH_STATE__.isConnected = true;
        notifyListeners();
        
        console.log('✅ Otomatik reconnect başarılı!');
      } else {
        console.error('❌ Otomatik reconnect başarısız - manuel bağlantı gerekli');
      }
    });

    await new Promise(r => setTimeout(r, 1500));

    // Update global state
    window.__BLUETOOTH_STATE__.deviceId = device.deviceId;
    window.__BLUETOOTH_STATE__.deviceName = device.name || 'MXW01';
    window.__BLUETOOTH_STATE__.isConnected = true;
    
    // Save for auto-connect (localStorage)
    localStorage.setItem('lastConnectedDevice', device.deviceId);
    
    // Save for native service (DOĞRUDAN native plugin ile)
    if (Capacitor.isNativePlatform()) {
      try {
        const { BluetoothPrefs } = await import('@/plugins/BluetoothPrefs');
        await BluetoothPrefs.saveDeviceAddress({ address: device.deviceId });
        console.log('✓ Device address saved to native (BluetoothPrefs)');
      } catch (e) {
        console.error('Failed to save to native:', e);
      }
    }
    
    console.log('✓ Connected (GLOBAL)');
    console.log('Device ID:', device.deviceId);
    console.log('Global state:', window.__BLUETOOTH_STATE__);
    
    // Notify all listeners
    notifyListeners();
    
    return true;
  } catch (error) {
    console.error('BLE Connection Error:', error);
    
    window.__BLUETOOTH_STATE__.deviceId = null;
    window.__BLUETOOTH_STATE__.deviceName = null;
    window.__BLUETOOTH_STATE__.isConnected = false;
    notifyListeners();
    
    throw error;
  }
};

// Auto-connect
export const autoConnectBluetooth = async (): Promise<boolean> => {
  if (!Capacitor.isNativePlatform()) {
    return false;
  }

  const lastDeviceId = localStorage.getItem('lastConnectedDevice');
  if (!lastDeviceId) {
    console.log('No previous device found');
    return false;
  }

  try {
    await initializeBLE();
    
    console.log('Auto-connecting to:', lastDeviceId);
    
    await BleClient.connect(lastDeviceId, (deviceId) => {
      console.log('⚠️ Device disconnected:', deviceId);
      window.__BLUETOOTH_STATE__.deviceId = null;
      window.__BLUETOOTH_STATE__.deviceName = null;
      window.__BLUETOOTH_STATE__.isConnected = false;
      notifyListeners();
    });

    await new Promise(r => setTimeout(r, 1500));

    window.__BLUETOOTH_STATE__.deviceId = lastDeviceId;
    window.__BLUETOOTH_STATE__.deviceName = 'MXW01';
    window.__BLUETOOTH_STATE__.isConnected = true;
    
    console.log('✓ Auto-connected (GLOBAL)');
    console.log('Global state:', window.__BLUETOOTH_STATE__);
    
    notifyListeners();
    
    return true;
  } catch (error) {
    console.error('Auto-connect failed:', error);
    localStorage.removeItem('lastConnectedDevice');
    return false;
  }
};

// Disconnect
export const disconnectBluetooth = async (): Promise<void> => {
  if (window.__BLUETOOTH_STATE__.deviceId) {
    try {
      await BleClient.disconnect(window.__BLUETOOTH_STATE__.deviceId);
      console.log('✓ Disconnected');
    } catch (e) {
      console.error('Disconnect error:', e);
    }
  }

  window.__BLUETOOTH_STATE__.deviceId = null;
  window.__BLUETOOTH_STATE__.deviceName = null;
  window.__BLUETOOTH_STATE__.isConnected = false;
  
  notifyListeners();
};

// Print
export const printBluetooth = async (
  imageData: Uint8Array,
  rowCount: number,
  settings: PrinterSettings,
  onProgress?: (progress: number) => void,
  skipFeed?: boolean  // FEED komutunu atla - harfler arası boşluk olmasın
): Promise<boolean> => {
  const deviceId = window.__BLUETOOTH_STATE__.deviceId;
  
  console.log('═══════════════════════════════════════════════════');
  console.log('🖨️ PRINT START');
  console.log('═══════════════════════════════════════════════════');
  console.log('Device ID:', deviceId);
  console.log('Skip FEED:', skipFeed);

  if (!deviceId) throw new Error('Yazıcı bağlı değil');

  const actualRowCount = Math.floor(rowCount);
  const paperWidthPx = settings.paperWidth === 58 ? 384 : 576;
  const bytesPerRow = Math.ceil(paperWidthPx / 8);

  console.log('📊 PRINT PARAMETERS:');
  console.log('  rowCount (input):', rowCount);
  console.log('  actualRowCount:', actualRowCount);
  console.log('  imageData.length:', imageData.length, 'bytes');
  console.log('  paperWidthPx:', paperWidthPx);
  console.log('  bytesPerRow:', bytesPerRow);
  console.log('  Expected data size:', actualRowCount * bytesPerRow, 'bytes');
  console.log('  Actual data size:', imageData.length, 'bytes');
  console.log('  Data match:', imageData.length === actualRowCount * bytesPerRow ? '✅' : '❌');

  try {
    // ═══════════════════════════════════════════════════════════
    // 💪 MAKSIMUM GÜÇ MODU AKTİF!
    // Arkaplanda + Kilitli Ekranda EN GÜÇLÜ şekilde çalışır!
    // ═══════════════════════════════════════════════════════════
    
    console.log('💪 MAKSIMUM GÜÇ MODU AKTİFLEŞTİRİLİYOR...');
    
    // 1. FULL Wake Lock (CPU + Ekran aktif - kilitli ekranda bile!)
    try {
      await PrintWakeLock.acquireFullWakeLock();
      console.log('✅ FULL Wake lock aktif - Ekran açık kalacak');
    } catch (e) {
      console.warn('⚠️ Full wake lock hatası (devam ediliyor):', e);
    }
    
    // 2. WiFi Lock (Bağlantı stabilitesi)
    try {
      await NetworkKeepAlive.acquireWifiLock();
      console.log('✅ WiFi lock aktif - Bağlantı stabil');
    } catch (e) {
      console.warn('⚠️ WiFi lock hatası (devam ediliyor):', e);
    }
    
    // 3. Bluetooth Priority HIGH (Maksimum hız)
    try {
      await BluetoothPriority.setHighPriority({ deviceId });
      console.log('✅ Bluetooth priority HIGH - Maksimum hız');
    } catch (e) {
      console.warn('⚠️ Bluetooth priority hatası (devam ediliyor):', e);
    }
    
    // 4. MTU Optimization (Maksimum veri transfer hızı)
    try {
      const mtuResult = await BluetoothPriority.requestMtu({ deviceId, mtu: 512 });
      if (mtuResult.requested) {
        console.log(`✅ MTU request: ${mtuResult.mtu} bytes`);
      } else {
        console.warn('⚠️ MTU request başarısız (devam ediliyor)');
      }
    } catch (e) {
      console.warn('⚠️ MTU request hatası (devam ediliyor):', e);
    }
    
    console.log('💪 MAKSIMUM GÜÇ MODU AKTİF!');
    console.log('═══════════════════════════════════════════════════');

    // Yazıcıyı hazırla (RETRY ile)
    console.log('Yazıcı hazırlanıyor...');
    await sendCommandWithRetry('2221A70000000000', 3, 100, 200);
    await sendCommandWithRetry('2221B10001000000FF', 3, 100, 200);
    await sendCommandWithRetry('2221A10001000000FF', 3, 100, 200);

    // Intensity (RETRY ile)
    const intensityCmd = `2221A9000400000230${settings.intensity.toString(16).padStart(2, '0')}0000`;
    await sendCommandWithRetry(intensityCmd, 3, 100, 100);

    console.log('📤 Veri gönderiliyor (ADAPTIVE CHUNK + HEALTH MONITOR)...');
    console.log('  Toplam gönderilecek satır:', actualRowCount);

    // ═══════════════════════════════════════════════════════════
    // ADAPTIVE CHUNK-BASED GÖNDERIM + HEALTH MONITORING
    // Buffer taşmasını önler, bağlantı sağlığına göre optimize eder
    // ═══════════════════════════════════════════════════════════
    
    const CHUNK_DELAY_MS = settings.chunkDelayMs || 100;
    
    console.log(`📦 Adaptive chunk başlatılıyor, başlangıç delay: ${CHUNK_DELAY_MS}ms`);
    
    // Health monitor ve chunk manager'ı sıfırla
    healthMonitor.reset();
    chunkManager.reset();
    
    let totalSent = 0;
    let healthCheckCounter = 0;
    
    for (let chunkStart = 0; chunkStart < actualRowCount; ) {
      // Her 5 chunk'ta bir bağlantı sağlığını kontrol et
      if (healthCheckCounter % 5 === 0) {
        try {
          const health = await healthMonitor.checkHealth(deviceId);
          
          // Bağlantı sağlığına göre chunk size ayarla
          if (health.shouldReconnect) {
            console.error('❌ Kritik bağlantı durumu - Reconnect gerekli!');
            throw new Error('Bağlantı kritik durumda');
          }
          
          if (health.shouldReduceChunkSize) {
            chunkManager.forceAdjustByHealth(health.status);
          }
        } catch (e) {
          console.warn('⚠️ Health check hatası:', e);
        }
      }
      healthCheckCounter++;
      
      // Adaptive chunk size al
      const currentChunkSize = chunkManager.getChunkSize();
      const chunkEnd = Math.min(chunkStart + currentChunkSize, actualRowCount);
      
      console.log(`📦 Chunk ${Math.floor(chunkStart / 10) + 1}: Satır ${chunkStart}-${chunkEnd} (Size: ${currentChunkSize})`);
      
      const chunkStartTime = performance.now();
      let chunkSuccess = true;
      
      // Bu chunk'taki satırları gönder
      for (let i = chunkStart; i < chunkEnd; i++) {
        const rowStart = i * bytesPerRow;
        const rowEnd = rowStart + bytesPerRow;
        let row = imageData.slice(rowStart, rowEnd);

        // Eksik byte varsa doldur
        if (row.length < bytesPerRow) {
          const padded = new Uint8Array(bytesPerRow);
          padded.set(row);
          row = padded;
        }

        try {
          await BleClient.writeWithoutResponse(
            deviceId,
            SERVICE_UUID,
            DATA_CHAR_UUID,
            numbersToDataView(Array.from(row))
          );
        } catch (error) {
          console.error(`❌ Satır ${i} gönderme hatası:`, error);
          chunkSuccess = false;
          throw error;
        }
        
        totalSent++;
      }
      
      const chunkDuration = performance.now() - chunkStartTime;
      
      // Chunk başarı/başarısızlık kaydet
      if (chunkSuccess) {
        chunkManager.recordSuccess();
        healthMonitor.recordSuccess(chunkDuration);
      } else {
        chunkManager.recordFailure();
        healthMonitor.recordFailure();
      }
      
      // Chunk gönderildikten sonra BEKLE
      if (chunkEnd < actualRowCount) {
        await sleep(CHUNK_DELAY_MS);
      }
      
      // İlerleme bildir
      if (onProgress) {
        const percent = Math.round((totalSent / actualRowCount) * 100);
        onProgress(Math.min(percent, 99));
      }
      
      chunkStart = chunkEnd;
    }

    console.log(`  ✅ Tüm satırlar gönderildi: ${totalSent}/${actualRowCount}`);
    
    // Bitir (RETRY ile)
    console.log('🏁 Baskı bitiriliyor...');
    await sleep(300);
    await sendCommandWithRetry('2221AD000100000000', 3, 100, 200); // END PRINT
    
    // FEED - Sadece skipFeed false ise (RETRY ile)
    if (!skipFeed) {
      console.log('📄 FEED komutu gönderiliyor...');
      await sendCommandWithRetry('2221A40001000000', 3, 100, 100);   // FEED
    } else {
      console.log('⏭️  FEED atlandı (skipFeed=true)');
    }

    console.log('═══════════════════════════════════════════════════');
    console.log('✅ BASKI TAMAMLANDI');
    console.log('  Gönderilen satır:', totalSent);
    console.log('  Gönderilen byte:', imageData.length);
    console.log('  Final chunk size:', chunkManager.getChunkSize());
    console.log('  Başarı oranı:', (chunkManager.getStats().successRate * 100).toFixed(1) + '%');
    console.log('═══════════════════════════════════════════════════');
    
    // ═══════════════════════════════════════════════════════════
    // 🔋 MAKSIMUM GÜÇ MODU KAPATILIYOR - Pil tasarrufu
    // ═══════════════════════════════════════════════════════════
    console.log('🔋 Maksimum güç modu kapatılıyor...');
    
    // 1. Bluetooth Priority BALANCED
    try {
      await BluetoothPriority.setBalancedPriority({ deviceId });
      console.log('✅ Bluetooth priority BALANCED');
    } catch (e) {
      console.warn('⚠️ Bluetooth priority balanced hatası:', e);
    }
    
    // 2. WiFi Lock serbest bırak
    try {
      await NetworkKeepAlive.releaseWifiLock();
      console.log('✅ WiFi lock serbest');
    } catch (e) {
      console.warn('⚠️ WiFi lock serbest bırakma hatası:', e);
    }
    
    // 3. Wake Lock serbest bırak
    try {
      await PrintWakeLock.release();
      console.log('✅ Wake lock serbest');
    } catch (e) {
      console.warn('⚠️ Wake lock serbest bırakma hatası:', e);
    }
    
    console.log('🔋 Maksimum güç modu kapatıldı');
    console.log('═══════════════════════════════════════════════════');
    
    if (onProgress) onProgress(100);
    return true;

  } catch (error) {
    console.error('❌ PRINT ERROR:', error);

    // ═══════════════════════════════════════════════════════════
    // 🔋 MAKSIMUM GÜÇ MODU KAPATILIYOR (HATA DURUMUNDA)
    // ═══════════════════════════════════════════════════════════
    console.log('🔋 Maksimum güç modu kapatılıyor (hata)...');
    
    // 1. Bluetooth Priority BALANCED
    try {
      await BluetoothPriority.setBalancedPriority({ deviceId });
      console.log('✅ Bluetooth priority BALANCED');
    } catch (e) {
      console.warn('⚠️ Bluetooth priority balanced hatası:', e);
    }
    
    // 2. WiFi Lock serbest bırak
    try {
      await NetworkKeepAlive.releaseWifiLock();
      console.log('✅ WiFi lock serbest');
    } catch (e) {
      console.warn('⚠️ WiFi lock serbest bırakma hatası:', e);
    }
    
    // 3. Wake Lock serbest bırak
    try {
      await PrintWakeLock.release();
      console.log('✅ Wake lock serbest');
    } catch (e) {
      console.warn('⚠️ Wake lock serbest bırakma hatası:', e);
    }

    // Reset yazıcı (RETRY ile)
    try {
      console.log('Yazıcı resetleniyor...');
      await sendCommandWithRetry('2221A70000000000', 3, 100, 200);
      console.log('✓ Reset başarılı');
    } catch (e) {
      console.error('✗ Reset başarısız:', e);
    }

    throw error;
  }
};
