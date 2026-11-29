package com.gemix.connect.data

data class GemixMessage(
    val id: String = "",
    val text: String = "",
    val senderId: String = "",
    val status: String = "sent",
    val delivered: Boolean = false,
    val timestamp: Long = 0L
)

data class GemixUser(
    val gemixNum: String = "",
    val name: String = "",
    val userId: String = "",
    val masterKey: String = "",
    val avatarUrl: String = "",
    val isOnline: Boolean = false,
    val lastSeen: Long = 0L
)

object ChatRepository {
    fun computeTick(msg: GemixMessage): String {
        if (msg.status == "read" || msg.status == "seen") return "read"
        if (msg.delivered || msg.status == "delivered") return "delivered"
        return "sent"
    }

    fun tickSymbol(tick: String): String {
        return when (tick) {
            "sent" -> "✓"
            "delivered" -> "✓✓"
            "read" -> "✓✓"
            else -> "✓"
        }
    }

    fun isPeerFresh(lastSeen: Long): Boolean {
        if (lastSeen == 0L) return false
        return (System.currentTimeMillis() - lastSeen) < 45000
    }
}
