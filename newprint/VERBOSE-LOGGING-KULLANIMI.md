# Verbose Logging APK Kullanımı

## APK: printpro-CHATBOT-VERBOSE-LOGGING.apk

Bu versiyonda HER ADIM detaylı loglanıyor.

## Logları İzle

```powershell
adb logcat | Select-String "ChatBot"
```

## Göreceğin Loglar

### Başarılı Durum:
```
ChatBotJS: === MESAJ GONDERME BASLADI ===
ChatBotJS: Gonderilecek mesaj: Merhaba TestKullanici!
ChatBotJS: Input araniyor...
ChatBotJS: ✓ Input BULUNDU: #input
ChatBotJS: Button araniyor...
ChatBotJS: ✓ Button BULUNDU: #send-button button
ChatBotJS: Input ve button bulundu, mesaj yaziliyor...
ChatBotJS: Normal input tespit edildi
ChatBotJS: ✓ Mesaj input'a yazildi: Merhaba TestKullanici!
ChatBotJS: Button tiklanacak...
ChatBotJS: ✓✓✓ BUTTON TIKLANDI - Mesaj gonderildi!
```

### Sorunlu Durum:
```
ChatBotJS: === MESAJ GONDERME BASLADI ===
ChatBotJS: ✗✗✗ HATA: Input bulunamadi!
ChatBotJS: Toplam input sayisi: 5
```

veya

```
ChatBotJS: ✓ Input BULUNDU: #input
ChatBotJS: ✗✗✗ HATA: Button bulunamadi!
ChatBotJS: Toplam button sayisi: 12
```

veya

```
ChatBotJS: ✓ Button BULUNDU: #send-button button
ChatBotJS: ✗ Button disabled durumda!
```

## Yeni Özellikler

1. Her selector deneniyor ve loglaniyor
2. Input'a focus() eklendi
3. Hem textContent hem innerHTML set ediliyor
4. Birden fazla event dispatch ediliyor (input, change, keydown, keyup)
5. Button'a focus() eklendi
6. Hem click() hem MouseEvent dispatch ediliyor
7. Button disabled kontrolü eklendi
8. Timeout 300ms'ye çıkarıldı

## Logları Paylaş

Uygulamayı çalıştır, bir mesaj göndermeyi tetikle, logları kopyala ve paylaş.
