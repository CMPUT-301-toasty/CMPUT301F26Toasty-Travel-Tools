package com.example.toastytraveltools

import com.example.toastytraveltools.model.Campsite
import com.example.toastytraveltools.model.Lottery
import com.example.toastytraveltools.view.lotteryResultText
import com.example.toastytraveltools.view.lotterySubtitle
import com.example.toastytraveltools.view.lotteryTitle
import com.example.toastytraveltools.view.registrationSummary
import com.google.firebase.Timestamp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Text shown for lotteries: list titles/subtitles, the registration line, and result notifications. */
class LotteryTextTests {

    private lateinit var savedZone: TimeZone
    private lateinit var savedLocale: Locale

    @Before
    fun pin() {
        savedZone = TimeZone.getDefault()
        savedLocale = Locale.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("America/Edmonton"))
        Locale.setDefault(Locale.US)
    }

    @After
    fun restore() {
        TimeZone.setDefault(savedZone)
        Locale.setDefault(savedLocale)
    }

    private fun ts(y: Int, m: Int, d: Int) =
        Timestamp(Date(Calendar.getInstance().apply { clear(); set(y, m - 1, d) }.timeInMillis))

    private val start = ts(2026, 12, 1)
    private val end = ts(2026, 12, 10)
    private val sites = listOf(Campsite(id = "1", name = "Pine"), Campsite(id = "2", name = "Lake"))

    @Test
    fun title_ownNameFirst_thenCampsites_thenFallback() {
        val cases = listOf(
            Lottery(lotteryName = "Summer draw", campsiteIds = listOf("1")) to "Summer draw",
            Lottery(lotteryName = "  ", campsiteIds = listOf("2", "1")) to "Lake, Pine",
            Lottery(campsiteIds = listOf("gone", "1")) to "Pine",
            Lottery(campsiteIds = listOf("gone")) to "Lottery"
        )
        for ((lottery, expected) in cases) {
            assertEquals("case=${lottery.lotteryName}/${lottery.campsiteIds}", expected, lotteryTitle(lottery, sites))
        }
    }

    @Test
    fun subtitle_statusFollowsRegistration_inclusiveEnds() {
        val lottery = Lottery(registrationStart = start, registrationEnd = end)
        val window = "Registration Dec 1 – Dec 10, 2026"
        val cases = listOf(
            Timestamp(start.seconds - 1, 0) to "Upcoming · $window",
            start to "Open · $window",
            end to "Open · $window",
            Timestamp(end.seconds + 1, 0) to "Closed · $window"
        )
        for ((now, expected) in cases) {
            assertEquals("case=$now", expected, lotterySubtitle(lottery, now))
        }
    }

    @Test
    fun subtitle_campsiteCountOnlyForSeveral_andNothingWithoutDates() {
        val now = ts(2026, 12, 5)
        assertEquals(
            "Open · Registration Dec 1 – Dec 10, 2026 · 2 campsites",
            lotterySubtitle(Lottery(registrationStart = start, registrationEnd = end, campsiteIds = listOf("1", "2")), now)
        )
        assertEquals("", lotterySubtitle(Lottery(registrationStart = start, campsiteIds = listOf("1")), now))
        assertEquals("3 campsites", lotterySubtitle(Lottery(campsiteIds = listOf("1", "2", "3")), now))
    }

    @Test
    fun registrationSummary_eachState() {
        val lottery = Lottery(registrationStart = start, registrationEnd = end)
        assertEquals("Registration not open yet · opens Dec 1, 2026", registrationSummary(lottery, ts(2026, 11, 30)))
        assertEquals("Registration open · closes Dec 10, 2026", registrationSummary(lottery, ts(2026, 12, 5)))
        assertEquals("Registration closed", registrationSummary(lottery, ts(2026, 12, 11)))
        assertEquals("Registration closed", registrationSummary(Lottery(), ts(2026, 12, 5)))
    }

    @Test
    fun resultText_winAndLoss_withPlaceFallbacks() {
        val named = Lottery(lotteryName = "Summer draw")
        val win = lotteryResultText(named, win = true, campsiteName = "Pine, Lake")
        assertEquals("Pine, Lake", win.place)
        assertEquals("Congratulations!", win.title)
        assertEquals("You have just won the lottery for Pine, Lake, book your reservation(s) on the app.", win.message)

        val loss = lotteryResultText(named, win = false, campsiteName = "")
        assertEquals("Lottery closed.", loss.title)
        assertEquals("Unfortunately, you did not win the lottery for Summer draw.", loss.message)

        assertEquals("the campsite", lotteryResultText(Lottery(), win = false, campsiteName = " ").place)
    }
}
