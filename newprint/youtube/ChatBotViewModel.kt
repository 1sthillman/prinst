package com.mxw01.printpro.chatbot

import android.app.Application
import android.webkit.WebView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

class ChatBotViewModel(application: Application) : AndroidViewModel(application) {
    
    var isBotActive by mutableStateOf(false)
        private set
    
    var isMonitoringActive by mutableStateOf(false)
        private set
    
    var messageCount by mutableStateOf(0)
        private set
    
    var responseCount by mutableStateOf(0)
        private set
    
    val commands = mutableStateListOf<ChatCommand>()
    
    private val messageHistory = ConcurrentHashMap<String, MutableList<ChatMessage>>()
    private val cooldownMap = ConcurrentHashMap<String, Long>()
    private val userStatsMap = ConcurrentHashMap<String, UserStats>()
    
    private var webView: WebView? = null
    private val gson = Gson()
    
    // Özelleştirilebilir ayarlar
    var settings = BotSettings(
        globalCooldown = 2000L, // 2 saniye
        perUserCooldown = 10000L, // 10 saniye
        maxMessagesPerMinute = 20,
        enableSpamProtection = true,
        enableModeratorBypass = true,
        enableMemberPriority = true
    )
    
    init {
        loadCommands()
        loadSettings()
    }
    
    fun setWebView(webView: WebView) {
        this.webView = webView
    }
    
    fun toggleBot() {
        isBotActive = !isBotActive
    }
    
    fun setMonitoringActive(active: Boolean) {
        isMonitoringActive = active
    }
    
