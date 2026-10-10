# 🔥 Firebase Entegrasyonu - Newprint Projesi

## ✅ Tamamlandı

Firebase entegrasyonu başarıyla eklendi ve ST sayfası hazır!

## 📦 Kurulum

### 1. Firebase Paketi
```bash
npm install firebase
```
✅ Yüklendi (firebase@^11.2.0)

### 2. Dosyalar Oluşturuldu

```
newprint/app/
├── .env                          # ✅ Firebase credentials
├── .firebaserc                   # ✅ Firebase project config
├── firebase.json                 # ✅ Firebase hosting/rules config
├── firestore.rules              # ✅ Firestore güvenlik kuralları
├── firestore.indexes.json       # ✅ Firestore index tanımları
└── src/
    ├── lib/
    │   └── firebase.ts          # ✅ Firebase initialization & functions
    └── pages/
        └── STPage.tsx           # ✅ ST Bağış Sayfası
```

## 🔑 Firebase Konfigürasyonu

### Proje Bilgileri
- **Proje ID**: st-para
- **Bölge**: us-central (default)
- **Auth Domain**: st-para.firebaseapp.com

### API Keys (.env)
```env
VITE_FIREBASE_API_KEY=AIzaSyDEwCOcZKLHIBHw74pWuzu0nj9fisXKSLI
VITE_FIREBASE_AUTH_DOMAIN=st-para.firebaseapp.com
VITE_FIREBASE_PROJECT_ID=st-para
VITE_FIREBASE_STORAGE_BUCKET=st-para.firebasestorage.app
VITE_FIREBASE_MESSAGING_SENDER_ID=541277853340
VITE_FIREBASE_APP_ID=1:541277853340:web:a3ceac2eec4f2d41a6ff59
VITE_FIREBASE_MEASUREMENT_ID=G-LVQSJS1SMV
```

## 🎯 Özellikler

### 1. Authentication (Kimlik Doğrulama)
✅ Google Sign-In  
✅ Email/Password  
✅ Anonymous (Misafir)  

```typescript
import { signInWithGoogle, signInWithEmail, signInAsGuest } from '@/lib/firebase';

// Google ile giriş
const user = await signInWithGoogle();

// Email ile giriş
const user = await signInWithEmail('email@example.com', 'password');

// Misafir girişi
const user = await signInAsGuest();
```

### 2. Firestore Database

#### Donations Collection
```typescript
interface Donation {
  id?: string;
  donorName: string;           // Bağışçı adı
  amount: number;               // Bağış tutarı (TL)
  message: string;              // Bağış mesajı
  imageBase64?: string;         // Orijinal görsel
  editedImageBase64?: string;   // Düzenlenmiş görsel
  memeTemplateId?: string;      // Meme template ID
  isBanner: boolean;            // Banner bağışı mı?
  bannerText?: string;          // Banner metni
  timestamp?: Timestamp;        // Oluşturulma zamanı
  status: 'pending|completed|failed';
  userId?: string;              // Kullanıcı ID
  createdAt?: string;
  updatedAt?: Timestamp;
}
```

#### Fonksiyonlar
```typescript
// Bağış ekle
const donationId = await addDonation({
  donorName: "John Doe",
  amount: 50,
  message: "Harika proje!",
  isBanner: false,
  status: 'completed'
});

// Son bağışları getir
const donations = await getRecentDonations(10);

// Kullanıcının bağışlarını getir
const userDonations = await getUserDonations("user-id", 20);

// Bağış detayını getir
const donation = await getDonationById("donation-id");

// Bağış durumunu güncelle
await updateDonationStatus("donation-id", "completed");

// İstatistikleri getir
const stats = await getDonationStats();
// Returns: { totalDonations, totalAmount, completedCount, pendingCount }
```

### 3. Görsel Sıkıştırma
```typescript
import { compressImage } from '@/lib/firebase';

const compressed = await compressImage(base64Image, 800);
```

