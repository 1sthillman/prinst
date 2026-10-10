# Chat Bot Debug Kılavuzu - Mesaj Gönderilmiyor Sorunu

## Sorun: Bot yanıt verdiğini zannediyor ama chat'e mesaj gelmiyor

### Olası Nedenler:
1. `sendChatMessage()` fonksiyonu input/button selector'larını bulamıyor
2. YouTube'un DOM yapısı değişmiş
3. WebView JavaScript injection çalışmıyor
4. Cookie/session sorunu

---

## Debug Adımları

### 1. Chrome Inspect ile Bağlan

**Bilgisayarda:**
```
1. Chrome açın
2. chrome://inspect adresine gidin
3. Android cihazınızı görün (USB debugging açık olmalı)
4. "YouTube Chat Bot" WebView'ını bulun
5. "Inspect" butonuna basın
```

### 2. Console'da Selector'ları Test Et

**Chat input'u bulabilir mi?**
```javascript
const input = document.querySelector('#input');
console.log('Input:', input);
// null dönerse selector yanlış
```

**Send button'u bulabilir mi?**
```javascript
const button = document.querySelector('#send-button button');
console.log('Button:', button);
// null dönerse selector yanlış
```

**Doğru selector'ları bul:**
```javascript
// Tüm input elementlerini listele
document.querySelectorAll('input')

// Tüm button elementlerini listele
document.querySelectorAll('button')

// Chat input'u manuel bul
document.querySelector('[id*="input"]')
document.querySelector('[contenteditable="true"]')
```

### 3. Manuel Mesaj Gönderme Testi

**Console'da test et:**
```javascript
// Mevcut sendChatMessage fonksiyonunu test et
window.sendChatMessage('Test mesajı')
// true dönmeli, false dönerse selector sorunu var

// Manuel mesaj gönderme
const input = document.querySelector('#input');
const button = document.querySelector('#send-button button');

if (input && button) {
    input.value = 'Test mesajı';
    input.dispatchEvent(new Event('input', { bubbles: true }));
    setTimeout(() => button.click(), 100);
    console.log('Mesaj gönderildi!');
} else {
    console.log('Input veya button bulunamadı!');
    console.log('Input:', input);
    console.log('Button:', button);
}
```

### 4. YouTube Chat DOM Yapısını İncele

**Yeni selector'ları bul:**
```javascript
// Chat input alanını sağ tıkla → Inspect
// Elements sekmesinde input elementini bul
// ID veya class'ını kopyala

// Örnek yeni selector'lar:
document.querySelector('yt-live-chat-text-input-field-renderer #input')
document.querySelector('[id="input"][type="text"]')
document.querySelector('div[contenteditable="true"]')

// Send button için:
document.querySelector('yt-live-chat-text-input-field-renderer button[aria-label*="Send"]')
document.querySelector('button#send-button')
```

---

## Düzeltme: Güncellenmiş sendChatMessage Fonksiyonu

Eğer selector'lar değiştiyse, `YouTubeChatBotActivity.kt` dosyasındaki JavaScript kodunu güncelleyin:

```kotlin
// Eski kod
window.sendChatMessage = function(message) {
    const input = document.querySelector('#input');
    const button = document.querySelector('#send-button button');
    
    if (input && button) {
        input.value = message;
        input.dispatchEvent(new Event('input', { bubbles: true }));
        setTimeout(() => button.click(), 100);
        return true;
    }
    return false;
};

// Yeni kod - Alternatif selector'lar dene
window.sendChatMessage = function(message) {
    // Birden fazla selector dene
    const inputSelectors = [
        '#input',
        'yt-live-chat-text-input-field-renderer #input',
        '[id="input"][type="text"]',
        'div[contenteditable="true"]',
        'input[placeholder*="Say something"]'
    ];
    
    const buttonSelectors = [
        '#send-button button',
        'button#send-button',
        'yt-live-chat-text-input-field-renderer button[aria-label*="Send"]',
        'button[aria-label*="Gönder"]'
    ];
    
    let input = null;
    let button = null;
    
    // Input'u bul
    for (const selector of inputSelectors) {
        input = document.querySelector(selector);
        if (input) {
            console.log('Input bulundu:', selector);
            break;
        }
    }
    
    // Button'u bul
    for (const selector of buttonSelectors) {
        button = document.querySelector(selector);
        if (button) {
            console.log('Button bulundu:', selector);
            break;
        }
    }
    
    if (input && button) {
        // Input'a yaz
        if (input.contentEditable === 'true') {
            // ContentEditable div için
            input.textContent = message;
            input.dispatchEvent(new Event('input', { bubbles: true }));
        } else {
            // Normal input için
            input.value = message;
            input.dispatchEvent(new Event('input', { bubbles: true }));
        }
        
        // Button'a tıkla
        setTimeout(() => {
            button.click();
            console.log('Mesaj gönderildi:', message);
        }, 200);
        
        return true;
    } else {
        console.error('Input veya button bulunamadı!');
        console.error('Input:', input);
        console.error('Button:', button);
        return false;
    }
};
```

