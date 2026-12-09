
package com.eagle.familycall.data

import com.eagle.familycall.model.CallHistoryItem
import com.eagle.familycall.model.CallModel
import com.eagle.familycall.model.ContactRequest
import com.eagle.familycall.model.FamilySearchResult
import com.eagle.familycall.model.IncomingCallIndex
import com.eagle.familycall.model.ProfileLoadState
import com.eagle.familycall.model.User
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

sealed class AuthResultState {
    data class Approved(val user: User) : AuthResultState()
    data class PendingApproval(val user: User) : AuthResultState()
    data class Error(val message: String) : AuthResultState()
}

object FamilyRepository {

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()

    private val database: FirebaseDatabase by lazy {
        FirebaseDatabase.getInstance(
            "https://eagle-family-call-default-rtdb.asia-southeast1.firebasedatabase.app"
        )
    }

    const val ADMIN_UID = "MfJFcLAZ5WQ5dVNxb3qSWzqPPCk1"
    const val ADMIN_EMAIL = "mbshawon666@gmail.com"

    private val eagleIdCharacters =
        "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    private val secureRandom = SecureRandom()

    val currentUserId: String?
        get() = auth.currentUser?.uid

    val currentUserEmail: String?
        get() = auth.currentUser?.email

    val isAdmin: Boolean
        get() = currentUserId == ADMIN_UID ||
            currentUserEmail.equals(ADMIN_EMAIL, ignoreCase = true)

    fun isAdminUser(user: User?): Boolean {
        if (user == null) return isAdmin

        return user.uid == ADMIN_UID ||
            user.email.equals(ADMIN_EMAIL, ignoreCase = true)
    }

    private fun isUserApproved(user: User): Boolean {
        return user.approved ||
            user.approvalStatus.equals("approved", ignoreCase = true) ||
            isAdminUser(user)
    }

    private fun generateEagleId(): String {
        val code = buildString {
            repeat(12) {
                append(
                    eagleIdCharacters[
                        secureRandom.nextInt(eagleIdCharacters.length)
                    ]
                )
            }
        }

        return "EAGLE-$code"
    }

    private suspend fun allocateUniqueEagleId(uid: String): String {
        repeat(10) {
            val candidate = generateEagleId()

            val ref = database.reference
                .child("eagle_ids")
                .child(candidate)

            val result = runCatching {
                ref.setValue(uid).await()
            }

            if (result.isSuccess) {
                return candidate
            }
        }

        throw Exception(
            "Unable to create a unique Eagle ID. Please try again."
        )
    }

