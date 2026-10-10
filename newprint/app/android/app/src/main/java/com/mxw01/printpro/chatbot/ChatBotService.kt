package com.mxw01.printpro.chatbot

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.webkit.*
import androidx.core.app.NotificationCompat
import com.google.gson.Gson
import kotlinx.coroutines.*

/**
 * YouTube Chat Bot Service - Streamer.bot Tarzı
 * WebView ile chat HTML'ini scrape eder - API YOK!
 */
class ChatBotService : Service() {
    
    private val serviceScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var webView: WebView? = null
    private val gson = Gson()
    
    private lateinit var commandManager: CommandManager
    private lateinit var chatScraper: ChatScraper
    
    companion object {
        const val CHANNEL_ID = "ChatBotServiceChannel"
        const val NOTIFICATION_ID = 1001
        
        const val ACTION_START = "com.mxw01.printpro.chatbot.START"
        const val ACTION_STOP = "com.mxw01.printpro.chatbot.STOP"
        const val ACTION_TOGGLE = "com.mxw01.printpro.chatbot.TOGGLE"
    }
    
    override fun onCreate() {
        super.onCreate()
        
        createNotificationChannel()
        commandManager = CommandManager(this)
        chatScraper = ChatScraper(commandManager)
        
        initializeWebView()
    }
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startBot()
            ACTION_STOP -> stopBot()
            ACTION_TOGGLE -> toggleBot()
        }
        
        val notification = createNotification()
        startForeground(NOTIFICATION_ID, notification)
        
        return START_STICKY
    }
    
    private fun initializeWebView() {
        serviceScope.launch(Dispatchers.Main) {
            webView = WebView(applicationContext).apply {
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    cacheMode = WebSettings.LOAD_DEFAULT
                    userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"
                }
                
                addJavascriptInterface(
                    ChatJSInterface(chatScraper),
                    "AndroidChatBot"
                )
                
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        if (url?.contains("live_chat") == true) {
                            injectChatScraper(view)
                        }
                    }
                }
                
                loadChatUrl()
            }
            
            chatScraper.setWebView(webView!!)
        }
    }
    
    private fun loadChatUrl() {
        val prefs = getSharedPreferences("chatbot_prefs", Context.MODE_PRIVATE)
        val videoId = prefs.getString("video_id", null)
        
        if (videoId != null) {
            // Direkt live chat popup - Streamer.bot gibi
            val chatUrl = "https://www.youtube.com/live_chat?is_popout=1&v=$videoId"
            webView?.loadUrl(chatUrl)
            android.util.Log.d("ChatBotService", "Chat URL yuklendi: $chatUrl")
        }
    }
    
    private fun injectChatScraper(view: WebView?) {
        // Streamer.bot tarzı - HTML'den chat mesajlarını scrape et
        view?.evaluateJavascript("""
            (function() {
                if (window.chatBotInjected) return;
                window.chatBotInjected = true;
                
                console.log('[ChatBot] Scraper inject ediliyor...');
                
                // Chat container'ı bul
                function findChatContainer() {
                    const selectors = [
                        'yt-live-chat-item-list-renderer',
                        '#items.yt-live-chat-item-list-renderer',
                        'yt-live-chat-app'
                    ];
                    
                    for (const selector of selectors) {
                        const el = document.querySelector(selector);
                        if (el) return el;
                    }
                    return null;
                }
                
                const chatContainer = findChatContainer();
                if (!chatContainer) {
                    console.log('[ChatBot] Chat container bulunamadi, 1 saniye sonra tekrar denenecek');
                    setTimeout(arguments.callee, 1000);
                    return;
                }
                
                console.log('[ChatBot] Chat container bulundu!');
                
                // MutationObserver ile yeni mesajları yakala
                const observer = new MutationObserver(function(mutations) {
                    mutations.forEach(function(mutation) {
                        mutation.addedNodes.forEach(function(node) {
                            if (node.tagName === 'YT-LIVE-CHAT-TEXT-MESSAGE-RENDERER') {
                                try {
                                    const author = node.querySelector('#author-name')?.textContent?.trim() || '';
                                    const messageEl = node.querySelector('#message');
                                    const message = messageEl?.textContent?.trim() || '';
                                    const timestamp = Date.now();
                                    
                                    // Badges kontrol et
                                    const badges = node.querySelectorAll('#chat-badges img');
                                    let isModerator = false;
                                    let isMember = false;
                                    let isVerified = false;
                                    
                                    badges.forEach(badge => {
                                        const tooltip = badge.getAttribute('alt') || '';
                                        if (tooltip.includes('Moderator') || tooltip.includes('Moderatör')) {
                                            isModerator = true;
                                        }
                                        if (tooltip.includes('Member') || tooltip.includes('Üye')) {
                                            isMember = true;
                                        }
                                        if (tooltip.includes('Verified') || tooltip.includes('Doğrulanmış')) {
                                            isVerified = true;
                                        }
                                    });
                                    
                                    const chatMessage = {
                                        author: author,
                                        message: message,
                                        timestamp: timestamp,
                                        isModerator: isModerator,
                                        isMember: isMember,
                                        isVerified: isVerified
                                    };
                                    
                                    console.log('[ChatBot] Yeni mesaj:', author, ':', message);
                                    AndroidChatBot.onChatMessage(JSON.stringify(chatMessage));
                                } catch (e) {
                                    console.error('[ChatBot] Mesaj parse hatasi:', e);
                                }
                            }
                        });
                    });
                });
                
                observer.observe(chatContainer, { 
                    childList: true, 
                    subtree: true 
                });
                
                console.log('[ChatBot] MutationObserver aktif!');
                AndroidChatBot.onScraperReady();
            })();
        """.trimIndent(), null)
    }
    
    private fun startBot() {
        chatScraper.start()
        updateNotification("Bot Aktif - Chat izleniyor")
    }
    
    private fun stopBot() {
        chatScraper.stop()
        updateNotification("Bot Pasif")
    }
    
    private fun toggleBot() {
        if (chatScraper.isActive) {
            stopBot()
        } else {
            startBot()
        }
    }
    
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "YouTube Chat Bot",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "YouTube canlı yayın chat botu"
                setSound(null, null)
            }
            
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }
    
    private fun createNotification(): Notification {
        val toggleIntent = Intent(this, ChatBotService::class.java).apply {
            action = ACTION_TOGGLE
        }
        val togglePendingIntent = PendingIntent.getService(
            this, 0, toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        val stopIntent = Intent(this, ChatBotService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this, 1, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("YouTube Chat Bot")
            .setContentText("Bot aktif - izleniyor")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .addAction(
                android.R.drawable.ic_media_play,
                "Başlat/Durdur",
                togglePendingIntent
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Kapat",
                stopPendingIntent
            )
            .build()
    }
    
    private fun updateNotification(status: String) {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("YouTube Chat Bot")
            .setContentText(status)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .build()
        
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, notification)
    }
    
    override fun onBind(intent: Intent?): IBinder? = null
    
    override fun onDestroy() {
        super.onDestroy()
        chatScraper.stop()
        webView?.destroy()
        serviceScope.cancel()
    }
    
    class ChatJSInterface(
        private val chatScraper: ChatScraper
    ) {
        @android.webkit.JavascriptInterface
        fun onChatMessage(jsonMessage: String) {
            chatScraper.processChatMessage(jsonMessage)
        }
        
        @android.webkit.JavascriptInterface
        fun onScraperReady() {
            chatScraper.setScraperReady(true)
            android.util.Log.d("ChatBot", "Scraper hazir!")
        }
    }
}

