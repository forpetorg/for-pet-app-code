package com.forpet.app.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.forpet.app.core.format.Formatters
import com.forpet.app.data.model.ProviderApprovalStatus
import com.forpet.app.data.model.ProviderSummary
import com.forpet.app.ui.ForpetAppState
import com.forpet.app.ui.components.ForpetCard
import com.forpet.app.ui.components.ForpetCoverPhoto
import com.forpet.app.ui.components.ForpetPrimaryButton
import com.forpet.app.ui.components.ForpetSecondaryButton
import com.forpet.app.ui.components.ForpetTextField
import com.forpet.app.ui.components.ForpetTopBar
import com.forpet.app.ui.components.SegmentedPillToggle
import com.forpet.app.ui.components.StatusPill
import com.forpet.app.ui.components.SyncErrorBanner
import com.forpet.app.ui.theme.ForpetSpacing
import com.forpet.app.ui.theme.LocalForpetColors

@Composable
fun AdminReviewScreen(
    state: ForpetAppState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onLoadProofs: (String) -> Unit = {},
    onApprove: (String) -> Unit,
    onReject: (String, String) -> Unit,
) {
    val semantic = LocalForpetColors.current
    var tabIndex by remember { mutableIntStateOf(0) }
    var rejectingTarget by remember { mutableStateOf<ProviderSummary?>(null) }
    var rejectReason by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        onRefresh()
    }

    val targetStatus = when (tabIndex) {
        0 -> ProviderApprovalStatus.PENDING
        1 -> ProviderApprovalStatus.APPROVED
        else -> ProviderApprovalStatus.REJECTED
    }
    val filtered = state.adminProviders.filter { it.approvalStatus == targetStatus }
    val pendingCount = state.adminProviders.count { it.approvalStatus == ProviderApprovalStatus.PENDING }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                ForpetTopBar(title = "Admin approvals", onBack = onBack)
            }
            IconButton(onClick = onRefresh) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "Refresh provider requests",
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ForpetSpacing.lg, vertical = ForpetSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
        ) {
            SegmentedPillToggle(
                items = listOf(
                    if (pendingCount > 0) "Pending ($pendingCount)" else "Pending",
                    "Approved",
                    "Rejected",
                ),
                selectedIndex = tabIndex,
                onSelect = { tabIndex = it },
            )
            state.adminError?.let { err ->
                SyncErrorBanner(message = err, onRetry = onRefresh)
            }
        }

        if (state.adminLoading && state.adminProviders.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(ForpetSpacing.xl),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(40.dp),
                    )
                    Text(
                        text = when (targetStatus) {
                            ProviderApprovalStatus.PENDING -> "No pending provider requests."
                            ProviderApprovalStatus.APPROVED -> "No approved providers yet."
                            ProviderApprovalStatus.REJECTED -> "No rejected listings."
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(ForpetSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
            ) {
                items(filtered, key = { it.id }) { provider ->
                    ForpetCard {
                        Column(verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm)) {
                            if (provider.photoDataUrl.isNotBlank()) {
                                ForpetCoverPhoto(
                                    photoDataUrl = provider.photoDataUrl,
                                    contentDescription = "${provider.businessName} photo",
                                    height = 150.dp,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = provider.businessName.ifBlank { "Unnamed listing" },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    modifier = Modifier.weight(1f),
                                )
                                val (fg, bg) = when (provider.approvalStatus) {
                                    ProviderApprovalStatus.PENDING -> semantic.waitingFg to semantic.waitingBg
                                    ProviderApprovalStatus.APPROVED -> semantic.confirmedFg to semantic.confirmedBg
                                    ProviderApprovalStatus.REJECTED -> semantic.declinedFg to semantic.declinedBg
                                }
                                StatusPill(text = provider.approvalStatus.id.replaceFirstChar { it.uppercase() }, fg = fg, bg = bg)
                            }
                            Text(
                                text = listOfNotNull(
                                    provider.serviceType.label,
                                    provider.area.takeIf { it.isNotBlank() },
                                    provider.startingPriceInr?.let { Formatters.formatInr(it) },
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (provider.description.isNotBlank()) {
                                Text(
                                    text = provider.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            LaunchedEffect(provider.id) {
                                onLoadProofs(provider.id)
                            }
                            val proofs = state.adminProofsByProvider[provider.id].orEmpty()
                            if (proofs.isNotEmpty()) {
                                Text(
                                    text = "Verification proofs (${proofs.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                proofs.forEach { proof ->
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = proof.label,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        ForpetCoverPhoto(
                                            photoDataUrl = proof.photoDataUrl,
                                            contentDescription = proof.label,
                                            height = 140.dp,
                                        )
                                    }
                                }
                            }
                            if (provider.rejectionReason.isNotBlank() && provider.approvalStatus == ProviderApprovalStatus.REJECTED) {
                                Text(
                                    text = "Reason: ${provider.rejectionReason}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.declinedFg,
                                )
                            }
                            if (provider.approvalStatus == ProviderApprovalStatus.PENDING) {
                                Spacer(Modifier.height(2.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
                                ) {
                                    ForpetSecondaryButton(
                                        text = "Reject",
                                        icon = Icons.Outlined.Close,
                                        enabled = !state.isBusy,
                                        onClick = {
                                            rejectReason = ""
                                            rejectingTarget = provider
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    ForpetPrimaryButton(
                                        text = "Approve",
                                        icon = Icons.Outlined.CheckCircle,
                                        enabled = !state.isBusy,
                                        onClick = { onApprove(provider.id) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            } else if (provider.approvalStatus == ProviderApprovalStatus.APPROVED) {
                                ForpetSecondaryButton(
                                    text = "Revoke / Reject",
                                    icon = Icons.Outlined.Close,
                                    enabled = !state.isBusy,
                                    onClick = {
                                        rejectReason = ""
                                        rejectingTarget = provider
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    rejectingTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { rejectingTarget = null },
            title = { Text("Reject ${target.businessName}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm)) {
                    Text(
                        text = "Add a short reason so the provider knows what to fix before resubmitting.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ForpetTextField(
                        value = rejectReason,
                        onValueChange = { rejectReason = it },
                        label = "Reason",
                        placeholder = "e.g. Please upload a clearer business photo or ID",
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val reason = rejectReason.trim()
                        rejectingTarget = null
                        onReject(target.id, reason)
                    },
                ) {
                    Text("Reject", color = semantic.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { rejectingTarget = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}
