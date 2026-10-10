package com.mxw01.printpro.chatbot

import android.util.Log
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * YouTube Internal API (InnerTube) - OAuth/API Key gerektirmez!
 * 
 * Nasıl çalışır:
 * 1. Video HTML'ini parse et, continuation token al
 * 2. Continuation ile chat mesajlarını oku
 * 3. SAPISID cookie ile SAPISIDHASH oluştur
 * 4. Internal API ile mesaj gönder
 */
class YouTubeInternalApi {
    
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
    
    private val TAG = "YouTubeInternalApi"
    
    // YouTube Internal API endpoint
    private val INNERTUBE_API_URL = "https://www.youtube.com/youtubei/v1/live_chat/get_live_chat"
    private val SEND_MESSAGE_URL = "https://www.youtube.com/youtubei/v1/live_chat/send_message"
    
    // API Key (public, herkes kullanabilir)
    private val API_KEY = "AIzaSyAO_FJ2SlqU8Q4STEHLGCilw_Y9_11qcW8"
    
    private var sapisidCookie: String? = null
    private var apiKey: String? = null
    private var clientVersion: String = "2.20240101.00.00"
    
    /**
     * Video ID'den continuation token al
     * Alternatif yöntem: Direkt live chat sayfasını kullan
     */
    suspend fun getInitialContinuation(videoId: String): Pair<String, String>? {
        return try {
            // Önce normal watch sayfasını dene
            var result = tryGetContinuationFromWatch(videoId)
            
            // Başarısız olursa live chat popup sayfasını dene
            if (result == null) {
                Log.d(TAG, "Watch sayfasindan alinamadi, live chat popup deneniyor...")
                result = tryGetContinuationFromLiveChat(videoId)
            }
            
            result
        } catch (e: Exception) {
            Log.e(TAG, "Continuation token alinamadi: ${e.message}", e)
            null
        }
    }
    
    /**
     * Normal watch sayfasından continuation al
     */
    private suspend fun tryGetContinuationFromWatch(videoId: String): Pair<String, String>? {
        return try {
            val url = "https://www.youtube.com/watch?v=$videoId"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .build()
            
            val response = client.newCall(request).execute()
            val html = response.body?.string() ?: return null
            
            // SAPISID cookie'sini kaydet
            response.headers("Set-Cookie").forEach { cookie ->
                if (cookie.startsWith("SAPISID=")) {
                    sapisidCookie = cookie.split(";")[0].split("=")[1]
                    Log.d(TAG, "SAPISID cookie bulundu")
                }
            }
            
            parseContinuationFromHtml(html, videoId)
        } catch (e: Exception) {
            Log.e(TAG, "Watch sayfasi parse hatasi: ${e.message}")
            null
        }
    }
    
    /**
     * Live chat popup sayfasından continuation al
     */
    private suspend fun tryGetContinuationFromLiveChat(videoId: String): Pair<String, String>? {
        return try {
            val url = "https://www.youtube.com/live_chat?is_popout=1&v=$videoId"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .build()
            
            val response = client.newCall(request).execute()
            val html = response.body?.string() ?: return null
            
            // SAPISID cookie'sini kaydet
            response.headers("Set-Cookie").forEach { cookie ->
                if (cookie.startsWith("SAPISID=")) {
                    sapisidCookie = cookie.split(";")[0].split("=")[1]
                    Log.d(TAG, "SAPISID cookie bulundu (live chat)")
                }
            }
            
            parseContinuationFromHtml(html, videoId)
        } catch (e: Exception) {
            Log.e(TAG, "Live chat sayfasi parse hatasi: ${e.message}")
            null
        }
    }
    
