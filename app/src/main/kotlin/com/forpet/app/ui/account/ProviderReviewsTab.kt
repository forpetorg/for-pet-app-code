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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.forpet.app.data.firebase.FirebaseClient
import com.forpet.app.ui.components.ForpetCard
import com.forpet.app.ui.components.ForpetSecondaryButton
import com.forpet.app.ui.components.ForpetTextField
import com.forpet.app.ui.components.KittyLoader
import com.forpet.app.ui.components.SyncErrorBanner
import com.forpet.app.ui.theme.ForpetSpacing
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private data class ProviderReviewRow(
    val id: String,
    val authorName: String,
    val rating: Int,
    val comment: String,
    val providerReply: String,
)

@Composable
internal fun ProviderReviewsTab(providerUid: String) {
    val scope = rememberCoroutineScope()
    var reviews by remember { mutableStateOf<List<ProviderReviewRow>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var replyingTo by remember { mutableStateOf<ProviderReviewRow?>(null) }
    var replyText by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }

    fun load() {
        if (providerUid.isBlank()) return
        scope.launch {
            loading = true
            error = null
            runCatching {
                val snap = FirebaseClient.firestore
                    .collection("providers")
                    .document(providerUid)
                    .collection("reviews")
                    .limit(50)
                    .get()
                    .await()
                snap.documents.map { d ->
                    ProviderReviewRow(
                        id = d.id,
                        authorName = d.getString("authorName").orEmpty().ifBlank { "Pet Owner" },
                        rating = (d.getLong("rating") ?: 5L).toInt(),
                        comment = d.getString("comment").orEmpty(),
                        providerReply = d.getString("providerReply").orEmpty(),
                    )
                }
            }.onSuccess { reviews = it }
                .onFailure { error = it.localizedMessage ?: "Could not load reviews." }
            loading = false
        }
    }

    LaunchedEffect(providerUid) { load() }

    Column(modifier = Modifier.fillMaxSize()) {
        error?.let {
            Box(modifier = Modifier.padding(horizontal = ForpetSpacing.lg)) {
                SyncErrorBanner(message = it, onRetry = ::load)
            }
        }
        if (loading && reviews.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { KittyLoader() }
        } else if (reviews.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(ForpetSpacing.xl), contentAlignment = Alignment.Center) {
                Text("No customer reviews yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(ForpetSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
            ) {
                items(reviews, key = { it.id }) { rev ->
                    ForpetCard {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(rev.authorName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                                Text("${"★".repeat(rev.rating.coerceIn(1, 5))}", color = MaterialTheme.colorScheme.primary)
                            }
                            if (rev.comment.isNotBlank()) {
                                Text(rev.comment, style = MaterialTheme.typography.bodyMedium)
                            }
                            if (rev.providerReply.isNotBlank()) {
                                Text(
                                    text = "Your reply: ${rev.providerReply}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            } else {
                                ForpetSecondaryButton(
                                    text = "Reply",
                                    onClick = {
                                        replyText = ""
                                        replyingTo = rev
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    replyingTo?.let { target ->
        AlertDialog(
            onDismissRequest = { if (!saving) replyingTo = null },
            title = { Text("Reply to ${target.authorName}") },
            text = {
                ForpetTextField(
                    value = replyText,
                    onValueChange = { if (it.length <= 400) replyText = it },
                    label = "Reply",
                    placeholder = "Thank you for visiting!",
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !saving && replyText.trim().length >= 2,
                    onClick = {
                        val clean = replyText.trim()
                        scope.launch {
                            saving = true
                            runCatching {
                                BackendClient.call(
                                    "replyToReview",
                                    mapOf("reviewId" to target.id, "reply" to clean),
                                )
                            }.onSuccess {
                                reviews = reviews.map {
                                    if (it.id == target.id) it.copy(providerReply = clean) else it
                                }
                                replyingTo = null
                            }.onFailure { error = it.localizedMessage ?: "Could not post reply." }
                            saving = false
                        }
                    },
                ) { Text(if (saving) "Posting..." else "Post reply") }
            },
            dismissButton = {
                TextButton(enabled = !saving, onClick = { replyingTo = null }) { Text("Cancel") }
            },
        )
    }
}