/**
 * Chat Scraper - Streamer.bot tarzı
 * WebView'dan gelen mesajları işler
 */
class ChatScraper(
    private val commandManager: CommandManager
) {
    private var webView: WebView? = null
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val gson = Gson()
    private val TAG = "ChatScraper"
    
    var isActive = false
        private set
    
    private var isScraperReady = false
    
    fun setWebView(webView: WebView) {
        this.webView = webView
    }
    
    fun setScraperReady(ready: Boolean) {
        isScraperReady = ready
        android.util.Log.d(TAG, "Scraper ready: $ready")
    }
    
    fun start() {
        isActive = true
        android.util.Log.d(TAG, "Chat scraper baslatildi")
    }
    
    fun stop() {
        isActive = false
        android.util.Log.d(TAG, "Chat scraper durduruldu")
    }
    
    fun processChatMessage(jsonMessage: String) {
        scope.launch {
            try {
                val message = gson.fromJson(jsonMessage, ChatMessage::class.java)
                
                android.util.Log.d(TAG, "Mesaj alindi: ${message.author}: ${message.message}")
                
                if (!isActive) {
                    android.util.Log.d(TAG, "Bot pasif, mesaj islenmedi")
                    return@launch
                }
                
                // Komutları işle
                val responses = commandManager.processMessage(message)
                
                for (response in responses) {
                    sendMessage(response)
                    delay(response.delay)
                }
                
            } catch (e: Exception) {
                android.util.Log.e(TAG, "Mesaj isleme hatasi: ${e.message}", e)
            }
        }
    }
    
    private suspend fun sendMessage(response: BotResponse) {
        withContext(Dispatchers.Main) {
            // Mesaj gönderme - şimdilik log
            android.util.Log.d(TAG, "Yanit: ${response.text}")
            // TODO: WebView ile mesaj gönderme eklenebilir
        }
    }
}

