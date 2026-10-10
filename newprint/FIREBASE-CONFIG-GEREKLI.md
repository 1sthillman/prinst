# 🔥 FİREBASE YAPILANDIRMASI GEREKLİ

## ⚠️ ÖNEMLİ: Arka Plan Servisi İçin Firebase Config Gerekli

Güçlü arka plan servisinin çalışması için Firebase yapılandırması tamamlanmalıdır.

## Adım 1: Firebase Console'a Git

1. https://console.firebase.google.com/ adresine git
2. "rulopos" projesini seç

## Adım 2: Android Uygulaması Ekle (Eğer Yoksa)

1. Project Settings → General
2. "Add app" → Android
3. Package name: `com.mxw01.printpro`
4. App nickname: "Print Pro Android"
5. "Register app"

## Adım 3: google-services.json İndir

1. "Download google-services.json" butonuna tıkla
2. Dosyayı indir

## Adım 4: Dosyayı Doğru Konuma Kopyala

İndirdiğin `google-services.json` dosyasını şuraya kopyala:
```
newprint/app/android/app/google-services.json
```

**ÖNEMLİ**: Dosya tam olarak bu konumda olmalı!

## Adım 5: Dosyayı Düzenle (Gerekirse)

Dosyayı aç ve şunları kontrol et:
- `project_id`: "rulopos" olmalı
- `package_name`: "com.mxw01.printpro" olmalı

## Adım 6: Build ve Test

```bash
cd newprint/app
npm run build
npx cap sync android
cd android
./gradlew assembleDebug
```

## Kontrol

Build başarılı olursa:
✅ Firebase SDK aktif
✅ Native Firestore listener çalışır
✅ Arka plan servisi tam güçte

Build hata verirse:
❌ google-services.json eksik veya hatalı
❌ Dosya konumu yanlış
❌ Package name uyuşmuyor

## Test

1. APK'yı yükle
2. ST sayfasına git
3. "🔥 Güçlü Arka Plan Servisi" butonuna bas
4. Bildirimde "✅ Dinleniyor" yazmalı
5. Uygulamayı kapat
6. Ekranı kilitle
7. Başka bir cihazdan bağış gönder
8. **Bildirim sesi çalmalı ve yazdırma başlamalı!**

## Sorun Giderme

### "Firebase başlatılmamış" Hatası
- google-services.json dosyası eksik
- Dosya yanlış konumda
- Build sonrası sync yapılmamış

### "Auth hatası"
- Firebase Authentication etkin değil
- Anonymous sign-in kapalı

### "Firestore hatası"
- Firestore rules hatalı
- Network bağlantısı yok

## Firebase Console Ayarları

### Authentication
1. Authentication → Sign-in method
2. Anonymous → Enable

### Firestore
1. Firestore Database → Rules
2. Rules zaten deploy edildi (allow read/write: if true)

### Cloud Messaging (Opsiyonel)
- Bildirimler için gerekli değil
- Sadece Firestore yeterli

## Sonuç

google-services.json dosyası eklendikten sonra:
✅ Native Firebase SDK çalışır
✅ Uygulama kapalıyken bile dinler
✅ Doze mode'da bile çalışır
✅ Bildirim sesi çalar
✅ Otomatik yazdırma başlar

**DEMİR GİBİ SAĞLAM ARKA PLAN!**
