package com.forpet.app.ui.bookings

import com.forpet.app.ui.components.*
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.forpet.app.core.format.Formatters
import com.forpet.app.data.model.Booking
import com.forpet.app.data.model.BookingStatus
import com.forpet.app.data.model.ChatMessage
import com.forpet.app.data.model.ServiceType
import com.forpet.app.ui.ForpetAppState
import com.forpet.app.ui.ForpetViewModel
import com.forpet.app.ui.components.BookingStatusPill
import com.forpet.app.ui.components.ConfirmDialog
import com.forpet.app.ui.components.ForpetAvatar
import com.forpet.app.ui.components.ForpetCard
import com.forpet.app.ui.components.ForpetDangerButton
import com.forpet.app.ui.components.ForpetEmptyState
import com.forpet.app.ui.components.ForpetPrimaryButton
import com.forpet.app.ui.components.ForpetSecondaryButton
import com.forpet.app.ui.components.ForpetTopBar
import com.forpet.app.ui.components.NoticeBanner
import com.forpet.app.ui.components.SegmentedPillToggle
import com.forpet.app.ui.components.SyncErrorBanner
import com.forpet.app.ui.theme.ForpetColors
import com.forpet.app.ui.theme.ForpetSpacing
import com.forpet.app.ui.theme.LocalForpetColors
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

fun sortBookingsForTab(bookings: List<Booking>, upcoming: Boolean): List<Booking> {
    val filtered = bookings.filter { it.status.isUpcoming == upcoming }
    return if (upcoming) {
        filtered.sortedBy { it.providerSnapshot.slotStartAtMillis }
    } else {
        filtered.sortedByDescending { it.providerSnapshot.slotStartAtMillis }
    }
}

private fun formatExpiryLabel(expiresAtMillis: Long?): String {
    if (expiresAtMillis == null || expiresAtMillis <= 0L) return "24h after visit"
    return runCatching {
        val dt = Instant.ofEpochMilli(expiresAtMillis).atZone(Formatters.HYDERABAD_ZONE)
        dt.format(DateTimeFormatter.ofPattern("EEE, d MMM · h:mm a", Locale.ENGLISH))
    }.getOrDefault("24h after visit")
}

private fun cancellationActorLabel(cancelledBy: String?, isProviderView: Boolean): String = when (cancelledBy) {
    "provider" -> if (isProviderView) "Cancelled by you" else "Cancelled by provider"
    "owner" -> if (isProviderView) "Cancelled by pet owner" else "Cancelled by you"
    else -> "Cancelled"
}

