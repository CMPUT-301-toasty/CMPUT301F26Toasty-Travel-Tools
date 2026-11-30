package com.example.toastytraveltools

import com.example.toastytraveltools.model.Campsite
import com.example.toastytraveltools.model.Lottery
import com.example.toastytraveltools.view.RegistrationState
import com.example.toastytraveltools.view.lotteryEntrantCount
import com.example.toastytraveltools.view.lotteryHeading
import com.example.toastytraveltools.view.lotteryWinnerCount
import com.example.toastytraveltools.view.registrationState
import com.example.toastytraveltools.view.waitlistPlacesLeft
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LotteryDetailsTests {

    private fun at(seconds: Long) = Timestamp(seconds, 0)
    private val lottery = Lottery(registrationStart = at(100), registrationEnd = at(200))

    @Test
    fun registrationState_followsTheRegistrationDates() {
        assertEquals(RegistrationState.NOT_STARTED, registrationState(lottery, at(50)))
        assertEquals(RegistrationState.OPEN, registrationState(lottery, at(150)))
        assertEquals(RegistrationState.CLOSED, registrationState(lottery, at(250)))
        assertEquals(RegistrationState.CLOSED, registrationState(Lottery(), at(150)))
    }

    @Test
    fun registrationState_bothEndsAreInclusive_andAMissingDateCloses() {
        val cases = listOf(
            at(99) to RegistrationState.NOT_STARTED,
            at(100) to RegistrationState.OPEN,
            at(200) to RegistrationState.OPEN,
            at(201) to RegistrationState.CLOSED
        )
        for ((now, expected) in cases) assertEquals("case=$now", expected, registrationState(lottery, now))
        assertEquals(RegistrationState.CLOSED, registrationState(Lottery(registrationStart = at(100)), at(150)))
        assertEquals(RegistrationState.CLOSED, registrationState(Lottery(registrationEnd = at(200)), at(150)))
    }

    @Test
    fun entrants_includeWinnersTakenOffTheWaitlist() {
        val drawn = Lottery(waitlist = listOf("a", "b"), winners = listOf("c"), status = "drawn")
        assertEquals(3, lotteryEntrantCount(drawn))
        // someone on both lists, or listed twice, counts once
        assertEquals(2, lotteryEntrantCount(Lottery(waitlist = listOf("a", "a", "b"), winners = listOf("b"))))
        assertEquals(0, lotteryEntrantCount(Lottery()))
    }

    @Test
    fun winners_areThePlannedNumberUntilDrawn() {
        assertEquals(5, lotteryWinnerCount(Lottery(numberOfWinners = 5)))
        assertEquals(2, lotteryWinnerCount(Lottery(numberOfWinners = 5, winners = listOf("a", "b"), status = "drawn")))
    }

    @Test
    fun waitlistPlaces_areCapacityMinusEntrants_orNullWithNoCap() {
        assertNull(waitlistPlacesLeft(Lottery(waitlist = listOf("a"))))
        assertEquals(9, waitlistPlacesLeft(Lottery(waitlist = listOf("a"), waitlistCapacity = 10)))
        assertEquals(0, waitlistPlacesLeft(Lottery(waitlist = listOf("a", "b"), waitlistCapacity = 1)))
    }

    @Test
    fun heading_joinsCampsiteNamesInLotteryOrder() {
        val sites = listOf(Campsite(id = "1", name = "Pine"), Campsite(id = "2", name = "Lake"))
        assertEquals("Lake, Pine", lotteryHeading(Lottery(campsiteIds = listOf("2", "1")), sites))
        assertEquals("Lottery", lotteryHeading(Lottery(campsiteIds = listOf("gone")), sites))
        // no campsite found: the lottery's own name, if it has one
        assertEquals("Summer draw", lotteryHeading(Lottery(lotteryName = "Summer draw", campsiteIds = listOf("gone")), sites))
        // a found campsite wins over the lottery's name
        assertEquals("Pine", lotteryHeading(Lottery(lotteryName = "Summer draw", campsiteIds = listOf("1")), sites))
    }
}
