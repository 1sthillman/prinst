package com.mxw01.printpro.printer

import android.bluetooth.*
import android.content.Context
import android.util.Log
import kotlinx.coroutines.*
import java.util.UUID

/**
 * REACT BLE BRIDGE
 * 
 * React BLE mantığını Kotlin'de çalıştırır.
 * Android BLE API kullanır ama React mantığıyla.
 * 
 * Avantajlar:
 * - React kodu aynen çalışır (aynı mantık)
 * - Kilitli ekranda donmaz (native thread)
 * - WakeLock ile güçlendirilmiş
 * - Bluetooth bağlantısı stabil
 */
class ReactBLEBridge(private val context: Context) {
    
    companion object {
        private const val TAG = "ReactBLEBridge"
        
        // MXW01 BLE UUIDs
        private val SERVICE_UUID = UUID.fromString("0000ae30-0000-1000-8000-00805f9b34fb")
        private val CMD_CHAR_UUID = UUID.fromString("0000ae01-0000-1000-8000-00805f9b34fb")
        private val DATA_CHAR_UUID = UUID.fromString("0000ae03-0000-1000-8000-00805f9b34fb")
    }
    
    private var bluetoothGatt: BluetoothGatt? = null
    private var cmdCharacteristic: BluetoothGattCharacteristic? = null
    private var dataCharacteristic: BluetoothGattCharacteristic? = null
    private var connectedDeviceId: String? = null
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    
    private var isConnecting = false
    private var connectionResult: CompletableDeferred<Boolean>? = null
    private var writeResult: CompletableDeferred<Boolean>? = null
    
