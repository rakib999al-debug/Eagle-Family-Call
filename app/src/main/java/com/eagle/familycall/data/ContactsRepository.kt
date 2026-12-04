
package com.eagle.familycall.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.tasks.await

data class SavedContact(
    val uid: String,
    val name: String,
    val eagleId: String,
    val addedAt: Long
)

object ContactsRepository {

    private val auth = FirebaseAuth.getInstance()
    private val database = FirebaseDatabase.getInstance().reference

    suspend fun getMyContacts(): Result<List<SavedContact>> {
        return try {
            val uid = auth.currentUser?.uid
                ?: throw Exception("Please sign in first")

            val profile = database.child("users")
                .child(uid)
                .get()
                .await()

            if (profile.child("approvalStatus")
                    .getValue(String::class.java) != "approved"
            ) {
                throw Exception("Your account is not approved")
            }

            val snapshot = database.child("contacts")
                .child(uid)
                .get()
                .await()

            val contacts = snapshot.children.mapNotNull { item ->
                val contactUid = item.child("uid")
                    .getValue(String::class.java)
                    ?: item.key
                    ?: return@mapNotNull null

                val name = item.child("name")
                    .getValue(String::class.java)
                    ?: "Family Member"

                val eagleId = item.child("eagleId")
                    .getValue(String::class.java)
                    ?: ""

                val addedAt = item.child("addedAt")
                    .getValue(Long::class.java)
                    ?: 0L

                SavedContact(
                    uid = contactUid,
                    name = name,
                    eagleId = eagleId,
                    addedAt = addedAt
                )
            }.sortedBy { it.name.lowercase() }

            Result.success(contacts)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
