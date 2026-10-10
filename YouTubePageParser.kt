package com.sthillman.youtubemonitor

import org.json.JSONArray
import org.json.JSONObject

object YouTubePageParser {

    // ─────────────────────────────────────────────────────────
    // 1. ytInitialData çıkarma
    //    Regex YOK — saf karakter sayımı ile JSON bloğu bulunur
    // ─────────────────────────────────────────────────────────
    fun extractYtInitialData(html: String): JSONObject? {
        // Sıralı marker denemeleri — desktop sayfada ilki çalışır
        val markers = listOf(
            "var ytInitialData = ",
            "var ytInitialData=",
            "ytInitialData = ",
            "ytInitialData=",
            "\"ytInitialData\":"
        )
        for (marker in markers) {
            val idx = html.indexOf(marker)
            if (idx < 0) continue
            val jsonStart = html.indexOf('{', idx + marker.length)
            if (jsonStart < 0) continue
            val jsonStr = extractBalancedBraces(html, jsonStart) ?: continue
            return try { JSONObject(jsonStr) } catch (_: Exception) { continue }
        }
        return null
    }

    /**
     * Karakter sayımı ile JSON bloğu bulur.
     * - Regex kullanmaz → timeout yok
     * - String içindeki { } karakterlerini atlar → yanlış kesme yok
     * - 80MB limitli → sonsuz döngü yok
     */
    private fun extractBalancedBraces(text: String, from: Int): String? {
        if (from >= text.length || text[from] != '{') return null
        var depth   = 0
        var inStr   = false
        var escaped = false
        var i       = from
        val len     = text.length

        while (i < len) {
            val c = text[i]
            when {
                escaped        -> escaped = false
                inStr && c == '\\' -> escaped = true
                c == '"'       -> inStr = !inStr
                !inStr && c == '{' -> depth++
                !inStr && c == '}' -> {
                    depth--
                    if (depth == 0) return text.substring(from, i + 1)
                }
            }
            i++
            if (i - from > 80_000_000) return null  // 80MB güvenlik limiti
        }
        return null
    }

    // ─────────────────────────────────────────────────────────
    // 2. Innertube API key
    // ─────────────────────────────────────────────────────────
    fun extractInnertubeKey(html: String): String? {
        // Regex sadece kısa sabit string arar — hiç sorun olmaz
        val patterns = listOf(
            "\"INNERTUBE_API_KEY\":\"",
            "\"innertubeApiKey\":\"",
            "\"INNERTUBE_KEY\":\""
        )
        for (p in patterns) {
            val idx = html.indexOf(p)
            if (idx < 0) continue
            val start = idx + p.length
            val end   = html.indexOf('"', start)
            if (end > start) return html.substring(start, end)
        }
        // AIzaSy... formatında fallback arama
        val aiIdx = html.indexOf("\"AIzaSy")
        if (aiIdx >= 0) {
            val end = html.indexOf('"', aiIdx + 1)
            if (end > aiIdx) return html.substring(aiIdx + 1, end)
        }
        return null
    }

    fun extractClientVersion(html: String): String? {
        val patterns = listOf(
            "\"INNERTUBE_CLIENT_VERSION\":\"",
            "\"clientVersion\":\""
        )
        for (p in patterns) {
            val idx = html.indexOf(p)
            if (idx < 0) continue
            val start = idx + p.length
            val end   = html.indexOf('"', start)
            if (end > start) {
                val ver = html.substring(start, end)
                // Çok kısa veya anlamsız versiyonları atla
                if (ver.length >= 6 && ver.contains('.')) return ver
            }
        }
        return null
    }

    // ─────────────────────────────────────────────────────────
    // 3. Live Chat continuation token — 3 katmanlı
    // ─────────────────────────────────────────────────────────
    fun extractLiveChatContinuation(ytData: JSONObject, rawHtml: String): String? {
        // A) Bilinen JSON yolları
        extractFromKnownPaths(ytData)?.let { return it }

        // B) Recursive JSON tarama
        findContinuationRecursive(ytData, 0)?.let { return it }

        // C) Ham HTML'de string arama (son çare)
        extractContinuationFromString(rawHtml)?.let { return it }

        return null
    }

    private fun extractFromKnownPaths(root: JSONObject): String? {
        // Desktop sayfa yolu
        try {
            root.obj("contents")
                ?.obj("twoColumnWatchNextResults")
                ?.obj("conversationBar")
                ?.obj("liveChatRenderer")
                ?.arr("continuations")
                ?.firstContinuation()
                ?.let { return it }
        } catch (_: Exception) {}

        // MWEB yolu (yedek)
        try {
            root.obj("contents")
                ?.obj("singleColumnWatchNextResults")
                ?.obj("conversationBar")
                ?.obj("liveChatRenderer")
                ?.arr("continuations")
                ?.firstContinuation()
                ?.let { return it }
        } catch (_: Exception) {}

        return null
    }

