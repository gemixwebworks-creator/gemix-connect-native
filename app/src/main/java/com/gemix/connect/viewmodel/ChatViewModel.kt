package com.gemix.connect.viewmodel

import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.ViewModel
import com.gemix.connect.data.ChatRepository
import com.gemix.connect.data.GemixMessage

class ChatViewModel : ViewModel() {
    val messages = mutableStateListOf<GemixMessage>()

    fun sendMessage(text: String) {
        if (text.isBlank()) return
        val msg = GemixMessage(
            id = System.currentTimeMillis().toString(),
            text = text,
            senderId = "me",
            status = "sent",
            timestamp = System.currentTimeMillis()
        )
        messages.add(msg)
        simulateDelivery(msg)
    }

    private fun simulateDelivery(msg: GemixMessage) {
        val idx = messages.indexOf(msg)
        if (idx == -1) return
        // Peer online ah iruntha delivered, illana sent la ye irukum
        // Real Firebase la ithu onSnapshot la irunthu varum
        messages[idx] = msg.copy(status = "delivered", delivered = true)
    }

    fun markAsRead() {
        for (i in messages.indices) {
            if (messages[i].senderId == "me") {
                messages[i] = messages[i].copy(status = "read")
            }
        }
    }

    fun getTick(msg: GemixMessage): String {
        return ChatRepository.computeTick(msg)
    }
}
