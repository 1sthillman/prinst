package com.mxw01.printpro.chatbot

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*
import java.io.File

class InnerTubeChatBotService : Service() {
    
    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var monitorJob: Job? = null
    
    private lateinit var cookieStore: CookieStore
    private lateinit var commandEngine: CommandEngine
    private var innerTubeClient: InnerTubeClient? = null
    
    private val seenMessageIds = mutableSetOf<String>()
    
    private var messageCount = 0
    private var responseCount = 0
    private var errorCount = 0
    
    private var botId: String = "default"
    private var botName: String = "Bot"
    
    companion object {
        const val TAG = "InnerTubeChatBot"
        const val ACTION_START = "com.mxw01.printpro.chatbot.START"
        const val ACTION_STOP = "com.mxw01.printpro.chatbot.STOP"
        const val NOTIFICATION_ID = 9002
        const val CHANNEL_ID = "chatbot_service"
    }
    
    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "=== Service oluşturuldu ===")
        
        cookieStore = CookieStore(File(filesDir, "yt_cookies.json"))
        
        createNotificationChannel()
    }
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                botId = intent.getStringExtra("botId") ?: "default"
                botName = intent.getStringExtra("botName") ?: "Bot"
                val cookieString = intent.getStringExtra("cookies") ?: ""
                
                Log.d(TAG, "=== Service başlatılıyor - Bot: $botName ($botId) ===")
                
                // Cookie'leri parse et ve kaydet
                if (cookieString.isNotBlank()) {
                    try {
                        val cookies = parseCookieString(cookieString)
                        cookieStore.save(cookies)
                        Log.d(TAG, "Cookie'ler kaydedildi")
                    } catch (e: Exception) {
                        Log.e(TAG, "Cookie parse hatası: ${e.message}")
                    }
                }
                
                // CommandEngine'i botId ile başlat
                commandEngine = CommandEngine(this, botId)
                
                startForeground(NOTIFICATION_ID, createNotification("$botName başlatılıyor..."))
                startMonitoring()
            }
            ACTION_STOP -> {
                Log.d(TAG, "=== Service durduruluyor ===")
                stopMonitoring()
                stopSelf()
            }
        }
        return START_STICKY
    }
    
    private fun startMonitoring() {
        if (monitorJob?.isActive == true) {
            Log.w(TAG, "Monitoring zaten aktif")
            return
        }
        
        monitorJob = serviceScope.launch {
            try {
                // Cookie'leri yükle
                val cookies = cookieStore.load()
                if (cookies == null || !cookies.isValid()) {
                    updateNotification("Cookie'ler gecersiz")
                    Log.e(TAG, "Cookie'ler bulunamadi veya gecersiz")
                    delay(5000)
                    stopSelf()
                    return@launch
                }
                
                // Video ID'yi al - botId'ye göre
                val prefs = getSharedPreferences("chatbot_prefs", Context.MODE_PRIVATE)
                val videoId = prefs.getString("video_id_$botId", "") ?: ""
                
                if (videoId.isBlank()) {
                    updateNotification("Video ID ayarlanmamis")
                    Log.e(TAG, "Video ID bulunamadi")
                    delay(5000)
                    stopSelf()
                    return@launch
                }
                
                // InnerTube client'ı başlat
                innerTubeClient = InnerTubeClient(cookies)
                innerTubeClient?.initialize()
                
                // Live chat continuation token'ı al
                val (_, continuation) = innerTubeClient?.getLiveChatContinuation(videoId) 
                    ?: Pair(null, null)
                
                if (continuation == null) {
                    updateNotification("Canli yayin bulunamadi")
                    Log.e(TAG, "Live chat continuation alinamadi")
                    delay(5000)
                    stopSelf()
                    return@launch
                }
                
                updateNotification("$botName aktif")
                Log.d(TAG, "Chat monitoring basladi - Bot: $botName")
                
                var currentContinuation = continuation
                
                // Ana polling döngüsü
                while (isActive) {
                    try {
                        val (messages, nextCont) = innerTubeClient?.fetchChatMessages(currentContinuation ?: "")
                            ?: Pair(emptyList(), null)
                        
                        // Yeni mesajları işle
                        val newMessages = messages.filter { it.id !in seenMessageIds }
                        newMessages.forEach { msg ->
                            seenMessageIds.add(msg.id)
                            
                            val prefix = when {
                                msg.isOwner -> "👑"
                                msg.isModerator -> "🛡️"
                                else -> "👤"
                            }
                            Log.d(TAG, "[$prefix${msg.authorName}]: ${msg.text}")
                            
                            // Komut işle
                            val handled = commandEngine.process(msg) { response ->
                                innerTubeClient?.sendMessage(videoId, response) ?: false
                            }
                            
                            if (handled) {
                                Log.d(TAG, "Komut işlendi: ${msg.text}")
                            }
                        }
                        
                        // Continuation token'ı güncelle
                        if (nextCont != null) {
                            currentContinuation = nextCont
                        }
                        
                        // Bellek temizliği
                        if (seenMessageIds.size > 5000) {
                            val toRemove = seenMessageIds.take(2500).toSet()
                            seenMessageIds.removeAll(toRemove)
                        }
                        
                        delay(3000L) // 3 saniyede bir poll
                        
                    } catch (e: Exception) {
                        Log.e(TAG, "Polling hatası: ${e.message}", e)
                        delay(15_000L) // Hata durumunda 15 saniye bekle
                    }
                }
                
            } catch (e: Exception) {
                Log.e(TAG, "Monitoring hatası: ${e.message}", e)
                updateNotification("❌ Hata: ${e.message}")
            }
        }
    }
    
    private fun stopMonitoring() {
        Log.d(TAG, "Monitoring durduruluyor...")
        
        monitorJob?.cancel()
        monitorJob = null
        innerTubeClient = null
        seenMessageIds.clear()
        
        Log.d(TAG, "İstatistikler - Mesaj: $messageCount, Yanıt: $responseCount, Hata: $errorCount")
        
        messageCount = 0
        responseCount = 0
        errorCount = 0
    }
    
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Chat Bot Servisi",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "YouTube chat bot arka plan servisi"
                setShowBadge(false)
                setSound(null, null)
            }
            
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }
    
    private fun createNotification(text: String): Notification {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        
        // Stop intent
        val stopIntent = Intent(this, InnerTubeChatBotService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this, 1, stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("$botName Chat Bot")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(pendingIntent)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Durdur",
                stopPendingIntent
            )
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }
    
    private fun updateNotification(text: String) {
        val notification = createNotification(text)
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, notification)
    }
    
    override fun onBind(intent: Intent?): IBinder? = null
    
    override fun onDestroy() {
        super.onDestroy()
        stopMonitoring()
        serviceScope.cancel()
        Log.d(TAG, "=== Service yok edildi ===")
    }
}
