package com.mxw01.printpro.chatbot

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class ChatBotBootReceiver : BroadcastReceiver() {
    
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || 
            intent.action == "android.intent.action.QUICKBOOT_POWERON") {
            
            val prefs = context.getSharedPreferences("chatbot_prefs", Context.MODE_PRIVATE)
            val autoStart = prefs.getBoolean("auto_start", false)
            
            if (autoStart) {
                val serviceIntent = Intent(context, ChatBotService::class.java).apply {
                    action = ChatBotService.ACTION_START
                }
                
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(serviceIntent)
                } else {
                    context.startService(serviceIntent)
                }
            }
        }
    }
}

object ChatBotUtils {
    
    fun requestIgnoreBatteryOptimization(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(
                android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
            ).apply {
                data = android.net.Uri.parse("package:${context.packageName}")
            }
            context.startActivity(intent)
        }
    }
    
    fun isServiceRunning(context: Context): Boolean {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) 
            as android.app.ActivityManager
        
        @Suppress("DEPRECATION")
        return manager.getRunningServices(Int.MAX_VALUE).any { 
            it.service.className == WebViewChatBotForegroundService::class.java.name
        }
    }
    
    fun clearWebViewCache(context: Context) {
        val webView = android.webkit.WebView(context)
        webView.clearCache(true)
        webView.clearHistory()
        webView.clearFormData()
        
        android.webkit.CookieManager.getInstance().apply {
            removeAllCookies(null)
            flush()
        }
        
        webView.destroy()
    }
    
    fun exportLogs(context: Context): String {
        val logBuilder = StringBuilder()
        
        try {
            val process = Runtime.getRuntime().exec("logcat -d -t 1000")
            val bufferedReader = java.io.BufferedReader(
                java.io.InputStreamReader(process.inputStream)
            )
            
            var line: String?
            while (bufferedReader.readLine().also { line = it } != null) {
                if (line?.contains("ChatBot") == true) {
                    logBuilder.appendLine(line)
                }
            }
        } catch (e: Exception) {
            logBuilder.appendLine("Log export error: ${e.message}")
        }
        
        return logBuilder.toString()
    }
}
