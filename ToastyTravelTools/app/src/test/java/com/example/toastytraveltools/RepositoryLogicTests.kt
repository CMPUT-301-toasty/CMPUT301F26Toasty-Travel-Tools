package com.example.toastytraveltools

import com.example.toastytraveltools.controller.asReservationTimestamp
import com.example.toastytraveltools.controller.isValidInvite
import com.example.toastytraveltools.controller.lotteryCampsiteFieldsWithout
import com.example.toastytraveltools.controller.mergeLotteryCampsiteIds
import com.example.toastytraveltools.controller.ratingAfterRemoval
import com.example.toastytraveltools.controller.sortMessagesOldestFirst
import com.example.toastytraveltools.controller.waitlistIsFull
import com.example.toastytraveltools.model.Lottery
import com.example.toastytraveltools.model.Message
import com.example.toastytraveltools.model.Reservation
import com.example.toastytraveltools.view.entrantListFields
import com.example.toastytraveltools.view.isOwnerBooking
import com.example.toastytraveltools.view.reservationsWithoutEntrant
import com.google.firebase.Timestamp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Ignore
import org.junit.Test
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

/** Decisions pulled out of the Firestore repositories and the admin/owner loaders. */
class RepositoryLogicTests {

    private lateinit var savedZone: TimeZone

