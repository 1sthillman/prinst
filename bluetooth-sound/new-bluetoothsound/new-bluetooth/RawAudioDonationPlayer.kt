package com.mxw01.stpage.bluetooth.raw

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.util.Log
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

private const val TAG = "RawAudioDonationPlayer"

/**
 * High-level API — mevcut donation sisteminize entegre edin.
 *
 * ════════════════════════════════════════════════════════════
 * NEDEN BU YAKLAŞIM?
 * ════════════════════════════════════════════════════════════
 *
 * Önceki BluetoothSpeakerManager yaklaşımında sorun şuydu:
 *   A2DP profili bağlandığında → Android AudioPolicyService
 *   tüm STREAM_MUSIC'i BT'ye yönlendiriyor.
 *   Yani YouTube, Spotify, oyunlar da BT'den çalıyor. ❌
 *
 * Bu yaklaşımda:
 *   Sistem A2DP profili HİÇ KULLANILMAZ.
 *   BluetoothSocket → L2CAP → AVDTP → SBC → RTP pipeline.
 *   Sistem routing değişmez → diğer uygulamalar telefon hoparlöründe. ✅
 *   Sadece bizim sesimiz BT hoparlörden çıkar. ✅
 *
 * ════════════════════════════════════════════════════════════
 * KULLANIM
 * ════════════════════════════════════════════════════════════
 *
 *   // 1. Application veya Service'de oluştur
 *   val player = RawAudioDonationPlayer(context)
 *
 *   // 2. BT hoparlöre bağlan (bir kez yeterli)
 *   player.connectToDevice(device)
 *
 *   // 3. Firebase'den donation gelince çal
 *   player.playDonation("https://storage.googleapis.com/.../sound.mp3")
 *
 *   // 4. Uygulama kapanırken temizle
 *   player.release()
 */
class RawAudioDonationPlayer(private val context: Context) {

    // ──────────────────────────────────────────────────────────────────────────
    // State
    // ──────────────────────────────────────────────────────────────────────────

    data class PlayerUiState(
        val connectionStatus: ConnectionStatus = ConnectionStatus.Disconnected,
        val isPlaying: Boolean = false,
        val lastError: String? = null,
        val connectedDeviceName: String? = null
    )

    sealed class ConnectionStatus {
        object Disconnected : ConnectionStatus()
        object Connecting : ConnectionStatus()
        data class Connected(val deviceName: String) : ConnectionStatus()
        data class Error(val message: String) : ConnectionStatus()
    }

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    // ──────────────────────────────────────────────────────────────────────────
    // Internal
    // ──────────────────────────────────────────────────────────────────────────

    private val stream = BluetoothRawAudioStream(context)
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    // Donation queue — aynı anda birden fazla gelirse sıraya al
    private val donationQueue = ArrayDeque<String>()
    private var isProcessingQueue = false