    fun processChatMessage(jsonMessage: String) {
        viewModelScope.launch(Dispatchers.Default) {
            try {
                val message = gson.fromJson(jsonMessage, ChatMessage::class.java)
                messageCount++
                
                // Mesaj geçmişine ekle
                messageHistory.getOrPut(message.author) { mutableListOf() }.add(message)
                
                // Kullanıcı istatistiklerini güncelle
                updateUserStats(message)
                
                // Bot aktif değilse işleme
                if (!isBotActive) return@launch
                
                // Komutları kontrol et
                processCommands(message)
                
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
    
    private suspend fun processCommands(message: ChatMessage) {
        for (command in commands) {
            if (!command.enabled) continue
            
            // Tetikleyici kontrolü
            if (!checkTrigger(command, message)) continue
            
            // Koşul kontrolü
            if (!checkCondition(command, message)) continue
            
            // Cooldown kontrolü
            if (!checkCooldown(command, message)) continue
            
            // Spam koruması
            if (settings.enableSpamProtection && isSpamming(message.author)) continue
            
            // Yanıt gönder
            sendResponse(command, message)
            responseCount++
            
            // Tek tetikleme moduysa dur
            if (command.singleTrigger) break
        }
    }
    
    private fun checkTrigger(command: ChatCommand, message: ChatMessage): Boolean {
        return when (command.triggerType) {
            TriggerType.EXACT_MATCH -> message.message.equals(command.trigger, ignoreCase = true)
            TriggerType.CONTAINS -> message.message.contains(command.trigger, ignoreCase = true)
            TriggerType.STARTS_WITH -> message.message.startsWith(command.trigger, ignoreCase = true)
            TriggerType.REGEX -> command.trigger.toRegex().matches(message.message)
            TriggerType.KEYWORD_LIST -> {
                val keywords = command.trigger.split(",").map { it.trim() }
                keywords.any { message.message.contains(it, ignoreCase = true) }
            }
        }
    }
    
    private fun checkCondition(command: ChatCommand, message: ChatMessage): Boolean {
        // Moderatör bypass
        if (settings.enableModeratorBypass && message.isModerator) {
            return true
        }
        
        return when (command.condition) {
            CommandCondition.NONE -> true
            CommandCondition.MODERATOR_ONLY -> message.isModerator
            CommandCondition.MEMBER_ONLY -> message.isMember
            CommandCondition.VERIFIED_ONLY -> message.isVerified
            CommandCondition.NEW_VIEWER -> isNewViewer(message.author)
            CommandCondition.REGULAR_VIEWER -> isRegularViewer(message.author)
            CommandCondition.FIRST_TIME_CHATTER -> isFirstTimeChatter(message.author)
            CommandCondition.CUSTOM -> evaluateCustomCondition(command.customCondition, message)
        }
    }
    
    private fun checkCooldown(command: ChatCommand, message: ChatMessage): Boolean {
        val now = System.currentTimeMillis()
        
        // Global cooldown
        val lastGlobal = cooldownMap["global"] ?: 0
        if (now - lastGlobal < settings.globalCooldown) {
            return false
        }
        
        // Komut bazlı cooldown
        val commandKey = "command_${command.id}"
        val lastCommand = cooldownMap[commandKey] ?: 0
        if (now - lastCommand < command.cooldown) {
            return false
        }
        
        // Kullanıcı bazlı cooldown
        if (!message.isModerator) {
            val userKey = "user_${message.author}"
            val lastUser = cooldownMap[userKey] ?: 0
            if (now - lastUser < settings.perUserCooldown) {
                return false
            }
        }
        
        return true
    }
    
    private fun isSpamming(author: String): Boolean {
        val messages = messageHistory[author] ?: return false
        val recentMessages = messages.filter { 
            System.currentTimeMillis() - it.timestamp < 60000 // Son 1 dakika
        }
        return recentMessages.size > settings.maxMessagesPerMinute
    }
    
    private suspend fun sendResponse(command: ChatCommand, message: ChatMessage) {
        // Değişkenleri değiştir
        val response = processVariables(command.response, message)
        
        // Rate limiting - mesajlar arası rastgele gecikme
        val delay = (command.minDelay..command.maxDelay).random()
        delay(delay)
        
        // WebView üzerinden mesaj gönder
        withContext(Dispatchers.Main) {
            webView?.evaluateJavascript(
                "window.sendChatMessage('$response');",
                null
            )
        }
        
        // Cooldown'ları güncelle
        val now = System.currentTimeMillis()
        cooldownMap["global"] = now
        cooldownMap["command_${command.id}"] = now
        cooldownMap["user_${message.author}"] = now
    }
    
    private fun processVariables(response: String, message: ChatMessage): String {
        var processed = response
        
        // Değişkenler
        val variables = mapOf(
            "{user}" to message.author,
            "{message}" to message.message,
            "{time}" to java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                .format(java.util.Date()),
            "{messageCount}" to (messageHistory[message.author]?.size ?: 0).toString(),
            "{random1-100}" to (1..100).random().toString(),
            "{viewerCount}" to getViewerCount().toString()
        )
        
        variables.forEach { (key, value) ->
            processed = processed.replace(key, value)
        }
        
        return processed
    }
    
    private fun evaluateCustomCondition(condition: String, message: ChatMessage): Boolean {
        // Basit bir expression evaluator
        // Örnek: "messageCount > 5 && isMember"
        try {
            val context = mapOf(
                "messageCount" to (messageHistory[message.author]?.size ?: 0),
                "isMember" to message.isMember,
                "isModerator" to message.isModerator,
                "isVerified" to message.isVerified
            )
            
            // TODO: Daha gelişmiş bir expression parser eklenebilir
            return true
        } catch (e: Exception) {
            return false
        }
    }
    
    private fun updateUserStats(message: ChatMessage) {
        val stats = userStatsMap.getOrPut(message.author) { 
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
    
    private fun isNewViewer(author: String): Boolean {
        val stats = userStatsMap[author] ?: return true
        return stats.messageCount < 3
    }
    
    private fun isRegularViewer(author: String): Boolean {
        val stats = userStatsMap[author] ?: return false
        return stats.messageCount >= 10
    }
    
    private fun isFirstTimeChatter(author: String): Boolean {
        val messages = messageHistory[author] ?: return true
        return messages.size == 1
    }
    
    private fun getViewerCount(): Int {
        // WebView'dan viewer count çekilebilir
        return userStatsMap.size
    }
    
    fun getChatUrl(): String {
        // Kullanıcının aktif yayınının chat URL'ini al
        // Bu değer genelde YouTube Studio'dan veya API'den alınır
        return "https://www.youtube.com/live_chat?is_popout=1&v=YOUR_VIDEO_ID"
    }
    
    // Komut yönetimi
    fun addNewCommand() {
        val newCommand = ChatCommand(
            id = System.currentTimeMillis().toString(),
            trigger = "",
            response = "",
            triggerType = TriggerType.CONTAINS,
            condition = CommandCondition.NONE,
            enabled = true
        )
        commands.add(newCommand)
    }
    
    fun editCommand(command: ChatCommand) {
        val index = commands.indexOfFirst { it.id == command.id }
        if (index != -1) {
            commands[index] = command
            saveCommands()
        }
    }
    
    fun deleteCommand(command: ChatCommand) {
        commands.remove(command)
        saveCommands()
    }
    
    private fun loadCommands() {
        // SharedPreferences veya database'den yükle
        // Örnek komutlar
        commands.addAll(
            listOf(
                ChatCommand(
                    id = "1",
                    trigger = "!merhaba",
                    response = "Merhaba {user}! Hoş geldin! 👋",
                    triggerType = TriggerType.EXACT_MATCH,
                    condition = CommandCondition.NONE,
                    enabled = true,
                    cooldown = 5000L
                ),
                ChatCommand(
                    id = "2",
                    trigger = "!komutlar",
                    response = "Kullanılabilir komutlar: !merhaba, !info, !social",
                    triggerType = TriggerType.EXACT_MATCH,
                    condition = CommandCondition.NONE,
                    enabled = true,
                    cooldown = 30000L
                ),
                ChatCommand(
                    id = "3",
                    trigger = "teşekkürler,teşekkür ederim,sağol",
                    response = "Rica ederim {user}! 😊",
                    triggerType = TriggerType.KEYWORD_LIST,
                    condition = CommandCondition.NONE,
                    enabled = true,
                    cooldown = 10000L
                )
            )
        )
    }
    
    private fun saveCommands() {
        // SharedPreferences veya database'e kaydet
        viewModelScope.launch(Dispatchers.IO) {
            // TODO: Implement
        }
    }
    
    private fun loadSettings() {
        // Ayarları yükle
    }
    
    fun updateSettings(newSettings: BotSettings) {
        settings = newSettings
        // Kaydet
    }
}

// Data sınıfları
data class ChatMessage(
    val author: String,
    val message: String,
    val timestamp: Long,
    val isModerator: Boolean = false,
    val isMember: Boolean = false,
    val isVerified: Boolean = false
)

data class ChatCommand(
    val id: String,
    var trigger: String,
    var response: String,
    var triggerType: TriggerType = TriggerType.CONTAINS,
    var condition: CommandCondition = CommandCondition.NONE,
    var customCondition: String = "",
    var enabled: Boolean = true,
    var cooldown: Long = 5000L,
    var minDelay: Long = 500L,
    var maxDelay: Long = 2000L,
    var singleTrigger: Boolean = false,
    var priority: Int = 0
)

enum class TriggerType {
    EXACT_MATCH,      // Tam eşleşme: "!komut"
    CONTAINS,         // İçerir: "merhaba" -> "merhaba nasılsın"
    STARTS_WITH,      // İle başlar: "!" -> "!herhangi"
    REGEX,            // Regex pattern
    KEYWORD_LIST      // Anahtar kelime listesi: "teşekkür,sağol,thanks"
}

enum class CommandCondition {
    NONE,                 // Koşul yok
    MODERATOR_ONLY,       // Sadece moderatörler
    MEMBER_ONLY,          // Sadece üyeler
    VERIFIED_ONLY,        // Sadece onaylı hesaplar
    NEW_VIEWER,           // Yeni izleyiciler (< 3 mesaj)
    REGULAR_VIEWER,       // Düzenli izleyiciler (>= 10 mesaj)
    FIRST_TIME_CHATTER,   // İlk kez yazanlar
    CUSTOM                // Özel koşul (expression)
}

data class BotSettings(
    var globalCooldown: Long = 2000L,
    var perUserCooldown: Long = 10000L,
    var maxMessagesPerMinute: Int = 20,
    var enableSpamProtection: Boolean = true,
    var enableModeratorBypass: Boolean = true,
    var enableMemberPriority: Boolean = true
)

data class UserStats(
    val username: String,
    var firstSeen: Long,
    var lastSeen: Long,
    var messageCount: Int = 0,
    var totalWatchTime: Long = 0
)
