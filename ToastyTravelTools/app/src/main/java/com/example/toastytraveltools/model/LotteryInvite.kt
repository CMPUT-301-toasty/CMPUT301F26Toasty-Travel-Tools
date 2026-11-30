
/*
 * LotteryInvite.kt
 *
 * Purpose: An invitation from a lottery's creator to another campsite owner,
 * asking them to add their campsites to the lottery. Stored in the Firestore
 * "lotteryInvites" collection.
 */
package com.example.toastytraveltools.model

import com.google.firebase.Timestamp

/**
 * @property id Firestore document ID
 * @property lotteryId the lottery the owner is being invited to
 * @property fromOwnerId device ID of the lottery's creator, who sent the invite
 * @property toOwnerId device ID of the owner being invited
 * @property status "pending", "accepted" or "declined"
 * @property createdAt when the invite was sent
 */
data class LotteryInvite(
    var id: String = "",
    var lotteryId: String = "",
    var fromOwnerId: String = "",
    var toOwnerId: String = "",
    var status: String = "pending",
    var createdAt: Timestamp? = null
)
