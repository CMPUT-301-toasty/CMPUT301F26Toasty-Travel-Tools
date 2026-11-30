package com.example.toastytraveltools.model

import com.google.firebase.firestore.DocumentId

/**
 * A campsite that entrants can browse and enter lotteries for
 *
 * @property id Firestore document ID, automatically made in creation of collection
 * @property occupancyLimit max number of guests; when claiming a lottery spot, 0 or less means
 *   no limit is enforced
 * @property imageUrls download URLs of the campsite's photos in Firebase Storage
 *   (campsite_images/{id}/), can be empty
 * @property rating average review score, 0.0 when there are no scores
 * @property qrCodeUrl URL saved when the campsite is listed; the Details page draws the QR code
 *   from [id] instead of loading this
 * @property ownerId device ID of the owner who created the campsite; blank for legacy campsites,
 *   which then have no owner
 * @property rules the owner's rules and policies, one string per rule. Entrants must agree
 *   to them before confirming a reservation
 */

data class Campsite (
    @DocumentId var id : String = "",
    val name : String = "",
    val description : String = "",
    val location : String = "",
    val occupancyLimit : Int = 0,
    val imageUrls: List<String> = emptyList(),
    var rating: Double = 0.0,
    val tags: List<String> = emptyList(),
    val qrCodeUrl: String = "",
    val ownerId: String = "",
    val rules: List<String> = emptyList()
)