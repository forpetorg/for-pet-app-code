package com.forpet.app.data.repository

import android.util.Log
import com.forpet.app.core.format.Formatters
import com.forpet.app.core.media.ImageHelper
import com.forpet.app.data.firebase.BackendClient
import com.forpet.app.data.firebase.FirebaseClient
import com.forpet.app.data.model.OpenTimeSlot
import com.forpet.app.data.model.ProviderApprovalStatus
import com.forpet.app.data.model.ProviderDetail
import com.forpet.app.data.model.ProviderReview
import com.forpet.app.data.model.ProviderSummary
import com.forpet.app.data.model.ProviderVerification
import com.forpet.app.data.model.VerificationProof
import com.forpet.app.data.model.ServiceItem
import com.forpet.app.data.model.ServiceType
import com.forpet.app.data.model.SyncState
import com.forpet.app.data.model.VerificationIdType
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Date

class ProviderRepository(
    private val db: FirebaseFirestore = FirebaseClient.firestore,
    private val functions: FirebaseFunctions = FirebaseClient.functions,
) {
    /**
     * Fetches live active providers from Firestore only (zero mock/example data).
     * Throws on real Firestore failures so Explore can show Retry.
     */
    suspend fun fetchVerificationProofs(providerId: String): Result<List<VerificationProof>> = runCatching {
        val snap = db.collection("providers")
            .document(providerId)
            .collection("verificationProofs")
            .orderBy("uploadedAt", Query.Direction.DESCENDING)
            .limit(10)
            .get()
            .await()
        snap.documents.map { doc ->
            VerificationProof(
                id = doc.id,
                label = doc.getString("label").orEmpty(),
                photoDataUrl = doc.getString("photoDataUrl").orEmpty(),
                uploadedAtMillis = doc.getTimestamp("uploadedAt")?.toDate()?.time ?: 0L,
            )
        }.sortedByDescending { it.uploadedAtMillis }
    }

    suspend fun uploadVerificationProof(
        providerId: String,
        label: String,
        photoDataUrl: String,
    ): Result<String> = runCatching {
        val cleanLabel = label.trim().take(60)
        require(cleanLabel.length >= 2) { "Please select or enter a document label." }
        val cleanPhoto = photoDataUrl.trim()
        require(cleanPhoto.isNotBlank() && ImageHelper.isValidPhotoDataUrl(cleanPhoto)) {
            "Document photo is invalid or too large."
        }
        val ref = db.collection("providers")
            .document(providerId)
            .collection("verificationProofs")
            .document()
        ref.set(
            hashMapOf(
                "label" to cleanLabel,
                "photoDataUrl" to cleanPhoto,
                "uploadedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        ref.id
    }

    suspend fun deleteVerificationProof(providerId: String, proofId: String): Result<Unit> = runCatching {
        db.collection("providers")
            .document(providerId)
            .collection("verificationProofs")
            .document(proofId)
            .delete()
            .await()
    }

    suspend fun fetchAdminProviders(): Result<List<ProviderSummary>> = runCatching {
        val merged = LinkedHashMap<String, ProviderSummary>()

        // Paginate pending applications independently so none are hidden beyond the first 100 docs.
        var lastPending: DocumentSnapshot? = null
        var pendingPages = 0
        do {
            var pendingQuery: Query = db.collection("providers")
                .whereEqualTo("approvalStatus", ProviderApprovalStatus.PENDING.id)
                .orderBy(FieldPath.documentId())
                .limit(PROVIDERS_PAGE_SIZE)
            if (lastPending != null) {
                pendingQuery = pendingQuery.startAfter(lastPending)
            }
            val pendingSnap = pendingQuery.get().await()
            for (doc in pendingSnap.documents) {
                doc.toProviderSummary()?.let { merged[it.id] = it }
            }
            lastPending = pendingSnap.documents.lastOrNull()
            pendingPages += 1
        } while (pendingSnap.size() >= PROVIDERS_PAGE_SIZE && pendingPages < MAX_PROVIDER_PAGES)

        val allSnap = db.collection("providers")
            .orderBy(FieldPath.documentId())
            .limit(PROVIDERS_PAGE_SIZE)
            .get()
            .await()
        for (doc in allSnap.documents) {
            doc.toProviderSummary()?.let { merged.putIfAbsent(it.id, it) }
        }
        merged.values.sortedWith(
            compareBy<ProviderSummary> {
                when (it.approvalStatus) {
                    ProviderApprovalStatus.PENDING -> 0
                    ProviderApprovalStatus.REJECTED -> 1
                    ProviderApprovalStatus.APPROVED -> 2
                }
            }.thenBy { it.businessName.lowercase(java.util.Locale.ROOT) },
        )
    }

    suspend fun reviewProvider(
        providerUid: String,
        decision: ProviderApprovalStatus,
        reason: String = "",
    ): Result<Unit> = runCatching {
        BackendClient.call(
            "admin/reviewProvider",
            mapOf(
                "providerUid" to providerUid,
                "decision" to decision.id,
                "reason" to reason.trim().take(240),
            ),
            functions = functions,
        )
    }

    suspend fun fetchExploreProviders(): Result<List<ProviderSummary>> = runCatching {
        val collected = LinkedHashMap<String, ProviderSummary>()
        var lastDoc: DocumentSnapshot? = null
        var pages = 0
        do {
            var query: Query = db.collection("providers")
                .whereEqualTo("approvalStatus", ProviderApprovalStatus.APPROVED.id)
                .orderBy(FieldPath.documentId(), Query.Direction.ASCENDING)
                .limit(PROVIDERS_PAGE_SIZE)
            if (lastDoc != null) {
                query = query.startAfter(lastDoc)
            }
            val snap = query.get().await()
            for (doc in snap.documents) {
                doc.toProviderSummary()
                    ?.takeIf { it.approvalStatus == ProviderApprovalStatus.APPROVED }
                    ?.let { collected[it.id] = it }
            }
            lastDoc = snap.documents.lastOrNull()
            pages += 1
        } while (snap.size() >= PROVIDERS_PAGE_SIZE && pages < MAX_PROVIDER_PAGES)

        // Keep paused/out-of-service approved providers visible, sorted below active ones.
        collected.values.sortedWith(
            compareByDescending<ProviderSummary> { it.isActive }
                .thenBy { it.businessName.lowercase(java.util.Locale.ROOT) },
        )
    }

    suspend fun fetchProviderDetail(providerId: String): Result<ProviderDetail> = runCatching {
        val providerRef = db.collection("providers").document(providerId)
        val providerSnap = providerRef.get().await()
        val summary = providerSnap.toProviderSummary()
            ?: error("This provider listing is no longer available.")

        val servicesSnap = providerRef.collection("services").get().await()
        val services = servicesSnap.documents.mapNotNull { it.toServiceItem() }
            .sortedBy { it.priceInr }

        val nowMillis = System.currentTimeMillis() - 60_000L
        // Paginate future slots by startAt so a fully booked prefix never hides later open slots
        // (and avoids requiring a new composite index on status + startAt).
        val openTimes = mutableListOf<OpenTimeSlot>()
        var lastSlotDoc: DocumentSnapshot? = null
        var slotPages = 0
        do {
            var slotsQuery: Query = providerRef.collection("openTimes")
                .whereGreaterThanOrEqualTo("startAt", Timestamp(Date(nowMillis)))
                .orderBy("startAt", Query.Direction.ASCENDING)
                .limit(SLOTS_PAGE_SIZE)
            if (lastSlotDoc != null) {
                slotsQuery = slotsQuery.startAfter(lastSlotDoc)
            }
            val slotsSnap = slotsQuery.get().await()
            for (doc in slotsSnap.documents) {
                val slot = doc.toOpenTimeSlot() ?: continue
                if (!slot.isBooked && slot.startAtMillis >= nowMillis) {
                    openTimes += slot
                    if (openTimes.size >= OPEN_SLOTS_TARGET) break
                }
            }
            lastSlotDoc = slotsSnap.documents.lastOrNull()
            slotPages += 1
        } while (
            slotsSnap.size() >= SLOTS_PAGE_SIZE &&
            openTimes.size < OPEN_SLOTS_TARGET &&
            slotPages < MAX_SLOT_PAGES
        )

        // #40: Sort by newest review first before limiting results.
        val reviewsSnap = providerRef.collection("reviews")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .get()
            .await()
        val reviews = reviewsSnap.documents.mapNotNull { it.toProviderReview() }

        ProviderDetail(
            summary = summary,
            services = services,
            openTimes = openTimes,
            reviews = reviews,
        )
    }

    fun observeMyListing(uid: String): Flow<SyncState<ProviderSummary?>> = callbackFlow {
        trySend(SyncState.Loading)
        val reg = db.collection("providers").document(uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "My listing listener error: ${error.code}")
                    trySend(error.toSyncError("your provider listing"))
                    return@addSnapshotListener
                }
                trySend(SyncState.Ready(snap?.toProviderSummary()))
            }
        awaitClose { reg.remove() }
    }

    fun observeServices(providerId: String): Flow<SyncState<List<ServiceItem>>> = callbackFlow {
        trySend(SyncState.Loading)
        val reg = db.collection("providers").document(providerId).collection("services")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "Services listener error: ${error.code}")
                    trySend(error.toSyncError("services"))
                    return@addSnapshotListener
                }
                val items = snap?.documents?.mapNotNull { it.toServiceItem() }
                    ?.sortedBy { it.priceInr } ?: emptyList()
                trySend(SyncState.Ready(items))
            }
        awaitClose { reg.remove() }
    }

    fun observeOpenTimes(providerId: String): Flow<SyncState<List<OpenTimeSlot>>> = callbackFlow {
        trySend(SyncState.Loading)
        val reg = db.collection("providers").document(providerId).collection("openTimes")
            .orderBy("startAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "Open times listener error: ${error.code}")
                    trySend(error.toSyncError("open times"))
                    return@addSnapshotListener
                }
                val items = snap?.documents?.mapNotNull { it.toOpenTimeSlot() } ?: emptyList()
                trySend(SyncState.Ready(items))
            }
        awaitClose { reg.remove() }
    }

    fun observeSavedProviderIds(uid: String): Flow<SyncState<Set<String>>> = callbackFlow {
        trySend(SyncState.Loading)
        val reg = db.collection("users").document(uid).collection("savedProviders")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "Saved providers listener error: ${error.code}")
                    trySend(error.toSyncError("saved providers"))
                    return@addSnapshotListener
                }
                trySend(SyncState.Ready(snap?.documents?.map { it.id }?.toSet() ?: emptySet()))
            }
        awaitClose { reg.remove() }
    }

    suspend fun toggleSavedProvider(uid: String, providerId: String, currentlySaved: Boolean): Result<Unit> =
        runCatching {
            val ref = db.collection("users").document(uid).collection("savedProviders").document(providerId)
            if (currentlySaved) {
                ref.delete().await()
            } else {
                ref.set(hashMapOf("savedAt" to FieldValue.serverTimestamp())).await()
            }
        }

    suspend fun fetchVerification(uid: String): ProviderVerification? {
        return try {
            val snap = db.collection("providers").document(uid)
                .collection("private").document("verification")
                .get()
                .await()
            if (!snap.exists()) return null
            ProviderVerification(
                providerUid = snap.getString("providerUid") ?: uid,
                businessPhone = snap.getString("businessPhone").orEmpty(),
                verificationIdType = VerificationIdType.fromId(snap.getString("verificationIdType")),
                verificationRefLast4 = snap.getString("verificationRefLast4").orEmpty(),
                decision = ProviderApprovalStatus.fromId(snap.getString("decision")),
                rejectionReason = snap.getString("rejectionReason").orEmpty(),
                submittedAtMillis = snap.getTimestamp("submittedAt")?.toDate()?.time ?: 0L,
                reviewedAtMillis = snap.getTimestamp("reviewedAt")?.toDate()?.time ?: 0L,
            )
        } catch (e: FirebaseFirestoreException) {
            if (e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED &&
                e.code != FirebaseFirestoreException.Code.NOT_FOUND
            ) {
                Log.w(TAG, "fetchVerification failed: ${e.code}")
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun toggleListingActive(uid: String, isActive: Boolean): Result<Unit> = runCatching {
        val ref = db.collection("providers").document(uid)
        val snap = ref.get().await()
        require(snap.exists()) { "Create your provider listing first." }
        val status = ProviderApprovalStatus.fromId(snap.getString("approvalStatus"))
        require(status == ProviderApprovalStatus.APPROVED) {
            "Your listing must be approved before publishing."
        }
        ref.update(
            hashMapOf<String, Any>(
                "isActive" to isActive,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    suspend fun saveListing(
        uid: String,
        businessName: String,
        description: String,
        area: String,
        serviceType: ServiceType,
        cancellationPolicy: String = "",
        preVisitChecklist: String = "",
        businessPhone: String = "",
        verificationIdType: VerificationIdType = VerificationIdType.GOVT_ID,
        verificationRefLast4: String = "",
        lat: Double? = null,
        lng: Double? = null,
        photoDataUrl: String = "",
    ): Result<Unit> = runCatching {
        val cleanName = businessName.trim()
        val cleanDesc = description.trim()
        val cleanArea = area.trim()
        val cleanPhone = Formatters.normalizePhone(businessPhone)
        val cleanRef = verificationRefLast4.trim()
        val cleanPhoto = photoDataUrl.trim()

        require(cleanName.length in 2..80) { "Business name must be 2–80 characters." }
        require(cleanDesc.length in 10..800) { "Description must be at least 10 characters." }
        require(cleanArea.length in 2..80) { "Area must be 2–80 characters." }
        require(Formatters.isValidPhone(cleanPhone) && cleanPhone.length in 7..24) {
            "Please enter a valid business phone number."
        }
        require(cleanRef.length in 4..32) {
            "Please enter 4–32 characters for your verification ID / registration reference."
        }
        require(ImageHelper.isValidPhotoDataUrl(cleanPhoto)) {
            "Cover photo must be a compressed JPEG under 130 KB."
        }
        require((lat == null) == (lng == null)) {
            "Location coordinates must include both latitude and longitude."
        }
        if (lat != null && lng != null) {
            require(lat.isFinite() && lat in -90.0..90.0) { "Invalid latitude." }
            require(lng.isFinite() && lng in -180.0..180.0) { "Invalid longitude." }
        }

        val ref = db.collection("providers").document(uid)
        val verRef = ref.collection("private").document("verification")
        val snap = ref.get().await()
        val batch = db.batch()

        if (!snap.exists()) {
            val listingPayload = hashMapOf<String, Any?>(
                "ownerUid" to uid,
                "businessName" to cleanName,
                "description" to cleanDesc,
                "area" to cleanArea,
                "serviceType" to serviceType.id,
                "cancellationPolicy" to cancellationPolicy.trim().take(240),
                "preVisitChecklist" to preVisitChecklist.trim().take(300),
                "startingPriceInr" to null,
                "isActive" to false,
                "approvalStatus" to ProviderApprovalStatus.PENDING.id,
                "verificationSubmitted" to true,
                "photoDataUrl" to cleanPhoto,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (lat != null && lng != null) {
                listingPayload["lat"] = lat
                listingPayload["lng"] = lng
            }
            val verPayload = hashMapOf<String, Any>(
                "providerUid" to uid,
                "businessPhone" to cleanPhone,
                "verificationIdType" to verificationIdType.id,
                "verificationRefLast4" to cleanRef,
                "decision" to ProviderApprovalStatus.PENDING.id,
                "submittedAt" to FieldValue.serverTimestamp(),
            )
            batch.set(ref, listingPayload)
            batch.set(verRef, verPayload)
        } else {
            val existingPrice = snap.getLong("startingPriceInr")
            val existingStatus = ProviderApprovalStatus.fromId(snap.getString("approvalStatus"))
            val existingIsActive = snap.getBoolean("isActive") ?: false
            val isApproved = existingStatus == ProviderApprovalStatus.APPROVED
            val isRejected = existingStatus == ProviderApprovalStatus.REJECTED

            val listingUpdate = hashMapOf<String, Any?>(
                "businessName" to cleanName,
                "description" to cleanDesc,
                "area" to cleanArea,
                "serviceType" to serviceType.id,
                "cancellationPolicy" to cancellationPolicy.trim().take(240),
                "preVisitChecklist" to preVisitChecklist.trim().take(300),
                "startingPriceInr" to existingPrice,
                "isActive" to if (isApproved) existingIsActive else false,
                "approvalStatus" to if (isApproved) {
                    ProviderApprovalStatus.APPROVED.id
                } else {
                    ProviderApprovalStatus.PENDING.id
                },
                "verificationSubmitted" to true,
                "photoDataUrl" to cleanPhoto,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (isRejected) {
                listingUpdate["rejectionReason"] = ""
            }
            if (lat != null && lng != null) {
                listingUpdate["lat"] = lat
                listingUpdate["lng"] = lng
            }

            val verPayload = hashMapOf<String, Any>(
                "providerUid" to uid,
                "businessPhone" to cleanPhone,
                "verificationIdType" to verificationIdType.id,
                "verificationRefLast4" to cleanRef,
                "submittedAt" to FieldValue.serverTimestamp(),
            )
            if (!isApproved) {
                verPayload["decision"] = ProviderApprovalStatus.PENDING.id
                if (isRejected) {
                    verPayload["rejectionReason"] = ""
                }
            }

            batch.update(ref, listingUpdate)
            batch.set(verRef, verPayload, SetOptions.merge())
        }

        batch.commit().await()
    }

    fun observeCustomerNote(providerUid: String, ownerUid: String): Flow<SyncState<String>> = callbackFlow {
        trySend(SyncState.Loading)
        val reg = db.collection("providers").document(providerUid)
            .collection("customerNotes").document(ownerUid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "Customer note listener error: ${error.code}")
                    trySend(error.toSyncError("customer note"))
                    return@addSnapshotListener
                }
                trySend(SyncState.Ready(snap?.getString("note").orEmpty()))
            }
        awaitClose { reg.remove() }
    }

    suspend fun saveCustomerNote(providerUid: String, ownerUid: String, note: String): Result<Unit> = runCatching {
        db.collection("providers").document(providerUid)
            .collection("customerNotes").document(ownerUid)
            .set(
                hashMapOf(
                    "note" to note.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
    }

    suspend fun saveService(
        providerId: String,
        existingId: String?,
        name: String,
        durationMinutes: Int,
        priceInr: Long,
    ): Result<Unit> = runCatching {
        val cleanName = name.trim()
        require(cleanName.length in 2..80) { "Service name must be 2–80 characters." }
        require(durationMinutes in 1..1440) { "Duration must be between 1 and 1440 minutes." }
        require(priceInr in 1..1_000_000) { "Price must be a positive amount in rupees." }

        val col = db.collection("providers").document(providerId).collection("services")
        if (existingId.isNullOrBlank()) {
            col.document().set(
                hashMapOf(
                    "name" to cleanName,
                    "durationMinutes" to durationMinutes,
                    "priceInr" to priceInr,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        } else {
            col.document(existingId).update(
                hashMapOf<String, Any>(
                    "name" to cleanName,
                    "durationMinutes" to durationMinutes,
                    "priceInr" to priceInr,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        }
        if (BackendClient.usesExternalServer) {
            runCatching { BackendClient.call("syncStartingPrice", functions = functions) }
        }
    }

    suspend fun deleteService(providerId: String, serviceId: String): Result<Unit> = runCatching {
        db.collection("providers").document(providerId).collection("services").document(serviceId)
            .delete()
            .await()
        if (BackendClient.usesExternalServer) {
            runCatching { BackendClient.call("syncStartingPrice", functions = functions) }
        }
    }

    suspend fun addOpenTime(
        providerId: String,
        date: LocalDate,
        hour: Int,
        minute: Int,
    ): Result<Unit> = runCatching {
        val zone = Formatters.HYDERABAD_ZONE
        val startInstant: Instant = date.atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant()
        require(startInstant.toEpochMilli() > System.currentTimeMillis()) {
            "Please pick a future date and time."
        }
        val dateKey = date.toString()
        val timeLabel = Formatters.formatTimeLabel(hour, minute)
        val slotId = "${dateKey}_${hour.toString().padStart(2, '0')}${minute.toString().padStart(2, '0')}"

        val ref = db.collection("providers").document(providerId).collection("openTimes").document(slotId)
        val existing = ref.get().await()
        if (existing.exists()) {
            error("This time slot already exists.")
        }

        ref.set(
            hashMapOf(
                "dateKey" to dateKey,
                "timeLabel" to timeLabel,
                "startAt" to Timestamp(Date.from(startInstant)),
                "status" to "open",
                "createdAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    suspend fun removeOpenTime(slotId: String): Result<Int> = runCatching {
        val data = BackendClient.call("removeOpenTime", mapOf("slotId" to slotId), functions = functions)
        (data["declinedCount"] as? Number)?.toInt() ?: 0
    }

    private fun DocumentSnapshot.toProviderSummary(): ProviderSummary? {
        if (!exists()) return null
        val ownerUid = getString("ownerUid") ?: id
        val rawLat = getDouble("lat")?.takeIf { it.isFinite() && it in -90.0..90.0 }
        val rawLng = getDouble("lng")?.takeIf { it.isFinite() && it in -180.0..180.0 }
        val hasCoords = rawLat != null && rawLng != null
        return ProviderSummary(
            id = id,
            ownerUid = ownerUid,
            businessName = getString("businessName").orEmpty(),
            description = getString("description").orEmpty(),
            area = getString("area").orEmpty(),
            serviceType = ServiceType.fromId(getString("serviceType")),
            startingPriceInr = getLong("startingPriceInr")?.takeIf { it > 0L },
            averageRating = getDouble("averageRating")?.takeIf { it > 0.0 },
            reviewCount = (getLong("reviewCount") ?: 0L).toInt(),
            cancellationPolicy = getString("cancellationPolicy").orEmpty(),
            preVisitChecklist = getString("preVisitChecklist").orEmpty(),
            isActive = getBoolean("isActive") ?: false,
            isFeatured = getBoolean("isFeatured") ?: false,
            isExample = false,
            photoDataUrl = getString("photoDataUrl").orEmpty(),
            lat = if (hasCoords) rawLat else null,
            lng = if (hasCoords) rawLng else null,
            approvalStatus = ProviderApprovalStatus.fromId(getString("approvalStatus")),
            verificationSubmitted = getBoolean("verificationSubmitted") ?: false,
            rejectionReason = getString("rejectionReason").orEmpty(),
        )
    }

    private fun DocumentSnapshot.toProviderReview(): ProviderReview? {
        if (!exists()) return null
        // #82: Never fabricate a 5-star rating when the rating field is missing.
        val rawRating = getLong("rating")?.toInt() ?: return null
        if (rawRating !in 1..5) return null
        return ProviderReview(
            id = id,
            authorName = getString("authorName").orEmpty().ifBlank { "Pet Owner" },
            rating = rawRating,
            comment = getString("comment").orEmpty(),
            petName = getString("petName").orEmpty(),
            serviceName = getString("serviceName").orEmpty(),
            createdAtMillis = getTimestamp("createdAt")?.toDate()?.time ?: 0L,
        )
    }

    private fun DocumentSnapshot.toServiceItem(): ServiceItem? {
        if (!exists()) return null
        return ServiceItem(
            id = id,
            name = getString("name").orEmpty(),
            durationMinutes = (getLong("durationMinutes") ?: 0L).toInt(),
            priceInr = getLong("priceInr") ?: 0L,
        )
    }

    private fun DocumentSnapshot.toOpenTimeSlot(): OpenTimeSlot? {
        if (!exists()) return null
        return OpenTimeSlot(
            id = id,
            dateKey = getString("dateKey").orEmpty(),
            timeLabel = getString("timeLabel").orEmpty(),
            startAtMillis = getTimestamp("startAt")?.toDate()?.time ?: 0L,
            isBooked = getString("status") == "booked",
        )
    }

    private companion object {
        const val TAG = "ForpetProviderRepo"
        const val PROVIDERS_PAGE_SIZE = 100L
        const val MAX_PROVIDER_PAGES = 20
        const val SLOTS_PAGE_SIZE = 120L
        const val OPEN_SLOTS_TARGET = 120
        const val MAX_SLOT_PAGES = 5
    }
}
