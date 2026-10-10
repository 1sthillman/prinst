# Firebase Kurulumu - Güçlü Arka Plan Servisi İçin

## ⚠️ ÖNEMLİ: Firebase Yapılandırması Gerekli

Güçlü arka plan servisinin çalışması için Firebase yapılandırması gereklidir.

## Adımlar:

### 1. Firebase Console'dan google-services.json İndir

1. https://console.firebase.google.com/ adresine git
2. Projenizi seçin (rulopos)
3. Project Settings → General
4. "Your apps" bölümünde Android uygulamanızı bulun
5. "google-services.json" dosyasını indirin

### 2. Dosyayı Doğru Konuma Kopyala

```bash
# İndirdiğiniz google-services.json dosyasını buraya kopyalayın:
newprint/app/android/app/google-services.json
```

### 3. Build ve Test

```bash
cd newprint/app
npm run build
npx cap sync android
cd android
./gradlew assembleDebug
```

## Kontrol

Eğer google-services.json eksikse, servis şu hatayı verecektir:
```
⚠️ Firebase başlatılmamış - google-services.json gerekli
```

## Mevcut Firebase Config

Projenizde zaten Firebase kullanılıyor:
- Project ID: rulopos
- Web config: `.env` dosyasında

Android için de aynı projenin `google-services.json` dosyası gerekli.

## Test

1. APK'yı yükle
2. ST sayfasına git
3. "🔥 Güçlü Arka Plan Servisi" butonuna bas
4. Bildirimde "✅ Dinleniyor" yazmalı
5. Uygulamayı kapat
6. Başka bir cihazdan bağış gönder
7. Bildirim sesi çalmalı ve yazdırma başlamalı
