
package com.eagle.familycall.data

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.tasks.await

object AuthRepository {

    private const val TAG = "EAGLE_REGISTER"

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
            Log.d(TAG, "Starting registration")

            // Step 1: Create Firebase Authentication account
            val result = auth.createUserWithEmailAndPassword(
                email.trim(),
                password
            ).await()

            createdUser = true

            val uid = result.user?.uid
                ?: throw Exception("Account creation failed: UID is null")

            Log.d(TAG, "Authentication account created. UID: $uid")

            // Step 2: Prepare pending user profile
            val profile = mapOf(
                "uid" to uid,
                "name" to name.trim(),
                "email" to email.trim(),
                "country" to country,
                "approvalStatus" to "pending",
                "createdAt" to System.currentTimeMillis()
            )

            // Step 3: Save profile in Realtime Database
            Log.d(TAG, "Writing user profile to Realtime Database")

            database.child("users")
                .child(uid)
                .setValue(profile)
                .await()

            Log.d(TAG, "Registration completed successfully")

            Result.success(Unit)

        } catch (e: Exception) {

            Log.e(TAG, "REGISTRATION FAILED", e)
            Log.e(TAG, "Error message: ${e.message}")

            // Clean up newly created Authentication account
            if (createdUser) {
                try {
                    auth.currentUser?.delete()?.await()
                    Log.d(TAG, "Temporary Authentication account deleted")
                } catch (cleanupError: Exception) {
                    Log.e(TAG, "Account cleanup failed", cleanupError)
                }
            }

            auth.signOut()

            Result.failure(
                Exception(
                    e.message ?: "Registration failed. Check Firebase configuration and rules.",
                    e
                )
            )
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
                ?: throw Exception("Login failed: UID is null")

            val snapshot = database.child("users")
                .child(uid)
                .child("approvalStatus")
                .get()
                .await()

            when (snapshot.getValue(String::class.java)) {

                "approved" -> {
                    Result.success("approved")
                }

                "pending" -> {
                    Result.success("pending")
                }

                else -> {
                    auth.signOut()
                    Result.failure(
                        Exception("Account not approved or profile not found")
                    )
                }
            }

        } catch (e: Exception) {
            Log.e(TAG, "LOGIN FAILED", e)
            auth.signOut()
            Result.failure(e)
        }
    }

    fun signOut() {
        auth.signOut()
    }
}