    /**
     * HTML'den continuation parse et
     */
    private fun parseContinuationFromHtml(html: String, videoId: String): Pair<String, String>? {
        return try {
            // ytInitialData'dan continuation token al
            val ytInitialDataRegex = "var ytInitialData = (\\{.*?\\});".toRegex()
            val match = ytInitialDataRegex.find(html)
            
            if (match == null) {
                Log.e(TAG, "ytInitialData bulunamadi")
                return null
            }
            
            val jsonStr = match.groupValues[1]
            val json = JSONObject(jsonStr)
            
            Log.d(TAG, "ytInitialData parse edildi")
            
            // Live chat renderer bul - birden fazla yol dene
            var contents: JSONObject? = null
            
            // Yol 1: twoColumnWatchNextResults -> conversationBar -> liveChatRenderer
            contents = json.optJSONObject("contents")
                ?.optJSONObject("twoColumnWatchNextResults")
                ?.optJSONObject("conversationBar")
                ?.optJSONObject("liveChatRenderer")
            
            // Yol 2: twoColumnWatchNextResults -> results -> results -> contents
            if (contents == null) {
                val results = json.optJSONObject("contents")
                    ?.optJSONObject("twoColumnWatchNextResults")
                    ?.optJSONObject("results")
                    ?.optJSONObject("results")
                    ?.optJSONArray("contents")
                
                if (results != null) {
                    for (i in 0 until results.length()) {
                        val item = results.optJSONObject(i)
                        val renderer = item?.optJSONObject("itemSectionRenderer")
                            ?.optJSONArray("contents")
                            ?.optJSONObject(0)
                            ?.optJSONObject("liveChatRenderer")
                        
                        if (renderer != null) {
                            contents = renderer
                            break
                        }
                    }
                }
            }
            
            // Yol 3: Direkt liveChatRenderer ara
            if (contents == null) {
                val liveChatRegex = "\"liveChatRenderer\":\\{(.*?)\\}".toRegex()
                val liveChatMatch = liveChatRegex.find(html)
                if (liveChatMatch != null) {
                    try {
                        contents = JSONObject("{${liveChatMatch.groupValues[1]}}")
                    } catch (e: Exception) {
                        Log.e(TAG, "liveChatRenderer parse hatasi: ${e.message}")
                    }
                }
            }
            
            if (contents == null) {
                Log.e(TAG, "Live chat bulunamadi - video canli degil olabilir")
                Log.d(TAG, "HTML ilk 500 karakter: ${html.take(500)}")
                return null
            }
            
            Log.d(TAG, "Live chat renderer bulundu")
            
            // Live chat ID'yi kaydet
            val liveChatId = contents.optString("liveChatId")
            if (liveChatId.isNotEmpty()) {
                Log.d(TAG, "Live chat ID bulundu: ${liveChatId.take(20)}...")
            }
            
            // Continuation token - birden fazla yol dene
            var continuation: String? = null
            
            // Yol 1: continuations array
            val continuations = contents.optJSONArray("continuations")
            if (continuations != null && continuations.length() > 0) {
                val cont = continuations.optJSONObject(0)
                continuation = cont?.optJSONObject("invalidationContinuationData")
                    ?.optString("continuation")
                    ?: cont?.optJSONObject("timedContinuationData")?.optString("continuation")
            }
            
            // Yol 2: header içinde
            if (continuation == null) {
                continuation = contents.optJSONObject("header")
                    ?.optJSONObject("liveChatHeaderRenderer")
                    ?.optString("viewSelector")
            }
            
            // Yol 3: HTML'den direkt continuation ara
            if (continuation == null) {
                val continuationRegex = "\"continuation\":\"([^\"]+)\"".toRegex()
                val continuationMatch = continuationRegex.find(html)
                continuation = continuationMatch?.groupValues?.get(1)
            }
            
            if (continuation == null || continuation.isEmpty()) {
                Log.e(TAG, "Continuation token bulunamadi")
                return null
            }
            
            // API key
            val apiKeyRegex = "\"INNERTUBE_API_KEY\":\"(.*?)\"".toRegex()
            val apiKeyMatch = apiKeyRegex.find(html)
            apiKey = apiKeyMatch?.groupValues?.get(1) ?: API_KEY
            
            // Client version
            val versionRegex = "\"clientVersion\":\"(.*?)\"".toRegex()
            val versionMatch = versionRegex.find(html)
            clientVersion = versionMatch?.groupValues?.get(1) ?: clientVersion
            
            Pair(continuation, liveChatId)
        } catch (e: Exception) {
            Log.e(TAG, "HTML parse hatasi: ${e.message}")
            null
        }
    }
    
    /**
     * Live chat ID'yi kaydet
     * (Deprecated - artık getInitialContinuation içinde alınıyor)
     */
    @Deprecated("No longer needed")
    fun setLiveChatId(chatId: String) {
        // Bu fonksiyon artık gerekli değil
    }
    
