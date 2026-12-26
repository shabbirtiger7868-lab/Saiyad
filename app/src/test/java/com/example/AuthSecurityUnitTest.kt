package com.example

import com.example.auth.PasswordHasher
import com.example.auth.PasswordStrength
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthSecurityUnitTest {
  @Test
  fun normalizeIdentifier_handlesEmailAndIndianMobile() {
    assertEquals("owner@tannu.in", PasswordHasher.normalizeIdentifier("  Owner@Tannu.in "))
    assertEquals("9913391691", PasswordHasher.normalizeIdentifier("9913391691"))
    assertEquals("9913391691", PasswordHasher.normalizeIdentifier("+91 99133-91691"))
    assertNull(PasswordHasher.normalizeIdentifier("12345"))
    assertNull(PasswordHasher.normalizeIdentifier("invalid-email@"))
  }

  @Test
  fun evaluatePassword_enforcesPolicyAndStrength() {
    val weak = PasswordHasher.evaluatePassword("abc")
    assertFalse(weak.isValid)
    assertEquals(PasswordStrength.WEAK, weak.strength)

    val valid = PasswordHasher.evaluatePassword("Tannu@2026Site")
    assertTrue(valid.isValid)
    assertEquals(PasswordStrength.STRONG, valid.strength)

    val missingDigit = PasswordHasher.evaluatePassword("TannuSiteOnly")
    assertFalse(missingDigit.isValid)
  }

  @Test
  fun hashTokenSha256_isDeterministicAndHex() {
    val h1 = PasswordHasher.hashTokenSha256("sample-token-123")
    val h2 = PasswordHasher.hashTokenSha256("sample-token-123")
    val h3 = PasswordHasher.hashTokenSha256("different-token")
    assertEquals(64, h1.length)
    assertEquals(h1, h2)
    assertNotEquals(h1, h3)
  }
}
