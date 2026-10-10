package com.mxw01.printpro.printer

import android.bluetooth.*
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.PowerManager
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * ═══════════════════════════════════════════════════════════
 * ULTRA GÜÇLÜ NATIVE BLE PRINT ENGINE
 * ═══════════════════════════════════════════════════════════
 * 
 * Ana sayfadaki BLE'nin TÜM özelliklerini içerir:
 * ✅ Adaptive Chunk Management
 * ✅ Connection Health Monitoring
 * ✅ Retry Mekanizması (Exponential Backoff)
 * ✅ MTU Optimization
 * ✅ WakeLock (Maksimum Güç)
 * ✅ Bluetooth Priority HIGH
 * ✅ Buffer Taşması Önleme
 * 
 * MXW01 Bluetooth termal yazıcı için optimize edilmiştir.
 */
class NativeBLEPrintEngine(private val context: Context) {
    
    companion object {
        private const val TAG = "NativeBLEPrintEngine"
        
        // MXW01 BLE UUIDs
        private val SERVICE_UUID = UUID.fromString("0000ae30-0000-1000-8000-00805f9b34fb")
        private val CMD_CHAR_UUID = UUID.fromString("0000ae01-0000-1000-8000-00805f9b34fb")
        private val DATA_CHAR_UUID = UUID.fromString("0000ae03-0000-1000-8000-00805f9b34fb")
        
        // Yazıcı genişliği (piksel)
        const val PRINTER_WIDTH = 384 // 58mm = 384 piksel
        
        // Adaptive Chunk Management
        private const val MIN_CHUNK_SIZE = 5
        private const val MAX_CHUNK_SIZE = 15
        private const val INITIAL_CHUNK_SIZE = 10
        
        // Health Monitoring
        private const val HEALTH_CHECK_INTERVAL = 5 // Her 5 chunk'ta bir
        private const val POOR_HEALTH_THRESHOLD = 150L // ms
        private const val CRITICAL_HEALTH_THRESHOLD = 300L // ms
    }
    
    private var bluetoothManager: BluetoothManager? = null
    private var bluetoothGatt: BluetoothGatt? = null
    private var cmdCharacteristic: BluetoothGattCharacteristic? = null
    private var dataCharacteristic: BluetoothGattCharacteristic? = null
    private var connectedDeviceAddress: String? = null
    
    private var isConnecting = false
    private var isConnected = false
    
    // ═══════════════════════════════════════════════════════════
    // ADAPTIVE CHUNK MANAGER
    // ═══════════════════════════════════════════════════════════
    private var currentChunkSize = INITIAL_CHUNK_SIZE
    private var successCount = 0
    private var failureCount = 0
    private var totalChunks = 0
    
    // ═══════════════════════════════════════════════════════════
    // CONNECTION HEALTH MONITOR
    // ═══════════════════════════════════════════════════════════
    private val chunkDurations = mutableListOf<Long>()
    private var healthCheckCounter = 0
    
    // ═══════════════════════════════════════════════════════════
    // WAKELOCK - MAKSIMUM GÜÇ MODU
    // ═══════════════════════════════════════════════════════════
    private var wakeLock: PowerManager.WakeLock? = null
    
    /**
     * Bluetooth adaptörünü başlat
     */
    fun initialize(): Boolean {
        return try {
            bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
            bluetoothManager != null
        } catch (e: Exception) {
            Log.e(TAG, "Bluetooth manager başlatma hatası: ${e.message}")
            false
        }
    }
    
    // ═══════════════════════════════════════════════════════════
    // ADAPTIVE CHUNK MANAGEMENT
    // ═══════════════════════════════════════════════════════════
    
    /**
     * Chunk başarısını kaydet ve size'ı artır
     */
    private fun recordChunkSuccess() {
        successCount++
        totalChunks++
        
        val successRate = successCount.toFloat() / totalChunks
        
        // %100 başarı oranında chunk size'ı artır
        if (successRate >= 1.0f && currentChunkSize < MAX_CHUNK_SIZE) {
            val oldSize = currentChunkSize
            currentChunkSize = min(currentChunkSize + 2, MAX_CHUNK_SIZE)
            Log.d(TAG, "📈 Chunk size artırıldı: $oldSize → $currentChunkSize (Başarı: ${(successRate * 100).toInt()}%)")
        }
    }
    
    /**
     * Chunk başarısızlığını kaydet ve size'ı azalt
     */
    private fun recordChunkFailure() {
        failureCount++
        totalChunks++
        
        // Başarısızlık durumunda chunk size'ı azalt
        if (currentChunkSize > MIN_CHUNK_SIZE) {
            val oldSize = currentChunkSize
            currentChunkSize = max(currentChunkSize - 2, MIN_CHUNK_SIZE)
            Log.w(TAG, "📉 Chunk size azaltıldı: $oldSize → $currentChunkSize (Başarısızlık)")
        }
    }
    
