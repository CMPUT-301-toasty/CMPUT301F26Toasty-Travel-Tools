/*
AdminDashboardScreen.kt

Purpose: Entry point for admin tools. Reached only from the "Admin tools" row on Profile,
which is shown only when entrants/{deviceId}.role == "admin". The route itself is also
wrapped in AdminGate in ToastyTravelToolsApp, so non-admins are redirected to Explore.
 */

package com.example.toastytraveltools.view

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.toastytraveltools.view.components.ToastyNavRow
import com.example.toastytraveltools.view.components.ToastyTextButton

/**
 * Admin tools home: one [ToastyNavRow] per admin screen (Registered Campsites, User Profiles,
 * Uploaded Images, User Reviews, Notification Logs, Message Logs), each navigating to its route,
 * plus a "Test Existing Chat" entry. "Back" pops the back stack. Only reachable through [AdminGate].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(navController: NavController) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Admin tools") },
                navigationIcon = {
                    ToastyTextButton(onClick = { navController.popBackStack() }) {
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Manage your community",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ToastyNavRow(title = "Registered Campsites", onClick = { navController.navigate("admin_campsites") })
            ToastyNavRow(title = "User Profiles", onClick = { navController.navigate("admin_profiles") })
            ToastyNavRow(title = "Uploaded Images", onClick = { navController.navigate("admin_images") })
            ToastyNavRow(title = "User Reviews", onClick = { navController.navigate("admin_reviews") })
            ToastyNavRow(
                title = "Notification Logs",
                onClick = { navController.navigate("admin_notification_logs") }
            )
            ToastyNavRow(
                title = "Message Logs",
                onClick = { navController.navigate("admin_message_logs") }
            )
            ToastyNavRow(
                title = "Test Existing Chat",
                onClick = {
                    navController.navigate("chat/Qci1q9Tvg5gIxYuVrEn0")
                }
            )
        }
    }
}
