/*
ToastyTravelToolsApp.kt

Purpose: This is the main file for the Toasty Travel Tools app. It contains the navigation.
There are no modes: everyone starts on Explore ("search") with one bottom bar
(Explore / Reservations / Profile). Owner actions appear on campsites you own, and admin
tools are reachable from Profile only for profiles whose role is "admin".

Issues:
 - no outstanding issues currently
 */


package com.example.toastytraveltools.view

import android.provider.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.example.toastytraveltools.view.components.AdminGate
import com.example.toastytraveltools.view.components.rememberIsAdmin
import com.example.toastytraveltools.controller.AccessibilityPreferences
import com.example.toastytraveltools.controller.CampsiteRepository
import com.example.toastytraveltools.controller.LotteryRepository
import com.example.toastytraveltools.controller.ReservationRepository
import com.example.toastytraveltools.model.AccessibilitySettings
import com.example.toastytraveltools.model.Lottery
import com.example.toastytraveltools.model.Reservation
import com.google.firebase.firestore.FirebaseFirestore

/**
 * The whole app: the navigation graph for every screen, the draw of due lotteries each time the
 * app comes to the foreground, lottery win/loss listeners for this device, and the first-run
 * profile dialog. Admin routes are wrapped in [AdminGate].
 *
 * @param notificationsAllowed whether the user granted notification permission
 * @param accessibilityPreferences where the accessibility settings are stored. When null (tests),
 *   the Accessibility screen keeps its changes in memory only.
 */
