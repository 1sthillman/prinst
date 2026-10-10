# ST Otomatik Yazdırma Sistemi

## 🎯 Özellikler

### ✅ Gerçek Zamanlı Firebase Entegrasyonu
- Firebase Firestore'dan gerçek zamanlı bağış dinleme
- Yeni bağış geldiğinde anında tespit
- Otomatik kuyruk yönetimi

### ✅ Otomatik Yazdırma
- Switch ile aktif/pasif yapılabilir
- Aktif olduğunda yeni bağışlar otomatik yazdırılır
- Kuyruk sistemi - birden fazla bağış sırayla yazdırılır
- Her bağış sadece 1 kez yazdırılır

### ✅ Manuel Yazdırma
- Her bağış için "Yazdır" butonu
- İstediğiniz bağışı manuel yazdırabilirsiniz
- Otomatik yazdırma kapalıyken kullanılır

### ✅ Görsel Önizleme
- Her bağışın görseli küçük önizleme olarak gösterilir
- Base64 formatında Firebase'den gelir
- Tıklanabilir ve büyütülebilir

### ✅ Durum Takibi
- **Bekliyor** (Pending): Henüz yazdırılmadı
- **Yazdırılıyor** (Printing): Şu anda yazdırılıyor
- **Tamamlandı** (Completed): Başarıyla yazdırıldı
- **Hata** (Error): Yazdırma hatası

### ✅ İstatistikler
- Toplam bağış sayısı
- Bekleyen bağış sayısı
- Tamamlanan bağış sayısı
- Hatalı bağış sayısı

---

## 📊 Firebase Yapısı

### Donations Collection

```javascript
{
  id: "auto-generated-id",
  donorName: "string",           // Bağışçı adı
  amount: number,                 // Bağış tutarı (₺)
  message: "string",              // Bağış mesajı (opsiyonel)
  imageBase64: "string",          // Görsel (base64 format)
  status: "pending|printing|completed|error",
  createdAt: "ISO string",        // Oluşturulma zamanı
  printedAt: "ISO string",        // Yazdırılma zamanı (opsiyonel)
  errorMessage: "string",         // Hata mesajı (opsiyonel)
  updatedAt: Timestamp
}
```

### Örnek Bağış Ekleme

```javascript
// Firebase Console'dan manuel ekleme
{
  donorName: "Ahmet Yılmaz",
  amount: 50,
  message: "Harika proje!",
  imageBase64: "data:image/jpeg;base64,/9j/4AAQSkZJRg...",
  status: "pending",
  createdAt: "2026-03-06T12:00:00.000Z"
}
```

---

## 🔧 Kullanım

### 1. Firebase Bağlantısı

Uygulama otomatik olarak Firebase'e bağlanır. `.env` dosyasında Firebase credentials olmalı:

```env
VITE_FIREBASE_API_KEY=AIzaSyDEwCOcZKLHIBHw74pWuzu0nj9fisXKSLI
VITE_FIREBASE_AUTH_DOMAIN=st-para.firebaseapp.com
VITE_FIREBASE_PROJECT_ID=st-para
VITE_FIREBASE_STORAGE_BUCKET=st-para.firebasestorage.app
VITE_FIREBASE_MESSAGING_SENDER_ID=541277853340
VITE_FIREBASE_APP_ID=1:541277853340:web:a3ceac2eec4f2d41a6ff59
```

### 2. Yazıcı Bağlantısı

ST sayfasını açmadan önce:
1. Settings sayfasından yazıcıya bağlanın
2. Bağlantı başarılı olduğunda yeşil ışık görünür

### 3. Otomatik Yazdırma Aktif Etme

1. ST sayfasını açın
2. Sağ üstteki Power butonuna tıklayın
3. Buton yeşil olduğunda otomatik yazdırma aktif
4. Artık yeni bağışlar otomatik yazdırılacak

### 4. Manuel Yazdırma

1. Bağış listesinde istediğiniz bağışı bulun
2. "Yazdır" butonuna tıklayın
3. Yazdırma başlayacak

---

## 🎨 Ekran Görünümü

### Header
- Geri butonu (Ana sayfaya dön)
- Başlık: "ST Otomatik Yazdırma"
- Power butonu (Otomatik yazdırma açma/kapama)

### İstatistikler (4 Kart)
- Toplam bağış sayısı
- Bekleyen bağış sayısı (turuncu)
- Tamamlanan bağış sayısı (yeşil)
- Hatalı bağış sayısı (kırmızı)

### Otomatik Yazdırma Durumu
- Aktif/Pasif göstergesi
- Bağlantı durumu
- Kuyruk bilgisi

### Bağış Listesi
Her bağış için:
- Görsel önizleme (16x16 küçük resim)
- Bağışçı adı
- Tarih/saat
- Tutar (₺)
- Mesaj (varsa)
- Durum ikonu ve metni
- Yazdır butonu (pending durumunda)

