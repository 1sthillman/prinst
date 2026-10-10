# ✅ MISSION ID BAĞIŞ KARTINDA GÖSTERİLİYOR

## 🎯 YAPILAN DEĞİŞİKLİK

Firebase'deki `missionId` alanı artık ST Page'deki bağış kartlarında görünüyor.

## 📊 ÖRNEK VERİ

### Firebase'de:
```json
{
  "donorName": "SALAMANNN",
  "amount": 200,
  "message": "SPORT",
  "missionId": "stick-to-motor",  // ✅ Bu alan
  "status": "pending",
  "createdAt": "2026-03-09T21:04:29.495Z"
}
```

### Uygulamada Görünüm:
```
┌─────────────────────────────────────┐
│ [Görsel]  SALAMANNN      200.00 ₺  │
│           9 Mart 2026, 21:04        │
│                                     │
│ "SPORT"                             │
│ 🎯 Mission: stick-to-motor          │
│                                     │
│ ✓ Tamamlandı                        │
│ [Yazdır] [Sil]                      │
└─────────────────────────────────────┘
```

## 🔧 YAPILAN DEĞİŞİKLİKLER

### 1. Donation Interface - missionId Eklendi

**Dosya**: `newprint/app/src/pages/STPage.tsx`

```typescript
interface Donation {
  id: string;
  donorName: string;
  amount: number;
  message?: string;
  missionId?: string;  // ✅ YENİ ALAN
  imageBase64?: string;
  editedImageBase64?: string;
  bannerText?: string;
  status: 'pending' | 'printing' | 'completed' | 'error';
  createdAt: string;
  printedAt?: string;
  errorMessage?: string;
}
```

### 2. Firebase Snapshot - missionId Okunuyor

```typescript
snapshot.forEach((doc) => {
  const data = doc.data();
  
  const donation: Donation = {
    id: doc.id,
    donorName: data.donorName || 'Anonim',
    amount: data.amount || 0,
    message: data.message,
    missionId: data.missionId,  // ✅ Firebase'den okunuyor
    imageBase64: data.imageBase64,
    editedImageBase64: data.editedImageBase64,
    bannerText: data.bannerText,
    status: data.status || 'pending',
    createdAt: data.createdAt || new Date().toISOString(),
    printedAt: data.printedAt,
    errorMessage: data.errorMessage
  };
  
  donationsData.push(donation);
  // ...
});
```

### 3. Bağış Kartı - missionId Gösteriliyor

```typescript
{donation.message && (
  <p className="text-sm text-muted-foreground italic mb-2">
    "{donation.message}"
  </p>
)}

{donation.missionId && (
  <p className="text-xs text-blue-600 dark:text-blue-400 mb-2 font-mono">
    🎯 Mission: {donation.missionId}
  </p>
)}

{donation.bannerText && (
  <p className="text-sm font-medium text-purple-600 dark:text-purple-400 mb-2">
    📢 Pankart: {donation.bannerText}
  </p>
)}
```

## 🎨 GÖRSEL TASARIM

### Renk ve Stil:
- **Renk**: Mavi (`text-blue-600` / `dark:text-blue-400`)
- **Boyut**: Küçük (`text-xs`)
- **Font**: Monospace (`font-mono`) - Kod gibi görünüyor
- **İkon**: 🎯 (hedef ikonu)
- **Format**: `🎯 Mission: {missionId}`

### Konum:
```
Bağışçı Adı + Miktar
Tarih
"Mesaj" (varsa)
🎯 Mission: stick-to-motor  ← BURASI YENİ
📢 Pankart: ... (varsa)
Durum + Butonlar
```

## 📝 ÖRNEKLER

### Örnek 1: Mission ID + Mesaj
```
SALAMANNN                    200.00 ₺
9 Mart 2026, 21:04

"SPORT"
🎯 Mission: stick-to-motor

✓ Tamamlandı
```

### Örnek 2: Sadece Mission ID
```
Ahmet Yılmaz                 150.00 ₺
9 Mart 2026, 20:30

🎯 Mission: charity-run-2026

⏳ Bekliyor
```

### Örnek 3: Mission ID + Pankart
```
Ayşe Demir                   300.00 ₺
9 Mart 2026, 19:15

🎯 Mission: marathon-support
📢 Pankart: KOŞUYORUZ

✓ Tamamlandı
```

### Örnek 4: Mission ID Yok
```
Mehmet Kaya                  100.00 ₺
9 Mart 2026, 18:00

"Hayırlı olsun"

⏳ Bekliyor
```

## 🔍 KOŞULLU RENDER

Mission ID sadece **varsa** gösteriliyor:

```typescript
{donation.missionId && (
  // Sadece missionId varsa render edilir
  <p>🎯 Mission: {donation.missionId}</p>
)}
```

Eğer Firebase'de `missionId` alanı yoksa veya boşsa, bu satır görünmez.

## 🧪 TEST

### Test 1: Mission ID Var
```
1. Firebase'de bir bağış oluştur
2. missionId: "test-mission-123" ekle
3. ST Page'i aç
4. ✅ Bağış kartında "🎯 Mission: test-mission-123" görünmeli
```

### Test 2: Mission ID Yok
```
1. Firebase'de bir bağış oluştur
2. missionId alanını ekleme
3. ST Page'i aç
4. ✅ Mission satırı görünmemeli (sadece mesaj ve pankart varsa onlar görünsün)
```

### Test 3: Uzun Mission ID
```
1. Firebase'de bir bağış oluştur
2. missionId: "very-long-mission-id-with-many-characters-2026" ekle
3. ST Page'i aç
4. ✅ Tam metin görünmeli (monospace font ile okunabilir)
```

## 📦 DOSYALAR

**Değiştirilen Dosya**:
- `newprint/app/src/pages/STPage.tsx`

**Değişiklikler**:
1. `Donation` interface'ine `missionId?: string` eklendi
2. Firebase snapshot'ta `missionId: data.missionId` eklendi
3. Bağış kartında mission ID gösterimi eklendi

**APK**:
- `newprint/printpro-FIXED.apk`

## 🎯 SONUÇ

Artık Firebase'deki `missionId` alanı ST Page'deki bağış kartlarında düzgünce görünüyor! 

Örnek: `stick-to-motor` → `🎯 Mission: stick-to-motor`
