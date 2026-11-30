/*
* LotteryRepository.kt
*
* Purpose: Controller repository between views and
* Firebase "lotteries" collection. Handles creating
* new lotteries, editing them, joining a waitlist (which
* respects the waitlist cap) and listening to lotteries
* for the lottery details screen
*
* Issues: None at the moment
 */
package com.example.toastytraveltools.controller

import com.example.toastytraveltools.model.Lottery
import com.example.toastytraveltools.model.LotteryInvite
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.Timestamp

/**
 * Manages lottery data stored in the "lotteries" collection
 */

class LotteryRepository {
    private val db = FirebaseFirestore.getInstance()
    private val lotteriesRef = db.collection("lotteries")
    private val invitesRef = db.collection("lotteryInvites")

    /**
     * Adds new lottery to Firebase
     *
     * New document ID is created and stored in the 'id' field
     *
     * @param lottery the lottery to add
     * @param onSuccess called after the lottery is saved
     * @param onFailure called with exception when the save doesn't work
     */
    fun addLottery(lottery: Lottery, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {
        val documentRef = lotteriesRef.document()
        val newLottery = lottery.copy(id = documentRef.id)
        documentRef.set(newLottery)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { onFailure(it) }
    }

    /**
     * Listens to one lottery so its details stay up to date
     *
     * @param lotteryId Firestore document ID of the lottery
     * @param onResult called with the lottery, or null if it doesn't exist
     * @param onFailure called with exception when the read doesn't work
     * @return the registration, remove it when the screen closes
     */
    fun listenToLottery(
        lotteryId: String,
        onResult: (Lottery?) -> Unit,
        onFailure: (Exception) -> Unit
    ): ListenerRegistration =
        lotteriesRef.document(lotteryId).addSnapshotListener { snapshot, error ->
            if (error != null) {
                onFailure(error)
                return@addSnapshotListener
            }
            onResult(snapshot?.toObject(Lottery::class.java)?.apply { id = snapshot.id })
        }

    /**
     * Listens to every lottery that includes a campsite
     *
     * @param campsiteId Firestore document ID of the campsite
     * @param onResult called with the lotteries, newest registration first
     * @param onFailure called with exception when the read doesn't work
     * @return the registration, remove it when the screen closes
     */
    fun listenToLotteriesForCampsite(
        campsiteId: String,
        onResult: (List<Lottery>) -> Unit,
        onFailure: (Exception) -> Unit
    ): ListenerRegistration =
        lotteriesRef.whereArrayContains("campsiteIds", campsiteId).addSnapshotListener { snapshot, error ->
            if (error != null) {
                onFailure(error)
                return@addSnapshotListener
            }
            val lotteries = snapshot?.documents.orEmpty().mapNotNull { doc ->
                doc.toObject(Lottery::class.java)?.apply { id = doc.id }
            }
            onResult(lotteries.sortedByDescending { it.registrationStart })
        }

    /**
     * Saves an owner's changes to a lottery
     *
     * @param lotteryId Firestore document ID of the lottery
     * @param updates the fields to change, a null value clears that field
     * @param onSuccess called after the changes are saved
     * @param onFailure called with exception when the save doesn't work
     */
    fun updateLottery(
        lotteryId: String,
        updates: Map<String, Any?>,
        onSuccess: () -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        lotteriesRef.document(lotteryId).update(updates)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { onFailure(it) }
    }

    /**
     * Adds an entrant to a lottery's waitlist, unless the waitlist is at its cap.
     * Runs in a transaction so two people can't both take the last place.
     *
     * @param lotteryId Firestore document ID of the lottery
     * @param entrantId device ID of the entrant joining
     * @param onSuccess called after the entrant is on the waitlist
     * @param onFull called when the waitlist has no places left
     * @param onFailure called with exception when the join doesn't work
     */
    fun joinWaitlist(
        lotteryId: String,
        entrantId: String,
        onSuccess: () -> Unit,
        onFull: () -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        val lotteryRef = lotteriesRef.document(lotteryId)
        db.runTransaction { tx ->
            val lottery = tx.get(lotteryRef).toObject(Lottery::class.java)
                ?: throw FirebaseFirestoreException("Lottery not found", FirebaseFirestoreException.Code.NOT_FOUND)
            if (entrantId in lottery.waitlist) return@runTransaction true
            val cap = lottery.waitlistCapacity
            if (cap != null && lottery.waitlist.distinct().size >= cap) return@runTransaction false
            tx.update(lotteryRef, "waitlist", FieldValue.arrayUnion(entrantId))
            true
        }
            .addOnSuccessListener { joined -> if (joined) onSuccess() else onFull() }
            .addOnFailureListener { onFailure(it) }
    }

    fun sendInvite(
        lotteryId: String,
        fromOwnerId: String,
        toOwnerId: String,
        onSuccess: () -> Unit,
        onFailure: (Exception) -> Unit
    )
    {
        if(fromOwnerId.isBlank() || toOwnerId.isBlank() || toOwnerId == fromOwnerId) {
            onFailure(IllegalArgumentException("Owner ID is empty or cannot send invite to yourself"))
            return
        }

        invitesRef
            .whereEqualTo("lotteryId", lotteryId)
            .whereEqualTo("toOwnerId", toOwnerId)
            .whereEqualTo("status", "pending")
            .get()
            .addOnSuccessListener  { result ->
                if(result.isEmpty()) {
                    val documentRef = invitesRef.document()
                    val newInvite = LotteryInvite(
                        id = documentRef.id,
                        lotteryId = lotteryId,
                        fromOwnerId = fromOwnerId,
                        toOwnerId = toOwnerId,
                        status = "pending",
                        createdAt = Timestamp.now())
                    documentRef.set(newInvite)
                        .addOnSuccessListener { onSuccess() }
                        .addOnFailureListener { onFailure(it) }

                }
                else {
                    onFailure(IllegalStateException("This owner already has a pending invite."))
                }

            }
            .addOnFailureListener{ onFailure(it) }
    }

    fun declineInvite(
        inviteId: String,
        onSuccess: () -> Unit,
        onFailure: (Exception) -> Unit
    )
    {
        // if there is a blank ID, report the error safely
        if(inviteId.isBlank()) {
            onFailure(IllegalArgumentException("Invite ID is empty"))
            return
        }
        invitesRef.document(inviteId).update("status", "declined")

            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { onFailure(it) }
    }

    fun acceptInvite(
        invite: LotteryInvite,
        onSuccess: () -> Unit,
        onFailure: (Exception) -> Unit
    )
    {
        val inviteRef = invitesRef.document(invite.id)
        val lotteryRef = lotteriesRef.document(invite.lotteryId)
        db.runTransaction { tx ->
            val inviteDoc = tx.get(inviteRef)
            val lotteryDoc = tx.get(lotteryRef)

            if(inviteDoc.getString("status") != "pending") {
                throw (IllegalStateException("This invite has already been answered"))
            }

            if (!lotteryDoc.exists()) {
                throw (IllegalStateException("This lottery no longer exists"))
            }

            tx.update(inviteRef, "status", "accepted")
            tx.update(lotteryRef, "coOwnerIds", FieldValue.arrayUnion(invite.toOwnerId))
            null
        }
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { onFailure(it) }
    }

    fun listenToMyInvites(
        ownerId: String,
        onResult: (List<LotteryInvite>) -> Unit,
        onFailure: (Exception) -> Unit
    ): ListenerRegistration{
        return invitesRef
            .whereEqualTo("toOwnerId", ownerId)
            .whereEqualTo("status", "pending")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onFailure(error)
                    return@addSnapshotListener
                }
                val invites = snapshot?.documents
                    ?.mapNotNull { doc ->
                        doc.toObject(LotteryInvite::class.java)?.apply { id = doc.id }
                    }
                    ?.sortedByDescending { it.createdAt?.seconds ?: 0L }
                    ?: emptyList()
                onResult(invites)
            }
    }
    /**
     * Adds and removes a co-owner's own campsites in a lottery, leaving everyone
     * else's campsites alone. Runs in a transaction so it can't overwrite a change
     * someone else saved at the same moment, and refuses once the lottery is drawn.
     *
     * @param lotteryId Firestore document ID of the lottery
     * @param toAdd campsite IDs to put in the lottery
     * @param toRemove campsite IDs to take out of the lottery
     * @param onSuccess called after the change is saved
     * @param onFailure called with exception when the save doesn't work
     */
    fun updateMyCampsites(
        lotteryId: String,
        toAdd: List<String>,
        toRemove: List<String>,
        onSuccess: () -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        val lotteryRef = lotteriesRef.document(lotteryId)
        db.runTransaction { tx ->
            val lottery = tx.get(lotteryRef).toObject(Lottery::class.java)
                ?: throw IllegalStateException("This lottery no longer exists")
            if (lottery.status == "drawn") {
                throw IllegalStateException("This lottery has been drawn, so its campsites can't change")
            }
            val updated = (lottery.campsiteIds - toRemove.toSet() + toAdd).distinct()
            if (updated.isEmpty()) {
                throw IllegalStateException("A lottery needs at least one campsite")
            }
            tx.update(lotteryRef, "campsiteIds", updated)
            null
        }
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { onFailure(it) }
    }

    }