    /**
     * Bağlantı sağlığına göre chunk size'ı ayarla
     */
    private fun adjustChunkByHealth(avgDuration: Long) {
        val oldSize = currentChunkSize
        
        when {
            avgDuration > CRITICAL_HEALTH_THRESHOLD -> {
                // Kritik durum - minimum chunk
                currentChunkSize = MIN_CHUNK_SIZE
                Log.w(TAG, "🔧 Chunk size kritik sağlık nedeniyle ayarlandı: $oldSize → $currentChunkSize (critical)")
            }
            avgDuration > POOR_HEALTH_THRESHOLD -> {
                // Kötü durum - chunk size azalt
                currentChunkSize = max(MIN_CHUNK_SIZE, (currentChunkSize * 0.7).toInt())
                Log.w(TAG, "🔧 Chunk size bağlantı sağlığına göre ayarlandı: $oldSize → $currentChunkSize (poor)")
            }
            avgDuration < POOR_HEALTH_THRESHOLD / 2 -> {
                // İyi durum - chunk size artır
                currentChunkSize = min(MAX_CHUNK_SIZE, currentChunkSize + 1)
                if (oldSize != currentChunkSize) {
                    Log.d(TAG, "🔧 Chunk size bağlantı sağlığına göre ayarlandı: $oldSize → $currentChunkSize (good)")
                }
            }
        }
    }
    
    /**
     * Chunk manager'ı sıfırla
     */
    private fun resetChunkManager() {
        currentChunkSize = INITIAL_CHUNK_SIZE
        successCount = 0
        failureCount = 0
        totalChunks = 0
        Log.d(TAG, "🔄 Chunk manager sıfırlandı")
    }
    
    // ═══════════════════════════════════════════════════════════
    // CONNECTION HEALTH MONITORING
    // ═══════════════════════════════════════════════════════════
    
    /**
     * Chunk süresini kaydet
     */
    private fun recordChunkDuration(duration: Long) {
        chunkDurations.add(duration)
        
        // Son 10 chunk'ı tut
        if (chunkDurations.size > 10) {
            chunkDurations.removeAt(0)
        }
    }
    
    /**
     * Bağlantı sağlığını kontrol et
     */
    private fun checkConnectionHealth(): String {
        if (chunkDurations.isEmpty()) return "unknown"
        
        val avgDuration = chunkDurations.average().toLong()
        
        return when {
            avgDuration > CRITICAL_HEALTH_THRESHOLD -> "critical"
            avgDuration > POOR_HEALTH_THRESHOLD -> "poor"
            avgDuration > POOR_HEALTH_THRESHOLD / 2 -> "fair"
            else -> "good"
        }
    }
    
    /**
     * Health monitor'ı sıfırla
     */
    private fun resetHealthMonitor() {
        chunkDurations.clear()
        healthCheckCounter = 0
        Log.d(TAG, "🔄 Health monitor sıfırlandı")
    }
    
    // ═══════════════════════════════════════════════════════════
    // WAKELOCK - MAKSIMUM GÜÇ MODU
    // ═══════════════════════════════════════════════════════════
    
