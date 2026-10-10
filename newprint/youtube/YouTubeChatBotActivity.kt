package com.mxw01.printpro.chatbot

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.webkit.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel

class YouTubeChatBotActivity : ComponentActivity() {
    
    private lateinit var webView: WebView
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        setContent {
            MaterialTheme {
                ChatBotScreen(
                    onWebViewCreated = { webView = it }
                )
            }
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        // Service'e geç
        startChatBotService()
    }
    
    private fun startChatBotService() {
        val intent = Intent(this, ChatBotService::class.java)
        startForegroundService(intent)
    }
}

@Composable
fun ChatBotScreen(
    viewModel: ChatBotViewModel = viewModel(),
    onWebViewCreated: (WebView) -> Unit
) {
    var isAuthenticated by remember { mutableStateOf(false) }
    var chatUrl by remember { mutableStateOf("") }
    
    Column(modifier = Modifier.fillMaxSize()) {
        // Üst kontrol paneli
        TopAppBar(
            title = { Text("YouTube Chat Bot") },
            actions = {
                if (isAuthenticated) {
                    IconButton(onClick = { viewModel.toggleBot() }) {
                        Text(if (viewModel.isBotActive) "DURDUR" else "BAŞLAT")
                    }
                }
            }
        )
        
        // Komut ayarları
        if (isAuthenticated) {
            CommandConfigPanel(viewModel = viewModel)
        }
        
        // WebView - OAuth veya Chat
        Box(modifier = Modifier.weight(1f)) {
            ChatWebView(
                url = if (isAuthenticated) chatUrl else getGoogleOAuthUrl(),
                onAuthenticated = { 
                    isAuthenticated = true
                    // Chat URL'ini al
                    chatUrl = viewModel.getChatUrl()
                },
                onWebViewCreated = onWebViewCreated,
                viewModel = viewModel
            )
        }
        
        // Durum bilgisi
        StatusBar(viewModel = viewModel)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ChatWebView(
    url: String,
    onAuthenticated: () -> Unit,
    onWebViewCreated: (WebView) -> Unit,
    viewModel: ChatBotViewModel
) {
    AndroidView(
        factory = { context ->
            WebView(context).apply {
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    databaseEnabled = true
                    userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"
                    mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                }
                
                // JavaScript interface - Kotlin'den JavaScript'e bridge
                addJavascriptInterface(
                    ChatBotJSInterface(viewModel, onAuthenticated),
                    "AndroidBridge"
                )
                
                webViewClient = ChatBotWebViewClient(viewModel)
                webChromeClient = WebChromeClient()
                
                // Cookie yönetimi
                CookieManager.getInstance().apply {
                    setAcceptCookie(true)
                    setAcceptThirdPartyCookies(this@apply, true)
                }
                
                loadUrl(url)
                onWebViewCreated(this)
            }
        },
        update = { webView ->
            if (webView.url != url) {
                webView.loadUrl(url)
            }
        }
    )
}

@Composable
fun CommandConfigPanel(viewModel: ChatBotViewModel) {
    var expanded by remember { mutableStateOf(false) }
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Komutlar ve Tetikleyiciler", style = MaterialTheme.typography.titleMedium)
            
            Button(onClick = { expanded = !expanded }) {
                Text(if (expanded) "Gizle" else "Ayarları Göster")
            }
            
            if (expanded) {
                // Komut listesi
                viewModel.commands.forEach { command ->
                    CommandItem(
                        command = command,
                        onEdit = { viewModel.editCommand(it) },
                        onDelete = { viewModel.deleteCommand(it) }
                    )
                }
                
                // Yeni komut ekle
                Button(
                    onClick = { viewModel.addNewCommand() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("+ Yeni Komut Ekle")
                }
            }
        }
    }
}

