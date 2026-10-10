// ═══════════════════════════════════════════════════════════════════════════
// AndroidManifest.xml — Eklenecek izinler
// ═══════════════════════════════════════════════════════════════════════════

/*
    <uses-permission android:name="android.permission.BLUETOOTH" />
    <uses-permission android:name="android.permission.BLUETOOTH_ADMIN" />

    <!-- Android 12+ için zorunlu -->
    <uses-permission android:name="android.permission.BLUETOOTH_CONNECT"
        android:maxSdkVersion="32" />
    <uses-permission android:name="android.permission.BLUETOOTH_SCAN"
        android:maxSdkVersion="32" />

    <!-- Yakın cihaz tarama (Android 12+) -->
    <uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />
*/

// ═══════════════════════════════════════════════════════════════════════════
// Application.kt — Singleton init
// ═══════════════════════════════════════════════════════════════════════════

/*
class STPageApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        // BluetoothSpeakerManager'ı başlat
        BluetoothSpeakerManager.getInstance(this).initialize()
    }
}
*/

// ═══════════════════════════════════════════════════════════════════════════
// Firebase Donation Listener Integration
// Mevcut donation listener'ınıza eklenecek kod
// ═══════════════════════════════════════════════════════════════════════════

package com.mxw01.stpage.bluetooth

import android.content.Context
import android.net.Uri

/**
 * Mevcut Firebase donation listener'ına entegrasyon örneği.
 *
 * Mevcut kodunuzda Firebase'den donation geldiğinde bu çağrılır:
 *
 *   val btAudioPlayer = DonationAudioPlayer(context)
 *
 *   // BluetoothSpeakerManager'dan target device'ı observe et
 *   lifecycleScope.launch {
 *       BluetoothSpeakerManager.getInstance(context).targetAudioDevice.collect { deviceInfo ->
 *           btAudioPlayer.setBluetoothTarget(deviceInfo)
 *       }
 *   }
 *
 *   // Donation geldiğinde:
 *   fun onDonationReceived(audioUrl: String) {
 *       btAudioPlayer.playFromUrl(audioUrl)
 *   }
 */

/**
 * Basit entegrasyon wrapper — mevcut servislerinizle kullanın
 */
class DonationBtAudioBridge(private val context: Context) {

    private val speakerManager = BluetoothSpeakerManager.getInstance(context)
    private val audioPlayer = DonationAudioPlayer(context)

    init {
        // Manager değiştiğinde player'ı güncelle
        // Bu normally bir coroutine scope içinde çalışır (LifecycleScope veya ServiceScope)
        // speakerManager.targetAudioDevice.collect { deviceInfo ->
        //     audioPlayer.setBluetoothTarget(deviceInfo)
        // }
    }

    /**
     * Firebase'den donation audio URL geldiğinde çağır
     */
    fun onDonationAudioReceived(audioUrl: String) {
        // targetAudioDevice'i senkron olarak al (StateFlow'dan)
        val deviceInfo = speakerManager.targetAudioDevice.value
        audioPlayer.setBluetoothTarget(deviceInfo)
        audioPlayer.playFromUrl(audioUrl)
    }

    /**
     * Asset'ten donation sesi çal
     */
    fun onDonationReceived(assetFile: String) {
        val deviceInfo = speakerManager.targetAudioDevice.value
        audioPlayer.setBluetoothTarget(deviceInfo)
        audioPlayer.playFromAssets(assetFile)
    }

    fun release() {
        audioPlayer.release()
    }
}

// ═══════════════════════════════════════════════════════════════════════════
// Permissions Runtime Check (Compose)
// ═══════════════════════════════════════════════════════════════════════════

/*
// build.gradle'a ekle:
// implementation "com.google.accompanist:accompanist-permissions:0.34.0"

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun BluetoothPermissionWrapper(
    content: @Composable () -> Unit
) {
    val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        listOf(
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_SCAN
        )
    } else {
        listOf(
            Manifest.permission.BLUETOOTH,
            Manifest.permission.BLUETOOTH_ADMIN
        )
    }

    val state = rememberMultiplePermissionsState(permissions)

    when {
        state.allPermissionsGranted -> content()
        else -> {
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Bluetooth izinleri gerekli")
                Spacer(Modifier.height(16.dp))
                Button(onClick = { state.launchMultiplePermissionRequest() }) {
                    Text("İzin Ver")
                }
            }
        }
    }
}
*/

// ═══════════════════════════════════════════════════════════════════════════
// STPage Navigation Entegrasyonu
// NavHost içinde yeni route ekle:
// ═══════════════════════════════════════════════════════════════════════════

/*
composable("bluetooth_speaker") {
    BluetoothPermissionWrapper {
        BluetoothSpeakerScreen()
    }
}

// Navigasyon için:
navController.navigate("bluetooth_speaker")
*/
