package com.forpet.app.ui.account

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
import androidx.compose.material.icons.outlined.QrCode2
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
import com.forpet.app.core.qr.QrCodeHelper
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
    var qrPet by remember { mutableStateOf<Pet?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ForpetTopBar(title = "My pets", onBack = onBack)

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            state.petsError?.let { err ->
                item(key = "pets-sync-error") {
                    SyncErrorBanner(
                        message = err,
                        onRetry = { vm?.retryUserListeners() },
                    )
                }
            }

            if (state.pets.isEmpty() && state.petsError == null) {
                item {
                    Text(
                        text = "No pets added yet. Add your dog, cat, or companion with vaccine reminders, microchip info, and a QR collar tag.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp),
                    )
                }
            } else if (state.pets.isNotEmpty()) {
                items(state.pets, key = { it.id }) { pet ->
                    val vacStatus = Formatters.vaccineStatus(pet.vaccineDueDate)
                    ForpetCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                // #24 Circular pet photo badge + age chip
                                ForpetPhotoAvatar(
                                    photoDataUrl = pet.photoDataUrl,
                                    fallbackIcon = Icons.Outlined.Pets,
                                    tintIndex = 1,
                                    size = 48.dp,
                                    iconSize = 24.dp,
                                    cornerRadius = 24.dp,
                                    contentDescription = pet.name,
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ForpetSpacing.xs)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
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
                                IconButton(onClick = { qrPet = pet }) {
                                    Icon(Icons.Outlined.QrCode2, contentDescription = "QR ID tag", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { editingPet = pet; showEditor = true }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit pet")
                                }
                                IconButton(onClick = { pendingDelete = pet }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Delete pet", tint = semantic.danger)
                                }
                            }

                            if (pet.behaviorTags.isNotEmpty() || vacStatus != VaccineStatus.NONE) {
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
                                        context.startActivity(
                                            Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(pet.emergencyVetPhone)}")),
                                        )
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
        val ownerPhone = state.profile?.phone.orEmpty()
        val qrContent = remember(pet, ownerPhone) {
            buildString {
                appendLine("FORPET ID TAG")
                appendLine("Pet: ${pet.name} (${pet.type}, ${pet.breed})")
                if (pet.allergies.isNotBlank()) appendLine("Allergies: ${pet.allergies}")
                if (pet.microchipNumber.isNotBlank()) appendLine("Microchip: ${pet.microchipNumber}")
                if (pet.emergencyVetPhone.isNotBlank()) appendLine("Vet: ${pet.emergencyVetName} ${pet.emergencyVetPhone}")
                if (ownerPhone.isNotBlank()) append("Owner: ${state.profile?.name.orEmpty()} $ownerPhone")
            }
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
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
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
                ForpetPrimaryButton(text = "Done", onClick = { qrPet = null })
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
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = if (target.id.isBlank()) "Add pet" else "Edit pet",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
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
                    onClick = {
                        val trimmedDue = vacDue.trim()
                        when {
                            name.trim().isEmpty() -> error = "Please enter your pet's name."
                            type.trim().isEmpty() -> error = "Please enter your pet's type."
                            trimmedDue.isNotEmpty() && !Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(trimmedDue) ->
                                error = "Due date must be YYYY-MM-DD."
                            else -> onSavePet(
                                target.copy(
                                    name = name, type = type, breed = breed, age = age, notes = notes,
                                    weightKg = weightKg, allergies = allergies, microchipNumber = microchip,
                                    behaviorTags = tags, emergencyVetName = vetName, emergencyVetPhone = vetPhone,
                                    lastVaccineName = vacName, vaccineDueDate = trimmedDue,
                                    photoDataUrl = photoDataUrl,
                                ),
                            ) { showEditor = false }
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
                pendingDelete = null
                onDeletePet(pet.id)
            },
            onDismiss = { pendingDelete = null },
        )
    }
}
