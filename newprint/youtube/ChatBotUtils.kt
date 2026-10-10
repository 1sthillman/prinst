package com.yourpackage.chatbot

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class ChatBotApplication : Application() {
    
    override fun onCreate() {
        super.onCreate()
        
        // WebView debugging (geliştirme aşamasında)
        if (BuildConfig.DEBUG) {
            android.webkit.WebView.setWebContentsDebuggingEnabled(true)
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || 
            intent.action == "android.intent.action.QUICKBOOT_POWERON") {
            
            // Kullanıcı auto-start'ı etkinleştirdiyse servisi başlat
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

// Yardımcı fonksiyonlar
object ChatBotUtils {
    
    /**
     * Battery optimization'ı devre dışı bırakma isteği
     */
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
    
    /**
     * Service çalışıyor mu kontrolü
     */
    fun isServiceRunning(context: Context): Boolean {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) 
            as android.app.ActivityManager
        
        @Suppress("DEPRECATION")
        return manager.getRunningServices(Int.MAX_VALUE).any { 
            it.service.className == ChatBotService::class.java.name
        }
    }
    
    /**
     * WebView cache temizleme
     */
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
    
    /**
     * Log export (debugging için)
     */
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

// Persistence (Room Database için entity'ler)
/*
@Entity(tableName = "commands")
data class CommandEntity(
    @PrimaryKey val id: String,
    val trigger: String,
    val response: String,
    val triggerType: String,
    val condition: String,
    val customCondition: String,
    val enabled: Boolean,
    val cooldown: Long,
    val minDelay: Long,
    val maxDelay: Long,
    val singleTrigger: Boolean,
    val priority: Int,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "user_stats")
data class UserStatsEntity(
    @PrimaryKey val username: String,
    val firstSeen: Long,
    val lastSeen: Long,
    val messageCount: Int,
    val totalWatchTime: Long
)

@Dao
interface CommandDao {
    @Query("SELECT * FROM commands WHERE enabled = 1 ORDER BY priority DESC")
    fun getAllEnabled(): Flow<List<CommandEntity>>
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(command: CommandEntity)
    
    @Delete
    suspend fun delete(command: CommandEntity)
    
    @Update
    suspend fun update(command: CommandEntity)
}

@Database(
    entities = [CommandEntity::class, UserStatsEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ChatBotDatabase : RoomDatabase() {
    abstract fun commandDao(): CommandDao
    abstract fun userStatsDao(): UserStatsDao
    
    companion object {
        @Volatile
        private var INSTANCE: ChatBotDatabase? = null
        
        fun getDatabase(context: Context): ChatBotDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    ChatBotDatabase::class.java,
                    "chatbot_database"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
*/
