package com.example.toastytraveltools.controller

/**
 *
 * Sends messages to Firestore collection
 * Grouped by reservationId
 */

import com.example.toastytraveltools.model.Message
import com.google.firebase.Firebase
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.firestore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Messages oldest first by server timestamp. Messages still being sent (no timestamp yet) go
 * last, in their original order.
 */
internal fun sortMessagesOldestFirst(messages: List<Message>): List<Message> =
    messages.sortedWith(compareBy(nullsLast()) { it.timestamp })

/**
 * Reads and writes the "messages" collection: chat messages grouped by reservationId, and
 * review messages.
 */
class MessageRepository {
    private val db = Firebase.firestore
    private val messagesRef = db.collection("messages")

    /**
     * Sends a chat message about a reservation, stamped with the server time.
     *
     * @param onSent called once it is saved
     * @param onError called if the write fails
     */
    fun sendMessage(
        reservationId: String,
        senderId: String,
        receiverId: String,
        text: String,
        onSent: () -> Unit = {},
        onError: (Exception) -> Unit = {}
    ) {
        messagesRef.document()
            .set(
                mapOf(
                    "reservationId" to reservationId,
                    "senderId" to senderId,
                    "receiverId" to receiverId,
                    "text" to text,
                    "timestamp" to FieldValue.serverTimestamp()
                )
            )
            .addOnSuccessListener { onSent() }
            .addOnFailureListener { onError(it) }
    }

    /**
     * Listens to one reservation's conversation.
     *
     * @param onUpdate called with the messages in [sortMessagesOldestFirst] order on every change;
     *   not called on a listener error
     * @return the registration, remove it when the chat closes
     */
    fun listenToConversation(
        reservationId: String,
        onUpdate: (List<Message>) -> Unit
    ): ListenerRegistration {
        return messagesRef
            .whereEqualTo("reservationId", reservationId)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                // sort here instead of orderBy() so no Firestore index is needed
                val messages = sortMessagesOldestFirst(snapshot.toObjects(Message::class.java))
                onUpdate(messages)
            }
    }

    /**
     * Finds the owner of a campsite by its name (the first match if names repeat).
     *
     * @param onResult called with the ownerId, or null if no campsite has that name, it has no
     *   ownerId, or the read fails
     */
    fun findOwnerId(campsiteName: String, onResult: (String?) -> Unit) {
        db.collection("campsites")
            .whereEqualTo("name", campsiteName)
            .limit(1)
            .get()
            .addOnSuccessListener { snap ->
                onResult(snap.documents.firstOrNull()?.getString("ownerId"))
            }
            .addOnFailureListener { onResult(null) }
    }
    private val _messages = mutableStateListOf<Message>()

    val campsites: List<Message>
        get() = _messages

    var isLoading by mutableStateOf(true)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    /**
     * Saves [message] under a new document id.
     *
     * @return the new id, straight away (before the write finishes)
     */
    fun addMessage(
        message: Message,
        onSuccess: () -> Unit = {},
        onFailure: (Exception) -> Unit = {}
    ): String {
        val documentRef = messagesRef.document()
        val newMessage = message.copy(id = documentRef.id)

        documentRef.set(newMessage)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { onFailure(it) }

        return documentRef.id
    }

    /** Overwrites the message document with [Message.id]. */
    fun updateMessage(
        message: Message,
        onSuccess: () -> Unit = {},
        onFailure: (Exception) -> Unit = {}
    ) {
        messagesRef.document(message.id).set(message)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { onFailure(it) }
    }

}