/*
CampsiteDetailsScreen.kt

Purpose: Shows the details of the campsite that is clicked on. When the user clicks on one of the
campsites from the search results, a new screen will popup that show the rating, max guests,
description, location, and a button to join the lottery if available.

Issues:
 - no current outstanding issues
 */

package com.example.toastytraveltools.view

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.Timestamp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import android.provider.Settings
import android.util.Log
import androidx.compose.foundation.Image
import com.example.toastytraveltools.R
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import com.google.firebase.firestore.FieldValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.toTextFieldBuffer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import com.example.toastytraveltools.controller.CampsiteRepository
import com.example.toastytraveltools.controller.LotteryRepository
import androidx.compose.runtime.DisposableEffect
import androidx.compose.material3.Slider
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import com.example.toastytraveltools.controller.MessageRepository
import com.example.toastytraveltools.model.Campsite
import com.example.toastytraveltools.model.Lottery
import com.example.toastytraveltools.model.Message
import com.example.toastytraveltools.model.Reservation
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.core.graphics.createBitmap
import kotlin.experimental.and
import kotlin.experimental.xor
import com.example.toastytraveltools.view.components.ToastyButton
import com.example.toastytraveltools.view.components.ToastyOutlinedButton
import com.example.toastytraveltools.view.components.ToastyTextButton
import com.example.toastytraveltools.view.theme.button


/**
 * A campsite's average rating from its reservations: the mean of every non-null reviewScore.
 *
 * @return 0.0 when no reservation has a score (never NaN, see PR #157)
 */
internal fun campsiteAverageRating(reservations: List<Reservation>): Double =
    averageRating(reservations.mapNotNull { it.reviewScore })

/**
 * Recalculates a campsite's rating from its reservations ([campsiteAverageRating]), saves it to
 * the campsite document and sets [Campsite.rating] on [campsite]. Reservations are matched by
 * campsite name. A failed read leaves the rating unchanged.
 */
fun updateScore(campsite: Campsite){
    FirebaseFirestore.getInstance()
        .collection("reservations")
        .whereEqualTo("campsiteName", campsite.name)
        .get()
        .addOnSuccessListener { snapshot ->
            val reservations = snapshot.documents.mapNotNull { doc ->
                // the class has an id field, so fill it in with the document's ID
                doc.toObject(Reservation::class.java)?.copy(id = doc.id)
            }
            Log.d("ReservationDebug", "found ${reservations.size} reservations for campsiteName=$campsite.Name")
            // 0 scores -> 0.0, never 0/0 = NaN
            val average = campsiteAverageRating(reservations)
            FirebaseFirestore.getInstance()
                .collection("campsites")
                .document(campsite.id)
                .update("rating", average)
            campsite.rating = average
        }
        .addOnFailureListener {  }
}

/**
 * Details page for one campsite: photos, description, rating, tags, rules, lotteries, reviews
 * and its QR code. The owner (this device made the campsite) sees the owner actions
 * ([CampsiteActionsSection]); everyone else sees the lottery and review actions.
 *
 * @param onError called if the campsite can't be loaded
 * @param onCampsiteDeleted called after the owner confirms and the delete succeeds
 * @param onLotteryClick called with a lottery id from the Lotteries list
 */
