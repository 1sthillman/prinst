package com.mxw01.printpro.chatbot

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.mxw01.printpro.R

/**
 * WebView ile YouTube'a giriş yaptırır
 * Çerezleri otomatik kaydeder ve kalıcı hale getirir
 */
class BrowserLoginActivity : AppCompatActivity() {
    
    companion object {
        private const val TAG = "BrowserLoginActivity"
    }
    
    private lateinit var cookieManager: YouTubeCookieManager
    private var webView: WebView? = null
    private var progressBar: ProgressBar? = null
    private var statusText: TextView? = null
    
    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        try {
            cookieManager = YouTubeCookieManager(this)
        } catch (e: Exception) {
            Log.e(TAG, "Cookie manager init error: ${e.message}", e)
            Toast.makeText(this, "Başlatma hatası: ${e.message}", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        
        // UI oluştur
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        
        // Status text
        statusText = TextView(this).apply {
            text = "YouTube'a giriş yapın..."
            textSize = 16f
            setPadding(48, 48, 48, 24)
        }
        
        // Progress bar
        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = true
            visibility = View.GONE
            setPadding(48, 0, 48, 24)
        }
        
        // WebView oluştur
        val webViewInstance = WebView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            
            // WebView ayarları
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                setSupportMultipleWindows(false)
                javaScriptCanOpenWindowsAutomatically = false
                userAgentString = "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
            }
        }
        
        // WebView'i kaydet
        webView = webViewInstance
        
        // Cookie ayarları
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webViewInstance, true)
        }
        
        // WebViewClient ayarla
        webViewInstance.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                progressBar?.visibility = View.VISIBLE
                statusText?.text = "Yükleniyor..."
                Log.d(TAG, "Loading: $url")
            }
            
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                progressBar?.visibility = View.GONE
                
                // Çerezleri diske kaydet
                CookieManager.getInstance().apply {
                    setAcceptCookie(true)
                    acceptCookie()
                    flush()
                }
                
                // Çerezleri kontrol et
                val allCookies = CookieManager.getInstance().getCookie(url)
                Log.d(TAG, "Page finished: $url")
                Log.d(TAG, "Cookies: ${allCookies?.take(100)}")
                
                // YouTube ana sayfasındaysa ve çerezler varsa
                if (url?.contains("youtube.com") == true && !allCookies.isNullOrEmpty()) {
                    if (allCookies.contains("SAPISID") || allCookies.contains("SSID")) {
                        statusText?.text = "✅ Giriş başarılı! Çerezler kaydedildi."
                        
                        // Çerezleri kaydet
                        val cookies = cookieManager.extractFromWebView()
                        if (cookies != null && cookies.isValid()) {
                            Log.i(TAG, "Cookies saved successfully")
                            
                            // 2 saniye bekle ve kapat
                            view?.postDelayed({
                                setResult(RESULT_OK)
                                finish()
                            }, 2000)
                        }
                    } else {
                        statusText?.text = "Lütfen giriş yapın..."
                    }
                }
            }
            
            override fun onReceivedError(
                view: WebView?,
                errorCode: Int,
                description: String?,
                failingUrl: String?
            ) {
                super.onReceivedError(view, errorCode, description, failingUrl)
                Log.e(TAG, "WebView error: $description")
                statusText?.text = "Hata: $description"
            }
        }
        
        // YouTube'u yükle
        webViewInstance.loadUrl("https://accounts.google.com/ServiceLogin?service=youtube")
        
        // Buttons
        val buttonLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(48, 24, 48, 48)
        }
        
        val doneButton = Button(this).apply {
            text = "Tamamlandı"
            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
            setOnClickListener {
                saveCookiesAndFinish()
            }
        }
        
        val cancelButton = Button(this).apply {
            text = "İptal"
            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
            setOnClickListener {
                setResult(RESULT_CANCELED)
                finish()
            }
        }
        
        buttonLayout.addView(cancelButton)
        buttonLayout.addView(doneButton)
        
        layout.addView(statusText)
        layout.addView(progressBar)
        layout.addView(webViewInstance)
        layout.addView(buttonLayout)
        
        setContentView(layout)
    }
    
    private fun saveCookiesAndFinish() {
        // Çerezleri zorla kaydet
        CookieManager.getInstance().flush()
        
        val cookies = cookieManager.extractFromWebView()
        if (cookies != null && cookies.isValid()) {
            Toast.makeText(this, "✅ Çerezler kaydedildi!", Toast.LENGTH_SHORT).show()
            setResult(RESULT_OK)
            finish()
        } else {
            Toast.makeText(
                this,
                "❌ Geçerli çerezler bulunamadı. Lütfen giriş yapın.",
                Toast.LENGTH_LONG
            ).show()
        }
    }
    
    override fun onBackPressed() {
        if (webView?.canGoBack() == true) {
            webView?.goBack()
        } else {
            super.onBackPressed()
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        CookieManager.getInstance().flush()
    }
}
