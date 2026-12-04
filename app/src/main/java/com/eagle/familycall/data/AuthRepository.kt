
package com.eagle.familycall.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.tasks.await

object AuthRepository {

    private val auth = FirebaseAuth.getInstance()
    private val database = FirebaseDatabase.getInstance().reference

    val currentUserId: String?
        get() = auth.currentUser?.uid

    suspend fun register(
        name: String,
        email: String,
        password: String,
        country: String
    ): Result<Unit> {
        var createdUser = false

        return try {
            val result = auth.createUserWithEmailAndPassword(
                email.trim(),
                password
            ).await()

            createdUser = true

            val uid = result.user?.uid
                ?: throw Exception("Account creation failed")

            val profile = mapOf(
                "uid" to uid,
                "name" to name.trim(),
                "email" to email.trim(),
                "country" to country,
                "approvalStatus" to "pending",
                "createdAt" to System.currentTimeMillis()
            )

            database.child("users")
                .child(uid)
                .setValue(profile)
                .await()

            Result.success(Unit)

        } catch (e: Exception) {
            if (createdUser) {
                try {
                    auth.currentUser?.delete()?.await()
                } catch (_: Exception) {
                    // Cleanup will be retried manually if needed.
                }
            }

            auth.signOut()
            Result.failure(e)
        }
    }

    suspend fun login(
        email: String,
        password: String
    ): Result<String> {
        return try {
            val result = auth.signInWithEmailAndPassword(
                email.trim(),
                password
            ).await()

            val uid = result.user?.uid
                ?: throw Exception("Login failed")

            val snapshot = database.child("users")
                .child(uid)
                .child("approvalStatus")
                .get()
                .await()

            when (snapshot.getValue(String::class.java)) {
                "approved" -> Result.success("approved")
                "pending" -> Result.success("pending")
                else -> {
                    auth.signOut()
                    Result.failure(Exception("Account not approved"))
                }
            }

        } catch (e: Exception) {
            auth.signOut()
            Result.failure(e)
        }
    }

    fun signOut() {
        auth.signOut()
    }
}
