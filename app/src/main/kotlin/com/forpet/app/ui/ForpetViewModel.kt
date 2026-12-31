package com.forpet.app.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.forpet.app.core.format.Formatters
import com.forpet.app.core.location.LocationHelper
import com.forpet.app.core.notifications.ForpetNotificationHelper
import com.forpet.app.core.notifications.NotificationPreferences
import com.forpet.app.data.model.AdoptionListing
import com.forpet.app.data.model.Booking
import com.forpet.app.data.model.BookingStatus
import com.forpet.app.data.model.ChatMessage
import com.forpet.app.data.model.DeviceCoordinates
import com.forpet.app.data.model.LostPetAlert
import com.forpet.app.data.model.OpenTimeSlot
import com.forpet.app.data.model.Pet
import com.forpet.app.data.model.ProviderDetail
import com.forpet.app.data.model.ProviderSort
import com.forpet.app.data.model.ProviderSummary
import com.forpet.app.data.model.ProviderVerification
import com.forpet.app.data.model.ServiceItem
import com.forpet.app.data.model.ServiceType
import com.forpet.app.data.model.SupportTicket
import com.forpet.app.data.model.SyncState
import com.forpet.app.data.model.TextSizePreference
import com.forpet.app.data.model.ThemePreference
import com.forpet.app.data.model.UserProfile
import com.forpet.app.data.model.VaccineStatus
import com.forpet.app.data.model.VerificationIdType
import com.forpet.app.data.repository.AuthRepository
import com.forpet.app.data.repository.BookingRepository
import com.forpet.app.data.repository.CommunityRepository
import com.forpet.app.data.repository.PetRepository
import com.forpet.app.data.repository.ProviderRepository
import com.forpet.app.data.repository.ThemeRepository
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.time.LocalDate

sealed interface ExploreUiState {
    data object Loading : ExploreUiState
    data class Loaded(
        val providers: List<ProviderSummary>,
        val isRefreshing: Boolean = false,
    ) : ExploreUiState
    data class Error(
        val message: String,
        val isRefreshing: Boolean = false,
    ) : ExploreUiState
}

data class ForpetAppState(
    val authUser: FirebaseUser? = null,
    val profile: UserProfile? = null,
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val textSizePreference: TextSizePreference = TextSizePreference.NORMAL,
    val notificationPreferences: NotificationPreferences = NotificationPreferences(),
    val walkthroughLoaded: Boolean = false,
    val hasSeenWalkthrough: Boolean = true,
    val notificationPromptLoaded: Boolean = false,
    val hasPromptedNotifications: Boolean = false,
    val recentSearches: List<String> = emptyList(),
    val savedProviderIds: Set<String> = emptySet(),
    val exploreState: ExploreUiState = ExploreUiState.Loading,
    val searchQuery: String = "",
    val selectedServiceFilter: ServiceType? = null,
    val selectedSort: ProviderSort = ProviderSort.RECOMMENDED,
    val userLocation: DeviceCoordinates? = null,
    val locationFallbackReason: String? = null,
    val pets: List<Pet> = emptyList(),
    val ownerBookings: List<Booking> = emptyList(),
    val ownerBookingsLoaded: Boolean = false,
    val myListing: ProviderSummary? = null,
    val myVerification: ProviderVerification? = null,
    val myVerificationProofs: List<com.forpet.app.data.model.VerificationProof> = emptyList(),
    val myServices: List<ServiceItem> = emptyList(),
    val myOpenTimes: List<OpenTimeSlot> = emptyList(),
    val providerRequests: List<Booking> = emptyList(),
    val providerRequestsLoaded: Boolean = false,
    val activeBookingPhones: Map<String, String> = emptyMap(),
    val activeProviderDetail: ProviderDetail? = null,
    val providerDetailLoading: Boolean = false,
    val providerDetailError: String? = null,
    val activeChatMessages: List<ChatMessage> = emptyList(),
    val activeCustomerNote: String = "",
    val lostPets: List<LostPetAlert> = emptyList(),
    val adoptions: List<AdoptionListing> = emptyList(),
    val supportTickets: List<SupportTicket> = emptyList(),
    val pendingOpenBookingId: String? = null,
    val pendingListingTab: Int? = null,
    val isAdminOrStaff: Boolean = false,
    val isEmailVerified: Boolean = true,
    val showVerifyEmailPrompt: Boolean = false,
    val adminProviders: List<ProviderSummary> = emptyList(),
    val adminProofsByProvider: Map<String, List<com.forpet.app.data.model.VerificationProof>> = emptyMap(),
    val adminLoading: Boolean = false,
    val adminError: String? = null,
    val isBusy: Boolean = false,
    val authError: String? = null,
    val authInfo: String? = null,
    val profileError: String? = null,
    val bookingsError: String? = null,
    val providerRequestsError: String? = null,
    val petsError: String? = null,
    val myListingError: String? = null,
    val lostPetsError: String? = null,
    val adoptionsError: String? = null,
    val supportTicketsError: String? = null,
    val chatError: String? = null,
    val profileSyncError: String? = null,
) {
    val isSignedIn: Boolean get() = authUser != null
    val pendingRequestsCount: Int get() = providerRequests.count { it.status.id == "waiting" }
}

fun filterProviders(
    providers: List<ProviderSummary>,
    query: String,
    serviceType: ServiceType?,
    sort: ProviderSort = ProviderSort.RECOMMENDED,
    savedOnly: Set<String>? = null,
    userLocation: DeviceCoordinates? = null,
): List<ProviderSummary> {
    val q = query.trim().lowercase(java.util.Locale.ROOT)
    val filtered = providers.filter { p ->
        (savedOnly == null || p.id in savedOnly) &&
            (serviceType == null || p.serviceType == serviceType) &&
            (q.isEmpty() ||
                p.businessName.lowercase(java.util.Locale.ROOT).contains(q) ||
                p.area.lowercase(java.util.Locale.ROOT).contains(q))
    }
    return when (sort) {
        ProviderSort.RECOMMENDED -> filtered.sortedWith(
            compareByDescending<ProviderSummary> { it.isFeatured }
                .thenBy { it.businessName.lowercase(java.util.Locale.ROOT) },
        )
        ProviderSort.NEAREST -> if (userLocation != null) {
            filtered.sortedWith(
                compareBy<ProviderSummary, Double?>(nullsLast()) {
                    Formatters.providerDistanceKm(it, userLocation)
                }.thenBy { it.businessName.lowercase(java.util.Locale.ROOT) },
            )
        } else {
            filtered.sortedWith(
                compareBy<ProviderSummary> { Formatters.approxHyderabadDistanceKm(it.area) }
                    .thenBy { it.businessName.lowercase(java.util.Locale.ROOT) },
            )
        }
        ProviderSort.PRICE_LOW -> filtered.sortedWith(compareBy(nullsLast()) { it.startingPriceInr })
        ProviderSort.PRICE_HIGH -> filtered.sortedWith(compareByDescending<ProviderSummary> { it.startingPriceInr ?: -1L })
        ProviderSort.TOP_RATED -> filtered.sortedWith(
            compareByDescending<ProviderSummary> { it.averageRating ?: 0.0 }
                .thenByDescending { it.reviewCount },
        )
    }
}

