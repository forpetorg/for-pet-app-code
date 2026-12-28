package com.forpet.app.ui.account

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.forpet.app.ui.components.ForpetCard
import com.forpet.app.ui.components.ForpetLogo
import com.forpet.app.ui.components.ForpetMark
import com.forpet.app.ui.components.ForpetTopBar
import com.forpet.app.ui.theme.ForpetColors
import com.forpet.app.ui.theme.LocalForpetColors

@Composable
fun BrandScreen(onBack: () -> Unit) {
    val semantic = LocalForpetColors.current
    var chosen by remember { mutableIntStateOf(1) }
    val concepts = listOf(
        "Heart paw · S / C / P toe pads",
        "Ribbon face · Interlocking S–C–P",
        "fp · Three strokes & a heart",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ForpetTopBar(title = "Brand & Logo", onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = "Sohan, Sri Charan & Prem · Three founders, one paw.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            concepts.forEachIndexed { idx, title ->
                item(key = title) {
                    ForpetCard(selected = chosen == idx, onClick = { chosen = idx }) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = ForpetColors.LightBg,
                                    border = BorderStroke(1.dp, semantic.border),
                                ) {
                                    Box(
                                        modifier = Modifier.size(48.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        ForpetMark(size = 30.dp, variant = idx, color = ForpetColors.LightPrimary)
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = ForpetColors.LightPrimary,
                                ) {
                                    Box(
                                        modifier = Modifier.size(48.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        ForpetMark(size = 30.dp, variant = idx, color = ForpetColors.LightBg)
                                    }
                                }
                                ForpetLogo(variant = idx, markSize = 32.dp)
                            }
                        }
                    }
                }
            }
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Splash preview",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(ForpetColors.LightPrimary),
                    contentAlignment = Alignment.Center,
                ) {
                    ForpetLogo(variant = chosen, markSize = 44.dp, color = ForpetColors.LightBg)
                }
            }
        }
    }
}
