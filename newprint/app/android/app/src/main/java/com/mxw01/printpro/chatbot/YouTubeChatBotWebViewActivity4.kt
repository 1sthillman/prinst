package com.mxw01.printpro.chatbot

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.View
import android.webkit.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.mxw01.printpro.R

class YouTubeChatBotWebViewActivity4 : AppCompatActivity() {
    
    private lateinit var webView: WebView
    private lateinit var videoIdInput: EditText
    private lateinit var loginButton: Button
    private lateinit var openChatButton: Button
    private lateinit var statusText: TextView
    private lateinit var backButton: Button
    private lateinit var controlPanel: LinearLayout
    
    private var botId: String = "bot4"
    private var botName: String = "Bot 4"
    private var videoId: String = ""
    private var isLoggedIn: Boolean = false
    
    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Bot bilgilerini al
        botId = intent.getStringExtra("bot_id") ?: "bot4"
        botName = intent.getStringExtra("bot_name") ?: "Bot 4"
        
        Log.d(TAG, "Activity created for bot: $botName (ID: $botId)")
        
        // WebView data directory - her process için ayrı
        try {
            WebView.setDataDirectorySuffix("bot_$botId")
        } catch (e: Exception) {
            Log.w(TAG, "setDataDirectorySuffix failed (already set): ${e.message}")
        }
        
        // UI oluştur
        createUI()
        
