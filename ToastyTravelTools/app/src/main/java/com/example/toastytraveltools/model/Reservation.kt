/*
 * Reservation.kt
 *
 * Purpose: Model class that handles booking of a campsite
 * that is within a range. Relates to Firestore
 * "reservations" collection
 *
 * Issues:
 * - References by campsite name instead of ID, so duplicates may break
 * - Should stick with @DocumentId for consistency with Campsite and Lottery
 * - No validation that endDate is after startDate, guests is positive
 * integer
 */

package com.example.toastytraveltools.model

import com.google.firebase.Timestamp

/**
 * Represents a reservation made by an entrant for a campsite.
 *
 * Reservation information is stored in Firestore and is used
 * by reservation and lottery features.
 *
 * @property id Unique reservation document ID.
 * @property campsiteName Name of the reserved campsite.
 * @property location Location of the campsite.
 * @property entrantName Name of the entrant who made the reservation.
 * @property entrant_id device ID of the entrant who made the reservation.
 * @property startDate Beginning date of the reservation.
 * @property endDate Ending date of the reservation.
 * @property guests Number of guests included in the reservation.
 * @property reviewScore Optional score submitted for the reservation.
 * @property reviewMessage Optional review: a "messages" document id, or the text itself for
 *   older reviews (see isMessageId).
 * @property status "active" (the default) or "canceled".
 * @property rulesAccepted whether the entrant agreed to the campsite's rules when confirming.
 * @property rulesAcceptedAt when the entrant agreed to the rules, null if there were none.
 * @property acceptedRules copy of the rules the entrant agreed to, kept even if the owner
 *   edits the campsite's rules later.
 */
data class Reservation (
    val id: String = "",
    val campsiteName: String = "",
    val location: String = "",
    val entrantName: String = "",
    val entrant_id: String = "",
    val startDate: Timestamp = Timestamp(0, 0),
    val endDate: Timestamp = Timestamp(0, 0),
    val guests: Int = 0,
    var reviewScore: Int? = null,
    var reviewMessage: String? = null,
    val status: String = "active",
    val rulesAccepted: Boolean = false,
    val rulesAcceptedAt: Timestamp? = null,
    val acceptedRules: List<String> = emptyList()
)