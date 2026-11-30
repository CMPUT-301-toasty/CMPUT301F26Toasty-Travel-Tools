package com.example.toastytraveltools

import com.example.toastytraveltools.view.NO_REVIEWS_LABEL
import com.example.toastytraveltools.view.averageRating
import com.example.toastytraveltools.view.ratingLabel
import com.example.toastytraveltools.view.ratingRowText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class RatingFormatTests {

    @Test
    fun noScores_averageIsZero_notNaN() {
        val avg = averageRating(emptyList())
        assertFalse(avg.isNaN())
        assertEquals(0.0, avg, 0.0)
        assertEquals(3.5, averageRating(listOf(2, 5)), 1e-9)
    }

    @Test
    fun nan_showsNoReviews() {
        assertEquals(NO_REVIEWS_LABEL, ratingLabel(Double.NaN))
        assertEquals(NO_REVIEWS_LABEL, ratingLabel(Double.NaN, reviewCount = 3))
    }

    @Test
    fun zeroReviewCount_showsNoReviews() {
        assertEquals(NO_REVIEWS_LABEL, ratingLabel(0.0, reviewCount = 0))
        assertEquals(NO_REVIEWS_LABEL, ratingLabel(4.0, reviewCount = 0))
    }

    @Test
    fun unknownCount_zeroStoredRating_showsNoReviews() {
        assertEquals(NO_REVIEWS_LABEL, ratingLabel(0.0))
    }

    @Test
    fun withReviews_showsOneDecimal() {
        assertEquals("3.5", ratingLabel(3.5))
        assertEquals("3.3", ratingLabel(10.0 / 3.0, reviewCount = 3))
        // a real all-zero average is still a rating when we know reviews exist
        assertEquals("0.0", ratingLabel(0.0, reviewCount = 2))
    }

    @Test
    fun rowText() {
        assertEquals("Rating: 3.5", ratingRowText(3.5))
        assertEquals("No reviews", ratingRowText(Double.NaN))
        assertEquals("No reviews", ratingRowText(0.0))
    }
}
