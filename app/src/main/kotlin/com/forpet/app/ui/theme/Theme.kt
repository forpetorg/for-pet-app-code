package com.forpet.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class ForpetSemanticColors(
    val isDark: Boolean,
    val border: Color,
    val input: Color,
    val soft: Color,
    val mint: Color,
    val line: Color,
    val danger: Color,
    val waitingFg: Color,
    val onWaitingFg: Color,
    val waitingBg: Color,
    val confirmedFg: Color,
    val confirmedBg: Color,
    val completedFg: Color,
    val completedBg: Color,
    val declinedFg: Color,
    val declinedBg: Color,
    val exampleFg: Color,
    val exampleBg: Color,
    val categoryTints: List<Pair<Color, Color>>,
) {
    /** Semantic aliases derived from the forpet palette (focus, success, warning, error). */
    val focus: Color get() = completedFg
    val success: Color get() = confirmedFg
    val successContainer: Color get() = confirmedBg
    val warning: Color get() = waitingFg
    val onWarning: Color get() = onWaitingFg
    val warningContainer: Color get() = waitingBg
    val error: Color get() = declinedFg
    val errorContainer: Color get() = declinedBg
}

private val LightSemanticColors = ForpetSemanticColors(
    isDark = false,
    border = ForpetColors.LightBorder,
    input = ForpetColors.LightInput,
    soft = ForpetColors.LightSoft,
    mint = ForpetColors.LightMint,
    line = ForpetColors.LightLine,
    danger = ForpetColors.LightDanger,
    waitingFg = ForpetColors.LightWaitingFg,
    onWaitingFg = ForpetColors.LightOnWaitingFg,
    waitingBg = ForpetColors.LightWaitingBg,
    confirmedFg = ForpetColors.LightConfirmedFg,
    confirmedBg = ForpetColors.LightConfirmedBg,
    completedFg = ForpetColors.LightCompletedFg,
    completedBg = ForpetColors.LightCompletedBg,
    declinedFg = ForpetColors.LightDeclinedFg,
    declinedBg = ForpetColors.LightDeclinedBg,
    exampleFg = ForpetColors.LightExampleFg,
    exampleBg = ForpetColors.LightExampleBg,
    categoryTints = ForpetColors.CategoryTintsLight,
)

private val DarkSemanticColors = ForpetSemanticColors(
    isDark = true,
    border = ForpetColors.DarkBorder,
    input = ForpetColors.DarkInput,
    soft = ForpetColors.DarkSoft,
    mint = ForpetColors.DarkMint,
    line = ForpetColors.DarkLine,
    danger = ForpetColors.DarkDanger,
    waitingFg = ForpetColors.DarkWaitingFg,
    onWaitingFg = ForpetColors.DarkOnWaitingFg,
    waitingBg = ForpetColors.DarkWaitingBg,
    confirmedFg = ForpetColors.DarkConfirmedFg,
    confirmedBg = ForpetColors.DarkConfirmedBg,
    completedFg = ForpetColors.DarkCompletedFg,
    completedBg = ForpetColors.DarkCompletedBg,
    declinedFg = ForpetColors.DarkDeclinedFg,
    declinedBg = ForpetColors.DarkDeclinedBg,
    exampleFg = ForpetColors.DarkExampleFg,
    exampleBg = ForpetColors.DarkExampleBg,
    categoryTints = ForpetColors.CategoryTintsDark,
)

object ForpetSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

object ForpetRadius {
    val sm = 14.dp
    val md = 18.dp
    val lg = 24.dp
    val pill = 30.dp
}

object ForpetElevation {
    val none = 0.dp
    val low = 2.dp
    val medium = 4.dp
    val high = 8.dp
}

val LocalForpetColors = staticCompositionLocalOf { LightSemanticColors }

private val ForpetLightColorScheme = lightColorScheme(
    primary = ForpetColors.LightPrimary,
    onPrimary = ForpetColors.LightOnPrimary,
    primaryContainer = ForpetColors.LightContainer,
    onPrimaryContainer = ForpetColors.LightOnContainer,
    secondary = ForpetColors.LightSecondary,
    onSecondary = ForpetColors.LightOnPrimary,
    secondaryContainer = ForpetColors.LightSoft,
    onSecondaryContainer = ForpetColors.LightPrimary,
    background = ForpetColors.LightBg,
    onBackground = ForpetColors.LightText,
    surface = ForpetColors.LightSurface,
    onSurface = ForpetColors.LightText,
    surfaceVariant = ForpetColors.LightInput,
    onSurfaceVariant = ForpetColors.LightMuted,
    outline = ForpetColors.LightBorder,
    outlineVariant = ForpetColors.LightLine,
    error = ForpetColors.LightDanger,
    onError = Color.White,
)

private val ForpetDarkColorScheme = darkColorScheme(
    primary = ForpetColors.DarkPrimary,
    onPrimary = ForpetColors.DarkOnPrimary,
    primaryContainer = ForpetColors.DarkContainer,
    onPrimaryContainer = ForpetColors.DarkOnContainer,
    secondary = ForpetColors.DarkSecondary,
    onSecondary = ForpetColors.DarkOnPrimary,
    secondaryContainer = ForpetColors.DarkSoft,
    onSecondaryContainer = ForpetColors.DarkPrimary,
    background = ForpetColors.DarkBg,
    onBackground = ForpetColors.DarkText,
    surface = ForpetColors.DarkSurface,
    onSurface = ForpetColors.DarkText,
    surfaceVariant = ForpetColors.DarkInput,
    onSurfaceVariant = ForpetColors.DarkMuted,
    outline = ForpetColors.DarkBorder,
    outlineVariant = ForpetColors.DarkLine,
    error = ForpetColors.DarkDanger,
    onError = Color(0xFF420D0D),
)

private val ForpetShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun ForpetTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) ForpetDarkColorScheme else ForpetLightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalForpetColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ForpetTypography,
            shapes = ForpetShapes,
            content = content,
        )
    }
}