    private fun findContinuationRecursive(node: Any?, depth: Int): String? {
        if (depth > 20 || node == null) return null
        return when (node) {
            is JSONObject -> {
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val value = node.opt(key) ?: continue
                    if (key == "liveChatRenderer" && value is JSONObject) {
                        value.arr("continuations")?.firstContinuation()?.let { return it }
                    }
                    if (key in setOf("reloadContinuationData", "timedContinuationData", "invalidationContinuationData") && value is JSONObject) {
                        value.optString("continuation").takeIf { it.length > 50 }?.let { return it }
                    }
                    findContinuationRecursive(value, depth + 1)?.let { return it }
                }
                null
            }
            is JSONArray -> {
                for (i in 0 until minOf(node.length(), 30)) {
                    findContinuationRecursive(node.opt(i), depth + 1)?.let { return it }
                }
                null
            }
            else -> null
        }
    }

    private fun extractContinuationFromString(raw: String): String? {
        // "continuation":"TOKEN" — indexOf ile bulur, regex yok
        val marker = "\"continuation\":\""
        var searchFrom = 0
        while (true) {
            val idx = raw.indexOf(marker, searchFrom)
            if (idx < 0) break
            val start = idx + marker.length
            val end   = raw.indexOf('"', start)
            if (end > start) {
                val token = raw.substring(start, end)
                if (token.length > 80) return token  // Kısa token'ları atla
            }
            searchFrom = idx + marker.length
        }
        return null
    }

    // ─────────────────────────────────────────────────────────
    // 4. Poll response parse
    // ─────────────────────────────────────────────────────────
    fun parsePollResponse(root: JSONObject): PollData {
        val superChats = mutableListOf<ScrapedSuperChat>()
        var nextCont: String? = null
        var timeoutMs = 5000L

        val liveChatCont = root
            .obj("continuationContents")
            ?.obj("liveChatContinuation")
            ?: return PollData(emptyList(), null, timeoutMs)

        // Sonraki continuation token
        liveChatCont.arr("continuations")?.let { conts ->
            for (i in 0 until conts.length()) {
                val c = conts.obj(i) ?: continue
                val data = c.obj("timedContinuationData")
                    ?: c.obj("invalidationContinuationData")
                    ?: c.obj("liveChatReplayContinuationData")
                    ?: continue
                val token = data.optString("continuation").takeIf { it.length > 50 } ?: continue
                nextCont  = token
                timeoutMs = data.optLong("timeoutMs", 5000L)
                break
            }
        }

        // Mesajları işle
        val actions = liveChatCont.arr("actions")
            ?: return PollData(superChats, nextCont, timeoutMs)

        for (i in 0 until actions.length()) {
            val item = actions.obj(i)
                ?.obj("addChatItemAction")
                ?.obj("item") ?: continue

            item.obj("liveChatPaidMessageRenderer")
                ?.let { parsePaidMessage(it) }?.let { superChats.add(it) }

            item.obj("liveChatPaidStickerRenderer")
                ?.let { parsePaidSticker(it) }?.let { superChats.add(it) }
        }

        return PollData(superChats, nextCont, timeoutMs)
    }

    private fun parsePaidMessage(r: JSONObject): ScrapedSuperChat? = try {
        val id         = r.optString("id").takeIf { it.isNotEmpty() } ?: return null
        val author     = r.obj("authorName")?.optString("simpleText") ?: "İsimsiz"
        val channelId  = r.optString("authorExternalChannelId")
        val amountText = r.obj("purchaseAmountText")?.optString("simpleText")
            ?.takeIf { it.isNotEmpty() } ?: return null
        val message    = r.obj("message")?.let { extractRunsText(it) } ?: ""
        val bgColor    = r.optLong("headerBackgroundColor", 0xFF1565C0L)
        val ts         = r.optString("timestampUsec", "0")
        ScrapedSuperChat(id, author, channelId, amountText, CurrencyConverter.fromAmountText(amountText), message, bgColor, ts, "superchat")
    } catch (_: Exception) { null }

    private fun parsePaidSticker(r: JSONObject): ScrapedSuperChat? = try {
        val id         = r.optString("id").takeIf { it.isNotEmpty() } ?: return null
        val author     = r.obj("authorName")?.optString("simpleText") ?: "İsimsiz"
        val channelId  = r.optString("authorExternalChannelId")
        val amountText = r.obj("purchaseAmountText")?.optString("simpleText")
            ?.takeIf { it.isNotEmpty() } ?: return null
        ScrapedSuperChat(id, author, channelId, amountText, CurrencyConverter.fromAmountText(amountText), "[Super Sticker]", r.optLong("backgroundColor", 0xFF1565C0L), r.optString("timestampUsec", "0"), "supersticker")
    } catch (_: Exception) { null }

    private fun extractRunsText(msg: JSONObject): String {
        val runs = msg.arr("runs") ?: return ""
        return buildString {
            for (i in 0 until runs.length()) {
                append(runs.obj(i)?.optString("text", "") ?: "")
            }
        }.trim()
    }

    // ─────────────────────────────────────────────────────────
    // Extension yardımcılar
    // ─────────────────────────────────────────────────────────
    private fun JSONObject.obj(key: String) = optJSONObject(key)
    private fun JSONObject.arr(key: String) = optJSONArray(key)
    private fun JSONArray.obj(i: Int)       = optJSONObject(i)

    private fun JSONArray.firstContinuation(): String? {
        for (i in 0 until length()) {
            val o = obj(i) ?: continue
            val token =
                o.obj("reloadContinuationData")?.optString("continuation")?.takeIf { it.length > 50 }
                ?: o.obj("timedContinuationData")?.optString("continuation")?.takeIf { it.length > 50 }
                ?: o.obj("invalidationContinuationData")?.optString("continuation")?.takeIf { it.length > 50 }
            if (token != null) return token
        }
        return null
    }

    // ─────────────────────────────────────────────────────────
    // Data sınıfları
    // ─────────────────────────────────────────────────────────
    data class PollData(
        val superChats: List<ScrapedSuperChat>,
        val nextContinuation: String?,
        val timeoutMs: Long
    )

    data class ScrapedSuperChat(
        val id: String,
        val authorName: String,
        val authorChannelId: String,
        val amountText: String,
        val amountTL: Double,
        val message: String,
        val headerBackgroundColor: Long,
        val timestampUsec: String,
        val type: String
    )
}
