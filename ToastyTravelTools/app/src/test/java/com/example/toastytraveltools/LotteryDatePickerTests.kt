package com.example.toastytraveltools

import com.example.toastytraveltools.view.firstBookingDay
import com.example.toastytraveltools.view.lotteryDayToPickerMillis
import com.example.toastytraveltools.view.pickerMillisToLotteryDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.After
import org.junit.Before
import java.util.Locale
import java.util.TimeZone

class LotteryDatePickerTests {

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

    @Test
    fun days_roundTripThroughThePickersMillis() {
        // the date picker uses midnight UTC for each day
        assertEquals(1_796_083_200_000L, lotteryDayToPickerMillis("2026-12-01"))
        assertEquals("2026-12-01", pickerMillisToLotteryDay(1_796_083_200_000L))
        assertEquals("2027-02-28", pickerMillisToLotteryDay(lotteryDayToPickerMillis("2027-02-28")!!))
    }

    @Test
    fun roundTrip_everyDaySurvivesBothWays() {
        // includes DST change days and a leap day, which would break a local-time conversion
        val days = listOf(
            "2026-01-01", "2026-12-31", "2027-02-28", "2028-02-29", "2027-03-13", "2027-03-14",
            "2027-03-15", "2027-11-06", "2027-11-07", "2027-11-08", "1970-01-01", "2000-02-29",
            "2035-06-30", "2026-11-30"
        )
        for (day in days) {
            val millis = lotteryDayToPickerMillis(day)!!
            assertEquals("midnight UTC, case=$day", 0L, millis % (24L * 60 * 60 * 1000))
            assertEquals("case=$day", day, pickerMillisToLotteryDay(millis))
        }
    }

    @Test
    fun anyTimeDuringTheUtcDay_isThatDay() {
        val midnight = lotteryDayToPickerMillis("2026-12-01")!!
        assertEquals("2026-12-01", pickerMillisToLotteryDay(midnight + 24L * 60 * 60 * 1000 - 1))
        assertEquals("2026-11-30", pickerMillisToLotteryDay(midnight - 1))
    }

    @Test
    fun badOrBlankDays_haveNoMillis() {
        val bad = listOf("", "   ", "2026-02-30", "2027-02-29", "2026-13-01", "Dec 1, 2026", "2026-1-1")
        for (day in bad) assertNull("case='$day'", lotteryDayToPickerMillis(day))
        assertEquals(lotteryDayToPickerMillis("2026-12-01"), lotteryDayToPickerMillis(" 2026-12-01 "))
    }

    @Test
    fun booking_opensTheDayAfterRegistrationCloses() {
        assertEquals("2026-12-11", firstBookingDay("2026-12-10"))
        // across a month and a year
        assertEquals("2027-01-01", firstBookingDay("2026-12-31"))
        // no registration end picked yet: tomorrow
        assertEquals("2026-11-29", firstBookingDay("", today = "2026-11-28"))
        // leap years
        assertEquals("2028-02-29", firstBookingDay("2028-02-28"))
        assertEquals("2027-03-01", firstBookingDay("2027-02-28"))
        // an invalid registration end also falls back to today
        assertEquals("2026-11-29", firstBookingDay("2026-02-30", today = "2026-11-28"))
    }
}
