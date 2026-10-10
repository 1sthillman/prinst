// ============================================================
// StftPitchShiftWrapper.cpp
// PROFESYONEL KALİTE - stftPitchShift kütüphanesi
// Formant preservation, düşük latency, kesinti YOK
// ============================================================

#include <jni.h>
#include <android/log.h>
#include <StftPitchShift/StftPitchShiftCore.h>
#include <memory>
#include <vector>
#include <cmath>

#define LOG_TAG "StftPitchShift"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

using namespace stftpitchshift;

// ============================================================
// Wrapper class - gerçek zamanlı streaming için optimize
// ============================================================
class RealtimePitchShifter {
private:
    std::unique_ptr<StftPitchShiftCore> core;
    int sampleRate;
    int frameSize;
    int hopSize;
    
    float pitchFactor;
    float formantFactor;
    bool formantPreservation;
    
    std::vector<float> inputBuffer;
    std::vector<float> outputBuffer;
    std::vector<std::complex<double>> dftFrame;
    
    int inputPos;
    int outputPos;
    int outputAvailable;

public:
    RealtimePitchShifter(int sr, int fsize, int hsize) 
        : sampleRate(sr), frameSize(fsize), hopSize(hsize),
          pitchFactor(1.0f), formantFactor(1.0f), formantPreservation(true),
          inputPos(0), outputPos(0), outputAvailable(0)
    {
        // StftPitchShiftCore oluştur
        core = std::make_unique<StftPitchShiftCore>(frameSize, hopSize, sampleRate);
        
        // Buffer'ları hazırla
        inputBuffer.resize(frameSize * 4, 0.0f);
        outputBuffer.resize(frameSize * 4, 0.0f);
        dftFrame.resize(frameSize, std::complex<double>(0, 0));
        
        LOGI("✅ RealtimePitchShifter created (SR:%d, Frame:%d, Hop:%d)", 
             sampleRate, frameSize, hopSize);
    }
    
    void setPitch(float semitones) {
        // Semitone'u faktöre çevir: 2^(semitones/12)
        pitchFactor = std::pow(2.0f, semitones / 12.0f);
        LOGI("🎵 Pitch set to %.2f semitones (factor: %.3f)", semitones, pitchFactor);
    }
    
    void setFormant(float semitones) {
        formantFactor = std::pow(2.0f, semitones / 12.0f);
        LOGI("🎵 Formant set to %.2f semitones (factor: %.3f)", semitones, formantFactor);
    }
    
    void setFormantPreservation(bool enable) {
        formantPreservation = enable;
        LOGI("🎵 Formant preservation: %s", enable ? "ON" : "OFF");
    }
    
    // Gerçek zamanlı işleme - streaming mode
    int process(const float* input, int inputSize, float* output, int maxOutput) {
        if (!input || !output || inputSize <= 0 || maxOutput <= 0) {
            return 0;
        }
        
        int totalOutput = 0;
        
        // Input sample'ları buffer'a ekle
        for (int i = 0; i < inputSize; i++) {
            inputBuffer[inputPos++] = input[i];
            
            // Hop size'a ulaştık mı?
            if (inputPos >= hopSize) {
                // STFT frame işle
                processFrame();
                inputPos = 0;
            }
        }
        
        // Mevcut output'u kopyala
        int toCopy = std::min(outputAvailable, maxOutput);
        if (toCopy > 0) {
            std::copy(outputBuffer.begin() + outputPos, 
                     outputBuffer.begin() + outputPos + toCopy,
                     output);
            outputPos += toCopy;
            outputAvailable -= toCopy;
            totalOutput = toCopy;
            
            // Buffer tükendiyse sıfırla
            if (outputAvailable == 0) {
                outputPos = 0;
            }
        }
        
        return totalOutput;
    }
    
    int getAvailableOutput() const {
        return outputAvailable;
    }
    
    void flush() {
        // Son kalan sample'ları işle
        if (inputPos > 0) {
            // Kalan input'u sıfırlarla doldur
            std::fill(inputBuffer.begin() + inputPos, 
                     inputBuffer.begin() + hopSize, 0.0f);
            processFrame();
            inputPos = 0;
        }
        LOGI("🎵 Flushed");
    }
    
    void reset() {
        inputPos = 0;
        outputPos = 0;
        outputAvailable = 0;
        std::fill(inputBuffer.begin(), inputBuffer.end(), 0.0f);
        std::fill(outputBuffer.begin(), outputBuffer.end(), 0.0f);
        LOGI("🎵 Reset");
    }

private:
    void processFrame() {
        // Input frame'i DFT'ye çevir
        for (int i = 0; i < frameSize; i++) {
            dftFrame[i] = std::complex<double>(inputBuffer[i], 0.0);
        }
        
        // Encode (time → frequency domain)
        core->encode(dftFrame);
        
        // Pitch shift uygula
        if (std::abs(pitchFactor - 1.0f) > 0.001f) {
            std::vector<double> factors = {pitchFactor};
            
            if (formantPreservation) {
                // Formant preservation ile pitch shift
                double quefrency = 0.001; // 1ms - ses karakterini korur
                core->shiftpitch(dftFrame, factors, quefrency, formantFactor);
            } else {
                // Sadece pitch shift
                core->shiftpitch(dftFrame, factors);
            }
        }
        
        // Decode (frequency → time domain)
        core->decode(dftFrame);
        
        // DFT'den output buffer'a kopyala
        for (int i = 0; i < hopSize && i < frameSize; i++) {
            outputBuffer[outputAvailable++] = static_cast<float>(dftFrame[i].real());
        }
    }
};

