package com.mxw01.printpro.chatbot

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView

/**
 * WebView yardımcı fonksiyonları
 * Google giriş sorunlarını çözmek için
 */
object WebViewHelper {
    
    /**
     * WebView'ı tamamen temizle ve sıfırla
     * Google giriş hatalarını çözmek için kullan
     */
    fun clearWebViewData(context: Context) {
        try {
            // Cookie'leri temizle
            CookieManager.getInstance().apply {
                removeAllCookies(null)
                removeSessionCookies(null)
                flush()
            }
            
            // WebStorage temizle
            WebStorage.getInstance().deleteAllData()
            
            // WebView cache temizle
            context.cacheDir.deleteRecursively()
            context.deleteDatabase("webview.db")
            context.deleteDatabase("webviewCache.db")
            
            android.util.Log.d("WebViewHelper", "✅ WebView verileri temizlendi")
        } catch (e: Exception) {
            android.util.Log.e("WebViewHelper", "❌ WebView temizleme hatası: ${e.message}")
        }
    }
    
    /**
     * WebView'ı Google giriş için optimize et
     */
    fun configureForGoogleLogin(webView: WebView) {
        webView.settings.apply {
            // JavaScript
            javaScriptEnabled = true
            javaScriptCanOpenWindowsAutomatically = true
            
            // Storage
            domStorageEnabled = true
            databaseEnabled = true
            
            // Desktop Chrome User Agent
            userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
            
            // Chrome özellikleri
            setSupportMultipleWindows(true)
            allowFileAccess = true
            allowContentAccess = true
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = false
            displayZoomControls = false
            
            // Güvenlik
            mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            
            // Media
            mediaPlaybackRequiresUserGesture = false
            
            // Cache
            cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
        }
        
        // Cookie yönetimi
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
        }
        
        android.util.Log.d("WebViewHelper", "✅ WebView Google giriş için yapılandırıldı")
    }
    
    /**
     * Cookie'leri debug için yazdır
     */
    fun debugCookies() {
        val cookies = CookieManager.getInstance().getCookie("https://www.youtube.com")
        android.util.Log.d("WebViewHelper", "YouTube Cookies: $cookies")
    }
    
    /**
     * WebView User Agent'ı kontrol et
     */
    fun checkUserAgent(webView: WebView): String {
        val ua = webView.settings.userAgentString
        android.util.Log.d("WebViewHelper", "Current User Agent: $ua")
        return ua
    }
}
