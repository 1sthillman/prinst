# 🔧 YAZDIRMA MANTIĞI DÜZELTİLDİ

## ❌ ESKİ YANLIŞ MANTIK

### STPage.tsx (Eski)
```typescript
// YANLIŞ: Pankart önce, görsel sonra
if (hasBanner) {
  // Pankart yazdır
  return;
}

if (imageData) {
  // Görsel yazdır
}
```

### PowerfulBackgroundService.kt (Eski)
```kotlin
// YANLIŞ: İkisini de yazdırıyordu
if (bannerText != null) {
    printEngine.printText(bannerText) // Pankart
}

if (imageBase64 != null) {
    printEngine.printImage(imageBase64) // Görsel
}
```

**Sorun**: 
- donorName'i pankart olarak yazdırıyordu
- Hem pankart hem görsel yazdırılıyordu
- imageBase64 kullanıyordu (editedImageBase64 değil)

---

## ✅ YENİ DOĞRU MANTIK

### Firebase Şeması
```javascript
{
  donorName: "ST HİLLMAN",           // Bağışçı adı (PANKART DEĞİL!)
  amount: 1000,
  bannerText: "",                     // Pankart metni (boş ise pankart yok)
  editedImageBase64: "data:image...", // Düzenlenmiş görsel
  imageBase64: "data:image...",       // Orijinal görsel (KULLANILMAZ)
  isBanner: false,
  status: "pending"
}
```

### Öncelik Sırası
```
1. editedImageBase64 VAR MI? → SADECE GÖRSEL YAZDIR
2. bannerText VAR MI? → SADECE PANKART YAZDIR
3. İKİSİ DE YOK → HATA
```

### STPage.tsx (Yeni)
```typescript
const printDonation = async (donation: Donation) => {
  // ✅ SADECE editedImageBase64 kullan
  const imageData = donation.editedImageBase64;
  const bannerText = donation.bannerText?.trim();
  
  // ✅ GÖRSEL ÖNCE
  if (imageData) {
    console.log('🖼️ GÖRSEL yazdırılıyor - Pankart atlanıyor');
    // Görsel yazdır
    return; // BİTİR
  }
  
  // ✅ PANKART (sadece görsel yoksa)
  if (bannerText) {
    console.log('📢 PANKART yazdırılıyor');
    // Pankart yazdır
    return; // BİTİR
  }
  
  throw new Error('Ne görsel ne de pankart bulunamadı');
};
```

### PowerfulBackgroundService.kt (Yeni)
```kotlin
// ✅ SADECE editedImageBase64 kullan
val editedImageBase64: String? = donationDoc.getString("editedImageBase64")
val bannerText: String? = donationDoc.getString("bannerText")

// ✅ GÖRSEL ÖNCE
if (editedImageBase64 != null) {
    Log.d(TAG, "🖼️ Görsel yazdırılıyor (editedImageBase64)...")
    printEngine.printImage(editedImageBase64, intensity, rowDelayMs)
    // BİTİR - Pankart atlanır
} else if (bannerText != null && bannerText.isNotEmpty()) {
    Log.d(TAG, "📢 Pankart yazdırılıyor: $bannerText")
    printEngine.printText(bannerText)
    // BİTİR
}
```

---

## 📊 SENARYOLAR

### Senaryo 1: Sadece Görsel
```javascript
{
  editedImageBase64: "data:image...",
  bannerText: "",
  donorName: "Ahmet"
}
```
**Sonuç**: ✅ Sadece görsel yazdırılır

### Senaryo 2: Sadece Pankart
```javascript
{
  editedImageBase64: null,
  bannerText: "I LOVE YOU",
  donorName: "Mehmet"
}
```
**Sonuç**: ✅ Sadece pankart yazdırılır ("I LOVE YOU")

### Senaryo 3: İkisi de Var
```javascript
{
  editedImageBase64: "data:image...",
  bannerText: "HELLO",
  donorName: "Ayşe"
}
```
**Sonuç**: ✅ Sadece görsel yazdırılır (pankart atlanır)

### Senaryo 4: İkisi de Yok
```javascript
{
  editedImageBase64: null,
  bannerText: "",
  donorName: "Fatma"
}
```
**Sonuç**: ❌ Hata: "Ne görsel ne de pankart bulunamadı"

---

## 🎯 ÖNEMLİ NOTLAR

1. **editedImageBase64 kullan** - imageBase64 DEĞİL
2. **donorName pankart değil** - Sadece bağışçı adı
3. **bannerText pankart** - Boşsa pankart yok
4. **Görsel öncelikli** - İkisi de varsa görsel yazdırılır
5. **Sadece biri yazdırılır** - Asla ikisi birden değil

---

## 🔍 LOGLAR

### Görsel Yazdırma
```
🎯 printDonation çağrıldı: {
  donorName: "ST HİLLMAN",
  hasEditedImage: true,
  bannerText: ""
}
🖼️ GÖRSEL yazdırılıyor (editedImageBase64) - Pankart atlanıyor
✅ Görsel yazdırma tamamlandı
```

### Pankart Yazdırma
```
🎯 printDonation çağrıldı: {
  donorName: "Ahmet",
  hasEditedImage: false,
  bannerText: "HELLO"
}
📢 PANKART yazdırılıyor: "HELLO" (5 harf)
📝 Harf 1/5: "H"
📝 Harf 2/5: "E"
...
✅ Pankart tamamlandı
```

---

## ✅ DÜZELTME TAMAMLANDI

- ✅ STPage.tsx düzeltildi
- ✅ PowerfulBackgroundService.kt düzeltildi
- ✅ Görsel öncelikli mantık uygulandı
- ✅ editedImageBase64 kullanılıyor
- ✅ donorName pankart olarak yazdırılmıyor
- ✅ Sadece biri yazdırılıyor (ikisi birden değil)

**Test et ve kullan!** 🎉
