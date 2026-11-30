package com.example.toastytraveltools.view

import androidx.compose.foundation.BorderStroke
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.toastytraveltools.model.Reservation
import com.example.toastytraveltools.controller.asReservationTimestamp
import com.example.toastytraveltools.controller.CampsiteRepository
import com.example.toastytraveltools.view.components.OwnerTab
import com.example.toastytraveltools.view.components.ToastyOwnerBottomBar
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.toastytraveltools.view.components.ToastyButton
import com.example.toastytraveltools.view.components.ToastyOutlinedButton
import com.example.toastytraveltools.view.components.ToastyTextButton
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics

/**
 * Whether a reservation shows on the owner's bookings screen: it is at one of the owner's
 * campsites (matched by name), or the owner (by [ownerId], or [deviceId] when not blank) made it.
 * A blank [deviceId] never matches.
 */
internal fun isOwnerBooking(
    campsiteName: String,
    entrantId: String,
    ownerCampsiteNames: Set<String>,
    ownerId: String,
    deviceId: String
): Boolean =
    campsiteName in ownerCampsiteNames || entrantId == ownerId || (deviceId.isNotBlank() && entrantId == deviceId)

/**
 * Loads the reservations shown on the owner's bookings screen (see [isOwnerBooking]): those at
 * campsites whose ownerId is [ownerId] or [deviceId], plus the owner's own reservations.
 *
 * @param onResult called with the reservations; reviewMessage isn't loaded
 * @param onError called if either read fails
 */
