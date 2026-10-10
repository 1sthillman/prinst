package com.mxw01.printpro.chatbot

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File

data class Command(
    val trigger: String,
    val response: String,
    val triggerType: String = "exact", // exact, contains, starts_with, regex
    val cooldownSeconds: Long = 10,
    val modOnly: Boolean = false,
    val enabled: Boolean = true,
    var lastUsedMs: Long = 0L
)

class CommandEngine(private val context: Context, private val botId: String = "default") {
    private val gson = Gson()
    private val database = ChatBotDatabase(context)
    private val commands = mutableMapOf<String, Command>()
    
    companion object {
        const val TAG = "CommandEngine"
    }
    
    init {
        load()
        Log.d(TAG, "=== CommandEngine başlatıldı - Bot ID: $botId ===")
        
        if (commands.isEmpty()) {
            Log.d(TAG, "İlk komutlar oluşturuluyor...")
            // Örnek komutlar
            listOf(
                Command("!discord", "Discord sunucumuz: discord.gg/example", "exact", 30),
                Command("!sosyal", "Instagram: @example | Twitter: @example", "exact", 30),
                Command("!komutlar", "Komutlar: !discord !sosyal !yayin !hype", "exact", 10),
                Command("!yayin", "Yayin saatleri: Hafta ici 21:00", "exact", 60),
                Command("!hype", "HYPE TRAIN!", "exact", 5),
                Command("tesekkur", "Rica ederim!", "contains", 15),
                Command("merhaba", "Merhaba! Hosgeldin!", "contains", 20),
                Command("selam", "Selam! Nasilsin?", "contains", 20),
            ).forEach { 
                commands[it.trigger] = it 
                Log.d(TAG, "Komut eklendi: ${it.trigger} (${it.triggerType})")
            }
            save()
        } else {
            Log.d(TAG, "✓ ${commands.size} komut yüklendi:")
            commands.values.forEach { cmd ->
                Log.d(TAG, "  - ${cmd.trigger} (${cmd.triggerType}) -> ${cmd.response}")
            }
        }
    }
    
    fun process(message: YouTubeChatMessage, sendFn: (String) -> Boolean): Boolean {
        val text = message.text.trim()
        
        Log.d(TAG, "─────────────────────────────")
        Log.d(TAG, "Mesaj işleniyor: '$text'")
        Log.d(TAG, "Yazar: ${message.authorName} | Mod: ${message.isModerator} | Owner: ${message.isOwner}")
        
        var anyMatched = false
        var anyHandled = false
        
        // Her komut için kontrol et
        for ((trigger, cmd) in commands) {
            if (!cmd.enabled) {
                continue
            }
            
            // Mod-only kontrolü
            if (cmd.modOnly && !message.isModerator && !message.isOwner) {
                continue
            }
            
            // Trigger tipine göre kontrol
            val matches = when (cmd.triggerType) {
                "exact" -> text.equals(cmd.trigger, ignoreCase = true)
                "contains" -> text.contains(cmd.trigger, ignoreCase = true)
                "starts_with" -> text.startsWith(cmd.trigger, ignoreCase = true)
                "regex" -> try {
                    Regex(cmd.trigger, RegexOption.IGNORE_CASE).containsMatchIn(text)
                } catch (e: Exception) {
                    Log.e(TAG, "Regex hatası (${cmd.trigger}): ${e.message}")
                    false
                }
                else -> {
                    Log.w(TAG, "Bilinmeyen trigger tipi: ${cmd.triggerType}")
                    false
                }
            }
            
            if (!matches) continue
            
            anyMatched = true
            Log.d(TAG, "⚡ EŞLEŞME: '${cmd.trigger}' (${cmd.triggerType})")
            
            // Cooldown kontrolü
            val now = System.currentTimeMillis()
            val elapsed = now - cmd.lastUsedMs
            val cooldownMs = cmd.cooldownSeconds * 1000
            
            if (elapsed < cooldownMs) {
                val remaining = (cooldownMs - elapsed) / 1000
                Log.d(TAG, "⏱ Cooldown aktif: ${remaining}s kaldı")
                continue
            }
            
            Log.d(TAG, "✓ Cooldown tamam")
            
            // Yanıt oluştur
            val response = cmd.response
                .replace("{user}", message.authorName)
                .replace("{channel}", "kanal")
                .replace("{trigger}", cmd.trigger)
            
            Log.d(TAG, "📤 Yanıt hazırlanıyor: '$response'")
            
            // Gönder
            try {
                val success = sendFn(response)
                
                if (success) {
                    commands[trigger]!!.lastUsedMs = now
                    save()
                    anyHandled = true
                    Log.d(TAG, "✅ BAŞARILI - Yanıt gönderildi")
                    Log.d(TAG, "─────────────────────────────")
                    return true // İlk eşleşmede dur
                } else {
                    Log.e(TAG, "❌ BAŞARISIZ - Yanıt gönderilemedi")
                }
            } catch (e: Exception) {
                Log.e(TAG, "❌ Gönderme hatası: ${e.message}", e)
            }
        }
        
        if (!anyMatched) {
            Log.d(TAG, "○ Hiçbir komut eşleşmedi")
        } else if (!anyHandled) {
            Log.d(TAG, "⚠️ Eşleşme oldu ama işlenemedi (cooldown veya hata)")
        }
        
        Log.d(TAG, "─────────────────────────────")
        return anyHandled
    }
    
