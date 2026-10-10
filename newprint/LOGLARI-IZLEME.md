# Chat Bot Loglarını İzleme Kılavuzu

## APK: printpro-CHATBOT-DEBUG-LOGGING.apk

Bu versiyonda eklenen debug logları:
- Input selector bulundu mu?
- Button selector bulundu mu?
- Mesaj gönderildi mi?
- Hata varsa ne?

---

## Logları İzleme Yöntemleri

### Yöntem 1: ADB Logcat (Terminal)

**Windows PowerShell:**
```powershell
adb logcat | Select-String "ChatBot"
```

**Windows CMD:**
```cmd
adb logcat | findstr "ChatBot"
```

**Linux/Mac:**
```bash
adb logcat | grep "ChatBot"
```

**Tüm logları görmek için:**
```bash
adb logcat | grep -E "ChatBot|AndroidBridge"
```

---

## Beklenen Loglar

### Başarılı Durum:
```
ChatBotJS: Input bulundu: #input
ChatBotJS: Button bulundu: #send-button button
ChatBotJS: Mesaj gönderildi: Merhaba TestKullanici! Hos geldin!
```

### Sorunlu Durum (Input bulunamadı):
```
ChatBotJS: HATA: Input veya button bulunamadı!
ChatBotJS: Input: null
ChatBotJS: Button: bulundu
```

### Sorunlu Durum (Button bulunamadı):
```
ChatBotJS: Input bulundu: #input
ChatBotJS: HATA: Input veya button bulunamadı!
ChatBotJS: Input: bulundu
ChatBotJS: Button: null
```

---

## Chrome Inspect ile Canlı Debug

### Adım 1: Bağlan
1. Bilgisayarda Chrome açın
2. `chrome://inspect` adresine gidin
3. Android cihazınızı görün (USB debugging açık olmalı)
4. "YouTube Chat Bot" WebView'ını bulun
5. "Inspect" butonuna basın

### Adım 2: Console'u Aç
- DevTools açıldığında "Console" sekmesine gidin
- Tüm logları burada göreceksiniz

### Adım 3: Manuel Test
Console'da şunu çalıştırın:
```javascript
// Sahte mesaj gönder
AndroidBridge.onChatMessage(JSON.stringify({
    author: 'TestKullanici',
    message: '!merhaba',
    timestamp: Date.now(),
    isModerator: false,
    isMember: false,
    isVerified: false
}));

// 2-3 saniye bekleyin, sonra:
window.sendChatMessage('Test yanıtı');
```

**Beklenen Sonuç:**
- Console'da "Input bulundu: ..." görünmeli
- Console'da "Button bulundu: ..." görünmeli
- Console'da "Mesaj gönderildi: Test yanıtı" görünmeli
- Chat'te "Test yanıtı" mesajı görünmeli

---

## Selector Sorununu Çözme

### Eğer "Input: null" görüyorsanız:

**Console'da test edin:**
```javascript
// Hangi selector çalışıyor?
document.querySelector('#input')
document.querySelector('yt-live-chat-text-input-field-renderer #input')
document.querySelector('[contenteditable="true"]')
document.querySelector('input[type="text"]')

// Tüm input'ları listele
document.querySelectorAll('input')
```

**Doğru selector'ı bulun:**
1. Chat input alanına sağ tıkla → Inspect
2. Elements sekmesinde input elementini bul
3. ID veya class'ını kopyala
4. Console'da test et: `document.querySelector('BURAYA_YAPISTIR')`

### Eğer "Button: null" görüyorsanız:

**Console'da test edin:**
```javascript
// Hangi selector çalışıyor?
document.querySelector('#send-button button')
document.querySelector('button#send-button')
document.querySelector('button[aria-label*="Send"]')

// Tüm button'ları listele
document.querySelectorAll('button')
```

**Doğru selector'ı bulun:**
1. Send button'a sağ tıkla → Inspect
2. Elements sekmesinde button elementini bul
3. ID veya class'ını kopyala
4. Console'da test et: `document.querySelector('BURAYA_YAPISTIR')`

