package com.example.toastytraveltools

import com.example.toastytraveltools.model.Campsite
import com.example.toastytraveltools.model.Reservation
import com.example.toastytraveltools.view.PendingClaim
import com.example.toastytraveltools.view.canConfirmReservation
import com.example.toastytraveltools.view.claimNights
import com.example.toastytraveltools.view.cleanRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CampsiteRulesTests {

    @Test
    fun cleanRules_trimsAndDropsBlankRules() {
        assertEquals(
            listOf("No pets", "Quiet hours 10pm-7am"),
            cleanRules(listOf("  No pets ", "", "   ", "Quiet hours 10pm-7am"))
        )
    }

    @Test
    fun cannotConfirm_whenRulesExistAndCheckboxNotTicked() {
        assertFalse(canConfirmReservation(listOf("No pets"), rulesAccepted = false))
    }

    @Test
    fun canConfirm_onceCheckboxTicked() {
        assertTrue(canConfirmReservation(listOf("No pets"), rulesAccepted = true))
    }

    @Test
    fun canConfirm_whenCampsiteHasNoRules() {
        assertTrue(canConfirmReservation(emptyList(), rulesAccepted = false))
        // only blank rules counts as no rules
        assertTrue(canConfirmReservation(listOf(" ", ""), rulesAccepted = false))
    }

    @Test
    fun campsite_hasNoRulesByDefault() {
        assertTrue(Campsite().rules.isEmpty())
    }

    @Test
    fun reservation_rulesNotAcceptedByDefault() {
        val reservation = Reservation()
        assertFalse(reservation.rulesAccepted)
        assertNull(reservation.rulesAcceptedAt)
        assertTrue(reservation.acceptedRules.isEmpty())
    }

    private fun localDay(year: Int, month: Int, day: Int, endOfDay: Boolean = false): Long =
        java.util.Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day)
            if (endOfDay) set(java.util.Calendar.HOUR_OF_DAY, 23)
        }.timeInMillis

    @Test
    fun recap_countsNightsBetweenPickedDays() {
        val claim = PendingClaim(localDay(2027, 3, 3), localDay(2027, 3, 5, endOfDay = true), 2)
        assertEquals(2, claimNights(claim))
    }

    @Test
    fun recap_singleDayIsZeroNights() {
        val claim = PendingClaim(localDay(2027, 3, 3), localDay(2027, 3, 3, endOfDay = true), 1)
        assertEquals(0, claimNights(claim))
    }

    @Test
    fun reservation_keepsCopyOfAcceptedRules() {
        val rules = listOf("No pets", "Quiet hours 10pm-7am")
        val reservation = Reservation(rulesAccepted = true, acceptedRules = rules)
        assertTrue(reservation.rulesAccepted)
        assertEquals(rules, reservation.acceptedRules)
    }
}
