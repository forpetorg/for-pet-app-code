package com.forpet.app.ui.provider

import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Rect
import com.forpet.app.ui.components.*
import com.forpet.app.ui.ExploreUiState
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.forpet.app.core.format.Formatters
import com.forpet.app.core.notifications.ForpetNotificationHelper
import com.forpet.app.data.model.OpenTimeSlot
import com.forpet.app.data.model.Pet
import com.forpet.app.data.model.ProviderApprovalStatus
import com.forpet.app.data.model.ProviderDetail
import com.forpet.app.data.model.ServiceItem
import com.forpet.app.ui.ForpetAppState
import com.forpet.app.ui.ForpetViewModel
import com.forpet.app.ui.components.CategoryPill
import com.forpet.app.ui.components.ErrorRetryCard
import com.forpet.app.ui.components.ExamplePill
import com.forpet.app.ui.components.ForpetAvatar
import com.forpet.app.ui.components.ForpetCard
import com.forpet.app.ui.components.ForpetCoverPhoto
import com.forpet.app.ui.components.ForpetPhotoAvatar
import com.forpet.app.ui.components.ForpetPrimaryButton
import com.forpet.app.ui.components.ForpetSecondaryButton
import com.forpet.app.ui.components.ForpetTextField
import com.forpet.app.ui.components.NoticeBanner
import com.forpet.app.ui.components.NotificationPermissionPromptDialog
import com.forpet.app.ui.components.ServiceOptionCard
import com.forpet.app.ui.components.SparkleStar
import com.forpet.app.ui.components.SyncErrorBanner
import com.forpet.app.ui.theme.ForpetColors
import com.forpet.app.ui.theme.ForpetElevation
import com.forpet.app.ui.theme.ForpetSpacing
import com.forpet.app.ui.theme.LocalForpetColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProviderDetailScreen(
    state: ForpetAppState,
    providerId: String,
    openBookingSheetInitially: Boolean = false,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onToggleSaved: (String) -> Unit,
    onRequireSignIn: () -> Unit,
    onRequirePhone: () -> Unit,
    onCreatePetInline: (Pet, onSavedId: (String) -> Unit) -> Unit = { _, _ -> },
    onManageOwnListing: () -> Unit,
    onGoToBookings: () -> Unit = {},
    onSubmitBooking: (
        providerUid: String,
        serviceId: String,
        slotId: String,
        petId: String,
        note: String,
        expectedPriceInr: Long,
        expectedDurationMinutes: Int,
        onSent: () -> Unit,
    ) -> Unit,
    onMarkNotificationPrompted: (() -> Unit)? = null,
    onRetryUserListeners: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val viewModelStoreOwner = LocalViewModelStoreOwner.current
    val forpetViewModel: ForpetViewModel? = viewModelStoreOwner?.let { viewModel(it) }
    val markNotificationPromptedAction: () -> Unit = onMarkNotificationPrompted ?: {
        forpetViewModel?.markNotificationPrompted()
    }
    val retryUserListenersAction: () -> Unit = onRetryUserListeners ?: {
        forpetViewModel?.retryUserListeners()
    }

    val semantic = LocalForpetColors.current
    val detail = state.activeProviderDetail
    val isSaved = providerId in state.savedProviderIds
    val isOwnListing = state.authUser?.uid != null && state.authUser.uid == providerId

    var selectedService by remember(detail?.summary?.id) { mutableStateOf<ServiceItem?>(null) }
    var selectedDateKey by remember(detail?.summary?.id) { mutableStateOf<String?>(null) }
    var selectedSlot by remember(detail?.summary?.id) { mutableStateOf<OpenTimeSlot?>(null) }
    var showBookingSheet by remember { mutableStateOf(false) }
    var bookingSentSuccess by remember { mutableStateOf(false) }
    var showNotifPromptDialog by rememberSaveable { mutableStateOf(false) }
    var autoOpenConsumed by remember(providerId, openBookingSheetInitially) { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        markNotificationPromptedAction()
        if (granted) {
            ForpetNotificationHelper.ensureChannels(context)
        }
    }

    val listState = rememberLazyListState()
    val headerCollapsed by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 140 }
    }
    val heroCollapseProgress by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 180f).coerceIn(0f, 1f)
        }
    }

    LaunchedEffect(
        detail,
        state.isSignedIn,
        state.profile,
        state.pets,
        selectedService,
        selectedSlot,
        openBookingSheetInitially,
    ) {
        if (detail != null) {
            if (selectedService == null) selectedService = detail.services.firstOrNull()
            if (selectedSlot == null) {
                val firstOpen = detail.openTimes.firstOrNull { !it.isBooked }
                selectedSlot = firstOpen
                if (selectedDateKey == null) {
                    selectedDateKey = firstOpen?.dateKey ?: detail.openTimes.firstOrNull()?.dateKey
                }
            }
            if (openBookingSheetInitially &&
                !autoOpenConsumed &&
                !detail.summary.isExample &&
                !isOwnListing &&
                detail.summary.isActive &&
                detail.summary.approvalStatus == ProviderApprovalStatus.APPROVED &&
                state.isSignedIn &&
                !state.profile?.phone.isNullOrBlank() &&
                state.pets.isNotEmpty() &&
                selectedService != null &&
                selectedSlot != null
            ) {
                autoOpenConsumed = true
                bookingSentSuccess = false
                showBookingSheet = true
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Collapsing Top Bar with Share button right next to Save heart (#6, #11)
        Surface(
            color = if (headerCollapsed) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.background,
            shadowElevation = if (headerCollapsed) ForpetElevation.medium else ForpetElevation.none,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = ForpetSpacing.xs, vertical = ForpetSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = if (headerCollapsed && detail != null) detail.summary.businessName else "Provider details",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (detail != null) {
                    IconButton(
                        onClick = {
                            val text = buildString {
                                append("Check out ${detail.summary.businessName} (${detail.summary.serviceType.label}) in ${detail.summary.area} on forpet!")
                                detail.summary.startingPriceInr?.let {
                                    append(" Starting from ${Formatters.formatInr(it)}.")
                                }
                                if (detail.summary.averageRating != null) {
                                    append(" Rated ${"%.1f".format(detail.summary.averageRating)}★.")
                                }
                            }
                            context.startActivity(
                                Intent.createChooser(
                                    Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, text)
                                    },
                                    "Share provider",
                                ),
                            )
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = "Share provider",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
                IconButton(onClick = { onToggleSaved(providerId) }) {
                    SavedMotion(isSaved) {
                        Icon(
                            imageVector = if (isSaved) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (isSaved) "Unsave provider" else "Save provider",
                            tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }
        }

        when {
            state.providerDetailLoading && detail == null -> {
                val preview = (state.exploreState as? ExploreUiState.Loaded)?.providers?.find { it.id == providerId }
                Column(Modifier.fillMaxWidth().padding(ForpetSpacing.lg), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (preview != null && preview.photoDataUrl.isNotBlank()) {
                        ForpetCoverPhoto(preview.photoDataUrl, preview.businessName,
                            Modifier.providerImage(providerId), height = 196.dp)
                    } else if (preview != null) {
                        ForpetAvatar(preview.serviceType.icon, preview.serviceType.tintIndex,
                            Modifier.providerImage(providerId), size = 76.dp, iconSize = 36.dp)
                    }
                    PuppyLoader()
                }
            }

            state.providerDetailError != null && detail == null -> {
                Box(modifier = Modifier.weight(1f).padding(ForpetSpacing.lg)) {
                    ErrorRetryCard(
                        title = "Couldn't load listing",
                        message = state.providerDetailError,
                        onRetry = onRetry,
                    )
                }
            }

            detail != null -> {
                if (!detail.summary.isActive) {
                    Surface(
                        color = semantic.waitingBg,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = ForpetSpacing.lg, vertical = ForpetSpacing.xs),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = semantic.waitingFg,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Not provider presently, it's out of service.",
                                style = MaterialTheme.typography.labelLarge,
                                color = semantic.waitingFg,
                            )
                        }
                    }
                }
                val groupedSlots = remember(detail.openTimes) {
                    detail.openTimes.groupBy { it.dateKey }.toSortedMap()
                }
                val activeDateKey = selectedDateKey?.takeIf { it in groupedSlots }
                    ?: groupedSlots.keys.firstOrNull()
                val daySlots = activeDateKey?.let { groupedSlots[it].orEmpty() }.orEmpty()
                val durationMin = selectedService?.durationMinutes ?: 60
                val distanceLabel = remember(detail.summary, state.userLocation) {
                    Formatters.formatDistanceKm(
                        Formatters.providerDistanceKm(detail.summary, state.userLocation),
                    )
                }

                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val isWide = maxWidth >= 680.dp

                    if (isWide) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = ForpetSpacing.lg),
                            horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.xl),
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState())
                                    .padding(vertical = ForpetSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
                            ) {
                                ProviderCoverHero(
                                    detail = detail,
                                    collapseProgress = 0f,
                                    distanceLabel = distanceLabel,
                                )
                                PolicyAndChecklistSection(detail = detail)
                                ServicesSection(
                                    detail = detail,
                                    selectedService = selectedService,
                                    onSelectService = { selectedService = it },
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState())
                                    .padding(vertical = ForpetSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
                            ) {
                                OpenTimesSection(
                                    groupedSlots = groupedSlots,
                                    activeDateKey = activeDateKey,
                                    daySlots = daySlots,
                                    selectedSlot = selectedSlot,
                                    durationMinutes = durationMin,
                                    onSelectDate = { newDate ->
                                        selectedDateKey = newDate
                                        // #67: Always reset selected slot when changing date so the old day's slot is never submitted.
                                        selectedSlot = groupedSlots[newDate]?.firstOrNull { !it.isBooked }
                                    },
                                    onSelectSlot = { selectedSlot = it },
                                    onJumpNextOpen = {
                                        detail.openTimes.firstOrNull { !it.isBooked }?.let { first ->
                                            selectedDateKey = first.dateKey
                                            selectedSlot = first
                                        }
                                    },
                                )
                                ReviewsSection(detail = detail)
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                horizontal = ForpetSpacing.lg,
                                vertical = ForpetSpacing.sm,
                            ),
                            verticalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
                        ) {
                            item {
                                ProviderCoverHero(
                                    detail = detail,
                                    collapseProgress = heroCollapseProgress,
                                    distanceLabel = distanceLabel,
                                )
                            }
                            if (detail.summary.cancellationPolicy.isNotBlank() || detail.summary.preVisitChecklist.isNotBlank()) {
                                item { PolicyAndChecklistSection(detail = detail) }
                            }
                            item {
                                ServicesSection(
                                    detail = detail,
                                    selectedService = selectedService,
                                    onSelectService = { selectedService = it },
                                )
                            }
                            item {
                                OpenTimesSection(
                                    groupedSlots = groupedSlots,
                                    activeDateKey = activeDateKey,
                                    daySlots = daySlots,
                                    selectedSlot = selectedSlot,
                                    durationMinutes = durationMin,
                                    onSelectDate = { newDate ->
                                        selectedDateKey = newDate
                                        // #67: Always reset selected slot when changing date so the old day's slot is never submitted.
                                        selectedSlot = groupedSlots[newDate]?.firstOrNull { !it.isBooked }
                                    },
                                    onSelectSlot = { selectedSlot = it },
                                    onJumpNextOpen = {
                                        detail.openTimes.firstOrNull { !it.isBooked }?.let { first ->
                                            selectedDateKey = first.dateKey
                                            selectedSlot = first
                                        }
                                    },
                                )
                            }
                            item { ReviewsSection(detail = detail) }
                            item { Spacer(modifier = Modifier.height(ForpetSpacing.sm)) }
                        }
                    }
                }

                // Sticky Bottom Footer with live price & elevation shadow (#7, #29)
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = ForpetElevation.high,
                    tonalElevation = ForpetElevation.low,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        HorizontalDivider(color = semantic.border)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = ForpetSpacing.lg, vertical = ForpetSpacing.md),
                        ) {
                            when {
                                isOwnListing -> {
                                    ForpetPrimaryButton(
                                        text = "Manage listing",
                                        icon = Icons.Outlined.ChevronRight,
                                        onClick = onManageOwnListing,
                                    )
                                }

                                detail.summary.isExample -> {
                                    ForpetPrimaryButton(
                                        text = "Example — not bookable",
                                        enabled = false,
                                        onClick = {},
                                    )
                                }

                                detail.summary.approvalStatus != ProviderApprovalStatus.APPROVED || !detail.summary.isActive -> {
                                    ForpetPrimaryButton(
                                        text = "Currently unavailable",
                                        enabled = false,
                                        onClick = {},
                                    )
                                }

                                else -> {
                                    val priceSuffix = selectedService?.let {
                                        " · ${Formatters.formatInr(it.priceInr)}"
                                    }.orEmpty()
                                    val canPick = selectedService != null && selectedSlot != null && !state.isBusy
                                    ForpetPrimaryButton(
                                        text = "Request booking$priceSuffix",
                                        enabled = canPick,
                                        onClick = {
                                            when {
                                                !state.isSignedIn -> onRequireSignIn()
                                                state.profile?.phone.isNullOrBlank() -> onRequirePhone()
                                                else -> {
                                                    bookingSentSuccess = false
                                                    showBookingSheet = true
                                                }
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                // Upgraded Booking Sheet (#12, #13, #14, #15, #16)
                val currentService = selectedService
                val currentSlot = selectedSlot
                if (showBookingSheet && currentService != null && currentSlot != null) {
                    val svc = currentService
                    val slot = currentSlot
                    // #69: Preserve the chosen pet ID even when state.pets updates in real time.
                    var selectedPetId by rememberSaveable(providerId) {
                        mutableStateOf(state.pets.firstOrNull()?.id)
                    }
                    LaunchedEffect(state.pets) {
                        if (selectedPetId == null || state.pets.none { it.id == selectedPetId }) {
                            selectedPetId = state.pets.firstOrNull()?.id
                        }
                    }
                    var bookingNote by remember { mutableStateOf("") }
                    var showInlinePetForm by remember { mutableStateOf(false) }
                    var newPetName by remember { mutableStateOf("") }
                    var newPetType by remember { mutableStateOf("Dog") }
                    var newPetBreed by remember { mutableStateOf("") }
                    var newPetError by remember { mutableStateOf<String?>(null) }

                    ModalBottomSheet(
                        onDismissRequest = { showBookingSheet = false },
                        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                        containerColor = MaterialTheme.colorScheme.background,
                    ) {
                        if (bookingSentSuccess) {
                            // #16 Success screen inside the sheet
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = ForpetSpacing.xl)
                                    .padding(bottom = ForpetSpacing.xl),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
                            ) {
                                AnimatedVisibility(
                                    visible = true,
                                    enter = scaleIn(
                                        animationSpec = androidx.compose.animation.core.spring(
                                            dampingRatio = 0.55f,
                                            stiffness = 380f,
                                        ),
                                    ) + fadeIn(tween(220)),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(72.dp)
                                            .clip(CircleShape)
                                            .background(semantic.confirmedBg),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.CheckCircle,
                                            contentDescription = "Request sent",
                                            tint = semantic.confirmedFg,
                                            modifier = Modifier.size(44.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = "Request sent!",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = "Waiting for ${detail.summary.businessName} to confirm ${Formatters.formatDateHeader(slot.dateKey)} (${Formatters.formatTimeRange(slot.startAtMillis, slot.timeLabel, svc.durationMinutes)}).",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
                                ) {
                                    ForpetSecondaryButton(
                                        text = "Done",
                                        onClick = { showBookingSheet = false },
                                        modifier = Modifier.weight(1f),
                                    )
                                    ForpetPrimaryButton(
                                        text = "View bookings",
                                        onClick = {
                                            showBookingSheet = false
                                            onGoToBookings()
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = ForpetSpacing.lg)
                                    .padding(bottom = ForpetSpacing.xl),
                                verticalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
                            ) {
                                // #12 Step numbers indicator
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    StepLabel("1 Service", done = true)
                                    Text("·", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    StepLabel("2 Time", done = true)
                                    Text("·", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    StepLabel("3 Pet", done = selectedPetId != null)
                                }

                                Text(
                                    text = "Confirm request",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )

                                // Summary card with time range
                                ForpetCard(contentPadding = PaddingValues(ForpetSpacing.md)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(ForpetSpacing.xs)) {
                                        Text(
                                            text = detail.summary.businessName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "${svc.name} · ${Formatters.formatDuration(svc.durationMinutes)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.xs),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.CalendarMonth,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = "${Formatters.formatDateHeader(slot.dateKey)} · ${Formatters.formatTimeRange(slot.startAtMillis, slot.timeLabel, svc.durationMinutes)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }

                                // #13 Compact pet row + #15 Add pet inside the sheet
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Select a pet",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                    TextButton(
                                        onClick = { showInlinePetForm = !showInlinePetForm },
                                        contentPadding = PaddingValues(horizontal = ForpetSpacing.sm),
                                    ) {
                                        Icon(Icons.Outlined.Add, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(ForpetSpacing.xs))
                                        Text(if (showInlinePetForm) "Close" else "Add pet")
                                    }
                                }

                                if (!state.petsError.isNullOrBlank()) {
                                    SyncErrorBanner(
                                        message = state.petsError,
                                        onRetry = retryUserListenersAction,
                                    )
                                }

                                if (state.pets.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
                                    ) {
                                        state.pets.forEach { pet ->
                                            val chosen = selectedPetId == pet.id
                                            Surface(
                                                shape = RoundedCornerShape(16.dp),
                                                color = if (chosen) semantic.soft else MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(
                                                    width = if (chosen) 1.5.dp else 1.dp,
                                                    color = if (chosen) MaterialTheme.colorScheme.primary else semantic.border,
                                                ),
                                                modifier = Modifier
                                                    .width(124.dp)
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .clickable { selectedPetId = pet.id },
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(ForpetSpacing.md),
                                                    verticalArrangement = Arrangement.spacedBy(ForpetSpacing.xs),
                                                ) {
                                                    ForpetPhotoAvatar(
                                                        photoDataUrl = pet.photoDataUrl,
                                                        fallbackIcon = Icons.Outlined.Pets,
                                                        tintIndex = if (chosen) 1 else 0,
                                                        size = 34.dp,
                                                        iconSize = 18.dp,
                                                        cornerRadius = 17.dp,
                                                        contentDescription = pet.name,
                                                    )
                                                    Text(
                                                        text = pet.name,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                    )
                                                    Text(
                                                        text = pet.breed.ifBlank { pet.type },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else if (!showInlinePetForm) {
                                    Text(
                                        text = "Tap '+ Add pet' above to add your pet without leaving this sheet.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                // #15 Inline quick Add Pet form
                                AnimatedVisibility(visible = showInlinePetForm) {
                                    ForpetCard(contentPadding = PaddingValues(ForpetSpacing.md)) {
                                        Column(verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm)) {
                                            Text(
                                                text = "Quick add pet",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            ForpetTextField(
                                                value = newPetName,
                                                onValueChange = { newPetName = it; newPetError = null },
                                                label = "Pet name",
                                                errorText = newPetError,
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm)) {
                                                ForpetTextField(
                                                    value = newPetType,
                                                    onValueChange = { newPetType = it },
                                                    label = "Type",
                                                    modifier = Modifier.weight(1f),
                                                )
                                                ForpetTextField(
                                                    value = newPetBreed,
                                                    onValueChange = { newPetBreed = it },
                                                    label = "Breed",
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                            ForpetSecondaryButton(
                                                text = "Save & select pet",
                                                enabled = !state.isBusy,
                                                onClick = {
                                                    if (newPetName.trim().isEmpty()) {
                                                        newPetError = "Enter your pet's name."
                                                    } else {
                                                        onCreatePetInline(
                                                            Pet(
                                                                name = newPetName.trim(),
                                                                type = newPetType.trim().ifBlank { "Dog" },
                                                                breed = newPetBreed.trim(),
                                                            ),
                                                        ) { savedId ->
                                                            selectedPetId = savedId
                                                            newPetName = ""
                                                            newPetBreed = ""
                                                            showInlinePetForm = false
                                                        }
                                                    }
                                                },
                                            )
                                        }
                                    }
                                }

                                ForpetTextField(
                                    value = bookingNote,
                                    onValueChange = { if (it.length <= 300) bookingNote = it },
                                    label = "Note for provider (optional)",
                                    placeholder = "e.g. Ring bell twice, gentle brushing",
                                    singleLine = false,
                                    minLines = 2,
                                )

                                // #14 Price breakdown row
                                ForpetCard(contentPadding = PaddingValues(ForpetSpacing.md)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(ForpetSpacing.xs)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = svc.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                text = Formatters.formatInr(svc.priceInr),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                        HorizontalDivider(color = semantic.border)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = "Total (pay at visit)",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = Formatters.formatInr(svc.priceInr),
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }

                                NoticeBanner(
                                    text = "No online payment. Your phone number stays private until the provider confirms.",
                                    icon = Icons.Outlined.Lock,
                                )

                                ForpetPrimaryButton(
                                    text = "Send request · ${Formatters.formatInr(svc.priceInr)}",
                                    enabled = !state.isBusy && selectedPetId != null,
                                    loading = state.isBusy,
                                    loadingText = "Sending…",
                                    onClick = {
                                        val petId = selectedPetId ?: return@ForpetPrimaryButton
                                        onSubmitBooking(
                                            detail.summary.ownerUid,
                                            svc.id,
                                            slot.id,
                                            petId,
                                            bookingNote,
                                            svc.priceInr,
                                            svc.durationMinutes,
                                        ) {
                                            bookingSentSuccess = true
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                                state.notificationPromptLoaded &&
                                                !state.hasPromptedNotifications &&
                                                !ForpetNotificationHelper.hasPermission(context)
                                            ) {
                                                showNotifPromptDialog = true
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
            else -> Unit
        }
    }

    if (showNotifPromptDialog) {
        NotificationPermissionPromptDialog(
            onAllow = {
                showNotifPromptDialog = false
                markNotificationPromptedAction()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onDismiss = {
                showNotifPromptDialog = false
                markNotificationPromptedAction()
            },
        )
    }
}

@Composable
private fun StepLabel(text: String, done: Boolean) {
    Text(
        text = if (done) "✓ $text" else text,
        style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = if (done) FontWeight.Bold else FontWeight.Medium,
        ),
        color = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ProviderCoverHero(
    detail: ProviderDetail,
    collapseProgress: Float,
    distanceLabel: String? = null,
) {
    val semantic = LocalForpetColors.current
    val (tintBg, _) = semantic.categoryTints[detail.summary.serviceType.tintIndex.mod(semantic.categoryTints.size)]

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(1f - collapseProgress * 0.55f)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(tintBg.copy(alpha = 0.7f), MaterialTheme.colorScheme.surface),
                ),
            )
            .padding(ForpetSpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
    ) {
        if (detail.summary.photoDataUrl.isNotBlank()) {
            ForpetCoverPhoto(
                photoDataUrl = detail.summary.photoDataUrl,
                modifier = Modifier.providerImage(detail.summary.id),
                contentDescription = detail.summary.businessName,
                height = 196.dp,
                cornerRadius = 14.dp,
            )
        } else {
            Box(contentAlignment = Alignment.Center) {
                SparkleStar(
                    color = ForpetColors.StarLavender,
                    modifier = Modifier
                        .size(14.dp)
                        .align(Alignment.BottomStart)
                        .offset(x = (-18).dp, y = (-12).dp),
                )
                ForpetAvatar(
                    icon = detail.summary.serviceType.icon,
                    modifier = Modifier.providerImage(detail.summary.id),
                    tintIndex = detail.summary.serviceType.tintIndex,
                    size = 76.dp,
                    iconSize = 36.dp,
                    cornerRadius = 38.dp,
                )
                SparkleStar(
                    color = ForpetColors.StarAmber,
                    modifier = Modifier
                        .size(18.dp)
                        .align(Alignment.TopEnd)
                        .offset(x = 18.dp, y = 4.dp),
                )
            }
        }
        Text(
            text = detail.summary.businessName,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.xs),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = if (distanceLabel != null) "${detail.summary.area} · $distanceLabel" else detail.summary.area,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            CategoryPill(
                text = detail.summary.serviceType.label,
                tintIndex = detail.summary.serviceType.tintIndex,
            )
            if (detail.summary.isExample) ExamplePill()
        }
        if (detail.summary.averageRating != null && detail.summary.reviewCount > 0) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.xs),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Star,
                    contentDescription = null,
                    tint = ForpetColors.AccentAmber,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "${"%.1f".format(detail.summary.averageRating)} · ${detail.summary.reviewCount} review${if (detail.summary.reviewCount == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }
        Text(
            text = detail.summary.description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Start,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PolicyAndChecklistSection(detail: ProviderDetail) {
    Column(verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm)) {
        if (detail.summary.cancellationPolicy.isNotBlank()) {
            NoticeBanner(
                text = "Cancellation policy: ${detail.summary.cancellationPolicy}",
                icon = Icons.Outlined.Info,
            )
        }
        if (detail.summary.preVisitChecklist.isNotBlank()) {
            NoticeBanner(
                text = "What to bring: ${detail.summary.preVisitChecklist}",
                icon = Icons.Outlined.CheckCircle,
            )
        }
    }
}

@Composable
private fun ServicesSection(
    detail: ProviderDetail,
    selectedService: ServiceItem?,
    onSelectService: (ServiceItem) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm)) {
        Text(
            text = "Services",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (detail.services.isEmpty()) {
            Text(
                text = "This provider hasn't added services yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            detail.services.forEach { svc ->
                ServiceOptionCard(
                    service = svc,
                    selected = selectedService?.id == svc.id,
                    onClick = { onSelectService(svc) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OpenTimesSection(
    groupedSlots: Map<String, List<OpenTimeSlot>>,
    activeDateKey: String?,
    daySlots: List<OpenTimeSlot>,
    selectedSlot: OpenTimeSlot?,
    durationMinutes: Int,
    onSelectDate: (String) -> Unit,
    onSelectSlot: (OpenTimeSlot) -> Unit,
    onJumpNextOpen: () -> Unit,
) {
    val semantic = LocalForpetColors.current
    Column(verticalArrangement = Arrangement.spacedBy(ForpetSpacing.md)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Open times",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            // #10 Next open slot shortcut
            if (groupedSlots.values.flatten().any { !it.isBooked }) {
                TextButton(
                    onClick = onJumpNextOpen,
                    contentPadding = PaddingValues(horizontal = ForpetSpacing.sm),
                ) {
                    Icon(Icons.Outlined.Bolt, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(ForpetSpacing.xs))
                    Text("Next open", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        if (groupedSlots.isEmpty()) {
            Text(
                text = "No open times listed right now.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            // #8 Date strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
            ) {
                groupedSlots.keys.forEach { dateKey ->
                    val (top, num) = Formatters.formatShortDay(dateKey)
                    val isSelected = dateKey == activeDateKey
                    val hasFree = groupedSlots[dateKey]?.any { !it.isBooked } == true
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = if (isSelected) null else BorderStroke(1.dp, semantic.border),
                        modifier = Modifier
                            .width(64.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectDate(dateKey) },
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = ForpetSpacing.sm),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(ForpetSpacing.xs),
                        ) {
                            Text(
                                text = top,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = num,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface,
                            )
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isSelected -> MaterialTheme.colorScheme.onPrimary
                                            hasFree -> semantic.confirmedFg
                                            else -> semantic.border
                                        },
                                    ),
                            )
                        }
                    }
                }
            }

            val haptics = LocalHapticFeedback.current
            var target by remember { mutableStateOf<Rect?>(null) }
            val highlight = MaterialTheme.colorScheme.primary
            val bounds = if (selectedSlot != null && daySlots.any { it.id == selectedSlot.id && !it.isBooked })
                target?.let { animateRectAsState(it, spring(.85f, 520f), label = "Selected slot") } else null
            FlowRow(
                modifier = Modifier.drawBehind {
                    bounds?.value?.let { r ->
                        drawRoundRect(highlight, r.topLeft, r.size, CornerRadius(24.dp.toPx()), Stroke(3.dp.toPx()))
                    }
                },
                horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
            ) {
                daySlots.forEach { slot ->
                    val isSelected = selectedSlot?.id == slot.id && !slot.isBooked
                    val rangeLabel = if (slot.isBooked) {
                        "${slot.timeLabel} · Booked"
                    } else {
                        Formatters.formatTimeRange(slot.startAtMillis, slot.timeLabel, durationMinutes)
                    }
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .semantics { selected = isSelected }
                            .onGloballyPositioned { if (isSelected) target = it.boundsInParent() }
                            .let { if (!slot.isBooked) it.clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectSlot(slot)
                            } else it },
                        shape = RoundedCornerShape(24.dp),
                        color = when {
                            slot.isBooked -> semantic.input
                            isSelected -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.surface
                        },
                        border = if (slot.isBooked || isSelected) null else BorderStroke(1.dp, semantic.border),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = ForpetSpacing.lg, vertical = ForpetSpacing.sm),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = rangeLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = when {
                                    slot.isBooked -> MaterialTheme.colorScheme.secondary
                                    isSelected -> MaterialTheme.colorScheme.onPrimary
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewsSection(detail: ProviderDetail) {
    Column(verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm)) {
        Text(
            text = if (detail.summary.reviewCount > 0) "Reviews (${detail.summary.reviewCount})" else "Reviews",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (detail.reviews.isEmpty()) {
            Text(
                text = "No reviews yet. Complete a booking to leave the first rating.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            detail.reviews.forEach { review ->
                ForpetCard(contentPadding = PaddingValues(ForpetSpacing.md)) {
                    Column(verticalArrangement = Arrangement.spacedBy(ForpetSpacing.xs)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = review.authorName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                repeat(review.rating) {
                                    Icon(
                                        imageVector = Icons.Outlined.Star,
                                        contentDescription = null,
                                        tint = ForpetColors.AccentAmber,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }
                        if (review.serviceName.isNotBlank() || review.petName.isNotBlank()) {
                            Text(
                                text = listOf(review.serviceName, review.petName)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        if (review.comment.isNotBlank()) {
                            Text(
                                text = review.comment,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
