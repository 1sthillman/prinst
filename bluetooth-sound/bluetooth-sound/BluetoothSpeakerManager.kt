package com.mxw01.stpage.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "BluetoothSpeakerManager"

/**
 * BT A2DP bağlantısını ve ses yönlendirme hedefini yöneten singleton manager.
 *
 * Çalışma prensibi:
 * 1. Eşleşmiş (paired) cihazları listeler
 * 2. A2DP profilini bağlar (Android ≤11: reflection, ≥12: kullanıcı yönlendirmesi)
 * 3. Bağlı cihazın AudioDeviceInfo'sunu expose eder
 * 4. DonationAudioPlayer bu info'yu MediaPlayer.setPreferredDevice() için kullanır
 *
 * Sistem audio routing'i DEĞİŞTİRMEZ — sadece bizim MediaPlayer instance'ımızı
 * BT cihazına yönlendirir. Diğer uygulamalar telefon hoparlörünü kullanmaya devam eder.
 */
class BluetoothSpeakerManager(private val context: Context) {

    // ──────────────────────────────────────────────────────────────────────────
    // State
    // ──────────────────────────────────────────────────────────────────────────

    sealed class ConnectionState {
        object Disconnected : ConnectionState()
        data class Connecting(val device: BluetoothDevice) : ConnectionState()
        data class Connected(val device: BluetoothDevice) : ConnectionState()
        data class Error(val message: String) : ConnectionState()
    }

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _pairedDevices = MutableStateFlow<List<BluetoothDevice>>(emptyList())
    val pairedDevices: StateFlow<List<BluetoothDevice>> = _pairedDevices.asStateFlow()

    /** Bağlı BT cihazının AudioDeviceInfo'su — MediaPlayer.setPreferredDevice() için */
    private val _targetAudioDevice = MutableStateFlow<AudioDeviceInfo?>(null)
    val targetAudioDevice: StateFlow<AudioDeviceInfo?> = _targetAudioDevice.asStateFlow()

    // ──────────────────────────────────────────────────────────────────────────
    // Internal
    // ──────────────────────────────────────────────────────────────────────────

    private val bluetoothAdapter: BluetoothAdapter? =
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    private val audioManager: AudioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var a2dpProxy: BluetoothA2dp? = null

    /** A2DP profil bağlantısı için ServiceListener */
    private val a2dpServiceListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            a2dpProxy = proxy as BluetoothA2dp
            Log.d(TAG, "A2DP proxy connected")

