
package com.eagle.familycall.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.tasks.await

data class ContactRequest(
    val fromUid: String,
    val fromName: String,
    val fromEagleId: String,
    val status: String,
    val createdAt: Long
)

object ContactRequestRepository {

    private val auth = FirebaseAuth.getInstance()
    private val database = FirebaseDatabase.getInstance().reference

    private fun currentUid(): String {
        return auth.currentUser?.uid
            ?: throw Exception("Please sign in first")
    }

    suspend fun sendRequest(
        contact: EagleContactResult
    ): Result<Unit> {
        return try {
            val uid = currentUid()

            if (uid == contact.uid) {
                throw Exception("You cannot add yourself")
            }

            val profile = database.child("users")
                .child(uid).get().await()

            if (profile.child("approvalStatus")
                    .getValue(String::class.java) != "approved"
            ) {
                throw Exception("Your account is not approved")
            }

            val name = profile.child("name")
                .getValue(String::class.java) ?: "Family Member"

            val eagleId = profile.child("eagleId")
                .getValue(String::class.java)
                ?: throw Exception("Your Eagle ID is missing")

            val contactRef = database.child("contacts")
                .child(uid).child(contact.uid)

            if (contactRef.get().await().exists()) {
                throw Exception("This member is already in your contacts")
            }

            val requestRef = database.child("contactRequests")
                .child(contact.uid).child(uid)

            if (requestRef.get().await().exists()) {
                throw Exception("A request already exists")
            }

            val request = mapOf(
                "fromUid" to uid,
                "toUid" to contact.uid,
                "fromName" to name,
                "fromEagleId" to eagleId,
                "toName" to contact.name,
                "toEagleId" to contact.eagleId,
                "status" to "pending",
                "createdAt" to System.currentTimeMillis()
            )

            requestRef.setValue(request).await()

            Result.success(Unit)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getIncomingRequests():
        Result<List<ContactRequest>> {
        return try {
            val uid = currentUid()

            val snapshot = database.child("contactRequests")
                .child(uid).get().await()

            val requests = snapshot.children.mapNotNull { item ->
                val status = item.child("status")
                    .getValue(String::class.java)

                if (status != "pending") {
                    return@mapNotNull null
                }

                ContactRequest(
                    fromUid = item.child("fromUid")
                        .getValue(String::class.java)
                        ?: return@mapNotNull null,
                    fromName = item.child("fromName")
                        .getValue(String::class.java) ?: "Family Member",
                    fromEagleId = item.child("fromEagleId")
                        .getValue(String::class.java) ?: "",
                    status = status,
                    createdAt = item.child("createdAt")
                        .getValue(Long::class.java) ?: 0L
                )
            }

            Result.success(requests)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun acceptRequest(
        fromUid: String
    ): Result<Unit> {
        return try {
            val uid = currentUid()

            val requestRef = database.child("contactRequests")
                .child(uid).child(fromUid)

            val request = requestRef.get().await()

            if (!request.exists()) {
                throw Exception("Request is no longer available")
            }

            val status = request.child("status")
                .getValue(String::class.java)

            if (status != "pending" && status != "accepted") {
                throw Exception("Request is no longer available")
            }

            val senderName = request.child("fromName")
                .getValue(String::class.java) ?: "Family Member"

            val senderEagleId = request.child("fromEagleId")
                .getValue(String::class.java)
                ?: throw Exception("Sender Eagle ID is missing")

            val myProfile = database.child("users")
                .child(uid).get().await()

            if (myProfile.child("approvalStatus")
                    .getValue(String::class.java) != "approved"
            ) {
                throw Exception("Your account is not approved")
            }

            val myName = myProfile.child("name")
                .getValue(String::class.java) ?: "Family Member"

            val myEagleId = myProfile.child("eagleId")
                .getValue(String::class.java)
                ?: throw Exception("Your Eagle ID is missing")

            // Mark the request accepted first.
            if (status == "pending") {
                requestRef.child("status")
                    .setValue("accepted").await()
            }

            val timestamp = System.currentTimeMillis()

            // Add sender to recipient's contacts.
            val recipientContact = mapOf(
                "uid" to fromUid,
                "name" to senderName,
                "eagleId" to senderEagleId,
                "addedAt" to timestamp
            )

            // Add recipient to sender's contacts.
            val senderContact = mapOf(
                "uid" to uid,
                "name" to myName,
                "eagleId" to myEagleId,
                "addedAt" to timestamp
            )

            val updates = mapOf(
                "contacts/$uid/$fromUid" to recipientContact,
                "contacts/$fromUid/$uid" to senderContact
            )

            database.updateChildren(updates).await()

            Result.success(Unit)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun rejectRequest(
        fromUid: String
    ): Result<Unit> {
        return try {
            val uid = currentUid()

            val requestRef = database.child("contactRequests")
                .child(uid).child(fromUid)

            val request = requestRef.get().await()

            if (!request.exists() ||
                request.child("status")
                    .getValue(String::class.java) != "pending"
            ) {
                throw Exception("Request is no longer available")
            }

            requestRef.child("status")
                .setValue("rejected").await()

            Result.success(Unit)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncAcceptedContact(
        otherUid: String
    ): Result<Unit> {
        return try {
            val uid = currentUid()

            val request = database.child("contactRequests")
                .child(otherUid).child(uid).get().await()

            if (request.child("status")
                    .getValue(String::class.java) != "accepted"
            ) {
                throw Exception("Contact request is not accepted")
            }

            val name = request.child("toName")
                .getValue(String::class.java)
                ?: throw Exception("Contact name is missing")

            val eagleId = request.child("toEagleId")
                .getValue(String::class.java)
                ?: throw Exception("Contact Eagle ID is missing")

            database.child("contacts").child(uid).child(otherUid)
                .setValue(
                    mapOf(
                        "uid" to otherUid,
                        "name" to name,
                        "eagleId" to eagleId,
                        "addedAt" to System.currentTimeMillis()
                    )
                ).await()

            Result.success(Unit)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
