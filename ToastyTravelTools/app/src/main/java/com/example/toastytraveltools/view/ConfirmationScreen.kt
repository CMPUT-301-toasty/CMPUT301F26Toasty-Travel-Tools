/*
ConfirmationScreen.kt

Purpose: Display details about the reservation after
      a lottery winner wins one. Offer a csv download
      of the confirmation as well.


Issues:
 - Fix the layout for the end product
 */

package com.example.toastytraveltools.view

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.toastytraveltools.model.Reservation
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale
import com.example.toastytraveltools.view.components.ToastyButton

private fun formatDate(timestamp: Timestamp): String =
    SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(timestamp.toDate())

/**
 * "Reservation Confirmed!" page: confirmation number, campsite, location, dates, guests and, if
 * the entrant agreed to rules, a note saying so. "Download CSV" saves [reservationToCsv];
 * "Home" calls [onHome].
 */
@Composable
fun ConfirmationScreen(reservation: Reservation, onHome: () -> Unit = {}) {
    val context = LocalContext.current

    val saveCsv = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        uri?.let {
            context.contentResolver.openOutputStream(it)?.use { out ->
                out.write(reservationToCsv(reservation).toByteArray())
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 64.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Reservation Confirmed!", style = MaterialTheme.typography.headlineMedium)
        Text("Confirmation #: ${reservation.id}")
        Text("Campsite: ${reservation.campsiteName}")
        Text("Location: ${reservation.location}")
        Text("Dates: ${formatDate(reservation.startDate)} to ${formatDate(reservation.endDate)}")
        Text("Guests: ${reservation.guests}")
        if (reservation.rulesAccepted) {
            Text(
                "Campsite rules agreed to" +
                        (reservation.rulesAcceptedAt?.let { " on ${formatDate(it)}" } ?: "")
            )
        }
        ToastyButton(shape = MaterialTheme.shapes.small, onClick = { saveCsv.launch("reservation_${reservation.id}.csv") }) {
            Text("Download CSV")
        }
        ToastyButton(shape = MaterialTheme.shapes.small, onClick = onHome) {
            Text("Home")
        }
    }
}

/**
 * The reservation as a two-line CSV: a header "id,campsite,location,entrant,start,end,guests"
 * and one row. Every value is wrapped in double quotes and inner quotes are doubled, so commas
 * and quotes in names are safe.
 *
 * Note: start and end are written with Timestamp's own toString, not as dates (logged in
 * doc/testing-plan.md).
 */
fun reservationToCsv(r: Reservation) = buildString {
    appendLine("id,campsite,location,entrant,start,end,guests")
    appendLine(
        listOf(r.id, r.campsiteName, r.location, r.entrantName, r.startDate, r.endDate, r.guests)
            .joinToString(",") { "\"${it.toString().replace("\"", "\"\"")}\"" }
    )
}
