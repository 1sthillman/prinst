package com.mxw01.printpro.chatbot

import android.accounts.Account
import android.accounts.AccountManager
import android.content.Intent
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.mxw01.printpro.R

/**
 * Cihazın Google hesabını kullan
 * Kullanıcı zaten telefonunda Google'a giriş yapmış!
 */
class DeviceAccountActivity : AppCompatActivity() {
    
    private lateinit var accountManager: AccountManager
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        accountManager = AccountManager.get(this)
        
        // UI
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }
        
        val title = TextView(this).apply {
            text = "Google Hesabı Seç"
            textSize = 24f
            setPadding(0, 0, 0, 32)
        }
        
        val info = TextView(this).apply {
            text = "Telefonunuzda kayıtlı Google hesaplarından birini seçin:"
            setPadding(0, 0, 0, 16)
        }
        
        // Google hesaplarını listele
        val accounts = accountManager.getAccountsByType("com.google")
        
        if (accounts.isEmpty()) {
            val noAccount = TextView(this).apply {
                text = "❌ Telefonda Google hesabı bulunamadı\n\nAyarlar > Hesaplar'dan Google hesabı ekleyin"
                setPadding(0, 32, 0, 32)
                setBackgroundColor(0xFFFFEEEE.toInt())
                setPadding(16, 16, 16, 16)
            }
            layout.addView(title)
            layout.addView(noAccount)
        } else {
            layout.addView(title)
            layout.addView(info)
            
            accounts.forEach { account ->
                val accountButton = Button(this).apply {
                    text = account.name
                    setPadding(0, 16, 0, 0)
                    setOnClickListener {
                        selectAccount(account)
                    }
                }
                layout.addView(accountButton)
            }
        }
        
        setContentView(layout)
    }
    
    private fun selectAccount(account: Account) {
        Toast.makeText(this, "Hesap seçildi: ${account.name}", Toast.LENGTH_SHORT).show()
        
        // Hesabı kaydet
        getSharedPreferences("google_account", MODE_PRIVATE)
            .edit()
            .putString("account_name", account.name)
            .putString("account_type", account.type)
            .apply()
        
        // TODO: Bu hesapla YouTube cookie'si al
        // AccountManager.getAuthToken() kullanılabilir ama
        // YouTube için özel scope gerekiyor
        
        Toast.makeText(this, "✅ Hesap kaydedildi", Toast.LENGTH_SHORT).show()
        setResult(RESULT_OK)
        finish()
    }
}
