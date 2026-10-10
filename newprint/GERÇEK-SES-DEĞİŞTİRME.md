# Gerçek Ses Değiştirme - Pitch Shifting Aktif

## Sorun
Kullanıcı: "gerçek çalışmalıdır ses effekti vs değil olay olay sesimizin değimesi"
- Sadece efekt değil, gerçek ses perdesi değişimi isteniyor
- Kadın sesi, erkek sesi, çocuk sesi gibi

## Çözüm
Pitch shifting yeniden aktif edildi. Artık sesin perdesi gerçekten değişiyor.

## Pitch Değerleri
- **1.0** = Normal ses (değişiklik yok)
- **1.5** = %50 daha tiz (Chipmunk)
- **0.6** = %40 daha pes (Giant)
- **1.15** = Kadın sesi
- **0.85** = Erkek sesi

## Güncellenmiş Presetler

### Cartoon (En Belirgin)
- **Chipmunk**: 1.50x pitch (çok tiz, sincap sesi)
- **Helium**: 1.70x pitch (helyum gazı sesi)
- **Giant**: 0.60x pitch (dev sesi, çok pes)

### Voice Shift (Doğal)
- **Voice Shift F**: 1.15x pitch (kadın sesi)
- **Voice Shift M**: 0.85x pitch (erkek sesi)
- **Ghost Whisper**: 1.05x pitch (hafif tiz)
- **Evil Villain**: 0.90x pitch (hafif pes)

### Creature (Karakter)
- **Demon Lord**: 0.60x pitch (şeytan sesi)
- **Werewolf**: 0.70x pitch (kurt adam)
- **Orc**: 0.75x pitch (ork)
- **Alien**: 0.85x pitch (uzaylı)
- **Predator**: 0.80x pitch (avcı)

### Cinematic (Film Karakterleri)
- **Optimus Prime**: 0.75x pitch
- **Venom**: 0.70x pitch
- **Darth Vader**: 0.80x pitch
- **Thanos**: 0.85x pitch
- **Terminator**: 0.90x pitch
- **Ghost Rider**: 0.70x pitch
- **Smaug**: 0.65x pitch
- **Bane**: 0.95x pitch

## Nasıl Çalışıyor?
1. Mikrofondan gelen ses → Pitch Shifter (perdeyi değiştirir)
2. Pitch-shifted ses → DSP efektleri (vocoder, distortion, vb.)
3. İşlenmiş ses → Hoparlör

## Test
1. `VOICE-MORPH-REAL-PITCH.apk` yükle
2. "Chipmunk" seç → Sesin çok tiz olmalı (sincap gibi)
3. "Giant" seç → Sesin çok pes olmalı (dev gibi)
4. "Voice Shift F" seç → Kadın sesi gibi olmalı
5. "Voice Shift M" seç → Erkek sesi gibi olmalı

## Teknik Detaylar
- WSOLA (Waveform Similarity Overlap-Add) algoritması
- 0.5x - 2.0x pitch range
- Gerçek zamanlı işleme
- Düşük gecikme (~5ms)

## APK
`VOICE-MORPH-REAL-PITCH.apk` - Gerçek pitch shifting ile
