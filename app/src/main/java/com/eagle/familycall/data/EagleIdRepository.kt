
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

            val name = profile.child("name")
                .getValue(String::class.java)
                ?: "Family Member"

            val existingId = profile.child("eagleId")
                .getValue(String::class.java)

            if (!existingId.isNullOrBlank()) {
                val lookupRef = database.child("eagleIdLookup")
                    .child(existingId)

                val mapping = lookupRef.get().await()

                if (!mapping.exists()) {
                    lookupRef.setValue(
                        mapOf(
                            "uid" to uid,
                            "name" to name,
                            "eagleId" to existingId
                        )
                    ).await()
                } else {
                    val mappedUid = mapping.child("uid")
                        .getValue(String::class.java)

                    if (mappedUid != uid) {
                        throw Exception("Eagle ID conflict")
                    }
                }

                return Result.success(existingId)
            }

            val newId = generateId()
            val lookupRef = database.child("eagleIdLookup")
                .child(newId)

            userRef.child("eagleId").setValue(newId).await()

            lookupRef.setValue(
                mapOf(
                    "uid" to uid,
                    "name" to name,
                    "eagleId" to newId
                )
            ).await()

            Result.success(newId)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
