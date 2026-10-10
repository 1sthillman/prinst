package com.mxw01.printpro.youtube

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.*

/**
 * Firebase Firestore ile bakiye yönetimi
 */
class FirebaseBalanceManager {

    private val db = FirebaseFirestore.getInstance()
    private val processedIds = mutableSetOf<String>()

    data class AddBalanceResult(
        val success: Boolean,
        val newBalance: Double = 0.0,
        val error: String? = null
    )

    /**
     * Kullanıcı bakiyesine TL ekle ve YouTube bağışını kaydet
     * OTOMATIK SISTEM - Super Chat/Sticker geldiğinde çalışır
     */
    suspend fun addBalance(
        userId: String,
        amountTL: Double,
        authorName: String,
        youtubeAmountDisplay: String,
        message: String,
        currency: String,
        superChatId: String
    ): AddBalanceResult {
        return try {
            android.util.Log.d("FirebaseBalance", "🔄 Bakiye ekleme başladı - User: $authorName, Amount: $amountTL TL")
            
            // Duplicate kontrolü
            if (processedIds.contains(superChatId)) {
                android.util.Log.w("FirebaseBalance", "⚠️ Duplicate Super Chat ID: $superChatId")
                return AddBalanceResult(success = false, error = "Already processed")
            }

            val userRef = db.collection("users").document(userId)
            
            // Kullanıcı var mı kontrol et
            val userSnapshot = userRef.get().await()
            val userExists = userSnapshot.exists()
            
            if (!userExists) {
                android.util.Log.i("FirebaseBalance", "👤 Yeni kullanıcı oluşturuluyor: $authorName")
                // Yeni kullanıcı oluştur
                userRef.set(hashMapOf(
                    "displayName" to authorName,
                    "channelId" to userId,
                    "balance" to amountTL,
                    "credits" to 0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "createdBy" to "youtube_auto",
                    "isActive" to true,
                    "totalDonated" to amountTL,
                    "donationCount" to 1
                )).await()
                
                android.util.Log.d("FirebaseBalance", "✅ Yeni kullanıcı oluşturuldu ve bakiye eklendi: $amountTL TL")
            } else {
                android.util.Log.i("FirebaseBalance", "👤 Mevcut kullanıcıya bakiye ekleniyor: $authorName")
                // Mevcut kullanıcının bakiyesini artır
                userRef.update(hashMapOf(
                    "balance" to FieldValue.increment(amountTL),
                    "totalDonated" to FieldValue.increment(amountTL),
                    "donationCount" to FieldValue.increment(1),
                    "lastDonation" to FieldValue.serverTimestamp(),
                    "displayName" to authorName // İsim güncellenebilir
                )).await()
                
                android.util.Log.d("FirebaseBalance", "✅ Mevcut kullanıcı bakiyesi güncellendi: +$amountTL TL")
            }

            // Güncel bakiyeyi al
            val updatedSnapshot = userRef.get().await()
            val newBalance = updatedSnapshot.getDouble("balance") ?: amountTL

            // YouTube bağışını kaydet
            val donationData = hashMapOf(
                "userId" to userId,
                "authorName" to authorName,
                "amountTL" to amountTL,
                "amountDisplay" to youtubeAmountDisplay,
                "message" to message,
                "currency" to currency,
                "superChatId" to superChatId,
                "timestamp" to FieldValue.serverTimestamp(),
                "processed" to true,
                "userCreated" to !userExists,
                "type" to if (message == "[Super Sticker]") "super_sticker" else "super_chat"
            )
            
            db.collection("youtube_donations").add(donationData).await()
            android.util.Log.d("FirebaseBalance", "📝 YouTube bağışı kaydedildi")

            // Transaction log
            db.collection("transactions").add(hashMapOf(
                "userId" to userId,
                "type" to "youtube_auto_donation",
                "amount" to amountTL,
                "credits" to 0,
                "description" to "YouTube otomatik bağış - $authorName: $youtubeAmountDisplay",
                "timestamp" to FieldValue.serverTimestamp(),
                "addedBy" to "youtube_system",
                "superChatId" to superChatId,
                "userCreated" to !userExists
            )).await()
            
            android.util.Log.d("FirebaseBalance", "📊 Transaction log kaydedildi")

            processedIds.add(superChatId)
            android.util.Log.d("FirebaseBalance", "🎉 Otomatik bakiye ekleme tamamlandı! Yeni bakiye: $newBalance TL")
            
            AddBalanceResult(success = true, newBalance = newBalance)
        } catch (e: Exception) {
            android.util.Log.e("FirebaseBalance", "❌ Bakiye ekleme hatası: ${e.message}", e)
            AddBalanceResult(success = false, error = e.message)
        }
    }

    /**
     * Super Chat ID daha önce işlendi mi?
     */
    fun isAlreadyProcessed(superChatId: String): Boolean {
        return processedIds.contains(superChatId)
    }

    /**
     * Yeni oturum başlat
     */
    fun startSession(userId: String, url: String): String {
        val sessionId = UUID.randomUUID().toString()
        db.collection("youtube_sessions").document(sessionId).set(
            hashMapOf(
                "userId" to userId,
                "url" to url,
                "startTime" to FieldValue.serverTimestamp(),
                "totalAmount" to 0.0,
                "donationCount" to 0,
                "status" to "active"
            )
        )
        return sessionId
    }

    /**
     * Oturum istatistiklerini güncelle
     */
    fun updateSessionStats(sessionId: String, amountTL: Double, lastDonor: String) {
        db.collection("youtube_sessions").document(sessionId).update(
            mapOf(
                "totalAmount" to FieldValue.increment(amountTL),
                "donationCount" to FieldValue.increment(1),
                "lastDonor" to lastDonor,
                "lastUpdate" to FieldValue.serverTimestamp()
            )
        )
    }

    /**
     * Oturumu sonlandır
     */
    fun endSession(sessionId: String) {
        db.collection("youtube_sessions").document(sessionId).update(
            mapOf(
                "endTime" to FieldValue.serverTimestamp(),
                "status" to "ended"
            )
        )
    }
}