    fun add(command: Command) { 
        commands[command.trigger] = command
        save()
        Log.d(TAG, "➕ Komut eklendi: ${command.trigger}")
    }
    
    fun remove(trigger: String) { 
        commands.remove(trigger)
        save()
        Log.d(TAG, "🗑️ Komut silindi: $trigger")
    }
    
    fun list() = commands.values.toList()
    
    fun getCommand(trigger: String) = commands[trigger]
    
    private fun save() {
        try {
            // Database'e kaydet
            val commandsList = commands.values.map { cmd ->
                mapOf(
                    "id" to cmd.trigger,
                    "trigger" to cmd.trigger,
                    "response" to cmd.response,
                    "triggerType" to cmd.triggerType,
                    "cooldownSeconds" to cmd.cooldownSeconds,
                    "modOnly" to cmd.modOnly,
                    "enabled" to cmd.enabled,
                    "lastUsedMs" to cmd.lastUsedMs
                )
            }
            val json = gson.toJson(commandsList)
            database.saveCommands(botId, json)
            Log.d(TAG, "💾 Komutlar kaydedildi (${commands.size} adet)")
        } catch (e: Exception) {
            Log.e(TAG, "Kaydetme hatası: ${e.message}", e)
        }
    }
    
    private fun load() {
        try {
            // Database'den yükle
            val json = database.getCommands(botId)
            if (json.isBlank() || json == "[]" || json == "{}") {
                Log.d(TAG, "Database'de komut yok")
                return
            }
            
            // JSON formatını kontrol et - Array mı Object mi?
            val trimmed = json.trim()
            if (trimmed.startsWith("[")) {
                // Array formatı
                val type = object : TypeToken<List<Map<String, Any>>>() {}.type
                val loaded: List<Map<String, Any>> = gson.fromJson(json, type)
                
                loaded.forEach { map ->
                    val cmd = Command(
                        trigger = map["trigger"] as String,
                        response = map["response"] as String,
                        triggerType = map["triggerType"] as? String ?: "exact",
                        cooldownSeconds = (map["cooldownSeconds"] as? Number)?.toLong() ?: 10L,
                        modOnly = map["modOnly"] as? Boolean ?: false,
                        enabled = map["enabled"] as? Boolean ?: true,
                        lastUsedMs = (map["lastUsedMs"] as? Number)?.toLong() ?: 0L
                    )
                    commands[cmd.trigger] = cmd
                }
            } else if (trimmed.startsWith("{")) {
                // Object formatı (TypeScript'ten gelen)
                val type = object : TypeToken<Map<String, Map<String, Any>>>() {}.type
                val loaded: Map<String, Map<String, Any>> = gson.fromJson(json, type)
                
                loaded.values.forEach { map ->
                    val cmd = Command(
                        trigger = map["trigger"] as String,
                        response = map["response"] as String,
                        triggerType = map["triggerType"] as? String ?: "exact",
                        cooldownSeconds = (map["cooldownSeconds"] as? Number)?.toLong() ?: 10L,
                        modOnly = map["modOnly"] as? Boolean ?: false,
                        enabled = map["enabled"] as? Boolean ?: true,
                        lastUsedMs = (map["lastUsedMs"] as? Number)?.toLong() ?: 0L
                    )
                    commands[cmd.trigger] = cmd
                }
            }
            
            Log.d(TAG, "✓ ${commands.size} komut yüklendi")
        } catch (e: Exception) {
            Log.e(TAG, "Yükleme hatası: ${e.message}", e)
        }
    }
}
