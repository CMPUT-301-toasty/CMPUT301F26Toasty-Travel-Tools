/*
ProfileScreen.kt

Purpose: One of the screens the user can access, and it allows you to view your information, turn
off/on notifications, view app policy, edit information, and delete profile.

Issues:
 - delete profile button should come with some type of confirmation because you cannot undo it and
 it is really easy to accidently delete your profile
 */

package com.example.toastytraveltools.view

import com.example.toastytraveltools.view.components.ConfirmDestructiveDialog
import com.example.toastytraveltools.view.components.MainTab
import com.example.toastytraveltools.view.components.ToastyMainBottomBar
import com.example.toastytraveltools.view.components.ToastyNavRow
import com.example.toastytraveltools.view.components.ToastySectionLabel
import com.example.toastytraveltools.model.Campsite
import com.example.toastytraveltools.model.Lottery
import androidx.compose.runtime.DisposableEffect
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults

import android.provider.Settings
import android.util.Patterns
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.toastytraveltools.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.google.firebase.storage.FirebaseStorage
import com.example.toastytraveltools.controller.LotteryRepository
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Card
import androidx.compose.runtime.mutableStateMapOf
import com.example.toastytraveltools.model.LotteryInvite
import com.example.toastytraveltools.view.components.ToastyButton
import com.example.toastytraveltools.view.components.ToastyOutlinedButton
import com.example.toastytraveltools.view.components.ToastyTextButton
import com.example.toastytraveltools.view.theme.component
import com.example.toastytraveltools.view.theme.componentScaled
/**
 * ProfileScreen.kt
 *
 * Purpose:
 * Displays and manages entrant profile information and preferences.
 *
 * Design:
 * Uses Jetpack Compose for the interface and Firebase Firestore
 * for loading and saving profile information.
 *
 * Outstanding issues:
 * Profile deletion currently does not automatically navigate away
 * from the screen.
 */

/**
 * Checks whether a profile name is valid.
 *
 * @param name Name entered by the user.
 * @return "Name cannot be empty" if the name is empty or whitespace only, otherwise null.
 */
fun validateName(name: String): String? =
    if (name.isBlank()) "Name cannot be empty" else null
/**
 * Validates an email address using Android's [Patterns.EMAIL_ADDRESS].
 *
 * @param email Email address entered by the user; surrounding whitespace is ignored.
 * @return "Email cannot be empty" if blank, "Enter a valid email address" if it doesn't match
 *   the pattern, otherwise null.
 */
fun validateEmail(email: String): String? = when {
    email.isBlank() -> "Email cannot be empty"
    !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() -> "Enter a valid email address"
    else -> null
}
/**
 * Validates a phone number using Android's [Patterns.PHONE] and a length of 10 to 15 characters.
 *
 * @param phone Phone number entered by the user. The pattern check ignores surrounding
 *   whitespace, but the length check counts every character as typed, including spaces,
 *   dashes and brackets.
 * @return "Phone number cannot be empty" if blank, "Enter a valid phone number" if it doesn't
 *   match the pattern or its length is outside 10..15, otherwise null.
 */
fun validatePhone(phone: String): String? = when {
    phone.isBlank() -> "Phone number cannot be empty"
    !Patterns.PHONE.matcher(phone.trim()).matches() -> "Enter a valid phone number"
    phone.count() !in 10..15 -> "Enter a valid phone number"
    else -> null
}
/**
 * Updates the notification preference for an entrant in Firestore, merged into the profile
 * (creating the document if needed).
 *
 * @param userId ID of the entrant.
 * @param enabled Whether notifications should be enabled.
 * @param onDone Callback invoked when the preference is saved.
 * @param onError Callback invoked if saving fails.
 */



fun setNotificationsEnabled(
    userId: String,
    enabled: Boolean,
    onDone: () -> Unit,
    onError: (Exception) -> Unit
) {
    FirebaseFirestore.getInstance()
        .collection("entrants")
        .document(userId)
        .set(mapOf("notificationsEnabled" to enabled), SetOptions.merge())
        .addOnSuccessListener { onDone() }
        .addOnFailureListener { onError(it) }
}


/**
 * Uploads a profile photo to Storage at profile_images/{userId}.jpg (replacing any old one) and
 * saves its download URL as the entrant's profileImageUrl.
 *
 * @param imageUri local photo picked by the user
 * @param onDone called with the new download URL once the profile is updated
 * @param onError called if the upload, the URL lookup or the profile write fails
 */