class ForpetViewModel(application: Application) : AndroidViewModel(application) {
    private val themeRepository = ThemeRepository(application.applicationContext)
    private val authRepository = AuthRepository()
    private val providerRepository = ProviderRepository()
    private val petRepository = PetRepository()
    private val bookingRepository = BookingRepository()
    private val communityRepository = CommunityRepository()

    private val _state = MutableStateFlow(ForpetAppState())
    val state: StateFlow<ForpetAppState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var userListenersJob: Job? = null
    private var communityListenersJob: Job? = null
    private var guestSavedJob: Job? = null
    private var openProviderJob: Job? = null
    private var chatListenerJob: Job? = null
    private var customerNoteJob: Job? = null
    private var activeProviderRequestId: Long = 0L
    private val busyCount = java.util.concurrent.atomic.AtomicInteger(0)
    private var ownerBookingStatusesSeen: Map<String, BookingStatus>? = null
    private var providerRequestIdsSeen: Set<String>? = null
    private var vaccineReminderSent: Boolean = false
    private val phoneFetchInFlight = mutableSetOf<String>()
    private var listingSyncError: String? = null
    private var servicesSyncError: String? = null
    private var openTimesSyncError: String? = null

    init {
        viewModelScope.launch {
            themeRepository.themePreference.collect { pref ->
                _state.update { it.copy(themePreference = pref) }
            }
        }
        viewModelScope.launch {
            themeRepository.textSizePreference.collect { pref ->
                _state.update { it.copy(textSizePreference = pref) }
            }
        }
        viewModelScope.launch {
            themeRepository.hasSeenWalkthrough.collect { seen ->
                _state.update { it.copy(walkthroughLoaded = true, hasSeenWalkthrough = seen) }
            }
        }
        viewModelScope.launch {
            themeRepository.hasPromptedNotifications.collect { prompted ->
                _state.update {
                    it.copy(
                        notificationPromptLoaded = true,
                        hasPromptedNotifications = prompted,
                    )
                }
            }
        }
        viewModelScope.launch {
            themeRepository.recentSearches.collect { recents ->
                _state.update { it.copy(recentSearches = recents) }
            }
        }
        viewModelScope.launch {
            themeRepository.notificationPreferences.collect { prefs ->
                _state.update { it.copy(notificationPreferences = prefs) }
            }
        }
        observeGuestSaved()
        viewModelScope.launch {
            authRepository.authUserFlow.collect { user ->
                _state.update { it.copy(authUser = user, isEmailVerified = user?.isEmailVerified ?: true) }
                if (user == null) {
                    userListenersJob?.cancel()
                    communityListenersJob?.cancel()
                    chatListenerJob?.cancel()
                    customerNoteJob?.cancel()
                    ownerBookingStatusesSeen = null
                    providerRequestIdsSeen = null
                    vaccineReminderSent = false
                    phoneFetchInFlight.clear()
                    listingSyncError = null
                    servicesSyncError = null
                    openTimesSyncError = null
                    _state.update {
                        it.copy(
                            profile = null,
                            pets = emptyList(),
                            ownerBookings = emptyList(),
                            ownerBookingsLoaded = false,
                            myListing = null,
                            myVerification = null,
                            myServices = emptyList(),
                            myOpenTimes = emptyList(),
                            providerRequests = emptyList(),
                            providerRequestsLoaded = false,
                            activeBookingPhones = emptyMap(),
                            activeChatMessages = emptyList(),
                            activeCustomerNote = "",
                            lostPets = emptyList(),
                            adoptions = emptyList(),
                            supportTickets = emptyList(),
                            pendingOpenBookingId = null,
                            pendingListingTab = null,
                            isAdminOrStaff = false,
                            isEmailVerified = true,
                            adminProviders = emptyList(),
                            adminLoading = false,
                            adminError = null,
                            bookingsError = null,
                            providerRequestsError = null,
                            petsError = null,
                            myListingError = null,
                            lostPetsError = null,
                            adoptionsError = null,
                            supportTicketsError = null,
                            chatError = null,
                            profileSyncError = null,
                        )
                    }
                    observeGuestSaved()
                } else {
                    guestSavedJob?.cancel()
                    attachUserListeners(user.uid)
                    attachCommunityListeners()
                }
            }
        }
        loadProviders(isRefresh = false)
    }

    private fun observeGuestSaved() {
        guestSavedJob?.cancel()
        guestSavedJob = viewModelScope.launch {
            themeRepository.guestSavedProviderIds.collect { ids ->
                if (_state.value.authUser == null) {
                    _state.update { it.copy(savedProviderIds = ids) }
                }
            }
        }
    }

    private fun combinedListingError(): String? =
        listingSyncError ?: servicesSyncError ?: openTimesSyncError

    private fun attachCommunityListeners() {
        if (_state.value.authUser == null) return
        communityListenersJob?.cancel()
        communityListenersJob = viewModelScope.launch {
            launch {
                communityRepository.observeLostPets().collect { sync ->
                    when (sync) {
                        SyncState.Loading -> _state.update { it.copy(lostPetsError = null) }
                        is SyncState.Ready -> _state.update {
                            it.copy(lostPets = sync.data, lostPetsError = null)
                        }
                        is SyncState.Error -> _state.update {
                            it.copy(lostPetsError = sync.message)
                        }
                    }
                }
            }
            launch {
                communityRepository.observeAdoptions().collect { sync ->
                    when (sync) {
                        SyncState.Loading -> _state.update { it.copy(adoptionsError = null) }
                        is SyncState.Ready -> _state.update {
                            it.copy(adoptions = sync.data, adoptionsError = null)
                        }
                        is SyncState.Error -> _state.update {
                            it.copy(adoptionsError = sync.message)
                        }
                    }
                }
            }
        }
    }