fun loadOwnerReservations(
    ownerId: String,
    deviceId: String,
    onResult: (List<Reservation>) -> Unit,
    onError: (Exception) -> Unit
) {
    val db = FirebaseFirestore.getInstance()
    db.collection("campsites")
        .get()
        .addOnSuccessListener { campsiteSnapshot ->
            val ownerCampsites = campsiteSnapshot.documents.filter { doc ->
                val oId = doc.getString("ownerId") ?: ""
                oId == ownerId || (deviceId.isNotBlank() && oId == deviceId)
            }
            val ownerCampsiteNames = ownerCampsites.mapNotNull { doc ->
                doc.getString("Name") ?: doc.getString("name")
            }.toSet()

            db.collection("reservations")
                .get()
                .addOnSuccessListener { resSnapshot ->
                    val reservations = resSnapshot.documents.mapNotNull { doc ->
                        val entrantId = doc.getString("entrant_id") ?: doc.getString("entrantId") ?: ""
                        val campsiteName = doc.getString("campsiteName") ?: doc.getString("campsite_name") ?: ""

                        if (isOwnerBooking(campsiteName, entrantId, ownerCampsiteNames, ownerId, deviceId)) {
                            Reservation(
                                id = doc.id,
                                campsiteName = campsiteName,
                                location = doc.getString("location") ?: "",
                                entrantName = doc.getString("entrantName") ?: doc.getString("entrant_name") ?: "",
                                entrant_id = entrantId,
                                startDate = doc.get("startDate").asReservationTimestamp(),
                                endDate = doc.get("endDate").asReservationTimestamp(),
                                guests = (doc.get("guests") as? Number)?.toInt() ?: 0,
                                reviewScore = (doc.get("reviewScore") as? Number)?.toInt(),
                                status = doc.getString("status") ?: doc.getString("Status") ?: "active",
                                rulesAccepted = doc.getBoolean("rulesAccepted") ?: false,
                                rulesAcceptedAt = doc.getTimestamp("rulesAcceptedAt"),
                                acceptedRules = (doc.get("acceptedRules") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                            )
                        } else {
                            null
                        }
                    }
                    onResult(reservations)
                }
                .addOnFailureListener { onError(it) }
        }
        .addOnFailureListener { onError(it) }
}

/**
 * Owner "Bookings" tab: reservations from [loadOwnerReservations], split into active, past and
 * cancelled tabs, optionally narrowed to one campsite. Each booking can open a chat with the guest.
 *
 * @param userId the owner's id; this device's id is used when blank
 * @param onMessageClick called with a reservation id to open its chat
 * @param campsiteIdFilter only show bookings for this campsite id, or all when null
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerScreenBooking(
    onNavigateBack: () -> Unit = {},
    userId: String,
    onMessageClick: (String) -> Unit = {},
    campsiteIdFilter: String? = null,
    campsiteRepository: CampsiteRepository? = null,
    onSwitchToEntrantMode: () -> Unit = {},
    onSitesClick: () -> Unit = {},
    onLotteriesClick: () -> Unit = {},
    onBookingsClick: () -> Unit = {}
) {
    var selectedTab by remember { mutableStateOf("active") } // "active", "past", "canceled"
    var reservations by remember { mutableStateOf<List<Reservation>>(emptyList()) }
    var selected by remember { mutableStateOf<Reservation?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    val context = LocalContext.current
    val deviceId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: ""
    val effectiveOwnerId = if (userId.isNotBlank()) userId else deviceId

    LaunchedEffect(effectiveOwnerId, deviceId) {
        isLoading = true
        loadOwnerReservations(
            ownerId = effectiveOwnerId,
            deviceId = deviceId,
            onResult = {
                reservations = it
                isLoading = false
            },
            onError = {
                reservations = emptyList()
                isLoading = false
            }
        )
    }

    // when opened from a campsite's Details page, only show that campsite's bookings.
    // Reservations store the campsite name, so look the name up from the id.
    val filterName: String? = campsiteIdFilter?.let { id ->
        campsiteRepository?.campsites?.find { it.id == id }?.name
    }
    val waitingForFilter = campsiteIdFilter != null && filterName == null &&
            campsiteRepository?.isLoading == true

    val now = Timestamp.now()
    // a filter for a campsite that no longer exists shows nothing rather than every booking
    val shown = reservationsForCampsite(
        reservations,
        if (campsiteIdFilter != null) filterName.orEmpty().ifEmpty { "\u0000" } else null
    )
        .filter {
            when (selectedTab) {
                "active" -> it.status == "active" && it.endDate > now
                "past" -> it.status == "active" && it.endDate <= now
                "canceled" -> it.status == "canceled"
                else -> true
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
                    "Are you sure you want to cancel the reservation for ${toCancel.campsiteName} from " +
                            "${fmt.format(toCancel.startDate.toDate())} to " +
                            "${fmt.format(toCancel.endDate.toDate())}? This action cannot be undone."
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
                            },
                            onError = { selected = null }
                        )
                    }
                ) {
                    Text("Cancel Reservation", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                ToastyTextButton(onClick = { selected = null }) {
                    Text("Keep Reservation")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "FIELDNOTE · OWNER",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = if (filterName != null) "Bookings · $filterName" else "Reservations",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                actions = {
                    ToastyTextButton(onClick = onSwitchToEntrantMode) {
                        Text("← Entrant Mode")
                    }
                }
            )
        },
        bottomBar = {
            ToastyOwnerBottomBar(
                selected = OwnerTab.Bookings,
                onSitesClick = onSitesClick,
                onLotteriesClick = onLotteriesClick,
                onBookingsClick = onBookingsClick
            )
        }
    ) { innerPadding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            // Active, Past, and Canceled buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToastyButton(
                    onClick = { selectedTab = "active" },
                    modifier = Modifier.weight(1f).semantics { this.selected = selectedTab == "active" },
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedTab == "active") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                        contentColor = if (selectedTab == "active") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) {
                    // a check mark and bold text mark the chosen tab without relying on colour
                    if (selectedTab == "active") Text("✓ ", modifier = Modifier.clearAndSetSemantics {})
                    Text("Active", fontWeight = if (selectedTab == "active") FontWeight.Bold else FontWeight.Normal)
                }

                ToastyButton(
                    onClick = { selectedTab = "past" },
                    modifier = Modifier.weight(1f).semantics { this.selected = selectedTab == "past" },
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedTab == "past") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                        contentColor = if (selectedTab == "past") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) {
                    // a check mark and bold text mark the chosen tab without relying on colour
                    if (selectedTab == "past") Text("✓ ", modifier = Modifier.clearAndSetSemantics {})
                    Text("Past", fontWeight = if (selectedTab == "past") FontWeight.Bold else FontWeight.Normal)
                }

                ToastyButton(
                    onClick = { selectedTab = "canceled" },
                    modifier = Modifier.weight(1f).semantics { this.selected = selectedTab == "canceled" },
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedTab == "canceled") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                        contentColor = if (selectedTab == "canceled") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) {
                    // a check mark and bold text mark the chosen tab without relying on colour
                    if (selectedTab == "canceled") Text("✓ ", modifier = Modifier.clearAndSetSemantics {})
                    Text("Canceled", fontWeight = if (selectedTab == "canceled") FontWeight.Bold else FontWeight.Normal)
                }
            }

            Text(
                text = "${shown.size} $selectedTab · sorted by check-in date",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Reservation list
            if (isLoading || waitingForFilter) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (shown.isEmpty()) {
                val emptyMessage = when (selectedTab) {
                    "active" -> if (campsiteIdFilter != null) "No booked dates" else "No active reservations"
                    "past" -> "No past reservations"
                    "canceled" -> "No canceled reservations"
                    else -> "No reservations"
                }
                Text(
                    text = emptyMessage,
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
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = reservation.campsiteName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )


                                val entrantName = rememberEntrantName(reservation.entrant_id, reservation.entrantName)
                                Text(
                                    text = "Booked by: ${entrantName.ifBlank { "Unknown entrant" }}",
                                    style = MaterialTheme.typography.bodyMedium
                                )


                                if (reservation.location.isNotBlank()) {
                                    Text(
                                        text = "Location: ${reservation.location}",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }

                                Text(
                                    text = "${fmt.format(reservation.startDate.toDate())} to ${fmt.format(reservation.endDate.toDate())}",
                                    style = MaterialTheme.typography.bodyMedium
                                )

                                if (reservation.guests > 0) {
                                    Text(
                                        text = "Guests: ${reservation.guests}",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }

                                if (reservation.status == "canceled") {
                                    Text(
                                        text = "Status: Canceled",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.error,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                                ToastyOutlinedButton(
                                    onClick = { onMessageClick(reservation.id) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp),
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text("Message ${entrantName.ifBlank { "entrant" }}")
                                }

                                if (selectedTab == "active") {
                                    ToastyButton(
                                        onClick = { selected = reservation },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 8.dp),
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
 * Saves name of the entrant the booking is for. Uses the name saved on the
 * reservation, or looks it up from their profile if none was saved.
 */
@Composable
private fun rememberEntrantName(entrantId: String, savedName: String): String {
    var name by remember(entrantId, savedName) { mutableStateOf(savedName) }
    LaunchedEffect(entrantId, savedName) {
        if (savedName.isNotBlank() || entrantId.isBlank()) return@LaunchedEffect
        FirebaseFirestore.getInstance()
            .collection("entrants")
            .document(entrantId)
            .get()
            .addOnSuccessListener { doc ->
                doc.getString("name")?.takeIf { it.isNotBlank() }?.let { name = it }
            }
    }
    return name
}
