package com.example.toastytraveltools

import com.example.toastytraveltools.model.Campsite
import com.example.toastytraveltools.model.Lottery
import com.example.toastytraveltools.model.Reservation
import com.example.toastytraveltools.view.LotteryEditInput
import com.example.toastytraveltools.view.LotteryEditResult
import com.example.toastytraveltools.view.formatLotteryInputDate
import com.example.toastytraveltools.view.lotteryEditInputFrom
import com.example.toastytraveltools.view.parseLotteryDate
import com.example.toastytraveltools.view.validateLotteryEdit
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditLotteryTests {

    private fun ts(date: String) = Timestamp(parseLotteryDate(date)!!)

    private val mine = listOf(
        Campsite(id = "pine", name = "Pine", ownerId = "me"),
        Campsite(id = "lake", name = "Lake", ownerId = "me")
    )

    private val openLottery = Lottery(
        id = "L1",
        campsiteIds = listOf("pine"),
        numberOfWinners = 3,
        registrationStart = ts("2026-12-01"),
        registrationEnd = ts("2026-12-10"),
        bookingStartDate = ts("2026-12-20"),
        bookingEndDate = ts("2026-12-30"),
        waitlist = listOf("a", "b")
    )

    private val validInput = LotteryEditInput(
        campsiteIds = listOf("pine"),
        numberOfWinners = "4",
        registrationStart = "2026-12-01",
        registrationEnd = "2026-12-12",
        bookingStart = "2026-12-20",
        bookingEnd = "2027-01-05",
        limitWaitlist = true,
        waitlistCapacity = "10"
    )

    private fun errorOf(result: LotteryEditResult) = (result as LotteryEditResult.Invalid).message

    @Test
    fun parseLotteryDate_rejectsBadDates() {
        assertNull(parseLotteryDate("2026-13-01"))
        assertNull(parseLotteryDate("2026-02-30"))
        assertNull(parseLotteryDate("12/01/2026"))
        assertEquals("2026-12-01", formatLotteryInputDate(Timestamp(parseLotteryDate("2026-12-01")!!)))
    }

    @Test
    fun formIsPrefilledFromTheLottery() {
        val input = lotteryEditInputFrom(openLottery.copy(waitlistCapacity = 8))
        assertEquals("3", input.numberOfWinners)
        assertEquals("2026-12-10", input.registrationEnd)
        assertTrue(input.limitWaitlist)
        assertEquals("8", input.waitlistCapacity)
        assertFalse(lotteryEditInputFrom(openLottery).limitWaitlist)
    }

    @Test
    fun validEdit_savesEveryField() {
        val updates = (validateLotteryEdit(openLottery, mine, validInput) as LotteryEditResult.Valid).updates
        assertEquals(4, updates["numberOfWinners"])
        assertEquals(10, updates["waitlistCapacity"])
        assertEquals(ts("2026-12-12"), updates["registrationEnd"])
        assertEquals(ts("2027-01-05"), updates["bookingEndDate"])
    }

    @Test
    fun turningTheLimitOff_clearsTheCap() {
        val updates = (validateLotteryEdit(openLottery, mine, validInput.copy(limitWaitlist = false))
            as LotteryEditResult.Valid).updates
        assertTrue(updates.containsKey("waitlistCapacity"))
        assertNull(updates["waitlistCapacity"])
    }

    @Test
    fun capCannotBeBelowCurrentWaitlist() {
        val error = errorOf(validateLotteryEdit(openLottery, mine, validInput.copy(waitlistCapacity = "1")))
        assertTrue(error.contains("2 people are already on the waitlist"))
    }

    @Test
    fun dateRulesMatchTheCreateForm() {
        assertEquals(
            "Registration end cannot be before start.",
            errorOf(validateLotteryEdit(openLottery, mine, validInput.copy(registrationEnd = "2026-11-30")))
        )
        assertEquals(
            "Booking period must begin after the registration period ends.",
            errorOf(validateLotteryEdit(openLottery, mine, validInput.copy(bookingStart = "2026-12-12")))
        )
        assertEquals(
            "Booking end cannot be before start.",
            errorOf(validateLotteryEdit(openLottery, mine, validInput.copy(bookingEnd = "2026-12-19")))
        )
        assertEquals(
            "Please enter a valid number of winners.",
            errorOf(validateLotteryEdit(openLottery, mine, validInput.copy(numberOfWinners = "0")))
        )
    }

    @Test
    fun drawnLottery_onlyChangesTheBookingWindow() {
        val drawn = openLottery.copy(status = "drawn", winners = listOf("c"))
        // the locked fields are ignored even if they're junk
        val input = validInput.copy(numberOfWinners = "", registrationEnd = "nope", waitlistCapacity = "0")
        val updates = (validateLotteryEdit(drawn, mine, input) as LotteryEditResult.Valid).updates
        assertEquals(setOf("campsiteIds", "bookingStartDate", "bookingEndDate"), updates.keys)
    }

    @Test
    fun bookingWindow_mustStillCoverExistingReservations() {
        val drawn = openLottery.copy(
            status = "drawn",
            winners = listOf("c"),
            reservations = listOf(
                Reservation(entrant_id = "c", startDate = ts("2026-12-28"), endDate = ts("2026-12-30"))
            )
        )
        val tooShort = validInput.copy(bookingEnd = "2026-12-29")
        assertTrue(errorOf(validateLotteryEdit(drawn, mine, tooShort)).contains("already booked"))
        // a cancelled winner's reservation doesn't hold the window open
        val cancelled = drawn.copy(cancelledWinners = listOf("c"))
        assertTrue(validateLotteryEdit(cancelled, mine, tooShort) is LotteryEditResult.Valid)
    }

    @Test
    fun campsites_canBeAddedAndRemoved_andMustNotBeEmpty() {
        val input = validInput.copy(campsiteIds = listOf("lake", "pine"))
        val updates = (validateLotteryEdit(openLottery, mine, input) as LotteryEditResult.Valid).updates
        assertEquals(listOf("lake", "pine"), updates["campsiteIds"])
        assertEquals(
            "Select at least one campsite.",
            errorOf(validateLotteryEdit(openLottery, mine, validInput.copy(campsiteIds = emptyList())))
        )
    }

    @Test
    fun campsitesTheOwnerDoesntHave_areDropped() {
        // "gone" was deleted, "theirs" belongs to someone else
        val input = validInput.copy(campsiteIds = listOf("pine", "gone", "theirs"))
        val updates = (validateLotteryEdit(openLottery, mine, input) as LotteryEditResult.Valid).updates
        assertEquals(listOf("pine"), updates["campsiteIds"])
    }

    @Test
    fun bookedCampsite_cannotBeRemovedAfterTheDraw() {
        val drawn = openLottery.copy(
            status = "drawn",
            winners = listOf("c"),
            campsiteIds = listOf("pine", "lake"),
            reservations = listOf(
                Reservation(
                    campsiteName = "Pine", entrant_id = "c",
                    startDate = ts("2026-12-21"), endDate = ts("2026-12-22")
                )
            )
        )
        val dropPine = validInput.copy(campsiteIds = listOf("lake"))
        assertTrue(errorOf(validateLotteryEdit(drawn, mine, dropPine)).contains("Pine"))
        // dropping the campsite nobody booked is fine
        val dropLake = validInput.copy(campsiteIds = listOf("pine"))
        assertTrue(validateLotteryEdit(drawn, mine, dropLake) is LotteryEditResult.Valid)
    }
}
