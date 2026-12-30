package com.forpet.app.data.repository

import android.util.Log
import com.forpet.app.core.format.Formatters
import com.forpet.app.core.media.ImageHelper
import com.forpet.app.data.firebase.FirebaseClient
import com.forpet.app.data.model.AdoptionListing
import com.forpet.app.data.model.LostPetAlert
import com.forpet.app.data.model.SupportTicket
import com.forpet.app.data.model.SyncState
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class CommunityRepository(
    private val db: FirebaseFirestore = FirebaseClient.firestore,
) {
    fun observeLostPets(): Flow<SyncState<List<LostPetAlert>>> = callbackFlow {
        trySend(SyncState.Loading)
        val reg = db.collection("lostPets")
            .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "Lost pets listener error: ${error.code}")
                    trySend(error.toSyncError("lost-pet alerts"))
                    return@addSnapshotListener
                }
                val items = snap?.documents?.map { doc ->
                    LostPetAlert(
                        id = doc.id,
                        reporterUid = doc.getString("reporterUid").orEmpty(),
                        petName = doc.getString("petName").orEmpty(),
                        petType = doc.getString("petType").orEmpty(),
                        area = doc.getString("area").orEmpty(),
                        description = doc.getString("description").orEmpty(),
                        contactPhone = doc.getString("contactPhone").orEmpty(),
                        status = doc.getString("status").orEmpty().ifBlank { "lost" },
                        createdAtMillis = doc.getTimestamp("createdAt")?.toDate()?.time ?: 0L,
                        photoDataUrl = doc.getString("photoDataUrl").orEmpty(),
                    )
                }?.sortedByDescending { it.createdAtMillis } ?: emptyList()
                trySend(SyncState.Ready(items))
            }
        awaitClose { reg.remove() }
    }

    suspend fun postLostPet(
        uid: String,
        petName: String,
        petType: String,
        area: String,
        description: String,
        contactPhone: String,
        photoDataUrl: String = "",
    ): Result<Unit> = runCatching {
        val cleanPetName = petName.trim()
        val cleanPetType = petType.trim()
        val cleanArea = area.trim()
        val cleanPhone = Formatters.normalizePhone(contactPhone)
        val cleanPhoto = photoDataUrl.trim()
        require(cleanPetName.length >= 2) { "Please enter the pet's name." }
        require(cleanPetType.isNotEmpty()) { "Please enter the pet type (e.g. Dog, Cat)." }
        require(cleanArea.length >= 2) { "Please enter the area where the pet was last seen." }
        require(Formatters.isValidPhone(cleanPhone)) { "Please enter a valid contact phone number." }
        val cleanDescription = description.trim()
        require(cleanPetName.length <= 60) { "Pet name must be 60 characters or fewer." }
        require(cleanPetType.length <= 30) { "Pet type must be 30 characters or fewer." }
        require(cleanArea.length <= 80) { "Area must be 80 characters or fewer." }
        require(cleanDescription.length in 5..400) {
            "Please describe the pet in 5 to 400 characters."
        }
        require(ImageHelper.isValidPhotoDataUrl(cleanPhoto)) {
            "Photo must be a compressed JPEG under 130 KB."
        }
        db.collection("lostPets").document().set(
            hashMapOf(
                "reporterUid" to uid,
                "petName" to cleanPetName.take(60),
                "petType" to cleanPetType.take(30),
                "area" to cleanArea.take(80),
                "description" to cleanDescription,
                "contactPhone" to cleanPhone.take(24),
                "photoDataUrl" to cleanPhoto,
                "status" to "lost",
                "createdAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    suspend fun markLostPetFound(alertId: String): Result<Unit> = runCatching {
        db.collection("lostPets").document(alertId).update("status", "found").await()
    }

    fun observeAdoptions(): Flow<SyncState<List<AdoptionListing>>> = callbackFlow {
        trySend(SyncState.Loading)
        val reg = db.collection("adoptions")
            .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "Adoptions listener error: ${error.code}")
                    trySend(error.toSyncError("adoption listings"))
                    return@addSnapshotListener
                }
                val live = snap?.documents?.map { doc ->
                    AdoptionListing(
                        id = doc.id,
                        posterUid = doc.getString("posterUid").orEmpty(),
                        petName = doc.getString("petName").orEmpty(),
                        petType = doc.getString("petType").orEmpty(),
                        breed = doc.getString("breed").orEmpty(),
                        age = doc.getString("age").orEmpty(),
                        shelterName = doc.getString("shelterName").orEmpty(),
                        area = doc.getString("area").orEmpty(),
                        description = doc.getString("description").orEmpty(),
                        contactPhone = doc.getString("contactPhone").orEmpty(),
                        status = doc.getString("status").orEmpty().ifBlank { "available" },
                        isExample = false,
                    )
                } ?: emptyList()
                trySend(SyncState.Ready(live))
            }
        awaitClose { reg.remove() }
    }

    suspend fun postAdoption(
        uid: String,
        petName: String,
        petType: String,
        breed: String,
        age: String,
        shelterName: String,
        area: String,
        description: String,
        contactPhone: String,
    ): Result<Unit> = runCatching {
        val cleanPhone = Formatters.normalizePhone(contactPhone)
        require(Formatters.isValidPhone(cleanPhone)) { "Please enter a valid contact phone number." }
        val cleanPetName = petName.trim()
        val cleanArea = area.trim()
        val cleanDescription = description.trim()
        require(cleanPetName.length in 1..60) { "Please enter the pet's name." }
        require(cleanArea.length in 2..80) { "Please enter the area." }
        require(cleanDescription.length <= 600) { "Description must be 600 characters or fewer." }
        db.collection("adoptions").document().set(
            hashMapOf(
                "posterUid" to uid,
                "petName" to cleanPetName,
                "petType" to petType.trim().take(30),
                "breed" to breed.trim().take(60),
                "age" to age.trim().take(30),
                "shelterName" to shelterName.trim().take(80),
                "area" to cleanArea,
                "description" to cleanDescription,
                "contactPhone" to cleanPhone.take(24),
                "status" to "available",
                "createdAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    fun observeMySupportTickets(uid: String): Flow<SyncState<List<SupportTicket>>> = callbackFlow {
        trySend(SyncState.Loading)
        val reg = db.collection("supportTickets")
            .whereEqualTo("reporterUid", uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "Support tickets listener error: ${error.code}")
                    trySend(error.toSyncError("support tickets"))
                    return@addSnapshotListener
                }
                val items = snap?.documents?.map { doc ->
                    SupportTicket(
                        id = doc.id,
                        category = doc.getString("category").orEmpty(),
                        subject = doc.getString("subject").orEmpty(),
                        details = doc.getString("details").orEmpty(),
                        targetId = doc.getString("targetId").orEmpty(),
                        status = doc.getString("status").orEmpty(),
                        createdAtMillis = doc.getTimestamp("createdAt")?.toDate()?.time ?: 0L,
                    )
                }?.sortedByDescending { it.createdAtMillis } ?: emptyList()
                trySend(SyncState.Ready(items))
            }
        awaitClose { reg.remove() }
    }

    suspend fun submitSupportTicket(
        uid: String,
        category: String,
        subject: String,
        details: String,
        targetId: String = "",
    ): Result<Unit> = runCatching {
        val cleanSubject = subject.trim()
        val cleanDetails = details.trim()
        require(category in setOf("support", "report_provider", "report_owner", "bug")) {
            "Please choose a valid ticket category."
        }
        require(cleanSubject.length in 3..100) { "Subject must be 3 to 100 characters." }
        require(cleanDetails.length in 5..600) { "Details must be 5 to 600 characters." }
        db.collection("supportTickets").document().set(
            hashMapOf(
                "reporterUid" to uid,
                "category" to category,
                "subject" to cleanSubject,
                "details" to cleanDetails,
                "targetId" to targetId.trim().take(80),
                "status" to "open",
                "createdAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    private companion object {
        const val TAG = "ForpetCommunity"
    }
}
