package com.example.toastytraveltools

import com.example.toastytraveltools.view.firstBookingDay
import com.example.toastytraveltools.view.lotteryDayToPickerMillis
import com.example.toastytraveltools.view.pickerMillisToLotteryDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LotteryDatePickerTests {

    @Test
    fun days_roundTripThroughThePickersMillis() {
        // the date picker uses midnight UTC for each day
        assertEquals(1_796_083_200_000L, lotteryDayToPickerMillis("2026-12-01"))
        assertEquals("2026-12-01", pickerMillisToLotteryDay(1_796_083_200_000L))
        assertEquals("2027-02-28", pickerMillisToLotteryDay(lotteryDayToPickerMillis("2027-02-28")!!))
    }

    @Test
    fun badOrBlankDays_haveNoMillis() {
        assertNull(lotteryDayToPickerMillis(""))
        assertNull(lotteryDayToPickerMillis("2026-02-30"))
        assertNull(lotteryDayToPickerMillis("Dec 1, 2026"))
    }

    @Test
    fun booking_opensTheDayAfterRegistrationCloses() {
        assertEquals("2026-12-11", firstBookingDay("2026-12-10"))
        // across a month and a year
        assertEquals("2027-01-01", firstBookingDay("2026-12-31"))
        // no registration end picked yet: tomorrow
        assertEquals("2026-11-29", firstBookingDay("", today = "2026-11-28"))
    }
}