    suspend fun ensureCurrentUserProfile(): Result<User> {
        return try {
            val firebaseUser = auth.currentUser
                ?: return Result.failure(Exception("Not signed in"))

            val uid = firebaseUser.uid
            val email = firebaseUser.email ?: ""

            val userRef = database.reference
                .child("users")
                .child(uid)

            val snapshot = userRef.get().await()
            var user = snapshot.getValue(User::class.java)

            val userIsAdmin =
                uid == ADMIN_UID ||
                email.equals(ADMIN_EMAIL, ignoreCase = true)

            if (user == null) {

                val eagleId = allocateUniqueEagleId(uid)

                val defaultName =
                    firebaseUser.displayName?.takeIf { it.isNotBlank() }
                        ?: email.substringBefore("@")
                            .replaceFirstChar { it.uppercase() }

                val newUser = User(
                    uid = uid,
                    email = email,
                    name = defaultName,
                    location = "Qatar",
                    eagleId = eagleId,
                    approved = userIsAdmin,
                    approvalStatus = if (userIsAdmin) "approved" else "pending",
                    createdAt = firebaseUser.metadata?.creationTimestamp
                        ?: System.currentTimeMillis(),
                    online = true,
                    lastSeen = System.currentTimeMillis()
                )

                userRef.setValue(newUser).await()
                user = newUser

            } else {

                val updates = mutableMapOf<String, Any>()

                var resolvedEagleId = user.eagleId.trim()

                if (resolvedEagleId.isBlank()) {
                    resolvedEagleId = allocateUniqueEagleId(uid)
                    updates["eagleId"] = resolvedEagleId
                }

                if (user.uid.isBlank()) {
                    updates["uid"] = uid
                }

                if (user.email.isBlank() && email.isNotBlank()) {
                    updates["email"] = email
                }

                if (user.createdAt == 0L) {
                    updates["createdAt"] =
                        firebaseUser.metadata?.creationTimestamp
                            ?: System.currentTimeMillis()
                }

                if (updates.isNotEmpty()) {
                    userRef.updateChildren(updates).await()
                }

                user = user.copy(
                    uid = uid,
                    email = user.email.ifBlank { email },
                    eagleId = resolvedEagleId,
                    approved = isUserApproved(user),
                    createdAt = if (user.createdAt == 0L) {
                        firebaseUser.metadata?.creationTimestamp
                            ?: System.currentTimeMillis()
                    } else {
                        user.createdAt
                    }
                )
            }

            syncFcmToken(uid)

            Result.success(user)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signIn(
        email: String,
        password: String
    ): AuthResultState {
        return try {
            auth.signInWithEmailAndPassword(
                email.trim(),
                password
            ).await()

            val profileResult = ensureCurrentUserProfile()

            val user = profileResult.getOrElse {
                return AuthResultState.Error(
                    it.localizedMessage ?: "Failed to load user profile"
                )
            }

            if (!isUserApproved(user)) {
                return AuthResultState.PendingApproval(user)
            }

            setupPresence(user.uid, true)

            AuthResultState.Approved(user)

        } catch (e: Exception) {
            AuthResultState.Error(
                e.localizedMessage ?: "Sign in failed"
            )
        }
    }

    suspend fun signUp(
        email: String,
        password: String,
        name: String,
        location: String
    ): AuthResultState {
        return try {
            val cleanEmail = email.trim()
            val cleanName = name.trim()

            val result = auth.createUserWithEmailAndPassword(
                cleanEmail,
                password
            ).await()

            val uid = result.user?.uid
                ?: return AuthResultState.Error("Registration failed")

            val eagleId = allocateUniqueEagleId(uid)

            val userIsAdmin =
                uid == ADMIN_UID ||
                cleanEmail.equals(ADMIN_EMAIL, ignoreCase = true)

            val newUser = User(
                uid = uid,
                email = cleanEmail,
                name = cleanName,
                location = location,
                eagleId = eagleId,
                approved = userIsAdmin,
                approvalStatus = if (userIsAdmin) "approved" else "pending",
                createdAt = System.currentTimeMillis(),
                online = userIsAdmin,
                lastSeen = System.currentTimeMillis()
            )

            database.reference
                .child("users")
                .child(uid)
                .setValue(newUser)
                .await()

            syncFcmToken(uid)

            if (!userIsAdmin) {
                AuthResultState.PendingApproval(newUser)
            } else {
                setupPresence(uid, true)
                AuthResultState.Approved(newUser)
            }

        } catch (e: Exception) {
            AuthResultState.Error(
                e.localizedMessage ?: "Registration failed"
            )
        }
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> {
        return try {
            auth.sendPasswordResetEmail(email.trim()).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun signOut() {
        val uid = currentUserId

        if (uid != null) {
            database.reference
                .child("users")
                .child(uid)
                .updateChildren(
                    mapOf(
                        "online" to false,
                        "lastSeen" to ServerValue.TIMESTAMP
                    )
                )
        }

        auth.signOut()
    }

    fun setupPresence(uid: String, showOnline: Boolean) {
        val userRef = database.reference
            .child("users")
            .child(uid)

        val connectedRef = database.reference
            .child(".info/connected")

        connectedRef.addListenerForSingleValueEvent(
            object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val connected =
                        snapshot.getValue(Boolean::class.java) ?: false

                    if (connected) {
                        userRef.child("online")
                            .onDisconnect()
                            .setValue(false)

                        userRef.child("lastSeen")
                            .onDisconnect()
                            .setValue(ServerValue.TIMESTAMP)

                        userRef.child("online")
                            .setValue(showOnline)

                        userRef.child("lastSeen")
                            .setValue(ServerValue.TIMESTAMP)
                    }
                }

                override fun onCancelled(error: DatabaseError) {}
            }
        )
    }

    fun setOnlineVisibility(uid: String, visible: Boolean) {
        database.reference
            .child("users")
            .child(uid)
            .child("online")
            .setValue(visible)
    }

    fun syncFcmToken(uid: String) {
        try {
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { token ->
                    if (!token.isNullOrBlank()) {
                        database.reference
                            .child("users")
                            .child(uid)
                            .child("fcmToken")
                            .setValue(token)
                    }
                }
        } catch (_: Exception) {
        }
    }

    fun saveFcmTokenDirect(token: String) {
        val uid = currentUserId ?: return

        database.reference
            .child("users")
            .child(uid)
            .child("fcmToken")
            .setValue(token)
    }

    fun observeCurrentUserProfile(
        uid: String
    ): Flow<ProfileLoadState> = callbackFlow {

        val ref = database.reference
            .child("users")
            .child(uid)

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val user = snapshot.getValue(User::class.java)

                if (user != null && user.eagleId.isNotBlank()) {
                    trySend(ProfileLoadState.Ready(user))
                } else {
                    trySend(
                        ProfileLoadState.Error("Profile incomplete")
                    )
                }
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(ProfileLoadState.Error(error.message))
            }
        }

        ref.addValueEventListener(listener)

        awaitClose {
            ref.removeEventListener(listener)
        }
    }

    suspend fun updateProfile(
        name: String,
        location: String,
        bio: String
    ): Result<Unit> {
        return try {
            val uid = currentUserId
                ?: return Result.failure(Exception("Not authenticated"))

            val updates = mapOf(
                "name" to name.trim(),
                "location" to location,
                "bio" to bio.trim()
            )

            database.reference
                .child("users")
                .child(uid)
                .updateChildren(updates)
                .await()

            Result.success(Unit)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateAvatarBase64(
        avatarBase64: String
    ): Result<Unit> {
        return try {
            val uid = currentUserId
                ?: return Result.failure(Exception("Not authenticated"))

            database.reference
                .child("users")
                .child(uid)
                .child("avatarBase64")
                .setValue(avatarBase64)
                .await()

            Result.success(Unit)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getMyContactsFlow(uid: String): Flow<List<User>> = callbackFlow {
        val contactsRef = database.reference
            .child("users")
            .child(uid)
            .child("contacts")

        val usersRef = database.reference.child("users")
        val contactIds = mutableSetOf<String>()
        val allUsersMap = mutableMapOf<String, User>()

        fun emitContacts() {
            val resolved = contactIds.mapNotNull { id -> allUsersMap[id] }
                .filter { isUserApproved(it) && it.uid != uid }
                .sortedWith(
                    compareByDescending<User> { it.online }
                        .thenBy { it.name.lowercase() }
                )

            trySend(resolved)
        }

        val contactsListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                contactIds.clear()

                for (child in snapshot.children) {
                    if (child.getValue(Boolean::class.java) == true) {
                        child.key?.let { contactIds.add(it) }
                    }
                }

                emitContacts()
            }

            override fun onCancelled(error: DatabaseError) {}
        }

        val usersListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                allUsersMap.clear()

                for (child in snapshot.children) {
                    val user = child.getValue(User::class.java)

                    if (user != null && user.uid.isNotBlank()) {
                        allUsersMap[user.uid] = user
                    }
                }

                emitContacts()
            }

            override fun onCancelled(error: DatabaseError) {}
        }

        contactsRef.addValueEventListener(contactsListener)
        usersRef.addValueEventListener(usersListener)

        awaitClose {
            contactsRef.removeEventListener(contactsListener)
            usersRef.removeEventListener(usersListener)
        }
    }

    fun getFamilyMembersFlow(): Flow<List<User>> {
        val uid = currentUserId ?: return flowOf(emptyList())
        return getMyContactsFlow(uid)
    }

    fun getAllApprovedUsersFlow(currentUid: String): Flow<List<User>> = callbackFlow {
        val ref = database.reference.child("users")

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = mutableListOf<User>()

                for (child in snapshot.children) {
                    val user = child.getValue(User::class.java)

                    if (user != null &&
                        user.uid != currentUid &&
                        isUserApproved(user)
                    ) {
                        list.add(user)
                    }
                }

                trySend(
                    list.sortedWith(
                        compareByDescending<User> { it.online }
                            .thenBy { it.name.lowercase() }
                    )
                )
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(emptyList())
            }
        }

        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun getPendingUsersFlow(): Flow<List<User>> = callbackFlow {
        val ref = database.reference.child("users")

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = mutableListOf<User>()

                for (child in snapshot.children) {
                    val user = child.getValue(User::class.java)

                    if (user != null && !isUserApproved(user)) {
                        list.add(user)
                    }
                }

                trySend(list.sortedByDescending { it.createdAt })
            }

