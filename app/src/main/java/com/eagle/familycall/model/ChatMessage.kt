
package com.eagle.familycall.model

import com.google.firebase.database.IgnoreExtraProperties

@IgnoreExtraProperties
data class ChatMessage(
    val messageId: String = "",
    val chatId: String = "",

    val senderId: String = "",
    val receiverId: String = "",

    // Encrypted message content
    val version: Int = 1,
    val ciphertext: String = "",
    val nonce: String = "",
    val wrappedKeys: Map<String, String> = emptyMap(),

    // Message information
    val type: String = "text",
    val timestamp: Long = 0L,

    // Delivery status
    val deliveredAt: Long = 0L,
    val seenAt: Long = 0L,

    // Message state
    val deleted: Boolean = false
)

@IgnoreExtraProperties
data class ChatConversation(
    val chatId: String = "",
    val memberIds: List<String> = emptyList(),
    val lastMessageTime: Long = 0L,
    val lastMessageSenderId: String = "",
    val unreadCount: Map<String, Int> = emptyMap()
)

@IgnoreExtraProperties
data class ChatTypingStatus(
    val uid: String = "",
    val typing: Boolean = false,
    val updatedAt: Long = 0L
)
