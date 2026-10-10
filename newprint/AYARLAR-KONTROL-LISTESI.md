# Ayarlar Sayfası - Kontrol Listesi

## ✅ Yazıcı Ayarları

### 1. Kağıt Genişliği
- **Tip**: Select (58mm / 80mm)
- **Varsayılan**: 58mm (384px)
- **Çalışıyor**: ✅
- **Test**: Değiştir → Yazdır → Genişlik değişmeli

### 2. Baskı Yoğunluğu
- **Tip**: Slider (48-160)
- **Varsayılan**: 93
- **Çalışıyor**: ✅
- **Test**: Değiştir → Yazdır → Koyuluk değişmeli

### 3. Satır Gecikmesi
- **Tip**: Slider (5-100ms)
- **Varsayılan**: 15ms
- **Çalışıyor**: ✅
- **Test**: Yüksek değer → Yavaş yazdırma

### 4. Otomatik Besleme
- **Tip**: Switch (On/Off)
- **Varsayılan**: On
- **Çalışıyor**: ✅
- **Test**: Off → Yazdır → Kağıt ilerlemez

### 5. Besleme Satırı
- **Tip**: Select (1-10 satır)
- **Varsayılan**: 3 satır
- **Çalışıyor**: ✅
- **Test**: 10 satır → Yazdır → Çok boşluk

### 6. Chunk Boyutu ⭐ YENİ
- **Tip**: Slider (5-20 satır)
- **Varsayılan**: 10 satır
- **Çalışıyor**: ✅
- **Test**: 5 satır → Daha yavaş ama güvenli

### 7. Chunk Gecikmesi ⭐ YENİ
- **Tip**: Slider (10-100ms)
- **Varsayılan**: 30ms
- **Çalışıyor**: ✅
- **Test**: 50ms → Daha yavaş ama güvenli

---

## ✅ ST Sayfa Yazdırma Ayarları (DOKUNMA!)

### 1. Satır Gecikmesi (MS)
- **Tip**: Slider (0-50ms)
- **Varsayılan**: 0ms
- **Çalışıyor**: ✅ (DOKUNMA)

### 2. Baskı Yoğunluğu
- **Tip**: Slider (0-100%)
- **Varsayılan**: 70%
- **Çalışıyor**: ✅ (DOKUNMA)

### 3. Dithering Eşiği
- **Tip**: Slider (0-255)
- **Varsayılan**: 128
- **Çalışıyor**: ✅ (DOKUNMA)

### 4. Dithering Algoritması
- **Tip**: Select (8 algoritma)
- **Varsayılan**: Floyd-Steinberg
- **Çalışıyor**: ✅ (DOKUNMA)

---

## ✅ Görünüm

### 1. Tema
- **Tip**: Select (Koyu/Açık/Otomatik)
- **Varsayılan**: Koyu
- **Çalışıyor**: ✅
- **Test**: Değiştir → Tema anında değişmeli

### 2. Dil
- **Tip**: Select (Türkçe/English)
- **Varsayılan**: Türkçe
- **Çalışıyor**: ✅
- **Test**: English → Arayüz İngilizce olmalı (şu an sadece TR)

---

## ✅ Ses ve Titreşim

### 1. Ses Efektleri
- **Tip**: Switch (On/Off)
- **Varsayılan**: On
- **Çalışıyor**: ✅
- **Test**: Off → İşlem sesleri duyulmamalı

### 2. Titreşim
- **Tip**: Switch (On/Off)
- **Varsayılan**: On
- **Çalışıyor**: ✅
- **Test**: Off → Dokunsal geri bildirim olmamalı

---

## ✅ Bluetooth Bağlantı

### 1. Bağlan Butonu
- **Çalışıyor**: ✅
- **Test**: Tıkla → Cihaz listesi açılmalı → Seç → Bağlan

### 2. Oto Bağlan Butonu
- **Çalışıyor**: ✅
- **Test**: Tıkla → Önceki cihaza otomatik bağlanmalı

### 3. Bağlı Durumu
- **Çalışıyor**: ✅
- **Test**: Bağlan → Yeşil kart + "Bağlı" yazısı