fun uploadProfileImage(
    userId: String,
    imageUri: Uri,
    onDone: (String) -> Unit,
    onError: (Exception) -> Unit
) {
    val imageRef = FirebaseStorage.getInstance()
        .reference
        .child("profile_images/$userId.jpg")

    imageRef.putFile(imageUri)
        .continueWithTask { task ->
            if (!task.isSuccessful) throw task.exception ?: Exception("Upload failed")
            imageRef.downloadUrl
        }
        .addOnSuccessListener { downloadUri ->
            val url = downloadUri.toString()
            FirebaseFirestore.getInstance()
                .collection("entrants")
                .document(userId)
                .set(mapOf("profileImageUrl" to url), SetOptions.merge())
                .addOnSuccessListener { onDone(url) }
                .addOnFailureListener { onError(it) }
        }
        .addOnFailureListener { onError(it) }
}

/**
 * Removes the entrant's profile photo: deletes profile_images/{userId}.jpg (best effort, a
 * failure is ignored) and clears profileImageUrl.
 *
 * @param onDone called once profileImageUrl is cleared
 * @param onError called if clearing profileImageUrl fails
 */
fun removeProfileImage(
    userId: String,
    onDone: () -> Unit,
    onError: (Exception) -> Unit
) {
    FirebaseStorage.getInstance()
        .reference
        .child("profile_images/$userId.jpg")
        .delete()

    FirebaseFirestore.getInstance()
        .collection("entrants")
        .document(userId)
        .set(mapOf("profileImageUrl" to ""), SetOptions.merge())
        .addOnSuccessListener { onDone() }
        .addOnFailureListener { onError(it) }
}

/**
 * Loads an entrant's profile from Firestore.
 *
 * @param userId ID of the entrant whose profile is requested.
 * @param onResult Callback receiving the loaded profile, or a default [UserProfile] if the
 *   entrant has no profile document.
 * @param onError Callback receiving an exception if loading fails.
 */
fun loadProfile(
    userId: String,
    onResult: (UserProfile) -> Unit,
    onError: (Exception) -> Unit
) {
    FirebaseFirestore.getInstance()
        .collection("entrants")
        .document(userId)
        .get()
        .addOnSuccessListener { doc ->
            onResult(doc.toObject(UserProfile::class.java) ?: UserProfile())
        }
        .addOnFailureListener { onError(it) }
}
/**
 * Saves updated entrant profile information to Firestore, merged into the existing document
 * (fields not in [UserProfile] are kept).
 *
 * @param userId ID of the entrant.
 * @param profile Updated profile information.
 * @param onSaved Callback invoked after saving succeeds.
 * @param onError Callback invoked if saving fails.
 */
fun saveProfile(
    userId: String,
    profile: UserProfile,
    onSaved: () -> Unit,
    onError: (Exception) -> Unit
) {
    FirebaseFirestore.getInstance()
        .collection("entrants")
        .document(userId)
        .set(profile, SetOptions.merge())
        .addOnSuccessListener { onSaved() }
        .addOnFailureListener { onError(it) }
}
/**
 * Deletes an entrant's profile document and, best effort, their profile photo.
 * Their reservations and lottery entries are left alone (see [removeEntrantProfile] for that).
 *
 * @param userId ID of the entrant whose profile should be deleted.
 * @param onDeleted Callback invoked after deletion succeeds. Nothing is called on failure.
 */
fun deleteProfile(
    userId: String,
    onDeleted: () -> Unit
) {
    FirebaseStorage.getInstance()
        .reference
        .child("profile_images/$userId.jpg")
        .delete()

    FirebaseFirestore.getInstance()
        .collection("entrants")
        .document(userId)
        .delete()
        .addOnSuccessListener {
            onDeleted()
        }
}