    private fun attachUserListeners(uid: String) {
        // Warm Render Free once per 10 min when a signed-in user opens the app.
        viewModelScope.launch {
            com.forpet.app.data.firebase.BackendClient.warmUp()
        }
        viewModelScope.launch {
            com.forpet.app.core.notifications.ForpetMessagingService.syncCurrentToken(uid)
        }
        viewModelScope.launch {
            refreshAdminClaims()
        }
        userListenersJob?.cancel()
        userListenersJob = viewModelScope.launch {
            launch {
                authRepository.observeProfile(uid).collect { sync ->
                    when (sync) {
                        SyncState.Loading -> _state.update { it.copy(profileSyncError = null) }
                        is SyncState.Ready -> _state.update {
                            it.copy(profile = sync.data, profileSyncError = null)
                        }
                        is SyncState.Error -> _state.update {
                            it.copy(profileSyncError = sync.message)
                        }
                    }
                }
            }
            launch {
                petRepository.observePets(uid).collect { sync ->
                    when (sync) {
                        SyncState.Loading -> _state.update { it.copy(petsError = null) }
                        is SyncState.Ready -> {
                            val pets = sync.data
                            _state.update { it.copy(pets = pets, petsError = null) }
                            val np = _state.value.notificationPreferences
                            if (!vaccineReminderSent && np.enabled && np.reminders) {
                                val duePets = pets.filter {
                                    val s = Formatters.vaccineStatus(it.vaccineDueDate)
                                    s == VaccineStatus.OVERDUE || s == VaccineStatus.DUE_SOON
                                }
                                if (duePets.isNotEmpty()) {
                                    vaccineReminderSent = true
                                    val first = duePets.first()
                                    ForpetNotificationHelper.showNotification(
                                        context = getApplication(),
                                        channelId = ForpetNotificationHelper.CHANNEL_REMINDERS,
                                        title = "Vaccine reminder for ${first.name}",
                                        body = "${first.lastVaccineName.ifBlank { "Vaccination" }} due ${first.vaccineDueDate}.",
                                    )
                                }
                            }
                        }
                        is SyncState.Error -> _state.update { it.copy(petsError = sync.message) }
                    }
                }
            }
            launch {
                bookingRepository.observeOwnerBookings(uid).collect { sync ->
                    when (sync) {
                        SyncState.Loading -> _state.update { it.copy(bookingsError = null) }
                        is SyncState.Ready -> {
                            val bookings = sync.data
                            val prev = ownerBookingStatusesSeen
                            if (prev != null) {
                                val np = _state.value.notificationPreferences
                                if (np.enabled && np.bookingUpdates) {
                                    bookings.forEach { b ->
                                        val oldStatus = prev[b.id]
                                        if (oldStatus != null && oldStatus != b.status) {
                                            val msg = when (b.status) {
                                                BookingStatus.CONFIRMED -> "Confirmed at ${b.providerSnapshot.businessName} for ${Formatters.formatDateHeader(b.providerSnapshot.slotDateKey)} · ${b.providerSnapshot.slotTimeLabel}."
                                                BookingStatus.DECLINED -> b.declineReason?.takeIf { it.isNotBlank() }
                                                    ?: "Your booking request at ${b.providerSnapshot.businessName} was declined."
                                                BookingStatus.COMPLETED -> "Visit completed at ${b.providerSnapshot.businessName}. Tap to leave a review!"
                                                BookingStatus.CANCELLED -> "Your booking at ${b.providerSnapshot.businessName} was cancelled."
                                                BookingStatus.WAITING -> null
                                            }
                                            if (msg != null) {
                                                ForpetNotificationHelper.showNotification(
                                                    context = getApplication(),
                                                    channelId = ForpetNotificationHelper.CHANNEL_BOOKINGS,
                                                    title = "Booking ${b.status.label.lowercase()}",
                                                    body = msg,
                                                    bookingId = b.id,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            ownerBookingStatusesSeen = bookings.associate { it.id to it.status }
                            _state.update {
                                it.copy(
                                    ownerBookings = bookings,
                                    ownerBookingsLoaded = true,
                                    bookingsError = null,
                                )
                            }
                        }
                        is SyncState.Error -> _state.update {
                            it.copy(ownerBookingsLoaded = true, bookingsError = sync.message)
                        }
                    }
                }
            }
            launch {
                providerRepository.observeMyListing(uid).collect { sync ->
                    when (sync) {
                        SyncState.Loading -> {
                            listingSyncError = null
                            _state.update { it.copy(myListingError = combinedListingError()) }
                        }
                        is SyncState.Ready -> {
                            listingSyncError = null
                            val listing = sync.data
                            _state.update {
                                it.copy(
                                    myListing = listing,
                                    myListingError = combinedListingError(),
                                )
                            }
                            if (listing != null) {
                                val ver = providerRepository.fetchVerification(uid)
                                val proofs = providerRepository.fetchVerificationProofs(uid).getOrDefault(emptyList())
                                if (_state.value.authUser?.uid == uid) {
                                    _state.update { it.copy(myVerification = ver, myVerificationProofs = proofs) }
                                }
                            } else {
                                _state.update { it.copy(myVerification = null, myVerificationProofs = emptyList()) }
                            }
                        }
                        is SyncState.Error -> {
                            listingSyncError = sync.message
                            _state.update { it.copy(myListingError = combinedListingError()) }
                        }
                    }
                }
            }
            launch {
                providerRepository.observeServices(uid).collect { sync ->
                    when (sync) {
                        SyncState.Loading -> {
                            servicesSyncError = null
                            _state.update { it.copy(myListingError = combinedListingError()) }
                        }
                        is SyncState.Ready -> {
                            servicesSyncError = null
                            _state.update {
                                it.copy(
                                    myServices = sync.data,
                                    myListingError = combinedListingError(),
                                )
                            }
                        }
                        is SyncState.Error -> {
                            servicesSyncError = sync.message
                            _state.update { it.copy(myListingError = combinedListingError()) }
                        }
                    }
                }
            }
            launch {
                providerRepository.observeOpenTimes(uid).collect { sync ->
                    when (sync) {
                        SyncState.Loading -> {
                            openTimesSyncError = null
                            _state.update { it.copy(myListingError = combinedListingError()) }
                        }
                        is SyncState.Ready -> {
                            openTimesSyncError = null
                            _state.update {
                                it.copy(
                                    myOpenTimes = sync.data,
                                    myListingError = combinedListingError(),
                                )
                            }
                        }
                        is SyncState.Error -> {
                            openTimesSyncError = sync.message
                            _state.update { it.copy(myListingError = combinedListingError()) }
                        }
                    }
                }
            }
            launch {
                bookingRepository.observeProviderBookings(uid).collect { sync ->
                    when (sync) {
                        SyncState.Loading -> _state.update { it.copy(providerRequestsError = null) }
                        is SyncState.Ready -> {
                            val requests = sync.data
                            val prev = providerRequestIdsSeen
                            if (prev != null) {
                                val np = _state.value.notificationPreferences
                                if (np.enabled && np.bookingUpdates) {
                                    requests.filter { it.id !in prev && it.status == BookingStatus.WAITING }
                                        .forEach { req ->
                                            ForpetNotificationHelper.showNotification(
                                                context = getApplication(),
                                                channelId = ForpetNotificationHelper.CHANNEL_BOOKINGS,
                                                title = "New booking request",
                                                body = "${req.ownerName.ifBlank { "A pet owner" }} requested ${req.serviceSnapshot.name} for ${req.petSnapshot.name}.",
                                                bookingId = req.id,
                                            )
                                        }
                                }
                            }
                            providerRequestIdsSeen = requests.map { it.id }.toSet()
                            _state.update {
                                it.copy(
                                    providerRequests = requests,
                                    providerRequestsLoaded = true,
                                    providerRequestsError = null,
                                )
                            }
                            syncActiveBookingPhones(requests)
                        }
                        is SyncState.Error -> _state.update {
                            it.copy(providerRequestsLoaded = true, providerRequestsError = sync.message)
                        }
                    }
                }
            }
            launch {
                val guestIds = themeRepository.guestSavedProviderIds.first()
                if (guestIds.isNotEmpty()) {
                    var allCopied = true
                    for (providerId in guestIds) {
                        val res = providerRepository.toggleSavedProvider(uid, providerId, false)
                        if (res.isFailure) {
                            allCopied = false
                        }
                    }
                    if (allCopied) {
                        themeRepository.clearGuestSavedProviders()
                    }
                }
            }
            launch {
                providerRepository.observeSavedProviderIds(uid).collect { sync ->
                    if (sync is SyncState.Ready) {
                        _state.update { it.copy(savedProviderIds = sync.data) }
                    }
                }
            }
            launch {
                communityRepository.observeMySupportTickets(uid).collect { sync ->
                    when (sync) {
                        SyncState.Loading -> _state.update { it.copy(supportTicketsError = null) }
                        is SyncState.Ready -> _state.update {
                            it.copy(supportTickets = sync.data, supportTicketsError = null)
                        }
                        is SyncState.Error -> _state.update {
                            it.copy(supportTicketsError = sync.message)
                        }
                    }
                }
            }
        }
    }

    fun retryUserListeners() {
        val uid = _state.value.authUser?.uid ?: return
        attachUserListeners(uid)
    }

    fun retryCommunityListeners() {
        if (_state.value.authUser == null) return
        attachCommunityListeners()
    }

    fun retryBookingChat(bookingId: String) {
        openBookingChat(bookingId)
    }

    private fun syncActiveBookingPhones(requests: List<Booking>) {
        val nowMillis = System.currentTimeMillis()
        val eligible = requests.filter { Formatters.isBookingPhoneVisible(it, nowMillis) }
        val eligibleIds = eligible.map { it.id }.toSet()

        _state.update { current ->
            val pruned = current.activeBookingPhones.filterKeys { it in eligibleIds }
            if (pruned.size == current.activeBookingPhones.size) current
            else current.copy(activeBookingPhones = pruned)
        }

        eligible.forEach { booking ->
            if (booking.id !in _state.value.activeBookingPhones) {
                loadOwnerPhone(booking.id)
            }
        }
    }

    fun loadOwnerPhone(bookingId: String) {
        val booking = _state.value.providerRequests.firstOrNull { it.id == bookingId }
            ?: _state.value.ownerBookings.firstOrNull { it.id == bookingId }
        if (booking != null && !Formatters.isBookingPhoneVisible(booking)) {
            _state.update { it.copy(activeBookingPhones = it.activeBookingPhones - bookingId) }
            return
        }
        if (!phoneFetchInFlight.add(bookingId)) return
        viewModelScope.launch {
            try {
                val phone = bookingRepository.fetchOwnerPhone(bookingId)
                    ?: booking?.ownerPhone?.takeIf {
                        Formatters.isBookingPhoneVisible(booking) && it.isNotBlank()
                    }
                _state.update { current ->
                    val updated = if (!phone.isNullOrBlank()) {
                        current.activeBookingPhones + (bookingId to phone)
                    } else {
                        current.activeBookingPhones - bookingId
                    }
                    current.copy(activeBookingPhones = updated)
                }
            } finally {
                phoneFetchInFlight.remove(bookingId)
            }
        }
    }

    fun revokeBookingPhone(bookingId: String) {
        runBusy {
            bookingRepository.revokeBookingPhone(bookingId)
                .onSuccess {
                    _state.update {
                        it.copy(activeBookingPhones = it.activeBookingPhones - bookingId)
                    }
                    toast("Phone number hidden from provider.")
                }
                .onFailure { toast(it.localizedMessage ?: "Could not hide phone number.") }
        }
    }

    fun markNotificationPrompted() {
        _state.update { it.copy(hasPromptedNotifications = true) }
        viewModelScope.launch { themeRepository.setHasPromptedNotifications(true) }
    }

    fun updateUserLocation(coords: DeviceCoordinates?, fallbackReason: String? = null) {
        _state.update {
            it.copy(
                userLocation = coords,
                locationFallbackReason = if (coords != null) null else fallbackReason,
            )
        }
    }

    fun refreshUserLocation(context: Context) {
        if (!LocationHelper.hasLocationPermission(context)) {
            updateUserLocation(null, "Location permission not granted — showing area-based order.")
            return
        }
        viewModelScope.launch {
            val coords = LocationHelper.getCurrentLocation(context)
            if (coords != null) {
                updateUserLocation(coords, null)
            } else {
                updateUserLocation(null, "GPS fix unavailable right now — showing area-based order.")
            }
        }
    }

    fun setPendingBookingNavigation(bookingId: String?, listingTab: Int? = null) {
        _state.update {
            it.copy(
                pendingOpenBookingId = bookingId,
                pendingListingTab = listingTab,
            )
        }
    }

    fun consumePendingBookingId() {
        _state.update { it.copy(pendingOpenBookingId = null) }
    }

    fun consumePendingListingTab() {
        _state.update { it.copy(pendingListingTab = null) }
    }

    private fun toast(message: String) {
        _messages.tryEmit(message)
    }

    fun setThemePreference(pref: ThemePreference) {
        viewModelScope.launch { themeRepository.setThemePreference(pref) }
    }

    fun setTextSizePreference(pref: TextSizePreference) {
        viewModelScope.launch { themeRepository.setTextSizePreference(pref) }
    }

    fun completeWalkthrough() {
        _state.update { it.copy(hasSeenWalkthrough = true) }
        viewModelScope.launch { themeRepository.setHasSeenWalkthrough(true) }
    }

    fun addRecentSearch(query: String) {
        viewModelScope.launch { themeRepository.addRecentSearch(query) }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { themeRepository.clearRecentSearches() }
    }

    fun updateNotificationPreferences(pref: NotificationPreferences) {
        _state.update { it.copy(notificationPreferences = pref) }
        com.forpet.app.core.notifications.ForpetMessagingService.saveChannelPrefs(getApplication(), pref)
        viewModelScope.launch { themeRepository.setNotificationPreferences(pref) }
    }

    fun sendTestNotification() {
        val sent = ForpetNotificationHelper.showNotification(
            context = getApplication(),
            channelId = ForpetNotificationHelper.CHANNEL_BOOKINGS,
            title = "forpet notifications are on!",
            body = "Booking updates arrive here even when closed. Chat and vaccine reminders show while using the app.",
        )
        toast(
            if (sent) "Test notification sent!"
            else "Allow notification permission first to receive alerts.",
        )
    }

    fun setSearchQuery(query: String) {
        _state.update { it.copy(searchQuery = query) }
    }

    fun setServiceFilter(type: ServiceType?) {
        _state.update { it.copy(selectedServiceFilter = type) }
    }

    fun setSort(sort: ProviderSort) {
        _state.update { it.copy(selectedSort = sort) }
    }

    fun loadProviders(isRefresh: Boolean) {
        val current = _state.value.exploreState
        _state.update {
            it.copy(
                exploreState = when {
                    isRefresh && current is ExploreUiState.Loaded -> current.copy(isRefreshing = true)
                    isRefresh && current is ExploreUiState.Error -> current.copy(isRefreshing = true)
                    else -> ExploreUiState.Loading
                },
            )
        }
        viewModelScope.launch {
            providerRepository.fetchExploreProviders()
                .onSuccess { providers ->
                    _state.update { it.copy(exploreState = ExploreUiState.Loaded(providers)) }
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "Check your connection and try again."
                    if (isRefresh && current is ExploreUiState.Loaded) {
                        _state.update { it.copy(exploreState = current.copy(isRefreshing = false)) }
                        toast("Couldn't refresh providers: $msg")
                    } else {
                        _state.update {
                            it.copy(exploreState = ExploreUiState.Error(msg, isRefreshing = false))
                        }
                    }
                }
        }
    }

    fun openProvider(providerId: String) {
        // Wake Render Free silently while the user browses this provider before tapping Book.
        viewModelScope.launch {
            com.forpet.app.data.firebase.BackendClient.warmUp()
        }
        openProviderJob?.cancel()
        val requestId = ++activeProviderRequestId
        _state.update {
            it.copy(
                providerDetailLoading = true,
                providerDetailError = null,
                activeProviderDetail = null,
            )
        }
        openProviderJob = viewModelScope.launch {
            providerRepository.fetchProviderDetail(providerId)
                .onSuccess { detail ->
                    if (requestId != activeProviderRequestId) return@onSuccess
                    _state.update {
                        it.copy(
                            activeProviderDetail = detail,
                            providerDetailLoading = false,
                            providerDetailError = null,
                        )
                    }
                }
                .onFailure { err ->
                    if (requestId != activeProviderRequestId) return@onFailure
                    _state.update {
                        it.copy(
                            providerDetailLoading = false,
                            providerDetailError = err.localizedMessage ?: "Could not load provider details.",
                        )
                    }
                }
        }
    }

    fun toggleSavedProvider(providerId: String) {
        val user = _state.value.authUser
        val currentlySaved = providerId in _state.value.savedProviderIds
        viewModelScope.launch {
            if (user == null) {
                themeRepository.toggleGuestSavedProvider(providerId)
                toast(if (currentlySaved) "Removed from saved" else "Saved provider")
            } else {
                providerRepository.toggleSavedProvider(user.uid, providerId, currentlySaved)
                    .onSuccess { toast(if (currentlySaved) "Removed from saved" else "Saved provider") }
                    .onFailure { toast(it.localizedMessage ?: "Could not update saved providers.") }
            }
        }
    }

    private var authJob: kotlinx.coroutines.Job? = null

    fun clearAuthError() {
        _state.update { it.copy(authError = null, authInfo = null) }
    }

    fun clearProfileError() {
        _state.update { it.copy(profileError = null) }
    }

    fun cancelPendingAuth() {
        authJob?.cancel()
        authJob = null
        _state.update { it.copy(isBusy = false, authError = null, authInfo = null) }
    }

    fun sendPasswordReset(email: String) {
        _state.update { it.copy(authError = null, authInfo = null) }
        authJob?.cancel()
        authJob = viewModelScope.launch {
            _state.update { it.copy(isBusy = true) }
            try {
                authRepository.sendPasswordResetEmail(email)
                    .onSuccess {
                        val msg = "Password reset link sent to ${email.trim()}. Check your inbox."
                        _state.update { it.copy(authInfo = msg) }
                        toast(msg)
                    }
                    .onFailure {
                        val msg = friendlyAuthError(it.localizedMessage)
                        _state.update { s -> s.copy(authError = msg) }
                        toast(msg)
                    }
            } finally {
                _state.update { it.copy(isBusy = false) }
            }
        }
    }

    fun signInWithEmail(email: String, password: String, onSuccess: (needsProfile: Boolean) -> Unit) {
        _state.update { it.copy(authError = null, authInfo = null) }
        authJob?.cancel()
        authJob = viewModelScope.launch {
            _state.update { it.copy(isBusy = true) }
            try {
                authRepository.signInWithEmail(email, password)
                    .onSuccess { user ->
                        val freshProfile = authRepository.fetchProfile(user.uid)
                        if (freshProfile != null) {
                            _state.update { it.copy(profile = freshProfile) }
                        }
                        val needsProfile = freshProfile != null && freshProfile.phone.isBlank()
                        toast("Signed in!")
                        onSuccess(needsProfile)
                    }
                    .onFailure {
                        val msg = friendlyAuthError(it.localizedMessage)
                        _state.update { s -> s.copy(authError = msg) }
                        toast(msg)
                    }
            } finally {
                _state.update { it.copy(isBusy = false) }
            }
        }
    }

    fun signUpWithEmail(email: String, password: String, onSuccess: () -> Unit) {
        _state.update { it.copy(authError = null, authInfo = null) }
        authJob?.cancel()
        authJob = viewModelScope.launch {
            _state.update { it.copy(isBusy = true) }
            try {
                authRepository.signUpWithEmail(email, password)
                    .onSuccess {
                        toast("Verification email sent! Please check your inbox to verify.")
                        onSuccess()
                    }
                    .onFailure {
                        val msg = friendlyAuthError(it.localizedMessage)
                        _state.update { s -> s.copy(authError = msg) }
                        toast(msg)
                    }
            } finally {
                _state.update { it.copy(isBusy = false) }
            }
        }
    }

    fun signInWithGoogle(activityContext: Context, onSuccess: (needsProfile: Boolean) -> Unit) {
        _state.update { it.copy(authError = null, authInfo = null) }
        authJob?.cancel()
        authJob = viewModelScope.launch {
            _state.update { it.copy(isBusy = true) }
            try {
                authRepository.signInWithGoogle(activityContext)
                    .onSuccess { user ->
                        val freshProfile = authRepository.fetchProfile(user.uid)
                        if (freshProfile != null) {
                            _state.update { it.copy(profile = freshProfile) }
                        }
                        val needsProfile = freshProfile != null && freshProfile.phone.isBlank()
                        onSuccess(needsProfile)
                    }
                    .onFailure {
                        val msg = friendlyAuthError(it.localizedMessage ?: it.javaClass.simpleName)
                        _state.update { s -> s.copy(authError = msg) }
                        toast(msg)
                    }
            } finally {
                _state.update { it.copy(isBusy = false) }
            }
        }
    }

    fun updateProfile(name: String, phone: String, onSuccess: () -> Unit) {
        val uid = _state.value.authUser?.uid ?: return
        _state.update { it.copy(profileError = null) }
        runBusy {
            authRepository.updateProfile(uid, name, phone)
                .onSuccess {
                    toast("Profile saved")
                    onSuccess()
                }
                .onFailure {
                    val msg = it.localizedMessage ?: "Could not save profile."
                    _state.update { s -> s.copy(profileError = msg) }
                    toast(msg)
                }
        }
    }

    fun signOut(onDone: () -> Unit) {
        val currentUid = _state.value.authUser?.uid
        viewModelScope.launch {
            if (currentUid != null) {
                // #90: Remove FCM token while auth credentials are still valid so the previous account stops receiving pushes.
                runCatching {
                    kotlinx.coroutines.withTimeoutOrNull(3_000L) {
                        com.forpet.app.core.notifications.ForpetMessagingService.removeCurrentToken(currentUid)
                    }
                }
            }
            val cachedPetIds = com.forpet.app.core.cache.OfflinePetCache.load(getApplication()).pets.map { it.id }
            val petIds = (_state.value.pets.map { it.id } + cachedPetIds).distinct()
            com.forpet.app.core.reminders.PetReminderHelper.clearAllLocalData(getApplication(), petIds)
            com.forpet.app.core.cache.OfflinePetCache.clear(getApplication())
            _state.update {
                it.copy(
                    adminProviders = emptyList(),
                    adminProofsByProvider = emptyMap(),
                    adminError = null,
                    myListing = null,
                    myServices = emptyList(),
                    myOpenTimes = emptyList(),
                    myVerification = null,
                    myVerificationProofs = emptyList(),
                    activeBookingPhones = emptyMap(),
                )
            }
            authRepository.signOut()
            toast("Signed out")
            onDone()
        }
    }

    fun deleteAccount(onDone: () -> Unit) {
        runBusy {
            val cachedPetIds = com.forpet.app.core.cache.OfflinePetCache.load(getApplication()).pets.map { it.id }
            val petIds = (_state.value.pets.map { it.id } + cachedPetIds).distinct()
            authRepository.deleteAccount()
                .onSuccess {
                    com.forpet.app.core.reminders.PetReminderHelper.clearAllLocalData(getApplication(), petIds)
                    com.forpet.app.core.cache.OfflinePetCache.clear(getApplication())
                    toast("Your account has been deleted.")
                    onDone()
                }
                .onFailure { toast(it.localizedMessage ?: "Could not delete account.") }
        }
    }

    fun savePet(pet: Pet, onSuccess: () -> Unit) {
        savePetWithId(pet) { onSuccess() }
    }

    fun savePetWithId(pet: Pet, onSuccess: (String) -> Unit) {
        val uid = _state.value.authUser?.uid ?: return
        runBusy {
            petRepository.savePet(uid, pet)
                .onSuccess { savedId ->
                    toast(if (pet.id.isBlank()) "Pet added!" else "Pet updated!")
                    onSuccess(savedId)
                }
                .onFailure { toast(it.localizedMessage ?: "Could not save pet.") }
        }
    }

    fun deletePet(petId: String) {
        val uid = _state.value.authUser?.uid ?: return
        runBusy {
            petRepository.deletePet(uid, petId)
                .onSuccess {
                    com.forpet.app.core.reminders.PetReminderHelper.cancelForPet(getApplication(), petId)
                    com.forpet.app.core.reminders.PetReminderHelper.setDewormingDueDate(getApplication(), petId, "")
                    toast("Pet removed")
                }
                .onFailure { toast(it.localizedMessage ?: "Could not delete pet.") }
        }
    }

    fun saveListing(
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
        pendingProofs: List<Pair<String, String>> = emptyList(),
        onSuccess: () -> Unit = {},
    ) {
        val uid = _state.value.authUser?.uid ?: return
        if (!_state.value.isEmailVerified) {
            _state.update { it.copy(showVerifyEmailPrompt = true) }
            toast("Verify your email before creating a provider listing.")
            return
        }
        runBusy {
            // Upload new document proofs BEFORE locking the listing as pending.
            for ((label, dataUrl) in pendingProofs) {
                providerRepository.uploadVerificationProof(uid, label, dataUrl)
                    .onFailure { err ->
                        toast(err.localizedMessage ?: "Could not upload document proof ($label).")
                        return@runBusy
                    }
            }
            providerRepository.saveListing(
                uid = uid,
                businessName = businessName,
                description = description,
                area = area,
                serviceType = serviceType,
                cancellationPolicy = cancellationPolicy,
                preVisitChecklist = preVisitChecklist,
                businessPhone = businessPhone,
                verificationIdType = verificationIdType,
                verificationRefLast4 = verificationRefLast4,
                lat = lat,
                lng = lng,
                photoDataUrl = photoDataUrl,
            )
                .onSuccess {
                    val ver = providerRepository.fetchVerification(uid)
                    val proofs = providerRepository.fetchVerificationProofs(uid).getOrDefault(emptyList())
                    _state.update { it.copy(myVerification = ver, myVerificationProofs = proofs) }
                    toast("Request sent! Only admin can edit submitted details.")
                    loadProviders(isRefresh = true)
                    onSuccess()
                }
                .onFailure { toast(it.localizedMessage ?: "Could not send request.") }
        }
    }

    fun toggleListingActive(isActive: Boolean) {
        val uid = _state.value.authUser?.uid ?: return
        runBusy {
            providerRepository.toggleListingActive(uid, isActive)
                .onSuccess {
                    toast(if (isActive) "Listing is now live on Explore" else "Listing paused")
                    loadProviders(isRefresh = true)
                }
                .onFailure { toast(it.localizedMessage ?: "Could not update listing visibility.") }
        }
    }

    fun generateWeeklyTemplateSlots(morning: Boolean, evening: Boolean) {
        val uid = _state.value.authUser?.uid ?: return
        val hours = buildList {
            if (morning) {
                add(9 to 0)
                add(10 to 30)
            }
            if (evening) {
                add(16 to 30)
                add(18 to 0)
            }
        }
        if (hours.isEmpty()) {
            toast("Pick Morning or Evening first.")
            return
        }
        runBusy {
            var added = 0
            val today = LocalDate.now()
            for (dayOffset in 1..7) {
                val date = today.plusDays(dayOffset.toLong())
                for ((h, m) in hours) {
                    if (providerRepository.addOpenTime(uid, date, h, m).isSuccess) {
                        added++
                    }
                }
            }
            toast(if (added > 0) "Added $added open slots for the next 7 days!" else "All template slots already exist.")
        }
    }

    fun openBookingChat(bookingId: String) {
        chatListenerJob?.cancel()
        _state.update { it.copy(activeChatMessages = emptyList(), chatError = null) }
        chatListenerJob = viewModelScope.launch {
            bookingRepository.observeMessages(bookingId).collect { sync ->
                when (sync) {
                    SyncState.Loading -> _state.update { it.copy(chatError = null) }
                    is SyncState.Ready -> _state.update {
                        it.copy(activeChatMessages = sync.data, chatError = null)
                    }
                    is SyncState.Error -> _state.update { it.copy(chatError = sync.message) }
                }
            }
        }
    }

    fun closeBookingChat() {
        chatListenerJob?.cancel()
        chatListenerJob = null
        _state.update { it.copy(activeChatMessages = emptyList(), chatError = null) }
    }

    fun sendBookingMessage(bookingId: String, text: String) {
        sendBookingMessageWithResult(bookingId, text) {}
    }

    fun sendBookingMessageWithResult(bookingId: String, text: String, onResult: (Boolean) -> Unit) {
        if (_state.value.authUser == null) {
            toast("Please sign in again to send messages.")
            onResult(false)
            return
        }
        val clientMessageId = java.util.UUID.randomUUID().toString()
        viewModelScope.launch {
            bookingRepository.sendMessage(bookingId, text, clientMessageId)
                .onSuccess { onResult(true) }
                .onFailure {
                    toast(it.localizedMessage ?: "Could not send message.")
                    onResult(false)
                }
        }
    }

    fun saveServiceReport(
        bookingId: String,
        mood: String,
        food: String,
        medicine: String,
        notes: String,
        onSuccess: () -> Unit,
    ) {
        runBusy {
            bookingRepository.saveServiceReport(bookingId, mood, food, medicine, notes)
                .onSuccess {
                    toast("Service report saved!")
                    onSuccess()
                }
                .onFailure { toast(it.localizedMessage ?: "Could not save report.") }
        }
    }

    fun loadCustomerNote(ownerUid: String) {
        val providerUid = _state.value.authUser?.uid ?: return
        customerNoteJob?.cancel()
        _state.update { it.copy(activeCustomerNote = "") }
        customerNoteJob = viewModelScope.launch {
            providerRepository.observeCustomerNote(providerUid, ownerUid).collect { sync ->
                if (sync is SyncState.Ready) {
                    _state.update { it.copy(activeCustomerNote = sync.data) }
                }
            }
        }
    }

    fun saveCustomerNote(ownerUid: String, note: String, onSuccess: () -> Unit) {
        val providerUid = _state.value.authUser?.uid ?: return
        runBusy {
            providerRepository.saveCustomerNote(providerUid, ownerUid, note)
                .onSuccess {
                    toast("Private customer note saved")
                    onSuccess()
                }
                .onFailure { toast(it.localizedMessage ?: "Could not save customer note.") }
        }
    }

    fun postLostPet(
        petName: String,
        petType: String,
        area: String,
        description: String,
        contactPhone: String,
        photoDataUrl: String = "",
        onSuccess: () -> Unit,
    ) {
        val uid = _state.value.authUser?.uid ?: return
        runBusy {
            communityRepository.postLostPet(
                uid = uid,
                petName = petName,
                petType = petType,
                area = area,
                description = description,
                contactPhone = contactPhone,
                photoDataUrl = photoDataUrl,
            )
                .onSuccess {
                    toast("Lost pet alert posted")
                    onSuccess()
                }
                .onFailure { toast(it.localizedMessage ?: "Could not post alert.") }
        }
    }

    fun markLostPetFound(alertId: String) {
        runBusy {
            communityRepository.markLostPetFound(alertId)
                .onSuccess { toast("Glad they're found! Alert updated.") }
                .onFailure { toast(it.localizedMessage ?: "Could not update alert.") }
        }
    }

    fun postAdoption(
        petName: String,
        petType: String,
        breed: String,
        age: String,
        shelterName: String,
        area: String,
        description: String,
        contactPhone: String,
        onSuccess: () -> Unit,
    ) {
        val uid = _state.value.authUser?.uid ?: return
        runBusy {
            communityRepository.postAdoption(uid, petName, petType, breed, age, shelterName, area, description, contactPhone)
                .onSuccess {
                    toast("Adoption listing posted!")
                    onSuccess()
                }
                .onFailure { toast(it.localizedMessage ?: "Could not post adoption listing.") }
        }
    }

    fun submitSupportTicket(
        category: String,
        subject: String,
        details: String,
        targetId: String = "",
        onSuccess: () -> Unit,
    ) {
        val uid = _state.value.authUser?.uid ?: return
        runBusy {
            communityRepository.submitSupportTicket(uid, category, subject, details, targetId)
                .onSuccess {
                    toast("Ticket submitted. Our team will review it.")
                    onSuccess()
                }
                .onFailure { toast(it.localizedMessage ?: "Could not submit ticket.") }
        }
    }

    fun saveService(
        existingId: String?,
        name: String,
        durationMinutes: Int,
        priceInr: Long,
        onSuccess: () -> Unit,
    ) {
        val uid = _state.value.authUser?.uid ?: return
        runBusy {
            providerRepository.saveService(uid, existingId, name, durationMinutes, priceInr)
                .onSuccess {
                    toast("Service saved!")
                    onSuccess()
                }
                .onFailure { toast(it.localizedMessage ?: "Could not save service.") }
        }
    }

    fun deleteService(serviceId: String) {
        val uid = _state.value.authUser?.uid ?: return
        runBusy {
            providerRepository.deleteService(uid, serviceId)
                .onSuccess { toast("Service removed") }
                .onFailure { toast(it.localizedMessage ?: "Could not remove service.") }
        }
    }

    fun addOpenTime(date: LocalDate, hour: Int, minute: Int, onSuccess: () -> Unit) {
        val uid = _state.value.authUser?.uid ?: return
        runBusy {
            providerRepository.addOpenTime(uid, date, hour, minute)
                .onSuccess {
                    toast("Open time added!")
                    onSuccess()
                }
                .onFailure { toast(it.localizedMessage ?: "Could not add time slot.") }
        }
    }

    fun removeOpenTime(slotId: String) {
        runBusy {
            providerRepository.removeOpenTime(slotId)
                .onSuccess { declined ->
                    val suffix = if (declined > 0) " ($declined waiting request${if (declined == 1) "" else "s"} declined)" else ""
                    toast("Slot removed$suffix")
                }
                .onFailure { toast(it.localizedMessage ?: "Could not remove slot.") }
        }
    }

    fun dismissVerifyEmailPrompt() {
        _state.update { it.copy(showVerifyEmailPrompt = false) }
    }

    fun resendVerificationEmail() {
        runBusy {
            authRepository.resendEmailVerification()
                .onSuccess { toast("Verification link sent! Check your inbox and spam folder.") }
                .onFailure { toast(it.localizedMessage ?: "Could not send verification email.") }
        }
    }

    private suspend fun refreshAdminClaims() {
        val result = runCatching {
            val user = com.forpet.app.data.firebase.FirebaseClient.auth.currentUser
            // Force-refresh once on sign-in/session resume/verification so newly granted admin/staff
            // claims appear immediately without requiring a manual sign-out/sign-in cycle.
            val tokenResult = runCatching { user?.getIdToken(true)?.await() }
                .getOrElse { user?.getIdToken(false)?.await() }
                ?: error("Could not read auth token.")
            val claims = tokenResult.claims
            val emailVerified = user?.isEmailVerified == true && claims["email_verified"] == true
            emailVerified && (claims["admin"] == true || claims["staff"] == true)
        }
        result.onSuccess { isAdmin ->
            _state.update { it.copy(isAdminOrStaff = isAdmin) }
            if (isAdmin) loadAdminProviders()
        }
        // Keep previous isAdminOrStaff on transient network/token errors instead of hiding Admin tools.
    }

    fun refreshEmailVerification() {
        runBusy {
            authRepository.refreshEmailVerification()
                .onSuccess { verified ->
                    _state.update { it.copy(isEmailVerified = verified, showVerifyEmailPrompt = if (verified) false else it.showVerifyEmailPrompt) }
                    if (verified) {
                        refreshAdminClaims()
                        toast("Email verified! You're all set.")
                    } else {
                        toast("Still not verified yet. Open the link in your email, then tap again.")
                    }
                }
                .onFailure { toast(it.localizedMessage ?: "Could not check verification status.") }
        }
    }

    fun createBookingRequest(
        providerUid: String,
        serviceId: String,
        slotId: String,
        petId: String,
        note: String,
        expectedPriceInr: Long? = null,
        expectedDurationMinutes: Int? = null,
        onSuccess: () -> Unit,
    ) {
        if (!_state.value.isEmailVerified) {
            _state.update { it.copy(showVerifyEmailPrompt = true) }
            return
        }
        if (!com.forpet.app.core.config.RemoteConfigManager.config.value.bookingEnabled) {
            toast("New bookings are temporarily paused. Please try again shortly.")
            return
        }
        runBusy {
            bookingRepository.createBookingRequest(
                providerUid = providerUid,
                serviceId = serviceId,
                slotId = slotId,
                petId = petId,
                note = note,
                expectedPriceInr = expectedPriceInr,
                expectedDurationMinutes = expectedDurationMinutes,
            )
                .onSuccess {
                    toast("Booking request sent! Waiting for provider to confirm.")
                    onSuccess()
                }
                .onFailure { toast(it.localizedMessage ?: "Could not send booking request.") }
        }
    }

    fun submitReview(
        bookingId: String,
        rating: Int,
        comment: String,
        onSuccess: () -> Unit,
    ) {
        runBusy {
            bookingRepository.submitReview(bookingId, rating, comment)
                .onSuccess {
                    toast("Thanks for your review!")
                    loadProviders(isRefresh = true)
                    onSuccess()
                }
                .onFailure { toast(it.localizedMessage ?: "Could not submit review.") }
        }
    }

    fun confirmBooking(bookingId: String) {
        runBusy {
            bookingRepository.confirmBooking(bookingId)
                .onSuccess { autoDeclined ->
                    loadOwnerPhone(bookingId)
                    val note = if (autoDeclined > 0) {
                        "Confirmed! $autoDeclined competing request${if (autoDeclined == 1) "" else "s"} auto-declined."
                    } else {
                        "Booking confirmed! Pet owner's phone is now visible for 24h after visit."
                    }
                    toast(note)
                }
                .onFailure { toast(it.localizedMessage ?: "Could not confirm booking.") }
        }
    }

    fun declineBooking(bookingId: String, reason: String? = null) {
        runBusy {
            bookingRepository.declineBooking(bookingId, reason)
                .onSuccess { toast("Request declined") }
                .onFailure { toast(it.localizedMessage ?: "Could not decline request.") }
        }
    }

    fun cancelBooking(
        bookingId: String,
        reason: String? = null,
        expectedStatus: String? = null,
    ) {
        runBusy {
            bookingRepository.cancelBooking(bookingId, reason, expectedStatus)
                .onSuccess {
                    _state.update {
                        it.copy(activeBookingPhones = it.activeBookingPhones - bookingId)
                    }
                    toast("Booking cancelled")
                }
                .onFailure { toast(it.localizedMessage ?: "Could not cancel booking.") }
        }
    }

    fun completeBooking(bookingId: String) {
        runBusy {
            bookingRepository.completeBooking(bookingId)
                .onSuccess {
                    _state.update {
                        it.copy(activeBookingPhones = it.activeBookingPhones - bookingId)
                    }
                    toast("Marked completed!")
                }
                .onFailure { toast(it.localizedMessage ?: "Could not complete booking.") }
        }
    }

    private fun runBusy(block: suspend () -> Unit) {
        viewModelScope.launch {
            if (busyCount.incrementAndGet() == 1) {
                _state.update { it.copy(isBusy = true) }
            }
            try {
                block()
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (t: Throwable) {
                toast("Something went wrong. Please try again.")
            } finally {
                if (busyCount.decrementAndGet() <= 0) {
                    busyCount.set(0)
                    _state.update { it.copy(isBusy = false) }
                }
            }
        }
    }

    fun loadAdminProviders() {
        viewModelScope.launch {
            _state.update { it.copy(adminLoading = true, adminError = null, adminProofsByProvider = emptyMap()) }
            providerRepository.fetchAdminProviders()
                .onSuccess { list ->
                    _state.update { it.copy(adminProviders = list, adminLoading = false, adminError = null) }
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(
                            adminLoading = false,
                            adminError = err.localizedMessage ?: "Could not load provider requests.",
                        )
                    }
                }
        }
    }

    fun loadAdminProofs(providerUid: String) {
        viewModelScope.launch {
            providerRepository.fetchVerificationProofs(providerUid)
                .onSuccess { proofs ->
                    _state.update {
                        it.copy(adminProofsByProvider = it.adminProofsByProvider + (providerUid to proofs))
                    }
                }
        }
    }

    fun reviewProvider(
        providerUid: String,
        decision: com.forpet.app.data.model.ProviderApprovalStatus,
        reason: String = "",
    ) {
        runBusy {
            providerRepository.reviewProvider(providerUid, decision, reason)
                .onSuccess {
                    _state.update { it.copy(adminProofsByProvider = it.adminProofsByProvider - providerUid) }
                    toast(
                        if (decision == com.forpet.app.data.model.ProviderApprovalStatus.APPROVED) {
                            "Provider approved and now live!"
                        } else {
                            "Provider listing rejected."
                        },
                    )
                    loadAdminProviders()
                    loadProviders(isRefresh = true)
                }
                .onFailure { err ->
                    toast(err.localizedMessage ?: "Could not update provider status.")
                }
        }
    }

    private fun friendlyAuthError(raw: String?): String = when {
        raw == null -> "Authentication failed. Please try again."
        raw.contains("OPERATION_NOT_ALLOWED", true) || raw.contains("not allowed", true) ->
            "This sign-in method isn't enabled in Firebase Console yet. Enable Email/Password & Google under Authentication → Sign-in method."
        raw.contains("CONFIGURATION_NOT_FOUND", true) ->
            "Firebase Authentication isn't configured for this sign-in method yet. Enable it under Authentication → Sign-in method."
        raw.contains("28444", true) || raw.contains("Developer console", true) ->
            "Google Sign-In isn't configured properly for com.forpetcare.app. Please try again or use Email sign-in."
        raw.contains("NoCredentialException", true) || raw.contains("No credentials available", true) ->
            "No Google account found on this device. Add a Google account in device Settings or use Email sign-up."
        raw.contains("GetCredentialCancellationException", true) || raw.contains("cancelled", true) ->
            "Google sign-in was cancelled."
        raw.contains("PASSWORD_DOES_NOT_MEET_REQUIREMENTS", true) ->
            "Password must be at least 6 characters."
        raw.contains("INVALID_LOGIN_CREDENTIALS", true) ||
            raw.contains("wrong password", true) ||
            raw.contains("supplied auth credential is incorrect", true) ||
            raw.contains("malformed or has expired", true) ->
            "Incorrect email or password."
        raw.contains("already in use", true) ->
            "An account with this email already exists. Switch to Sign in."
        raw.contains("network", true) || raw.contains("Timed out", true) ->
            "Network timeout reaching Firebase. Check your internet connection or try switching between Wi-Fi and mobile data."
        else -> "Authentication failed. Please try again."
    }
}
