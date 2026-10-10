package com.mxw01.printpro.chatbot

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * SQLite database for persistent ChatBot data storage
 * Stores: Commands, Scheduled Messages, Donation Responses
 */
class ChatBotDatabase(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {
    
    companion object {
        private const val TAG = "ChatBotDB"
        private const val DATABASE_NAME = "chatbot.db"
        private const val DATABASE_VERSION = 2 // ← Version artırdık
        
        // Accounts table
        private const val TABLE_ACCOUNTS = "accounts"
        private const val COL_ACC_ID = "id"
        private const val COL_ACC_NAME = "name"
        private const val COL_ACC_ORDER = "display_order"
        
        // Commands table
        private const val TABLE_COMMANDS = "commands"
        private const val COL_CMD_ID = "id"
        private const val COL_CMD_BOT_ID = "bot_id"
        private const val COL_CMD_TRIGGER = "trigger"
        private const val COL_CMD_RESPONSE = "response"
        private const val COL_CMD_TYPE = "trigger_type"
        private const val COL_CMD_COOLDOWN = "cooldown_seconds"
        private const val COL_CMD_MOD_ONLY = "mod_only"
        private const val COL_CMD_ENABLED = "enabled"
        private const val COL_CMD_LAST_USED = "last_used_ms"
        
        // Scheduled messages table
        private const val TABLE_SCHEDULED = "scheduled_messages"
        private const val COL_SCH_ID = "id"
        private const val COL_SCH_BOT_ID = "bot_id"
        private const val COL_SCH_MESSAGE = "message"
        private const val COL_SCH_INTERVAL = "interval_seconds"
        private const val COL_SCH_ENABLED = "enabled"
        private const val COL_SCH_LAST_SENT = "last_sent_ms"
        
        // Donation responses table
        private const val TABLE_DONATIONS = "donation_responses"
        private const val COL_DON_ID = "id"
        private const val COL_DON_BOT_ID = "bot_id"
        private const val COL_DON_TYPE = "type"
        private const val COL_DON_MIN_AMOUNT = "min_amount"
        private const val COL_DON_RESPONSE = "response"
        private const val COL_DON_ENABLED = "enabled"
    }
    
    override fun onCreate(db: SQLiteDatabase) {
        // Accounts table
        db.execSQL("""
            CREATE TABLE $TABLE_ACCOUNTS (
                $COL_ACC_ID TEXT PRIMARY KEY,
                $COL_ACC_NAME TEXT NOT NULL,
                $COL_ACC_ORDER INTEGER NOT NULL
            )
        """)
        
        // Commands table
        db.execSQL("""
            CREATE TABLE $TABLE_COMMANDS (
                $COL_CMD_ID TEXT PRIMARY KEY,
                $COL_CMD_BOT_ID TEXT NOT NULL,
                $COL_CMD_TRIGGER TEXT NOT NULL,
                $COL_CMD_RESPONSE TEXT NOT NULL,
                $COL_CMD_TYPE TEXT NOT NULL DEFAULT 'exact',
                $COL_CMD_COOLDOWN INTEGER NOT NULL DEFAULT 10,
                $COL_CMD_MOD_ONLY INTEGER NOT NULL DEFAULT 0,
                $COL_CMD_ENABLED INTEGER NOT NULL DEFAULT 1,
                $COL_CMD_LAST_USED INTEGER NOT NULL DEFAULT 0
            )
        """)
        
        // Scheduled messages table
        db.execSQL("""
            CREATE TABLE $TABLE_SCHEDULED (
                $COL_SCH_ID TEXT PRIMARY KEY,
                $COL_SCH_BOT_ID TEXT NOT NULL,
                $COL_SCH_MESSAGE TEXT NOT NULL,
                $COL_SCH_INTERVAL INTEGER NOT NULL,
                $COL_SCH_ENABLED INTEGER NOT NULL DEFAULT 1,
                $COL_SCH_LAST_SENT INTEGER NOT NULL DEFAULT 0
            )
        """)
        
        // Donation responses table
        db.execSQL("""
            CREATE TABLE $TABLE_DONATIONS (
                $COL_DON_ID TEXT PRIMARY KEY,
                $COL_DON_BOT_ID TEXT NOT NULL,
                $COL_DON_TYPE TEXT NOT NULL,
                $COL_DON_MIN_AMOUNT REAL NOT NULL DEFAULT 0,
                $COL_DON_RESPONSE TEXT NOT NULL,
                $COL_DON_ENABLED INTEGER NOT NULL DEFAULT 1
            )
        """)
        
        Log.d(TAG, "✓ Database created")
    }
    
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            // Add accounts table
            db.execSQL("""
                CREATE TABLE $TABLE_ACCOUNTS (
                    $COL_ACC_ID TEXT PRIMARY KEY,
                    $COL_ACC_NAME TEXT NOT NULL,
                    $COL_ACC_ORDER INTEGER NOT NULL
                )
            """)
            
            // Insert default accounts
            db.execSQL("INSERT INTO $TABLE_ACCOUNTS VALUES ('account_1', 'Hesap 1', 1)")
            db.execSQL("INSERT INTO $TABLE_ACCOUNTS VALUES ('account_2', 'Hesap 2', 2)")
            db.execSQL("INSERT INTO $TABLE_ACCOUNTS VALUES ('account_3', 'Hesap 3', 3)")
        }
    }
    
    // ==================== COMMANDS ====================
    
    fun saveCommands(botId: String, commandsJson: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            // Delete old commands for this bot
            db.delete(TABLE_COMMANDS, "$COL_CMD_BOT_ID = ?", arrayOf(botId))
            
            // Parse commands - handle both JSONObject and JSONArray
            var commandCount = 0
            try {
                // Try as JSONObject first (old format)
                val commandsObj = JSONObject(commandsJson)
                val keys = commandsObj.keys()
                
                while (keys.hasNext()) {
                    val trigger = keys.next()
                    val cmd = commandsObj.getJSONObject(trigger)
                    
                    val values = ContentValues().apply {
                        put(COL_CMD_ID, "${botId}_$trigger")
                        put(COL_CMD_BOT_ID, botId)
                        put(COL_CMD_TRIGGER, trigger)
                        put(COL_CMD_RESPONSE, cmd.getString("response"))
                        put(COL_CMD_TYPE, cmd.optString("triggerType", "exact"))
                        put(COL_CMD_COOLDOWN, cmd.optInt("cooldownSeconds", 10))
                        put(COL_CMD_MOD_ONLY, if (cmd.optBoolean("modOnly", false)) 1 else 0)
                        put(COL_CMD_ENABLED, if (cmd.optBoolean("enabled", true)) 1 else 0)
                        put(COL_CMD_LAST_USED, cmd.optLong("lastUsedMs", 0))
                    }
                    db.insert(TABLE_COMMANDS, null, values)
                    commandCount++
                }
            } catch (e: JSONException) {
                // Try as JSONArray (new format from UI)
                val commandsArray = JSONArray(commandsJson)
                for (i in 0 until commandsArray.length()) {
                    val cmd = commandsArray.getJSONObject(i)
                    val trigger = cmd.getString("trigger")
                    
                    val values = ContentValues().apply {
                        put(COL_CMD_ID, "${botId}_$trigger")
                        put(COL_CMD_BOT_ID, botId)
                        put(COL_CMD_TRIGGER, trigger)
                        put(COL_CMD_RESPONSE, cmd.getString("response"))
                        put(COL_CMD_TYPE, cmd.optString("triggerType", "exact"))
                        put(COL_CMD_COOLDOWN, cmd.optInt("cooldownSeconds", 10))
                        put(COL_CMD_MOD_ONLY, if (cmd.optBoolean("modOnly", false)) 1 else 0)
                        put(COL_CMD_ENABLED, if (cmd.optBoolean("enabled", true)) 1 else 0)
                        put(COL_CMD_LAST_USED, cmd.optLong("lastUsedMs", 0))
                    }
                    db.insert(TABLE_COMMANDS, null, values)
                    commandCount++
                }
            }
            
            db.setTransactionSuccessful()
            Log.d(TAG, "✓ Saved $commandCount commands for bot: $botId")
        } catch (e: Exception) {
            Log.e(TAG, "Error saving commands: ${e.message}", e)
        } finally {
            db.endTransaction()
        }
    }
    
    fun getCommands(botId: String): String {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_COMMANDS,
            null,
            "$COL_CMD_BOT_ID = ?",
            arrayOf(botId),
            null, null, null
        )
        
        val commandsObj = JSONObject()
        
        cursor.use {
            while (it.moveToNext()) {
                val trigger = it.getString(it.getColumnIndexOrThrow(COL_CMD_TRIGGER))
                val cmd = JSONObject().apply {
                    put("trigger", trigger)
                    put("response", it.getString(it.getColumnIndexOrThrow(COL_CMD_RESPONSE)))
                    put("triggerType", it.getString(it.getColumnIndexOrThrow(COL_CMD_TYPE)))
                    put("cooldownSeconds", it.getInt(it.getColumnIndexOrThrow(COL_CMD_COOLDOWN)))
                    put("modOnly", it.getInt(it.getColumnIndexOrThrow(COL_CMD_MOD_ONLY)) == 1)
                    put("enabled", it.getInt(it.getColumnIndexOrThrow(COL_CMD_ENABLED)) == 1)
                    put("lastUsedMs", it.getLong(it.getColumnIndexOrThrow(COL_CMD_LAST_USED)))
                }
                commandsObj.put(trigger, cmd)
            }
        }
        
        return commandsObj.toString()
    }
    
    // ==================== SCHEDULED MESSAGES ====================
    
    fun saveScheduledMessages(botId: String, messagesJson: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            // Delete old messages for this bot
            db.delete(TABLE_SCHEDULED, "$COL_SCH_BOT_ID = ?", arrayOf(botId))
            
            // Parse and insert new messages
            val messagesArray = JSONArray(messagesJson)
            
            for (i in 0 until messagesArray.length()) {
                val msg = messagesArray.getJSONObject(i)
                
                val values = ContentValues().apply {
                    put(COL_SCH_ID, msg.getString("id"))
                    put(COL_SCH_BOT_ID, botId)
                    put(COL_SCH_MESSAGE, msg.getString("message"))
                    put(COL_SCH_INTERVAL, msg.getInt("intervalSeconds"))
                    put(COL_SCH_ENABLED, if (msg.optBoolean("enabled", true)) 1 else 0)
                    put(COL_SCH_LAST_SENT, msg.optLong("lastSentMs", 0))
                }
                
                db.insert(TABLE_SCHEDULED, null, values)
            }
            
            db.setTransactionSuccessful()
            Log.d(TAG, "✓ Saved ${messagesArray.length()} scheduled messages for bot: $botId")
        } catch (e: Exception) {
            Log.e(TAG, "Error saving scheduled messages: ${e.message}", e)
        } finally {
            db.endTransaction()
        }
    }
    
    fun getScheduledMessages(botId: String): String {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_SCHEDULED,
            null,
            "$COL_SCH_BOT_ID = ?",
            arrayOf(botId),
            null, null, null
        )
        
        val messagesArray = JSONArray()
        
        cursor.use {
            while (it.moveToNext()) {
                val msg = JSONObject().apply {
                    put("id", it.getString(it.getColumnIndexOrThrow(COL_SCH_ID)))
                    put("message", it.getString(it.getColumnIndexOrThrow(COL_SCH_MESSAGE)))
                    put("intervalSeconds", it.getInt(it.getColumnIndexOrThrow(COL_SCH_INTERVAL)))
                    put("enabled", it.getInt(it.getColumnIndexOrThrow(COL_SCH_ENABLED)) == 1)
                    put("lastSentMs", it.getLong(it.getColumnIndexOrThrow(COL_SCH_LAST_SENT)))
                }
                messagesArray.put(msg)
            }
        }
        
        return messagesArray.toString()
    }
    
    // ==================== DONATION RESPONSES ====================
    
    fun saveDonationResponses(botId: String, responsesJson: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            // Delete old responses for this bot
            db.delete(TABLE_DONATIONS, "$COL_DON_BOT_ID = ?", arrayOf(botId))
            
            // Parse and insert new responses
            val responsesArray = JSONArray(responsesJson)
            
            for (i in 0 until responsesArray.length()) {
                val resp = responsesArray.getJSONObject(i)
                
                val values = ContentValues().apply {
                    put(COL_DON_ID, resp.getString("id"))
                    put(COL_DON_BOT_ID, botId)
                    put(COL_DON_TYPE, resp.getString("type"))
                    put(COL_DON_MIN_AMOUNT, resp.getDouble("minAmount"))
                    put(COL_DON_RESPONSE, resp.getString("response"))
                    put(COL_DON_ENABLED, if (resp.optBoolean("enabled", true)) 1 else 0)
                }
                
                db.insert(TABLE_DONATIONS, null, values)
            }
            
            db.setTransactionSuccessful()
            Log.d(TAG, "✓ Saved ${responsesArray.length()} donation responses for bot: $botId")
        } catch (e: Exception) {
            Log.e(TAG, "Error saving donation responses: ${e.message}", e)
        } finally {
            db.endTransaction()
        }
    }
    
    fun getDonationResponses(botId: String): String {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_DONATIONS,
            null,
            "$COL_DON_BOT_ID = ?",
            arrayOf(botId),
            null, null, null
        )
        
        val responsesArray = JSONArray()
        
        cursor.use {
            while (it.moveToNext()) {
                val resp = JSONObject().apply {
                    put("id", it.getString(it.getColumnIndexOrThrow(COL_DON_ID)))
                    put("type", it.getString(it.getColumnIndexOrThrow(COL_DON_TYPE)))
                    put("minAmount", it.getDouble(it.getColumnIndexOrThrow(COL_DON_MIN_AMOUNT)))
                    put("response", it.getString(it.getColumnIndexOrThrow(COL_DON_RESPONSE)))
                    put("enabled", it.getInt(it.getColumnIndexOrThrow(COL_DON_ENABLED)) == 1)
                }
                responsesArray.put(resp)
            }
        }
        
        return responsesArray.toString()
    }
    
    // ==================== ACCOUNTS ====================
    
    fun getAccounts(): String {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_ACCOUNTS,
            null,
            null,
            null,
            null, null,
            "$COL_ACC_ORDER ASC"
        )
        
        val accountsArray = JSONArray()
        
        cursor.use {
            while (it.moveToNext()) {
                val acc = JSONObject().apply {
                    put("id", it.getString(it.getColumnIndexOrThrow(COL_ACC_ID)))
                    put("name", it.getString(it.getColumnIndexOrThrow(COL_ACC_NAME)))
                    put("order", it.getInt(it.getColumnIndexOrThrow(COL_ACC_ORDER)))
                }
                accountsArray.put(acc)
            }
        }
        
        return accountsArray.toString()
    }
    
    fun saveAccount(accountId: String, name: String, order: Int) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_ACC_ID, accountId)
            put(COL_ACC_NAME, name)
            put(COL_ACC_ORDER, order)
        }
        db.insertWithOnConflict(TABLE_ACCOUNTS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
        Log.d(TAG, "✓ Account saved: $accountId - $name")
    }
    
    fun deleteAccount(accountId: String) {
        val db = writableDatabase
        db.delete(TABLE_ACCOUNTS, "$COL_ACC_ID = ?", arrayOf(accountId))
        Log.d(TAG, "✓ Account deleted: $accountId")
    }
    
    fun getNextAccountNumber(): Int {
        val db = readableDatabase
        val cursor = db.rawQuery("SELECT MAX(CAST(SUBSTR($COL_ACC_ID, 9) AS INTEGER)) FROM $TABLE_ACCOUNTS WHERE $COL_ACC_ID LIKE 'account_%'", null)
        var maxNum = 0
        cursor.use {
            if (it.moveToFirst()) {
                maxNum = it.getInt(0)
            }
        }
        return maxNum + 1
    }
}
