package com.mxw01.printpro.youtube

/**
 * YouTube URL parser - video ID, @handle, channel ID çıkarır
 */
object LiveUrlParser {

    data class ParseResult(
        val videoId: String? = null,
        val handle: String? = null,
        val channelId: String? = null,
        val isValid: Boolean = false
    )

    fun parse(url: String): ParseResult {
        val trimmed = url.trim()
        
        // Video ID direkt
        val videoId = extractVideoId(trimmed)
        if (videoId != null) {
            return ParseResult(videoId = videoId, isValid = true)
        }
        
        // @handle
        val handleMatch = Regex("@([\\w-]+)").find(trimmed)
        if (handleMatch != null) {
            return ParseResult(handle = handleMatch.groupValues[1], isValid = true)
        }
        
        // Channel ID
        val channelMatch = Regex("/channel/([\\w-]+)").find(trimmed)
        if (channelMatch != null) {
            return ParseResult(channelId = channelMatch.groupValues[1], isValid = true)
        }
        
        return ParseResult(isValid = false)
    }

    fun extractVideoId(url: String): String? {
        // youtube.com/watch?v=VIDEO_ID
        Regex("[?&]v=([\\w-]{11})").find(url)?.let {
            return it.groupValues[1]
        }
        
        // youtu.be/VIDEO_ID
        Regex("youtu\\.be/([\\w-]{11})").find(url)?.let {
            return it.groupValues[1]
        }
        
        // youtube.com/live/VIDEO_ID
        Regex("/live/([\\w-]{11})").find(url)?.let {
            return it.groupValues[1]
        }
        
        return null
    }
}
