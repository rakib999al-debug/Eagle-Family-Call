package com.eagle.familycall.data

import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.tasks.await

object CallRepository {

    private val calls = FirebaseDatabase.getInstance()
        .reference.child("calls")

    suspend fun createCall(
        calleeId: String,
        calleeName: String,
        callType: String
    ): Result<String> {
        return try {
            val callerId = com.google.firebase.auth.FirebaseAuth
                .getInstance().currentUser?.uid
                ?: throw Exception("Please sign in first")

            val callRef = calls.push()
            val callId = callRef.key
                ?: throw Exception("Could not create call ID")

            val call = CallModel(
                callId = callId,
                callerId = callerId,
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

    suspend fun updateCallStatus(
        callId: String,
        status: String
    ): Result<Unit> {
        return try {
            calls.child(callId)
                .child("status")
                .setValue(status)
                .await()

            Result.success(Unit)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