@Composable
fun ToastyTravelToolsApp(
    notificationsAllowed: Boolean = true,
    accessibilityPreferences: AccessibilityPreferences? = null,
) {

    val context = LocalContext.current
    val deviceId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: ""

    // draw any lottery whose registration period has ended, every time the app comes
    // to the foreground (reopening from recents doesn't recreate the activity)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) drawDueLotteries()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // notify this user if they won a lottery
    // wait until notifications are allowed, otherwise the win would be marked as
    // notified while the permission dialog is still showing and the notification dropped
    DisposableEffect(deviceId, notificationsAllowed) {
        if (!notificationsAllowed) return@DisposableEffect onDispose { }
        val listener = listenForLotteryWins(context, deviceId)
        val lossListener = listenForLotteryLosses(context.applicationContext, deviceId)
        onDispose {
            listener.remove()
            lossListener.remove()
        }
    }

    val navController = rememberNavController()

    var claimedReservation by remember { mutableStateOf<Reservation?>(null) }
    var cancelledReservation by remember { mutableStateOf<Reservation?>(null) }

    val campsiteRepository = remember { CampsiteRepository() }
    val lotteryRepository = remember { LotteryRepository() }
    val reservationRepository = remember { ReservationRepository() }

    // role read from entrants/{deviceId}; null while loading. Gates the Admin entry and routes.
    val isAdmin = rememberIsAdmin(deviceId)

    // first launch on a new device: make the entrant create a profile before anything else
    FirstRunProfileDialog(deviceId = deviceId)

    // top-level tabs and "back to Explore" never stack copies of the same screen
    fun goToTab(route: String) {
        navController.navigate(route) {
            popUpTo("search") { inclusive = false }
            launchSingleTop = true
        }
    }
    fun goToExplore() = goToTab("search")
    val goToProfile: (String) -> Unit = { id -> goToTab("profile/$id") }

    // admin routes: render only for admins, send everyone else back to Explore
    @Composable
    fun adminOnly(content: @Composable () -> Unit) =
        AdminGate(isAdmin = isAdmin, onDenied = { goToExplore() }, content = content)

    val optionalCampsiteArg = listOf(
        navArgument("campsiteId") {
            type = NavType.StringType
            nullable = true
            defaultValue = null
        }
    )

    NavHost(
        navController = navController,
        startDestination = "search"
    ) {

        // Explore: the start screen for everyone
        composable("search") {
            SearchScreen(
                onCampsiteClick = { id -> navController.navigate("details/$id") },
                onAddCampsiteClick = { navController.navigate("owner_add") },
                onSearchClick = { goToExplore() },
                onReservationClick = { goToTab("reservation") },
                onProfileClick = goToProfile
            )
        }

        // Campsite details: guest view, or owner actions if this device owns the campsite
        composable("details/{campsiteId}") { backStackEntry ->
            val campsiteId =
                backStackEntry.arguments?.getString("campsiteId") ?: ""

            CampsiteDetailsScreen(
                campsiteId = campsiteId,
                onBack = { navController.popBackStack() },
                onError = {},
                campsiteRepository = campsiteRepository,
                onEditCampsite = { id -> navController.navigate("owner_edit_campsite?campsiteId=$id") },
                onCreateLottery = { id -> navController.navigate("owner_create_lottery?campsiteId=$id") },
                onViewBookings = { id -> navController.navigate("owner_booking?campsiteId=$id") },
                onCampsiteDeleted = { goToExplore() },
                lotteryRepository = lotteryRepository,
                onLotteryClick = { id -> navController.navigate("lottery/$id") }
            )
        }

        // Lottery details, opened from the Lotteries list on a campsite's Details page
        composable("lottery/{lotteryId}") { backStackEntry ->
            LotteryDetailsScreen(
                lotteryId = backStackEntry.arguments?.getString("lotteryId") ?: "",
                lotteryRepository = lotteryRepository,
                campsiteRepository = campsiteRepository,
                onBack = { navController.popBackStack() },
                onEditLottery = { id -> navController.navigate("lottery/$id/edit") }
            )
        }

        // Edit a lottery, opened from the lottery details screen (owner only)
        composable("lottery/{lotteryId}/edit") { backStackEntry ->
            EditLotteryScreen(
                lotteryId = backStackEntry.arguments?.getString("lotteryId") ?: "",
                lotteryRepository = lotteryRepository,
                campsiteRepository = campsiteRepository,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // Owner screens matching Manager/Owner mode design
        composable("owner_sites") {
            val mySites = ownedCampsites(campsiteRepository.campsites, deviceId)
            OwnerSitesScreen(
                myCampsites = mySites,
                onCampsiteClick = { id -> navController.navigate("details/$id") },
                onAddCampsiteClick = { navController.navigate("owner_add") },
                onSwitchToEntrantMode = { goToExplore() },
                onSitesClick = { navController.navigate("owner_sites") },
                onLotteriesClick = { navController.navigate("owner_lottery") },
                onBookingsClick = { navController.navigate("owner_booking") }
            )
        }

        composable("owner_lottery") {
            val mySites = ownedCampsites(campsiteRepository.campsites, deviceId)
            // lotteries this owner created, and ones they co-host after accepting an invite
            var createdLotteries by remember { mutableStateOf<List<Lottery>>(emptyList()) }
            var sharedLotteries by remember { mutableStateOf<List<Lottery>>(emptyList()) }

            DisposableEffect(deviceId) {
                val db = FirebaseFirestore.getInstance()
                fun toLotteries(snapshot: com.google.firebase.firestore.QuerySnapshot) =
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(Lottery::class.java)?.apply { id = doc.id }
                    }

                val createdListener = db.collection("lotteries")
                    .whereEqualTo("ownerId", deviceId)
                    .addSnapshotListener { snapshot, _ ->
                        if (snapshot != null) createdLotteries = toLotteries(snapshot)
                    }
                val sharedListener = db.collection("lotteries")
                    .whereArrayContains("coOwnerIds", deviceId)
                    .addSnapshotListener { snapshot, _ ->
                        if (snapshot != null) sharedLotteries = toLotteries(snapshot)
                    }
                onDispose {
                    createdListener.remove()
                    sharedListener.remove()
                }
            }

            val myLotteries = (createdLotteries + sharedLotteries)
                .distinctBy { it.id }
                .sortedByDescending { it.registrationStart?.seconds ?: 0L }
            OwnerLotteriesScreen(
                myLotteries = myLotteries,
                myCampsites = mySites,
                onLotteryClick = { id -> navController.navigate("lottery/$id") },
                onCreateLotteryClick = { navController.navigate("owner_create_lottery") },
                onSentNotificationsClick = { navController.navigate("owner_sent_notifications") },
                onSwitchToEntrantMode = { goToExplore() },
                onSitesClick = { navController.navigate("owner_sites") },
                onLotteriesClick = { navController.navigate("owner_lottery") },
                onBookingsClick = { navController.navigate("owner_booking") }
            )
        }

        composable("owner_sent_notifications") {
            OwnerSentNotificationsScreen(
                ownerId = deviceId,   // must match the ownerId written in sendWaitlistNotification
                onBack = { navController.popBackStack() }
            )
        }


        // Owner forms. Anyone can list a campsite; ownerId is this device's id.
        composable("owner_add") {
            OwnerScreenAddCampsite(
                repository = campsiteRepository,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable("owner_edit_campsite?campsiteId={campsiteId}", arguments = optionalCampsiteArg) { backStackEntry ->
            OwnerScreenEditCampsite(
                repository = campsiteRepository,
                onNavigateBack = { navController.popBackStack() },
                initialCampsiteId = backStackEntry.arguments?.getString("campsiteId")
            )
        }

        composable("owner_create_lottery?campsiteId={campsiteId}", arguments = optionalCampsiteArg) { backStackEntry ->
            OwnerScreenCreateLottery(
                lotteryRepository = lotteryRepository,
                campsiteRepository = campsiteRepository,
                onNavigateBack = { navController.popBackStack() },
                initialCampsiteId = backStackEntry.arguments?.getString("campsiteId")
            )
        }

        // Bookings for my campsites (all of them, or one when campsiteId is given)
        composable("owner_booking?campsiteId={campsiteId}", arguments = optionalCampsiteArg) { backStackEntry ->
            OwnerScreenBooking(
                onNavigateBack = { navController.popBackStack() },
                userId = deviceId,
                onMessageClick = { id -> navController.navigate("chat/$id") },
                campsiteIdFilter = backStackEntry.arguments?.getString("campsiteId"),
                campsiteRepository = campsiteRepository,
                onSwitchToEntrantMode = { goToExplore() },
                onSitesClick = { navController.navigate("owner_sites") },
                onLotteriesClick = { navController.navigate("owner_lottery") },
                onBookingsClick = { navController.navigate("owner_booking") }
            )
        }

        // Admin screens, reachable from Profile for admins only
        composable("admin") {
            adminOnly { AdminDashboardScreen(navController) }
        }

        composable("admin_campsites") {
            adminOnly {
                AdminCampsitesScreen(
                    repository = campsiteRepository,
                    onBack = { navController.popBackStack() }
                )
            }
        }

        composable("admin_profiles") {
            adminOnly {
                AdminProfilesScreen(
                    onBack = { navController.popBackStack() }
                )
            }
        }

        composable("admin_images") {
            adminOnly {
                AdminImagesScreen(
                    onBack = { navController.popBackStack() }
                )
            }
        }

        composable("admin_reviews") {
            adminOnly {
                AdminReviewsScreen(
                    reservationRepository = reservationRepository,
                    onBack = { navController.popBackStack() }
                )
            }
        }
        composable("admin_notification_logs") {
            AdminNotificationLogsScreen(
                onBack = { navController.navigate("admin") }
            )
        }
        composable("admin_message_logs") {
            adminOnly {
                AdminMessageLogsScreen(
                    onBack = { navController.popBackStack() }
                )
            }
        }

        // Reservation confirmation
        composable("confirmation/{reservationId}") { backStackEntry ->

            val id =
                backStackEntry.arguments?.getString("reservationId")

            val reservation =
                reservationRepository.reservations.find { it.id == id }

            if (reservation != null) {
                ConfirmationScreen(reservation = reservation,
                    onHome = { goToExplore() })
            } else {
                Text("Loading...")
            }
        }

        // Reservations tab
        composable("reservation") {
            ReservationScreen(
                onNavigateBack = { navController.popBackStack() },
                onSearchClick = { goToExplore() },
                onReservationClick = { goToTab("reservation") },
                onProfileClick = goToProfile,
                onClaimed = { reservation ->
                    claimedReservation = reservation
                    navController.navigate("claimed_confirmation")
                },
                onCancelled = { reservation ->
                    cancelledReservation = reservation
                    navController.navigate("cancelled_confirmation")
                },
                onMessageClick = { id -> navController.navigate("chat/$id") }
            )
        }

        // Profile tab, with My campsites, hosting entries and (for admins) Admin tools
        composable("profile/{deviceId}") { backStackEntry ->
            val id = backStackEntry.arguments?.getString("deviceId") ?: ""
            ProfileScreen(
                userId = id,
                onNavigateBack = { navController.popBackStack() },
                onSearchClick = { goToExplore() },
                onReservationClick = { goToTab("reservation") },
                onProfileClick = goToProfile,
                isAdmin = isAdmin == true && id == deviceId,
                myCampsites = ownedCampsites(campsiteRepository.campsites, id),
                onCampsiteClick = { campsiteId -> navController.navigate("details/$campsiteId") },
                onOwnerBookingsClick = { navController.navigate("owner_booking") },
                onAddCampsiteClick = { navController.navigate("owner_add") },
                onAdminClick = { navController.navigate("admin") },
                onCreateLotteryClick = { navController.navigate("owner_create_lottery") },
                onLotteryClick = { lotteryId -> navController.navigate("lottery/$lotteryId") },
                onManagerModeClick = { navController.navigate("owner_sites") },
                onAccessibilityClick = { navController.navigate("accessibility") },
                lotteryRepository = lotteryRepository
            )
        }

        // Accessibility mode, opened from Profile
        composable("accessibility") {
            val prefs = accessibilityPreferences
            if (prefs != null) {
                val settings by prefs.settings.collectAsState()
                AccessibilityScreen(
                    settings = settings,
                    onSettingsChange = { next -> prefs.update { next } },
                    onReset = { prefs.reset() },
                    onBack = { navController.popBackStack() }
                )
            } else {
                var settings by remember { mutableStateOf(AccessibilitySettings()) }
                AccessibilityScreen(
                    settings = settings,
                    onSettingsChange = { settings = it },
                    onReset = { settings = AccessibilitySettings() },
                    onBack = { navController.popBackStack() }
                )
            }
        }

        // shown after the entrant cancels a reservation
        composable("cancelled_confirmation") {
            val reservation = cancelledReservation
            if (reservation != null) {
                CancellationScreen(reservation = reservation,
                    onHome = { goToExplore() })
            } else {
                Text("Loading...")
            }
        }

        composable("claimed_confirmation") {
            val reservation = claimedReservation
            if (reservation != null) {
                ConfirmationScreen(reservation = reservation,
                    onHome = { goToExplore() })
            } else {
                Text("Loading...")
            }
        }
        // Chat between entrant and owner about one reservation
        composable("chat/{reservationId}") { backStackEntry ->
            val id = backStackEntry.arguments?.getString("reservationId") ?: ""
            ChatScreen(
                reservationId = id,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
