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
        return try {
            val result = auth.createUserWithEmailAndPassword(
                email.trim(),
                password
            ).await()

            val uid = result.user?.uid
                ?: return Result.failure(Exception("Account creation failed"))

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
                ?: return Result.failure(Exception("Login failed"))

            val snapshot = database.child("users")
                .child(uid)
                .child("approvalStatus")
                .get()
                .await()

            val status = snapshot.getValue(String::class.java)

            when (status) {
                "approved" -> Result.success("approved")
                "pending" -> Result.success("pending")
                else -> {
                    auth.signOut()
                    Result.failure(Exception("Account not approved"))
                }
            }

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun signOut() {
        auth.signOut()
    }
}
