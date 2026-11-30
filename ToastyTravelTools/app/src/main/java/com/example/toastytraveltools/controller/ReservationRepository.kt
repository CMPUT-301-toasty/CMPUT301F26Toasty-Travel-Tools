/**
 * ReservationRepository.kt
 *
 * Purpose: Controller repository between views and Firebase "reservations" collection
 * A live list of reservations and creating new ones
 *
 * Outstanding issues:
 * - No error message for loading errors
 * - Add a failure callback for addReservation
 * - Remove snapshot listener
 */
package com.example.toastytraveltools.controller

import androidx.compose.runtime.mutableStateListOf
import com.example.toastytraveltools.model.Reservation
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.firestore.firestore
import com.google.firebase.firestore.FieldValue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.toastytraveltools.view.isMessageId


/**
 * Converts a Firestore date value into a Timestamp.
 *
 * @receiver a [Timestamp] (returned as is), a [Date], or a "yyyy-MM-dd" string (local midnight)
 * @return the value as a Timestamp, or Timestamp(0, 0) for null, any other type, or a string
 *   that can't be parsed. Note the string parse is lenient, so "2026-02-30" rolls over to March 2.
 */
internal fun Any?.asReservationTimestamp(): Timestamp {
    return when (this) {
        is Timestamp -> this

        is Date -> Timestamp(this)

        is String -> {
            try {
                val date = SimpleDateFormat(
                    "yyyy-MM-dd",
                    Locale.getDefault()
                ).parse(this)

                if (date != null) Timestamp(date)
                else Timestamp(0, 0)

            } catch (e: Exception) {
                Timestamp(0, 0)
            }
        }

        else -> Timestamp(0, 0)
    }
}


/**
 * A campsite's average rating after one reservation's score is removed.
 *
 * Uses the reservations at [campsiteName] other than [removedReservationId] (skipped in case the
 * live list hasn't caught up yet) that have a score.
 *
 * @return their average, or 0.0 if none are left (never NaN)
 */
internal fun ratingAfterRemoval(
    reservations: List<Reservation>,
    campsiteName: String,
    removedReservationId: String
): Double {
    val scores = reservations
        .filter { it.campsiteName == campsiteName && it.id != removedReservationId }
        .mapNotNull { it.reviewScore }
    return if (scores.isEmpty()) 0.0 else scores.average()
}

/**
 * Manages reservation data stored in the Firestore "reservations" collection
 *
 * Listens for changes in the collection and keeps it up to date
 *
 * @property reservations list of all reservations loaded
 */
class ReservationRepository {

    private val db = Firebase.firestore
    private val reservationsRef = db.collection("reservations")

    private val _reservations = mutableStateListOf<Reservation>()

    val reservations: List<Reservation>
        get() = _reservations

    init {
        reservationsRef.addSnapshotListener { snapshot, error ->

            if (error != null) {
                return@addSnapshotListener
            }

            _reservations.clear()

            snapshot?.documents?.forEach { document ->

                try {
                    val reservation = Reservation(
                        id = document.id,
                        campsiteName = document.getString("campsiteName") ?: "",
                        location = document.getString("location") ?: "",
                        entrant_id = document.getString("entrant_id")
                            ?: document.getString("entrantId")
                            ?: "",
                        startDate = document.get("startDate")
                            .asReservationTimestamp(),
                        endDate = document.get("endDate")
                            .asReservationTimestamp(),
                        guests = (document.get("guests") as? Number)?.toInt() ?: 0,
                        reviewScore = (document.get("reviewScore") as? Number)?.toInt(),
                        reviewMessage = document.getString("reviewMessage"),
                        status = document.getString("status") ?: document.getString("Status") ?: "active",
                        rulesAccepted = document.getBoolean("rulesAccepted") ?: false,
                        rulesAcceptedAt = document.getTimestamp("rulesAcceptedAt"),
                        acceptedRules = (document.get("acceptedRules") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                    )

                    _reservations.add(reservation)

                } catch (e: Exception) {
                    // Skip malformed reservation records.
                }
            }
        }
    }

    /**
     * Adds a new reservation to the Firestore
     *
     * A new document ID is created and stored in the reservation's id field
     *
     * @param reservation the reservation to add
     * @param onSaved called with new document ID after the save works, not called
     * if the save doesn't work
     */
    fun addReservation(
        reservation: Reservation,
        onSaved: (String) -> Unit
    ) {
        val documentRef = reservationsRef.document()

        val newReservation = reservation.copy(
            id = documentRef.id
        )

        documentRef.set(newReservation)
            .addOnSuccessListener {
                onSaved(documentRef.id)
            }
    }

    /**
     * Removes the rating (score) from a review and recalculates the campsite's average rating
     * from the other reservations ([ratingAfterRemoval]). The written review is kept.
     *
     * @param onDone called once the score is deleted (the rating update runs after, unawaited)
     * @param onError called if deleting the score fails
     */
    fun removeRating(
        reservation: Reservation,
        onDone: () -> Unit = {},
        onError: (Exception) -> Unit = {}
    ) {
        reservationsRef.document(reservation.id)
            .update("reviewScore", FieldValue.delete())
            .addOnSuccessListener {
                recalculateRating(reservation.campsiteName, removedReservationId = reservation.id)
                onDone()
            }
            .addOnFailureListener { onError(it) }
    }

    /**
     * Removes the written review: deletes its "messages" document (if [isMessageId] says it has
     * one) and clears the reservation's reviewMessage. The rating is kept.
     *
     * @param onDone called once reviewMessage is cleared
     * @param onError called if clearing reviewMessage fails
     */
    fun removeReview(
        reservation: Reservation,
        onDone: () -> Unit = {},
        onError: (Exception) -> Unit = {}
    ) {
        val saved = reservation.reviewMessage ?: ""
        if (isMessageId(saved)) {
            // deleting an id that doesn't exist (older text reviews) does nothing
            db.collection("messages").document(saved).delete()
        }
        reservationsRef.document(reservation.id)
            .update("reviewMessage", FieldValue.delete())
            .addOnSuccessListener { onDone() }
            .addOnFailureListener { onError(it) }
    }

    /**
     * Recalculates a campsite's average rating from the remaining scores
     * and saves it to every campsite document with that name.
     */
    private fun recalculateRating(campsiteName: String, removedReservationId: String) {
        val average = ratingAfterRemoval(_reservations, campsiteName, removedReservationId)

        db.collection("campsites")
            .whereEqualTo("name", campsiteName)
            .get()
            .addOnSuccessListener { snapshot ->
                snapshot.documents.forEach { it.reference.update("rating", average) }
            }
    }
}
