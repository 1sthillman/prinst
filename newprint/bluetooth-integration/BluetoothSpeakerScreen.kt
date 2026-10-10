package com.mxw01.stpage.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun BluetoothSpeakerScreen(
    viewModel: BluetoothSpeakerViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    // Manual connect dialog (Android 12+)
    uiState.needsManualConnect?.let { info ->
        ManualConnectDialog(
            deviceName = info.deviceName,
            onOpenSettings = {
                context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                viewModel.dismissManualConnectDialog()
            },
            onDismiss = { viewModel.dismissManualConnectDialog() }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {

        // ── Başlık
        Text(
            text = "🔊 Bluetooth Hoparlör",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        // ── Bağlantı Durum Kartı
        ConnectionStatusCard(uiState)

        // ── Ses Yönlendirme Durumu
        AudioRoutingCard(uiState)

        // ── Cihaz Listesi
        DeviceListCard(
            devices = uiState.pairedDevices,
            connectionState = uiState.connectionState,
            isAndroid12Plus = uiState.isAndroid12Plus,
            onRefresh = { viewModel.refreshDevices() },
            onConnect = { viewModel.connectToDevice(it) },
            onDisconnect = { viewModel.disconnect() }
        )

        // ── Test Paneli
        TestPanel(
            playerState = uiState.playerState,
            isBtRouting = uiState.isBtRouting,
            onTest = { viewModel.testPlayDonationSound() },
            onStop = { viewModel.stopPlayback() }
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Connection Status Card
// ─────────────────────────────────────────────────────────────────────────────

@SuppressLint("MissingPermission")
@Composable
private fun ConnectionStatusCard(uiState: BluetoothSpeakerViewModel.UiState) {
    val (statusText, statusColor, statusIcon) = when (val s = uiState.connectionState) {
        is BluetoothSpeakerManager.ConnectionState.Connected ->
            Triple("Bağlı: ${try { s.device.name } catch (e: Exception) { s.device.address }}",
                Color(0xFF4CAF50), Icons.Default.BluetoothConnected)
        is BluetoothSpeakerManager.ConnectionState.Connecting ->
            Triple("Bağlanıyor...", Color(0xFFFF9800), Icons.Default.Bluetooth)
        is BluetoothSpeakerManager.ConnectionState.Error ->
            Triple("Hata: ${s.message}", Color(0xFFF44336), Icons.Default.BluetoothDisabled)
        is BluetoothSpeakerManager.ConnectionState.Disconnected ->
            Triple("Bağlı değil", Color(0xFF9E9E9E), Icons.Default.BluetoothDisabled)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(statusColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = statusIcon,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column {
                Text(
                    text = "Bağlantı Durumu",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = statusColor
                )
            }

            // Connecting spinner
            if (uiState.connectionState is BluetoothSpeakerManager.ConnectionState.Connecting) {
                Spacer(Modifier.weight(1f))
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Audio Routing Card
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun AudioRoutingCard(uiState: BluetoothSpeakerViewModel.UiState) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (uiState.isBtRouting)
                Color(0xFF4CAF50).copy(alpha = 0.1f)
            else
                MaterialTheme.colorScheme.surfaceVariant
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "🎵 Ses Yönlendirme",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Bağış sesi
                RoutingChip(
                    label = "Bağış Sesi",
                    destination = if (uiState.isBtRouting) "🔊 BT Hoparlör" else "📱 Telefon",
                    isActive = uiState.playerState is DonationAudioPlayer.PlayerState.Playing,
                    color = if (uiState.isBtRouting) Color(0xFF4CAF50) else Color(0xFF9E9E9E)
                )
                // Diğer sesler
                RoutingChip(
                    label = "Diğer Sesler",
                    destination = "📱 Telefon",
                    isActive = false,
                    color = Color(0xFF2196F3)
                )
            }

            if (!uiState.isBtRouting && uiState.connectionState is BluetoothSpeakerManager.ConnectionState.Disconnected) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "⚠️ Bluetooth hoparlör bağlı değil — bağış sesi telefon hoparlöründen çalacak",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RoutingChip(
    label: String,
    destination: String,
    isActive: Boolean,
    color: Color
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = if (isActive) 0.2f else 0.08f),
        modifier = Modifier.weight(1f)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color
            )
            Text(
                text = destination,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium
            )
            if (isActive) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(color)
                    )
                    Text(
                        text = "Çalıyor",
                        style = MaterialTheme.typography.labelSmall,
                        color = color,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Device List Card
// ─────────────────────────────────────────────────────────────────────────────

@SuppressLint("MissingPermission")
@Composable
private fun DeviceListCard(
    devices: List<BluetoothDevice>,
    connectionState: BluetoothSpeakerManager.ConnectionState,
    isAndroid12Plus: Boolean,
    onRefresh: () -> Unit,
    onConnect: (BluetoothDevice) -> Unit,
    onDisconnect: () -> Unit
) {
    val connectedDevice = (connectionState as? BluetoothSpeakerManager.ConnectionState.Connected)?.device

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Eşleşmiş Cihazlar",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(onClick = onRefresh, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Refresh, contentDescription = "Yenile", modifier = Modifier.size(18.dp))
                }
            }

            if (isAndroid12Plus) {
                Surface(
                    color = Color(0xFF2196F3).copy(alpha = 0.08f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "ℹ️ Android 12+: Bağlantı için Android Ayarları → Bluetooth gereklidir. Uygulama otomatik algılar.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(8.dp),
                        color = Color(0xFF1565C0)
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            if (devices.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.BluetoothDisabled,
                            contentDescription = null,
                            modifier = Modifier.size(36.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Eşleşmiş ses cihazı bulunamadı",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Android Ayarları'ndan hoparlörü eşleştirin",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 300.dp)
                ) {
                    items(devices) { device ->
                        val isConnected = connectedDevice?.address == device.address
                        val isConnecting = connectionState is BluetoothSpeakerManager.ConnectionState.Connecting &&
                                connectionState.device.address == device.address

                        DeviceItem(
                            device = device,
                            isConnected = isConnected,
                            isConnecting = isConnecting,
                            onConnect = { onConnect(device) },
                            onDisconnect = onDisconnect
                        )
                    }
                }
            }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun DeviceItem(
    device: BluetoothDevice,
    isConnected: Boolean,
    isConnecting: Boolean,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit
) {
    val deviceName = try { device.name ?: device.address } catch (e: Exception) { device.address }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isConnected)
            Color(0xFF4CAF50).copy(alpha = 0.08f)
        else
            MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Speaker,
                contentDescription = null,
                tint = if (isConnected) Color(0xFF4CAF50)
                       else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = deviceName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = device.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            when {
                isConnecting -> {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                }
                isConnected -> {
                    OutlinedButton(
                        onClick = onDisconnect,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = Color(0xFFF44336)
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text("Kes", fontSize = 12.sp)
                    }
                }
                else -> {
                    Button(
                        onClick = onConnect,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text("Bağlan", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Test Panel
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun TestPanel(
    playerState: DonationAudioPlayer.PlayerState,
    isBtRouting: Boolean,
    onTest: () -> Unit,
    onStop: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "🧪 Test",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(Modifier.height(12.dp))

            // Durum göstergesi
            val stateText = when (playerState) {
                is DonationAudioPlayer.PlayerState.Playing ->
                    "▶ Çalıyor → ${if (isBtRouting) "🔊 Bluetooth" else "📱 Telefon"}"
                is DonationAudioPlayer.PlayerState.Preparing -> "⏳ Yükleniyor..."
                is DonationAudioPlayer.PlayerState.Completed -> "✅ Tamamlandı"
                is DonationAudioPlayer.PlayerState.Error -> "❌ ${playerState.message}"
                else -> "— Bekliyor"
            }

            Text(
                text = stateText,
                style = MaterialTheme.typography.bodyMedium,
                color = when (playerState) {
                    is DonationAudioPlayer.PlayerState.Playing -> Color(0xFF4CAF50)
                    is DonationAudioPlayer.PlayerState.Error -> Color(0xFFF44336)
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )

            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onTest,
                    enabled = playerState !is DonationAudioPlayer.PlayerState.Playing &&
                              playerState !is DonationAudioPlayer.PlayerState.Preparing,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Test Sesi Çal")
                }

                OutlinedButton(
                    onClick = onStop,
                    enabled = playerState is DonationAudioPlayer.PlayerState.Playing,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Durdur")
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Manual Connect Dialog (Android 12+)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun ManualConnectDialog(
    deviceName: String,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Bluetooth, contentDescription = null) },
        title = { Text("Manuel Bağlantı Gerekli") },
        text = {
            Column {
                Text(
                    "Android 12+ üzerinde uygulama Bluetooth bağlantısını doğrudan yönetemiyor."
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Şu adımları izleyin:",
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text("1. Ayarlar → Bluetooth açılacak")
                Text("2. \"$deviceName\" cihazına dokunun")
                Text("3. Bağlantı kurulunca uygulama otomatik algılar")
            }
        },
        confirmButton = {
            Button(onClick = onOpenSettings) {
                Text("Bluetooth Ayarlarını Aç")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal")
            }
        }
    )
}
