package com.mxw01.printpro.chatbot

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/**
 * Kalıcı Giriş Activity
 * - Kullanıcı bir kere giriş yapar
 * - Oturum arka planda sürekli açık kalır
 * - Uygulama kapansa bile oturum devam eder
 */
class PersistentLoginActivity : AppCompatActivity() {
    
    private lateinit var webView: WebView
    private lateinit var statusText: TextView
    private lateinit var cookieManager: YouTubeCookieManager
    
    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        cookieManager = YouTubeCookieManager(this)
        
        // UI oluştur
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        
        // Üst bar
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(16, 16, 16, 16)
        }
        
        val title = TextView(this).apply {
            text = "YouTube'a Giriş Yap"
            textSize = 18f
            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
        }
        
        val closeButton = Button(this).apply {
            text = "Kapat"
            setOnClickListener { finish() }
        }
        
        topBar.addView(title)
        topBar.addView(closeButton)
        
        // Durum metni
        statusText = TextView(this).apply {
            text = "YouTube'a giriş yapın..."
            setPadding(16, 16, 16, 16)
            textSize = 14f
        }
        
        // Kontrol butonları
        val buttonBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(16, 0, 16, 16)
        }
        
        val checkButton = Button(this).apply {
            text = "Cookie Kontrol"
            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
            setOnClickListener { checkCookies() }
        }
        
        val persistButton = Button(this).apply {
            text = "Arka Planda Tut"
            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
            setOnClickListener { startPersistentService() }
        }
        
        buttonBar.addView(checkButton)
        buttonBar.addView(persistButton)
        
        // WebView
        webView = WebView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                
                // Desktop Chrome
                userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
                
                // Chrome özellikleri
                setSupportMultipleWindows(true)
                javaScriptCanOpenWindowsAutomatically = true
                allowFileAccess = true
                allowContentAccess = true
                loadWithOverviewMode = true
                useWideViewPort = true
                builtInZoomControls = true
                displayZoomControls = false
                
                // Güvenlik
                mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                
                // Media
                mediaPlaybackRequiresUserGesture = false
            }
            
            // Cookie yönetimi
            CookieManager.getInstance().apply {
                setAcceptCookie(true)
                setAcceptThirdPartyCookies(webView, true)
            }
            
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    
                    if (url?.contains("youtube.com") == true && !url.contains("accounts.google.com")) {
                        statusText.text = "✅ YouTube yüklendi - Giriş yapın"
                        
                        // Otomatik cookie kontrolü
                        checkCookies()
                    }
                }
            }
        }
        
        layout.addView(topBar)
        layout.addView(statusText)
        layout.addView(buttonBar)
        layout.addView(webView)
        
        setContentView(layout)
        
        // YouTube'u yükle
        webView.loadUrl("https://www.youtube.com")
    }
    
    private fun checkCookies() {
        val cookies = cookieManager.extractFromWebView()
        
        if (cookies != null && cookies.isValid()) {
            statusText.text = "✅ Giriş başarılı! Cookie'ler kaydedildi."
            Toast.makeText(this, "✅ Giriş başarılı!", Toast.LENGTH_SHORT).show()
        } else {
            statusText.text = "⚠️ Henüz giriş yapılmamış veya cookie'ler eksik"
            Toast.makeText(this, "Lütfen YouTube'a giriş yapın", Toast.LENGTH_SHORT).show()
        }
    }
    
    private fun startPersistentService() {
        val cookies = cookieManager.extractFromWebView()
        
        if (cookies == null || !cookies.isValid()) {
            Toast.makeText(this, "Önce giriş yapın!", Toast.LENGTH_SHORT).show()
            return
        }
        
        // Kalıcı servisi başlat
        val intent = Intent(this, PersistentWebViewService::class.java).apply {
            action = PersistentWebViewService.ACTION_START
            putExtra(PersistentWebViewService.EXTRA_BOT_ID, "default")
        }
        
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
        
        statusText.text = "✅ Oturum arka planda açık tutulacak!"
        Toast.makeText(
            this,
            "✅ Oturum kalıcı olarak açık tutulacak",
            Toast.LENGTH_LONG
        ).show()
        
        // Activity'yi kapat
        finish()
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