    init {
        // Stream state'ini UI state'e map et
        scope.launch {
            stream.state.collect { streamState ->
                _uiState.update { ui ->
                    when (streamState) {
                        is BluetoothRawAudioStream.StreamState.Idle ->
                            ui.copy(connectionStatus = ConnectionStatus.Disconnected, isPlaying = false)
                        is BluetoothRawAudioStream.StreamState.Connecting ->
                            ui.copy(connectionStatus = ConnectionStatus.Connecting)
                        is BluetoothRawAudioStream.StreamState.Connected ->
                            ui.copy(
                                connectionStatus = ConnectionStatus.Connected(streamState.deviceName),
                                connectedDeviceName = streamState.deviceName,
                                isPlaying = false
                            )
                        is BluetoothRawAudioStream.StreamState.Playing ->
                            ui.copy(isPlaying = true)
                        is BluetoothRawAudioStream.StreamState.Completed ->
                            ui.copy(isPlaying = false)
                        is BluetoothRawAudioStream.StreamState.Error ->
                            ui.copy(
                                isPlaying = false,
                                lastError = streamState.message,
                                connectionStatus = ConnectionStatus.Error(streamState.message)
                            )
                    }
                }
            }
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Public API
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * BT hoparlöre bağlan.
     * Bu işlem asenkrondur — bağlantı durumunu [uiState] üzerinden takip et.
     */
    fun connectToDevice(device: BluetoothDevice) {
        scope.launch {
            try {
                stream.connect(device)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to connect: ${e.message}", e)
            }
        }
    }

    /**
     * MAC adresine göre bağlan (eşleşmiş cihazlar arasından bulur).
     */
    @SuppressLint("MissingPermission")
    fun connectToDeviceByMac(macAddress: String) {
        val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)
            ?.adapter ?: return
        val device = adapter.getRemoteDevice(macAddress) ?: return
        connectToDevice(device)
    }

    /**
     * Donation sesi çal.
     *
     * Eğer şu an çalıyorsa sıraya eklenir, mevcut ses bitince çalınır.
     * BT bağlı değilse log'a düşer (silent fail — donation sistemi etkilenmez).
     *
     * @param audioUrl MP3/AAC/OGG URL (Firebase Storage, CDN, vb.)
     */
    fun playDonation(audioUrl: String) {
        if (stream.state.value !is BluetoothRawAudioStream.StreamState.Connected &&
            stream.state.value !is BluetoothRawAudioStream.StreamState.Playing &&
            stream.state.value !is BluetoothRawAudioStream.StreamState.Completed) {
            Log.w(TAG, "BT not connected, donation audio skipped: $audioUrl")
            return
        }

        donationQueue.addLast(audioUrl)
        processQueue()
    }

    fun stopPlayback() {
        stream.cancelPlayback()
        donationQueue.clear()
    }

    fun disconnect() {
        stream.disconnect()
        donationQueue.clear()
    }

    fun release() {
        stream.release()
        scope.cancel()
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Queue Processor
    // ──────────────────────────────────────────────────────────────────────────

    private fun processQueue() {
        if (isProcessingQueue) return
        isProcessingQueue = true

        scope.launch {
            while (donationQueue.isNotEmpty()) {
                val url = donationQueue.removeFirst()
                try {
                    Log.d(TAG, "Playing donation: $url")
                    stream.playUrl(url)
                } catch (e: Exception) {
                    Log.e(TAG, "Error playing $url: ${e.message}")
                }
            }
            isProcessingQueue = false
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Eşleşmiş BT Cihazlarını Listele (UI için)
    // ──────────────────────────────────────────────────────────────────────────

    @SuppressLint("MissingPermission")
    fun getPairedAudioDevices(): List<BluetoothDevice> {
        val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)
            ?.adapter ?: return emptyList()
        if (!adapter.isEnabled) return emptyList()

        return adapter.bondedDevices?.filter { device ->
            device.bluetoothClass?.let { cls ->
                cls.hasService(android.bluetooth.BluetoothClass.Service.AUDIO) ||
                cls.deviceClass == android.bluetooth.BluetoothClass.Device.AUDIO_VIDEO_LOUDSPEAKER ||
                cls.deviceClass == android.bluetooth.BluetoothClass.Device.AUDIO_VIDEO_HEADPHONES ||
                cls.deviceClass == android.bluetooth.BluetoothClass.Device.AUDIO_VIDEO_WEARABLE_HEADSET
            } ?: true
        } ?: emptyList()
    }
}

// ──────────────────────────────────────────────────────────────────────────────
// Firebase Donation Service Entegrasyon Örneği
// ──────────────────────────────────────────────────────────────────────────────

/*

// Mevcut donation listener'ınızda:

class DonationListenerService : Service() {

    private lateinit var donationPlayer: RawAudioDonationPlayer

    override fun onCreate() {
        super.onCreate()
        donationPlayer = RawAudioDonationPlayer(this)

        // Kullanıcının seçtiği hoparlör MAC'ini SharedPreferences'tan oku
        val savedMac = prefs.getString("bt_speaker_mac", null)
        savedMac?.let { donationPlayer.connectToDeviceByMac(it) }
    }

    // Firebase'den donation gelince (mevcut kodunuzda bu çağrı var):
    private fun onDonationReceived(donation: Donation) {
        // Diğer donation işlemleri (yazdırma, ekran gösterimi vb.) — değişmez

        // Ses sadece BT hoparlörden:
        donation.audioUrl?.let { url ->
            donationPlayer.playDonation(url)
        }
    }

    override fun onDestroy() {
        donationPlayer.release()
        super.onDestroy()
    }
}

*/

// ──────────────────────────────────────────────────────────────────────────────
// Hoparlör Seçim UI (Compose — BluetoothSpeakerScreen'e entegre)
// ──────────────────────────────────────────────────────────────────────────────

/*

@Composable
fun RawSpeakerSelectionPanel(player: RawAudioDonationPlayer) {
    val uiState by player.uiState.collectAsState()
    val devices = remember { player.getPairedAudioDevices() }

    Column {
        // Durum
        Text(
            when (val s = uiState.connectionStatus) {
                is RawAudioDonationPlayer.ConnectionStatus.Connected ->
                    "✅ Bağlı: ${s.deviceName}"
                is RawAudioDonationPlayer.ConnectionStatus.Connecting ->
                    "⏳ Bağlanıyor..."
                is RawAudioDonationPlayer.ConnectionStatus.Error ->
                    "❌ ${s.message}"
                else -> "🔌 Bağlı değil"
            }
        )

        // Cihaz listesi
        devices.forEach { device ->
            Row {
                Text(device.name ?: device.address)
                Button(onClick = { player.connectToDevice(device) }) {
                    Text("Bağlan")
                }
            }
        }
    }
}

*/
