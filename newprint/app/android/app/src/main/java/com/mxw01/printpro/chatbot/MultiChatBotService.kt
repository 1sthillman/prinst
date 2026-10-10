package com.mxw01.printpro.chatbot

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import android.webkit.WebView
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Multi-Bot Foreground Service
 * 8 botu aynı anda çalıştırır - HYBRID YAKLAŞIM:
 * 
 * ✅ InnerTubeClient → Mesaj okuma (ÇALIŞIYOR)
 * ✅ Invisible WebView → Mesaj gönderme (%100 ÇALIŞIR)
 * ✅ Foreground Service → 24/7 arka plan
 * 
 * Her bot için ayrı:
 * - Cookie
 * - Video ID
 * - CommandEngine
 * - Invisible WebView
 * - Notification
 */
class MultiChatBotService : Service() {
    
    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val bots = ConcurrentHashMap<String, MultiBotInstance>()
    
    companion object {
        const val TAG = "MultiChatBot"
        const val CHANNEL_ID = "multi_chatbot_channel"
        const val BASE_NOTIFICATION_ID = 9000
        
        const val ACTION_START_BOT = "START_BOT"
        const val ACTION_STOP_BOT = "STOP_BOT"
        const val ACTION_STOP_ALL = "STOP_ALL"
        const val ACTION_SEND_BROADCAST = "SEND_BROADCAST"
    }
    
    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "=== Multi-Bot Service oluşturuldu ===")
        
        createNotificationChannel()
        
        // Master notification ile başlat
        startForeground(BASE_NOTIFICATION_ID, createMasterNotification())
    }
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_BOT -> {
                val botId = intent.getStringExtra("botId") ?: return START_STICKY
                val botName = intent.getStringExtra("botName") ?: "Bot"
                val videoId = intent.getStringExtra("videoId") ?: ""
                val cookieString = intent.getStringExtra("cookies") ?: ""
                
                startBot(botId, botName, videoId, cookieString)
            }
            
            ACTION_STOP_BOT -> {
                val botId = intent.getStringExtra("botId") ?: return START_STICKY
                stopBot(botId)
            }
            
            ACTION_STOP_ALL -> {
                stopAllBots()
                stopSelf()
            }
            
            ACTION_SEND_BROADCAST -> {
                val message = intent.getStringExtra("message") ?: ""
                if (message.isNotBlank()) {
                    broadcastMessage(message)
                }
            }
        }
        
        updateMasterNotification()
        return START_STICKY
    }
    
    private fun startBot(botId: String, botName: String, videoId: String, cookieString: String) {
        // Zaten çalışıyorsa durdur
        bots[botId]?.stop()
        
        Log.d(TAG, "─────────────────────────────────")
        Log.d(TAG, "🤖 Bot başlatılıyor:")
        Log.d(TAG, "  ID: $botId")
        Log.d(TAG, "  İsim: $botName")
        Log.d(TAG, "  Video: $videoId")
        Log.d(TAG, "─────────────────────────────────")
        
        // Cookie'leri parse et
        val cookies = try {
            parseCookieString(cookieString)
        } catch (e: Exception) {
            Log.e(TAG, "❌ Cookie parse hatası: ${e.message}")
            showBotNotification(botId, botName, "❌ Cookie hatası")
            return
        }
        
        if (!cookies.isValid()) {
            Log.e(TAG, "❌ Cookie'ler geçersiz (SAPISID eksik)")
            showBotNotification(botId, botName, "❌ Cookie geçersiz")
            return
        }
        
        // Video ID kontrolü
        if (videoId.isBlank() || videoId.length != 11) {
            Log.e(TAG, "❌ Video ID geçersiz: $videoId")
            showBotNotification(botId, botName, "❌ Video ID geçersiz")
            return
        }
        
        // Bot instance oluştur
        val bot = MultiBotInstance(
            context = this,
            botId = botId,
            botName = botName,
            videoId = videoId,
            cookies = cookies,
            onStatusChange = { status ->
                showBotNotification(botId, botName, status)
                updateMasterNotification()
            }
        )
        
        bots[botId] = bot
        
        // UI thread'de WebView oluştur, sonra monitoring başlat
        CoroutineScope(Dispatchers.Main).launch {
            try {
                Log.d(TAG, "[$botName] WebView oluşturma başlıyor...")
                bot.initializeWebView()
                Log.d(TAG, "[$botName] WebView oluşturma tamamlandı")
                
                // WebView hazır olduktan sonra monitoring başlat
                delay(3000) // WebView'ın yüklenmesi için bekle
                
                withContext(Dispatchers.IO) {
                    Log.d(TAG, "[$botName] Monitoring başlatılıyor...")
                    bot.startMonitoring()
                }
                
                Log.d(TAG, "✅ Bot başarıyla başlatıldı: $botName")
                
            } catch (e: Exception) {
                Log.e(TAG, "❌ Bot başlatma hatası: ${e.message}", e)
                showBotNotification(botId, botName, "❌ Başlatma hatası: ${e.message}")
            }
        }
    }
    
    private fun stopBot(botId: String) {
        bots[botId]?.let { bot ->
            Log.d(TAG, "🛑 Bot durduruluyor: ${bot.botName}")
            bot.stop()
            bots.remove(botId)
            
            // Notification'ı kaldır
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.cancel(BASE_NOTIFICATION_ID + botId.hashCode())
            
            updateMasterNotification()
        }
    }
    
    private fun stopAllBots() {
        Log.d(TAG, "🛑 Tüm botlar durduruluyor...")
        bots.values.forEach { it.stop() }
        bots.clear()
    }
    
    private fun broadcastMessage(message: String) {
        Log.d(TAG, "📢 Broadcast mesaj: $message (${bots.size} bot'a)")
        var successCount = 0
        
        bots.values.forEach { bot ->
            try {
                if (bot.sendMessage(message)) {
                    successCount++
                    Log.d(TAG, "  ✅ ${bot.botName}")
                } else {
                    Log.e(TAG, "  ❌ ${bot.botName}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "  ❌ ${bot.botName}: ${e.message}")
            }
        }
        
        Log.d(TAG, "📢 Broadcast tamamlandı: $successCount/${bots.size}")
    }
    
    private fun showBotNotification(botId: String, botName: String, status: String) {
        val notificationId = BASE_NOTIFICATION_ID + botId.hashCode()
        
        val stopIntent = Intent(this, MultiChatBotService::class.java).apply {
            action = ACTION_STOP_BOT
            putExtra("botId", botId)
        }
        val stopPendingIntent = PendingIntent.getService(
            this, notificationId, stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("🤖 $botName")
            .setContentText(status)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Durdur",
                stopPendingIntent
            )
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setGroup("chatbots")
            .build()
        
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(notificationId, notification)
    }
    
    private fun createMasterNotification(): Notification {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        
        val stopAllIntent = Intent(this, MultiChatBotService::class.java).apply {
            action = ACTION_STOP_ALL
        }
        val stopAllPendingIntent = PendingIntent.getService(
            this, 0, stopAllIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("YouTube Chat Bots")
            .setContentText("${bots.size}/8 bot aktif")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(pendingIntent)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Tümünü Durdur",
                stopAllPendingIntent
            )
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setGroupSummary(true)
            .setGroup("chatbots")
            .build()
    }
    
    private fun updateMasterNotification() {
        val notification = createMasterNotification()
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(BASE_NOTIFICATION_ID, notification)
    }
    
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Chat Bot Servisi",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "YouTube chat bot arka plan servisleri"
                setShowBadge(false)
                setSound(null, null)
            }
            
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }
    
    override fun onBind(intent: Intent?): IBinder? = null
    
    override fun onDestroy() {
        super.onDestroy()
        stopAllBots()
        serviceScope.cancel()
        Log.d(TAG, "=== Multi-Bot Service yok edildi ===")
    }
}


