
package com.eagle.familycall.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PublicKey
import java.security.SecureRandom
import java.security.spec.MGF1ParameterSpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.OAEPParameterSpec
import javax.crypto.spec.PSource
import javax.crypto.spec.SecretKeySpec

object ChatCrypto {

    private const val KEY_ALIAS = "eagle_family_chat_key_v1"
    private const val KEYSTORE = "AndroidKeyStore"
    private const val VERSION = 1

    data class EncryptedMessage(
        val version: Int = VERSION,
        val senderId: String = "",
        val receiverId: String = "",
        val ciphertext: String = "",
        val nonce: String = "",
        val wrappedKeys: Map<String, String> = emptyMap(),
        val timestamp: Long = 0L,
        val type: String = "text"
    )

    fun getOrCreatePublicKeyBase64(): String {
        return Base64.encodeToString(
            getOrCreateKeyPair().public.encoded,
            Base64.NO_WRAP
        )
    }

    fun encrypt(
        plaintext: String,
        senderId: String,
        receiverId: String,
        senderPublicKeyBase64: String,
        receiverPublicKeyBase64: String
    ): EncryptedMessage {

        require(plaintext.isNotBlank()) {
            "Message cannot be empty"
        }

        require(senderId.isNotBlank() && receiverId.isNotBlank()) {
            "Invalid conversation members"
        }

        require(senderId != receiverId) {
            "Sender and receiver cannot be the same"
        }

        val senderPublicKey = decodePublicKey(senderPublicKeyBase64)
        val receiverPublicKey = decodePublicKey(receiverPublicKeyBase64)

        val aesKey = generateAesKey()
        val nonce = ByteArray(12).also {
            SecureRandom().nextBytes(it)
        }

        val aesCipher = Cipher.getInstance("AES/GCM/NoPadding")
        aesCipher.init(
            Cipher.ENCRYPT_MODE,
            aesKey,
            GCMParameterSpec(128, nonce)
        )

        val encryptedBytes = aesCipher.doFinal(
            plaintext.toByteArray(Charsets.UTF_8)
        )

        val senderWrappedKey = wrapKey(aesKey, senderPublicKey)
        val receiverWrappedKey = wrapKey(aesKey, receiverPublicKey)

        return EncryptedMessage(
            senderId = senderId,
            receiverId = receiverId,
            ciphertext = encode(encryptedBytes),
            nonce = encode(nonce),
            wrappedKeys = mapOf(
                senderId to encode(senderWrappedKey),
                receiverId to encode(receiverWrappedKey)
            ),
            timestamp = System.currentTimeMillis()
        )
    }

    fun decrypt(
        message: EncryptedMessage,
        currentUid: String
    ): String {

        require(message.version == VERSION) {
            "Unsupported message version"
        }

        val wrappedKeyBase64 = message.wrappedKeys[currentUid]
            ?: throw SecurityException(
                "You are not a recipient of this message"
            )

        val privateKey = getOrCreateKeyPair().private

        val rsaCipher = Cipher.getInstance(
            "RSA/ECB/OAEPWithSHA-256AndMGF1Padding"
        )

        rsaCipher.init(
            Cipher.DECRYPT_MODE,
            privateKey,
            oaepParameters()
        )

        val aesKeyBytes = rsaCipher.doFinal(
            decode(wrappedKeyBase64)
        )

        val aesKey = SecretKeySpec(aesKeyBytes, "AES")

        val aesCipher = Cipher.getInstance("AES/GCM/NoPadding")

        aesCipher.init(
            Cipher.DECRYPT_MODE,
            aesKey,
            GCMParameterSpec(128, decode(message.nonce))
        )

        val plaintext = aesCipher.doFinal(
            decode(message.ciphertext)
        )

        return String(plaintext, Charsets.UTF_8)
    }

    private fun getOrCreateKeyPair(): KeyPair {
        val keyStore = KeyStore.getInstance(KEYSTORE)
        keyStore.load(null)

        val existing = keyStore.getEntry(
            KEY_ALIAS,
            null
        ) as? KeyStore.PrivateKeyEntry

        if (existing != null) {
            return KeyPair(
                existing.certificate.publicKey,
                existing.privateKey
            )
        }

        val generator = KeyPairGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_RSA,
            KEYSTORE
        )

        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or
                KeyProperties.PURPOSE_DECRYPT
        )
            .setKeySize(3072)
            .setDigests(KeyProperties.DIGEST_SHA256)
            .setEncryptionPaddings(
                KeyProperties.ENCRYPTION_PADDING_RSA_OAEP
            )
            .setRandomizedEncryptionRequired(true)
            .build()

        generator.initialize(spec)

        return generator.generateKeyPair()
    }

    private fun generateAesKey(): SecretKey {
        val generator = KeyGenerator.getInstance("AES")
        generator.init(256, SecureRandom())
        return generator.generateKey()
    }

    private fun decodePublicKey(encoded: String): PublicKey {
        val bytes = decode(encoded)

        return KeyFactory.getInstance("RSA")
            .generatePublic(X509EncodedKeySpec(bytes))
    }

    private fun wrapKey(
        aesKey: SecretKey,
        publicKey: PublicKey
    ): ByteArray {

        val cipher = Cipher.getInstance(
            "RSA/ECB/OAEPWithSHA-256AndMGF1Padding"
        )

        cipher.init(
            Cipher.ENCRYPT_MODE,
            publicKey,
            oaepParameters()
        )

        return cipher.doFinal(aesKey.encoded)
    }

    private fun oaepParameters(): OAEPParameterSpec {
        return OAEPParameterSpec(
            "SHA-256",
            "MGF1",
            MGF1ParameterSpec.SHA1,
            PSource.PSpecified.DEFAULT
        )
    }

    private fun encode(bytes: ByteArray): String {
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    private fun decode(value: String): ByteArray {
        return Base64.decode(value, Base64.NO_WRAP)
    }
}