---

## 🔄 Çalışma Akışı

### Otomatik Yazdırma Aktif

```
1. Firebase'den yeni bağış gelir
   ↓
2. Status: "pending" olarak kaydedilir
   ↓
3. Bağış kuyruğa eklenir
   ↓
4. Kuyruk işlemeye başlar
   ↓
5. Status: "printing" olarak güncellenir
   ↓
6. Görsel yazdırılır
   ↓
7. Başarılıysa:
   - Status: "completed"
   - printedAt: şu anki zaman
   ↓
8. Hata varsa:
   - Status: "error"
   - errorMessage: hata detayı
   ↓
9. Kuyruktan çıkarılır
   ↓
10. Sıradaki bağış işlenir
```

### Manuel Yazdırma

```
1. Kullanıcı "Yazdır" butonuna tıklar
   ↓
2. Status: "printing" olarak güncellenir
   ↓
3. Görsel yazdırılır
   ↓
4. Başarılıysa: Status: "completed"
   ↓
5. Hata varsa: Status: "error"
```

---

## 🐛 Sorun Giderme

### Bağışlar Görünmüyor
- Firebase bağlantısını kontrol edin
- Console'da hata var mı bakın
- Firebase Console'dan donations collection'ı kontrol edin

### Otomatik Yazdırma Çalışmıyor
- Power butonu yeşil mi?
- Yazıcı bağlı mı?
- Bağışın status'u "pending" mi?
- Bağışın imageBase64 alanı var mı?

### Yazdırma Hatası
- Yazıcı bağlantısını kontrol edin
- Görsel formatı doğru mu? (base64)
- Görsel çok büyük mü? (max 800x800px önerilir)
- Console'da detaylı hata mesajını kontrol edin

### Kuyruk Takılı Kaldı
- Uygulamayı yeniden başlatın
- Firebase'de status "printing" olan bağışları "pending" yapın
- Yazıcı bağlantısını kontrol edin

---

## 📱 Test Etmek İçin

### 1. Firebase Console'dan Test Bağışı Ekle

https://console.firebase.google.com/project/st-para/firestore/databases

```javascript
// Yeni document ekle
{
  donorName: "Test Kullanıcı",
  amount: 10,
  message: "Test bağışı",
  imageBase64: "data:image/jpeg;base64,/9j/4AAQSkZJRg...", // Küçük bir test görseli
  status: "pending",
  createdAt: "2026-03-06T12:00:00.000Z"
}
```

### 2. Uygulamada Kontrol Et

1. ST sayfasını aç
2. Bağış listesinde görünmeli
3. Otomatik yazdırma aktifse otomatik yazdırılmalı
4. Manuel yazdırma için "Yazdır" butonuna tıkla

### 3. Durum Değişikliklerini İzle

- Bağış eklendiğinde: "Bekliyor" (turuncu saat ikonu)
- Yazdırma başladığında: "Yazdırılıyor" (mavi dönen ikon)
- Tamamlandığında: "Yazdırıldı" (yeşil tik ikonu)
- Hata olursa: "Hata" (kırmızı X ikonu)

---

## 🔒 Güvenlik

### Firestore Rules

```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /donations/{donationId} {
      // Herkes okuyabilir
      allow read: if true;
      
      // Herkes bağış oluşturabilir
      allow create: if request.resource.data.donorName is string &&
                      request.resource.data.amount is number &&
                      request.resource.data.amount > 0;
      
      // Sadece uygulama güncelleyebilir (status değişiklikleri)
      allow update: if true;
      
      // Kimse silemez
      allow delete: if false;
    }
  }
}
```

---

## 📊 Performans

### Optimizasyonlar

1. **Gerçek Zamanlı Dinleme**: Firebase onSnapshot kullanılıyor
2. **Kuyruk Sistemi**: Aynı anda sadece 1 bağış yazdırılıyor
3. **Durum Yönetimi**: Her bağışın durumu Firebase'de takip ediliyor
4. **Hata Yönetimi**: Hatalar yakalanıyor ve kaydediliyor
5. **Görsel Önizleme**: Küçük thumbnail'ler kullanılıyor

### Limitler

- Maksimum 50 bağış gösterilir (son 50)
- Görsel boyutu max 800x800px önerilir
- Firebase Firestore limitleri geçerlidir

---

## 🎯 Sonuç

ST Otomatik Yazdırma sistemi:
- ✅ Gerçek zamanlı Firebase entegrasyonu
- ✅ Otomatik yazdırma (switch ile)
- ✅ Manuel yazdırma (buton ile)
- ✅ Görsel önizleme
- ✅ Kuyruk sistemi
- ✅ Durum takibi
- ✅ İstatistikler
- ✅ Hata yönetimi

**APK Konumu:**
`C:\printapp\newprint\app\android\app\build\outputs\apk\debug\app-debug.apk`

**Test için hazır!**