    @Before
    fun pinZone() {
        savedZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("America/Edmonton"))
    }

    @After
    fun restoreZone() = TimeZone.setDefault(savedZone)

    // ---- ratingAfterRemoval ----

    private val reviews = listOf(
        Reservation(id = "r1", campsiteName = "Pine", reviewScore = 5),
        Reservation(id = "r2", campsiteName = "Pine", reviewScore = 2),
        Reservation(id = "r3", campsiteName = "Pine", reviewScore = null),
        Reservation(id = "r4", campsiteName = "Lake", reviewScore = 1)
    )

    @Test
    fun ratingAfterRemoval_averagesTheOtherScoresAtThatCampsite() {
        // r1 removed: only r2 is left at Pine (r3 has no score, r4 is another campsite)
        assertEquals(2.0, ratingAfterRemoval(reviews, "Pine", removedReservationId = "r1"), 1e-9)
        // removing an unscored review keeps both scores
        assertEquals(3.5, ratingAfterRemoval(reviews, "Pine", removedReservationId = "r3"), 1e-9)
    }

    @Test
    fun regression_ratingAfterRemoval_noScoresLeft_isZeroNotNaN() {
        // PR #157: an empty average used to be stored as NaN
        val only = listOf(Reservation(id = "r1", campsiteName = "Pine", reviewScore = 4))
        val rating = ratingAfterRemoval(only, "Pine", removedReservationId = "r1")
        assertFalse(rating.isNaN())
        assertEquals(0.0, rating, 0.0)
    }

    // ---- waitlist / invites / co-owner campsites ----

    @Test
    fun waitlistIsFull_atOrAboveTheCap() {
        val cases = listOf(
            Lottery(waitlist = List(100) { "e$it" }) to false,          // no cap
            Lottery(waitlist = listOf("a"), waitlistCapacity = 2) to false,
            Lottery(waitlist = listOf("a", "b"), waitlistCapacity = 2) to true,
            Lottery(waitlist = listOf("a", "a"), waitlistCapacity = 2) to false, // counted once
            Lottery(waitlist = emptyList(), waitlistCapacity = 0) to true
        )
        for ((lottery, expected) in cases) {
            assertEquals("case=${lottery.waitlist}/${lottery.waitlistCapacity}", expected, waitlistIsFull(lottery))
        }
    }

    @Test
    fun isValidInvite_needsTwoDifferentOwners() {
        val cases = listOf(
            ("me" to "you") to true,
            ("me" to "me") to false,
            ("" to "you") to false,
            ("me" to "  ") to false
        )
        for ((pair, expected) in cases) {
            assertEquals("case=$pair", expected, isValidInvite(pair.first, pair.second))
        }
    }

    @Test
    fun mergeCampsiteIds_removesThenAdds_keepingOrder() {
        val cases = listOf(
            Triple(listOf("a", "b", "c"), listOf("d"), listOf("b")) to listOf("a", "c", "d"),
            Triple(listOf("a", "b"), listOf("a", "c", "c"), emptyList<String>()) to listOf("a", "b", "c"),
            // in both lists: removing happens first, so it comes back at the end
            Triple(listOf("a", "b"), listOf("a"), listOf("a")) to listOf("b", "a"),
            Triple(listOf("a"), emptyList<String>(), listOf("a")) to emptyList()
        )
        for ((input, expected) in cases) {
            assertEquals("case=$input", expected, mergeLotteryCampsiteIds(input.first, input.second, input.third))
        }
    }

    // ---- messages ----

    @Test
    fun sortMessages_oldestFirst_unsentLastInOriginalOrder() {
        val pending1 = Message(id = "p1", timestamp = null)
        val newest = Message(id = "n", timestamp = Timestamp(300, 0))
        val oldest = Message(id = "o", timestamp = Timestamp(100, 0))
        val pending2 = Message(id = "p2", timestamp = null)
        val middle = Message(id = "m", timestamp = Timestamp(100, 5))
        assertEquals(
            listOf("o", "m", "n", "p1", "p2"),
            sortMessagesOldestFirst(listOf(pending1, newest, oldest, pending2, middle)).map { it.id }
        )
    }

    // ---- deleting a campsite from lotteries ----

    @Test
    fun campsiteFields_dropTheCampsiteFromEachPresentField() {
        assertEquals(
            mapOf("campsiteIds" to listOf("b")),
            lotteryCampsiteFieldsWithout("L1", mapOf("campsiteIds" to listOf("a", "b"), "other" to 1), "a")
        )
        assertEquals(
            mapOf("campsite_id" to emptyList<String>(), "campsiteIds" to emptyList<String>()),
            lotteryCampsiteFieldsWithout("L1", mapOf("campsite_id" to listOf("a"), "campsiteIds" to listOf("a")), "a")
        )
    }

    @Test
    fun campsiteFields_badLotteryDocumentsAreRefused() {
        val cases = listOf(
            mapOf("name" to "x") to "Lottery L1 has no campsite reference field.",
            mapOf("campsiteIds" to "a") to "Invalid campsite list in lottery L1.",
            mapOf("campsiteIds" to null) to "Invalid campsite list in lottery L1.",
            mapOf("campsiteIds" to listOf("a", 7)) to "Invalid campsite ID in lottery L1."
        )
        for ((fields, message) in cases) {
            try {
                lotteryCampsiteFieldsWithout("L1", fields, "a")
                fail("expected an error for $fields")
            } catch (e: IllegalStateException) {
                assertEquals("case=$fields", message, e.message)
            }
        }
    }

    // ---- removing an entrant ----

    @Test
    fun entrantListFields_findsEveryListTheEntrantIsOn() {
        val lottery = mapOf(
            "waitlist" to listOf("a", "u"),
            "winners" to listOf("b"),
            "notifiedWinners" to listOf("u"),
            "notifiedLosers" to "u" // not a list
        )
        assertEquals(listOf("waitlist", "notifiedWinners"), entrantListFields({ lottery[it] }, "u"))
        assertTrue(entrantListFields({ null }, "u").isEmpty())
    }

    @Test
    fun reservationsWithoutEntrant_matchesEitherIdKey() {
        val items = listOf(
            mapOf("entrantId" to "u"),
            mapOf("entrant_id" to "u"),
            mapOf("entrant_id" to "other"),
            "not a map"
        )
        assertEquals(listOf(mapOf("entrant_id" to "other"), "not a map"), reservationsWithoutEntrant(items, "u"))
    }

    // ---- owner bookings ----

    @Test
    fun isOwnerBooking_atOwnersCampsiteOrMadeByOwner() {
        val mine = setOf("Pine")
        data class Case(val campsite: String, val entrant: String, val deviceId: String, val expected: Boolean)
        val cases = listOf(
            Case("Pine", "guest", "dev", true),   // at my campsite
            Case("Lake", "owner", "dev", true),   // I made it, by owner id
            Case("Lake", "dev", "dev", true),     // I made it, by device id
            Case("Lake", "guest", "dev", false),  // someone else's booking elsewhere
            Case("Lake", "", "", false)           // a blank device id never matches
        )
        for (c in cases) {
            assertEquals("case=$c", c.expected, isOwnerBooking(c.campsite, c.entrant, mine, "owner", c.deviceId))
        }
    }

    // ---- Firestore date values ----

    private fun localMidnight(y: Int, m: Int, d: Int): Long =
        Calendar.getInstance().apply { clear(); set(y, m - 1, d) }.timeInMillis

    @Test
    fun asReservationTimestamp_readsEveryStoredFormat() {
        val t = Timestamp(1_800_000_000, 0)
        val cases = listOf<Pair<Any?, Timestamp>>(
            t to t,
            Date(1_800_000_000_000) to t,
            "2027-03-03" to Timestamp(Date(localMidnight(2027, 3, 3))),
            "garbage" to Timestamp(0, 0),
            null to Timestamp(0, 0),
            42L to Timestamp(0, 0)
        )
        for ((input, expected) in cases) {
            assertEquals("case=$input", expected, input.asReservationTimestamp())
        }
    }

    @Ignore("Suspected bug #7 in doc/testing-plan.md: the yyyy-MM-dd parse is lenient")
    @Test
    fun asReservationTimestamp_impossibleDayIsNotRolledOver() {
        assertEquals(Timestamp(0, 0), "2026-02-30".asReservationTimestamp())
    }
}
