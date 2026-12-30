package com.forpet.app.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.forpet.app.data.firebase.BackendClient
import com.forpet.app.ui.components.ForpetCard
import com.forpet.app.ui.components.ForpetDangerButton
import com.forpet.app.ui.components.ForpetPrimaryButton
import com.forpet.app.ui.components.ForpetSecondaryButton
import com.forpet.app.ui.components.ForpetTextField
import com.forpet.app.ui.components.KittyLoader
import com.forpet.app.ui.components.StatusPill
import com.forpet.app.ui.components.SyncErrorBanner
import com.forpet.app.ui.theme.ForpetSpacing
import com.forpet.app.ui.theme.LocalForpetColors
import kotlinx.coroutines.launch

private data class ModPostRow(
    val collection: String,
    val id: String,
    val name: String,
    val area: String,
    val status: String,
)

private data class AdminBookingRow(
    val id: String,
    val status: String,
    val businessName: String,
    val petName: String,
    val serviceName: String,
    val dateKey: String,
    val timeLabel: String,
    val ownerUid: String,
)

private data class AuditLogRow(
    val id: String,
    val action: String,
    val actorUid: String,
    val target: String,
    val reason: String,
)

@Composable
internal fun AdminModerationTab() {
    val semantic = LocalForpetColors.current
    val scope = rememberCoroutineScope()
    var posts by remember { mutableStateOf<List<ModPostRow>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var busyKey by remember { mutableStateOf<String?>(null) }

    fun load() {
        scope.launch {
            loading = true
            error = null
            runCatching { BackendClient.call("admin/communityModeration", emptyMap()) }
                .onSuccess { res ->
                    val lost = (res["lostPets"] as? List<*>).orEmpty().mapNotNull { entry ->
                        val m = entry as? Map<*, *> ?: return@mapNotNull null
                        val id = m["id"] as? String ?: return@mapNotNull null
                        ModPostRow("lostPets", id, (m["name"] as? String).orEmpty(), (m["area"] as? String).orEmpty(), (m["status"] as? String).orEmpty())
                    }
                    val adopt = (res["adoptions"] as? List<*>).orEmpty().mapNotNull { entry ->
                        val m = entry as? Map<*, *> ?: return@mapNotNull null
                        val id = m["id"] as? String ?: return@mapNotNull null
                        ModPostRow("adoptions", id, (m["name"] as? String).orEmpty(), (m["area"] as? String).orEmpty(), (m["status"] as? String).orEmpty())
                    }
                    posts = lost + adopt
                }
                .onFailure { error = it.localizedMessage ?: "Could not load community posts." }
            loading = false
        }
    }

    fun act(post: ModPostRow, action: String) {
        val key = "${post.collection}/${post.id}"
        scope.launch {
            busyKey = key
            error = null
            runCatching {
                BackendClient.call(
                    "admin/communityModeration",
                    mapOf("collection" to post.collection, "postId" to post.id, "action" to action),
                )
            }.onSuccess { load() }
                .onFailure { error = it.localizedMessage ?: "Moderation action failed." }
            busyKey = null
        }
    }

    LaunchedEffect(Unit) { load() }

    Column(modifier = Modifier.fillMaxSize()) {
        error?.let {
            Box(modifier = Modifier.padding(horizontal = ForpetSpacing.lg)) {
                SyncErrorBanner(message = it, onRetry = ::load)
            }
        }
        if (loading && posts.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { KittyLoader() }
        } else if (posts.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No community posts to moderate.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(ForpetSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
            ) {
                items(posts, key = { "${it.collection}/${it.id}" }) { post ->
                    val isBusy = busyKey == "${post.collection}/${post.id}"
                    ForpetCard {
                        Column(verticalArrangement = Arrangement.spacedBy(ForpetSpacing.xs)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${if (post.collection == "lostPets") "Lost" else "Adopt"} · ${post.name.ifBlank { "Pet" }}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    modifier = Modifier.weight(1f),
                                )
                                StatusPill(
                                    text = post.status.ifBlank { "active" },
                                    fg = semantic.waitingFg,
                                    bg = semantic.waitingBg,
                                )
                            }
                            if (post.area.isNotBlank()) {
                                Text(post.area, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm)) {
                                ForpetSecondaryButton(
                                    text = if (post.collection == "lostPets") "Mark Found" else "Mark Adopted",
                                    enabled = !isBusy,
                                    onClick = { act(post, "resolve") },
                                    modifier = Modifier.weight(1f),
                                )
                                ForpetDangerButton(
                                    text = "Delete",
                                    enabled = !isBusy,
                                    onClick = { act(post, "delete") },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AdminBookingsTab() {
    val semantic = LocalForpetColors.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var rows by remember { mutableStateOf<List<AdminBookingRow>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load() {
        scope.launch {
            loading = true
            error = null
            runCatching { BackendClient.call("admin/bookings", mapOf("query" to query.trim())) }
                .onSuccess { res ->
                    rows = (res["bookings"] as? List<*>).orEmpty().mapNotNull { entry ->
                        val m = entry as? Map<*, *> ?: return@mapNotNull null
                        val id = m["id"] as? String ?: return@mapNotNull null
                        AdminBookingRow(
                            id = id,
                            status = (m["status"] as? String).orEmpty(),
                            businessName = (m["businessName"] as? String).orEmpty(),
                            petName = (m["petName"] as? String).orEmpty(),
                            serviceName = (m["serviceName"] as? String).orEmpty(),
                            dateKey = (m["dateKey"] as? String).orEmpty(),
                            timeLabel = (m["timeLabel"] as? String).orEmpty(),
                            ownerUid = (m["ownerUid"] as? String).orEmpty(),
                        )
                    }
                }
                .onFailure { error = it.localizedMessage ?: "Could not load bookings." }
            loading = false
        }
    }

    LaunchedEffect(Unit) { load() }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = ForpetSpacing.lg, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                ForpetTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = "Search bookings",
                    placeholder = "ID, UID, business, pet...",
                )
            }
            ForpetPrimaryButton(text = "Search", onClick = ::load)
        }
        error?.let {
            Box(modifier = Modifier.padding(horizontal = ForpetSpacing.lg)) {
                SyncErrorBanner(message = it, onRetry = ::load)
            }
        }
        if (loading && rows.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { KittyLoader() }
        } else if (rows.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No matching bookings.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(ForpetSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
            ) {
                items(rows, key = { it.id }) { row ->
                    ForpetCard {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(row.businessName.ifBlank { row.id }, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                                StatusPill(row.status.ifBlank { "unknown" }, semantic.confirmedFg, semantic.confirmedBg)
                            }
                            Text(
                                text = listOfNotNull(row.petName.takeIf { it.isNotBlank() }, row.serviceName.takeIf { it.isNotBlank() }).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                text = "${row.dateKey} · ${row.timeLabel} · #${row.id.take(8)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AdminAuditLogsTab() {
    val scope = rememberCoroutineScope()
    var logs by remember { mutableStateOf<List<AuditLogRow>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load() {
        scope.launch {
            loading = true
            error = null
            runCatching { BackendClient.call("admin/auditLogs", mapOf("limit" to 50)) }
                .onSuccess { res ->
                    logs = (res["logs"] as? List<*>).orEmpty().mapNotNull { entry ->
                        val m = entry as? Map<*, *> ?: return@mapNotNull null
                        val id = m["id"] as? String ?: return@mapNotNull null
                        val target = (m["providerUid"] as? String).orEmpty().ifBlank { (m["ticketId"] as? String).orEmpty() }
                        AuditLogRow(
                            id = id,
                            action = (m["action"] as? String).orEmpty(),
                            actorUid = (m["actorUid"] as? String).orEmpty(),
                            target = target,
                            reason = (m["reason"] as? String).orEmpty(),
                        )
                    }
                }
                .onFailure { error = it.localizedMessage ?: "Could not load audit logs." }
            loading = false
        }
    }

    LaunchedEffect(Unit) { load() }

    Column(modifier = Modifier.fillMaxSize()) {
        error?.let {
            Box(modifier = Modifier.padding(horizontal = ForpetSpacing.lg)) {
                SyncErrorBanner(message = it, onRetry = ::load)
            }
        }
        if (loading && logs.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { KittyLoader() }
        } else if (logs.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No admin actions recorded yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(ForpetSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
            ) {
                items(logs, key = { it.id }) { log ->
                    ForpetCard(contentPadding = PaddingValues(12.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(log.action, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                            Text(
                                text = "By ${log.actorUid.take(8)}…${if (log.target.isNotBlank()) " · Target ${log.target.take(8)}…" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (log.reason.isNotBlank()) {
                                Text(log.reason, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AdminControlsTab() {
    val scope = rememberCoroutineScope()
    var bookingEnabled by remember { mutableStateOf(true) }
    var maintenanceMode by remember { mutableStateOf(false) }
    var maintenanceMessage by remember { mutableStateOf("") }
    var announcementText by remember { mutableStateOf("") }
    var minVersionCode by remember { mutableStateOf("1") }
    var loadedSuccessfully by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load() {
        scope.launch {
            loading = true
            error = null
            runCatching { BackendClient.call("admin/appConfig", mapOf("mode" to "get")) }
                .onSuccess { res ->
                    bookingEnabled = (res["bookingEnabled"] as? Boolean) ?: true
                    maintenanceMode = (res["maintenanceMode"] as? Boolean) ?: false
                    maintenanceMessage = (res["maintenanceMessage"] as? String).orEmpty()
                    announcementText = (res["announcementText"] as? String).orEmpty()
                    minVersionCode = (((res["minVersionCode"] as? Number)?.toInt()) ?: 1).toString()
                    loadedSuccessfully = true
                }
                .onFailure { error = it.localizedMessage ?: "Could not load app controls." }
            loading = false
        }
    }

    LaunchedEffect(Unit) { load() }

    LazyColumn(
        contentPadding = PaddingValues(ForpetSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
    ) {
        item {
            error?.let { SyncErrorBanner(message = it, onRetry = ::load) }
            statusMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
        }
        if (loading) {
            item { Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { KittyLoader() } }
        } else {
            item {
                ForpetCard {
                    Column(verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Allow new bookings", style = MaterialTheme.typography.titleSmall)
                            Switch(checked = bookingEnabled, onCheckedChange = { bookingEnabled = it })
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Maintenance mode", style = MaterialTheme.typography.titleSmall)
                            Switch(checked = maintenanceMode, onCheckedChange = { maintenanceMode = it })
                        }
                        ForpetTextField(value = maintenanceMessage, onValueChange = { maintenanceMessage = it }, label = "Maintenance message", placeholder = "Shown when maintenance is on")
                        ForpetTextField(value = announcementText, onValueChange = { announcementText = it }, label = "Announcement banner", placeholder = "Optional short notice")
                        ForpetTextField(value = minVersionCode, onValueChange = { minVersionCode = it.filter(Char::isDigit) }, label = "Min versionCode", placeholder = "1")
                        ForpetPrimaryButton(
                            text = if (saving) "Saving..." else "Save app controls",
                            enabled = loadedSuccessfully && !saving && !loading,
                            onClick = {
                                val parsedMinVersion = minVersionCode.toIntOrNull()
                                if (parsedMinVersion == null || parsedMinVersion < 1) {
                                    error = "Enter a valid positive integer for Min versionCode."
                                    return@ForpetPrimaryButton
                                }
                                scope.launch {
                                    saving = true
                                    statusMsg = null
                                    error = null
                                    runCatching {
                                        BackendClient.call(
                                            "admin/appConfig",
                                            mapOf(
                                                "mode" to "update",
                                                "bookingEnabled" to bookingEnabled,
                                                "maintenanceMode" to maintenanceMode,
                                                "maintenanceMessage" to maintenanceMessage,
                                                "announcementText" to announcementText,
                                                "minVersionCode" to parsedMinVersion,
                                            ),
                                        )
                                    }.onSuccess { statusMsg = "Saved! (Admin-only enforced on server.)" }
                                        .onFailure { error = it.localizedMessage ?: "Only full admins can save controls." }
                                    saving = false
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
