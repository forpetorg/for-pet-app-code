package com.forpet.app.ui.account

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.forpet.app.core.format.Formatters
import com.forpet.app.data.firebase.BackendClient
import com.forpet.app.data.model.ProviderApprovalStatus
import com.forpet.app.data.model.ProviderSummary
import kotlinx.coroutines.launch
import com.forpet.app.ui.ForpetAppState
import com.forpet.app.ui.components.KittyLoader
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

private data class AdminTicketRow(
    val id: String,
    val category: String,
    val subject: String,
    val details: String,
    val status: String,
    val reporterUid: String,
    val adminNote: String,
)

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
    val scope = rememberCoroutineScope()
    var tabIndex by rememberSaveable { mutableIntStateOf(0) } // 0 Pending, 1 Approved, 2 Rejected, 3 Tickets
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var busyProviderId by remember { mutableStateOf<String?>(null) }
    var rejectingTarget by remember { mutableStateOf<ProviderSummary?>(null) }
    var rejectReason by remember { mutableStateOf("") }

    // Support Tickets & Quick Ops state (calls live Express endpoints directly)
    var tickets by remember { mutableStateOf<List<AdminTicketRow>>(emptyList()) }
    var ticketsLoading by remember { mutableStateOf(false) }
    var ticketsError by remember { mutableStateOf<String?>(null) }
    var busyTicketId by remember { mutableStateOf<String?>(null) }
    var opsMessage by remember { mutableStateOf<String?>(null) }
    var expiringStale by remember { mutableStateOf(false) }

    fun loadTickets() {
        if (ticketsLoading) return
        scope.launch {
            ticketsLoading = true
            ticketsError = null
            runCatching {
                BackendClient.call("admin/supportTickets", emptyMap())
            }.onSuccess { data ->
                val rawList = data["tickets"] as? List<*> ?: emptyList<Any>()
                tickets = rawList.mapNotNull { entry ->
                    val m = entry as? Map<*, *> ?: return@mapNotNull null
                    val id = m["id"] as? String ?: return@mapNotNull null
                    AdminTicketRow(
                        id = id,
                        category = (m["category"] as? String).orEmpty(),
                        subject = (m["subject"] as? String).orEmpty(),
                        details = (m["details"] as? String).orEmpty(),
                        status = (m["status"] as? String).orEmpty().ifBlank { "open" },
                        reporterUid = (m["reporterUid"] as? String).orEmpty(),
                        adminNote = (m["adminNote"] as? String).orEmpty(),
                    )
                }
            }.onFailure { err ->
                ticketsError = err.localizedMessage ?: "Could not load support tickets."
            }
            ticketsLoading = false
        }
    }

    fun updateTicketStatus(ticketId: String, status: String, note: String = "") {
        scope.launch {
            busyTicketId = ticketId
            ticketsError = null
            runCatching {
                BackendClient.call(
                    "admin/supportTickets",
                    mapOf("ticketId" to ticketId, "status" to status, "adminNote" to note),
                )
            }.onSuccess {
                tickets = tickets.map {
                    if (it.id == ticketId) it.copy(status = status, adminNote = note) else it
                }
            }.onFailure { err ->
                ticketsError = err.localizedMessage ?: "Could not update ticket."
            }
            busyTicketId = null
        }
    }

    LaunchedEffect(Unit) {
        onRefresh()
        loadTickets()
    }
    LaunchedEffect(state.isBusy) {
        if (!state.isBusy) busyProviderId = null
    }

    val pendingCount = state.adminProviders.count { it.approvalStatus == ProviderApprovalStatus.PENDING }
    val approvedCount = state.adminProviders.count { it.approvalStatus == ProviderApprovalStatus.APPROVED }
    val rejectedCount = state.adminProviders.count { it.approvalStatus == ProviderApprovalStatus.REJECTED }
    val openTicketCount = tickets.count { it.status == "open" || it.status == "in_progress" }

    val targetStatus = when (tabIndex) {
        0 -> ProviderApprovalStatus.PENDING
        1 -> ProviderApprovalStatus.APPROVED
        else -> ProviderApprovalStatus.REJECTED
    }
    val q = searchQuery.trim().lowercase()
    val filtered = state.adminProviders.filter { provider ->
        provider.approvalStatus == targetStatus && (
            q.isEmpty() ||
                provider.businessName.lowercase().contains(q) ||
                provider.area.lowercase().contains(q) ||
                provider.serviceType.label.lowercase().contains(q) ||
                provider.description.lowercase().contains(q)
            )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                ForpetTopBar(title = "Admin portal", onBack = onBack)
            }
            IconButton(
                onClick = {
                    onRefresh()
                    loadTickets()
                },
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "Refresh admin data",
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ForpetSpacing.lg, vertical = ForpetSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
        ) {
            // Compact KPI summary strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
            ) {
                listOf(
                    "Pending" to pendingCount,
                    "Live" to approvedCount,
                    "Rejected" to rejectedCount,
                    "Tickets" to openTicketCount,
                ).forEach { (label, count) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = count.toString(),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val tabLabels = listOf(
                    if (pendingCount > 0) "Pending ($pendingCount)" else "Pending",
                    "Live",
                    "Rejected",
                    if (openTicketCount > 0) "Tickets ($openTicketCount)" else "Tickets",
                    "Moderation",
                    "Bookings",
                    "Audit",
                    "Controls",
                )
                tabLabels.forEachIndexed { idx, label ->
                    val selected = tabIndex == idx
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        onClick = {
                            tabIndex = idx
                            if (idx == 3 && tickets.isEmpty() && !ticketsLoading) loadTickets()
                        },
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            if (tabIndex < 3) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        ForpetTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = "Search providers",
                            placeholder = "Name, area, or service...",
                        )
                    }
                    TextButton(
                        enabled = !expiringStale,
                        onClick = {
                            scope.launch {
                                expiringStale = true
                                opsMessage = null
                                runCatching {
                                    BackendClient.call("expireStaleRequests", mapOf("maxAgeHours" to 24))
                                }.onSuccess { res ->
                                    val n = (res["expiredCount"] as? Number)?.toInt() ?: 0
                                    opsMessage = if (n > 0) "Expired $n stale waiting request(s)." else "No stale requests older than 24h."
                                }.onFailure { err ->
                                    opsMessage = err.localizedMessage ?: "Could not expire requests."
                                }
                                expiringStale = false
                            }
                        },
                    ) {
                        Icon(Icons.Outlined.Schedule, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text(if (expiringStale) "..." else "Expire >24h")
                    }
                }
            }

            opsMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (tabIndex < 3) {
                state.adminError?.let { err ->
                    SyncErrorBanner(message = err, onRetry = onRefresh)
                }
            } else if (tabIndex == 3) {
                ticketsError?.let { err ->
                    SyncErrorBanner(message = err, onRetry = ::loadTickets)
                }
            }
        }

        if (tabIndex == 4) {
            AdminModerationTab()
        } else if (tabIndex == 5) {
            AdminBookingsTab()
        } else if (tabIndex == 6) {
            AdminAuditLogsTab()
        } else if (tabIndex == 7) {
            AdminControlsTab()
        } else if (tabIndex == 3) {
            if (ticketsLoading && tickets.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    KittyLoader()
                }
            } else if (tickets.isEmpty() && ticketsError == null) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(ForpetSpacing.xl),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SupportAgent,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(40.dp),
                        )
                        Text(
                            text = "No support tickets yet.",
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
                    items(tickets, key = { it.id }) { ticket ->
                        val isTicketBusy = busyTicketId == ticket.id
                        ForpetCard {
                            Column(verticalArrangement = Arrangement.spacedBy(ForpetSpacing.xs)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = ticket.subject.ifBlank { "Support ticket" },
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        modifier = Modifier.weight(1f),
                                    )
                                    val (fg, bg) = when (ticket.status) {
                                        "resolved", "closed" -> semantic.confirmedFg to semantic.confirmedBg
                                        "in_progress" -> semantic.waitingFg to semantic.waitingBg
                                        else -> semantic.declinedFg to semantic.declinedBg
                                    }
                                    StatusPill(
                                        text = ticket.status.replace('_', ' ').replaceFirstChar { it.uppercase() },
                                        fg = fg,
                                        bg = bg,
                                    )
                                }
                                Text(
                                    text = listOfNotNull(
                                        ticket.category.takeIf { it.isNotBlank() },
                                        ticket.reporterUid.takeIf { it.isNotBlank() }?.let { "User: ${it.take(8)}…" },
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (ticket.details.isNotBlank()) {
                                    Text(
                                        text = ticket.details,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                                if (ticket.adminNote.isNotBlank()) {
                                    Text(
                                        text = "Note: ${ticket.adminNote}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
                                ) {
                                    if (ticket.status == "open") {
                                        ForpetSecondaryButton(
                                            text = "In progress",
                                            enabled = !isTicketBusy,
                                            onClick = { updateTicketStatus(ticket.id, "in_progress", ticket.adminNote) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    if (ticket.status != "resolved" && ticket.status != "closed") {
                                        ForpetPrimaryButton(
                                            text = if (isTicketBusy) "Updating..." else "Resolve",
                                            enabled = !isTicketBusy,
                                            onClick = {
                                                updateTicketStatus(
                                                    ticket.id,
                                                    "resolved",
                                                    ticket.adminNote.ifBlank { "Reviewed by admin" },
                                                )
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else if (state.adminLoading && state.adminProviders.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                KittyLoader()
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
                            if (provider.approvalStatus == ProviderApprovalStatus.PENDING) {
                                LaunchedEffect(provider.id) {
                                    if (provider.id !in state.adminProofsByProvider) {
                                        onLoadProofs(provider.id)
                                    }
                                }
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
                            val isCardBusy = busyProviderId == provider.id
                            if (provider.approvalStatus == ProviderApprovalStatus.PENDING) {
                                Spacer(Modifier.height(2.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
                                ) {
                                    ForpetSecondaryButton(
                                        text = "Reject",
                                        icon = Icons.Outlined.Close,
                                        enabled = !isCardBusy,
                                        onClick = {
                                            rejectReason = ""
                                            rejectingTarget = provider
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    ForpetPrimaryButton(
                                        text = if (isCardBusy) "Working..." else "Approve",
                                        icon = Icons.Outlined.CheckCircle,
                                        enabled = !isCardBusy,
                                        onClick = {
                                            busyProviderId = provider.id
                                            onApprove(provider.id)
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            } else if (provider.approvalStatus == ProviderApprovalStatus.APPROVED) {
                                ForpetSecondaryButton(
                                    text = if (isCardBusy) "Working..." else "Revoke / Reject",
                                    icon = Icons.Outlined.Close,
                                    enabled = !isCardBusy,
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
                        busyProviderId = target.id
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
