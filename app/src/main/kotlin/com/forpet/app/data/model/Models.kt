package com.forpet.app.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.School
import androidx.compose.ui.graphics.vector.ImageVector

enum class ServiceType(
    val id: String,
    val label: String,
    val tintIndex: Int,
    val icon: ImageVector,
) {
    GROOMING("grooming", "Grooming", 0, Icons.Outlined.ContentCut),
    WALKING("walking", "Walking", 1, Icons.AutoMirrored.Outlined.DirectionsRun),
    BOARDING("boarding", "Boarding", 2, Icons.Outlined.Home),
    VET("vet", "Vet", 3, Icons.Outlined.MedicalServices),
    TRAINING("training", "Training", 4, Icons.Outlined.School),
    SITTING("sitting", "Sitting", 5, Icons.Outlined.Pets);

    companion object {
        fun fromId(id: String?): ServiceType =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: GROOMING
    }
}

enum class BookingStatus(val id: String, val label: String) {
    WAITING("waiting", "Waiting"),
    CONFIRMED("confirmed", "Confirmed"),
    DECLINED("declined", "Declined"),
    CANCELLED("cancelled", "Cancelled"),
    COMPLETED("completed", "Completed");

    val isUpcoming: Boolean
        get() = this == WAITING || this == CONFIRMED

    companion object {
        fun fromId(id: String?): BookingStatus =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: WAITING
    }
}