class CommandManager(
    private val context: Context
) {
    private val commands = mutableListOf<ChatCommand>()
    private val cooldowns = mutableMapOf<String, Long>()
    private val userStats = mutableMapOf<String, UserStats>()
    
    init {
        loadCommands()
    }
    
    suspend fun processMessage(message: ChatMessage): List<BotResponse> {
        val responses = mutableListOf<BotResponse>()
        
        updateUserStats(message)
        
        for (command in commands.sortedByDescending { it.priority }) {
            if (!command.enabled) continue
            
            if (matchesTrigger(command, message) && 
                meetsCondition(command, message) &&
                checkCooldown(command, message)) {
                
                val response = generateResponse(command, message)
                responses.add(response)
                
                updateCooldowns(command)
                
                if (command.singleTrigger) break
            }
        }
        
        return responses
    }
    
    private fun matchesTrigger(command: ChatCommand, message: ChatMessage): Boolean {
        return when (command.triggerType) {
            TriggerType.EXACT_MATCH -> message.message.equals(command.trigger, true)
            TriggerType.CONTAINS -> message.message.contains(command.trigger, true)
            TriggerType.STARTS_WITH -> message.message.startsWith(command.trigger, true)
            TriggerType.REGEX -> command.trigger.toRegex().matches(message.message)
            TriggerType.KEYWORD_LIST -> {
                command.trigger.split(",")
                    .any { message.message.contains(it.trim(), true) }
            }
        }
    }
    
    private fun meetsCondition(command: ChatCommand, message: ChatMessage): Boolean {
        return when (command.condition) {
            CommandCondition.NONE -> true
            CommandCondition.MODERATOR_ONLY -> message.isModerator
            CommandCondition.MEMBER_ONLY -> message.isMember
            CommandCondition.VERIFIED_ONLY -> message.isVerified
            CommandCondition.NEW_VIEWER -> {
                val stats = userStats[message.author]
                stats == null || stats.messageCount < 3
            }
            CommandCondition.REGULAR_VIEWER -> {
                val stats = userStats[message.author]
                stats != null && stats.messageCount >= 10
            }
            CommandCondition.FIRST_TIME_CHATTER -> {
                val stats = userStats[message.author]
                stats?.messageCount == 1
            }
            CommandCondition.CUSTOM -> true
        }
    }
    
    private fun checkCooldown(command: ChatCommand, message: ChatMessage): Boolean {
        val now = System.currentTimeMillis()
        val key = "command_${command.id}"
        val lastUsed = cooldowns[key] ?: 0
        
        return (now - lastUsed) >= command.cooldown
    }
    
    private fun updateCooldowns(command: ChatCommand) {
        cooldowns["command_${command.id}"] = System.currentTimeMillis()
    }
    
    private fun generateResponse(command: ChatCommand, message: ChatMessage): BotResponse {
        var text = command.response
        
        text = text.replace("{user}", message.author)
        text = text.replace("{message}", message.message)
        text = text.replace("{time}", 
            java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                .format(java.util.Date()))
        
        val delay = (command.minDelay..command.maxDelay).random()
        
        return BotResponse(text, delay)
    }
    
    private fun updateUserStats(message: ChatMessage) {
        val stats = userStats.getOrPut(message.author) {
            UserStats(
                username = message.author,
                firstSeen = message.timestamp,
                lastSeen = message.timestamp,
                messageCount = 0
            )
        }
        
        stats.messageCount++
        stats.lastSeen = message.timestamp
    }
    
    private fun loadCommands() {
        // Örnek komutlar
        commands.addAll(
            listOf(
                ChatCommand(
                    id = "1",
                    trigger = "!merhaba",
                    response = "Merhaba {user}! Hos geldin!",
                    triggerType = TriggerType.EXACT_MATCH,
                    condition = CommandCondition.NONE,
                    enabled = true,
                    cooldown = 5000L
                ),
                ChatCommand(
                    id = "2",
                    trigger = "teşekkür,sağol,thanks",
                    response = "Rica ederim {user}!",
                    triggerType = TriggerType.KEYWORD_LIST,
                    condition = CommandCondition.NONE,
                    enabled = true,
                    cooldown = 10000L
                )
            )
        )
    }
}
