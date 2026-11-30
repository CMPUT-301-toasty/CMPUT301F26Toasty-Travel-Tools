package com.example.toastytraveltools

import com.example.toastytraveltools.model.Reservation
import com.example.toastytraveltools.view.campsiteAverageRating
import com.example.toastytraveltools.view.isMessageId
import com.example.toastytraveltools.view.reviewsFromOthers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** Which reviews a campsite shows, how its average is worked out, and how saved reviews are read. */
class ReviewTests {

    @Test
    fun average_ignoresReservationsWithoutAScore() {
        val reservations = listOf(
            Reservation(reviewScore = 5),
            Reservation(reviewScore = null, reviewMessage = "text only"),
            Reservation(reviewScore = 2)
        )
        assertEquals(3.5, campsiteAverageRating(reservations), 1e-9)
        // a real 0/5 score counts
        assertEquals(1.0, campsiteAverageRating(listOf(Reservation(reviewScore = 0), Reservation(reviewScore = 2))), 1e-9)
    }

    @Test
    fun regression_average_noScores_isZeroNotNaN() {
        // PR #157: updateScore divided 0 by 0 and stored NaN
        for (reservations in listOf(emptyList(), listOf(Reservation(reviewScore = null)))) {
            val average = campsiteAverageRating(reservations)
            assertFalse("case=$reservations", average.isNaN())
            assertEquals("case=$reservations", 0.0, average, 0.0)
        }
    }

    @Test
    fun reviewsFromOthers_skipsMineAndEmptyOnes() {
        val reservations = listOf(
            Reservation(id = "mine", entrant_id = "me", reviewScore = 5),
            Reservation(id = "scoreOnly", entrant_id = "a", reviewScore = 3),
            Reservation(id = "textOnly", entrant_id = "b", reviewMessage = "msg123"),
            Reservation(id = "blankText", entrant_id = "c", reviewMessage = "   "),
            Reservation(id = "nothing", entrant_id = "d")
        )
        assertEquals(listOf("scoreOnly", "textOnly"), reviewsFromOthers(reservations, "me").map { it.id })
    }

    @Test
    fun isMessageId_onlyNonBlankWithoutSlash() {
        val cases = listOf(
            "aB3dE5fG7hJ9kL1mN2pQ" to true,
            "Great" to true,              // can't tell from text without a "/"; callers fall back
            "" to false,
            "   " to false,
            "Loved it 10/10" to false     // a "/" would crash Firestore's document()
        )
        for ((saved, expected) in cases) {
            assertEquals("case='$saved'", expected, isMessageId(saved))
        }
    }
}