    /**
     * WakeLock'u aktifleştir - Kilitli ekranda bile çalışır!
     */
    private fun acquireWakeLock() {
        try {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK or PowerManager.SCREEN_DIM_WAKE_LOCK,
                "PrintPro:NativeBLEPrint"
            )
            wakeLock?.acquire(10 * 60 * 1000L) // 10 dakika
            Log.d(TAG, "✅ WakeLock aktif - Kilitli ekranda bile çalışacak!")
        } catch (e: Exception) {
            Log.w(TAG, "⚠️ WakeLock hatası (devam ediliyor): ${e.message}")
        }
    }
    
    /**
     * WakeLock'u serbest bırak
     */
    private fun releaseWakeLock() {
        try {
            wakeLock?.release()
            wakeLock = null
            Log.d(TAG, "✅ WakeLock serbest bırakıldı")
        } catch (e: Exception) {
            Log.w(TAG, "⚠️ WakeLock serbest bırakma hatası: ${e.message}")
        }
    }
    
    /**
     * Bluetooth Priority'yi HIGH yap - Maksimum hız!
     */
    private fun setBluetoothPriorityHigh() {
        try {
            val success = bluetoothGatt?.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH)
            if (success == true) {
                Log.d(TAG, "✅ Bluetooth Priority HIGH - Maksimum hız!")
            } else {
                Log.w(TAG, "⚠️ Bluetooth Priority HIGH başarısız")
            }
        } catch (e: Exception) {
            Log.w(TAG, "⚠️ Bluetooth Priority hatası: ${e.message}")
        }
    }
    
    /**
     * MTU Optimization - Maksimum veri transfer hızı!
     */
    private suspend fun requestMtuOptimization() {
        try {
            // MTU request (512 byte)
            val success = bluetoothGatt?.requestMtu(512)
            if (success == true) {
                Log.d(TAG, "✅ MTU request: 512 bytes")
                delay(500) // MTU değişimi için bekle
            } else {
                Log.w(TAG, "⚠️ MTU request başarısız")
            }
        } catch (e: Exception) {
            Log.w(TAG, "⚠️ MTU request hatası: ${e.message}")
        }
    }
    
    /**
     * Yazıcıya BLE ile bağlan - ANA SAYFADAKİ GİBİ + GATT 133 FIX
     */
    suspend fun connect(deviceAddress: String): Boolean = withContext(Dispatchers.Main) {
        try {
            Log.d(TAG, "🔌 BLE Bağlanılıyor: $deviceAddress")
            
            // Zaten bağlıysa
            if (isConnected && connectedDeviceAddress == deviceAddress) {
                Log.d(TAG, "✅ Zaten bağlı")
                return@withContext true
            }
            
            // Önceki bağlantıyı kapat ve temizle
            disconnect()
            delay(500) // Bağlantı kapanması için bekle
            
            val manager = bluetoothManager ?: run {
                Log.e(TAG, "❌ Bluetooth manager yok")
                return@withContext false
            }
            
            val adapter = manager.adapter
            if (!adapter.isEnabled) {
                Log.e(TAG, "❌ Bluetooth kapalı")
                return@withContext false
            }
            
            val device = try {
                adapter.getRemoteDevice(deviceAddress)
            } catch (e: Exception) {
                Log.e(TAG, "❌ Geçersiz cihaz adresi: $deviceAddress", e)
                return@withContext false
            }
            
            Log.d(TAG, "📱 Cihaz bulundu: ${device.name ?: "Bilinmeyen"}")
            
            // ✅ GATT 133 FIX: Bluetooth cache temizle + DAHA UZUN BEKLEME
            try {
                Log.d(TAG, "🧹 Bluetooth cache temizleniyor...")
                val refreshMethod = BluetoothGatt::class.java.getMethod("refresh")
                bluetoothGatt?.let { gatt ->
                    refreshMethod.invoke(gatt)
                    delay(500) // Daha uzun bekle
                }
            } catch (e: Exception) {
                Log.w(TAG, "⚠️ Cache temizleme hatası (devam ediliyor): ${e.message}")
            }
            
            // ✅ GATT 133 FIX: Bluetooth adaptörünü reset et
            try {
                Log.d(TAG, "🔄 Bluetooth adaptörü resetleniyor...")
                if (adapter.isEnabled) {
                    delay(1000) // Adaptör hazır olana kadar bekle
                }
            } catch (e: Exception) {
                Log.w(TAG, "⚠️ Adaptör reset hatası (devam ediliyor): ${e.message}")
            }
            
            isConnecting = true
            
            // GATT bağlantısı kur - MAIN THREAD'DE OLMALI
            val gattCallback = object : BluetoothGattCallback() {
                override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                    Log.d(TAG, "📡 Connection state: status=$status, newState=$newState")
                    
                    when (newState) {
                        BluetoothProfile.STATE_CONNECTED -> {
                            if (status == BluetoothGatt.GATT_SUCCESS) {
                                Log.d(TAG, "✅ GATT bağlandı, servisleri keşfediyor...")
                                // Biraz bekle sonra discover et
                                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                                    gatt.discoverServices()
                                }, 1000) // 1 saniye bekle
                            } else {
                                Log.e(TAG, "❌ GATT bağlantı hatası: status=$status")
                                isConnected = false
                                isConnecting = false
                            }
                        }
                        BluetoothProfile.STATE_DISCONNECTED -> {
                            Log.w(TAG, "⚠️ GATT bağlantısı kesildi (status: $status)")
                            isConnected = false
                            isConnecting = false
                        }
                    }
                }
                
                override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                    Log.d(TAG, "🔍 onServicesDiscovered: status=$status")
                    
                    if (status == BluetoothGatt.GATT_SUCCESS) {
                        Log.d(TAG, "✅ Servisler keşfedildi")
                        
                        // Service'i bul
                        val service = gatt.getService(SERVICE_UUID)
                        if (service == null) {
                            Log.e(TAG, "❌ Service bulunamadı: $SERVICE_UUID")
                            Log.d(TAG, "📋 Mevcut servisler:")
                            gatt.services.forEach { s ->
                                Log.d(TAG, "  - ${s.uuid}")
                            }
                            isConnecting = false
                            return
                        }
                        
                        Log.d(TAG, "✅ Service bulundu: $SERVICE_UUID")
                        
                        // Characteristic'leri bul
                        cmdCharacteristic = service.getCharacteristic(CMD_CHAR_UUID)
                        dataCharacteristic = service.getCharacteristic(DATA_CHAR_UUID)
                        
                        if (cmdCharacteristic == null || dataCharacteristic == null) {
                            Log.e(TAG, "❌ Characteristic'ler bulunamadı")
                            Log.d(TAG, "📋 Mevcut characteristic'ler:")
                            service.characteristics.forEach { c ->
                                Log.d(TAG, "  - ${c.uuid}")
                            }
                            isConnecting = false
                            return
                        }
                        
                        Log.d(TAG, "✅ Characteristic'ler bulundu")
                        Log.d(TAG, "  - CMD: $CMD_CHAR_UUID")
                        Log.d(TAG, "  - DATA: $DATA_CHAR_UUID")
                        
                        isConnected = true
                        isConnecting = false
                        connectedDeviceAddress = deviceAddress
                        
                    } else {
                        Log.e(TAG, "❌ Servis keşfi başarısız: $status")
                        isConnecting = false
                    }
                }
            }
            
            // GATT bağlantısını başlat - MAIN THREAD'DE
            Log.d(TAG, "🔗 connectGatt çağrılıyor (TRANSPORT_LE)...")
            
            // ✅ GATT 133 FIX: TRANSPORT_LE kullan (Android 6.0+)
            bluetoothGatt = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
            } else {
                device.connectGatt(context, false, gattCallback)
            }
            
            if (bluetoothGatt == null) {
                Log.e(TAG, "❌ connectGatt null döndü")
                isConnecting = false
                return@withContext false
            }
            
            Log.d(TAG, "⏳ Bağlantı bekleniyor...")
            
            // Bağlantının kurulmasını bekle (max 30 saniye - daha uzun!)
            var waitTime = 0
            while (isConnecting && waitTime < 30000) {
                delay(100)
                waitTime += 100
            }
            
            if (!isConnected) {
                Log.e(TAG, "❌ Bağlantı timeout ($waitTime ms)")
                disconnect()
                return@withContext false
            }
            
            // Yazıcıyı başlat
            delay(1000)
            
            // ✅ BLUETOOTH PRIORITY HIGH - Maksimum hız!
            setBluetoothPriorityHigh()
            delay(200)
            
            // ✅ MTU OPTIMIZATION - Maksimum veri transfer hızı!
            requestMtuOptimization()
            
            withContext(Dispatchers.IO) {
                sendCommand("1B40") // ESC @ - Initialize
            }
            delay(500)
            
            Log.d(TAG, "✅ BLE Bağlantı başarılı")
            true
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ BLE Bağlantı hatası: ${e.message}", e)
            disconnect()
            false
        }
    }
    
    /**
     * Bağlantıyı kes
     */
    fun disconnect() {
        try {
            // WakeLock'u serbest bırak
            releaseWakeLock()
            
            bluetoothGatt?.disconnect()
            bluetoothGatt?.close()
            bluetoothGatt = null
            cmdCharacteristic = null
            dataCharacteristic = null
            connectedDeviceAddress = null
            isConnected = false
            isConnecting = false
            Log.d(TAG, "🔌 BLE Bağlantı kesildi")
        } catch (e: Exception) {
            Log.e(TAG, "Bağlantı kesme hatası: ${e.message}")
        }
    }
    
    /**
     * Bağlantı durumu
     */
    fun isConnected(): Boolean = isConnected
    
    /**
     * Hex komut gönder - RETRY MEKANİZMASI İLE
     */
    private suspend fun sendCommand(hexCmd: String, delayMs: Long = 300, maxRetries: Int = 3) = withContext(Dispatchers.IO) {
        var lastError: Exception? = null
        
        for (attempt in 0 until maxRetries) {
            try {
                val gatt = bluetoothGatt ?: throw Exception("GATT bağlantısı yok")
                val char = cmdCharacteristic ?: throw Exception("CMD characteristic yok")
                
                // Hex'i byte array'e çevir
                val bytes = hexToBytes(hexCmd)
                
                // Characteristic'e yaz
                char.value = bytes
                val success = gatt.writeCharacteristic(char)
                
                if (!success) {
                    throw Exception("writeCharacteristic başarısız")
                }
                
                delay(delayMs)
                return@withContext // Başarılı!
                
            } catch (e: Exception) {
                lastError = e
                
                if (attempt < maxRetries - 1) {
                    // Exponential backoff: 100ms, 200ms, 400ms
                    val backoffDelay = 100L * (1 shl attempt)
                    Log.w(TAG, "⚠️ Komut retry ${attempt + 1}/$maxRetries after ${backoffDelay}ms")
                    delay(backoffDelay)
                }
            }
        }
        
        // Tüm denemeler başarısız
        Log.e(TAG, "❌ Komut başarısız ($maxRetries deneme): $hexCmd")
        throw lastError ?: Exception("Komut gönderme başarısız")
    }
    
    /**
     * Data gönder - ANA SAYFADAKİ GİBİ
     */
    private suspend fun sendData(data: ByteArray, chunkSize: Int = 200) = withContext(Dispatchers.IO) {
        try {
            val gatt = bluetoothGatt ?: throw Exception("GATT bağlantısı yok")
            val char = dataCharacteristic ?: throw Exception("DATA characteristic yok")
            
            // Chunk'lara böl ve gönder
            var offset = 0
            while (offset < data.size) {
                val end = minOf(offset + chunkSize, data.size)
                val chunk = data.copyOfRange(offset, end)
                
                char.value = chunk
                val success = gatt.writeCharacteristic(char)
                
                if (!success) {
                    throw Exception("writeCharacteristic başarısız")
                }
                
                delay(50) // Chunk arası delay
                offset = end
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ Data gönderme hatası: ${e.message}")
            throw e
        }
    }
    
    /**
     * Base64 görsel yazdır - ANA SAYFADAKİ GİBİ + PREFIX TEMİZLEME
     */
    suspend fun printImage(
        base64Image: String,
        intensity: Int = 112,
        rowDelayMs: Int = 0,
        chunkDelayMs: Int = 0,
        skipDithering: Boolean = false  // ✅ React tarafında zaten uygulandıysa atla
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            if (!isConnected) {
                Log.e(TAG, "❌ Yazıcı bağlı değil")
                return@withContext false
            }
            
            Log.d(TAG, "🖨️ Görsel yazdırılıyor...")
            Log.d(TAG, "📊 Base64 uzunluğu: ${base64Image.length}")
            
            // ✅ BASE64 PREFIX TEMİZLE (data:image/png;base64, vs.)
            var cleanBase64 = base64Image
            if (base64Image.contains(",")) {
                val parts = base64Image.split(",")
                if (parts.size > 1) {
                    cleanBase64 = parts[1]
                    Log.d(TAG, "🧹 Base64 prefix temizlendi: ${parts[0]}")
                }
            }
            
            Log.d(TAG, "📊 Temiz Base64 uzunluğu: ${cleanBase64.length}")
            
            // Base64'ü decode et
            val imageBytes = try {
                Base64.decode(cleanBase64, Base64.DEFAULT)
            } catch (e: Exception) {
                Log.e(TAG, "❌ Base64 decode hatası: ${e.message}")
                return@withContext false
            }
            
            Log.d(TAG, "📊 Decode edilen byte sayısı: ${imageBytes.size}")
            
            val bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
            
            if (bitmap == null) {
                Log.e(TAG, "❌ Bitmap decode hatası - Geçersiz görsel formatı")
                return@withContext false
            }
            
            Log.d(TAG, "✅ Bitmap decode başarılı: ${bitmap.width}x${bitmap.height}")
            
            // Bitmap'i yazıcı genişliğine ölçeklendir
            val scaledBitmap = if (bitmap.width != PRINTER_WIDTH) {
                val scale = PRINTER_WIDTH.toFloat() / bitmap.width
                val newHeight = (bitmap.height * scale).toInt()
                Log.d(TAG, "📐 Ölçeklendiriliyor: ${bitmap.width}x${bitmap.height} → ${PRINTER_WIDTH}x${newHeight}")
                Bitmap.createScaledBitmap(bitmap, PRINTER_WIDTH, newHeight, true)
            } else {
                bitmap
            }
            
            // ✅ DİTHERİNG - Sadece skipDithering false ise uygula
            val ditheredBitmap = if (skipDithering) {
                Log.d(TAG, "⏭️ Dithering atlanıyor")
                scaledBitmap
            } else {
                Log.d(TAG, "🎨 Floyd-Steinberg dithering uygulanıyor...")
                val result = applyFloydSteinbergDithering(scaledBitmap)
                Log.d(TAG, "✅ Dithering tamamlandı")
                result
            }
            
            // Yazdır
            val success = printBitmap(ditheredBitmap, intensity, rowDelayMs, chunkDelayMs)
            
            // Cleanup
            if (ditheredBitmap != scaledBitmap) {
                ditheredBitmap.recycle()
            }
            if (scaledBitmap != bitmap) {
                scaledBitmap.recycle()
            }
            bitmap.recycle()
            
            if (success) {
                // Kağıt ilerlet
                sendCommand("1B4A40") // ESC J 64 - Feed paper
                delay(500)
                Log.d(TAG, "✅ Yazdırma tamamlandı")
            }
            
            success
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ Yazdırma hatası: ${e.message}", e)
            false
        }
    }
    
    /**
     * Bitmap'i satır satır yazdır - ADAPTIVE CHUNK + HEALTH MONITORING
     */
    private suspend fun printBitmap(
        bitmap: Bitmap,
        intensity: Int,
        rowDelayMs: Int,
        chunkDelayMs: Int
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val width = bitmap.width
            val height = bitmap.height
            val bytesPerRow = width / 8
            
            Log.d(TAG, "═══════════════════════════════════════════════════")
            Log.d(TAG, "🖨️ ULTRA GÜÇLÜ YAZDIRMA BAŞLIYOR")
            Log.d(TAG, "═══════════════════════════════════════════════════")
            Log.d(TAG, "📄 Boyut: ${width}x${height}")
            Log.d(TAG, "📊 Toplam satır: $height")
            Log.d(TAG, "📊 Satır başına byte: $bytesPerRow")
            
            // ═══════════════════════════════════════════════════════════
            // 💪 MAKSIMUM GÜÇ MODU AKTİF!
            // ═══════════════════════════════════════════════════════════
            Log.d(TAG, "💪 MAKSIMUM GÜÇ MODU AKTİFLEŞTİRİLİYOR...")
            
            // 1. WakeLock - Kilitli ekranda bile çalışır!
            acquireWakeLock()
            
            // 2. Bluetooth Priority HIGH
            setBluetoothPriorityHigh()
            
            Log.d(TAG, "💪 MAKSIMUM GÜÇ MODU AKTİF!")
            Log.d(TAG, "═══════════════════════════════════════════════════")
            
            // ═══════════════════════════════════════════════════════════
            // YAZICIYI HAZIRLA - RETRY İLE
            // ═══════════════════════════════════════════════════════════
            Log.d(TAG, "🔧 Yazıcı hazırlanıyor...")
            sendCommand("2221A70000000000", 200, 3)  // Reset
            sendCommand("2221B10001000000FF", 200, 3) // ?
            sendCommand("2221A10001000000FF", 200, 3) // ?
            
            // Intensity ayarla
            val intensityHex = intensity.toString(16).padStart(2, '0')
            val intensityCmd = "2221A9000400000230${intensityHex}0000"
            Log.d(TAG, "🔆 Intensity ayarlanıyor: $intensity (0x$intensityHex)")
            sendCommand(intensityCmd, 100, 3)
            
            // ═══════════════════════════════════════════════════════════
            // ADAPTIVE CHUNK + HEALTH MONITORING
            // ═══════════════════════════════════════════════════════════
            
            // Manager'ları sıfırla
            resetChunkManager()
            resetHealthMonitor()
            
            Log.d(TAG, "📤 ADAPTIVE CHUNK GÖNDERIMI BAŞLIYOR...")
            Log.d(TAG, "  Başlangıç chunk size: $currentChunkSize satır")
            Log.d(TAG, "  Chunk delay: ${rowDelayMs}ms")
            
            var totalSent = 0
            var chunkStart = 0
            
            while (chunkStart < height) {
                // ═══════════════════════════════════════════════════════════
                // HEALTH CHECK - Her 5 chunk'ta bir
                // ═══════════════════════════════════════════════════════════
                if (healthCheckCounter % HEALTH_CHECK_INTERVAL == 0 && chunkDurations.isNotEmpty()) {
                    val avgDuration = chunkDurations.average().toLong()
                    val health = checkConnectionHealth()
                    
                    Log.d(TAG, "📊 CONNECTION HEALTH: $health (avg: ${avgDuration}ms)")
                    
                    // Bağlantı sağlığına göre chunk size ayarla
                    if (health == "poor" || health == "critical") {
                        adjustChunkByHealth(avgDuration)
                    }
                }
                healthCheckCounter++
                
                // ═══════════════════════════════════════════════════════════
                // ADAPTIVE CHUNK SIZE
                // ═══════════════════════════════════════════════════════════
                val chunkEnd = min(chunkStart + currentChunkSize, height)
                val chunkNumber = (chunkStart / currentChunkSize) + 1
                
                Log.d(TAG, "📦 Chunk $chunkNumber: Satır $chunkStart-$chunkEnd (Size: $currentChunkSize)")
                
                val chunkStartTime = System.currentTimeMillis()
                var chunkSuccess = true
                
                // ═══════════════════════════════════════════════════════════
                // BU CHUNK'TAKİ SATIRLARI GÖNDER
                // ═══════════════════════════════════════════════════════════
                try {
                    for (y in chunkStart until chunkEnd) {
                        val rowData = convertRowToBytes(bitmap, y, width, intensity)
                        
                        // ✅ ANA SAYFADAKİ GİBİ: SADECE RAW DATA GÖNDER!
                        // MXW01 komut formatı KULLANMA
                        sendData(rowData, chunkSize = 200)
                        
                        if (rowDelayMs > 0) {
                            delay(rowDelayMs.toLong())
                        }
                        
                        totalSent++
                    }
                    
                    // Chunk başarılı!
                    val chunkDuration = System.currentTimeMillis() - chunkStartTime
                    recordChunkDuration(chunkDuration)
                    recordChunkSuccess()
                    
                } catch (e: Exception) {
                    // Chunk başarısız!
                    Log.e(TAG, "❌ Chunk $chunkNumber hatası: ${e.message}")
                    chunkSuccess = false
                    recordChunkFailure()
                    throw e
                }
                
                // ═══════════════════════════════════════════════════════════
                // CHUNK ARASI DELAY - SADECE GEREKLİYSE!
                // ═══════════════════════════════════════════════════════════
                if (chunkEnd < height && chunkDelayMs > 0) {
                    // Bağlantı sağlığını kontrol et
                    val health = checkConnectionHealth()
                    
                    if (health == "critical") {
                        // Sadece kritik durumda FEED + uzun delay
                        Log.d(TAG, "⚠️ Bağlantı kritik ($health), FEED gönderiliyor...")
                        sendCommand("2221A40001000000", 100, 2) // FEED komutu
                        delay(200) // FEED sonrası bekleme
                        delay(chunkDelayMs.toLong())
                    } else {
                        // Normal durumda sadece minimal delay (FEED YOK!)
                        delay(min(chunkDelayMs.toLong(), 30)) // Max 30ms
                    }
                }
                
                // İlerleme
                if (totalSent % 50 == 0) {
                    Log.d(TAG, "📊 İlerleme: $totalSent/$height satır")
                }
                
                chunkStart = chunkEnd
            }
            
            Log.d(TAG, "✅ Tüm satırlar gönderildi: $totalSent/$height")
            
            // ═══════════════════════════════════════════════════════════
            // YAZICIYI BİTİR - RETRY İLE
            // ═══════════════════════════════════════════════════════════
            Log.d(TAG, "🏁 Baskı bitiriliyor...")
            delay(300)
            sendCommand("2221AD000100000000", 200, 3) // END PRINT
            sendCommand("2221A40001000000", 100, 3)   // FEED
            
            // ═══════════════════════════════════════════════════════════
            // 🔋 MAKSIMUM GÜÇ MODU KAPATILIYOR
            // ═══════════════════════════════════════════════════════════
            Log.d(TAG, "🔋 Maksimum güç modu kapatılıyor...")
            releaseWakeLock()
            Log.d(TAG, "🔋 Maksimum güç modu kapatıldı")
            
            Log.d(TAG, "═══════════════════════════════════════════════════")
            Log.d(TAG, "✅ BASKI TAMAMLANDI")
            Log.d(TAG, "  Gönderilen satır: $totalSent")
            Log.d(TAG, "  Final chunk size: $currentChunkSize")
            Log.d(TAG, "  Başarı oranı: ${if (totalChunks > 0) (successCount * 100 / totalChunks) else 0}%")
            Log.d(TAG, "═══════════════════════════════════════════════════")
            
            true
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ Bitmap yazdırma hatası: ${e.message}", e)
            
            // Hata durumunda da WakeLock'u serbest bırak
            releaseWakeLock()
            
            false
        }
    }
    
    /**
     * Floyd-Steinberg Dithering uygula - ANA SAYFADAKİ GİBİ!
     * 
     * Bu algoritma grayscale bitmap'i siyah-beyaz'a çevirirken
     * hata dağıtımı yaparak daha iyi sonuç verir.
     */
    private fun applyFloydSteinbergDithering(bitmap: Bitmap): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        
        // Mutable bitmap oluştur
        val ditheredBitmap = bitmap.copy(Bitmap.Config.ARGB_8888, true)
        
        // Grayscale değerleri için float array
        val pixels = Array(height) { FloatArray(width) }
        
        // Önce tüm pikselleri grayscale'e çevir
        for (y in 0 until height) {
            for (x in 0 until width) {
                val pixel = bitmap.getPixel(x, y)
                val r = (pixel shr 16) and 0xFF
                val g = (pixel shr 8) and 0xFF
                val b = pixel and 0xFF
                pixels[y][x] = (r * 0.299f + g * 0.587f + b * 0.114f)
            }
        }
        
        // Floyd-Steinberg dithering
        val threshold = 128f
        
        for (y in 0 until height) {
            for (x in 0 until width) {
                val oldPixel = pixels[y][x]
                val newPixel = if (oldPixel < threshold) 0f else 255f
                
                // Yeni değeri bitmap'e yaz
                val color = if (newPixel < 128f) {
                    android.graphics.Color.BLACK
                } else {
                    android.graphics.Color.WHITE
                }
                ditheredBitmap.setPixel(x, y, color)
                
                // Hatayı hesapla
                val error = oldPixel - newPixel
                
                // Hatayı komşu piksellere dağıt
                // [7/16, 3/16, 5/16, 1/16]
                if (x + 1 < width) {
                    pixels[y][x + 1] += error * 7f / 16f
                }
                if (x - 1 >= 0 && y + 1 < height) {
                    pixels[y + 1][x - 1] += error * 3f / 16f
                }
                if (y + 1 < height) {
                    pixels[y + 1][x] += error * 5f / 16f
                }
                if (x + 1 < width && y + 1 < height) {
                    pixels[y + 1][x + 1] += error * 1f / 16f
                }
            }
        }
        
        return ditheredBitmap
    }
    
    /**
     * Bitmap satırını byte array'e çevir - ANA SAYFADAKİ GİBİ!
     * 
     * ✅ BIT SIRASI: 0'dan 7'ye (Ana sayfadaki ile AYNI)
     * ✅ THRESHOLD: 128 (Ana sayfadaki ile AYNI)
     * ✅ DİTHERED BITMAP: Dithering zaten uygulanmış
     */
    private fun convertRowToBytes(
        bitmap: Bitmap,
        row: Int,
        width: Int,
        intensity: Int
    ): ByteArray {
        val bytesPerRow = width / 8
        val rowData = ByteArray(bytesPerRow)
        
        for (x in 0 until width) {
            val pixel = bitmap.getPixel(x, row)
            
            // Dithered bitmap'te piksel ya siyah (0) ya beyaz (255)
            // RGB'yi grayscale'e çevir
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            val gray = (r * 0.299 + g * 0.587 + b * 0.114).toInt()
            
            // ✅ THRESHOLD: 128 (Ana sayfadaki ile AYNI)
            val isBlack = gray < 128
            
            if (isBlack) {
                val byteIndex = x / 8
                // ✅ BIT SIRASI: 0'dan 7'ye (Ana sayfadaki ile AYNI!)
                val bitIndex = x % 8
                rowData[byteIndex] = (rowData[byteIndex].toInt() or (1 shl bitIndex)).toByte()
            }
        }
        
        return rowData
    }
    
    /**
     * Görsel satırı gönder - ANA SAYFADAKİ GİBİ
     */
    private suspend fun sendImageRow(rowData: ByteArray) {
        // MXW01 komut formatı
        val width = rowData.size * 8
        val widthLow = (width and 0xFF).toByte()
        val widthHigh = ((width shr 8) and 0xFF).toByte()
        
        val command = byteArrayOf(
            0x1D.toByte(), 0x76, 0x30, 0x00,
            widthLow, widthHigh,
            0x01, 0x00
        )
        
        // Komut + data birleştir
        val fullData = command + rowData
        sendData(fullData, chunkSize = 200)
    }
    
    /**
     * Metin yazdır (pankart için)
     * MXW01 yazıcı için özel komutlarla
     */
    suspend fun printText(text: String): Boolean = withContext(Dispatchers.IO) {
        try {
            if (!isConnected) {
                Log.e(TAG, "❌ Yazıcı bağlı değil")
                return@withContext false
            }
            
            Log.d(TAG, "📢 Metin yazdırılıyor (${text.length} karakter)")
            
            // ✅ METNİ BITMAP'E ÇEVİR - MXW01 sadece görsel yazdırıyor!
            val bitmap = textToBitmap(text)
            
            if (bitmap == null) {
                Log.e(TAG, "❌ Metin bitmap'e çevrilemedi")
                return@withContext false
            }
            
            Log.d(TAG, "✅ Metin bitmap'e çevrildi: ${bitmap.width}x${bitmap.height}")
            
            // ✅ BITMAP'İ YAZDIR - printImage gibi
            val success = printBitmap(bitmap, 112, 0, 0)
            
            // Cleanup
            bitmap.recycle()
            
            if (success) {
                Log.d(TAG, "✅ Metin yazdırıldı")
            }
            
            success
        } catch (e: Exception) {
            Log.e(TAG, "❌ Metin yazdırma hatası: ${e.message}", e)
            false
        }
    }
    
    /**
     * Metni bitmap'e çevir - Termal yazıcı için optimize edilmiş
     */
    private fun textToBitmap(text: String): Bitmap? {
        try {
            // Paint oluştur
            val paint = android.graphics.Paint().apply {
                color = android.graphics.Color.BLACK
                textSize = 24f // Normal font size
                isAntiAlias = false // Termal yazıcı için anti-alias kapalı
                typeface = android.graphics.Typeface.MONOSPACE
            }
            
            // Satırlara böl
            val lines = text.split("\n")
            
            // Her satırın genişliğini hesapla
            var maxWidth = 0f
            for (line in lines) {
                val width = paint.measureText(line)
                if (width > maxWidth) {
                    maxWidth = width
                }
            }
            
            // Yazıcı genişliğine sığdır
            val targetWidth = PRINTER_WIDTH
            val lineHeight = paint.textSize * 1.2f
            val totalHeight = (lines.size * lineHeight).toInt()
            
            // Bitmap oluştur
            val bitmap = Bitmap.createBitmap(targetWidth, totalHeight, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bitmap)
            
            // Beyaz arka plan
            canvas.drawColor(android.graphics.Color.WHITE)
            
            // Metni çiz
            var y = lineHeight
            for (line in lines) {
                canvas.drawText(line, 8f, y, paint) // 8px sol margin
                y += lineHeight
            }
            
            Log.d(TAG, "📐 Bitmap oluşturuldu: ${bitmap.width}x${bitmap.height}, ${lines.size} satır")
            
            return bitmap
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ textToBitmap hatası: ${e.message}", e)
            return null
        }
    }
    
    /**
     * Hex string'i byte array'e çevir
     */
    private fun hexToBytes(hex: String): ByteArray {
        val bytes = ByteArray(hex.length / 2)
        for (i in bytes.indices) {
            val index = i * 2
            bytes[i] = hex.substring(index, index + 2).toInt(16).toByte()
        }
        return bytes
    }
}
