
package com.eagle.familycall.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.tasks.await

data class EagleContactResult(
    val uid: String,
    val name: String,
    val eagleId: String
)

object ContactSearchRepository {

    private val auth = FirebaseAuth.getInstance()
    private val database = FirebaseDatabase.getInstance().reference

    suspend fun searchByEagleId(
        input: String
    ): Result<EagleContactResult?> {
        return try {
            val currentUid = auth.currentUser?.uid
                ?: throw Exception("Please sign in first")

            val eagleId = input.trim().uppercase()

            if (!eagleId.matches(Regex("^[A-HJ-NP-Z2-9]{12}$"))) {
                throw Exception("Enter a valid 12-character Eagle ID")
            }

            val snapshot = database
                .child("eagleIdLookup")
                .child(eagleId)
                .get()
                .await()

            if (!snapshot.exists()) {
                return Result.success(null)
            }

            val uid = snapshot.child("uid")
                .getValue(String::class.java)
                ?: throw Exception("Invalid contact profile")

            val name = snapshot.child("name")
                .getValue(String::class.java)
                ?: "Family Member"

            val savedId = snapshot.child("eagleId")
                .getValue(String::class.java)
                ?: throw Exception("Invalid Eagle ID")

            if (uid == currentUid) {
                throw Exception("You cannot add yourself")
            }

            Result.success(
                EagleContactResult(
                    uid = uid,
                    name = name,
                    eagleId = savedId
                )
            )

        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
