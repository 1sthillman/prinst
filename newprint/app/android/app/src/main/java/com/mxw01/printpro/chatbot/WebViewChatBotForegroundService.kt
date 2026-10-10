package com.mxw01.printpro.chatbot

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.util.Log
import android.view.WindowManager
import android.webkit.*
import android.widget.FrameLayout
import androidx.core.app.NotificationCompat
import com.google.gson.JsonParser
import kotlinx.coroutines.*

/**
 * MULTI-BOT DESTEKLEYEN GÜÇLÜ VE STABİL ÇÖZÜM
 * 
 * WebView'ı Foreground Service içinde çalıştırır
 * - Activity kapatılsa bile çalışır
 * - Notification gösterir
 * - JavaScript ile mesaj gönderir (ÇALIŞAN YÖNTEM)
 * - Arka planda sürekli aktif
 * - ÇOKLU BOT DESTEĞİ: Her bot ayrı WebView, CommandEngine, scope ile çalışır
 */
class WebViewChatBotForegroundService : Service() {
    
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private lateinit var windowManager: WindowManager
    
    // Global receivers - tüm botlar için
    private var donationReceiver: android.content.BroadcastReceiver? = null
    private var broadcastReceiver: android.content.BroadcastReceiver? = null
    
    companion object {
        const val TAG = "WebViewChatBotService"
        const val ACTION_START = "com.mxw01.printpro.chatbot.WEBVIEW_START"
        const val ACTION_STOP = "com.mxw01.printpro.chatbot.WEBVIEW_STOP"
        const val NOTIFICATION_ID_BASE = 9000
        const val CHANNEL_ID = "webview_chatbot_service"
        const val EXTRA_BOT_ID = "bot_id"
        const val EXTRA_BOT_NAME = "bot_name"
        
        // Track running bot instances - HER BOT AYRI INSTANCE
        private val runningBots = mutableMapOf<String, BotInstance>()
    }
    
