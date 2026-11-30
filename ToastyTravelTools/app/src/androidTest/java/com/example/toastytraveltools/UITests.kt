package com.example.toastytraveltools

import android.util.Log
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.toastytraveltools.controller.CampsiteRepository
import com.example.toastytraveltools.controller.LotteryRepository
import com.example.toastytraveltools.model.Campsite
import com.example.toastytraveltools.view.CampsiteActionsSection
import com.example.toastytraveltools.view.OwnerScreenAddCampsite
import com.example.toastytraveltools.view.OwnerScreenCreateLottery
import com.example.toastytraveltools.model.Lottery
import com.example.toastytraveltools.view.ProfileHostingSection
import com.example.toastytraveltools.view.ProfileScreen
import com.example.toastytraveltools.view.SearchScreen
import com.example.toastytraveltools.view.components.AdminGate
import com.example.toastytraveltools.view.components.MainTab
import com.example.toastytraveltools.view.components.ToastyMainBottomBar
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.navigation.compose.rememberNavController
import com.example.toastytraveltools.model.LotteryInvite
import com.example.toastytraveltools.model.Reservation
import com.example.toastytraveltools.view.AdminDashboardScreen
import com.example.toastytraveltools.view.CampsiteImageCarousel
import com.example.toastytraveltools.view.CampsiteImagePicker
import com.example.toastytraveltools.view.CampsitePickerRow
import com.example.toastytraveltools.view.CampsiteRow
import com.example.toastytraveltools.view.CampsiteRulesDialog
import com.example.toastytraveltools.view.CampsiteRulesEditor
import com.example.toastytraveltools.view.CampsiteThumbnail
import com.example.toastytraveltools.view.CancellationScreen
import com.example.toastytraveltools.view.ChooseCampsiteDialog
import com.example.toastytraveltools.view.ClaimSpotDialog
import com.example.toastytraveltools.view.ConfirmationScreen
import com.example.toastytraveltools.view.LotteryDateRangeField
import com.example.toastytraveltools.view.LotteryInvitationsSection
import com.example.toastytraveltools.view.LotteryListItem
import com.example.toastytraveltools.view.OwnerLotteriesScreen
import com.example.toastytraveltools.view.OwnerSitesScreen
import com.example.toastytraveltools.view.PendingClaim
import com.example.toastytraveltools.view.ReservationRecapDialog
import com.example.toastytraveltools.view.RulesAgreement
import com.example.toastytraveltools.view.displayQrCode
import com.example.toastytraveltools.view.formatClaimDates
import com.example.toastytraveltools.view.components.ConfirmDestructiveDialog
import com.example.toastytraveltools.view.components.OwnerTab
import com.example.toastytraveltools.view.components.ToastyNavRow
import com.example.toastytraveltools.view.components.ToastyOwnerBottomBar
import com.google.firebase.Timestamp
import java.util.Calendar
import java.util.Date
import com.example.toastytraveltools.view.generateQrCode
import com.google.zxing.BinaryBitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.example.toastytraveltools.model.AccessibilitySettings
import com.example.toastytraveltools.model.ColorBlindMode
import com.example.toastytraveltools.view.AccessibilityScreen
import com.example.toastytraveltools.view.components.ToastyButton
import com.example.toastytraveltools.view.theme.ToastyTravelToolsTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/**
 * UI tests for the single-app flow (no User/Owner/Admin modes).
 * Ownership and admin role are passed in as parameters so these don't depend on live
 * Firestore data.
 */
@RunWith(AndroidJUnit4::class)
class UITests {

    @get:Rule
    val composeTestRule = createComposeRule()

    // ---- Explore (start screen) ----

    @Test
    fun explore_showsAppTitle_addAction_searchField_andBottomBar() {
        composeTestRule.setContent {
            SearchScreen(onCampsiteClick = {})
        }

        composeTestRule.onNodeWithText("Toasty Travel Tools").assertIsDisplayed()
        composeTestRule.onNodeWithTag("addCampsiteAction").assertIsDisplayed().assertHasClickAction()
        // accessible label for the add action (what TalkBack reads)
        composeTestRule.onNodeWithContentDescription("List a campsite").assertIsDisplayed()
        composeTestRule.onNode(hasSetTextAction()).assertIsDisplayed()
        composeTestRule.onNodeWithText("Search for campsite").assertIsDisplayed()
        composeTestRule.onNode(hasText("Search").and(hasClickAction())).assertIsDisplayed()
        composeTestRule.onNodeWithText("Explore").assertIsDisplayed()
        composeTestRule.onNodeWithText("Reservations").assertIsDisplayed()
        composeTestRule.onNodeWithText("Profile").assertIsDisplayed()
    }

    @Test
    fun explore_hasNoModeButtons() {
        composeTestRule.setContent {
            SearchScreen(onCampsiteClick = {})
        }

        composeTestRule.onNodeWithText("User Mode").assertDoesNotExist()
        composeTestRule.onNodeWithText("Owner Mode").assertDoesNotExist()
        composeTestRule.onNodeWithText("Admin Mode").assertDoesNotExist()
    }

    @Test
    fun explore_addAction_opensAddCampsite() {
        var addClicked = false
        composeTestRule.setContent {
            SearchScreen(onCampsiteClick = {}, onAddCampsiteClick = { addClicked = true })
        }

        composeTestRule.onNodeWithTag("addCampsiteAction").performClick()
        assertTrue(addClicked)
    }

    @Test
    fun explore_bottomBar_tabsTriggerCallbacks() {
        var reservations = false
        var profileId: String? = null
        composeTestRule.setContent {
            SearchScreen(
                onCampsiteClick = {},
                onReservationClick = { reservations = true },
                onProfileClick = { profileId = it }
            )
        }

        composeTestRule.onNodeWithText("Reservations").performClick()
        composeTestRule.onNodeWithText("Profile").performClick()
        assertTrue(reservations)
        assertTrue(profileId != null)
    }