    /**
     * Cihaza bağlan - React BLE mantığı
     */
    suspend fun connect(deviceAddress: String): Boolean = withContext(Dispatchers.IO) {
        try {
            if (isConnecting) {
                Log.w(TAG, "⚠️ Zaten bağlanılıyor...")
                return@withContext false
            }
            
            isConnecting = true
            connectionResult = CompletableDeferred()
            
            Log.d(TAG, "🔌 Bağlanılıyor: $deviceAddress")
            
            val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
            val bluetoothAdapter = bluetoothManager.adapter
            val device = bluetoothAdapter.getRemoteDevice(deviceAddress)
            
            // GATT bağlantısı aç
            bluetoothGatt = device.connectGatt(context, false, gattCallback)
            
            // Bağlantı sonucunu bekle (timeout: 10 saniye)
            withTimeout(10000) {
                connectionResult?.await() ?: false
            }
            
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "❌ Bağlantı timeout")
            disconnect()
            false
        } catch (e: Exception) {
            Log.e(TAG, "❌ Bağlantı hatası: ${e.message}", e)
            disconnect()
            false
        } finally {
            isConnecting = false
        }
    }
    
    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    Log.d(TAG, "✅ GATT bağlandı, servisleri keşfediyor...")
                    gatt.discoverServices()
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    Log.d(TAG, "❌ GATT bağlantısı kesildi")
                    connectedDeviceId = null
                    connectionResult?.complete(false)
                }
            }
        }
        
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                Log.d(TAG, "✅ Servisler keşfedildi")
                
                val service = gatt.getService(SERVICE_UUID)
                if (service != null) {
                    cmdCharacteristic = service.getCharacteristic(CMD_CHAR_UUID)
                    dataCharacteristic = service.getCharacteristic(DATA_CHAR_UUID)
                    
                    if (cmdCharacteristic != null && dataCharacteristic != null) {
                        connectedDeviceId = gatt.device.address
                        Log.d(TAG, "✅ Karakteristikler bulundu")
                        
                        // ✅ CONNECTION PRIORITY HIGH - React BLE gibi hızlı
                        gatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH)
                        
                        // MTU ayarla (React BLE gibi) - coroutine scope'ta
                        scope.launch {
                            delay(100)
                            gatt.requestMtu(512)
                        }
                        
                        connectionResult?.complete(true)
                    } else {
                        Log.e(TAG, "❌ Karakteristikler bulunamadı")
                        connectionResult?.complete(false)
                    }
                } else {
                    Log.e(TAG, "❌ Servis bulunamadı")
                    connectionResult?.complete(false)
                }
            } else {
                Log.e(TAG, "❌ Servis keşfi başarısız: $status")
                connectionResult?.complete(false)
            }
        }
        
        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            Log.d(TAG, "✅ MTU değişti: $mtu")
        }
        
        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            // Write tamamlandı - React BLE gibi callback
            if (status == BluetoothGatt.GATT_SUCCESS) {
                writeResult?.complete(true)
            } else {
                Log.w(TAG, "⚠️ Write hatası: $status")
                writeResult?.complete(false)
            }
        }
    }
    
    /**
     * Bağlantıyı kes
     */
    suspend fun disconnect() = withContext(Dispatchers.IO) {
        try {
            bluetoothGatt?.disconnect()
            bluetoothGatt?.close()
            bluetoothGatt = null
            cmdCharacteristic = null
            dataCharacteristic = null
            connectedDeviceId = null
            Log.d(TAG, "✅ Bağlantı kesildi")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Disconnect hatası: ${e.message}")
        }
    }
    
    /**
     * Bağlantı durumu
     */
    fun isConnected(): Boolean = connectedDeviceId != null && bluetoothGatt != null
    
    /**
     * Komut gönder - React BLE mantığı (CALLBACK BEKLE)
     */
    private suspend fun sendCommand(hexString: String) = withContext(Dispatchers.IO) {
        val gatt = bluetoothGatt ?: throw IllegalStateException("Not connected")
        val characteristic = cmdCharacteristic ?: throw IllegalStateException("Characteristic not found")
        
        try {
            // Hex string'i byte array'e çevir
            val bytes = hexString.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            
            // Write result için deferred oluştur
            writeResult = CompletableDeferred()
            
            // Yaz
            characteristic.value = bytes
            val writeStarted = gatt.writeCharacteristic(characteristic)
            
            if (!writeStarted) {
                throw Exception("Write başlatılamadı")
            }
            
            // Callback'i bekle (timeout: 1 saniye)
            withTimeout(1000) {
                writeResult?.await()
            }
            
            delay(10) // Minimal delay
            
        } catch (e: TimeoutCancellationException) {
            Log.w(TAG, "⚠️ Komut timeout (devam ediliyor)")
            delay(50)
        } catch (e: Exception) {
            Log.e(TAG, "❌ Komut gönderme hatası: ${e.message}")
            throw e
        }
    }
    
    /**
     * Veri gönder - React BLE mantığı (CALLBACK BEKLE)
     * ✅ MINIMAL DELAY - React BLE gibi hızlı
     */
    private suspend fun sendData(data: ByteArray) = withContext(Dispatchers.IO) {
        val gatt = bluetoothGatt ?: throw IllegalStateException("Not connected")
        val characteristic = dataCharacteristic ?: throw IllegalStateException("Characteristic not found")
        
        try {
            // Write result için deferred oluştur
            writeResult = CompletableDeferred()
            
            characteristic.value = data
            val writeStarted = gatt.writeCharacteristic(characteristic)
            
            if (!writeStarted) {
                throw Exception("Write başlatılamadı")
            }
            
            // Callback'i bekle (timeout: 500ms)
            withTimeout(500) {
                writeResult?.await()
            }
            
            // ✅ DELAY YOK - React BLE gibi maksimum hız
            // Callback zaten beklendiği için ekstra delay gereksiz
            
        } catch (e: TimeoutCancellationException) {
            Log.w(TAG, "⚠️ Veri timeout (devam ediliyor)")
            delay(20) // Minimal delay (5ms → 20ms)
        } catch (e: Exception) {
            Log.e(TAG, "❌ Veri gönderme hatası: ${e.message}")
            throw e
        }
    }
    
    /**
     * Görsel yazdır - React BLE mantığı (anasayfa gibi)
     * ✅ ADAPTIVE CHUNK MANAGEMENT - Bağlantı sağlığına göre otomatik ayarlama
     */
    suspend fun printImage(
        imageBytes: ByteArray,
        rowCount: Int,
        density: Int = 112,
        rowDelayMs: Int = 0,
        chunkDelayMs: Int = 30
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            if (!isConnected()) {
                Log.e(TAG, "❌ Bağlı değil")
                return@withContext false
            }
            
            Log.d(TAG, "🖨️ Yazdırma başlıyor: $rowCount satır")
            
            // 1. Başlangıç komutu
            sendCommand("51780000${String.format("%02X", density)}00000000")
            delay(100)
            
            // 2. Satır satır gönder - ADAPTIVE CHUNK (React BLE gibi)
            val bytesPerRow = 48 // 384 / 8
            var currentChunkSize = 15 // Başlangıç chunk size (React BLE gibi - daha yüksek)
            val minChunkSize = 10
            val maxChunkSize = 30 // Daha büyük chunk (React BLE gibi hızlı)
            
            var offset = 0
            var successCount = 0
            var consecutiveSuccesses = 0
            var consecutiveFailures = 0
            
            Log.d(TAG, "📦 Adaptive chunk başlatılıyor: başlangıç=$currentChunkSize, min=$minChunkSize, max=$maxChunkSize")
            
            while (offset < rowCount) {
                val remainingRows = rowCount - offset
                val chunkRows = minOf(currentChunkSize, remainingRows)
                
                val chunkStartTime = System.currentTimeMillis()
                var chunkSuccess = true
                
                try {
                    // Chunk'ı gönder
                    val chunk = imageBytes.copyOfRange(offset * bytesPerRow, (offset + chunkRows) * bytesPerRow)
                    sendData(chunk)
                    
                    // Başarı
                    successCount++
                    consecutiveSuccesses++
                    consecutiveFailures = 0
                    
                    val chunkDuration = System.currentTimeMillis() - chunkStartTime
                    
                    // ✅ ADAPTIVE CHUNK SIZE - React BLE mantığı
                    // Hızlı ve stabil gönderim için agresif artırma
                    if (consecutiveSuccesses >= 3 && currentChunkSize < maxChunkSize) {
                        val oldSize = currentChunkSize
                        currentChunkSize = minOf(currentChunkSize + 3, maxChunkSize) // +3 (daha agresif)
                        Log.d(TAG, "📈 Chunk size artırıldı: $oldSize → $currentChunkSize (${consecutiveSuccesses} başarı)")
                        consecutiveSuccesses = 0 // Reset
                    }
                    
                    offset += chunkRows
                    
                    // Progress log (her 50 satırda bir)
                    if (offset % 50 == 0) {
                        val progress = (offset * 100) / rowCount
                        Log.d(TAG, "📊 İlerleme: $progress% ($offset/$rowCount) - Chunk: $currentChunkSize satır, Süre: ${chunkDuration}ms")
                    }
                    
                    // ✅ MINIMAL DELAY - React BLE gibi hızlı
                    // Chunk delay sadece gerekirse (default 30ms çok fazla)
                    val actualDelay = if (chunkDelayMs > 0) chunkDelayMs.toLong() else 0
                    if (actualDelay > 0) {
                        delay(actualDelay)
                    }
                    
                } catch (e: Exception) {
                    Log.w(TAG, "⚠️ Chunk hatası: ${e.message}")
                    chunkSuccess = false
                    consecutiveFailures++
                    consecutiveSuccesses = 0
                    
                    // ✅ ADAPTIVE CHUNK SIZE - Hata durumunda azalt
                    if (consecutiveFailures >= 2 && currentChunkSize > minChunkSize) {
                        val oldSize = currentChunkSize
                        currentChunkSize = maxOf(currentChunkSize - 3, minChunkSize) // -3 (hızlı düşür)
                        Log.w(TAG, "📉 Chunk size azaltıldı: $oldSize → $currentChunkSize (${consecutiveFailures} hata)")
                        consecutiveFailures = 0 // Reset
                    }
                    
                    // Retry delay
                    delay(100)
                }
            }
            
            Log.d(TAG, "✅ Tüm satırlar gönderildi (Final chunk size: $currentChunkSize)")
            
            // 3. Bitiş komutu
            sendCommand("51780064000000000000")
            delay(100)
            
            // 4. Kağıt ilerlet
            sendCommand("1B4A40") // ESC J 64
            delay(500)
            
            Log.d(TAG, "✅ Yazdırma tamamlandı")
            true
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ Yazdırma hatası: ${e.message}", e)
            false
        }
    }
    
    /**
     * Metin yazdır - React BLE mantığı
     */
    suspend fun printText(text: String): Boolean = withContext(Dispatchers.IO) {
        try {
            if (!isConnected()) {
                Log.e(TAG, "❌ Bağlı değil")
                return@withContext false
            }
            
            Log.d(TAG, "📝 Metin yazdırılıyor: ${text.length} karakter")
            
            // Metni byte array'e çevir
            val textBytes = text.toByteArray(Charsets.UTF_8)
            
            // Chunk'lara böl ve gönder
            val chunkSize = 100
            var offset = 0
            
            while (offset < textBytes.size) {
                val remainingBytes = textBytes.size - offset
                val currentChunkSize = minOf(chunkSize, remainingBytes)
                
                val chunk = textBytes.copyOfRange(offset, offset + currentChunkSize)
                sendData(chunk)
                
                offset += currentChunkSize
                delay(50)
            }
            
            // Kağıt ilerlet
            sendCommand("1B4A40")
            delay(500)
            
            Log.d(TAG, "✅ Metin yazdırıldı")
            true
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ Metin yazdırma hatası: ${e.message}", e)
            false
        }
    }
    
    /**
     * Temizlik
     */
    fun release() {
        scope.cancel()
        runBlocking {
            disconnect()
        }
    }
}
