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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.toastytraveltools.model.Campsite
import com.example.toastytraveltools.view.components.OwnerTab
import com.example.toastytraveltools.view.components.ToastyOwnerBottomBar
import com.example.toastytraveltools.view.components.ToastyButton
import com.example.toastytraveltools.view.components.ToastyTextButton

/**
 * Owner mode "Sites" tab: the owner's campsites with a count ("1 campsite" / "N campsites"),
 * or "You haven't listed any campsites yet." when there are none, and "+ Register campsite".
 *
 * @param myCampsites campsites this device owns; shown as given, not filtered again
 * @param onCampsiteClick called with a campsite's id when its card is tapped
 * @param onAddCampsiteClick called by "+ Register campsite"
 * @param onSwitchToEntrantMode called by "← Entrant Mode" in the top bar
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerSitesScreen(
    myCampsites: List<Campsite>,
    onCampsiteClick: (String) -> Unit,
    onAddCampsiteClick: () -> Unit,
    onSwitchToEntrantMode: () -> Unit = {},
    onSitesClick: () -> Unit = {},
    onLotteriesClick: () -> Unit = {},
    onBookingsClick: () -> Unit = {}
) {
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
                            text = "My campsites",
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
                selected = OwnerTab.Sites,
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
                text = "${myCampsites.size} campsite${if (myCampsites.size == 1) "" else "s"}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (myCampsites.isEmpty()) {
                Text(
                    text = "You haven't listed any campsites yet.",
                    style = MaterialTheme.typography.bodyLarge
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(myCampsites) { campsite ->
                        Card(
                            onClick = { onCampsiteClick(campsite.id) },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = campsite.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = MaterialTheme.shapes.extraSmall
                                    ) {
                                        Text(
                                            text = "Listed",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                val detailsText = listOf(
                                    campsite.location,
                                    "${campsite.occupancyLimit} guests maximum"
                                ).filter { it.isNotBlank() }.joinToString(" · ")

                                Text(
                                    text = detailsText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Text(
                                    text = "View details & availability →",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = "Only campsites you own appear here.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            ToastyButton(
                onClick = onAddCampsiteClick,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("+ Register campsite")
            }
        }
    }
}
