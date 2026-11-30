/*
ReservationScreen.kt

Purpose: This is the screen that shows the past and present reservations of the user. Users are
able to cancel any active reservations but a confirmation screen will popup to confirm cancellation.
Lottery winners can claim their spot here. If the lottery has more than one campsite they pick
one campsite first, then the dates, and are only shown dates that are still available.
Winners can also decline their spot if they changed their mind or none of the dates work.
After cancelling they are taken to the cancellation screen, and get a notification if turned on.

Issues:
 - make the active and past buttons more clear on which one is active
 */

package com.example.toastytraveltools.view

import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.toastytraveltools.view.components.MainTab
import com.example.toastytraveltools.view.components.ToastyMainBottomBar

import android.provider.Settings
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
// imports added for the reservation list
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.example.toastytraveltools.model.Reservation
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Locale
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.KeyboardType
import com.example.toastytraveltools.model.Lottery
import com.example.toastytraveltools.model.Campsite
import java.util.Calendar
import java.util.TimeZone
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import java.util.Date
import com.example.toastytraveltools.view.components.ToastyButton
import com.example.toastytraveltools.view.components.ToastyOutlinedButton
import com.example.toastytraveltools.view.components.ToastyTextButton
import com.example.toastytraveltools.view.theme.component
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected

/**
 * Loads every reservation whose "entrant_id" is [entrantId].
 *
 * @param onResult called with the reservations; each gets its document id, and a missing
 *   status (either "status" or legacy "Status") becomes "active"
 * @param onError called if the query fails
 */
fun loadReservations(
    entrantId: String,
    onResult: (List<Reservation>) -> Unit,
    onError: (Exception) -> Unit
) {
    FirebaseFirestore.getInstance()
        .collection("reservations")
        .whereEqualTo("entrant_id", entrantId)
        .get()
        .addOnSuccessListener { snapshot ->
            val reservations = snapshot.documents.mapNotNull { doc ->
                val status = doc.getString("status") ?: doc.getString("Status") ?: "active"
                doc.toObject(Reservation::class.java)?.copy(id = doc.id, status = status)
            }
            Log.d("ReservationDebug", "found ${reservations.size} reservations for entrant_id=$entrantId")
            onResult(reservations)
        }
        .addOnFailureListener { onError(it) }
}

/**
 * Cancels a reservation: sets its status to [cancelledStatus]. If it came from a lottery it is
 * also removed from that lottery's reservations and the entrant is added to cancelledWinners, so
 * the win is used up. Runs in one transaction.
 *
 * @param onDone called after the transaction commits
 * @param onError called if it fails (e.g. the reservation doesn't exist)
 */
fun cancelReservation(
    reservationId: String,
    cancelledStatus: String = "canceled",
    onDone: () -> Unit,
    onError: (Exception) -> Unit
) {
    val db = FirebaseFirestore.getInstance()
    val reservationRef = db.collection("reservations").document(reservationId)

    db.runTransaction { tx ->
        // reads first, writes after
        val reservationDoc = tx.get(reservationRef)
        val lotteryId = reservationDoc.getString("lotteryId") ?: ""
        val entrantId = reservationDoc.getString("entrantId")
            ?: reservationDoc.getString("entrant_id")
            ?: ""

        val lotteryRef = if (lotteryId.isNotBlank()) db.collection("lotteries").document(lotteryId) else null
        val lottery = lotteryRef?.let { tx.get(it).toObject(Lottery::class.java) }

        if (lotteryRef != null && lottery != null) {
            val updates = mutableMapOf<String, Any>(
                "reservations" to lottery.reservations.filter { it.id != reservationId }
            )
            if (entrantId.isNotBlank()) {
                updates["cancelledWinners"] = FieldValue.arrayUnion(entrantId)
            }
            tx.update(lotteryRef, updates)
        }

        tx.update(reservationRef, "status", cancelledStatus)
        null
    }
        .addOnSuccessListener { onDone() }
        .addOnFailureListener { onError(it) }
}

/**
 * Entrant "Reservations" tab: "Active" and "Past" reservations, each active one with
 * "Message owner" and "Cancel Reservation" (asks to confirm). If the entrant won a lottery they
 * can still book, a "Claim your spot..." button sits above the bottom bar (disabled while the
 * booked dates load). Booking a won spot goes through
 * [ChooseCampsiteDialog] → [ClaimSpotDialog] → [CampsiteRulesDialog] (only if the campsite has
 * rules) → [ReservationRecapDialog].
 *
 * @param onClaimed called with the reservation once a lottery spot is booked
 * @param onCancelled called with the reservation once it is cancelled
 */
