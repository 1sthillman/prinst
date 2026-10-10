package com.mxw01.printpro.chatbot

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.util.Log
import android.view.View
import android.view.WindowManager
import android.webkit.*
import android.widget.FrameLayout
import androidx.core.app.NotificationCompat
import com.mxw01.printpro.R

/**
 * Kalıcı WebView Servisi
 * - Arka planda sürekli açık kalır
 * - YouTube oturumu hiç kapanmaz
 * - Uygulama kapansa bile çalışır
 * - Gizli sekme gibi ama daha iyi
 */
class PersistentWebViewService : Service() {
    
    private lateinit var windowManager: WindowManager
    private lateinit var webViewContainer: FrameLayout
    private lateinit var webView: WebView
    private var isWebViewReady = false
    
    companion object {
        const val TAG = "PersistentWebView"
        const val NOTIFICATION_ID = 9999
        const val CHANNEL_ID = "persistent_webview"
        
        const val ACTION_START = "START"
        const val ACTION_STOP = "STOP"
        const val ACTION_LOAD_URL = "LOAD_URL"
        const val ACTION_GET_COOKIES = "GET_COOKIES"
        const val ACTION_EXECUTE_JS = "EXECUTE_JS"
        
        const val EXTRA_URL = "url"
        const val EXTRA_JS_CODE = "js_code"
        const val EXTRA_BOT_ID = "bot_id"
        
        // Singleton instance
        private var instance: PersistentWebViewService? = null
        
        fun isRunning() = instance != null
        
        fun executeJavaScript(context: Context, botId: String, jsCode: String) {
            val intent = Intent(context, PersistentWebViewService::class.java).apply {
                action = ACTION_EXECUTE_JS
                putExtra(EXTRA_BOT_ID, botId)
                putExtra(EXTRA_JS_CODE, jsCode)
            }
            context.startService(intent)
        }
    }
    
