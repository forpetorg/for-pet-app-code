package com.forpet.app.ui.account

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.forpet.app.core.media.ImageHelper
import com.forpet.app.core.share.ShareCardHelper
import com.forpet.app.data.fixtures.HyderabadDirectory
import com.forpet.app.ui.ForpetAppState
import com.forpet.app.ui.ForpetViewModel
import com.forpet.app.ui.components.ExamplePill
import com.forpet.app.ui.components.ForpetCard
import com.forpet.app.ui.components.ForpetCoverPhoto
import com.forpet.app.ui.components.ForpetPrimaryButton
import com.forpet.app.ui.components.ForpetSecondaryButton
import com.forpet.app.ui.components.ForpetTopBar
import com.forpet.app.ui.components.SegmentedPillToggle
import com.forpet.app.ui.components.StatusPill
import com.forpet.app.ui.components.SyncErrorBanner
import com.forpet.app.ui.theme.ForpetSpacing
import com.forpet.app.ui.theme.LocalForpetColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityScreen(
    state: ForpetAppState,
    initialTab: Int = 0,
    onBack: () -> Unit,
    onRequireSignIn: () -> Unit,
    onPostLostPet: (petName: String, petType: String, area: String, desc: String, phone: String, onSuccess: () -> Unit) -> Unit,
    onMarkFound: (String) -> Unit,
    onPostAdoption: (petName: String, petType: String, breed: String, age: String, shelter: String, area: String, desc: String, phone: String, onSuccess: () -> Unit) -> Unit,
    onSubmitTicket: (category: String, subject: String, details: String, targetId: String, onSuccess: () -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val vmOwner = LocalViewModelStoreOwner.current
    val vm: ForpetViewModel? = vmOwner?.let { viewModel(viewModelStoreOwner = it) }
    val semantic = LocalForpetColors.current
    var tabIndex by rememberSaveable { mutableIntStateOf(initialTab) } // 0 Emergency 24/7, 1 Lost Pets, 2 Adopt, 3 Support
    var showLostSheet by remember { mutableStateOf(false) }
    var showAdoptSheet by remember { mutableStateOf(false) }
    var showTicketSheet by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ForpetTopBar(title = "Community & Safety", onBack = onBack)

        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            SegmentedPillToggle(
                items = listOf("24/7 Vets", "Lost Pets", "Adopt", "Support"),
                selectedIndex = tabIndex,
                onSelect = { tabIndex = it },
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (tabIndex) {
                0 -> {
                    val vets = HyderabadDirectory.places.filter { it.is24Hours }
                    items(vets, key = { it.id }) { vet ->
                        ForpetCard {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(vet.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                    StatusPill("24/7", semantic.declinedFg, semantic.declinedBg)
                                }
                                Text(
                                    text = if (vet.address.isNotBlank() && vet.address.contains(vet.area, ignoreCase = true)) {
                                        vet.address
                                    } else {
                                        listOf(vet.area, vet.address).filter { it.isNotBlank() }.distinct().joinToString(" · ")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                ForpetPrimaryButton(
                                    text = if (vet.phone != null) "Call ${vet.phone}" else "Open in Maps",
                                    icon = if (vet.phone != null) Icons.Outlined.Phone else Icons.Outlined.LocationOn,
                                    onClick = {
                                        if (!vet.phone.isNullOrBlank()) {
                                            safeDial(context, vet.phone)
                                        } else {
                                            val q = Uri.encode("${vet.name}, ${vet.area}, Hyderabad")
                                            safeOpenUrl(context, "https://www.google.com/maps/search/?api=1&query=$q")
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                1 -> {
                    if (!state.isSignedIn) {
                        item {
                            CommunitySignInPromptCard(
                                title = "Lost pet alerts",
                                description = "Sign in to view active lost pet alerts in Hyderabad or post an alert with a photo.",
                                onSignIn = onRequireSignIn,
                            )
                        }
                    } else {
                        state.lostPetsError?.let { err ->
                            item(key = "lost-pets-error") {
                                SyncErrorBanner(
                                    message = err,
                                    onRetry = { vm?.retryCommunityListeners() },
                                )
                            }
                        }
                        item {
                            ForpetPrimaryButton("Post lost pet alert", icon = Icons.Outlined.Add, onClick = {
                                showLostSheet = true
                            })
                        }
                        val visibleLostPets = state.lostPets.filter { it.status != "hidden" }
                        if (visibleLostPets.isEmpty() && state.lostPetsError == null) {
                            item {
                                Text("No active lost pet alerts in Hyderabad right now.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else if (visibleLostPets.isNotEmpty()) {
                            items(visibleLostPets, key = { it.id }) { alert ->
                                val isFound = alert.status == "found"
                                ForpetCard {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (alert.photoDataUrl.isNotBlank()) {
                                            ForpetCoverPhoto(
                                                photoDataUrl = alert.photoDataUrl,
                                                contentDescription = "${alert.petName} photo",
                                                height = 170.dp,
                                            )
                                        }
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("${alert.petName} (${alert.petType})", style = MaterialTheme.typography.titleMedium)
                                            StatusPill(
                                                if (isFound) "Found" else "Lost",
                                                if (isFound) semantic.confirmedFg else semantic.declinedFg,
                                                if (isFound) semantic.confirmedBg else semantic.declinedBg,
                                            )
                                        }
                                        Text("Last seen: ${alert.area}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        Text(alert.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            ForpetSecondaryButton("Call", icon = Icons.Outlined.Phone, onClick = {
                                                safeDial(context, alert.contactPhone)
                                            }, modifier = Modifier.weight(1f))
                                            ForpetSecondaryButton("Share", icon = Icons.Outlined.Share, onClick = {
                                                scope.launch {
                                                    runCatching { ShareCardHelper.shareLostPetCard(context, alert) }
                                                        .onFailure {
                                                            android.widget.Toast.makeText(
                                                                context,
                                                                "Could not share the card. Please try again.",
                                                                android.widget.Toast.LENGTH_SHORT,
                                                            ).show()
                                                        }
                                                }
                                            }, modifier = Modifier.weight(1f))
                                        }
                                        if (!isFound && alert.reporterUid == state.authUser?.uid) {
                                            ForpetPrimaryButton("Mark found", onClick = { onMarkFound(alert.id) })
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    if (!state.isSignedIn) {
                        item {
                            CommunitySignInPromptCard(
                                title = "Adopt a pet",
                                description = "Sign in to browse community adoption listings or post a pet for adoption.",
                                onSignIn = onRequireSignIn,
                            )
                        }
                    } else {
                        state.adoptionsError?.let { err ->
                            item(key = "adoptions-error") {
                                SyncErrorBanner(
                                    message = err,
                                    onRetry = { vm?.retryCommunityListeners() },
                                )
                            }
                        }
                        item {
                            ForpetPrimaryButton("Post adoption listing", icon = Icons.Outlined.Add, onClick = {
                                showAdoptSheet = true
                            })
                        }
                        val visibleAdoptions = state.adoptions.filter { it.status != "hidden" }
                        if (visibleAdoptions.isEmpty() && state.adoptionsError == null) {
                            item {
                                Text("No adoption listings right now.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else if (visibleAdoptions.isNotEmpty()) {
                            items(visibleAdoptions, key = { it.id }) { item ->
                                ForpetCard {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text("${item.petName} · ${item.breed.ifBlank { item.petType }}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                            if (item.isExample) ExamplePill() else StatusPill(item.status.replaceFirstChar(Char::uppercase), semantic.confirmedFg, semantic.confirmedBg)
                                        }
                                        Text("${item.age} · ${item.shelterName} · ${item.area}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        Text(item.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            ForpetSecondaryButton("Call shelter", icon = Icons.Outlined.Phone, onClick = {
                                                safeDial(context, item.contactPhone)
                                            }, modifier = Modifier.weight(1f))
                                            ForpetSecondaryButton("Share", icon = Icons.Outlined.Share, onClick = {
                                                scope.launch {
                                                    runCatching { ShareCardHelper.shareAdoptionCard(context, item) }
                                                        .onFailure {
                                                            android.widget.Toast.makeText(
                                                                context,
                                                                "Could not share the card. Please try again.",
                                                                android.widget.Toast.LENGTH_SHORT,
                                                            ).show()
                                                        }
                                                }
                                            }, modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    if (!state.isSignedIn) {
                        item {
                            CommunitySignInPromptCard(
                                title = "Support & reports",
                                description = "Sign in to submit and track reports or support tickets.",
                                onSignIn = onRequireSignIn,
                            )
                        }
                    } else {
                        state.supportTicketsError?.let { err ->
                            item(key = "support-tickets-error") {
                                SyncErrorBanner(
                                    message = err,
                                    onRetry = { vm?.retryUserListeners() },
                                )
                            }
                        }
                        item {
                            ForpetPrimaryButton("Report issue / support ticket", icon = Icons.Outlined.Add, onClick = {
                                showTicketSheet = true
                            })
                        }
                        if (state.supportTickets.isEmpty() && state.supportTicketsError == null) {
                            item {
                                Text("No support tickets submitted yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else if (state.supportTickets.isNotEmpty()) {
                            items(state.supportTickets, key = { it.id }) { ticket ->
                                ForpetCard {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(ticket.subject, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                            StatusPill(ticket.status.uppercase(), semantic.waitingFg, semantic.waitingBg)
                                        }
                                        Text(ticket.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val colors = OutlinedTextFieldDefaults.colors(
        unfocusedContainerColor = semantic.input,
        focusedContainerColor = semantic.input,
        unfocusedBorderColor = semantic.border,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
    )

    if (showLostSheet) {
        var petName by remember { mutableStateOf("") }
        var petType by remember { mutableStateOf("Dog") }
        var area by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf(state.profile?.phone.orEmpty()) }
        var photoDataUrl by remember { mutableStateOf("") }
        var isEncodingPhoto by remember { mutableStateOf(false) }
        var photoError by remember { mutableStateOf<String?>(null) }
        var formError by remember { mutableStateOf<String?>(null) }

        val photoPickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia(),
        ) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            photoError = null
            isEncodingPhoto = true
            scope.launch {
                ImageHelper.encodeUriToJpegDataUrl(context, uri)
                    .onSuccess { encoded -> photoDataUrl = encoded }
                    .onFailure { err -> photoError = err.localizedMessage ?: "Could not process photo." }
                isEncodingPhoto = false
            }
        }

        ModalBottomSheet(onDismissRequest = { showLostSheet = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.background) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Post lost pet alert", style = MaterialTheme.typography.headlineSmall)
                if (photoDataUrl.isNotBlank()) {
                    ForpetCoverPhoto(
                        photoDataUrl = photoDataUrl,
                        contentDescription = "Lost pet photo preview",
                        height = 160.dp,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ForpetSecondaryButton(
                        text = when {
                            isEncodingPhoto -> "Processing..."
                            photoDataUrl.isNotBlank() -> "Change photo"
                            else -> "Add photo (optional)"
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
                OutlinedTextField(petName, { petName = it; formError = null }, label = { Text("Pet name") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(petType, { petType = it; formError = null }, label = { Text("Type") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.weight(1f))
                    OutlinedTextField(area, { area = it; formError = null }, label = { Text("Area last seen") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(phone, { phone = it; formError = null }, label = { Text("Contact phone") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(desc, { desc = it; formError = null }, label = { Text("Description & collar details") }, minLines = 2, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.fillMaxWidth())
                formError?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = semantic.danger)
                }
                ForpetPrimaryButton(
                    text = "Post alert",
                    enabled = !state.isBusy && !isEncodingPhoto,
                    loading = state.isBusy || isEncodingPhoto,
                    loadingText = if (isEncodingPhoto) "Preparing photo…" else "Posting…",
                    onClick = {
                        when {
                            petName.isBlank() -> formError = "Enter your pet's name."
                            area.trim().length < 2 -> formError = "Enter the area last seen."
                            phone.trim().length < 7 -> formError = "Enter a valid contact phone."
                            desc.trim().length < 5 -> formError = "Add a short description."
                            vm != null -> vm.postLostPet(petName, petType, area, desc, phone, photoDataUrl) {
                                showLostSheet = false
                            }
                            else -> onPostLostPet(petName, petType, area, desc, phone) { showLostSheet = false }
                        }
                    },
                )
            }
        }
    }

    if (showAdoptSheet) {
        var petName by remember { mutableStateOf("") }
        var petType by remember { mutableStateOf("Dog") }
        var breed by remember { mutableStateOf("") }
        var age by remember { mutableStateOf("") }
        var shelter by remember { mutableStateOf("") }
        var area by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf(state.profile?.phone.orEmpty()) }
        ModalBottomSheet(onDismissRequest = { showAdoptSheet = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.background) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Post adoption listing", style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(petName, { petName = it }, label = { Text("Pet name") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(petType, { petType = it }, label = { Text("Type") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.weight(1f))
                    OutlinedTextField(age, { age = it }, label = { Text("Age") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(breed, { breed = it }, label = { Text("Breed") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(shelter, { shelter = it }, label = { Text("Shelter / rescuer") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.weight(1f))
                    OutlinedTextField(area, { area = it }, label = { Text("Area") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(phone, { phone = it }, label = { Text("Contact phone") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(desc, { desc = it }, label = { Text("About the pet") }, minLines = 2, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.fillMaxWidth())
                ForpetPrimaryButton(
                    text = "Publish listing",
                    enabled = !state.isBusy,
                    loading = state.isBusy,
                    loadingText = "Publishing…",
                    onClick = {
                    if (petName.isNotBlank() && area.length >= 2 && phone.length >= 7) {
                        onPostAdoption(petName, petType, breed, age, shelter, area, desc, phone) { showAdoptSheet = false }
                    }
                })
            }
        }
    }

    if (showTicketSheet) {
        var category by remember { mutableStateOf("support") }
        var subject by remember { mutableStateOf("") }
        var details by remember { mutableStateOf("") }
        ModalBottomSheet(onDismissRequest = { showTicketSheet = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Report or support", style = MaterialTheme.typography.headlineSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("support" to "Help", "report_provider" to "Report provider", "report_owner" to "Report owner").forEach { (id, lbl) ->
                        FilterChip(selected = category == id, onClick = { category = id }, label = { Text(lbl) })
                    }
                }
                OutlinedTextField(subject, { subject = it }, label = { Text("Subject") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(details, { details = it }, label = { Text("Details") }, minLines = 3, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.fillMaxWidth())
                ForpetPrimaryButton(
                    text = "Submit ticket",
                    enabled = !state.isBusy,
                    loading = state.isBusy,
                    loadingText = "Submitting…",
                    onClick = {
                    if (subject.length >= 3 && details.length >= 5) {
                        onSubmitTicket(category, subject, details, "") { showTicketSheet = false }
                    }
                })
            }
        }
    }
}

@Composable
private fun CommunitySignInPromptCard(
    title: String,
    description: String,
    onSignIn: () -> Unit,
) {
    ForpetCard(contentPadding = PaddingValues(ForpetSpacing.lg)) {
        Column(verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ForpetPrimaryButton(
                text = "Sign in",
                onClick = onSignIn,
            )
        }
    }
}

private fun safeDial(context: android.content.Context, phone: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phone)}")))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No phone app available to dial $phone.", Toast.LENGTH_LONG).show()
    }
}

private fun safeOpenUrl(context: android.content.Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No maps or browser app available.", Toast.LENGTH_LONG).show()
    }
}