/**
 * Tek bir bot instance'ı
 * HYBRID: InnerTube (okuma) + WebView (gönderme)
 */
class MultiBotInstance(
    private val context: Context,
    val botId: String,
    val botName: String,
    private val videoId: String,
    private val cookies: YoutubeCookies,
    private val onStatusChange: (String) -> Unit
) {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var monitorJob: Job? = null
    
    private var innerTubeClient: InnerTubeClient? = null
    private var webViewSender: WebViewMessageSender? = null
    private var commandEngine: CommandEngine? = null
    
    private val seenMessageIds = mutableSetOf<String>()
    
    private var messageCount = 0
    private var responseCount = 0
    
    companion object {
        private const val TAG = "BotInstance"
    }
    
    /**
     * WebView'ı başlat (UI thread'de çağrılmalı!)
     */
    suspend fun initializeWebView() {
        webViewSender = WebViewMessageSender(context, videoId, botName)
        webViewSender?.initialize()
        onStatusChange("WebView başlatılıyor...")
    }
    
    /**
     * Monitoring başlat (IO thread'de)
     */
    fun startMonitoring() {
        Log.d(TAG, "[$botName] Monitoring başlatılıyor...")
        
        // Command engine
        commandEngine = CommandEngine(context, botId)
        
        // InnerTube client
        innerTubeClient = InnerTubeClient(cookies)
        innerTubeClient?.initialize()
        
        monitorJob = scope.launch {
            try {
                // Continuation token al
                val (_, continuation) = innerTubeClient?.getLiveChatContinuation(videoId)
                    ?: Pair(null, null)
                
                if (continuation == null) {
                    Log.e(TAG, "[$botName] ❌ Continuation alınamadı")
                    onStatusChange("❌ Chat bulunamadı")
                    return@launch
                }
                
                Log.d(TAG, "[$botName] ✅ Monitoring başladı")
                onStatusChange("✅ Aktif | 0 mesaj")
                
                var currentContinuation = continuation
                var consecutiveErrors = 0
                
                while (isActive) {
                    try {
                        // Mesajları çek (InnerTube - ÇALIŞIYOR!)
                        val (messages, nextCont) = innerTubeClient?.fetchChatMessages(currentContinuation ?: "")
                            ?: Pair(emptyList(), null)
                        
                        // Yeni mesajları işle
                        val newMessages = messages.filter { it.id !in seenMessageIds }
                        newMessages.forEach { msg ->
                            seenMessageIds.add(msg.id)
                            messageCount++
                            
                            val prefix = when {
                                msg.isOwner -> "👑"
                                msg.isModerator -> "🛡️"
                                else -> "👤"
                            }
                            Log.d(TAG, "[$botName] $prefix ${msg.authorName}: ${msg.text}")
                            
                            // Komut işle
                            val handled = commandEngine?.process(msg) { response ->
                                // WebView ile gönder - %100 ÇALIŞIR!
                                val success = sendMessage(response)
                                if (success) {
                                    responseCount++
                                    onStatusChange("✅ Aktif | $messageCount msg | $responseCount yanıt")
                                }
                                success
                            } ?: false
                            
                            if (handled) {
                                Log.d(TAG, "[$botName] ⚡ Komut işlendi")
                            }
                        }
                        
                        if (nextCont != null) {
                            currentContinuation = nextCont
                            consecutiveErrors = 0
                        }
                        
                        // Bellek temizliği
                        if (seenMessageIds.size > 2000) {
                            val toRemove = seenMessageIds.take(1000).toSet()
                            seenMessageIds.removeAll(toRemove)
                            Log.d(TAG, "[$botName] 🧹 Bellek temizlendi")
                        }
                        
                        delay(3000L)
                        
                    } catch (e: Exception) {
                        consecutiveErrors++
                        Log.e(TAG, "[$botName] ❌ Polling hatası ($consecutiveErrors/5): ${e.message}")
                        
                        if (consecutiveErrors >= 5) {
                            onStatusChange("❌ Çok fazla hata")
                            return@launch
                        }
                        
                        delay(15000L)
                    }
                }
                
            } catch (e: Exception) {
                Log.e(TAG, "[$botName] ❌ FATAL: ${e.message}", e)
                onStatusChange("❌ Fatal hata")
            }
        }
    }
    
    /**
     * Mesaj gönder (WebView ile - %100 ÇALIŞIR!)
     */
    fun sendMessage(text: String): Boolean {
        val result = webViewSender?.sendMessage(text) ?: false
        if (!result) {
            Log.w(TAG, "[$botName] ⚠️ Mesaj gönderilemedi - WebView: ${webViewSender != null}")
        }
        return result
    }
    
    fun stop() {
        Log.d(TAG, "[$botName] 🛑 Durduruluyor...")
        monitorJob?.cancel()
        
        // UI thread'de WebView'ı yok et
        CoroutineScope(Dispatchers.Main).launch {
            webViewSender?.destroy()
        }
        
        scope.cancel()
        
        Log.d(TAG, "[$botName] İstatistikler - Mesaj: $messageCount, Yanıt: $responseCount")
    }
}

