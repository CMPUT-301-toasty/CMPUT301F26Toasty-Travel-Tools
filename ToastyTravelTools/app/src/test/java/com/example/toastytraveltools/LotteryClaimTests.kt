package com.example.toastytraveltools

import com.example.toastytraveltools.model.Campsite
import com.example.toastytraveltools.model.Lottery
import com.example.toastytraveltools.model.Reservation
import com.example.toastytraveltools.view.claimRequestProblem
import com.example.toastytraveltools.view.endOfDay
import com.example.toastytraveltools.view.isClaimableBy
import com.example.toastytraveltools.view.isDueForDraw
import com.example.toastytraveltools.view.lotteryClaimProblem
import com.example.toastytraveltools.view.lotteryDeclineProblem
import com.example.toastytraveltools.view.lotteryDrawProblem
import com.example.toastytraveltools.view.needsLossNotice
import com.example.toastytraveltools.view.needsWinNotice
import com.example.toastytraveltools.view.pickLotteryWinners
import com.example.toastytraveltools.view.startOfDay
import com.google.firebase.Timestamp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Calendar
import java.util.Date
import java.util.Random
import java.util.TimeZone

/**
 * The decisions behind drawing a lottery, claiming and declining a won spot, and the win/loss
 * notifications. These were pulled out of Firestore transactions in LotteryDraw.kt.
 */
class LotteryClaimTests {

    private lateinit var savedZone: TimeZone

