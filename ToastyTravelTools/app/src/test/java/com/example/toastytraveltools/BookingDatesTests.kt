package com.example.toastytraveltools

import com.example.toastytraveltools.model.Lottery
import com.example.toastytraveltools.view.PendingClaim
import com.example.toastytraveltools.view.claimNights
import com.example.toastytraveltools.view.endOfDay
import com.example.toastytraveltools.view.formatClaimDates
import com.example.toastytraveltools.view.hasAvailableDates
import com.example.toastytraveltools.view.overlapsBookedDates
import com.example.toastytraveltools.view.startOfDay
import com.example.toastytraveltools.view.toBookingMillis
import com.google.firebase.Timestamp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Ignore
import org.junit.Test
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Day arithmetic used by lottery booking: startOfDay/endOfDay, overlap checks, available days,
 * Firestore date parsing and the recap's nights/dates. Time zone is pinned to one with daylight
 * saving (Edmonton: DST starts 2027-03-14, ends 2027-11-07) so 23h/25h days are exercised.
 */
class BookingDatesTests {

    private lateinit var savedZone: TimeZone
    private lateinit var savedLocale: Locale

    @Before
    fun pinZone() {
        savedZone = TimeZone.getDefault()
        savedLocale = Locale.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("America/Edmonton"))
        Locale.setDefault(Locale.US)
    }

    @After
    fun restoreZone() {
        TimeZone.setDefault(savedZone)
        Locale.setDefault(savedLocale)
    }

    private fun local(y: Int, m: Int, d: Int, h: Int = 0, min: Int = 0, s: Int = 0, ms: Int = 0): Long =
        Calendar.getInstance().apply {
            clear()
            set(y, m - 1, d, h, min, s)
            set(Calendar.MILLISECOND, ms)
        }.timeInMillis

    private fun ts(millis: Long) = Timestamp(Date(millis))

    // ---- startOfDay / endOfDay ----

    @Test
    fun startAndEndOfDay_snapToTheLocalDayBounds() {
        val cases = listOf(
            local(2027, 3, 3, 15, 30) to (local(2027, 3, 3) to local(2027, 3, 3, 23, 59, 59, 999)),
            // already on a bound
            local(2027, 3, 3) to (local(2027, 3, 3) to local(2027, 3, 3, 23, 59, 59, 999)),
            local(2027, 3, 3, 23, 59, 59, 999) to (local(2027, 3, 3) to local(2027, 3, 3, 23, 59, 59, 999)),
            // the 23-hour day when clocks spring forward
            local(2027, 3, 14, 10) to (local(2027, 3, 14) to local(2027, 3, 14, 23, 59, 59, 999))
        )
        for ((input, expected) in cases) {
            assertEquals("start, case=$input", expected.first, startOfDay(input))
            assertEquals("end, case=$input", expected.second, endOfDay(input))
        }
    }

    @Test
    fun startAndEndOfDay_invariantsHoldAcrossSamples() {
        val samples = listOf(
            local(2026, 12, 31, 23, 59), local(2027, 1, 1), local(2027, 2, 28, 12),
            local(2028, 2, 29, 6), local(2027, 3, 13, 23, 30), local(2027, 3, 14, 1, 59),
            local(2027, 3, 14, 3, 0), local(2027, 6, 15, 12), local(2027, 11, 7, 0, 30),
            local(2027, 11, 7, 1, 30), local(2027, 11, 7, 23, 59), local(1970, 1, 2),
            0L, 1_796_083_200_000L
        )
        for (x in samples) {
            val start = startOfDay(x)
            val end = endOfDay(x)
            assertTrue("start <= x, case=$x", start <= x)
            assertTrue("x <= end, case=$x", x <= end)
            assertEquals("idempotent start, case=$x", start, startOfDay(start))
            assertEquals("idempotent end, case=$x", end, endOfDay(end))
            // the next millisecond after a day ends is the next day's start
            assertEquals("days are contiguous, case=$x", end + 1, startOfDay(end + 1))
        }
    }

    // ---- overlapsBookedDates ----

    @Test
    fun overlaps_boundariesAreInclusive() {
        val booked = listOf(100L to 200L)
        val cases = listOf(
            (50L to 99L) to false,   // ends just before
            (50L to 100L) to true,   // touches the booked start
            (120L to 150L) to true,  // inside
            (50L to 250L) to true,   // covers it
            (200L to 250L) to true,  // touches the booked end
            (201L to 250L) to false  // starts just after
        )
        for ((range, expected) in cases) {
            assertEquals("case=$range", expected, overlapsBookedDates(range.first, range.second, booked))
        }
    }

    @Test
    fun overlaps_noBookings_isFalse_andAnyRangeCanMatch() {
        assertFalse(overlapsBookedDates(0, Long.MAX_VALUE, emptyList()))
        assertTrue(overlapsBookedDates(500, 600, listOf(0L to 10L, 550L to 560L)))
    }

    // ---- hasAvailableDates ----

    private val now = local(2027, 3, 4, 9)
    private fun window(start: Long?, end: Long?) =
        Lottery(bookingStartDate = start?.let { ts(it) }, bookingEndDate = end?.let { ts(it) })
    private fun days(fromDay: Int, toDay: Int) = startOfDay(local(2027, 3, fromDay)) to endOfDay(local(2027, 3, toDay))

    @Test
    fun available_openWindowWithNoBookings() {
        assertTrue(hasAvailableDates(window(local(2027, 3, 5), local(2027, 3, 10)), emptyList(), now))
    }

    @Test
    fun available_noEndDate_isAlwaysTrue() {
        // even when every day we could think of is booked
        assertTrue(hasAvailableDates(window(local(2027, 3, 1), null), listOf(0L to Long.MAX_VALUE), now))
    }

    @Test
    fun available_windowEndedYesterday_isFalse() {
        assertFalse(hasAvailableDates(window(local(2027, 2, 20), local(2027, 3, 3)), emptyList(), now))
    }

    @Test
    fun available_windowEndingToday_countsToday() {
        assertTrue(hasAvailableDates(window(local(2027, 2, 20), local(2027, 3, 4)), emptyList(), now))
    }

    @Test
    fun available_everyDayBooked_isFalse() {
        assertFalse(hasAvailableDates(window(local(2027, 3, 5), local(2027, 3, 10)), listOf(days(5, 10)), now))
    }

    @Test
    fun available_oneFreeDayAtTheEnd_isTrue() {
        assertTrue(hasAvailableDates(window(local(2027, 3, 5), local(2027, 3, 10)), listOf(days(5, 9)), now))
    }

    @Test
    fun available_freeDaysInThePastDontCount() {
        // Mar 1-3 are free but already gone; Mar 4-5 (today onwards) are booked
        assertFalse(hasAvailableDates(window(local(2027, 3, 1), local(2027, 3, 5)), listOf(days(4, 5)), now))
    }

    @Test
    fun available_noStartDate_startsToday() {
        // today is booked, tomorrow is the last day and is free
        assertTrue(hasAvailableDates(window(null, local(2027, 3, 5)), listOf(days(4, 4)), now))
        assertFalse(hasAvailableDates(window(null, local(2027, 3, 5)), listOf(days(4, 5)), now))
    }

    // ---- toBookingMillis ----

    @Test
    fun toBookingMillis_readsTimestampsDatesAndDayStrings() {
        val t = local(2027, 3, 3, 14, 5)
        val cases = listOf<Pair<Any?, Long?>>(
            ts(t) to t,
            Date(t) to t,
            "2027-03-03" to local(2027, 3, 3),
            "not a date" to null,
            "" to null,
            null to null,
            42 to null
        )
        for ((input, expected) in cases) {
            assertEquals("case=$input", expected, input.toBookingMillis())
        }
    }

    // ---- recap ----

    @Test
    fun claimNights_countsCalendarDays() {
        val cases = listOf(
            (local(2027, 3, 3) to local(2027, 3, 3, 23, 59)) to 0,
            (local(2027, 3, 3) to local(2027, 3, 4, 23, 59)) to 1,
            // spans the 25-hour fall-back day
            (local(2027, 11, 6) to local(2027, 11, 8, 23, 59)) to 2,
            // end before start never goes negative
            (local(2027, 3, 5) to local(2027, 3, 3)) to 0
        )
        for ((range, expected) in cases) {
            assertEquals("case=$range", expected, claimNights(PendingClaim(range.first, range.second, 1)))
        }
    }

    @Ignore("Suspected bug #13 in doc/testing-plan.md: claimNights divides as Long before rounding")
    @Test
    fun claimNights_springForwardDayStillCountsAsANight() {
        // Mar 13 00:00 -> Mar 15 00:00 is only 47 hours because of the 23-hour Mar 14
        val claim = PendingClaim(local(2027, 3, 13), local(2027, 3, 15, 23, 59), 1)
        assertEquals(2, claimNights(claim))
    }

    @Test
    fun formatClaimDates_showsBothDays() {
        val claim = PendingClaim(local(2027, 3, 3), local(2027, 3, 5, 23, 59), 2)
        assertEquals("Mar 3, 2027 to Mar 5, 2027", formatClaimDates(claim))
    }
}
