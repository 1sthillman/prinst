package com.mxw01.printpro.youtube

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.media.MediaPlayer
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.*
import java.io.File

class YouTubeLiveMonitorService : Service() {

    companion object {
        const val ACTION_START = "com.mxw01.printpro.START_YOUTUBE_MONITOR"
        const val ACTION_STOP  = "com.mxw01.printpro.STOP_YOUTUBE_MONITOR"

        const val EXTRA_URL     = "extra_url"
        const val EXTRA_USER_ID = "extra_user_id"

        const val BROADCAST_STATUS     = "com.mxw01.printpro.YOUTUBE_STATUS"
        const val BROADCAST_SUPERCHAT  = "com.mxw01.printpro.YOUTUBE_SUPERCHAT"
        const val BROADCAST_NORMALCHAT = "com.mxw01.printpro.YOUTUBE_NORMALCHAT"
        const val BROADCAST_ERROR      = "com.mxw01.printpro.YOUTUBE_ERROR"

        const val NOTIF_ID   = 9001
        const val CHANNEL_ID = "youtube_monitor"

        private const val MAX_RETRY = 5
        private const val RETRY_DELAY_MS = 15_000L
        private const val MIN_POLL_INTERVAL_MS = 4_000L
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var monitorJob: Job? = null
    private val scraper = YouTubeScraper()
    private val firebaseManager = FirebaseBalanceManager()
    private var mediaPlayer: MediaPlayer? = null

    private var sessionId   = ""
    private var totalToday  = 0.0
    private var chatCount   = 0

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        initializeDonationSound()
    }

    private fun initializeDonationSound() {
        try {
            // Önce kopyalanmış ses dosyasını dene (internal storage)
            val customSoundFile = File(filesDir, "sounds/donation_sound.mp3")
            
            if (customSoundFile.exists()) {
                android.util.Log.d("YouTubeMonitor", "🔊 Custom ses dosyası bulundu: ${customSoundFile.absolutePath}")
                mediaPlayer = MediaPlayer().apply {
                    setDataSource(customSoundFile.absolutePath)
                    prepare()
                    setVolume(1.0f, 1.0f)
                }
                android.util.Log.d("YouTubeMonitor", "🔊 Custom bağış sesi hazırlandı")
            } else {
                // Fallback: varsayılan assets'ten ses
                android.util.Log.d("YouTubeMonitor", "🔊 Custom ses yok, varsayılan ses kullanılıyor")
                val assetFileDescriptor = assets.openFd("donation_sound.mp3")
                mediaPlayer = MediaPlayer().apply {
                    setDataSource(assetFileDescriptor.fileDescriptor, assetFileDescriptor.startOffset, assetFileDescriptor.length)
                    assetFileDescriptor.close()
                    prepare()
                    setVolume(1.0f, 1.0f)
                }
                android.util.Log.d("YouTubeMonitor", "🔊 Varsayılan bağış sesi hazırlandı")
            }
        } catch (e: Exception) {
            android.util.Log.e("YouTubeMonitor", "❌ Ses yükleme hatası: ${e.message}")
            // Son çare: sistem notification sesi
            try {
                mediaPlayer = MediaPlayer.create(this, android.provider.Settings.System.DEFAULT_NOTIFICATION_URI)
                android.util.Log.d("YouTubeMonitor", "🔊 Sistem notification sesi kullanılıyor")
            } catch (fallbackException: Exception) {
                android.util.Log.e("YouTubeMonitor", "❌ Sistem sesi de yüklenemedi: ${fallbackException.message}")
            }
        }
    }

