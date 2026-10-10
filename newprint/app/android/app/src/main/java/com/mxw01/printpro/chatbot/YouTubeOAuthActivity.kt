package com.mxw01.printpro.chatbot

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.browser.customtabs.CustomTabsIntent
import com.mxw01.printpro.R

/**
 * YouTube OAuth ile güvenli giriş
 * Chrome Custom Tabs kullanarak Google'ın güvenlik engelini aşar
 */
class YouTubeOAuthActivity : AppCompatActivity() {
    
    companion object {
        const val TAG = "YouTubeOAuth"
        const val OAUTH_REQUEST_CODE = 1001
    }
    
    private lateinit var cookieManager: YouTubeCookieManager
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        cookieManager = YouTubeCookieManager(this)
        
        // Chrome Custom Tab ile YouTube'u aç
        openYouTubeInCustomTab()
    }
    
    private fun openYouTubeInCustomTab() {
        try {
            val url = "https://www.youtube.com"
            
            val customTabsIntent = CustomTabsIntent.Builder()
                .setShowTitle(true)
                .setUrlBarHidingEnabled(false)
                .build()
            
            customTabsIntent.launchUrl(this, Uri.parse(url))
            
            Toast.makeText(
                this,
                "YouTube'a giriş yapın ve ardından uygulamaya geri dönün",
                Toast.LENGTH_LONG
            ).show()
            
            Log.d(TAG, "Chrome Custom Tab açıldı")
            
        } catch (e: Exception) {
            Log.e(TAG, "Custom Tab açılamadı: ${e.message}", e)
            Toast.makeText(this, "Tarayıcı açılamadı: ${e.message}", Toast.LENGTH_SHORT).show()
            finish()
        }
    }
    
    override fun onResume() {
        super.onResume()
        
        // Kullanıcı geri döndüğünde cookie'leri kontrol et
        checkAndExtractCookies()
    }
    
    private fun checkAndExtractCookies() {
        // WebView'dan cookie'leri al
        val cookies = cookieManager.extractFromWebView()
        
        if (cookies != null && cookies.isValid()) {
            Toast.makeText(this, "✅ Giriş başarılı!", Toast.LENGTH_SHORT).show()
            Log.d(TAG, "Cookie'ler başarıyla alındı")
            
            // Sonucu geri döndür
            setResult(RESULT_OK)
            finish()
        } else {
            Log.d(TAG, "Henüz geçerli cookie yok")
        }
    }
    
    override fun onBackPressed() {
        super.onBackPressed()
        setResult(RESULT_CANCELED)
    }
}
