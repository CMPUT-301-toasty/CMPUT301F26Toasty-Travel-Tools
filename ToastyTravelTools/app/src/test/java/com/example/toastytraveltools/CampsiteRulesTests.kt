package com.example.toastytraveltools

import com.example.toastytraveltools.model.Campsite
import com.example.toastytraveltools.model.Reservation
import com.example.toastytraveltools.view.canConfirmReservation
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
            cleanRules(listOf("  No pets ", "", "   ", "\tQuiet hours 10pm-7am\n"))
        )
        assertTrue(cleanRules(emptyList()).isEmpty())
        // order and duplicates are the owner's choice
        assertEquals(listOf("B", "A", "B"), cleanRules(listOf("B", "A", "B")))
    }

    @Test
    fun canConfirm_decisionTable() {
        // rules: none / only blank / real; checkbox: ticked or not
        val cases = listOf(
            Triple(emptyList<String>(), false, true),
            Triple(emptyList<String>(), true, true),
            Triple(listOf(" ", ""), false, true),
            Triple(listOf("No pets"), false, false),
            Triple(listOf("No pets"), true, true)
        )
        for ((rules, accepted, expected) in cases) {
            assertEquals("case=$rules/$accepted", expected, canConfirmReservation(rules, accepted))
        }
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

    @Test
    fun reservation_keepsCopyOfAcceptedRules() {
        val rules = listOf("No pets", "Quiet hours 10pm-7am")
        val reservation = Reservation(rulesAccepted = true, acceptedRules = rules)
        assertTrue(reservation.rulesAccepted)
        assertEquals(rules, reservation.acceptedRules)
    }
}
