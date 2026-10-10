package com.mxw01.printpro.chatbot

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.tasks.Task

/**
 * Google Sign-In ile YouTube girişi
 * UYGULAMA İÇİNDE ÇALIŞIR - WebView değil!
 */
class GoogleSignInActivity : AppCompatActivity() {
    
    private lateinit var googleSignInClient: GoogleSignInClient
    private lateinit var statusText: TextView
    
    companion object {
        private const val RC_SIGN_IN = 9001
        private const val TAG = "GoogleSignIn"
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // UI
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }
        
        val title = TextView(this).apply {
            text = "Google ile Giriş Yap"
            textSize = 24f
            setPadding(0, 0, 0, 32)
        }
        
        statusText = TextView(this).apply {
            text = "Google hesabınızla giriş yapın"
            setPadding(0, 0, 0, 32)
        }
        
        val signInButton = Button(this).apply {
            text = "Google ile Giriş Yap"
            textSize = 18f
            setPadding(0, 32, 0, 32)
            setOnClickListener {
                signIn()
            }
        }
        
        layout.addView(title)
        layout.addView(statusText)
        layout.addView(signInButton)
        
        setContentView(layout)
        
        // Google Sign-In yapılandır
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestProfile()
            .requestIdToken(getString(com.mxw01.printpro.R.string.default_web_client_id))
            .build()
        
        googleSignInClient = GoogleSignIn.getClient(this, gso)
        
        // Zaten giriş yapılmış mı kontrol et
        val account = GoogleSignIn.getLastSignedInAccount(this)
        if (account != null) {
            updateUI(account)
        }
    }
    
    private fun signIn() {
        statusText.text = "Google girişi açılıyor..."
        val signInIntent = googleSignInClient.signInIntent
        startActivityForResult(signInIntent, RC_SIGN_IN)
    }
    
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        
        if (requestCode == RC_SIGN_IN) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(data)
            handleSignInResult(task)
        }
    }
    
    private fun handleSignInResult(completedTask: Task<GoogleSignInAccount>) {
        try {
            val account = completedTask.getResult(ApiException::class.java)
            updateUI(account)
        } catch (e: ApiException) {
            Log.e(TAG, "signInResult:failed code=" + e.statusCode)
            statusText.text = "Giriş başarısız: ${e.message}"
            Toast.makeText(this, "Giriş başarısız", Toast.LENGTH_SHORT).show()
        }
    }
    
    private fun updateUI(account: GoogleSignInAccount?) {
        if (account != null) {
            statusText.text = """
                ✅ Giriş başarılı!
                
                Email: ${account.email}
                Ad: ${account.displayName}
                
                Token alınıyor...
            """.trimIndent()
            
            // ID Token'ı al
            val idToken = account.idToken
            if (idToken != null) {
                Log.d(TAG, "ID Token: $idToken")
                
                // Token'ı YouTube cookie'sine çevir
                convertTokenToCookie(idToken, account.email ?: "")
            } else {
                statusText.text = "❌ Token alınamadı"
            }
        }
    }
    
    private fun convertTokenToCookie(idToken: String, email: String) {
        // TODO: ID Token'ı YouTube cookie'sine çevir
        // Bu kısım YouTube API ile yapılmalı
        
        statusText.text = """
            ✅ Giriş tamamlandı!
            
            Email: $email
            Token: ${idToken.take(20)}...
            
            ⚠️ YouTube cookie dönüşümü yapılıyor...
        """.trimIndent()
        
        Toast.makeText(this, "Giriş başarılı!", Toast.LENGTH_SHORT).show()
        
        // Şimdilik token'ı kaydet
        getSharedPreferences("google_auth", MODE_PRIVATE)
            .edit()
            .putString("id_token", idToken)
            .putString("email", email)
            .apply()
        
        setResult(RESULT_OK)
        finish()
    }
}