    @Test
    fun mainBottomBar_eachTab_isATab_selectedOnlyWhenCurrent_andCallsItsCallback() {
        val labels = mapOf(MainTab.Explore to "Explore", MainTab.Reservations to "Reservations", MainTab.Profile to "Profile")
        var selected by mutableStateOf(MainTab.Explore)
        val clicks = mutableListOf<MainTab>()
        composeTestRule.setContent {
            ToastyMainBottomBar(
                selected = selected,
                onExploreClick = { clicks += MainTab.Explore },
                onReservationsClick = { clicks += MainTab.Reservations },
                onProfileClick = { clicks += MainTab.Profile }
            )
        }

        for (tab in MainTab.values()) {
            selected = tab
            composeTestRule.waitForIdle()
            for ((other, label) in labels) {
                val node = composeTestRule.onNodeWithText(label)
                node.assert(isTabRole).assertHasClickAction()
                if (other == tab) node.assertIsSelected() else node.assertIsNotSelected()
            }
            composeTestRule.onNodeWithText(labels.getValue(tab)).performClick()
        }
        assertEquals(MainTab.values().toList(), clicks)
    }

    // ---- Add campsite form ----

    @Test
    fun addCampsite_emptySubmission_showsError() {
        composeTestRule.setContent {
            OwnerScreenAddCampsite(
                repository = CampsiteRepository(),
                onNavigateBack = {}
            )
        }

        composeTestRule.onNodeWithText("Save Campsite").performScrollTo().performClick()

        composeTestRule.onNodeWithText("Please fill in all required fields.").performScrollTo().assertIsDisplayed()
    }

    // ---- Ownership on Campsite Details ----

    @Test
    fun details_owner_seesOwnerActions_andNoGuestActions() {
        composeTestRule.setContent {
            CampsiteActionsSection(
                isOwner = true,
                campsiteName = "Lakeview",
                onEdit = {},
                onDeleteConfirmed = {},
                onCreateLottery = {},
                onViewBookings = {}
            ) {
                Text("Join")
            }
        }

        composeTestRule.onNodeWithText("Edit").assertIsDisplayed()
        composeTestRule.onNodeWithText("Delete").assertIsDisplayed()
        composeTestRule.onNodeWithText("Create lottery").assertIsDisplayed()
        composeTestRule.onNodeWithText("View bookings").assertIsDisplayed()
        composeTestRule.onNodeWithText("Join").assertDoesNotExist()
    }

    @Test
    fun details_nonOwner_seesGuestView_andNoOwnerActions() {
        composeTestRule.setContent {
            CampsiteActionsSection(
                isOwner = false,
                campsiteName = "Lakeview",
                onEdit = {},
                onDeleteConfirmed = {},
                onCreateLottery = {},
                onViewBookings = {}
            ) {
                Text("Join")
            }
        }

        composeTestRule.onNodeWithText("Join").assertIsDisplayed()
        composeTestRule.onNodeWithText("Edit").assertDoesNotExist()
        composeTestRule.onNodeWithText("Delete").assertDoesNotExist()
        composeTestRule.onNodeWithText("Create lottery").assertDoesNotExist()
        composeTestRule.onNodeWithText("View bookings").assertDoesNotExist()
    }

    @Test
    fun details_ownerActions_triggerCallbacks() {
        val clicks = mutableListOf<String>()
        composeTestRule.setContent {
            CampsiteActionsSection(
                isOwner = true,
                campsiteName = "Lakeview",
                onEdit = { clicks += "edit" },
                onDeleteConfirmed = { clicks += "delete" },
                onCreateLottery = { clicks += "lottery" },
                onViewBookings = { clicks += "bookings" }
            ) {}
        }

        composeTestRule.onNodeWithText("Edit").performClick()
        composeTestRule.onNodeWithText("Create lottery").performClick()
        composeTestRule.onNodeWithText("View bookings").performClick()
        assertEquals(listOf("edit", "lottery", "bookings"), clicks)
    }

    @Test
    fun details_delete_asksForConfirmation_andCancelKeepsCampsite() {
        var deleted = false
        composeTestRule.setContent {
            CampsiteActionsSection(
                isOwner = true,
                campsiteName = "Lakeview",
                onEdit = {},
                onDeleteConfirmed = { deleted = true },
                onCreateLottery = {},
                onViewBookings = {}
            ) {}
        }

        composeTestRule.onNodeWithText("Delete").performClick()

        composeTestRule.onNodeWithText("Delete campsite?").assertIsDisplayed()
        assertFalse("must not delete before confirming", deleted)

        composeTestRule.onNodeWithText("Cancel").performClick()
        composeTestRule.onNodeWithText("Delete campsite?").assertDoesNotExist()
        assertFalse(deleted)
    }

