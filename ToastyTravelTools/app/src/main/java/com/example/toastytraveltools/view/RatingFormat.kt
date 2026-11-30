/*
RatingFormat.kt

Purpose: One place that decides how a campsite rating is shown, so a campsite with no reviews
reads "No reviews" instead of "NaN" or "0.0".
 */

package com.example.toastytraveltools.view

import java.util.Locale

const val NO_REVIEWS_LABEL = "No reviews"

/**
 * Average of the given review scores, or 0.0 when there are none. Matches the rule in
 * ReservationRepository.recalculateRating, so a campsite with no scores is never stored as NaN.
 */
fun averageRating(scores: List<Int>): Double = if (scores.isEmpty()) 0.0 else scores.average()

/**
 * How to show a campsite's rating.
 *
 * @param rating the stored average (may be NaN for campsites saved before the fix above)
 * @param reviewCount number of scored reviews when known (Details screen). When unknown
 *   (search results, admin list), a stored 0.0 is treated as "no reviews", because 0.0 is what
 *   the app stores when a campsite has no scores.
 */
fun ratingLabel(rating: Double, reviewCount: Int? = null): String {
    val noReviews = when {
        reviewCount != null -> reviewCount == 0
        else -> rating.isNaN() || rating <= 0.0
    }
    if (noReviews || rating.isNaN() || rating.isInfinite()) return NO_REVIEWS_LABEL
    return String.format(Locale.US, "%.1f", rating)
}

/** Rating line for list rows: "Rating: 3.5", or just "No reviews". */
fun ratingRowText(rating: Double): String =
    ratingLabel(rating).let { if (it == NO_REVIEWS_LABEL) it else "Rating: $it" }
