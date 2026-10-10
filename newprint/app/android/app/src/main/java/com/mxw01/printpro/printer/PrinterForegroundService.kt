package com.mxw01.printpro.printer

import android.app.*
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.*
import android.util.Log
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

class PrinterForegroundService : Service() {

    companion object {
        private const val TAG = "PrinterFGService"
        private const val CHANNEL_ID       = "printer_service_channel"
        private const val CHANNEL_NAME     = "Yazıcı Servisi"
        private const val NOTIFICATION_ID  = 1001
        private val BT_SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
        private const val RECONNECT_DELAY_MS = 10_000L

        const val ACTION_START   = "com.mxw01.printpro.printer.START"
        const val ACTION_STOP    = "com.mxw01.printpro.printer.STOP"
        const val EXTRA_BT_ADDRESS = "bt_device_address"
        const val EXTRA_WATCH_DIR  = "watch_directory"
        const val BROADCAST_STATUS = "com.mxw01.printpro.printer.STATUS"
        const val EXTRA_STATUS_MSG = "status_message"
    }

    private var bluetoothAddress: String = ""
    private var watchDirectory: String   = "/storage/emulated/0/PrintQueue"
    private var btSocket: BluetoothSocket? = null
    private var btOutputStream: OutputStream? = null
    private var fileObserver: PrintQueueObserver? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var reconnectJob: Job? = null

