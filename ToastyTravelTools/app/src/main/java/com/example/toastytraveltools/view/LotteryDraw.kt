/*
LotteryDraw.kt

Purpose: DrawLottery Picks numberOfWinners from the waitlist randomly. Changes status
to "drawn" so it isn't drawn again. Records data like winners, waitlist and
spotsRemaining, and reports success or error drawDueLotteries finds all the lotteries
that are ready to be drawn. Apply drawLottery to that lottery and report result
claimLotterySpot allows the winner of the lottery to book dates. Validation
check for valid user, winner and applicable booking dates. Creates reservation
and changes spotsRemaining listenForLotteryWins and listenForLotteryLosses checks
Firestore and sends notification per person, not counting those with no notifications on
declineLotterySpot lets a winner turn down their reservation, they are recorded in
declinedWinners and can no longer reserve for that lottery
loadLotteryCampsites finds every campsite in a lottery so the winner can pick one, and
loadBookedDates finds the dates already reserved at those campsites so the winner is only
shown dates that are still available

Issues:
 - winners of lottery cannot be notified if they have notifications off
 - booked dates are matched by campsite name, so two campsites with the same name share bookings
*/


package com.example.toastytraveltools.view

import android.content.Context
import com.example.toastytraveltools.model.Campsite
import com.example.toastytraveltools.model.Lottery
import com.example.toastytraveltools.model.Reservation
import com.example.toastytraveltools.model.UserProfile
import com.google.android.gms.tasks.Tasks
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Why [lottery] can't be drawn right now, or null if it can.
 *
 * @return "This lottery has already been drawn" if its status is "drawn",
 *   "Number of winners must be at least 1" if [Lottery.numberOfWinners] is 0 or less, else null.
 *   The already-drawn check wins when both apply.
 */
internal fun lotteryDrawProblem(lottery: Lottery): String? = when {
    lottery.status == "drawn" -> "This lottery has already been drawn"
    lottery.numberOfWinners <= 0 -> "Number of winners must be at least 1"
    else -> null
}

/**
 * Picks the winners of [lottery] at random.
 *
 * Entrants are the distinct ids on the waitlist, minus the lottery's owner (the owner can't win
 * their own lottery). Up to [Lottery.numberOfWinners] of them win; if fewer entered, all of them win.
 *
 * @param random source of randomness; pass a seeded [java.util.Random] for repeatable results
 * @return the winners' ids, no duplicates, never containing [Lottery.ownerId]
 */
internal fun pickLotteryWinners(lottery: Lottery, random: java.util.Random = SecureRandom()): List<String> =
    lottery.waitlist.distinct()
        .filter { it != lottery.ownerId }
        .shuffled(random)
        .take(lottery.numberOfWinners)

/**
 * Draws a lottery: picks the winners at random, takes them off the waitlist, sets the status
 * to "drawn" and resets the notified lists. Runs in one transaction so a lottery is drawn at most once.
 *
 * @param lotteryId Firestore id of the lottery
 * @param onSuccess called with the number of winners picked (can be 0 if nobody entered)
 * @param onError called if the lottery is missing, already drawn, has no winners to pick,
 *   or the transaction fails
 */
fun drawLottery(
    lotteryId: String,
    onSuccess: (Int) -> Unit,
    onError: (Exception) -> Unit
) {
    val db = FirebaseFirestore.getInstance()
    val lotteryRef = db.collection("lotteries").document(lotteryId)

    // all in one transaction so the lottery can only ever be drawn once
    db.runTransaction { tx ->
        val lottery = tx.get(lotteryRef).toObject(Lottery::class.java)
            ?.apply { id = lotteryRef.id }
            ?: error("Lottery not found")

        val problem = lotteryDrawProblem(lottery)
        check(problem == null) { problem!! }

        // pick the winners at random, the owner can't win their own lottery
        val winners = pickLotteryWinners(lottery)

        tx.update(
            lotteryRef,
            mapOf(
                "status" to "drawn",
                "winners" to winners,
                "notifiedWinners" to emptyList<String>(),
                "notifiedLosers" to emptyList<String>(),
                "waitlist" to lottery.waitlist.filter { it !in winners },
                "spotsRemaining" to winners.size.toLong(),
                "drawnAt" to Timestamp.now()
            )
        )
        winners.size
    }
        .addOnSuccessListener { count -> onSuccess(count) }
        .addOnFailureListener { onError(it) }
}

