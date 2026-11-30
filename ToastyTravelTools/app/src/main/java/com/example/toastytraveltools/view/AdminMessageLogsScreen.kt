
package com.example.toastytraveltools.view

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.text.SimpleDateFormat
import java.util.Locale
import com.example.toastytraveltools.view.components.ToastyTextButton

private data class AdminMessageLog(
    val id: String,
    val reservationId: String,
    val campsiteName: String,
    val sender: String,
    val recipient: String,
    val message: String,
    val timestamp: Timestamp?
)

private data class ReservationInfo(
    val campsiteName: String,
    val entrantId: String
)

private data class StoredChatMessage(
    val id: String,
    val reservationId: String,
    val senderId: String,
    val receiverId: String,
    val text: String,
    val timestamp: Timestamp?
)

/**
 * Admin log of every chat message, newest first, with its reservation id, sender and recipient
 * names and text. Shows "Loading message logs..." and then "No reservation messages found" when
 * there are none.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun AdminMessageLogsScreen(onBack: () -> Unit) {
    val db = remember { FirebaseFirestore.getInstance() }

    var messages by remember {
        mutableStateOf<List<StoredChatMessage>>(emptyList())
    }
    var reservations by remember {
        mutableStateOf<Map<String, ReservationInfo>>(emptyMap())
    }
    var campsiteOwners by remember {
        mutableStateOf<Map<String, String>>(emptyMap())
    }

    var hasMessages by remember { mutableStateOf(false) }
    var hasReservations by remember { mutableStateOf(false) }
    var hasCampsites by remember { mutableStateOf(false) }

    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        val messagesListener: ListenerRegistration =
            db.collection("messages")
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        errorMessage = "Could not load messages: ${error.message}"
                        isLoading = false
                        return@addSnapshotListener
                    }

                    messages = snapshot?.documents?.mapNotNull { document ->
                        val reservationId =
                            document.getString("reservationId") ?: ""
                        val senderId = document.getString("senderId") ?: ""
                        val receiverId = document.getString("receiverId") ?: ""
                        val text = document.getString("text") ?: ""

                        if (reservationId.isBlank() ||
                            senderId.isBlank() ||
                            receiverId.isBlank() ||
                            text.isBlank()
                        ) {
                            null
                        } else {
                            StoredChatMessage(
                                id = document.id,
                                reservationId = reservationId,
                                senderId = senderId,
                                receiverId = receiverId,
                                text = text,
                                timestamp = document.getTimestamp("timestamp")
                            )
                        }
                    } ?: emptyList()

                    hasMessages = true
                    errorMessage = null
                }

        val reservationsListener: ListenerRegistration =
            db.collection("reservations")
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        errorMessage = "Could not load reservations: ${error.message}"
                        isLoading = false
                        return@addSnapshotListener
                    }

                    reservations = snapshot?.documents?.associate { document ->
                        document.id to ReservationInfo(
                            campsiteName = document.getString("campsiteName") ?: "",
                            entrantId = document.getString("entrant_id")
                                ?: document.getString("entrantId")
                                ?: ""
                        )
                    } ?: emptyMap()

                    hasReservations = true
                    errorMessage = null
                }

        val campsitesListener: ListenerRegistration =
            db.collection("campsites")
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        errorMessage = "Could not load campsites: ${error.message}"
                        isLoading = false
                        return@addSnapshotListener
                    }

                    campsiteOwners = snapshot?.documents
                        ?.mapNotNull { document ->
                            val name = document.getString("name") ?: ""
                            val ownerId = document.getString("ownerId") ?: ""

                            if (name.isBlank() || ownerId.isBlank()) {
                                null
                            } else {
                                name to ownerId
                            }
                        }
                        ?.toMap()
                        ?: emptyMap()

                    hasCampsites = true
                    errorMessage = null
                }

        onDispose {
            messagesListener.remove()
            reservationsListener.remove()
            campsitesListener.remove()
        }
    }

    LaunchedEffect(hasMessages, hasReservations, hasCampsites) {
        isLoading = !(hasMessages && hasReservations && hasCampsites)
    }

    val logs = remember(messages, reservations, campsiteOwners) {
        messages.mapNotNull { message ->
            val reservation = reservations[message.reservationId]
                ?: return@mapNotNull null

            val ownerId = campsiteOwners[reservation.campsiteName]
                ?: return@mapNotNull null

            val entrantId = reservation.entrantId

            val sender: String
            val recipient: String

            when {
                message.senderId == entrantId &&
                        message.receiverId == ownerId -> {
                    sender = "Entrant"
                    recipient = "Owner"
                }

                message.senderId == ownerId &&
                        message.receiverId == entrantId -> {
                    sender = "Owner"
                    recipient = "Entrant"
                }

                else -> return@mapNotNull null
            }

            AdminMessageLog(
                id = message.id,
                reservationId = message.reservationId,
                campsiteName = reservation.campsiteName,
                sender = sender,
                recipient = recipient,
                message = message.text,
                timestamp = message.timestamp
            )
        }.sortedByDescending { it.timestamp?.toDate()?.time ?: 0L }
    }

    val dateFormatter = remember {
        SimpleDateFormat("MMM dd, yyyy 'at' hh:mm a", Locale.getDefault())
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Message Logs") },
                navigationIcon = {
                    ToastyTextButton(onClick = onBack) {
                        Text("Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            when {
                isLoading -> {
                    Text("Loading message logs...")
                }

                errorMessage != null -> {
                    Text(
                        text = errorMessage!!,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                logs.isEmpty() -> {
                    Text("No reservation messages found")
                }

                else -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(logs, key = { it.id }) { log ->
                            Card(
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = log.campsiteName,
                                        style = MaterialTheme.typography.titleMedium
                                    )

                                    Text(
                                        text = "Reservation ID: ${log.reservationId}",
                                        style = MaterialTheme.typography.bodySmall
                                    )

                                    Text("From: ${log.sender}")
                                    Text("To: ${log.recipient}")
                                    Text("Message: ${log.message}")

                                    Text(
                                        text = log.timestamp?.let {
                                            dateFormatter.format(it.toDate())
                                        } ?: "Time unavailable",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
