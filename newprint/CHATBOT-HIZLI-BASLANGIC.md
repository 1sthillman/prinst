# 🚀 YouTube Chat Bot - Hızlı Başlangıç

## 3 Adımda Başla

### 1️⃣ Cookie'leri Kopyala (30 saniye)

```javascript
// Chrome'da youtube.com'a giriş yap
// F12 → Console → Şunu çalıştır:
copy(document.cookie);
```

✅ Clipboard'a kopyalandı!

### 2️⃣ Uygulamada Ayarla (1 dakika)

```typescript
import ChatBot from '../plugins/chatbot';

// Cookie'leri yapıştır
await ChatBot.saveCookies({ 
  cookies: "CTRL+V ile yapıştır" 
});

// Video ID'yi gir (watch?v= sonrası)
await ChatBot.setVideoId({ 
  videoId: 'dQw4w9WgXcQ' 
});
```

### 3️⃣ Başlat! (5 saniye)

```typescript
await ChatBot.startService();
```

✅ Bot çalışıyor! Chat'te `!komutlar` yaz.

---

## 📱 UI ile Kullanım

```typescript
// Route ekle
<Route path="/chatbot" component={ChatBotPage} />
```

Arayüzde:
1. Cookie string'i yapıştır → "Cookie'leri Kaydet"
2. Video ID gir → "Video ID'yi Ayarla"
3. "Bot'u Başlat" butonuna tıkla

---

## 🎮 Varsayılan Komutlar

Chat'te yaz:
- `!discord` → Discord linki
- `!sosyal` → Sosyal medya
- `!komutlar` → Tüm komutlar
- `!hype` → HYPE! 🔥

---

## ⚙️ Komut Ekleme

`commands.json` dosyasını düzenle:

```json
{
  "!website": {
    "trigger": "!website",
    "response": "Websitemiz: https://example.com",
    "cooldownSeconds": 30,
    "modOnly": false,
    "enabled": true,
    "lastUsedMs": 0
  }
}
```

---

## 🔍 Durum Kontrolü

```typescript
const { isRunning } = await ChatBot.isServiceRunning();
const { isValid } = await ChatBot.getCookies();

console.log('Bot:', isRunning ? '✅ Çalışıyor' : '❌ Durduruldu');
console.log('Cookie:', isValid ? '✅ Geçerli' : '❌ Geçersiz');
```

---

## 🐛 Hızlı Sorun Giderme

| Sorun | Çözüm |
|-------|-------|
| "Cookie geçersiz" | YouTube'da oturum açık mı? Cookie'leri yeniden kopyala |
| "Yayın bulunamadı" | Video ID doğru mu? Yayın aktif mi? Chat açık mı? |
| Bot yanıt vermiyor | Servis çalışıyor mu? `isServiceRunning()` kontrol et |

---

## 📚 Detaylı Dokümantasyon

- `CHATBOT-KURULUM.md` - Tam kurulum kılavuzu
- `YOUTUBE-CHATBOT-INNERTUBE.md` - Teknik detaylar
- `ChatBotPage.tsx` - UI component örneği

---

## ✅ Başarılı!

Bot artık çalışıyor ve chat'i dinliyor. Komutlar otomatik yanıtlanacak! 🎉

**Not:** Cookie'ler 1-2 yıl geçerlidir, yenileme gerekmez.
