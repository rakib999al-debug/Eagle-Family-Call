package com.eagle.familycall.model

data class User(
    val uid: String = "",
    val email: String = "",
    val name: String = "",
    val location: String = "Qatar", // Qatar or Bangladesh
    val eagleId: String = "",
    val approved: Boolean = false,
    val fcmToken: String = "",
    val online: Boolean = false
)

data class ContactRequest(
    val requestId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderEagleId: String = "",
    val receiverId: String = "",
    val status: String = "pending" // pending, accepted, rejected
)

data class CallModel(
    val callId: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val calleeId: String = "",
    val calleeName: String = "",
    val callType: String = "video", // video or audio
    val status: String = "ringing", // ringing, accepted, rejected, ended, missed
    val sdpOffer: String? = null,
    val sdpAnswer: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class CallHistoryItem(
    val id: String = "",
    val peerName: String = "",
    val peerLocation: String = "",
    val callType: String = "video",
    val direction: String = "outgoing", // incoming or outgoing
    val durationSeconds: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val status: String = "completed" // completed, missed, rejected
)
