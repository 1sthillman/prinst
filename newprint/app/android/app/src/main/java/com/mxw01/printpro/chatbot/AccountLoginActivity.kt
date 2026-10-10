package com.mxw01.printpro.chatbot

import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView

/**
 * Görünür WebView ile YouTube hesabına giriş yapma ekranı
 * Her accountId için bir kez çalıştırılır, cookies kalıcı olarak kaydedilir
 */
open class AccountLoginActivity : Activity() {

    private lateinit var webView: WebView
    private lateinit var statusText: TextView
    private lateinit var progressBar: ProgressBar
    private var channelSelectionShown = false // ✅ Kanal seçimi gösterildi mi?

    companion object {
        private const val TAG = "AccountLoginActivity"
        
        private fun getProcessName(context: Context): String {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                android.app.Application.getProcessName()
            } else {
                try {
                    val pid = android.os.Process.myPid()
                    val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
                    manager.runningAppProcesses?.find { it.pid == pid }?.processName ?: "unknown"
                } catch (e: Exception) {
                    "unknown"
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val accountId = intent.getStringExtra("accountId") ?: "default"
        
        // ✅ Process name'den suffix al - her process zaten ayrı
        val processName = getProcessName(this)
        val suffix = processName.substringAfter(":", "main")

        Log.d(TAG, "=== Account Login Activity başlatıldı ===")
        Log.d(TAG, "  accountId: $accountId")
        Log.d(TAG, "  processName: $processName")
        Log.d(TAG, "  suffix: $suffix")

        // ✅ WebView OLUŞMADAN ÖNCE — static çağrı (process-level)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                if (suffix.isNotEmpty() && suffix != "main") {
                    WebView.setDataDirectorySuffix(suffix)
                    Log.d(TAG, "✓ Static suffix set: $suffix")
                }
            } catch (e: IllegalStateException) {
                // Suffix zaten set edilmiş - bu normal (aynı process'te birden fazla activity)
                Log.w(TAG, "⚠️ Suffix zaten set edilmiş (aynı process): ${e.message}")
            }
        } else {
            Log.w(TAG, "⚠️ Android 9.0 altı - WebView izolasyonu desteklenmiyor")
        }

