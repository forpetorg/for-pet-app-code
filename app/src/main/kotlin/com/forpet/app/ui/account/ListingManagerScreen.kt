package com.forpet.app.ui.account

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.forpet.app.core.format.Formatters
import com.forpet.app.core.location.LocationHelper
import com.forpet.app.core.media.ImageHelper
import com.forpet.app.data.model.Booking
import com.forpet.app.data.model.BookingStatus
import com.forpet.app.data.model.OpenTimeSlot
import com.forpet.app.data.model.ProviderApprovalStatus
import com.forpet.app.data.model.ServiceItem
import com.forpet.app.data.model.ServiceType
import com.forpet.app.data.model.VerificationIdType
import com.forpet.app.ui.ForpetAppState
import com.forpet.app.ui.ForpetViewModel
import com.forpet.app.ui.bookings.BookingCard
import com.forpet.app.ui.bookings.BookingChatSheet
import com.forpet.app.ui.components.ConfirmDialog
import com.forpet.app.ui.components.ForpetCard
import com.forpet.app.ui.components.ForpetCoverPhoto
import com.forpet.app.ui.components.ForpetPrimaryButton
import com.forpet.app.ui.components.ForpetSecondaryButton
import com.forpet.app.ui.components.ForpetTopBar
import com.forpet.app.ui.components.NoticeBanner
import com.forpet.app.ui.components.SegmentedPillToggle
import com.forpet.app.ui.components.StatusPill
import com.forpet.app.ui.components.SyncErrorBanner
import com.forpet.app.ui.theme.ForpetSpacing
import com.forpet.app.ui.theme.LocalForpetColors
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ListingManagerScreen(
    state: ForpetAppState,
    onBack: () -> Unit,
    onSaveListing: (name: String, desc: String, area: String, type: ServiceType, policy: String, checklist: String) -> Unit,
    onSaveService: (existingId: String?, name: String, duration: Int, price: Long, onSuccess: () -> Unit) -> Unit,
    onDeleteService: (String) -> Unit,
    onAddOpenTime: (date: LocalDate, hour: Int, minute: Int, onSuccess: () -> Unit) -> Unit,
    onGenerateWeeklyTemplate: (morning: Boolean, evening: Boolean) -> Unit,
    onRemoveOpenTime: (String) -> Unit,
    onConfirmBooking: (String) -> Unit,
    onDeclineBooking: (String) -> Unit,
    onCompleteBooking: (String) -> Unit,
    onOpenChat: (String) -> Unit,
    onSendMessage: (bookingId: String, text: String) -> Unit,
    onSaveServiceReport: (bookingId: String, mood: String, food: String, medicine: String, notes: String, onSuccess: () -> Unit) -> Unit,
    onLoadCustomerNote: (ownerUid: String) -> Unit,
    onSaveCustomerNote: (ownerUid: String, note: String, onSuccess: () -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val vmOwner = LocalViewModelStoreOwner.current
    val vm: ForpetViewModel? = vmOwner?.let { viewModel(viewModelStoreOwner = it) }
    val semantic = LocalForpetColors.current
    var tabIndex by rememberSaveable { mutableIntStateOf(0) } // 0 Details, 1 Services, 2 Open Times, 3 Requests
    var showPastSlots by rememberSaveable { mutableStateOf(false) }

    var editingService by remember { mutableStateOf<ServiceItem?>(null) }
    var showServiceSheet by remember { mutableStateOf(false) }
    var pendingDeleteService by remember { mutableStateOf<ServiceItem?>(null) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showTemplateSheet by remember { mutableStateOf(false) }
    var pickedDate by remember { mutableStateOf<LocalDate?>(null) }
    var pendingDeleteSlot by remember { mutableStateOf<OpenTimeSlot?>(null) }

    var chatTarget by remember { mutableStateOf<Booking?>(null) }
    var reportTarget by remember { mutableStateOf<Booking?>(null) }
    var noteOwnerTarget by remember { mutableStateOf<Booking?>(null) }

    // Deep-link routing for provider tab & booking/chat auto-open.
    LaunchedEffect(state.pendingListingTab) {
        val targetTab = state.pendingListingTab ?: return@LaunchedEffect
        tabIndex = targetTab.coerceIn(0, 3)
        vm?.consumePendingListingTab()
    }

    LaunchedEffect(state.pendingOpenBookingId, state.providerRequests) {
        val targetId = state.pendingOpenBookingId ?: return@LaunchedEffect
        val match = state.providerRequests.firstOrNull { it.id == targetId } ?: return@LaunchedEffect
        tabIndex = 3
        if (match.status in listOf(BookingStatus.WAITING, BookingStatus.CONFIRMED, BookingStatus.COMPLETED)) {
            onOpenChat(match.id)
            chatTarget = match
        }
        vm?.consumePendingBookingId()
    }

    val listing = state.myListing
    val showAddServiceFab = listing != null && tabIndex in 0..1

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ForpetTopBar(title = "Manage listing", onBack = onBack)

        val todayKey = remember { LocalDate.now(Formatters.HYDERABAD_ZONE).toString() }
        val dashboardNowMs = System.currentTimeMillis()
        val todayVisits = state.providerRequests
            .filter { it.status == BookingStatus.CONFIRMED && it.providerSnapshot.slotDateKey == todayKey }
            .sortedBy { it.providerSnapshot.slotStartAtMillis }
        val waitingRequestsCount = state.providerRequests.count { it.status == BookingStatus.WAITING }
        val overdueTodayCount = todayVisits.count { it.providerSnapshot.slotStartAtMillis in 1L..dashboardNowMs }
        val nextVisit = todayVisits.firstOrNull {
            it.providerSnapshot.slotStartAtMillis <= 0L || it.providerSnapshot.slotStartAtMillis > dashboardNowMs
        }
        if (listing != null) {
            ForpetCard(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                contentPadding = PaddingValues(12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Today · ${todayVisits.size} visit(s) · $waitingRequestsCount pending request(s)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = buildString {
                                    if (nextVisit != null) {
                                        append("Next: ${nextVisit.providerSnapshot.slotTimeLabel} (${nextVisit.petSnapshot.name})")
                                    } else if (overdueTodayCount > 0) {
                                        append("$overdueTodayCount overdue visit(s) to complete")
                                    } else {
                                        append("No upcoming visits today")
                                    }
                                    if (nextVisit != null && overdueTodayCount > 0) {
                                        append(" · $overdueTodayCount overdue")
                                    }
                                    if (listing.reviewCount > 0) {
                                        append(" · ${String.format(java.util.Locale.ENGLISH, "%.1f", listing.averageRating)}★ (${listing.reviewCount})")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        val (fg, bg) = when (listing.approvalStatus) {
                            ProviderApprovalStatus.PENDING -> semantic.waitingFg to semantic.waitingBg
                            ProviderApprovalStatus.APPROVED -> semantic.confirmedFg to semantic.confirmedBg
                            ProviderApprovalStatus.REJECTED -> semantic.declinedFg to semantic.declinedBg
                        }
                        StatusPill(
                            text = listing.approvalStatus.id.replaceFirstChar { it.uppercase() },
                            fg = fg,
                            bg = bg,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (listing.approvalStatus == ProviderApprovalStatus.REJECTED) {
                            ForpetPrimaryButton(
                                text = "Edit & resubmit",
                                onClick = { tabIndex = 0 },
                                modifier = Modifier.weight(1f),
                            )
                            ForpetSecondaryButton(
                                text = "+ Service",
                                onClick = {
                                    editingService = ServiceItem()
                                    showServiceSheet = true
                                },
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            ForpetSecondaryButton(
                                text = "+ Open Time",
                                onClick = { tabIndex = 2 },
                                modifier = Modifier.weight(1f),
                            )
                            ForpetPrimaryButton(
                                text = if (waitingRequestsCount > 0) "Requests ($waitingRequestsCount)" else "View Requests",
                                onClick = { tabIndex = 3 },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            SegmentedPillToggle(
                items = listOf("Details", "Services", "Open Times", "Requests", "Reviews"),
                selectedIndex = tabIndex,
                onSelect = { tabIndex = it },
            )
        }
        val isLocked = listing != null && listing.approvalStatus != ProviderApprovalStatus.REJECTED
        val proofScope = rememberCoroutineScope()
        val pendingProofs = remember { androidx.compose.runtime.mutableStateListOf<Pair<String, String>>() }
        var selectedProofLabel by rememberSaveable { mutableStateOf("Shop License") }
        var isEncodingProof by remember { mutableStateOf(false) }
        var proofError by remember { mutableStateOf<String?>(null) }
        val proofPicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia(),
        ) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            if (pendingProofs.size >= 5) {
                proofError = "You can upload up to 5 proof photos per request."
                return@rememberLauncherForActivityResult
            }
            val capturedLabel = selectedProofLabel
            proofError = null
            isEncodingProof = true
            proofScope.launch {
                val res = ImageHelper.encodeUriToJpegDataUrl(context, uri)
                isEncodingProof = false
                res.onSuccess { dataUrl ->
                    pendingProofs.add(capturedLabel to dataUrl)
                }.onFailure { err ->
                    proofError = err.localizedMessage ?: "Could not load proof photo."
                }
            }
        }

        var name by rememberSaveable(listing?.id) { mutableStateOf(listing?.businessName.orEmpty()) }
        var area by rememberSaveable(listing?.id) { mutableStateOf(listing?.area.orEmpty()) }
        var desc by rememberSaveable(listing?.id) { mutableStateOf(listing?.description.orEmpty()) }
        var policy by rememberSaveable(listing?.id) { mutableStateOf(listing?.cancellationPolicy.orEmpty()) }
        var checklist by rememberSaveable(listing?.id) { mutableStateOf(listing?.preVisitChecklist.orEmpty()) }
        var type by rememberSaveable(listing?.id) { mutableStateOf(listing?.serviceType ?: ServiceType.WALKING) }
        var photoDataUrl by rememberSaveable(listing?.id) { mutableStateOf(listing?.photoDataUrl.orEmpty()) }
        var lat by rememberSaveable(listing?.id) { mutableStateOf(listing?.lat) }
        var lng by rememberSaveable(listing?.id) { mutableStateOf(listing?.lng) }
        var userEditedVerification by rememberSaveable(listing?.id) { mutableStateOf(false) }
        var businessPhone by rememberSaveable(listing?.id) {
            mutableStateOf(
                state.myVerification?.businessPhone?.ifBlank { state.profile?.phone.orEmpty() }
                    ?: state.profile?.phone.orEmpty(),
            )
        }
        var verificationIdType by rememberSaveable(listing?.id) {
            mutableStateOf(state.myVerification?.verificationIdType ?: VerificationIdType.GOVT_ID)
        }
        var verificationRefLast4 by rememberSaveable(listing?.id) {
            mutableStateOf(state.myVerification?.verificationRefLast4.orEmpty())
        }
        LaunchedEffect(state.myVerification) {
            val ver = state.myVerification ?: return@LaunchedEffect
            if (!userEditedVerification) {
                if (ver.businessPhone.isNotBlank()) businessPhone = ver.businessPhone
                verificationIdType = ver.verificationIdType
                if (ver.verificationRefLast4.isNotBlank()) verificationRefLast4 = ver.verificationRefLast4
            }
        }

        if (tabIndex == 4) {
            Box(modifier = Modifier.weight(1f)) {
                ProviderReviewsTab(providerUid = listing?.id ?: state.authUser?.uid.orEmpty())
            }
        } else {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = if (showAddServiceFab) 88.dp else 12.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (tabIndex in 0..2 && state.myListingError != null) {
                item(key = "listing-sync-error") {
                    SyncErrorBanner(
                        message = state.myListingError,
                        onRetry = { vm?.retryUserListeners() },
                    )
                }
            }

            when (tabIndex) {
                // ─── DETAILS ───
                0 -> {
                    item {
                        if (listing != null) {
                            ApprovalStatusCard(
                                approvalStatus = listing.approvalStatus,
                                isActive = listing.isActive,
                                rejectionReason = listing.rejectionReason.ifBlank {
                                    state.myVerification?.rejectionReason.orEmpty()
                                },
                                isBusy = state.isBusy,
                                onToggleActive = { checked -> vm?.toggleListingActive(checked) },
                            )
                        } else {
                            NoticeBanner(
                                text = "New listings require verification and staff review before appearing on Explore.",
                                icon = Icons.Outlined.Info,
                            )
                        }
                    }

                    item {
                        var isEncodingPhoto by remember { mutableStateOf(false) }
                        var photoError by remember { mutableStateOf<String?>(null) }
                        var isLocating by remember { mutableStateOf(false) }
                        var locationNote by remember { mutableStateOf<String?>(null) }

                        var error by remember { mutableStateOf<String?>(null) }

                        val photoPickerLauncher = rememberLauncherForActivityResult(
                            contract = ActivityResultContracts.PickVisualMedia(),
                        ) { uri ->
                            if (uri == null) return@rememberLauncherForActivityResult
                            photoError = null
                            isEncodingPhoto = true
                            scope.launch {
                                ImageHelper.encodeUriToJpegDataUrl(context, uri)
                                    .onSuccess { encoded ->
                                        photoDataUrl = encoded
                                    }
                                    .onFailure { err ->
                                        photoError = err.localizedMessage ?: "Could not load photo."
                                    }
                                isEncodingPhoto = false
                            }
                        }

                        fun fetchGpsCoordinates() {
                            isLocating = true
                            locationNote = null
                            scope.launch {
                                val coords = LocationHelper.getCurrentLocation(context)
                                isLocating = false
                                if (coords != null) {
                                    lat = coords.lat
                                    lng = coords.lng
                                    locationNote = "Updated GPS coordinates."
                                } else {
                                    locationNote = "Could not get GPS fix right now. Ensure Location is enabled."
                                }
                            }
                        }

                        val locationPermLauncher = rememberLauncherForActivityResult(
                            contract = ActivityResultContracts.RequestMultiplePermissions(),
                        ) { grants ->
                            val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                                grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
                            if (granted) {
                                fetchGpsCoordinates()
                            } else {
                                locationNote = "Location permission denied — area fallback will be used."
                            }
                        }

                        val colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = semantic.input,
                            focusedContainerColor = semantic.input,
                            unfocusedBorderColor = semantic.border,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            // Cover photo picker & preview
                            ForpetCard(contentPadding = PaddingValues(ForpetSpacing.md)) {
                                Column(verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm)) {
                                    Text(
                                        text = "Cover photo (optional)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (photoDataUrl.isNotBlank()) {
                                        ForpetCoverPhoto(
                                            photoDataUrl = photoDataUrl,
                                            contentDescription = "Listing cover photo",
                                            height = 160.dp,
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm)) {
                                        ForpetSecondaryButton(
                                            text = when {
                                                isEncodingPhoto -> "Processing..."
                                                photoDataUrl.isNotBlank() -> "Change photo"
                                                else -> "Add cover photo"
                                            },
                                            icon = Icons.Outlined.PhotoCamera,
                                            enabled = !isEncodingPhoto && !state.isBusy,
                                            onClick = {
                                                photoPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                                )
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (photoDataUrl.isNotBlank()) {
                                            TextButton(
                                                onClick = {
                                                    photoDataUrl = ""
                                                    photoError = null
                                                },
                                                enabled = !isEncodingPhoto && !state.isBusy,
                                            ) {
                                                Text("Remove", color = semantic.danger)
                                            }
                                        }
                                    }
                                    photoError?.let {
                                        Text(it, style = MaterialTheme.typography.bodySmall, color = semantic.danger)
                                    }
                                }
                            }

                            OutlinedTextField(name, { name = it; error = null }, label = { Text("Business name") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(area, { area = it; error = null }, label = { Text("Area (e.g. Kukatpally)") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.fillMaxWidth())

                            // Real GPS location pin card
                            ForpetCard(contentPadding = PaddingValues(ForpetSpacing.md)) {
                                Column(verticalArrangement = Arrangement.spacedBy(ForpetSpacing.xs)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.xs),
                                    ) {
                                        Icon(Icons.Outlined.LocationOn, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = "Exact distance pin",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    val savedLat = lat
                                    val savedLng = lng
                                    Text(
                                        text = if (savedLat != null && savedLng != null) {
                                            String.format(
                                                Locale.ENGLISH,
                                                "Saved coordinates: %.4f, %.4f",
                                                savedLat,
                                                savedLng,
                                            )
                                        } else {
                                            "No GPS coordinates saved yet — area name will be used as fallback."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    locationNote?.let {
                                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    ForpetSecondaryButton(
                                        text = if (isLocating) "Getting location..." else "Use current location",
                                        icon = Icons.Outlined.MyLocation,
                                        enabled = !isLocating && !state.isBusy,
                                        onClick = {
                                            if (LocationHelper.hasLocationPermission(context)) {
                                                fetchGpsCoordinates()
                                            } else {
                                                locationPermLauncher.launch(
                                                    arrayOf(
                                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                                    ),
                                                )
                                            }
                                        },
                                    )
                                }
                            }

                            OutlinedTextField(desc, { desc = it; error = null }, label = { Text("Description") }, minLines = 3, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(policy, { if (it.length <= 240) policy = it }, label = { Text("Cancellation policy (optional)") }, placeholder = { Text("e.g. Free cancellation up to 12 hours before") }, singleLine = false, minLines = 2, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(checklist, { if (it.length <= 300) checklist = it }, label = { Text("Pre-visit checklist (optional)") }, placeholder = { Text("e.g. Vaccination card, leash, favorite treats") }, singleLine = false, minLines = 2, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.fillMaxWidth())
                            Text("Service type", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                ServiceType.entries.forEach { option ->
                                    FilterChip(
                                        selected = type == option,
                                        onClick = { type = option },
                                        label = { Text(option.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                        ),
                                    )
                                }
                            }

                            // Verification details section (required for U33)
                            ForpetCard(contentPadding = PaddingValues(ForpetSpacing.md)) {
                                Column(verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.xs),
                                    ) {
                                        Icon(Icons.Outlined.VerifiedUser, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = "Verification details",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    Text(
                                        text = "Private to you and our staff review team — never shown publicly.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    OutlinedTextField(
                                        value = businessPhone,
                                        onValueChange = {
                                            businessPhone = it
                                            userEditedVerification = true
                                            error = null
                                        },
                                        label = { Text("Business phone") },
                                        placeholder = { Text("Enter business phone number") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = colors,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Text(
                                        text = "ID / registration document type",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        VerificationIdType.entries.forEach { idOption ->
                                            FilterChip(
                                                selected = verificationIdType == idOption,
                                                onClick = {
                                                    verificationIdType = idOption
                                                    userEditedVerification = true
                                                },
                                                label = { Text(idOption.label) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                                ),
                                            )
                                        }
                                    }
                                    val (refLabel, refPlaceholder, refHelp) = when (verificationIdType) {
                                        VerificationIdType.GOVT_ID -> Triple(
                                            "Masked ID / last 4 digits",
                                            "e.g. XXXX-1234",
                                            "Enter only the last 4 digits — never enter a full Aadhaar number.",
                                        )
                                        VerificationIdType.BUSINESS_REG -> Triple(
                                            "Business registration number",
                                            "e.g. UDYAM-TS-09-0012345",
                                            "Enter your full business or shop registration number.",
                                        )
                                        VerificationIdType.PAN -> Triple(
                                            "PAN number (10 characters)",
                                            "e.g. ABCDE1234F",
                                            "Enter your business or proprietor PAN (10 characters).",
                                        )
                                        VerificationIdType.GST -> Triple(
                                            "GSTIN (15 characters)",
                                            "e.g. 36ABCDE1234F1Z5",
                                            "Enter your full 15-character GST registration number.",
                                        )
                                    }
                                    OutlinedTextField(
                                        value = verificationRefLast4,
                                        onValueChange = { raw ->
                                            if (raw.length <= 32) {
                                                verificationRefLast4 = raw
                                                userEditedVerification = true
                                                error = null
                                            }
                                        },
                                        label = { Text(refLabel) },
                                        placeholder = { Text(refPlaceholder) },
                                        supportingText = { Text(refHelp) },
                                        enabled = !isLocked,
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = colors,
                                        modifier = Modifier.fillMaxWidth(),
                                    )

                                    HorizontalDivider(color = semantic.border)
                                    Text(
                                        text = "Document proof photos (${pendingProofs.size + state.myVerificationProofs.size}/5)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Upload clear photos of shop license, business registration, vet certificate, or masked ID (avoid full Aadhaar photos).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (!isLocked) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            listOf("Shop License", "Business Reg", "Vet Certificate", "Address Proof", "Masked ID").forEach { lbl ->
                                                FilterChip(
                                                    selected = selectedProofLabel == lbl,
                                                    enabled = !state.isBusy,
                                                    onClick = { selectedProofLabel = lbl },
                                                    label = { Text(lbl) },
                                                )
                                            }
                                        }
                                        ForpetSecondaryButton(
                                            text = if (isEncodingProof) "Compressing photo..." else "Add proof photo ($selectedProofLabel)",
                                            icon = Icons.Outlined.Add,
                                            enabled = !state.isBusy && !isEncodingProof && (pendingProofs.size + state.myVerificationProofs.size) < 5,
                                            onClick = {
                                                proofPicker.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                                )
                                            },
                                        )
                                    }
                                    proofError?.let {
                                        Text(it, style = MaterialTheme.typography.bodySmall, color = semantic.danger)
                                    }
                                    pendingProofs.forEachIndexed { idx, (lbl, dataUrl) ->
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(lbl, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                                if (!isLocked) {
                                                    TextButton(onClick = { pendingProofs.removeAt(idx) }) {
                                                        Text("Remove", color = semantic.danger)
                                                    }
                                                }
                                            }
                                            ForpetCoverPhoto(
                                                photoDataUrl = dataUrl,
                                                contentDescription = lbl,
                                                height = 120.dp,
                                            )
                                        }
                                    }
                                    state.myVerificationProofs.forEach { proof ->
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(proof.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            ForpetCoverPhoto(
                                                photoDataUrl = proof.photoDataUrl,
                                                contentDescription = proof.label,
                                                height = 120.dp,
                                            )
                                        }
                                    }
                                }
                            }

                            // Monthly Ad / Featured Listing (Coming soon)
                            ForpetCard(contentPadding = PaddingValues(ForpetSpacing.md)) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Promote listing (Monthly Ad)",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        StatusPill("Coming soon", semantic.waitingFg, semantic.waitingBg)
                                    }
                                    Text(
                                        text = "Paid featured placement and monthly billing plans are coming soon. Approved listings appear on Explore for free.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            if (isLocked) {
                                NoticeBanner(
                                    text = "Details submitted — only an admin can edit this listing while it is pending or approved.",
                                    icon = Icons.Outlined.Info,
                                )
                            } else {
                                val normalizedPhoneCheck = Formatters.normalizePhone(businessPhone)
                                val hasProof = pendingProofs.isNotEmpty() || state.myVerificationProofs.isNotEmpty()
                                val checklistItems = buildList {
                                    add("Business name" to (name.trim().length >= 2))
                                    add("Area" to (area.trim().length >= 2))
                                    add("Description (10+ chars)" to (desc.trim().length >= 10))
                                    add("Valid business phone" to (Formatters.isValidPhone(normalizedPhoneCheck) && normalizedPhoneCheck.length in 7..24))
                                    add("Verification reference" to (verificationRefLast4.trim().length in 4..32))
                                    add("Cancellation policy" to policy.isNotBlank())
                                    add("Pre-visit checklist" to checklist.isNotBlank())
                                    add("GPS location pin" to (lat != null && lng != null))
                                    add("Cover photo" to photoDataUrl.isNotBlank())
                                    add("Document proof" to hasProof)
                                    if (listing != null) {
                                        val nowMs = System.currentTimeMillis()
                                        val hasFutureOpenSlot = state.myOpenTimes.any {
                                            !it.isBooked && (it.startAtMillis <= 0L || it.startAtMillis > nowMs)
                                        }
                                        add("At least 1 service" to state.myServices.isNotEmpty())
                                        add("Future open time slot" to hasFutureOpenSlot)
                                    }
                                }
                                val missingCount = checklistItems.count { !it.second }
                                ForpetCard(contentPadding = PaddingValues(ForpetSpacing.md)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "Required before sending",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            StatusPill(
                                                text = if (missingCount == 0) "Ready" else "$missingCount missing",
                                                fg = if (missingCount == 0) semantic.confirmedFg else semantic.waitingFg,
                                                bg = if (missingCount == 0) semantic.confirmedBg else semantic.waitingBg,
                                            )
                                        }
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            checklistItems.forEach { (label, done) ->
                                                val pillFg by animateColorAsState(
                                                    targetValue = if (done) semantic.confirmedFg else semantic.waitingFg,
                                                    animationSpec = tween(220),
                                                    label = "checklist_fg_$label",
                                                )
                                                val pillBg by animateColorAsState(
                                                    targetValue = if (done) semantic.confirmedBg else semantic.waitingBg,
                                                    animationSpec = tween(220),
                                                    label = "checklist_bg_$label",
                                                )
                                                StatusPill(
                                                    text = if (done) "✓ $label" else "• $label",
                                                    fg = pillFg,
                                                    bg = pillBg,
                                                )
                                            }
                                        }
                                        Text(
                                            text = "You can update services, prices, and open times afterwards.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }

                            error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = semantic.danger) }
                            val buttonLabel = when {
                                isLocked -> "Submitted (admin edit only)"
                                listing?.approvalStatus == ProviderApprovalStatus.REJECTED -> "Resend request"
                                else -> "Send request"
                            }
                            ForpetPrimaryButton(
                                text = buttonLabel,
                                enabled = !isLocked && !state.isBusy && !isEncodingPhoto && !isEncodingProof,
                                onClick = {
                                    val normalizedPhone = Formatters.normalizePhone(businessPhone)
                                    val trimmedRef = verificationRefLast4.trim()
                                    val hasProof = pendingProofs.isNotEmpty() || state.myVerificationProofs.isNotEmpty()
                                    when {
                                        name.trim().length < 2 -> error = "Enter a business name (2+ characters)."
                                        area.trim().length < 2 -> error = "Enter your area."
                                        desc.trim().length < 10 -> error = "Add a short description (10+ characters)."
                                        !Formatters.isValidPhone(normalizedPhone) || normalizedPhone.length !in 7..24 ->
                                            error = "Enter a valid business phone number."
                                        trimmedRef.length !in 4..32 ->
                                            error = "Enter 4–32 characters for your verification reference (last 4 digits or reg no.)."
                                        policy.isBlank() ->
                                            error = "Add your cancellation policy before sending the request."
                                        checklist.isBlank() ->
                                            error = "Add a pre-visit checklist before sending the request."
                                        lat == null || lng == null ->
                                            error = "Save your GPS location pin before sending the request."
                                        photoDataUrl.isBlank() ->
                                            error = "Upload a cover photo before sending the request."
                                        !hasProof ->
                                            error = "Upload at least one verification document proof before sending."
                                        listing != null && state.myServices.isEmpty() ->
                                            error = "Add at least one service in the Services tab before resending."
                                        listing != null && state.myOpenTimes.none { !it.isBooked && (it.startAtMillis <= 0L || it.startAtMillis > System.currentTimeMillis()) } ->
                                            error = "Add at least one future open time slot in Open Times before resending."
                                        vm != null -> vm.saveListing(
                                            businessName = name,
                                            description = desc,
                                            area = area,
                                            serviceType = type,
                                            cancellationPolicy = policy,
                                            preVisitChecklist = checklist,
                                            businessPhone = normalizedPhone,
                                            verificationIdType = verificationIdType,
                                            verificationRefLast4 = trimmedRef,
                                            lat = lat,
                                            lng = lng,
                                            photoDataUrl = photoDataUrl,
                                            pendingProofs = pendingProofs.toList(),
                                            onSuccess = {
                                                pendingProofs.clear()
                                                onBack()
                                            },
                                        )
                                        else -> {
                                            onSaveListing(name, desc, area, type, policy, checklist)
                                            onBack()
                                        }
                                    }
                                },
                            )
                        }
                    }
                }

                // ─── SERVICES ───
                1 -> {
                    if (listing == null) {
                        item { NoticeBanner("Save your business details first before adding services.", Icons.Outlined.Info) }
                    } else {
                        item {
                            val minPrice = state.myServices.minOfOrNull { it.priceInr }
                            NoticeBanner(
                                text = if (minPrice != null) {
                                    "Starting price shown on Explore: ${Formatters.formatInr(minPrice)}. Service and price edits apply immediately (no re-review needed)."
                                } else {
                                    "Add your first service so pet owners can book you."
                                },
                                icon = Icons.Outlined.Info,
                            )
                        }
                        items(state.myServices, key = { it.id }) { svc ->
                            ForpetCard(contentPadding = PaddingValues(14.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(svc.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                        Text("${Formatters.formatDuration(svc.durationMinutes)} · ${Formatters.formatInr(svc.priceInr)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { editingService = svc; showServiceSheet = true }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit service")
                                    }
                                    IconButton(onClick = { pendingDeleteService = svc }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                        Icon(Icons.Outlined.Delete, contentDescription = "Remove service", tint = semantic.danger)
                                    }
                                }
                            }
                        }
                        item {
                            ForpetPrimaryButton("Add service", icon = Icons.Outlined.Add, onClick = { editingService = ServiceItem(); showServiceSheet = true })
                        }
                    }
                }

                // ─── OPEN TIMES (with Weekly Template generator) ───
                2 -> {
                    if (listing == null) {
                        item { NoticeBanner("Save your business details first before adding open times.", Icons.Outlined.Info) }
                    } else {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ForpetPrimaryButton("Add slot", icon = Icons.Outlined.Add, enabled = !state.isBusy, onClick = { showDatePicker = true }, modifier = Modifier.weight(1f))
                                ForpetSecondaryButton("7-day template", icon = Icons.Outlined.DateRange, enabled = !state.isBusy, onClick = { showTemplateSheet = true }, modifier = Modifier.weight(1f))
                            }
                        }
                        val nowMs = System.currentTimeMillis()
                        val pastCount = state.myOpenTimes.count { it.startAtMillis in 1L..nowMs }
                        val visibleSlots = if (showPastSlots) {
                            state.myOpenTimes
                        } else {
                            state.myOpenTimes.filter { it.startAtMillis <= 0L || it.startAtMillis > nowMs }
                        }
                        if (pastCount > 0) {
                            item(key = "toggle-past-slots") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    TextButton(onClick = { showPastSlots = !showPastSlots }) {
                                        Text(if (showPastSlots) "Hide past ($pastCount)" else "Show past ($pastCount)")
                                    }
                                }
                            }
                        }
                        val grouped = visibleSlots.groupBy { it.dateKey }.toSortedMap()
                        if (grouped.isEmpty()) {
                            item {
                                Text(
                                    if (pastCount > 0 && !showPastSlots) {
                                        "No upcoming open times. Tap \"Show past ($pastCount)\" above or add new slots."
                                    } else {
                                        "No open times yet. Add a slot or use the 7-day template to fill next week in one tap."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 12.dp),
                                )
                            }
                        } else {
                            grouped.forEach { (dateKey, slots) ->
                                item(key = "slot-day-$dateKey") {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(Formatters.formatDateHeader(dateKey), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                                        ForpetCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                                            Column {
                                                slots.forEachIndexed { idx, slot ->
                                                    if (idx > 0) HorizontalDivider(color = semantic.border)
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                    ) {
                                                        Text(slot.timeLabel, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                                                        StatusPill(
                                                            text = if (slot.isBooked) "Booked" else "Open",
                                                            fg = if (slot.isBooked) semantic.confirmedFg else semantic.completedFg,
                                                            bg = if (slot.isBooked) semantic.confirmedBg else semantic.completedBg,
                                                        )
                                                        if (!slot.isBooked) {
                                                            IconButton(onClick = { pendingDeleteSlot = slot }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                                                Icon(Icons.Outlined.Delete, contentDescription = "Block / remove slot", tint = semantic.danger)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // ─── DASHBOARD + REQUESTS ───
                3 -> {
                    state.providerRequestsError?.let { err ->
                        item(key = "provider-requests-error") {
                            SyncErrorBanner(
                                message = err,
                                onRetry = { vm?.retryUserListeners() },
                            )
                        }
                    }

                    item {
                        val completed = state.providerRequests.filter { it.status == BookingStatus.COMPLETED }
                        val earnings = completed.sumOf { it.serviceSnapshot.priceInr }
                        val waitingCount = state.providerRequests.count { it.status == BookingStatus.WAITING }
                        val confirmedCount = state.providerRequests.count { it.status == BookingStatus.CONFIRMED }
                        val repeatOwners = state.providerRequests
                            .filter { it.status in listOf(BookingStatus.CONFIRMED, BookingStatus.COMPLETED) }
                            .groupingBy { it.ownerUid }.eachCount().count { it.value >= 2 }

                        ForpetCard {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Earnings & overview", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    DashboardStat("Earned", Formatters.formatInr(earnings))
                                    DashboardStat("Waiting", waitingCount.toString())
                                    DashboardStat("Upcoming", confirmedCount.toString())
                                    DashboardStat("Repeat", repeatOwners.toString())
                                }
                            }
                        }
                    }
                    if (state.providerRequests.isEmpty() && state.providerRequestsError == null) {
                        item {
                            Text("No booking requests yet.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 20.dp))
                        }
                    } else if (state.providerRequests.isNotEmpty()) {
                        items(state.providerRequests, key = { it.id }) { booking ->
                            BookingCard(
                                booking = booking,
                                isProviderView = true,
                                activePhone = state.activeBookingPhones[booking.id],
                                onRevealPhone = { vm?.loadOwnerPhone(booking.id) },
                                onCancelWithReason = vm?.let { viewModel ->
                                    { reason -> viewModel.cancelBooking(booking.id, reason) }
                                },
                                onConfirm = { onConfirmBooking(booking.id) },
                                onDecline = { onDeclineBooking(booking.id) },
                                onComplete = { onCompleteBooking(booking.id) },
                                onChat = {
                                    onOpenChat(booking.id)
                                    chatTarget = booking
                                },
                                onWriteReport = { reportTarget = booking },
                                onCustomerNote = {
                                    onLoadCustomerNote(booking.ownerUid)
                                    noteOwnerTarget = booking
                                },
                            )
                        }
                    }
                }
            }
        }
        }
    }

    // Weekly Template Sheet
    if (showTemplateSheet) {
        var morning by remember { mutableStateOf(true) }
        var evening by remember { mutableStateOf(true) }
        ModalBottomSheet(
            onDismissRequest = { showTemplateSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("7-day slot template", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
                Text("Auto-create open slots for the next 7 days (duplicates are skipped).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(morning, { morning = it })
                    Text("Morning slots (9:00 AM, 10:30 AM)")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(evening, { evening = it })
                    Text("Evening slots (4:30 PM, 6:00 PM)")
                }
                ForpetPrimaryButton(
                    text = "Generate slots",
                    enabled = !state.isBusy,
                    loading = state.isBusy,
                    loadingText = "Generating…",
                    onClick = {
                    showTemplateSheet = false
                    onGenerateWeeklyTemplate(morning, evening)
                })
            }
        }
        }

        AnimatedVisibility(
            visible = showAddServiceFab,
            enter = scaleIn(tween(200)) + fadeIn(tween(180)),
            exit = scaleOut(tween(150)) + fadeOut(tween(130)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 20.dp),
        ) {
            FloatingActionButton(
                onClick = {
                    editingService = ServiceItem()
                    showServiceSheet = true
                },
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = 6.dp,
                    pressedElevation = 10.dp,
                ),
                modifier = Modifier.size(58.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = "Create new service",
                    modifier = Modifier.size(28.dp),
                )
            }
        }
    }

    // Chat Sheet
    chatTarget?.let { target ->
        BookingChatSheet(
            title = target.ownerName.ifBlank { target.petSnapshot.name },
            messages = state.activeChatMessages,
            myUid = state.authUser?.uid.orEmpty(),
            chatError = state.chatError,
            onRetryChat = { vm?.retryBookingChat(target.id) ?: onOpenChat(target.id) },
            onSend = { text -> onSendMessage(target.id, text) },
            onSendWithResult = if (vm != null) {
                { text, onResult -> vm.sendBookingMessageWithResult(target.id, text, onResult) }
            } else {
                null
            },
            onDismiss = {
                vm?.closeBookingChat()
                chatTarget = null
            },
        )
    }

    // Post-visit Service Report / Pet Diary Sheet
    reportTarget?.let { target ->
        var mood by remember(target.id) { mutableStateOf(target.serviceReport?.mood.orEmpty().ifBlank { "Happy" }) }
        var food by remember(target.id) { mutableStateOf(target.serviceReport?.food.orEmpty()) }
        var medicine by remember(target.id) { mutableStateOf(target.serviceReport?.medicine.orEmpty()) }
        var notes by remember(target.id) { mutableStateOf(target.serviceReport?.notes.orEmpty()) }
        val colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = semantic.input,
            focusedContainerColor = semantic.input,
            unfocusedBorderColor = semantic.border,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
        )
        ModalBottomSheet(
            onDismissRequest = { reportTarget = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Pet diary · ${target.petSnapshot.name}", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
                OutlinedTextField(mood, { mood = it }, label = { Text("Mood (e.g. Happy, Calm)") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(food, { food = it }, label = { Text("Food / treats given") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(medicine, { medicine = it }, label = { Text("Medicine given (optional)") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(notes, { notes = it }, label = { Text("Visit notes for owner") }, minLines = 2, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.fillMaxWidth())
                ForpetPrimaryButton("Save pet diary", enabled = !state.isBusy, loading = state.isBusy, loadingText = "Saving…", onClick = {
                    onSaveServiceReport(target.id, mood, food, medicine, notes) { reportTarget = null }
                })
            }
        }
    }

    // Private Customer Note Sheet
    noteOwnerTarget?.let { target ->
        var noteText by remember(target.ownerUid) { mutableStateOf(state.activeCustomerNote) }
        LaunchedEffect(state.activeCustomerNote) {
            if (noteText.isBlank() && state.activeCustomerNote.isNotBlank()) {
                noteText = state.activeCustomerNote
            }
        }
        val colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = semantic.input,
            focusedContainerColor = semantic.input,
            unfocusedBorderColor = semantic.border,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
        )
        ModalBottomSheet(
            onDismissRequest = { noteOwnerTarget = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Private note · ${target.ownerName.ifBlank { "Owner" }}", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
                Text("Only you can see this note (never shown to pet owners).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(noteText, { if (it.length <= 500) noteText = it }, label = { Text("Notes on owner or pet preferences") }, minLines = 3, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.fillMaxWidth())
                ForpetPrimaryButton("Save private note", enabled = !state.isBusy, loading = state.isBusy, loadingText = "Saving…", onClick = {
                    onSaveCustomerNote(target.ownerUid, noteText) { noteOwnerTarget = null }
                })
            }
        }
    }

    // Service Sheet
    val currentEditingService = editingService
    if (showServiceSheet && currentEditingService != null) {
        val target = currentEditingService
        var svcName by remember(target.id) { mutableStateOf(target.name) }
        var durationStr by remember(target.id) { mutableStateOf(if (target.durationMinutes > 0 && target.id.isNotBlank()) target.durationMinutes.toString() else "60") }
        var priceStr by remember(target.id) { mutableStateOf(if (target.priceInr > 0L && target.id.isNotBlank()) target.priceInr.toString() else "") }
        var err by remember { mutableStateOf<String?>(null) }
        val colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = semantic.input,
            focusedContainerColor = semantic.input,
            unfocusedBorderColor = semantic.border,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
        )
        ModalBottomSheet(onDismissRequest = { showServiceSheet = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (target.id.isBlank()) "Add service" else "Edit service", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
                OutlinedTextField(svcName, { svcName = it; err = null }, label = { Text("Service name") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(durationStr, { durationStr = it; err = null }, label = { Text("Duration (minutes)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(priceStr, { priceStr = it; err = null }, label = { Text("Price (₹, whole rupees)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.fillMaxWidth())
                err?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = semantic.danger) }
                ForpetPrimaryButton("Save service", enabled = !state.isBusy, loading = state.isBusy, loadingText = "Saving…", onClick = {
                    val cleanDur = durationStr.trim()
                    val rawPrice = priceStr.trim().removePrefix("₹").trim()
                    val validGrouping = Regex("^(\\d+|\\d{1,3}(,\\d{3})+|\\d{1,2}(,\\d{2})+,\\d{3})$").matches(rawPrice)
                    val cleanPrice = if (validGrouping) rawPrice.replace(",", "") else ""
                    val dur = if (cleanDur.isNotEmpty() && cleanDur.all(Char::isDigit)) cleanDur.toIntOrNull() else null
                    val price = if (cleanPrice.isNotEmpty() && cleanPrice.all(Char::isDigit)) cleanPrice.toLongOrNull() else null
                    when {
                        svcName.trim().length < 2 -> err = "Enter a valid service name."
                        cleanDur.contains('.') || dur == null || dur !in 1..1440 -> err = "Enter whole minutes (1–1440, no decimals)."
                        rawPrice.contains('.') -> err = "Please enter whole rupees only (no decimals)."
                        !validGrouping -> err = "Enter a valid whole-rupee price (check comma placement)."
                        price == null || price <= 0L -> err = "Enter a positive price in rupees."
                        price > 1_000_000L -> err = "Price cannot exceed ₹10,00,000."
                        else -> onSaveService(target.id.takeIf { it.isNotBlank() }, svcName, dur, price) { showServiceSheet = false }
                    }
                })
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis() + 86_400_000L)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val millis = datePickerState.selectedDateMillis
                    if (millis != null) {
                        pickedDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        showDatePicker = false
                        showTimePicker = true
                    }
                }) { Text("Next") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } },
        ) { DatePicker(state = datePickerState) }
    }

    if (showTimePicker && pickedDate != null) {
        val timePickerState = rememberTimePickerState(initialHour = 10, initialMinute = 0)
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Pick time for ${Formatters.formatDateHeader(pickedDate.toString())}") },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(onClick = {
                    val date = pickedDate ?: return@TextButton
                    showTimePicker = false
                    onAddOpenTime(date, timePickerState.hour, timePickerState.minute) {}
                }) { Text("Save slot") }
            },
            dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text("Cancel") } },
        )
    }

    pendingDeleteService?.let { svc ->
        ConfirmDialog("Remove ${svc.name}?", "Existing bookings keep a snapshot of this service.", "Remove", true, { pendingDeleteService = null; onDeleteService(svc.id) }, { pendingDeleteService = null })
    }

    pendingDeleteSlot?.let { slot ->
        ConfirmDialog(
            "Remove open time?",
            "Removing ${Formatters.formatDateHeader(slot.dateKey)} at ${slot.timeLabel} will automatically decline any waiting requests for this slot.",
            "Remove slot",
            true,
            { pendingDeleteSlot = null; onRemoveOpenTime(slot.id) },
            { pendingDeleteSlot = null },
        )
    }
}

@Composable
private fun ApprovalStatusCard(
    approvalStatus: ProviderApprovalStatus,
    isActive: Boolean,
    rejectionReason: String,
    isBusy: Boolean,
    onToggleActive: (Boolean) -> Unit,
) {
    val semantic = LocalForpetColors.current
    val (bg, border, icon, fg) = when (approvalStatus) {
        ProviderApprovalStatus.PENDING -> Quadruple(semantic.waitingBg, semantic.waitingFg.copy(alpha = 0.35f), Icons.Outlined.HourglassTop, semantic.waitingFg)
        ProviderApprovalStatus.REJECTED -> Quadruple(semantic.declinedBg, semantic.danger.copy(alpha = 0.4f), Icons.Outlined.ErrorOutline, semantic.danger)
        ProviderApprovalStatus.APPROVED -> Quadruple(semantic.confirmedBg, semantic.confirmedFg.copy(alpha = 0.35f), Icons.Outlined.CheckCircle, semantic.confirmedFg)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(ForpetSpacing.md),
            verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
            ) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (approvalStatus) {
                            ProviderApprovalStatus.PENDING -> "Pending staff review — hidden from Explore"
                            ProviderApprovalStatus.REJECTED -> "Rejected: ${rejectionReason.ifBlank { "Please update your verification details" }} — update & resubmit"
                            ProviderApprovalStatus.APPROVED -> "Approved"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (approvalStatus == ProviderApprovalStatus.PENDING) {
                        Text(
                            text = "Our team is reviewing your verification details. You can still prepare services & open times.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else if (approvalStatus == ProviderApprovalStatus.REJECTED) {
                        Text(
                            text = "Your previous details are pre-filled below — just update what needs fixing and tap Resend request.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (approvalStatus == ProviderApprovalStatus.APPROVED) {
                HorizontalDivider(color = border)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isActive) "Listing live on Explore" else "Listing paused",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (isActive) "Pet owners can discover and request bookings." else "Temporarily hidden from Explore search.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = isActive,
                        enabled = !isBusy,
                        onCheckedChange = onToggleActive,
                    )
                }
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
)

@Composable
private fun DashboardStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
