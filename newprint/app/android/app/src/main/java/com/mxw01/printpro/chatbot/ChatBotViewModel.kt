package com.mxw01.printpro.chatbot

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import kotlinx.coroutines.*
import java.util.concurrent.ConcurrentHashMap

class ChatBotViewModel(application: Application) : AndroidViewModel(application) {
    
    var isBotActive by mutableStateOf(false)
        private set
    
    private var _isMonitoringActive by mutableStateOf(false)
    val isMonitoringActive: Boolean get() = _isMonitoringActive
    
    var messageCount by mutableStateOf(0)
        private set
    
    var responseCount by mutableStateOf(0)
        private set
    
    private var _videoId by mutableStateOf("")
    val videoId: String get() = _videoId
    
    val commands = mutableStateListOf<ChatCommand>()
    
    private val messageHistory = ConcurrentHashMap<String, MutableList<ChatMessage>>()
    private val cooldownMap = ConcurrentHashMap<String, Long>()
    private val userStatsMap = ConcurrentHashMap<String, UserStats>()
    
    private val youtubeApi = YouTubeInternalApi()
    private val gson = Gson()
    
    private var pollingJob: Job? = null
    private var currentContinuation: String? = null
    private var liveChatId: String? = null
    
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
    
    fun toggleBot() {
        isBotActive = !isBotActive
        if (isBotActive) {
            startMonitoring()
        } else {
            stopMonitoring()
        }
    }
    
    fun setMonitoringActive(active: Boolean) {
        _isMonitoringActive = active
    }
    
    fun setVideoId(newVideoId: String) {
        _videoId = newVideoId
        if (isBotActive) {
            startMonitoring()
        }
    }
    
