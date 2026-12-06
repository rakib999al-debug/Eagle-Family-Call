package com.eagle.familycall.model

import com.google.firebase.database.IgnoreExtraProperties

@IgnoreExtraProperties
data class User(
    val uid: String = "",
    val email: String = "",
    val name: String = "",
    val location: String = "Qatar", // Qatar or Bangladesh
    val eagleId: String = "",
    val approvalStatus: String = "",
    val avatarBase64: String = "",
    val bio: String = "",
    val createdAt: Long = 0L,
    val fcmToken: String = "",
    val online: Boolean = false,
    val lastSeen: Long = 0L
)

@IgnoreExtraProperties
data class ContactRequest(
    val requestId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderEagleId: String = "",
    val senderLocation: String = "",
    val receiverId: String = "",
    val receiverName: String = "",
    val status: String = "pending", // pending, accepted, rejected
    val timestamp: Long = 0L
)

@IgnoreExtraProperties
data class CallModel(
    val callId: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val callerLocation: String = "",
    val calleeId: String = "",
    val calleeName: String = "",
    val calleeLocation: String = "",
    val callType: String = "audio", // audio or video
    val status: String = "ringing", // ringing, accepted, rejected, ended, missed, busy
    val sdpOffer: String? = null,
    val sdpAnswer: String? = null,
    val timestamp: Long = 0L,
    val endedAt: Long = 0L
)

@IgnoreExtraProperties
data class IncomingCallIndex(
    val callId: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val callerLocation: String = "",
    val callType: String = "audio",
    val status: String = "ringing",
    val timestamp: Long = 0L
)

@IgnoreExtraProperties
data class CallHistoryItem(
    val id: String = "",
    val peerId: String = "",
    val peerName: String = "",
    val peerLocation: String = "",
    val callType: String = "audio",
    val direction: String = "outgoing", // incoming or outgoing
    val durationSeconds: Int = 0,
    val timestamp: Long = 0L,
    val status: String = "completed" // completed, missed, rejected
)

sealed class ProfileLoadState {
    data object Loading : ProfileLoadState()
    data class Ready(val user: User) : ProfileLoadState()
    data class Error(val message: String) : ProfileLoadState()
}

sealed class FamilySearchResult {
    data class Found(
        val user: User,
        val isAlreadyContact: Boolean,
        val isPendingRequest: Boolean
    ) : FamilySearchResult()
    data object NotFound : FamilySearchResult()
    data object CannotAddSelf : FamilySearchResult()
    data object NotApproved : FamilySearchResult()
    data class Error(val message: String) : FamilySearchResult()
}