            override fun onCancelled(error: DatabaseError) {}
        }

        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun approveUser(uid: String): Result<Unit> = try {
        database.reference
            .child("users")
            .child(uid)
            .updateChildren(
                mapOf(
                    "approvalStatus" to "approved",
                    "approved" to true
                )
            )
            .await()

        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun rejectUser(uid: String): Result<Unit> = try {
        database.reference
            .child("users")
            .child(uid)
            .updateChildren(
                mapOf(
                    "approvalStatus" to "rejected",
                    "approved" to false
                )
            )
            .await()

        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun searchFamilyByEagleId(rawEagleId: String): FamilySearchResult {
        return try {
            val uid = currentUserId
                ?: return FamilySearchResult.Error("Not authenticated")

            val normalizedId = rawEagleId.trim().uppercase()

            if (normalizedId.isBlank()) {
                return FamilySearchResult.NotFound
            }

            val indexSnap = database.reference
                .child("eagle_ids")
                .child(normalizedId)
                .get()
                .await()

            if (!indexSnap.exists()) {
                return FamilySearchResult.NotFound
            }

            val targetUid = indexSnap.getValue(String::class.java)
                ?: return FamilySearchResult.NotFound

            if (targetUid == uid) {
                return FamilySearchResult.CannotAddSelf
            }

            val targetUserSnap = database.reference
                .child("users")
                .child(targetUid)
                .get()
                .await()

            val targetUser = targetUserSnap.getValue(User::class.java)
                ?: return FamilySearchResult.NotFound

            if (!isUserApproved(targetUser)) {
                return FamilySearchResult.NotApproved
            }

            val alreadyContact = database.reference
                .child("users")
                .child(uid)
                .child("contacts")
                .child(targetUid)
                .get()
                .await()
                .getValue(Boolean::class.java) == true

            val existingReqs = database.reference
                .child("contact_requests")
                .orderByChild("senderId")
                .equalTo(uid)
                .get()
                .await()

            val hasPending = existingReqs.children.any { snap ->
                val req = snap.getValue(ContactRequest::class.java)
                req != null &&
                    req.receiverId == targetUid &&
                    req.status == "pending"
            }

            FamilySearchResult.Found(
                user = targetUser,
                isAlreadyContact = alreadyContact,
                isPendingRequest = hasPending
            )

        } catch (e: Exception) {
            FamilySearchResult.Error(
                e.localizedMessage ?: "Search failed"
            )
        }
    }

    suspend fun sendContactRequest(targetUser: User): Result<Unit> {
        return try {
            val uid = currentUserId
                ?: return Result.failure(Exception("Not authenticated"))

            if (targetUser.uid == uid) {
                return Result.failure(Exception("Cannot add yourself"))
            }

            if (!isUserApproved(targetUser)) {
                return Result.failure(Exception("Member is not yet approved"))
            }

            val alreadyContact = database.reference
                .child("users")
                .child(uid)
                .child("contacts")
                .child(targetUser.uid)
                .get()
                .await()
                .getValue(Boolean::class.java) == true

            if (alreadyContact) {
                return Result.failure(
                    Exception("${targetUser.name} is already in your contacts")
                )
            }

            val outgoingSnap = database.reference
                .child("contact_requests")
                .orderByChild("senderId")
                .equalTo(uid)
                .get()
                .await()

            val duplicateOutgoing = outgoingSnap.children.any { snap ->
                val req = snap.getValue(ContactRequest::class.java)
                req != null &&
                    req.receiverId == targetUser.uid &&
                    req.status == "pending"
            }

            if (duplicateOutgoing) {
                return Result.failure(Exception("Contact request already sent"))
            }

            val incomingSnap = database.reference
                .child("contact_requests")
                .orderByChild("receiverId")
                .equalTo(uid)
                .get()
                .await()

            val duplicateIncoming = incomingSnap.children.any { snap ->
                val req = snap.getValue(ContactRequest::class.java)
                req != null &&
                    req.senderId == targetUser.uid &&
                    req.status == "pending"
            }

            if (duplicateIncoming) {
                return Result.failure(
                    Exception("${targetUser.name} has already sent you a request")
                )
            }

            val currentUserSnap = database.reference
                .child("users")
                .child(uid)
                .get()
                .await()

            val currentUser = currentUserSnap.getValue(User::class.java)
                ?: return Result.failure(Exception("Current user profile not found"))

            val requestId = database.reference
                .child("contact_requests")
                .push()
                .key ?: System.currentTimeMillis().toString()

            val request = ContactRequest(
                requestId = requestId,
                senderId = uid,
                senderName = currentUser.name.ifBlank { currentUser.email },
                senderEagleId = currentUser.eagleId,
                senderLocation = currentUser.location,
                receiverId = targetUser.uid,
                receiverName = targetUser.name.ifBlank { targetUser.email },
                status = "pending",
                timestamp = System.currentTimeMillis()
            )

            database.reference
                .child("contact_requests")
                .child(requestId)
                .setValue(request)
                .await()

            Result.success(Unit)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendContactRequest(targetEagleId: String): Result<Unit> {
        return when (val result = searchFamilyByEagleId(targetEagleId)) {
            is FamilySearchResult.Found -> when {
                result.isAlreadyContact ->
                    Result.failure(
                        Exception("${result.user.name} is already in your contacts")
                    )

                result.isPendingRequest ->
                    Result.failure(Exception("Contact request already sent"))

                else -> sendContactRequest(result.user)
            }

            FamilySearchResult.NotFound ->
                Result.failure(Exception("Eagle ID not found"))

            FamilySearchResult.CannotAddSelf ->
                Result.failure(Exception("Cannot add yourself"))

            FamilySearchResult.NotApproved ->
                Result.failure(Exception("Member is not yet approved"))

            is FamilySearchResult.Error ->
                Result.failure(Exception(result.message))
        }
    }

    fun getContactRequestsFlow(): Flow<List<ContactRequest>> {
        val uid = currentUserId ?: return flowOf(emptyList())
        return getIncomingContactRequestsFlow(uid)
    }

    fun getIncomingContactRequestsFlow(uid: String): Flow<List<ContactRequest>> = callbackFlow {
        val query = database.reference
            .child("contact_requests")
            .orderByChild("receiverId")
            .equalTo(uid)

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = mutableListOf<ContactRequest>()

                for (child in snapshot.children) {
                    val req = child.getValue(ContactRequest::class.java)

                    if (req != null && req.status == "pending") {
                        list.add(req)
                    }
                }

                trySend(list.sortedByDescending { it.timestamp })
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(emptyList())
            }
        }

        query.addValueEventListener(listener)
        awaitClose { query.removeEventListener(listener) }
    }

    suspend fun acceptContactRequest(request: ContactRequest): Result<Unit> = try {
        val uid = currentUserId
            ?: return Result.failure(Exception("Not authenticated"))

        database.reference
            .child("contact_requests")
            .child(request.requestId)
            .child("status")
            .setValue("accepted")
            .await()

        database.reference
            .child("users")
            .child(uid)
            .child("contacts")
            .child(request.senderId)
            .setValue(true)
            .await()

        database.reference
            .child("users")
            .child(request.senderId)
            .child("contacts")
            .child(uid)
            .setValue(true)
            .await()

        Result.success(Unit)

    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun rejectContactRequest(requestId: String): Result<Unit> = try {
        database.reference
            .child("contact_requests")
            .child(requestId)
            .child("status")
            .setValue("rejected")
            .await()

        Result.success(Unit)

    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun removeContact(peerUid: String): Result<Unit> = try {
        val uid = currentUserId
            ?: return Result.failure(Exception("Not authenticated"))

        database.reference
            .child("users")
            .child(uid)
            .child("contacts")
            .child(peerUid)
            .removeValue()
            .await()

        database.reference
            .child("users")
            .child(peerUid)
            .child("contacts")
            .child(uid)
            .removeValue()
            .await()

        Result.success(Unit)

    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- Call Signaling ---

    suspend fun createCall(
        calleeId: String,
        calleeName: String,
        calleeLocation: String,
        callType: String
    ): Result<String> {
        return try {
            val callerUid = currentUserId
                ?: return Result.failure(Exception("Not authenticated"))

            val callerSnap = database.reference
                .child("users")
                .child(callerUid)
                .get()
                .await()

            val caller = callerSnap.getValue(User::class.java)

            val callerName = caller?.name?.ifBlank { caller.email }
                ?: (currentUserEmail ?: "Family Member")

            val callerLocation = caller?.location ?: "Qatar"

            val callId = database.reference
                .child("calls")
                .push()
                .key ?: System.currentTimeMillis().toString()

            val now = System.currentTimeMillis()

            val call = CallModel(
                callId = callId,
                callerId = callerUid,
                callerName = callerName,
                callerLocation = callerLocation,
                calleeId = calleeId,
                calleeName = calleeName,
                calleeLocation = calleeLocation,
                callType = callType,
                status = "ringing",
                timestamp = now
            )

            val indexEntry = IncomingCallIndex(
                callId = callId,
                callerId = callerUid,
                callerName = callerName,
                callerLocation = callerLocation,
                callType = callType,
                status = "ringing",
                timestamp = now
            )

            database.reference
                .child("calls")
                .child(callId)
                .setValue(call)
                .await()

            database.reference
                .child("incoming_calls")
                .child(calleeId)
                .child(callId)
                .setValue(indexEntry)
                .await()

            Result.success(callId)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeIncomingCalls(userId: String): Flow<IncomingCallIndex?> = callbackFlow {
        val ref = database.reference
            .child("incoming_calls")
            .child(userId)

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val now = System.currentTimeMillis()
                var activeIncoming: IncomingCallIndex? = null

                for (child in snapshot.children) {
                    val item = child.getValue(IncomingCallIndex::class.java)

                    if (item != null &&
                        item.status == "ringing" &&
                        (now - item.timestamp) < 75_000L
                    ) {
                        activeIncoming = item
                        break
                    }
                }

                trySend(activeIncoming)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(null)
            }
        }

        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeCallStatus(callId: String): Flow<CallModel?> = callbackFlow {
        val ref = database.reference.child("calls").child(callId)

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot.getValue(CallModel::class.java))
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(null)
            }
        }

        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun getCallOnce(callId: String): CallModel? {
        return try {
            database.reference
                .child("calls")
                .child(callId)
                .get()
                .await()
                .getValue(CallModel::class.java)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun updateCallStatus(
        callId: String,
        status: String,
        calleeId: String? = null
    ) {
        try {
            val updates = mutableMapOf<String, Any>("status" to status)

            if (status in listOf("ended", "rejected", "missed", "busy")) {
                updates["endedAt"] = System.currentTimeMillis()
            }

            database.reference
                .child("calls")
                .child(callId)
                .updateChildren(updates)
                .await()

            val targetCalleeId = calleeId ?: getCallOnce(callId)?.calleeId

            if (!targetCalleeId.isNullOrBlank()) {
                if (status == "ringing") {
                    database.reference
                        .child("incoming_calls")
                        .child(targetCalleeId)
                        .child(callId)
                        .child("status")
                        .setValue(status)
                        .await()
                } else {
                    database.reference
                        .child("incoming_calls")
                        .child(targetCalleeId)
                        .child(callId)
                        .removeValue()
                        .await()
                }
            }

        } catch (_: Exception) {
        }
    }

    suspend fun saveSdpOffer(callId: String, sdp: String) {
        database.reference
            .child("calls")
            .child(callId)
            .child("sdpOffer")
            .setValue(sdp)
            .await()
    }

    suspend fun saveSdpAnswer(callId: String, sdp: String) {
        database.reference
            .child("calls")
            .child(callId)
            .child("sdpAnswer")
            .setValue(sdp)
            .await()
    }

    fun sendIceCandidate(
        callId: String,
        isCaller: Boolean,
        sdpMid: String,
        sdpMLineIndex: Int,
        sdp: String
    ) {
        val map = mapOf(
            "sdpMid" to sdpMid,
            "sdpMLineIndex" to sdpMLineIndex,
            "sdp" to sdp
        )

        val role = if (isCaller) "callerCandidates" else "calleeCandidates"

        database.reference
            .child("calls")
            .child(callId)
            .child(role)
            .push()
            .setValue(map)
    }

    fun observeIceCandidates(
        callId: String,
        isCaller: Boolean
    ): Flow<org.webrtc.IceCandidate> = callbackFlow {

        val role = if (isCaller) "calleeCandidates" else "callerCandidates"

        val ref = database.reference
            .child("calls")
            .child(callId)
            .child(role)

        val listener = object : ChildEventListener {
            override fun onChildAdded(
                snapshot: DataSnapshot,
                previousChildName: String?
            ) {
                val map = snapshot.value as? Map<*, *> ?: return

                val sdpMid = map["sdpMid"] as? String ?: ""
                val sdpMLineIndex =
                    (map["sdpMLineIndex"] as? Long)?.toInt() ?: 0
                val sdp = map["sdp"] as? String ?: ""

                trySend(
                    org.webrtc.IceCandidate(
                        sdpMid,
                        sdpMLineIndex,
                        sdp
                    )
                )
            }

            override fun onChildChanged(
                snapshot: DataSnapshot,
                previousChildName: String?
            ) {}

            override fun onChildRemoved(snapshot: DataSnapshot) {}

            override fun onChildMoved(
                snapshot: DataSnapshot,
                previousChildName: String?
            ) {}

            override fun onCancelled(error: DatabaseError) {}
        }

        ref.addChildEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun recordCallHistory(
        callId: String,
        peerId: String,
        peerName: String,
        peerLocation: String,
        callType: String,
        direction: String,
        durationSeconds: Int,
        status: String
    ) {
        val uid = currentUserId ?: return

        val item = CallHistoryItem(
            id = callId,
            peerId = peerId,
            peerName = peerName,
            peerLocation = peerLocation,
            callType = callType,
            direction = direction,
            durationSeconds = durationSeconds,
            timestamp = System.currentTimeMillis(),
            status = status
        )

        try {
            database.reference
                .child("call_history")
                .child(uid)
                .child(callId)
                .setValue(item)
                .await()
        } catch (_: Exception) {
        }
    }

    fun getCallHistoryFlow(uid: String): Flow<List<CallHistoryItem>> = callbackFlow {
        val ref = database.reference
            .child("call_history")
            .child(uid)
            .orderByChild("timestamp")
            .limitToLast(50)

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = mutableListOf<CallHistoryItem>()

                for (child in snapshot.children) {
                    val item = child.getValue(CallHistoryItem::class.java)

                    if (item != null) {
                        list.add(item)
                    }
                }

                trySend(list.sortedByDescending { it.timestamp })
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(emptyList())
            }
        }

        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }
}
