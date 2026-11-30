package com.example.toastytraveltools.view

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.toastytraveltools.model.Campsite
import com.example.toastytraveltools.model.Lottery
import com.example.toastytraveltools.view.components.OwnerTab
import com.example.toastytraveltools.view.components.ToastyOwnerBottomBar
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale
import com.example.toastytraveltools.view.components.ToastyButton
import com.example.toastytraveltools.view.components.ToastyTextButton
import androidx.compose.ui.semantics.clearAndSetSemantics

/**
 * Owner mode "Lotteries" tab: one card per lottery (title from [lotteryTitle], campsites and
 * entrant count, registration and booking windows), or "You haven't created any lotteries yet."
 * The top bar has "Sent Notifications" and "← Entrant Mode"; "+ Create lottery" is at the bottom.
 *
 * @param myLotteries lotteries this device owns
 * @param myCampsites the owner's campsites, used to name each lottery's campsites
 * @param onLotteryClick called with a lottery's id when its card is tapped
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerLotteriesScreen(
    myLotteries: List<Lottery>,
    myCampsites: List<Campsite>,
    onLotteryClick: (String) -> Unit,
    onCreateLotteryClick: () -> Unit,
    onSentNotificationsClick: () -> Unit = {},
    onSwitchToEntrantMode: () -> Unit = {},
    onSitesClick: () -> Unit = {},
    onLotteriesClick: () -> Unit = {},
    onBookingsClick: () -> Unit = {}
) {
    val fmt = SimpleDateFormat("d MMM yyyy", Locale.getDefault())
    val now = Timestamp.now()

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
                            text = "Lotteries",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                actions = {
                    ToastyTextButton(onClick = onSentNotificationsClick) {
                        Text("Sent Notifications")
                    }
                    ToastyTextButton(onClick = onSwitchToEntrantMode) {
                        Text("← Entrant Mode")
                    }
                }
            )
        },
        bottomBar = {
            ToastyOwnerBottomBar(
                selected = OwnerTab.Lotteries,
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
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "${myLotteries.size} listing${if (myLotteries.size == 1) "" else "s"} · ${myCampsites.size} campsite${if (myCampsites.size == 1) "" else "s"}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (myLotteries.isEmpty()) {
                Text(
                    text = "You haven't created any lotteries yet.",
                    style = MaterialTheme.typography.bodyLarge
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(myLotteries) { lottery ->
                        val regStart = lottery.registrationStart
                        val regEnd = lottery.registrationEnd

                        // each state also gets its own symbol, so it doesn't rely on colour alone
                        val (badgeLabel, badgeColor) = when {
                            lottery.status == "drawn" -> "Draw complete" to MaterialTheme.colorScheme.secondaryContainer
                            regStart != null && now < regStart -> "Scheduled" to MaterialTheme.colorScheme.tertiaryContainer
                            regEnd != null && now > regEnd -> "Draw complete" to MaterialTheme.colorScheme.secondaryContainer
                            else -> "Registration open" to MaterialTheme.colorScheme.primaryContainer
                        }
                        val badgeSymbol = lotteryBadgeSymbol(badgeLabel)

                        Card(
                            onClick = { onLotteryClick(lottery.id) },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    color = badgeColor,
                                    shape = MaterialTheme.shapes.extraSmall
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = badgeSymbol,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.clearAndSetSemantics {}
                                        )
                                        Text(text = badgeLabel, style = MaterialTheme.typography.labelSmall)
                                    }
                                }

                                Text(
                                    text = lotteryTitle(lottery, myCampsites),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )

                                val campsiteNames = lottery.campsiteIds.mapNotNull { id ->
                                    myCampsites.find { it.id == id }?.name
                                }.joinToString(" + ")

                                if (campsiteNames.isNotBlank()) {
                                    Text(
                                        text = "$campsiteNames · ${lottery.waitlist.size} entrants",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                lottery.registrationStart?.let { start ->
                                    lottery.registrationEnd?.let { end ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Registration",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "${fmt.format(start.toDate())} – ${fmt.format(end.toDate())}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                lottery.bookingStartDate?.let { start ->
                                    lottery.bookingEndDate?.let { end ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Booking",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "${fmt.format(start.toDate())} – ${fmt.format(end.toDate())}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            ToastyButton(
                onClick = onCreateLotteryClick,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("+ Create lottery")
            }
        }
    }
}

/** Symbol shown before a lottery status badge's [label], so the state is clear without colour. */
internal fun lotteryBadgeSymbol(label: String): String = when (label) {
    "Registration open" -> "●"
    "Scheduled" -> "◷"
    else -> "✓"
}
