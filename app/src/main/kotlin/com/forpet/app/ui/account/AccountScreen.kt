package com.forpet.app.ui.account

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.forpet.app.core.format.Formatters
import com.forpet.app.core.notifications.ForpetNotificationHelper
import com.forpet.app.core.notifications.NotificationPreferences
import com.forpet.app.data.model.TextSizePreference
import com.forpet.app.data.model.ThemePreference
import com.forpet.app.ui.ForpetAppState
import com.forpet.app.ui.ForpetViewModel
import com.forpet.app.ui.components.ConfirmDialog
import com.forpet.app.ui.components.ForpetCard
import com.forpet.app.ui.components.ForpetDangerButton
import com.forpet.app.ui.components.ForpetPrimaryButton
import com.forpet.app.ui.components.ForpetSecondaryButton
import com.forpet.app.ui.components.ForpetTopBar
import com.forpet.app.ui.components.SegmentedPillToggle
import com.forpet.app.ui.components.StatusPill
import com.forpet.app.ui.components.SyncErrorBanner
import com.forpet.app.ui.theme.ForpetSpacing
import com.forpet.app.ui.theme.LocalForpetColors

@Composable
fun AccountScreen(
    state: ForpetAppState,
    onSignIn: () -> Unit,
    onEditProfile: () -> Unit,
    onManagePets: () -> Unit,
    onManageListing: () -> Unit,
    onOpenSaved: () -> Unit,
    onOpenCommunity: () -> Unit = {},
    onOpenAdminReview: () -> Unit = {},
    onResendVerification: () -> Unit = {},
    onCheckVerification: () -> Unit = {},
    onOpenPrivacy: () -> Unit,
    onOpenBrand: () -> Unit,
    onThemeChange: (ThemePreference) -> Unit,
    onTextSizeChange: (TextSizePreference) -> Unit = {},
    onNotificationPrefsChange: (NotificationPreferences) -> Unit = {},
    onSendTestNotification: () -> Unit = {},
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val vmOwner = LocalViewModelStoreOwner.current
    val vm: ForpetViewModel? = vmOwner?.let { viewModel(viewModelStoreOwner = it) }
    val semantic = LocalForpetColors.current
    var deleteStep by remember { mutableStateOf(0) } // 0 = closed, 1 = first confirm, 2 = final confirm
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var hasNotifPermission by remember { mutableStateOf(ForpetNotificationHelper.hasPermission(context)) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotifPermission = ForpetNotificationHelper.hasPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotifPermission = granted
        if (granted) {
            onNotificationPrefsChange(state.notificationPreferences.copy(enabled = true))
            onSendTestNotification()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ForpetTopBar(
            title = "Account",
            action = {
                IconButton(onClick = onOpenSaved) {
                    Icon(
                        imageVector = Icons.Outlined.FavoriteBorder,
                        contentDescription = "Saved providers",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            },
        )

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 680.dp

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(ForpetSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
            ) {
                state.profileSyncError?.let { err ->
                    item(key = "profile-sync-error") {
                        SyncErrorBanner(
                            message = err,
                            onRetry = { vm?.retryUserListeners() },
                        )
                    }
                }
                item {
                if (state.isSignedIn) {
                        val name = state.profile?.name?.ifBlank { "Pet Owner" } ?: "Pet Owner"
                        val email = state.profile?.email?.ifBlank { state.authUser?.email.orEmpty() }
                            ?: state.authUser?.email.orEmpty()
                        val phone = state.profile?.phone?.ifBlank { "No phone number added" }
                            ?: "No phone number added"
                        val (tintBg, tintFg) = semantic.categoryTints[1]

                        // #23 Profile header: circular avatar, name, phone, and Edit button at top
                        ForpetCard(contentPadding = PaddingValues(ForpetSpacing.lg)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(tintBg),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = Formatters.initials(name),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = tintFg,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ForpetSpacing.xs)) {
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = phone,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (email.isNotBlank()) {
                                        Text(
                                            text = email,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.xs),
                                    ) {
                                        Icon(Icons.Outlined.Star, null, tint = semantic.waitingFg, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = "${state.profile?.loyaltyPoints ?: 0} loyalty pts",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                IconButton(onClick = onEditProfile) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = "Edit profile",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    } else {
                        ForpetCard(contentPadding = PaddingValues(ForpetSpacing.lg)) {
                            Column(verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm)) {
                                Text(
                                    text = "Sign in to forpet",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Manage your pets, book services, or list your own pet care business.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                ForpetPrimaryButton(text = "Sign in or create account", onClick = onSignIn)
                            }
                        }
                    }
                }

                if (state.isSignedIn && !state.isEmailVerified) {
                    item {
                        ForpetCard(contentPadding = PaddingValues(ForpetSpacing.lg)) {
                            Column(verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm)) {
                                Text(
                                    text = "Verify your email",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = semantic.waitingFg,
                                )
                                Text(
                                    text = "Open the verification link sent to ${state.authUser?.email.orEmpty()} before booking services.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
                                ) {
                                    ForpetSecondaryButton(
                                        text = "Resend link",
                                        enabled = !state.isBusy,
                                        onClick = onResendVerification,
                                        modifier = Modifier.weight(1f),
                                    )
                                    ForpetPrimaryButton(
                                        text = "I've verified",
                                        enabled = !state.isBusy,
                                        onClick = onCheckVerification,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }

                if (isWide) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.lg),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm)) {
                                Text("Appearance", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                                SegmentedPillToggle(
                                    items = ThemePreference.entries.map { it.label },
                                    selectedIndex = state.themePreference.ordinal,
                                    onSelect = { onThemeChange(ThemePreference.entries[it]) },
                                )
                                Text("Text size", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
                                SegmentedPillToggle(
                                    items = TextSizePreference.entries.map { it.label },
                                    selectedIndex = state.textSizePreference.ordinal,
                                    onSelect = { onTextSizeChange(TextSizePreference.entries[it]) },
                                )
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                AccountLinksCard(state, onManagePets, onManageListing, onOpenAdminReview, onOpenCommunity, onOpenPrivacy, onOpenBrand)
                            }
                        }
                    }
                } else {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm)) {
                            Text("Appearance", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                            SegmentedPillToggle(
                                items = ThemePreference.entries.map { it.label },
                                selectedIndex = state.themePreference.ordinal,
                                onSelect = { onThemeChange(ThemePreference.entries[it]) },
                            )
                            Text("Text size", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
                            SegmentedPillToggle(
                                items = TextSizePreference.entries.map { it.label },
                                selectedIndex = state.textSizePreference.ordinal,
                                onSelect = { onTextSizeChange(TextSizePreference.entries[it]) },
                            )
                        }
                    }
                    item {
                        AccountLinksCard(state, onManagePets, onManageListing, onOpenAdminReview, onOpenCommunity, onOpenPrivacy, onOpenBrand)
                    }
                }

                item {
                    NotificationsCard(
                        prefs = state.notificationPreferences,
                        hasPermission = hasNotifPermission,
                        onToggleMaster = { enable ->
                            if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !ForpetNotificationHelper.hasPermission(context)) {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onNotificationPrefsChange(state.notificationPreferences.copy(enabled = enable))
                            }
                        },
                        onUpdate = onNotificationPrefsChange,
                        onSendTest = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !ForpetNotificationHelper.hasPermission(context)) {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onSendTestNotification()
                            }
                        },
                    )
                }

                if (state.isSignedIn) {
                    item {
                        ForpetSecondaryButton(
                            text = "Sign out",
                            icon = Icons.AutoMirrored.Outlined.Logout,
                            onClick = { showSignOutConfirm = true },
                        )
                        Spacer(modifier = Modifier.height(ForpetSpacing.xs))
                        ForpetDangerButton(
                            text = "Delete my account",
                            icon = Icons.Outlined.Delete,
                            enabled = !state.isBusy,
                            onClick = { deleteStep = 1 },
                        )
                    }
                }
            }
        }
    }

    if (showSignOutConfirm) {
        ConfirmDialog(
            title = "Sign out?",
            description = "You'll stop receiving booking alerts on this device until you sign back in.",
            confirmLabel = "Sign out",
            isDestructive = false,
            onConfirm = {
                showSignOutConfirm = false
                onSignOut()
            },
            onDismiss = { showSignOutConfirm = false },
        )
    }

    // Two-step account deletion confirmation
    when (deleteStep) {
        1 -> ConfirmDialog(
            title = "Delete my account?",
            description = "Your profile, pets, saved providers, and listing will be removed. Waiting bookings will be cancelled or declined, and past booking history will be anonymized.",
            confirmLabel = "Continue",
            isDestructive = true,
            onConfirm = { deleteStep = 2 },
            onDismiss = { deleteStep = 0 },
        )

        2 -> ConfirmDialog(
            title = "Permanently delete account?",
            description = "This action cannot be undone. Are you completely sure you want to delete your forpet account?",
            confirmLabel = "Delete permanently",
            isDestructive = true,
            onConfirm = {
                deleteStep = 0
                onDeleteAccount()
            },
            onDismiss = { deleteStep = 0 },
        )
    }
}

