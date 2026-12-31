package com.forpet.app.ui.components

import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.forpet.app.core.format.Formatters
import com.forpet.app.core.media.ImageHelper
import com.forpet.app.data.model.BookingStatus
import com.forpet.app.data.model.Pet
import com.forpet.app.data.model.ProviderSummary
import com.forpet.app.data.model.ServiceItem
import com.forpet.app.data.model.ServiceType
import com.forpet.app.ui.theme.ForpetColors
import com.forpet.app.ui.theme.ForpetElevation
import com.forpet.app.ui.theme.ForpetRadius
import com.forpet.app.ui.theme.ForpetSpacing
import com.forpet.app.ui.theme.LocalForpetColors

enum class ForpetTab(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
) {
    EXPLORE("Explore", Icons.Outlined.Explore, Icons.Filled.Explore),
    BOOKINGS("Bookings", Icons.Outlined.CalendarMonth, Icons.Filled.CalendarMonth),
    ACCOUNT("Account", Icons.Outlined.Person, Icons.Filled.Person),
}

@Composable
fun ForpetTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = if (onBack != null) 4.dp else 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Start,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = ForpetSpacing.xs, end = ForpetSpacing.md),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (action != null) {
                Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) { action() }
            }
        } else {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (action != null) action()
        }
    }
}

@Composable
fun ForpetBottomBar(
    selectedTab: ForpetTab,
    pendingRequestsCount: Int = 0,
    onSelect: (ForpetTab) -> Unit,
) {
    val semantic = LocalForpetColors.current
    val feedback = LocalHapticFeedback.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = ForpetElevation.low,
        shadowElevation = ForpetElevation.high,
    ) {
        Column {
            HorizontalDivider(color = semantic.border, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(top = ForpetSpacing.sm, bottom = ForpetSpacing.sm)
                    .tabIndicator(selectedTab.ordinal, ForpetTab.entries.size),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                ForpetTab.entries.forEach { tab ->
                    val selected = tab == selectedTab
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .semantics { this.selected = selected }
                            .clickable {
                                if (!selected) feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(tab)
                            }
                            .padding(vertical = ForpetSpacing.xs),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(64.dp)
                                .height(32.dp)
                                .clip(RoundedCornerShape(22.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.icon,
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp).selectionPop(selected, 1),
                            )
                            if (tab == ForpetTab.BOOKINGS && pendingRequestsCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(end = 6.dp)
                                        .heightIn(min = 18.dp)
                                        .clip(CircleShape)
                                        .background(semantic.waitingFg)
                                        .padding(horizontal = 5.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (pendingRequestsCount > 99) "99+" else pendingRequestsCount.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = semantic.onWarning,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(ForpetSpacing.xs))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ForpetAvatar(
    icon: ImageVector,
    tintIndex: Int,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    iconSize: Dp = 24.dp,
    cornerRadius: Dp = 16.dp,
) {
    val semantic = LocalForpetColors.current
    val (bg, fg) = semantic.categoryTints[tintIndex.mod(semantic.categoryTints.size)]
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun ForpetPhotoAvatar(
    photoDataUrl: String,
    fallbackIcon: ImageVector,
    tintIndex: Int,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    iconSize: Dp = 24.dp,
    cornerRadius: Dp = 16.dp,
    contentDescription: String? = null,
) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = photoDataUrl) {
        value = if (photoDataUrl.isNotBlank()) ImageHelper.decodeDataUrl(photoDataUrl) else null
    }
    val decoded = bitmap
    if (decoded != null) {
        Image(
            bitmap = decoded,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(cornerRadius)),
        )
    } else {
        ForpetAvatar(
            icon = fallbackIcon,
            tintIndex = tintIndex,
            modifier = modifier,
            size = size,
            iconSize = iconSize,
            cornerRadius = cornerRadius,
        )
    }
}

@Composable
fun ForpetCoverPhoto(
    photoDataUrl: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    height: Dp = 180.dp,
    cornerRadius: Dp = ForpetRadius.md,
) {
    if (photoDataUrl.isBlank()) return
    val semantic = LocalForpetColors.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = photoDataUrl) {
        value = ImageHelper.decodeDataUrl(photoDataUrl)
    }
    val shape = RoundedCornerShape(cornerRadius)
    val decoded = bitmap
    if (decoded != null) {
        Image(
            bitmap = decoded,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .clip(shape),
        )
    } else {
        // Reserve layout space while the base64 JPEG decodes to prevent layout jumps.
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .clip(shape)
                .background(semantic.input),
        )
    }
}

@Composable
fun CategoryPill(
    text: String,
    tintIndex: Int,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalForpetColors.current
    val (bg, fg) = semantic.categoryTints[tintIndex.mod(semantic.categoryTints.size)]
    Text(
        text = text,
        color = fg,
        style = MaterialTheme.typography.labelSmall,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = ForpetSpacing.xs),
    )
}