    @Test
    fun details_delete_confirmed_deletes() {
        var deleted = false
        composeTestRule.setContent {
            CampsiteActionsSection(
                isOwner = true,
                campsiteName = "Lakeview",
                onEdit = {},
                onDeleteConfirmed = { deleted = true },
                onCreateLottery = {},
                onViewBookings = {}
            ) {}
        }

        composeTestRule.onNodeWithText("Delete").performClick()
        composeTestRule.onNodeWithText("Delete campsite").performClick()

        assertTrue(deleted)
        composeTestRule.onNodeWithText("Delete campsite?").assertDoesNotExist()
    }
    // ---- QR Code generator ----
    @Test
    fun verifyQRCodeGenerator(){
        val bits = IntArray(625)
        val campSiteIds = mutableListOf<String>(
            "xHT7dAXc29dvLAl3wWAy",
            "zh61vEFH3WLFwyZPPimj",
            "yqmhwf8WnL1BemoCqsPx",
            "y93gUgZrK7t1eri0M2vL",
            "y2ogs7vIrVtIid2MwT5A",
            "wucb1Dz1ejGC8DCZSFp4",
            "fDZyBC0inuhJbAd51hd8",
            "dE23Py1QJZwzyQbvvpN7",
            "a1KtcgYZUYgzf1odTEjg",
            "WPdMtRNi6TJib2px7g6j",
            "VFmuxadQZf04avp6cTS1",
            "Sws3dIlm7tXaLV3GKijh",
            "QxMpgjxmSMixBqho340O",
            "G8CA53kQ6TuCTSPe6BFl",
            "FJcxM3RTo5vWwmAECMct",
            "BJkBg9PcPABt1Cydpewa",
            "BCIF07X22nSkw7njINLk",
            "AC7JDimIUY32HJvJJM03",
            "0E430jg7t9LYTzLdRpCQ"
        )
        for (i in campSiteIds) {
            generateQrCode(i).getPixels(bits, 0, 25, 0, 0, 25, 25)
            assertEquals(
                i, MultiFormatReader().decode(
                    BinaryBitmap(
                        HybridBinarizer(
                            RGBLuminanceSource(
                                25, 25, bits
                            )
                        )
                    )
                ).text
            ) //uses zxing's decoder to verify
        }
    }


    // ---- Create lottery ----

