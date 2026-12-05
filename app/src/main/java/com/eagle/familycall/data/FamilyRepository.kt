package com.eagle.familycall.data

import com.eagle.familycall.model.CallModel
import com.eagle.familycall.model.ContactRequest
import com.eagle.familycall.model.User
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

object FamilyRepository {
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val database = FirebaseDatabase.getInstance()

    const val ADMIN_UID = "MfJFcLAZ5WQ5dVNxb3qSWzqPPCk1"
    const val ADMIN_EMAIL = "mbshawon666@gmail.com"

    val currentUserId: String?
        get() = auth.currentUser?.uid

    val currentUserEmail: String?
        get() = auth.currentUser?.email

    val isAdmin: Boolean
        get() = currentUserId == ADMIN_UID || currentUserEmail == ADMIN_EMAIL

    suspend fun signIn(email: String, pass: String): Result<Unit> {
        return try {
            auth.signInWithEmailAndPassword(email, pass).await()
            val uid = auth.currentUser?.uid ?: return Result.failure(Exception("Auth failed"))
            
            // Check approval status unless admin
            val userSnapshot = database.reference.child("users").child(uid).get().await()
            val approvalStatus = userSnapshot.child("approvalStatus")
                .getValue(String::class.java)

            if (uid != ADMIN_UID && !email.equals(ADMIN_EMAIL, ignoreCase = true)) {
                if (approvalStatus == "pending") {
                    auth.signOut()
                    return Result.failure(Exception("PENDING_APPROVAL"))
                }
                if (approvalStatus != "approved") {
                    auth.signOut()
                    return Result.failure(Exception("Your account is not approved. Contact the administrator."))
                }
            }

            if (uid == ADMIN_UID || email.equals(ADMIN_EMAIL, ignoreCase = true)) {
                database.reference.child("approvedMembers").child(uid).setValue(true)
            }
            updateUserOnlineStatus(uid, true)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signUp(email: String, pass: String, name: String, location: String): Result<Unit> {
        return try {
            val result = auth.createUserWithEmailAndPassword(email, pass).await()
            val uid = result.user?.uid ?: return Result.failure(Exception("Registration failed"))

            val isUserAdmin = email.equals(ADMIN_EMAIL, ignoreCase = true) || uid == ADMIN_UID
            val user = mapOf(
                "uid" to uid,
                "email" to email.trim(),
                "name" to name.trim(),
                "country" to location,
                "approvalStatus" to if (isUserAdmin) "approved" else "pending",
                "createdAt" to System.currentTimeMillis(),
                "online" to isUserAdmin
            )

            database.reference.child("users").child(uid).setValue(user).await()
            if (isUserAdmin) {
                database.reference.child("approvedMembers").child(uid).setValue(true).await()
            }

            if (!isUserAdmin) {
                auth.signOut()
                return Result.failure(Exception("PENDING_APPROVAL"))
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun signOut() {
        val uid = currentUserId
        if (uid != null) {
            updateUserOnlineStatus(uid, false)
        }
        auth.signOut()
    }

    private fun updateUserOnlineStatus(uid: String, online: Boolean) {
        database.reference.child("users").child(uid).child("online").setValue(online)
    }

    fun getFamilyMembersFlow(): Flow<List<User>> = callbackFlow {
        val uid = currentUserId ?: run {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val contactsRef = database.reference.child("contacts").child(uid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val members = mutableListOf<User>()
                val children = snapshot.children.toList()
                if (children.isEmpty()) {
                    trySend(emptyList())
                    return
                }
                var remaining = children.size
                children.forEach { contact ->
                    val contactUid = contact.child("uid").getValue(String::class.java)
                        ?: contact.key.orEmpty()
                    database.reference.child("users").child(contactUid)
                        .addListenerForSingleValueEvent(object : ValueEventListener {
                            override fun onDataChange(profile: DataSnapshot) {
                                profile.toFamilyUser()?.takeIf { it.approved }?.let(members::add)
                                remaining--
                                if (remaining == 0) trySend(members.sortedBy { it.name.lowercase() })
                            }
                            override fun onCancelled(error: DatabaseError) {
                                remaining--
                                if (remaining == 0) trySend(members.sortedBy { it.name.lowercase() })
                            }
                        })
                }
            }
            override fun onCancelled(error: DatabaseError) { trySend(emptyList()) }
        }
        contactsRef.addValueEventListener(listener)
        awaitClose { contactsRef.removeEventListener(listener) }
    }

    fun getPendingUsersFlow(): Flow<List<User>> = callbackFlow {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = mutableListOf<User>()
                for (child in snapshot.children) {
                    val user = child.toFamilyUser()
                    if (user != null && child.child("approvalStatus").getValue(String::class.java) == "pending") {
                        list.add(user)
                    }
                }
                trySend(list)
            }
            override fun onCancelled(error: DatabaseError) {
                trySend(emptyList())
            }
        }
        val ref = database.reference.child("users")
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun approveUser(uid: String) {
        val root = database.reference
        val profile = root.child("users").child(uid).get().await()
        require(profile.exists()) { "Family member not found" }
        val name = profile.child("name").getValue(String::class.java) ?: "Family Member"
        var eagleId: String
        do {
            eagleId = buildString {
                repeat(12) { append("ABCDEFGHJKLMNPQRSTUVWXYZ23456789".random()) }
            }
        } while (root.child("eagleIdLookup").child(eagleId).get().await().exists())

        root.updateChildren(
            mapOf(
                "users/$uid/approvalStatus" to "approved",
                "users/$uid/eagleId" to eagleId,
                "approvedMembers/$uid" to true,
                "eagleIdLookup/$eagleId" to mapOf(
                    "uid" to uid,
                    "name" to name,
                    "eagleId" to eagleId
                )
            )
        ).await()
    }

    suspend fun rejectUser(uid: String) {
        database.reference.child("users").child(uid).child("approvalStatus")
            .setValue("rejected").await()
    }

    suspend fun sendContactRequest(targetEagleId: String): Result<Unit> {
        return try {
            val uid = currentUserId ?: return Result.failure(Exception("Not authenticated"))
            val targetUidSnapshot = database.reference.child("eagleIdLookup").child(targetEagleId.trim()).get().await()
            if (!targetUidSnapshot.exists()) {
                return Result.failure(Exception("Eagle ID not found"))
            }
            val targetUid = targetUidSnapshot.child("uid").getValue(String::class.java)
                ?: return Result.failure(Exception("Invalid Eagle ID"))
            val targetProfile = database.reference.child("users").child(targetUid).get().await()
            if (targetProfile.child("approvalStatus").getValue(String::class.java) != "approved") {
                return Result.failure(Exception("This family member is not approved"))
            }
            if (targetUid == uid) {
                return Result.failure(Exception("Cannot add yourself"))
            }

            val currentUserSnapshot = database.reference.child("users").child(uid).get().await()
            val currentUser = currentUserSnapshot.getValue(User::class.java) ?: return Result.failure(Exception("User profile not found"))

            val requestId = uid
            val timestamp = System.currentTimeMillis()
            val request = mapOf(
                "fromUid" to uid,
                "toUid" to targetUid,
                "fromName" to currentUser.name.ifBlank { currentUser.email },
                "fromEagleId" to currentUser.eagleId,
                "toName" to (targetUidSnapshot.child("name").getValue(String::class.java) ?: "Family Member"),
                "toEagleId" to targetEagleId.trim(),
                "status" to "pending",
                "createdAt" to timestamp
            )
            val outgoing = mapOf(
                "fromUid" to uid,
                "toUid" to targetUid,
                "toName" to (targetUidSnapshot.child("name").getValue(String::class.java) ?: "Family Member"),
                "toEagleId" to targetEagleId.trim(),
                "status" to "pending",
                "createdAt" to timestamp
            )
            database.reference.updateChildren(
                mapOf(
                    "contactRequests/$targetUid/$uid" to request,
                    "outgoingRequests/$uid/$targetUid" to outgoing
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getContactRequestsFlow(): Flow<List<ContactRequest>> = callbackFlow {
        val uid = currentUserId ?: return@callbackFlow
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = mutableListOf<ContactRequest>()
                for (child in snapshot.children) {
                    val status = child.child("status").getValue(String::class.java)
                    if (status == "pending") {
                        val senderId = child.child("fromUid").getValue(String::class.java) ?: continue
                        list.add(
                            ContactRequest(
                                requestId = senderId,
                                senderId = senderId,
                                senderName = child.child("fromName").getValue(String::class.java) ?: "Family Member",
                                senderEagleId = child.child("fromEagleId").getValue(String::class.java) ?: "",
                                receiverId = uid,
                                status = status
                            )
                        )
                    }
                }
                trySend(list)
            }
            override fun onCancelled(error: DatabaseError) {
                trySend(emptyList())
            }
        }
        val ref = database.reference.child("contactRequests").child(uid)
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun acceptContactRequest(request: ContactRequest) {
        val uid = currentUserId ?: return
        val root = database.reference
        val timestamp = System.currentTimeMillis()
        val myProfile = root.child("users").child(uid).get().await()
        val myContact = mapOf(
            "uid" to request.senderId,
            "name" to request.senderName,
            "eagleId" to request.senderEagleId,
            "addedAt" to timestamp
        )
        val senderContact = mapOf(
            "uid" to uid,
            "name" to (myProfile.child("name").getValue(String::class.java) ?: "Family Member"),
            "eagleId" to (myProfile.child("eagleId").getValue(String::class.java) ?: ""),
            "addedAt" to timestamp
        )
        root.updateChildren(
            mapOf(
                "contactRequests/$uid/${request.senderId}/status" to "completed",
                "outgoingRequests/${request.senderId}/$uid/status" to "completed",
                "contacts/$uid/${request.senderId}" to myContact,
                "contacts/${request.senderId}/$uid" to senderContact
            )
        ).await()
    }

    suspend fun rejectContactRequest(requestId: String) {
        val uid = currentUserId ?: return
        database.reference.child("contactRequests").child(uid).child(requestId).child("status").setValue("rejected").await()
        database.reference.child("outgoingRequests").child(requestId).child(uid).child("status").setValue("rejected").await()
    }

    suspend fun createCall(calleeId: String, calleeName: String, callType: String): String {
        require(callType == "audio" || callType == "video") { "Invalid call type" }
        require(calleeId.isNotBlank()) { "Invalid family member" }
        val callId = database.reference.child("calls").push().key ?: System.currentTimeMillis().toString()
        val callerUid = currentUserId ?: ""
        require(callerUid.isNotBlank()) { "Please sign in first" }
        val callerProfile = database.reference.child("users").child(callerUid).get().await()
        require(callerProfile.child("approvalStatus").getValue(String::class.java) == "approved") {
            "Your account is not approved"
        }
        val calleeProfile = database.reference.child("users").child(calleeId).get().await()
        require(calleeProfile.child("approvalStatus").getValue(String::class.java) == "approved") {
            "This family member is not approved"
        }
        require(database.reference.child("contacts").child(callerUid).child(calleeId).get().await().exists()) {
            "Add this family member to your contacts first"
        }
        val callerName = callerProfile.child("name").getValue(String::class.java)
            ?: currentUserEmail?.substringBefore("@") ?: "Family Member"

        val call = CallModel(
            callId = callId,
            callerId = callerUid,
            callerName = callerName,
            calleeId = calleeId,
            calleeName = calleeName,
            callType = callType,
            status = "ringing"
        )

        val callRef = database.reference.child("calls").child(callId)
        callRef.setValue(call).await()
        try {
            database.reference.child("incomingCalls").child(calleeId)
                .child(callId).setValue(true).await()
        } catch (e: Exception) {
            callRef.removeValue().await()
            throw e
        }
        return callId
    }

    fun observeIncomingCalls(userId: String): Flow<CallModel?> = callbackFlow {
        val inboxRef = database.reference.child("incomingCalls").child(userId)
        val activeListeners = mutableMapOf<String, ValueEventListener>()
        val listener = object : com.google.firebase.database.ChildEventListener {
            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                val callId = snapshot.key ?: return
                val callRef = database.reference.child("calls").child(callId)
                val callListener = object : ValueEventListener {
                    override fun onDataChange(callSnapshot: DataSnapshot) {
                        val call = callSnapshot.getValue(CallModel::class.java)
                        if (call != null && call.calleeId == userId && call.status == "ringing") {
                            trySend(call)
                        } else if (call == null || call.status != "ringing") {
                            inboxRef.child(callId).removeValue()
                        }
                    }
                    override fun onCancelled(error: DatabaseError) { trySend(null) }
                }
                activeListeners[callId] = callListener
                callRef.addValueEventListener(callListener)
            }
            override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) = Unit
            override fun onChildRemoved(snapshot: DataSnapshot) {
                val callId = snapshot.key ?: return
                activeListeners.remove(callId)?.let {
                    database.reference.child("calls").child(callId).removeEventListener(it)
                }
                trySend(null)
            }
            override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) = Unit
            override fun onCancelled(error: DatabaseError) { trySend(null) }
        }
        inboxRef.addChildEventListener(listener)
        awaitClose {
            inboxRef.removeEventListener(listener)
            activeListeners.forEach { (callId, callListener) ->
                database.reference.child("calls").child(callId).removeEventListener(callListener)
            }
            activeListeners.clear()
        }
    }

    fun observeCallStatus(callId: String): Flow<CallModel?> = callbackFlow {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val call = snapshot.getValue(CallModel::class.java)
                trySend(call)
            }
            override fun onCancelled(error: DatabaseError) {
                trySend(null)
            }
        }
        val ref = database.reference.child("calls").child(callId)
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun updateCallStatus(callId: String, status: String) {
        require(status in setOf("accepted", "rejected", "cancelled", "ended", "missed")) {
            "Invalid call status"
        }
        val callRef = database.reference.child("calls").child(callId)
        val call = callRef.get().await()
        val calleeId = call.child("calleeId").getValue(String::class.java)
        val updates = mutableMapOf<String, Any?>("calls/$callId/status" to status)
        if (calleeId != null && status != "ringing") {
            updates["incomingCalls/$calleeId/$callId"] = null
        }
        database.reference.updateChildren(updates).await()
    }

    suspend fun saveSdpOffer(callId: String, sdp: String) {
        database.reference.child("calls").child(callId).child("sdpOffer").setValue(sdp).await()
    }

    suspend fun saveSdpAnswer(callId: String, sdp: String) {
        database.reference.child("calls").child(callId).child("sdpAnswer").setValue(sdp).await()
    }

    fun sendIceCandidate(callId: String, isCaller: Boolean, candidate: org.webrtc.IceCandidate) {
        val map = mapOf(
            "sdpMid" to candidate.sdpMid,
            "sdpMLineIndex" to candidate.sdpMLineIndex,
            "candidate" to candidate.sdp
        )
        val role = if (isCaller) "callerCandidates" else "calleeCandidates"
        database.reference.child("calls").child(callId).child(role).push().setValue(map)
    }

    fun observeIceCandidates(
        callId: String,
        isCaller: Boolean,
        onCandidate: (org.webrtc.IceCandidate) -> Unit
    ): com.google.firebase.database.ChildEventListener {
        val role = if (isCaller) "calleeCandidates" else "callerCandidates"
        val ref = database.reference.child("calls").child(callId).child(role)
        val listener = object : com.google.firebase.database.ChildEventListener {
            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                val map = snapshot.value as? Map<*, *> ?: return
                val sdpMid = map["sdpMid"] as? String
                val sdpMLineIndex = (map["sdpMLineIndex"] as? Long)?.toInt() ?: 0
                val candidateSdp = map["candidate"] as? String ?: return
                onCandidate(org.webrtc.IceCandidate(sdpMid, sdpMLineIndex, candidateSdp))
            }
            override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) = Unit
            override fun onChildRemoved(snapshot: DataSnapshot) = Unit
            override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) = Unit
            override fun onCancelled(error: DatabaseError) = Unit
        }
        ref.addChildEventListener(listener)
        return listener
    }