            // Zaten bağlı olan cihaz var mı kontrol et
            checkAlreadyConnectedDevice()
        }

        override fun onServiceDisconnected(profile: Int) {
            a2dpProxy = null
            Log.d(TAG, "A2DP proxy disconnected")
        }
    }

    /**
     * BT bağlantı durumu değişikliklerini dinleyen receiver.
     * Kullanıcı Android Settings'den bağlarsa bile yakalar.
     */
    private val btStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(
                        BluetoothProfile.EXTRA_STATE,
                        BluetoothProfile.STATE_DISCONNECTED
                    )
                    val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }

                    Log.d(TAG, "A2DP state changed: $state for device: ${device?.address}")

                    when (state) {
                        BluetoothProfile.STATE_CONNECTED -> {
                            device?.let { onDeviceConnected(it) }
                        }
                        BluetoothProfile.STATE_DISCONNECTED -> {
                            onDeviceDisconnected()
                        }
                        BluetoothProfile.STATE_CONNECTING -> {
                            device?.let {
                                _connectionState.value = ConnectionState.Connecting(it)
                            }
                        }
                    }
                }

                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    if (state == BluetoothAdapter.STATE_OFF) {
                        onDeviceDisconnected()
                    }
                }
            }
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Lifecycle
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * Genellikle Application veya Service içinde çağrılır.
     * BroadcastReceiver'ları kaydeder ve A2DP proxy'yi başlatır.
     */
    @SuppressLint("MissingPermission")
    fun initialize() {
        if (bluetoothAdapter == null) {
            Log.w(TAG, "Device doesn't support Bluetooth")
            return
        }

        // BT durum değişikliklerini dinle
        val filter = IntentFilter().apply {
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
        }
        context.registerReceiver(btStateReceiver, filter)

        // A2DP profil proxy'sini al
        bluetoothAdapter.getProfileProxy(context, a2dpServiceListener, BluetoothProfile.A2DP)

        // Eşleşmiş cihazları yükle
        refreshPairedDevices()
    }

    fun release() {
        try {
            context.unregisterReceiver(btStateReceiver)
        } catch (e: IllegalArgumentException) {
            // Zaten unregister edilmiş
        }
        a2dpProxy?.let {
            bluetoothAdapter?.closeProfileProxy(BluetoothProfile.A2DP, it)
        }
        a2dpProxy = null
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Public API
    // ──────────────────────────────────────────────────────────────────────────

    /** Eşleşmiş BT cihazlarını yeniler (sadece A2DP destekleyenler filtrelenebilir) */
    @SuppressLint("MissingPermission")
    fun refreshPairedDevices() {
        val adapter = bluetoothAdapter ?: return
        if (!adapter.isEnabled) {
            _pairedDevices.value = emptyList()
            return
        }

        val paired = adapter.bondedDevices
            ?.filter { device ->
                // Audio cihazlarını filtrele (hoparlör, kulaklık)
                device.bluetoothClass?.let { cls ->
                    cls.hasService(BluetoothClass.Service.AUDIO) ||
                    cls.deviceClass == BluetoothClass.Device.AUDIO_VIDEO_WEARABLE_HEADSET ||
                    cls.deviceClass == BluetoothClass.Device.AUDIO_VIDEO_LOUDSPEAKER ||
                    cls.deviceClass == BluetoothClass.Device.AUDIO_VIDEO_HEADPHONES ||
                    cls.deviceClass == BluetoothClass.Device.AUDIO_VIDEO_PORTABLE_AUDIO
                } ?: true // Class bilinmiyorsa göster
            }
            ?: emptyList()

        _pairedDevices.value = paired
        Log.d(TAG, "Paired audio devices: ${paired.map { it.name }}")
    }

    /**
     * Belirtilen cihaza A2DP bağlantısı kurar.
     *
     * Android ≤ 11: Reflection ile programatik bağlantı
     * Android ≥ 12: Kullanıcıya Settings yönlendirmesi (reflection bloklandı)
     */
    @SuppressLint("MissingPermission")
    fun connectToDevice(device: BluetoothDevice): ConnectResult {
        val proxy = a2dpProxy ?: return ConnectResult.ProxyNotReady

        // Zaten bağlı mı?
        if (proxy.getConnectionState(device) == BluetoothProfile.STATE_CONNECTED) {
            onDeviceConnected(device)
            return ConnectResult.AlreadyConnected
        }

        return if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.R) {
            // Android 11 ve altı: reflection çalışır
            connectViaReflection(proxy, device)
        } else {
            // Android 12+: reflection bloklandı, kullanıcı yönlendirmesi
            ConnectResult.ManualConnectionRequired(device)
        }
    }

    /**
     * Mevcut A2DP bağlantısını keser.
     */
    @SuppressLint("MissingPermission")
    fun disconnect() {
        val proxy = a2dpProxy ?: return
        val currentDevice = (connectionState.value as? ConnectionState.Connected)?.device ?: return

        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.R) {
            try {
                val method = BluetoothA2dp::class.java.getDeclaredMethod(
                    "disconnect",
                    BluetoothDevice::class.java
                )
                method.isAccessible = true
                method.invoke(proxy, currentDevice)
                Log.d(TAG, "Disconnect called via reflection")
            } catch (e: Exception) {
                Log.e(TAG, "Reflection disconnect failed: ${e.message}")
            }
        }
        // Android 12+: kullanıcı Settings'den manuel ayarlantı
    }

    /**
     * Şu an bağlı olan A2DP cihazına dönük AudioDeviceInfo'yu döner.
     * Bu değer MediaPlayer.setPreferredDevice() için kullanılır.
     */
    fun getTargetAudioDeviceInfo(): AudioDeviceInfo? = _targetAudioDevice.value

    // ──────────────────────────────────────────────────────────────────────────
    // Internal helpers
    // ──────────────────────────────────────────────────────────────────────────

    @SuppressLint("MissingPermission")
    private fun connectViaReflection(proxy: BluetoothA2dp, device: BluetoothDevice): ConnectResult {
        return try {
            _connectionState.value = ConnectionState.Connecting(device)

            val method = BluetoothA2dp::class.java.getDeclaredMethod(
                "connect",
                BluetoothDevice::class.java
            )
            method.isAccessible = true
            method.invoke(proxy, device)

            Log.d(TAG, "Connect called via reflection for ${device.name}")
            ConnectResult.Connecting
        } catch (e: NoSuchMethodException) {
            Log.e(TAG, "connect() method not found: ${e.message}")
            _connectionState.value = ConnectionState.Error("API erişimi engellendi")
            ConnectResult.ReflectionBlocked
        } catch (e: Exception) {
            Log.e(TAG, "Reflection connect failed: ${e.message}")
            _connectionState.value = ConnectionState.Error(e.message ?: "Bilinmeyen hata")
            ConnectResult.Error(e.message ?: "Bilinmeyen hata")
        }
    }

    @SuppressLint("MissingPermission")
    private fun checkAlreadyConnectedDevice() {
        val proxy = a2dpProxy ?: return
        val connectedDevices = proxy.connectedDevices
        if (connectedDevices.isNotEmpty()) {
            onDeviceConnected(connectedDevices.first())
        }
    }

    @SuppressLint("MissingPermission")
    private fun onDeviceConnected(device: BluetoothDevice) {
        Log.d(TAG, "Device connected: ${device.name} (${device.address})")
        _connectionState.value = ConnectionState.Connected(device)

        // AudioManager'dan bu cihaza karşılık gelen AudioDeviceInfo'yu bul
        val audioDeviceInfo = findAudioDeviceInfo(device.address)
        _targetAudioDevice.value = audioDeviceInfo

        if (audioDeviceInfo == null) {
            Log.w(TAG, "AudioDeviceInfo not found for ${device.address}, will retry on next play")
        } else {
            Log.d(TAG, "AudioDeviceInfo found: ${audioDeviceInfo.productName} (id=${audioDeviceInfo.id})")
        }
    }

    private fun onDeviceDisconnected() {
        Log.d(TAG, "Device disconnected")
        _connectionState.value = ConnectionState.Disconnected
        _targetAudioDevice.value = null
    }

    /**
     * BT MAC adresi ile eşleşen AudioDeviceInfo'yu AudioManager'dan bulur.
     * setPreferredDevice() için gerekli.
     */
    private fun findAudioDeviceInfo(btMacAddress: String): AudioDeviceInfo? {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        return outputs.firstOrNull { info ->
            info.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP &&
            info.address.equals(btMacAddress, ignoreCase = true)
        }
            ?: outputs.firstOrNull { info ->
                // MAC adresi boş olabilir bazı cihazlarda, ilk A2DP'yi al
                info.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
            }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Result types
    // ──────────────────────────────────────────────────────────────────────────

    sealed class ConnectResult {
        object Connecting : ConnectResult()
        object AlreadyConnected : ConnectResult()
        object ProxyNotReady : ConnectResult()
        object ReflectionBlocked : ConnectResult()
        data class ManualConnectionRequired(val device: BluetoothDevice) : ConnectResult()
        data class Error(val message: String) : ConnectResult()
    }

    companion object {
        @Volatile
        private var instance: BluetoothSpeakerManager? = null

        fun getInstance(context: Context): BluetoothSpeakerManager =
            instance ?: synchronized(this) {
                instance ?: BluetoothSpeakerManager(context.applicationContext).also {
                    instance = it
                }
            }
    }
}
