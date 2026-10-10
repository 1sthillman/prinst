package com.mxw01.printpro.printer

import android.app.*
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.*
import android.util.Log
import androidx.core.app.NotificationCompat
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.*
import com.google.android.gms.tasks.Tasks
import com.mxw01.printpro.R
import kotlinx.coroutines.*

/**
 * GÜÇLÜ ARKA PLAN SERVİSİ
 * 
 * Özellikler:
 * - Native Firebase Firestore dinleyici
 * - Uygulama kapalıyken bile çalışır
 * - Bluetooth bağlantısını korur
 * - Otomatik yazdırma
 * - Bildirim sesi
 * - WakeLock ile CPU uyanık
 * - START_STICKY ile otomatik yeniden başlatma
 */
class PowerfulBackgroundService : Service() {

    companion object {
        private const val TAG = "PowerfulBgService"
        private const val CHANNEL_ID = "powerful_print_channel"
        private const val CHANNEL_ID_SUCCESS = "print_success_channel"
        private const val CHANNEL_ID_ERROR = "print_error_channel"
        private const val NOTIFICATION_ID = 3001
        
        const val ACTION_START = "com.mxw01.printpro.POWERFUL_START"
        const val ACTION_STOP = "com.mxw01.printpro.POWERFUL_STOP"
        
        const val PREF_NAME = "powerful_service_prefs"
        const val KEY_ENABLED = "service_enabled"
        const val KEY_AUTO_PRINT = "auto_print_enabled"
    }
    
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: android.net.wifi.WifiManager.WifiLock? = null
    private var firestore: FirebaseFirestore? = null
    private var firestoreListener: ListenerRegistration? = null
    private val serviceScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    
    private var isPrinting = false
    private val printQueue = mutableListOf<String>()
    
    // ✅ RAW BLUETOOTH AUDIO PLAYER - Düşük seviye A2DP bağlantısı
    private lateinit var rawAudioPlayer: com.mxw01.printpro.bluetooth.RawAudioDonationPlayer
    
    // ✅ REACT BLE BRIDGE - React mantığı + Native execution
    private lateinit var reactBLE: ReactBLEBridge
    
