// ============================================================
// VOICEMORPH — TAM KURULUM KILAVUZU
// Android Studio'dan çıkmadan, adım adım
// ============================================================

// ════════════════════════════════════════════════════════════
// ADIM 1 — Proje yapısı (dosyalar nereye gider)
// ════════════════════════════════════════════════════════════
//
// android/
// ├── app/
// │   ├── src/main/
// │   │   ├── cpp/
// │   │   │   ├── VoiceMorph_Engine_v2.cpp   ← C++ engine
// │   │   │   └── CMakeLists.txt             ← build config
// │   │   ├── java/com/yourapp/voicechanger/
// │   │   │   ├── engine/
// │   │   │   │   ├── AudioEngineJNI.kt      ← JNI wrapper
// │   │   │   │   └── PitchShiftProcessor.kt ← TarsosDSP
// │   │   │   ├── model/
// │   │   │   │   └── ProPresets.kt          ← 30 preset
// │   │   │   ├── service/
// │   │   │   │   └── VoiceChangerService.kt ← Foreground Service
// │   │   │   └── bridge/
// │   │   │       ├── VoiceChangerModule.kt  ← RN bridge
// │   │   │       └── VoiceChangerPackage.kt ← RN package
// │   │   └── AndroidManifest.xml
// │   └── build.gradle
// ├── settings.gradle
// └── (React Native tarafı — js/ts dosyaları)
//     ├── src/hooks/useVoiceChanger.ts
//     └── src/components/VoiceChangerUI.jsx

// ════════════════════════════════════════════════════════════
// ADIM 2 — settings.gradle  (projeRootDir/settings.gradle)
// MEVCUT dosyaya repositories bloğunu ekle
// ════════════════════════════════════════════════════════════
/*
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://mvn.0110.be/releases") }  // TarsosDSP
    }
}
*/

// ════════════════════════════════════════════════════════════
// ADIM 3 — app/build.gradle  (MEVCUT dosyaya ekle/değiştir)
// ════════════════════════════════════════════════════════════
/*
android {
    compileSdk = 34

    defaultConfig {
        minSdk = 27        // AAudio Exclusive Mode minimum
        targetSdk = 34

        externalNativeBuild {
            cmake {
                cppFlags += "-std=c++17"
                arguments += "-DANDROID_STL=c++_shared"
                abiFilters += "arm64-v8a"
            }
        }
    }

    buildFeatures {
        prefab = true      // Oboe prefab için zorunlu
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    packagingOptions {
        pickFirst("lib/arm64-v8a/libc++_shared.so")
    }
}

dependencies {
    // ── Audio ────────────────────────────────────────────
    implementation("com.google.oboe:oboe:1.9.3")

    // ── TarsosDSP (WSOLA pitch shift — Maven'dan gelir) ──
    implementation("be.tarsos.dsp:core:2.5")
    implementation("be.tarsos.dsp:jvm:2.5")

    // ── ONNX Runtime (AI voice — isteğe bağlı) ──────────
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.17.1")

    // ── Kotlin / Coroutines ──────────────────────────────
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.lifecycle:lifecycle-service:2.7.0")
    implementation("androidx.work:work-runtime-ktx:2.9.0")
}
*/

// ════════════════════════════════════════════════════════════
// ADIM 4 — app/src/main/cpp/CMakeLists.txt
// ════════════════════════════════════════════════════════════
/*
cmake_minimum_required(VERSION 3.22.1)
project(voicemorph VERSION 1.0 LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Oboe — Gradle prefab üzerinden (indirme gerekmez)
find_package(oboe REQUIRED CONFIG)

add_library(voicemorph_engine SHARED
    VoiceMorph_Engine_v2.cpp
)

target_link_libraries(voicemorph_engine
    PRIVATE
    oboe::oboe
    android
    log
)

# Release optimizasyonu
target_compile_options(voicemorph_engine PRIVATE
    $<$<CONFIG:Release>:-O3>
    $<$<CONFIG:Release>:-ffast-math>
    $<$<CONFIG:Release>:-funroll-loops>
)
*/

// ════════════════════════════════════════════════════════════
// ADIM 5 — AndroidManifest.xml  (app/src/main/AndroidManifest.xml)
// <manifest> bloğuna izinleri ekle
// <application> bloğuna service'i ekle
// ════════════════════════════════════════════════════════════
/*
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <!-- Zorunlu izinler -->
    <uses-permission android:name="android.permission.RECORD_AUDIO" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MICROPHONE" />
    <uses-permission android:name="android.permission.MODIFY_AUDIO_SETTINGS" />
    <uses-permission android:name="android.permission.INTERNET" />          <!-- AI model indirme -->
    <uses-permission android:name="android.permission.WAKE_LOCK" />         <!-- Arka planda çalışma -->
    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />

    <application
        android:name=".MainApplication"
        ...>

        <!-- VoiceMorph Foreground Service -->
        <service
            android:name=".service.VoiceChangerService"
            android:enabled="true"
            android:exported="false"
            android:foregroundServiceType="microphone"
            android:stopWithTask="false" />

        <!-- WorkManager (AI model indirme) -->
        <provider
            android:name="androidx.startup.InitializationProvider"
            android:authorities="${applicationId}.androidx-startup"
            android:exported="false"
            tools:node="merge">
            <meta-data
                android:name="androidx.work.impl.WorkManagerInitializer"
                android:value="androidx.startup" />
        </provider>

    </application>
</manifest>
*/

