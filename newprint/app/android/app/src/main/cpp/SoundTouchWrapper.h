#ifndef SOUNDTOUCH_WRAPPER_H
#define SOUNDTOUCH_WRAPPER_H

#include <jni.h>

extern "C" {

// Soundtouch instance oluştur
JNIEXPORT jlong JNICALL
Java_com_mxw01_printpro_voicemorph_SoundTouchJNI_create(JNIEnv* env, jclass clazz, jint sampleRate);

// Pitch ayarla (semitone cinsinden)
JNIEXPORT void JNICALL
Java_com_mxw01_printpro_voicemorph_SoundTouchJNI_setPitchSemiTones(JNIEnv* env, jclass clazz, jlong handle, jfloat pitch);

// Tempo ayarla (1.0 = normal)
JNIEXPORT void JNICALL
Java_com_mxw01_printpro_voicemorph_SoundTouchJNI_setTempo(JNIEnv* env, jclass clazz, jlong handle, jfloat tempo);

// Rate ayarla (1.0 = normal)
JNIEXPORT void JNICALL
Java_com_mxw01_printpro_voicemorph_SoundTouchJNI_setRate(JNIEnv* env, jclass clazz, jlong handle, jfloat rate);

// Audio samples ekle
JNIEXPORT void JNICALL
Java_com_mxw01_printpro_voicemorph_SoundTouchJNI_putSamples(JNIEnv* env, jclass clazz, jlong handle, jfloatArray samples, jint numSamples);

// İşlenmiş audio samples al
JNIEXPORT jint JNICALL
Java_com_mxw01_printpro_voicemorph_SoundTouchJNI_receiveSamples(JNIEnv* env, jclass clazz, jlong handle, jfloatArray output, jint maxSamples);

// Bekleyen sample sayısı
JNIEXPORT jint JNICALL
Java_com_mxw01_printpro_voicemorph_SoundTouchJNI_numSamples(JNIEnv* env, jclass clazz, jlong handle);

// Temizle
JNIEXPORT void JNICALL
Java_com_mxw01_printpro_voicemorph_SoundTouchJNI_clear(JNIEnv* env, jclass clazz, jlong handle);

// Yok et
JNIEXPORT void JNICALL
Java_com_mxw01_printpro_voicemorph_SoundTouchJNI_destroy(JNIEnv* env, jclass clazz, jlong handle);

} // extern "C"

#endif // SOUNDTOUCH_WRAPPER_H
