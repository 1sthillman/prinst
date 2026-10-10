package com.mxw01.printpro.voicemorph

object SoundTouchJNI {
    init {
        System.loadLibrary("voicemorph_engine")
    }

    /**
     * Yeni SoundTouch instance oluştur
     * @param sampleRate Örnekleme hızı (Hz)
     * @return Native handle
     */
    external fun create(sampleRate: Int): Long

    /**
     * Pitch ayarla (semitone cinsinden)
     * @param handle Native handle
     * @param pitch Semitone (-12 ile +12 arası önerilir)
     */
    external fun setPitchSemiTones(handle: Long, pitch: Float)

    /**
     * Tempo ayarla
     * @param handle Native handle
     * @param tempo Tempo oranı (1.0 = normal)
     */
    external fun setTempo(handle: Long, tempo: Float)

    /**
     * Rate ayarla
     * @param handle Native handle
     * @param rate Rate oranı (1.0 = normal)
     */
    external fun setRate(handle: Long, rate: Float)

    /**
     * Audio samples ekle
     * @param handle Native handle
     * @param samples Float array (mono)
     * @param numSamples Sample sayısı
     */
    external fun putSamples(handle: Long, samples: FloatArray, numSamples: Int)

    /**
     * İşlenmiş audio samples al
     * @param handle Native handle
     * @param output Çıkış buffer'ı
     * @param maxSamples Maksimum sample sayısı
     * @return Alınan sample sayısı
     */
    external fun receiveSamples(handle: Long, output: FloatArray, maxSamples: Int): Int

    /**
     * Bekleyen sample sayısı
     * @param handle Native handle
     * @return Bekleyen sample sayısı
     */
    external fun numSamples(handle: Long): Int

    /**
     * Buffer'ları temizle
     * @param handle Native handle
     */
    external fun clear(handle: Long)

    /**
     * Buffer'daki tüm sample'ları flush et (çıkışa zorla)
     * @param handle Native handle
     */
    external fun flush(handle: Long)

    /**
     * Instance'ı yok et
     * @param handle Native handle
     */
    external fun destroy(handle: Long)
}