// ════════════════════════════════════════════════════════════
// ADIM 6 — MainApplication.kt  (mevcut dosyaya ekle)
// ════════════════════════════════════════════════════════════
/*
import com.yourapp.voicechanger.bridge.VoiceChangerPackage   // ← import ekle

class MainApplication : Application(), ReactApplication {
    override val reactNativeHost: ReactNativeHost =
        object : DefaultReactNativeHost(this) {

            override fun getPackages(): List<ReactPackage> =
                PackageList(this).packages.apply {
                    add(VoiceChangerPackage())   // ← BU SATIRI EKLE
                }

            // ... geri kalanlar aynı
        }
}
*/

// ════════════════════════════════════════════════════════════
// ADIM 7 — React Native'de kullanım örneği
// ════════════════════════════════════════════════════════════
/*
// Herhangi bir screen'de:
import { useVoiceChanger } from '../hooks/useVoiceChanger'
import VoiceChangerUI from '../components/VoiceChangerUI'

export default function HomeScreen() {
  const vc = useVoiceChanger()

  return (
    <VoiceChangerUI
      isActive={vc.isActive}
      isLoading={vc.isLoading}
      currentEffectId={vc.effectId}
      inputLevel={vc.inputLevel}
      outputLevel={vc.outputLevel}
      onStart={vc.start}
      onStop={vc.stop}
      onSelectEffect={vc.selectEffect}
      onUpdateParam={vc.updateParam}
    />
  )
}
*/

// ════════════════════════════════════════════════════════════
// ADIM 8 — Build & Test
// ════════════════════════════════════════════════════════════
//
// 1. Android Studio → File → Sync Project with Gradle Files
// 2. Build → Make Project
// 3. Run → Select device (fiziksel cihaz önerilir — emülatörde AAudio kısıtlı)
//
// İlk build'de TarsosDSP ve Oboe Maven'dan indirilir (~2-3 dakika)
// Sonraki build'ler cache'den gelir (<30 saniye)

// ════════════════════════════════════════════════════════════
// ADIM 9 — Sorun giderme
// ════════════════════════════════════════════════════════════
//
// "minSdk 27 required" hatası:
//   → build.gradle'da minSdk = 27 olduğundan emin ol
//
// "libvoicemorph_engine.so not found":
//   → Build → Clean Project → Rebuild Project
//
// "TarsosDSP 404 not found":
//   → settings.gradle'a maven { url = uri("https://mvn.0110.be/releases") } ekle
//
// "RECORD_AUDIO permission denied":
//   → useVoiceChanger().requestPermission() çağrıldığından emin ol
//   → Ayarlar → Uygulama → İzinler → Mikrofon → İzin Ver
//
// Ses çıkmıyor ama processing aktif:
//   → Cihazın ses çıkışını kontrol et (kulaklık/hoparlör)
//   → AudioEngineJNI.setActive(true) çağrıldığından emin ol

// ════════════════════════════════════════════════════════════
// SİSTEM MİMARİSİ — özet
// ════════════════════════════════════════════════════════════
//
// [Mikrofon]
//      ↓
// [TarsosDSP AudioDispatcher] — kendi thread'inde çalışır
//      ↓ WSOLA pitch shift
//      ↓ RateTransposer (formant)
//      ↓
// [AudioEngineJNI.pushAudio()] — JNI çağrısı
//      ↓
// [SPSCRing Buffer] — lock-free, thread-safe
//      ↓
// [Oboe Output Callback] — AAudio Exclusive, <3ms burst
//      ↓
// [DSP Zinciri — C++]
//      Noise Gate → Vocoder → Tube Saturation → Bitcrusher
//      → Chorus → Echo → FDN Reverb → 5-band EQ → DC Block → Limiter
//      ↓
// [Hoparlör / Kulaklık]
//
// Toplam gecikme:
//   TarsosDSP WSOLA:    ~20-30ms
//   C++ DSP:            ~3-5ms
//   Oboe buffer:        ~3ms
//   ─────────────────────────
//   Toplam:             ~25-40ms  ← gerçek zamanlı konuşmaya uygun
