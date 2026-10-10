package com.mxw01.printpro.chatbot

import android.content.Context
import android.util.Log
import org.json.JSONArray

/**
 * Bağış yanıt motoru
 * - Super Chat, Super Sticker, Membership vb. bağışlara otomatik yanıt verir
 * - Database'den yanıtları yükler
 * - Placeholder'ları değiştirir: {user}, {amount}
 */
class DonationResponseEngine(
    private val context: Context,
    private val botId: String,
    private val sendMessage: (String) -> Unit
) {
    private val TAG = "DonationRespEngine"
    private val database = ChatBotDatabase(context)
    
    data class DonationResponse(
        val id: String,
        val type: String, // superchat, supersticker, membership, membership_gift, membership_renewal
        val minAmount: Double,
        val response: String,
        val enabled: Boolean
    )
    
    private var responses: List<DonationResponse> = emptyList()
    
    init {
        loadResponses()
    }
    
    /**
     * Bağış event'ini işle ve uygun yanıtı gönder
     */
    fun processDonation(
        type: String,
        userName: String,
        amount: Double = 0.0,
        currency: String = "TRY"
    ) {
        Log.d(TAG, "💰 Bağış alındı: $type | $userName | $amount $currency")
        
        // Uygun yanıtı bul
        val matchingResponse = responses
            .filter { it.enabled }
            .filter { it.type == type }
            .filter { amount >= it.minAmount }
            .maxByOrNull { it.minAmount } // En yüksek min amount'u seç
        
        if (matchingResponse != null) {
            // Placeholder'ları değiştir
            val message = matchingResponse.response
                .replace("{user}", userName)
                .replace("{amount}", "$amount $currency")
            
            Log.d(TAG, "✓ Bağış yanıtı gönderiliyor: $message")
            sendMessage(message)
        } else {
            Log.d(TAG, "⚠ Bu bağış için yanıt bulunamadı")
        }
    }
    
    /**
     * Database'den yanıtları yükle
     */
    fun loadResponses() {
        try {
            val responsesJson = database.getDonationResponses(botId)
            val responsesArray = JSONArray(responsesJson)
            val loadedResponses = mutableListOf<DonationResponse>()
            
            for (i in 0 until responsesArray.length()) {
                val resp = responsesArray.getJSONObject(i)
                loadedResponses.add(
                    DonationResponse(
                        id = resp.getString("id"),
                        type = resp.getString("type"),
                        minAmount = resp.getDouble("minAmount"),
                        response = resp.getString("response"),
                        enabled = resp.optBoolean("enabled", true)
                    )
                )
            }
            
            responses = loadedResponses
            Log.d(TAG, "✓ ${responses.size} bağış yanıtı yüklendi")
            
        } catch (e: Exception) {
            Log.e(TAG, "Yanıt yükleme hatası: ${e.message}", e)
            responses = emptyList()
        }
    }
    
    /**
     * Yanıtları yeniden yükle (kullanıcı ayarları değiştirdiğinde)
     */
    fun reload() {
        Log.d(TAG, "Yanıtlar yeniden yükleniyor...")
        loadResponses()
    }
}
