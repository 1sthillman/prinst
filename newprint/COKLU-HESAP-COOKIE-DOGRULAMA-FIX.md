# Çoklu Hesap Cookie Doğrulama ve Çıkış Sistemi

## 🔍 Tespit Edilen Sorunlar

### 1. Cookie Doğrulama Eksikliği
```
account_1 cookies = 1394 chars  ← Eksik/geçersiz cookie
account_2 cookies = 1758 chars  ← Geçerli cookie
account_3 cookies = 1758 chars  ← account_2 ile AYNI cookie!
```

**Sorun:** `isAccountLoggedIn` sadece flag'e bakıyordu, cookie'nin gerçekten geçerli olup olmadığını kontrol etmiyordu.

### 2. WebView Yeniden Başlatma Sorunu
```
✓ Suffix set BAŞARILI: bot_account_1
⚠️ Suffix uyarısı: WebView already initialized
```

**Sorun:** Service durdurulup tekrar başlatılınca `setDataDirectorySuffix` çalışmıyordu çünkü WebView zaten initialize edilmişti.

### 3. Çıkış Sistemi Yoktu
Kullanıcı yanlış hesapla giriş yaptığında çıkış yapıp yeniden giriş yapamıyordu.

## ✅ Uygulanan Çözümler

### 1. Cookie Doğrulama (ChatBotPlugin.java)

```java
@PluginMethod
public void isAccountLoggedIn(PluginCall call) {
    String accountId = call.getString("accountId", "default");
    
    boolean loggedInFlag = prefs.getBoolean("logged_in_" + accountId, false);
    String cookies = prefs.getString("yt_cookies_" + accountId, null);
    
    // ✅ Cookie içinde SSID veya SID varsa gerçekten giriş yapılmış demektir
    boolean hasValidCookie = cookies != null && (
        cookies.contains("SID=") ||
        cookies.contains("SSID=") ||
        cookies.contains("HSID=")
    );
    
    // Cookie varsa VE geçerli YouTube cookie'si içeriyorsa giriş yapılmış sayılır
    boolean loggedIn = loggedInFlag && hasValidCookie;
    
    JSObject ret = new JSObject();
    ret.put("loggedIn", loggedIn);
    ret.put("hasValidCookie", hasValidCookie);
    ret.put("cookieLength", cookies != null ? cookies.length() : 0);
    call.resolve(ret);
}
```

**Kontrol edilen cookie'ler:**
- `SID` - Session ID
- `SSID` - Secure Session ID  
- `HSID` - Host Session ID

### 2. Çıkış Sistemi (ChatBotPlugin.java)

```java
@PluginMethod
public void logoutAccount(PluginCall call) {
    String accountId = call.getString("accountId", "default");
    
    // SharedPreferences'tan sil
    getContext()
        .getSharedPreferences("chatbot_accounts", Context.MODE_PRIVATE)
        .edit()
        .remove("logged_in_" + accountId)
        .remove("login_time_" + accountId)
        .remove("yt_cookies_" + accountId)
        .apply();
    
    JSObject ret = new JSObject();
    ret.put("success", true);
    call.resolve(ret);
    
    Log.d(TAG, "✅ Hesap çıkışı yapıldı: " + accountId);
}
```

### 3. WebView Yeniden Başlatma (HeadlessWebViewChatBotService.kt)

```kotlin
when {
    action.startsWith(ACTION_START) -> {
        // ✅ Eğer zaten çalışıyorsa eski WebView'ı temizle
        if (::webView.isInitialized) {
            Log.d(TAG, "♻️ Eski WebView temizleniyor, yeni video için...")
            stopHeadlessWebView()
        }
        
        val botId = intent?.getStringExtra("botId") ?: "default"
        val videoIdFromIntent = intent?.getStringExtra("videoId") ?: ""
        
        startForeground(notificationId, createNotification("Bot başlatılıyor..."))
        
        this.accountId = accountId
        this.botId = botId
        
        startHeadlessWebView(botId, accountId, videoIdFromIntent)
    }
}
```

### 4. UI Güncellemeleri (MultiAccountChatBotPage.tsx)

