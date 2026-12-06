package com.example.transportschedule

import com.example.transportschedule.domain.PasswordHasher
import com.example.transportschedule.domain.Validators
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidatorsTest {
    @Test
    fun email_validation() {
        assertTrue(Validators.isValidEmail("user@example.com"))
        assertFalse(Validators.isValidEmail("user@"))
        assertFalse(Validators.isValidEmail("not an email"))
    }

    @Test
    fun password_rules() {
        assertNotNull(Validators.passwordError("short1"))
        assertNotNull(Validators.passwordError("onlyletters"))
        assertNotNull(Validators.passwordError("12345678"))
        assertNull(Validators.passwordError("passw0rdOK"))
    }

    @Test
    fun hash_isDeterministicAndSaltDependent() {
        val a = PasswordHasher.hash("salt1", "secret123")
        assertEquals(a, PasswordHasher.hash("salt1", "secret123"))
        assertNotEquals(a, PasswordHasher.hash("salt2", "secret123"))
        assertEquals(64, a.length)
    }
}
