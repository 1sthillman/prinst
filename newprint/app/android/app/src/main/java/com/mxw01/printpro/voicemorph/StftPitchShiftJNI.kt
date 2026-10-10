// ============================================================
// StftPitchShiftJNI.kt
// JNI bridge for stftPitchShift library
// PROFESYONEL KALİTE - Formant preservation, düşük latency
// ============================================================
package com.mxw01.printpro.voicemorph

object StftPitchShiftJNI {
    
    init {
        System.loadLibrary("voicemorph")
    }
    
    /**
     * Create pitch shifter instance
     * @param sampleRate Sample rate (e.g. 48000)
     * @param frameSize STFT frame size (e.g. 2048)
     * @param hopSize STFT hop size (e.g. 512)
     * @return Handle to native instance
     */
    external fun create(sampleRate: Int, frameSize: Int, hopSize: Int): Long
    
    /**
     * Destroy pitch shifter instance
     */
    external fun destroy(handle: Long)
    
    /**
     * Set pitch shift in semitones
     * @param semitones Pitch shift (-12 to +12 recommended)
     */
    external fun setPitchSemitones(handle: Long, semitones: Float)
    
    /**
     * Set formant shift in semitones
     * @param semitones Formant shift (-12 to +12 recommended)
     */
    external fun setFormantSemitones(handle: Long, semitones: Float)
    
    /**
     * Enable/disable formant preservation
     * @param enable true to preserve voice character
     */
    external fun setFormantPreservation(handle: Long, enable: Boolean)
    
    /**
     * Process audio samples
     * @param input Input samples
     * @param inputSize Number of input samples
     * @param output Output buffer
     * @param maxOutput Maximum output samples
     * @return Number of output samples produced
     */
    external fun process(
        handle: Long,
        input: FloatArray,
        inputSize: Int,
        output: FloatArray,
        maxOutput: Int
    ): Int
    
    /**
     * Get number of available output samples
     */
    external fun getAvailableOutput(handle: Long): Int
    
    /**
     * Flush remaining samples
     */
    external fun flush(handle: Long)
    
    /**
     * Reset internal state
     */
    external fun reset(handle: Long)
}
