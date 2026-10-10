package com.mxw01.stpage.bluetooth

import android.app.Application
import android.bluetooth.BluetoothDevice
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/**
 * BluetoothSpeakerScreen için ViewModel.
 *
 * BluetoothSpeakerManager ve DonationAudioPlayer'ı koordine eder.
 * UI sadece bu ViewModel ile konuşur.
 */
class BluetoothSpeakerViewModel(application: Application) : AndroidViewModel(application) {

    private val speakerManager = BluetoothSpeakerManager.getInstance(application)
    val audioPlayer = DonationAudioPlayer(application)

    // ──────────────────────────────────────────────────────────────────────────
    // State (UI-facing)
    // ──────────────────────────────────────────────────────────────────────────

    data class UiState(
        val connectionState: BluetoothSpeakerManager.ConnectionState =
            BluetoothSpeakerManager.ConnectionState.Disconnected,
        val pairedDevices: List<BluetoothDevice> = emptyList(),
        val playerState: DonationAudioPlayer.PlayerState = DonationAudioPlayer.PlayerState.Idle,
        val isBtRouting: Boolean = false,
        val needsManualConnect: ManualConnectInfo? = null,
        val isAndroid12Plus: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    )

    data class ManualConnectInfo(
        val device: BluetoothDevice,
        val deviceName: String
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    // ──────────────────────────────────────────────────────────────────────────
    // Init
    // ──────────────────────────────────────────────────────────────────────────

    init {
        // Manager flow'larını observe et
        viewModelScope.launch {
            speakerManager.connectionState.collect { connState ->
                _uiState.update { it.copy(connectionState = connState) }
            }
        }

        viewModelScope.launch {
            speakerManager.pairedDevices.collect { devices ->
                _uiState.update { it.copy(pairedDevices = devices) }
            }
        }

        viewModelScope.launch {
            speakerManager.targetAudioDevice.collect { deviceInfo ->
                audioPlayer.setBluetoothTarget(deviceInfo)
            }
        }

        viewModelScope.launch {
            audioPlayer.playerState.collect { playerState ->
                _uiState.update { it.copy(playerState = playerState) }
            }
        }

        viewModelScope.launch {
            audioPlayer.isBtRouting.collect { isBt ->
                _uiState.update { it.copy(isBtRouting = isBt) }
            }
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Actions
    // ──────────────────────────────────────────────────────────────────────────

    fun refreshDevices() {
        speakerManager.refreshPairedDevices()
    }

    fun connectToDevice(device: BluetoothDevice) {
        when (val result = speakerManager.connectToDevice(device)) {
            is BluetoothSpeakerManager.ConnectResult.ManualConnectionRequired -> {
                // Android 12+: kullanıcıya bilgi ver
                _uiState.update {
                    it.copy(
                        needsManualConnect = ManualConnectInfo(
                            device = result.device,
                            deviceName = getDeviceName(result.device)
                        )
                    )
                }
            }
            is BluetoothSpeakerManager.ConnectResult.Error -> {
                // Hata durumu zaten connectionState'e yansıyor
            }
            else -> { /* Connecting, AlreadyConnected, ProxyNotReady */ }
        }
    }

    fun disconnect() {
        speakerManager.disconnect()
        audioPlayer.stop()
    }

    fun dismissManualConnectDialog() {
        _uiState.update { it.copy(needsManualConnect = null) }
    }

    /**
     * Test amaçlı — gerçek uygulamada bu Firebase listener'dan tetiklenir
     */
    fun testPlayDonationSound(testUrl: String = TEST_DONATION_SOUND) {
        audioPlayer.playFromUrl(testUrl)
    }

    fun stopPlayback() {
        audioPlayer.stop()
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Helper
    // ──────────────────────────────────────────────────────────────────────────

    @Suppress("MissingPermission")
    private fun getDeviceName(device: BluetoothDevice): String =
        try { device.name ?: device.address } catch (e: SecurityException) { device.address }

    override fun onCleared() {
        super.onCleared()
        audioPlayer.release()
    }

    companion object {
        // Test için kısa MP3 (kendi dosyanla değiştir)
        private const val TEST_DONATION_SOUND =
            "https://www.soundjay.com/buttons/sounds/beep-01a.mp3"
    }
}
