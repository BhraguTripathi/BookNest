package com.booknest.android.data.local

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

object PasswordHasher {

    private val random = SecureRandom()

    fun generateSalt(): String {
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        return Base64.getEncoder().encodeToString(bytes)
    }

    fun hash(password: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val salted = "$salt:$password".toByteArray(Charsets.UTF_8)
        val hashed = digest.digest(salted)
        return Base64.getEncoder().encodeToString(hashed)
    }

    fun verify(password: String, salt: String, expectedHash: String): Boolean {
        val computed = hash(password, salt)
        return MessageDigest.isEqual(
            computed.toByteArray(Charsets.UTF_8),
            expectedHash.toByteArray(Charsets.UTF_8)
        )
    }
}