/**
 * Displays the entrant's profile and allows editing of personal
 * information and notification preferences.
 *
 * @param userId ID of the entrant whose profile is displayed.
 * @param onSearchClick Callback for navigating to search.
 * @param onNavigateBack Callback for navigating back.
 * @param onReservationClick Callback for navigating to reservations.
 * @param onProfileClick Callback for profile navigation using a device ID.
 * @param isAdmin Whether this device's role is "admin". Only then is the Admin entry shown.
 * @param myCampsites Campsites this device owns, listed under "My campsites".
 * @param onCampsiteClick Opens a campsite's Details page, where the owner actions are.
 * @param onOwnerBookingsClick Opens bookings (and guest messages) for the owner's campsites.
 * @param onAddCampsiteClick Opens the add-campsite form.
 * @param onAdminClick Opens the admin dashboard.
 * @param onCreateLotteryClick Opens the create-lottery form, where one or more campsites can be picked.
 * @param onLotteryClick Opens a lottery's details page, given the lottery's id.
 * @param onManagerModeClick Opens the manager mode
 * @param onAccessibilityClick Opens the accessibility settings.
 * @param lotteryRepository refers to the lotteryRepository and it's functions
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    userId: String,
    onSearchClick: () -> Unit = {},
    onNavigateBack: () -> Unit = {},
    onReservationClick: () -> Unit = {},
    onProfileClick: (String) -> Unit = {},
    isAdmin: Boolean = false,
    myCampsites: List<Campsite> = emptyList(),
    onCampsiteClick: (String) -> Unit = {},
    onOwnerBookingsClick: () -> Unit = {},
    onAddCampsiteClick: () -> Unit = {},
    onAdminClick: () -> Unit = {},
    onCreateLotteryClick: () -> Unit = {},
    onLotteryClick: (String) -> Unit = {},
    onManagerModeClick: () -> Unit = {},
    onAccessibilityClick: () -> Unit = {},
    lotteryRepository: LotteryRepository? = null
) {
    var confirmDeleteProfile by remember { mutableStateOf(false) }
    var profile by remember { mutableStateOf<UserProfile?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var campsiteDeletionNotice by remember { mutableStateOf<String?>(null) }
    var isEditing by remember { mutableStateOf(false) }
    var isViewingPolicy by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var togglingNotifications by remember { mutableStateOf(false) }

    // user provided
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }

    var nameError by remember { mutableStateOf<String?>(null) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var phoneError by remember { mutableStateOf<String?>(null) }

    var uploadingPhoto by remember { mutableStateOf(false) }
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            uploadingPhoto = true
            message = null
            uploadProfileImage(
                userId = userId,
                imageUri = uri,
                onDone = { url ->
                    uploadingPhoto = false
                    profile = profile?.copy(profileImageUrl = url)
                    message = "Profile picture updated"
                },
                onError = {
                    uploadingPhoto = false
                    message = "Could not upload picture: ${it.message}"
                }
            )
        }
    }

    // lotteries this user created; a live listener so one made on the create form shows up
    // as soon as they come back to Profile
    var myLotteries by remember { mutableStateOf<List<Lottery>>(emptyList()) }
    DisposableEffect(userId) {
        val registration = FirebaseFirestore.getInstance()
            .collection("lotteries")
            .whereEqualTo("ownerId", userId)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    // fill in the document id, older lotteries don't store it as a field
                    myLotteries = snapshot.documents
                        .mapNotNull { doc -> doc.toObject(Lottery::class.java)?.apply { id = doc.id } }
                        .sortedByDescending { it.registrationStart?.seconds ?: 0L }
                }
            }
        onDispose { registration.remove() }
    }

    // invitations from other owners to join their lotteries; answered ones drop out automatically
    var myInvites by remember { mutableStateOf<List<LotteryInvite>>(emptyList()) }
    DisposableEffect(userId, lotteryRepository) {
        val registration = lotteryRepository?.listenToMyInvites(
            ownerId = userId,
            onResult = { myInvites = it },
            onFailure = { message = "Could not load invitations: ${it.message}" }
        )
        onDispose { registration?.remove() }
    }

    LaunchedEffect(userId) {
        loadProfile(
            userId = userId,
            onResult = { profile = it },
            onError = { loadError = "Could not load profile: ${it.message}" }
        )

        FirebaseFirestore.getInstance()
            .collection("entrants")
            .document(userId)
            .get()
            .addOnSuccessListener { doc ->
                campsiteDeletionNotice =
                    doc.getString("campsiteDeletionNotice")
            }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Profile") }
            )
        },
        bottomBar = {
            ToastyMainBottomBar(
                selected = MainTab.Profile,
                onExploreClick = onSearchClick,
                onReservationsClick = onReservationClick,
                onProfileClick = { onProfileClick(userId) }
            )
        }
    ){ innerpadding ->
        Column(
            modifier = Modifier
                .padding(innerpadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            campsiteDeletionNotice?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error
                )
            }
            val current = profile

            when {
                loadError != null -> Text(loadError!!, color = MaterialTheme.colorScheme.error)

                current == null -> CircularProgressIndicator()

                !isEditing -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (current.profileImageUrl.isNotBlank()) {
                                AsyncImage(
                                    model = current.profileImageUrl,
                                    contentDescription = "Profile picture",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(96.dp.component()).clip(CircleShape)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(96.dp.component())
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(current.name.take(1).uppercase())
                                }
                            }
                            if (uploadingPhoto) {
                                CircularProgressIndicator()
                            }
                        }

                        ToastyTextButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !uploadingPhoto
                        ) {
                            Text(if (uploadingPhoto) "Uploading..." else "Change Photo")
                        }


                        if (current.profileImageUrl.isNotBlank()) {
                            ToastyTextButton(
                                onClick = {
                                    uploadingPhoto = true
                                    removeProfileImage(
                                        userId = userId,
                                        onDone = {
                                            uploadingPhoto = false
                                            profile = profile?.copy(profileImageUrl = "")
                                            message = "Profile picture removed"
                                        },
                                        onError = {
                                            uploadingPhoto = false
                                            message = "Could not remove picture: ${it.message}"
                                        }
                                    )
                                },
                                enabled = !uploadingPhoto
                            ) {
                                Text("Remove Photo")
                            }
                        }
                    }
                    Text("Name", style = MaterialTheme.typography.labelMedium)
                    Text(current.name)

                    Text("Email", style = MaterialTheme.typography.labelMedium)
                    Text(current.email)

                    Text("Phone", style = MaterialTheme.typography.labelMedium)
                    Text(current.phone)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Notifications about lottery results", modifier = Modifier.weight(1f))
                        Switch(
                            modifier = Modifier.componentScaled(),
                            checked = current.notificationsEnabled,
                            enabled = !togglingNotifications,
                            onCheckedChange = { enabled ->
                                togglingNotifications = true
                                profile = current.copy(notificationsEnabled = enabled)
                                setNotificationsEnabled(
                                    userId = userId,
                                    enabled = enabled,
                                    onDone = { togglingNotifications = false },
                                    onError = {
                                        togglingNotifications = false
                                        profile = current.copy(notificationsEnabled = !enabled)
                                        message = "Could not update notifications: ${it.message}"
                                    }
                                )
                            }
                        )
                    }

                    ToastyButton(
                        shape = MaterialTheme.shapes.small,
                        onClick = {
                            isViewingPolicy = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("View App Policy")
                    }

                    ToastyButton(
                        shape = MaterialTheme.shapes.small,
                        onClick = {
                            name = current.name
                            email = current.email
                            phone = current.phone
                            nameError = null
                            emailError = null
                            phoneError = null
                            message = null
                            isEditing = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Edit")
                    }

                    Spacer(Modifier.padding(8.dp))

                    ToastyOutlinedButton(
                        shape = MaterialTheme.shapes.small,
                        onClick = { confirmDeleteProfile = true },
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Delete Profile")
                    }
                }
                // on deleting a profile the details keep showing on the screen. Will change that

                else -> { //  editing view
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; nameError = null },
                        label = { Text("Name") },
                        singleLine = true,
                        isError = nameError != null,
                        supportingText = { nameError?.let { Text(it) } },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it; emailError = null },
                        label = { Text("Email") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        isError = emailError != null,
                        supportingText = { emailError?.let { Text(it) } },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it; phoneError = null },
                        label = { Text("Phone number") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        isError = phoneError != null,
                        supportingText = { phoneError?.let { Text(it) } },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToastyOutlinedButton(
                            shape = MaterialTheme.shapes.small,
                            onClick = { isEditing = false },
                            enabled = !saving,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cancel")
                        }
                        ToastyButton(
                            shape = MaterialTheme.shapes.small,
                            onClick = {
                                nameError = validateName(name)
                                emailError = validateEmail(email)
                                phoneError = validatePhone(phone)

                                if (nameError == null && emailError == null && phoneError == null) {
                                    val updated = current.copy(
                                        name = name.trim(),
                                        email = email.trim(),
                                        phone = phone.trim()
                                    )
                                    saving = true
                                    saveProfile(
                                        userId = userId,
                                        profile = updated,
                                        onSaved = {
                                            saving = false
                                            profile = updated
                                            isEditing = false
                                            message = "Profile saved"
                                        },
                                        onError = {
                                            saving = false
                                            message = "Could not save profile: ${it.message}"
                                        }
                                    )
                                }
                            },
                            enabled = !saving,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (saving) "Saving..." else "Save")
                        }
                    }
                }

            }
            message?.let { Text(it) }
            // invitations to co-host another owner's lottery
            LotteryInvitationsSection(
                invites = myInvites,
                onAccept = { invite ->
                    lotteryRepository?.acceptInvite(
                        invite = invite,
                        onSuccess = { message = "Invite accepted" },
                        onFailure = { message = it.message ?: "Could not accept invite" }
                    )
                },
                onDecline = { invite ->
                    lotteryRepository?.declineInvite(
                        inviteId = invite.id,
                        onSuccess = { message = "Invite declined" },
                        onFailure = { message = it.message ?: "Could not decline invite" }
                    )
                }
            )


            // Accessibility mode: colour-blind palette and text/button/component sizes
            ToastySectionLabel("Accessibility")
            ToastyNavRow(
                title = "Accessibility mode",
                subtitle = "Colour-blind mode, text, button and component size",
                onClick = onAccessibilityClick
            )

            // Hosting: Manager / Owner Mode entry
            ToastySectionLabel("Manager Dashboard")
            ToastyNavRow(
                title = "Manager Dashboard",
                subtitle = if (myCampsites.isNotEmpty()) "${myCampsites.size} campsite${if (myCampsites.size == 1) "" else "s"} listed" else "Manage campsites, lotteries, and bookings",
                onClick = onManagerModeClick
            )

            // Admin tools exist only for admin profiles; nobody else sees the entry
            if (isAdmin) {
                ToastySectionLabel("Admin")
                ToastyNavRow(
                    title = "Admin tools",
                    subtitle = "Manage campsites, profiles, images and reviews",
                    onClick = onAdminClick
                )
            }
        }
    }

    if (confirmDeleteProfile) {
        ConfirmDestructiveDialog(
            title = "Delete profile?",
            message = "Your profile and photo will be removed. This cannot be undone.",
            confirmLabel = "Delete profile",
            onConfirm = {
                confirmDeleteProfile = false
                deleteProfile(
                    userId = userId,
                    onDeleted = {
                        message = "Profile deleted"
                    }
                )
            },
            onDismiss = { confirmDeleteProfile = false }
        )
    }
    if(isViewingPolicy == true){
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f))
                .clickable(enabled = true) {isViewingPolicy = false},
            contentAlignment = Alignment.Center
        ){
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.6f)
                    .fillMaxHeight(0.7f)
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.large)
                    .padding(18.dp),
                contentAlignment = Alignment.Center
            ){
                Text(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    text = "App Policy\n\n\nBe Respectful\n\nBe Kind\n\nTake Care of campsites\n\n\nWithin the app, you can join lotteries for a chance to be able to reserve a spot in a campsite. We aim to be fair to all contestants.\n Click anywhere to close this message",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

    }

}



/**
 * "My campsites" plus the owner entries on Profile. Shows "You haven't listed a campsite yet."
 * and "You haven't created a lottery yet." for empty lists. Tapping a campsite opens its Details
 * page, where Edit / Delete / Create lottery / View bookings live. "Create a lottery" only shows
 * once the user has listed a campsite, and opens the lottery form where they can pick one or
 * more of their campsites.
 */