@Composable
fun CommandItem(
    command: ChatCommand,
    onEdit: (ChatCommand) -> Unit,
    onDelete: (ChatCommand) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(command.trigger, style = MaterialTheme.typography.titleSmall)
                Text(command.response, style = MaterialTheme.typography.bodySmall)
                Text(
                    "Koşul: ${command.condition}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            
            Row {
                IconButton(onClick = { onEdit(command) }) {
                    Text("✏️")
                }
                IconButton(onClick = { onDelete(command) }) {
                    Text("🗑️")
                }
            }
        }
    }
}

@Composable
fun StatusBar(viewModel: ChatBotViewModel) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = if (viewModel.isBotActive) 
            MaterialTheme.colorScheme.primaryContainer 
        else 
            MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "Durum: ${if (viewModel.isBotActive) "Aktif" else "Pasif"}",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                "Mesaj: ${viewModel.messageCount} | Yanıt: ${viewModel.responseCount}",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

class ChatBotWebViewClient(
    private val viewModel: ChatBotViewModel
) : WebViewClient() {
    
    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        
        // Chat sayfası yüklendiyse monitoring başlat
        if (url?.contains("youtube.com/live_chat") == true) {
            injectChatMonitoring(view)
        }
    }
    
    private fun injectChatMonitoring(view: WebView?) {
        view?.evaluateJavascript(CHAT_MONITOR_SCRIPT, null)
    }
    
    companion object {
        // JavaScript kodu: Chat'i izle ve mesajları Kotlin'e gönder
        private const val CHAT_MONITOR_SCRIPT = """
            (function() {
                // Chat container'ı bul
                const chatContainer = document.querySelector('yt-live-chat-item-list-renderer');
                if (!chatContainer) {
                    setTimeout(arguments.callee, 1000);
                    return;
                }
                
                // MutationObserver ile yeni mesajları izle
                const observer = new MutationObserver(function(mutations) {
                    mutations.forEach(function(mutation) {
                        mutation.addedNodes.forEach(function(node) {
                            if (node.tagName === 'YT-LIVE-CHAT-TEXT-MESSAGE-RENDERER') {
                                const author = node.querySelector('#author-name')?.textContent || '';
                                const message = node.querySelector('#message')?.textContent || '';
                                const timestamp = Date.now();
                                
                                // Mesajı Android'e gönder
                                AndroidBridge.onChatMessage(
                                    JSON.stringify({
                                        author: author,
                                        message: message,
                                        timestamp: timestamp,
                                        isModerator: node.querySelector('yt-live-chat-author-badge-renderer[type="moderator"]') !== null,
                                        isMember: node.querySelector('yt-live-chat-author-badge-renderer[type="member"]') !== null,
                                        isVerified: node.querySelector('yt-live-chat-author-badge-renderer[type="verified"]') !== null
                                    })
                                );
                            }
                        });
                    });
                });
                
                observer.observe(chatContainer, {
                    childList: true,
                    subtree: true
                });
                
                // Mesaj gönderme fonksiyonu
                window.sendChatMessage = function(message) {
                    const input = document.querySelector('#input');
                    const button = document.querySelector('#send-button button');
                    
                    if (input && button) {
                        input.value = message;
                        input.dispatchEvent(new Event('input', { bubbles: true }));
                        
                        setTimeout(function() {
                            button.click();
                        }, 100);
                        
                        return true;
                    }
                    return false;
                };
                
                AndroidBridge.onMonitoringStarted();
            })();
        """
    }
}

class ChatBotJSInterface(
    private val viewModel: ChatBotViewModel,
    private val onAuthenticated: () -> Unit
) {
    
    @JavascriptInterface
    fun onChatMessage(jsonMessage: String) {
        viewModel.processChatMessage(jsonMessage)
    }
    
    @JavascriptInterface
    fun onMonitoringStarted() {
        viewModel.setMonitoringActive(true)
        onAuthenticated()
    }
    
    @JavascriptInterface
    fun log(message: String) {
        android.util.Log.d("ChatBotJS", message)
    }
}

fun getGoogleOAuthUrl(): String {
    // YouTube Studio'nun chat sayfası - otomatik Google OAuth yapacak
    return "https://studio.youtube.com/channel/UC_YOUR_CHANNEL/livestreaming/stream"
}
