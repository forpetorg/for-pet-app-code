package com.forpet.app.ui.onboarding

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.forpet.app.ui.components.ForpetLogo
import com.forpet.app.ui.components.ForpetPrimaryButton
import com.forpet.app.ui.components.ForpetSecondaryButton
import com.forpet.app.ui.theme.ForpetSpacing
import com.forpet.app.ui.theme.LocalForpetColors
import kotlinx.coroutines.launch

private data class WalkthroughPage(
    val badge: String,
    val title: String,
    val description: String,
    val highlights: List<String>,
    val icon: ImageVector,
    val tintIndex: Int,
)

private val Pages = listOf(
    WalkthroughPage(
        badge = "37+ Hyderabad places",
        title = "Trusted care right near you",
        description = "Discover local groomers, walkers, vets, boarding & trainers — plus curated 24/7 emergency clinics across Hyderabad on the map.",
        highlights = listOf("Live distance sorting", "Road-based directions", "Offline map support"),
        icon = Icons.Outlined.Search,
        tintIndex = 1,
    ),
    WalkthroughPage(
        badge = "Privacy-first booking",
        title = "Book open slots with confidence",
        description = "Pick a service, open time, and pet. Providers confirm before anything is locked, and your phone stays private until confirmed.",
        highlights = listOf("No hidden charges", "Real-time slot protection", "In-app chat & alerts"),
        icon = Icons.Outlined.CalendarMonth,
        tintIndex = 2,
    ),
    WalkthroughPage(
        badge = "All pets in one place",
        title = "Keep every pet profile ready",
        description = "Save vaccine due dates, allergies, microchip numbers, emergency vet contacts, and a scannable QR collar tag in one place.",
        highlights = listOf("Vaccine reminders", "Allergy & vet notes", "Emergency QR collar tag"),
        icon = Icons.Outlined.Pets,
        tintIndex = 0,
    ),
)

@Composable
fun WalkthroughScreen(onFinish: () -> Unit) {
    val semantic = LocalForpetColors.current
    val pagerState = rememberPagerState(pageCount = { Pages.size })
    val scope = rememberCoroutineScope()
    val isFirst = pagerState.currentPage == 0
    val isLast = pagerState.currentPage == Pages.lastIndex

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = ForpetSpacing.lg, vertical = ForpetSpacing.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ForpetLogo(markSize = 30.dp)
            if (!isLast) {
                TextButton(onClick = onFinish) {
                    Text(
                        text = "Skip",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(48.dp))
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) { index ->
            val page = Pages[index]
            val (bg, fg) = semantic.categoryTints[page.tintIndex.mod(semantic.categoryTints.size)]

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ForpetSpacing.xs, vertical = ForpetSpacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                // Hero card so the opening page feels rich and intentional
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(bg.copy(alpha = 0.72f), MaterialTheme.colorScheme.surface),
                                ),
                            )
                            .padding(horizontal = ForpetSpacing.lg, vertical = ForpetSpacing.xl),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                            border = BorderStroke(1.dp, fg.copy(alpha = 0.18f)),
                        ) {
                            Text(
                                text = page.badge,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = fg,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(ForpetSpacing.lg))
                        Box(
                            modifier = Modifier
                                .size(112.dp)
                                .clip(CircleShape)
                                .background(bg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(84.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = page.icon,
                                    contentDescription = null,
                                    tint = fg,
                                    modifier = Modifier.size(44.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(ForpetSpacing.lg))
                        Text(
                            text = page.title,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(ForpetSpacing.sm))
                        Text(
                            text = page.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(ForpetSpacing.lg))
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            page.highlights.forEach { item ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.7f))
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = item,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Animated page indicator dots
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = ForpetSpacing.md),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(Pages.size) { index ->
                val active = index == pagerState.currentPage
                val width by animateDpAsState(
                    targetValue = if (active) 28.dp else 8.dp,
                    label = "walkthrough_dot_width",
                )
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .height(8.dp)
                        .width(width)
                        .clip(CircleShape)
                        .background(
                            if (active) MaterialTheme.colorScheme.primary else semantic.border,
                        ),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ForpetSpacing.sm),
        ) {
            if (!isFirst) {
                IconButton(
                    onClick = {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                    },
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surface),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Previous page",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            ForpetPrimaryButton(
                text = if (isLast) "Start exploring" else "Next",
                modifier = Modifier.weight(1f),
                onClick = {
                    if (isLast) {
                        onFinish()
                    } else {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    }
                },
            )
        }
        if (isLast) {
            Spacer(modifier = Modifier.height(ForpetSpacing.xs))
            ForpetSecondaryButton(
                text = "Browse from the start",
                onClick = {
                    scope.launch { pagerState.animateScrollToPage(0) }
                },
            )
        }
    }
}