@Composable
fun ProfileHostingSection(
    myCampsites: List<Campsite>,
    onCampsiteClick: (String) -> Unit,
    onOwnerBookingsClick: () -> Unit,
    onAddCampsiteClick: () -> Unit,
    onCreateLotteryClick: () -> Unit = {},
    myLotteries: List<Lottery> = emptyList(),
    onLotteryClick: (String) -> Unit = {}
) {
    ToastySectionLabel("My campsites")
    if (myCampsites.isEmpty()) {
        Text(
            text = "You haven't listed a campsite yet.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    } else {
        myCampsites.forEach { site ->
            ToastyNavRow(
                title = site.name,
                subtitle = site.location.ifBlank { null },
                onClick = { onCampsiteClick(site.id) }
            )
        }
    }
    ToastyOutlinedButton(
        onClick = onAddCampsiteClick,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("List a campsite")
    }
    if (myCampsites.isNotEmpty()) {
        ToastyButton(
            onClick = onCreateLotteryClick,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Create a lottery")
        }
    }
    ToastyNavRow(
        title = "Bookings for my campsites",
        subtitle = "See who's booked, cancel, and message your guests",
        onClick = onOwnerBookingsClick
    )

    ToastySectionLabel("My lotteries")
    if (myLotteries.isEmpty()) {
        Text(
            text = "You haven't created a lottery yet.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    } else {
        myLotteries.forEach { lottery ->
            ToastyNavRow(
                title = lotteryTitle(lottery, myCampsites),
                subtitle = lotterySubtitle(lottery),
                onClick = { onLotteryClick(lottery.id) }
            )
        }
    }
}

/**
 * Display name for a lottery row: its own name if it isn't blank, otherwise the names of the
 * campsites in it found in [campsites], in the lottery's order (e.g. "Lakeview, Pine Ridge").
 *
 * @return "Lottery" if it has no name and none of its campsites are found
 */
fun lotteryTitle(lottery: Lottery, campsites: List<Campsite>): String {
    if (lottery.lotteryName.isNotBlank()) return lottery.lotteryName
    val names = lottery.campsiteIds.mapNotNull { id -> campsites.find { it.id == id }?.name }
    return names.joinToString(", ").ifBlank { "Lottery" }
}

/**
 * Status and registration window for a lottery row, joined with " · ", e.g.
 * "Open · Registration Dec 1 – Dec 10, 2026 · 2 campsites".
 *
 * Status is "Upcoming" before registration starts, "Open" from start to end (inclusive) and
 * "Closed" after. If either registration date is missing, the status and window are left out.
 * The campsite count only appears for more than one campsite. Dates use the device locale.
 *
 * @return "" for a lottery with no dates and at most one campsite
 */
fun lotterySubtitle(lottery: Lottery, now: Timestamp = Timestamp.now()): String {
    val start = lottery.registrationStart
    val end = lottery.registrationEnd
    val status = when {
        start == null || end == null -> null
        now < start -> "Upcoming"
        now > end -> "Closed"
        else -> "Open"
    }
    val dayFmt = SimpleDateFormat("MMM d", Locale.getDefault())
    val fullFmt = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
    val window = if (start != null && end != null) {
        "Registration ${dayFmt.format(start.toDate())} – ${fullFmt.format(end.toDate())}"
    } else null
    val campsites = lottery.campsiteIds.size
        .takeIf { it > 1 }?.let { "$it campsites" }
    return listOfNotNull(status, window, campsites).joinToString(" · ")
}

/**
 * Pending invitations from other owners to add campsites to their lottery.
 * Shows nothing when there are none. Each invite can be accepted or declined;
 * once answered it disappears from the list.
 *
 * @param invites pending invites addressed to this user
 * @param onAccept called when the user accepts an invite
 * @param onDecline called when the user declines an invite
 */
@Composable
fun LotteryInvitationsSection(
    invites: List<LotteryInvite>,
    onAccept: (LotteryInvite) -> Unit,
    onDecline: (LotteryInvite) -> Unit
) {
    if (invites.isEmpty()) return

    // inviter id -> name, filled in as each profile loads
    val names = remember { mutableStateMapOf<String, String>() }
    LaunchedEffect(invites) {
        invites.map { it.fromOwnerId }.distinct().filter { it !in names }.forEach { ownerId ->
            loadProfile(
                userId = ownerId,
                onResult = { names[ownerId] = it.name.ifBlank { "An owner" } },
                onError = { names[ownerId] = "An owner" }
            )
        }
    }

    ToastySectionLabel("Lottery invitations")
    invites.forEach { invite ->
        Card(
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "${names[invite.fromOwnerId] ?: "Someone"} invited you to add your campsites to their lottery",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ToastyOutlinedButton(
                        onClick = { onDecline(invite) },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Decline")
                    }
                    ToastyButton(
                        onClick = { onAccept(invite) },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Accept")
                    }
                }
            }
        }
    }
}
