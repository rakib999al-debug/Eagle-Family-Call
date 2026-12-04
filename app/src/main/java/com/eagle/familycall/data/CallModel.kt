
package com.eagle.familycall.data

data class CallModel(
    val callId: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val calleeId: String = "",
    val calleeName: String = "",
    val callType: String = "audio",
    val status: String = "ringing",
    val sdpOffer: String? = null,
    val sdpAnswer: String? = null,
    val createdAt: Long = 0L
)

data class IceCandidateModel(
    val candidate: String = "",
    val sdpMid: String? = null,
    val sdpMLineIndex: Int = 0
)