@Composable
fun StatusPill(
    text: String,
    fg: Color,
    bg: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = ForpetSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.xs),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(12.dp),
            )
        }
        Text(
            text = text,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
        )
    }
}

@Composable
fun BookingStatusPill(status: BookingStatus, modifier: Modifier = Modifier) {
    val s = LocalForpetColors.current
    val (fg, bg, icon) = when (status) {
        BookingStatus.WAITING -> Triple(s.warning, s.warningContainer, Icons.Outlined.Schedule)
        BookingStatus.CONFIRMED -> Triple(s.success, s.successContainer, Icons.Outlined.CheckCircle)
        BookingStatus.COMPLETED -> Triple(s.completedFg, s.completedBg, Icons.Outlined.TaskAlt)
        BookingStatus.DECLINED, BookingStatus.CANCELLED -> Triple(s.error, s.errorContainer, Icons.Outlined.Cancel)
    }
    StatusPill(text = status.label, fg = fg, bg = bg, icon = icon, modifier = modifier)
}

@Composable
fun ExamplePill(modifier: Modifier = Modifier) {
    val s = LocalForpetColors.current
    StatusPill(text = "Example", fg = s.exampleFg, bg = s.exampleBg, modifier = modifier)
}

@Composable
fun ForpetCard(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(15.dp),
    content: @Composable () -> Unit,
) {
    val semantic = LocalForpetColors.current
    val shape = RoundedCornerShape(ForpetRadius.md)
    val bgColor = if (selected) semantic.soft else MaterialTheme.colorScheme.surface
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else semantic.border
    val borderWidth = if (selected) 1.5.dp else 1.dp

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it },
        shape = shape,
        color = bgColor,
        border = BorderStroke(borderWidth, borderColor),
        shadowElevation = ForpetElevation.none,
    ) {
        Box(modifier = Modifier.padding(contentPadding)) {
            content()
        }
    }
}