        // WebView ayarla
        setupWebView()
    }
    
    private fun createUI() {
        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F5F5F5"))
        }
        
        // Üst bar - Geri butonu ve başlık
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(16, 16, 16, 16)
            setBackgroundColor(Color.parseColor("#1976D2"))
        }
        
        backButton = Button(this).apply {
            text = "← Geri"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.TRANSPARENT)
            setOnClickListener { finish() }
        }
        
        val titleText = TextView(this).apply {
            text = botName
            textSize = 20f
            setTextColor(Color.WHITE)
            setPadding(24, 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
        }
        
        topBar.addView(backButton)
        topBar.addView(titleText)
        
        // Kontrol paneli
        controlPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
            setBackgroundColor(Color.WHITE)
        }
        
        // Video ID input
        val videoIdLabel = TextView(this).apply {
            text = "Video ID veya Link"
            textSize = 14f
            setTextColor(Color.parseColor("#666666"))
        }
        
        videoIdInput = EditText(this).apply {
            hint = "Video ID girin (örn: dQw4w9WgXcQ)"
            setPadding(16, 16, 16, 16)
            setBackgroundColor(Color.parseColor("#F5F5F5"))
        }
        
        // YouTube Giriş butonu
        loginButton = Button(this).apply {
            text = "YouTube Giriş"
            setBackgroundColor(Color.parseColor("#1976D2"))
            setTextColor(Color.WHITE)
            setPadding(0, 24, 0, 24)
            setOnClickListener { performLogin() }
        }
        
        // Chat'i Aç butonu
        openChatButton = Button(this).apply {
            text = "Chat'i Aç"
            setBackgroundColor(Color.parseColor("#4CAF50"))
            setTextColor(Color.WHITE)
            setPadding(0, 24, 0, 24)
            isEnabled = false
            setOnClickListener { openChat() }
        }
        
        // Durum text
        statusText = TextView(this).apply {
            text = "Durum: Giriş bekleniyor"
            textSize = 12f
            setTextColor(Color.parseColor("#666666"))
            setPadding(0, 16, 0, 0)
        }
        
        controlPanel.addView(videoIdLabel)
        controlPanel.addView(videoIdInput)
        controlPanel.addView(loginButton)
        controlPanel.addView(openChatButton)
        controlPanel.addView(statusText)
        
        // WebView container
        val webViewContainer = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        
        webView = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            visibility = View.GONE
        }
        
        webViewContainer.addView(webView)
        
        // Layout'u birleştir
        rootLayout.addView(topBar)
        rootLayout.addView(controlPanel)
        rootLayout.addView(webViewContainer)
        
        setContentView(rootLayout)
    }
    
    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            cacheMode = WebSettings.LOAD_DEFAULT
            
            // ✅ GÜÇLÜ USER AGENT - Desktop Chrome (Google mobil WebView'ları engelliyor)
            userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
            
            // ✅ EK GÜVENLİK AYARLARI
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = true
            
            // ✅ CHROME ÖZELLİKLERİ
            allowFileAccess = true
            allowContentAccess = true
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = false
            displayZoomControls = false
            
            // ✅ STORAGE
            databaseEnabled = true
            domStorageEnabled = true
            
            // ✅ MEDIA
            mediaPlaybackRequiresUserGesture = false
        }
        
        // ✅ COOKIE YÖNETİMİ - ÇOK ÖNEMLİ
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
            removeAllCookies(null) // Eski cookie'leri temizle
            flush()
        }
        
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                Log.d(TAG, "Page loaded: $url")
                
                // Google login sayfası yüklendiyse
                if (url?.contains("accounts.google.com") == true) {
                    updateStatus("Google giriş sayfası yüklendi")
                }
                
                // YouTube yüklendiyse
                if (url?.contains("youtube.com") == true && !url.contains("accounts.google.com")) {
                    isLoggedIn = true
                    updateStatus("Giriş başarılı! Video ID girin")
                    runOnUiThread {
                        openChatButton.isEnabled = true
                        loginButton.text = "Tekrar Giriş Yap"
                    }
                }
                
                // Chat sayfası yüklendiyse
                if (url?.contains("live_chat") == true) {
                    updateStatus("Chat bağlantısı kuruldu")
                }
            }
            
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                return false
            }
        }
        
        webView.webChromeClient = WebChromeClient()
    }
    
    private fun performLogin() {
        updateStatus("YouTube'a yönlendiriliyor...")
        
        // Kontrol panelini gizle, WebView'i göster
        controlPanel.visibility = View.GONE
        webView.visibility = View.VISIBLE
        
        // YouTube Studio login sayfası
        webView.loadUrl("https://studio.youtube.com")
    }
    
    private fun openChat() {
        val inputVideoId = videoIdInput.text.toString().trim()
        
        if (inputVideoId.isEmpty()) {
            Toast.makeText(this, "Lütfen Video ID girin", Toast.LENGTH_SHORT).show()
            return
        }
        
        // Video ID'yi parse et (link ise)
        videoId = extractVideoId(inputVideoId)
        
        if (videoId.isEmpty()) {
            Toast.makeText(this, "Geçersiz Video ID veya link", Toast.LENGTH_SHORT).show()
            return
        }
        
        // Video ID'yi kaydet
        getSharedPreferences("chatbot_prefs_$botId", MODE_PRIVATE)
            .edit()
            .putString("video_id", videoId)
            .apply()
        
        updateStatus("Chat açılıyor...")
        
        // Kontrol panelini gizle, WebView'i göster
        controlPanel.visibility = View.GONE
        webView.visibility = View.VISIBLE
        
        // Chat URL'ini aç
        val chatUrl = "https://www.youtube.com/live_chat?v=$videoId&embed_domain=localhost"
        webView.loadUrl(chatUrl)
        
        Log.d(TAG, "Opening chat for video: $videoId")
    }
    
    private fun extractVideoId(input: String): String {
        // Zaten video ID ise
        if (input.matches(Regex("^[a-zA-Z0-9_-]{11}$"))) {
            return input
        }
        
        // YouTube link'inden video ID çıkar
        val patterns = listOf(
            Regex("(?:youtube\\.com/watch\\?v=|youtu\\.be/)([a-zA-Z0-9_-]{11})"),
            Regex("youtube\\.com/live/([a-zA-Z0-9_-]{11})"),
            Regex("v=([a-zA-Z0-9_-]{11})")
        )
        
        for (pattern in patterns) {
            val match = pattern.find(input)
            if (match != null) {
                return match.groupValues[1]
            }
        }
        
        return ""
    }
    
    private fun updateStatus(message: String) {
        runOnUiThread {
            statusText.text = "Durum: $message"
            Log.d(TAG, "Status: $message")
        }
    }
    
    override fun onBackPressed() {
        if (webView.visibility == View.VISIBLE && webView.canGoBack()) {
            webView.goBack()
        } else if (webView.visibility == View.VISIBLE) {
            // WebView görünürse kontrol paneline dön
            webView.visibility = View.GONE
            controlPanel.visibility = View.VISIBLE
        } else {
            super.onBackPressed()
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        webView.destroy()
    }
    
    companion object {
        private const val TAG = "ChatBotWebView4"
    }
}