    override fun onCreate() {
        super.onCreate()
        instance = this
        Log.d(TAG, "=== Kalıcı WebView Servisi oluşturuldu ===")
        
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
    }
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val botId = intent.getStringExtra(EXTRA_BOT_ID) ?: "default"
                startForeground(NOTIFICATION_ID, createNotification("YouTube oturumu aktif"))
                createPersistentWebView(botId)
            }
            ACTION_STOP -> {
                destroyWebView()
                stopSelf()
            }
            ACTION_LOAD_URL -> {
                val url = intent.getStringExtra(EXTRA_URL) ?: "https://www.youtube.com"
                loadUrl(url)
            }
            ACTION_EXECUTE_JS -> {
                val jsCode = intent.getStringExtra(EXTRA_JS_CODE) ?: ""
                executeJavaScript(jsCode)
            }
            ACTION_GET_COOKIES -> {
                getCookies()
            }
        }
        
        // Servis öldürülse bile yeniden başlat
        return START_STICKY
    }
    
    override fun onBind(intent: Intent?): IBinder? = null
    
    @android.annotation.SuppressLint("SetJavaScriptEnabled")
    private fun createPersistentWebView(botId: String) {
        if (isWebViewReady) {
            Log.d(TAG, "WebView zaten hazır")
            return
        }
        
        try {
            // 1x1 piksel gizli pencere - ekranın dışında
            val params = WindowManager.LayoutParams(
                1, 1,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                else
                    WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                        WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT
            ).apply {
                x = -10000 // Ekranın çok dışında
                y = -10000
            }
            
            webViewContainer = FrameLayout(this)
            webView = WebView(this).apply {
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    databaseEnabled = true
                    cacheMode = WebSettings.LOAD_DEFAULT
                    
                    // Desktop Chrome User Agent
                    userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
                    
                    // Chrome özellikleri
                    setSupportMultipleWindows(true)
                    javaScriptCanOpenWindowsAutomatically = true
                    allowFileAccess = true
                    allowContentAccess = true
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    
                    // Güvenlik
                    mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    
                    // Media
                    mediaPlaybackRequiresUserGesture = false
                }
                
                // Cookie yönetimi - KALıCı
                CookieManager.getInstance().apply {
                    setAcceptCookie(true)
                    setAcceptThirdPartyCookies(webView, true)
                    // Cookie'leri SAKLA, temizleme!
                }
                
                // Hardware acceleration
                setLayerType(View.LAYER_TYPE_HARDWARE, null)
                
                // WebViewClient
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        Log.d(TAG, "✅ Sayfa yüklendi: $url")
                        
                        // Cookie'leri kaydet
                        saveCookies()
                        
                        // Bildirim güncelle
                        updateNotification("YouTube oturumu aktif ✅")
                    }
                    
                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        super.onReceivedError(view, request, error)
                        Log.e(TAG, "❌ Hata: ${error?.description}")
                    }
                }
                
                // WebChromeClient
                webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(message: ConsoleMessage?): Boolean {
                        Log.d(TAG, "Console: ${message?.message()}")
                        return true
                    }
                }
            }
            
            webViewContainer.addView(webView)
            windowManager.addView(webViewContainer, params)
            
            // YouTube'u yükle
            webView.loadUrl("https://www.youtube.com")
            
            isWebViewReady = true
            Log.d(TAG, "✅ Kalıcı WebView oluşturuldu - Bot: $botId")
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ WebView oluşturma hatası: ${e.message}", e)
            updateNotification("❌ Hata: ${e.message}")
        }
    }
    
    private fun loadUrl(url: String) {
        if (!isWebViewReady) {
            Log.e(TAG, "WebView henüz hazır değil")
            return
        }
        
        webView.post {
            webView.loadUrl(url)
            Log.d(TAG, "URL yükleniyor: $url")
        }
    }
    
    private fun executeJavaScript(jsCode: String) {
        if (!isWebViewReady) {
            Log.e(TAG, "WebView henüz hazır değil")
            return
        }
        
        webView.post {
            webView.evaluateJavascript(jsCode) { result ->
                Log.d(TAG, "JS sonucu: $result")
            }
        }
    }
    
    private fun getCookies() {
        val cookies = CookieManager.getInstance().getCookie("https://www.youtube.com")
        Log.d(TAG, "Cookies: $cookies")
        
        // Broadcast gönder
        val intent = Intent("com.mxw01.printpro.COOKIES_READY").apply {
            putExtra("cookies", cookies)
        }
        sendBroadcast(intent)
    }
    
    private fun saveCookies() {
        try {
            val cookieManager = YouTubeCookieManager(this)
            val cookies = cookieManager.extractFromWebView()
            
            if (cookies != null && cookies.isValid()) {
                Log.d(TAG, "✅ Cookie'ler kaydedildi")
                updateNotification("✅ Giriş yapıldı")
            } else {
                Log.d(TAG, "⚠️ Henüz giriş yapılmamış")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Cookie kaydetme hatası: ${e.message}")
        }
    }
    
    private fun destroyWebView() {
        try {
            if (isWebViewReady) {
                webView.destroy()
                windowManager.removeView(webViewContainer)
                isWebViewReady = false
                Log.d(TAG, "WebView kapatıldı")
            }
        } catch (e: Exception) {
            Log.e(TAG, "WebView kapatma hatası: ${e.message}")
        }
    }
    
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Kalıcı YouTube Oturumu",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "YouTube oturumunu arka planda açık tutar"
                setShowBadge(false)
            }
            
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }
    
    private fun createNotification(text: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("YouTube Oturumu")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
    }
    
    private fun updateNotification(text: String) {
        val notification = createNotification(text)
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, notification)
    }
    
    override fun onDestroy() {
        super.onDestroy()
        destroyWebView()
        instance = null
        Log.d(TAG, "Servis kapatıldı")
    }
}
