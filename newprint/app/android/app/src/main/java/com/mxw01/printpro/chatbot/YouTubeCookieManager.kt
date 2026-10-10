package com.mxw01.printpro.chatbot

import android.content.Context
import android.webkit.CookieManager
import com.google.gson.Gson

/**
 * YouTube Cookie Yöneticisi
 * WebView'dan cookie'leri alır ve saklar
 */
class YouTubeCookieManager(private val context: Context) {
    private val prefs = context.getSharedPreferences("youtube_cookies", Context.MODE_PRIVATE)
    private val gson = Gson()
    
    /**
     * WebView'dan YouTube cookie'lerini al
     * CRITICAL: CookieManager.flush() ile çerezleri diske kaydet
     */
    fun extractFromWebView(): YoutubeCookies? {
        val cookieManager = CookieManager.getInstance()
        
        // CRITICAL: Çerezleri kabul et ve diske kaydet
        cookieManager.setAcceptCookie(true)
        cookieManager.acceptCookie()
        cookieManager.flush() // Çerezleri kalıcı olarak kaydet
        
        val cookieString = cookieManager.getCookie("https://www.youtube.com") ?: return null
        
        android.util.Log.d("CookieManager", "Cookie string alındı: ${cookieString.take(100)}...")
        
        val cookieMap = cookieString.split(";").associate {
            val parts = it.trim().split("=", limit = 2)
            (parts.getOrNull(0)?.trim() ?: "") to (parts.getOrNull(1)?.trim() ?: "")
        }
        
        val cookies = YoutubeCookies(
            SID = cookieMap["SID"] ?: "",
            HSID = cookieMap["HSID"] ?: "",
            SSID = cookieMap["SSID"] ?: "",
            APISID = cookieMap["APISID"] ?: "",
            SAPISID = cookieMap["SAPISID"] ?: "",
            LOGIN_INFO = cookieMap["LOGIN_INFO"] ?: "",
            SIDCC = cookieMap["SIDCC"] ?: "",
            SECURE_3PSID = cookieMap["__Secure-3PSID"] ?: "",
            SECURE_3PAPISID = cookieMap["__Secure-3PAPISID"] ?: "",
            YSC = cookieMap["YSC"] ?: "",
            VISITOR_INFO1_LIVE = cookieMap["VISITOR_INFO1_LIVE"] ?: ""
        )
        
        android.util.Log.d("CookieManager", "Cookie'ler parse edildi - SID: ${cookies.SID.isNotBlank()}, SAPISID: ${cookies.SAPISID.isNotBlank()}")
        
        if (cookies.isValid()) {
            save(cookies)
            android.util.Log.d("CookieManager", "✓ Cookie'ler geçerli ve kaydedildi")
            return cookies
        } else {
            android.util.Log.e("CookieManager", "✗ Cookie'ler geçersiz - SID veya SAPISID eksik")
        }
        
        return null
    }
    
    fun save(cookies: YoutubeCookies) {
        // SharedPreferences'a kaydet (backward compatibility)
        prefs.edit().putString("cookies", gson.toJson(cookies)).apply()
        
        // Dosyaya da kaydet (InnerTubeChatBotService için)
        val cookieStore = CookieStore(java.io.File(context.filesDir, "yt_cookies.json"))
        cookieStore.save(cookies)
        
        android.util.Log.d("CookieManager", "Cookie'ler kaydedildi: SID=${cookies.SID.take(10)}..., SAPISID=${cookies.SAPISID.take(10)}...")
    }
    
    fun load(): YoutubeCookies? {
        val json = prefs.getString("cookies", null) ?: return null
        return try {
            val cookies = gson.fromJson(json, YoutubeCookies::class.java)
            if (cookies.isValid()) cookies else null
        } catch (e: Exception) {
            null
        }
    }
    
    fun clear() {
        prefs.edit().clear().apply()
    }
}
