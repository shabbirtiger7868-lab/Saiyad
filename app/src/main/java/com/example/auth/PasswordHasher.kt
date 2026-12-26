package com.example.auth

import android.util.Base64
import java.security.MessageDigest
import java.security.NoSuchAlgorithmException
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class PasswordHashRecord(
  val hashBase64: String,
  val saltBase64: String,
  val iterations: Int,
  val algorithm: String,
)

enum class PasswordStrength(val score: Int) {
  WEAK(1),
  FAIR(2),
  GOOD(3),
  STRONG(4),
}

data class PasswordPolicyCheck(
  val hasMinLength: Boolean,
  val hasUppercase: Boolean,
  val hasLowercase: Boolean,
  val hasDigit: Boolean,
  val hasSpecial: Boolean,
  val strength: PasswordStrength,
) {
  val isValid: Boolean
    get() = hasMinLength && hasUppercase && hasLowercase && hasDigit
}

object PasswordHasher {
  private const val ALG_SHA256 = "PBKDF2WithHmacSHA256"
  private const val ALG_SHA1_LEGACY = "PBKDF2WithHmacSHA1"
  private const val ITERATIONS_SHA256 = 210_000
  private const val ITERATIONS_SHA1_LEGACY = 310_000
  private const val SALT_BYTES = 16
  private const val KEY_LENGTH_BITS = 256
  private const val SESSION_TOKEN_BYTES = 32

  private val secureRandom = SecureRandom()

  fun hashPassword(password: String): PasswordHashRecord {
    val salt = ByteArray(SALT_BYTES)
    secureRandom.nextBytes(salt)

    val (algorithm, iterations) = resolvePreferredAlgorithm()
    val chars = password.toCharArray()
    val derived =
      try {
        deriveKey(chars, salt, iterations, algorithm)
      } finally {
        chars.fill('\u0000')
      }

    return try {
      PasswordHashRecord(
        hashBase64 = Base64.encodeToString(derived, Base64.NO_WRAP),
        saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
        iterations = iterations,
        algorithm = algorithm,
      )
    } finally {
      derived.fill(0)
      salt.fill(0)
    }
  }

  fun verifyPassword(
    password: String,
    storedHashBase64: String,
    storedSaltBase64: String,
    iterations: Int,
    algorithm: String,
  ): Boolean {
    val salt = runCatching { Base64.decode(storedSaltBase64, Base64.NO_WRAP) }.getOrNull()
      ?: return false
    val expected = runCatching { Base64.decode(storedHashBase64, Base64.NO_WRAP) }.getOrNull()
      ?: return false

    val chars = password.toCharArray()
    val computed =
      try {
        deriveKey(chars, salt, iterations, algorithm)
      } catch (_: Exception) {
        return false
      } finally {
        chars.fill('\u0000')
      }

    return try {
      MessageDigest.isEqual(computed, expected)
    } finally {
      computed.fill(0)
      expected.fill(0)
      salt.fill(0)
    }
  }

  fun generateSessionToken(): String {
    val bytes = ByteArray(SESSION_TOKEN_BYTES)
    secureRandom.nextBytes(bytes)
    return try {
      Base64.encodeToString(bytes, Base64.NO_WRAP or Base64.URL_SAFE)
    } finally {
      bytes.fill(0)
    }
  }

  fun hashTokenSha256(token: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8))
    return digest.joinToString(separator = "") { "%02x".format(it) }
  }

  fun evaluatePassword(password: String): PasswordPolicyCheck {
    val hasMinLength = password.length >= 8
    val hasUppercase = password.any { it.isUpperCase() }
    val hasLowercase = password.any { it.isLowerCase() }
    val hasDigit = password.any { it.isDigit() }
    val hasSpecial = password.any { !it.isLetterOrDigit() }

    val criteriaMet =
      listOf(hasMinLength, hasUppercase, hasLowercase, hasDigit, hasSpecial).count { it }
    val strength =
      when {
        !hasMinLength || criteriaMet <= 2 -> PasswordStrength.WEAK
        criteriaMet == 3 -> PasswordStrength.FAIR
        criteriaMet == 4 && password.length < 12 -> PasswordStrength.GOOD
        criteriaMet >= 4 -> PasswordStrength.STRONG
        else -> PasswordStrength.FAIR
      }

    return PasswordPolicyCheck(
      hasMinLength = hasMinLength,
      hasUppercase = hasUppercase,
      hasLowercase = hasLowercase,
      hasDigit = hasDigit,
      hasSpecial = hasSpecial,
      strength = strength,
    )
  }

  fun normalizeIdentifier(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val emailPattern = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    if (emailPattern.matches(trimmed)) {
      return trimmed.lowercase()
    }
    val digitsOnly = trimmed.filter { it.isDigit() }
    if (digitsOnly.length == 10 && trimmed.all { it.isDigit() || it == ' ' || it == '-' || it == '+' }) {
      return digitsOnly
    }
    if (digitsOnly.length == 12 && digitsOnly.startsWith("91") &&
      trimmed.all { it.isDigit() || it == ' ' || it == '-' || it == '+' }
    ) {
      return digitsOnly.takeLast(10)
    }
    return null
  }

  private fun resolvePreferredAlgorithm(): Pair<String, Int> =
    try {
      SecretKeyFactory.getInstance(ALG_SHA256)
      ALG_SHA256 to ITERATIONS_SHA256
    } catch (_: NoSuchAlgorithmException) {
      ALG_SHA1_LEGACY to ITERATIONS_SHA1_LEGACY
    }

  private fun deriveKey(
    passwordChars: CharArray,
    salt: ByteArray,
    iterations: Int,
    algorithm: String,
  ): ByteArray {
    val spec = PBEKeySpec(passwordChars, salt, iterations, KEY_LENGTH_BITS)
    return try {
      SecretKeyFactory.getInstance(algorithm).generateSecret(spec).encoded
    } finally {
      spec.clearPassword()
    }
  }
}
