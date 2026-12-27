package ru.dotmark.app.domain

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

object PinHasher {
    fun generateSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return Base64.getEncoder().encodeToString(bytes)
    }

    fun hash(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$salt:$pin".toByteArray(Charsets.UTF_8)
        var bytes = digest.digest(input)
        repeat(1000) {
            digest.reset()
            bytes = digest.digest(bytes)
        }
        return Base64.getEncoder().encodeToString(bytes)
    }

    fun verify(pin: String, salt: String, expectedHash: String): Boolean {
        if (salt.isBlank() || expectedHash.isBlank()) return false
        val actual = hash(pin, salt)
        return MessageDigest.isEqual(actual.toByteArray(Charsets.UTF_8), expectedHash.toByteArray(Charsets.UTF_8))
    }
}
