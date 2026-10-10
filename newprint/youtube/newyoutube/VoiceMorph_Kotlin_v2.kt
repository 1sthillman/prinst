// ============================================================
// AudioEngineJNI.kt  —  güncellenmiş (pushAudio eklendi)
// ============================================================
package com.yourapp.voicechanger.engine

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

// ============================================================
// PitchShiftProcessor.kt  —  TarsosDSP + C++ köprüsü
// TarsosDSP mikrofonu okur, pitch shift uygular,
// sonra işlenmiş sesi AudioEngineJNI.pushAudio() ile C++'a gönderir
// ============================================================
package com.yourapp.voicechanger.engine

import android.util.Log
import be.tarsos.dsp.AudioDispatcher
import be.tarsos.dsp.AudioEvent
import be.tarsos.dsp.AudioProcessor
import be.tarsos.dsp.WaveformSimilarityBasedOverlapAdd
import be.tarsos.dsp.WaveformSimilarityBasedOverlapAdd.Parameters
import be.tarsos.dsp.resample.RateTransposer
import be.tarsos.dsp.io.android.AudioDispatcherFactory
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

class PitchShiftProcessor(private val sampleRate: Int = 48000) {

    companion object {
        const val TAG         = "PitchShiftProcessor"
        const val BUFFER_SIZE = 2048
        const val OVERLAP     = 0
    }

    private var dispatcher: AudioDispatcher? = null
    private var wsola: WaveformSimilarityBasedOverlapAdd? = null
    private var transposer: RateTransposer? = null
    private var dspThread: Thread? = null

    private val running = AtomicBoolean(false)

    // Mevcut pitch scale (1.0 = değişmez)
    @Volatile private var pitchScale   = 1.0f
    @Volatile private var formantScale = 1.0f
    @Volatile private var inputGain    = 1.0f

    // ── API ───────────────────────────────────────────────────

    fun setPitchSemitones(st: Float) {
        pitchScale = semitoneToScale(st)
        wsola?.setParameters(buildParams())
        transposer?.setFactor((1.0 / pitchScale).toDouble())
    }

    fun setFormantSemitones(st: Float) {
        formantScale = semitoneToScale(st)
        // Formant için pitch'in tersine yönde bir transposser gerekli
        // Net etki: formant kayar ama pitch sabit kalır
    }

    fun setInputGain(g: Float) { inputGain = g }

    fun start(): Boolean {
        if (running.get()) return true
        return try {
            dispatcher = AudioDispatcherFactory.fromDefaultMicrophone(
                sampleRate, BUFFER_SIZE, OVERLAP
            )

            // WSOLA — pitch shift
            val params = buildParams()
            wsola = WaveformSimilarityBasedOverlapAdd(params)

            // RateTransposer — pitch shift sonrası sample rate düzeltme
            transposer = RateTransposer((1.0 / pitchScale).toDouble())

            // DSP zinciri: WSOLA → RateTransposer → C++ push
            dispatcher?.addAudioProcessor(wsola)
            dispatcher?.addAudioProcessor(transposer)
            dispatcher?.addAudioProcessor(buildPushProcessor())

            dspThread = Thread(dispatcher, "TarsosDSP").also {
                it.isDaemon = true
                it.priority = Thread.MAX_PRIORITY
                it.start()
            }

            running.set(true)
            Log.i(TAG, "TarsosDSP started | pitchScale=$pitchScale")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Start failed: ${e.message}")
            false
        }
    }

    fun stop() {
        running.set(false)
        dispatcher?.stop()
        dispatcher = null
        wsola = null
        transposer = null
        dspThread = null
        Log.i(TAG, "TarsosDSP stopped")
    }

    // ── Helpers ───────────────────────────────────────────────

    private fun semitoneToScale(st: Float): Float =
        Math.pow(2.0, st.toDouble() / 12.0).toFloat()

    private fun buildParams(): Parameters =
        Parameters.speechDefaults(pitchScale.toDouble(), sampleRate.toDouble())

    /**
     * TarsosDSP AudioProcessor: işlenmiş sesi C++'a gönderir.
     * Bu processor zincirin son halkası.
     */
    private fun buildPushProcessor(): AudioProcessor = object : AudioProcessor {
        override fun process(audioEvent: AudioEvent): Boolean {
            val floatBuffer = audioEvent.floatBuffer
            // C++ engine'e gönder
            AudioEngineJNI.pushAudio(
                floatBuffer,
                floatBuffer.size,
                inputGain
            )
            // TarsosDSP'nin kendi output'unu sustur
            // (C++ engine hoparlörü yönetiyor)
            audioEvent.floatBuffer.fill(0f)
            return true
        }
        override fun processingFinished() {
            Log.i(TAG, "TarsosDSP processing finished")
        }
    }
}

// ============================================================
// VoiceChangerPackage.kt  —  React Native package kaydı
// ============================================================
package com.yourapp.voicechanger.bridge

