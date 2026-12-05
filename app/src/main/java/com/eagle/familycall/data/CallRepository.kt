
package com.eagle.familycall.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*
import kotlinx.coroutines.tasks.await

object CallRepository {

    private val database = FirebaseDatabase.getInstance().reference
    private val calls = database.child("calls")

    private fun currentUid(): String =
        FirebaseAuth.getInstance().currentUser?.uid
            ?: throw Exception("Please sign in first")

    suspend fun createCall(
        calleeId: String,
        callerName: String,
        calleeName: String,
        callType: String
    ): Result<String> {

        return try {

            val callerId = currentUid()

            require(callerId != calleeId) {
                "You cannot call yourself"
            }

            require(callType == "audio" || callType == "video") {
                "Invalid call type"
            }

            val callRef = calls.push()

            val callId = callRef.key
                ?: throw Exception("Could not create call ID")

            val call = CallModel(
                callId = callId,
                callerId = callerId,
                callerName = callerName,
                calleeId = calleeId,
                calleeName = calleeName,
                callType = callType,
                status = "ringing",
                createdAt = System.currentTimeMillis()
            )

            callRef.setValue(call).await()

            Result.success(callId)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendOffer(
        callId: String,
        sdp: String
    ): Result<Unit> = updateSdp(callId, "sdpOffer", sdp)

    suspend fun sendAnswer(
        callId: String,
        sdp: String
    ): Result<Unit> = updateSdp(callId, "sdpAnswer", sdp)

    private suspend fun updateSdp(
        callId: String,
        field: String,
        sdp: String
    ): Result<Unit> {

        return try {

            require(sdp.isNotBlank()) {
                "SDP cannot be empty"
            }

            calls.child(callId)
                .child(field)
                .setValue(sdp)
                .await()

            Result.success(Unit)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addIceCandidate(
        callId: String,
        candidate: IceCandidateModel,
        isCaller: Boolean
    ): Result<Unit> {

        return try {

            val uid = currentUid()
            val snapshot = calls.child(callId).get().await()

            val callerId = snapshot.child("callerId")
                .getValue(String::class.java)

            val calleeId = snapshot.child("calleeId")
                .getValue(String::class.java)

            val correctRole =
                if (isCaller) uid == callerId else uid == calleeId

            require(correctRole) {
                "You are not allowed to send this candidate"
            }

            val node = if (isCaller) {
                "callerCandidates"
            } else {
                "calleeCandidates"
            }

            val candidateRef = calls.child(callId)
                .child(node)
                .push()

            val values = mutableMapOf<String, Any>(
                "candidate" to candidate.candidate,
                "sdpMLineIndex" to candidate.sdpMLineIndex
            )

            candidate.sdpMid?.let {
                values["sdpMid"] = it
            }

            candidateRef.setValue(values).await()

            Result.success(Unit)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateCallStatus(
        callId: String,
        status: String
    ): Result<Unit> {

        return try {

            require(
                status in setOf(
                    "accepted",
                    "rejected",
                    "cancelled",
                    "ended",
                    "missed"
                )
            ) {
                "Invalid call status"
            }

            calls.child(callId)
                .child("status")
                .setValue(status)
                .await()

            Result.success(Unit)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun listenToCall(
        callId: String,
        onUpdate: (CallModel?) -> Unit,
        onError: (String) -> Unit
    ): ValueEventListener {

        val listener = object : ValueEventListener {

            override fun onDataChange(snapshot: DataSnapshot) {
                onUpdate(snapshot.getValue(CallModel::class.java))
            }

            override fun onCancelled(error: DatabaseError) {
                onError(error.message)
            }
        }

        calls.child(callId).addValueEventListener(listener)

        return listener
    }

    fun listenToCandidates(
        callId: String,
        isCaller: Boolean,
        onCandidate: (IceCandidateModel) -> Unit,
        onError: (String) -> Unit
    ): ChildEventListener {

        val node = if (isCaller) {
            "calleeCandidates"
        } else {
            "callerCandidates"
        }

        val listener = object : ChildEventListener {

            override fun onChildAdded(
                snapshot: DataSnapshot,
                previousChildName: String?
            ) {
                snapshot.getValue(IceCandidateModel::class.java)
                    ?.let(onCandidate)
            }

            override fun onChildChanged(
                snapshot: DataSnapshot,
                previousChildName: String?
            ) = Unit

            // Firebase callback requires only DataSnapshot here
            override fun onChildRemoved(
                snapshot: DataSnapshot
            ) = Unit

            override fun onChildMoved(
                snapshot: DataSnapshot,
                previousChildName: String?
            ) = Unit

            override fun onCancelled(error: DatabaseError) {
                onError(error.message)
            }
        }

        calls.child(callId)
            .child(node)
            .addChildEventListener(listener)

        return listener
    }

    fun removeCallListener(
        callId: String,
        listener: ValueEventListener
    ) {
        calls.child(callId).removeEventListener(listener)
    }

    fun removeCandidateListener(
        callId: String,
        isCaller: Boolean,
        listener: ChildEventListener
    ) {

        val node = if (isCaller) {
            "calleeCandidates"
        } else {
            "callerCandidates"
        }

        calls.child(callId)
            .child(node)
            .removeEventListener(listener)
    }
}
