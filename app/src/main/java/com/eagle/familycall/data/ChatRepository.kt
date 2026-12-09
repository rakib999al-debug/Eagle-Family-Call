
package com.eagle.familycall.data

import com.eagle.familycall.model.ChatMessage
import com.eagle.familycall.model.ChatTypingStatus
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

object ChatRepository {

    private val auth = FirebaseAuth.getInstance()

    private val database: FirebaseDatabase by lazy {
        FirebaseDatabase.getInstance(
            "https://eagle-family-call-default-rtdb.asia-southeast1.firebasedatabase.app"
        )
    }

    private fun currentUid(): String {
        return auth.currentUser?.uid
            ?: throw Exception("Please sign in first")
    }

    private fun orderedMembers(
        uid1: String,
        uid2: String
    ): Pair<String, String> {
        require(uid1.isNotBlank() && uid2.isNotBlank() && uid1 != uid2) {
            "Invalid conversation members"
        }

        return if (uid1 < uid2) {
            uid1 to uid2
        } else {
            uid2 to uid1
        }
    }

    private fun chatId(uid1: String, uid2: String): String {
        val (first, second) = orderedMembers(uid1, uid2)
        return "${first}_$second"
    }

    private fun chatRef(uid1: String, uid2: String): DatabaseReference {
        val (first, second) = orderedMembers(uid1, uid2)

        return database.reference
            .child("chats")
            .child(first)
            .child(second)
    }

    private suspend fun verifyChatAccess(peerUid: String) {
        val uid = currentUid()

        orderedMembers(uid, peerUid)

        val myProfile = database.reference
            .child("users")
            .child(uid)
            .get()
            .await()

        val peerProfile = database.reference
            .child("users")
            .child(peerUid)
            .get()
            .await()

        fun isApproved(snapshot: DataSnapshot): Boolean {
            return snapshot.child("approved")
                .getValue(Boolean::class.java) == true ||
                snapshot.child("approvalStatus")
                    .getValue(String::class.java)
                    .equals("approved", ignoreCase = true)
        }

        if (!isApproved(myProfile) || !isApproved(peerProfile)) {
            throw SecurityException("Both members must be approved")
        }

        val myContact = database.reference
            .child("users")
            .child(uid)
            .child("contacts")
            .child(peerUid)
            .get()
            .await()
            .getValue(Boolean::class.java) == true

        val peerContact = database.reference
            .child("users")
            .child(peerUid)
            .child("contacts")
            .child(uid)
            .get()
            .await()
            .getValue(Boolean::class.java) == true

        if (!myContact || !peerContact) {
            throw SecurityException(
                "You must be mutual family contacts first"
            )
        }
    }

