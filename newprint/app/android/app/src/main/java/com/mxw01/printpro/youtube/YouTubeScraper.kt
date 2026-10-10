package com.mxw01.printpro.youtube

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class YouTubeScraper {

    companion object {
        private const val FALLBACK_API_KEY     = "AIzaSyAO_FJ2SlqU8Q4STEHLGCilw_Y9_11qcW8"
        private const val FALLBACK_CLIENT_VER  = "2.20240101.00.00"
        private const val BASE                 = "https://www.youtube.com"
        private val JSON_TYPE                  = "application/json; charset=utf-8".toMediaType()

        private val DESKTOP_USER_AGENTS = listOf(
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36",
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/121.0.0.0 Safari/537.36",
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36",
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"
        )
        private var uaIdx = 0
    }

    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    data class PageData(
        val videoId: String,
        val continuation: String,
        val innertubeKey: String,
        val clientVersion: String
    )

    suspend fun resolveVideoId(parsed: LiveUrlParser.ParseResult): String? =
        withContext(Dispatchers.IO) {
            android.util.Log.d("YouTubeScraper", "🔍 resolveVideoId başladı")
            
            if (!parsed.isValid) {
                android.util.Log.e("YouTubeScraper", "❌ Parse sonucu geçersiz")
                return@withContext null
            }
            
            if (parsed.videoId != null) {
                android.util.Log.d("YouTubeScraper", "✓ Video ID direkt bulundu: ${parsed.videoId}")
                return@withContext parsed.videoId
            }

            val path = when {
                parsed.handle    != null -> "/@${parsed.handle}/live"
                parsed.channelId != null -> "/channel/${parsed.channelId}/live"
                else -> {
                    android.util.Log.e("YouTubeScraper", "❌ Ne handle ne channelId var")
                    return@withContext null
                }
            }

            return@withContext try {
                android.util.Log.d("YouTubeScraper", "📍 Redirect takip ediliyor: $BASE$path")
                val req = Request.Builder()
                    .url("$BASE$path")
                    .header("User-Agent", nextUa())
                    .build()
                val finalUrl = http.newCall(req).execute().request.url.toString()
                android.util.Log.d("YouTubeScraper", "✓ Final URL: $finalUrl")
                
                val videoId = LiveUrlParser.extractVideoId(finalUrl)
                if (videoId != null) {
                    android.util.Log.d("YouTubeScraper", "✓ Video ID bulundu: $videoId")
                } else {
                    android.util.Log.e("YouTubeScraper", "❌ Video ID çıkarılamadı")
                }
                videoId
            } catch (e: Exception) {
                android.util.Log.e("YouTubeScraper", "❌ resolveVideoId hatası: ${e.message}", e)
                null
            }
        }

    suspend fun fetchPageData(videoId: String): PageData? = withContext(Dispatchers.IO) {
        android.util.Log.d("YouTubeScraper", "📥 fetchPageData başladı - videoId: $videoId")
        
        val html = fetchDesktopHtml("$BASE/watch?v=$videoId")
        if (html == null) {
            android.util.Log.e("YouTubeScraper", "❌ HTML alınamadı")
            return@withContext null
        }
        
        android.util.Log.d("YouTubeScraper", "✓ HTML alındı - uzunluk: ${html.length}")

        if (!html.contains("var ytInitialData =") && !html.contains("ytInitialData =")) {
            android.util.Log.w("YouTubeScraper", "⚠️ Desktop marker bulunamadı, tekrar deneniyor...")
            val html2 = fetchDesktopHtml("$BASE/watch?v=$videoId")
            if (html2 == null) {
                android.util.Log.e("YouTubeScraper", "❌ İkinci deneme de başarısız")
                return@withContext null
            }
            return@withContext parsePageData(videoId, html2)
        }

        parsePageData(videoId, html)
    }

    private fun parsePageData(videoId: String, html: String): PageData? {
        android.util.Log.d("YouTubeScraper", "🔍 parsePageData başladı")
        
        val ytData = YouTubePageParser.extractYtInitialData(html)
        if (ytData == null) {
            android.util.Log.e("YouTubeScraper", "❌ ytInitialData çıkarılamadı")
            return null
        }
        android.util.Log.d("YouTubeScraper", "✓ ytInitialData parse edildi")
        
        val cont = YouTubePageParser.extractLiveChatContinuation(ytData, html)
        if (cont == null) {
            android.util.Log.e("YouTubeScraper", "❌ Continuation token bulunamadı - Chat kapalı veya yayın aktif değil")
            return null
        }
        android.util.Log.d("YouTubeScraper", "✓ Continuation token alındı: ${cont.take(50)}...")
        
        val key = YouTubePageParser.extractInnertubeKey(html) ?: FALLBACK_API_KEY
        android.util.Log.d("YouTubeScraper", "✓ Innertube key: $key")
        
        val ver = YouTubePageParser.extractClientVersion(html) ?: FALLBACK_CLIENT_VER
        android.util.Log.d("YouTubeScraper", "✓ Client version: $ver")
        
        return PageData(videoId, cont, key, ver)
    }

    suspend fun pollLiveChat(
        continuation: String,
        innertubeKey: String,
        clientVersion: String
    ): YouTubePageParser.PollData? = withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().apply {
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB")
                        put("clientVersion", clientVersion)
                        put("hl", "tr")
                        put("gl", "TR")
                    })
                })
                put("continuation", continuation)
            }.toString().toRequestBody(JSON_TYPE)

            val req = Request.Builder()
                .url("$BASE/youtubei/v1/live_chat/get_live_chat?prettyPrint=false")
                .post(body)
                .header("Content-Type",              "application/json")
                .header("User-Agent",                nextUa())
                .header("X-YouTube-Client-Name",     "1")
                .header("X-YouTube-Client-Version",  clientVersion)
                .header("Origin",                    BASE)
                .header("Referer",                   "$BASE/")
                .header("Accept-Language",           "tr-TR,tr;q=0.9,en;q=0.8")
                .build()

            val response = http.newCall(req).execute()
            if (response.code == 429) {
                android.util.Log.w("YouTubeScraper", "⚠️ Rate limit (429)")
                return@withContext null
            }

            val text = response.body?.string()?.takeIf { it.isNotEmpty() }
            if (text == null) {
                android.util.Log.e("YouTubeScraper", "❌ Poll response boş")
                return@withContext null
            }
            
            val root = JSONObject(text)
            if (root.has("error")) {
                android.util.Log.e("YouTubeScraper", "❌ Poll response error: ${root.optJSONObject("error")}")
                return@withContext null
            }

            YouTubePageParser.parsePollResponse(root)
        } catch (e: Exception) {
            android.util.Log.e("YouTubeScraper", "❌ pollLiveChat hatası: ${e.message}", e)
            null
        }
    }

    private fun fetchDesktopHtml(url: String): String? {
        return try {
            android.util.Log.d("YouTubeScraper", "🌐 HTTP GET: $url")
            
            val req = Request.Builder()
                .url(url)
                .header("User-Agent",      nextUa())
                .header("Accept-Language", "tr-TR,tr;q=0.9,en;q=0.8")
                .header("Accept",          "text/html,application/xhtml+xml,*/*;q=0.8")
                .header("Upgrade-Insecure-Requests", "1")
                .build()
                
            val res = http.newCall(req).execute()
            
            if (!res.isSuccessful) {
                android.util.Log.e("YouTubeScraper", "❌ HTTP hatası: ${res.code} ${res.message}")
                return null
            }
            
            val html = res.body?.string()
            android.util.Log.d("YouTubeScraper", "✓ HTTP başarılı - body uzunluk: ${html?.length ?: 0}")
            html
        } catch (e: Exception) {
            android.util.Log.e("YouTubeScraper", "❌ fetchDesktopHtml hatası: ${e.message}", e)
            null
        }
    }

    @Synchronized private fun nextUa() = DESKTOP_USER_AGENTS[(uaIdx++) % DESKTOP_USER_AGENTS.size]
}
