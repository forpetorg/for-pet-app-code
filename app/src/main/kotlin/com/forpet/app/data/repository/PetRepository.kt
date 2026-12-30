package com.forpet.app.data.repository

import android.util.Log
import com.forpet.app.core.media.ImageHelper
import com.forpet.app.data.firebase.FirebaseClient
import com.forpet.app.data.model.Pet
import com.forpet.app.data.model.SyncState
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class PetRepository(
    private val db: FirebaseFirestore = FirebaseClient.firestore,
) {
    fun observePets(uid: String): Flow<SyncState<List<Pet>>> = callbackFlow {
        trySend(SyncState.Loading)
        val reg = db.collection("users").document(uid).collection("pets")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "Pets listener error: ${error.code}")
                    trySend(error.toSyncError("your pets"))
                    return@addSnapshotListener
                }
                val list = snap?.documents?.map { doc ->
                    val rawTags = doc.get("behaviorTags") as? List<*>
                    Pet(
                        id = doc.id,
                        name = doc.getString("name").orEmpty(),
                        type = doc.getString("type").orEmpty(),
                        breed = doc.getString("breed").orEmpty(),
                        age = doc.getString("age").orEmpty(),
                        notes = doc.getString("notes").orEmpty(),
                        weightKg = doc.get("weightKg")?.toString().orEmpty(),
                        allergies = doc.getString("allergies").orEmpty(),
                        microchipNumber = doc.getString("microchipNumber").orEmpty(),
                        behaviorTags = rawTags?.mapNotNull { it as? String } ?: emptyList(),
                        emergencyVetName = doc.getString("emergencyVetName").orEmpty(),
                        emergencyVetPhone = doc.getString("emergencyVetPhone").orEmpty(),
                        lastVaccineName = doc.getString("lastVaccineName").orEmpty(),
                        vaccineDueDate = doc.getString("vaccineDueDate").orEmpty(),
                        photoDataUrl = doc.getString("photoDataUrl").orEmpty(),
                    )
                }?.sortedBy { it.name.lowercase() } ?: emptyList()
                trySend(SyncState.Ready(list))
            }
        awaitClose { reg.remove() }
    }

    suspend fun savePet(uid: String, pet: Pet): Result<String> = runCatching {
        val name = pet.name.trim()
        val type = pet.type.trim()
        val cleanPhoto = pet.photoDataUrl.trim()
        require(name.length in 1..60) { "Please enter your pet's name." }
        require(type.length in 1..30) { "Please enter your pet's type (e.g. Dog, Cat)." }
        require(ImageHelper.isValidPhotoDataUrl(cleanPhoto)) {
            "Pet photo must be a compressed JPEG under 130 KB."
        }
        val dueDate = pet.vaccineDueDate.trim()
        if (dueDate.isNotEmpty()) {
            if (!Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(dueDate)) {
                error("Vaccine due date must be YYYY-MM-DD (e.g. 2027-03-15).")
            }
            val parsed = runCatching { java.time.LocalDate.parse(dueDate) }.getOrNull()
            require(parsed != null) { "Please enter a valid calendar date for the vaccine due date." }
        }
        val cleanMicrochip = pet.microchipNumber.trim()
        require(cleanMicrochip.length <= 64) {
            "Microchip number must be 64 characters or fewer (currently ${cleanMicrochip.length})."
        }
        val cleanAllergies = pet.allergies.trim()
        require(cleanAllergies.length <= 200) {
            "Allergy notes must be 200 characters or fewer (currently ${cleanAllergies.length})."
        }
        val cleanNotes = pet.notes.trim()
        require(cleanNotes.length <= 400) {
            "Pet notes must be 400 characters or fewer (currently ${cleanNotes.length})."
        }
        val rawWeight = pet.weightKg.trim().replace(Regex("(?i)\\s*kg\\s*$"), "").trim()
        if (rawWeight.isNotEmpty()) {
            val numericWeight = rawWeight.toDoubleOrNull()
            require(numericWeight == null || numericWeight >= 0.0) {
                "Pet weight cannot be negative."
            }
        }

        val payload = hashMapOf<String, Any>(
            "name" to name,
            "type" to type,
            "breed" to pet.breed.trim().take(60),
            "age" to pet.age.trim().take(30),
            "notes" to cleanNotes,
            "weightKg" to rawWeight.take(20),
            "allergies" to cleanAllergies,
            "microchipNumber" to pet.microchipNumber.trim().take(64),
            "behaviorTags" to pet.behaviorTags.take(6),
            "emergencyVetName" to pet.emergencyVetName.trim().take(80),
            "emergencyVetPhone" to pet.emergencyVetPhone.trim().take(24),
            "lastVaccineName" to pet.lastVaccineName.trim().take(80),
            "vaccineDueDate" to dueDate,
            "photoDataUrl" to cleanPhoto,
            "updatedAt" to FieldValue.serverTimestamp(),
        )

        val col = db.collection("users").document(uid).collection("pets")
        if (pet.id.isBlank()) {
            val docRef = col.document()
            payload["createdAt"] = FieldValue.serverTimestamp()
            docRef.set(payload).await()
            docRef.id
        } else {
            col.document(pet.id).set(payload, SetOptions.merge()).await()
            pet.id
        }
    }

    suspend fun deletePet(uid: String, petId: String): Result<Unit> = runCatching {
        db.collection("users").document(uid).collection("pets").document(petId)
            .delete()
            .await()
    }

    private companion object {
        const val TAG = "ForpetPetRepo"
    }
}
