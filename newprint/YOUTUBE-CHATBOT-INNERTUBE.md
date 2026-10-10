# YouTube Chat Bot - InnerTube (API'siz)

Cookie tabanlı, YouTube API gerektirmeyen chat bot implementasyonu.

## Nasıl Çalışır?

YouTube API yerine YouTube'un kendi iç API'si (InnerTube) kullanılır:

1. **Cookie Tabanlı Kimlik Doğrulama**: Tarayıcıdan alınan cookie'ler ile authenticated istekler
2. **SAPISIDHASH**: Her istek için dinamik hash üretimi (replay attack koruması)
3. **InnerTube API**: YouTube'un web sitesinin kullandığı aynı endpoint'ler
4. **Polling**: 3 saniyede bir yeni mesajları kontrol eder

## Cookie Kurulumu

### 1. Chrome/Firefox'ta YouTube'a Giriş Yap

youtube.com'a giriş yap ve canlı yayın sayfasına git.

### 2. Cookie'leri Kopyala

**Chrome DevTools:**
```
F12 → Application → Cookies → https://www.youtube.com
```

**Gerekli Cookie'ler:**
- `SID` ⭐ (zorunlu)
- `HSID`
- `SSID`
- `APISID`
- `SAPISID` ⭐ (zorunlu - kimlik doğrulama için)
- `LOGIN_INFO`
- `SIDCC`
- `__Secure-3PSID` (opsiyonel)
- `__Secure-3PAPISID` (opsiyonel)

### 3. Hızlı Kopyalama

Chrome Console'da çalıştır:
```javascript
copy(document.cookie);
```

Çıktı şu formatta olacak:
```
SID=xxx; HSID=yyy; SSID=zzz; APISID=aaa; SAPISID=bbb; LOGIN_INFO=ccc; ...
```

## Kullanım (TypeScript/React)

```typescript
import ChatBot from '../plugins/chatbot';

// 1. Cookie'leri kaydet (bir kez)
const setupCookies = async () => {
  const cookieString = "SID=xxx; HSID=yyy; SSID=zzz; APISID=aaa; SAPISID=bbb; ...";
  
  const result = await ChatBot.saveCookies({ cookies: cookieString });
  if (result.success) {
    console.log('✅ Cookie\'ler kaydedildi');
  }
};

// 2. Video ID'yi ayarla
const setVideo = async () => {
  await ChatBot.setVideoId({ videoId: 'dQw4w9WgXcQ' });
};

// 3. Servisi başlat
const startBot = async () => {
  const result = await ChatBot.startService();
  if (result.success) {
    console.log('🤖 Chat bot başlatıldı');
  }
};

// 4. Servisi durdur
const stopBot = async () => {
  await ChatBot.stopService();
};

// 5. Durum kontrolü
const checkStatus = async () => {
  const { isRunning } = await ChatBot.isServiceRunning();
  const { hasCookies, isValid } = await ChatBot.getCookies();
  
  console.log('Servis çalışıyor:', isRunning);
  console.log('Cookie\'ler geçerli:', isValid);
};
```

## Komut Sistemi

Bot otomatik olarak `!` ile başlayan komutları işler.

### Varsayılan Komutlar

```kotlin
!discord → "Sunucumuza katılın → discord.gg/örnek" (30s cooldown)
!sosyal → "Instagram/Twitter: @kanaladı" (30s cooldown)
!komutlar → "Komutlar: !discord !sosyal !yayın" (10s cooldown)
!yayın → "Yayın saatleri: Hafta içi 21:00" (60s cooldown)
!hype → "HYPE! 🔥🔥🔥" (5s cooldown)
!mod → "Mod başvurusu için DM atın" (60s cooldown, mod only)
```

### Komut Özellikleri

- **Cooldown**: Her komut için ayrı bekleme süresi
- **Mod Only**: Sadece moderatör/owner kullanabilir
- **Değişken Desteği**: `{user}`, `{channel}` gibi placeholder'lar
- **Kalıcı**: `commands.json` dosyasında saklanır

### Komut Ekleme (Kotlin)

```kotlin
val commandEngine = CommandEngine(context)

commandEngine.add(Command(
    trigger = "!website",
    response = "Websitemiz: https://example.com",
    cooldownSeconds = 30,
    modOnly = false,
    enabled = true
))
```

## Mimari

