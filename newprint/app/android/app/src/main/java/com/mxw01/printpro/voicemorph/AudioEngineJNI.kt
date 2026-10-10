// ============================================================
// AudioEngineJNI.kt  —  güncellenmiş (pushAudio eklendi)
// ============================================================
package com.mxw01.printpro.voicemorph

object AudioEngineJNI {
    init { System.loadLibrary("voicemorph_engine") }

    external fun create(): Boolean
    external fun start(): Boolean
    external fun stop()
    external fun destroy()
    external fun setActive(active: Boolean)
    external fun setParam(key: String, value: Float)
    external fun getInputLevel(): Float
    external fun getOutputLevel(): Float

    // TarsosDSP → C++ audio bridge
    // TarsosDSP işlenmiş sesi buraya gönderir
    external fun pushAudio(audio: FloatArray, len: Int, gain: Float)
}
