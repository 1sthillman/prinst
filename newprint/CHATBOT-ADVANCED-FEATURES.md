# Chat Bot - Gelişmiş Özellikler

## 1. Zamanlanmış Mesajlar (Scheduled Messages)

Belirli aralıklarla otomatik mesaj gönderme:

```typescript
interface ScheduledMessage {
  id: string;
  message: string;
  intervalSeconds: number; // Kaç saniyede bir gönderilecek
  enabled: boolean;
  lastSentMs: number; // Son gönderilme zamanı
}
```

**Örnekler:**
- Her 5 dakikada: "Discord sunucumuza katılın: discord.gg/example"
- Her 10 dakikada: "Bağış yapmak için !bagis yazın"
- Her 30 saniyede: "Hoş geldiniz! 👋"

## 2. Bağış/Üyelik Otomatik Yanıtları

YouTube'dan gelen bağış/üyelik olaylarına otomatik yanıt:

```typescript
interface DonationResponse {
  id: string;
  type: 'superchat' | 'supersticker' | 'membership' | 'membership_gift';
  minAmount: number; // TL cinsinden minimum tutar
  response: string; // Placeholder'lar: {user}, {amount}
  enabled: boolean;
}
```

**Placeholder'lar:**
- `{user}` → Bağış yapan kişinin adı
- `{amount}` → Bağış miktarı

**Örnekler:**
- Super Chat (10 TL+): "@{user} BAĞIŞIN İÇİN TEŞEKKÜRLER! https://kisa.link/qRFmz LİNKE TIKLA VE {user} WEB SİTESİNDEKİ BAKİYENİ KULLAN"
- Super Sticker: "@{user} Harika sticker! Teşekkürler! 🎉"
- Üyelik: "@{user} Üye olduğun için teşekkürler! Hoş geldin! 🎊"
- Üyelik Hediyesi: "@{user} Üyelik hediyesi için çok teşekkürler! 🎁"

## 3. Android Entegrasyonu

### WebViewChatBotForegroundService'e Eklenecekler:

1. **Zamanlanmış Mesaj Timer'ı:**
```kotlin
private val scheduledMessages = mutableListOf<ScheduledMessage>()
private var schedulerJob: Job? = null

private fun startScheduledMessages() {
    schedulerJob = serviceScope.launch {
        while (isActive) {
            delay(1000) // Her saniye kontrol et
            
            val now = System.currentTimeMillis()
            scheduledMessages.filter { it.enabled }.forEach { msg ->
                val elapsed = now - msg.lastSentMs
                if (elapsed >= msg.intervalSeconds * 1000) {
                    sendMessage(msg.message)
                    msg.lastSentMs = now
                }
            }
        }
    }
}
```

2. **Bağış Event Listener:**
```kotlin
// YouTube Monitor Service'den broadcast dinle
private val donationReceiver = object : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        when (intent?.action) {
            "com.mxw01.printpro.YOUTUBE_SUPERCHAT" -> {
                val authorName = intent.getStringExtra("author_name") ?: return
                val amountTL = intent.getDoubleExtra("amount_tl", 0.0)
                val donationType = intent.getStringExtra("donation_type") ?: "superchat"
                
                handleDonation(authorName, amountTL, donationType)
            }
        }
    }
}

private fun handleDonation(user: String, amount: Double, type: String) {
    donationResponses
        .filter { it.enabled && it.type == type && amount >= it.minAmount }
        .forEach { response ->
            val message = response.response
                .replace("{user}", user)
                .replace("{amount}", CurrencyConverter.formatTRY(amount))
            
            sendMessage(message)
        }
}
```

## 4. UI Tasarımı

### Yeni Sekmeler:
1. **Komutlar** (Mevcut)
2. **Zamanlanmış Mesajlar** (Yeni)
3. **Bağış Yanıtları** (Yeni)

### Zamanlanmış Mesajlar UI:
- Mesaj metni
- Interval (saniye/dakika/saat seçici)
- Aktif/Pasif toggle
- Ekle/Düzenle/Sil butonları

### Bağış Yanıtları UI:
- Bağış tipi seçici (Super Chat, Super Sticker, Üyelik, Üyelik Hediyesi)
- Minimum tutar (TL)
- Yanıt metni (placeholder'lar ile)
- Aktif/Pasif toggle
- Ekle/Düzenle/Sil butonları

## 5. Veri Yapısı

### commands.json (Mevcut)
```json
{
  "!discord": {
    "trigger": "!discord",
    "response": "Discord: discord.gg/example",
    "triggerType": "exact",
    "cooldownSeconds": 30,
    "modOnly": false,
    "enabled": true
  }
}
```

### scheduled_messages.json (Yeni)
```json
[
  {
    "id": "msg1",
    "message": "Discord sunucumuza katılın!",
    "intervalSeconds": 300,
    "enabled": true,
    "lastSentMs": 0
  }
]
```

### donation_responses.json (Yeni)
```json
[
  {
    "id": "dr1",
    "type": "superchat",
    "minAmount": 10,
    "response": "@{user} BAĞIŞIN İÇİN TEŞEKKÜRLER! https://kisa.link/qRFmz",
    "enabled": true
  }
]
```

## 6. Implementasyon Sırası

1. ✅ Data modelleri oluştur
2. ⏳ Android tarafında JSON okuma/yazma
3. ⏳ Zamanlanmış mesaj scheduler
4. ⏳ Bağış broadcast receiver
5. ⏳ React UI - Sekmeli yapı
6. ⏳ Zamanlanmış mesajlar UI
7. ⏳ Bağış yanıtları UI
8. ⏳ Test ve debug