    @Volatile private var isConnected = false
    @Volatile private var isRunning   = false

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "Servis oluşturuldu")
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                bluetoothAddress = intent.getStringExtra(EXTRA_BT_ADDRESS) ?: ""
                watchDirectory   = intent.getStringExtra(EXTRA_WATCH_DIR) ?: watchDirectory

                if (bluetoothAddress.isBlank()) {
                    Log.e(TAG, "Bluetooth adresi boş — servis başlatılamaz")
                    broadcastStatus("HATA: Bluetooth adresi gerekli")
                    stopSelf()
                    return START_NOT_STICKY
                }

                startForeground(NOTIFICATION_ID, buildNotification("Başlatılıyor…"))
                isRunning = true
                startBluetooth()
                startFileObserver()
                Log.d(TAG, "Servis başlatıldı | BT: $bluetoothAddress | Dizin: $watchDirectory")
            }
            ACTION_STOP -> {
                Log.d(TAG, "Durdurma komutu alındı")
                stopEverything()
            }
            else -> {
                if (isRunning) startBluetooth()
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        Log.d(TAG, "Servis yok ediliyor")
        stopEverything()
        super.onDestroy()
    }

    private fun startBluetooth() {
        reconnectJob?.cancel()
        reconnectJob = serviceScope.launch {
            while (isRunning) {
                if (!isConnected) {
                    Log.d(TAG, "Bluetooth bağlantısı deneniyor: $bluetoothAddress")
                    updateNotification("Bağlanıyor…")
                    broadcastStatus("CONNECTING")

                    val success = connectBluetooth()

                    if (success) {
                        Log.d(TAG, "Bluetooth bağlandı ✓")
                        isConnected = true
                        updateNotification("Yazıcı Aktif – Bağlı ✓")
                        broadcastStatus("CONNECTED")
                    } else {
                        Log.w(TAG, "Bağlantı başarısız, ${RECONNECT_DELAY_MS / 1000}sn sonra tekrar deneniyor")
                        updateNotification("Bağlantı kesildi – Yeniden denenecek")
                        broadcastStatus("DISCONNECTED")
                        delay(RECONNECT_DELAY_MS)
                    }
                } else {
                    delay(2_000L)
                }
            }
        }
    }

    private fun connectBluetooth(): Boolean {
        return try {
            val adapter = BluetoothAdapter.getDefaultAdapter()
                ?: run { Log.e(TAG, "Bluetooth desteklenmiyor"); return false }

            if (!adapter.isEnabled) {
                Log.e(TAG, "Bluetooth kapalı")
                return false
            }

            val device: BluetoothDevice = adapter.getRemoteDevice(bluetoothAddress)
            if (adapter.isDiscovering) adapter.cancelDiscovery()
            closeBtSocket()

            val socket = device.createRfcommSocketToServiceRecord(BT_SPP_UUID)
            socket.connect()

            btSocket       = socket
            btOutputStream = socket.outputStream
            true
        } catch (e: IOException) {
            Log.e(TAG, "Bluetooth bağlantı hatası: ${e.message}")
            closeBtSocket()
            false
        } catch (e: SecurityException) {
            Log.e(TAG, "Bluetooth izin hatası: ${e.message}")
            false
        }
    }

    fun sendToPrinter(data: ByteArray) {
        if (!isConnected || btOutputStream == null) {
            Log.w(TAG, "Yazıcı bağlı değil, veri gönderilemedi")
            return
        }
        serviceScope.launch {
            try {
                btOutputStream?.write(data)
                btOutputStream?.flush()
                Log.d(TAG, "Veri gönderildi: ${data.size} byte")
            } catch (e: IOException) {
                Log.e(TAG, "Yazma hatası — bağlantı kesildi: ${e.message}")
                isConnected = false
                closeBtSocket()
            }
        }
    }

    private fun closeBtSocket() {
        try { btOutputStream?.close() } catch (_: Exception) {}
        try { btSocket?.close()       } catch (_: Exception) {}
        btSocket       = null
        btOutputStream = null
    }

    private fun startFileObserver() {
        val dir = java.io.File(watchDirectory)
        if (!dir.exists()) {
            dir.mkdirs()
            Log.d(TAG, "Dizin oluşturuldu: $watchDirectory")
        }

        fileObserver = PrintQueueObserver(watchDirectory) { filePath ->
            Log.d(TAG, "Yeni dosya algılandı: $filePath")
            serviceScope.launch {
                handleNewFile(filePath)
            }
        }
        fileObserver?.startWatching()
        Log.d(TAG, "FileObserver başlatıldı: $watchDirectory")
    }

    private suspend fun handleNewFile(filePath: String) {
        delay(500)

        val file = java.io.File(filePath)
        if (!file.exists() || !file.isFile) {
            Log.w(TAG, "Dosya bulunamadı: $filePath")
            return
        }

        val ext = file.extension.lowercase()
        if (ext !in listOf("jpg", "jpeg", "png")) {
            Log.d(TAG, "Desteklenmeyen dosya tipi: $ext — atlanıyor")
            return
        }

        var waited = 0
        while (!isConnected && waited < 30) {
            Log.d(TAG, "Yazıcı bekleniyor ($waited/30)…")
            delay(1_000)
            waited++
        }

        if (!isConnected) {
            Log.e(TAG, "Yazıcı bağlanamadı, dosya atlandı: $filePath")
            broadcastStatus("PRINT_FAILED:$filePath")
            return
        }

        try {
            Log.d(TAG, "Yazdırılıyor: $filePath")
            broadcastStatus("PRINTING:${file.name}")
            updateNotification("Yazdırılıyor: ${file.name}")

            val imageData = file.readBytes()
            val escPosData = ImageConverter.toBitmapEscPos(imageData, ext)
            sendToPrinter(escPosData)

            file.delete()
            Log.d(TAG, "Yazdırma tamamlandı, dosya silindi: $filePath")
            
            // Başarı sesi çal
            playNotificationSound()
            
            broadcastStatus("PRINT_SUCCESS:${file.name}")
            updateNotification("Yazıcı Aktif – Bağlı ✓")

        } catch (e: Exception) {
            Log.e(TAG, "Yazdırma hatası: ${e.message}")
            broadcastStatus("PRINT_FAILED:${file.name}")
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description    = "Yazıcı arka plan servisi bildirimi"
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                // Ses ve titreşimi kapat (sadece başarı sesi çalacak)
                setSound(null, null)
                enableVibration(false)
            }
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }
    
    /**
     * Yazdırma başarılı olduğunda bildirim sesi çalar
     */
    private fun playNotificationSound() {
        try {
            val notification = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val ringtone = RingtoneManager.getRingtone(applicationContext, notification)
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ringtone.volume = 0.7f // %70 ses seviyesi
            }
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                val audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                ringtone.audioAttributes = audioAttributes
            }
            
            ringtone.play()
            
            Log.d(TAG, "✅ Bildirim sesi çalındı")
        } catch (e: Exception) {
            Log.e(TAG, "Bildirim sesi çalınamadı: ${e.message}")
        }
    }

    private fun buildNotification(statusText: String): Notification {
        val openAppIntent = packageManager
            .getLaunchIntentForPackage(packageName)
            ?.let { PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE) }

        val stopIntent = Intent(this, PrinterForegroundService::class.java)
            .apply { action = ACTION_STOP }
        val stopPending = PendingIntent.getService(
            this, 0, stopIntent, PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("🖨️ Yazıcı Servisi")
            .setContentText(statusText)
            .setSmallIcon(android.R.drawable.ic_menu_send)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(android.R.drawable.ic_media_pause, "Durdur", stopPending)
            .build()
    }

    private fun updateNotification(statusText: String) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildNotification(statusText))
    }

    private fun broadcastStatus(status: String) {
        val intent = Intent(BROADCAST_STATUS).apply {
            putExtra(EXTRA_STATUS_MSG, status)
        }
        sendBroadcast(intent)
    }

    private fun stopEverything() {
        isRunning   = false
        isConnected = false
        reconnectJob?.cancel()
        fileObserver?.stopWatching()
        closeBtSocket()
        serviceScope.cancel()
        broadcastStatus("STOPPED")
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }
}