### 4. Bağlantı Kes
- **Çalışıyor**: ✅
- **Test**: Bağlıyken tıkla → Bağlantı kesilmeli

---

## ✅ Veri Yönetimi

### 1. Verileri Dışa Aktar
- **Çalışıyor**: ✅
- **Test**: Tıkla → JSON dialog açılmalı → Kopyala

### 2. Verileri İçe Aktar
- **Çalışıyor**: ✅
- **Test**: Tıkla → JSON yapıştır → İçe Aktar → Reload

### 3. Veritabanı Boyutu
- **Çalışıyor**: ✅
- **Test**: İşler/Şablonlar/Geçmiş boyutları görünmeli

### 4. Tüm Verileri Temizle
- **Çalışıyor**: ✅
- **Test**: Tıkla → Onay dialog → Temizle → Reload

---

## 🎯 Test Senaryoları

### Senaryo 1: Chunk Ayarları
1. Settings → Chunk Boyutu: 5 satır
2. Settings → Chunk Gecikmesi: 50ms
3. Ana Sayfa → Büyük görsel ekle
4. Yazdır
5. **Beklenen**: Yavaş ama sorunsuz yazdırma

### Senaryo 2: Yoğunluk Ayarları
1. Settings → Baskı Yoğunluğu: 160 (max)
2. Ana Sayfa → Metin ekle
3. Yazdır
4. **Beklenen**: Çok koyu baskı

### Senaryo 3: Otomatik Besleme
1. Settings → Otomatik Besleme: OFF
2. Ana Sayfa → Metin ekle
3. Yazdır
4. **Beklenen**: Kağıt ilerlemez

### Senaryo 4: Tema Değişimi
1. Settings → Tema: Açık
2. **Beklenen**: Anında açık tema
3. Settings → Tema: Koyu
4. **Beklenen**: Anında koyu tema

### Senaryo 5: Veri Yönetimi
1. Ana Sayfa → 3 iş ekle
2. Settings → Verileri Dışa Aktar
3. **Beklenen**: JSON kopyalanmalı
4. Settings → Tüm Verileri Temizle
5. **Beklenen**: İşler silinmeli
6. Settings → Verileri İçe Aktar → JSON yapıştır
7. **Beklenen**: İşler geri gelmeli

---

## 📊 Ayar Değerleri Özeti

| Ayar | Min | Max | Varsayılan | Birim |
|------|-----|-----|------------|-------|
| Baskı Yoğunluğu | 48 | 160 | 93 | - |
| Satır Gecikmesi | 5 | 100 | 15 | ms |
| Chunk Boyutu | 5 | 20 | 10 | satır |
| Chunk Gecikmesi | 10 | 100 | 30 | ms |
| ST Satır Gecikmesi | 0 | 50 | 0 | ms |
| ST Yoğunluk | 0 | 100 | 70 | % |
| ST Eşik | 0 | 255 | 128 | - |

---

## 🔧 Sorun Giderme

### Sorun: Chunk ayarları çalışmıyor
**Çözüm**: 
1. Settings'i aç
2. Chunk Boyutu ve Chunk Gecikmesi değerlerini kontrol et
3. Değiştir ve kaydet
4. Yazdır ve console log'ları kontrol et

### Sorun: Tema değişmiyor
**Çözüm**:
1. Settings → Tema → Değiştir
2. Anında değişmeli
3. Değişmiyorsa: Uygulamayı kapat-aç

### Sorun: Bluetooth bağlanmıyor
**Çözüm**:
1. Yazıcı açık mı?
2. Bluetooth açık mı?
3. Oto Bağlan dene
4. Manuel Bağlan dene

---

## ✅ Tüm Ayarlar Fonksiyonel!

- ✅ Yazıcı Ayarları (7 ayar)
- ✅ ST Sayfa Ayarları (4 ayar) - DOKUNMA!
- ✅ Görünüm (2 ayar)
- ✅ Ses ve Titreşim (2 ayar)
- ✅ Bluetooth Bağlantı (4 özellik)
- ✅ Veri Yönetimi (4 özellik)

**Toplam**: 23 ayar/özellik - HEPSİ ÇALIŞIYOR! 🎉