---

## Yeni Selector Ekleme

Eğer mevcut selector'lar çalışmıyorsa, yeni selector ekleyin:

### YouTubeChatBotActivity.kt dosyasını açın

**Input selector'ları ekleyin:**
```kotlin
const inputSelectors = [
    '#input',
    'yt-live-chat-text-input-field-renderer #input',
    '[id="input"][type="text"]',
    'div[contenteditable="true"]',
    'input[placeholder*="Say something"]',
    'textarea#input',
    'BURAYA_YENI_SELECTOR_EKLE'  // <-- Yeni selector
];
```

**Button selector'ları ekleyin:**
```kotlin
const buttonSelectors = [
    '#send-button button',
    'button#send-button',
    'yt-live-chat-text-input-field-renderer button[aria-label*="Send"]',
    'button[aria-label*="Gönder"]',
    'yt-icon-button#send-button button',
    'BURAYA_YENI_SELECTOR_EKLE'  // <-- Yeni selector
];
```

### Build ve Test
```bash
cd newprint/app/android
./gradlew assembleDebug
```

---

## Hızlı Test Komutu

**Console'da çalıştırın:**
```javascript
// Tüm selector'ları test et
const testSelectors = () => {
    const inputSelectors = [
        '#input',
        'yt-live-chat-text-input-field-renderer #input',
        '[contenteditable="true"]',
        'input[type="text"]'
    ];
    
    const buttonSelectors = [
        '#send-button button',
        'button#send-button',
        'button[aria-label*="Send"]'
    ];
    
    console.log('=== INPUT TEST ===');
    inputSelectors.forEach(sel => {
        const el = document.querySelector(sel);
        console.log(sel + ':', el ? '✓ BULUNDU' : '✗ BULUNAMADI');
    });
    
    console.log('\n=== BUTTON TEST ===');
    buttonSelectors.forEach(sel => {
        const el = document.querySelector(sel);
        console.log(sel + ':', el ? '✓ BULUNDU' : '✗ BULUNAMADI');
    });
};

testSelectors();
```

---

## Sorun Giderme Checklist

- [ ] ADB logcat çalışıyor mu?
- [ ] Chrome Inspect ile bağlandınız mı?
- [ ] Console'da logları görüyor musunuz?
- [ ] "Input bulundu" logu var mı?
- [ ] "Button bulundu" logu var mı?
- [ ] "Mesaj gönderildi" logu var mı?
- [ ] Chat'te mesaj görünüyor mu?

### Eğer loglar hiç gelmiyorsa:
- WebView JavaScript injection çalışmıyor olabilir
- Chat sayfası yüklenmemiş olabilir
- AndroidBridge bağlantısı kopmuş olabilir

**Çözüm:** Uygulamayı kapatıp tekrar açın, Video ID'yi tekrar girin.

### Eğer "Input bulundu" ama mesaj gönderilmiyor:
- Input'a yazma çalışmıyor olabilir
- Event dispatch çalışmıyor olabilir

**Çözüm:** Console'da manuel test edin:
```javascript
const input = document.querySelector('#input');
input.value = 'Test';
input.dispatchEvent(new Event('input', { bubbles: true }));
```

### Eğer "Button bulundu" ama tıklama çalışmıyor:
- Button disabled olabilir
- Click event çalışmıyor olabilir

**Çözüm:** Console'da manuel test edin:
```javascript
const button = document.querySelector('#send-button button');
button.click();
```

---

## Sonuç

Bu APK versiyonunda:
1. Birden fazla selector deneniyor
2. Hangi selector'ın çalıştığı loglanıyor
3. Mesaj gönderildiğinde log veriliyor
4. Hata varsa detaylı log veriliyor

**Logları izleyerek** hangi selector'ın çalıştığını veya hangisinin çalışmadığını görebilirsiniz.

**Chrome Inspect ile** canlı olarak debug yapabilir, manuel test edebilirsiniz.

**Sorun devam ederse:** Logları paylaşın, doğru selector'ı bulup ekleyelim.