@Composable
private fun NotificationsCard(
    prefs: NotificationPreferences,
    hasPermission: Boolean,
    onToggleMaster: (Boolean) -> Unit,
    onUpdate: (NotificationPreferences) -> Unit,
    onSendTest: () -> Unit,
) {
    val semantic = LocalForpetColors.current
    ForpetCard(contentPadding = PaddingValues(ForpetSpacing.lg)) {
        Column(verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
            ) {
                Icon(
                    imageVector = Icons.Outlined.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Notifications",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (hasPermission && prefs.enabled) "Allowed on this device"
                        else if (!hasPermission) "Tap switch to allow permission"
                        else "Muted in app",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = prefs.enabled && hasPermission,
                    onCheckedChange = onToggleMaster,
                )
            }
            if (prefs.enabled) {
                HorizontalDivider(color = semantic.border)
                NotifToggleRow("Booking updates", prefs.bookingUpdates) {
                    onUpdate(prefs.copy(bookingUpdates = it))
                }
                NotifToggleRow("Chat messages", prefs.chatMessages) {
                    onUpdate(prefs.copy(chatMessages = it))
                }
                NotifToggleRow("Visit & vaccine reminders", prefs.reminders) {
                    onUpdate(prefs.copy(reminders = it))
                }
            }
            ForpetSecondaryButton(
                text = "Send test notification",
                icon = Icons.Outlined.NotificationsActive,
                onClick = onSendTest,
            )
        }
    }
}