/**
 * True if [lottery] still needs drawing: not drawn yet and has at least one winner to pick.
 * The "registration has ended" part is done by the Firestore query in [drawDueLotteries].
 */
internal fun isDueForDraw(lottery: Lottery): Boolean =
    lottery.status != "drawn" && lottery.numberOfWinners > 0

/**
 * Draws every lottery whose registration period has ended and that hasn't been drawn yet.
 * Called when the app opens; [drawLottery] makes sure each lottery is only drawn once even if
 * two devices do this at the same time.
 *
 * @param onDrawn called once per lottery drawn, with its id and number of winners
 * @param onError called for the query failing or any single draw failing
 */
fun drawDueLotteries(
    onDrawn: (String, Int) -> Unit = { _, _ -> },
    onError: (Exception) -> Unit = {}
) {
    FirebaseFirestore.getInstance()
        .collection("lotteries")
        .whereLessThanOrEqualTo("registrationEnd", Timestamp.now())
        .get()
        .addOnSuccessListener { snapshot ->

            snapshot.documents.mapNotNull { document ->
                document.toObject(Lottery::class.java)
                    ?.apply { id = document.id }
            }
                .filter { isDueForDraw(it) }
                .forEach { lottery ->

                    drawLottery(
                        lotteryId = lottery.id,
                        onSuccess = { winners -> onDrawn(lottery.id, winners) },
                        onError = onError
                    )
                }
        }
        .addOnFailureListener { onError(it) }
}

/** One day in millis, used for the "start date in the past" grace period. */
private const val ONE_DAY_MILLIS = 24L * 60 * 60 * 1000

/**
 * Checks the parts of a claim that don't need Firestore.
 *
 * @param startMillis first day picked, epoch millis
 * @param endMillis last day picked, epoch millis
 * @param guests number of guests, must be at least 1
 * @param nowMillis the current time, epoch millis. A start up to 24 hours before now is
 *   still allowed, so "today" can be picked even though its start-of-day is in the past.
 * @return the error message, or null if the request is fine. Checked in order: end before start,
 *   start in the past, fewer than 1 guest.
 */
internal fun claimRequestProblem(startMillis: Long, endMillis: Long, guests: Int, nowMillis: Long): String? = when {
    endMillis < startMillis -> "End date must be on or after the start date"
    startMillis < nowMillis - ONE_DAY_MILLIS -> "Start date cannot be in the past"
    guests < 1 -> "There must be at least 1 guest"
    else -> null
}

/**
 * Checks whether [entrantId] may claim a spot in [lottery] at [campsite] for the given days.
 *
 * Checked in this order, returning the first message that applies:
 * not a winner; already claimed; declined earlier; cancelled earlier; start before the booking
 * window opens; end after it closes; more guests than the campsite allows; no spots left;
 * rules accepted don't match the campsite's current rules; dates overlap another winner's booking.
 *
 * @param startMillis start of the first day picked, epoch millis (local time)
 * @param endMillis end of the last day picked, epoch millis (local time)
 * @param acceptedRules the rules the entrant agreed to; compared to the campsite's after
 *   [cleanRules], so whitespace and blank rules don't matter. Ignored if the campsite has no rules.
 * @param bookedByOthers other winners' bookings at this campsite as (startOfDay, endOfDay) pairs
 * @return the error message, or null if the claim is allowed. A missing booking start or end
 *   date means that side of the window is open. An occupancy limit of 0 or less means no limit.
 */
