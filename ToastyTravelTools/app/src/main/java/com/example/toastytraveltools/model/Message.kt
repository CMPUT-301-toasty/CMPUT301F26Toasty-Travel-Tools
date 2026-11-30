package com.example.toastytraveltools.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId


/**
 * A message in the "messages" collection: a chat message about a reservation, or a review.
 *
 * @property id document ID generated from Firestore
 * @property reservationId actual reservation we are talking about
 * @property senderId device ID sender
 * @property receiverId device ID receiver
 * @property text the message content
 * @property timestamp when the server received it; null while the message is still sending
 * @property messageType Type of message, whether it is a direct message or a review.
 * @property sendTime When the message was created.
 * @property messageOwner Who has permission to edit/delete the message.
 * @property reply Optional id of message that is referenced by this message as a reply. Used when message is assumed to only contain one reply
 * @property replies Optional id of message that is referenced by this message as a reply. Used when message can have more than one reply
 */

data class Message(
    @DocumentId var id: String = "",
    var reservationId: String = "",
    var senderId: String = "",
    var receiverId: String = "",
    var text: String = "",
    var timestamp: Timestamp? = null,
    var messageType: String = "",
    var sendTime: Timestamp = Timestamp(0, 0),
    var messageOwner: String = "",
    var reply: String? = null,
    var replies: List<String>? = null
)