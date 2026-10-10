# ✅ KOTLIN BLE SAYFA GEÇİŞ SORUNU DÜZELTİLDİ

## 🐛 SORUN

ST Page'de Kotlin BLE'ye bağlanıyordunuz ama sayfalar arası geçiş yaptığınızda (örneğin Home'a gidip tekrar ST'ye dönünce) bağlantı kopuyordu.

## 🔍 KÖK NEDEN

React component lifecycle sorunu:

1. ST Page açılıyor → `nativeBLEConnected` state = `false` (initial)
2. Kotlin BLE'ye bağlanıyorsunuz → `nativeBLEConnected` = `true`
3. Başka sayfaya geçiyorsunuz → ST Page component **unmount** oluyor
4. Tekrar ST Page'e dönüyorsunuz → Component **yeniden mount** oluyor
5. `nativeBLEConnected` state **sıfırlanıyor** → `false`
6. Ama Kotlin BLE bağlantısı **hala aktif** (Android native tarafta)
7. React state ile gerçek durum **senkronize değil**

### Sorunun Kaynağı:
```typescript
// ❌ YANLIŞ: Her component mount'ta sıfırlanıyor
const [nativeBLEConnected, setNativeBLEConnected] = useState(false);
```

React component state'i **geçici**dir. Component unmount olunca kaybolur.

## ✅ ÇÖZÜM

Kotlin BLE bağlantı durumunu **localStorage** ile persist ettik. Böylece sayfa değişimlerinde bağlantı durumu korunuyor.

### 1. State Initialization - localStorage'dan Oku
```typescript
// ✅ DOĞRU: localStorage'dan başlangıç değerini al
const [nativeBLEConnected, setNativeBLEConnected] = useState(() => {
  const saved = localStorage.getItem('nativeBLEConnected');
  return saved === 'true';
});
```

### 2. Bağlantı Kurulunca - localStorage'a Kaydet
```typescript
const connectToDevice = async (deviceId: string, deviceName: string) => {
  try {
    setNativeBLEConnecting(true);
    
    const NativeBLE = (await import('@/plugins/nativeBLE')).default;
    await NativeBLE.connect({ deviceAddress: deviceId });
    
    // Adresi kaydet
    const { BluetoothPrefs } = await import('@/plugins/BluetoothPrefs');
    await BluetoothPrefs.saveDeviceAddress({ address: deviceId });
    
    setNativeBLEConnected(true);
    // ✅ BAĞLANTI DURUMUNU KAYDET (sayfa değişiminde korunsun)
    localStorage.setItem('nativeBLEConnected', 'true');
    
    setShowBLEScanner(false);
    showToast('success', `${deviceName} bağlandı`);
    
  } catch (error) {
    console.error('Bağlantı hatası:', error);
    showToast('error', 'Bağlantı hatası');
  } finally {
    setNativeBLEConnecting(false);
  }
};
```

### 3. Bağlantı Kesilince - localStorage'dan Sil
```typescript
const disconnectNativeBLE = async () => {
  try {
    const NativeBLE = (await import('@/plugins/nativeBLE')).default;
    await NativeBLE.disconnect();
    setNativeBLEConnected(false);
    // ✅ BAĞLANTI DURUMUNU TEMİZLE
    localStorage.removeItem('nativeBLEConnected');
    showToast('info', 'Kotlin BLE bağlantısı kesildi');
  } catch (error) {
    console.error('Native BLE disconnect hatası:', error);
  }
};
```

### 4. Sayfa Yüklenince - Bağlantı Durumunu Kontrol Et
```typescript
useEffect(() => {
  // ... diğer ayarlar ...
  
  // ✅ KOTLIN BLE BAĞLANTI DURUMUNU KONTROL ET
  const checkNativeBLEConnection = async () => {
    const savedConnection = localStorage.getItem('nativeBLEConnected');
    if (savedConnection === 'true') {
      try {
        const NativeBLE = (await import('@/plugins/nativeBLE')).default;
        const { connected } = await NativeBLE.isConnected();
        
        if (connected) {
          console.log('✅ Kotlin BLE bağlantısı aktif (sayfa yeniden yüklendi)');
          setNativeBLEConnected(true);
        } else {
          console.log('⚠️ Kotlin BLE bağlantısı kayıtlı ama aktif değil, temizleniyor');
          localStorage.removeItem('nativeBLEConnected');
          setNativeBLEConnected(false);
        }
      } catch (error) {
        console.error('Kotlin BLE durum kontrolü hatası:', error);
        localStorage.removeItem('nativeBLEConnected');
        setNativeBLEConnected(false);
      }
    }
  };
  
  checkNativeBLEConnection();
}, [startListener]);
```

## 📊 ÇÖZÜMÜN AKIŞI