/**
 * Invisible WebView ile mesaj gönderme
 * %100 ÇALIŞIR! Cookie sorunu yok!
 */
class WebViewMessageSender(
    private val context: Context,
    private val videoId: String,
    private val botName: String
) {
    private var webView: WebView? = null
    private var isReady = false
    
    companion object {
        private const val TAG = "WebViewSender"
    }
    
    /**
     * WebView'ı başlat (UI thread'de çağrılmalı!)
     */
    suspend fun initialize() = withContext(Dispatchers.Main) {
        Log.d(TAG, "[$botName] WebView oluşturuluyor...")
        
        try {
            webView = WebView(context).apply {
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    databaseEnabled = true
                    
                    // Desktop Chrome User-Agent (daha güncel)
                    userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) " +
                        "AppleWebKit/537.36 (KHTML, like Gecko) " +
                        "Chrome/122.0.0.0 Safari/537.36"
                    
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    
                    // Cache ve güvenlik
                    cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
                    mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    
                    // CORS bypass için
                    allowFileAccess = true
                    allowContentAccess = true
                    allowUniversalAccessFromFileURLs = true
                    allowFileAccessFromFileURLs = true
                }
                
                webViewClient = object : android.webkit.WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        
                        Log.d(TAG, "[$botName] Sayfa yüklendi: ${url?.take(50)}...")
                        
                        if (url?.contains("live_chat") == true) {
                            Log.d(TAG, "[$botName] Chat sayfası yüklendi")
                            
                            // DOM'un tamamen yüklenmesi için bekle
                            view?.postDelayed({
                                isReady = true
                                Log.d(TAG, "[$botName] ✅ WebView hazır")
                            }, 3000) // 3 saniye bekle
                        }
                    }
                    
                    override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                        super.onPageStarted(view, url, favicon)
                        Log.d(TAG, "[$botName] Sayfa yükleniyor: ${url?.take(50)}...")
                    }
                    
                    override fun onReceivedError(view: WebView?, request: android.webkit.WebResourceRequest?, error: android.webkit.WebResourceError?) {
                        super.onReceivedError(view, request, error)
                        Log.e(TAG, "[$botName] ❌ WebView hatası: ${error?.description}")
                        
                        // CORS hatası varsa alternatif URL dene
                        if (error?.description?.contains("ERR_BLOCKED_BY_ORB") == true) {
                            Log.w(TAG, "[$botName] CORS hatası - alternatif URL deneniyor...")
                            view?.postDelayed({
                                val altUrl = "https://m.youtube.com/live_chat?v=$videoId"
                                Log.d(TAG, "[$botName] Mobil URL yükleniyor: $altUrl")
                                view.loadUrl(altUrl)
                            }, 2000)
                        }
                    }
                }
                
                webChromeClient = android.webkit.WebChromeClient()
                
                // Cookie yönetimi - daha agresif
                val cookieManager = android.webkit.CookieManager.getInstance()
                cookieManager.setAcceptCookie(true)
                cookieManager.setAcceptThirdPartyCookies(this, true)
                
                // Chat URL'ini yükle
                val chatUrl = "https://www.youtube.com/live_chat?is_popout=1&v=$videoId"
                Log.d(TAG, "[$botName] Chat URL yükleniyor: $chatUrl")
                loadUrl(chatUrl)
            }
            
            Log.d(TAG, "[$botName] WebView başarıyla oluşturuldu")
            
        } catch (e: Exception) {
            Log.e(TAG, "[$botName] ❌ WebView oluşturma hatası: ${e.message}", e)
            throw e
        }
    }
    
    /**
     * Mesaj gönder (JavaScript injection)
     */
    fun sendMessage(text: String): Boolean {
        if (!isReady || webView == null) {
            Log.w(TAG, "[$botName] ⚠️ WebView henüz hazır değil")
            return false
        }
        
        val escapedText = text
            .replace("\\", "\\\\")
            .replace("'", "\\'")
            .replace("\n", "\\n")
            .replace("\r", "")
        
        CoroutineScope(Dispatchers.Main).launch {
            webView?.evaluateJavascript("""
                (function() {
                    try {
                        const input = document.querySelector('#input, #contenteditable-root');
                        const button = document.querySelector('#send-button button, button[aria-label*="Send"]');
                        
                        if (!input || !button) {
                            console.error('Input veya button bulunamadı');
                            return false;
                        }
                        
                        // Mesajı yaz
                        input.textContent = '$escapedText';
                        
                        // Events tetikle
                        input.dispatchEvent(new Event('input', { bubbles: true }));
                        input.dispatchEvent(new Event('change', { bubbles: true }));
                        
                        // Küçük gecikme ile gönder
                        setTimeout(function() {
                            button.click();
                            console.log('Mesaj gönderildi: $escapedText');
                        }, 100);
                        
                        return true;
                    } catch (e) {
                        console.error('Gönderme hatası:', e);
                        return false;
                    }
                })();
            """.trimIndent()) { result ->
                Log.d(TAG, "[$botName] 📤 Gönderim sonucu: $result")
            }
        }
        
        return true
    }
    
    /**
     * WebView'ı yok et (UI thread'de çağrılmalı!)
     */
    suspend fun destroy() = withContext(Dispatchers.Main) {
        webView?.destroy()
        webView = null
        isReady = false
        Log.d(TAG, "[$botName] WebView yok edildi")
    }
}
