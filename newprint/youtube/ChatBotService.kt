package com.yourpackage.chatbot

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.webkit.*
import androidx.core.app.NotificationCompat
import com.google.gson.Gson
import kotlinx.coroutines.*

class ChatBotService : Service() {
    
    private val serviceScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var webView: WebView? = null
    private val gson = Gson()
    
    private lateinit var commandManager: CommandManager
    private lateinit var chatMonitor: ChatMonitor
    
    companion object {
        const val CHANNEL_ID = "ChatBotServiceChannel"
        const val NOTIFICATION_ID = 1001
        
        const val ACTION_START = "com.yourpackage.chatbot.START"
        const val ACTION_STOP = "com.yourpackage.chatbot.STOP"
        const val ACTION_TOGGLE = "com.yourpackage.chatbot.TOGGLE"
    }
    
    override fun onCreate() {
        super.onCreate()
        
        createNotificationChannel()
        commandManager = CommandManager(this)
        chatMonitor = ChatMonitor(commandManager)
        
        // WebView'ı background thread'de oluştur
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
                    databaseEnabled = true
                    cacheMode = WebSettings.LOAD_DEFAULT
                    userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"
                }
                
                addJavascriptInterface(
                    ServiceJSInterface(chatMonitor),
                    "AndroidBridge"
                )
                
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        if (url?.contains("live_chat") == true) {
                            injectChatScript(view)
                        }
                    }
                }
                
                CookieManager.getInstance().apply {
                    setAcceptCookie(true)
                    setAcceptThirdPartyCookies(this@apply, true)
                }
                
                // Chat URL'ini yükle
                loadChatUrl()
            }
            
            chatMonitor.setWebView(webView!!)
        }
    }
    
    private fun loadChatUrl() {
        // Kaydedilmiş chat URL'ini yükle
        val prefs = getSharedPreferences("chatbot_prefs", Context.MODE_PRIVATE)
        val chatUrl = prefs.getString("chat_url", null)
        
        if (chatUrl != null) {
            webView?.loadUrl(chatUrl)
        } else {
            // OAuth'a yönlendir
            webView?.loadUrl("https://studio.youtube.com/")
        }
    }
    
    private fun injectChatScript(view: WebView?) {
        view?.evaluateJavascript("""
            (function() {
                if (window.chatBotInjected) return;
                window.chatBotInjected = true;
                
                const chatContainer = document.querySelector('yt-live-chat-item-list-renderer');
                if (!chatContainer) {
                    setTimeout(arguments.callee, 1000);
                    return;
                }
                
                const observer = new MutationObserver(function(mutations) {
                    mutations.forEach(function(mutation) {
                        mutation.addedNodes.forEach(function(node) {
                            if (node.tagName === 'YT-LIVE-CHAT-TEXT-MESSAGE-RENDERER') {
                                const author = node.querySelector('#author-name')?.textContent || '';
                                const message = node.querySelector('#message')?.textContent || '';
                                
                                AndroidBridge.onChatMessage(JSON.stringify({
                                    author: author,
                                    message: message,
                                    timestamp: Date.now(),
                                    isModerator: !!node.querySelector('[type="moderator"]'),
                                    isMember: !!node.querySelector('[type="member"]'),
                                    isVerified: !!node.querySelector('[type="verified"]')
                                }));
                            }
                        });
                    });
                });
                
                observer.observe(chatContainer, { childList: true, subtree: true });
                
                window.sendChatMessage = function(text) {
                    const input = document.querySelector('#input');
                    const button = document.querySelector('#send-button button');
                    
                    if (input && button) {
                        input.value = text;
                        input.dispatchEvent(new Event('input', { bubbles: true }));
                        setTimeout(() => button.click(), 100);
                        return true;
                    }
                    return false;
                };
                
                AndroidBridge.onMonitoringStarted();
            })();
        """.trimIndent(), null)
    }
    
    private fun startBot() {
        chatMonitor.start()
        updateNotification("Bot Aktif")
    }
    
    private fun stopBot() {
        chatMonitor.stop()
        updateNotification("Bot Pasif")
    }
    
    private fun toggleBot() {
        if (chatMonitor.isActive) {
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
        chatMonitor.stop()
        webView?.destroy()
        serviceScope.cancel()
    }
    
    class ServiceJSInterface(
        private val chatMonitor: ChatMonitor
    ) {
        @JavascriptInterface
        fun onChatMessage(jsonMessage: String) {
            chatMonitor.processChatMessage(jsonMessage)
        }
        
        @JavascriptInterface
        fun onMonitoringStarted() {
            chatMonitor.setMonitoringActive(true)
        }
    }
}

class ChatMonitor(
    private val commandManager: CommandManager
) {
    private var webView: WebView? = null
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val gson = Gson()
    
    var isActive = false
        private set
    
    private var isMonitoringActive = false
    
    private val messageQueue = mutableListOf<ChatMessage>()
    private var messageCount = 0
    private var responseCount = 0
    
    fun setWebView(webView: WebView) {
        this.webView = webView
    }
    
    fun start() {
        isActive = true
    }
    
    fun stop() {
        isActive = false
    }
    
    fun setMonitoringActive(active: Boolean) {
        isMonitoringActive = active
    }
    
    fun processChatMessage(jsonMessage: String) {
        scope.launch {
            try {
                val message = gson.fromJson(jsonMessage, ChatMessage::class.java)
                messageCount++
                
                if (!isActive) return@launch
                
                // Komutları işle
                val responses = commandManager.processMessage(message)
                
                // Yanıtları gönder
                for (response in responses) {
                    sendMessage(response)
                    responseCount++
                    delay(response.delay)
                }
                
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
    
    private suspend fun sendMessage(response: BotResponse) {
        withContext(Dispatchers.Main) {
            webView?.evaluateJavascript(
                "window.sendChatMessage('${response.text}');",
                null
            )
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
            CommandCondition.CUSTOM -> true // TODO: Expression evaluator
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
        
        // Değişkenleri işle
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
        // SharedPreferences'tan yükle
        val prefs = context.getSharedPreferences("chatbot_commands", Context.MODE_PRIVATE)
        // TODO: Load from storage
    }
}

data class BotResponse(
    val text: String,
    val delay: Long
)