@Composable
fun ReservationScreen (
    onNavigateBack: () -> Unit = {},
    onSearchClick: () -> Unit = {},
    onReservationClick: () -> Unit = {},
    onProfileClick: (String) -> Unit = {},
    onClaimed: (Reservation) -> Unit = {},
    onCancelled: (Reservation) -> Unit = {},
    onMessageClick: (String) -> Unit = {}
) {
    var active_clicked by remember { mutableStateOf(true) }

    // the id of this device, the same way the details screen gets it
    val context = LocalContext.current
    val deviceId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: ""
    var reservations by remember { mutableStateOf(listOf<Reservation>()) }
    var selected by remember { mutableStateOf<Reservation?>(null) }

    var claimable by remember { mutableStateOf(listOf<Lottery>()) }
    var showClaimDialog by remember { mutableStateOf(false) }
    var claiming by remember { mutableStateOf(false) }
    var claimMessage by remember { mutableStateOf<String?>(null) }

    // every campsite in the lottery the user won, and the one they picked
    var lotteryCampsites by remember { mutableStateOf(listOf<Campsite>()) }
    var chosenCampsite by remember { mutableStateOf<Campsite?>(null) }
    // dates and guests picked in the date step, null while still picking
    var pendingClaim by remember { mutableStateOf<PendingClaim?>(null) }
    // the last picks, so going back to the date step keeps them
    var lastClaim by remember { mutableStateOf<PendingClaim?>(null) }
    // height of the calendar step, so the rules and recap steps are the same size
    var stepHeight by remember { mutableStateOf<Dp?>(null) }
    // whether the entrant accepted the campsite rules in the rules step
    var rulesAccepted by remember { mutableStateOf(false) }

    // dates already reserved at each campsite, the key is the campsite id
    var bookedDates by remember { mutableStateOf(mapOf<String, List<Pair<Long, Long>>>()) }
    var datesLoaded by remember { mutableStateOf(false) }
    var datesError by remember { mutableStateOf<String?>(null) }

    // declining the reservation
    var showDeclineConfirm by remember { mutableStateOf(false) }
    // the exact lottery being declined, saved when the decline button is pressed
    var lotteryToDecline by remember { mutableStateOf<Lottery?>(null) }
    var declinePlaceName by remember { mutableStateOf("") }
    var declining by remember { mutableStateOf(false) }
    var declineError by remember { mutableStateOf<String?>(null) }
    var declinedMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(deviceId) {
        Log.d("ReservationDebug", "this device's id: $deviceId")
        loadReservations(
            entrantId = deviceId,
            onResult = { reservations = it },
            onError = { reservations = listOf() }
        )
    }
    LaunchedEffect(deviceId) {
        loadClaimableLotteries(
            entrantId = deviceId,
            onResult = { claimable = it },
            onError = { claimable = listOf() }
        )
    }
    LaunchedEffect(claimable) {
        // claimable only has lotteries this user won, so only winners load the campsites and dates
        val wonLottery = claimable.firstOrNull()
        if (wonLottery != null) {
            datesLoaded = false
            datesError = null
            loadLotteryCampsites(
                lottery = wonLottery,
                onResult = { campsites ->
                    lotteryCampsites = campsites
                    loadBookedDates(
                        campsites = campsites,
                        onResult = {
                            bookedDates = it
                            datesLoaded = true
                        },
                        onError = {
                            datesError = "Could not load the available dates, please try again later"
                            datesLoaded = true
                        }
                    )
                },
                onError = {
                    datesError = "Could not load the campsites, please try again later"
                    datesLoaded = true
                }
            )
        }
    }

    val lotteryToClaim = claimable.firstOrNull()
    val pickedCampsite = chosenCampsite

    // opens the "are you sure" dialog for this lottery
    fun askToDecline(lottery: Lottery) {
        lotteryToDecline = lottery
        declinePlaceName = if (lotteryCampsites.size == 1) lotteryCampsites.first().name else "this lottery"
        declineError = null
        showClaimDialog = false
        chosenCampsite = null
        showDeclineConfirm = true
    }

    if (showClaimDialog && lotteryToClaim != null && datesError != null) {
        AlertDialog(
            onDismissRequest = { showClaimDialog = false },
            title = { Text("Something went wrong") },
            text = { Text(datesError ?: "") },
            confirmButton = {
                ToastyTextButton(onClick = { showClaimDialog = false }) {
                    Text("Close")
                }
            }
        )
    } else if (showClaimDialog && lotteryToClaim != null &&
        lotteryCampsites.none { hasAvailableDates(lotteryToClaim, bookedDates[it.id] ?: listOf()) }
    ) {
        // every date at every campsite is already booked or has passed
        AlertDialog(
            onDismissRequest = { showClaimDialog = false },
            title = { Text("No dates available") },
            text = {
                Text(
                    "Sorry, there are no available dates left at " +
                            (if (lotteryCampsites.size == 1) lotteryCampsites.first().name else "any of the campsites in this lottery") +
                            ". All of the dates have already been reserved or are no longer available."
                )
            },
            confirmButton = {
                ToastyTextButton(onClick = { showClaimDialog = false }) {
                    Text("Close")
                }
            },
            dismissButton = {
                // none of the dates work, so let them turn the reservation down here too
                ToastyTextButton(onClick = { askToDecline(lotteryToClaim) }) {
                    Text("Decline reservation", color = MaterialTheme.colorScheme.error)
                }
            }
        )
    } else if (showClaimDialog && lotteryToClaim != null && pickedCampsite == null) {
        // first step: pick which campsite to reserve
        ChooseCampsiteDialog(
            lottery = lotteryToClaim,
            campsites = lotteryCampsites,
            bookedDates = bookedDates,
            onDismiss = { showClaimDialog = false },
            onChoose = {
                chosenCampsite = it
                claimMessage = null
            },
            onDecline = { askToDecline(lotteryToClaim) }
        )
    } else if (showClaimDialog && lotteryToClaim != null && pickedCampsite != null && pendingClaim == null) {
        // second step: pick the dates at that campsite
        ClaimSpotDialog(
            lottery = lotteryToClaim,
            campsiteName = pickedCampsite.name,
            bookedDates = bookedDates[pickedCampsite.id] ?: listOf(),
            initial = lastClaim,
            onDismiss = {
                claimMessage = null
                lastClaim = null
                // go back to the campsite list
                chosenCampsite = null
            },
            onNext = { claim, height ->
                stepHeight = height
                claimMessage = null
                rulesAccepted = false
                lastClaim = claim
                pendingClaim = claim
            }
        )
    } else if (showClaimDialog && lotteryToClaim != null && pickedCampsite != null &&
        pendingClaim != null && !canConfirmReservation(pickedCampsite.rules, rulesAccepted)
    ) {
        // third step: the campsite's rules, they have to accept them to continue
        CampsiteRulesDialog(
            campsiteName = pickedCampsite.name,
            rules = pickedCampsite.rules,
            height = stepHeight,
            onAccept = {
                claimMessage = null
                rulesAccepted = true
            },
            onBack = {
                // back to the dates, which keep what was picked
                claimMessage = null
                pendingClaim = null
            }
        )
    } else if (showClaimDialog && lotteryToClaim != null && pickedCampsite != null && pendingClaim != null) {
        // last step: a recap of the reservation, confirming makes the reservation
        val claim = pendingClaim!!
        val hasRules = cleanRules(pickedCampsite.rules).isNotEmpty()
        ReservationRecapDialog(
            campsite = pickedCampsite,
            claim = claim,
            rulesAccepted = hasRules && rulesAccepted,
            height = stepHeight,
            claiming = claiming,
            error = claimMessage,
            onBack = {
                if (!claiming) {
                    claimMessage = null
                    // back to the rules, or the dates if there are no rules
                    if (hasRules) rulesAccepted = false else pendingClaim = null
                }
            },
            onConfirm = {
                claiming = true
                claimMessage = null
                claimLotterySpot(
                    lotteryId = lotteryToClaim.id,
                    entrantId = deviceId,
                    campsiteId = pickedCampsite.id,
                    startMillis = claim.startMillis,
                    endMillis = claim.endMillis,
                    guests = claim.guests,
                    acceptedRules = if (rulesAccepted) cleanRules(pickedCampsite.rules) else emptyList(),
                    onSuccess = { reservation ->
                        claiming = false
                        showClaimDialog = false
                        chosenCampsite = null
                        pendingClaim = null
                        lastClaim = null
                        rulesAccepted = false
                        // the lottery win has been used, so the claim button goes away
                        claimable = claimable.filter { it.id != lotteryToClaim.id }

                        ReservationNotifier.send(context, reservation)
                        onClaimed(reservation)
                    },
                    onError = {
                        claiming = false
                        claimMessage = it.localizedMessage ?: "Could not claim your spot"
                    }
                )
            }
        )
    }

    // ask before declining, it can't be undone
    val declining_lottery = lotteryToDecline
    if (showDeclineConfirm && declining_lottery != null) {
        val placeName = declinePlaceName
        AlertDialog(
            onDismissRequest = {
                if (!declining) {
                    showDeclineConfirm = false
                    lotteryToDecline = null
                }
            },
            title = { Text("Decline reservation?") },
            text = {
                Column {
                    Text(
                        "Are you sure you want to decline your spot at $placeName? " +
                                "You will not be able to reserve for this lottery again. This can't be undone."
                    )
                    declineError?.let {
                        Text(
                            text = it,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            },
            confirmButton = {
                ToastyTextButton(
                    enabled = !declining,
                    onClick = {
                        declining = true
                        declineError = null
                        declineLotterySpot(
                            lotteryId = declining_lottery.id,
                            entrantId = deviceId,
                            onSuccess = {
                                declining = false
                                showDeclineConfirm = false
                                lotteryToDecline = null
                                // only remove the lottery that was declined, other wins stay
                                claimable = claimable.filter { it.id != declining_lottery.id }
                                declinedMessage = "You have declined your spot at $placeName. " +
                                        "You can no longer reserve for this lottery."
                            },
                            onError = {
                                declining = false
                                declineError = it.localizedMessage ?: "Could not decline the reservation"
                            }
                        )
                    }
                ) {
                    Text(
                        if (declining) "Declining..." else "Yes, decline",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                ToastyTextButton(
                    enabled = !declining,
                    onClick = {
                        showDeclineConfirm = false
                        lotteryToDecline = null
                    }
                ) {
                    Text("Keep my spot")
                }
            }
        )
    }

    // let them know the decline went through
    val declinedText = declinedMessage
    if (declinedText != null) {
        AlertDialog(
            onDismissRequest = { declinedMessage = null },
            title = { Text("Reservation declined") },
            text = { Text(declinedText) },
            confirmButton = {
                ToastyTextButton(onClick = { declinedMessage = null }) {
                    Text("OK")
                }
            }
        )
    }

    val now = Timestamp.now()
    val shown = reservations
        .filter {
            if (active_clicked) {
                it.status == "active" && it.endDate > now
            } else {
                it.status != "active" || it.endDate <= now
            }
        }
        .sortedBy { it.startDate }
    val fmt = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())

    val toCancel = selected

    if (toCancel != null) {
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text("Cancel reservation?") },
            text = {
                Text(
                    "Are you sure you want to cancel your stay at ${toCancel.campsiteName} from " +
                            "${fmt.format(toCancel.startDate.toDate())} to " +
                            "${fmt.format(toCancel.endDate.toDate())}? This can't be undone."
                )
            },
            confirmButton = {
                ToastyTextButton(
                    onClick = {
                        cancelReservation(
                            reservationId = toCancel.id,
                            cancelledStatus = "canceled",
                            onDone = {
                                reservations = reservations.map {
                                    if (it.id == toCancel.id) it.copy(status = "canceled") else it
                                }
                                selected = null
                                // send a notification if they are turned on, then show the cancellation screen
                                NotificationPreferences.ifEnabled(deviceId) {
                                    ReservationNotifier.sendCancelled(context, toCancel)
                                }
                                onCancelled(toCancel)
                            },
                            onError = { selected = null }
                        )
                    }
                ) {
                    Text("Yes, cancel")
                }
            },
            dismissButton = {
                ToastyTextButton(onClick = { selected = null }) {
                    Text("Keep it")
                }
            }
        )
    }


    Scaffold(
        topBar = {
            @OptIn(ExperimentalMaterial3Api::class)
            (TopAppBar(
                title = { Text("Reservations") }
            ))
        },
        bottomBar = {
            Column {
                if (claimable.isNotEmpty()) {
                    ToastyButton(
                        onClick = {
                            // always start on the campsite list, it has the decline button
                            chosenCampsite = null
                            showClaimDialog = true
                        },
                        // wait for the booked dates so taken days are never shown as open
                        enabled = datesLoaded,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            if (!datesLoaded) "Loading available dates..."
                            else if (lotteryCampsites.size == 1) "Claim your spot at ${lotteryCampsites.first().name}"
                            else "Claim your spot - choose from ${lotteryCampsites.size} campsites"
                        )
                    }
                }
                ToastyMainBottomBar(
                    selected = MainTab.Reservations,
                    onExploreClick = onSearchClick,
                    onReservationsClick = onReservationClick,
                    onProfileClick = { onProfileClick(deviceId) }
                )
            }
        }
    ) { innerPadding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            // Active and Past buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToastyButton(
                    onClick = { active_clicked = true },
                    modifier = Modifier.weight(1f).semantics { this.selected = active_clicked },
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (active_clicked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                        contentColor = if (active_clicked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) {
                    // a check mark and bold text mark the chosen tab without relying on colour
                    if (active_clicked) Text("✓ ", modifier = Modifier.clearAndSetSemantics {})
                    Text("Active", fontWeight = if (active_clicked) FontWeight.Bold else FontWeight.Normal)
                }

                ToastyButton(
                    onClick = { active_clicked = false },
                    modifier = Modifier.weight(1f).semantics { this.selected = !active_clicked },
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (!active_clicked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                        contentColor = if (!active_clicked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) {
                    // a check mark and bold text mark the chosen tab without relying on colour
                    if (!active_clicked) Text("✓ ", modifier = Modifier.clearAndSetSemantics {})
                    Text("Past", fontWeight = if (!active_clicked) FontWeight.Bold else FontWeight.Normal)
                }
            }

            // Reservation list
            if (shown.isEmpty()) {
                Text(
                    text = if (active_clicked) "No active reservations" else "No past reservations",
                    style = MaterialTheme.typography.bodyLarge
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(shown) { reservation ->
                        Card(
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = reservation.campsiteName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )

                                Text(
                                    text = "${fmt.format(reservation.startDate.toDate())} to ${
                                        fmt.format(
                                            reservation.endDate.toDate()
                                        )
                                    }",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                ToastyOutlinedButton(
                                    onClick = { onMessageClick(reservation.id) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp),
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text("Message owner")
                                }
                                if (active_clicked) {
                                    ToastyButton(
                                        onClick = { selected = reservation },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.error
                                        ),
                                        shape = MaterialTheme.shapes.small
                                    ) {
                                        Text("Cancel Reservation")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

}

/**
 * Lets a lottery winner pick one of the lottery's campsites. Each campsite shows its name,
 * location and max guests, and either "Choose dates" (calls [onChoose]) or "No dates available"
 * when [hasAvailableDates] is false for it. "Decline reservation" calls [onDecline] and "Cancel"
 * calls [onDismiss].
 *
 * @param bookedDates campsite id -> booked (start, end) millis ranges
 */
@Composable
fun ChooseCampsiteDialog(
    lottery: Lottery,
    campsites: List<Campsite>,
    bookedDates: Map<String, List<Pair<Long, Long>>>,
    onDismiss: () -> Unit,
    onChoose: (Campsite) -> Unit,
    onDecline: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose a campsite") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Text(
                        text = if (campsites.size == 1) "You won a lottery for this campsite. Choose your dates, or decline if you changed your mind."
                        else "You won a lottery with ${campsites.size} campsites. Pick the one you want to reserve, you can only reserve one.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                items(campsites) { campsite ->
                    val available = hasAvailableDates(lottery, bookedDates[campsite.id] ?: listOf())
                    Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = campsite.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (campsite.location.isNotBlank()) {
                                Text(text = campsite.location, style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(
                                text = "Max guests: ${campsite.occupancyLimit}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (available) {
                                ToastyButton(
                                    onClick = { onChoose(campsite) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp),
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text("Choose dates")
                                }
                            } else {
                                Text(
                                    text = "No dates available",
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            // changed their mind or none of the campsites work for them
            ToastyTextButton(onClick = onDecline) {
                Text("Decline reservation", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            ToastyTextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private fun localMillisToPickerDate(localMillis: Long): Long {
    val local = Calendar.getInstance()
    local.timeInMillis = localMillis
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    utc.clear()
    utc.set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
    return utc.timeInMillis
}

private fun pickerDateToLocal(utcMillis: Long, endOfDay: Boolean): Long {
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    utc.timeInMillis = utcMillis

    val local = Calendar.getInstance()
    local.clear()
    local.set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH))
    return if (endOfDay) endOfDay(local.timeInMillis) else startOfDay(local.timeInMillis)
}

/**
 * What the entrant picked in the date step, carried through the rules and recap steps.
 *
 * @property startMillis start of the first day, epoch millis (local time)
 * @property endMillis end of the last day, epoch millis (local time)
 */
data class PendingClaim(val startMillis: Long, val endMillis: Long, val guests: Int)

/** The picked days for the recap, e.g. "Mar 3, 2027 to Mar 5, 2027", in the device locale and time zone. */
fun formatClaimDates(claim: PendingClaim): String {
    val fmt = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
    return "${fmt.format(Date(claim.startMillis))} to ${fmt.format(Date(claim.endMillis))}"
}

/**
 * Number of nights between the picked days: calendar days from the first to the last, so a
 * single day is 0 nights and Mar 3 – Mar 5 is 2. Rounded so a 23 or 25 hour daylight-saving
 * day still counts as one. Never negative.
 */
fun claimNights(claim: PendingClaim): Int {
    val days = (startOfDay(claim.endMillis) - startOfDay(claim.startMillis)) / (24L * 60 * 60 * 1000)
    return maxOf(0, Math.round(days.toDouble()).toInt())
}

/** Height used for the rules and recap steps if the calendar hasn't been measured. */
private val DEFAULT_STEP_HEIGHT = 480.dp

/**
 * The dialog used by every step after the calendar. It's the same DatePickerDialog container
 * as the calendar step (same width, shape and button row) and [height] is the calendar's
 * content height, so all the steps are the same size.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClaimStepDialog(
    title: String,
    height: Dp?,
    onDismiss: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = confirmButton,
        dismissButton = dismissButton
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(height ?: DEFAULT_STEP_HEIGHT)
                .padding(horizontal = 24.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 24.dp, bottom = 16.dp)
            )
            content()
        }
    }
}

/**
 * Rules step: shows the campsite's rules with an "I agree" checkbox ([RulesAgreement]).
 * "Accept" (testTag "acceptRulesButton") is disabled until the box is ticked, unless the rules
 * are all blank. "Back" calls [onBack].
 *
 * @param height dialog content height, so this step matches the calendar step's size
 */
@Composable
fun CampsiteRulesDialog(
    campsiteName: String,
    rules: List<String>,
    height: Dp? = null,
    onAccept: () -> Unit,
    onBack: () -> Unit
) {
    var checked by remember { mutableStateOf(false) }
    ClaimStepDialog(
        title = "Rules at $campsiteName",
        height = height,
        onDismiss = onBack,
        confirmButton = {
            ToastyTextButton(
                enabled = canConfirmReservation(rules, checked),
                onClick = onAccept,
                modifier = Modifier.testTag("acceptRulesButton")
            ) {
                Text("Accept")
            }
        },
        dismissButton = {
            ToastyTextButton(onClick = onBack) { Text("Back") }
        }
    ) {
        Text(
            "Please read the campsite's rules and policies before continuing.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        // fills the rest of the dialog, the rule list scrolls if it's long
        RulesAgreement(
            rules = rules,
            accepted = checked,
            onAcceptedChange = { checked = it },
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * Recap step: campsite, location (if any), dates, nights (if more than 0), guests and
 * "Campsite rules: Accepted" (if [rulesAccepted]), plus [error] in red if set.
 * "Confirm" (testTag "confirmReservationButton") calls [onConfirm]; while [claiming] it reads
 * "Confirming..." and both buttons are disabled.
 */
@Composable
fun ReservationRecapDialog(
    campsite: Campsite,
    claim: PendingClaim,
    rulesAccepted: Boolean,
    height: Dp? = null,
    claiming: Boolean,
    error: String?,
    onBack: () -> Unit,
    onConfirm: () -> Unit
) {
    val nights = claimNights(claim)
    ClaimStepDialog(
        title = "Review your reservation",
        height = height,
        onDismiss = { if (!claiming) onBack() },
        confirmButton = {
            ToastyTextButton(
                enabled = !claiming,
                onClick = onConfirm,
                modifier = Modifier.testTag("confirmReservationButton")
            ) {
                Text(if (claiming) "Confirming..." else "Confirm")
            }
        },
        dismissButton = {
            ToastyTextButton(enabled = !claiming, onClick = onBack) { Text("Back") }
        }
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RecapRow("Campsite", campsite.name)
            if (campsite.location.isNotBlank()) RecapRow("Location", campsite.location)
            RecapRow("Dates", formatClaimDates(claim))
            if (nights > 0) RecapRow("Nights", nights.toString())
            RecapRow("Guests", claim.guests.toString())
            if (rulesAccepted) RecapRow("Campsite rules", "Accepted")
            error?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun RecapRow(label: String, value: String) {
    Column {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

/**
 * Date step: a calendar where only days inside the booking window, today or later and not in
 * [bookedDates] can be picked, plus a guests field (defaults to 1).
 *
 * "Next" (testTag "claimNextButton") shows "Pick your start and end dates" with no dates,
 * "Enter the number of guests" for a guest count below 1 or not a number, and
 * "Your dates include days that are already booked" if the range spans a booked day.
 * Otherwise it calls [onNext] with the claim (local start of first day, end of last day) and
 * the measured content height. A single picked day counts as both start and end.
 *
 * @param initial what was picked before, when coming back from a later step
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClaimSpotDialog(
    lottery: Lottery,
    campsiteName: String,
    bookedDates: List<Pair<Long, Long>>,
    initial: PendingClaim? = null,
    onDismiss: () -> Unit,
    onNext: (PendingClaim, Dp) -> Unit
) {
    val bookingStart = lottery.bookingStartDate?.toDate()?.time?.let { startOfDay(it) }
    val bookingEnd = lottery.bookingEndDate?.toDate()?.time?.let { endOfDay(it) }
    val today = startOfDay(System.currentTimeMillis())

    // only days inside the booking window, not in the past and not already booked can be picked
    val isSelectable: (Long) -> Boolean = { utcTimeMillis ->
        val start = pickerDateToLocal(utcTimeMillis, false)
        val end = pickerDateToLocal(utcTimeMillis, true)
        (bookingStart == null || start >= bookingStart) &&
                (bookingEnd == null || end <= bookingEnd) &&
                start >= today &&
                !overlapsBookedDates(start, end, bookedDates)
    }
    // coming back from the rules or recap step keeps what was picked before
    var selectedStart by remember { mutableStateOf(initial?.let { localMillisToPickerDate(it.startMillis) }) }
    var selectedEnd by remember { mutableStateOf(initial?.let { localMillisToPickerDate(it.endMillis) }) }
    // open on the first month of the booking window instead of a past month
    val initialMonth = lottery.bookingStartDate?.toDate()?.time
        ?.let { maxOf(it, System.currentTimeMillis()) }
        ?.let { localMillisToPickerDate(it) }

    var guests by remember { mutableStateOf(initial?.guests?.toString() ?: "1") }
    var inputError by remember { mutableStateOf<String?>(null) }
    // measured so the next steps can be made the same size
    val density = LocalDensity.current
    var contentHeight by remember { mutableStateOf<Dp?>(null) }

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            ToastyTextButton(
                modifier = Modifier.testTag("claimNextButton"),
                onClick = {
                    val start = selectedStart
                    val end = selectedEnd ?: start
                    val guestCount = guests.toIntOrNull()

                    when {
                        start == null || end == null ->
                            inputError = "Pick your start and end dates"
                        guestCount == null || guestCount < 1 ->
                            inputError = "Enter the number of guests"
                        // the picker blocks booked days, but a range could still go over one
                        overlapsBookedDates(
                            pickerDateToLocal(start, false),
                            pickerDateToLocal(end, true),
                            bookedDates
                        ) ->
                            inputError = "Your dates include days that are already booked"
                        else -> {
                            inputError = null
                            onNext(
                                PendingClaim(
                                    startMillis = pickerDateToLocal(start, false),
                                    endMillis = pickerDateToLocal(end, true),
                                    guests = guestCount
                                ),
                                contentHeight ?: DEFAULT_STEP_HEIGHT
                            )
                        }
                    }
                }
            ) {
                Text("Next")
            }
        },
        dismissButton = {
            ToastyTextButton(onClick = onDismiss) {
                Text("Back")
            }
        }
    ) {
        Column(
            modifier = Modifier.onSizeChanged {
                contentHeight = with(density) { it.height.toDp() }
            }
        ) {
            MonthRangePicker(
                selectedStartMillis = selectedStart,
                selectedEndMillis = selectedEnd,
                isSelectable = isSelectable,
                onSelectionChange = { s, e -> selectedStart = s; selectedEnd = e; inputError = null },
                initialMonthMillis = initialMonth,
                title = {
                    Text(
                        text = "Pick your dates at $campsiteName",
                        modifier = Modifier.padding(16.dp)
                    )
                }
            )

            Text(
                text = "Greyed out dates are already reserved or unavailable",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            OutlinedTextField(
                value = guests,
                onValueChange = { guests = it; inputError = null },
                label = { Text("Guests") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )

            inputError?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }
}

// one-month range calendar with arrows to move between months
private val UTC: TimeZone = TimeZone.getTimeZone("UTC")

private fun utcCalendar(): Calendar = Calendar.getInstance(UTC).apply { clear() }

/** Months since year 0, so stepping back and forth is plain arithmetic. */
private fun monthIndexOf(utcMillis: Long): Int {
    val cal = Calendar.getInstance(UTC).apply { timeInMillis = utcMillis }
    return cal.get(Calendar.YEAR) * 12 + cal.get(Calendar.MONTH)
}

private fun todayUtcMillis(): Long {
    val local = Calendar.getInstance()
    return utcCalendar().apply {
        set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

/**
 * Picks the next range after the user taps [day]. Days are midnight UTC millis,
 * the same as the Material date pickers.
 */
private fun nextRangeSelection(start: Long?, end: Long?, day: Long): Pair<Long?, Long?> = when {
    start == null || end != null -> day to null
    day < start -> day to null
    else -> start to day
}

/**
 * A one-month calendar for picking a date range, with arrows to move between months.
 * All millis are midnight UTC, like Material's DateRangePicker.
 */
@Composable
private fun MonthRangePicker(
    selectedStartMillis: Long?,
    selectedEndMillis: Long?,
    isSelectable: (Long) -> Boolean,
    onSelectionChange: (Long?, Long?) -> Unit,
    modifier: Modifier = Modifier,
    initialMonthMillis: Long? = null,
    title: (@Composable () -> Unit)? = null
) {
    var monthIndex by remember {
        mutableIntStateOf(monthIndexOf(selectedStartMillis ?: initialMonthMillis ?: todayUtcMillis()))
    }
    val monthStart = utcCalendar().apply { set(monthIndex / 12, monthIndex % 12, 1) }
    val daysInMonth = monthStart.getActualMaximum(Calendar.DAY_OF_MONTH)
    // Sunday-first grid; blank cells before the 1st
    val leadingBlanks = monthStart.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
    val monthLabel = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
        .apply { timeZone = UTC }
        .format(Date(monthStart.timeInMillis))
    val today = todayUtcMillis()

    Column(modifier = modifier.padding(horizontal = 12.dp)) {
        title?.invoke()

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { monthIndex-- },
                modifier = Modifier.size(40.dp.component()).semantics { contentDescription = "Previous month" }
            ) { Text("‹", style = MaterialTheme.typography.headlineMedium) }
            Text(
                text = monthLabel,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center
            )
            IconButton(
                onClick = { monthIndex++ },
                modifier = Modifier.size(40.dp.component()).semantics { contentDescription = "Next month" }
            ) { Text("›", style = MaterialTheme.typography.headlineMedium) }
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("S", "M", "T", "W", "T", "F", "S").forEach {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).padding(vertical = 4.dp)
                )
            }
        }

        val cells = leadingBlanks + daysInMonth
        val rows = (cells + 6) / 7
        for (row in 0 until rows) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                for (col in 0 until 7) {
                    val dayNumber = row * 7 + col - leadingBlanks + 1
                    Box(modifier = Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                        if (dayNumber in 1..daysInMonth) {
                            val dayMillis = (monthStart.clone() as Calendar)
                                .apply { set(Calendar.DAY_OF_MONTH, dayNumber) }.timeInMillis
                            DayCell(
                                day = dayNumber,
                                selectable = isSelectable(dayMillis),
                                isToday = dayMillis == today,
                                isEndpoint = dayMillis == selectedStartMillis || dayMillis == selectedEndMillis,
                                inRange = selectedStartMillis != null && selectedEndMillis != null &&
                                        dayMillis > selectedStartMillis && dayMillis < selectedEndMillis,
                                onClick = {
                                    val (s, e) = nextRangeSelection(selectedStartMillis, selectedEndMillis, dayMillis)
                                    onSelectionChange(s, e)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    day: Int,
    selectable: Boolean,
    isToday: Boolean,
    isEndpoint: Boolean,
    inRange: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val background = when {
        isEndpoint -> colors.primary
        inRange -> colors.secondaryContainer
        else -> Color.Transparent
    }
    val textColor = when {
        !selectable -> colors.onSurface.copy(alpha = 0.38f)
        isEndpoint -> colors.onPrimary
        inRange -> colors.onSecondaryContainer
        isToday -> colors.primary
        else -> colors.onSurface
    }
    Box(
        modifier = Modifier
            .padding(2.dp)
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(CircleShape)
            .background(background)
            .clickable(enabled = selectable, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = day.toString(),
            color = textColor,
            fontWeight = if (isToday || isEndpoint) FontWeight.Bold else FontWeight.Normal
        )
    }
}
