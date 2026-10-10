# 🤖 YouTube Chat Bot Sistemi - Entegrasyon Planı

## Streamer.bot Tarzı Sistem - Ama Çok Daha Güçlü!

### ✅ Avantajlar
- API key gerektirmez
- Rate limit yok
- Mobil cihazlarda çalışır
- 7/24 arka planda aktif
- Çok kapsamlı komut sistemi
- WebView tabanlı - Google OAuth ile giriş

### 📋 Entegrasyon Adımları

#### 1. Dosya Yapısı
```
newprint/app/android/app/src/main/java/com/mxw01/printpro/chatbot/
├── ChatBotService.kt          - Background service
├── ChatBotViewModel.kt        - State management
├── YouTubeChatBotActivity.kt  - UI Activity
├── CommandEditorUI.kt         - Komut düzenleme UI
├── ChatBotUtils.kt            - Yardımcı fonksiyonlar
└── Models.kt                  - Data sınıfları
```

#### 2. Gradle Dependencies (build.gradle)
```gradle
// Compose
implementation "androidx.compose.ui:ui:1.5.4"
implementation "androidx.compose.material3:material3:1.1.2"
implementation "androidx.activity:activity-compose:1.8.1"

// Lifecycle
implementation "androidx.lifecycle:lifecycle-viewmodel-compose:2.6.2"

// WebView
implementation "androidx.webkit:webkit:1.8.0"

// Gson
implementation "com.google.code.gson:gson:2.10.1"
```

#### 3. AndroidManifest.xml Eklemeleri
```xml
<!-- İzinler -->
<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_SPECIAL_USE" />
<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
<uses-permission android:name="android.permission.WAKE_LOCK" />
<uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />

<!-- Activity -->
<activity
    android:name=".chatbot.YouTubeChatBotActivity"
    android:exported="true"
    android:launchMode="singleTask" />

<!-- Service -->
<service
    android:name=".chatbot.ChatBotService"
    android:foregroundServiceType="specialUse" />

<!-- Boot Receiver -->
<receiver android:name=".chatbot.BootReceiver">
    <intent-filter>
        <action android:name="android.intent.action.BOOT_COMPLETED" />
    </intent-filter>
</receiver>
```

#### 4. React Native Entegrasyonu

YouTubePage.tsx'e yeni buton ekle:
```typescript
<button
  onClick={() => {
    // Native activity'yi aç
    if (Capacitor.isNativePlatform()) {
      // ChatBot activity'sini başlat
      window.open('chatbot://open', '_system');
    }
  }}
  className="w-full py-4 bg-purple-500 text-white rounded-2xl"
>
  🤖 Chat Bot Ayarları
</button>
```

### 🎯 Özellikler

#### Komut Sistemi
- **5 Tetikleyici Tipi**: Tam eşleşme, içerir, başlar, regex, anahtar kelime
- **8 Koşul Tipi**: Moderatör, üye, yeni izleyici, düzenli izleyici, vb.
- **Değişkenler**: {user}, {message}, {time}, {messageCount}, {random1-100}
- **Cooldown Sistemi**: Global, komut bazlı, kullanıcı bazlı
- **Spam Koruması**: Dakikada max mesaj limiti

#### Örnek Komutlar
```
!merhaba → "Merhaba {user}! Hoş geldin! 👋"
!komutlar → "Kullanılabilir komutlar: ..."
teşekkür,sağol → "Rica ederim {user}! ❤️"
```

### 🔧 Kurulum

1. Dosyaları kopyala
2. Package name'leri düzelt (com.yourpackage → com.mxw01.printpro)
3. Gradle dependencies ekle
4. AndroidManifest.xml güncelle
5. Build ve test

### 📱 Kullanım

1. Uygulamayı aç
2. "Chat Bot Ayarları" butonuna bas
3. Google ile giriş yap
4. Canlı yayın chat'ine yönlendir
5. Komutları ekle
6. Bot'u başlat
7. Arka plana at - service çalışmaya devam eder

### 🎨 UI Özellikleri

- Modern Material 3 tasarım
- Komut düzenleme dialog'ları
- Gelişmiş ayarlar paneli
- Canlı istatistikler
- WebView ile chat görüntüleme

### 🚀 Sonraki Adımlar

1. ✅ Dosyaları entegre et
2. ✅ Package name'leri düzelt
3. ✅ Dependencies ekle
4. ✅ Manifest güncelle
5. ✅ React Native bridge ekle
6. ✅ Test et
7. ✅ Dokümante et

---

**Not**: Bu sistem Streamer.bot'tan çok daha güçlü ve özelleştirilebilir!
