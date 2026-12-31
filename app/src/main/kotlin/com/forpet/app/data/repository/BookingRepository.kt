package com.forpet.app.data.repository

import android.util.Log
import com.forpet.app.data.firebase.BackendClient
import com.forpet.app.data.firebase.FirebaseClient
import com.forpet.app.data.model.Booking
import com.forpet.app.data.model.BookingStatus
import com.forpet.app.data.model.ChatMessage
import com.forpet.app.data.model.PetSnapshot
import com.forpet.app.data.model.ProviderSnapshot
import com.forpet.app.data.model.ServiceReport
import com.forpet.app.data.model.ServiceSnapshot
import com.forpet.app.data.model.ServiceType
import com.forpet.app.data.model.SyncState
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class BookingRepository(
    private val db: FirebaseFirestore = FirebaseClient.firestore,
    private val functions: FirebaseFunctions = FirebaseClient.functions,
) {
    fun observeOwnerBookings(uid: String): Flow<SyncState<List<Booking>>> = callbackFlow {
        trySend(SyncState.Loading)
        val reg = db.collection("bookings")
            .whereEqualTo("ownerUid", uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "Owner bookings listener error: ${error.code}")
                    trySend(error.toSyncError("your bookings"))
                    return@addSnapshotListener
                }
                val items = snap?.documents?.mapNotNull { it.toBooking() }
                    ?.sortedBy { it.providerSnapshot.slotStartAtMillis }
                    ?: emptyList()
                trySend(SyncState.Ready(items))
            }
        awaitClose { reg.remove() }
    }

    fun observeProviderBookings(uid: String): Flow<SyncState<List<Booking>>> = callbackFlow {
        trySend(SyncState.Loading)
        val reg = db.collection("bookings")
            .whereEqualTo("providerUid", uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "Provider bookings listener error: ${error.code}")
                    trySend(error.toSyncError("booking requests"))
                    return@addSnapshotListener
                }
                val items = snap?.documents?.mapNotNull { it.toBooking() }
                    ?.sortedWith(
                        compareBy<Booking> {
                            when (it.status) {
                                BookingStatus.WAITING -> 0
                                BookingStatus.CONFIRMED -> 1
                                else -> 2
                            }
                        }.thenBy { it.providerSnapshot.slotStartAtMillis },
                    )
                    ?: emptyList()
                trySend(SyncState.Ready(items))
            }
        awaitClose { reg.remove() }
    }

    suspend fun createBookingRequest(
        providerUid: String,
        serviceId: String,
        slotId: String,
        petId: String,
        note: String = "",
        expectedPriceInr: Long? = null,
        expectedDurationMinutes: Int? = null,
    ): Result<String> = runCatching {
        val payload = buildMap<String, Any> {
            put("providerUid", providerUid)
            put("serviceId", serviceId)
            put("slotId", slotId)
            put("petId", petId)
            val cleanNote = note.trim().take(300)
            if (cleanNote.isNotEmpty()) put("note", cleanNote)
            if (expectedPriceInr != null && expectedPriceInr > 0L) {
                put("expectedPriceInr", expectedPriceInr)
            }
            if (expectedDurationMinutes != null && expectedDurationMinutes > 0) {
                put("expectedDurationMinutes", expectedDurationMinutes)
            }
        }
        val data = BackendClient.call("createBookingRequest", payload, functions = functions)
        val bookingId = (data["bookingId"] as? String)?.trim().orEmpty()
        require(bookingId.isNotEmpty()) { "Booking service returned an invalid booking ID." }
        bookingId
    }

    suspend fun submitReview(
        bookingId: String,
        rating: Int,
        comment: String,
    ): Result<Pair<Double, Int>> = runCatching {
        val data = BackendClient.call(
            "submitReview",
            mapOf(
                "bookingId" to bookingId,
                "rating" to rating.coerceIn(1, 5),
                "comment" to comment.trim().take(400),
            ),
            functions = functions,
        )
        val avg = (data["averageRating"] as? Number)?.toDouble() ?: rating.toDouble()
        val count = (data["reviewCount"] as? Number)?.toInt() ?: 1
        avg to count
    }

    suspend fun confirmBooking(bookingId: String): Result<Int> = runCatching {
        val data = BackendClient.call("confirmBooking", mapOf("bookingId" to bookingId), functions = functions)
        (data["autoDeclinedCount"] as? Number)?.toInt() ?: 0
    }

    suspend fun declineBooking(bookingId: String, reason: String? = null): Result<Unit> = runCatching {
        val payload = buildMap<String, Any> {
            put("bookingId", bookingId)
            if (!reason.isNullOrBlank()) put("reason", reason)
        }
        BackendClient.call("declineBooking", payload, functions = functions)
    }

    suspend fun cancelBooking(
        bookingId: String,
        reason: String? = null,
        expectedStatus: String? = null,
    ): Result<Unit> = runCatching {
        val payload = buildMap<String, Any> {
            put("bookingId", bookingId)
            val cleanReason = reason?.trim()?.take(240).orEmpty()
            if (cleanReason.isNotEmpty()) put("reason", cleanReason)
            if (!expectedStatus.isNullOrBlank()) put("expectedStatus", expectedStatus)
        }
        BackendClient.call("cancelBooking", payload, functions = functions)
    }

    suspend fun fetchOwnerPhone(bookingId: String): String? {
        return try {
            val snap = db.collection("bookings")
                .document(bookingId)
                .collection("private")
                .document("contact")
                .get()
                .await()
            if (!snap.exists()) return null
            val status = snap.getString("status")
            if (status != null && !status.equals("confirmed", ignoreCase = true)) return null
            val expiresAtMillis = snap.getTimestamp("expiresAt")?.toDate()?.time
            if (expiresAtMillis != null && expiresAtMillis <= System.currentTimeMillis()) return null
            snap.getString("ownerPhone")?.takeIf { it.isNotBlank() }
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                e.code == FirebaseFirestoreException.Code.NOT_FOUND
            ) {
                null
            } else {
                Log.w(TAG, "fetchOwnerPhone failed: ${e.code}")
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun revokeBookingPhone(bookingId: String): Result<Unit> = runCatching {
        BackendClient.call("revokeBookingPhone", mapOf("bookingId" to bookingId), functions = functions)
    }

    suspend fun completeBooking(bookingId: String): Result<Unit> = runCatching {
        BackendClient.call("completeBooking", mapOf("bookingId" to bookingId), functions = functions)
    }

    suspend fun saveServiceReport(
        bookingId: String,
        mood: String,
        food: String,
        medicine: String,
        notes: String,
    ): Result<Unit> = runCatching {
        val cleanMood = mood.trim()
        val cleanFood = food.trim()
        val cleanMedicine = medicine.trim()
        val cleanNotes = notes.trim()
        require(cleanMood.length <= 60) { "Mood must be 60 characters or fewer (currently ${cleanMood.length})." }
        require(cleanFood.length <= 120) { "Food notes must be 120 characters or fewer (currently ${cleanFood.length})." }
        require(cleanMedicine.length <= 120) {
            "Medication instructions must be 120 characters or fewer (currently ${cleanMedicine.length})."
        }
        require(cleanNotes.length <= 400) { "Visit notes must be 400 characters or fewer (currently ${cleanNotes.length})." }
        BackendClient.call(
            "saveServiceReport",
            mapOf(
                "bookingId" to bookingId,
                "mood" to cleanMood,
                "food" to cleanFood,
                "medicine" to cleanMedicine,
                "notes" to cleanNotes,
            ),
            functions = functions,
        )
    }

    fun observeMessages(bookingId: String): Flow<SyncState<List<ChatMessage>>> = callbackFlow {
        trySend(SyncState.Loading)
        val reg = db.collection("bookings").document(bookingId)
            .collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limitToLast(100)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "Chat listener error: ${error.code}")
                    trySend(error.toSyncError("chat messages"))
                    return@addSnapshotListener
                }
                val items = snap?.documents?.map { doc ->
                    ChatMessage(
                        id = doc.id,
                        senderUid = doc.getString("senderUid").orEmpty(),
                        senderName = doc.getString("senderName").orEmpty(),
                        text = doc.getString("text").orEmpty(),
                        createdAtMillis = doc.getTimestamp("createdAt")?.toDate()?.time ?: 0L,
                    )
                } ?: emptyList()
                trySend(SyncState.Ready(items))
            }
        awaitClose { reg.remove() }
    }

    suspend fun sendMessage(
        bookingId: String,
        text: String,
        clientMessageId: String? = null,
    ): Result<Unit> = runCatching {
        val clean = text.trim()
        require(clean.isNotEmpty() && clean.length <= 500) { "Message must be 1–500 characters." }
        val payload = buildMap<String, Any> {
            put("bookingId", bookingId)
            put("text", clean)
            if (!clientMessageId.isNullOrBlank()) put("clientMessageId", clientMessageId)
        }
        BackendClient.call("sendBookingMessage", payload, functions = functions)
    }

    suspend fun rescheduleBooking(bookingId: String, newSlotId: String): Result<Map<String, Any?>> = runCatching {
        BackendClient.call(
            "rescheduleBooking",
            mapOf("bookingId" to bookingId, "newSlotId" to newSlotId),
            functions = functions,
        )
    }

    suspend fun exportAccountData(): Result<Map<String, Any?>> = runCatching {
        BackendClient.call("exportAccountData", emptyMap(), functions = functions)
    }

    suspend fun redeemLoyaltyPoints(
        points: Int = 50,
        idempotencyKey: String = java.util.UUID.randomUUID().toString(),
    ): Result<Map<String, Any?>> = runCatching {
        BackendClient.call(
            "redeemLoyaltyPoints",
            mapOf("points" to points, "idempotencyKey" to idempotencyKey),
            functions = functions,
        )
    }

    private fun DocumentSnapshot.toBooking(): Booking? {
        if (!exists()) return null
        val svcMap = get("serviceSnapshot") as? Map<*, *>
        val petMap = get("petSnapshot") as? Map<*, *>
        val provMap = get("providerSnapshot") as? Map<*, *>
        val reportMap = get("serviceReport") as? Map<*, *>
        val slotStart = (provMap?.get("slotStartAt") as? Timestamp)?.toDate()?.time ?: 0L
        val report = reportMap?.let {
            ServiceReport(
                mood = it["mood"] as? String ?: "",
                food = it["food"] as? String ?: "",
                medicine = it["medicine"] as? String ?: "",
                notes = it["notes"] as? String ?: "",
            )
        }
        val rawBehavior = petMap?.get("behaviorTags") as? List<*>
        val status = BookingStatus.fromId(getString("status"))
        val ownerPhoneHidden = getBoolean("ownerPhoneHidden") ?: false
        val ownerPhoneExpiresAtMillis = getTimestamp("ownerPhoneExpiresAt")?.toDate()?.time
        val rawOwnerPhone = getString("ownerPhone")?.takeIf { it.isNotBlank() }
        val nowMillis = System.currentTimeMillis()
        val visibleLegacyPhone = if (
            status == BookingStatus.CONFIRMED &&
            !ownerPhoneHidden &&
            (ownerPhoneExpiresAtMillis != null && ownerPhoneExpiresAtMillis > nowMillis)
        ) {
            rawOwnerPhone
        } else {
            null
        }
        val blockedSlotIds = (get("blockedSlotIds") as? List<*>)
            ?.mapNotNull { it as? String }
            ?: emptyList()

        return Booking(
            id = id,
            ownerUid = getString("ownerUid").orEmpty(),
            providerUid = getString("providerUid").orEmpty(),
            slotId = getString("slotId").orEmpty(),
            status = status,
            ownerName = getString("ownerName").orEmpty(),
            ownerNote = getString("ownerNote").orEmpty(),
            ownerPhone = visibleLegacyPhone,
            ownerPhoneExpiresAtMillis = ownerPhoneExpiresAtMillis,
            ownerPhoneHidden = ownerPhoneHidden,
            blockedSlotIds = blockedSlotIds,
            cancelledBy = getString("cancelledBy")?.takeIf { it.isNotBlank() },
            cancelReason = getString("cancelReason")?.takeIf { it.isNotBlank() },
            declineReason = getString("declineReason"),
            ownerDeleted = getBoolean("ownerDeleted") ?: false,
            providerDeleted = getBoolean("providerDeleted") ?: false,
            reviewSubmitted = getBoolean("reviewSubmitted") ?: false,
            reviewRating = getLong("reviewRating")?.toInt(),
            serviceReport = report,
            serviceSnapshot = ServiceSnapshot(
                serviceId = svcMap?.get("serviceId") as? String ?: "",
                name = svcMap?.get("name") as? String ?: "",
                durationMinutes = (svcMap?.get("durationMinutes") as? Number)?.toInt() ?: 0,
                priceInr = (svcMap?.get("priceInr") as? Number)?.toLong() ?: 0L,
            ),
            petSnapshot = PetSnapshot(
                petId = petMap?.get("petId") as? String ?: "",
                name = petMap?.get("name") as? String ?: "",
                type = petMap?.get("type") as? String ?: "",
                breed = petMap?.get("breed") as? String ?: "",
                age = petMap?.get("age") as? String ?: "",
                notes = petMap?.get("notes") as? String ?: "",
                weightKg = petMap?.get("weightKg") as? String ?: "",
                allergies = petMap?.get("allergies") as? String ?: "",
                behaviorTags = rawBehavior?.mapNotNull { it as? String } ?: emptyList(),
            ),
            providerSnapshot = ProviderSnapshot(
                businessName = provMap?.get("businessName") as? String ?: "",
                area = provMap?.get("area") as? String ?: "",
                serviceType = ServiceType.fromId(provMap?.get("serviceType") as? String),
                cancellationPolicy = provMap?.get("cancellationPolicy") as? String ?: "",
                preVisitChecklist = provMap?.get("preVisitChecklist") as? String ?: "",
                slotDateKey = provMap?.get("slotDateKey") as? String ?: "",
                slotTimeLabel = provMap?.get("slotTimeLabel") as? String ?: "",
                slotStartAtMillis = slotStart,
            ),
        )
    }

    private companion object {
        const val TAG = "ForpetBookingRepo"
    }
}
