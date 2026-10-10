package com.mxw01.printpro.chatbot

import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.Base64

class InnerTubeClient(private val cookies: YoutubeCookies) {
    private val gson = Gson()
    private val httpClient = OkHttpClient.Builder()
        .followRedirects(true)
        .build()
    
    // YouTube sayfasından dynamik olarak alınan config
    private var innertubeApiKey = ""
    private var clientVersion = "2.20240101.00.00"
    private var visitorData = ""
    
    companion object {
        private const val TAG = "InnerTubeClient"
        private const val YT_BASE = "https://www.youtube.com"
        private const val INNERTUBE_BASE = "https://www.youtube.com/youtubei/v1"
        private val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) " +
            "AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/120.0.0.0 Safari/537.36"
    }
    
    // İlk başta YouTube anasayfasından config bilgilerini çek
    fun initialize() {
        Log.d(TAG, "InnerTube config yükleniyor...")
        val request = Request.Builder()
            .url(YT_BASE)
            .header("Cookie", cookies.toCookieHeader())
            .header("User-Agent", USER_AGENT)
            .header("Accept-Language", "tr-TR,tr;q=0.9,en-US;q=0.8")
            .get()
            .build()
        
        val body = httpClient.newCall(request).execute().body?.string() ?: ""
        
        // ytcfg.set({...}) içinden API key ve version çek
        val ytcfgRegex = Regex("""ytcfg\.set\s*\(\s*(\{.+?\})\s*\)""", RegexOption.DOT_MATCHES_ALL)
        ytcfgRegex.findAll(body).forEach { match ->
            try {
                val json = JsonParser.parseString(match.groupValues[1]).asJsonObject
                json.get("INNERTUBE_API_KEY")?.asString?.let { innertubeApiKey = it }
                json.get("INNERTUBE_CLIENT_VERSION")?.asString?.let { clientVersion = it }
                json.get("VISITOR_DATA")?.asString?.let { visitorData = it }
            } catch (_: Exception) {}
        }
        
        if (innertubeApiKey.isNotBlank()) {
            Log.d(TAG, "API Key: ${innertubeApiKey.take(20)}...")
            Log.d(TAG, "Client Version: $clientVersion")
        } else {
            // Fallback: bilinen sabit key
            innertubeApiKey = "AIzaSyAO_FJ2SlqU8Q4STEHLGCilw_Y9_11qcW8"
            Log.w(TAG, "Config çekilemedi, fallback key kullanılıyor")
        }
    }
    
    // İstek için base InnerTube context body'si
    private fun buildContext(): JsonObject {
        val contextJson = if (visitorData.isNotBlank()) {
            """
            {
                "context": {
                    "client": {
                        "clientName": "WEB",
                        "clientVersion": "$clientVersion",
                        "hl": "tr",
                        "gl": "TR",
                        "visitorData": "$visitorData"
                    }
                }
            }
            """
        } else {
            """
            {
                "context": {
                    "client": {
                        "clientName": "WEB",
                        "clientVersion": "$clientVersion",
                        "hl": "tr",
                        "gl": "TR"
                    }
                }
            }
            """
        }
        return gson.fromJson(contextJson.trimIndent(), JsonObject::class.java)
    }
    
    // Ortak header builder
    private fun buildHeaders(): Map<String, String> = mapOf(
        "Authorization" to SapisidHasher.generate(cookies.SAPISID),
        "Cookie" to cookies.toCookieHeader(),
        "User-Agent" to USER_AGENT,
        "Content-Type" to "application/json",
        "Origin" to YT_BASE,
        "Referer" to "$YT_BASE/",
        "X-Origin" to YT_BASE,
        "X-YouTube-Client-Name" to "1",
        "X-YouTube-Client-Version" to clientVersion,
        "Accept-Language" to "tr-TR,tr;q=0.9"
    )
    
    // POST isteği gönder
    private fun post(endpoint: String, body: JsonObject): JsonObject? {
        val url = "$INNERTUBE_BASE/$endpoint?key=$innertubeApiKey"
        val requestBody = body.toString().toRequestBody("application/json".toMediaType())
        
        val requestBuilder = Request.Builder().url(url).post(requestBody)
        buildHeaders().forEach { (k, v) -> requestBuilder.header(k, v) }
        
        return try {
            Log.d(TAG, "POST $endpoint")
            Log.d(TAG, "Continuation: ${body.get("continuation")?.asString?.take(50) ?: "none"}")
            
            val response = httpClient.newCall(requestBuilder.build()).execute()
            val responseBody = response.body?.string()
            if (response.isSuccessful && responseBody != null) {
                JsonParser.parseString(responseBody).asJsonObject
            } else {
                Log.e(TAG, "HTTP ${response.code}: ${responseBody?.take(500)}")
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "İstek hatası: ${e.message}")
            null
        }
    }
    
    // Video ID'den Live Chat ID ve continuation token çek
    fun getLiveChatContinuation(videoId: String): Pair<String?, String?> {
        Log.d(TAG, "Video bilgileri alınıyor: $videoId")
        
        // Önce video sayfasını ziyaret et
        val pageRequest = Request.Builder()
            .url("$YT_BASE/watch?v=$videoId")
            .apply { buildHeaders().forEach { (k, v) -> header(k, v) } }
            .get()
            .build()
        
        val pageBody = httpClient.newCall(pageRequest).execute().body?.string() ?: ""
        
        // ytInitialData içinden live chat continuation token'ı bul
        val initialDataRegex = Regex("""ytInitialData\s*=\s*(\{.+?\});\s*</script>""", RegexOption.DOT_MATCHES_ALL)
        val match = initialDataRegex.find(pageBody)
        
        if (match != null) {
            try {
                val json = JsonParser.parseString(match.groupValues[1]).asJsonObject
                val continuation = findLiveChatContinuation(json)
                if (continuation != null) {
                    Log.d(TAG, "Live chat continuation bulundu")
                    return Pair(videoId, continuation)
                }
            } catch (e: Exception) {
                Log.w(TAG, "ytInitialData parse hatası: ${e.message}")
            }
        }
        
        Log.e(TAG, "Canlı yayın bulunamadı veya chat kapalı")
        return Pair(null, null)
    }
    
    // JSON içinde live chat continuation token'ı recursive ara
    private fun findLiveChatContinuation(json: JsonObject): String? {
        try {
            // Önce liveChatRenderer içinde ara
            val contents = json.getAsJsonObject("contents")
                ?.getAsJsonObject("twoColumnWatchNextResults")
                ?.getAsJsonObject("conversationBar")
                ?.getAsJsonObject("liveChatRenderer")
            
            if (contents != null) {
                // continuations array'i içinde ara
                val continuations = contents.getAsJsonArray("continuations")
                if (continuations != null && continuations.size() > 0) {
                    val firstCont = continuations.get(0).asJsonObject
                    
                    // invalidationContinuationData veya timedContinuationData
                    val invalidation = firstCont.getAsJsonObject("invalidationContinuationData")
                    if (invalidation != null) {
                        return invalidation.get("continuation")?.asString
                    }
                    
                    val timed = firstCont.getAsJsonObject("timedContinuationData")
                    if (timed != null) {
                        return timed.get("continuation")?.asString
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Structured parse failed: ${e.message}")
        }
        
        // Fallback: regex ile ara
        val jsonStr = json.toString()
        
        val regex1 = Regex(""""continuation"\s*:\s*"([A-Za-z0-9_-]{100,})"""")
        val m1 = regex1.find(jsonStr)
        if (m1 != null) {
            val cont = m1.groupValues[1]
            if (cont.length > 100) return cont
        }
        
        return null
    }
    
    // Chat mesajlarını çek (polling)
    fun fetchChatMessages(continuation: String): Pair<List<YouTubeChatMessage>, String?> {
        val body = buildContext().apply {
            addProperty("continuation", continuation)
        }
        
        val response = post("live_chat/get_live_chat", body) ?: return Pair(emptyList(), null)
        
        return try {
            val messages = mutableListOf<YouTubeChatMessage>()
            var nextContinuation: String? = null
            
            val continuationContents = response
                .getAsJsonObject("continuationContents")
                ?.getAsJsonObject("liveChatContinuation")
            
            // Continuation token'ı güncelle
            continuationContents
                ?.getAsJsonArray("continuations")
                ?.firstOrNull()?.asJsonObject
                ?.let { cont ->
                    nextContinuation = cont
                        .getAsJsonObject("invalidationContinuationData")
                        ?.get("continuation")?.asString
                        ?: cont.getAsJsonObject("timedContinuationData")
                            ?.get("continuation")?.asString
                }
            
            // Mesajları parse et
            continuationContents
                ?.getAsJsonArray("actions")
                ?.forEach { action ->
                    try {
                        val item = action.asJsonObject
                            ?.getAsJsonObject("addChatItemAction")
                            ?.getAsJsonObject("item")
                            ?.getAsJsonObject("liveChatTextMessageRenderer")
                            ?: return@forEach
                        
                        val messageText = item.getAsJsonObject("message")
                            ?.getAsJsonArray("runs")
                            ?.joinToString("") { run ->
                                run.asJsonObject.get("text")?.asString ?: ""
                            } ?: return@forEach
                        
                        val author = item.getAsJsonObject("authorName")
                            ?.get("simpleText")?.asString ?: "Bilinmeyen"
                        
                        val authorChannelId = item.get("authorExternalChannelId")?.asString ?: ""
                        val messageId = item.get("id")?.asString ?: ""
                        
                        val badges = item.getAsJsonArray("authorBadges")
                        val isMod = badges?.any {
                            it.asJsonObject
                                .getAsJsonObject("liveChatAuthorBadgeRenderer")
                                ?.getAsJsonObject("icon")
                                ?.get("iconType")?.asString == "MODERATOR"
                        } ?: false
                        val isOwner = badges?.any {
                            it.asJsonObject
                                .getAsJsonObject("liveChatAuthorBadgeRenderer")
                                ?.getAsJsonObject("icon")
                                ?.get("iconType")?.asString == "OWNER"
                        } ?: false
                        
                        messages.add(YouTubeChatMessage(
                            id = messageId,
                            authorName = author,
                            authorChannelId = authorChannelId,
                            text = messageText,
                            isModerator = isMod,
                            isOwner = isOwner,
                            timestamp = System.currentTimeMillis()
                        ))
                    } catch (_: Exception) {}
                }
            
            Pair(messages, nextContinuation)
        } catch (e: Exception) {
            Log.w(TAG, "Mesaj parse hatası: ${e.message}")
            Pair(emptyList(), null)
        }
    }
    
    // Chat'e mesaj gönder
    fun sendMessage(videoId: String, text: String): Boolean {
        if (text.isBlank()) return false
        
        try {
            Log.d(TAG, "Mesaj gönderiliyor: $text")
            
            // Request body - basitleştirilmiş format
            val body = buildContext().apply {
                // textSegments formatı
                val segments = gson.fromJson("""
                    [{"text":"${text.replace("\"", "\\\"")}"}]
                """.trimIndent(), com.google.gson.JsonArray::class.java)
                
                add("richMessage", gson.fromJson("""
                    {"textSegments":${segments}}
                """.trimIndent(), JsonObject::class.java))
                
                addProperty("clientMessageId", generateClientMessageId())
            }
            
            // Manuel request
            val url = "$INNERTUBE_BASE/live_chat/send_message?key=$innertubeApiKey"
            val requestBody = body.toString().toRequestBody("application/json".toMediaType())
            
            val requestBuilder = Request.Builder()
                .url(url)
                .post(requestBody)
            
            // Headers ekle
            buildHeaders().forEach { (k, v) -> requestBuilder.header(k, v) }
            
            val httpResponse = httpClient.newCall(requestBuilder.build()).execute()
            val responseBody = httpResponse.body?.string()
            
            if (httpResponse.isSuccessful) {
                Log.d(TAG, "✓ Mesaj gönderildi: $text")
                return true
            } else {
                Log.e(TAG, "✗ Mesaj gönderilemedi: ${httpResponse.code}")
                Log.e(TAG, "Response: ${responseBody?.take(500)}")
                return false
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "sendMessage hatası: ${e.message}", e)
            return false
        }
    }
    
    private fun generateClientMessageId(): String {
        return "ytlive-${System.currentTimeMillis()}-${(Math.random() * 1000).toInt()}"
    }
}


// YouTube chat mesajı için özel data class
data class YouTubeChatMessage(
    val id: String,
    val authorName: String,
    val authorChannelId: String,
    val text: String,
    val isModerator: Boolean = false,
    val isOwner: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)
