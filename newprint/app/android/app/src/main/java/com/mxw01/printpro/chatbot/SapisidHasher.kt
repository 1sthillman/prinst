package com.mxw01.printpro.chatbot

import java.security.MessageDigest

object SapisidHasher {
    private const val ORIGIN = "https://www.youtube.com"
    
    /**
     * YouTube'un Authorization header'ı için SAPISIDHASH üretir.
     * Format: "SAPISIDHASH {timestamp}_{sha1(timestamp SAPISID ORIGIN)}"
     */
    fun generate(sapisid: String): String {
        val timestamp = System.currentTimeMillis() / 1000
        val toHash = "$timestamp $sapisid $ORIGIN"
        val sha1 = MessageDigest.getInstance("SHA-1")
            .digest(toHash.toByteArray())
            .joinToString("") { "%02x".format(it) }
        return "SAPISIDHASH ${timestamp}_${sha1}"
    }
}
