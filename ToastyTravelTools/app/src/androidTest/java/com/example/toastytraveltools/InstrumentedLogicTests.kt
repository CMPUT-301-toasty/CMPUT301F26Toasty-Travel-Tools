package com.example.toastytraveltools

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.toastytraveltools.view.qrCodeModules
import com.example.toastytraveltools.view.validateEmail
import com.example.toastytraveltools.view.validatePhone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Ignore
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Pure logic that uses android.util (Patterns, Log), so it can't run as a plain JVM unit test.
 * No UI and no Firestore.
 */
@RunWith(AndroidJUnit4::class)
class InstrumentedLogicTests {

    // ---- profile validation ----

    @Test
    fun validateEmail_partitions() {
        val invalid = "Enter a valid email address"
        val cases = listOf(
            "sam@example.com" to null,
            "  sam@example.com  " to null,       // surrounding whitespace is ignored
            "sam.lee+camp@mail.example.ca" to null,
            "sam@example" to invalid,           // no top-level domain
            "sam.example.com" to invalid,       // no @
            "sam@@example.com" to invalid,
            "" to "Email cannot be empty"
        )
        for ((email, expected) in cases) assertEquals("case='$email'", expected, validateEmail(email))
    }

    @Test
    fun validatePhone_lengthBoundaries() {
        val invalid = "Enter a valid phone number"
        val cases = listOf(
            "123456789" to invalid,        // 9: just too short
            "1234567890" to null,          // 10: shortest allowed
            "123456789012345" to null,     // 15: longest allowed
            "1234567890123456" to invalid, // 16: just too long
            "780-555-0123" to null,        // separators allowed
            "phone-number" to invalid,     // not a number
            "   " to "Phone number cannot be empty"
        )
        for ((phone, expected) in cases) assertEquals("case='$phone'", expected, validatePhone(phone))
    }

    @Ignore("Suspected bug #5 in doc/testing-plan.md: the length check counts surrounding spaces")
    @Test
    fun validatePhone_surroundingSpacesDontCountTowardsTheLength() {
        // 9 digits padded to 13 characters
        assertEquals("Enter a valid phone number", validatePhone("  780555012  "))
    }

    // ---- QR code ----

    private val id = "aB3dE5fG7hJ9kL1mN2pQ" // a 20-character Firestore auto id

    private fun module(modules: List<Boolean>, row: Int, col: Int) = modules[row * 25 + col]

    /** A 7x7 finder: dark border, light ring, dark 3x3 centre. */
    private fun assertFinder(modules: List<Boolean>, top: Int, left: Int) {
        for (r in 0 until 7) for (c in 0 until 7) {
            val ring = r == 1 || r == 5 || c == 1 || c == 5
            val border = r == 0 || r == 6 || c == 0 || c == 6
            val expected = border || !ring
            assertEquals("finder at ($top,$left) cell ($r,$c)", expected, module(modules, top + r, left + c))
        }
    }

    @Test
    fun qr_hasTheFixedVersion2Patterns() {
        val modules = qrCodeModules(id)
        assertEquals(625, modules.size)
        assertFinder(modules, 0, 0)
        assertFinder(modules, 0, 18)
        assertFinder(modules, 18, 0)
        // timing patterns alternate between the finders
        for (i in 8..16) {
            assertEquals("row timing col $i", i % 2 == 0, module(modules, 6, i))
            assertEquals("col timing row $i", i % 2 == 0, module(modules, i, 6))
        }
        // alignment pattern centred on (18, 18)
        for (r in 16..20) for (c in 16..20) {
            val expected = r == 16 || r == 20 || c == 16 || c == 20 || (r == 18 && c == 18)
            assertEquals("alignment ($r,$c)", expected, module(modules, r, c))
        }
        // the always-dark module
        assertTrue(module(modules, 17, 8))
    }

    @Test
    fun qr_sameIdSameCode_differentIdDifferentCode() {
        assertEquals(qrCodeModules(id), qrCodeModules(id))
        assertNotEquals(qrCodeModules(id), qrCodeModules(id.dropLast(1) + "R"))
    }

    @Ignore("Suspected bug #6 in doc/testing-plan.md: ids shorter than 20 characters throw")
    @Test
    fun qr_shortIdStillEncodes() {
        assertEquals(625, qrCodeModules("abc").size)
    }
}
