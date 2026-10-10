 # 🔐 FIREBASE RULES - BİRLEŞİK DOKÜMANTASYON

## 📋 GENEL BAKIŞ

Bu Firebase Rules, **iki farklı projenin** ihtiyaçlarını karşılayan hibrit bir yapıdır:

1. **Ana Proje**: Kullanıcı sistemi, kuponlar, bakiye, admin paneli
2. **ST Print Projesi**: Bağış yazdırma, ST operatörü, anonymous kullanıcılar

## 🎯 TEMEL PRENSİPLER

### 1. **ST Operatörü Kavramı**
```javascript
function isSTOperator() {
  return isAnonymous() || isAdmin();
}
```
- **Anonymous kullanıcılar**: ST Page'de otomatik giriş yapan operatörler
- **Admin kullanıcılar**: Tam yetki sahibi yöneticiler
- **Amaç**: ST operatörlerinin bağışları yönetebilmesi

### 2. **Güvenlik Katmanları**
- ✅ **Admin**: Tüm yetkiler
- ✅ **ST Operatörü**: Bağış yönetimi yetkisi
- ✅ **Kayıtlı Kullanıcı**: Kendi verilerini yönetme
- ✅ **Anonymous**: Sadece bağış oluşturma ve ST operasyonları
- ✅ **Herkes**: Sadece okuma (donations)

## 📊 COLLECTION DETAYLARI

### 1. **DONATIONS COLLECTION** 🎁

#### Okuma (READ)
```javascript
allow read: if true;
```
- **Herkes** okuyabilir (ST Page, Ana sayfa)
- **Amaç**: Bağış listesini göstermek

#### Oluşturma (CREATE)
```javascript
allow create: if request.resource.data.donorName is string &&
                request.resource.data.amount is number &&
                request.resource.data.amount > 0 &&
                request.resource.data.keys().hasAny(['isBanner']) &&
                request.resource.data.isBanner is bool;
```
- **Herkes** bağış oluşturabilir (anonymous dahil)
- **Validation**: `donorName`, `amount`, `isBanner` alanları zorunlu
- **Amaç**: Bağış formundan gelen veriler

#### Güncelleme (UPDATE)
```javascript
allow update: if isSTOperator() || 
                isAdmin() || 
                (request.auth != null && 
                 resource.data.userId != null && 
                 request.auth.uid == resource.data.userId);
```
- **ST Operatörü**: Status değişikliği (`pending` → `printing` → `completed`/`error`)
- **Admin**: Tüm alanları değiştirebilir
- **Bağış Sahibi**: Kendi bağışını güncelleyebilir
- **Amaç**: Yazdırma sürecini yönetmek

#### Silme (DELETE)
```javascript
allow delete: if isSTOperator() || isAdmin();
```
- **ST Operatörü**: Yazdırılan/hatalı bağışları silebilir
- **Admin**: Tüm bağışları silebilir
- **Amaç**: Gereksiz bağışları temizlemek

### 2. **USERS COLLECTION** 👤

#### Okuma (READ)
```javascript
allow read: if (request.auth != null && request.auth.uid == userId) || 
              isAdmin();
```
- **Kullanıcı**: Kendi profilini okuyabilir
- **Admin**: Tüm kullanıcıları okuyabilir

#### Oluşturma (CREATE)
```javascript
allow create: if request.auth != null && request.auth.uid == userId;
```
- **Kullanıcı**: Kendi profilini oluşturabilir

#### Güncelleme (UPDATE)
```javascript
allow update: if isAdmin() || 
                (request.auth != null && request.auth.uid == userId);
```
- **Admin**: Tüm kullanıcıları güncelleyebilir
- **Kullanıcı**: Kendi profilini güncelleyebilir

#### Silme (DELETE)
```javascript
allow delete: if isAdmin();
```
- **Sadece Admin**: Kullanıcı hesaplarını silebilir

### 3. **ADMIN ACTIONS COLLECTION** 📝

```javascript
allow read: if isAdmin();
allow create: if isAdmin();
allow update, delete: if false;
```
- **Sadece Admin**: Okuma ve oluşturma
- **Kimse**: Güncelleme ve silme (log integrity)
- **Amaç**: Admin işlemlerini loglamak

### 4. **COUPONS COLLECTION** 🎫

```javascript
allow read: if true;
allow create: if isAdmin();
allow update: if true;
allow delete: if true;
```
- **Herkes**: Okuma, güncelleme, silme (kupon kullanımı için)
- **Sadece Admin**: Oluşturma
- **Amaç**: Kupon sistemini yönetmek

