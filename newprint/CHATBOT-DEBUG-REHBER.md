# Chat Bot Debug Rehberi

## Sorun: Komutlar çalışmıyor (!discord, !help yazıyorum ama yanıt yok)

### 1. Logları Kontrol Et

```bash
# Terminal'de şunu çalıştır:
adb logcat | grep -E "ChatBot|CommandEngine|InnerTube"
```

**Görmesi gerekenler:**
```
=== Service başlatılıyor ===
📂 Cookie'ler yükleniyor...
✓ Cookie'ler yüklendi ve geçerli
📹 Video ID alınıyor...
✓ Video ID: xxxxxxxxxxx
🔧 InnerTube client başlatılıyor...
✓ InnerTube client başlatıldı
🔗 Live chat continuation alınıyor...
✓ Continuation token alındı
=== ✅ Chat bot aktif - monitoring başladı ===
📥 Chat mesajları çekiliyor...
💬 [👤 Kullanici]: !discord
─────────────────────────────
Mesaj işleniyor: '!discord'
⚡ EŞLEŞME: '!discord' (exact)
✓ Cooldown tamam
📤 Yanıt hazırlanıyor: 'Discord sunucumuz: discord.gg/example'
📤 Yanıt gönderiliyor: Discord sunucumuz: discord.gg/example
✓ Yanıt başarıyla gönderildi
✅ BAŞARILI - Yanıt gönderildi
─────────────────────────────
```

### 2. Adım Adım Kontrol

#### A. Cookie'ler Geçerli mi?
```bash
adb logcat | grep "Cookie"
```

**Beklenen:**
```
✓ Cookie'ler yüklendi ve geçerli
```

**Hata görürsen:**
```
❌ Cookie'ler bulunamadı
❌ Cookie'ler geçersiz (SAPISID veya SID eksik)
```

**Çözüm:** WebView'da YouTube'a giriş yap, cookie'leri kaydet

#### B. Video ID Doğru mu?
```bash
adb logcat | grep "Video ID"
```

**Beklenen:**
```
✓ Video ID: xxxxxxxxxxx (11 karakter)
```

**Hata görürsen:**
```
❌ Video ID ayarlanmamış
```

**Çözüm:** Chat Bot Control sayfasından YouTube linkini gir ve "Start Background Service" butonuna bas

#### C. Canlı Yayın Aktif mi?
```bash
adb logcat | grep "continuation"
```

**Beklenen:**
```
✓ Continuation token alındı
```

**Hata görürsen:**
```
❌ Canlı yayın bulunamadı veya chat kapalı
```

**Çözüm:** 
- Canlı yayının gerçekten aktif olduğundan emin ol
- Chat'in açık olduğundan emin ol
- Video ID'yi kontrol et

#### D. Komutlar Yüklendi mi?
```bash
adb logcat | grep "komut"
```

**Beklenen:**
```
İlk komutlar oluşturuluyor...
Komut eklendi: !discord
Komut eklendi: !sosyal
...
5 komut yüklendi
```

**Hata görürsen:** Komut yok

**Çözüm:** Chat Bot Control sayfasından komut ekle

#### E. Mesajlar Alınıyor mu?
```bash
adb logcat | grep "💬"
```

**Beklenen:**
```
💬 [👤 Kullanici]: merhaba
💬 [👤 Baska]: !discord
```

**Hata görürsen:** Hiç mesaj görünmüyor

**Çözüm:** 
- Canlı yayın chat'inde mesaj yaz
- Continuation token'ı kontrol et

#### F. Komut Eşleşiyor mu?
```bash
adb logcat | grep "EŞLEŞME"
```

**Beklenen:**
```
⚡ EŞLEŞME: '!discord' (exact)
```

**Hata görürsen:**
```
○ Hiçbir komut eşleşmedi
```

**Çözüm:** 
- Komutun doğru yazıldığından emin ol
- Trigger type'ı kontrol et (exact, contains, starts_with, regex)
- Komutun enabled olduğundan emin ol

#### G. Yanıt Gönderiliyor mu?
```bash
adb logcat | grep "Yanıt"
```

**Beklenen:**
```
📤 Yanıt gönderiliyor: Discord sunucumuz...
✓ Yanıt başarıyla gönderildi
```

**Hata görürsen:**
```
✗ Yanıt gönderilemedi
❌ Mesaj gönderilemedi: 401
❌ Mesaj gönderilemedi: 403
```

**Çözüm:**
- 401 hatası: Cookie'ler geçersiz, yeniden giriş yap
- 403 hatası: SAPISID hash yanlış, cookie'leri kontrol et

### 3. Komut Dosyasını Kontrol Et

```bash
adb shell run-as com.mxw01.printpro cat files/commands.json
```

**Beklenen format:**
```json
{
  "!discord": {
    "trigger": "!discord",
    "response": "Discord sunucumuz: discord.gg/example",
    "triggerType": "exact",
    "cooldownSeconds": 30,
    "modOnly": false,
    "enabled": true,
    "lastUsedMs": 0
  }
}
```

