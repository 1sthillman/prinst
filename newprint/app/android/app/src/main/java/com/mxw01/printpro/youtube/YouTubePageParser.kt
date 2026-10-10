package com.mxw01.printpro.youtube

import org.json.JSONArray
import org.json.JSONObject

object YouTubePageParser {

    fun extractYtInitialData(html: String): JSONObject? {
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
            if (i - from > 80_000_000) return null
        }
        return null
    }

    fun extractInnertubeKey(html: String): String? {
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
                if (ver.length >= 6 && ver.contains('.')) return ver
            }
        }
        return null
    }

    fun extractLiveChatContinuation(ytData: JSONObject, rawHtml: String): String? {
        extractFromKnownPaths(ytData)?.let { return it }
        findContinuationRecursive(ytData, 0)?.let { return it }
        extractContinuationFromString(rawHtml)?.let { return it }
        return null
    }

    private fun extractFromKnownPaths(root: JSONObject): String? {
        try {
            root.obj("contents")
                ?.obj("twoColumnWatchNextResults")
                ?.obj("conversationBar")
                ?.obj("liveChatRenderer")
                ?.arr("continuations")
                ?.firstContinuation()
                ?.let { return it }
        } catch (_: Exception) {}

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
        val marker = "\"continuation\":\""
        var searchFrom = 0
        while (true) {
            val idx = raw.indexOf(marker, searchFrom)
            if (idx < 0) break
            val start = idx + marker.length
            val end   = raw.indexOf('"', start)
            if (end > start) {
                val token = raw.substring(start, end)
                if (token.length > 80) return token
            }
            searchFrom = idx + marker.length
        }
        return null
    }

    fun parsePollResponse(root: JSONObject): PollData {
        val superChats = mutableListOf<ScrapedSuperChat>()
        val normalChats = mutableListOf<ScrapedNormalChat>()
        var nextCont: String? = null
        var timeoutMs = 5000L

        android.util.Log.d("YouTubeParser", "🔍 Poll response parsing başladı")

        val liveChatCont = root
            .obj("continuationContents")
            ?.obj("liveChatContinuation")
            ?: run {
                android.util.Log.w("YouTubeParser", "❌ liveChatContinuation bulunamadı")
                return PollData(emptyList(), emptyList(), null, timeoutMs)
            }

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

        val actions = liveChatCont.arr("actions")
            ?: run {
                android.util.Log.w("YouTubeParser", "❌ Actions array bulunamadı")
                return PollData(superChats, normalChats, nextCont, timeoutMs)
            }

        android.util.Log.d("YouTubeParser", "📋 ${actions.length()} action bulundu")

        for (i in 0 until actions.length()) {
            val item = actions.obj(i)
                ?.obj("addChatItemAction")
                ?.obj("item") ?: continue

            android.util.Log.d("YouTubeParser", "🔍 Action $i işleniyor: ${item.keys().asSequence().toList()}")

            // Super Chat & Super Sticker
            item.obj("liveChatPaidMessageRenderer")?.let { renderer ->
                android.util.Log.d("YouTubeParser", "💰 Super Chat bulundu!")
                parsePaidMessage(renderer)?.let { 
                    superChats.add(it)
                    android.util.Log.d("YouTubeParser", "✅ Super Chat eklendi: ${it.authorName} - ${it.amountText}")
                } ?: android.util.Log.w("YouTubeParser", "❌ Super Chat parse edilemedi")
            }

            item.obj("liveChatPaidStickerRenderer")?.let { renderer ->
                android.util.Log.d("YouTubeParser", "🎨 Super Sticker bulundu!")
                parsePaidSticker(renderer)?.let { 
                    superChats.add(it)
                    android.util.Log.d("YouTubeParser", "✅ Super Sticker eklendi: ${it.authorName} - ${it.amountText}")
                } ?: android.util.Log.w("YouTubeParser", "❌ Super Sticker parse edilemedi")
            }

            // Membership Gift (Üyelik Hediyesi) - Gelişmiş parsing
            item.obj("liveChatMembershipItemRenderer")?.let { renderer ->
                android.util.Log.d("YouTubeParser", "🎁 Membership Item bulundu!")
                parseMembershipGift(renderer)?.let { 
                    superChats.add(it)
                    android.util.Log.d("YouTubeParser", "✅ Membership Gift eklendi: ${it.authorName} - ${it.amountText}")
                } ?: android.util.Log.w("YouTubeParser", "❌ Membership Gift parse edilemedi")
            }
                
            // Üyelik Hediyesi Satın Alma (Gift Purchase)
            item.obj("liveChatSponsorshipsGiftPurchaseAnnouncementRenderer")?.let { renderer ->
                android.util.Log.d("YouTubeParser", "🎁 Gift Purchase bulundu!")
                parseMembershipGiftPurchase(renderer)?.let { 
                    superChats.add(it)
                    android.util.Log.d("YouTubeParser", "✅ Gift Purchase eklendi: ${it.authorName} - ${it.amountText}")
                } ?: android.util.Log.w("YouTubeParser", "❌ Gift Purchase parse edilemedi")
            }

            // Normal Chat Messages
            item.obj("liveChatTextMessageRenderer")?.let { renderer ->
                parseNormalMessage(renderer)?.let { 
                    normalChats.add(it)
                    android.util.Log.v("YouTubeParser", "💬 Normal chat eklendi: ${it.authorName}")
                }
            }
                
            // Üye Rozeti Mesajları (Member Messages)
            item.obj("liveChatMembershipItemRenderer")?.let { renderer ->
                parseMembershipMessage(renderer)?.let { 
                    normalChats.add(it)
                    android.util.Log.d("YouTubeParser", "🎖️ Member message eklendi: ${it.authorName}")
                }
            }
        }

        android.util.Log.d("YouTubeParser", "📊 Parse tamamlandı - SuperChats: ${superChats.size}, NormalChats: ${normalChats.size}")
        return PollData(superChats, normalChats, nextCont, timeoutMs)
    }

    private fun parsePaidMessage(r: JSONObject): ScrapedSuperChat? = try {
        android.util.Log.d("YouTubeParser", "🔍 parsePaidMessage başladı - JSON keys: ${r.keys().asSequence().toList()}")
        
        val id         = r.optString("id").takeIf { it.isNotEmpty() } ?: run {
            android.util.Log.w("YouTubeParser", "❌ Super Chat ID bulunamadı")
            return null
        }
        val author     = r.obj("authorName")?.optString("simpleText") ?: "İsimsiz"
        val channelId  = r.optString("authorExternalChannelId")
        val amountText = r.obj("purchaseAmountText")?.optString("simpleText")
            ?.takeIf { it.isNotEmpty() } ?: run {
            android.util.Log.w("YouTubeParser", "❌ Super Chat amount text bulunamadı - purchaseAmountText: ${r.obj("purchaseAmountText")}")
            return null
        }
        
        android.util.Log.d("YouTubeParser", "💰 Super Chat parse ediliyor - Author: $author, Amount: $amountText")
        
        val convertedAmount = CurrencyConverter.fromAmountText(amountText)
        android.util.Log.d("YouTubeParser", "💱 Currency conversion - Input: '$amountText' → Output: $convertedAmount TL")
        
        val message    = r.obj("message")?.let { extractRunsText(it) } ?: ""
        val avatarUrl  = r.obj("authorPhoto")?.arr("thumbnails")
            ?.obj(0)?.optString("url") ?: ""
        val bgColor    = r.optLong("headerBackgroundColor", 0xFF1565C0L)
        val ts         = r.optString("timestampUsec", "0")
        
        val result = ScrapedSuperChat(id, author, channelId, amountText, convertedAmount, message, avatarUrl, bgColor, ts, "superchat")
        android.util.Log.d("YouTubeParser", "✅ Super Chat başarıyla parse edildi: $author - $amountText (${convertedAmount} TL)")
        result
    } catch (e: Exception) { 
        android.util.Log.e("YouTubeParser", "❌ Super Chat parse hatası: ${e.message}", e)
        null 
    }

    private fun parsePaidSticker(r: JSONObject): ScrapedSuperChat? = try {
        android.util.Log.d("YouTubeParser", "🎨 parsePaidSticker başladı - JSON keys: ${r.keys().asSequence().toList()}")
        
        val id         = r.optString("id").takeIf { it.isNotEmpty() } ?: run {
            android.util.Log.w("YouTubeParser", "❌ Super Sticker ID bulunamadı")
            return null
        }
        val author     = r.obj("authorName")?.optString("simpleText") ?: "İsimsiz"
        val channelId  = r.optString("authorExternalChannelId")
        val amountText = r.obj("purchaseAmountText")?.optString("simpleText")
            ?.takeIf { it.isNotEmpty() } ?: run {
            android.util.Log.w("YouTubeParser", "❌ Super Sticker amount text bulunamadı - purchaseAmountText: ${r.obj("purchaseAmountText")}")
            return null
        }
        
        android.util.Log.d("YouTubeParser", "🎨 Super Sticker parse ediliyor - Author: $author, Amount: $amountText")
        
        val convertedAmount = CurrencyConverter.fromAmountText(amountText)
        android.util.Log.d("YouTubeParser", "💱 Currency conversion - Input: '$amountText' → Output: $convertedAmount TL")
        
        val avatarUrl  = r.obj("authorPhoto")?.arr("thumbnails")
            ?.obj(0)?.optString("url") ?: ""
            
        val result = ScrapedSuperChat(id, author, channelId, amountText, convertedAmount, "[Super Sticker]", avatarUrl, r.optLong("backgroundColor", 0xFF1565C0L), r.optString("timestampUsec", "0"), "supersticker")
        android.util.Log.d("YouTubeParser", "✅ Super Sticker başarıyla parse edildi: $author - $amountText (${convertedAmount} TL)")
        result
    } catch (e: Exception) { 
        android.util.Log.e("YouTubeParser", "❌ Super Sticker parse hatası: ${e.message}", e)
        null 
    }

    private fun parseMembershipGift(r: JSONObject): ScrapedSuperChat? = try {
        val id = r.optString("id").takeIf { it.isNotEmpty() } ?: return null
        val author = r.obj("authorName")?.optString("simpleText") ?: "İsimsiz"
        val channelId = r.optString("authorExternalChannelId")
        val avatarUrl = r.obj("authorPhoto")?.arr("thumbnails")
            ?.obj(0)?.optString("url") ?: ""
        
        // Gelişmiş üyelik hediyesi parsing
        val headerText = r.obj("headerPrimaryText")?.let { extractRunsText(it) } ?: ""
        val subText = r.obj("headerSubtext")?.let { extractRunsText(it) } ?: ""
        val fullText = "$headerText $subText"
        
        // Hediye edilen üyelik sayısını bul (örn. "5 üyelik hediye etti")
        val countRegex = Regex("(\\d+)")
        val count = countRegex.find(fullText)?.groupValues?.get(1)?.toIntOrNull() ?: 1
        val amountTL = count * 15.0 // 1 üyelik = 15 TL
        val amountText = "${count}x Üyelik Hediyesi"
        
        val message = "[Üyelik Hediyesi] $fullText"
        
        ScrapedSuperChat(
            id, author, channelId, amountText, amountTL, message, avatarUrl,
            0xFF0F9D58L, // Yeşil renk - üyelik rengi
            r.optString("timestampUsec", "0"), 
            "membership_gift"
        )
    } catch (_: Exception) { null }

    private fun parseMembershipGiftPurchase(r: JSONObject): ScrapedSuperChat? = try {
        val id = r.optString("id").takeIf { it.isNotEmpty() } ?: return null
        val author = r.obj("authorName")?.optString("simpleText") ?: "İsimsiz"
        val channelId = r.optString("authorExternalChannelId")
        val avatarUrl = r.obj("authorPhoto")?.arr("thumbnails")
            ?.obj(0)?.optString("url") ?: ""

        // Hediye edilen üyelik sayısını bul
        val header = r.obj("header")
            ?.obj("liveChatSponsorshipsHeaderRenderer")
        val primaryText = header?.obj("primaryText")?.let { extractRunsText(it) } ?: ""

        // Kaç aylık üyelik? Metinden çıkar (1 üyelik = 15 TL sabit)
        val countRegex = Regex("(\\d+)")
        val count = countRegex.find(primaryText)?.groupValues?.get(1)?.toIntOrNull() ?: 1
        val amountTL = count * 15.0
        val amountText = "${count}x Üyelik Hediyesi"

        ScrapedSuperChat(
            id, author, channelId, amountText, amountTL, "[Üyelik Hediyesi] $primaryText", avatarUrl,
            0xFF0F9D58L, // Yeşil — üyelik rengi
            r.optString("timestampUsec", "0"),
            "membership_gift_purchase"
        )
    } catch (_: Exception) { null }

    private fun parseMembershipMessage(r: JSONObject): ScrapedNormalChat? = try {
        val id = r.optString("id").takeIf { it.isNotEmpty() } ?: return null
        val author = r.obj("authorName")?.optString("simpleText") ?: return null
        val channelId = r.optString("authorExternalChannelId")
        
        // Üyelik mesajını analiz et
        val headerText = r.obj("headerPrimaryText")?.let { extractRunsText(it) } ?: ""
        val subText = r.obj("headerSubtext")?.let { extractRunsText(it) } ?: ""
        val fullText = "$headerText $subText".lowercase()
        
        android.util.Log.d("YouTubeParser", "🎖️ Membership message analizi - Author: $author, Text: '$fullText'")
        
        // Üyelik yenileme kontrolü (aydır, yıldır, months, years vb.)
        val isRenewal = fullText.contains("aydır") || fullText.contains("yıldır") || 
                       fullText.contains("months") || fullText.contains("years") ||
                       fullText.contains("member for") || fullText.contains("üye")
        
        val message = if (isRenewal) {
            "🔄 Üyelik yeniledi: $headerText $subText"
        } else {
            "🎖️ Yeni üye oldu: $headerText $subText"
        }
        
        val avatarUrl = r.obj("authorPhoto")?.arr("thumbnails")
            ?.obj(0)?.optString("url") ?: ""
        
        android.util.Log.d("YouTubeParser", "🎖️ Membership type - Renewal: $isRenewal, Message: '$message'")
        
        ScrapedNormalChat(
            id, author, channelId, message, avatarUrl, 
            r.optString("timestampUsec", "0"), true, isRenewal
        )
    } catch (_: Exception) { null }
    private fun parseNormalMessage(r: JSONObject): ScrapedNormalChat? {
        return try {
            val id = r.optString("id").takeIf { it.isNotEmpty() } ?: return null
            val author = r.obj("authorName")?.optString("simpleText") ?: return null
            val channelId = r.optString("authorExternalChannelId")
            val message = r.obj("message")?.let { extractRunsText(it) } ?: return null
            if (message.isEmpty()) return null
            val avatarUrl = r.obj("authorPhoto")?.arr("thumbnails")
                ?.obj(0)?.optString("url") ?: ""
            val ts = r.optString("timestampUsec", "0")
            
            ScrapedNormalChat(id, author, channelId, message, avatarUrl, ts, false)
        } catch (_: Exception) { 
            null 
        }
    }

    private fun extractRunsText(msg: JSONObject): String {
        val runs = msg.arr("runs") ?: return msg.optString("simpleText", "")
        return buildString {
            for (i in 0 until runs.length()) {
                append(runs.obj(i)?.optString("text", "") ?: "")
            }
        }.trim()
    }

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

    data class PollData(
        val superChats: List<ScrapedSuperChat>,
        val normalChats: List<ScrapedNormalChat>,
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
        val avatarUrl: String,
        val headerBackgroundColor: Long,
        val timestampUsec: String,
        val type: String
    )

    data class ScrapedNormalChat(
        val id: String,
        val authorName: String,
        val authorChannelId: String?,
        val message: String,
        val avatarUrl: String?,
        val timestampUsec: String,
        val isMember: Boolean = false,
        val isRenewal: Boolean = false // Üyelik yenileme mi?
    )
}