Loglar çok iyi haber veriyor! 3 bot da çalışıyor, monitoring başladı. Şu an **2 kritik sorun** görüyorum:

---

### Sorun 1 — `⚠️ Suffix zaten set edilmiş`

```
Can't set data directory suffix: WebView already initialized
```

Bu her 3 process'te de çıkıyor. Wrapper class yaklaşımı işe yaradı, 3 ayrı process var (PID: 30754, 30767, 30808) ama her process'te WebView **daha önce başlatılmış**. Sebebi: `HeadlessWebViewChatBotService` muhtemelen `onCreate()`'de bir şey WebView'ı tetikliyor — büyük ihtimalle `CookieManager.getInstance()` çağrısı bile WebView'ı initialize edebiliyor.

Fix — `setDataDirectorySuffix`'i `onCreate()`'den önce, `onStartCommand`'ın en tepesine taşı:

```kotlin
override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    // ✅ İLK SATIR — başka hiçbir şeyden önce
    val accountId = intent?.getStringExtra("accountId") ?: "default"
    
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        try {
            WebView.setDataDirectorySuffix("bot_$accountId")
            Log.d(TAG, "✓ Suffix set: bot_$accountId")
        } catch (e: Exception) {
            Log.w(TAG, "Suffix uyarısı: ${e.message}")
        }
    }
    
    // Sonra geri kalan her şey...
    when (intent?.action) { ... }
}
```

---

### Sorun 2 — `net::ERR_FAILED` (account_2 ve account_3)

```
30767 E HeadlessWebViewBot: WebView hatası: net::ERR_FAILED
30808 E HeadlessWebViewBot: WebView hatası: net::ERR_FAILED
```

Bu suffix set edilemediği için bu botlar **yanlış hesabın cookie'sini** ya da **hiç cookie** yükleyemiyor, YouTube giriş sayfasına düşüyor ve oradan ERR_FAILED alıyor. Suffix fix edilince bu da büyük ihtimalle düzelecek.

Ama suffix fix sonrası hâlâ olursa, cookie inject mantığını da kontrol et. `onPageFinished`'da giriş sayfası geldiğinde inject edip yönlendiriyor musun? Log'da account_2 ve account_3 için `injectSavedCookies` çağrısı göremiyorum — o kısım eksik olabilir.

---

### Sorun 3 — `isAccountLoggedIn` her 3 saniyede çağrılıyor

```
03-19 01:30:28.920  ChatBotPlugin: Account login durumu: account_1 = true
03-19 01:30:28.923  ChatBotPlugin: Account login durumu: account_2 = true  
03-19 01:30:28.925  ChatBotPlugin: Account login durumu: account_3 = true
```

Bu 3 saniyede bir çalışan polling. UI tarafında interval'ı başlatıp durdurmuyorsun — login olduktan sonra `clearInterval` çalışmıyor demek. TypeScript'te şunu kontrol et:

```typescript
const { loggedIn } = await ChatBot.isAccountLoggedIn({ accountId: currentAccountId });
if (loggedIn) {
    setIsAccountLoggedIn(true);
    clearInterval(interval); // ← Bu çalışıyor mu?
}
```

Eğer her hesap için ayrı interval başlatıyorsan, `interval` değişkeni kapanımda eski değeri tutuyor olabilir. `useRef` ile sakla:

```typescript
const loginCheckRef = useRef<ReturnType<typeof setInterval> | null>(null);

// Temizle
if (loginCheckRef.current) clearInterval(loginCheckRef.current);

loginCheckRef.current = setInterval(async () => {
    const { loggedIn } = await ChatBot.isAccountLoggedIn({ accountId: currentAccountId });
    if (loggedIn) {
        setIsAccountLoggedIn(true);
        if (loginCheckRef.current) clearInterval(loginCheckRef.current);
    }
}, 3000);
```

---

### Genel Durum

3 bot aynı anda çalışıyor, monitoring başarılı. `onMonitoringStarted` üç process'te de çağrılıyor. Suffix fix edilirse cookie izolasyonu da düzelecek ve mesaj gönderme çalışmaya başlayacak. Şu an en kritik olan `onStartCommand`'ın ilk satırına suffix'i taşımak.