    data class BotInstance(
        val botId: String,
        val botName: String,
        val notificationId: Int,
        val webView: WebView,
        val webViewContainer: FrameLayout,
        val commandEngine: CommandEngine,
        val cookieManager: YouTubeCookieManager,
        val scope: CoroutineScope,
        val seenMessages: MutableSet<String>,
        val scheduledMessages: MutableList<ScheduledMessage>,
        val donationResponses: MutableList<DonationResponse>,
        var schedulerJob: Job?,
        var isMonitoring: Boolean = false,
        var messageCount: Int = 0,
        var responseCount: Int = 0
    )
    
    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "=== WebView Foreground Service oluşturuldu ===")
        
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        
        createNotificationChannel()
        registerDonationReceiver()
        registerBroadcastReceiver()
    }
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val botId = intent.getStringExtra(EXTRA_BOT_ID) ?: "default"
                val botName = intent.getStringExtra(EXTRA_BOT_NAME) ?: "Bot"
                
                Log.d(TAG, "=== Bot başlatma isteği: $botName (ID: $botId) ===")
                
                // Zaten çalışıyor mu kontrol et
                if (runningBots.containsKey(botId)) {
                    Log.d(TAG, "⚠️ Bot zaten çalışıyor: $botName")
                    return START_STICKY
                }
                
                // İlk bot ise foreground başlat - HEMEN!
                if (runningBots.isEmpty()) {
                    val notificationId = NOTIFICATION_ID_BASE + botId.hashCode() % 1000
                    try {
                        startForeground(notificationId, createNotification(botId, botName, "$botName başlatılıyor..."))
                        Log.d(TAG, "✓ Foreground service başlatıldı - Notification ID: $notificationId")
                    } catch (e: Exception) {
                        Log.e(TAG, "❌ Foreground service başlatma hatası: ${e.message}", e)
                    }
                }
                
                // Yeni bot instance oluştur
                startBotInstance(botId, botName)
            }
            ACTION_STOP -> {
                val botId = intent.getStringExtra(EXTRA_BOT_ID)
                if (botId != null) {
                    Log.d(TAG, "=== Bot durdurma isteği: $botId ===")
                    stopBotInstance(botId)
                } else {
                    // Tüm botları durdur
                    Log.d(TAG, "=== Tüm botlar durduruluyor ===")
                    runningBots.keys.toList().forEach { id ->
                        stopBotInstance(id)
                    }
                }
                
                // Hiç bot kalmadıysa service'i durdur
                if (runningBots.isEmpty()) {
                    Log.d(TAG, "Tüm botlar durduruldu, service kapatılıyor")
                    stopForeground(true)
                    stopSelf()
                }
            }
        }
        return START_STICKY
    }
    
    private fun startBotInstance(botId: String, botName: String) {
        serviceScope.launch {
            try {
                val notificationId = NOTIFICATION_ID_BASE + botId.hashCode() % 1000
                
                Log.d(TAG, "✓ Bot instance oluşturuluyor: $botName (Notification ID: $notificationId)")
                
                // Bot-specific components
                val commandEngine = CommandEngine(this@WebViewChatBotForegroundService, botId)
                val cookieManager = YouTubeCookieManager(this@WebViewChatBotForegroundService)
                val botScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
                val seenMessages = mutableSetOf<String>()
                val scheduledMessages = mutableListOf<ScheduledMessage>()
                val donationResponses = mutableListOf<DonationResponse>()
                
                // Load bot data
                loadScheduledMessages(botId, scheduledMessages)
                loadDonationResponses(botId, donationResponses)
                
                // Video ID al
                val prefs = getSharedPreferences("chatbot_prefs_$botId", Context.MODE_PRIVATE)
                var videoId = prefs.getString("video_id", "") ?: ""
                
                if (videoId.isBlank()) {
                    updateNotification(botId, botName, "❌ Video ID ayarlanmamış - Giriş Yap butonuna tıklayın")
                    Log.e(TAG, "❌ Video ID bulunamadı - Bot: $botName")
                    
                    // Notification'ı göster ama devam et (kullanıcı daha sonra girebilir)
                    // Service'i durdurma, sadece uyar
                    return@launch
                }
                
                if (videoId.startsWith("CHANNEL:")) {
                    updateNotification(botId, botName, "❌ Kanal linki desteklenmiyor")
                    Log.e(TAG, "❌ Kanal linki desteklenmiyor - Bot: $botName")
                    return@launch
                }
                
                Log.d(TAG, "✓ Video ID: $videoId - Bot: $botName")
                
                // WebView oluştur
                val (webView, webViewContainer) = createWebView(botId, botName, videoId, commandEngine, cookieManager, botScope, seenMessages, scheduledMessages, donationResponses, notificationId)
                
                // Bot instance kaydet
                val botInstance = BotInstance(
                    botId = botId,
                    botName = botName,
                    notificationId = notificationId,
                    webView = webView,
                    webViewContainer = webViewContainer,
                    commandEngine = commandEngine,
                    cookieManager = cookieManager,
                    scope = botScope,
                    seenMessages = seenMessages,
                    scheduledMessages = scheduledMessages,
                    donationResponses = donationResponses,
                    schedulerJob = null
                )
                
                runningBots[botId] = botInstance
                
                // Çalışan bot sayısını kaydet
                updateRunningBotCount()
                
                Log.d(TAG, "✅ Bot başlatıldı: $botName | Toplam bot: ${runningBots.size}")
                updateNotification(botId, botName, "✓ Bot aktif | 0 mesaj")
                
            } catch (e: Exception) {
                Log.e(TAG, "❌ Bot başlatma hatası: $botName - ${e.message}", e)
                
                // Hata notification'ı göster
                val notificationId = NOTIFICATION_ID_BASE + botId.hashCode() % 1000
                val notification = createNotification(botId, botName, "❌ Hata: ${e.message}")
                val manager = getSystemService(NotificationManager::class.java)
                manager.notify(notificationId, notification)
            }
        }
    }
    
    private fun stopBotInstance(botId: String) {
        val bot = runningBots[botId] ?: return
        
        try {
            Log.d(TAG, "Bot durduruluyor: ${bot.botName}")
            
            bot.isMonitoring = false
            bot.schedulerJob?.cancel()
            bot.webView.destroy()
            windowManager.removeView(bot.webViewContainer)
            bot.scope.cancel()
            
            runningBots.remove(botId)
            
            // Çalışan bot sayısını güncelle
            updateRunningBotCount()
            
            // Notification'ı kaldır
            val manager = getSystemService(NotificationManager::class.java)
            manager.cancel(bot.notificationId)
            
            Log.d(TAG, "✓ Bot durduruldu: ${bot.botName} | Kalan bot: ${runningBots.size}")
            Log.d(TAG, "İstatistikler - Mesaj: ${bot.messageCount}, Yanıt: ${bot.responseCount}")
            
        } catch (e: Exception) {
            Log.e(TAG, "Bot durdurma hatası: ${e.message}")
        }
    }
    
    @android.annotation.SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(
        botId: String,
        botName: String,
        videoId: String,
        commandEngine: CommandEngine,
        cookieManager: YouTubeCookieManager,
        botScope: CoroutineScope,
        seenMessages: MutableSet<String>,
        scheduledMessages: MutableList<ScheduledMessage>,
        donationResponses: MutableList<DonationResponse>,
        notificationId: Int
    ): Pair<WebView, FrameLayout> {
        // 1x1 piksel TAMAMEN GÖRÜNMEZ WebView - ekranın dışında
        val params = WindowManager.LayoutParams(
            1, 1, // Minimum boyut
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            x = -10000 - (botId.hashCode() % 1000) // Her bot farklı pozisyonda
            y = -10000 - (botId.hashCode() % 1000)
            alpha = 0.0f
        }
        
        val webViewContainer = FrameLayout(this).apply {
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
        }
        
        val webView = WebView(this).apply {
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                cacheMode = WebSettings.LOAD_DEFAULT
                mediaPlaybackRequiresUserGesture = false
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                setSupportZoom(false)
                builtInZoomControls = false
                loadWithOverviewMode = true
                useWideViewPort = true
            }
            
            setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
            
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    
                    cookieManager.extractFromWebView()
                    
                    if (url?.contains("/live_chat") == true && view != null) {
                        Log.d(TAG, "✓ Chat sayfası yüklendi - Bot: $botName")
                        updateNotification(botId, botName, "✓ Chat yüklendi, bot başlatılıyor...")
                        startChatMonitoring(botId, botName, view, commandEngine, botScope, scheduledMessages, notificationId)
                    }
                }
                
                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    Log.d(TAG, "Sayfa yükleniyor - Bot: $botName - URL: $url")
                }
                
                override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                    Log.e(TAG, "WebView hatası - Bot: $botName - ${error?.description}")
                }
            }
            
            webChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(message: ConsoleMessage?): Boolean {
                    message?.message()?.let { msg ->
                        if (msg.startsWith("[CHATBOT]")) {
                            handleChatBotMessage(botId, botName, msg, commandEngine, seenMessages, notificationId, this@apply)
                        }
                    }
                    return super.onConsoleMessage(message)
                }
            }
        }
        
        webViewContainer.addView(webView)
        
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                if (!android.provider.Settings.canDrawOverlays(this)) {
                    Log.e(TAG, "❌ SYSTEM_ALERT_WINDOW izni yok")
                    updateNotification(botId, botName, "❌ Overlay izni gerekli")
                    
                    val intent = Intent(
                        android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        android.net.Uri.parse("package:$packageName")
                    ).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    startActivity(intent)
                    
                    throw Exception("Overlay permission required")
                }
            }
            
            windowManager.addView(webViewContainer, params)
            Log.d(TAG, "✓ Görünmez WebView oluşturuldu - Bot: $botName")
            
            // YouTube live chat'i aç
            val url = "https://www.youtube.com/live_chat?is_popout=1&v=$videoId"
            webView.loadUrl(url)
            
        } catch (e: Exception) {
            Log.e(TAG, "WebView oluşturma hatası - Bot: $botName - ${e.message}", e)
            throw e
        }
        
        return Pair(webView, webViewContainer)
    }
    
    private fun startChatMonitoring(
        botId: String,
        botName: String,
        webView: WebView,
        commandEngine: CommandEngine,
        botScope: CoroutineScope,
        scheduledMessages: MutableList<ScheduledMessage>,
        notificationId: Int
    ) {
        val bot = runningBots[botId] ?: return
        if (bot.isMonitoring) {
            Log.w(TAG, "⚠️ Monitoring zaten aktif - Bot: $botName")
            return
        }
        bot.isMonitoring = true
        
        updateNotification(botId, botName, "🤖 Bot aktif! Komutlar dinleniyor...")
        
        // Zamanlanmış mesajları başlat
        startScheduledMessages(botId, botName, webView, scheduledMessages, botScope)
        
        // JavaScript injection - GELIŞTIRILMIŞ VE STABİL
        val script = """
            (function() {
                if (window.chatBotInitialized) {
                    console.log('[CHATBOT] Already initialized - Bot: $botName');
                    return;
                }
                window.chatBotInitialized = true;
                
                console.log('[CHATBOT] ═══════════════════════════════════');
                console.log('[CHATBOT] Monitoring started - Bot: $botName');
                console.log('[CHATBOT] ═══════════════════════════════════');
                
                let messageCount = 0;
                let lastMessageTime = 0;
                const seenMessages = new Set();
                
                const observer = new MutationObserver((mutations) => {
                    mutations.forEach((mutation) => {
                        mutation.addedNodes.forEach((node) => {
                            if (node.tagName === 'YT-LIVE-CHAT-TEXT-MESSAGE-RENDERER') {
                                try {
                                    const authorEl = node.querySelector('#author-name');
                                    const messageEl = node.querySelector('#message');
                                    
                                    if (!authorEl || !messageEl) return;
                                    
                                    const author = authorEl.textContent?.trim() || 'Unknown';
                                    const message = messageEl.textContent?.trim() || '';
                                    
                                    // Duplicate kontrolü
                                    const messageKey = author + ':' + message + ':' + Date.now();
                                    if (seenMessages.has(messageKey)) return;
                                    seenMessages.add(messageKey);
                                    
                                    // Bellek temizliği
                                    if (seenMessages.size > 500) {
                                        const toDelete = Array.from(seenMessages).slice(0, 250);
                                        toDelete.forEach(key => seenMessages.delete(key));
                                    }
                                    
                                    const isMod = node.querySelector('yt-live-chat-author-badge-renderer[type="moderator"]') !== null;
                                    const isOwner = node.querySelector('yt-live-chat-author-badge-renderer[type="owner"]') !== null;
                                    
                                    messageCount++;
                                    lastMessageTime = Date.now();
                                    
                                    const data = JSON.stringify({
                                        author: author,
                                        message: message,
                                        isMod: isMod,
                                        isOwner: isOwner,
                                        timestamp: lastMessageTime,
                                        count: messageCount
                                    });
                                    
                                    console.log('[CHATBOT] MESSAGE: ' + data);
                                } catch(e) {
                                    console.error('[CHATBOT] Parse error:', e);
                                }
                            }
                        });
                    });
                });
                
                function attachObserver() {
                    const chatContainer = document.querySelector('yt-live-chat-item-list-renderer #items');
                    if (chatContainer) {
                        observer.observe(chatContainer, { childList: true, subtree: true });
                        console.log('[CHATBOT] ✓ Observer attached - Bot: $botName');
                        return true;
                    }
                    return false;
                }
                
                // Observer'ı bağla - retry mekanizması ile
                let retryCount = 0;
                const maxRetries = 5;
                
                function tryAttach() {
                    if (attachObserver()) {
                        console.log('[CHATBOT] ✓ Setup complete - Bot: $botName');
                        return;
                    }
                    
                    retryCount++;
                    if (retryCount < maxRetries) {
                        console.log('[CHATBOT] Retry ' + retryCount + '/' + maxRetries + ' - Bot: $botName');
                        setTimeout(tryAttach, 2000);
                    } else {
                        console.error('[CHATBOT] ❌ Failed to attach observer after ' + maxRetries + ' retries - Bot: $botName');
                    }
                }
                
                tryAttach();
                
                // Mesaj gönderme fonksiyonu - GELIŞTIRILMIŞ
                window.sendChatMessage = function(text) {
                    try {
                        const input = document.querySelector('yt-live-chat-text-input-field-renderer #input') 
                            || document.querySelector('#input')
                            || document.querySelector('[contenteditable="true"]');
                        
                        const button = document.querySelector('yt-live-chat-text-input-field-renderer #send-button button')
                            || document.querySelector('#send-button button')
                            || document.querySelector('button[aria-label*="Send"]')
                            || document.querySelector('button[aria-label*="Gönder"]');
                        
                        if (!input || !button) {
                            console.error('[CHATBOT] ❌ Input or button not found');
                            console.log('[CHATBOT] Input:', input, 'Button:', button);
                            return false;
                        }
                        
                        // Input'u temizle
                        input.textContent = '';
                        input.innerText = '';
                        
                        // Yeni metni yaz
                        input.textContent = text;
                        input.innerText = text;
                        
                        // Event'leri tetikle
                        const inputEvent = new Event('input', { bubbles: true, cancelable: true });
                        input.dispatchEvent(inputEvent);
                        
                        const changeEvent = new Event('change', { bubbles: true, cancelable: true });
                        input.dispatchEvent(changeEvent);
                        
                        // Focus
                        input.focus();
                        
                        // Gönder butonu - delay ile
                        setTimeout(() => {
                            if (button.disabled) {
                                console.error('[CHATBOT] ❌ Button is disabled');
                                return;
                            }
                            
                            button.click();
                            console.log('[CHATBOT] ✓ Message sent: ' + text);
                            
                            // Input'u temizle
                            setTimeout(() => {
                                input.textContent = '';
                                input.innerText = '';
                            }, 100);
                        }, 800);
                        
                        return true;
                    } catch(e) {
                        console.error('[CHATBOT] ❌ Send error:', e);
                        return false;
                    }
                };
                
                // Keep-alive - her 30 saniyede bir
                setInterval(() => {
                    const elapsed = Date.now() - lastMessageTime;
                    console.log('[CHATBOT] Keep-alive - Bot: $botName - Messages: ' + messageCount + ' - Last: ' + Math.floor(elapsed/1000) + 's ago');
                }, 30000);
                
                // Sayfa görünürlüğü
                document.addEventListener('visibilitychange', () => {
                    console.log('[CHATBOT] Visibility: ' + (document.hidden ? 'hidden' : 'visible') + ' - Bot: $botName');
                });
                
            })();
        """.trimIndent()
        
        webView.evaluateJavascript(script, null)
        Log.d(TAG, "✓ Chat monitoring inject edildi - Bot: $botName")
    }
    
    private fun handleChatBotMessage(
        botId: String,
        botName: String,
        message: String,
        commandEngine: CommandEngine,
        seenMessages: MutableSet<String>,
        notificationId: Int,
        webView: WebView
    ) {
        if (!message.startsWith("[CHATBOT] MESSAGE:")) return
        
        val bot = runningBots[botId] ?: return
        
        try {
            val jsonStr = message.substringAfter("[CHATBOT] MESSAGE: ")
            val json = JsonParser.parseString(jsonStr).asJsonObject
            
            val author = json.get("author")?.asString ?: return
            val text = json.get("message")?.asString ?: return
            val isMod = json.get("isMod")?.asBoolean ?: false
            val isOwner = json.get("isOwner")?.asBoolean ?: false
            val timestamp = json.get("timestamp")?.asLong ?: System.currentTimeMillis()
            
            // Duplicate kontrolü
            val messageId = "${timestamp}_${author}_${text}".hashCode().toString()
            if (messageId in seenMessages) return
            seenMessages.add(messageId)
            
            // Bellek temizliği
            if (seenMessages.size > 1000) {
                val toRemove = seenMessages.take(500)
                seenMessages.removeAll(toRemove.toSet())
            }
            
            bot.messageCount++
            
            val chatMessage = YouTubeChatMessage(
                id = messageId,
                authorName = author,
                authorChannelId = "",
                text = text,
                isModerator = isMod,
                isOwner = isOwner,
                timestamp = timestamp
            )
            
            // Log
            val prefix = when {
                isOwner -> "👑"
                isMod -> "🛡️"
                else -> "👤"
            }
            Log.d(TAG, "💬 [$prefix$author]: $text - Bot: $botName")
            
            // Komut işle
            val handled = commandEngine.process(chatMessage) { response ->
                sendMessage(botId, botName, response, webView)
                true
            }
            
            if (handled) {
                Log.d(TAG, "⚡ Komut işlendi: $text - Bot: $botName")
            }
            
            // Notification güncelle
            updateNotification(botId, botName, "✓ Aktif | ${bot.messageCount} msg | ${bot.responseCount} yanıt")
            
        } catch (e: Exception) {
            Log.e(TAG, "Message parse error - Bot: $botName", e)
        }
    }
    
    private fun sendMessage(botId: String, botName: String, text: String, webView: WebView) {
        val bot = runningBots[botId] ?: return
        
        val escapedText = text
            .replace("\\", "\\\\")
            .replace("'", "\\'")
            .replace("\"", "\\\"")
            .replace("\n", " ")
            .replace("\r", " ")
        
        val script = """
            (function() {
                try {
                    if (typeof window.sendChatMessage === 'function') {
                        return window.sendChatMessage('$escapedText');
                    } else {
                        console.error('[CHATBOT] sendChatMessage function not found');
                        return false;
                    }
                } catch(e) {
                    console.error('[CHATBOT] Send error:', e);
                    return false;
                }
            })();
        """.trimIndent()
        
        webView.post {
            webView.evaluateJavascript(script) { result ->
                val success = result == "true"
                
                if (success) {
                    bot.responseCount++
                    Log.d(TAG, "✓ Yanıt gönderildi: $text - Bot: $botName")
                    updateNotification(botId, botName, "✓ Aktif | ${bot.messageCount} msg | ${bot.responseCount} yanıt")
                } else {
                    Log.e(TAG, "✗ Yanıt gönderilemedi: $text - Bot: $botName - Result: $result")
                    
                    // Retry mekanizması - 2 saniye sonra tekrar dene
                    serviceScope.launch {
                        delay(2000)
                        Log.d(TAG, "🔄 Mesaj tekrar gönderiliyor: $text - Bot: $botName")
                        
                        webView.post {
                            webView.evaluateJavascript(script) { retryResult ->
                                if (retryResult == "true") {
                                    bot.responseCount++
                                    Log.d(TAG, "✓ Retry başarılı: $text - Bot: $botName")
                                    updateNotification(botId, botName, "✓ Aktif | ${bot.messageCount} msg | ${bot.responseCount} yanıt")
                                } else {
                                    Log.e(TAG, "✗ Retry başarısız: $text - Bot: $botName")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "YouTube Chat Bot (WebView)",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "WebView ile çalışan güçlü chat bot"
                setShowBadge(false)
                setSound(null, null)
            }
            
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }
    
    private fun createNotification(botId: String, botName: String, text: String): Notification {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        
        val notificationId = NOTIFICATION_ID_BASE + botId.hashCode() % 1000
        
        val stopIntent = Intent(this, WebViewChatBotForegroundService::class.java).apply {
            action = ACTION_STOP
            putExtra(EXTRA_BOT_ID, botId)
        }
        val stopPendingIntent = PendingIntent.getService(
            this, notificationId, stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("🤖 $botName")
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
    
    private fun updateNotification(botId: String, botName: String, text: String) {
        val notification = createNotification(botId, botName, text)
        val notificationId = NOTIFICATION_ID_BASE + botId.hashCode() % 1000
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(notificationId, notification)
    }
    
    // ========== ZAMANLANMIŞ MESAJLAR ==========
    
    private fun loadScheduledMessages(botId: String, scheduledMessages: MutableList<ScheduledMessage>) {
        try {
            val file = java.io.File(filesDir, "scheduled_messages_$botId.json")
            if (!file.exists()) {
                Log.d(TAG, "scheduled_messages_$botId.json bulunamadı")
                return
            }
            
            val json = file.readText()
            val jsonArray = com.google.gson.JsonParser.parseString(json).asJsonArray
            
            scheduledMessages.clear()
            jsonArray.forEach { element ->
                val obj = element.asJsonObject
                scheduledMessages.add(
                    ScheduledMessage(
                        id = obj.get("id").asString,
                        message = obj.get("message").asString,
                        intervalSeconds = obj.get("intervalSeconds").asInt,
                        enabled = obj.get("enabled").asBoolean,
                        lastSentMs = obj.get("lastSentMs")?.asLong ?: 0L
                    )
                )
            }
            
            Log.d(TAG, "✓ ${scheduledMessages.size} zamanlanmış mesaj yüklendi - Bot ID: $botId")
        } catch (e: Exception) {
            Log.e(TAG, "Zamanlanmış mesaj yükleme hatası - Bot ID: $botId - ${e.message}")
        }
    }
    
    private fun startScheduledMessages(
        botId: String,
        botName: String,
        webView: WebView,
        scheduledMessages: MutableList<ScheduledMessage>,
        botScope: CoroutineScope
    ) {
        val bot = runningBots[botId] ?: return
        
        // Önceki scheduler'ı iptal et
        bot.schedulerJob?.cancel()
        
        bot.schedulerJob = botScope.launch {
            Log.d(TAG, "⏰ Zamanlanmış mesaj scheduler başlatıldı - Bot: $botName")
            Log.d(TAG, "📋 Toplam ${scheduledMessages.size} zamanlanmış mesaj - Bot: $botName")
            
            scheduledMessages.filter { it.enabled }.forEach { msg ->
                Log.d(TAG, "  - \"${msg.message}\" her ${msg.intervalSeconds}s")
            }
            
            while (isActive) {
                try {
                    delay(5000) // Her 5 saniyede bir kontrol et (daha sık kontrol)
                    
                    val now = System.currentTimeMillis()
                    var needsSave = false
                    
                    scheduledMessages.filter { it.enabled }.forEach { msg ->
                        val elapsed = now - msg.lastSentMs
                        val intervalMs = msg.intervalSeconds * 1000L
                        
                        if (elapsed >= intervalMs) {
                            Log.d(TAG, "⏰ Zamanlanmış mesaj gönderiliyor: \"${msg.message}\" - Bot: $botName")
                            Log.d(TAG, "   Geçen süre: ${elapsed / 1000}s / ${msg.intervalSeconds}s")
                            
                            sendMessage(botId, botName, msg.message, webView)
                            msg.lastSentMs = now
                            needsSave = true
                        }
                    }
                    
                    if (needsSave) {
                        saveScheduledMessages(botId, scheduledMessages)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Scheduler hatası - Bot: $botName - ${e.message}", e)
                }
            }
            
            Log.d(TAG, "⏰ Scheduler durduruldu - Bot: $botName")
        }
    }
    
    private fun saveScheduledMessages(botId: String, scheduledMessages: MutableList<ScheduledMessage>) {
        try {
            val file = java.io.File(filesDir, "scheduled_messages_$botId.json")
            val jsonArray = com.google.gson.JsonArray()
            
            scheduledMessages.forEach { msg ->
                val obj = com.google.gson.JsonObject()
                obj.addProperty("id", msg.id)
                obj.addProperty("message", msg.message)
                obj.addProperty("intervalSeconds", msg.intervalSeconds)
                obj.addProperty("enabled", msg.enabled)
                obj.addProperty("lastSentMs", msg.lastSentMs)
                jsonArray.add(obj)
            }
            
            file.writeText(jsonArray.toString())
        } catch (e: Exception) {
            Log.e(TAG, "Zamanlanmış mesaj kaydetme hatası - Bot ID: $botId - ${e.message}")
        }
    }
    
    // ========== BAĞIŞ YANITLARI ==========
    
    private fun loadDonationResponses(botId: String, donationResponses: MutableList<DonationResponse>) {
        try {
            val file = java.io.File(filesDir, "donation_responses_$botId.json")
            if (!file.exists()) {
                Log.d(TAG, "donation_responses_$botId.json bulunamadı")
                return
            }
            
            val json = file.readText()
            val jsonArray = com.google.gson.JsonParser.parseString(json).asJsonArray
            
            donationResponses.clear()
            jsonArray.forEach { element ->
                val obj = element.asJsonObject
                donationResponses.add(
                    DonationResponse(
                        id = obj.get("id").asString,
                        type = obj.get("type").asString,
                        minAmount = obj.get("minAmount").asDouble,
                        response = obj.get("response").asString,
                        enabled = obj.get("enabled").asBoolean
                    )
                )
            }
            
            Log.d(TAG, "✓ ${donationResponses.size} bağış yanıtı yüklendi - Bot ID: $botId")
        } catch (e: Exception) {
            Log.e(TAG, "Bağış yanıtı yükleme hatası - Bot ID: $botId - ${e.message}")
        }
    }
    
    private fun registerDonationReceiver() {
        if (donationReceiver != null) return // Zaten kayıtlı
        
        donationReceiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    "com.mxw01.printpro.YOUTUBE_SUPERCHAT" -> {
                        val authorName = intent.getStringExtra("author_name") ?: return
                        val amountTL = intent.getDoubleExtra("amount_tl", 0.0)
                        val donationType = intent.getStringExtra("donation_type") ?: "superchat"
                        
                        Log.d(TAG, "💰 Bağış algılandı: $authorName - $amountTL TL - $donationType")
                        Log.d(TAG, "📊 Toplam çalışan bot: ${runningBots.size}")
                        
                        if (runningBots.isEmpty()) {
                            Log.w(TAG, "⚠️ Hiç çalışan bot yok!")
                            return
                        }
                        
                        // Tüm botlara gönder - Her bot için ayrı delay
                        runningBots.values.forEachIndexed { index, bot ->
                            Log.d(TAG, "💬 Bağış yanıtı hazırlanıyor - Bot: ${bot.botName} (${index + 1}/${runningBots.size})")
                            
                            // Her bot için 700ms delay ekle
                            serviceScope.launch {
                                delay(index * 700L)
                                handleDonation(bot.botId, bot.botName, bot.webView, bot.donationResponses, authorName, amountTL, donationType)
                            }
                        }
                        
                        Log.d(TAG, "✅ Bağış yanıtı ${runningBots.size} bot'a gönderildi")
                    }
                }
            }
        }
        
        val filter = android.content.IntentFilter("com.mxw01.printpro.YOUTUBE_SUPERCHAT")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(donationReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(donationReceiver, filter)
        }
        Log.d(TAG, "✓ Bağış receiver kayıt edildi")
    }
    
    private fun handleDonation(
        botId: String,
        botName: String,
        webView: WebView,
        donationResponses: MutableList<DonationResponse>,
        user: String,
        amount: Double,
        type: String
    ) {
        val matchingResponses = donationResponses
            .filter { it.enabled && it.type == type && amount >= it.minAmount }
            .sortedByDescending { it.minAmount } // En yüksek tutardan başla
        
        if (matchingResponses.isEmpty()) {
            Log.d(TAG, "⚠️ Eşleşen bağış yanıtı bulunamadı - Bot: $botName - Tip: $type - Tutar: $amount")
            return
        }
        
        // Sadece ilk eşleşeni kullan (en yüksek tutar)
        val response = matchingResponses.first()
        val message = response.response
            .replace("{user}", "@$user")
            .replace("{amount}", String.format("%.2f TL", amount))
        
        Log.d(TAG, "💬 Bağış yanıtı gönderiliyor: $message - Bot: $botName")
        sendMessage(botId, botName, message, webView)
    }
    
    private fun registerBroadcastReceiver() {
        if (broadcastReceiver != null) return // Zaten kayıtlı
        
        broadcastReceiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    "com.mxw01.printpro.chatbot.SEND_MESSAGE" -> {
                        val message = intent.getStringExtra("message") ?: return
                        Log.d(TAG, "📢 Broadcast mesaj alındı: $message")
                        Log.d(TAG, "📊 Toplam çalışan bot: ${runningBots.size}")
                        
                        if (runningBots.isEmpty()) {
                            Log.w(TAG, "⚠️ Hiç çalışan bot yok!")
                            return
                        }
                        
                        // TÜM BOTLARA GÖNDER - Her bot için ayrı delay
                        runningBots.values.forEachIndexed { index, bot ->
                            Log.d(TAG, "📤 Mesaj gönderiliyor - Bot: ${bot.botName} (${index + 1}/${runningBots.size})")
                            
                            // Her bot için 500ms delay ekle (spam önleme)
                            serviceScope.launch {
                                delay(index * 500L)
                                sendMessage(bot.botId, bot.botName, message, bot.webView)
                            }
                        }
                        
                        Log.d(TAG, "✅ Broadcast mesaj ${runningBots.size} bot'a gönderildi")
                    }
                }
            }
        }
        
        val filter = android.content.IntentFilter("com.mxw01.printpro.chatbot.SEND_MESSAGE")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(broadcastReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(broadcastReceiver, filter)
        }
        Log.d(TAG, "✓ Broadcast receiver kayıt edildi")
    }
    
    private fun updateRunningBotCount() {
        try {
            val prefs = getSharedPreferences("chatbot_state", Context.MODE_PRIVATE)
            prefs.edit().putInt("running_bot_count", runningBots.size).apply()
            Log.d(TAG, "✓ Çalışan bot sayısı güncellendi: ${runningBots.size}")
        } catch (e: Exception) {
            Log.e(TAG, "Bot sayısı güncelleme hatası: ${e.message}")
        }
    }
    
    override fun onBind(intent: Intent?): IBinder? = null
    
    override fun onDestroy() {
        super.onDestroy()
        
        // Tüm botları durdur
        runningBots.keys.toList().forEach { botId ->
            stopBotInstance(botId)
        }
        
        donationReceiver?.let { unregisterReceiver(it) }
        broadcastReceiver?.let { unregisterReceiver(it) }
        serviceScope.cancel()
        
        Log.d(TAG, "=== Service yok edildi ===")
    }
}
