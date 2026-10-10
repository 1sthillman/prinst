package com.mxw01.printpro.chatbot

import android.content.Intent
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

/**
 * Manuel cookie girişi
 * Kullanıcı Chrome'dan cookie'leri kopyalayıp yapıştırır
 * WebView YOK - Sadece metin girişi
 */
class ManualCookieEntryActivity : AppCompatActivity() {
    
    private lateinit var cookieStore: CookieStore
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        cookieStore = CookieStore(java.io.File(filesDir, "yt_cookies.json"))
        
        // UI oluştur
        val scrollView = ScrollView(this)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }
        
        val title = TextView(this).apply {
            text = "YouTube Cookie Girişi"
            textSize = 24f
            setPadding(0, 0, 0, 32)
        }
        
        val instructions = TextView(this).apply {
            text = """
                📱 TELEFONDAN COOKIE ALMA:
                
                1. Play Store'dan "Kiwi Browser" indir
                2. Kiwi'de youtube.com'a git ve giriş yap
                3. Menü > Developer tools > Console
                4. Yaz: document.cookie
                5. Çıkan metni kopyala ve aşağıya yapıştır
                
                💻 BİLGİSAYARDAN:
                
                1. Chrome'u aç
                2. youtube.com'a git ve giriş yap
                3. F12 tuşuna bas
                4. Console sekmesine git
                5. Yaz: document.cookie
                6. Kopyala ve WhatsApp/Mail ile kendine gönder
                7. Telefondan kopyala ve aşağıya yapıştır
                
                ⚠️ ÖNEMLİ: WebView ÇALIŞMIYOR!
                Google engelliyor, o yüzden manuel giriyoruz.
            """.trimIndent()
            setPadding(16, 16, 16, 16)
            setBackgroundColor(0xFFE3F2FD.toInt())
            textSize = 13f
        }
        
        // Tüm cookie string
        val fullCookieInput = EditText(this).apply {
            hint = "Tüm cookie string'i buraya yapıştır (document.cookie çıktısı)"
            setPadding(16, 32, 16, 16)
            minLines = 5
            maxLines = 10
            setHorizontallyScrolling(false)
        }
        
        val orText = TextView(this).apply {
            text = "--- VEYA TEK TEK GİR ---"
            textAlignment = TextView.TEXT_ALIGNMENT_CENTER
            setPadding(0, 32, 0, 16)
        }
        
        // Cookie input alanları
        val sapisidInput = EditText(this).apply {
            hint = "SAPISID (ZORUNLU)"
            setPadding(16, 16, 16, 16)
        }
        
        val sidInput = EditText(this).apply {
            hint = "SID (ZORUNLU)"
            setPadding(16, 16, 16, 16)
        }
        
        val hsidInput = EditText(this).apply {
            hint = "HSID (opsiyonel)"
            setPadding(16, 16, 16, 16)
        }
        
        val ssidInput = EditText(this).apply {
            hint = "SSID (opsiyonel)"
            setPadding(16, 16, 16, 16)
        }
        
        val apisidInput = EditText(this).apply {
            hint = "APISID (opsiyonel)"
            setPadding(16, 16, 16, 16)
        }
        
        val saveButton = Button(this).apply {
            text = "KAYDET VE KULLAN"
            setPadding(0, 32, 0, 0)
            textSize = 18f
            setOnClickListener {
                saveCookies(
                    sapisidInput.text.toString(),
                    sidInput.text.toString(),
                    hsidInput.text.toString(),
                    ssidInput.text.toString(),
                    apisidInput.text.toString(),
                    fullCookieInput.text.toString()
                )
            }
        }
        
        val helpButton = Button(this).apply {
            text = "Nasıl Alınır? (YouTube'da Video Aç)"
            setPadding(0, 16, 0, 0)
            setOnClickListener {
                // YouTube'da rehber videosu aç
                val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.youtube.com/results?search_query=how+to+get+youtube+cookies"))
                startActivity(intent)
            }
        }
        
        val kiwiBrowserButton = Button(this).apply {
            text = "📱 Kiwi Browser İndir (Telefondan Cookie İçin)"
            setPadding(0, 8, 0, 0)
            setBackgroundColor(0xFF4CAF50.toInt())
            setTextColor(0xFFFFFFFF.toInt())
            setOnClickListener {
                // Play Store'da Kiwi Browser'ı aç
                val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://play.google.com/store/apps/details?id=com.kiwibrowser.browser"))
                startActivity(intent)
            }
        }
        
        layout.addView(title)
        layout.addView(instructions)
        layout.addView(fullCookieInput)
        layout.addView(orText)
        layout.addView(sapisidInput)
        layout.addView(sidInput)
        layout.addView(hsidInput)
        layout.addView(ssidInput)
        layout.addView(apisidInput)
        layout.addView(saveButton)
        layout.addView(helpButton)
        
        scrollView.addView(layout)
        setContentView(scrollView)
    }
    
    private fun saveCookies(
        sapisid: String,
        sid: String,
        hsid: String,
        ssid: String,
        apisid: String,
        fullCookie: String
    ) {
        try {
            val cookies = if (fullCookie.isNotBlank()) {
                // Tüm cookie string'den parse et
                parseCookieString(fullCookie)
            } else {
                // Manuel girilen değerlerden oluştur
                YoutubeCookies(
                    SAPISID = sapisid.ifBlank { "" },
                    SID = sid.ifBlank { "" },
                    HSID = hsid.ifBlank { "" },
                    SSID = ssid.ifBlank { "" },
                    APISID = apisid.ifBlank { "" }
                )
            }
            
            if (!cookies.isValid()) {
                Toast.makeText(
                    this,
                    "❌ En az SAPISID ve SID gerekli!",
                    Toast.LENGTH_LONG
                ).show()
                return
            }
            
            // Kaydet
            cookieStore.save(cookies)
            
            Toast.makeText(this, "✅ Cookie'ler kaydedildi!", Toast.LENGTH_SHORT).show()
            setResult(RESULT_OK)
            finish()
            
        } catch (e: Exception) {
            Toast.makeText(
                this,
                "❌ Hata: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}