    private fun startMonitoring() {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            try {
                // İlk continuation'ı al
                if (_videoId.isNotEmpty()) {
                    val result = youtubeApi.getInitialContinuation(_videoId)
                    if (result != null) {
                        currentContinuation = result.first
                        liveChatId = result.second
                        _isMonitoringActive = true
                        android.util.Log.d("ChatBotVM", "Monitoring basladi - Video ID: $_videoId")
                        android.util.Log.d("ChatBotVM", "Live Chat ID: ${liveChatId?.take(20)}...")
                        
                        // Polling başlat
                        startPolling()
                    } else {
                        android.util.Log.e("ChatBotVM", "Continuation alinamadi")
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("ChatBotVM", "Monitoring baslatma hatasi: ${e.message}", e)
            }
        }
    }
    
    private fun stopMonitoring() {
        pollingJob?.cancel()
        pollingJob = null
        _isMonitoringActive = false
        currentContinuation = null
        android.util.Log.d("ChatBotVM", "Monitoring durduruldu")
    }
    
    private fun startPolling() {
        viewModelScope.launch {
            while (isBotActive && currentContinuation != null) {
                try {
                    val response = youtubeApi.getChatMessages(currentContinuation!!)
                    if (response != null) {
                        currentContinuation = response.continuation
                        
                        // Mesajları işle
                        for (message in response.messages) {
                            processChatMessageInternal(message)
                        }
                    }
                    
                    delay(5000) // 5 saniye bekle
                    
                } catch (e: Exception) {
                    android.util.Log.e("ChatBotVM", "Polling hatasi: ${e.message}", e)
                    delay(10000) // Hata durumunda 10 saniye bekle
                }
            }
        }
    }
    
    private suspend fun processChatMessageInternal(message: ChatMessage) {
        android.util.Log.d("ChatBot", "=== YENİ MESAJ ALINDI ===")
        android.util.Log.d("ChatBot", "Kullanici: ${message.author}")
        android.util.Log.d("ChatBot", "Mesaj: ${message.message}")
        
        try {
            messageCount++
            
            // Mesaj geçmişine ekle
            messageHistory.getOrPut(message.author) { mutableListOf() }.add(message)
            
            // Kullanıcı istatistiklerini güncelle
            updateUserStats(message)
            
            // Bot aktif değilse işleme
            if (!isBotActive) {
                android.util.Log.d("ChatBot", "Bot pasif, mesaj islenmedi")
                return
            }
            
            android.util.Log.d("ChatBot", "Komutlar kontrol ediliyor... (${commands.size} komut)")
            
            // Komutları kontrol et
            processCommands(message)
            
        } catch (e: Exception) {
            android.util.Log.e("ChatBot", "Mesaj isleme hatasi: ${e.message}", e)
        }
    }
    
    private suspend fun processCommands(message: ChatMessage) {
        for (command in commands) {
            android.util.Log.d("ChatBot", "Komut kontrol ediliyor: ${command.trigger} (enabled: ${command.enabled})")
            
            if (!command.enabled) continue
            
            // Tetikleyici kontrolü
            val triggerMatch = checkTrigger(command, message)
            android.util.Log.d("ChatBot", "  Tetikleyici: $triggerMatch")
            if (!triggerMatch) continue
            
            // Koşul kontrolü
            val conditionMatch = checkCondition(command, message)
            android.util.Log.d("ChatBot", "  Kosul: $conditionMatch")
            if (!conditionMatch) continue
            
            // Cooldown kontrolü
            val cooldownOk = checkCooldown(command, message)
            android.util.Log.d("ChatBot", "  Cooldown: $cooldownOk")
            if (!cooldownOk) continue
            
            // Spam koruması
            if (settings.enableSpamProtection && isSpamming(message.author)) {
                android.util.Log.d("ChatBot", "  Spam koruması devrede, atlanıyor")
                continue
            }
            
            android.util.Log.d("ChatBot", "✓ TUM KONTROLLER GECTI - Yanit gonderiliyor!")
            
            // Yanıt gönder
            sendResponse(command, message)
            responseCount++
            
            // Tek tetikleme moduysa dur
            if (command.singleTrigger) {
                android.util.Log.d("ChatBot", "Single trigger modu, diger komutlar atlanıyor")
                break
            }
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
        android.util.Log.d("ChatBot", "=== YANIT GONDERILIYOR ===")
        android.util.Log.d("ChatBot", "Komut: ${command.trigger}")
        android.util.Log.d("ChatBot", "Mesaj: ${message.message}")
        android.util.Log.d("ChatBot", "Kullanici: ${message.author}")
        
        // Değişkenleri değiştir
        val response = processVariables(command.response, message)
        android.util.Log.d("ChatBot", "Yanit (degiskenler islendi): $response")
        
        // Rate limiting - mesajlar arası rastgele gecikme
        val delayTime = (command.minDelay..command.maxDelay).random()
        android.util.Log.d("ChatBot", "Gecikme: ${delayTime}ms")
        delay(delayTime)
        
        // Internal API ile mesaj gönder
        try {
            if (liveChatId == null) {
                android.util.Log.e("ChatBot", "Live chat ID bulunamadi")
                return
            }
            
            val success = youtubeApi.sendMessage(liveChatId!!, response)
            if (success) {
                android.util.Log.d("ChatBot", "Mesaj basariyla gonderildi")
                responseCount++
            } else {
                android.util.Log.e("ChatBot", "Mesaj gonderilemedi")
            }
        } catch (e: Exception) {
            android.util.Log.e("ChatBot", "Mesaj gonderme hatasi: ${e.message}", e)
        }
        
        // Cooldown'ları güncelle
        val now = System.currentTimeMillis()
        cooldownMap["global"] = now
        cooldownMap["command_${command.id}"] = now
        cooldownMap["user_${message.author}"] = now
        
        android.util.Log.d("ChatBot", "Cooldown'lar guncellendi")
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
    
    override fun onCleared() {
        super.onCleared()
        stopMonitoring()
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
                    response = "Merhaba {user}! Hos geldin!",
                    triggerType = TriggerType.EXACT_MATCH,
                    condition = CommandCondition.NONE,
                    enabled = true,
                    cooldown = 5000L
                ),
                ChatCommand(
                    id = "2",
                    trigger = "!komutlar",
                    response = "Kullanilabilir komutlar: !merhaba, !info, !social",
                    triggerType = TriggerType.EXACT_MATCH,
                    condition = CommandCondition.NONE,
                    enabled = true,
                    cooldown = 30000L
                ),
                ChatCommand(
                    id = "3",
                    trigger = "teşekkürler,teşekkür ederim,sağol",
                    response = "Rica ederim {user}!",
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
