# Voice Morph Production Plan

## Mevcut Sorunlar
1. **Crackling/Kıvılcım sesleri** - Buffer underrun, pitch shifter artifacts
2. **Ses kesintileri** - Noise gate ve buffer yönetimi
3. **Gecikme** - Buffer boyutu vs kalite trade-off
4. **Pitch shifting kalitesi** - Basit resampling yeterli değil

## Production-Ready Çözüm

### 1. Audio Architecture
```
AudioRecord (256 samples) 
  → Lock-free Ring Buffer (8192 samples)
  → Pitch Shifter (Phase Vocoder, 2048 FFT)
  → DSP Chain (Reverb, EQ, etc.)
  → Oboe Output (256 frames)
```

### 2. Pitch Shifting Algorithm
**Phase Vocoder (Industry Standard)**
- FFT-based frequency domain processing
- Preserves formants
- No time-domain artifacts
- ~20ms latency (acceptable)

**Alternative: Rubber Band Library**
- Professional audio stretching
- Used in Audacity, Ardour
- C++ library, easy integration

### 3. Buffer Management
- **Input**: 256 samples (5.3ms @ 48kHz)
- **Ring Buffer**: 8192 samples (170ms safety margin)
- **Processing**: 2048 samples (42ms chunks)
- **Output**: 256 frames (5.3ms)
- **Total Latency**: ~50-70ms (acceptable for voice)

### 4. Noise Gate
- RMS-based with hysteresis
- Attack: 5ms
- Release: 200ms
- Threshold: -40dB (adjustable)

### 5. Implementation Steps
1. ✅ Oboe output working
2. ✅ DSP chain working (reverb, EQ confirmed good)
3. ❌ Phase vocoder pitch shifter (need to implement)
4. ❌ Lock-free ring buffer (need atomic operations)
5. ❌ Proper noise gate (need smooth envelope)

## Immediate Fix (Quick & Stable)
Şimdilik pitch shifting'i devre dışı bırak, sadece DSP efektleri kullan:
- Robot effect (vocoder) - pitch olmadan da çalışır
- Reverb, Echo, Chorus - pitch gerektirmez
- EQ - formant simulation için kullan
- Distortion - karakter ekler

Pitch shifting için sonra Phase Vocoder ekleriz.