enum class ThemePreference(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

enum class TextSizePreference(val label: String, val scale: Float) {
    NORMAL("Normal", 1.0f),
    LARGE("Large", 1.15f),
    EXTRA_LARGE("XL", 1.30f),
}

enum class VaccineStatus(val label: String) {
    NONE(""),
    UP_TO_DATE("Up to date"),
    DUE_SOON("Due soon"),
    OVERDUE("Overdue"),
}

enum class ProviderApprovalStatus(val id: String, val label: String) {
    PENDING("pending", "Pending review"),
    APPROVED("approved", "Approved"),
    REJECTED("rejected", "Changes needed");

    companion object {
        fun fromId(id: String?): ProviderApprovalStatus =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: PENDING
    }
}

enum class VerificationIdType(val id: String, val label: String) {
    GOVT_ID("govt_id", "Government ID"),
    BUSINESS_REG("business_reg", "Business Registration"),
    PAN("pan", "PAN"),
    GST("gst", "GST Certificate");

    companion object {
        fun fromId(id: String?): VerificationIdType =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: GOVT_ID
    }
}

data class DeviceCoordinates(
    val lat: Double,
    val lng: Double,
)

sealed interface SyncState<out T> {
    data object Loading : SyncState<Nothing>
    data class Ready<T>(val data: T) : SyncState<T>
    data class Error(
        val message: String,
        val isPermissionOrAuth: Boolean = false,
    ) : SyncState<Nothing>
}

data class ProviderVerification(
    val providerUid: String = "",
    val businessPhone: String = "",
    val verificationIdType: VerificationIdType = VerificationIdType.GOVT_ID,
    val verificationRefLast4: String = "",
    val decision: ProviderApprovalStatus = ProviderApprovalStatus.PENDING,
    val rejectionReason: String = "",
    val submittedAtMillis: Long = 0L,
    val reviewedAtMillis: Long = 0L,
)

data class UserProfile(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val profileComplete: Boolean = false,
    val loyaltyPoints: Int = 0,
)

data class Pet(
    val id: String = "",
    val name: String = "",
    val type: String = "Dog",
    val breed: String = "",
    val age: String = "",
    val notes: String = "",
    val weightKg: String = "",
    val allergies: String = "",
    val microchipNumber: String = "",
    val behaviorTags: List<String> = emptyList(),
    val emergencyVetName: String = "",
    val emergencyVetPhone: String = "",
    val lastVaccineName: String = "",
    val vaccineDueDate: String = "",
    val photoDataUrl: String = "",
)

val PetBehaviorTagOptions = listOf("Friendly", "Active", "Shy", "Needs care", "Senior", "Puppy")

data class ServiceItem(
    val id: String = "",
    val name: String = "",
    val durationMinutes: Int = 60,
    val priceInr: Long = 0L,
)

data class OpenTimeSlot(
    val id: String = "",
    val dateKey: String = "",
    val timeLabel: String = "",
    val startAtMillis: Long = 0L,
    val isBooked: Boolean = false,
)

enum class ProviderSort(val label: String) {
    RECOMMENDED("Recommended"),
    NEAREST("Nearest"),
    PRICE_LOW("Cheapest"),
    TOP_RATED("Top rated"),
    PRICE_HIGH("Price: High"),
}

data class ProviderReview(
    val id: String = "",
    val authorName: String = "",
    val rating: Int = 5,
    val comment: String = "",
    val petName: String = "",
    val serviceName: String = "",
    val createdAtMillis: Long = 0L,
)

data class VerificationProof(
    val id: String = "",
    val label: String = "",
    val photoDataUrl: String = "",
    val uploadedAtMillis: Long = 0L,
)

data class ProviderSummary(
    val id: String = "",
    val ownerUid: String = "",
    val businessName: String = "",
    val description: String = "",
    val area: String = "",
    val serviceType: ServiceType = ServiceType.GROOMING,
    val startingPriceInr: Long? = null,
    val averageRating: Double? = null,
    val reviewCount: Int = 0,
    val cancellationPolicy: String = "",
    val preVisitChecklist: String = "",
    val isActive: Boolean = true,
    val isExample: Boolean = false,
    val isFeatured: Boolean = false,
    val photoDataUrl: String = "",
    val lat: Double? = null,
    val lng: Double? = null,
    val approvalStatus: ProviderApprovalStatus = ProviderApprovalStatus.APPROVED,
    val verificationSubmitted: Boolean = false,
    val rejectionReason: String = "",
)

data class ProviderDetail(
    val summary: ProviderSummary,
    val services: List<ServiceItem>,
    val openTimes: List<OpenTimeSlot>,
    val reviews: List<ProviderReview> = emptyList(),
)

data class ServiceSnapshot(
    val serviceId: String = "",
    val name: String = "",
    val durationMinutes: Int = 0,
    val priceInr: Long = 0L,
)

data class PetSnapshot(
    val petId: String = "",
    val name: String = "",
    val type: String = "",
    val breed: String = "",
    val age: String = "",
    val notes: String = "",
    val weightKg: String = "",
    val allergies: String = "",
    val behaviorTags: List<String> = emptyList(),
)

data class ProviderSnapshot(
    val businessName: String = "",
    val area: String = "",
    val serviceType: ServiceType = ServiceType.GROOMING,
    val cancellationPolicy: String = "",
    val preVisitChecklist: String = "",
    val slotDateKey: String = "",
    val slotTimeLabel: String = "",
    val slotStartAtMillis: Long = 0L,
)

data class ServiceReport(
    val mood: String = "",
    val food: String = "",
    val medicine: String = "",
    val notes: String = "",
)

data class ChatMessage(
    val id: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val text: String = "",
    val createdAtMillis: Long = 0L,
)

data class LostPetAlert(
    val id: String = "",
    val reporterUid: String = "",
    val petName: String = "",
    val petType: String = "Dog",
    val area: String = "",
    val description: String = "",
    val contactPhone: String = "",
    val status: String = "lost",
    val createdAtMillis: Long = 0L,
    val photoDataUrl: String = "",
)

data class AdoptionListing(
    val id: String = "",
    val posterUid: String = "",
    val petName: String = "",
    val petType: String = "Dog",
    val breed: String = "",
    val age: String = "",
    val shelterName: String = "",
    val area: String = "",
    val description: String = "",
    val contactPhone: String = "",
    val status: String = "available",
    val isExample: Boolean = false,
)

data class SupportTicket(
    val id: String = "",
    val category: String = "support",
    val subject: String = "",
    val details: String = "",
    val targetId: String = "",
    val status: String = "open",
    val createdAtMillis: Long = 0L,
)

data class Booking(
    val id: String = "",
    val ownerUid: String = "",
    val providerUid: String = "",
    val slotId: String = "",
    val status: BookingStatus = BookingStatus.WAITING,
    val ownerName: String = "",
    val ownerNote: String = "",
    val ownerPhone: String? = null, // ONLY present after confirmation!
    val ownerPhoneExpiresAtMillis: Long? = null,
    val ownerPhoneHidden: Boolean = false,
    val blockedSlotIds: List<String> = emptyList(),
    val cancelledBy: String? = null,
    val cancelReason: String? = null,
    val declineReason: String? = null,
    val ownerDeleted: Boolean = false,
    val providerDeleted: Boolean = false,
    val reviewSubmitted: Boolean = false,
    val reviewRating: Int? = null,
    val serviceReport: ServiceReport? = null,
    val serviceSnapshot: ServiceSnapshot = ServiceSnapshot(),
    val petSnapshot: PetSnapshot = PetSnapshot(),
    val providerSnapshot: ProviderSnapshot = ProviderSnapshot(),
)

enum class DirectoryCategory(val label: String, val tintIndex: Int) {
    VET_HOSPITAL("Vet Hospitals", 3),
    EMERGENCY_24_7("24/7 Emergency", 2),
    PET_STORE("Pet Stores", 0),
    GROOMING_BOARDING("Grooming & Boarding", 4),
    PARK_TRAINING("Park & Training", 1),
}

enum class DirectoryAreaGroup(
    val label: String,
    val centerLat: Double,
    val centerLng: Double,
    val zoom: Double,
) {
    ALL("All Hyderabad", 17.4750, 78.3950, 12.0),
    KUKATPALLY("Kukatpally & Nearby", 17.5030, 78.3870, 13.0),
    BANJARA_JUBILEE("Banjara / Jubilee", 17.4250, 78.4220, 13.6),
    GACHIBOWLI_MADHAPUR("Gachibowli / Madhapur", 17.4500, 78.3660, 13.4),
}

data class DirectoryPlace(
    val id: String,
    val name: String,
    val area: String,
    val address: String,
    val category: DirectoryCategory,
    val areaGroup: DirectoryAreaGroup,
    val lat: Double,
    val lng: Double,
    val phone: String? = null,
    val hoursNote: String? = null,
    val is24Hours: Boolean = false,
)