        // Layout oluştur
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        
        // ✅ Toolbar ekle (geri butonu ile)
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(24, 24, 24, 24)
            setBackgroundColor(0xFF1F1F1F.toInt())
        }
        
        val backButton = android.widget.Button(this).apply {
            text = "← Geri"
            textSize = 16f
            setBackgroundColor(0xFF333333.toInt())
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(32, 16, 32, 16)
            setOnClickListener {
                // ✅ Geri basıldığında güncel cookies'i kaydet
                if (channelSelectionShown) {
                    val accountId = intent.getStringExtra("accountId") ?: "default"
                    val cookies = CookieManager.getInstance().getCookie("https://www.youtube.com")
                    
                    if (!cookies.isNullOrEmpty()) {
                        getSharedPreferences("chatbot_accounts", Context.MODE_MULTI_PROCESS)
                            .edit()
                            .putString("yt_cookies_$accountId", cookies)
                            .commit()
                        
                        Log.d(TAG, "✓ Güncel cookies kaydedildi (geri butonu): ${cookies.length} chars")
                        
                        // Broadcast gönder
                        val broadcastIntent = android.content.Intent("com.mxw01.printpro.ACCOUNT_LOGIN_SUCCESS")
                        broadcastIntent.putExtra("accountId", accountId)
                        sendBroadcast(broadcastIntent)
                    }
                }
                
                finish() // Activity'yi kapat
            }
        }
        
        toolbar.addView(backButton)
        layout.addView(toolbar)
        
        // Status ve progress container
        val contentLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 48)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f // ← Parent'tan kalan tüm alanı al
            )
        }

        statusText = TextView(this).apply {
            text = "YouTube hesabınıza giriş yapın..."
            textSize = 16f
            setPadding(0, 0, 0, 24)
        }

        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = true
            setPadding(0, 0, 0, 24)
        }

        // ✅ Artık WebView'i oluşturabilirsin
        webView = WebView(this)

        // Settings ayarla
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            
            // ✅ Cookie ayarları
            setMixedContentMode(android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW)
            
            // ✅ Cache ayarları
            cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
            
            // ✅ Third-party cookies
            javaScriptCanOpenWindowsAutomatically = true
            
            // ✅ User agent (normal browser gibi görün)
            userAgentString = userAgentString?.replace("; wv", "")
        }

        // Cookie ayarları (webView hazır olduktan sonra)
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(webView, true)
        
        // ✅ Eski cookie'leri temizle (temiz başlangıç)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            cookieManager.removeAllCookies(null)
            cookieManager.flush()
        }
        
        Log.d(TAG, "✓ Cookie ayarları yapıldı")

        // WebViewClient ayarla
        webView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                super.onPageStarted(view, url, favicon)
                progressBar.visibility = android.view.View.VISIBLE
                statusText.text = "Yükleniyor..."
                Log.d(TAG, "Sayfa yükleniyor: $url")
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                progressBar.visibility = android.view.View.GONE

                Log.d(TAG, "Sayfa yüklendi: $url")

                // YouTube ana sayfasına gelince giriş tamamlandı
                if (url != null &&
                    url.contains("youtube.com") &&
                    !url.contains("accounts.google.com") &&
                    !url.contains("ServiceLogin") &&
                    !url.contains("signin") &&
                    !url.contains("identifier") &&
                    !channelSelectionShown // ✅ Sadece bir kez göster
                ) {
                    Log.d(TAG, "✓ Giriş tamamlandı!")

                    // Cookie'leri diske yaz
                    CookieManager.getInstance().flush()

                    // ✅ Cookie'leri dosyaya yaz (process'ler arası köprü)
                    val cookies = CookieManager.getInstance()
                        .getCookie("https://www.youtube.com")
                    
                    if (!cookies.isNullOrEmpty()) {
                        // ✅ MODE_MULTI_PROCESS kullan - process'ler arası paylaşım için
                        // ✅ commit() kullan - apply() asenkron, activity kapanmadan önce yazılmalı!
                        getSharedPreferences("chatbot_accounts", Context.MODE_MULTI_PROCESS)
                            .edit()
                            .putBoolean("logged_in_$accountId", true)
                            .putLong("login_time_$accountId", System.currentTimeMillis())
                            .putString("yt_cookies_$accountId", cookies)
                            .commit() // ← apply() yerine commit() - senkron yazma!
                        
                        Log.d(TAG, "✓ Cookies kaydedildi: ${cookies.length} chars")
                        Log.d(TAG, "✓ Login flag kaydedildi: logged_in_$accountId = true")
                        
                        // ✅ Ana uygulamaya broadcast gönder - SharedPreferences yenilenmesi için
                        val broadcastIntent = android.content.Intent("com.mxw01.printpro.ACCOUNT_LOGIN_SUCCESS")
                        broadcastIntent.putExtra("accountId", accountId)
                        sendBroadcast(broadcastIntent)
                        Log.d(TAG, "✓ Broadcast gönderildi: ACCOUNT_LOGIN_SUCCESS")
                    } else {
                        Log.e(TAG, "❌ Cookie alınamadı!")
                    }

                    statusText.text = "✅ Giriş başarılı!"
                    
                    // ✅ Flag'i set et - bir daha yükleme
                    channelSelectionShown = true

                    // ✅ Kanal seçim sayfasına yönlendir
                    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                        // YouTube hesap değiştirme sayfasına git
                        webView.loadUrl("https://www.youtube.com/account")
                        statusText.text = "Lütfen kullanmak istediğiniz kanalı seçin ve '← Geri' butonuna basın"
                    }, 500)
                } else {
                    statusText.text = "Lütfen Google hesabınızla giriş yapın"
                }
            }

            @Suppress("DEPRECATION")
            override fun onReceivedError(
                view: WebView?,
                errorCode: Int,
                description: String?,
                failingUrl: String?
            ) {
                super.onReceivedError(view, errorCode, description, failingUrl)
                Log.e(TAG, "WebView hatası: $description")
                statusText.text = "Hata: $description"
            }
        }

        // Layout params
        webView.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            0,
            1f
        )

        contentLayout.addView(statusText)
        contentLayout.addView(progressBar)
        contentLayout.addView(webView)
        
        layout.addView(contentLayout)

        setContentView(layout)

        // En son loadUrl
        val loginUrl = "https://accounts.google.com/ServiceLogin?service=youtube&uilel=3&passive=true&continue=https://www.youtube.com/"
        Log.d(TAG, "Giriş sayfası yükleniyor: $loginUrl")
        webView.loadUrl(loginUrl)
    }

    override fun onBackPressed() {
        // ✅ Geri basıldığında güncel cookies'i kaydet
        if (channelSelectionShown) {
            val accountId = intent.getStringExtra("accountId") ?: "default"
            val cookies = CookieManager.getInstance().getCookie("https://www.youtube.com")
            
            if (!cookies.isNullOrEmpty()) {
                getSharedPreferences("chatbot_accounts", Context.MODE_MULTI_PROCESS)
                    .edit()
                    .putString("yt_cookies_$accountId", cookies)
                    .commit()
                
                Log.d(TAG, "✓ Güncel cookies kaydedildi (geri butonu): ${cookies.length} chars")
                
                // Broadcast gönder
                val broadcastIntent = android.content.Intent("com.mxw01.printpro.ACCOUNT_LOGIN_SUCCESS")
                broadcastIntent.putExtra("accountId", accountId)
                sendBroadcast(broadcastIntent)
            }
        }
        
        if (webView.canGoBack()) {
            webView.goBack()
        } else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        CookieManager.getInstance().flush()
        webView.destroy()
        Log.d(TAG, "=== Account Login Activity kapatıldı ===")
    }
}