```
┌─────────────────────────────────────────────────────────┐
│                   React/TypeScript UI                   │
│                  (ChatBot Plugin)                       │
└────────────────────┬────────────────────────────────────┘
                     │ Capacitor Bridge
┌────────────────────▼────────────────────────────────────┐
│              ChatBotPlugin.java                         │
│  • saveCookies()  • setVideoId()  • startService()     │
└────────────────────┬────────────────────────────────────┘
                     │
┌────────────────────▼────────────────────────────────────┐
│         InnerTubeChatBotService.kt                      │
│  • Foreground Service (arka planda çalışır)            │
│  • 3 saniyede bir polling                               │
│  • Otomatik yeniden başlatma                            │
└────────────────────┬────────────────────────────────────┘
                     │
        ┌────────────┼────────────┐
        │            │            │
┌───────▼──────┐ ┌──▼──────┐ ┌──▼──────────────┐
│InnerTube     │ │Command  │ │SapisidHasher    │
│Client        │ │Engine   │ │(Auth)           │
│              │ │         │ │                 │
│• initialize()│ │• process│ │• generate()     │
│• fetchChat() │ │• add()  │ │  (SHA1 hash)    │
│• sendMsg()   │ │• list() │ │                 │
└──────┬───────┘ └─────────┘ └─────────────────┘
       │
       │ HTTP Requests
       │
┌──────▼──────────────────────────────────────────────────┐
│     YouTube InnerTube API (youtube.com/youtubei/v1)     │
│  • live_chat/get_live_chat                              │
│  • live_chat/send_message                               │
└─────────────────────────────────────────────────────────┘
```

## Güvenlik

### SAPISIDHASH Nasıl Çalışır?

```kotlin
timestamp = System.currentTimeMillis() / 1000
toHash = "$timestamp $SAPISID https://www.youtube.com"
sha1 = SHA1(toHash)
header = "SAPISIDHASH ${timestamp}_${sha1}"
```

Her istek için:
1. Yeni timestamp üretilir
2. SAPISID cookie'si ile birleştirilir
3. SHA1 hash hesaplanır
4. `Authorization` header'ına eklenir

Bu sayede:
- ✅ Replay attack koruması (timestamp)
- ✅ Cookie çalınsa bile kullanılamaz (hash gerekli)
- ✅ Her istek benzersiz

## Sınırlamalar

| Özellik | Durum | Açıklama |
|---------|-------|----------|
| Chat okuma | ✅ | Tam destek |
| Mesaj gönderme | ⚠️ | Protobuf params gerekebilir |
| Moderasyon | ❌ | Mod yetkisi gerekir |
| Emoji/Sticker | ⚠️ | Kısıtlı destek |
| Super Chat | ❌ | Desteklenmiyor |
| Cookie ömrü | ⚠️ | 1-2 yıl (yenileme gerekebilir) |

## Sorun Giderme

### "Cookie'ler geçersiz"
- SAPISID ve SID cookie'lerinin doğru kopyalandığından emin ol
- YouTube'da oturum açık olduğundan emin ol
- Cookie'leri yeniden kopyala

### "Canlı yayın bulunamadı"
- Video ID'nin doğru olduğundan emin ol
- Yayının aktif olduğunu kontrol et
- Chat'in açık olduğunu kontrol et

### "Mesaj gönderilemedi"
- `sendMessage` için protobuf params encoding gerekebilir
- Network inspector ile YouTube'un gerçek params değerini yakala
- Chrome DevTools → Network → live_chat/send_message

### Rate Limiting
- Polling aralığını 3 saniyeden daha sık yapma
- Mesaj gönderme sıklığını sınırla
- YouTube rate limit uygular (429 hatası)

## Cookie Yenileme

Cookie'ler genelde 1-2 yıl geçerli, ancak:
- Şifre değişikliği
- Güvenlik ayarları değişikliği
- Oturum kapatma

durumlarında yeniden alınması gerekir.

## Alternatif: Streamer.bot

Bu implementasyon Streamer.bot'un kullandığı yöntemle aynıdır:
- ✅ API key gerektirmez
- ✅ OAuth flow gerektirmez
- ✅ Sadece tarayıcı cookie'leri
- ✅ Kararlı ve güvenilir

## Lisans Notu

Bu yöntem YouTube'un resmi API'si değil, iç API'sini kullanır. YouTube Terms of Service'e göre:
- ⚠️ Resmi olmayan kullanım
- ⚠️ Herhangi bir zamanda değişebilir
- ⚠️ Ticari kullanım için resmi API önerilir

Kişisel/hobi projeleri için uygundur.
