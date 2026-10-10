# WebView Data Directory Suffix Fix

## Problem
WebView ilk kez `new WebView(context)` ile oluşturulduğunda, `setDataDirectorySuffix` çağrılmadan önce bile Android default storage'ı başlatıyor. Bu yüzden suffix geç kalıyor ve birden fazla hesap için WebView izolasyonu sağlanamıyor.

## Çözüm

### ✅ Doğru Yöntem: Static Method Kullanımı

`WebView.setDataDirectorySuffix()` **static** bir metoddur ve WebView nesnesi oluşturulmadan **ÖNCE** çağrılmalıdır.

```kotlin
// ✅ DOĞRU - WebView oluşmadan ÖNCE
if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
    WebView.setDataDirectorySuffix("bot_$accountId")
    Log.d(TAG, "✓ Static suffix set: bot_$accountId")
}

// Sonra WebView'i oluştur
webView = WebView(this)
```

### ❌ Yanlış Yöntem: Reflection ile Settings Üzerinden

```kotlin
// ❌ YANLIŞ - Reflection gereksiz ve çalışmaz
val method = webView.settings.javaClass
    .getMethod("setDataDirectorySuffix", String::class.java)
method.invoke(webView.settings, suffix)
```

## Uygulama

### 1. AccountLoginActivity.kt

```kotlin
override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    
    val accountId = intent.getStringExtra("accountId") ?: "default"
    val suffix = "bot_$accountId"
    
    // ✅ WebView OLUŞMADAN ÖNCE — static çağrı
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        WebView.setDataDirectorySuffix(suffix)
        Log.d(TAG, "✓ Static suffix set: $suffix")
    }
    
    // Artık WebView'i oluşturabilirsin
    webView = WebView(this)
    // ... geri kalan kod
}
```

### 2. HeadlessWebViewChatBotService.kt

```kotlin
private fun createHeadlessWebView(videoId: String) {
    // ✅ WebView OLUŞMADAN ÖNCE — static çağrı
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        WebView.setDataDirectorySuffix("bot_$accountId")
        Log.d(TAG, "✓ Static suffix set: bot_$accountId")
    }
    
    // Sonra WebView'i oluştur
    webView = WebView(this)
    // ... geri kalan kod
}
```

### 3. AndroidManifest.xml - Process İzolasyonu

Her bot için ayrı process kullanarak suffix çakışmasını önle:

```xml
<!-- Headless WebView Chat Bot Service -->
<service
    android:name="com.mxw01.printpro.chatbot.HeadlessWebViewChatBotService"
    android:exported="false"
    android:stopWithTask="false"
    android:foregroundServiceType="specialUse"
    android:process=":chatbot_headless">
    <property
        android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE"
        android:value="youtube_headless_webview_chat_bot" />
</service>

<!-- Account Login Activity -->
<activity
    android:name=".chatbot.AccountLoginActivity"
    android:exported="false"
    android:theme="@style/AppTheme"
    android:label="YouTube Hesap Girişi"
    android:process=":chatbot_login" />
```

## Önemli Notlar

### Process-Global Ayar
`setDataDirectorySuffix` **process-global** bir ayardır. Bir kez set edilince o process'teki tüm WebView'lar onu kullanır.

### Çoklu Bot Desteği
Aynı process içinde farklı suffix ile birden fazla WebView aynı anda açık olamaz. Bu yüzden:

- Her `HeadlessWebViewChatBotService` ayrı bir foreground service olarak çalışmalı
- Her biri kendi başlangıcında suffix'i set etmeli
- Her servis ayrı bir process'te çalışmalı (`:chatbot_headless`, `:chatbot_login`, vb.)

### API Level
`WebView.setDataDirectorySuffix()` API 28 (Android 9.0 Pie) ve üzeri için mevcuttur:

```kotlin
if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
    WebView.setDataDirectorySuffix(suffix)
}
```

Android 9.0 altında WebView izolasyonu desteklenmez.

## Avantajlar

1. **Hesap İzolasyonu**: Her bot kendi cookie ve storage'ına sahip
2. **Çakışma Yok**: Farklı hesaplar birbirini etkilemez
3. **Güvenlik**: Her hesap izole ortamda çalışır
4. **Reflection Yok**: Public API kullanımı, daha güvenli ve stabil

## Test

```bash
# APK oluştur
cd newprint/app/android
./gradlew assembleRelease

# Logcat ile kontrol et
adb logcat | grep "Static suffix set"
```

Başarılı çıktı:
```
✓ Static suffix set: bot_account1
✓ Static suffix set: bot_account2
```

## Referanslar

- [WebView.setDataDirectorySuffix() - Android Docs](https://developer.android.com/reference/android/webkit/WebView#setDataDirectorySuffix(java.lang.String))
- API Level: 28+ (Android 9.0 Pie)
- Static method, WebView instance'ı gerektirmez
