package com.mxw01.printpro.chatbot

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.mxw01.printpro.R

/**
 * YouTube Cookie Extractor Activity
 * WebView ile YouTube'u açar ve cookie'leri otomatik alır
 */
class YouTubeCookieExtractorActivity : AppCompatActivity() {
    
    private lateinit var webView: WebView
    private lateinit var cookieManager: YouTubeCookieManager
    
    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        cookieManager = YouTubeCookieManager(this)
        
        // WebView oluştur
        webView = WebView(this).apply {
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false
                loadWithOverviewMode = true
                useWideViewPort = true
                
                // ✅ GÜÇLÜ USER AGENT - Desktop Chrome
                userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
                
                // ✅ EK GÜVENLİK AYARLARI
                mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                allowFileAccess = true
                allowContentAccess = true
                setSupportMultipleWindows(true)
                javaScriptCanOpenWindowsAutomatically = true
                
                // ✅ MEDIA
                mediaPlaybackRequiresUserGesture = false
            }
            
            // ✅ COOKIE YÖNETİMİ - ÇOK ÖNEMLİ
            android.webkit.CookieManager.getInstance().apply {
                setAcceptCookie(true)
                setAcceptThirdPartyCookies(webView, true)
                removeAllCookies(null) // Eski cookie'leri temizle
                flush()
            }
            
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    
                    // YouTube sayfası yüklendiyse cookie'leri kontrol et
                    if (url?.contains("youtube.com") == true) {
                        extractCookies()
                    }
                }
            }
        }
        
        setContentView(webView)
        
        // YouTube'u yükle
        webView.loadUrl("https://www.youtube.com")
        
        Toast.makeText(this, "YouTube'a giriş yapın", Toast.LENGTH_LONG).show()
    }
    
    private fun extractCookies() {
        val cookies = cookieManager.extractFromWebView()
        
        if (cookies != null && cookies.isValid()) {
            Toast.makeText(this, "✅ Cookie'ler alındı!", Toast.LENGTH_SHORT).show()
            
            // 2 saniye sonra kapat
            webView.postDelayed({
                finish()
            }, 2000)
        }
    }
    
    override fun onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        webView.destroy()
    }
}