import com.facebook.react.ReactPackage
import com.facebook.react.bridge.NativeModule
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.uimanager.ViewManager

class VoiceChangerPackage : ReactPackage {
    override fun createNativeModules(
        reactContext: ReactApplicationContext
    ): List<NativeModule> = listOf(VoiceChangerModule(reactContext))

    override fun createViewManagers(
        reactContext: ReactApplicationContext
    ): List<ViewManager<*, *>> = emptyList()
}

// ============================================================
// MainApplication.kt  —  Package kaydı (mevcut dosyaya ekle)
// ============================================================
// Mevcut MainApplication.kt dosyanızdaki getPackages() metoduna
// aşağıdaki satırı ekleyin:
//
// override fun getPackages(): List<ReactPackage> =
//     PackageList(this).packages.apply {
//         add(VoiceChangerPackage())   // ← BU SATIRI EKLE
//     }

// ============================================================
// useVoiceChanger.ts  —  React Native hook (tam, güncel)
// ============================================================
/*
import {
  useState, useEffect, useCallback, useRef
} from 'react'
import {
  NativeModules, NativeEventEmitter,
  PermissionsAndroid, Platform, AppState
} from 'react-native'

const { VoiceChangerModule } = NativeModules
const emitter = new NativeEventEmitter(VoiceChangerModule)

export interface VCState {
  isActive:      boolean
  isLoading:     boolean
  effectId:      string | null
  inputLevel:    number    // 0..1
  outputLevel:   number    // 0..1
  hasPermission: boolean
  error:         string | null
}

const initialState: VCState = {
  isActive:      false,
  isLoading:     false,
  effectId:      null,
  inputLevel:    0,
  outputLevel:   0,
  hasPermission: false,
  error:         null,
}

export function useVoiceChanger() {
  const [state, setState] = useState<VCState>(initialState)

  // ── İzin ─────────────────────────────────────────────────
  const requestPermission = useCallback(async (): Promise<boolean> => {
    if (Platform.OS !== 'android') return true
    const result = await PermissionsAndroid.request(
      PermissionsAndroid.PERMISSIONS.RECORD_AUDIO,
      {
        title:           'Mikrofon Gerekli',
        message:         'VoiceMorph sesinizi dönüştürmek için mikrofona erişmeli.',
        buttonPositive:  'İzin Ver',
        buttonNegative:  'Reddet',
      }
    )
    const granted = result === PermissionsAndroid.RESULTS.GRANTED
    setState(s => ({ ...s, hasPermission: granted }))
    return granted
  }, [])

  // ── Level broadcast dinle ────────────────────────────────
  useEffect(() => {
    const sub = emitter.addListener(
      'AudioLevels',
      (data: { input: number; output: number }) => {
        setState(s => ({ ...s, inputLevel: data.input, outputLevel: data.output }))
      }
    )
    requestPermission()
    return () => sub.remove()
  }, [])

  // ── Başlat ───────────────────────────────────────────────
  const start = useCallback(async () => {
    if (state.isActive || state.isLoading) return
    const ok = state.hasPermission || await requestPermission()
    if (!ok) { setState(s => ({ ...s, error: 'Mikrofon izni reddedildi' })); return }
    setState(s => ({ ...s, isLoading: true, error: null }))
    try {
      await VoiceChangerModule.startProcessing()
      setState(s => ({ ...s, isActive: true, isLoading: false }))
    } catch (e: any) {
      setState(s => ({ ...s, isLoading: false, error: e.message }))
    }
  }, [state.isActive, state.isLoading, state.hasPermission])

  // ── Durdur ────────────────────────────────────────────────
  const stop = useCallback(async () => {
    if (!state.isActive) return
    try {
      await VoiceChangerModule.stopProcessing()
      setState(s => ({ ...s, isActive: false, inputLevel: 0, outputLevel: 0 }))
    } catch (e: any) {
      setState(s => ({ ...s, error: e.message }))
    }
  }, [state.isActive])

  // ── Efekt seç ─────────────────────────────────────────────
  const selectEffect = useCallback(async (effectId: string) => {
    setState(s => ({ ...s, effectId }))
    try {
      await VoiceChangerModule.setEffect(effectId)
    } catch (e: any) {
      setState(s => ({ ...s, error: e.message }))
    }
  }, [])

  // ── Parametre güncelle ────────────────────────────────────
  const updateParam = useCallback(async (key: string, value: number) => {
    try {
      await VoiceChangerModule.updateParam(key, value)
    } catch (e: any) {
      setState(s => ({ ...s, error: e.message }))
    }
  }, [])

  const setVolume     = useCallback((v: number) => updateParam('volume', v),     [])
  const setInputGain  = useCallback((v: number) => updateParam('inputGain', v),  [])
  const setNoiseGate  = useCallback((v: number) => updateParam('noiseGate', v),  [])

  return {
    ...state,
    start, stop, selectEffect,
    updateParam, setVolume, setInputGain, setNoiseGate,
    requestPermission,
  }
}
*/
