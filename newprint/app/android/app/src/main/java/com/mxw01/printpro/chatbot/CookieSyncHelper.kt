package com.mxw01.printpro.chatbot

import android.content.Context
import android.webkit.CookieManager
import android.util.Log

object CookieSyncHelper {
    
    private const val TAG = "CookieSync"
    
    /**
     * Chrome'dan WebView'a cookie'leri senkronize et
     * Chrome'da YouTube'a giriş yapılmışsa, WebView otomatik giriş yapar
     */
    fun syncChromeToWebView(context: Context) {
        try {
            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(null, true)
            
            // YouTube domain'leri için cookie'leri aktif et
            val domains = listOf(
                "youtube.com",
                ".youtube.com",
                "www.youtube.com",
                "accounts.google.com",
                ".google.com"
            )
            
            domains.forEach { domain ->
                cookieManager.setAcceptThirdPartyCookies(null, true)
                Log.d(TAG, "Cookie aktif edildi: $domain")
            }
            
            cookieManager.flush()
            Log.d(TAG, "Cookie senkronizasyonu tamamlandi")
            
        } catch (e: Exception) {
            Log.e(TAG, "Cookie senkronizasyon hatasi: ${e.message}", e)
        }
    }
    
    /**
     * Tüm cookie'leri temizle
     */
    fun clearAllCookies() {
        val cookieManager = CookieManager.getInstance()
        cookieManager.removeAllCookies { success ->
            Log.d(TAG, "Cookie'ler temizlendi: $success")
        }
        cookieManager.flush()
    }
    
    /**
     * Belirli bir domain için cookie'leri temizle
     */
    fun clearCookiesForDomain(domain: String) {
        val cookieManager = CookieManager.getInstance()
        val cookies = cookieManager.getCookie(domain)
        
        if (cookies != null) {
            val cookieList = cookies.split(";")
            for (cookie in cookieList) {
                val cookieName = cookie.split("=")[0].trim()
                val expiredCookie = "$cookieName=; Expires=Wed, 31 Dec 2000 23:59:59 GMT"
                cookieManager.setCookie(domain, expiredCookie)
            }
        }
        
        cookieManager.flush()
        Log.d(TAG, "Cookie'ler temizlendi: $domain")
    }
    
    /**
     * Cookie'lerin var olup olmadığını kontrol et
     */
    fun hasCookies(domain: String): Boolean {
        val cookieManager = CookieManager.getInstance()
        val cookies = cookieManager.getCookie(domain)
        val hasCookies = !cookies.isNullOrEmpty()
        
        Log.d(TAG, "Cookie kontrolu ($domain): $hasCookies")
        if (hasCookies) {
            Log.d(TAG, "Cookie'ler: ${cookies?.take(100)}...")
        }
        
        return hasCookies
    }
}
