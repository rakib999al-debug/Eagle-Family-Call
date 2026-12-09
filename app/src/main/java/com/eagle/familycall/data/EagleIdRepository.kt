
package com.eagle.familycall.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.tasks.await

object EagleIdRepository {

    private val auth = FirebaseAuth.getInstance()

    private val database by lazy {
        FirebaseDatabase.getInstance(
            "https://eagle-family-call-default-rtdb.asia-southeast1.firebasedatabase.app"
        ).reference
    }

    suspend fun ensureEagleId(): Result<String> {
        return try {
            val uid = auth.currentUser?.uid
                ?: throw Exception("User not logged in")

            val userRef = database.child("users").child(uid)
            val profile = userRef.get().await()

            if (!profile.exists()) {
                throw Exception("User profile not found")
            }

            val status = profile.child("approvalStatus")
                .getValue(String::class.java)

            val approved = profile.child("approved")
                .getValue(Boolean::class.java) == true

            if (status != "approved" && !approved) {
                throw Exception("Account is not approved")
            }

            val existingId = profile.child("eagleId")
                .getValue(String::class.java)
                ?.trim()
                .orEmpty()

            if (existingId.isNotBlank()) {
                val lookupRef = database
                    .child("eagle_ids")
                    .child(existingId)

                val mapping = lookupRef.get().await()

                if (!mapping.exists()) {
                    lookupRef.setValue(uid).await()
                } else {
                    val mappedUid = mapping.getValue(String::class.java)

                    if (mappedUid != uid) {
                        throw Exception("Eagle ID conflict")
                    }
                }

                return Result.success(existingId)
            }

            throw Exception(
                "Eagle ID is not assigned yet. Please sign in again."
            )

        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