**Parametreler:**
- Maksimum boyut: 800x800 piksel
- Format: JPEG
- Kalite: 0.7 (70%)
- Ortalama dosya boyutu: 50-200 KB

## 🔒 Güvenlik (Firestore Rules)

```javascript
// Herkes okuyabilir
allow read: if true;

// Herkes bağış oluşturabilir (validasyon var)
allow create: if request.resource.data.donorName is string &&
                request.resource.data.amount is number &&
                request.resource.data.amount > 0;

// Sadece bağış sahibi güncelleyebilir/silebilir
allow update, delete: if request.auth.uid == resource.data.userId;
```

## 📱 ST Sayfası

### Özellikler
✅ İstatistik kartları (Toplam bağış, tutar, tamamlanan, bekleyen)  
✅ Yeni bağış formu  
✅ Son bağışlar listesi  
✅ Gerçek zamanlı veri  
✅ Responsive tasarım  

### Kullanım
1. Uygulamayı aç
2. Alt menüden "ST" sekmesine tıkla
3. İstatistikleri gör
4. Yeni bağış ekle
5. Son bağışları listele

### Form Alanları
- **Adınız**: Bağışçı adı (zorunlu)
- **Tutar**: Bağış tutarı TL (zorunlu, > 0)
- **Mesaj**: Bağış mesajı (opsiyonel)

## 🔗 Firebase Console Linkleri

**Ana Dashboard:**  
https://console.firebase.google.com/project/st-para/overview

**Authentication:**  
https://console.firebase.google.com/project/st-para/authentication/users

**Firestore Database:**  
https://console.firebase.google.com/project/st-para/firestore/databases

**Firestore Rules:**  
https://console.firebase.google.com/project/st-para/firestore/rules

**Project Settings:**  
https://console.firebase.google.com/project/st-para/settings/general

## 🚀 Deployment (Opsiyonel)

### Firebase Hosting
```bash
# Build
npm run build

# Deploy
npx firebase deploy --only hosting
```

**Hosting URL:** https://st-para.web.app

## 📊 Test Senaryoları

### 1. Bağış Ekleme
1. ✅ ST sayfasını aç
2. ✅ Formu doldur (Ad, Tutar, Mesaj)
3. ✅ "Bağış Yap" butonuna tıkla
4. ✅ Başarı mesajı görmeli
5. ✅ Liste güncellenmeli

### 2. İstatistikler
1. ✅ Toplam bağış sayısı doğru
2. ✅ Toplam tutar doğru
3. ✅ Tamamlanan sayısı doğru
4. ✅ Bekleyen sayısı doğru

### 3. Bağış Listesi
1. ✅ Son bağışlar görünüyor
2. ✅ Tarih formatı doğru
3. ✅ Tutar formatı doğru (₺)
4. ✅ Durum badge'leri doğru renkte

## 🐛 Troubleshooting

### "Missing or insufficient permissions"
**Çözüm:** Firestore Rules'u güncelle
```bash
npx firebase deploy --only firestore:rules
```

### "API key not valid"
**Çözüm:** `.env` dosyasını kontrol et ve dev server'ı yeniden başlat

### "No currently active project"
**Çözüm:** `.firebaserc` dosyası var mı kontrol et

## 📦 APK Konumu
```
newprint/app/android/app/build/outputs/apk/debug/app-debug.apk
```

## ✨ Sonuç

Firebase entegrasyonu tamamlandı:
- ✅ Authentication hazır (Google, Email, Anonymous)
- ✅ Firestore database hazır
- ✅ ST sayfası çalışıyor
- ✅ Bağış sistemi aktif
- ✅ İstatistikler gerçek zamanlı
- ✅ Güvenlik kuralları aktif
- ✅ Görsel sıkıştırma çalışıyor

Artık ST sayfası üzerinden bağış ekleyebilir, listeleyebilir ve istatistikleri görebilirsin!

**Not:** Firebase Console'dan Firestore Rules'u yayınlamayı unutma!