### 5. **TRANSACTIONS COLLECTION** 💰

```javascript
allow read: if (request.auth != null && 
             request.auth.uid == resource.data.userId) || 
            isAdmin();
allow create: if isAdmin() || 
                (request.auth != null && 
                 request.auth.uid == request.resource.data.userId);
allow update: if isAdmin();
allow delete: if false;
```
- **Kullanıcı**: Kendi transaction'larını okuyabilir ve oluşturabilir
- **Admin**: Tüm transaction'ları okuyabilir, güncelleyebilir
- **Kimse**: Silme (financial integrity)

### 6. **BANNED DEVICES & IPS** 🚫

```javascript
allow read, create, update, delete: if isAdmin();
```
- **Sadece Admin**: Tüm işlemler
- **Amaç**: Ban sistemini yönetmek

## 🔧 HELPER FUNCTIONS

### `isAdmin()`
```javascript
function isAdmin() {
  return request.auth != null && 
         exists(/databases/$(database)/documents/users/$(request.auth.uid)) &&
         get(/databases/$(database)/documents/users/$(request.auth.uid)).data.isAdmin == true;
}
```
- Kullanıcının admin olup olmadığını kontrol eder
- `users/{uid}` dokümanında `isAdmin: true` arar

### `isAnonymous()`
```javascript
function isAnonymous() {
  return request.auth != null && 
         request.auth.token.firebase.sign_in_provider == 'anonymous';
}
```
- Anonymous authentication ile giriş yapıp yapmadığını kontrol eder
- ST Page'de otomatik giriş yapan operatörler için

### `isSTOperator()`
```javascript
function isSTOperator() {
  return isAnonymous() || isAdmin();
}
```
- ST operatörü (Anonymous veya Admin) olup olmadığını kontrol eder
- Bağış yönetimi yetkisi için

## 🎯 KULLANIM SENARYOLARI

### 1. **ST Page - Bağış Yazdırma**
```javascript
// ✅ Anonymous giriş
signInAnonymously()

// ✅ Bağışları okuma
donations.read() // ✅ Herkes

// ✅ Status güncelleme
donations.update({ status: 'printing' }) // ✅ ST Operatörü

// ✅ Bağış silme
donations.delete() // ✅ ST Operatörü
```

### 2. **Ana Sayfa - Bağış Oluşturma**
```javascript
// ✅ Bağış oluşturma
donations.create({
  donorName: "Ahmet",
  amount: 100,
  isBanner: false
}) // ✅ Herkes
```

### 3. **Admin Panel**
```javascript
// ✅ Tüm bağışları yönetme
donations.read() // ✅ Admin
donations.update() // ✅ Admin
donations.delete() // ✅ Admin

// ✅ Kullanıcı yönetimi
users.read() // ✅ Admin
users.update() // ✅ Admin
```

## 🚨 GÜVENLİK NOTLARI

### 1. **Anonymous Kullanıcı Riski**
- Anonymous kullanıcılar bağış silebilir
- **Çözüm**: Frontend'de ek kontroller yapın
- **Alternatif**: Device ID ile sınırlama

### 2. **Validation**
- Sadece temel validation var
- **Öneri**: Cloud Functions ile detaylı validation

### 3. **Rate Limiting**
- Rules'da rate limiting yok
- **Öneri**: Firebase App Check kullanın

## 📈 PERFORMANS

### 1. **Efficient Queries**
- Helper functions cache edilir
- Exists() ve get() optimize edilmiş

### 2. **Index Requirements**
```javascript
// Gerekli indexler:
donations: [status, createdAt]
transactions: [userId, createdAt]
```

## 🔄 DEPLOYMENT

### 1. **Rules Deploy**
```bash
firebase deploy --only firestore:rules
```

### 2. **Test**
```bash
firebase emulators:start --only firestore
```

### 3. **Validation**
- ST Page'de bağış silme testi
- Admin panel'de kullanıcı yönetimi testi
- Anonymous giriş testi

## ✅ SONUÇ

Bu hibrit rules yapısı:
- ✅ **ST operatörlerinin** bağış yönetmesini sağlar
- ✅ **Admin sistemini** korur
- ✅ **Kullanıcı gizliliğini** sağlar
- ✅ **Financial integrity** korur
- ✅ **İki projeyi** birleştirir

Artık ST Page'de silme ve status değişikliği sorunsuz çalışacak! 🎉