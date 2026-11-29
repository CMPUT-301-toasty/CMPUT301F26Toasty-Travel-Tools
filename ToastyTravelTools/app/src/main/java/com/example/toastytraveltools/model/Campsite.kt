/**
 * Represents a campsite stored in the Firestore database.
 *
 * This model is used by campsite browsing, searching, and
 * administrative features.
 *
 * @property id Firestore document ID of the campsite.
 * @property name Display name of the campsite.
 * @property description Description of the campsite.
 * @property location Physical location of the campsite.
 * @property occupancyLimit Maximum number of guests allowed.
 * @property imageUrls Firebase Storage download URLs of the campsite's photos
 *   (stored under campsite_images/{id}/). May be empty.
 * @property rating Rating assigned to the campsite.
 * @property tags List of descriptive campsite tags.
 * @property qrCodeUrl URL of the campsite QR code.
 * @property ownerId ID of the user who owns the campsite.
 */
package com.example.toastytraveltools.model

import com.google.firebase.firestore.DocumentId

/**
 * A campsite that entrants can browse and enter lotteries for
 *
 * @property id Firestore document ID, automatically made in creation of collection
 * @property Name display name of the campsite
 * @property Description text detailing the campsite
 * @property Location where the campsite is
 * @property OccupancyLimit max number of people in a campsite
 * @property imageUrls download URLs of the campsite's photos in Firebase Storage, can be empty
 * @property Rating campsite rating on a scale
 * @property Tags labels for each campsite
 * @property QrCodeUrl URL of the campsite's QR code image
 * @property ownerId user ID of the campsite owner who created the campsite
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