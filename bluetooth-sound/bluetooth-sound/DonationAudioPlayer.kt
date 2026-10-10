package com.mxw01.stpage.bluetooth

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException

private const val TAG = "DonationAudioPlayer"

/**
 * Sesli bağışları Bluetooth hoparlörden çalan player.
 *
 * ┌─────────────────────────────────────────────────────────────┐
 * │  NASIL ÇALIŞIR:                                             │
 * │                                                             │
 * │  MediaPlayer.setPreferredDevice(btAudioDeviceInfo)          │
 * │      → SADECE bu MediaPlayer instance'ı BT'ye gider        │
 * │      → Sistem routing değişmez                              │
 * │      → Diğer uygulamalar etkilenmez                         │
 * │                                                             │
 * │  API 28+ (Android 9+) gerektirir.                          │
 * └─────────────────────────────────────────────────────────────┘
 *
 * Desteklenen ses formatları: MP3, WAV, OGG, AAC, FLAC, M4A
 * (MediaPlayer'ın desteklediği her format çalışır)
 */
class DonationAudioPlayer(private val context: Context) {

    // ──────────────────────────────────────────────────────────────────────────
    // State
    // ──────────────────────────────────────────────────────────────────────────

    sealed class PlayerState {
        object Idle : PlayerState()
        data class Preparing(val uri: Uri) : PlayerState()
        data class Playing(val uri: Uri, val btDevice: String?) : PlayerState()
        object Completed : PlayerState()
        data class Error(val message: String) : PlayerState()
    }

    private val _playerState = MutableStateFlow<PlayerState>(PlayerState.Idle)
    val playerState: StateFlow<PlayerState> = _playerState.asStateFlow()

    private val _isBtRouting = MutableStateFlow(false)
    /** true ise ses BT hoparlörden çıkıyor, false ise telefon hoparlörden */
    val isBtRouting: StateFlow<Boolean> = _isBtRouting.asStateFlow()

    // ──────────────────────────────────────────────────────────────────────────
    // Internal
    // ──────────────────────────────────────────────────────────────────────────

    private var mediaPlayer: MediaPlayer? = null
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    /** Hedef BT cihazı — BluetoothSpeakerManager tarafından set edilir */
    private var targetBtDevice: AudioDeviceInfo? = null

    private var audioFocusRequest: AudioFocusRequest? = null

    // ──────────────────────────────────────────────────────────────────────────
    // Public API
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * Hedef BT cihazını ayarla.
     * BluetoothSpeakerManager.targetAudioDevice'i observe ederek çağırılmalı.
     */
    fun setBluetoothTarget(deviceInfo: AudioDeviceInfo?) {
        targetBtDevice = deviceInfo
        _isBtRouting.value = deviceInfo != null
        Log.d(TAG, "BT target set: ${deviceInfo?.productName ?: "null (fallback to default)"}")
    }

