package com.example.toastytraveltools.view.components

import androidx.compose.runtime.Composable

/** The three top-level tabs of the Owner / Manager mode. */
enum class OwnerTab { Sites, Lotteries, Bookings }

/**
 * The bottom navigation bar shared across Owner/Manager mode screens: Sites, Lotteries, Bookings.
 * Exactly one tab, [selected], is marked selected. Tapping a tab calls its callback.
 */
@Composable
fun ToastyOwnerBottomBar(
    selected: OwnerTab,
    onSitesClick: () -> Unit,
    onLotteriesClick: () -> Unit,
    onBookingsClick: () -> Unit
) {
    ToastyBottomBar {
        ToastyNavItem(
            label = "Sites",
            selected = selected == OwnerTab.Sites,
            onClick = onSitesClick
        )
        ToastyNavItem(
            label = "Lotteries",
            selected = selected == OwnerTab.Lotteries,
            onClick = onLotteriesClick
        )
        ToastyNavItem(
            label = "Bookings",
            selected = selected == OwnerTab.Bookings,
            onClick = onBookingsClick
        )
    }
}