    private fun playDonationSound() {
        try {
            // Ses değiştirilmişse yeniden yükle
            val customSoundFile = File(filesDir, "sounds/donation_sound.mp3")
            
            if (customSoundFile.exists() && customSoundFile.lastModified() > (mediaPlayer?.let { 0L } ?: 0L)) {
                android.util.Log.d("YouTubeMonitor", "🔄 Ses dosyası güncellenmiş, yeniden yükleniyor...")
                mediaPlayer?.release()
                initializeDonationSound()
            }
            
            mediaPlayer?.let { player ->
                if (player.isPlaying) {
                    player.stop()
                    player.reset()
                    
                    // Ses dosyasını yeniden yükle
                    if (customSoundFile.exists()) {
                        player.setDataSource(customSoundFile.absolutePath)
                    } else {
                        val assetFileDescriptor = assets.openFd("donation_sound.mp3")
                        player.setDataSource(assetFileDescriptor.fileDescriptor, assetFileDescriptor.startOffset, assetFileDescriptor.length)
                        assetFileDescriptor.close()
                    }
                    player.prepare()
                }
                player.start()
                android.util.Log.d("YouTubeMonitor", "🔊 Bağış sesi çalındı")
            } ?: run {
                android.util.Log.w("YouTubeMonitor", "⚠️ MediaPlayer null, yeniden başlatılıyor...")
                initializeDonationSound()
                mediaPlayer?.start()
            }
        } catch (e: Exception) {
            android.util.Log.e("YouTubeMonitor", "❌ Bağış sesi çalınamadı: ${e.message}")
            // Fallback: sistem notification sesi çal
            try {
                val notificationUri = android.provider.Settings.System.DEFAULT_NOTIFICATION_URI
                val fallbackPlayer = MediaPlayer.create(this, notificationUri)
                fallbackPlayer?.start()
                fallbackPlayer?.setOnCompletionListener { it.release() }
                android.util.Log.d("YouTubeMonitor", "🔊 Fallback notification sesi çalındı")
            } catch (fallbackException: Exception) {
                android.util.Log.e("YouTubeMonitor", "❌ Fallback ses de çalınamadı: ${fallbackException.message}")
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // ÖNCE startForeground çağır (Android 8+ zorunlu)
        startForeground(NOTIF_ID, buildNotification("Başlatılıyor..."))
        
        when (intent?.action) {
            ACTION_START -> {
                val url = intent.getStringExtra(EXTRA_URL)
                if (url == null) {
                    android.util.Log.e("YouTubeMonitor", "URL null, servis durduruluyor")
                    stopSelf()
                    return START_NOT_STICKY
                }
                
                // Kullanıcı ID'si al - yoksa anonim giriş yap
                var userId = intent.getStringExtra(EXTRA_USER_ID)
                    ?: FirebaseAuth.getInstance().currentUser?.uid
                
                if (userId == null) {
                    android.util.Log.w("YouTubeMonitor", "Kullanıcı girişi yok - anonim giriş yapılıyor...")
                    
                    // Anonim giriş yap (senkron değil ama hemen başlat)
                    FirebaseAuth.getInstance().signInAnonymously()
                        .addOnSuccessListener { result ->
                            android.util.Log.i("YouTubeMonitor", "✓ Anonim giriş başarılı: ${result.user?.uid}")
                        }
                        .addOnFailureListener { e ->
                            android.util.Log.e("YouTubeMonitor", "❌ Anonim giriş başarısız: ${e.message}")
                        }
                    
                    // Geçici ID ile devam et (Firebase işlemleri başarısız olabilir ama chat çalışır)
                    userId = "temp_${System.currentTimeMillis()}"
                }

                startMonitoring(url, userId)
            }
            ACTION_STOP -> stopSelf()
        }
        return START_STICKY
    }

    private fun startMonitoring(url: String, userId: String) {
        updateNotification("Bağlanıyor...")

        monitorJob = scope.launch {
            android.util.Log.d("YouTubeMonitor", "🚀 Monitoring başladı - URL: $url")
            broadcastStatus("URL çözümleniyor...")

            val parsed = LiveUrlParser.parse(url)
            android.util.Log.d("YouTubeMonitor", "📋 Parse sonucu - valid: ${parsed.isValid}, videoId: ${parsed.videoId}, handle: ${parsed.handle}, channelId: ${parsed.channelId}")
            
            if (!parsed.isValid) {
                android.util.Log.e("YouTubeMonitor", "❌ Geçersiz URL")
                broadcastError("Geçersiz YouTube URL'i")
                stopSelf()
                return@launch
            }

            val videoId = scraper.resolveVideoId(parsed)
            if (videoId == null) {
                android.util.Log.e("YouTubeMonitor", "❌ Video ID bulunamadı")
                broadcastError("Aktif canlı yayın bulunamadı")
                stopSelf()
                return@launch
            }
            
            android.util.Log.d("YouTubeMonitor", "✓ Video ID: $videoId")
            broadcastStatus("Canlı chat yükleniyor...")

            val pageData = fetchPageDataWithRetry(videoId)
            if (pageData == null) {
                android.util.Log.e("YouTubeMonitor", "❌ Page data alınamadı")
                broadcastError("Chat verileri alınamadı")
                stopSelf()
                return@launch
            }

            android.util.Log.d("YouTubeMonitor", "✓ Page data alındı - continuation: ${pageData.continuation.take(50)}...")
            broadcastStatus("Bağlandı ✓ İzleniyor...")
            updateNotification("Canlı yayın izleniyor | Bağış: ₺0.00")

            sessionId = firebaseManager.startSession(userId, url)
            android.util.Log.d("YouTubeMonitor", "✓ Session başlatıldı: $sessionId")

            var continuation = pageData.continuation
            var innertubeKey = pageData.innertubeKey
            var clientVersion = pageData.clientVersion
            var isFirstPoll = true
            var retryCount = 0

            while (isActive) {
                val result = scraper.pollLiveChat(continuation, innertubeKey, clientVersion)

                if (result == null) {
                    retryCount++
                    android.util.Log.w("YouTubeMonitor", "⚠️ Poll başarısız - retry: $retryCount/$MAX_RETRY")
                    
                    if (retryCount >= MAX_RETRY) {
                        android.util.Log.e("YouTubeMonitor", "❌ Max retry aşıldı, yeniden bağlanılıyor...")
                        broadcastError("Bağlantı kesildi ($retryCount deneme)")
                        val newPage = fetchPageDataWithRetry(videoId)
                        if (newPage != null) {
                            continuation = newPage.continuation
                            innertubeKey = newPage.innertubeKey
                            clientVersion = newPage.clientVersion
                            retryCount = 0
                            android.util.Log.d("YouTubeMonitor", "✓ Yeniden bağlandı")
                            broadcastStatus("Yeniden bağlandı ✓")
                        } else {
                            android.util.Log.e("YouTubeMonitor", "❌ Yeniden bağlanma başarısız, servis durduruluyor")
                            stopSelf()
                            return@launch
                        }
                    }
                    delay(RETRY_DELAY_MS)
                    continue
                }

                retryCount = 0

                if (!isFirstPoll) {
                    if (result.superChats.isNotEmpty()) {
                        android.util.Log.d("YouTubeMonitor", "💰 ${result.superChats.size} Super Chat bulundu")
                        for (superChat in result.superChats) {
                            processSuperChat(superChat, userId)
                        }
                    }
                    
                    if (result.normalChats.isNotEmpty()) {
                        android.util.Log.d("YouTubeMonitor", "💬 ${result.normalChats.size} Normal Chat bulundu")
                        for (normalChat in result.normalChats) {
                            processNormalChat(normalChat)
                        }
                    }
                }

                isFirstPoll = false

                if (result.nextContinuation != null) {
                    continuation = result.nextContinuation
                }

                delay(maxOf(result.timeoutMs, MIN_POLL_INTERVAL_MS))
            }
        }
    }

    private suspend fun fetchPageDataWithRetry(videoId: String): YouTubeScraper.PageData? {
        repeat(3) { attempt ->
            val data = scraper.fetchPageData(videoId)
            if (data != null) return data
            delay((attempt + 1) * 3000L)
        }
        return null
    }

    private suspend fun processSuperChat(event: YouTubePageParser.ScrapedSuperChat, userId: String) {
        android.util.Log.d("YouTubeMonitor", "🔄 processSuperChat başladı - Event: ${event.authorName}, Amount: ${event.amountText}, Type: ${event.type}")
        
        if (firebaseManager.isAlreadyProcessed(event.id)) {
            android.util.Log.w("YouTubeMonitor", "⚠️ Duplicate Super Chat ID: ${event.id}")
            return
        }

        android.util.Log.d("YouTubeMonitor", "💰 Super Chat işleniyor: ${event.authorName} - ${event.amountText} (${event.type})")
        android.util.Log.d("YouTubeMonitor", "💱 Converted amount: ${event.amountTL} TL")

        val result = firebaseManager.addBalance(
            userId          = userId,
            amountTL        = event.amountTL,
            authorName      = event.authorName,
            youtubeAmountDisplay = event.amountText,
            message         = event.message,
            currency        = "SCRAPED",
            superChatId     = event.id
        )

        android.util.Log.d("YouTubeMonitor", "🔄 Firebase result - Success: ${result.success}, Error: ${result.error}")

        if (result.success) {
            totalToday += event.amountTL
            chatCount++

            if (sessionId.isNotEmpty()) {
                firebaseManager.updateSessionStats(sessionId, event.amountTL, event.authorName)
            }

            // 🔊 BAĞIŞ SESİ ÇAL - Sadece sesli bağış değilse bildirim sesi çal
            // Sesli bağışlarda (message içinde ses varsa) bildirim sesi çalmasın
            val hasVoiceMessage = event.message.isNotEmpty() && !event.message.startsWith("[")
            if (!hasVoiceMessage) {
                android.util.Log.d("YouTubeMonitor", "🔊 Bildirim sesi çalınıyor (sesli bağış değil)...")
                playDonationSound()
            } else {
                android.util.Log.d("YouTubeMonitor", "🔇 Sesli bağış - bildirim sesi atlandı, sadece TTS çalacak")
            }

            // Broadcast gönder
            android.util.Log.d("YouTubeMonitor", "📡 Broadcast gönderiliyor...")
            sendBroadcast(Intent(BROADCAST_SUPERCHAT).apply {
                putExtra("author_name",    event.authorName)
                putExtra("amount_tl",      event.amountTL)
                putExtra("amount_display", event.amountText)
                putExtra("message",        event.message)
                putExtra("total_today",    totalToday)
                putExtra("count_today",    chatCount)
                putExtra("new_balance",    result.newBalance)
                putExtra("donation_type",  event.type) // superchat, supersticker, membership_gift
                putExtra("has_voice",      hasVoiceMessage) // Sesli bağış bilgisi
            })

            // Notification güncelle
            val typeText = when (event.type) {
                "supersticker" -> "Super Sticker"
                "membership_gift" -> "Üyelik Hediyesi"
                else -> "Super Chat"
            }
            
            updateNotification(
                "Toplam: ${CurrencyConverter.formatTRY(totalToday)} ($chatCount bağış) | Son: ${event.authorName} $typeText ${event.amountText}"
            )
            
            android.util.Log.d("YouTubeMonitor", "✅ $typeText işlendi: ${event.authorName} - ${CurrencyConverter.formatTRY(event.amountTL)}")
        } else {
            android.util.Log.e("YouTubeMonitor", "❌ Super Chat işlenemedi: ${result.error}")
        }
    }

    private fun processNormalChat(event: YouTubePageParser.ScrapedNormalChat) {
        // Üyelik yenileme durumunda otomatik bakiye ekle
        if (event.isMember && event.isRenewal) {
            android.util.Log.d("YouTubeMonitor", "🔄 Üyelik yenileme algılandı: ${event.authorName}")
            
            // Üyelik fiyatını Capacitor Preferences'tan al (varsayılan 15 TL)
            val prefs = getSharedPreferences("CapacitorStorage", MODE_PRIVATE)
            val membershipPriceStr = prefs.getString("membershipPrice", "15") ?: "15"
            val membershipPrice = membershipPriceStr.toDoubleOrNull() ?: 15.0
            
            android.util.Log.d("YouTubeMonitor", "💰 Üyelik fiyatı: $membershipPrice TL")
            
            // Üyelik yenileme için otomatik bakiye ekleme
            scope.launch {
                val userId = FirebaseAuth.getInstance().currentUser?.uid ?: return@launch
                
                val result = firebaseManager.addBalance(
                    userId = userId,
                    amountTL = membershipPrice,
                    authorName = event.authorName,
                    youtubeAmountDisplay = "Üyelik Yenileme",
                    message = event.message,
                    currency = "MEMBERSHIP_RENEWAL",
                    superChatId = "renewal_${event.id}"
                )
                
                if (result.success) {
                    totalToday += membershipPrice
                    chatCount++
                    
                    // Üyelik yenileme için bildirim sesi çal (sesli değil)
                    android.util.Log.d("YouTubeMonitor", "🔔 Üyelik yenileme bildirimi")
                    
                    // Broadcast gönder
                    sendBroadcast(Intent(BROADCAST_SUPERCHAT).apply {
                        putExtra("author_name", event.authorName)
                        putExtra("amount_tl", membershipPrice)
                        putExtra("amount_display", "Üyelik Yenileme")
                        putExtra("message", event.message)
                        putExtra("total_today", totalToday)
                        putExtra("count_today", chatCount)
                        putExtra("new_balance", result.newBalance)
                        putExtra("donation_type", "membership_renewal")
                    })
                    
                    updateNotification(
                        "Toplam: ${CurrencyConverter.formatTRY(totalToday)} ($chatCount bağış) | Son: ${event.authorName} Üyelik Yenileme"
                    )
                    
                    android.util.Log.d("YouTubeMonitor", "✅ Üyelik yenileme işlendi: ${event.authorName} - $membershipPrice TL")
                }
            }
        }
        
        // Normal chat broadcast'i
        sendBroadcast(Intent(BROADCAST_NORMALCHAT).apply {
            putExtra("id", event.id)
            putExtra("author_name", event.authorName)
            putExtra("author_channel_id", event.authorChannelId)
            putExtra("message", event.message)
            putExtra("avatar_url", event.avatarUrl)
            putExtra("timestamp", event.timestampUsec)
            putExtra("is_member", event.isMember)
            putExtra("is_renewal", event.isRenewal)
        })
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        scope.cancel()
        if (sessionId.isNotEmpty()) firebaseManager.endSession(sessionId)
        
        // MediaPlayer'ı temizle
        mediaPlayer?.release()
        mediaPlayer = null
        
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun broadcastStatus(s: String) =
        sendBroadcast(Intent(BROADCAST_STATUS).putExtra("status", s))

    private fun broadcastError(e: String) =
        sendBroadcast(Intent(BROADCAST_ERROR).putExtra("error", e))

    private fun buildNotification(content: String): Notification {
        val stopPi = PendingIntent.getService(
            this, 0,
            Intent(this, YouTubeLiveMonitorService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("🔴 YouTube Bağış İzleyici")
            .setContentText(content)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .addAction(android.R.drawable.ic_delete, "Durdur", stopPi)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun updateNotification(content: String) =
        getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification(content))

    private fun createNotificationChannel() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "YouTube Canlı Yayın İzleyici", NotificationManager.IMPORTANCE_LOW)
                .apply { setShowBadge(false) }
        )
    }
}
