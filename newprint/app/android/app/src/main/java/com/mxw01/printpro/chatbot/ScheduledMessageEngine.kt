package com.mxw01.printpro.chatbot

import android.content.Context
import android.util.Log
import kotlinx.coroutines.*
import org.json.JSONArray
import java.io.File

/**
 * Zamanlanmış mesaj motoru
 * - Belirli aralıklarla otomatik mesaj gönderir
 * - Database'den mesajları yükler
 * - Arka planda coroutine ile çalışır
 */
class ScheduledMessageEngine(
    private val context: Context,
    private val botId: String,
    private val sendMessage: (String) -> Unit
) {
    private val TAG = "ScheduledMsgEngine"
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val database = ChatBotDatabase(context)
    private var jobs = mutableListOf<Job>()
    
    data class ScheduledMessage(
        val id: String,
        val message: String,
        val intervalSeconds: Int,
        val enabled: Boolean,
        var lastSentMs: Long = 0
    )
    
    fun start() {
        Log.d(TAG, "=== Zamanlanmış mesaj motoru başlatılıyor - Bot ID: $botId ===")
        
        // Database'den mesajları yükle
        val messages = loadMessages()
        
        if (messages.isEmpty()) {
            Log.d(TAG, "Zamanlanmış mesaj yok")
            return
        }
        
        Log.d(TAG, "✓ ${messages.size} zamanlanmış mesaj yüklendi")
        
        // Her mesaj için ayrı coroutine başlat
        messages.forEach { msg ->
            if (msg.enabled) {
                val job = scope.launch {
                    while (isActive) {
                        try {
                            val now = System.currentTimeMillis()
                            val elapsed = (now - msg.lastSentMs) / 1000
                            
                            if (elapsed >= msg.intervalSeconds) {
                                Log.d(TAG, "⏰ Zamanlanmış mesaj gönderiliyor: ${msg.message}")
                                sendMessage(msg.message)
                                msg.lastSentMs = now
                                
                                // Database'i güncelle
                                updateLastSent(msg.id, now)
                            }
                            
                            // 10 saniyede bir kontrol et
                            delay(10000)
                            
                        } catch (e: Exception) {
                            Log.e(TAG, "Zamanlanmış mesaj hatası: ${e.message}", e)
                        }
                    }
                }
                jobs.add(job)
            }
        }
        
        Log.d(TAG, "✓ ${jobs.size} zamanlanmış mesaj aktif")
    }
    
    fun stop() {
        Log.d(TAG, "=== Zamanlanmış mesaj motoru durduruluyor ===")
        jobs.forEach { it.cancel() }
        jobs.clear()
        scope.cancel()
    }
    
    private fun loadMessages(): List<ScheduledMessage> {
        return try {
            val messagesJson = database.getScheduledMessages(botId)
            val messagesArray = JSONArray(messagesJson)
            val messages = mutableListOf<ScheduledMessage>()
            
            for (i in 0 until messagesArray.length()) {
                val msg = messagesArray.getJSONObject(i)
                messages.add(
                    ScheduledMessage(
                        id = msg.getString("id"),
                        message = msg.getString("message"),
                        intervalSeconds = msg.getInt("intervalSeconds"),
                        enabled = msg.optBoolean("enabled", true),
                        lastSentMs = msg.optLong("lastSentMs", 0)
                    )
                )
            }
            
            messages
        } catch (e: Exception) {
            Log.e(TAG, "Mesaj yükleme hatası: ${e.message}", e)
            emptyList()
        }
    }
    
    private fun updateLastSent(messageId: String, timestamp: Long) {
        try {
            // Database'de güncelle
            val messagesJson = database.getScheduledMessages(botId)
            val messagesArray = JSONArray(messagesJson)
            
            for (i in 0 until messagesArray.length()) {
                val msg = messagesArray.getJSONObject(i)
                if (msg.getString("id") == messageId) {
                    msg.put("lastSentMs", timestamp)
                    break
                }
            }
            
            database.saveScheduledMessages(botId, messagesArray.toString())
        } catch (e: Exception) {
            Log.e(TAG, "LastSent güncelleme hatası: ${e.message}", e)
        }
    }
}
