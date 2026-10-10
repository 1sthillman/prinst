package com.mxw01.printpro.printer

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.util.UUID

/**
 * NATIVE PRINT ENGINE
 * 
 * MXW01 Bluetooth termal yazıcı için native yazdırma motoru
 * - Bluetooth bağlantı yönetimi
 * - ESC/POS komutları
 * - Görsel işleme ve dithering
 * - Satır satır yazdırma
 */
class NativePrintEngine {
    
    companion object {
        private const val TAG = "NativePrintEngine"
        
        // MXW01 Bluetooth UUID
        private val SPP_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
        
        // ESC/POS Komutları
        private val CMD_INIT = byteArrayOf(0x1B, 0x40) // Initialize
        private val CMD_FEED = byteArrayOf(0x1B, 0x4A, 0x40) // Feed paper
        
        // Yazıcı genişliği (piksel)
        const val PRINTER_WIDTH = 384 // 58mm = 384 piksel
    }
    
    private var bluetoothAdapter: BluetoothAdapter? = null
    private var bluetoothSocket: BluetoothSocket? = null
    private var outputStream: OutputStream? = null
    private var connectedDeviceAddress: String? = null
    
    /**
     * Bluetooth adaptörünü başlat
     */
    fun initialize(): Boolean {
        return try {
            bluetoothAdapter = BluetoothAdapter.getDefaultAdapter()
            bluetoothAdapter != null
        } catch (e: Exception) {
            Log.e(TAG, "Bluetooth adaptör başlatma hatası: ${e.message}")
            false
        }
    }
    
