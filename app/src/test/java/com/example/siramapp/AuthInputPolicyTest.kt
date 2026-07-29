package com.example.siramapp

import com.example.siramapp.data.normalizedAuthEmail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class AuthInputPolicyTest {
    @Test
    fun resetEmailIsTrimmedBeforeFirebaseCall() {
        assertEquals("student@example.com", normalizedAuthEmail("  student@example.com  "))
    }

    @Test
    fun resetEmailRejectsBlankInput() {
        assertThrows(IllegalArgumentException::class.java) {
            normalizedAuthEmail("   ")
        }
    }

    @Test
    fun resetEmailRejectsInvalidInput() {
        assertThrows(IllegalArgumentException::class.java) {
            normalizedAuthEmail("student")
        }
    }
}