---

## Logcat ile Debug

**Terminal'de:**
```bash
adb logcat | grep -E "ChatBot|AndroidBridge"
```

**Görmek istediğiniz loglar:**
```
ChatBotJS: Input bulundu: #input
ChatBotJS: Button bulundu: #send-button button
ChatBotJS: Mesaj gönderildi: Merhaba TestKullanici! Hos geldin!
```

**Sorun varsa göreceğiniz loglar:**
```
ChatBotJS: Input veya button bulunamadı!
ChatBotJS: Input: null
ChatBotJS: Button: null
```

---

## Hızlı Test: Manuel Mesaj Gönderme

**Chrome Inspect Console'da:**
```javascript
// 1. AndroidBridge'i test et
AndroidBridge.log('Test log mesajı');

// 2. Sahte chat mesajı gönder
AndroidBridge.onChatMessage(JSON.stringify({
    author: 'TestKullanici',
    message: '!merhaba',
    timestamp: Date.now(),
    isModerator: false,
    isMember: false,
    isVerified: false
}));

// 3. sendChatMessage'ı test et
window.sendChatMessage('Test yanıtı');

// 4. Sonucu kontrol et
// Chat'te "Test yanıtı" mesajı görünmeli
```

---

## Alternatif Çözüm: Clipboard Kullanma

Eğer direkt input'a yazma çalışmıyorsa, clipboard kullanabilirsiniz:

```javascript
window.sendChatMessage = async function(message) {
    const input = document.querySelector('#input');
    const button = document.querySelector('#send-button button');
    
    if (input && button) {
        // Clipboard'a kopyala
        await navigator.clipboard.writeText(message);
        
        // Input'a focus
        input.focus();
        
        // Paste event tetikle
        document.execCommand('paste');
        
        // Button'a tıkla
        setTimeout(() => button.click(), 200);
        
        return true;
    }
    return false;
};
```

---

## Sorun Devam Ediyorsa

### Kontrol Listesi:
- [ ] Chrome Inspect ile bağlandınız mı?
- [ ] Console'da selector'ları test ettiniz mi?
- [ ] Input ve button null mu dönüyor?
- [ ] YouTube'un DOM yapısı değişmiş mi?
- [ ] WebView JavaScript injection çalışıyor mu?
- [ ] Cookie/session var mı?
- [ ] Logcat'te hata var mı?

### Yeni Selector'ları Bulma:
1. Chrome Inspect → Elements sekmesi
2. Chat input alanına sağ tıkla → Inspect
3. Input elementinin ID/class'ını kopyala
4. Send button için aynısını yap
5. Kodda selector'ları güncelle

### Test Komutu:
```javascript
// Console'da çalıştır
const testSelectors = () => {
    const selectors = {
        input: [
            '#input',
            'yt-live-chat-text-input-field-renderer #input',
            '[contenteditable="true"]',
            'input[type="text"]'
        ],
        button: [
            '#send-button button',
            'button#send-button',
            'button[aria-label*="Send"]'
        ]
    };
    
    console.log('=== SELECTOR TEST ===');
    
    selectors.input.forEach(sel => {
        const el = document.querySelector(sel);
        console.log(`Input "${sel}":`, el ? '✓ BULUNDU' : '✗ BULUNAMADI');
    });
    
    selectors.button.forEach(sel => {
        const el = document.querySelector(sel);
        console.log(`Button "${sel}":`, el ? '✓ BULUNDU' : '✗ BULUNAMADI');
    });
};

testSelectors();
```

---

## Sonuç

Bot yanıt verdiğini zannediyor ama mesaj gönderilmiyor = `sendChatMessage()` fonksiyonu çalışmıyor.

**En Olası Neden:** YouTube'un DOM yapısı değişmiş, selector'lar güncel değil.

**Çözüm:** Chrome Inspect ile doğru selector'ları bulup kodda güncelleyin.

**Hızlı Test:** Console'da `window.sendChatMessage('test')` çalıştırın, chat'te görünmeli.