@Composable
private fun NotifToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun AccountLinksCard(
    state: ForpetAppState,
    onManagePets: () -> Unit,
    onManageListing: () -> Unit,
    onOpenAdminReview: () -> Unit,
    onOpenCommunity: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenBrand: () -> Unit,
) {
    val semantic = LocalForpetColors.current
    ForpetCard(contentPadding = PaddingValues(horizontal = ForpetSpacing.lg, vertical = ForpetSpacing.sm)) {
        Column {
            if (state.isAdminOrStaff) {
                val pendingApprovals = state.adminProviders.count {
                    it.approvalStatus == com.forpet.app.data.model.ProviderApprovalStatus.PENDING
                }
                AccountRow(
                    title = "Admin · Provider approvals",
                    icon = Icons.Outlined.VerifiedUser,
                    badgeCount = pendingApprovals.takeIf { it > 0 },
                    badgeIsAlert = true,
                    onClick = onOpenAdminReview,
                )
                HorizontalDivider(color = semantic.border)
            }
            if (state.isSignedIn) {
                AccountRow(
                    title = "My pets",
                    icon = Icons.Outlined.Pets,
                    badgeCount = state.pets.size,
                    onClick = onManagePets,
                )
                HorizontalDivider(color = semantic.border)
                AccountRow(
                    title = if (state.myListing != null) "My provider listing" else "Create provider listing",
                    icon = Icons.Outlined.Storefront,
                    badgeCount = state.pendingRequestsCount.takeIf { it > 0 },
                    badgeIsAlert = true,
                    onClick = onManageListing,
                )
                HorizontalDivider(color = semantic.border)
            }
            AccountRow(
                title = "24/7 vets, lost pets, adopt & support",
                icon = Icons.Outlined.SupportAgent,
                onClick = onOpenCommunity,
            )
            HorizontalDivider(color = semantic.border)
            AccountRow(
                title = "Privacy & safety",
                icon = Icons.Outlined.Shield,
                onClick = onOpenPrivacy,
            )
            HorizontalDivider(color = semantic.border)
            AccountRow(
                title = "About forpet & logo",
                icon = Icons.Outlined.Palette,
                onClick = onOpenBrand,
            )
        }
    }
}

@Composable
private fun AccountRow(
    title: String,
    icon: ImageVector,
    badgeCount: Int? = null,
    badgeIsAlert: Boolean = false,
    onClick: () -> Unit,
) {
    val semantic = LocalForpetColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(21.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (badgeCount != null) {
            StatusPill(
                text = badgeCount.toString(),
                fg = if (badgeIsAlert) semantic.waitingFg else semantic.completedFg,
                bg = if (badgeIsAlert) semantic.waitingBg else semantic.completedBg,
            )
        }
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(20.dp),
        )
    }
}