internal fun lotteryClaimProblem(
    lottery: Lottery,
    entrantId: String,
    campsite: Campsite,
    startMillis: Long,
    endMillis: Long,
    guests: Int,
    acceptedRules: List<String>,
    bookedByOthers: List<Pair<Long, Long>>
): String? {
    val bookingStart = lottery.bookingStartDate?.toDate()?.time?.let { startOfDay(it) }
    val bookingEnd = lottery.bookingEndDate?.toDate()?.time?.let { endOfDay(it) }
    val campsiteRules = cleanRules(campsite.rules)
    return when {
        entrantId !in lottery.winners -> "Only lottery winners can claim a spot"
        // one reservation per winner
        lottery.reservations.any { it.entrant_id == entrantId } -> "You have already claimed your spot"
        // winners who declined can't change their mind later
        entrantId in lottery.declinedWinners ->
            "You declined this reservation, so you can no longer reserve for this lottery"
        // a cancelled reservation still uses up the win
        entrantId in lottery.cancelledWinners ->
            "Your reservation for this lottery was cancelled, so you can no longer reserve for it"
        // dates have to be inside the booking window (compared by day)
        bookingStart != null && startMillis < bookingStart -> "Your start date is before the booking dates open"
        bookingEnd != null && endMillis > bookingEnd -> "Your end date is after the booking dates close"
        campsite.occupancyLimit > 0 && guests > campsite.occupancyLimit ->
            "This campsite allows a maximum of ${campsite.occupancyLimit} guests"
        lottery.spotsRemaining <= 0 -> "All spots have been claimed by other winners"
        // if the owner changed the rules after the entrant opened the dialog they need to read them again
        campsiteRules.isNotEmpty() && cleanRules(acceptedRules) != campsiteRules ->
            "The campsite's rules have changed, please read and agree to them again"
        // two winners can't book the same days at the same campsite
        overlapsBookedDates(startMillis, endMillis, bookedByOthers) ->
            "Some of those dates were just booked by another winner, please pick different dates"
        else -> null
    }
}

/**
 * Lets a lottery winner book their spot: picks one of the lottery's campsites and a date range.
 * Runs in a transaction that re-checks everything in [lotteryClaimProblem], then adds the
 * reservation to the lottery, takes one spot away and writes the reservation to "reservations"
 * with id "{lotteryId}_{entrantId}".
 *
 * @param startMillis start of the first day, epoch millis (local time)
 * @param endMillis end of the last day, epoch millis (local time)
 * @param acceptedRules the campsite rules the entrant agreed to in the dialog
 * @param onSuccess called with the saved reservation
 * @param onError called with the reason the claim was refused, or a Firestore error
 */
fun claimLotterySpot(
    lotteryId: String,
    entrantId: String,
    campsiteId: String,
    startMillis: Long,
    endMillis: Long,
    guests: Int,
    acceptedRules: List<String> = emptyList(),
    onSuccess: (Reservation) -> Unit,
    onError: (Exception) -> Unit
) {
    val requestProblem = claimRequestProblem(startMillis, endMillis, guests, System.currentTimeMillis())
    if (requestProblem != null) {
        onError(IllegalArgumentException(requestProblem))
        return
    }

    val db = FirebaseFirestore.getInstance()
    val lotteryRef = db.collection("lotteries").document(lotteryId)

    db.runTransaction { tx ->

        // reads first, writes after
        val lottery = tx.get(lotteryRef).toObject(Lottery::class.java)
            ?.apply { id = lotteryRef.id }
            ?: error("Lottery not found")

        // the winner picks one of the lottery's campsites, it has to be one of them
        check(campsiteId in lottery.campsiteIds) { "That campsite is not part of this lottery" }
        val campsiteDoc = tx.get(db.collection("campsites").document(campsiteId))
        check(campsiteDoc.exists()) { "Campsite not found" }
        val campsite = campsiteDoc.toCampsiteSafely()

        val entrant = tx.get(db.collection("entrants").document(entrantId))
            .toObject(UserProfile::class.java)

        // the reservations other winners already made, read from the "reservations" collection
        // so a reservation that was cancelled doesn't block those dates anymore
        val otherReservations = lottery.reservations
            .filter { it.entrant_id != entrantId }
            .mapNotNull { r ->
                tx.get(db.collection("reservations").document(r.id))
                    .toObject(Reservation::class.java)
            }

        // two winners can't book the same days at the same campsite
        val bookedByOthers = otherReservations
            .filter { r -> r.campsiteName == campsite.name }
            .map { r ->
                Pair(startOfDay(r.startDate.toDate().time), endOfDay(r.endDate.toDate().time))
            }
        val problem = lotteryClaimProblem(
            lottery, entrantId, campsite, startMillis, endMillis, guests, acceptedRules, bookedByOthers
        )
        check(problem == null) { problem!! }

        val campsiteRules = cleanRules(campsite.rules)
        val rulesAcceptedAt = if (campsiteRules.isEmpty()) null else Timestamp.now()

        val reservation = Reservation(
            id = "${lotteryId}_$entrantId",
            campsiteName = campsite.name,
            location = campsite.location,
            entrantName = entrant?.name ?: "",
            entrant_id = entrantId,
            startDate = Timestamp(Date(startMillis)),
            endDate = Timestamp(Date(endMillis)),
            guests = guests,
            rulesAccepted = campsiteRules.isNotEmpty(),
            rulesAcceptedAt = rulesAcceptedAt,
            acceptedRules = campsiteRules
        )

        tx.update(
            lotteryRef,
            mapOf(
                "spotsRemaining" to (lottery.spotsRemaining - 1).toLong(),
                "reservations" to FieldValue.arrayUnion(reservation)
            )
        )

        // the reservations screen reads from the "reservations" collection
        tx.set(
            db.collection("reservations").document(reservation.id),
            mapOf(
                "lotteryId" to lotteryId,
                "campsiteName" to reservation.campsiteName,
                "location" to reservation.location,
                "entrantName" to reservation.entrantName,
                "entrantId" to entrantId,
                "entrant_id" to entrantId,
                "startDate" to reservation.startDate,
                "endDate" to reservation.endDate,
                "guests" to guests.toLong(),
                "rulesAccepted" to reservation.rulesAccepted,
                "rulesAcceptedAt" to reservation.rulesAcceptedAt,
                "acceptedRules" to reservation.acceptedRules
            )
        )
        reservation
    }
        .addOnSuccessListener { reservation -> onSuccess(reservation) }
        .addOnFailureListener { onError(it) }
}

