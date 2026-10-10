package com.mxw01.printpro.chatbot

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.BroadcastReceiver
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.util.Log
import android.view.WindowManager
import android.webkit.*
import android.widget.FrameLayout
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*
import java.io.File

/**
 * Gizli WebView ile çalışan güçlü chat bot servisi
 * - Arka planda WebView çalıştırır
 * - JavaScript ile mesaj gönderir (en stabil yöntem)
 * - Uygulama kapalı olsa bile çalışır
 */
open class HeadlessWebViewChatBotService : Service() {
    
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private lateinit var commandEngine: CommandEngine
    private lateinit var scheduledMessageEngine: ScheduledMessageEngine
    private lateinit var donationResponseEngine: DonationResponseEngine
    private lateinit var windowManager: WindowManager
    private lateinit var webViewContainer: FrameLayout
    private lateinit var webView: WebView
    private var botId: String = "default"
    private var accountId: String = "default"
    
    private var messageCount = 0
    private var responseCount = 0
    
    // ✅ Broadcast receiver for manual messages
    private val manualMessageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val message = intent?.getStringExtra("message") ?: return
            Log.d(TAG, "📨 Manuel mesaj alındı: $message")
            sendMessage(message)
        }
    }
    
    companion object {
        const val TAG = "HeadlessWebViewBot"
        const val ACTION_START = "com.mxw01.printpro.chatbot.HEADLESS_START"
        const val ACTION_STOP = "com.mxw01.printpro.chatbot.HEADLESS_STOP"
        const val BASE_NOTIFICATION_ID = 9000 // Base ID, her hesap için +1, +2, +3
        const val CHANNEL_ID = "headless_chatbot_service"
        
        // ✅ accountId'den notification ID hesapla
        fun getNotificationId(accountId: String): Int {
            return when (accountId) {
                "account_1" -> BASE_NOTIFICATION_ID + 1
                "account_2" -> BASE_NOTIFICATION_ID + 2
                "account_3" -> BASE_NOTIFICATION_ID + 3
                else -> BASE_NOTIFICATION_ID
            }
        }
    }
    
    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "=== Headless WebView Service oluşturuldu ===")
        
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        
        createNotificationChannel()
        
        // ✅ Broadcast receiver'ı register et
        val filter = IntentFilter("com.mxw01.printpro.SEND_MANUAL_MESSAGE")
        registerReceiver(manualMessageReceiver, filter)
        Log.d(TAG, "✓ Manuel mesaj receiver registered")
    }
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // ✅ İLK SATIR — WebView initialize olmadan ÖNCE suffix set et
        val accountId = intent?.getStringExtra("accountId") ?: "default"
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                WebView.setDataDirectorySuffix("bot_$accountId")
                Log.d(TAG, "✓ Suffix set BAŞARILI: bot_$accountId")
            } catch (e: Exception) {
                Log.w(TAG, "⚠️ Suffix uyarısı: ${e.message}")
            }
        }
        
        val action = intent?.action ?: ""
        
        when {
            action.startsWith(ACTION_START) -> {
                Log.d(TAG, "=== Service başlatılıyor (action: $action) ===")
                
                // ✅ Eğer zaten çalışıyorsa eski WebView'ı temizle
                if (::webView.isInitialized) {
                    Log.d(TAG, "♻️ Eski WebView temizleniyor, yeni video için...")
                    stopHeadlessWebView()
                }
                
                // ✅ Intent'ten botId, videoId al
                val botId = intent?.getStringExtra("botId") ?: "default"
                val videoIdFromIntent = intent?.getStringExtra("videoId") ?: ""
                
                Log.d(TAG, "  botId: $botId")
                Log.d(TAG, "  accountId: $accountId")
                Log.d(TAG, "  videoId (intent): $videoIdFromIntent")
                
                val notificationId = getNotificationId(accountId)
                startForeground(notificationId, createNotification("Bot başlatılıyor..."))
                
                // ✅ accountId'yi instance variable'a kaydet
                this.accountId = accountId
                this.botId = botId
                
                startHeadlessWebView(botId, accountId, videoIdFromIntent)
            }
            action.startsWith(ACTION_STOP) -> {
                Log.d(TAG, "=== Service durduruluyor (action: $action) ===")
                stopHeadlessWebView()
                stopSelf()
            }
        }
        return START_STICKY
    }
    
    private fun startHeadlessWebView(botId: String, accountId: String, videoIdFromIntent: String) {
        serviceScope.launch {
            try {
                // SYSTEM_ALERT_WINDOW izni kontrolü
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    if (!android.provider.Settings.canDrawOverlays(this@HeadlessWebViewChatBotService)) {
                        Log.e(TAG, "❌ SYSTEM_ALERT_WINDOW izni yok")
                        updateNotification("❌ Overlay izni gerekli")
                        
                        // İzin isteği için intent
                        val intent = Intent(
                            android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            android.net.Uri.parse("package:$packageName")
                        ).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        startActivity(intent)
                        
                        delay(5000)
                        stopSelf()
                        return@launch
                    }
                }
                
                // ✅ Video ID al - önce intent'ten, sonra SharedPreferences'tan
                var videoId = videoIdFromIntent
                if (videoId.isBlank()) {
                    val prefs = getSharedPreferences("chatbot_prefs", Context.MODE_PRIVATE)
                    videoId = prefs.getString("video_id_$botId", "") ?: ""
                    Log.d(TAG, "  videoId (SharedPreferences): $videoId")
                }
                
                if (videoId.isBlank()) {
                    updateNotification("❌ Video ID ayarlanmamış")
                    Log.e(TAG, "❌ Video ID bulunamadı")
                    delay(5000)
                    stopSelf()
                    return@launch
                }
                
                // ✅ CommandEngine'i botId ile başlat
                this@HeadlessWebViewChatBotService.botId = botId
                this@HeadlessWebViewChatBotService.accountId = accountId
                commandEngine = CommandEngine(this@HeadlessWebViewChatBotService, botId)
                
                // ✅ Zamanlanmış mesaj engine'i başlat
                scheduledMessageEngine = ScheduledMessageEngine(
                    this@HeadlessWebViewChatBotService,
                    botId
                ) { message ->
                    sendMessage(message)
                }
                scheduledMessageEngine.start()
                
                // ✅ Bağış yanıt engine'i başlat
                donationResponseEngine = DonationResponseEngine(
                    this@HeadlessWebViewChatBotService,
                    botId
                ) { message ->
                    sendMessage(message)
                }
                
                Log.d(TAG, "✓ Video ID: $videoId")
                updateNotification("WebView oluşturuluyor...")
                
                // Gizli WebView oluştur
                createHeadlessWebView(videoId)
                
            } catch (e: Exception) {
                Log.e(TAG, "❌ FATAL - Başlatma hatası: ${e.message}", e)
                updateNotification("❌ Fatal hata: ${e.message}")
                delay(5000)
                stopSelf()
            }
        }
    }
    
    @android.annotation.SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    private fun createHeadlessWebView(videoId: String) {
        // ✅ Her process için ayrı WebView suffix
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                WebView.setDataDirectorySuffix("bot_$accountId")
                Log.d(TAG, "✓ Static suffix set: bot_$accountId")
            } catch (e: IllegalStateException) {
                // Bu process'te zaten set edilmiş - normal
                Log.w(TAG, "⚠️ Suffix zaten set edilmiş: ${e.message}")
            }
        }
        
        // 1x1 piksel gizli pencere - ekranın dışında
        val params = WindowManager.LayoutParams(
            1, 1,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            x = -10000 // Ekranın çok dışında
            y = -10000
        }
        
        webViewContainer = FrameLayout(this)
        webView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            settings.mediaPlaybackRequiresUserGesture = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            
            // Arka planda çalışmaya devam et
            setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
            
            // JavaScript Interface
            addJavascriptInterface(object {
                @JavascriptInterface
                fun onChatMessage(author: String, message: String, isMod: Boolean, isOwner: Boolean) {
                    messageCount++
                    
                    val chatMessage = YouTubeChatMessage(
                        id = System.currentTimeMillis().toString(),
                        authorName = author,
                        authorChannelId = "",
                        text = message,
                        isModerator = isMod,
                        isOwner = isOwner
                    )
                    
                    val prefix = when {
                        isOwner -> "👑"
                        isMod -> "🛡️"
                        else -> "👤"
                    }
                    Log.d(TAG, "💬 [$prefix$author]: $message")
                    
                    // Komut işle
                    val handled = commandEngine.process(chatMessage) { response ->
                        sendMessage(response)
                        true
                    }
                    
                    if (handled) {
                        Log.d(TAG, "⚡ Komut işlendi")
                    }
                }
                
                @JavascriptInterface
                fun onDonation(type: String, userName: String, amount: String, currency: String) {
                    Log.d(TAG, "💰 Bağış alındı: $type | $userName | $amount $currency")
                    
                    try {
                        val amountDouble = amount.toDoubleOrNull() ?: 0.0
                        donationResponseEngine.processDonation(type, userName, amountDouble, currency)
                    } catch (e: Exception) {
                        Log.e(TAG, "Bağış işleme hatası: ${e.message}", e)
                    }
                }
                
                @JavascriptInterface
                fun onMonitoringStarted() {
                    Log.d(TAG, "✓ JavaScript monitoring başladı")
                    updateNotification("✓ Bot aktif - monitoring çalışıyor")
                }
                
                @JavascriptInterface
                fun onError(error: String) {
                    Log.e(TAG, "JavaScript hatası: $error")
                }
            }, "AndroidInterface")
            
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    
                    if (url?.contains("youtube.com") == true) {
                        Log.d(TAG, "✓ YouTube sayfası yüklendi")
                        
                        // ✅ Giriş sayfasına düştüyse cookie'leri inject et
                        if (url.contains("accounts.google.com") || url.contains("signin") || url.contains("ServiceLogin")) {
                            Log.d(TAG, "Giriş sayfası geldi, cookie inject ediliyor...")
                            injectSavedCookies()
                            return
                        }
                        
                        // ✅ YouTube'un JavaScript'i render etmesi için 3 saniye bekle
                        webView.postDelayed({
                            Log.d(TAG, "JavaScript injection başlatılıyor...")
                            injectChatMonitor()
                        }, 3000)
                    }
                }
                
                override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                    Log.e(TAG, "WebView hatası: ${error?.description}")
                }
            }
            
            webChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                    consoleMessage?.let {
                        Log.d(TAG, "[JS Console] ${it.message()} (${it.sourceId()}:${it.lineNumber()})")
                    }
                    return true
                }
            }
        }
        
        webViewContainer.addView(webView)
        
        try {
            windowManager.addView(webViewContainer, params)
            Log.d(TAG, "✓ Gizli WebView oluşturuldu")
            
            // ✅ Cookie'leri ÖNCE inject et
            injectSavedCookies()
            
            // YouTube live chat'i aç
            val url = "https://www.youtube.com/live_chat?is_popout=1&v=$videoId"
            webView.loadUrl(url)
            
            updateNotification("✓ Bot aktif | 0 mesaj")
            
        } catch (e: Exception) {
            Log.e(TAG, "WebView oluşturma hatası: ${e.message}", e)
            updateNotification("❌ WebView hatası")
        }
    }
    
    private fun injectSavedCookies() {
        val prefs = getSharedPreferences("chatbot_accounts", Context.MODE_MULTI_PROCESS)
        val savedCookies = prefs.getString("yt_cookies_$accountId", null)
        
        if (savedCookies.isNullOrEmpty()) {
            Log.e(TAG, "❌ Kaydedilmiş cookie yok - hesap girişi yapılmamış")
            updateNotification("❌ Hesap girişi gerekli")
            return
        }
        
        Log.d(TAG, "Cookie inject ediliyor: ${savedCookies.length} chars")
        
        // Cookie'leri WebView'a yükle
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        
        // Her cookie'yi ayrı ayrı set et
        savedCookies.split(";").forEach { cookie ->
            val trimmed = cookie.trim()
            if (trimmed.isNotEmpty()) {
                cookieManager.setCookie("https://www.youtube.com", trimmed)
                cookieManager.setCookie("https://accounts.google.com", trimmed)
            }
        }
        
        cookieManager.flush()
        Log.d(TAG, "✓ Cookies inject edildi")
    }
    
    private fun injectChatMonitor() {
        val script = """
            (function() {
                // ✅ Sayfa tamamen yüklenene kadar bekle
                function waitForPageLoad(callback) {
                    if (document.readyState === 'complete') {
                        callback();
                    } else {
                        console.log('[HEADLESS BOT] Sayfa yükleniyor, bekleniyor... (readyState:', document.readyState, ')');
                        setTimeout(() => waitForPageLoad(callback), 500);
                    }
                }
                
                waitForPageLoad(function() {
                    console.log('[HEADLESS BOT] Monitoring başlatılıyor...');
                    console.log('[HEADLESS BOT] Current URL:', window.location.href);
                    console.log('[HEADLESS BOT] Is iframe:', window.self !== window.top);
                    console.log('[HEADLESS BOT] Document ready state:', document.readyState);
                    
                    // ✅ yt-live-chat-text-input-field-renderer elementinin yüklenmesini bekle
                    function waitForInputField(callback, attempts = 0) {
                        const inputField = document.querySelector('yt-live-chat-text-input-field-renderer');
                        if (inputField) {
                            console.log('[HEADLESS BOT] ✓ Input field bulundu!');
                            callback();
                        } else if (attempts < 20) {  // Max 10 saniye (20 * 500ms)
                            console.log('[HEADLESS BOT] Input field bekleniyor... (attempt:', attempts + 1, ')');
                            setTimeout(() => waitForInputField(callback, attempts + 1), 500);
                        } else {
                            console.error('[HEADLESS BOT] ❌ Input field bulunamadı - hesap giriş yapmamış olabilir');
                            AndroidInterface.onError('Input field bulunamadı - giriş yapılmamış olabilir');
                        }
                    }
                    
                    waitForInputField(function() {
                    
                    // Chat mesajlarını izle
                const observer = new MutationObserver((mutations) => {
                    mutations.forEach((mutation) => {
                        mutation.addedNodes.forEach((node) => {
                            // Normal chat mesajları
                            if (node.tagName === 'YT-LIVE-CHAT-TEXT-MESSAGE-RENDERER') {
                                try {
                                    const author = node.querySelector('#author-name')?.textContent || 'Unknown';
                                    const message = node.querySelector('#message')?.textContent || '';
                                    const badges = node.querySelectorAll('yt-live-chat-author-badge-renderer');
                                    
                                    let isMod = false;
                                    let isOwner = false;
                                    
                                    badges.forEach(badge => {
                                        const type = badge.getAttribute('type');
                                        if (type === 'moderator') isMod = true;
                                        if (type === 'owner') isOwner = true;
                                    });
                                    
                                    // Android'e gönder
                                    AndroidInterface.onChatMessage(author, message, isMod, isOwner);
                                    
                                } catch(e) {
                                    console.error('[HEADLESS BOT] Parse error:', e);
                                    AndroidInterface.onError('Parse error: ' + e.message);
                                }
                            }
                            
                            // Super Chat (Paid Message)
                            if (node.tagName === 'YT-LIVE-CHAT-PAID-MESSAGE-RENDERER') {
                                try {
                                    const author = node.querySelector('#author-name')?.textContent || 'Unknown';
                                    const amountText = node.querySelector('#purchase-amount')?.textContent || '0';
                                    
                                    // Amount ve currency'yi parse et (örn: "₺50.00" veya "$10.00")
                                    const match = amountText.match(/([^\d.,]+)([\d.,]+)/);
                                    let amount = '0';
                                    let currency = 'TRY';
                                    
                                    if (match) {
                                        const symbol = match[1].trim();
                                        amount = match[2].replace(',', '.');
                                        
                                        // Currency symbol'den currency code'a çevir
                                        const currencyMap = {
                                            '₺': 'TRY',
                                            '$': 'USD',
                                            '€': 'EUR',
                                            '£': 'GBP',
                                            '¥': 'JPY'
                                        };
                                        currency = currencyMap[symbol] || 'USD';
                                    }
                                    
                                    console.log('[HEADLESS BOT] 💰 Super Chat:', author, amount, currency);
                                    AndroidInterface.onDonation('superchat', author, amount, currency);
                                    
                                } catch(e) {
                                    console.error('[HEADLESS BOT] Super Chat parse error:', e);
                                }
                            }
                            
                            // Super Sticker
                            if (node.tagName === 'YT-LIVE-CHAT-PAID-STICKER-RENDERER') {
                                try {
                                    const author = node.querySelector('#author-name')?.textContent || 'Unknown';
                                    const amountText = node.querySelector('#purchase-amount-chip')?.textContent || '0';
                                    
                                    const match = amountText.match(/([^\d.,]+)([\d.,]+)/);
                                    let amount = '0';
                                    let currency = 'TRY';
                                    
                                    if (match) {
                                        const symbol = match[1].trim();
                                        amount = match[2].replace(',', '.');
                                        
                                        const currencyMap = {
                                            '₺': 'TRY',
                                            '$': 'USD',
                                            '€': 'EUR',
                                            '£': 'GBP',
                                            '¥': 'JPY'
                                        };
                                        currency = currencyMap[symbol] || 'USD';
                                    }
                                    
                                    console.log('[HEADLESS BOT] 💰 Super Sticker:', author, amount, currency);
                                    AndroidInterface.onDonation('supersticker', author, amount, currency);
                                    
                                } catch(e) {
                                    console.error('[HEADLESS BOT] Super Sticker parse error:', e);
                                }
                            }
                            
                            // Membership (New Member)
                            if (node.tagName === 'YT-LIVE-CHAT-MEMBERSHIP-ITEM-RENDERER') {
                                try {
                                    const author = node.querySelector('#author-name')?.textContent || 'Unknown';
                                    console.log('[HEADLESS BOT] 💰 New Member:', author);
                                    AndroidInterface.onDonation('membership', author, '0', 'TRY');
                                } catch(e) {
                                    console.error('[HEADLESS BOT] Membership parse error:', e);
                                }
                            }
                        });
                    });
                });
                
                // Chat container'ı izle - TÜM olası selector'ları dene
                let chatContainer = document.querySelector('yt-live-chat-item-list-renderer #items') ||
                                   document.querySelector('#items.yt-live-chat-item-list-renderer') ||
                                   document.querySelector('yt-live-chat-item-list-renderer #item-scroller #items') ||
                                   document.querySelector('#chat-messages') ||
                                   document.querySelector('#item-list');
                
                console.log('[HEADLESS BOT] Chat container:', chatContainer ? 'BULUNDU' : 'YOK');
                
                if (chatContainer) {
                    observer.observe(chatContainer, { childList: true, subtree: true });
                    console.log('[HEADLESS BOT] ✓ Monitoring aktif - container:', chatContainer.tagName + '#' + chatContainer.id);
                    AndroidInterface.onMonitoringStarted();
                } else {
                    // Tüm olası elementleri logla
                    console.error('[HEADLESS BOT] Chat container bulunamadı!');
                    console.log('[HEADLESS BOT] Sayfa elementleri:', document.body.innerHTML.substring(0, 500));
                    AndroidInterface.onError('Chat container bulunamadı');
                    
                    // 5 saniye sonra tekrar dene
                    setTimeout(() => {
                        console.log('[HEADLESS BOT] Sayfa yenileniyor...');
                        window.location.reload();
                    }, 5000);
                }
                
                // Mesaj gönderme fonksiyonu
                window.sendChatMessage = function(text) {
                    try {
                        console.log('[HEADLESS BOT] Mesaj gönderiliyor:', text);
                        
                        // ✅ DEBUG: DOM'daki tüm input/button/contenteditable elementlerini logla
                        const allInputs = document.querySelectorAll('input, textarea');
                        const allButtons = document.querySelectorAll('button');
                        const allContentEditable = document.querySelectorAll('[contenteditable]');
                        const allDivs = document.querySelectorAll('div#input, div.input');
                        const ytInputField = document.querySelector('yt-live-chat-text-input-field-renderer');
                        
                        console.log('[HEADLESS BOT] DOM input sayisi:', allInputs.length);
                        console.log('[HEADLESS BOT] DOM textarea sayisi:', document.querySelectorAll('textarea').length);
                        console.log('[HEADLESS BOT] DOM contenteditable sayisi:', allContentEditable.length);
                        console.log('[HEADLESS BOT] DOM div#input sayisi:', allDivs.length);
                        console.log('[HEADLESS BOT] DOM button sayisi:', allButtons.length);
                        console.log('[HEADLESS BOT] yt-live-chat-text-input-field-renderer:', ytInputField ? 'BULUNDU' : 'YOK');
                        
                        // Sayfa içeriğini kontrol et - giriş yapmış mı?
                        const bodyText = document.body.textContent || '';
                        const hasSignIn = bodyText.includes('Sign in') || bodyText.includes('Giriş yap') || bodyText.includes('Sign up');
                        const hasChatDisabled = bodyText.includes('Chat is disabled') || bodyText.includes('Sohbet devre dışı');
                        console.log('[HEADLESS BOT] Sayfa içinde "Sign in" var mı:', hasSignIn);
                        console.log('[HEADLESS BOT] Sayfa içinde "Chat disabled" var mı:', hasChatDisabled);
                        console.log('[HEADLESS BOT] Body text ilk 300 char:', bodyText.substring(0, 300));
                        
                        // yt-live-chat-text-input-field-renderer içini logla
                        if (ytInputField) {
                            console.log('[HEADLESS BOT] Input field innerHTML:', ytInputField.innerHTML.substring(0, 500));
                            const shadowRoot = ytInputField.shadowRoot;
                            console.log('[HEADLESS BOT] Shadow root:', shadowRoot ? 'VAR' : 'YOK');
                            if (shadowRoot) {
                                const shadowInputs = shadowRoot.querySelectorAll('input, textarea, [contenteditable]');
                                console.log('[HEADLESS BOT] Shadow root içinde input sayisi:', shadowInputs.length);
                                shadowInputs.forEach((inp, i) => {
                                    console.log('[HEADLESS BOT] Shadow input', i, inp.tagName, inp.id || 'no-id', inp.getAttribute('contenteditable'));
                                });
                            }
                        }
                        
                        // İlk 3 contenteditable'ı logla
                        for (let i = 0; i < Math.min(3, allContentEditable.length); i++) {
                            const ce = allContentEditable[i];
                            console.log('[HEADLESS BOT] ContentEditable', i, ce.tagName, ce.id || 'no-id', ce.className || 'no-class', ce.getAttribute('contenteditable'));
                        }
                        
                        // İlk 3 div#input'u logla
                        for (let i = 0; i < Math.min(3, allDivs.length); i++) {
                            const d = allDivs[i];
                            console.log('[HEADLESS BOT] Div', i, d.tagName, d.id || 'no-id', d.className || 'no-class');
                        }
                        
                        // İlk 10 button'u logla
                        for (let i = 0; i < Math.min(10, allButtons.length); i++) {
                            const btn = allButtons[i];
                            console.log('[HEADLESS BOT] Button', i, btn.id || 'no-id', btn.className || 'no-class', btn.getAttribute('aria-label') || 'no-label');
                        }
                        
                        // ✅ YouTube live chat - TÜM olası input selector'ları
                        let input = document.querySelector('yt-live-chat-text-input-field-renderer #input') ||
                                   document.querySelector('#input.yt-live-chat-text-input-field-renderer') ||
                                   document.querySelector('div#input[contenteditable]') ||
                                   document.querySelector('div#input') ||
                                   document.querySelector('input#input') ||
                                   document.querySelector('textarea#input') ||
                                   document.querySelector('[contenteditable]') ||
                                   document.querySelector('yt-live-chat-text-input-field-renderer [contenteditable]') ||
                                   document.querySelector('yt-live-chat-text-input-field-renderer input') ||
                                   document.querySelector('yt-live-chat-text-input-field-renderer textarea');
                        
                        // Send button
                        let button = document.querySelector('yt-live-chat-text-input-field-renderer #send-button button') ||
                                    document.querySelector('#send-button button') ||
                                    document.querySelector('button#send-button') ||
                                    document.querySelector('button[aria-label*="Send"]') ||
                                    document.querySelector('button[aria-label*="Gönder"]');
                        
                        console.log('[HEADLESS BOT] Input:', input ? input.tagName + '#' + input.id : 'YOK');
                        console.log('[HEADLESS BOT] Button:', button ? 'BULUNDU' : 'YOK');
                        
                        if (!input || !button) {
                            // ✅ Bulamazsa 2 saniye bekle ve tekrar dene
                            console.log('[HEADLESS BOT] Input/button yok, 2 saniye sonra tekrar denenecek...');
                            setTimeout(() => {
                                window.sendChatMessage(text);
                            }, 2000);
                            AndroidInterface.onError('Input/button bulunamadı - tekrar deneniyor');
                            return false;
                        }
                        
                        console.log('[HEADLESS BOT] ✓ Elementler bulundu');
                        
                        // Input türüne göre değer ata
                        input.focus();
                        
                        if (input.tagName === 'INPUT' || input.tagName === 'TEXTAREA') {
                            // Normal input/textarea
                            input.value = text;
                            const inputEvent = new Event('input', { bubbles: true });
                            input.dispatchEvent(inputEvent);
                        } else {
                            // Contenteditable div - SADECE textContent kullan (TrustedHTML policy)
                            input.textContent = text;
                            
                            // Input event'i tetikle
                            const inputEvent = new InputEvent('input', {
                                bubbles: true,
                                cancelable: true,
                                inputType: 'insertText',
                                data: text
                            });
                            input.dispatchEvent(inputEvent);
                            
                            // Change event
                            const changeEvent = new Event('change', { bubbles: true });
                            input.dispatchEvent(changeEvent);
                        }
                        
                        console.log('[HEADLESS BOT] ✓ Mesaj yazıldı');
                        
                        // Button'u tıkla
                        setTimeout(() => {
                            if (button.disabled) {
                                console.error('[HEADLESS BOT] Button disabled!');
                                AndroidInterface.onError('Button disabled');
                                return;
                            }
                            
                            button.click();
                            console.log('[HEADLESS BOT] ✓ Button tıklandı');
                            
                        }, 300);
                        
                        return true;
                    } catch(e) {
                        console.error('[HEADLESS BOT] HATA:', e.message);
                        AndroidInterface.onError('Hata: ' + e.message);
                        return false;
                    }
                };
                
                // Sayfa görünürlüğü değişse bile çalışmaya devam et
                document.addEventListener('visibilitychange', () => {
                    console.log('[HEADLESS BOT] Visibility:', document.hidden ? 'hidden' : 'visible');
                });
                
                // Keep-alive - her 30 saniyede bir ping
                setInterval(() => {
                    console.log('[HEADLESS BOT] Keep-alive ping');
                }, 30000);
                
                }); // waitForInputField callback sonu
                }); // waitForPageLoad callback sonu
                
            })();
        """.trimIndent()
        
        webView.evaluateJavascript(script) { result ->
            Log.d(TAG, "✓ Chat monitor inject edildi")
        }
    }
    
    private fun sendMessage(text: String) {
        val escapedText = text.replace("'", "\\'").replace("\n", " ")
        val script = "window.sendChatMessage('$escapedText');"
        
        webView.post {
            webView.evaluateJavascript(script) { result ->
                if (result == "true") {
                    responseCount++
                    Log.d(TAG, "✓ Yanıt gönderildi: $text")
                    updateNotification("✓ Aktif | $messageCount msg | $responseCount yanıt")
                } else {
                    Log.e(TAG, "✗ Yanıt gönderilemedi: $text")
                }
            }
        }
    }
    
    private fun stopHeadlessWebView() {
        try {
            // Zamanlanmış mesaj engine'i durdur
            if (::scheduledMessageEngine.isInitialized) {
                scheduledMessageEngine.stop()
            }
            
            webView.destroy()
            windowManager.removeView(webViewContainer)
            Log.d(TAG, "✓ WebView temizlendi")
        } catch (e: Exception) {
            Log.e(TAG, "WebView temizleme hatası: ${e.message}")
        }
        
        Log.d(TAG, "İstatistikler - Mesaj: $messageCount, Yanıt: $responseCount")
        messageCount = 0
        responseCount = 0
    }
    
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Headless Chat Bot",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Gizli WebView ile çalışan chat bot"
                setShowBadge(false)
                setSound(null, null)
            }
            
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }
    
    private fun createNotification(text: String): Notification {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        
        val stopIntent = Intent(this, HeadlessWebViewChatBotService::class.java).apply {
            action = ACTION_STOP
            putExtra("accountId", accountId)
        }
        val stopPendingIntent = PendingIntent.getService(
            this, accountId.hashCode(), stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        
        // ✅ Hesap adını notification'da göster
        val accountName = when (accountId) {
            "account_1" -> "Hesap 1"
            "account_2" -> "Hesap 2"
            "account_3" -> "Hesap 3"
            else -> accountId
        }
        
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("🤖 Chat Bot ($accountName)")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(pendingIntent)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Durdur",
                stopPendingIntent
            )
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }
    
    private fun updateNotification(text: String) {
        val notificationId = getNotificationId(accountId)
        val notification = createNotification(text)
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(notificationId, notification)
    }
    
    override fun onBind(intent: Intent?): IBinder? = null
    
    override fun onDestroy() {
        super.onDestroy()
        
        // ✅ Broadcast receiver'ı unregister et
        try {
            unregisterReceiver(manualMessageReceiver)
            Log.d(TAG, "✓ Manuel mesaj receiver unregistered")
        } catch (e: Exception) {
            Log.w(TAG, "Receiver unregister hatası: ${e.message}")
        }
        
        stopHeadlessWebView()
        serviceScope.cancel()
        Log.d(TAG, "=== Service yok edildi ===")
    }
}
