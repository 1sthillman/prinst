package com.mxw01.printpro.chatbot

import com.google.gson.Gson
import java.io.File

data class YoutubeCookies(
    val SID: String = "",
    val HSID: String = "",
    val SSID: String = "",
    val APISID: String = "",
    val SAPISID: String = "",
    val LOGIN_INFO: String = "",
    val SIDCC: String = "",
    val SECURE_3PSID: String = "",      // __Secure-3PSID
    val SECURE_3PAPISID: String = "",   // __Secure-3PAPISID
    val YSC: String = "",
    val VISITOR_INFO1_LIVE: String = "",
    val PREF: String = ""
) {
    // Backward compatibility - küçük harfle erişim
    val sid: String get() = SID
    val hsid: String get() = HSID
    val ssid: String get() = SSID
    val apisid: String get() = APISID
    val sapisid: String get() = SAPISID
    
    fun isValid() = SAPISID.isNotBlank() && SID.isNotBlank()
    
    // YouTube'un beklediği Cookie header formatı
    fun toCookieHeader(): String = buildString {
        append("SID=$SID; ")
        append("HSID=$HSID; ")
        append("SSID=$SSID; ")
        append("APISID=$APISID; ")
        append("SAPISID=$SAPISID; ")
        append("LOGIN_INFO=$LOGIN_INFO; ")
        append("SIDCC=$SIDCC; ")
        if (SECURE_3PSID.isNotBlank()) append("__Secure-3PSID=$SECURE_3PSID; ")
        if (SECURE_3PAPISID.isNotBlank()) append("__Secure-3PAPISID=$SECURE_3PAPISID; ")
        if (YSC.isNotBlank()) append("YSC=$YSC; ")
        if (VISITOR_INFO1_LIVE.isNotBlank()) append("VISITOR_INFO1_LIVE=$VISITOR_INFO1_LIVE; ")
    }
}

class CookieStore(private val file: File) {
    private val gson = Gson()
    
    fun save(cookies: YoutubeCookies) {
        file.writeText(gson.toJson(cookies))
    }
    
    fun load(): YoutubeCookies? {
        if (!file.exists()) return null
        return try {
            val c = gson.fromJson(file.readText(), YoutubeCookies::class.java)
            if (c.isValid()) c else null
        } catch (e: Exception) {
            null
        }
    }
}

fun parseCookieString(raw: String): YoutubeCookies {
    val map = raw.split(";").associate {
        val parts = it.trim().split("=", limit = 2)
        (parts.getOrNull(0)?.trim() ?: "") to (parts.getOrNull(1)?.trim() ?: "")
    }
    return YoutubeCookies(
        SID = map["SID"] ?: "",
        HSID = map["HSID"] ?: "",
        SSID = map["SSID"] ?: "",
        APISID = map["APISID"] ?: "",
        SAPISID = map["SAPISID"] ?: "",
        LOGIN_INFO = map["LOGIN_INFO"] ?: "",
        SIDCC = map["SIDCC"] ?: "",
        SECURE_3PSID = map["__Secure-3PSID"] ?: "",
        SECURE_3PAPISID = map["__Secure-3PAPISID"] ?: "",
        YSC = map["YSC"] ?: "",
        VISITOR_INFO1_LIVE = map["VISITOR_INFO1_LIVE"] ?: ""
    )
}