    @Test
    fun createLottery_emptySubmission_showsError() {
        composeTestRule.setContent {
            OwnerScreenCreateLottery(
                lotteryRepository = LotteryRepository(),
                campsiteRepository = CampsiteRepository(),
                onNavigateBack = {}
            )
        }

        composeTestRule.onNode(hasText("Create Lottery").and(hasClickAction())).performScrollTo().performClick()

        // the message is at the top of the form, above the button we scrolled to
        composeTestRule.onNodeWithText("Please fill in all required fields.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun createLottery_preselectedCampsite_stillRequiresDates() {
        composeTestRule.setContent {
            OwnerScreenCreateLottery(
                lotteryRepository = LotteryRepository(),
                campsiteRepository = CampsiteRepository(),
                onNavigateBack = {},
                initialCampsiteId = "some-campsite-id"
            )
        }

        composeTestRule.onNode(hasText("Create Lottery").and(hasClickAction())).performScrollTo().performClick()

        // the message is at the top of the form, above the button we scrolled to
        composeTestRule.onNodeWithText("Please fill in all required fields.").performScrollTo().assertIsDisplayed()
    }

    // ---- Profile: My campsites, hosting entries, admin gating ----

    @Test
    fun profile_admin_seesAdminEntry() {
        var adminClicked = false
        composeTestRule.setContent {
            ProfileScreen(userId = "testUserId", isAdmin = true, onAdminClick = { adminClicked = true })
        }

        composeTestRule.onNodeWithText("Admin tools").performScrollTo().assertIsDisplayed()
        // the profile loads from Firestore and shifts the layout, so click via the semantics action
        composeTestRule.onNodeWithText("Admin tools").performScrollTo().performSemanticsAction(
            androidx.compose.ui.semantics.SemanticsActions.OnClick
        )
        assertTrue(adminClicked)
    }

    @Test
    fun profile_nonAdmin_seesManagerEntry_butNoAdminEntry() {
        composeTestRule.setContent {
            ProfileScreen(userId = "testUserId", isAdmin = false)
        }

        composeTestRule.onNodeWithText("Manage campsites, lotteries, and bookings").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Admin tools").assertDoesNotExist()
        composeTestRule.onNodeWithText("Admin", substring = true, ignoreCase = true).assertDoesNotExist()
    }

    @Test
    fun profile_managerEntry_countsMyCampsites_andOpensManagerMode() {
        var manager = false
        composeTestRule.setContent {
            ProfileScreen(
                userId = "testUserId",
                myCampsites = listOf(
                    Campsite(id = "c1", name = "Lakeview", ownerId = "testUserId"),
                    Campsite(id = "c2", name = "Pine Ridge", ownerId = "testUserId")
                ),
                onManagerModeClick = { manager = true }
            )
        }

        composeTestRule.onNodeWithText("2 campsites listed").performScrollTo()
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        assertTrue(manager)
    }

    @Test
    fun profile_oneCampsite_usesSingular() {
        composeTestRule.setContent {
            ProfileScreen(userId = "testUserId", myCampsites = listOf(Campsite(id = "c1", name = "Lakeview")))
        }
        composeTestRule.onNodeWithText("1 campsite listed").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun profile_listsMyLotteries_underBookings_andOpensLotteryDetails() {
        var openedLottery: String? = null
        var openedCampsite: String? = null
        val sites = listOf(
            Campsite(id = "c1", name = "Lakeview", ownerId = "testUserId"),
            Campsite(id = "c2", name = "Pine Ridge", ownerId = "testUserId")
        )
        composeTestRule.setContent {
            androidx.compose.foundation.layout.Column {
                ProfileHostingSection(
                    myCampsites = sites,
                    onCampsiteClick = { openedCampsite = it },
                    onOwnerBookingsClick = {},
                    onAddCampsiteClick = {},
                    myLotteries = listOf(Lottery(id = "l1", campsiteIds = listOf("c1", "c2"))),
                    onLotteryClick = { openedLottery = it }
                )
            }
        }

        composeTestRule.onNodeWithText("My lotteries", ignoreCase = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Lakeview, Pine Ridge").performClick()
        // a lottery opens its own details page, not one of its campsites
        assertEquals("l1", openedLottery)
        assertNull(openedCampsite)
    }

    @Test
    fun profile_noLotteries_showsEmptyState() {
        composeTestRule.setContent {
            androidx.compose.foundation.layout.Column {
                ProfileHostingSection(
                    myCampsites = emptyList(),
                    onCampsiteClick = {},
                    onOwnerBookingsClick = {},
                    onAddCampsiteClick = {}
                )
            }
        }

        composeTestRule.onNodeWithText("You haven't created a lottery yet.").assertIsDisplayed()
    }

    // ---- Admin route guard ----

    @Test
    fun adminGate_nonAdmin_redirects_andHidesContent() {
        var redirected = false
        composeTestRule.setContent {
            AdminGate(isAdmin = false, onDenied = { redirected = true }) {
                Text("Admin tools")
            }
        }

        composeTestRule.waitForIdle()
        assertTrue(redirected)
        composeTestRule.onNodeWithText("Admin tools").assertDoesNotExist()
    }

    @Test
    fun adminGate_roleLoading_rendersNoAdminContent() {
        var redirected = false
        composeTestRule.setContent {
            AdminGate(isAdmin = null, onDenied = { redirected = true }) {
                Text("Admin tools")
            }
        }

        composeTestRule.onNodeWithTag("adminGateLoading").assertExists()
        composeTestRule.onNodeWithText("Admin tools").assertDoesNotExist()
        assertFalse(redirected)
    }

    @Test
    fun adminGate_admin_rendersContent() {
        var redirected = false
        composeTestRule.setContent {
            AdminGate(isAdmin = true, onDenied = { redirected = true }) {
                Text("Admin tools")
            }
        }

        composeTestRule.onNodeWithText("Admin tools").assertIsDisplayed()
        assertFalse(redirected)
    }

    // ---- shared helpers ----

    private val isTabRole = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    private fun localMillis(y: Int, m: Int, d: Int, h: Int = 0): Long =
        Calendar.getInstance().apply { clear(); set(y, m - 1, d, h, 0) }.timeInMillis

    private fun daysFromNow(days: Int) = Timestamp(Date(System.currentTimeMillis() + days * 24L * 60 * 60 * 1000))

    // ==== Guest flow ====

    @Test
    fun explore_qrSearch_isLabelledAndClickable() {
        composeTestRule.setContent { SearchScreen(onCampsiteClick = {}) }
        composeTestRule.onNodeWithContentDescription("Search via QR Code").assertIsDisplayed().assertHasClickAction()
    }

    @Test
    fun campsiteRow_showsTheCampsite_andOpensIt() {
        var clicked = false
        composeTestRule.setContent {
            CampsiteRow(
                campsite = Campsite(
                    id = "c1", name = "Lakeview", location = "Jasper", occupancyLimit = 6,
                    tags = listOf("wifi", "pets"), imageUrls = listOf("https://example.com/a.jpg", "https://example.com/b.jpg")
                ),
                onClick = { clicked = true }
            )
        }

        composeTestRule.onNodeWithText("Lakeview").assertIsDisplayed()
        composeTestRule.onNodeWithText("Jasper").assertIsDisplayed()
        composeTestRule.onNodeWithText("Tags: wifi, pets").assertIsDisplayed()
        composeTestRule.onNodeWithText("Guests Limit: 6").assertIsDisplayed()
        // a campsite with rating 0.0 has no reviews yet
        composeTestRule.onNodeWithText("No reviews").assertIsDisplayed()
        composeTestRule.onNodeWithText("+1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Lakeview").performClick()
        assertTrue(clicked)
    }

    @Test
    fun campsitePhotos_emptyStates() {
        composeTestRule.setContent {
            androidx.compose.foundation.layout.Column {
                CampsiteImageCarousel(imageUrls = emptyList())
                CampsiteThumbnail(imageUrl = null)
            }
        }
        composeTestRule.onNodeWithText("No photos yet").assertIsDisplayed()
        composeTestRule.onNodeWithText("No photo").assertIsDisplayed()
    }

    @Test
    fun qrCode_isShownWithALabel() {
        composeTestRule.setContent { displayQrCode("aB3dE5fG7hJ9kL1mN2pQ") }
        composeTestRule.onNodeWithContentDescription("QR Code").assertIsDisplayed()
    }

    @Test
    fun lotteryListItem_showsRegistrationAndBooking_andOpens() {
        var clicked = false
        composeTestRule.setContent {
            LotteryListItem(lottery = Lottery(id = "l1"), onClick = { clicked = true })
        }
        // no dates: registration counts as closed and booking dates are not set
        composeTestRule.onNodeWithText("Registration closed").assertIsDisplayed()
        composeTestRule.onNodeWithText("Booking Not set – Not set").assertIsDisplayed()
        composeTestRule.onNodeWithText("Registration closed").performClick()
        assertTrue(clicked)
    }

    @Test
    fun chooseCampsite_availableSitesCanBeChosen_fullOnesCant_andDeclineWorks() {
        var chosen: String? = null
        var declined = false
        val lottery = Lottery(bookingStartDate = daysFromNow(1), bookingEndDate = daysFromNow(3))
        composeTestRule.setContent {
            ChooseCampsiteDialog(
                lottery = lottery,
                campsites = listOf(
                    Campsite(id = "c1", name = "Lakeview", location = "Jasper", occupancyLimit = 4),
                    Campsite(id = "c2", name = "Pine Ridge", occupancyLimit = 2)
                ),
                // every day at Pine Ridge is taken
                bookedDates = mapOf("c2" to listOf(0L to Long.MAX_VALUE)),
                onDismiss = {},
                onChoose = { chosen = it.id },
                onDecline = { declined = true }
            )
        }

        composeTestRule.onNodeWithText("You won a lottery with 2 campsites", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("No dates available").assertIsDisplayed()
        // only Lakeview has a Choose dates button
        composeTestRule.onAllNodesWithText("Choose dates").assertCountEquals(1)
        composeTestRule.onNodeWithText("Choose dates").performClick()
        assertEquals("c1", chosen)
        composeTestRule.onNodeWithText("Decline reservation").performClick()
        assertTrue(declined)
    }

    @Test
    fun claimDates_nextValidatesDatesThenGuests_thenContinues() {
        var next: PendingClaim? = null
        val start = localMillis(2030, 6, 3)
        val end = localMillis(2030, 6, 5, 23)
        composeTestRule.setContent {
            ClaimSpotDialog(
                lottery = Lottery(),
                campsiteName = "Lakeview",
                bookedDates = emptyList(),
                initial = PendingClaim(start, end, 1),
                onDismiss = {},
                onNext = { claim, _ -> next = claim }
            )
        }

        composeTestRule.onNodeWithText("Pick your dates at Lakeview").assertIsDisplayed()
        composeTestRule.onNode(hasSetTextAction()).performTextReplacement("0")
        composeTestRule.onNodeWithTag("claimNextButton").performClick()
        // below the calendar, so it may be outside the dialog's visible area
        composeTestRule.onNodeWithText("Enter the number of guests").assertExists()
        assertNull(next)

        composeTestRule.onNode(hasSetTextAction()).performTextReplacement("3")
        composeTestRule.onNodeWithTag("claimNextButton").performClick()
        assertEquals(3, next?.guests)
        assertEquals(start, next?.startMillis)
    }

    @Test
    fun claimDates_noDatesPicked_blocksNext() {
        var called = false
        composeTestRule.setContent {
            ClaimSpotDialog(
                lottery = Lottery(),
                campsiteName = "Lakeview",
                bookedDates = emptyList(),
                onDismiss = {},
                onNext = { _, _ -> called = true }
            )
        }
        composeTestRule.onNodeWithTag("claimNextButton").performClick()
        composeTestRule.onNodeWithText("Pick your start and end dates").assertExists()
        assertFalse(called)
    }

    @Test
    fun rulesAgreement_noRealRules_showsNothing() {
        composeTestRule.setContent {
            RulesAgreement(rules = listOf(" ", ""), accepted = false, onAcceptedChange = {})
        }
        composeTestRule.onNodeWithText("Campsite rules & policies").assertDoesNotExist()
        composeTestRule.onNodeWithTag("acceptRulesCheckbox").assertDoesNotExist()
    }

    @Test
    fun rulesAgreement_checkboxOrLabelToggles() {
        var accepted by mutableStateOf(false)
        composeTestRule.setContent {
            RulesAgreement(rules = listOf(" No pets "), accepted = accepted, onAcceptedChange = { accepted = it })
        }
        // shown trimmed
        composeTestRule.onNodeWithText("• No pets").assertIsDisplayed()
        composeTestRule.onNodeWithTag("acceptRulesCheckbox").assertIsOff()
        composeTestRule.onNodeWithText("I have read and agree to the campsite rules and policies").performClick()
        composeTestRule.onNodeWithTag("acceptRulesCheckbox").assertIsOn()
        composeTestRule.onNodeWithTag("acceptRulesCheckbox").performClick()
        composeTestRule.onNodeWithTag("acceptRulesCheckbox").assertIsOff()
    }

    @Test
    fun rulesStep_acceptStaysDisabledUntilTicked() {
        var accepted = false
        var back = false
        composeTestRule.setContent {
            CampsiteRulesDialog(
                campsiteName = "Lakeview",
                rules = listOf("No pets", "Quiet hours 10pm-7am"),
                onAccept = { accepted = true },
                onBack = { back = true }
            )
        }

        composeTestRule.onNodeWithTag("acceptRulesButton").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("acceptRulesCheckbox").performClick()
        composeTestRule.onNodeWithTag("acceptRulesButton").assertIsEnabled().performClick()
        assertTrue(accepted)
        composeTestRule.onNodeWithText("Back").performClick()
        assertTrue(back)
    }

    private val claim = PendingClaim(
        startMillis = Calendar.getInstance().apply { clear(); set(2030, 2, 3) }.timeInMillis,
        endMillis = Calendar.getInstance().apply { clear(); set(2030, 2, 5, 23, 0) }.timeInMillis,
        guests = 2
    )

    @Test
    fun recap_showsTheReservation_andConfirms() {
        var confirmed = false
        composeTestRule.setContent {
            ReservationRecapDialog(
                campsite = Campsite(name = "Lakeview", location = "Jasper"),
                claim = claim,
                rulesAccepted = true,
                claiming = false,
                error = null,
                onBack = {},
                onConfirm = { confirmed = true }
            )
        }

        composeTestRule.onNodeWithText("Lakeview").assertIsDisplayed()
        composeTestRule.onNodeWithText("Jasper").assertIsDisplayed()
        composeTestRule.onNodeWithText(formatClaimDates(claim)).assertIsDisplayed()
        composeTestRule.onNodeWithText("Nights").assertIsDisplayed()
        composeTestRule.onNodeWithText("Accepted").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirmReservationButton").performClick()
        assertTrue(confirmed)
    }

    @Test
    fun recap_whileConfirming_locksButtons_andShowsTheError() {
        composeTestRule.setContent {
            ReservationRecapDialog(
                campsite = Campsite(name = "Lakeview"),
                claim = claim.copy(endMillis = claim.startMillis),
                rulesAccepted = false,
                claiming = true,
                error = "All spots have been claimed by other winners",
                onBack = {},
                onConfirm = {}
            )
        }

        composeTestRule.onNodeWithTag("confirmReservationButton").assertIsNotEnabled()
        composeTestRule.onNodeWithText("Confirming...").assertIsDisplayed()
        composeTestRule.onNodeWithText("Back").assertIsNotEnabled()
        composeTestRule.onNodeWithText("All spots have been claimed by other winners").assertIsDisplayed()
        // single day, no rules: those rows are left out
        composeTestRule.onNodeWithText("Nights").assertDoesNotExist()
        composeTestRule.onNodeWithText("Campsite rules").assertDoesNotExist()
    }

    private val reservation = Reservation(
        id = "r1",
        campsiteName = "Lakeview",
        location = "Jasper",
        startDate = Timestamp(Date(localMillis(2030, 3, 3))),
        endDate = Timestamp(Date(localMillis(2030, 3, 5))),
        guests = 2
    )

    @Test
    fun confirmation_showsTheBooking_rulesNote_andGoesHome() {
        var home = false
        composeTestRule.setContent {
            ConfirmationScreen(reservation = reservation.copy(rulesAccepted = true), onHome = { home = true })
        }

        composeTestRule.onNodeWithText("Reservation Confirmed!").assertIsDisplayed()
        composeTestRule.onNodeWithText("Confirmation #: r1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Campsite: Lakeview").assertIsDisplayed()
        composeTestRule.onNodeWithText("Guests: 2").assertIsDisplayed()
        composeTestRule.onNodeWithText("Campsite rules agreed to").assertIsDisplayed()
        composeTestRule.onNodeWithText("Download CSV").assertHasClickAction()
        composeTestRule.onNodeWithText("Home").performClick()
        assertTrue(home)
    }

    @Test
    fun confirmation_noRules_noRulesNote() {
        composeTestRule.setContent { ConfirmationScreen(reservation = reservation) }
        composeTestRule.onNodeWithText("Campsite rules agreed to", substring = true).assertDoesNotExist()
    }

    @Test
    fun cancellation_showsTheBooking_andGoesHome() {
        var home = false
        composeTestRule.setContent { CancellationScreen(reservation = reservation, onHome = { home = true }) }

        composeTestRule.onNodeWithText("Reservation Cancelled").assertIsDisplayed()
        composeTestRule.onNodeWithText("Confirmation #: r1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Download CSV").assertHasClickAction()
        composeTestRule.onNodeWithText("Home").performClick()
        assertTrue(home)
    }

    @Test
    fun lotteryInvitations_noneShowsNothing() {
        composeTestRule.setContent {
            LotteryInvitationsSection(invites = emptyList(), onAccept = {}, onDecline = {})
        }
        composeTestRule.onNodeWithText("invited you", substring = true).assertDoesNotExist()
    }

    @Test
    fun lotteryInvitations_acceptAndDeclineTheRightInvite() {
        val answered = mutableListOf<String>()
        composeTestRule.setContent {
            LotteryInvitationsSection(
                invites = listOf(LotteryInvite(id = "i1", lotteryId = "l1", fromOwnerId = "owner-x", toOwnerId = "me")),
                onAccept = { answered += "accept:${it.id}" },
                onDecline = { answered += "decline:${it.id}" }
            )
        }
        composeTestRule.onNodeWithText("invited you to add your campsites to their lottery", substring = true)
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Accept").performClick()
        composeTestRule.onNodeWithText("Decline").performClick()
        assertEquals(listOf("accept:i1", "decline:i1"), answered)
    }

    // ==== Owner flow ====

    @Test
    fun addCampsite_badOccupancy_showsError_andHasRulesAndPhotos() {
        composeTestRule.setContent {
            OwnerScreenAddCampsite(repository = CampsiteRepository(), onNavigateBack = {})
        }

        composeTestRule.onNodeWithText("Add photos").performScrollTo().assertHasClickAction()
        composeTestRule.onNodeWithText("Rules & Policies (Optional)").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithText("Campsite Name *").performScrollTo().performTextInput("Lakeview")
        composeTestRule.onNodeWithText("Location (Map location) *").performScrollTo().performTextInput("Jasper")
        composeTestRule.onNodeWithText("Description (Amenities) *").performScrollTo().performTextInput("Fire pits")
        for (occupancy in listOf("0", "four")) {
            composeTestRule.onNodeWithText("Maximum Occupancy *").performScrollTo().performTextReplacement(occupancy)
            composeTestRule.onNodeWithText("Save Campsite").performScrollTo().performClick()
            composeTestRule.onNodeWithText("Please enter a valid occupancy number.").performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun rulesEditor_addsTrimmedRules_blocksBlank_andRemoves() {
        val rules = mutableStateListOf<String>()
        composeTestRule.setContent {
            CampsiteRulesEditor(rules = rules.toList(), onRulesChange = { rules.clear(); rules.addAll(it) })
        }

        composeTestRule.onNodeWithTag("addRuleButton").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("newRuleField").performTextInput("   ")
        composeTestRule.onNodeWithTag("addRuleButton").assertIsNotEnabled()

        composeTestRule.onNodeWithTag("newRuleField").performTextReplacement("  No pets ")
        composeTestRule.onNodeWithTag("addRuleButton").performClick()
        composeTestRule.onNodeWithTag("newRuleField").performTextInput("Quiet hours")
        composeTestRule.onNodeWithTag("addRuleButton").performClick()
        assertEquals(listOf("No pets", "Quiet hours"), rules.toList())
        composeTestRule.onNodeWithText("1. No pets").assertIsDisplayed()
        // the field is cleared after adding
        composeTestRule.onNodeWithTag("addRuleButton").assertIsNotEnabled()

        composeTestRule.onNodeWithTag("removeRule0").performClick()
        assertEquals(listOf("Quiet hours"), rules.toList())
        composeTestRule.onNodeWithText("1. Quiet hours").assertIsDisplayed()
    }

    @Test
    fun rulesEditor_disabled_locksEverything() {
        composeTestRule.setContent {
            CampsiteRulesEditor(rules = listOf("No pets"), onRulesChange = {}, enabled = false)
        }
        composeTestRule.onNodeWithTag("newRuleField").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("removeRule0").assertIsNotEnabled()
    }

    @Test
    fun imagePicker_showsCount_andRemovesThePhotoTapped() {
        val removed = mutableListOf<String>()
        composeTestRule.setContent {
            CampsiteImagePicker(
                existingUrls = listOf("https://example.com/a.jpg"),
                newImages = emptyList(),
                onAddImages = {},
                onRemoveExisting = { removed += it },
                onRemoveNew = {}
            )
        }
        composeTestRule.onNodeWithText("Photos (1)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Add photos").assertHasClickAction()
        composeTestRule.onNodeWithText("✕").performClick()
        assertEquals(listOf("https://example.com/a.jpg"), removed)
    }

    @Test
    fun imagePicker_noPhotos_explainsTheyAreOptional() {
        composeTestRule.setContent {
            CampsiteImagePicker(existingUrls = emptyList(), newImages = emptyList(), onAddImages = {}, onRemoveExisting = {}, onRemoveNew = {})
        }
        composeTestRule.onNodeWithText("Photos (optional)").assertIsDisplayed()
        composeTestRule.onNodeWithText("No photos added. You can add some now or later.").assertIsDisplayed()
    }

    @Test
    fun campsitePicker_tappingTheRowToggles() {
        var checked by mutableStateOf(false)
        composeTestRule.setContent {
            CampsitePickerRow(
                site = Campsite(name = "Lakeview", location = "Jasper", occupancyLimit = 1),
                checked = checked,
                onToggle = { checked = !checked }
            )
        }
        composeTestRule.onNodeWithText("Jasper · Max 1 guest").assertIsDisplayed()
        composeTestRule.onNode(isToggleable()).assertIsOff()
        composeTestRule.onNodeWithText("Lakeview").performClick()
        composeTestRule.onNode(isToggleable()).assertIsOn()
    }

    @Test
    fun dateRangeField_showsTheDays_andCancelKeepsThem() {
        var changed = false
        var start by mutableStateOf("")
        composeTestRule.setContent {
            LotteryDateRangeField(
                pickerTitle = "Registration window",
                start = start,
                end = "",
                firstSelectableDay = null,
                onChange = { _, _ -> changed = true }
            )
        }

        composeTestRule.onAllNodesWithText("Not set").assertCountEquals(2)
        composeTestRule.onNodeWithText("Choose dates").assertIsDisplayed()

        start = "2030-12-01"
        composeTestRule.onNodeWithText("Change dates").performClick()
        composeTestRule.onNodeWithText("Registration window").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cancel").performClick()
        composeTestRule.onNodeWithText("Registration window").assertDoesNotExist()
        assertFalse(changed)
    }

    @Test
    fun ownerSites_listsCampsites_opensThem_andRegistersNew() {
        var opened: String? = null
        var add = false
        composeTestRule.setContent {
            OwnerSitesScreen(
                myCampsites = listOf(Campsite(id = "c1", name = "Lakeview", location = "Jasper")),
                onCampsiteClick = { opened = it },
                onAddCampsiteClick = { add = true }
            )
        }
        composeTestRule.onNodeWithText("1 campsite").assertIsDisplayed()
        composeTestRule.onNodeWithText("Lakeview").performClick()
        assertEquals("c1", opened)
        composeTestRule.onNodeWithText("+ Register campsite").performClick()
        assertTrue(add)
    }

    @Test
    fun ownerSites_empty() {
        composeTestRule.setContent {
            OwnerSitesScreen(myCampsites = emptyList(), onCampsiteClick = {}, onAddCampsiteClick = {})
        }
        composeTestRule.onNodeWithText("You haven't listed any campsites yet.").assertIsDisplayed()
        composeTestRule.onNodeWithText("0 campsites").assertIsDisplayed()
    }

    @Test
    fun ownerLotteries_listsLotteries_andEachActionWorks() {
        val clicks = mutableListOf<String>()
        composeTestRule.setContent {
            OwnerLotteriesScreen(
                myLotteries = listOf(Lottery(id = "l1", campsiteIds = listOf("c1"), status = "drawn")),
                myCampsites = listOf(Campsite(id = "c1", name = "Lakeview")),
                onLotteryClick = { clicks += "lottery:$it" },
                onCreateLotteryClick = { clicks += "create" },
                onSentNotificationsClick = { clicks += "sent" }
            )
        }
        composeTestRule.onNodeWithText("Draw complete").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Lakeview", substring = true)[0].performClick()
        composeTestRule.onNodeWithText("+ Create lottery").performClick()
        composeTestRule.onNodeWithText("Sent Notifications").performClick()
        assertEquals(listOf("lottery:l1", "create", "sent"), clicks)
    }

    @Test
    fun ownerLotteries_empty() {
        composeTestRule.setContent {
            OwnerLotteriesScreen(myLotteries = emptyList(), myCampsites = emptyList(), onLotteryClick = {}, onCreateLotteryClick = {})
        }
        composeTestRule.onNodeWithText("You haven't created any lotteries yet.").assertIsDisplayed()
    }

    @Test
    fun ownerBottomBar_eachTab_isATab_selectedOnlyWhenCurrent_andCallsItsCallback() {
        val labels = mapOf(OwnerTab.Sites to "Sites", OwnerTab.Lotteries to "Lotteries", OwnerTab.Bookings to "Bookings")
        var selected by mutableStateOf(OwnerTab.Sites)
        val clicks = mutableListOf<OwnerTab>()
        composeTestRule.setContent {
            ToastyOwnerBottomBar(
                selected = selected,
                onSitesClick = { clicks += OwnerTab.Sites },
                onLotteriesClick = { clicks += OwnerTab.Lotteries },
                onBookingsClick = { clicks += OwnerTab.Bookings }
            )
        }

        for (tab in OwnerTab.values()) {
            selected = tab
            composeTestRule.waitForIdle()
            for ((other, label) in labels) {
                val node = composeTestRule.onNodeWithText(label)
                node.assert(isTabRole).assertHasClickAction()
                if (other == tab) node.assertIsSelected() else node.assertIsNotSelected()
            }
            composeTestRule.onNodeWithText(labels.getValue(tab)).performClick()
        }
        assertEquals(OwnerTab.values().toList(), clicks)
    }

    @Test
    fun ownerActions_whileDeleting_deleteIsLocked_andErrorShows() {
        composeTestRule.setContent {
            CampsiteActionsSection(
                isOwner = true,
                campsiteName = "Lakeview",
                onEdit = {},
                onDeleteConfirmed = {},
                onCreateLottery = {},
                onViewBookings = {},
                deleting = true,
                deleteError = "Could not delete: offline"
            ) {}
        }
        composeTestRule.onNodeWithText("Delete").assertIsNotEnabled()
        composeTestRule.onNodeWithText("Could not delete: offline").assertIsDisplayed()
    }

    // ==== Admin flow ====

    @Test
    fun adminDashboard_listsEveryAdminTool() {
        composeTestRule.setContent { AdminDashboardScreen(navController = rememberNavController()) }
        for (title in listOf(
            "Registered Campsites", "User Profiles", "Uploaded Images",
            "User Reviews", "Notification Logs", "Message Logs"
        )) {
            composeTestRule.onNodeWithText(title).performScrollTo().assertIsDisplayed().assertHasClickAction()
        }
    }

    @Test
    fun destructiveDialog_confirmAndDismiss() {
        val clicks = mutableListOf<String>()
        composeTestRule.setContent {
            ConfirmDestructiveDialog(
                title = "Remove profile?",
                message = "This can't be undone.",
                confirmLabel = "Remove",
                onConfirm = { clicks += "confirm" },
                onDismiss = { clicks += "dismiss" }
            )
        }
        composeTestRule.onNodeWithText("Remove profile?").assertIsDisplayed()
        composeTestRule.onNodeWithText("This can't be undone.").assertIsDisplayed()
        composeTestRule.onNodeWithText("Remove").performClick()
        composeTestRule.onNodeWithText("Cancel").performClick()
        assertEquals(listOf("confirm", "dismiss"), clicks)
    }

    @Test
    fun destructiveDialog_working_locksBothButtons() {
        composeTestRule.setContent {
            ConfirmDestructiveDialog(
                title = "Remove profile?", message = "", confirmLabel = "Remove",
                onConfirm = {}, onDismiss = {}, working = true
            )
        }
        composeTestRule.onNodeWithText("Working...").assertIsNotEnabled()
        composeTestRule.onNodeWithText("Remove").assertDoesNotExist()
        composeTestRule.onNodeWithText("Cancel").assertIsNotEnabled()
    }

    // ==== Shared components ====

    @Test
    fun navRow_showsSubtitle_andOpens() {
        var clicked = false
        composeTestRule.setContent {
            ToastyNavRow(title = "Bookings for my campsites", subtitle = "2 upcoming", onClick = { clicked = true })
        }
        composeTestRule.onNodeWithText("2 upcoming").assertIsDisplayed()
        composeTestRule.onNodeWithText("Bookings for my campsites").performClick()
        assertTrue(clicked)
    }

    // ---- Accessibility mode ----

    @Test
    fun profileScreen_accessibilityRow_callsCallback() {
        var opened = false
        composeTestRule.setContent {
            ProfileScreen(userId = "testUserId", onAccessibilityClick = { opened = true })
        }

        composeTestRule.onNodeWithText("Accessibility mode").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Accessibility mode").performScrollTo().performSemanticsAction(
            androidx.compose.ui.semantics.SemanticsActions.OnClick
        )
        assertTrue(opened)
    }

    @Test
    fun accessibilityScreen_selectColorBlindMode_callsOnSettingsChange() {
        var latest = AccessibilitySettings()
        composeTestRule.setContent {
            var settings by remember { mutableStateOf(AccessibilitySettings()) }
            AccessibilityScreen(
                settings = settings,
                onSettingsChange = { settings = it; latest = it },
                onReset = {},
                onBack = {}
            )
        }

        composeTestRule.onNodeWithTag("colorBlind_Off").assertIsSelected()
        composeTestRule.onNodeWithTag("colorBlind_RedGreen").performClick()
        composeTestRule.onNodeWithTag("colorBlind_RedGreen").assertIsSelected()
        composeTestRule.onNodeWithTag("colorBlind_Off").assertIsNotSelected()
        assertEquals(ColorBlindMode.RedGreen, latest.colorBlindMode)
    }

    @Test
    fun accessibilityScreen_dragFontSlider_callsOnSettingsChange() {
        var latest = AccessibilitySettings()
        composeTestRule.setContent {
            var settings by remember { mutableStateOf(AccessibilitySettings()) }
            AccessibilityScreen(
                settings = settings,
                onSettingsChange = { settings = it; latest = it },
                onReset = {},
                onBack = {}
            )
        }

        composeTestRule.onNodeWithTag("fontSlider").performScrollTo()
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { it(1.5f) }
        assertEquals(AccessibilitySettings.MAX_SCALE, latest.fontScale)
        assertEquals(1f, latest.buttonScale)
        composeTestRule.onNodeWithText("150%").assertIsDisplayed()
    }

    @Test
    fun accessibilityScreen_resetAndBack_callTheirCallbacks() {
        var reset = false
        var back = false
        composeTestRule.setContent {
            AccessibilityScreen(
                settings = AccessibilitySettings(fontScale = 1.3f),
                onSettingsChange = {},
                onReset = { reset = true },
                onBack = { back = true }
            )
        }

        composeTestRule.onNodeWithText("Reset to defaults").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Back").performClick()
        assertTrue(reset)
        assertTrue(back)
    }

    @Test
    fun toastyButton_growsWithButtonScale() {
        composeTestRule.setContent {
            ToastyTravelToolsTheme(accessibility = AccessibilitySettings(buttonScale = 1.5f)) {
                ToastyButton(onClick = {}, modifier = Modifier.testTag("bigButton")) { Text("Go") }
            }
        }

        // M3 buttons are at least 40dp tall; at 1.5x they must be at least 60dp
        composeTestRule.onNodeWithTag("bigButton").assertHeightIsAtLeast(60.dp)
    }
}