@Composable
fun ProviderCard(
    provider: ProviderSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSaved: Boolean = false,
    onToggleSaved: (() -> Unit)? = null,
    distanceKm: Double? = null,
) {
    val semantic = LocalForpetColors.current
    val formattedDistance = Formatters.formatDistanceKm(distanceKm)
    val isOutOfService = !provider.isActive
    val (tintBg, tintColor) = semantic.categoryTints[provider.serviceType.tintIndex.mod(semantic.categoryTints.size)]
    val cardShape = RoundedCornerShape(22.dp)

    Surface(
        onClick = onClick,
        shape = cardShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (isOutOfService) 1.dp else 4.dp,
        border = BorderStroke(
            width = 1.dp,
            color = if (isOutOfService) {
                semantic.waitingFg.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
            },
        ),
        modifier = modifier
            .fillMaxWidth()
            .pressMotion(),
    ) {
        Column {
            // ── Hero banner area with cover photo or styled gradient placeholder ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(142.dp)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                tintColor.copy(alpha = if (isOutOfService) 0.14f else 0.28f),
                                tintColor.copy(alpha = if (isOutOfService) 0.06f else 0.12f),
                                MaterialTheme.colorScheme.primary.copy(alpha = if (isOutOfService) 0.05f else 0.16f),
                            ),
                        ),
                    ),
            ) {
                if (provider.photoDataUrl.isNotBlank()) {
                    ForpetCoverPhoto(
                        photoDataUrl = provider.photoDataUrl,
                        contentDescription = provider.businessName,
                        modifier = Modifier
                            .fillMaxSize()
                            .providerImage(provider.id),
                        height = 142.dp,
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.86f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = provider.serviceType.icon,
                            contentDescription = null,
                            tint = if (isOutOfService) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }

                // Subtle bottom scrim for readable floating chips
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = if (provider.photoDataUrl.isNotBlank()) 0.56f else 0.14f),
                                ),
                            ),
                        ),
                )

                // Top-left: Service category floating pill
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = provider.serviceType.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = provider.serviceType.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                // Top-right: Save heart button
                if (onToggleSaved != null) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp),
                    ) {
                        IconButton(
                            onClick = onToggleSaved,
                            modifier = Modifier.size(36.dp),
                        ) {
                            SavedMotion(isSaved) {
                                Icon(
                                    imageVector = if (isSaved) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = if (isSaved) "Remove from saved" else "Save provider",
                                    tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                // Bottom-left: Rating pill (when rated) or Example pill
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (provider.averageRating != null && provider.reviewCount > 0) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Star,
                                    contentDescription = null,
                                    tint = ForpetColors.AccentAmber,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "${"%.1f".format(provider.averageRating)} (${provider.reviewCount})",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    if (provider.isExample) {
                        ExamplePill()
                    } else if (!isOutOfService) {
                        StatusPill(
                            text = "Booking allowed",
                            fg = semantic.confirmedFg,
                            bg = semantic.confirmedBg,
                        )
                    }
                }

                // Bottom-right: Distance badge
                if (formattedDistance != null) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp),
                    ) {
                        Text(
                            text = formattedDistance,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            // ── Out-of-service banner (kept visible, never removed from list) ──
            if (isOutOfService) {
                Surface(
                    color = semantic.waitingBg,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = semantic.waitingFg,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "Not provider presently, it's out of service.",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = semantic.waitingFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // ── Card body ──
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = provider.businessName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (!isOutOfService && !provider.isExample) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = "Verified provider",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = provider.area,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (provider.description.isNotBlank()) {
                    Text(
                        text = provider.description.trim(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (!isOutOfService && !provider.isExample) {
                    Text(
                        text = "Request can be proceeded with · no guarantee of service until confirmed.",
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.confirmedFg,
                    )
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val priceText = provider.startingPriceInr
                    if (priceText != null && priceText > 0) {
                        Column {
                            Text(
                                text = "Starting from",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = Formatters.formatInr(priceText),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = if (isOutOfService) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                            )
                        }
                    } else {
                        Text(
                            text = "Pricing soon",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = if (isOutOfService) {
                            semantic.waitingBg
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = if (isOutOfService) "Out of service" else "View & book",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isOutOfService) {
                                    semantic.waitingFg
                                } else {
                                    MaterialTheme.colorScheme.onPrimary
                                },
                            )
                            if (!isOutOfService) {
                                Icon(
                                    imageVector = Icons.Outlined.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp),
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
fun ServiceOptionCard(
    service: ServiceItem,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val semantic = LocalForpetColors.current
    ForpetCard(selected = selected, onClick = onClick, contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .border(
                        width = if (selected) 6.dp else 1.8.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.secondary,
                        shape = CircleShape,
                    )
                    .background(if (selected) semantic.soft else Color.Transparent),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = service.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = Formatters.formatDuration(service.durationMinutes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = Formatters.formatInr(service.priceInr),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
fun SegmentedPillToggle(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalForpetColors.current
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .background(semantic.input)
            .padding(ForpetSpacing.xs),
    ) {
        items.forEachIndexed { index, label ->
            val active = index == selectedIndex
            val bgColor by animateColorAsState(
                targetValue = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                animationSpec = tween(durationMillis = 200),
                label = "pill_bg",
            )
            val fgColor by animateColorAsState(
                targetValue = if (active) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = tween(durationMillis = 200),
                label = "pill_fg",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(bgColor)
                    .clickable {
                        if (!active) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(index)
                    }
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = if (items.size >= 4) {
                        MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp)
                    } else {
                        MaterialTheme.typography.labelLarge
                    },
                    color = fgColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun FilterChipsRow(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalForpetColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
    ) {
        Spacer(modifier = Modifier.width(8.dp))
        items.forEachIndexed { index, label ->
            val active = index == selectedIndex
            Surface(
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .clickable { onSelect(index) },
                shape = RoundedCornerShape(24.dp),
                color = if (active) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surface,
                border = if (active) null else BorderStroke(1.dp, semantic.border),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = ForpetSpacing.lg, vertical = ForpetSpacing.sm),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
                        color = if (active) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
    }
}

@Composable
fun PetListCard(
    pet: Pet,
    selected: Boolean = false,
    onChoose: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    ForpetCard(
        selected = selected,
        onClick = onChoose,
        contentPadding = PaddingValues(14.dp),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ForpetPhotoAvatar(
                    photoDataUrl = pet.photoDataUrl,
                    fallbackIcon = Icons.Outlined.Pets,
                    tintIndex = 1,
                    size = 44.dp,
                    iconSize = 22.dp,
                    cornerRadius = 14.dp,
                    contentDescription = pet.name,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = pet.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = listOf(pet.type, pet.breed).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (onChoose != null && selected) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    if (onEdit != null) {
                        IconButton(onClick = onEdit, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Edit pet",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (onDelete != null) {
                        IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = "Delete pet",
                                tint = LocalForpetColors.current.danger,
                            )
                        }
                    }
                }
            }
            if (onChoose == null && (pet.age.isNotBlank() || pet.notes.isNotBlank())) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = listOf(pet.age, pet.notes).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun ForpetPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    loadingText: String? = null,
    icon: ImageVector? = null,
) {
    val semantic = LocalForpetColors.current
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp),
        shape = RoundedCornerShape(ForpetRadius.pill),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = semantic.input,
            disabledContentColor = MaterialTheme.colorScheme.secondary,
        ),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.secondary,
            )
            Spacer(modifier = Modifier.width(ForpetSpacing.sm))
            Text(text = loadingText ?: text, style = MaterialTheme.typography.labelLarge)
        } else {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(ForpetSpacing.sm))
            }
            Text(text = text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun ForpetSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        shape = RoundedCornerShape(ForpetRadius.pill),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.colorScheme.primary,
        ),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun ForpetDangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val danger = LocalForpetColors.current.danger
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        shape = RoundedCornerShape(ForpetRadius.pill),
        colors = ButtonDefaults.textButtonColors(contentColor = danger),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun ForpetEmptyState(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    tintIndex: Int = 1,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    showPuppy: Boolean = true,
    useCat: Boolean = false,
    showPetDuo: Boolean = false,
) {
    val semantic = LocalForpetColors.current
    val (bg, fg) = semantic.categoryTints[tintIndex.mod(semantic.categoryTints.size)]
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = ForpetSpacing.xl, horizontal = ForpetSpacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
    ) {
        val showMascot = showPuppy || useCat || showPetDuo
        Box(contentAlignment = Alignment.BottomEnd) {
            when {
                showPetDuo -> PetDuo()
                useCat -> Kitty(Modifier.size(94.dp), CatPose.Curious)
                showPuppy -> Puppy(Modifier.size(94.dp), PupPose.Curious)
            }
            Box(Modifier.size(if (showMascot) 32.dp else 52.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = fg, modifier = Modifier.size(if (showMascot) 18.dp else 26.dp))
            }
        }
        Spacer(modifier = Modifier.height(ForpetSpacing.xs))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        if (!message.isNullOrBlank()) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(ForpetSpacing.xs))
            ForpetSecondaryButton(
                text = actionLabel,
                onClick = onAction,
                modifier = Modifier.widthIn(min = 160.dp, max = 220.dp),
            )
        }
    }
}

@Composable
fun NoticeBanner(
    text: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalForpetColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ForpetRadius.sm))
            .background(semantic.soft)
            .padding(ForpetSpacing.md),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun ShimmerProviderCard(modifier: Modifier = Modifier) {
    val semantic = LocalForpetColors.current
    val transition = rememberInfiniteTransition(label = "shimmer")
    val xOffset by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmerX",
    )
    val brush = Brush.linearGradient(
        colors = listOf(semantic.input, MaterialTheme.colorScheme.surface, semantic.input),
        start = Offset(xOffset, 0f),
        end = Offset(xOffset + 320f, 0f),
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(114.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(brush),
    )
}

@Composable
fun ErrorRetryCard(
    title: String,
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ForpetCard(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.md),
            ) {
                Icon(
                    imageVector = Icons.Outlined.CloudOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ForpetPrimaryButton(text = "Retry", onClick = onRetry)
        }
    }
}

@Composable
fun SyncErrorBanner(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalForpetColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = semantic.declinedBg,
        border = BorderStroke(1.dp, semantic.danger.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = ForpetSpacing.md, vertical = ForpetSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
        ) {
            Icon(
                imageVector = Icons.Outlined.CloudOff,
                contentDescription = null,
                tint = semantic.danger,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRetry) {
                Text(
                    text = "Retry",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
fun NotificationPermissionPromptDialog(
    onAllow: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(
                imageVector = Icons.Outlined.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = "Stay updated on bookings & chat",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Text(
                text = "Allow notifications so you never miss booking confirmations, provider messages, cancellations, or pet vaccine reminders.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            TextButton(onClick = onAllow) {
                Text(
                    text = "Allow notifications",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Not now",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
    )
}

@Composable
fun EmailVerificationPromptDialog(
    email: String,
    onResend: () -> Unit,
    onCheckAgain: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Verify your email to book",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Text(
                text = "Open the verification link sent to $email, then tap \"I've verified\". Check your spam folder if you do not see the email.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            TextButton(onClick = onCheckAgain) {
                Text(
                    text = "I've verified",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onResend) {
                    Text(
                        text = "Resend link",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text(
                        text = "Close",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        },
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    description: String,
    confirmLabel: String,
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val semantic = LocalForpetColors.current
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
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = confirmLabel,
                    color = if (isDestructive) semantic.danger else MaterialTheme.colorScheme.primary,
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

val CountryCodes = listOf("+91" to "India (+91)", "+1" to "US/CA (+1)", "+44" to "UK (+44)", "+61" to "AU (+61)", "+971" to "UAE (+971)", "+65" to "SG (+65)")

@Composable
fun ForpetTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    isPassword: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.Sentences,
    autoCorrectEnabled: Boolean = true,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    minLines: Int = 1,
    errorText: String? = null,
) {
    val semantic = LocalForpetColors.current
    var passwordVisible by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { p -> { Text(p) } },
        enabled = enabled,
        singleLine = singleLine,
        minLines = minLines,
        isError = errorText != null,
        supportingText = errorText?.let { err -> { Text(err, color = semantic.danger) } },
        keyboardOptions = KeyboardOptions(
            capitalization = if (isPassword || keyboardType == KeyboardType.Email) {
                KeyboardCapitalization.None
            } else {
                capitalization
            },
            autoCorrectEnabled = if (isPassword || keyboardType == KeyboardType.Email) {
                false
            } else {
                autoCorrectEnabled
            },
            keyboardType = if (isPassword && !passwordVisible) KeyboardType.Password else keyboardType,
            imeAction = imeAction,
        ),
        keyboardActions = keyboardActions,
        visualTransformation = if (isPassword && !passwordVisible) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isPassword) {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff
                            else Icons.Outlined.Visibility,
                            contentDescription = if (passwordVisible) "Hide password" else "Show password",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else if (value.isNotEmpty() && singleLine) {
                    IconButton(onClick = { onValueChange("") }) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Clear",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        shape = RoundedCornerShape(ForpetRadius.sm),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = semantic.input,
            focusedContainerColor = semantic.input,
            errorContainerColor = semantic.input,
            unfocusedBorderColor = semantic.border,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            errorBorderColor = semantic.danger,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun PhoneFieldWithCountryCode(
    countryCode: String,
    onCountryCodeChange: (String) -> Unit,
    number: String,
    onNumberChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    errorText: String? = null,
) {
    val semantic = LocalForpetColors.current
    var expanded by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
            verticalAlignment = Alignment.Top,
        ) {
            Box {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = semantic.input,
                    border = BorderStroke(1.dp, if (errorText != null) semantic.danger else semantic.border),
                    modifier = Modifier
                        .padding(top = ForpetSpacing.sm)
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { expanded = true },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = ForpetSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.xs),
                    ) {
                        Text(
                            text = countryCode,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = "Choose country code",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                ) {
                    CountryCodes.forEach { (code, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                onCountryCodeChange(code)
                                expanded = false
                            },
                        )
                    }
                }
            }
            ForpetTextField(
                value = number,
                onValueChange = { raw ->
                    val cleaned = raw.filterIndexed { idx, ch ->
                        ch.isDigit() || ch == ' ' || ch == '-' || (ch == '+' && idx == 0)
                    }
                    onNumberChange(cleaned)
                },
                label = "Phone number",
                placeholder = "Enter mobile number",
                keyboardType = KeyboardType.Phone,
                errorText = errorText,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
