package com.african.security.core

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** تخزين كلمات المرور محليًا بـ PBKDF2 مع ملح عشوائي لكل مستخدم. */
object Passwords {

    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16

    fun newSalt(): String {
        val bytes = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(bytes)
        return Base64.getEncoder().encodeToString(bytes)
    }

    fun hash(password: String, salt: String): String {
        val spec = PBEKeySpec(password.toCharArray(), Base64.getDecoder().decode(salt), ITERATIONS, KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val key = factory.generateSecret(spec).encoded
        return Base64.getEncoder().encodeToString(key)
    }

    fun verify(password: String, salt: String, expectedHash: String): Boolean {
        return try {
            hash(password, salt) == expectedHash
        } catch (e: Exception) {
            false
        }
    }

    fun strengthError(password: String): String? = when {
        password.length < 4 -> "كلمة المرور قصيرة جدًا (4 أحرف على الأقل)"
        else -> null
    }
}