@Composable
fun CancelBookingDialog(
    title: String,
    description: String,
    confirmLabel: String = "Cancel booking",
    policyNote: String? = null,
    onConfirm: (reason: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val semantic = LocalForpetColors.current
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm)) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!policyNote.isNullOrBlank()) {
                    Surface(
                        color = semantic.soft,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Cancellation policy: $policyNote",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(ForpetSpacing.sm),
                        )
                    }
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { if (it.length <= 240) reason = it },
                    label = { Text("Reason (optional)") },
                    placeholder = { Text("Let the other person know why") },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = semantic.input,
                        focusedContainerColor = semantic.input,
                        unfocusedBorderColor = semantic.border,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(reason.trim().ifBlank { null }) }) {
                Text(
                    text = confirmLabel,
                    color = semantic.danger,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Go back",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookingsScreen(
    state: ForpetAppState,
    onSignIn: () -> Unit,
    onCancelBooking: (String) -> Unit,
    onFindSimilar: (ServiceType) -> Unit,
    onRebook: (providerId: String) -> Unit = {},
    onManageProviderRequests: () -> Unit = {},
    onSubmitReview: (bookingId: String, rating: Int, comment: String, onSuccess: () -> Unit) -> Unit = { _, _, _, _ -> },
    onOpenChat: (bookingId: String) -> Unit = {},
    onSendMessage: (bookingId: String, text: String) -> Unit = { _, _ -> },
) {
    val vmOwner = LocalViewModelStoreOwner.current
    val vm: ForpetViewModel? = vmOwner?.let { viewModel(viewModelStoreOwner = it) }

    var tabIndex by remember { mutableIntStateOf(0) } // 0 = Upcoming, 1 = Requests, 2 = Past
    var detailTarget by remember { mutableStateOf<Booking?>(null) }
    var reviewTarget by remember { mutableStateOf<Booking?>(null) }
    var chatTarget by remember { mutableStateOf<Booking?>(null) }
    var swipeCancelTarget by remember { mutableStateOf<Booking?>(null) }
    val semantic = LocalForpetColors.current

    // Deep-link auto-open when navigated from a booking/chat notification.
    LaunchedEffect(state.pendingOpenBookingId, state.ownerBookings) {
        val targetId = state.pendingOpenBookingId ?: return@LaunchedEffect
        val match = state.ownerBookings.firstOrNull { it.id == targetId } ?: return@LaunchedEffect
        tabIndex = when (match.status) {
            BookingStatus.CONFIRMED -> 0
            BookingStatus.WAITING -> 1
            else -> 2
        }
        detailTarget = match
        vm?.consumePendingBookingId()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ForpetTopBar(title = "Bookings")

        if (!state.isSignedIn) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = ForpetSpacing.xl),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Outlined.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(56.dp),
                )
                Spacer(modifier = Modifier.height(ForpetSpacing.md))
                Text(
                    text = "Your bookings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(ForpetSpacing.sm))
                Text(
                    text = "Sign in to view upcoming, pending, and past bookings.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(ForpetSpacing.lg))
                ForpetPrimaryButton(text = "Sign in", onClick = onSignIn)
            }
            return
        }

        // #17 Split into Upcoming (confirmed), Requests (waiting), Past (completed/declined/cancelled)
        val filtered = remember(state.ownerBookings, tabIndex) {
            when (tabIndex) {
                0 -> state.ownerBookings
                    .filter { it.status == BookingStatus.CONFIRMED }
                    .sortedBy { it.providerSnapshot.slotStartAtMillis }
                1 -> state.ownerBookings
                    .filter { it.status == BookingStatus.WAITING }
                    .sortedBy { it.providerSnapshot.slotStartAtMillis }
                else -> state.ownerBookings
                    .filter { !it.status.isUpcoming }
                    .sortedByDescending { it.providerSnapshot.slotStartAtMillis }
            }
        }

        val groupedByDay = remember(filtered) {
            filtered.groupBy { it.providerSnapshot.slotDateKey }
        }

        val waitingCount = state.ownerBookings.count { it.status == BookingStatus.WAITING }
        val requestsLabel = if (waitingCount > 0) "Requests ($waitingCount)" else "Requests"

        Column(modifier = Modifier.fillMaxSize()) {
            // Fixed segmented tabs
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ForpetSpacing.lg, vertical = ForpetSpacing.sm),
            ) {
                SegmentedPillToggle(
                    items = listOf("Upcoming", requestsLabel, "Past"),
                    selectedIndex = tabIndex,
                    onSelect = { tabIndex = it },
                )
            }

            if (tabIndex == 1 && state.pendingRequestsCount > 0) {
                Box(modifier = Modifier.padding(horizontal = ForpetSpacing.lg, vertical = ForpetSpacing.xs)) {
                    ForpetCard(
                        selected = true,
                        onClick = onManageProviderRequests,
                        contentPadding = PaddingValues(ForpetSpacing.md),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
                        ) {
                            Icon(Icons.Outlined.Storefront, null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "${state.pendingRequestsCount} incoming provider request${if (state.pendingRequestsCount == 1) "" else "s"} waiting for you",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                            )
                            Text("Review", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val twoColumns = maxWidth >= 680.dp

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(ForpetSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
                ) {
                    state.bookingsError?.let { err ->
                        item(key = "bookings-sync-error") {
                            SyncErrorBanner(
                                message = err,
                                onRetry = { vm?.retryUserListeners() },
                            )
                        }
                    }

                    if (tabIndex == 1 && filtered.isNotEmpty()) {
                        item {
                            Text(
                                text = "Swipe left to cancel a waiting request, or tap for details.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (filtered.isEmpty() && state.bookingsError == null) {
                        item {
                            when (tabIndex) {
                                0 -> ForpetEmptyState(
                                    icon = Icons.Outlined.Event,
                                    title = "No confirmed bookings yet",
                                    message = "When a provider confirms your request, it will appear here.",
                                    tintIndex = 1,
                                )
                                1 -> ForpetEmptyState(
                                    icon = Icons.Outlined.Schedule,
                                    title = "No pending requests",
                                    message = "Requests waiting for provider confirmation show up here.",
                                    tintIndex = 2,
                                    useCat = true,
                                )
                                else -> ForpetEmptyState(
                                    icon = Icons.Outlined.CalendarMonth,
                                    title = "No past bookings yet",
                                    message = "Completed, declined, and cancelled visits are archived here.",
                                    tintIndex = 3,
                                )
                            }
                        }
                    } else if (filtered.isNotEmpty()) {
                        // #18 Group cards under Today / Tomorrow / Dates
                        groupedByDay.forEach { (dateKey, dayBookings) ->
                            item(key = "hdr-$tabIndex-$dateKey") {
                                Text(
                                    text = Formatters.formatDateHeader(dateKey),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = ForpetSpacing.xs),
                                )
                            }

                            if (twoColumns) {
                                val rows = dayBookings.chunked(2)
                                items(rows, key = { it.joinToString("-") { b -> b.id } }) { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
                                    ) {
                                        pair.forEach { booking ->
                                            CompactBookingRowCard(
                                                booking = booking,
                                                onClick = { detailTarget = booking },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            } else {
                                items(dayBookings, key = { it.id }) { booking ->
                                    if (booking.status == BookingStatus.WAITING) {
                                        // #20 Swipe to cancel with confirm dialog
                                        @Suppress("DEPRECATION")
                                        val dismissState = rememberSwipeToDismissBoxState(
                                            confirmValueChange = { value ->
                                                if (value == SwipeToDismissBoxValue.EndToStart) {
                                                    swipeCancelTarget = booking
                                                }
                                                false // keep card until confirmed
                                            },
                                        )
                                        SwipeToDismissBox(
                                            state = dismissState,
                                            enableDismissFromStartToEnd = false,
                                            backgroundContent = {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .clip(RoundedCornerShape(18.dp))
                                                        .background(semantic.declinedBg)
                                                        .padding(horizontal = ForpetSpacing.lg),
                                                    contentAlignment = Alignment.CenterEnd,
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.xs),
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.Cancel,
                                                            contentDescription = "Cancel",
                                                            tint = semantic.danger,
                                                        )
                                                        Text(
                                                            text = "Cancel",
                                                            style = MaterialTheme.typography.labelLarge,
                                                            color = semantic.danger,
                                                        )
                                                    }
                                                }
                                            },
                                        ) {
                                            CompactBookingRowCard(
                                                booking = booking,
                                                onClick = { detailTarget = booking },
                                            )
                                        }
                                    } else {
                                        CompactBookingRowCard(
                                            booking = booking,
                                            onClick = { detailTarget = booking },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // #20 Swipe-to-cancel confirmation with optional reason
    swipeCancelTarget?.let { target ->
        CancelBookingDialog(
            title = "Cancel request?",
            description = "Cancel your waiting request at ${target.providerSnapshot.businessName}?",
            confirmLabel = "Cancel request",
            onConfirm = { reason ->
                val id = target.id
                swipeCancelTarget = null
                if (vm != null) {
                    vm.cancelBooking(id, reason, expectedStatus = target.status.id)
                } else {
                    onCancelBooking(id)
                }
            },
            onDismiss = { swipeCancelTarget = null },
        )
    }

    // #21 Booking Detail Sheet with step trail: Requested → Confirmed → Completed
    detailTarget?.let { current ->
        val latest = state.ownerBookings.firstOrNull { it.id == current.id } ?: current
        ModalBottomSheet(
            onDismissRequest = { detailTarget = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ForpetSpacing.lg)
                    .padding(bottom = ForpetSpacing.xl),
                verticalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
            ) {
                Text(
                    text = "Booking details",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                BookingStepTrail(
                    status = latest.status,
                    cancelledBy = latest.cancelledBy,
                    cancelReason = latest.cancelReason ?: latest.declineReason,
                    isProviderView = false,
                )
                BookingCard(
                    booking = latest,
                    isProviderView = false,
                    onCancel = {
                        detailTarget = null
                        onCancelBooking(latest.id)
                    },
                    onCancelWithReason = { reason ->
                        detailTarget = null
                        if (vm != null) {
                            vm.cancelBooking(latest.id, reason, expectedStatus = latest.status.id)
                        } else {
                            onCancelBooking(latest.id)
                        }
                    },
                    onRevokePhone = vm?.let { viewModel ->
                        { viewModel.revokeBookingPhone(latest.id) }
                    },
                    onFindSimilar = {
                        detailTarget = null
                        onFindSimilar(latest.providerSnapshot.serviceType)
                    },
                    onRebook = {
                        detailTarget = null
                        if (!latest.providerDeleted) onRebook(latest.providerUid)
                    },
                    onRate = {
                        detailTarget = null
                        reviewTarget = latest
                    },
                    onChat = {
                        detailTarget = null
                        onOpenChat(latest.id)
                        chatTarget = latest
                    },
                )
            }
        }
    }

    chatTarget?.let { target ->
        BookingChatSheet(
            title = target.providerSnapshot.businessName,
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

    reviewTarget?.let { target ->
        var rating by remember(target.id) { mutableIntStateOf(5) }
        var comment by remember(target.id) { mutableStateOf("") }

        ModalBottomSheet(
            onDismissRequest = { reviewTarget = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ForpetSpacing.lg)
                    .padding(bottom = ForpetSpacing.xl),
                verticalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
            ) {
                Text(
                    text = "Rate ${target.providerSnapshot.businessName}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    (1..5).forEach { star ->
                        IconButton(onClick = { rating = star }) {
                            Icon(
                                imageVector = Icons.Outlined.Star,
                                contentDescription = "$star stars",
                                tint = if (star <= rating) ForpetColors.AccentAmber else semantic.border,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = comment,
                    onValueChange = { if (it.length <= 400) comment = it },
                    label = { Text("Share your experience (optional)") },
                    minLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = semantic.input,
                        focusedContainerColor = semantic.input,
                        unfocusedBorderColor = semantic.border,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                ForpetPrimaryButton(
                    text = "Submit review",
                    enabled = !state.isBusy,
                    loading = state.isBusy,
                    loadingText = "Submitting…",
                    onClick = {
                        onSubmitReview(target.id, rating, comment) {
                            reviewTarget = null
                        }
                    },
                )
            }
        }
    }
}

// #19 Compact booking card: avatar, title + time, and status pill in one row
@Composable
private fun CompactBookingRowCard(
    booking: Booking,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val timeRange = Formatters.formatTimeRange(
        startAtMillis = booking.providerSnapshot.slotStartAtMillis,
        fallbackLabel = booking.providerSnapshot.slotTimeLabel,
        durationMinutes = booking.serviceSnapshot.durationMinutes,
    )
    ForpetCard(
        onClick = onClick,
        modifier = modifier,
        contentPadding = PaddingValues(ForpetSpacing.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
        ) {
            ForpetAvatar(
                icon = booking.providerSnapshot.serviceType.icon,
                tintIndex = booking.providerSnapshot.serviceType.tintIndex,
                size = 44.dp,
                iconSize = 22.dp,
                cornerRadius = 14.dp,
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ForpetSpacing.xs)) {
                Text(
                    text = booking.providerSnapshot.businessName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${booking.serviceSnapshot.name} · $timeRange",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${booking.petSnapshot.name} · ${Formatters.formatInr(booking.serviceSnapshot.priceInr)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                )
            }
            BookingStatusPill(status = booking.status)
        }
    }
}

// #21 Visual step trail: Requested → Confirmed → Completed
@Composable
fun BookingStepTrail(
    status: BookingStatus,
    cancelledBy: String? = null,
    cancelReason: String? = null,
    isProviderView: Boolean = false,
) {
    val semantic = LocalForpetColors.current
    if (status == BookingStatus.DECLINED || status == BookingStatus.CANCELLED) {
        val text = if (status == BookingStatus.CANCELLED) {
            val actor = cancellationActorLabel(cancelledBy, isProviderView)
            if (!cancelReason.isNullOrBlank()) "$actor · $cancelReason" else actor
        } else {
            "Step 1: Requested → Declined by provider."
        }
        NoticeBanner(
            text = text,
            icon = Icons.Outlined.Cancel,
        )
        return
    }

    val stage = when (status) {
        BookingStatus.WAITING -> 1
        BookingStatus.CONFIRMED -> 2
        BookingStatus.COMPLETED -> 3
    }
    val steps = listOf("Requested", "Confirmed", "Completed")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = ForpetSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        steps.forEachIndexed { idx, label ->
            val stepNum = idx + 1
            val reached = stepNum <= stage
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(ForpetSpacing.xs),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (reached) MaterialTheme.colorScheme.primary else semantic.input),
                    contentAlignment = Alignment.Center,
                ) {
                    if (reached) {
                        Icon(Icons.Outlined.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                    } else {
                        Text(
                            text = stepNum.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (reached) FontWeight.Bold else FontWeight.Normal,
                    ),
                    color = if (reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (idx < steps.lastIndex) {
                Box(
                    modifier = Modifier
                        .width(24.dp)
                        .padding(bottom = 20.dp)
                        .height(2.dp)
                        .background(if (stepNum < stage) MaterialTheme.colorScheme.primary else semantic.border),
                )
            }
        }
    }
}

@Composable
fun BookingCard(
    booking: Booking,
    isProviderView: Boolean,
    activePhone: String? = null,
    onRevealPhone: (() -> Unit)? = null,
    onRevokePhone: (() -> Unit)? = null,
    onCancel: (() -> Unit)? = null,
    onCancelWithReason: ((String?) -> Unit)? = null,
    onConfirm: (() -> Unit)? = null,
    onDecline: (() -> Unit)? = null,
    onComplete: (() -> Unit)? = null,
    onFindSimilar: (() -> Unit)? = null,
    onRebook: (() -> Unit)? = null,
    onRate: (() -> Unit)? = null,
    onChat: (() -> Unit)? = null,
    onWriteReport: (() -> Unit)? = null,
    onCustomerNote: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val semantic = LocalForpetColors.current
    var pendingDialog by remember { mutableStateOf<String?>(null) }

    ForpetCard(contentPadding = PaddingValues(ForpetSpacing.lg)) {
        Column(verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
            ) {
                ForpetAvatar(
                    icon = booking.providerSnapshot.serviceType.icon,
                    tintIndex = booking.providerSnapshot.serviceType.tintIndex,
                    size = 42.dp,
                    iconSize = 20.dp,
                    cornerRadius = 14.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isProviderView) booking.petSnapshot.name else booking.providerSnapshot.businessName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (isProviderView) {
                        Text(
                            text = if (booking.ownerName.isNotBlank()) "From ${booking.ownerName}" else "Booking request",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.xs),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = booking.providerSnapshot.area,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                BookingStatusPill(status = booking.status)
            }

            HorizontalDivider(color = semantic.border)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
            ) {
                Icon(Icons.Outlined.Schedule, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(17.dp))
                Text(
                    text = "${booking.serviceSnapshot.name} · ${Formatters.formatDuration(booking.serviceSnapshot.durationMinutes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = Formatters.formatInr(booking.serviceSnapshot.priceInr),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
            ) {
                Icon(Icons.Outlined.Pets, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(top = 1.dp).size(17.dp))
                Column {
                    Text(
                        text = listOf(booking.petSnapshot.name, booking.petSnapshot.type, booking.petSnapshot.breed)
                            .filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (isProviderView && (booking.petSnapshot.age.isNotBlank() || booking.petSnapshot.notes.isNotBlank())) {
                        Text(
                            text = listOf(booking.petSnapshot.age, booking.petSnapshot.notes)
                                .filter { it.isNotBlank() }.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
            ) {
                Icon(Icons.Outlined.CalendarMonth, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(17.dp))
                Text(
                    text = "${Formatters.formatDateHeader(booking.providerSnapshot.slotDateKey)} · ${
                        Formatters.formatTimeRange(
                            booking.providerSnapshot.slotStartAtMillis,
                            booking.providerSnapshot.slotTimeLabel,
                            booking.serviceSnapshot.durationMinutes,
                        )
                    }",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (booking.petSnapshot.behaviorTags.isNotEmpty() || booking.petSnapshot.allergies.isNotBlank() || booking.petSnapshot.weightKg.isNotBlank()) {
                val extra = buildList {
                    if (booking.petSnapshot.weightKg.isNotBlank()) add("${booking.petSnapshot.weightKg} kg")
                    if (booking.petSnapshot.behaviorTags.isNotEmpty()) add(booking.petSnapshot.behaviorTags.joinToString(", "))
                    if (booking.petSnapshot.allergies.isNotBlank()) add("Allergies: ${booking.petSnapshot.allergies}")
                }.joinToString(" · ")
                Text(text = extra, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            }

            if (booking.ownerNote.isNotBlank()) {
                Text(text = "Note: ${booking.ownerNote}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            }

            booking.serviceReport?.let { rep ->
                val summary = buildList {
                    if (rep.mood.isNotBlank()) add("Mood: ${rep.mood}")
                    if (rep.food.isNotBlank()) add("Food: ${rep.food}")
                    if (rep.medicine.isNotBlank()) add("Medicine: ${rep.medicine}")
                    if (rep.notes.isNotBlank()) add(rep.notes)
                }.joinToString(" · ")
                if (summary.isNotBlank()) {
                    Surface(color = semantic.soft, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Pet diary: $summary",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(ForpetSpacing.md),
                        )
                    }
                }
            }

            val chatClosedByDeletion = booking.ownerDeleted || booking.providerDeleted
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.xs)) {
                if (onChat != null && !chatClosedByDeletion && booking.status in listOf(BookingStatus.WAITING, BookingStatus.CONFIRMED, BookingStatus.COMPLETED)) {
                    TextButton(onClick = onChat) {
                        Icon(Icons.Outlined.ChatBubbleOutline, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(ForpetSpacing.xs))
                        Text("Chat", style = MaterialTheme.typography.labelMedium)
                    }
                } else if (chatClosedByDeletion && booking.status in listOf(BookingStatus.WAITING, BookingStatus.CONFIRMED, BookingStatus.COMPLETED)) {
                    Text(
                        text = "Chat closed (account deleted)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                }
                if (!isProviderView && booking.status == BookingStatus.CONFIRMED && booking.providerSnapshot.slotStartAtMillis > 0L) {
                    TextButton(
                        onClick = {
                            val start = booking.providerSnapshot.slotStartAtMillis
                            val durationMin = booking.serviceSnapshot.durationMinutes.takeIf { it > 0 } ?: 30
                            val end = start + (durationMin * 60_000L)
                            val intent = Intent(Intent.ACTION_INSERT).apply {
                                data = CalendarContract.Events.CONTENT_URI
                                putExtra(CalendarContract.Events.TITLE, "forpet: ${booking.serviceSnapshot.name}")
                                putExtra(CalendarContract.Events.EVENT_LOCATION, "${booking.providerSnapshot.businessName}, ${booking.providerSnapshot.area}")
                                putExtra(CalendarContract.Events.DESCRIPTION, "Pet: ${booking.petSnapshot.name} · Price: ${Formatters.formatInr(booking.serviceSnapshot.priceInr)}")
                                putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
                                putExtra(CalendarContract.EXTRA_EVENT_END_TIME, end)
                            }
                            runCatching { context.startActivity(intent) }.onFailure {
                                val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("Booking", Formatters.buildReceiptText(booking)))
                                android.widget.Toast.makeText(context, "No calendar app found. Booking summary copied.", android.widget.Toast.LENGTH_LONG).show()
                            }
                        },
                    ) {
                        Icon(Icons.Outlined.Event, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(ForpetSpacing.xs))
                        Text("Calendar", style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (booking.status in listOf(BookingStatus.CONFIRMED, BookingStatus.COMPLETED)) {
                    TextButton(
                        onClick = {
                            val text = Formatters.buildReceiptText(booking)
                            context.startActivity(
                                Intent.createChooser(
                                    Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, text)
                                    },
                                    "Share receipt",
                                ),
                            )
                        },
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ReceiptLong, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(ForpetSpacing.xs))
                        Text("Receipt", style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (isProviderView && onCustomerNote != null && !booking.ownerDeleted) {
                    TextButton(onClick = onCustomerNote) {
                        Icon(Icons.Outlined.EditNote, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(ForpetSpacing.xs))
                        Text("My note", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            if (isProviderView) {
                when (booking.status) {
                    BookingStatus.WAITING -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.xs)) {
                            Icon(Icons.Outlined.Lock, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(15.dp))
                            Text("Phone revealed after you confirm", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm)) {
                            ForpetSecondaryButton(text = "Decline", onClick = { pendingDialog = "decline" }, modifier = Modifier.weight(1f))
                            ForpetPrimaryButton(text = "Confirm", onClick = { pendingDialog = "confirm" }, modifier = Modifier.weight(1f))
                        }
                    }

                    BookingStatus.CONFIRMED -> {
                        var nowTick by remember(booking.id, booking.providerSnapshot.slotStartAtMillis, booking.ownerPhoneExpiresAtMillis) {
                            mutableStateOf(System.currentTimeMillis())
                        }
                        val nextBoundaryMs = listOfNotNull(
                            booking.providerSnapshot.slotStartAtMillis,
                            booking.ownerPhoneExpiresAtMillis,
                        ).filter { it > nowTick }.minOrNull()
                        LaunchedEffect(nextBoundaryMs) {
                            val target = nextBoundaryMs ?: return@LaunchedEffect
                            val delayMs = (target - System.currentTimeMillis()).coerceAtLeast(50L).coerceAtMost(24L * 60L * 60L * 1000L)
                            kotlinx.coroutines.delay(delayMs + 50L)
                            nowTick = System.currentTimeMillis()
                        }
                        val phoneVisible = Formatters.isBookingPhoneVisible(booking, nowTick)
                        val displayPhone = activePhone?.takeIf { it.isNotBlank() }
                            ?: booking.ownerPhone?.takeIf { it.isNotBlank() }
                        if (phoneVisible) {
                            if (displayPhone != null) {
                                Surface(
                                    color = semantic.soft,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            context.startActivity(
                                                Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(displayPhone)}")),
                                            )
                                        },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = ForpetSpacing.md, vertical = ForpetSpacing.sm),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
                                    ) {
                                        Icon(Icons.Outlined.Phone, "Call owner", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(displayPhone, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                            Text(
                                                text = "Visible until ${formatExpiryLabel(booking.ownerPhoneExpiresAtMillis)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            } else {
                                Surface(
                                    color = semantic.soft,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, semantic.border),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onRevealPhone?.invoke() },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = ForpetSpacing.md, vertical = ForpetSpacing.sm),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
                                    ) {
                                        Icon(Icons.Outlined.Phone, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = "Tap to reveal owner phone",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.xs),
                            ) {
                                Icon(Icons.Outlined.Lock, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(15.dp))
                                Text(
                                    text = "Hidden or expired",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        val visitStarted = booking.providerSnapshot.slotStartAtMillis <= 0L ||
                            booking.providerSnapshot.slotStartAtMillis <= nowTick
                        if (onWriteReport != null) {
                            ForpetSecondaryButton(
                                text = if (booking.serviceReport != null) "Update pet diary" else "Write pet diary",
                                icon = Icons.Outlined.EditNote,
                                enabled = visitStarted,
                                onClick = onWriteReport,
                            )
                        }
                        ForpetPrimaryButton(
                            text = "Mark completed",
                            enabled = visitStarted,
                            onClick = { onComplete?.invoke() },
                        )
                        if (!visitStarted) {
                            Text(
                                text = "Available after the scheduled visit start time.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (onCancelWithReason != null || onCancel != null) {
                            ForpetDangerButton(
                                text = "Cancel booking",
                                icon = Icons.Outlined.Cancel,
                                onClick = { pendingDialog = "cancel_confirmed" },
                            )
                        }
                    }

                    BookingStatus.COMPLETED -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.xs)) {
                            Icon(Icons.Outlined.Lock, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(15.dp))
                            Text(
                                text = "Owner phone hidden after visit",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (onWriteReport != null) {
                            ForpetSecondaryButton(
                                text = if (booking.serviceReport != null) "Update pet diary" else "Write pet diary",
                                icon = Icons.Outlined.EditNote,
                                onClick = onWriteReport,
                            )
                        }
                    }

                    BookingStatus.CANCELLED -> {
                        Text(
                            text = cancellationActorLabel(booking.cancelledBy, isProviderView = true),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val reason = booking.cancelReason?.takeIf { it.isNotBlank() }
                            ?: booking.declineReason?.takeIf { it.isNotBlank() }
                        if (reason != null) {
                            Text(reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    BookingStatus.DECLINED -> {
                        booking.declineReason?.let { reason ->
                            Text(reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else {
                when (booking.status) {
                    BookingStatus.WAITING -> {
                        ForpetSecondaryButton(text = "Cancel request", onClick = { pendingDialog = "cancel_waiting" })
                    }

                    BookingStatus.CONFIRMED -> {
                        var nowTick by remember(booking.id, booking.providerSnapshot.slotStartAtMillis, booking.ownerPhoneExpiresAtMillis) {
                            mutableStateOf(System.currentTimeMillis())
                        }
                        val nextBoundaryMs = listOfNotNull(
                            booking.providerSnapshot.slotStartAtMillis,
                            booking.ownerPhoneExpiresAtMillis,
                        ).filter { it > nowTick }.minOrNull()
                        LaunchedEffect(nextBoundaryMs) {
                            val target = nextBoundaryMs ?: return@LaunchedEffect
                            val delayMs = (target - System.currentTimeMillis()).coerceAtLeast(50L).coerceAtMost(24L * 60L * 60L * 1000L)
                            kotlinx.coroutines.delay(delayMs + 50L)
                            nowTick = System.currentTimeMillis()
                        }
                        val phoneVisible = Formatters.isBookingPhoneVisible(booking, nowTick)
                        Surface(
                            color = semantic.soft,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = ForpetSpacing.md, vertical = ForpetSpacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
                            ) {
                                Icon(
                                    imageVector = if (phoneVisible) Icons.Outlined.Phone else Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = if (phoneVisible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (phoneVisible) {
                                            "Your phone is shared until ${formatExpiryLabel(booking.ownerPhoneExpiresAtMillis)}"
                                        } else {
                                            "Phone hidden"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (phoneVisible && !booking.ownerPhoneHidden && onRevokePhone != null) {
                                    TextButton(onClick = { pendingDialog = "revoke_phone" }) {
                                        Icon(Icons.Outlined.VisibilityOff, null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.size(4.dp))
                                        Text("Hide phone", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                        if (onCancelWithReason != null || onCancel != null) {
                            ForpetDangerButton(
                                text = "Cancel booking",
                                icon = Icons.Outlined.Cancel,
                                onClick = { pendingDialog = "cancel_confirmed" },
                            )
                        }
                    }

                    BookingStatus.COMPLETED -> {
                        if (booking.reviewSubmitted) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.xs)) {
                                Icon(Icons.Outlined.Star, null, tint = ForpetColors.AccentAmber, modifier = Modifier.size(16.dp))
                                Text("Your rating: ${booking.reviewRating ?: 5} / 5", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm)) {
                            if (!booking.reviewSubmitted && !booking.providerDeleted && onRate != null) {
                                ForpetPrimaryButton(text = "Rate provider", icon = Icons.Outlined.Star, onClick = onRate, modifier = Modifier.weight(1f))
                            }
                            if (!booking.providerDeleted && onRebook != null) {
                                ForpetSecondaryButton(text = "Rebook", icon = Icons.Outlined.Refresh, onClick = onRebook, modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    BookingStatus.CANCELLED -> {
                        Text(
                            text = cancellationActorLabel(booking.cancelledBy, isProviderView = false),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val reason = booking.cancelReason?.takeIf { it.isNotBlank() }
                            ?: booking.declineReason?.takeIf { it.isNotBlank() }
                        if (reason != null) {
                            Text(reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (!booking.providerDeleted && onRebook != null) {
                            ForpetSecondaryButton(text = "Rebook", icon = Icons.Outlined.Refresh, onClick = onRebook)
                        }
                    }

                    BookingStatus.DECLINED -> {
                        Text(booking.declineReason ?: "The provider declined this request.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm)) {
                            if (onFindSimilar != null) {
                                TextButton(onClick = onFindSimilar, modifier = Modifier.weight(1f)) {
                                    Text("Find similar", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                            if (!booking.providerDeleted && onRebook != null) {
                                ForpetSecondaryButton(text = "Rebook", icon = Icons.Outlined.Refresh, onClick = onRebook, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }

    when (pendingDialog) {
        "cancel_waiting" -> CancelBookingDialog(
            title = "Cancel request?",
            description = "Cancel your waiting request? This action cannot be undone.",
            confirmLabel = "Cancel request",
            onConfirm = { reason ->
                pendingDialog = null
                onCancelWithReason?.invoke(reason) ?: onCancel?.invoke()
            },
            onDismiss = { pendingDialog = null },
        )
        "cancel_confirmed" -> CancelBookingDialog(
            title = "Cancel confirmed booking?",
            description = if (isProviderView) {
                "The pet owner will be notified and the time slot(s) will be reopened for others."
            } else {
                "This will cancel your confirmed booking and notify the provider."
            },
            confirmLabel = "Cancel booking",
            policyNote = booking.providerSnapshot.cancellationPolicy.takeIf { !isProviderView && it.isNotBlank() },
            onConfirm = { reason ->
                pendingDialog = null
                onCancelWithReason?.invoke(reason) ?: onCancel?.invoke()
            },
            onDismiss = { pendingDialog = null },
        )
        "revoke_phone" -> ConfirmDialog(
            title = "Hide your phone number?",
            description = "The provider will no longer see your phone number for this booking. You can still message them in chat.",
            confirmLabel = "Hide phone",
            isDestructive = false,
            onConfirm = {
                pendingDialog = null
                onRevokePhone?.invoke()
            },
            onDismiss = { pendingDialog = null },
        )
        "decline" -> ConfirmDialog(
            title = "Decline request?",
            description = "The pet owner will be notified that this request was declined.",
            confirmLabel = "Decline",
            isDestructive = true,
            onConfirm = { pendingDialog = null; onDecline?.invoke() },
            onDismiss = { pendingDialog = null },
        )
        "confirm" -> ConfirmDialog(
            title = "Confirm this booking?",
            description = "Confirming locks this time slot, reveals the pet owner's phone number for 24h after the visit, and automatically declines any competing requests for overlapping times.",
            confirmLabel = "Confirm",
            onConfirm = { pendingDialog = null; onConfirm?.invoke() },
            onDismiss = { pendingDialog = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookingChatSheet(
    title: String,
    messages: List<ChatMessage>,
    myUid: String,
    chatError: String? = null,
    onRetryChat: (() -> Unit)? = null,
    onSend: (String) -> Unit,
    onSendWithResult: ((text: String, onResult: (Boolean) -> Unit) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val semantic = LocalForpetColors.current
    val listState = rememberLazyListState()
    var draft by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }

    val seen = remember { messages.mapTo(mutableSetOf()) { it.id } }
    LaunchedEffect(messages.lastOrNull()?.id) {
        if (messages.isNotEmpty()) {
            val layoutInfo = listState.layoutInfo
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val nearBottom = layoutInfo.totalItemsCount <= 1 || lastVisible >= layoutInfo.totalItemsCount - 3
            if (nearBottom) {
                listState.animateScrollToItem(messages.lastIndex)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ForpetSpacing.lg)
                .padding(bottom = ForpetSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
        ) {
            Text(text = "Chat · $title", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
            Text(
                text = "Messages stay private between you and the other booking participant.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (chatError != null) {
                SyncErrorBanner(
                    message = chatError,
                    onRetry = { onRetryChat?.invoke() },
                )
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 300.dp),
                verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
            ) {
                if (messages.isEmpty() && chatError == null) {
                    item {
                        Text(
                            text = "No messages yet. Say hello or ask a quick question!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = ForpetSpacing.lg),
                        )
                    }
                } else {
                    items(messages, key = { it.id }) { msg ->
                        val mine = msg.senderUid == myUid
                        val arriving = remember(msg.id) { msg.id !in seen && msg.id == messages.lastOrNull()?.id }
                        androidx.compose.runtime.SideEffect { seen.add(msg.id) }
                        Box(
                            modifier = Modifier.fillMaxWidth().newMessage(arriving),
                            contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart,
                        ) {
                            Surface(
                                color = if (mine) MaterialTheme.colorScheme.primary else semantic.input,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.widthIn(max = 260.dp),
                            ) {
                                Column(modifier = Modifier.padding(horizontal = ForpetSpacing.md, vertical = ForpetSpacing.sm)) {
                                    if (!mine) {
                                        Text(msg.senderName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                    }
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 500) draft = it },
                    placeholder = { Text("Write a message...") },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = semantic.input,
                        focusedContainerColor = semantic.input,
                        unfocusedBorderColor = semantic.border,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    enabled = !isSending && draft.isNotBlank(),
                    onClick = {
                        val toSend = draft
                        if (toSend.isNotBlank() && !isSending) {
                            if (onSendWithResult != null) {
                                isSending = true
                                onSendWithResult(toSend) { ok ->
                                    isSending = false
                                    if (ok && draft == toSend) {
                                        draft = ""
                                    }
                                }
                            } else {
                                onSend(toSend)
                                draft = ""
                            }
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            if (!isSending && draft.isNotBlank()) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                        ),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Send, "Send", tint = MaterialTheme.colorScheme.onPrimary)
                }
            }
        }
    }
}