    /**
     * Chat mesajlarını oku
     */
    suspend fun getChatMessages(continuation: String): ChatResponse? {
        return try {
            val url = "$INNERTUBE_API_URL?key=${apiKey ?: API_KEY}"
            
            val requestBody = JSONObject().apply {
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB")
                        put("clientVersion", clientVersion)
                    })
                })
                put("continuation", continuation)
            }
            
            val request = Request.Builder()
                .url(url)
                .post(requestBody.toString().toRequestBody("application/json".toMediaType()))
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .header("X-Origin", "https://www.youtube.com")
                .build()
            
            val response = client.newCall(request).execute()
            val responseBody = response.body?.string() ?: return null
            
            parseChatResponse(responseBody)
        } catch (e: Exception) {
            Log.e(TAG, "Chat mesajlari alinamadi: ${e.message}", e)
            null
        }
    }
    
    /**
     * Chat'e mesaj gönder
     * NOT: Mesaj göndermek için SAPISID cookie gerekli
     * Bu cookie kullanıcının YouTube'da oturum açmış olması gerektirir
     */
    suspend fun sendMessage(liveChatId: String, message: String): Boolean {
        return try {
            // SAPISID cookie kontrolü - şimdilik sadece uyarı ver
            if (sapisidCookie == null) {
                Log.w(TAG, "SAPISID cookie bulunamadi - mesaj gonderme calisiyor ama basarisiz olabilir")
                // Devam et, belki başka bir yöntemle çalışır
            }
            
            val url = "$SEND_MESSAGE_URL?key=${apiKey ?: API_KEY}"
            
            val requestBody = JSONObject().apply {
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB")
                        put("clientVersion", clientVersion)
                    })
                })
                put("params", liveChatId)
                put("richMessage", JSONObject().apply {
                    put("textSegments", org.json.JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", message)
                        })
                    })
                })
            }
            
            val requestBuilder = Request.Builder()
                .url(url)
                .post(requestBody.toString().toRequestBody("application/json".toMediaType()))
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .header("X-Origin", "https://www.youtube.com")
                .header("Content-Type", "application/json")
            
            // SAPISID varsa authorization ekle
            if (sapisidCookie != null) {
                val authorization = generateSapisidHash(sapisidCookie!!)
                requestBuilder.header("Authorization", authorization)
            }
            
            val request = requestBuilder.build()
            val response = client.newCall(request).execute()
            val success = response.isSuccessful
            
            if (success) {
                Log.d(TAG, "Mesaj gonderildi: $message")
            } else {
                Log.e(TAG, "Mesaj gonderilemedi: ${response.code} - ${response.body?.string()}")
            }
            
            success
        } catch (e: Exception) {
            Log.e(TAG, "Mesaj gonderme hatasi: ${e.message}", e)
            false
        }
    }
    
    /**
     * SAPISIDHASH oluştur
     * Format: SAPISIDHASH <timestamp>_<hash>
     * hash = SHA1(timestamp + " " + SAPISID + " " + origin)
     */
    private fun generateSapisidHash(sapisid: String): String {
        val timestamp = System.currentTimeMillis() / 1000
        val origin = "https://www.youtube.com"
        val data = "$timestamp $sapisid $origin"
        
        val hash = sha1(data)
        return "SAPISIDHASH ${timestamp}_$hash"
    }
    
    /**
     * SHA1 hash
     */
    private fun sha1(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-1").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
    
    /**
     * Chat response parse et
     */
    private fun parseChatResponse(responseBody: String): ChatResponse {
        val json = JSONObject(responseBody)
        val messages = mutableListOf<ChatMessage>()
        var newContinuation: String? = null
        
        try {
            val continuationContents = json.optJSONObject("continuationContents")
                ?.optJSONObject("liveChatContinuation")
            
            // Mesajları parse et
            val actions = continuationContents?.optJSONArray("actions")
            if (actions != null) {
                for (i in 0 until actions.length()) {
                    val action = actions.optJSONObject(i)
                    val item = action?.optJSONObject("addChatItemAction")
                        ?.optJSONObject("item")
                    
                    val renderer = item?.optJSONObject("liveChatTextMessageRenderer")
                    if (renderer != null) {
                        val author = renderer.optJSONObject("authorName")
                            ?.optString("simpleText") ?: ""
                        
                        val messageRuns = renderer.optJSONObject("message")
                            ?.optJSONArray("runs")
                        
                        val messageText = if (messageRuns != null) {
                            (0 until messageRuns.length()).joinToString("") {
                                messageRuns.optJSONObject(it)?.optString("text") ?: ""
                            }
                        } else ""
                        
                        val timestamp = renderer.optString("timestampUsec", "0").toLongOrNull() ?: 0L
                        
                        messages.add(ChatMessage(
                            author = author,
                            message = messageText,
                            timestamp = timestamp / 1000,
                            isModerator = renderer.has("authorBadges"),
                            isMember = false,
                            isVerified = false
                        ))
                    }
                }
            }
            
            // Yeni continuation
            val continuations = continuationContents?.optJSONArray("continuations")
            if (continuations != null && continuations.length() > 0) {
                val cont = continuations.optJSONObject(0)
                newContinuation = cont?.optJSONObject("invalidationContinuationData")
                    ?.optString("continuation")
                    ?: cont?.optJSONObject("timedContinuationData")?.optString("continuation")
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "Chat response parse hatasi: ${e.message}", e)
        }
        
        return ChatResponse(messages, newContinuation ?: "")
    }
}

data class ChatResponse(
    val messages: List<ChatMessage>,
    val continuation: String
)