@Composable
fun CampsiteDetailsScreen(
    campsiteId: String,
    onBack: () -> Unit,
    onError: (Exception) -> Unit,
    campsiteRepository: CampsiteRepository? = null,
    onEditCampsite: (String) -> Unit = {},
    onCreateLottery: (String) -> Unit = {},
    onViewBookings: (String) -> Unit = {},
    onCampsiteDeleted: () -> Unit = {},
    lotteryRepository: LotteryRepository? = null,
    onLotteryClick: (String) -> Unit = {}
) {
    Log.d("ReviewsDebug", "Flow0")
    var campsite by remember { mutableStateOf<Campsite?>(null)}
    var lottery by remember { mutableStateOf<Lottery?>(null)}
    val context = LocalContext.current
    val deviceId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: ""
    var reservations by remember { mutableStateOf(listOf<Reservation>()) }
    var campsiteRating by remember { mutableDoubleStateOf(0.0) }
    var deleting by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    // every lottery this campsite is in, listed for the owner so they can open one
    var campsiteLotteries by remember { mutableStateOf(listOf<Lottery>()) }
    val joinRepository = remember(lotteryRepository) { lotteryRepository ?: LotteryRepository() }
    var qrCodeBool by remember { mutableStateOf<Boolean>(false)}

    DisposableEffect(campsiteId, lotteryRepository) {
        val registration = lotteryRepository?.listenToLotteriesForCampsite(
            campsiteId = campsiteId,
            onResult = { campsiteLotteries = it },
            onFailure = { onError(it) }
        )
        onDispose { registration?.remove() }
    }

    LaunchedEffect(campsiteId) {
        Log.d("ReviewsDebug", "Flow1")
        FirebaseFirestore.getInstance()
            .collection("campsites")
            .document(campsiteId)
            .addSnapshotListener { snapshot, exception ->
                if ( snapshot == null || exception != null) return@addSnapshotListener
                campsite = snapshot.toObject(Campsite::class.java)
                campsiteRating = snapshot.getDouble("rating") ?: 0.0
            }
        Log.d("ReservationDebug", "this device's id: $deviceId")
        loadReservations( //To identify if a user has been to a campsite before, so they can place a review.
            entrantId = deviceId,
            onResult = { reservations = it },
            onError = { reservations = listOf() }
        )
    }

    Log.d("ReviewsDebug", "Flow2")
    val snapshot_campsite = campsite
    if(snapshot_campsite == null) {
        Text(
            text = "Loading...",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(16.dp)
        )
        Log.d("ReviewsDebug", "Flow3")
        return


    }
    // ensure accurate rating before opening campsite; run once per campsite, not on every recomposition
    LaunchedEffect(snapshot_campsite.id) { updateScore(snapshot_campsite) }
    // Instagram-style ownership: the device that listed the campsite owns it
    val isOwner = isCampsiteOwner(snapshot_campsite.ownerId, deviceId)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // first we display the details
        // image, name, location, rating, max occupancy, description, address
        ToastyTextButton(onClick = onBack, contentPadding = PaddingValues(0.dp)) {
            Text("Back")
        }
        Text(
            text = snapshot_campsite.name,
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.tertiary
        )

        Text(
            text = snapshot_campsite.location,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        CampsiteImageCarousel(
            imageUrls = snapshot_campsite.imageUrls,
            emptyContent = {
                if (snapshot_campsite.name.trim().equals("bruh please", ignoreCase = true)) {
                    Image(
                        painter = painterResource(id = R.drawable.bruh_please),
                        contentDescription = "Campsite Image",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(MaterialTheme.shapes.medium),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No photos yet",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        )


        // rating and max guests side by side in a card
        Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Rating",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text(
                        //text = "${snapshot_campsite.rating}",
                        text = ratingLabel(campsiteRating),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Max Guests",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text(
                        text = "${snapshot_campsite.occupancyLimit}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Text(
            text = "About",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = snapshot_campsite.description,
            style = MaterialTheme.typography.bodyMedium
        )


        //Present option to review only if campsite is in past reservations
        val messageRepository = MessageRepository()
        var reviewMessage = Message()
        val now = Timestamp.now()
        var hasReview by remember { mutableStateOf<Boolean>(false)} //If user has review, display their review in the review section instead
        var reviewing by remember { mutableStateOf<Boolean>(false)}
        for (r in reservations) {
            if (r.campsiteName == snapshot_campsite.name && r.endDate < now) {
                if (r.reviewScore == null) {
                    Log.d("ReviewsDebug2", "I don't have a review")
                    if (reviewing == false) {
                        ToastyOutlinedButton(
                            shape = MaterialTheme.shapes.small,
                            onClick = { reviewing = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                        {
                            Text(text = "You have visited this campsite before, how would you rate your stay?")
                        }
                    }
                    else{
                        Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    //make review score selection more intuitive later (use stars)
                                    var sliderPosition by remember { mutableStateOf<Float>(0F) }
                                    Slider(
                                        value = sliderPosition,
                                        onValueChange = { sliderPosition = it },
                                        steps = 4,
                                        valueRange = 0f..5f
                                    )
                                    val submitReview = rememberTextFieldState() //https://developer.android.com/develop/ui/compose/text/user-input#manage-tf-state
                                    OutlinedTextField(
                                        state = submitReview,
                                        modifier = Modifier.fillMaxWidth(),
                                        placeholder = { Text("Leave a review (Optional)") }
                                    )
                                    ToastyOutlinedButton(
                                        shape = MaterialTheme.shapes.small,
                                        onClick =
                                            {
                                                FirebaseFirestore.getInstance()
                                                    .collection("reservations")
                                                    .document(r.id)
                                                    .update(
                                                        "reviewScore",
                                                        sliderPosition.toInt()
                                                    ) //this change's the user's score
                                                if(submitReview.toTextFieldBuffer().toString().isNotEmpty()){
                                                    reviewMessage.messageType = "review"
                                                    reviewMessage.sendTime = Timestamp.now()
                                                    reviewMessage.messageOwner = deviceId
                                                    reviewMessage.text = submitReview.toTextFieldBuffer().toString()
                                                    FirebaseFirestore.getInstance()
                                                        .collection("reservations")
                                                        .document(r.id)
                                                        .update(
                                                            "reviewMessage",
                                                            messageRepository.addMessage(reviewMessage)
                                                        ) //this adds the document id of the user's review to their reservation listing.
                                                }
                                                r.reviewScore = sliderPosition.toInt() //just for visual
                                                updateScore(snapshot_campsite) //this updates the aggregate score on the campsite
                                                reviewing = false
                                                hasReview = true
                                            },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    {
                                        Text(text = "You give this campsite a rating of: ${sliderPosition.toInt()}")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Log.d("ReviewsDebug2", "Has review is true")
                    hasReview = true
                }
            }
        }

        // search for the campsite_id to see if it exists inside of lotteries
        // if it exists, also check if today's date is within the registration start/end
        // if the requirements are met, that is when we display the join button

        LaunchedEffect(snapshot_campsite.id) {
            FirebaseFirestore.getInstance()
                .collection("lotteries")
                .whereArrayContains("campsiteIds", snapshot_campsite.id)
                .get()
                .addOnSuccessListener { snapshot ->
                    val now = Timestamp.now()
                    var activeLottery: Lottery? = null
                    for (document in snapshot.documents) {
                        val l = document.toObject(Lottery::class.java)
                            ?.apply { id = document.id }
                            ?: continue
                        val start = l.registrationStart
                        val end = l.registrationEnd
                        if (start == null || end == null) {
                            continue
                        }
                        if (now < start || now > end) {
                            continue
                        }
                        activeLottery = l
                        break
                    }
                    lottery = activeLottery
                }
                .addOnFailureListener { onError(it) }

        }
        CampsiteActionsSection(
            isOwner = isOwner,
            campsiteName = snapshot_campsite.name,
            onEdit = { onEditCampsite(snapshot_campsite.id) },
            onDeleteConfirmed = {
                val repo = campsiteRepository
                if (repo == null) {
                    deleteError = "Could not delete campsite right now."
                } else {
                deleting = true
                deleteError = null
                repo.deleteCampsiteAndRelatedData(
                    campsite = snapshot_campsite,
                    onSuccess = {
                        deleting = false
                        onCampsiteDeleted()
                    },
                    onFailure = {
                        deleting = false
                        deleteError = "Could not delete campsite: ${it.message}"
                    }
                )
                }
            },
            onCreateLottery = { onCreateLottery(snapshot_campsite.id) },
            onViewBookings = { onViewBookings(snapshot_campsite.id) },
            deleting = deleting,
            deleteError = deleteError
        ) {
            val snapshot_lottery = lottery
            if(snapshot_lottery != null) {
                if (snapshot_lottery.waitlist.contains(deviceId)) {
                    Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "You have already joined this lottery",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Spacer(Modifier.height(8.dp))
                            ToastyOutlinedButton(
                                shape = MaterialTheme.shapes.small,
                                onClick = {
                                    FirebaseFirestore.getInstance()
                                        .collection("lotteries")
                                        .document(snapshot_lottery.id)
                                        .update("waitlist", FieldValue.arrayRemove(deviceId))
                                        .addOnSuccessListener {
                                            // update the screen so the join button comes back
                                            lottery =
                                                snapshot_lottery.copy(waitlist = snapshot_lottery.waitlist - deviceId)
                                        }
                                        .addOnFailureListener { onError(it) }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            {
                                Text(text = "Leave")
                            }
                        }
                    }
                }
                else {
                    // the owner can cap the waitlist; the join itself re-checks the cap in a transaction
                    val waitlistFull = waitlistPlacesLeft(snapshot_lottery) == 0
                    ToastyButton(
                        shape = MaterialTheme.shapes.small,
                        enabled = !waitlistFull,
                        onClick = {
                            joinRepository.joinWaitlist(
                                lotteryId = snapshot_lottery.id,
                                entrantId = deviceId,
                                onSuccess = {
                                    lottery = snapshot_lottery.copy(waitlist = snapshot_lottery.waitlist + deviceId)
                                },
                                onFull = {
                                    // someone took the last place first, show the full state
                                    lottery = snapshot_lottery.copy(
                                        waitlistCapacity = snapshot_lottery.waitlist.distinct().size
                                    )
                                },
                                onFailure = { onError(it) }
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    {
                        Text(text = if (waitlistFull) "Waitlist full" else "Join")
                    }
                }
            }
            else {
                Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No Active Lottery",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }
        if (isOwner) {
            Text(
                text = "Lotteries",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (campsiteLotteries.isEmpty()) {
                Text(
                    text = "No lotteries for this campsite yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            campsiteLotteries.forEach { l ->
                LotteryListItem(lottery = l, onClick = { onLotteryClick(l.id) })
            }
        }
        //display qr code button
        Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(2.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    ToastyButton(
                        shape = MaterialTheme.shapes.small,
                        onClick = {qrCodeBool = true},
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp.button())
                    ) {
                        Text(
                            text = "Display QR Code",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
        Text(
            text = "Reviews",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Log.d("ReviewsDebug2", "Do i have a review?")
        //Your review is shown above other reviews
        var reviewScore by remember { mutableIntStateOf(0) }
        var reviewText by remember { mutableStateOf("N/A")}
        var reviewMessageId by remember { mutableStateOf("N/A")}
        var reservationId by remember { mutableStateOf("")}
        var pleaseDoOnce by remember { mutableStateOf<Boolean>(false)}
        if(hasReview) {
            Log.d("ReviewsDebug2", "Yeah I do")
            LaunchedEffect(Unit) {
                loadReservations( //refresh reviews just in case
                    entrantId = deviceId,
                    onResult = { reservations = it },
                    onError = { reservations = listOf() }
                )
                for (r in reservations) {
                    if (r.campsiteName == snapshot_campsite.name){
                        reviewScore = r.reviewScore ?: 0
                        reservationId = r.id
                        val savedReview = r.reviewMessage ?: ""
                        if (isMessageId(savedReview)) {
                            FirebaseFirestore.getInstance() //Review poster profile lookup
                                .collection("messages")
                                .document(savedReview)
                                .get()
                                .addOnSuccessListener { message ->
                                    if (message.exists()) {
                                        reviewMessageId = savedReview
                                        reviewText = message.getString("text") ?: "None"
                                    } else
                                    // older reviews saved the text itself instead of a message id
                                        reviewText = savedReview
                                }
                        } else {
                            reviewText = savedReview.ifBlank { "N/A" }
                        }
                    }
                }
            }
            Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth()) {
                if(reviewing == false) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Your Review",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 5.dp)
                            )
                            Text(
                                text = reviewScore.toString(),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 5.dp)
                            )
                            if (reviewText != "N/A") {
                                Text(
                                    text = reviewText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 18.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            contentAlignment = Alignment.BottomEnd
                        ) {
                            ToastyButton(
                                shape = MaterialTheme.shapes.small,
                                onClick = { reviewing = true },
                                modifier = Modifier
                                    .height(36.dp.button())
                            ) {
                                Text(
                                    text = "Edit",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            var sliderPosition by remember { mutableStateOf<Float>(reviewScore.toFloat()) }
                            Slider(
                                value = sliderPosition,
                                onValueChange = { sliderPosition = it },
                                steps = 4,
                                valueRange = 0f..5f
                            )
                            val submitReview = rememberTextFieldState()
                            if (reviewText != "N/A" && pleaseDoOnce == false) {
                                submitReview.edit{ append(reviewText) }
                                pleaseDoOnce = true
                            }
                            OutlinedTextField(
                                state = submitReview,
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("Leave a review (Optional)") }
                            )
                            ToastyOutlinedButton(
                                shape = MaterialTheme.shapes.small,
                                onClick =
                                    {
                                        FirebaseFirestore.getInstance()
                                            .collection("reservations")
                                            .document(reservationId)
                                            .update(
                                                "reviewScore",
                                                sliderPosition.toInt()
                                            ) //this change's the user's score
                                        if(submitReview.toTextFieldBuffer().toString().isNotEmpty()) { //Either add review, or edit the attached review
                                            if (reviewMessageId == "N/A") {
                                                reviewMessage.messageType = "review"
                                                reviewMessage.sendTime = Timestamp.now()
                                                reviewMessage.messageOwner = deviceId
                                                reviewMessage.text =
                                                    submitReview.toTextFieldBuffer().toString()
                                                val newMessageId = messageRepository.addMessage(reviewMessage)
                                                FirebaseFirestore.getInstance()
                                                    .collection("reservations")
                                                    .document(reservationId)
                                                    .update(
                                                        "reviewMessage",
                                                        newMessageId
                                                    ) //this adds the document id of the user's review to their reservation listing.
                                                reviewMessageId = newMessageId // so editing again updates this review
                                            } else {
                                                FirebaseFirestore.getInstance()
                                                    .collection("messages")
                                                    .document(reviewMessageId)
                                                    .update(
                                                        "text",
                                                        submitReview.toTextFieldBuffer().toString()
                                                    ) //this change's the user's score
                                            }
                                            reviewText = submitReview.toTextFieldBuffer().toString()
                                        } else { //Delete review if it is presnet (set its text to N/A).
                                            if (reviewMessageId != "N/A") {
                                                FirebaseFirestore.getInstance()
                                                    .collection("messages")
                                                    .document(reviewMessageId)
                                                    .update(
                                                        "text",
                                                        "N/A"
                                                    )
                                            }
                                            reviewText = "N/A"
                                        }
                                        reviewScore = sliderPosition.toInt() //just for visual
                                        updateScore(snapshot_campsite) //this updates the aggregate score on the campsite
                                        reviewing = false
                                        pleaseDoOnce = false
                                    },
                                modifier = Modifier.fillMaxWidth()
                            )
                            {
                                Text(text = "You give this campsite a rating of: ${sliderPosition.toInt()}")
                            }
                        }
                    }
                }
            }
        }
        displayReviews(snapshot_campsite,deviceId)
    }
    //display qr code when set to true
    if (qrCodeBool == true){
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f))
                .clickable(enabled = true) {qrCodeBool = false},
            contentAlignment = Alignment.Center
        ){
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.8f)
                    .fillMaxHeight(0.45f)
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.large)
                    .padding(18.dp),
                contentAlignment = Alignment.Center
            ){
                displayQrCode(snapshot_campsite.id)
            }
        }
    }
}

/**
 * Loads every reservation at [campsite] (matched by name), for its reviews.
 *
 * @param entrantId only used for logging
 * @param onResult called with the reservations, each with its document id
 * @param onError called if the query fails
 */
fun loadCampsiteReviews(
    entrantId: String,
    campsite: Campsite,
    onResult: (List<Reservation>) -> Unit,
    onError: (Exception) -> Unit
) {
    Log.d("ReviewsDebug", "Searching for reservations...")
    Log.d("ReviewsDebug", "${campsite.name}")
    var reservations: List<Reservation>
    FirebaseFirestore.getInstance()
        .collection("reservations")
        .whereEqualTo("campsiteName", campsite.name)
        .get()
        .addOnSuccessListener { snapshot ->
            reservations = snapshot.documents.mapNotNull { doc ->
                // the class has an id field, so fill it in with the document's ID
                doc.toObject(Reservation::class.java)?.copy(id = doc.id)
            }
            Log.d("ReviewsDebug", "found ${reservations.size} reservations for entrant_id=$entrantId")
            onResult(reservations)
        }
        .addOnFailureListener { onError(it) }
}

/**
 * Reviews from other people that have a score or written text. A score on its own still counts
 * as a review; [entrantId]'s own review is left out.
 */
internal fun reviewsFromOthers(reservations: List<Reservation>, entrantId: String): List<Reservation> =
    reservations.filter {
        it.entrant_id != entrantId && (it.reviewScore != null || !it.reviewMessage.isNullOrBlank())
    }

/**
 * The Reviews section of a campsite: one card per [reviewsFromOthers], or "No reviews yet".
 *
 * @param entrantId this device's id; its own review isn't shown here
 */
@Composable
fun displayReviews (
    campsite: Campsite,
    entrantId: String
){
    //var reservations: List<Reservation> = listOf()
    var reservations by remember { mutableStateOf(listOf<Reservation>()) }
    LaunchedEffect(campsite) {
        Log.d("ReviewsDebug", "this device's id: $entrantId")
        loadCampsiteReviews(
            entrantId = entrantId,
            campsite = campsite,
            onResult = { reservations = it },
            onError = { reservations = listOf() }
        )
        Log.d("ReviewsDebug", "${reservations}")
        Log.d("ReviewsDebug", "Lookup Complete")
    }
    // reviews from everyone else, a score on its own still counts as a review
    val otherReviews = reviewsFromOthers(reservations, entrantId)
    if(otherReviews.isEmpty()) {
        Text(
            text = "No reviews yet",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(16.dp)
        )
        Log.d("ReviewsDebug", "Lookup Aborted")
        return
    }
    Log.d("ReviewsDebug", "${reservations}")
    for (r in otherReviews) {
        Log.d("ReviewsDebug", "reservation: ${r}")
        Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    reviewRow(r.reviewMessage, r.reviewScore ?: 0, r.entrant_id, r.entrantName)
                }
            }
        }
    }
}





/**
 * One review: the reviewer's profile name (or [rName], or "Anonymous", if they have no
 * profile), "score/5", and the review text when there is any. Shows nothing until the
 * reviewer's name has loaded.
 *
 * @param reviewID the reservation's reviewMessage: a "messages" id, or older reviews' own text
 * @param rOwner the reviewer's entrant id
 */
@Composable
fun reviewRow(reviewID: String?, rScore: Int, rOwner: String, rName: String = "") {
    //Place reviewer's pfp to the left of review
    //var reviewerName: String = "N/A"
    var reviewerName by remember { mutableStateOf("N/A") }
    var reviewText by remember { mutableStateOf("N/A") }
    LaunchedEffect(rOwner) {
        Log.d("ReviewsDebug", "review owner: $rOwner")
        if (rOwner.isBlank()) {
            reviewerName = rName.ifBlank { "Anonymous" }
            return@LaunchedEffect
        }
        FirebaseFirestore.getInstance() //Review poster profile lookup
            .collection("entrants")
            .document(rOwner)
            .get()
            .addOnSuccessListener { profile ->
                if (profile.exists()) {
                    reviewerName = profile.getString("name") ?: "None"
                } else
                // profile is gone, use the name saved on the reservation
                    reviewerName = rName.ifBlank { "Anonymous" }
            }
    }

    LaunchedEffect(reviewID) {
        Log.d("ReviewsDebug", "review id: $reviewID")
        val saved = reviewID ?: ""
        if (!isMessageId(saved)) {
            // no written review, or an older review that saved the text itself
            reviewText = saved
            return@LaunchedEffect
        }
        FirebaseFirestore.getInstance() //Review poster profile lookup
            .collection("messages")
            .document(saved)
            .get()
            .addOnSuccessListener { message ->
                if (message.exists()) {
                    reviewText = message.getString("text") ?: "None"
                } else
                // older reviews saved the text itself instead of a message id
                    reviewText = saved
            }
    }

    if (reviewerName == "N/A"){
        return
    }

    Text(
        text = reviewerName,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 5.dp)
    )

    Text(
        text = "$rScore/5", //replace this with stars if we use stars
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 5.dp)
    )

    // score-only reviews and deleted review text have nothing to show here
    if (reviewText.isNotBlank() && reviewText != "N/A") {
        Text(
            text = reviewText,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 5.dp)
        )
    }
}

/**
 * True if a saved review looks like a "messages" document id. Older reviews saved the text
 * itself, and Firestore crashes on ids with a "/" in them, so anything containing "/" is text.
 *
 * @return false for "" or whitespace only. Plain text without a "/" (e.g. "Great") also returns
 *   true; callers handle that by falling back to the text when no message has that id.
 */
fun isMessageId(saved: String): Boolean = saved.isNotBlank() && !saved.contains("/")

/**
 * Encodes [campsiteId] as a 25×25 QR code (version 2, byte mode, 22 data + 22 error-correction
 * codewords, checkerboard mask) and returns its modules row by row; true is a dark module.
 * The same id always gives the same code.
 *
 * Expects a 20-character Firestore auto id: the length field is fixed at 20, longer ids are cut
 * to 20 characters and shorter ones throw (logged in doc/testing-plan.md).
 *
 * @return 625 modules, index = row * 25 + column
 */
fun qrCodeModules(campsiteId: String): List<Boolean> {
    //sources:
    //https://kotlinlang.org/docs/characters.html#character-conversion
    //https://kotlinlang.org/api/core/kotlin-stdlib/kotlin/-byte/
    //https://kotlinlang.org/api/core/kotlin-stdlib/kotlin/-int/shl.html
    //https://kotlinlang.org/docs/arrays.html
    //https://www.thonky.com/qr-code-tutorial/error-correction-coding
    //https://www.thonky.com/qr-code-tutorial/format-version-tables
    //https://developer.android.com/reference/android/graphics/Bitmap
    //https://developer.android.com/reference/android/graphics/Color
    //https://www.youtube.com/watch?v=w5ebcowAJD8

    val qrByteArray = mutableListOf(65.toByte())
    val expTable = mutableListOf(1)
    val logTable = Array<Int>(256) { 0 }
    val gemeratorPolynomialTerms = mutableListOf(1)
    val generatorPolynomialReverse = mutableListOf(1)
    val generatorPolynomial = mutableListOf<Int>()
    for (i in 1..254){
        expTable.add(expTable[i-1]*2)
        if(expTable[i] > 255){
            expTable[i] = expTable[i] xor 285
        }
        logTable[expTable[i]] = i
    }
    //Log.d("QRCodeDebug", "expTable: ${expTable})")
    for(i in 1..21){
        gemeratorPolynomialTerms.add(gemeratorPolynomialTerms[i-1]*2)
        if (gemeratorPolynomialTerms[i] > 255){
            gemeratorPolynomialTerms[i] = gemeratorPolynomialTerms[i] xor 285
        }
    }
    Log.d("QRCodeDebug", "gemeratorPolynomialTerms: ${gemeratorPolynomialTerms})")
    for(i in 0..21){
        generatorPolynomialReverse.add(1)
        for(j in i downTo 1){
            //multiply
            generatorPolynomialReverse[j] = expTable[((logTable[generatorPolynomialReverse[j]] + logTable[gemeratorPolynomialTerms[i]]) % 255)]
            //add
            generatorPolynomialReverse[j] = generatorPolynomialReverse[j] xor generatorPolynomialReverse[j-1]
        }
        generatorPolynomialReverse[0] = expTable[((logTable[generatorPolynomialReverse[0]] + logTable[gemeratorPolynomialTerms[i]]) % 255)]
        //Log.d("QRCodeDebug", "Iteration: ${i} generatorPolynomial: ${generatorPolynomialReverse})")
    }
    //Log.d("QRCodeDebug", "generatorPolynomialReverse: ${generatorPolynomialReverse})")
    for (i in campsiteId){
        qrByteArray.add((i.code).toByte())
    }
    qrByteArray.add(0.toByte())
    var tempByte:Byte
    for (i in 20 downTo 1){
        tempByte = qrByteArray[i]
        tempByte = (tempByte.toInt().shl(4)).toByte()
        qrByteArray[i] = (qrByteArray[i].toInt().shr(4)).toByte()
        qrByteArray[i + 1] = (tempByte.toInt() or qrByteArray[i+1].toInt()).toByte()
    }
    qrByteArray[1] = (qrByteArray[1].toInt() or 64).toByte()
    Log.d("QRCodeDebug", "${qrByteArray})")

    generatorPolynomialReverse[22] = 1
    for (i in 22 downTo 0){
        generatorPolynomial.add(generatorPolynomialReverse[i])
    }
    Log.d("QRCodeDebug", "qrByteArray: ${qrByteArray})")
    val buffer = mutableListOf<Byte>()
    for (i in 0..43){
        if (i <= 21){
            buffer.add(qrByteArray[i])
        } else {
            buffer.add(0.toByte())
        }
    }
    Log.d("QRCodeDebug", "Buffer: ${buffer})")
    Log.d("QRCodeDebug", "generatorPolynomial: ${generatorPolynomial})")
    var leadingByte: Int
    for (i in 0..21){
        if(buffer[i].toInt() != 0) {
            if (buffer[i].toInt() < 0) {
                leadingByte = logTable[(256 + buffer[i].toInt())]
            } else {
                leadingByte = logTable[(buffer[i].toInt())]
            }
            for (j in i..22 + i) { //xor the gen polynomials
                buffer[j] =
                    expTable[(logTable[generatorPolynomial[j - i]] + leadingByte) % 255].toByte() xor buffer[j]
            }
            Log.d("QRCodeDebug", "Iteration: ${i} buffer: ${buffer})")
        }
    }
    Log.d("QRCodeDebug", "Xor-ed buffer: ${buffer})")
    for (i in 0..21){
        buffer[i] = qrByteArray[i]
    }
    Log.d("QRCodeDebug", "Final Qr Code: ${buffer})")

    //this is what we will input for out bit map, with the position squares, alignment squares, and the timing patters filled in already
    val qrByteMatrix = mutableListOf<Byte>(
        1, 1, 1, 1, 1, 1, 1, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 1, 1, 1, //0  (0-24)
//                              14
        1, 0, 0, 0, 0, 0, 1, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 1, //1  (25-49)
//                              13
        1, 0, 1, 1, 1, 0, 1, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 1, 1, 1, 0, 1, //2  (50-74)
//                              12
        1, 0, 1, 1, 1, 0, 1, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 1, 1, 1, 0, 1, //3  (75-99)
//                              11
        1, 0, 1, 1, 1, 0, 1, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 1, 1, 1, 0, 1, //4  (100-124)
//                              10
        1, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 1, //5  (125-149)
//                              9
        1, 1, 1, 1, 1, 1, 1, 0, 1, 0, 1, 0, 1, 0, 1, 0, 1, 0, 1, 1, 1, 1, 1, 1, 1, //6T (150-174)
//                              T
        0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, //7  (175-199)
//                              8
        0, 1, 1, 0, 1, 0, 1, 1, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 1, 1, 1, 1, 1, //8  (200-224) Format Info: 01 101 0101011111 -> 0  1  1  0  1  0  1  0  1  0  1  1  1  1  1
//      0  1  2  3  4  5  T  6  7                          7  8  9  10 11 12 13 14                             E  M   BCH           0  1  2  3  4  5  6  7  8  9  10 11 12 13 14
        0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, //9  (225-249)
//
        0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, //10 (250-274)
//
        0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, //11 (275-299)
//
        0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, //12 (300-324)
//
        0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, //13 (325-349)
//      R  end
        1, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, //14 (350-374)
//      R  R
        0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, //15 (375-399)
//      R  R
        1, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 1, 0, 0, 0, 0, //16 (400-424)
//      R  R
        0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 1, 0, 0, 0, 0, //17 (425-449)
//
        1, 1, 1, 1, 1, 1, 1, 0, 1, 0, 0, 0, 0, 0, 0, 0, 1, 0, 1, 0, 1, 0, 0, 0, 0, //18 (450-474)
//                              6
        1, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 1, 0, 0, 0, 0, //19 (475-499)
//                              5
        1, 0, 1, 1, 1, 0, 1, 0, 1, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 1, 0, 0, 0, 0, //20 (500-524)
//                              4
        1, 0, 1, 1, 1, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, //21 (525-549)
//                              3
        1, 0, 1, 1, 1, 0, 1, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, //22 (550-574)
//                              2
        1, 0, 0, 0, 0, 0, 1, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, //23 (575-599)
//                              1
        1, 1, 1, 1, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0  //24 (600-624)   the qr code will start here
    //  0  1  2  3  4  5  6T 7 8(0)9  10 11 12 13 14 15 16 17 18 19 20 21 22 23 24
    )
    val bitLocations = mutableListOf( //pain
        624,623,599,598,574,573,549,548,524,523,499,498,474,473,449,448,424,423,399,398,374,373,349,348,324,323,299,298,274,273,249,248,247,246,272,271,
        297,296,322,321,347,346,372,371,397,396,422,421,447,446,472,471,497,496,522,521,547,546,572,571,597,596,622,621,620,619,595,594,570,569,545,544,
        395,394,370,369,345,344,320,319,295,294,270,269,245,244,243,242,268,267,293,292,318,317,343,342,368,367,393,392,543,542,568,567,593,592,618,617,
        616,615,591,590,566,565,541,540,515,490,465,440,415,391,390,366,365,341,340,316,315,291,290,266,265,241,240,216,215,191,190,141,140,116,115,91,90,
        66,65,41,40,16,15,14,13,39,38,64,63,89,88,114,113,139,138,189,188,214,213,239,238,264,263,289,288,314,313,339,338,364,363,389,388,414,413,439,438,
        464,463,489,488,514,513,539,538,564,563,589,588,614,613,612,611,587,586,562,561,537,536,512, 511,487,486,462,461,437,436,412,411,387,386,362,361,337,
        336,312,311,287,286,262,261,237,236,212,211,187,186,137,136,112,111,87,86,62,61,37,36,12,11,10,9,35,34,60,59,85,84,110,109,135,134,185,184,210,209,235,
        234,260,259,285,284,310,309,335,334,360,359,385,384,410,409,435,434,460,459,485,484,510,509,535,534,560,559,585,584,610,609,408,407,383,382,358,357,333,332,
        308,307,283,282,258,257,233,232,230,229,255,254,280,279,305,304,330,329,355,354,380,379,405,404,403,402,378,377,353,352,328,327,303,302,278,277,253,252,228,
        227,226,225,251,250,276,275,301,300,326
    )
    // mask formula is: (row + col) mod 2 = 0 then flip)
    // col is equal to location mod 25
    // row is equal to (location - (location mod 25))/25
    for (i in 0..43){
        for (j in 0..7){
            if(((bitLocations[i*8 + j] % 25) + //col
                        (bitLocations[i*8 + j] - (bitLocations[i*8 + j] % 25))/25) //row
                % 2 == 1) //no flip
            {
                if(buffer[i] and (128.ushr(j)).toByte() != 0.toByte()){
                    qrByteMatrix[bitLocations[i*8 + j]] = 1.toByte()
                }
            } else { //do the flip
                if(buffer[i] and (128.ushr(j)).toByte() == 0.toByte()){
                    qrByteMatrix[bitLocations[i*8 + j]] = 1.toByte()
                }
            }
        }
    }
    Log.d("QRCodeDebug", "qrByteMatrix: ${qrByteMatrix})")

    return qrByteMatrix.map { it == 1.toByte() }
}

/**
 * [campsiteId]'s QR code ([qrCodeModules]) as a 25×25 black and white bitmap, one pixel per module.
 */
fun generateQrCode(campsiteId: String): Bitmap{
    val qrBitmap = qrCodeModules(campsiteId).map { dark -> if (dark) Color.BLACK else Color.WHITE } //contains the colours in the qr bitmap
    return Bitmap.createBitmap(qrBitmap.toIntArray(),0,25,25,25,Bitmap.Config.RGB_565)
}

/**
 * The campsite's QR code as an image filling the space it's given (content description
 * "QR Code"). Generated once per [campsiteId]; nothing shows until it's ready.
 */
@Composable
fun displayQrCode(campsiteId: String){
    var qrDisplay by remember { mutableStateOf<Bitmap>(createBitmap(1,1)) }
    var done by remember { mutableStateOf<Boolean>(false) }
    LaunchedEffect(campsiteId) {
        qrDisplay = generateQrCode(campsiteId)
        done = true
    }

    if (done == false){
        return
    }
    Image(
        bitmap = qrDisplay.asImageBitmap(),
        contentDescription = "QR Code",
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(),
        filterQuality = FilterQuality.None
    )
    //Log.d("QRCodeDebug", "---------------------------------------------------------------------------------------------------------------------")

}