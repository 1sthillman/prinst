# Logları Dosyaya Kaydetme

## Yöntem 1: Terminal ile (Önerilen)

```powershell
# ADB yüklü mü kontrol et
adb version

# Cihazı kontrol et
adb devices

# Logları dosyaya kaydet (30 saniye)
adb logcat -d > C:\printapp\chatbot-logs.txt

# Veya canlı izle
adb logcat | Select-String "ChatBot" | Out-File C:\printapp\chatbot-logs.txt
```

## Yöntem 2: Android Studio

1. Android Studio aç
2. View → Tool Windows → Logcat
3. Cihazı seç
4. Filter: "ChatBot"
5. Sağ üst köşe → Save to file

## Yöntem 3: Uygulama İçi Log Dosyası

Uygulamaya log dosyası kaydetme özelliği ekleyeyim mi?

## Şimdilik

Lütfen şu komutu çalıştır ve çıktıyı paylaş:

```powershell
adb logcat -d | Select-String "ChatBot"
```

Veya logları kopyala-yapıştır yap.