    // ✅ NATIVE BLE PRINT ENGINE - Fallback (eğer React BLE çalışmazsa)
    private val blePrintEngine = NativeBLEPrintEngine(this)

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
        Log.d(TAG, "🚀 GÜÇLÜ ARKA PLAN SERVİSİ OLUŞTURULUYOR")
        Log.d(TAG, "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
        
        createNotificationChannels() // Çoğul - 3 kanal
        acquireWakeLock()
        
        // ✅ RAW BLUETOOTH AUDIO PLAYER'I BAŞLAT
        rawAudioPlayer = com.mxw01.printpro.bluetooth.RawAudioDonationPlayer(this)
        
        // Kayıtlı Bluetooth hoparlör MAC'ini oku ve bağlan
        val savedMac = getSharedPreferences("CapacitorStorage", Context.MODE_PRIVATE)
            .getString("bt_speaker_mac", null)
        if (savedMac != null) {
            Log.d(TAG, "✅ Kayıtlı BT hoparlör bulundu: $savedMac, bağlanılıyor...")
            rawAudioPlayer.connectToDeviceByMac(savedMac)
        } else {
            Log.w(TAG, "⚠️ Kayıtlı BT hoparlör yok - sesli bağışlar telefon hoparlöründen çalacak")
        }
        
        // ✅ REACT BLE BRIDGE'İ BAŞLAT
        reactBLE = ReactBLEBridge(this)
        Log.d(TAG, "✅ React BLE Bridge hazır")
        
        // BLE Print engine'i başlat (fallback)
        blePrintEngine.initialize()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                Log.d(TAG, "✅ Servis başlatılıyor...")
                startForeground(NOTIFICATION_ID, buildNotification("Başlatılıyor..."))
                
                // ✅ PİL OPTİMİZASYONUNU DEVRE DIŞI BIRAK (OTOMATIK)
                requestBatteryOptimizationExemption()
                
                // ✅ OVERLAY İZNİ KONTROL ET
                checkOverlayPermission()
                
                // Bluetooth izinlerini kontrol et
                checkBluetoothPermissions()
                
                // Firebase'i başlat
                initializeFirebase()
                
                // ✅ WorkManager'ı başlat (15 dakikada bir kontrol)
                PrinterWorkManager.schedulePeriodicWatch(this)
                
                // Ayarları kaydet
                getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(KEY_ENABLED, true)
                    .apply()
                
                updateNotification("🔥 Aktif - Bağışlar dinleniyor")
                
                // ✅ START_STICKY: Servis çalışırken sistem öldürürse yeniden başlat
                return START_STICKY
            }
            ACTION_STOP -> {
                Log.d(TAG, "⏹️ Servis durduruluyor...")
                stopService()
                
                // ✅ START_NOT_STICKY: Servis durduruldu, sistem yeniden başlatmasın
                return START_NOT_STICKY
            }
        }
        
        // Default: START_STICKY
        return START_STICKY
    }
    
    /**
     * Bluetooth izinlerini kontrol et
     */
    private fun checkBluetoothPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val hasConnect = checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) == 
                android.content.pm.PackageManager.PERMISSION_GRANTED
            
            if (!hasConnect) {
                Log.w(TAG, "⚠️ BLUETOOTH_CONNECT izni yok - paired devices taranamayabilir")
            } else {
                Log.d(TAG, "✅ BLUETOOTH_CONNECT izni var")
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        Log.d(TAG, "💀 Servis yok ediliyor")
        stopService()
        super.onDestroy()
    }
    
    /**
     * Firebase'i başlat ve Firestore dinleyiciyi kur
     */
    private fun initializeFirebase() {
        try {
            // Firebase App'i başlat (eğer başlatılmamışsa)
            if (FirebaseApp.getApps(this).isEmpty()) {
                Log.w(TAG, "⚠️ Firebase başlatılmamış - google-services.json kontrol ediliyor...")
                try {
                    FirebaseApp.initializeApp(this)
                    Log.d(TAG, "✅ Firebase manuel olarak başlatıldı")
                } catch (e: Exception) {
                    Log.e(TAG, "❌ Firebase başlatma hatası: ${e.message}")
                    updateNotification("❌ Firebase yapılandırması eksik")
                    return
                }
            }
            
            Log.d(TAG, "🔥 Firebase başlatılıyor...")
            
            // Anonymous auth
            val auth = FirebaseAuth.getInstance()
            if (auth.currentUser == null) {
                auth.signInAnonymously().addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        Log.d(TAG, "✅ Anonymous auth başarılı")
                        setupFirestoreListener()
                    } else {
                        Log.e(TAG, "❌ Anonymous auth hatası: ${task.exception?.message}")
                        updateNotification("❌ Auth hatası - Firebase Console'da Anonymous Auth açık mı?")
                    }
                }
            } else {
                Log.d(TAG, "✅ Kullanıcı zaten giriş yapmış")
                setupFirestoreListener()
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ Firebase başlatma hatası: ${e.message}", e)
            updateNotification("❌ Firebase hatası")
        }
    }
    
    /**
     * Firestore dinleyiciyi kur
     */
    private fun setupFirestoreListener() {
        try {
            // ✅ ZATEN KURULMUŞSA TEKRAR KURMA!
            if (firestoreListener != null) {
                Log.d(TAG, "⏭️ Firestore dinleyici zaten kurulu, atlanıyor")
                return
            }
            
            firestore = FirebaseFirestore.getInstance()
            
            Log.d(TAG, "👂 Firestore dinleyici kuruluyor...")
            
            // ✅ İlk snapshot'ı işaretlemek için flag
            var isFirstSnapshot = true
            
            // Donations collection'ı dinle
            firestoreListener = firestore!!
                .collection("donations")
                .whereEqualTo("status", "pending")
                .addSnapshotListener { snapshots, error ->
                    if (error != null) {
                        Log.e(TAG, "❌ Firestore dinleme hatası: ${error.message}", error)
                        updateNotification("❌ Firestore hatası")
                        return@addSnapshotListener
                    }
                    
                    if (snapshots == null || snapshots.isEmpty) {
                        Log.d(TAG, "📭 Bekleyen bağış yok")
                        return@addSnapshotListener
                    }
                    
                    // ✅ İLK SNAPSHOT: Mevcut bağışları kuyruğa ekle AMA yazdırma başlatma
                    if (isFirstSnapshot) {
                        isFirstSnapshot = false
                        Log.d(TAG, "📋 İlk snapshot: ${snapshots.size()} mevcut bağış kuyruğa ekleniyor...")
                        
                        var addedCount = 0
                        for (doc in snapshots.documents) {
                            val donationId = doc.id
                            synchronized(this@PowerfulBackgroundService) {
                                if (!printQueue.contains(donationId)) {
                                    printQueue.add(donationId)
                                    addedCount++
                                    Log.d(TAG, "➕ Kuyruğa eklendi: $donationId")
                                }
                            }
                        }
                        
                        val queueSize = synchronized(this@PowerfulBackgroundService) { printQueue.size }
                        updateNotification("📋 Kuyruk: $queueSize bağış")
                        
                        Log.d(TAG, "✅ İlk snapshot işlendi: $addedCount bağış kuyruğa eklendi")
                        
                        // ✅ İLK SNAPSHOT'TA YAZDIRMA BAŞLAT (eğer otomatik yazdırma açıksa)
                        if (addedCount > 0 && isAutoPrintEnabled()) {
                            Log.d(TAG, "🚀 Mevcut bağışlar için yazdırma başlatılıyor...")
                            processPrintQueue()
                        }
                        
                        return@addSnapshotListener
                    }
                    
                    // ✅ SONRAKI SNAPSHOT'LAR: SADECE YENİ EKLENEN BAĞIŞLARI İŞLE (ADDED event)
                    // Bu sayede status değişikliklerinde tekrar tetiklenmez
                    val addedDocs = snapshots.documentChanges
                        .filter { it.type == com.google.firebase.firestore.DocumentChange.Type.ADDED }
                        .map { it.document }
                    
                    if (addedDocs.isEmpty()) {
                        Log.d(TAG, "⏭️ Yeni eklenen bağış yok (sadece değişiklik)")
                        return@addSnapshotListener
                    }
                    
                    Log.d(TAG, "📬 ${addedDocs.size} yeni bağış eklendi")
                    
                    // Yeni bağışları kuyruğa ekle - THREAD-SAFE
                    var hasNewDonation = false
                    for (doc in addedDocs) {
                        val donationId = doc.id
                        synchronized(this@PowerfulBackgroundService) {
                            if (!printQueue.contains(donationId)) {
                                printQueue.add(donationId)
                                hasNewDonation = true
                                Log.d(TAG, "➕ Kuyruğa eklendi: $donationId")
                                
                                // ✅ Yeni bağış bildirimi - SADECE SESLİ BAĞIŞ DEĞİLSE BİLDİRİM SESİ ÇAL
                                val donorName = doc.getString("donorName") ?: "Anonim"
                                val amount = doc.getDouble("amount") ?: 0.0
                                val missionTitle = doc.getString("missionTitle")
                                val audioBase64 = doc.getString("audioBase64")
                                
                                // audioBase64 varsa bildirim sesi çalmasın (sadece özel ses)
                                showDonationNotification(donorName, amount, missionTitle, audioBase64)
                            }
                        }
                    }
                    
                    val queueSize = synchronized(this@PowerfulBackgroundService) { printQueue.size }
                    updateNotification("📋 Kuyruk: $queueSize bağış")
                    
                    // ✅ SADECE YENİ BAĞIŞ EKLENDİYSE processPrintQueue() ÇAĞIR
                    // Bu sayede aynı bağış için 2 kere yazdırma olmaz
                    if (hasNewDonation && isAutoPrintEnabled()) {
                        Log.d(TAG, "🚀 Yeni bağış var, yazdırma başlatılıyor...")
                        processPrintQueue()
                    }
                }
            
            Log.d(TAG, "✅ Firestore dinleyici kuruldu")
            updateNotification("✅ Dinleniyor")
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ Firestore dinleyici kurma hatası: ${e.message}", e)
            updateNotification("❌ Dinleyici hatası")
        }
    }
    
    /**
     * Yazdırma kuyruğunu işle - THREAD-SAFE
     */
    private fun processPrintQueue() {
        Log.d(TAG, "📋 processPrintQueue() çağrıldı")
        
        // ✅ THREAD-SAFE: Sadece bir thread yazdırabilir
        synchronized(this) {
            Log.d(TAG, "  isPrinting: $isPrinting, queueSize: ${printQueue.size}")
            if (isPrinting || printQueue.isEmpty()) {
                Log.d(TAG, "  ⏭️ Atlanıyor (isPrinting=$isPrinting, empty=${printQueue.isEmpty()})")
                return
            }
            isPrinting = true
            Log.d(TAG, "  ✅ isPrinting = true, yazdırma başlıyor")
        }
        
        Log.d(TAG, "🚀 Coroutine başlatılıyor...")
        serviceScope.launch {
            Log.d(TAG, "🔄 Coroutine içindeyiz, while döngüsü başlıyor")
            
            try {
                while (true) {
                    // ✅ THREAD-SAFE: Queue'dan eleman al
                    val donationId = synchronized(this@PowerfulBackgroundService) {
                        if (printQueue.isEmpty()) {
                            Log.d(TAG, "📭 Kuyruk boş, döngüden çıkılıyor")
                            return@launch
                        }
                        val id = printQueue.removeAt(0)
                        Log.d(TAG, "📤 Kuyruktan alındı: $id (kalan: ${printQueue.size})")
                        id
                    }
                
                var donationDoc: com.google.firebase.firestore.DocumentSnapshot? = null
                
                try {
                    Log.d(TAG, "🖨️ Yazdırılıyor: $donationId")
                    updateNotification("🖨️ Yazdırılıyor...")
                    
                    // Firestore'dan bağış bilgilerini al
                    val donationTask = firestore?.collection("donations")?.document(donationId)?.get()
                    donationDoc = donationTask?.let { Tasks.await(it) }
                    
                    if (donationDoc == null || !donationDoc.exists()) {
                        Log.e(TAG, "❌ Bağış bulunamadı: $donationId")
                        continue
                    }
                    
                    // ✅ DOĞRU MANTIK: editedImageBase64 > bannerText
                    val editedImageBase64: String? = donationDoc.getString("editedImageBase64")
                    val bannerText: String? = donationDoc.getString("bannerText")
                    val missionTitle: String? = donationDoc.getString("missionTitle")
                    val donorName = donationDoc.getString("donorName") ?: "Anonim"
                    val amount = donationDoc.getDouble("amount") ?: 0.0
                    val audioBase64: String? = donationDoc.getString("audioBase64") // ✅ Ses dosyası
                    val audioDuration: Long? = donationDoc.getLong("audioDuration") // ✅ Ses süresi
                    
                    Log.d(TAG, "📋 Bağış bilgileri:")
                    Log.d(TAG, "  - Bağışçı: $donorName")
                    Log.d(TAG, "  - Tutar: $amount ₺")
                    Log.d(TAG, "  - Mission: $missionTitle")
                    Log.d(TAG, "  - Ses: ${if (audioBase64 != null) "Var (${audioDuration}s)" else "Yok"}")
                    
                    // ✅ SADECE SES VARSA: Yazdırma yapma, sadece sesi çal
                    if (audioBase64 != null && audioBase64.isNotEmpty()) {
                        Log.d(TAG, "🎵 Sadece sesli bağış - yazdırma yapılmayacak")
                        
                        // Status'u "completed" yap
                        firestore?.collection("donations")?.document(donationId)
                            ?.update(mapOf(
                                "status" to "completed",
                                "printedAt" to com.google.firebase.Timestamp.now().toDate().toString(),
                                "updatedAt" to com.google.firebase.Timestamp.now()
                            ))
                        
                        // Bildirim göster
                        showSuccessNotification(donorName, amount, missionTitle, audioBase64)
                        
                        Log.d(TAG, "✅ Sesli bağış tamamlandı: $donationId")
                        
                        // Bir sonraki için bekle
                        delay(3000)
                        continue
                    }
                    
                    // İçerik kontrolü (sadece yazdırma yapılacaksa)
                    if (editedImageBase64 == null && (bannerText == null || bannerText.isEmpty())) {
                        Log.e(TAG, "❌ Yazdırılacak içerik yok (editedImageBase64 ve bannerText boş)")
                        firestore?.collection("donations")?.document(donationId)
                            ?.update(mapOf(
                                "status" to "error",
                                "errorMessage" to "Yazdırılacak içerik yok"
                            ))
                        
                        // Hata bildirimi
                        showErrorNotification(donorName, "Yazdırılacak içerik yok", missionTitle)
                        continue
                    }
                    
                    // ✅ KOTLIN BLE İLE YAZDIR - ARKAPLANDA ÇALIŞIR
                    Log.d(TAG, "🖨️ Native yazdırma başlıyor: $donationId")
                    
                    // Kayıtlı cihaz adresini al
                    val deviceAddress = getLastConnectedDevice()
                    if (deviceAddress == null) {
                        Log.e(TAG, "❌ Kayıtlı cihaz adresi yok")
                        firestore?.collection("donations")?.document(donationId)
                            ?.update(mapOf(
                                "status" to "error",
                                "errorMessage" to "Yazıcı adresi bulunamadı"
                            ))
                        
                        // Hata bildirimi
                        showErrorNotification(donorName, "Yazıcı adresi bulunamadı", missionTitle)
                        continue
                    }
                    
                    Log.d(TAG, "✅ Kayıtlı cihaz adresi bulundu: $deviceAddress")
                    
                    // ✅ REACT BLE İLE BAĞLAN (eğer bağlı değilse)
                    if (!reactBLE.isConnected()) {
                        Log.d(TAG, "🔌 React BLE ile yazıcıya bağlanılıyor: $deviceAddress")
                        val connected = reactBLE.connect(deviceAddress)
                        
                        if (!connected) {
                            Log.e(TAG, "❌ React BLE bağlantısı başarısız, Native BLE deneniyor...")
                            
                            // Fallback: Native BLE
                            if (!blePrintEngine.isConnected()) {
                                val nativeConnected = blePrintEngine.connect(deviceAddress)
                                if (!nativeConnected) {
                                    Log.e(TAG, "❌ Native BLE de başarısız")
                                    firestore?.collection("donations")?.document(donationId)
                                        ?.update(mapOf(
                                            "status" to "error",
                                            "errorMessage" to "Yazıcıya bağlanılamadı"
                                        ))
                                    
                                    showErrorNotification(donorName, "Yazıcıya bağlanılamadı", missionTitle)
                                    continue
                                }
                            }
                        }
                        
                        Log.d(TAG, "✅ Yazıcıya bağlandı (${if (reactBLE.isConnected()) "React BLE" else "Native BLE"})")
                    }
                    
                    // Status'u "printing" yap
                    firestore?.collection("donations")?.document(donationId)
                        ?.update(mapOf(
                            "status" to "printing",
                            "updatedAt" to com.google.firebase.Timestamp.now()
                        ))
                    
                    // Yazdırılıyor bildirimi
                    showPrintingNotification(donorName, amount, missionTitle)
                    
                    // ✅ ST AYARLARINI AL
                    val stSettings = getSTSettings()
                    Log.d(TAG, "⚙️ ST Ayarları:")
                    Log.d(TAG, "  - Density: ${stSettings.density}")
                    Log.d(TAG, "  - Row Delay: ${stSettings.rowDelayMs}ms")
                    Log.d(TAG, "  - Chunk Delay: ${stSettings.chunkDelayMs}ms")
                    
                    // Yazdır
                    if (editedImageBase64 != null) {
                        Log.d(TAG, "🖼️ Görsel yazdırılıyor...")
                        
                        // ✅ REACT BLE İLE YAZDIR (öncelik)
                        var success = false
                        if (reactBLE.isConnected()) {
                            Log.d(TAG, "🔶 React BLE kullanılıyor (anasayfa mantığı)")
                            
                            // Base64'ü decode et ve render et (Native BLE engine'deki gibi)
                            val imageBytes = try {
                                // Prefix temizle
                                var cleanBase64 = editedImageBase64
                                if (editedImageBase64.contains(",")) {
                                    cleanBase64 = editedImageBase64.split(",")[1]
                                }
                                android.util.Base64.decode(cleanBase64, android.util.Base64.DEFAULT)
                            } catch (e: Exception) {
                                Log.e(TAG, "❌ Base64 decode hatası: ${e.message}")
                                throw Exception("Base64 decode hatası")
                            }
                            
                            val bitmap = android.graphics.BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
                            if (bitmap == null) {
                                throw Exception("Bitmap decode hatası")
                            }
                            
                            // Ölçeklendir ve dither uygula (Native BLE engine'deki gibi)
                            val scaledBitmap = if (bitmap.width != 384) {
                                val scale = 384f / bitmap.width
                                val newHeight = (bitmap.height * scale).toInt()
                                android.graphics.Bitmap.createScaledBitmap(bitmap, 384, newHeight, true)
                            } else {
                                bitmap
                            }
                            
                            // Dithering uygula (basit threshold)
                            val ditheredBitmap = applySimpleDithering(scaledBitmap)
                            
                            // Bitmap'i byte array'e çevir
                            val printBytes = bitmapToByteArray(ditheredBitmap)
                            val rowCount = ditheredBitmap.height
                            
                            // React BLE ile yazdır
                            success = reactBLE.printImage(
                                printBytes,
                                rowCount,
                                density = stSettings.density,
                                rowDelayMs = stSettings.rowDelayMs,
                                chunkDelayMs = stSettings.chunkDelayMs
                            )
                            
                            // Cleanup
                            if (ditheredBitmap != scaledBitmap) ditheredBitmap.recycle()
                            if (scaledBitmap != bitmap) scaledBitmap.recycle()
                            bitmap.recycle()
                        }
                        
                        // Fallback: Native BLE
                        if (!success && blePrintEngine.isConnected()) {
                            Log.d(TAG, "🔷 Native BLE kullanılıyor (fallback)")
                            success = blePrintEngine.printImage(
                                editedImageBase64,
                                intensity = stSettings.density,
                                rowDelayMs = stSettings.rowDelayMs,
                                chunkDelayMs = stSettings.chunkDelayMs
                            )
                        }
                        
                        if (!success) {
                            throw Exception("Görsel yazdırma başarısız")
                        }
                        
                        Log.d(TAG, "✅ Görsel yazdırıldı")
                    } else if (bannerText != null && bannerText.isNotEmpty()) {
                        Log.d(TAG, "📢 Pankart yazdırılıyor: $bannerText")
                        
                        // React BLE ile yazdır (öncelik)
                        var success = false
                        if (reactBLE.isConnected()) {
                            success = reactBLE.printText("$bannerText\n\n")
                        }
                        
                        // Fallback: Native BLE
                        if (!success && blePrintEngine.isConnected()) {
                            success = blePrintEngine.printText("$bannerText\n\n")
                        }
                        
                        if (!success) {
                            throw Exception("Pankart yazdırma başarısız")
                        }
                        
                        Log.d(TAG, "✅ Pankart yazdırıldı")
                    }
                    
                    // Status'u "completed" yap
                    firestore?.collection("donations")?.document(donationId)
                        ?.update(mapOf(
                            "status" to "completed",
                            "printedAt" to com.google.firebase.Timestamp.now().toDate().toString(),
                            "updatedAt" to com.google.firebase.Timestamp.now()
                        ))
                    
                    Log.d(TAG, "✅ Yazdırma tamamlandı: $donationId")
                    
                    // Başarı bildirimi (audioBase64 varsa onu çal, yoksa mission'a göre ses)
                    showSuccessNotification(donorName, amount, missionTitle, audioBase64)
                    
                } catch (e: Exception) {
                    Log.e(TAG, "❌ İşlem hatası: ${e.message}", e)
                    
                    // Hata durumunda status'u güncelle
                    firestore?.collection("donations")?.document(donationId)
                        ?.update(mapOf(
                            "status" to "error",
                            "errorMessage" to e.message
                        ))
                    
                    // HATA BİLDİRİMİ
                    try {
                        val donorName = donationDoc?.getString("donorName") ?: "Anonim"
                        val missionTitle = donationDoc?.getString("missionTitle")
                        showErrorNotification(donorName, e.message ?: "Bilinmeyen hata", missionTitle)
                    } catch (notifError: Exception) {
                        Log.e(TAG, "❌ Hata bildirimi gösterilemedi: ${notifError.message}")
                        // Fallback: Genel hata bildirimi
                        showErrorNotification("Bağış", e.message ?: "Bilinmeyen hata", null)
                    }
                }
                
                // Bir sonraki için bekle
                delay(3000)
            }
            } finally {
                // ✅ THREAD-SAFE: isPrinting'i serbest bırak (MUTLAKA)
                synchronized(this@PowerfulBackgroundService) {
                    isPrinting = false
                    Log.d(TAG, "✅ isPrinting = false (finally bloğu)")
                }
                updateNotification("✅ Kuyruk boş")
            }
        }
    }
    
    /**
     * Son bağlanan cihazın adresini al - SABİT ADRES + KAYITLI ADRES
     */
    private fun getLastConnectedDevice(): String? {
        // ✅ SABİT YAZICI ADRESİ - Tek yazıcı kullanıldığı için
        val HARDCODED_PRINTER_ADDRESS = "48:0F:57:3E:60:77"
        
        // Önce Capacitor Preferences'tan oku (React tarafından kaydedilmiş)
        val capacitorPrefs = getSharedPreferences("CapacitorStorage", Context.MODE_PRIVATE)
        val capacitorAddress = capacitorPrefs.getString("last_device_address", null)
        
        if (capacitorAddress != null) {
            Log.d(TAG, "✅ Kayıtlı cihaz adresi bulundu: $capacitorAddress")
            return capacitorAddress
        }
        
        // Kayıtlı adres yoksa sabit adresi kullan
        Log.d(TAG, "⚠️ Kayıtlı adres yok, sabit adres kullanılıyor: $HARDCODED_PRINTER_ADDRESS")
        return HARDCODED_PRINTER_ADDRESS
    }
    
    /**
     * ST ayarlarını al
     */
    private fun getSTSettings(): STSettings {
        val prefs = getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        val stSettingsJson = prefs.getString("stSettings", null)
        
        return if (stSettingsJson != null) {
            try {
                // JSON'dan parse et
                val json = org.json.JSONObject(stSettingsJson)
                val imagePrintSettings = json.getJSONObject("imagePrintSettings")
                
                STSettings(
                    rowDelayMs = imagePrintSettings.optInt("rowDelayMs", 0),
                    chunkDelayMs = imagePrintSettings.optInt("chunkDelayMs", 0),
                    density = imagePrintSettings.optInt("density", 70),
                    threshold = imagePrintSettings.optInt("threshold", 128),
                    ditherAlgorithm = imagePrintSettings.optString("ditherAlgorithm", "floyd-steinberg")
                )
            } catch (e: Exception) {
                Log.e(TAG, "ST ayarları parse hatası: ${e.message}")
                STSettings() // Default
            }
        } else {
            Log.d(TAG, "⚠️ ST ayarları bulunamadı, default değerler kullanılıyor")
            STSettings() // Default
        }
    }
    
    /**
     * ST ayarları data class
     */
    data class STSettings(
        val rowDelayMs: Int = 0,
        val chunkDelayMs: Int = 0,
        val density: Int = 70,
        val threshold: Int = 128,
        val ditherAlgorithm: String = "floyd-steinberg"
    )
    
    /**
     * Bildirim sesi çal
     */
    private fun playNotificationSound() {
        try {
            val notification: Uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val ringtone = RingtoneManager.getRingtone(applicationContext, notification)
            ringtone.play()
            Log.d(TAG, "🔔 Bildirim sesi çalındı")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ses çalma hatası: ${e.message}", e)
        }
    }
    
    /**
     * 🎵 SES ÇALMA SİSTEMİ - Mission Title'a Göre Farklı Sesler
     * Sesler sırayla çalır, üst üste binmez
     */
    private var lastSoundTime = 0L
    private val SOUND_DELAY = 2000L // 2 saniye minimum aralık
    
    private fun playSoundForMission(missionTitle: String?, soundType: String) {
        // Ses çalma aralığı kontrolü (üst üste binmesin)
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastSoundTime < SOUND_DELAY) {
            Log.d(TAG, "⏭️ Ses atlandı (çok yakın: ${currentTime - lastSoundTime}ms)")
            return
        }
        lastSoundTime = currentTime
        
        try {
            val soundResId = when (soundType) {
                "donation" -> {
                    // Yeni bağış geldi sesi
                    Log.d(TAG, "🎵 Ses tipi: DONATION → bagisgeldi.wav")
                    R.raw.bagisgeldi
                }
                "printing" -> {
                    // Yazdırılıyor sesi
                    Log.d(TAG, "🎵 Ses tipi: PRINTING → yazdiriliyor.wav")
                    R.raw.yazdiriliyor
                }
                "success" -> {
                    // ✅ BAĞIŞ YAZDIRILDI SESİ - Tüm başarılı yazdırmalar için
                    Log.d(TAG, "🎵 Ses tipi: SUCCESS → bagisyazdirildi.mp3")
                    R.raw.bagisyazdirildi
                }
                "error" -> {
                    // Hata sesi
                    Log.d(TAG, "🎵 Ses tipi: ERROR → error.mp3")
                    R.raw.error
                }
                else -> return
            }
            
            // ✅ AUDIO MANAGER - Ses odağı için
            val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            
            // MediaPlayer ile ses çal
            Log.d(TAG, "🎵 Ses çalınıyor: soundType=$soundType, mission=$missionTitle, resId=$soundResId")
            val mediaPlayer = MediaPlayer.create(this, soundResId)
            
            // ✅ AUDIO FOCUS REQUEST - Android 8.0+ için
            val audioFocusRequest = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .build()
            } else {
                null
            }
            
            // ✅ AUDIO FOCUS AL
            val focusResult = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioFocusRequest != null) {
                audioManager.requestAudioFocus(audioFocusRequest)
            } else {
                @Suppress("DEPRECATION")
                audioManager.requestAudioFocus(
                    null,
                    AudioManager.STREAM_NOTIFICATION,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                )
            }
            
            if (focusResult == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                Log.d(TAG, "✅ Audio focus alındı (mission ses)")
            }
            
            mediaPlayer?.apply {
                setOnCompletionListener { mp ->
                    // ✅ AUDIO FOCUS BIRAK
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioFocusRequest != null) {
                        audioManager.abandonAudioFocusRequest(audioFocusRequest)
                    } else {
                        @Suppress("DEPRECATION")
                        audioManager.abandonAudioFocus(null)
                    }
                    
                    mp.release()
                    Log.d(TAG, "🎵 Ses tamamlandı ve serbest bırakıldı")
                }
                setOnErrorListener { mp, what, extra ->
                    Log.e(TAG, "❌ Ses çalma hatası: what=$what, extra=$extra")
                    
                    // ✅ AUDIO FOCUS BIRAK
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioFocusRequest != null) {
                        audioManager.abandonAudioFocusRequest(audioFocusRequest)
                    } else {
                        @Suppress("DEPRECATION")
                        audioManager.abandonAudioFocus(null)
                    }
                    
                    mp.release()
                    true
                }
                start()
                Log.d(TAG, "🎵 Ses çalınıyor: $soundType (mission: $missionTitle) - AUDIO FOCUS AKTİF")
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ses çalma hatası: ${e.message}")
        }
    }
    
    /**
     * 🎤 BAĞIŞ SESİNİ ÇAL (Base64 Audio) - RAW BLUETOOTH SOCKET İLE
     * Bağışla birlikte gelen ses dosyasını çalar (1 kere)
     * ✅ RawAudioDonationPlayer kullanır - Düşük seviye L2CAP socket ile direkt A2DP
     * ✅ Sistem A2DP profili KULLANILMAZ - sistem routing değişmez
     * ✅ Diğer uygulamalar etkilenmez - telefon hoparlöründen çalmaya devam eder
     */
    private fun playDonationAudio(audioBase64: String) {
        try {
            Log.d(TAG, "🎤 Bağış sesi çalınıyor (RawAudioDonationPlayer ile)...")
            
            // Base64'ü decode et
            val audioBytes = android.util.Base64.decode(
                audioBase64.substringAfter("base64,"), // "data:audio/wav;base64," kısmını atla
                android.util.Base64.DEFAULT
            )
            
            // Geçici dosya oluştur
            val tempFile = java.io.File.createTempFile("donation_audio", ".wav", cacheDir)
            tempFile.writeBytes(audioBytes)
            
            // ✅ RAW AUDIO PLAYER İLE ÇAL
            // URL olarak geçici dosya yolunu kullan
            val fileUrl = "file://${tempFile.absolutePath}"
            rawAudioPlayer.playDonation(fileUrl)
            
            Log.d(TAG, "🎤 Bağış sesi başlatıldı (${audioBytes.size} bytes) - RawAudioDonationPlayer ile")
            
            // Not: Dosya temizleme player tarafından yapılmıyor,
            // ancak geçici dosya olduğu için sistem otomatik temizler
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ Bağış sesi çalma hatası: ${e.message}", e)
        }
    }
    
    /**
     * Yeni bağış bildirimi göster + SES
     * ✅ HER ZAMAN BİLDİRİM SESİ ÇAL (bagisgeldi.wav)
     * ✅ audioBase64 varsa: Bildirim sesi + Özel ses (ikisi de çalar)
     */
    private fun showDonationNotification(donorName: String, amount: Double, missionTitle: String?, audioBase64: String? = null) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        
        val title = "Yeni Bağış"
        val text = if (missionTitle != null) {
            "$donorName • $amount ₺ • $missionTitle"
        } else {
            "$donorName • $amount ₺"
        }
        
        // ✅ SESLİ BAĞIŞ KONTROLÜ
        val hasSoundFile = audioBase64 != null && audioBase64.isNotEmpty()
        
        val notificationBuilder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setVibrate(longArrayOf(0, 500, 200, 500))
        
        // ✅ HER ZAMAN BİLDİRİM SESİ EKLE (kanal ayarını kullan)
        // Notification channel'da zaten ses tanımlı, burada null geçmeyelim
        Log.d(TAG, "🔔 Yeni bağış bildirimi - bildirim sesi çalacak")
        
        notificationManager.notify(System.currentTimeMillis().toInt(), notificationBuilder.build())
        
        // ✅ ÖZEL SES ÇAL (bagisgeldi.wav) - HER ZAMAN
        playSoundForMission(missionTitle, "donation")
        
        // ✅ EĞER ÖZEL SES DOSYASI VARSA ONU DA ÇAL (biraz sonra)
        if (hasSoundFile) {
            Log.d(TAG, "🎵 Özel ses dosyası var, 2 saniye sonra çalınacak")
            // 2 saniye bekle (bildirim sesi bitsin)
            serviceScope.launch {
                delay(2000)
                playDonationAudio(audioBase64!!)
            }
        }
    }
    
    /**
     * Yazdırılıyor bildirimi göster + SES
     */
    private fun showPrintingNotification(donorName: String, amount: Double, missionTitle: String?) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        
        val title = "Yazdırılıyor"
        val text = if (missionTitle != null) {
            "$donorName • $amount ₺ • $missionTitle"
        } else {
            "$donorName • $amount ₺"
        }
        
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        
        notificationManager.notify(System.currentTimeMillis().toInt(), notification)
        
        // Ses çal
        playSoundForMission(missionTitle, "printing")
    }
    
    /**
     * Başarılı yazdırma bildirimi göster + ÖZEL SES veya MISSION'A GÖRE SES
     */
    private fun showSuccessNotification(donorName: String, amount: Double, missionTitle: String?, audioBase64: String? = null) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        
        val title = "Yazdırma Başarılı"
        val text = if (missionTitle != null) {
            "$donorName • $amount ₺ • $missionTitle"
        } else {
            "$donorName • $amount ₺"
        }
        
        val notification = NotificationCompat.Builder(this, CHANNEL_ID_SUCCESS)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_upload_done)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
        
        notificationManager.notify(System.currentTimeMillis().toInt(), notification)
        Log.d(TAG, "✅ Başarı bildirimi gösterildi (mission: $missionTitle)")
        
        // ✅ ÖNCE audioBase64 KONTROL ET, VARSA ONU ÇAL
        if (audioBase64 != null && audioBase64.isNotEmpty()) {
            Log.d(TAG, "🎵 Özel ses çalınıyor (audioBase64 var)")
            playDonationAudio(audioBase64)
        } else {
            // audioBase64 yoksa mission'a göre default ses çal
            Log.d(TAG, "🎵 Default ses çalınıyor (audioBase64 yok)")
            playSoundForMission(missionTitle, "success")
        }
    }
    
    /**
     * Hata bildirimi göster + SES
     */
    private fun showErrorNotification(donorName: String, errorMessage: String, missionTitle: String?) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        
        val title = "Yazdırma Hatası"
        val text = "$donorName • $errorMessage"
        val bigText = if (missionTitle != null) {
            "$donorName • $errorMessage • $missionTitle"
        } else {
            "$donorName • $errorMessage"
        }
        
        val notification = NotificationCompat.Builder(this, CHANNEL_ID_ERROR)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_ERROR)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setStyle(NotificationCompat.BigTextStyle()
                .bigText(bigText))
            .build()
        
        notificationManager.notify(System.currentTimeMillis().toInt(), notification)
        Log.e(TAG, "❌ Hata bildirimi gösterildi")
        
        // Hata sesi çal
        playSoundForMission(missionTitle, "error")
    }
    
    /**
     * WakeLock al - CPU'yu uyanık tut
     * PARTIAL_WAKE_LOCK: Ekran kapalıyken bile CPU çalışır
     * HIGH_PERFORMANCE: CPU tam güçte çalışır (throttle yok)
     * ✅ SCREEN_DIM_WAKE_LOCK: Ekranı loş açık tutar (throttle'ı tamamen önler)
     */
    private fun acquireWakeLock() {
        try {
            val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
            
            // ✅ MAXIMUM GÜÇLÜ WAKELOCK
            // PARTIAL_WAKE_LOCK + SCREEN_DIM_WAKE_LOCK + ON_AFTER_RELEASE
            // Bu kombinasyon Android'in throttle'ını TAMAMEN önler
            @Suppress("DEPRECATION")
            val wakeLockFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // Android 12+: PARTIAL + ON_AFTER_RELEASE
                PowerManager.PARTIAL_WAKE_LOCK or 
                PowerManager.ON_AFTER_RELEASE or
                PowerManager.ACQUIRE_CAUSES_WAKEUP
            } else {
                // Android 11-: PARTIAL + SCREEN_DIM (deprecated ama çok güçlü)
                PowerManager.PARTIAL_WAKE_LOCK or 
                PowerManager.SCREEN_DIM_WAKE_LOCK or
                PowerManager.ACQUIRE_CAUSES_WAKEUP
            }
            
            wakeLock = powerManager.newWakeLock(
                wakeLockFlags,
                "PowerfulService::MaxPowerWakeLock"
            ).apply {
                // Timeout OLMADAN acquire - süresiz
                // setReferenceCounted(false) - Birden fazla acquire/release'e izin ver
                setReferenceCounted(false)
                acquire()
                Log.d(TAG, "✅ MAXIMUM POWER WakeLock alındı (süresiz)")
                Log.d(TAG, "   → CPU + EKRAN kilitleme ekranında bile FULL POWER")
                Log.d(TAG, "   → Android throttle TAMAMEN devre dışı")
            }
            
            // ✅ WiFi Lock da ekle (Bluetooth stabilitesi için)
            acquireWifiLock()
            
            // Pil optimizasyonunu kontrol et
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                val isIgnoringBatteryOptimizations = pm.isIgnoringBatteryOptimizations(packageName)
                
                if (!isIgnoringBatteryOptimizations) {
                    Log.w(TAG, "⚠️ Pil optimizasyonu AÇIK - Servis arka planda öldürülebilir!")
                    Log.w(TAG, "   → Ayarlar > Uygulamalar > PrintPro > Pil > Sınırsız")
                } else {
                    Log.d(TAG, "✅ Pil optimizasyonu KAPALI - Servis korunuyor")
                }
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ WakeLock hatası: ${e.message}", e)
        }
    }
    
    /**
     * ✅ WiFi Lock ekle - Bluetooth stabilitesi için
     */
    private fun acquireWifiLock() {
        try {
            val wifiManager = applicationContext.getSystemService(Context.WIFI_SERVICE) as android.net.wifi.WifiManager
            
            if (wifiLock == null) {
                wifiLock = wifiManager.createWifiLock(
                    android.net.wifi.WifiManager.WIFI_MODE_FULL_HIGH_PERF,
                    "PowerfulService::WifiLock"
                )
            }
            
            if (wifiLock?.isHeld == false) {
                wifiLock?.acquire()
                Log.d(TAG, "✅ WiFi Lock alındı - Bluetooth stabilitesi artırıldı")
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ WiFi Lock hatası: ${e.message}", e)
        }
    }
    
    private fun releaseWifiLock() {
        try {
            if (wifiLock?.isHeld == true) {
                wifiLock?.release()
                Log.d(TAG, "✅ WiFi Lock serbest bırakıldı")
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ WiFi Lock release hatası: ${e.message}", e)
        }
    }
    
    private fun releaseWakeLock() {
        try {
            wakeLock?.let {
                if (it.isHeld) {
                    it.release()
                    Log.d(TAG, "✅ WakeLock serbest bırakıldı")
                }
            }
            
            // WiFi Lock'u da serbest bırak
            releaseWifiLock()
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ WakeLock release hatası: ${e.message}", e)
        }
    }
    
    
    /**
     * ✅ PİL OPTİMİZASYONUNU DEVRE DIŞI BIRAK (OTOMATIK)
     * Kullanıcıdan izin iste
     */
    private fun requestBatteryOptimizationExemption() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            val packageName = packageName
            
            if (!pm.isIgnoringBatteryOptimizations(packageName)) {
                Log.w(TAG, "⚠️ Pil optimizasyonu AÇIK - Kullanıcıdan izin isteniyor...")
                
                try {
                    val intent = Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = android.net.Uri.parse("package:$packageName")
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    startActivity(intent)
                    Log.d(TAG, "✅ Pil optimizasyonu izin ekranı açıldı")
                } catch (e: Exception) {
                    Log.e(TAG, "❌ Pil optimizasyonu izin hatası: ${e.message}")
                    
                    // Fallback: Ayarlar sayfasını aç
                    try {
                        val intent = Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        startActivity(intent)
                        Log.d(TAG, "✅ Pil optimizasyonu ayarlar sayfası açıldı")
                    } catch (e2: Exception) {
                        Log.e(TAG, "❌ Ayarlar sayfası açma hatası: ${e2.message}")
                    }
                }
            } else {
                Log.d(TAG, "✅ Pil optimizasyonu ZATEN KAPALI")
            }
        }
    }
    
    /**
     * ✅ OVERLAY İZNİ KONTROL ET
     * Diğer uygulamaların üzerinde gösterme izni
     */
    private fun checkOverlayPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (!android.provider.Settings.canDrawOverlays(this)) {
                Log.w(TAG, "⚠️ Overlay izni YOK - Kullanıcıdan izin isteniyor...")
                
                try {
                    val intent = Intent(
                        android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        android.net.Uri.parse("package:$packageName")
                    ).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    startActivity(intent)
                    Log.d(TAG, "✅ Overlay izin ekranı açıldı")
                } catch (e: Exception) {
                    Log.e(TAG, "❌ Overlay izin hatası: ${e.message}")
                }
            } else {
                Log.d(TAG, "✅ Overlay izni VAR")
            }
        }
    }
    
    private fun stopService() {
        Log.d(TAG, "🛑 Servis tamamen durduruluyor...")
        
        // Raw audio player'ı temizle
        try {
            rawAudioPlayer.release()
            Log.d(TAG, "✅ Raw audio player temizlendi")
        } catch (e: Exception) {
            Log.e(TAG, "⚠️ Raw audio player temizleme hatası: ${e.message}")
        }
        
        // BLE Print engine'i kapat
        blePrintEngine.disconnect()
        
        // Dinleyiciyi durdur
        firestoreListener?.remove()
        firestoreListener = null
        
        // Coroutine'leri iptal et
        serviceScope.cancel()
        
        // WakeLock'u serbest bırak
        releaseWakeLock()
        
        // ✅ WorkManager'ı iptal et (periyodik kontrolleri durdur)
        try {
            PrinterWorkManager.cancelPeriodicWatch(this)
            Log.d(TAG, "✅ WorkManager iptal edildi")
        } catch (e: Exception) {
            Log.e(TAG, "⚠️ WorkManager iptal hatası: ${e.message}")
        }
        
        // Ayarları temizle
        getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, false)
            .apply()
        
        Log.d(TAG, "✅ Servis durduruldu - Pil tasarrufu aktif")
        
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }
    
    private fun isAutoPrintEnabled(): Boolean {
        // ✅ REACT'TEN AYARI OKU (localStorage -> SharedPreferences)
        // React: localStorage.setItem('stAutoPrintEnabled', 'true')
        // Capacitor Preferences bunu SharedPreferences'a kaydeder
        
        val capacitorPrefs = getSharedPreferences("CapacitorStorage", Context.MODE_PRIVATE)
        val reactAutoPrint = capacitorPrefs.getString("stAutoPrintEnabled", null)
        
        if (reactAutoPrint != null) {
            val enabled = reactAutoPrint == "true"
            Log.d(TAG, "✅ React'ten otomatik yazdırma ayarı okundu: $enabled")
            return enabled
        }
        
        // Fallback: Kendi ayarımızı kontrol et
        val ownPrefs = getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val enabled = ownPrefs.getBoolean(KEY_AUTO_PRINT, true) // Default: true
        Log.d(TAG, "⚠️ React ayarı yok, kendi ayar kullanılıyor: $enabled")
        return enabled
    }
    
    /**
     * 3 farklı bildirim kanalı oluştur
     * 1. Ana servis kanalı (sessiz)
     * 2. Başarılı yazdırma kanalı (başarı sesi)
     * 3. Hata kanalı (uyarı sesi)
     */
    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(NotificationManager::class.java)
            
            // 1. Ana servis kanalı (sessiz, sürekli gösterilir)
            val serviceChannel = NotificationChannel(
                CHANNEL_ID,
                "Arka Plan Servisi",
                NotificationManager.IMPORTANCE_LOW // Sessiz
            ).apply {
                description = "Arka planda Firebase dinleme servisi"
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setSound(null, null) // Sessiz
            }
            
            // 2. Başarılı yazdırma kanalı (başarı sesi)
            val successChannel = NotificationChannel(
                CHANNEL_ID_SUCCESS,
                "Yazdırma Başarılı",
                NotificationManager.IMPORTANCE_HIGH // Yüksek öncelik
            ).apply {
                description = "Başarılı yazdırma bildirimleri"
                setShowBadge(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 300, 100, 300) // Çift titreşim
                // Başarı sesi (default notification)
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    null
                )
            }
            
            // 3. Hata kanalı (uyarı sesi)
            val errorChannel = NotificationChannel(
                CHANNEL_ID_ERROR,
                "Yazdırma Hatası",
                NotificationManager.IMPORTANCE_HIGH // Yüksek öncelik
            ).apply {
                description = "Yazdırma hata bildirimleri"
                setShowBadge(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 200, 500, 200, 500) // Üçlü titreşim
                // Hata sesi (alarm)
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                    null
                )
            }
            
            notificationManager.createNotificationChannel(serviceChannel)
            notificationManager.createNotificationChannel(successChannel)
            notificationManager.createNotificationChannel(errorChannel)
            
            Log.d(TAG, "✅ 3 bildirim kanalı oluşturuldu")
        }
    }
    
    private fun buildNotification(text: String): Notification {
        val openAppIntent = packageManager
            .getLaunchIntentForPackage(packageName)
            ?.let { PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE) }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("🔥 Güçlü Arka Plan Servisi")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
    }
    
    private fun updateNotification(text: String) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, buildNotification(text))
    }
}

    /**
     * Basit dithering (threshold-based)
     */
    private fun applySimpleDithering(bitmap: android.graphics.Bitmap): android.graphics.Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val result = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
        
        for (y in 0 until height) {
            for (x in 0 until width) {
                val pixel = bitmap.getPixel(x, y)
                val gray = (android.graphics.Color.red(pixel) + 
                           android.graphics.Color.green(pixel) + 
                           android.graphics.Color.blue(pixel)) / 3
                
                val bw = if (gray > 128) android.graphics.Color.WHITE else android.graphics.Color.BLACK
                result.setPixel(x, y, bw)
            }
        }
        
        return result
    }
    
    /**
     * Bitmap'i byte array'e çevir (yazıcı formatı)
     */
    private fun bitmapToByteArray(bitmap: android.graphics.Bitmap): ByteArray {
        val width = bitmap.width
        val height = bitmap.height
        val bytesPerRow = width / 8
        val result = ByteArray(height * bytesPerRow)
        
        for (y in 0 until height) {
            for (x in 0 until width step 8) {
                var byte = 0
                for (bit in 0 until 8) {
                    val pixel = bitmap.getPixel(x + bit, y)
                    val isBlack = android.graphics.Color.red(pixel) < 128
                    if (isBlack) {
                        byte = byte or (1 shl (7 - bit))
                    }
                }
                result[y * bytesPerRow + x / 8] = byte.toByte()
            }
        }
        
        return result
    }