// finds the names of the lottery's campsites, joined with commas, empty if none can be found
private fun withCampsiteName(lottery: Lottery, onResult: (String) -> Unit) {
    loadLotteryCampsites(
        lottery = lottery,
        onResult = { campsites -> onResult(campsites.joinToString(", ") { it.name }) },
        onError = { onResult("") }
    )
}

/**
 * Loads one campsite's name.
 *
 * @param onResult called with the name, or "" if the campsite doesn't exist or the read fails
 */
fun loadCampsiteName(
    campsiteId: String,
    onResult: (String) -> Unit
) {
    FirebaseFirestore.getInstance()
        .collection("campsites")
        .document(campsiteId)
        .get()
        .addOnSuccessListener { doc ->
            onResult(doc.toObject(Campsite::class.java)?.name ?: "")
        }
        .addOnFailureListener { onResult("") }
}

/**
 * True if [entrantId] can still book a spot in [lottery]: spots are left, and they haven't
 * already booked, declined, or had a booking cancelled. Doesn't check that they won;
 * [loadClaimableLotteries] only asks for lotteries they won.
 */
internal fun isClaimableBy(lottery: Lottery, entrantId: String): Boolean =
    lottery.spotsRemaining > 0 &&
        lottery.reservations.none { it.entrant_id == entrantId } &&
        entrantId !in lottery.declinedWinners &&
        entrantId !in lottery.cancelledWinners

/**
 * Loads the lotteries [entrantId] has won and can still book (see [isClaimableBy]).
 *
 * @param onResult called with the lotteries, empty if there are none
 * @param onError called if the query fails
 */
fun loadClaimableLotteries(
    entrantId: String,
    onResult: (List<Lottery>) -> Unit,
    onError: (Exception) -> Unit
) {
    FirebaseFirestore.getInstance()
        .collection("lotteries")
        .whereArrayContains("winners", entrantId)
        .get()
        .addOnSuccessListener { snapshot ->
            onResult(
                snapshot.documents.mapNotNull { document ->
                    document.toObject(Lottery::class.java)
                        ?.apply { id = document.id }
                }.filter { lottery -> isClaimableBy(lottery, entrantId) }
            )
        }
        .addOnFailureListener { onError(it) }
}

/**
 * Why [entrantId] can't decline a spot in [lottery], or null if they can.
 *
 * @return in order: not a winner; already booked (they must cancel instead); already declined;
 *   booking already cancelled. Null if none apply.
 */