**Çıkış Butonu Eklendi:**
```tsx
{!account.isLoggedIn ? (
  <button onClick={() => handleLoginAccount(account.id)}>
    <LogIn className="w-4 h-4" />
    Giriş Yap
  </button>
) : (
  <button onClick={() => handleLogoutAccount(account.id)}>
    Çıkış Yap
  </button>
)}
```

**Polling Optimizasyonu:**
```tsx
useEffect(() => {
  // Her 3 saniyede bir durumları kontrol et (sadece giriş yapılmamış hesaplar için)
  statusCheckIntervalRef.current = setInterval(() => {
    const hasLoggedOutAccounts = accounts.some(a => !a.isLoggedIn);
    if (hasLoggedOutAccounts) {
      checkAllAccountsStatus();
    }
  }, 3000);
  
  return () => {
    if (statusCheckIntervalRef.current) {
      clearInterval(statusCheckIntervalRef.current);
    }
  };
}, [accounts]);
```

## 🎯 Kullanım Senaryosu

### Senaryo 1: Yanlış Hesapla Giriş Yapıldı

1. Kullanıcı `account_1` için giriş yapar ama yanlış Google hesabını seçer
2. Bot başlatılır ama chat input bulunamaz (giriş geçersiz)
3. Kullanıcı "Çıkış Yap" butonuna basar
4. Cookie'ler temizlenir
5. "Giriş Yap" butonu tekrar görünür
6. Kullanıcı doğru hesapla giriş yapar
7. Bot başarıyla çalışır

### Senaryo 2: Aynı Cookie ile Birden Fazla Hesap

```
account_2 cookies = 1758 chars
account_3 cookies = 1758 chars  ← AYNI!
```

**Çözüm:**
1. `account_3` için "Çıkış Yap"
2. Farklı bir Google hesabıyla giriş yap
3. Artık her hesap farklı cookie'ye sahip

### Senaryo 3: Service Yeniden Başlatma

```
Bot 1: account_1 → video_123 çalışıyor
Bot 1: account_1 → video_456 başlatılıyor
```

**Önceki Davranış:**
- WebView zaten initialize edilmiş
- Suffix set edilemiyor
- Yanlış cookie dizinine bakıyor

**Yeni Davranış:**
- Eski WebView temizleniyor
- Yeni WebView oluşturuluyor
- Doğru cookie dizini kullanılıyor

## 📊 Log Çıktıları

### Başarılı Giriş
```
Account login durumu: account_1 = true (flag=true, hasValidCookie=true, cookies=1758 chars)
```

### Geçersiz Cookie
```
Account login durumu: account_1 = false (flag=true, hasValidCookie=false, cookies=1394 chars)
```

### Çıkış Yapıldı
```
✅ Hesap çıkışı yapıldı: account_1
Account login durumu: account_1 = false (flag=false, hasValidCookie=false, cookies=null)
```

### WebView Yeniden Başlatma
```
♻️ Eski WebView temizleniyor, yeni video için...
=== Service başlatılıyor (action: START) ===
  botId: account_1
  accountId: account_1
  videoId (intent): new_video_id
```

## 🔧 Test Adımları

1. **Cookie Doğrulama Testi:**
   ```bash
   # Her hesap için cookie boyutunu kontrol et
   adb logcat | grep "cookies="
   ```

2. **Çıkış Testi:**
   - Bir hesaba giriş yap
   - "Çıkış Yap" butonuna bas
   - Log'da "✅ Hesap çıkışı yapıldı" mesajını gör
   - "Giriş Yap" butonu tekrar görünmeli

3. **Yeniden Başlatma Testi:**
   - Bir bot başlat
   - Aynı hesapla farklı video ID ile tekrar başlat
   - Log'da "♻️ Eski WebView temizleniyor" mesajını gör
   - Bot başarıyla çalışmalı

## 🚀 Sonraki Adımlar

1. **account_1 ve account_3'ü yeniden yapılandır:**
   - Çıkış yap
   - Farklı Google hesaplarıyla giriş yap
   - Cookie boyutlarını kontrol et

2. **Tüm hesapları test et:**
   - Her hesap farklı cookie'ye sahip olmalı
   - Her hesap chat input'u bulabilmeli
   - Her hesap mesaj gönderebilmeli

3. **Uzun süreli test:**
   - 3 hesabı aynı anda çalıştır
   - 1 saat boyunca izle
   - Hata loglarını kontrol et