    @Before
    fun pinZone() {
        savedZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("America/Edmonton"))
    }

    @After
    fun restoreZone() = TimeZone.setDefault(savedZone)

    private fun local(y: Int, m: Int, d: Int, h: Int = 0): Long =
        Calendar.getInstance().apply { clear(); set(y, m - 1, d, h, 0) }.timeInMillis

    private fun ts(millis: Long) = Timestamp(Date(millis))

    // ---- drawing ----

    @Test
    fun drawProblem_onlyUndrawnLotteriesWithWinnersCanBeDrawn() {
        val cases = listOf(
            Lottery(numberOfWinners = 1) to null,
            Lottery(numberOfWinners = 0) to "Number of winners must be at least 1",
            Lottery(numberOfWinners = -1) to "Number of winners must be at least 1",
            Lottery(numberOfWinners = 3, status = "drawn") to "This lottery has already been drawn",
            // both wrong: already drawn is reported
            Lottery(numberOfWinners = 0, status = "drawn") to "This lottery has already been drawn"
        )
        for ((lottery, expected) in cases) {
            assertEquals("case=${lottery.status}/${lottery.numberOfWinners}", expected, lotteryDrawProblem(lottery))
        }
    }

    @Test
    fun isDueForDraw_matchesDrawProblem() {
        assertTrue(isDueForDraw(Lottery(numberOfWinners = 1)))
        assertFalse(isDueForDraw(Lottery(numberOfWinners = 0)))
        assertFalse(isDueForDraw(Lottery(numberOfWinners = 2, status = "drawn")))
    }

    @Test
    fun pickWinners_invariantsHoldForManySeeds() {
        val lottery = Lottery(
            ownerId = "owner",
            waitlist = listOf("a", "b", "owner", "c", "a", "d", "e"),
            numberOfWinners = 3
        )
        val entrants = setOf("a", "b", "c", "d", "e")
        val seen = mutableSetOf<List<String>>()
        for (seed in 0L until 50L) {
            val winners = pickLotteryWinners(lottery, Random(seed))
            assertEquals("size, seed=$seed", 3, winners.size)
            assertEquals("no duplicates, seed=$seed", winners.size, winners.toSet().size)
            assertTrue("only entrants win, seed=$seed", entrants.containsAll(winners))
            assertFalse("owner never wins, seed=$seed", "owner" in winners)
            seen += winners
        }
        // a real shuffle, not always the first three on the list
        assertTrue(seen.size > 1)
    }

    @Test
    fun pickWinners_fewerEntrantsThanSpots_everyoneWins() {
        val lottery = Lottery(ownerId = "owner", waitlist = listOf("a", "owner", "b", "b"), numberOfWinners = 5)
        assertEquals(setOf("a", "b"), pickLotteryWinners(lottery, Random(1)).toSet())
        assertTrue(pickLotteryWinners(Lottery(numberOfWinners = 2), Random(1)).isEmpty())
    }

    // ---- claim request (no Firestore) ----

    @Test
    fun claimRequest_checksDatesAndGuestsInOrder() {
        val now = local(2027, 3, 4, 12)
        val day = 24L * 60 * 60 * 1000
        val cases = listOf(
            Triple(now, now, 1) to null,
            Triple(now, now - 1, 1) to "End date must be on or after the start date",
            // a start up to 24 hours ago is still fine (today's start-of-day)
            Triple(now - day, now, 1) to null,
            Triple(now - day - 1, now, 1) to "Start date cannot be in the past",
            Triple(now, now, 0) to "There must be at least 1 guest",
            // several problems: the date order is reported first
            Triple(now - 2 * day, now - 3 * day, 0) to "End date must be on or after the start date"
        )
        for ((input, expected) in cases) {
            assertEquals("case=$input", expected, claimRequestProblem(input.first, input.second, input.third, now))
        }
    }

    // ---- claim (inside the transaction) ----

    private val bookingStart = local(2027, 3, 1, 15)
    private val bookingEnd = local(2027, 3, 10, 9)
    private val lottery = Lottery(
        id = "L1",
        winners = listOf("w", "w2"),
        spotsRemaining = 1,
        bookingStartDate = ts(bookingStart),
        bookingEndDate = ts(bookingEnd)
    )
    private val campsite = Campsite(id = "c1", name = "Pine", occupancyLimit = 4)
    private val firstDay = startOfDay(local(2027, 3, 3))
    private val lastDay = endOfDay(local(2027, 3, 5))

    private fun claim(
        lottery: Lottery = this.lottery,
        entrant: String = "w",
        campsite: Campsite = this.campsite,
        start: Long = firstDay,
        end: Long = lastDay,
        guests: Int = 2,
        accepted: List<String> = emptyList(),
        booked: List<Pair<Long, Long>> = emptyList()
    ) = lotteryClaimProblem(lottery, entrant, campsite, start, end, guests, accepted, booked)

    @Test
    fun claim_validClaimHasNoProblem() {
        assertNull(claim())
    }

    @Test
    fun claim_whoMayClaim() {
        val cases = listOf(
            claim(entrant = "stranger") to "Only lottery winners can claim a spot",
            claim(lottery = lottery.copy(reservations = listOf(Reservation(entrant_id = "w")))) to
                "You have already claimed your spot",
            claim(lottery = lottery.copy(declinedWinners = listOf("w"))) to
                "You declined this reservation, so you can no longer reserve for this lottery",
            claim(lottery = lottery.copy(cancelledWinners = listOf("w"))) to
                "Your reservation for this lottery was cancelled, so you can no longer reserve for it",
            claim(lottery = lottery.copy(spotsRemaining = 0)) to "All spots have been claimed by other winners",
            // another winner's booking doesn't count as this winner's claim
            claim(lottery = lottery.copy(reservations = listOf(Reservation(entrant_id = "w2")))) to null
        )
        cases.forEachIndexed { i, (actual, expected) -> assertEquals("case=$i", expected, actual) }
    }

    @Test
    fun claim_bookingWindowIsComparedByDay() {
        val windowStart = startOfDay(bookingStart)
        val windowEnd = endOfDay(bookingEnd)
        val cases = listOf(
            claim(start = windowStart, end = windowEnd) to null,
            claim(start = windowStart - 1) to "Your start date is before the booking dates open",
            claim(end = windowEnd + 1) to "Your end date is after the booking dates close",
            // no window dates: either side is open
            claim(lottery = lottery.copy(bookingStartDate = null, bookingEndDate = null), start = 0, end = Long.MAX_VALUE) to null
        )
        cases.forEachIndexed { i, (actual, expected) -> assertEquals("case=$i", expected, actual) }
    }

    @Test
    fun claim_guestLimit() {
        val cases = listOf(
            claim(guests = 4) to null,
            claim(guests = 5) to "This campsite allows a maximum of 4 guests",
            // 0 means the campsite doesn't set a limit
            claim(campsite = campsite.copy(occupancyLimit = 0), guests = 50) to null
        )
        cases.forEachIndexed { i, (actual, expected) -> assertEquals("case=$i", expected, actual) }
    }

    @Test
    fun claim_rulesMustMatchTheCampsitesCurrentRules() {
        val ruled = campsite.copy(rules = listOf("No pets", "Quiet hours"))
        val changed = "The campsite's rules have changed, please read and agree to them again"
        val cases = listOf(
            claim(campsite = ruled, accepted = listOf("No pets", "Quiet hours")) to null,
            // whitespace and blank rules don't matter
            claim(campsite = ruled, accepted = listOf(" No pets ", "", "Quiet hours")) to null,
            claim(campsite = ruled, accepted = emptyList()) to changed,
            claim(campsite = ruled, accepted = listOf("No pets")) to changed,
            // only blank rules counts as no rules
            claim(campsite = campsite.copy(rules = listOf(" ")), accepted = emptyList()) to null
        )
        cases.forEachIndexed { i, (actual, expected) -> assertEquals("case=$i", expected, actual) }
    }

    @Test
    fun claim_cantOverlapAnotherWinnersBooking() {
        val taken = "Some of those dates were just booked by another winner, please pick different dates"
        assertEquals(taken, claim(booked = listOf(lastDay to lastDay + 10)))
        assertNull(claim(booked = listOf(lastDay + 1 to lastDay + 10)))
    }

    @Test
    fun claim_firstFailingCheckWins() {
        // not a winner AND no spots AND too many guests: the winner check comes first
        assertEquals(
            "Only lottery winners can claim a spot",
            claim(lottery = lottery.copy(spotsRemaining = 0), entrant = "stranger", guests = 99)
        )
    }

    // ---- decline ----

    @Test
    fun decline_onlyAnUnusedWinCanBeDeclined() {
        val base = Lottery(winners = listOf("w"))
        val cases = listOf(
            lotteryDeclineProblem(base, "w") to null,
            lotteryDeclineProblem(base, "x") to "Only lottery winners can decline a reservation",
            lotteryDeclineProblem(base.copy(reservations = listOf(Reservation(entrant_id = "w"))), "w") to
                "You have already reserved your spot, cancel it from your reservations instead",
            lotteryDeclineProblem(base.copy(declinedWinners = listOf("w")), "w") to
                "You have already declined this reservation",
            lotteryDeclineProblem(base.copy(cancelledWinners = listOf("w")), "w") to
                "Your reservation for this lottery was already cancelled"
        )
        cases.forEachIndexed { i, (actual, expected) -> assertEquals("case=$i", expected, actual) }
    }

    // ---- claimable list ----

    @Test
    fun claimable_needsSpotsAndAnUnusedWin() {
        val base = Lottery(winners = listOf("w"), spotsRemaining = 1)
        assertTrue(isClaimableBy(base, "w"))
        val notClaimable = listOf(
            base.copy(spotsRemaining = 0),
            base.copy(reservations = listOf(Reservation(entrant_id = "w"))),
            base.copy(declinedWinners = listOf("w")),
            base.copy(cancelledWinners = listOf("w"))
        )
        notClaimable.forEachIndexed { i, lottery -> assertFalse("case=$i", isClaimableBy(lottery, "w")) }
    }

    // ---- notifications ----

    @Test
    fun winNotice_sentOncePerWinner() {
        assertTrue(needsWinNotice(Lottery(winners = listOf("w")), "w"))
        assertFalse(needsWinNotice(Lottery(winners = listOf("w"), notifiedWinners = listOf("w")), "w"))
        assertFalse(needsWinNotice(Lottery(winners = listOf("other")), "w"))
    }

    @Test
    fun lossNotice_onlyAfterTheDraw_notForTheOwner_once() {
        val drawn = Lottery(status = "drawn", ownerId = "owner", waitlist = listOf("loser"))
        assertTrue(needsLossNotice(drawn, "loser"))
        assertFalse(needsLossNotice(drawn.copy(status = ""), "loser"))
        assertFalse(needsLossNotice(drawn, "owner"))
        assertFalse(needsLossNotice(drawn.copy(notifiedLosers = listOf("loser")), "loser"))
    }
}
