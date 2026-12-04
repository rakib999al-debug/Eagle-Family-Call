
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

data class OutgoingContactRequest(
    val toUid: String,
    val toName: String,
    val toEagleId: String,
    val status: String,
    val createdAt: Long
)

object ContactRequestRepository {

    private val auth = FirebaseAuth.getInstance()
    private val database = FirebaseDatabase.getInstance().reference

    private fun currentUid(): String =
        auth.currentUser?.uid ?: throw Exception("Please sign in first")

    suspend fun sendRequest(contact: EagleContactResult): Result<Unit> {
        return try {
            val uid = currentUid()

            if (uid == contact.uid) throw Exception("You cannot add yourself")

            val profile = database.child("users").child(uid).get().await()
            if (profile.child("approvalStatus").getValue(String::class.java) != "approved") {
                throw Exception("Your account is not approved")
            }

            val name = profile.child("name").getValue(String::class.java) ?: "Family Member"
            val eagleId = profile.child("eagleId").getValue(String::class.java)
                ?: throw Exception("Your Eagle ID is missing")

            if (database.child("contacts").child(uid).child(contact.uid).get().await().exists()) {
                throw Exception("This member is already in your contacts")
            }

            val requestRef = database.child("contactRequests").child(contact.uid).child(uid)
            if (requestRef.get().await().exists()) {
                throw Exception("A request already exists")
            }

            val reverseRequest = database.child("contactRequests").child(uid)
                .child(contact.uid).get().await()

            val reverseStatus = reverseRequest.child("status").getValue(String::class.java)
            if (reverseStatus == "pending" || reverseStatus == "accepted") {
                throw Exception("This member has already sent you a request")
            }

            val timestamp = System.currentTimeMillis()

            val request = mapOf(
                "fromUid" to uid,
                "toUid" to contact.uid,
                "fromName" to name,
                "fromEagleId" to eagleId,
                "toName" to contact.name,
                "toEagleId" to contact.eagleId,
                "status" to "pending",
                "createdAt" to timestamp
            )

            val outgoing = mapOf(
                "fromUid" to uid,
                "toUid" to contact.uid,
                "toName" to contact.name,
                "toEagleId" to contact.eagleId,
                "status" to "pending",
                "createdAt" to timestamp
            )

            database.updateChildren(
                mapOf(
                    "contactRequests/${contact.uid}/$uid" to request,
                    "outgoingRequests/$uid/${contact.uid}" to outgoing
                )
            ).await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getIncomingRequests(): Result<List<ContactRequest>> {
        return try {
            val uid = currentUid()
            val snapshot = database.child("contactRequests").child(uid).get().await()

            val requests = snapshot.children.mapNotNull { item ->
                val status = item.child("status").getValue(String::class.java)
                    ?: return@mapNotNull null

                if (status != "pending" && status != "accepted") {
                    return@mapNotNull null
                }

                ContactRequest(
                    fromUid = item.child("fromUid").getValue(String::class.java)
                        ?: return@mapNotNull null,
                    fromName = item.child("fromName").getValue(String::class.java)
                        ?: "Family Member",
                    fromEagleId = item.child("fromEagleId").getValue(String::class.java) ?: "",
                    status = status,
                    createdAt = item.child("createdAt").getValue(Long::class.java) ?: 0L
                )
            }

            Result.success(requests)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getOutgoingRequests(): Result<List<OutgoingContactRequest>> {
        return try {
            val uid = currentUid()
            val snapshot = database.child("outgoingRequests").child(uid).get().await()

            val requests = snapshot.children.mapNotNull { item ->
                val status = item.child("status").getValue(String::class.java)
                    ?: return@mapNotNull null

                if (status == "cancelled" || status == "rejected") {
                    return@mapNotNull null
                }

                OutgoingContactRequest(
                    toUid = item.child("toUid").getValue(String::class.java)
                        ?: item.key ?: return@mapNotNull null,
                    toName = item.child("toName").getValue(String::class.java)
                        ?: "Family Member",
                    toEagleId = item.child("toEagleId").getValue(String::class.java) ?: "",
                    status = status,
                    createdAt = item.child("createdAt").getValue(Long::class.java) ?: 0L
                )
            }.sortedByDescending { it.createdAt }

            Result.success(requests)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun cancelOutgoingRequest(toUid: String): Result<Unit> {
        return try {
            val uid = currentUid()
            val requestRef = database.child("contactRequests").child(toUid).child(uid)
            val request = requestRef.get().await()

            if (!request.exists() ||
                request.child("status").getValue(String::class.java) != "pending"
            ) {
                throw Exception("This request can no longer be cancelled")
            }

            database.updateChildren(
                mapOf(
                    "contactRequests/$toUid/$uid/status" to "cancelled",
                    "outgoingRequests/$uid/$toUid/status" to "cancelled"
                )
            ).await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun acceptRequest(fromUid: String): Result<Unit> {
        return try {
            val uid = currentUid()
            val requestRef = database.child("contactRequests").child(uid).child(fromUid)
            val request = requestRef.get().await()

            if (!request.exists()) throw Exception("Request is no longer available")

            val status = request.child("status").getValue(String::class.java)
            if (status != "pending" && status != "accepted") {
                throw Exception("Request is no longer available")
            }

            val senderName = request.child("fromName").getValue(String::class.java)
                ?: "Family Member"
            val senderEagleId = request.child("fromEagleId").getValue(String::class.java)
                ?: throw Exception("Sender Eagle ID is missing")

            val myProfile = database.child("users").child(uid).get().await()
            if (myProfile.child("approvalStatus").getValue(String::class.java) != "approved") {
                throw Exception("Your account is not approved")
            }

            val myName = myProfile.child("name").getValue(String::class.java)
                ?: "Family Member"
            val myEagleId = myProfile.child("eagleId").getValue(String::class.java)
                ?: throw Exception("Your Eagle ID is missing")

            if (status == "pending") {
                database.updateChildren(
                    mapOf(
                        "contactRequests/$uid/$fromUid/status" to "accepted",
                        "outgoingRequests/$fromUid/$uid/status" to "accepted"
                    )
                ).await()
            }

            val timestamp = System.currentTimeMillis()

            val recipientContact = mapOf(
                "uid" to fromUid,
                "name" to senderName,
                "eagleId" to senderEagleId,
                "addedAt" to timestamp
            )

            val senderContact = mapOf(
                "uid" to uid,
                "name" to myName,
                "eagleId" to myEagleId,
                "addedAt" to timestamp
            )

            database.updateChildren(
                mapOf(
                    "contacts/$uid/$fromUid" to recipientContact,
                    "contacts/$fromUid/$uid" to senderContact
                )
            ).await()

            database.updateChildren(
                mapOf(
                    "contactRequests/$uid/$fromUid/status" to "completed",
                    "outgoingRequests/$fromUid/$uid/status" to "completed"
                )
            ).await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun rejectRequest(fromUid: String): Result<Unit> {
        return try {
            val uid = currentUid()
            val request = database.child("contactRequests").child(uid).child(fromUid)
                .get().await()

            if (!request.exists() ||
                request.child("status").getValue(String::class.java) != "pending"
            ) {
                throw Exception("Request is no longer available")
            }

            database.updateChildren(
                mapOf(
                    "contactRequests/$uid/$fromUid/status" to "rejected",
                    "outgoingRequests/$fromUid/$uid/status" to "rejected"
                )
            ).await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncAcceptedContact(otherUid: String): Result<Unit> {
        return try {
            val uid = currentUid()
            val request = database.child("contactRequests").child(otherUid).child(uid)
                .get().await()

            val status = request.child("status").getValue(String::class.java)
            if (status != "accepted" && status != "completed") {
                throw Exception("Contact request is not accepted")
            }

            val name = request.child("toName").getValue(String::class.java)
                ?: throw Exception("Contact name is missing")
            val eagleId = request.child("toEagleId").getValue(String::class.java)
                ?: throw Exception("Contact Eagle ID is missing")

            database.child("contacts").child(uid).child(otherUid).setValue(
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