internal fun lotteryDeclineProblem(lottery: Lottery, entrantId: String): String? = when {
    entrantId !in lottery.winners -> "Only lottery winners can decline a reservation"
    lottery.reservations.any { it.entrant_id == entrantId } ->
        "You have already reserved your spot, cancel it from your reservations instead"
    entrantId in lottery.declinedWinners -> "You have already declined this reservation"
    entrantId in lottery.cancelledWinners -> "Your reservation for this lottery was already cancelled"
    else -> null
}

/**
 * A winner turns down their spot. They are added to declinedWinners, so they can never
 * reserve for this lottery again, and spotsRemaining goes down by one (never below 0).
 *
 * @param onSuccess called once the decline is saved
 * @param onError called with the reason from [lotteryDeclineProblem], or a Firestore error
 */
fun declineLotterySpot(
    lotteryId: String,
    entrantId: String,
    onSuccess: () -> Unit,
    onError: (Exception) -> Unit
) {
    val db = FirebaseFirestore.getInstance()
    val lotteryRef = db.collection("lotteries").document(lotteryId)

    db.runTransaction { tx ->
        val lottery = tx.get(lotteryRef).toObject(Lottery::class.java)
            ?: error("Lottery not found")

        val problem = lotteryDeclineProblem(lottery, entrantId)
        check(problem == null) { problem!! }

        tx.update(
            lotteryRef,
            mapOf(
                "declinedWinners" to FieldValue.arrayUnion(entrantId),
                // this winner's spot won't be used anymore
                "spotsRemaining" to maxOf(lottery.spotsRemaining - 1, 0).toLong()
            )
        )
        null
    }
        .addOnSuccessListener { onSuccess() }
        .addOnFailureListener { onError(it) }
}

/**
 * Turns a date saved in Firestore into epoch millis.
 *
 * @receiver a [Timestamp], a [Date], or an older "yyyy-MM-dd" string (parsed as local midnight)
 * @return the millis, or null for null, any other type, or a string that isn't a date
 */
internal fun Any?.toBookingMillis(): Long? {
    return when (this) {
        is Timestamp -> this.toDate().time
        is Date -> this.time
        is String -> {
            try {
                SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).parse(this)?.time
            } catch (e: Exception) {
                null
            }
        }
        else -> null
    }
}

/**
 * Loads every campsite in [lottery], so the winner can pick one.
 *
 * @param onResult called with the campsites that still exist, in the lottery's order;
 *   deleted campsites are skipped
 * @param onError called if any read fails
 */
fun loadLotteryCampsites(
    lottery: Lottery,
    onResult: (List<Campsite>) -> Unit,
    onError: (Exception) -> Unit
) {
    val db = FirebaseFirestore.getInstance()
    val reads = lottery.campsiteIds.distinct().map { id ->
        db.collection("campsites").document(id).get()
    }

    Tasks.whenAllSuccess<DocumentSnapshot>(reads)
        .addOnSuccessListener { docs ->
            // skip campsites that were deleted
            onResult(docs.filter { it.exists() }.map { it.toCampsiteSafely() })
        }
        .addOnFailureListener { onError(it) }
}

/**
 * Loads the dates already reserved at each of [campsites].
 *
 * Reservations are matched to a campsite by name (see Issues at the top of this file).
 * Reservations with a missing or unreadable start or end date are skipped.
 *
 * @param onResult called with campsite id -> booked ranges, each (start of the first day,
 *   end of the last day) in epoch millis. Campsites with no bookings have no entry. Called with
 *   an empty map straight away if no campsite has a name.
 * @param onError called if the query fails
 */