### 4. Servis Çalışıyor mu?

```bash
adb shell dumpsys activity services | grep InnerTubeChatBotService
```

**Beklenen:**
```
ServiceRecord{...InnerTubeChatBotService}
```

### 5. Notification'ı Kontrol Et

Bildirim çubuğunda "YouTube Chat Bot" notification'ı görmelisin:
- "✓ Bot aktif | X mesaj | Y yanıt" → Çalışıyor
- "❌ Cookie'ler geçersiz" → Cookie sorunu
- "❌ Video ID ayarlanmamış" → Video ID sorunu
- "❌ Canlı yayın bulunamadı" → Yayın sorunu

### 6. Test Senaryosu

1. **Chat Bot Control sayfasını aç**
   - Navigasyon → YouTube → Chat Bot Ayarları

2. **Komut ekle**
   - Trigger: `!test`
   - Response: `Test başarılı!`
   - Type: exact
   - Cooldown: 5
   - "Add Command" butonuna bas

3. **Video ID'yi ayarla**
   - YouTube canlı yayın linkini gir
   - "Start Background Service" butonuna bas

4. **Logları izle**
   ```bash
   adb logcat -c  # Logları temizle
   adb logcat | grep -E "ChatBot|CommandEngine"
   ```

5. **Canlı yayın chat'inde test et**
   - `!test` yaz
   - Bot "Test başarılı!" yanıtını vermeli

### 7. Sık Sorunlar

#### "Hiçbir komut eşleşmedi"
- Komutun tam olarak eşleştiğinden emin ol
- Büyük/küçük harf duyarlı değil ama boşluklar önemli
- `!discord` ≠ `! discord` ≠ `!discord `

#### "Cooldown aktif"
- Komut az önce kullanıldı
- Cooldown süresini bekle veya azalt

#### "Yanıt gönderilemedi"
- Cookie'ler geçersiz
- SAPISID eksik
- Authorization header yanlış

#### "Mesaj alınmıyor"
- Canlı yayın aktif değil
- Chat kapalı
- Continuation token geçersiz

### 8. Hızlı Düzeltmeler

#### Cookie'leri Yenile
1. Chat Bot Control → "Open in WebView"
2. YouTube'a giriş yap
3. "Cookie'leri Kaydet" butonuna bas
4. Servisi yeniden başlat

#### Servisi Yeniden Başlat
1. Notification'daki "Durdur" butonuna bas
2. Chat Bot Control → "Start Background Service"

#### Komutları Sıfırla
1. Chat Bot Control → Tüm komutları sil
2. Yeni komutlar ekle
3. Servisi yeniden başlat

### 9. Tam Log Örneği (Başarılı)

```
=== Service başlatılıyor ===
📂 Cookie'ler yükleniyor...
✓ Cookie'ler yüklendi ve geçerli
📹 Video ID alınıyor...
✓ Video ID: dQw4w9WgXcQ
🔧 InnerTube client başlatılıyor...
✓ InnerTube client başlatıldı
🔗 Live chat continuation alınıyor...
✓ Continuation token alındı
=== ✅ Chat bot aktif - monitoring başladı ===
✓ Bot aktif | 0 mesaj
📥 Chat mesajları çekiliyor...
Alınan mesaj sayısı: 3
🆕 Yeni mesaj sayısı: 3
💬 [👤 User1]: merhaba
─────────────────────────────
Mesaj işleniyor: 'merhaba'
Yazar: User1 | Mod: false | Owner: false
⚡ EŞLEŞME: 'merhaba' (contains)
✓ Cooldown tamam
📤 Yanıt hazırlanıyor: 'Merhaba! Hosgeldin!'
📤 Yanıt gönderiliyor: Merhaba! Hosgeldin!
✓ Yanıt başarıyla gönderildi
✅ BAŞARILI - Yanıt gönderildi
─────────────────────────────
💬 [👤 User2]: !discord
─────────────────────────────
Mesaj işleniyor: '!discord'
Yazar: User2 | Mod: false | Owner: false
⚡ EŞLEŞME: '!discord' (exact)
✓ Cooldown tamam
📤 Yanıt hazırlanıyor: 'Discord sunucumuz: discord.gg/example'
📤 Yanıt gönderiliyor: Discord sunucumuz: discord.gg/example
✓ Yanıt başarıyla gönderildi
✅ BAŞARILI - Yanıt gönderildi
─────────────────────────────
```

## Özet Checklist

- [ ] Cookie'ler geçerli (SAPISID var)
- [ ] Video ID ayarlanmış (11 karakter)
- [ ] Canlı yayın aktif ve chat açık
- [ ] Komutlar tanımlı ve enabled
- [ ] Servis çalışıyor (notification var)
- [ ] Mesajlar alınıyor (logda 💬 görünüyor)
- [ ] Komutlar eşleşiyor (logda ⚡ görünüyor)
- [ ] Yanıtlar gönderiliyor (logda ✓ görünüyor)

Hepsi ✓ ise bot çalışıyor demektir!
