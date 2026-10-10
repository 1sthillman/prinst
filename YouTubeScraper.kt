package com.sthillman.youtubemonitor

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

        // ÖNEMLİ: Mutlaka DESKTOP User-Agent kullan.
        // Mobil UA → YouTube MWEB sayfası döner → ytInitialData escaped string olarak gelir → parse başarısız
        // Desktop UA → ytInitialData direkt JS variable olarak gelir → parse başarılı
        private val DESKTOP_USER_AGENTS = listOf(
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36",
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/121.0.0.0 Safari/537.36",
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36",
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36",
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:123.0) Gecko/20100101 Firefox/123.0"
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

    // ─────────────────────────────────────────────────────────
    // URL → Video ID
    // ─────────────────────────────────────────────────────────
    suspend fun resolveVideoId(parsed: LiveUrlParser.ParseResult): String? =
        withContext(Dispatchers.IO) {
            if (!parsed.isValid) return@withContext null
            if (parsed.videoId != null) return@withContext parsed.videoId

            val path = when {
                parsed.handle    != null -> "/@${parsed.handle}/live"
                parsed.channelId != null -> "/channel/${parsed.channelId}/live"
                else -> return@withContext null
            }

            return@withContext try {
                val req = Request.Builder()
                    .url("$BASE$path")
                    .header("User-Agent", nextUa())
                    .build()
                val finalUrl = http.newCall(req).execute().request.url.toString()
                LiveUrlParser.extractVideoId(finalUrl)
            } catch (_: Exception) { null }
        }

    // ─────────────────────────────────────────────────────────
    // Video ID → PageData
    // ─────────────────────────────────────────────────────────
    suspend fun fetchPageData(videoId: String): PageData? = withContext(Dispatchers.IO) {
        val html = fetchDesktopHtml("$BASE/watch?v=$videoId") ?: return@withContext null

        // Kontrol: Desktop sayfası mı geldi?
        // Desktop sayfada "var ytInitialData = " geçmeli
        // MWEB'de bu marker yok veya farklı formatta
        if (!html.contains("var ytInitialData =") && !html.contains("ytInitialData =")) {
            // Tekrar dene — farklı UA ile
            val html2 = fetchDesktopHtml("$BASE/watch?v=$videoId") ?: return@withContext null
            return@withContext parsePageData(videoId, html2)
        }

        parsePageData(videoId, html)
    }

    private fun parsePageData(videoId: String, html: String): PageData? {
        val ytData = YouTubePageParser.extractYtInitialData(html) ?: return null
        val cont   = YouTubePageParser.extractLiveChatContinuation(ytData, html) ?: return null
        val key    = YouTubePageParser.extractInnertubeKey(html) ?: FALLBACK_API_KEY
        val ver    = YouTubePageParser.extractClientVersion(html) ?: FALLBACK_CLIENT_VER
        return PageData(videoId, cont, key, ver)
    }

    // ─────────────────────────────────────────────────────────
    // Live chat poll
    // ─────────────────────────────────────────────────────────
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
            if (response.code == 429) return@withContext null

            val text = response.body?.string()?.takeIf { it.isNotEmpty() } ?: return@withContext null
            val root = JSONObject(text)
            if (root.has("error")) return@withContext null

            YouTubePageParser.parsePollResponse(root)
        } catch (_: Exception) { null }
    }

    // ─────────────────────────────────────────────────────────
    // DESKTOP HTML fetch — mobil UA asla kullanma
    // ─────────────────────────────────────────────────────────
    fun fetchDesktopHtml(url: String): String? = try {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent",      nextUa())           // Desktop UA
            .header("Accept-Language", "tr-TR,tr;q=0.9,en;q=0.8")
            .header("Accept",          "text/html,application/xhtml+xml,*/*;q=0.8")
            // YouTube'a desktop sayfası istediğimizi söyle
            .header("Upgrade-Insecure-Requests", "1")
            .build()
        val res = http.newCall(req).execute()
        if (res.isSuccessful) res.body?.string() else null
    } catch (_: Exception) { null }

    @Synchronized private fun nextUa() = DESKTOP_USER_AGENTS[(uaIdx++) % DESKTOP_USER_AGENTS.size]
}
