package com.forpet.app.ui.account

import com.forpet.app.ui.components.*
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.runtime.LaunchedEffect
import com.forpet.app.core.cache.OfflinePetCache
import com.forpet.app.core.review.PlayReviewPromptHelper
import java.time.LocalDate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.forpet.app.core.format.Formatters
import com.forpet.app.core.media.ImageHelper
import com.forpet.app.core.pdf.PetHealthPdfHelper
import com.forpet.app.core.qr.QrCodeHelper
import com.forpet.app.core.reminders.PetReminderHelper
import com.forpet.app.core.share.ShareCardHelper
import com.forpet.app.data.model.Pet
import com.forpet.app.data.model.PetBehaviorTagOptions
import com.forpet.app.data.model.VaccineStatus
import com.forpet.app.ui.ForpetAppState
import com.forpet.app.ui.ForpetViewModel
import com.forpet.app.ui.components.ConfirmDialog
import com.forpet.app.ui.components.ForpetCard
import com.forpet.app.ui.components.ForpetPhotoAvatar
import com.forpet.app.ui.components.ForpetPrimaryButton
import com.forpet.app.ui.components.ForpetSecondaryButton
import com.forpet.app.ui.components.ForpetTopBar
import com.forpet.app.ui.components.StatusPill
import com.forpet.app.ui.components.SyncErrorBanner
import com.forpet.app.ui.theme.ForpetSpacing
import com.forpet.app.ui.theme.LocalForpetColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PetsScreen(
    state: ForpetAppState,
    onBack: () -> Unit,
    onSavePet: (Pet, onSuccess: () -> Unit) -> Unit,
    onDeletePet: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val vmOwner = LocalViewModelStoreOwner.current
    val vm: ForpetViewModel? = vmOwner?.let { viewModel(viewModelStoreOwner = it) }
    val semantic = LocalForpetColors.current
    var editingPet by remember { mutableStateOf<Pet?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Pet?>(null) }
    var expandedPetId by remember { mutableStateOf<String?>(null) }
    var qrPet by remember { mutableStateOf<Pet?>(null) }
    var showReviewBanner by remember { mutableStateOf(PlayReviewPromptHelper.shouldShow(context)) }
    val cachedSnapshot = remember(state.pets.isEmpty(), state.petsError) {
        OfflinePetCache.load(context)
    }
    val showingOfflineCopy = state.pets.isEmpty() && state.petsError != null && cachedSnapshot.pets.isNotEmpty()
    val displayedPets = if (showingOfflineCopy) cachedSnapshot.pets else state.pets
    val ownerName = state.profile?.name?.takeIf { it.isNotBlank() } ?: cachedSnapshot.ownerName
    val ownerPhone = state.profile?.phone?.takeIf { it.isNotBlank() } ?: cachedSnapshot.ownerPhone

    LaunchedEffect(state.authUser?.uid, state.pets, state.petsError, state.profile?.name, state.profile?.phone) {
        if (state.authUser != null && state.petsError == null) {
            OfflinePetCache.save(
                context = context,
                pets = state.pets,
                ownerName = state.profile?.name.orEmpty(),
                ownerPhone = state.profile?.phone.orEmpty(),
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ForpetTopBar(title = "My pets", onBack = onBack)

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = ForpetSpacing.lg, vertical = ForpetSpacing.md),
            verticalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
        ) {
            state.petsError?.let { err ->
                item(key = "pets-sync-error") {
                    SyncErrorBanner(
                        message = if (showingOfflineCopy) {
                            "$err Showing your offline emergency copy."
                        } else {
                            err
                        },
                        onRetry = { vm?.retryUserListeners() },
                    )
                }
            }

            if (showReviewBanner) {
                item(key = "play-review-banner") {
                    ForpetCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.StarOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Finding forpet helpful?", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            }
                            Text(
                                "A quick Play Store review helps more Hyderabad pet parents discover forpet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ForpetPrimaryButton(
                                    text = "Rate app",
                                    onClick = {
                                        showReviewBanner = false
                                        PlayReviewPromptHelper.markRatedAndOpenStore(context)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                ForpetSecondaryButton(
                                    text = "Later",
                                    onClick = {
                                        showReviewBanner = false
                                        PlayReviewPromptHelper.markDismissed(context)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            if (displayedPets.isEmpty() && state.petsError == null) {
                item {
                    ForpetEmptyState(
                        Icons.Outlined.Pets,
                        "No pets added yet",
                        message = "Add a companion to keep vaccine reminders, microchip info and a QR collar tag together.",
                        showPetDuo = true,
                    )
                }
            } else if (displayedPets.isNotEmpty()) {
                items(displayedPets, key = { it.id }) { pet ->
                    val vacStatus = Formatters.vaccineStatus(pet.vaccineDueDate)
                    val expanded = expandedPetId == pet.id
                    val portrait by animateDpAsState(if (expanded) 128.dp else 48.dp, spring(.78f, 400f), label = "Pet portrait")
                    ForpetCard(modifier = Modifier.pressMotion(tilt = true)) {
                        Column(verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
                            ) {
                                // Keep the actions accessible even on small screens.
                                ForpetPhotoAvatar(
                                    photoDataUrl = pet.photoDataUrl,
                                    fallbackIcon = Icons.Outlined.Pets,
                                    tintIndex = 1,
                                    size = portrait,
                                    iconSize = portrait / 2,
                                    cornerRadius = portrait / 2,
                                    modifier = Modifier.clickable(onClickLabel = "Toggle portrait") {
                                        expandedPetId = if (expanded) null else pet.id
                                    },
                                    contentDescription = pet.name,
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ForpetSpacing.xs)) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
                                    ) {
                                        Text(pet.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                        if (pet.age.isNotBlank()) {
                                            StatusPill(pet.age, semantic.completedFg, semantic.completedBg)
                                        }
                                    }
                                    Text(
                                        text = listOf(pet.type, pet.breed, pet.weightKg.takeIf { it.isNotBlank() }?.let { "$it kg" })
                                            .filterNotNull().filter { it.isNotBlank() }.joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            runCatching {
                                                PetHealthPdfHelper.exportAndShare(
                                                context = context,
                                                pet = pet,
                                                ownerName = ownerName,
                                                ownerPhone = ownerPhone,
                                                )
                                            }.onSuccess {
                                                if (PlayReviewPromptHelper.recordPositiveMoment(context)) {
                                                    showReviewBanner = true
                                                }
                                            }.onFailure {
                                                android.widget.Toast.makeText(
                                                    context,
                                                    "Could not create the PDF. Please try again.",
                                                    android.widget.Toast.LENGTH_SHORT,
                                                ).show()
                                            }
                                        }
                                    },
                                ) {
                                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = "Export vet PDF", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { qrPet = pet }) {
                                    Icon(Icons.Outlined.QrCode2, contentDescription = "QR ID tag", tint = MaterialTheme.colorScheme.primary)
                                }
                                if (!showingOfflineCopy) {
                                    IconButton(onClick = { editingPet = pet; showEditor = true }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit pet")
                                    }
                                    IconButton(onClick = { pendingDelete = pet }) {
                                        Icon(Icons.Outlined.Delete, contentDescription = "Delete pet", tint = semantic.danger)
                                    }
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            runCatching {
                                                PetHealthPdfHelper.exportAndShareCareHandover(
                                                context = context,
                                                pet = pet,
                                                ownerName = ownerName,
                                                ownerPhone = ownerPhone,
                                                )
                                            }.onSuccess {
                                                if (PlayReviewPromptHelper.recordPositiveMoment(context)) {
                                                    showReviewBanner = true
                                                }
                                            }.onFailure {
                                                android.widget.Toast.makeText(
                                                    context,
                                                    "Could not create the PDF. Please try again.",
                                                    android.widget.Toast.LENGTH_SHORT,
                                                ).show()
                                            }
                                        }
                                    },
                                ) {
                                    Icon(Icons.Outlined.Share, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(4.dp))
                                    Text("Care handover PDF")
                                }
                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            runCatching {
                                                PetHealthPdfHelper.exportAndShareCollarSheet(
                                                context = context,
                                                pet = pet,
                                                ownerName = ownerName,
                                                ownerPhone = ownerPhone,
                                                )
                                            }.onSuccess {
                                                if (PlayReviewPromptHelper.recordPositiveMoment(context)) {
                                                    showReviewBanner = true
                                                }
                                            }.onFailure {
                                                android.widget.Toast.makeText(
                                                    context,
                                                    "Could not create the PDF. Please try again.",
                                                    android.widget.Toast.LENGTH_SHORT,
                                                ).show()
                                            }
                                        }
                                    },
                                ) {
                                    Icon(Icons.Outlined.Print, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(4.dp))
                                    Text("4-up QR sheet")
                                }
                            }

                            val dewormDue = remember(pet.id, showEditor) { PetReminderHelper.getDewormingDueDate(context, pet.id) }
                            val dewormStatus = remember(dewormDue) { Formatters.vaccineStatus(dewormDue) }
                            if (pet.behaviorTags.isNotEmpty() || vacStatus != VaccineStatus.NONE || dewormStatus != VaccineStatus.NONE) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (vacStatus == VaccineStatus.OVERDUE) {
                                        StatusPill("Vaccine overdue", semantic.declinedFg, semantic.declinedBg)
                                    } else if (vacStatus == VaccineStatus.DUE_SOON) {
                                        StatusPill("Vaccine due soon", semantic.waitingFg, semantic.waitingBg)
                                    } else if (vacStatus == VaccineStatus.UP_TO_DATE) {
                                        StatusPill("Vaccines OK", semantic.confirmedFg, semantic.confirmedBg)
                                    }
                                    if (dewormStatus == VaccineStatus.OVERDUE) {
                                        StatusPill("Deworming overdue", semantic.declinedFg, semantic.declinedBg)
                                    } else if (dewormStatus == VaccineStatus.DUE_SOON) {
                                        StatusPill("Deworming due soon", semantic.waitingFg, semantic.waitingBg)
                                    }
                                    pet.behaviorTags.forEach { tag ->
                                        StatusPill(tag, semantic.completedFg, semantic.completedBg)
                                    }
                                }
                            }

                            val details = buildList {
                                if (pet.age.isNotBlank()) add("Age: ${pet.age}")
                                if (pet.allergies.isNotBlank()) add("Allergies: ${pet.allergies}")
                                if (pet.microchipNumber.isNotBlank()) add("Chip: ${pet.microchipNumber}")
                                if (pet.lastVaccineName.isNotBlank() || pet.vaccineDueDate.isNotBlank()) {
                                    add("Vaccine: ${listOf(pet.lastVaccineName, pet.vaccineDueDate.takeIf { it.isNotBlank() }?.let { "due $it" }).filterNotNull().filter { it.isNotBlank() }.joinToString(" ")}")
                                }
                                if (dewormDue.isNotBlank()) add("Deworming due: $dewormDue")
                                if (pet.notes.isNotBlank()) add(pet.notes)
                            }
                            if (details.isNotEmpty()) {
                                Text(
                                    text = details.joinToString("\n"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            if (pet.emergencyVetPhone.isNotBlank()) {
                                TextButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(pet.emergencyVetPhone)}")),
                                            )
                                        }.onFailure {
                                            android.widget.Toast.makeText(
                                                context,
                                                "No dialer app available on this device.",
                                                android.widget.Toast.LENGTH_SHORT,
                                            ).show()
                                        }
                                    },
                                ) {
                                    Icon(Icons.Outlined.Phone, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("Emergency vet: ${pet.emergencyVetName.ifBlank { pet.emergencyVetPhone }}")
                                }
                            }
                        }
                    }
                }
            }
            item {
                ForpetPrimaryButton(
                    text = "Add pet",
                    icon = Icons.Outlined.Add,
                    onClick = {
                        editingPet = Pet()
                        showEditor = true
                    },
                )
            }
        }
    }

    // Pet QR ID Tag Modal
    qrPet?.let { pet ->
        val qrContent = remember(pet, ownerName, ownerPhone) {
            ShareCardHelper.buildPetQrPayload(pet, ownerName, ownerPhone)
        }
        val qrBitmap = remember(qrContent) { QrCodeHelper.generate(qrContent, 512) }

        ModalBottomSheet(
            onDismissRequest = { qrPet = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ForpetSpacing.xl)
                    .padding(bottom = ForpetSpacing.xxl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
            ) {
                Text("${pet.name}'s QR Collar Tag", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
                Text(
                    "Scan this code to view ${pet.name}'s safety details, allergies, microchip ID, and emergency contact.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                if (qrBitmap != null) {
                    Image(
                        bitmap = qrBitmap,
                        contentDescription = "Pet QR Code",
                        modifier = Modifier
                            .size(220.dp)
                            .clip(RoundedCornerShape(18.dp)),
                    )
                }
                if (pet.microchipNumber.isNotBlank()) {
                    Text("Microchip: ${pet.microchipNumber}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ForpetSecondaryButton(
                        text = "Share card",
                        icon = Icons.Outlined.Share,
                        onClick = {
                            scope.launch {
                                runCatching { ShareCardHelper.sharePetQrCard(context, pet, ownerName, ownerPhone) }
                                    .onFailure {
                                        android.widget.Toast.makeText(
                                            context,
                                            "Could not share the card. Please try again.",
                                            android.widget.Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    ForpetSecondaryButton(
                        text = "Print 4-up PDF",
                        icon = Icons.Outlined.Print,
                        onClick = {
                            scope.launch {
                                runCatching {
                                    PetHealthPdfHelper.exportAndShareCollarSheet(context, pet, ownerName, ownerPhone)
                                }.onSuccess {
                                    if (PlayReviewPromptHelper.recordPositiveMoment(context)) {
                                        showReviewBanner = true
                                    }
                                }.onFailure {
                                    android.widget.Toast.makeText(
                                        context,
                                        "Could not create the PDF. Please try again.",
                                        android.widget.Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                ForpetPrimaryButton(
                    text = "Done",
                    onClick = { qrPet = null },
                )
            }
        }
    }

    val currentEditingPet = editingPet
    if (showEditor && currentEditingPet != null) {
        val target = currentEditingPet
        var name by remember(target.id) { mutableStateOf(target.name) }
        var type by remember(target.id) { mutableStateOf(target.type.ifBlank { "Dog" }) }
        var breed by remember(target.id) { mutableStateOf(target.breed) }
        var age by remember(target.id) { mutableStateOf(target.age) }
        var weightKg by remember(target.id) { mutableStateOf(target.weightKg) }
        var allergies by remember(target.id) { mutableStateOf(target.allergies) }
        var microchip by remember(target.id) { mutableStateOf(target.microchipNumber) }
        var tags by remember(target.id) { mutableStateOf(target.behaviorTags) }
        var vetName by remember(target.id) { mutableStateOf(target.emergencyVetName) }
        var vetPhone by remember(target.id) { mutableStateOf(target.emergencyVetPhone) }
        var vacName by remember(target.id) { mutableStateOf(target.lastVaccineName) }
        var vacDue by remember(target.id) { mutableStateOf(target.vaccineDueDate) }
        var dewormDue by remember(target.id) { mutableStateOf(PetReminderHelper.getDewormingDueDate(context, target.id)) }
        var notes by remember(target.id) { mutableStateOf(target.notes) }
        var photoDataUrl by remember(target.id) { mutableStateOf(target.photoDataUrl) }
        var isEncodingPhoto by remember(target.id) { mutableStateOf(false) }
        var photoError by remember(target.id) { mutableStateOf<String?>(null) }
        var error by remember { mutableStateOf<String?>(null) }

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

        val colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = semantic.input,
            focusedContainerColor = semantic.input,
            unfocusedBorderColor = semantic.border,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
        )

        ModalBottomSheet(
            onDismissRequest = { showEditor = false },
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
                    text = if (target.id.isBlank()) "Add pet" else "Edit pet",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
                ) {
                    ForpetPhotoAvatar(
                        photoDataUrl = photoDataUrl,
                        fallbackIcon = Icons.Outlined.Pets,
                        tintIndex = 1,
                        size = 64.dp,
                        iconSize = 30.dp,
                        cornerRadius = 32.dp,
                        contentDescription = name.ifBlank { "Pet photo" },
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            ForpetSecondaryButton(
                                text = when {
                                    isEncodingPhoto -> "Processing..."
                                    photoDataUrl.isNotBlank() -> "Change photo"
                                    else -> "Add photo"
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
                OutlinedTextField(name, { name = it; error = null }, label = { Text("Name") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(type, { type = it; error = null }, label = { Text("Type") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.weight(1f))
                    OutlinedTextField(weightKg, { weightKg = it }, label = { Text("Weight (kg)") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(breed, { breed = it }, label = { Text("Breed") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.weight(1f))
                    OutlinedTextField(age, { age = it }, label = { Text("Age") }, placeholder = { Text("2 years") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.weight(1f))
                }
                Text("Behavior tags", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PetBehaviorTagOptions.forEach { option ->
                        val selected = option in tags
                        FilterChip(
                            selected = selected,
                            onClick = {
                                tags = if (selected) tags - option else (tags + option).take(6)
                            },
                            label = { Text(option) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        )
                    }
                }
                OutlinedTextField(allergies, { allergies = it }, label = { Text("Allergies (optional)") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(microchip, { microchip = it }, label = { Text("Microchip number (optional)") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(vacName, { vacName = it }, label = { Text("Last vaccine") }, placeholder = { Text("Rabies") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.weight(1f))
                    OutlinedTextField(vacDue, { vacDue = it }, label = { Text("Due (YYYY-MM-DD)") }, placeholder = { Text("2027-03-15") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.weight(1f))
                }
                val todayIst = remember { LocalDate.now(Formatters.HYDERABAD_ZONE) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("1 mo" to 1L, "6 mo" to 6L, "1 yr" to 12L).forEach { (label, months) ->
                        val presetDate = todayIst.plusMonths(months).toString()
                        FilterChip(
                            selected = vacDue.trim() == presetDate,
                            onClick = { vacDue = presetDate; error = null },
                            label = { Text("Vaccine +$label") },
                        )
                    }
                }
                OutlinedTextField(
                    dewormDue,
                    { dewormDue = it },
                    label = { Text("Deworming due (optional, YYYY-MM-DD)") },
                    placeholder = { Text("2027-02-01") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = colors,
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("1 mo" to 1L, "3 mo" to 3L).forEach { (label, months) ->
                        val presetDate = todayIst.plusMonths(months).toString()
                        FilterChip(
                            selected = dewormDue.trim() == presetDate,
                            onClick = { dewormDue = presetDate; error = null },
                            label = { Text("Deworm +$label") },
                        )
                    }
                }
                Text(
                    "Confirm exact schedule with your vet. Local reminders notify you 7 days before and on the due date.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(vetName, { vetName = it }, label = { Text("Emergency vet") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.weight(1f))
                    OutlinedTextField(vetPhone, { vetPhone = it }, label = { Text("Vet phone") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes (optional)") }, minLines = 2, shape = RoundedCornerShape(14.dp), colors = colors, modifier = Modifier.fillMaxWidth())
                error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = semantic.danger) }
                Spacer(Modifier.height(2.dp))
                ForpetPrimaryButton(
                    text = "Save pet",
                    enabled = !state.isBusy && !isEncodingPhoto,
                    loading = state.isBusy || isEncodingPhoto,
                    loadingText = if (isEncodingPhoto) "Preparing photo…" else "Saving…",
                    onClick = {
                        val trimmedDue = vacDue.trim()
                        val trimmedDeworm = dewormDue.trim()
                        val dateRegex = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
                        when {
                            name.trim().isEmpty() -> error = "Please enter your pet's name."
                            type.trim().isEmpty() -> error = "Please enter your pet's type."
                            trimmedDue.isNotEmpty() && !dateRegex.matches(trimmedDue) ->
                                error = "Vaccine due date must be YYYY-MM-DD."
                            trimmedDeworm.isNotEmpty() && !dateRegex.matches(trimmedDeworm) ->
                                error = "Deworming due date must be YYYY-MM-DD."
                            else -> {
                                val updatedPet = target.copy(
                                    name = name, type = type, breed = breed, age = age, notes = notes,
                                    weightKg = weightKg, allergies = allergies, microchipNumber = microchip,
                                    behaviorTags = tags, emergencyVetName = vetName, emergencyVetPhone = vetPhone,
                                    lastVaccineName = vacName, vaccineDueDate = trimmedDue,
                                    photoDataUrl = photoDataUrl,
                                )
                                if (vm != null) {
                                    vm.savePetWithId(updatedPet) { savedId ->
                                        PetReminderHelper.setDewormingDueDate(context, savedId, trimmedDeworm)
                                        PetReminderHelper.scheduleForPet(
                                            context = context,
                                            pet = updatedPet.copy(id = savedId),
                                            dewormingDueDate = trimmedDeworm,
                                        )
                                        showEditor = false
                                    }
                                } else {
                                    onSavePet(updatedPet) { showEditor = false }
                                }
                            }
                        }
                    },
                )
            }
        }
    }

    pendingDelete?.let { pet ->
        ConfirmDialog(
            title = "Delete ${pet.name}?",
            description = "Past bookings will keep a snapshot of your pet details.",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = {
                PetReminderHelper.cancelForPet(context, pet.id)
                PetReminderHelper.setDewormingDueDate(context, pet.id, "")
                pendingDelete = null
                onDeletePet(pet.id)
            },
            onDismiss = { pendingDelete = null },
        )
    }
}