fun loadBookedDates(
    campsites: List<Campsite>,
    onResult: (Map<String, List<Pair<Long, Long>>>) -> Unit,
    onError: (Exception) -> Unit
) {
    val names = campsites.map { it.name }.filter { it.isNotBlank() }.distinct()
    if (names.isEmpty()) {
        onResult(emptyMap())
        return
    }

    FirebaseFirestore.getInstance()
        .collection("reservations")
        .whereIn("campsiteName", names)
        .get()
        .addOnSuccessListener { snapshot ->
            val booked = mutableMapOf<String, MutableList<Pair<Long, Long>>>()
            for (doc in snapshot.documents) {
                val start = (doc.get("startDate") ?: doc.get("StartDate")).toBookingMillis()
                val end = (doc.get("endDate") ?: doc.get("EndDate")).toBookingMillis()
                if (start == null || end == null) continue

                // reservations are linked to a campsite by its name
                val resCampsiteName = doc.getString("campsiteName") ?: ""
                val campsite = campsites.find { it.name == resCampsiteName } ?: continue

                booked.getOrPut(campsite.id) { mutableListOf() }
                    .add(Pair(startOfDay(start), endOfDay(end)))
            }
            onResult(booked)
        }
        .addOnFailureListener { onError(it) }
}

/**
 * True if any part of [start]..[end] lands on a booked range. Ranges are inclusive at both ends,
 * so touching a booked range's first or last millisecond counts as overlapping.
 *
 * @param start epoch millis
 * @param end epoch millis, expected to be >= [start]
 * @param booked (start, end) pairs in epoch millis
 * @return false for an empty [booked] list
 */
fun overlapsBookedDates(start: Long, end: Long, booked: List<Pair<Long, Long>>): Boolean {
    return booked.any { (bookedStart, bookedEnd) ->
        start <= bookedEnd && end >= bookedStart
    }
}

/**
 * True if at least one day in the lottery's booking window is today or later and not booked.
 *
 * @param booked booked (start, end) ranges in epoch millis, as from [loadBookedDates]
 * @param nowMillis the current time, epoch millis
 * @return true if the booking window has no end date (it never closes). A missing start date
 *   means the window starts today. False if the window ended before today.
 */
fun hasAvailableDates(
    lottery: Lottery,
    booked: List<Pair<Long, Long>>,
    nowMillis: Long = System.currentTimeMillis()
): Boolean {
    val today = startOfDay(nowMillis)
    val windowStart = lottery.bookingStartDate?.toDate()?.time?.let { startOfDay(it) } ?: today
    // no end date means the booking window never closes
    val windowEnd = lottery.bookingEndDate?.toDate()?.time?.let { endOfDay(it) } ?: return true

    val c = Calendar.getInstance()
    c.timeInMillis = maxOf(windowStart, today)
    while (c.timeInMillis <= windowEnd) {
        val dayStart = startOfDay(c.timeInMillis)
        if (!overlapsBookedDates(dayStart, endOfDay(dayStart), booked)) {
            return true
        }
        c.add(Calendar.DAY_OF_MONTH, 1)
    }
    return false
}

/** Midnight at the start of the local day containing [millis] (epoch millis, device time zone). */
fun startOfDay(millis: Long): Long {
    val c = Calendar.getInstance()
    c.timeInMillis = millis
    c.set(Calendar.HOUR_OF_DAY, 0)
    c.set(Calendar.MINUTE, 0)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}

/** The last millisecond (23:59:59.999) of the local day containing [millis] (epoch millis, device time zone). */
fun endOfDay(millis: Long): Long {
    val c = Calendar.getInstance()
    c.timeInMillis = millis
    c.set(Calendar.HOUR_OF_DAY, 23)
    c.set(Calendar.MINUTE, 59)
    c.set(Calendar.SECOND, 59)
    c.set(Calendar.MILLISECOND, 999)
    return c.timeInMillis
}

/** True if [entrantId] still needs a "you won" notification for [lottery]. */
internal fun needsWinNotice(lottery: Lottery, entrantId: String): Boolean =
    entrantId in lottery.winners && entrantId !in lottery.notifiedWinners

/**
 * True if [entrantId] still needs a "you did not win" notification for [lottery]: it has been
 * drawn, they aren't its owner, and they haven't been told yet. Being on the waitlist after the
 * draw (the query in [listenForLotteryLosses]) is what makes them a loser.
 */
internal fun needsLossNotice(lottery: Lottery, entrantId: String): Boolean =
    lottery.status == "drawn" && lottery.ownerId != entrantId && entrantId !in lottery.notifiedLosers