### Senaryo 1: İlk Bağlantı
```
1. ST Page açılıyor
2. localStorage'da 'nativeBLEConnected' yok
3. nativeBLEConnected = false
4. Kullanıcı "Kotlin BLE Bağlan" butonuna basıyor
5. Bağlantı başarılı
6. setNativeBLEConnected(true)
7. localStorage.setItem('nativeBLEConnected', 'true')
```

### Senaryo 2: Sayfa Değişimi (Bağlantı Korunuyor)
```
1. ST Page'den Home'a geçiliyor
2. ST Page component unmount oluyor
3. Home Page açılıyor
4. Tekrar ST Page'e dönülüyor
5. ST Page component mount oluyor
6. useState(() => localStorage.getItem('nativeBLEConnected')) → 'true'
7. nativeBLEConnected = true (başlangıçta)
8. useEffect çalışıyor
9. NativeBLE.isConnected() çağrılıyor
10. Kotlin tarafı: "Evet, hala bağlıyım" → { connected: true }
11. setNativeBLEConnected(true) (zaten true ama emin olmak için)
12. ✅ Bağlantı korundu!
```

### Senaryo 3: Uygulama Kapatılıp Açılıyor
```
1. Uygulama kapatılıyor
2. Kotlin BLE bağlantısı kesiliyor (Android lifecycle)
3. Uygulama tekrar açılıyor
4. ST Page açılıyor
5. localStorage'da 'nativeBLEConnected' = 'true' (eski kayıt)
6. useEffect çalışıyor
7. NativeBLE.isConnected() çağrılıyor
8. Kotlin tarafı: "Hayır, bağlı değilim" → { connected: false }
9. localStorage.removeItem('nativeBLEConnected')
10. setNativeBLEConnected(false)
11. ✅ Senkronize edildi!
```

### Senaryo 4: Manuel Disconnect
```
1. Kullanıcı "Bağlantıyı Kes" butonuna basıyor
2. NativeBLE.disconnect() çağrılıyor
3. Kotlin tarafı bağlantıyı kesiyor
4. setNativeBLEConnected(false)
5. localStorage.removeItem('nativeBLEConnected')
6. ✅ Temizlendi!
```

## 🎯 AVANTAJLAR

1. **Sayfa Değişimlerinde Bağlantı Korunuyor**
   - ST → Home → ST geçişlerinde bağlantı kopmuyor
   - Kullanıcı deneyimi iyileşti

2. **Gerçek Durum ile Senkronize**
   - Her sayfa yüklenişinde `isConnected()` kontrolü yapılıyor
   - localStorage ile Kotlin BLE durumu senkronize

3. **Uygulama Yeniden Başlatıldığında Temizlik**
   - Eğer Kotlin BLE bağlantısı kesilmişse localStorage temizleniyor
   - Yanlış state kalmıyor

4. **Performans**
   - Gereksiz yeniden bağlantı yapılmıyor
   - Kullanıcı her sayfa değişiminde bağlanmak zorunda kalmıyor

## 🧪 TEST

### Test 1: Sayfa Değişimi
```
1. ST Page'de Kotlin BLE'ye bağlan
2. Home'a git
3. Tekrar ST Page'e dön
4. ✅ Bağlantı hala aktif olmalı
5. ✅ "Kotlin BLE: Bağlı" yazmalı
```

### Test 2: Uygulama Yeniden Başlatma
```
1. ST Page'de Kotlin BLE'ye bağlan
2. Uygulamayı kapat (force stop)
3. Uygulamayı tekrar aç
4. ST Page'e git
5. ✅ "Kotlin BLE: Bağlı Değil" yazmalı (çünkü Android bağlantıyı kesti)
```

### Test 3: Manuel Disconnect
```
1. ST Page'de Kotlin BLE'ye bağlan
2. "Bağlantıyı Kes" butonuna bas
3. Home'a git
4. Tekrar ST Page'e dön
5. ✅ "Kotlin BLE: Bağlı Değil" yazmalı
```

## 📝 NOTLAR

- localStorage kullanımı **browser-based** bir çözümdür
- Capacitor Preferences API de kullanılabilirdi ama localStorage daha basit
- `isConnected()` metodu zaten NativeBLE plugin'inde mevcuttu
- Bu çözüm **sadece ST Page** için geçerli (diğer sayfalar etkilenmez)

## 📦 DOSYALAR

**Değiştirilen Dosya**:
- `newprint/app/src/pages/STPage.tsx`

**Kullanılan API'ler**:
- `localStorage.setItem('nativeBLEConnected', 'true')`
- `localStorage.getItem('nativeBLEConnected')`
- `localStorage.removeItem('nativeBLEConnected')`
- `NativeBLE.isConnected()`

**APK**:
- `newprint/printpro-FIXED.apk`

## 🚀 SONUÇ

Artık ST Page'de Kotlin BLE'ye bağlandığınızda, sayfalar arası geçiş yapsanız bile bağlantı korunuyor!
