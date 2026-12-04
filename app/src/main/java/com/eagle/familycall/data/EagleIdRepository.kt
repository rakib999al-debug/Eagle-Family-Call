
package com.eagle.familycall.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

object EagleIdRepository {

    private val auth = FirebaseAuth.getInstance()
    private val database = FirebaseDatabase.getInstance().reference

    private const val CHARACTERS =
        "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    private fun generateId(): String {
        val random = SecureRandom()
        return buildString {
            repeat(12) {
                append(CHARACTERS[random.nextInt(CHARACTERS.length)])
            }
        }
    }

    suspend fun ensureEagleId(): Result<String> {
        return try {
            val uid = auth.currentUser?.uid
                ?: throw Exception("User not logged in")

            val userRef = database.child("users").child(uid)

            val profile = userRef.get().await()

            val status = profile.child("approvalStatus")
                .getValue(String::class.java)

            if (status != "approved") {
                throw Exception("Account is not approved")
            }

            val existingId = profile.child("eagleId")
                .getValue(String::class.java)

            if (!existingId.isNullOrBlank()) {
                val mapping = database.child("eagleIdLookup")
                    .child(existingId).get().await()

                if (!mapping.exists()) {
                    database.child("eagleIdLookup")
                        .child(existingId).setValue(uid).await()
                } else if (mapping.getValue(String::class.java) != uid) {
                    throw Exception("Eagle ID conflict")
                }

                return Result.success(existingId)
            }

            val newId = generateId()

            userRef.child("eagleId").setValue(newId).await()

            database.child("eagleIdLookup")
                .child(newId).setValue(uid).await()

            Result.success(newId)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
