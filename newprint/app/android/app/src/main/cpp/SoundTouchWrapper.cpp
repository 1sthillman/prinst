#include "SoundTouchWrapper.h"
#include "soundtouch/SoundTouch.h"
#include <android/log.h>

#define LOG_TAG "SoundTouchWrapper"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

using namespace soundtouch;

// ============================================================
// GERÇEK SOUNDTOUCH KÜTÜPHANESİ - PROFESYONEL KALİTE
// Audacity, VLC, ve binlerce uygulama tarafından kullanılıyor
// ============================================================

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_mxw01_printpro_voicemorph_SoundTouchJNI_create(JNIEnv* env, jclass clazz, jint sampleRate) {
    SoundTouch* st = new SoundTouch();
    st->setSampleRate(sampleRate);
    st->setChannels(1);  // Mono
    
    // 🎵 ULTRA LOW LATENCY ayarları
    st->setSetting(SETTING_USE_QUICKSEEK, 1);  // Hızlı arama - düşük latency
    st->setSetting(SETTING_USE_AA_FILTER, 1);  // Anti-aliasing
    st->setSetting(SETTING_SEQUENCE_MS, 25);    // Çok küçük sequence = çok düşük latency
    st->setSetting(SETTING_SEEKWINDOW_MS, 10);  // Çok küçük window = çok hızlı
    st->setSetting(SETTING_OVERLAP_MS, 5);      // Minimal overlap
    
    LOGI("🎵 ULTRA LOW LATENCY SoundTouch created (SR: %d)", sampleRate);
    return reinterpret_cast<jlong>(st);
}

JNIEXPORT void JNICALL
Java_com_mxw01_printpro_voicemorph_SoundTouchJNI_setPitchSemiTones(JNIEnv* env, jclass clazz, jlong handle, jfloat pitch) {
    SoundTouch* st = reinterpret_cast<SoundTouch*>(handle);
    if (st) {
        st->setPitchSemiTones(pitch);
        LOGI("🎵 Pitch set to %.2f semitones (REAL SoundTouch)", pitch);
    }
}

JNIEXPORT void JNICALL
Java_com_mxw01_printpro_voicemorph_SoundTouchJNI_setTempo(JNIEnv* env, jclass clazz, jlong handle, jfloat tempo) {
    SoundTouch* st = reinterpret_cast<SoundTouch*>(handle);
    if (st) {
        st->setTempo(tempo);
    }
}

JNIEXPORT void JNICALL
Java_com_mxw01_printpro_voicemorph_SoundTouchJNI_setRate(JNIEnv* env, jclass clazz, jlong handle, jfloat rate) {
    SoundTouch* st = reinterpret_cast<SoundTouch*>(handle);
    if (st) {
        st->setRate(rate);
    }
}

JNIEXPORT void JNICALL
Java_com_mxw01_printpro_voicemorph_SoundTouchJNI_putSamples(JNIEnv* env, jclass clazz, jlong handle, jfloatArray samples, jint numSamples) {
    SoundTouch* st = reinterpret_cast<SoundTouch*>(handle);
    if (!st) return;
    
    jfloat* sampleData = env->GetFloatArrayElements(samples, nullptr);
    if (sampleData) {
        st->putSamples(sampleData, numSamples);
        env->ReleaseFloatArrayElements(samples, sampleData, JNI_ABORT);
    }
}

JNIEXPORT jint JNICALL
Java_com_mxw01_printpro_voicemorph_SoundTouchJNI_receiveSamples(JNIEnv* env, jclass clazz, jlong handle, jfloatArray output, jint maxSamples) {
    SoundTouch* st = reinterpret_cast<SoundTouch*>(handle);
    if (!st) return 0;
    
    jfloat* outputData = env->GetFloatArrayElements(output, nullptr);
    if (!outputData) return 0;
    
    int received = st->receiveSamples(outputData, maxSamples);
    
    env->ReleaseFloatArrayElements(output, outputData, 0);
    return received;
}

JNIEXPORT jint JNICALL
Java_com_mxw01_printpro_voicemorph_SoundTouchJNI_numSamples(JNIEnv* env, jclass clazz, jlong handle) {
    SoundTouch* st = reinterpret_cast<SoundTouch*>(handle);
    return st ? st->numSamples() : 0;
}

JNIEXPORT void JNICALL
Java_com_mxw01_printpro_voicemorph_SoundTouchJNI_clear(JNIEnv* env, jclass clazz, jlong handle) {
    SoundTouch* st = reinterpret_cast<SoundTouch*>(handle);
    if (st) {
        st->clear();
    }
}

JNIEXPORT void JNICALL
Java_com_mxw01_printpro_voicemorph_SoundTouchJNI_flush(JNIEnv* env, jclass clazz, jlong handle) {
    SoundTouch* st = reinterpret_cast<SoundTouch*>(handle);
    if (st) {
        st->flush();
        LOGI("🎵 SoundTouch flushed");
    }
}

JNIEXPORT void JNICALL
Java_com_mxw01_printpro_voicemorph_SoundTouchJNI_destroy(JNIEnv* env, jclass clazz, jlong handle) {
    SoundTouch* st = reinterpret_cast<SoundTouch*>(handle);
    if (st) {
        delete st;
        LOGI("🎵 ULTRA LOW LATENCY SoundTouch destroyed");
    }
}

} // extern "C"
