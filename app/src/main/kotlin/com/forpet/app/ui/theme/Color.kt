package com.forpet.app.ui.theme

import androidx.compose.ui.graphics.Color

// Exact design tokens from the user's Figma Make export (Light & Dark)
object ForpetColors {
    // Light Mode
    val LightBg = Color(0xFFFCFAF5)
    val LightSurface = Color(0xFFFFFFFF)
    val LightBorder = Color(0xFFEAE0D2)
    val LightInput = Color(0xFFEFECE6)
    val LightPrimary = Color(0xFF005A5B)
    val LightOnPrimary = Color(0xFFFFFFFF)
    val LightContainer = Color(0xFF99F0EE)
    val LightOnContainer = Color(0xFF002020)
    val LightSecondary = Color(0xFF556F6D)
    val LightText = Color(0xFF1D2020)
    val LightMuted = Color(0xFF3F4847)
    val LightSoft = Color(0xFFE8F6F3)
    val LightMint = Color(0xFFD9F5EF)
    val LightLine = Color(0xFFDCE3E0)
    val LightDanger = Color(0xFFA62C2C)

    // Dark Mode
    val DarkBg = Color(0xFF111414)
    val DarkSurface = Color(0xFF1A2020)
    val DarkBorder = Color(0xFF2A3636)
    val DarkInput = Color(0xFF263030)
    val DarkPrimary = Color(0xFF80CBC4)
    val DarkOnPrimary = Color(0xFF003737)
    val DarkContainer = Color(0xFF004F4F)
    val DarkOnContainer = Color(0xFF99F0EE)
    val DarkSecondary = Color(0xFFB1C9C7)
    val DarkText = Color(0xFFEFECE6)
    val DarkMuted = Color(0xFFC3C7C6)
    val DarkSoft = Color(0xFF163232)
    val DarkMint = Color(0xFF15413E)
    val DarkLine = Color(0xFF344241)
    val DarkDanger = Color(0xFFFFABAB)

    // Status pills (Light)
    // Darkened waiting fg from #B45309 (4.31:1) to #9A4306 (5.67:1) to pass WCAG AA on #FCEBD9
    val LightWaitingFg = Color(0xFF9A4306)
    val LightOnWaitingFg = Color(0xFFFFFFFF)
    val LightWaitingBg = Color(0xFFFCEBD9)
    val LightConfirmedFg = Color(0xFF166534)
    val LightConfirmedBg = Color(0xFFD8F3E5)
    val LightCompletedFg = Color(0xFF005A5B)
    val LightCompletedBg = Color(0xFFD6F0EE)
    val LightDeclinedFg = Color(0xFFA62C2C)
    val LightDeclinedBg = Color(0xFFFBE4E4)
    val LightExampleFg = Color(0xFF8D530F)
    val LightExampleBg = Color(0xFFFBEFD9)

    // Status pills (Dark)
    val DarkWaitingFg = Color(0xFFFFBE83)
    val DarkOnWaitingFg = Color(0xFF2B1805)
    val DarkWaitingBg = Color(0xFF472D16)
    val DarkConfirmedFg = Color(0xFF96E7AF)
    val DarkConfirmedBg = Color(0xFF163A2A)
    val DarkCompletedFg = Color(0xFF99F0EE)
    val DarkCompletedBg = Color(0xFF004F4F)
    val DarkDeclinedFg = Color(0xFFFFA8A8)
    val DarkDeclinedBg = Color(0xFF4C2424)
    val DarkExampleFg = Color(0xFFFFD18A)
    val DarkExampleBg = Color(0xFF43311A)

    // Ornament accents
    val AccentAmber = Color(0xFFD97736)
    val StarAmber = Color(0xFFE4A04C)
    val StarLavender = Color(0xFFBA93DE)

    // Category tints (Light bg/fg, Dark bg/fg) matching Figma Make tint0..tint5
    val CategoryTintsLight = listOf(
        Color(0xFFEEE6FC) to Color(0xFF7143A3), // Grooming
        Color(0xFFDBF3E7) to Color(0xFF206746), // Walking
        Color(0xFFFFE9D9) to Color(0xFF96461E), // Boarding
        Color(0xFFE1EDFF) to Color(0xFF305E9C), // Vet
        Color(0xFFFAE4ED) to Color(0xFFA03A66), // Training
        Color(0xFFDBF2F2) to Color(0xFF17585C), // Sitting
    )
    val CategoryTintsDark = listOf(
        Color(0xFF33264A) to Color(0xFFD8BFFF), // Grooming
        Color(0xFF1B3A2C) to Color(0xFF9BE7C1), // Walking
        Color(0xFF452A1B) to Color(0xFFFFC8A2), // Boarding
        Color(0xFF1D324E) to Color(0xFFAECBFF), // Vet
        Color(0xFF452234) to Color(0xFFFFB8D5), // Training
        Color(0xFF18383A) to Color(0xFF9BE4E8), // Sitting
    )
}