    /**
     * Ses dosyasını çal.
     *
     * @param uri  Dosya URI'si (assets, file://, content://, https:// hepsi çalışır)
     * @param forceBt true ise BT cihaz yoksa çalmayı durdur, false ise fallback ile çalar
     */
    fun play(uri: Uri, forceBt: Boolean = false) {
        // BT hedef yoksa ve forceBt aktifse çalma
        if (forceBt && targetBtDevice == null) {
            Log.w(TAG, "BT device not available and forceBt=true, skipping playback")
            _playerState.value = PlayerState.Error("Bluetooth hoparlör bağlı değil")
            return
        }

        releaseMediaPlayer()

        // Audio focus iste
        val focusGranted = requestAudioFocus()
        if (!focusGranted) {
            Log.w(TAG, "Audio focus denied, playing anyway")
            // Reddedilse bile çalmaya devam et (bağış sesi önemli)
        }

        _playerState.value = PlayerState.Preparing(uri)

        try {
            mediaPlayer = MediaPlayer().apply {

                // Audio attributes — USAGE_MEDIA ile A2DP routing çalışır
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )

                // ★ KRİTİK: Sadece bu instance'ı BT'ye yönlendir ★
                //   API 28+ gerektirir, zaten minSdk 28 varsayıldı
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    targetBtDevice?.let { device ->
                        val success = setPreferredDevice(device)
                        Log.d(TAG, "setPreferredDevice result: $success for ${device.productName}")
                        _isBtRouting.value = success
                    } ?: run {
                        // BT yok, sistem default'u kullan
                        _isBtRouting.value = false
                        Log.d(TAG, "No BT target, using system default output")
                    }
                }

                // Veri kaynağını ayarla
                setDataSource(context, uri)

                // Async hazırlık — UI'ı bloklamaz
                setOnPreparedListener { mp ->
                    Log.d(TAG, "MediaPlayer prepared, starting playback")
                    mp.start()
                    val btName = if (_isBtRouting.value) {
                        targetBtDevice?.productName?.toString()
                    } else null
                    _playerState.value = PlayerState.Playing(uri, btName)
                }

                setOnCompletionListener {
                    Log.d(TAG, "Playback completed")
                    _playerState.value = PlayerState.Completed
                    releaseAudioFocus()
                    // MediaPlayer'ı serbest bırak ama bağlantıyı koru
                    releaseMediaPlayer()
                }

                setOnErrorListener { _, what, extra ->
                    Log.e(TAG, "MediaPlayer error: what=$what extra=$extra")
                    _playerState.value = PlayerState.Error("Oynatma hatası (what=$what)")
                    releaseAudioFocus()
                    releaseMediaPlayer()
                    true
                }

                prepareAsync()
            }
        } catch (e: IOException) {
            Log.e(TAG, "Failed to set data source: ${e.message}")
            _playerState.value = PlayerState.Error("Dosya yüklenemedi: ${e.message}")
            releaseAudioFocus()
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, "Invalid URI: ${e.message}")
            _playerState.value = PlayerState.Error("Geçersiz dosya yolu")
            releaseAudioFocus()
        }
    }

    /**
     * Asset klasöründen ses çal (örn: "donation_alert.mp3")
     */
    fun playFromAssets(assetFileName: String, forceBt: Boolean = false) {
        val uri = Uri.parse("file:///android_asset/$assetFileName")
        // Not: Assets için afd (AssetFileDescriptor) kullanmak daha güvenilir
        playFromAssetsInternal(assetFileName, forceBt)
    }

    /**
     * URL'den ses çal (Firebase Storage, CDN, vb.)
     */
    fun playFromUrl(url: String, forceBt: Boolean = false) {
        play(Uri.parse(url), forceBt)
    }

    fun stop() {
        mediaPlayer?.stop()
        _playerState.value = PlayerState.Idle
        releaseAudioFocus()
        releaseMediaPlayer()
    }

    fun isPlaying(): Boolean = mediaPlayer?.isPlaying == true

    fun release() {
        stop()
        targetBtDevice = null
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Internal helpers
    // ──────────────────────────────────────────────────────────────────────────

    private fun playFromAssetsInternal(assetFileName: String, forceBt: Boolean) {
        if (forceBt && targetBtDevice == null) {
            _playerState.value = PlayerState.Error("Bluetooth hoparlör bağlı değil")
            return
        }

        releaseMediaPlayer()
        requestAudioFocus()

        try {
            val afd = context.assets.openFd(assetFileName)

            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    targetBtDevice?.let { device ->
                        val success = setPreferredDevice(device)
                        _isBtRouting.value = success
                    } ?: run { _isBtRouting.value = false }
                }

                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()

                setOnPreparedListener { mp ->
                    mp.start()
                    _playerState.value = PlayerState.Playing(
                        Uri.parse("asset:///$assetFileName"),
                        targetBtDevice?.productName?.toString()
                    )
                }

                setOnCompletionListener {
                    _playerState.value = PlayerState.Completed
                    releaseAudioFocus()
                    releaseMediaPlayer()
                }

                setOnErrorListener { _, what, extra ->
                    _playerState.value = PlayerState.Error("Hata: what=$what")
                    releaseAudioFocus()
                    releaseMediaPlayer()
                    true
                }

                prepareAsync()
            }
        } catch (e: IOException) {
            _playerState.value = PlayerState.Error("Asset bulunamadı: $assetFileName")
            releaseAudioFocus()
        }
    }

    @Suppress("DEPRECATION")
    private fun requestAudioFocus(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                .setOnAudioFocusChangeListener { /* ignore */ }
                .build()
            audioFocusRequest = request
            audioManager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            audioManager.requestAudioFocus(
                null,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    @Suppress("DEPRECATION")
    private fun releaseAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
            audioFocusRequest = null
        } else {
            audioManager.abandonAudioFocus(null)
        }
    }

    private fun releaseMediaPlayer() {
        try {
            mediaPlayer?.apply {
                if (isPlaying) stop()
                reset()
                release()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error releasing MediaPlayer: ${e.message}")
        }
        mediaPlayer = null
    }
}