// ============================================================
// JNI Interface
// ============================================================
extern "C" {

JNIEXPORT jlong JNICALL
Java_com_mxw01_printpro_voicemorph_StftPitchShiftJNI_create(
    JNIEnv* env, jclass clazz, jint sampleRate, jint frameSize, jint hopSize)
{
    try {
        auto* shifter = new RealtimePitchShifter(sampleRate, frameSize, hopSize);
        return reinterpret_cast<jlong>(shifter);
    } catch (const std::exception& e) {
        LOGE("❌ Failed to create: %s", e.what());
        return 0;
    }
}

JNIEXPORT void JNICALL
Java_com_mxw01_printpro_voicemorph_StftPitchShiftJNI_destroy(
    JNIEnv* env, jclass clazz, jlong handle)
{
    if (handle != 0) {
        auto* shifter = reinterpret_cast<RealtimePitchShifter*>(handle);
        delete shifter;
        LOGI("✅ Destroyed");
    }
}

JNIEXPORT void JNICALL
Java_com_mxw01_printpro_voicemorph_StftPitchShiftJNI_setPitchSemitones(
    JNIEnv* env, jclass clazz, jlong handle, jfloat semitones)
{
    if (handle != 0) {
        auto* shifter = reinterpret_cast<RealtimePitchShifter*>(handle);
        shifter->setPitch(semitones);
    }
}

JNIEXPORT void JNICALL
Java_com_mxw01_printpro_voicemorph_StftPitchShiftJNI_setFormantSemitones(
    JNIEnv* env, jclass clazz, jlong handle, jfloat semitones)
{
    if (handle != 0) {
        auto* shifter = reinterpret_cast<RealtimePitchShifter*>(handle);
        shifter->setFormant(semitones);
    }
}

JNIEXPORT void JNICALL
Java_com_mxw01_printpro_voicemorph_StftPitchShiftJNI_setFormantPreservation(
    JNIEnv* env, jclass clazz, jlong handle, jboolean enable)
{
    if (handle != 0) {
        auto* shifter = reinterpret_cast<RealtimePitchShifter*>(handle);
        shifter->setFormantPreservation(enable);
    }
}

JNIEXPORT jint JNICALL
Java_com_mxw01_printpro_voicemorph_StftPitchShiftJNI_process(
    JNIEnv* env, jclass clazz, jlong handle, 
    jfloatArray input, jint inputSize,
    jfloatArray output, jint maxOutput)
{
    if (handle == 0) return 0;
    
    auto* shifter = reinterpret_cast<RealtimePitchShifter*>(handle);
    
    jfloat* inputData = env->GetFloatArrayElements(input, nullptr);
    jfloat* outputData = env->GetFloatArrayElements(output, nullptr);
    
    if (!inputData || !outputData) {
        if (inputData) env->ReleaseFloatArrayElements(input, inputData, JNI_ABORT);
        if (outputData) env->ReleaseFloatArrayElements(output, outputData, JNI_ABORT);
        return 0;
    }
    
    int processed = shifter->process(inputData, inputSize, outputData, maxOutput);
    
    env->ReleaseFloatArrayElements(input, inputData, JNI_ABORT);
    env->ReleaseFloatArrayElements(output, outputData, 0);
    
    return processed;
}

JNIEXPORT jint JNICALL
Java_com_mxw01_printpro_voicemorph_StftPitchShiftJNI_getAvailableOutput(
    JNIEnv* env, jclass clazz, jlong handle)
{
    if (handle == 0) return 0;
    auto* shifter = reinterpret_cast<RealtimePitchShifter*>(handle);
    return shifter->getAvailableOutput();
}

JNIEXPORT void JNICALL
Java_com_mxw01_printpro_voicemorph_StftPitchShiftJNI_flush(
    JNIEnv* env, jclass clazz, jlong handle)
{
    if (handle != 0) {
        auto* shifter = reinterpret_cast<RealtimePitchShifter*>(handle);
        shifter->flush();
    }
}

JNIEXPORT void JNICALL
Java_com_mxw01_printpro_voicemorph_StftPitchShiftJNI_reset(
    JNIEnv* env, jclass clazz, jlong handle)
{
    if (handle != 0) {
        auto* shifter = reinterpret_cast<RealtimePitchShifter*>(handle);
        shifter->reset();
    }
}

} // extern "C"
