package com.example.toastytraveltools

import com.example.toastytraveltools.model.Campsite
import com.example.toastytraveltools.model.LotteryInvite
import com.example.toastytraveltools.model.Reservation
import com.example.toastytraveltools.model.UserProfile
import com.example.toastytraveltools.view.NO_REVIEWS_LABEL
import com.example.toastytraveltools.view.ratingLabel
import com.example.toastytraveltools.view.validateEmail
import com.example.toastytraveltools.view.validateName
import com.example.toastytraveltools.view.validatePhone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Model defaults that the app relies on, and the profile validators' blank-input paths.
 * The pattern checks in validateEmail/validatePhone use android.util.Patterns, so they are
 * tested on a device in androidTest/InstrumentedLogicTests.
 */
class ModelAndValidationTests {

    // --- Model defaults with a meaning ---

    @Test
    fun newCampsite_hasNoReviewsNoPhotosAndNoOwner() {
        val campsite = Campsite()
        // 0.0 is what "no reviews" is stored as
        assertEquals(NO_REVIEWS_LABEL, ratingLabel(campsite.rating))
        assertTrue(campsite.imageUrls.isEmpty())
        assertEquals("", campsite.ownerId)
    }

    @Test
    fun newReservation_isActive() {
        assertEquals("active", Reservation().status)
    }

    @Test
    fun newProfile_isAnEntrantWithNotificationsOn() {
        val profile = UserProfile()
        assertEquals("entrant", profile.role)
        assertTrue(profile.notificationsEnabled)
    }

    @Test
    fun newInvite_isPending() {
        assertEquals("pending", LotteryInvite().status)
    }

    // --- Validation: blank input (no Android pattern needed) ---

    @Test
    fun validateName_blankIsAnError_anythingElseIsFine() {
        val cases = listOf(
            "" to "Name cannot be empty",
            "   " to "Name cannot be empty",
            "\t\n" to "Name cannot be empty",
            "J" to null,
            " John Doe " to null
        )
        for ((name, expected) in cases) assertEquals("case='$name'", expected, validateName(name))
    }

    @Test
    fun validateEmailAndPhone_blankIsAnError() {
        assertEquals("Email cannot be empty", validateEmail(""))
        assertEquals("Email cannot be empty", validateEmail("   "))
        assertEquals("Phone number cannot be empty", validatePhone(""))
        assertEquals("Phone number cannot be empty", validatePhone("  "))
        assertNull(validateName("x"))
    }
}
