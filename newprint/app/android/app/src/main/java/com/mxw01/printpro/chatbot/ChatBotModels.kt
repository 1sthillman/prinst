package com.mxw01.printpro.chatbot

// Data sınıfları
data class ChatMessage(
    val author: String,
    val message: String,
    val timestamp: Long,
    val isModerator: Boolean = false,
    val isMember: Boolean = false,
    val isVerified: Boolean = false
)

data class ChatCommand(
    val id: String,
    var trigger: String,
    var response: String,
    var triggerType: TriggerType = TriggerType.CONTAINS,
    var condition: CommandCondition = CommandCondition.NONE,
    var customCondition: String = "",
    var enabled: Boolean = true,
    var cooldown: Long = 5000L,
    var minDelay: Long = 500L,
    var maxDelay: Long = 2000L,
    var singleTrigger: Boolean = false,
    var priority: Int = 0
)

enum class TriggerType {
    EXACT_MATCH,      // Tam eşleşme: "!komut"
    CONTAINS,         // İçerir: "merhaba" -> "merhaba nasılsın"
    STARTS_WITH,      // İle başlar: "!" -> "!herhangi"
    REGEX,            // Regex pattern
    KEYWORD_LIST      // Anahtar kelime listesi: "teşekkür,sağol,thanks"
}

enum class CommandCondition {
    NONE,                 // Koşul yok
    MODERATOR_ONLY,       // Sadece moderatörler
    MEMBER_ONLY,          // Sadece üyeler
    VERIFIED_ONLY,        // Sadece onaylı hesaplar
    NEW_VIEWER,           // Yeni izleyiciler (< 3 mesaj)
    REGULAR_VIEWER,       // Düzenli izleyiciler (>= 10 mesaj)
    FIRST_TIME_CHATTER,   // İlk kez yazanlar
    CUSTOM                // Özel koşul (expression)
}

data class BotSettings(
    var globalCooldown: Long = 2000L,
    var perUserCooldown: Long = 10000L,
    var maxMessagesPerMinute: Int = 20,
    var enableSpamProtection: Boolean = true,
    var enableModeratorBypass: Boolean = true,
    var enableMemberPriority: Boolean = true
)

data class UserStats(
    val username: String,
    var firstSeen: Long,
    var lastSeen: Long,
    var messageCount: Int = 0,
    var totalWatchTime: Long = 0
)

data class BotResponse(
    val text: String,
    val delay: Long
)

// Extension fonksiyonlar
fun TriggerType.displayName(): String = when (this) {
    TriggerType.EXACT_MATCH -> "Tam Eşleşme (!komut)"
    TriggerType.CONTAINS -> "İçerir (merhaba)"
    TriggerType.STARTS_WITH -> "İle Başlar (!)"
    TriggerType.REGEX -> "Regex Pattern"
    TriggerType.KEYWORD_LIST -> "Anahtar Kelime Listesi"
}

fun CommandCondition.displayName(): String = when (this) {
    CommandCondition.NONE -> "Koşul Yok"
    CommandCondition.MODERATOR_ONLY -> "Sadece Moderatörler"
    CommandCondition.MEMBER_ONLY -> "Sadece Üyeler"
    CommandCondition.VERIFIED_ONLY -> "Sadece Onaylı Hesaplar"
    CommandCondition.NEW_VIEWER -> "Yeni İzleyiciler"
    CommandCondition.REGULAR_VIEWER -> "Düzenli İzleyiciler"
    CommandCondition.FIRST_TIME_CHATTER -> "İlk Kez Yazanlar"
    CommandCondition.CUSTOM -> "Özel Koşul"
}