    fun removeIceCandidateListener(
        callId: String,
        isCaller: Boolean,
        listener: com.google.firebase.database.ChildEventListener
    ) {
        val role = if (isCaller) "calleeCandidates" else "callerCandidates"
        database.reference.child("calls").child(callId).child(role)
            .removeEventListener(listener)
    }

    suspend fun getCall(callId: String): CallModel? {
        val uid = currentUserId ?: return null
        val snapshot = database.reference.child("calls").child(callId).get().await()
        val call = snapshot.getValue(CallModel::class.java) ?: return null
        return call.takeIf { it.callerId == uid || it.calleeId == uid }
    }

    fun saveFcmToken(token: String) {
        val uid = currentUserId ?: return
        database.reference.child("users").child(uid).child("fcmToken").setValue(token)
    }

    private fun DataSnapshot.toFamilyUser(): User? {
        if (!exists()) return null
        val status = child("approvalStatus").getValue(String::class.java)
        return User(
            uid = child("uid").getValue(String::class.java) ?: key.orEmpty(),
            email = child("email").getValue(String::class.java) ?: "",
            name = child("name").getValue(String::class.java) ?: "",
            location = child("country").getValue(String::class.java)
                ?: child("location").getValue(String::class.java) ?: "Qatar",
            eagleId = child("eagleId").getValue(String::class.java) ?: "",
            approved = status == "approved",
            fcmToken = child("fcmToken").getValue(String::class.java) ?: "",
            online = child("online").getValue(Boolean::class.java) ?: false
        )
    }

}
