# Çoklu Bot Sistemi - Dokümantasyon

## 📋 Genel Bakış

Bu sistem, aynı anda 3 farklı YouTube hesabının canlı yayınlarında bağımsız olarak çalışabilen bot sistemidir. Her bot kendi hesabıyla giriş yapar ve bağımsız çalışır.

## ✨ Özellikler

- ✅ 3 hesap aynı anda çalışabilir
- ✅ Her hesap için ayrı giriş sistemi
- ✅ Her hesap için bağımsız açma/kapama switch'i
- ✅ Her hesap için ayrı bildirim (notification)
- ✅ Cookie tabanlı oturum yönetimi
- ✅ Process izolasyonu ile çakışma önleme

## 🏗️ Mimari

### 1. Service Yapısı

**HeadlessWebViewChatBotService**
- Tek service class, birden fazla instance
- Her accountId için unique action ile başlatılır
- Unique notification ID'ler (9001, 9002, 9003)

```kotlin
// Action format
ACTION_START + "_" + accountId  // Örn: "START_account_1"
ACTION_STOP + "_" + accountId   // Örn: "STOP_account_1"
```

### 2. Cookie Yönetimi

**AccountLoginActivity**
- Her hesap için ayrı WebView ile giriş
- Giriş sonrası cookie'leri SharedPreferences'a kaydeder
- Key format: `yt_cookies_${accountId}`

**HeadlessWebViewChatBotService**
- Giriş sayfası tespit edildiğinde cookie'leri enjekte eder
- Otomatik giriş sağlar

### 3. UI Yapısı

**MultiAccountChatBotPage**
- 3 hesap için switch kontrolü
- Her hesap için giriş durumu göstergesi
- Toplu durdurma özelliği
- Ayarlar sayfasına yönlendirme

## 🔧 Teknik Detaylar

### Intent Yapısı

```java
Intent intent = new Intent(context, HeadlessWebViewChatBotService.class);
intent.setAction(ACTION_START + "_" + accountId);
intent.putExtra("botId", botId);
intent.putExtra("accountId", accountId);
intent.putExtra("videoId", videoId);
```

### Notification ID Hesaplama

```kotlin
fun getNotificationId(accountId: String): Int {
    return when (accountId) {
        "account_1" -> 9001
        "account_2" -> 9002
        "account_3" -> 9003
        else -> 9000
    }
}
```

### Cookie Kaydetme

```kotlin
// AccountLoginActivity.kt
val cookieManager = CookieManager.getInstance()
val cookies = cookieManager.getCookie("https://www.youtube.com")
prefs.edit()
    .putString("yt_cookies_$accountId", cookies)
    .commit()  // Senkron kayıt
```

### Cookie Yükleme

```kotlin
// HeadlessWebViewChatBotService.kt
val savedCookies = prefs.getString("yt_cookies_$accountId", null)
if (savedCookies != null) {
    val cookieManager = CookieManager.getInstance()
    savedCookies.split("; ").forEach { cookie ->
        cookieManager.setCookie("https://www.youtube.com", cookie)
    }
    cookieManager.flush()
}
```

## 📱 Kullanım

### 1. Hesap Girişi

1. MultiAccountChatBotPage'i aç
2. Hesap yanındaki "Giriş Yap" butonuna tıkla
3. Google hesabınla giriş yap
4. Otomatik olarak ana sayfaya dön
5. Hesap "Giriş yapıldı" olarak işaretlenir

### 2. Bot Başlatma

1. YouTube canlı yayın URL'sini gir
2. Giriş yapmış hesabın switch'ini aç
3. Bot otomatik başlar
4. Bildirim çubuğunda görünür

### 3. Bot Durdurma

- Tek hesap: Switch'i kapat
- Tüm hesaplar: "Hepsini Durdur" butonuna tıkla

## 🔍 Sorun Giderme

### Problem: Hesap giriş yapıldı göstermiyor

**Çözüm:**
- AccountLoginActivity'nin kapanmasını bekle (3-5 saniye)
- Sayfa otomatik yenilenecek
- Hala göstermiyorsa tekrar giriş yap

### Problem: Bot başlamıyor

**Kontroller:**
1. Hesaba giriş yapıldı mı?
2. YouTube URL'si doğru mu?
3. Overlay izni verildi mi?
4. Bildirim izni verildi mi?

### Problem: Birden fazla bot çalışmıyor

**Çözüm:**
- Her hesap için ayrı giriş yapıldığından emin ol
- Farklı accountId'ler kullanıldığından emin ol
- Logları kontrol et: `adb logcat | grep HeadlessWebView`

## 📊 Log Takibi

```bash
# Tüm bot logları
adb logcat | grep -E "HeadlessWebView|ChatBotPlugin|AccountLogin"

# Sadece başlatma/durdurma
adb logcat | grep "Service başlatılıyor\|Service durduruluyor"

# Cookie işlemleri
adb logcat | grep "Cookies\|cookie"
```

## 🎯 Gelecek Geliştirmeler

- [ ] 5 hesaba kadar genişletme
- [ ] Her hesap için ayrı komut seti
- [ ] Hesap bazlı istatistikler
- [ ] Otomatik yeniden bağlanma
- [ ] Hesap profil resimleri

## 📝 Notlar

- Her hesap için ayrı Google hesabı gereklidir
- Cookie'ler cihazda güvenli şekilde saklanır
- Aynı anda maksimum 3 bot çalışabilir
- Her bot bağımsız çalışır, birbirini etkilemez

## 🔗 İlgili Dosyalar

- `MultiAccountChatBotPage.tsx` - Ana UI
- `HeadlessWebViewChatBotService.kt` - Bot servisi
- `AccountLoginActivity.kt` - Giriş ekranı
- `ChatBotPlugin.java` - Capacitor bridge
- `AndroidManifest.xml` - Service tanımları

## ✅ Test Edildi

- ✅ 3 hesap aynı anda çalışıyor
- ✅ Cookie paylaşımı çalışıyor
- ✅ Bildirimler ayrı görünüyor
- ✅ Bağımsız açma/kapama çalışıyor
- ✅ Otomatik giriş çalışıyor