/**
 * Listens for lotteries [entrantId] has won and sends one notification per win.
 * The entrant is added to notifiedWinners in a transaction first, so a win is announced at most
 * once even across devices. Nothing is sent if the entrant turned notifications off.
 *
 * @return the listener; remove it when the entrant's session ends
 */
fun listenForLotteryWins(
    context: Context,
    entrantId: String
): ListenerRegistration {

    val db = FirebaseFirestore.getInstance()

    return db.collection("lotteries")
        .whereArrayContains("winners", entrantId)
        .addSnapshotListener { snapshot, error ->

            if (error != null) return@addSnapshotListener

            snapshot?.documents?.forEach { document ->


                val lottery = document.toObject(Lottery::class.java)
                    ?.apply { id = document.id }
                    ?: return@forEach

                if (!needsWinNotice(lottery, entrantId)) return@forEach

                val lotteryRef = db.collection("lotteries").document(lottery.id)

                // add this entrant to the notified list first so it is only ever sent once
                db.runTransaction { tx ->
                    val fresh = tx.get(lotteryRef).toObject(Lottery::class.java)

                    if (fresh == null || entrantId in fresh.notifiedWinners) {
                        false
                    } else {
                        tx.update(lotteryRef, "notifiedWinners", FieldValue.arrayUnion(entrantId))
                        true
                    }
                }.addOnSuccessListener { claimed ->
                    if (!claimed) return@addOnSuccessListener

                    // people who turned notifications off don't get one
                    db.collection("entrants").document(entrantId).get()
                        .addOnSuccessListener { profile ->
                            val user = profile.toObject(UserProfile::class.java)
                            val enabled = user?.notificationsEnabled ?: true

                            if (!enabled) return@addOnSuccessListener

                            withCampsiteName(lottery) { campsiteName ->
                                LotteryNotifier.send(
                                    context = context,
                                    l = lottery,
                                    win = true,
                                    campsiteName = campsiteName,
                                    recipientId = entrantId,
                                    recipientName = user?.name ?: "Unknown user"
                                )
                            }
                        }

                }
            }
        }
}


/**
 * Listens for drawn lotteries [entrantId] didn't win and sends one "you did not win" notification
 * per lottery (see [needsLossNotice]). Nothing is sent if the entrant turned notifications off.
 *
 * @return the listener; remove it when the entrant's session ends
 */
fun listenForLotteryLosses(
    context: Context,
    entrantId: String
): ListenerRegistration {

    val db = FirebaseFirestore.getInstance()

    // after the draw, everyone who didn't win is left on the waitlist
    return db.collection("lotteries")
        .whereArrayContains("waitlist", entrantId)
        .addSnapshotListener { snapshot, error ->

            if (error != null) return@addSnapshotListener

            snapshot?.documents
                ?.mapNotNull { document ->
                    document.toObject(Lottery::class.java)
                        ?.apply { id = document.id }
                }
                ?.filter { needsLossNotice(it, entrantId) }
                ?.forEach { lottery ->

                    val lotteryRef = db.collection("lotteries").document(lottery.id)

                    // add this entrant to the notified list first so it is only ever sent once
                    db.runTransaction { tx ->
                        val fresh = tx.get(lotteryRef).toObject(Lottery::class.java)

                        if (fresh == null || fresh.status != "drawn" ||
                            entrantId in fresh.notifiedLosers
                        ) {
                            false
                        } else {
                            tx.update(
                                lotteryRef,
                                "notifiedLosers",
                                FieldValue.arrayUnion(entrantId)
                            )
                            true
                        }
                    }.addOnSuccessListener { claimed ->
                        if (!claimed) return@addOnSuccessListener

                        // people who turned notifications off don't get one

                        db.collection("entrants").document(entrantId).get()
                            .addOnSuccessListener { profile ->
                                val user = profile.toObject(UserProfile::class.java)
                                val enabled = user?.notificationsEnabled ?: true

                                if (!enabled) return@addOnSuccessListener

                                withCampsiteName(lottery) { campsiteName ->
                                    LotteryNotifier.send(
                                        context = context,
                                        l = lottery,
                                        win = false,
                                        campsiteName = campsiteName,
                                        recipientId = entrantId,
                                        recipientName = user?.name ?: "Unknown user"
                                    )
                                }
                            }

                    }
                }
        }
}