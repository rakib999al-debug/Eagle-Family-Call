
package com.eagle.familycall.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.tasks.await

data class AdminMember(
    val uid: String,
    val name: String,
    val email: String,
    val country: String,
    val status: String
)

object AdminRepository {

    private const val ADMIN_UID = "MfJFcLAZ5WQ5dVNxb3qSWzqPPCk1"

    private val auth = FirebaseAuth.getInstance()
    private val database = FirebaseDatabase.getInstance().reference

    private fun checkAdmin() {
        if (auth.currentUser?.uid != ADMIN_UID) {
            throw Exception("Admin access denied")
        }
    }

    suspend fun getMembers(): Result<List<AdminMember>> {
        return try {
            checkAdmin()

            val snapshot = database.child("users").get().await()

            val members = snapshot.children.mapNotNull { item ->
                val uid = item.key ?: return@mapNotNull null

                AdminMember(
                    uid = uid,
                    name = item.child("name")
                        .getValue(String::class.java) ?: "Unknown",
                    email = item.child("email")
                        .getValue(String::class.java) ?: "",
                    country = item.child("country")
                        .getValue(String::class.java) ?: "",
                    status = item.child("approvalStatus")
                        .getValue(String::class.java) ?: "unknown"
                )
            }.sortedBy { it.status }

            Result.success(members)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateApproval(
        uid: String,
        status: String
    ): Result<Unit> {
        return try {
            checkAdmin()

            if (status != "approved" && status != "rejected") {
                throw Exception("Invalid approval status")
            }

            database.child("users")
                .child(uid)
                .child("approvalStatus")
                .setValue(status)
                .await()

            Result.success(Unit)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