    /**
     * Yazıcıya bağlan - GÜÇLENDİRİLMİŞ V2
     */
    suspend fun connect(deviceAddress: String): Boolean = withContext(Dispatchers.IO) {
        try {
            Log.d(TAG, "🔌 Bağlanılıyor: $deviceAddress")
            
            // Zaten bağlıysa ve aynı cihazsa, tekrar bağlanma
            if (isConnected() && connectedDeviceAddress == deviceAddress) {
                Log.d(TAG, "✅ Zaten bağlı")
                return@withContext true
            }
            
            // Önceki bağlantıyı kapat
            disconnect()
            
            val adapter = bluetoothAdapter ?: run {
                Log.e(TAG, "❌ Bluetooth adaptör yok")
                return@withContext false
            }
            
            // Bluetooth açık mı kontrol et
            if (!adapter.isEnabled) {
                Log.e(TAG, "❌ Bluetooth kapalı")
                return@withContext false
            }
            
            val device: BluetoothDevice = try {
                adapter.getRemoteDevice(deviceAddress)
            } catch (e: Exception) {
                Log.e(TAG, "❌ Geçersiz cihaz adresi: $deviceAddress", e)
                return@withContext false
            }
            
            Log.d(TAG, "📱 Cihaz bulundu: ${device.name ?: "Bilinmeyen"}")
            
            // Discovery'yi durdur (bağlantı için gerekli)
            if (adapter.isDiscovering) {
                adapter.cancelDiscovery()
                delay(1000) // Discovery'nin tamamen durması için bekle
                Log.d(TAG, "🔍 Discovery durduruldu")
            }
            
            // ✅ BONDED (PAIRED) CİHAZ KONTROLÜ
            val bondState = device.bondState
            Log.d(TAG, "🔗 Bond durumu: ${when(bondState) {
                BluetoothDevice.BOND_BONDED -> "PAIRED"
                BluetoothDevice.BOND_BONDING -> "PAIRING"
                BluetoothDevice.BOND_NONE -> "NOT PAIRED"
                else -> "UNKNOWN"
            }}")
            
            if (bondState != BluetoothDevice.BOND_BONDED) {
                Log.w(TAG, "⚠️ Cihaz paired değil! Önce telefon ayarlarından pair yapın.")
                // Yine de dene
            }
            
            // Socket oluştur - 4 farklı yöntem dene
            var socket: BluetoothSocket? = null
            var lastError: Exception? = null
            
            // Yöntem 1: Normal RFCOMM (Secure)
            try {
                Log.d(TAG, "🔧 Yöntem 1: Secure RFCOMM")
                socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
                socket.connect()
                Log.d(TAG, "✅ Yöntem 1 başarılı")
            } catch (e: Exception) {
                Log.w(TAG, "⚠️ Yöntem 1 başarısız: ${e.message}")
                lastError = e
                try { socket?.close() } catch (_: Exception) {}
                socket = null
                delay(500)
            }
            
            // Yöntem 2: Insecure RFCOMM
            if (socket == null) {
                try {
                    Log.d(TAG, "🔧 Yöntem 2: Insecure RFCOMM")
                    socket = device.createInsecureRfcommSocketToServiceRecord(SPP_UUID)
                    socket.connect()
                    Log.d(TAG, "✅ Yöntem 2 başarılı")
                } catch (e: Exception) {
                    Log.w(TAG, "⚠️ Yöntem 2 başarısız: ${e.message}")
                    lastError = e
                    try { socket?.close() } catch (_: Exception) {}
                    socket = null
                    delay(500)
                }
            }
            
            // Yöntem 3: Reflection ile port 1
            if (socket == null) {
                try {
                    Log.d(TAG, "🔧 Yöntem 3: Reflection (port 1)")
                    val method = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
                    socket = method.invoke(device, 1) as BluetoothSocket
                    socket.connect()
                    Log.d(TAG, "✅ Yöntem 3 başarılı")
                } catch (e: Exception) {
                    Log.w(TAG, "⚠️ Yöntem 3 başarısız: ${e.message}")
                    lastError = e
                    try { socket?.close() } catch (_: Exception) {}
                    socket = null
                    delay(500)
                }
            }
            
            // Yöntem 4: Reflection ile port 2
            if (socket == null) {
                try {
                    Log.d(TAG, "🔧 Yöntem 4: Reflection (port 2)")
                    val method = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
                    socket = method.invoke(device, 2) as BluetoothSocket
                    socket.connect()
                    Log.d(TAG, "✅ Yöntem 4 başarılı")
                } catch (e: Exception) {
                    Log.w(TAG, "⚠️ Yöntem 4 başarısız: ${e.message}")
                    lastError = e
                    try { socket?.close() } catch (_: Exception) {}
                    socket = null
                }
            }
            
            // Hiçbir yöntem çalışmadıysa hata
            if (socket == null) {
                Log.e(TAG, "❌ Tüm bağlantı yöntemleri başarısız")
                Log.e(TAG, "💡 ÖNERİ: Telefon ayarlarından yazıcıyı 'Unpair' yapıp tekrar 'Pair' yapın")
                throw lastError ?: Exception("Bağlantı kurulamadı")
            }
            
            bluetoothSocket = socket
            outputStream = socket.outputStream
            connectedDeviceAddress = deviceAddress
            
            // Yazıcıyı başlat
            sendCommand(CMD_INIT)
            delay(500)
            
            Log.d(TAG, "✅ Bağlantı başarılı")
            true
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ Bağlantı hatası: ${e.message}", e)
            disconnect()
            false
        }
    }
    
    /**
     * Bağlantıyı kes
     */
    fun disconnect() {
        try {
            outputStream?.close()
            bluetoothSocket?.close()
            outputStream = null
            bluetoothSocket = null
            connectedDeviceAddress = null
            Log.d(TAG, "🔌 Bağlantı kesildi")
        } catch (e: Exception) {
            Log.e(TAG, "Bağlantı kesme hatası: ${e.message}")
        }
    }
    
    /**
     * Bağlantı durumu
     */
    fun isConnected(): Boolean {
        return bluetoothSocket?.isConnected == true && outputStream != null
    }
    
    /**
     * Base64 görsel yazdır
     */
    suspend fun printImage(
        base64Image: String,
        intensity: Int = 112,
        rowDelayMs: Int = 0
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            if (!isConnected()) {
                Log.e(TAG, "❌ Yazıcı bağlı değil")
                return@withContext false
            }
            
            Log.d(TAG, "🖨️ Görsel yazdırılıyor...")
            Log.d(TAG, "📐 Intensity: $intensity, Row Delay: ${rowDelayMs}ms")
            
            // Base64'ü decode et
            val imageBytes = Base64.decode(base64Image, Base64.DEFAULT)
            val bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
            
            if (bitmap == null) {
                Log.e(TAG, "❌ Bitmap decode hatası")
                return@withContext false
            }
            
            Log.d(TAG, "📏 Bitmap boyutu: ${bitmap.width}x${bitmap.height}")
            
            // Bitmap'i yazıcı genişliğine ölçeklendir
            val scaledBitmap = if (bitmap.width != PRINTER_WIDTH) {
                val scale = PRINTER_WIDTH.toFloat() / bitmap.width
                val newHeight = (bitmap.height * scale).toInt()
                Bitmap.createScaledBitmap(bitmap, PRINTER_WIDTH, newHeight, true)
            } else {
                bitmap
            }
            
            // Bitmap'i siyah-beyaz yap ve yazdır
            val success = printBitmap(scaledBitmap, intensity, rowDelayMs)
            
            // Cleanup
            if (scaledBitmap != bitmap) {
                scaledBitmap.recycle()
            }
            bitmap.recycle()
            
            if (success) {
                // Kağıt ilerlet
                sendCommand(CMD_FEED)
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
     * Bitmap'i satır satır yazdır
     */
    private suspend fun printBitmap(
        bitmap: Bitmap,
        intensity: Int,
        rowDelayMs: Int
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val width = bitmap.width
            val height = bitmap.height
            
            Log.d(TAG, "📄 Yazdırılıyor: ${width}x${height}, ${height} satır")
            
            // Her satırı yazdır
            for (y in 0 until height) {
                val rowData = convertRowToBytes(bitmap, y, width, intensity)
                sendImageRow(rowData)
                
                // Satır gecikmesi
                if (rowDelayMs > 0) {
                    delay(rowDelayMs.toLong())
                }
                
                // Her 50 satırda bir log
                if ((y + 1) % 50 == 0) {
                    Log.d(TAG, "📊 İlerleme: ${y + 1}/$height satır")
                }
            }
            
            true
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ Bitmap yazdırma hatası: ${e.message}", e)
            false
        }
    }
    
    /**
     * Bitmap satırını byte array'e çevir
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
            
            // RGB'den gri tonlamaya
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            val gray = (r * 0.299 + g * 0.587 + b * 0.114).toInt()
            
            // Threshold ile siyah-beyaz
            // Intensity düşükse threshold yüksek (daha az siyah)
            val threshold = 255 - intensity
            val isBlack = gray < threshold
            
            if (isBlack) {
                val byteIndex = x / 8
                val bitIndex = 7 - (x % 8)
                rowData[byteIndex] = (rowData[byteIndex].toInt() or (1 shl bitIndex)).toByte()
            }
        }
        
        return rowData
    }
    
    /**
     * Görsel satırı gönder (MXW01 protokolü)
     */
    private fun sendImageRow(rowData: ByteArray) {
        val output = outputStream ?: return
        
        // MXW01 komut formatı: 0x1D 0x76 0x30 0x00 [width_low] [width_high] 0x01 0x00 [data]
        val width = rowData.size * 8
        val widthLow = (width and 0xFF).toByte()
        val widthHigh = ((width shr 8) and 0xFF).toByte()
        
        val command = byteArrayOf(
            0x1D.toByte(), 0x76, 0x30, 0x00,
            widthLow, widthHigh,
            0x01, 0x00
        )
        
        output.write(command)
        output.write(rowData)
        output.flush()
    }
    
    /**
     * Komut gönder
     */
    private fun sendCommand(command: ByteArray) {
        try {
            outputStream?.write(command)
            outputStream?.flush()
        } catch (e: Exception) {
            Log.e(TAG, "Komut gönderme hatası: ${e.message}")
        }
    }
    
    /**
     * Metin yazdır (pankart için)
     */
    suspend fun printText(text: String): Boolean = withContext(Dispatchers.IO) {
        try {
            if (!isConnected()) {
                Log.e(TAG, "❌ Yazıcı bağlı değil")
                return@withContext false
            }
            
            val textBytes = text.toByteArray(Charsets.UTF_8)
            outputStream?.write(textBytes)
            outputStream?.write(byteArrayOf(0x0A)) // Line feed
            outputStream?.flush()
            
            true
        } catch (e: Exception) {
            Log.e(TAG, "❌ Metin yazdırma hatası: ${e.message}", e)
            false
        }
    }
}