    suspend fun registerEncryptionKey(): Result<String> {
        return try {
            val uid = currentUid()

            val publicKey = ChatCrypto.getOrCreatePublicKeyBase64()

            database.reference
                .child("users")
                .child(uid)
                .child("chatPublicKey")
                .setValue(publicKey)
                .await()

            Result.success(publicKey)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getPeerPublicKey(
        peerUid: String
    ): Result<String> {
        return try {
            verifyChatAccess(peerUid)

            val key = database.reference
                .child("users")
                .child(peerUid)
                .child("chatPublicKey")
                .get()
                .await()
                .getValue(String::class.java)

            if (key.isNullOrBlank()) {
                throw Exception(
                    "Family member has not activated encrypted messaging"
                )
            }

            Result.success(key)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        peerUid: String,
        plaintext: String
    ): Result<String> {
        return try {
            val uid = currentUid()

            verifyChatAccess(peerUid)

            require(plaintext.isNotBlank()) {
                "Message cannot be empty"
            }

            require(plaintext.length <= 10000) {
                "Message is too long"
            }

            val senderKey = database.reference
                .child("users")
                .child(uid)
                .child("chatPublicKey")
                .get()
                .await()
                .getValue(String::class.java)
                ?: throw Exception(
                    "Activate your encrypted messaging first"
                )

            val receiverKey = database.reference
                .child("users")
                .child(peerUid)
                .child("chatPublicKey")
                .get()
                .await()
                .getValue(String::class.java)
                ?: throw Exception(
                    "Family member has not activated encrypted messaging"
                )

            val encrypted = ChatCrypto.encrypt(
                plaintext = plaintext,
                senderId = uid,
                receiverId = peerUid,
                senderPublicKeyBase64 = senderKey,
                receiverPublicKeyBase64 = receiverKey
            )

            val messageRef = chatRef(uid, peerUid)
                .child("messages")
                .push()

            val messageId = messageRef.key
                ?: throw Exception("Unable to create message ID")

            val message = ChatMessage(
                messageId = messageId,
                chatId = chatId(uid, peerUid),
                senderId = uid,
                receiverId = peerUid,
                version = encrypted.version,
                ciphertext = encrypted.ciphertext,
                nonce = encrypted.nonce,
                wrappedKeys = encrypted.wrappedKeys,
                type = "text",
                timestamp = encrypted.timestamp
            )

            messageRef.setValue(message).await()

            Result.success(messageId)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeMessages(
        peerUid: String
    ): Flow<List<ChatMessage>> = callbackFlow {

        val uid = auth.currentUser?.uid

        if (uid.isNullOrBlank() || peerUid.isBlank() || uid == peerUid) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val ref = chatRef(uid, peerUid)
            .child("messages")
            .orderByChild("timestamp")
            .limitToLast(100)

        val listener = object : ValueEventListener {

            override fun onDataChange(snapshot: DataSnapshot) {
                val messages = snapshot.children.mapNotNull {
                    it.getValue(ChatMessage::class.java)
                }.filter {
                    (it.senderId == uid && it.receiverId == peerUid) ||
                    (it.senderId == peerUid && it.receiverId == uid)
                }.sortedBy {
                    it.timestamp
                }

                trySend(messages)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }

        ref.addValueEventListener(listener)

        awaitClose {
            ref.removeEventListener(listener)
        }
    }

    fun decryptMessage(
        message: ChatMessage
    ): Result<String> {
        return try {
            val uid = currentUid()

            if (message.senderId != uid &&
                message.receiverId != uid
            ) {
                throw SecurityException("Not a message recipient")
            }

            val encrypted = ChatCrypto.EncryptedMessage(
                version = message.version,
                senderId = message.senderId,
                receiverId = message.receiverId,
                ciphertext = message.ciphertext,
                nonce = message.nonce,
                wrappedKeys = message.wrappedKeys,
                timestamp = message.timestamp,
                type = message.type
            )

            Result.success(ChatCrypto.decrypt(encrypted, uid))

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markDelivered(
        peerUid: String,
        messageId: String
    ): Result<Unit> {
        return updateMessageStatus(peerUid, messageId, "deliveredAt")
    }

    suspend fun markSeen(
        peerUid: String,
        messageId: String
    ): Result<Unit> {
        return updateMessageStatus(peerUid, messageId, "seenAt")
    }

    private suspend fun updateMessageStatus(
        peerUid: String,
        messageId: String,
        field: String
    ): Result<Unit> {
        return try {
            verifyChatAccess(peerUid)

            require(field == "deliveredAt" || field == "seenAt") {
                "Invalid message status"
            }

            val uid = currentUid()

            val ref = chatRef(uid, peerUid)
                .child("messages")
                .child(messageId)

            val message = ref.get().await()
                .getValue(ChatMessage::class.java)
                ?: throw Exception("Message not found")

            if (message.receiverId != uid) {
                throw SecurityException(
                    "Only the receiver can update message status"
                )
            }

            ref.child(field)
                .setValue(System.currentTimeMillis())
                .await()

            Result.success(Unit)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setTyping(
        peerUid: String,
        typing: Boolean
    ): Result<Unit> {
        return try {
            verifyChatAccess(peerUid)

            val uid = currentUid()

            val status = ChatTypingStatus(
                uid = uid,
                typing = typing,
                updatedAt = System.currentTimeMillis()
            )

            chatRef(uid, peerUid)
                .child("typing")
                .child(uid)
                .setValue(status)
                .await()

            Result.success(Unit)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeTyping(
        peerUid: String
    ): Flow<Boolean> = callbackFlow {

        val uid = auth.currentUser?.uid

        if (uid.isNullOrBlank() || peerUid.isBlank() || uid == peerUid) {
            trySend(false)
            close()
            return@callbackFlow
        }

        val ref = chatRef(uid, peerUid)
            .child("typing")
            .child(peerUid)

        val listener = object : ValueEventListener {

            override fun onDataChange(snapshot: DataSnapshot) {
                val status = snapshot.getValue(ChatTypingStatus::class.java)

                val active = status?.typing == true &&
                    System.currentTimeMillis() - status.updatedAt < 10_000L

                trySend(active)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(false)
            }
        }

        ref.addValueEventListener(listener)

        awaitClose {
            ref.removeEventListener(listener)
        }
    }
}
