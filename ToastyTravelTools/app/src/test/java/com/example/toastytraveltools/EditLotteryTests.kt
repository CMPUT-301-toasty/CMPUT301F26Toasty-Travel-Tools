package com.example.toastytraveltools

import com.example.toastytraveltools.model.Campsite
import com.example.toastytraveltools.model.Lottery
import com.example.toastytraveltools.model.Reservation
import com.example.toastytraveltools.view.LotteryEditInput
import com.example.toastytraveltools.view.LotteryEditResult
import com.example.toastytraveltools.view.formatLotteryInputDate
import com.example.toastytraveltools.view.isLotteryDrawn
import com.example.toastytraveltools.view.lotteryEditInputFrom
import com.example.toastytraveltools.view.parseLotteryDate
import com.example.toastytraveltools.view.validateLotteryEdit
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.After
import org.junit.Before
import java.util.Locale
import java.util.TimeZone

class EditLotteryTests {

    private lateinit var savedZone: TimeZone
    private lateinit var savedLocale: Locale

    @Before
    fun pinZone() {
        savedZone = TimeZone.getDefault()
        savedLocale = Locale.getDefault()
        // a zone with daylight saving, far from UTC, so UTC/local mix-ups show up
        TimeZone.setDefault(TimeZone.getTimeZone("America/Edmonton"))
        Locale.setDefault(Locale.US)
    }

    @After
    fun restoreZone() {
        TimeZone.setDefault(savedZone)
        Locale.setDefault(savedLocale)
    }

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
        val bad = listOf(
            "2026-13-01", "2026-00-10", "2026-02-30", "2027-02-29", // not real days
            "12/01/2026", "2026-1-05", "26-12-01", "2026-12-01x",   // wrong shape
            "", "   "
        )
        for (text in bad) assertNull("case='$text'", parseLotteryDate(text))
        // surrounding whitespace is fine, and a real leap day parses
        assertEquals(ts("2026-12-01"), Timestamp(parseLotteryDate("  2026-12-01 ")!!))
        assertEquals("2028-02-29", formatLotteryInputDate(Timestamp(parseLotteryDate("2028-02-29")!!)))
    }

    @Test
    fun parseAndFormat_roundTrip() {
        val days = listOf(
            "2026-01-01", "2026-12-31", "2027-02-28", "2028-02-29", "2027-03-13", "2027-03-14",
            "2027-03-15", "2027-11-06", "2027-11-07", "2027-11-08", "1999-12-31", "2000-01-01",
            "2030-06-15", "2026-07-04"
        )
        for (day in days) {
            assertEquals("case=$day", day, formatLotteryInputDate(Timestamp(parseLotteryDate(day)!!)))
        }
        assertEquals("", formatLotteryInputDate(null))
    }

    @Test
    fun isLotteryDrawn_onlyForDrawnStatus() {
        assertTrue(isLotteryDrawn(Lottery(status = "drawn")))
        assertFalse(isLotteryDrawn(Lottery(status = "")))
        assertFalse(isLotteryDrawn(Lottery(status = "Drawn")))
    }

    @Test
    fun formIsPrefilledFromTheLottery() {
        val input = lotteryEditInputFrom(openLottery.copy(waitlistCapacity = 8))
        assertEquals("3", input.numberOfWinners)
        assertEquals("2026-12-10", input.registrationEnd)
        assertTrue(input.limitWaitlist)
        assertEquals("8", input.waitlistCapacity)
        assertFalse(lotteryEditInputFrom(openLottery).limitWaitlist)
        // nothing typed yet for a lottery with no winners or dates, and duplicate ids are dropped
        val blank = lotteryEditInputFrom(Lottery(campsiteIds = listOf("pine", "pine")))
        assertEquals("", blank.numberOfWinners)
        assertEquals("", blank.bookingStart)
        assertEquals(listOf("pine"), blank.campsiteIds)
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
    fun capMustBeAPositiveWholeNumber_andMayEqualTheWaitlist() {
        for (cap in listOf("0", "-3", "abc", "")) {
            assertEquals(
                "case='$cap'",
                "Please enter a valid waitlist size.",
                errorOf(validateLotteryEdit(openLottery, mine, validInput.copy(waitlistCapacity = cap)))
            )
        }
        // exactly the two people already waiting is fine (and the number may have spaces)
        assertTrue(validateLotteryEdit(openLottery, mine, validInput.copy(waitlistCapacity = " 2 ")) is LotteryEditResult.Valid)
    }

    @Test
    fun capBelowWaitlist_countsDistinctPeople() {
        // "a" twice is one person, so a cap of 1 is enough
        val twice = openLottery.copy(waitlist = listOf("a", "a"))
        assertTrue(validateLotteryEdit(twice, mine, validInput.copy(waitlistCapacity = "1")) is LotteryEditResult.Valid)
        val three = openLottery.copy(waitlist = listOf("a", "b", "c"))
        val error = errorOf(validateLotteryEdit(three, mine, validInput.copy(waitlistCapacity = "2")))
        assertTrue(error, error.startsWith("3 people are already on the waitlist"))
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
    fun badDateFormats_areReportedPerWindow() {
        assertEquals(
            "Booking dates must be in yyyy-MM-dd format.",
            errorOf(validateLotteryEdit(openLottery, mine, validInput.copy(bookingEnd = "2027/01/05")))
        )
        assertEquals(
            "Registration dates must be in yyyy-MM-dd format.",
            errorOf(validateLotteryEdit(openLottery, mine, validInput.copy(registrationStart = "")))
        )
        assertEquals(
            "Please enter a valid number of winners.",
            errorOf(validateLotteryEdit(openLottery, mine, validInput.copy(numberOfWinners = "two")))
        )
    }

    @Test
    fun dateBoundaries() {
        // registration may start and end on the same day
        val sameDay = validInput.copy(registrationStart = "2026-12-12", registrationEnd = "2026-12-12")
        assertTrue(validateLotteryEdit(openLottery, mine, sameDay) is LotteryEditResult.Valid)
        // booking can't start on the day registration ends, but can the day after
        assertTrue(validateLotteryEdit(openLottery, mine, validInput.copy(bookingStart = "2026-12-13")) is LotteryEditResult.Valid)
        // a one-day booking window is fine
        val oneDay = validInput.copy(bookingStart = "2026-12-20", bookingEnd = "2026-12-20")
        assertTrue(validateLotteryEdit(openLottery, mine, oneDay) is LotteryEditResult.Valid)
    }

    @Test
    fun drawnLottery_withoutRegistrationEnd_isRefused() {
        val drawn = openLottery.copy(status = "drawn", registrationEnd = null)
        assertEquals("This lottery has no registration end date.", errorOf(validateLotteryEdit(drawn, mine, validInput)))
    }

    @Test
    fun drawnLottery_bookingStillMustStartAfterSavedRegistrationEnd() {
        val drawn = openLottery.copy(status = "drawn")
        // the typed registration end is ignored; the saved one (Dec 10) is what counts
        val input = validInput.copy(registrationEnd = "2026-12-01", bookingStart = "2026-12-10")
        assertEquals(
            "Booking period must begin after the registration period ends.",
            errorOf(validateLotteryEdit(drawn, mine, input))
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
