package com.mxw01.printpro.chatbot

data class ScheduledMessage(
    val id: String,
    val message: String,
    val intervalSeconds: Int,
    val enabled: Boolean,
    var lastSentMs: Long = 0L
)

data class DonationResponse(
    val id: String,
    val type: String, // superchat, supersticker, membership, membership_gift
    val minAmount: Double, // TL cinsinden minimum tutar
    val response: String, // {user} ve {amount} placeholder'ları
    val enabled: Boolean
)
