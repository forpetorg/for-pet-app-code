package com.forpet.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.forpet.app.ui.theme.ForpetColors

/**
 * Exact "forpet" logo marks exported from the user's Figma Make design (Brand.tsx).
 * Variant 0: Heart paw with S / C / P toe pads (Sohan, Sri Charan & Prem).
 * Variant 1 (default): Ribbon face with interlocking S-C-P.
 * Variant 2: "fp" monogram with amber heart accent.
 */
@Composable
fun ForpetMark(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    variant: Int = 1,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    Canvas(modifier = modifier.size(size)) {
        val sx = this.size.width / 64f
        val sy = this.size.height / 64f
        withTransform({ scale(sx, sy, pivot = Offset.Zero) }) {
            when (variant) {
                1 -> {
                    val path = PathParser().parsePathString(
                        "M33 43C12 60 -4 33 9 12Q12 5 22 15C31 25 43 13 51 11C62 8 62 41 51 48C43 54 27 52 28 40S50 34 34 43M23 22C12 29 26 33 17 38M46 21Q36 24 44 30",
                    ).toPath()
                    drawPath(
                        path = path,
                        color = color,
                        style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
                2 -> {
                    val fpPath = PathParser().parsePathString(
                        "M15 48V22Q15 10 27 10M7 29H29V56M29 33C29 15 57 15 57 34S29 53 29 34",
                    ).toPath()
                    drawPath(
                        path = fpPath,
                        color = color,
                        style = Stroke(width = 8f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    val heartAccent = PathParser().parsePathString(
                        "M46 16Q33 5 41 4L46 6Q58 -1 53 10Z",
                    ).toPath()
                    drawPath(path = heartAccent, color = ForpetColors.AccentAmber)
                }
                else -> {
                    val toes = PathParser().parsePathString(
                        "M15 17C7 11 4 21 11 22S19 33 10 30M39 8C27 -1 21 23 36 19M47 31L51 16C64 14 61 31 49 25",
                    ).toPath()
                    drawPath(
                        path = toes,
                        color = color,
                        style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    val pad = PathParser().parsePathString(
                        "M12 45Q22 25 32 25T53 45C61 61 44 62 36 58Q32 56 28 58C15 64 4 58 12 45ZM32 51C29 48 21 43 25 39Q28 36 32 40Q36 36 39 39C43 43 35 48 32 51Z",
                    ).toPath().apply { fillType = PathFillType.EvenOdd }
                    drawPath(path = pad, color = color)
                }
            }
        }
    }
}

@Composable
fun ForpetLogo(
    modifier: Modifier = Modifier,
    variant: Int = 1,
    markSize: Dp = 36.dp,
    fontSize: TextUnit = 30.sp,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        ForpetMark(size = markSize, variant = variant, color = color)
        Text(
            text = "forpet",
            color = color,
            fontSize = fontSize,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-1.4).sp,
        )
    }
}

/**
 * Exact street/clinic/pet-store illustration from Figma Make's Explore banner (Street()).
 */
@Composable
fun StreetBannerIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.clipToBounds()) {
        val sx = size.width / 140f
        val sy = size.height / 105f
        withTransform({ scale(sx, sy, pivot = Offset.Zero) }) {
            // Hills
            drawPath(
                PathParser().parsePathString("M0 94Q25 48 57 59Q90 17 140 38V105H0").toPath(),
                color = Color(0xFFA8E3D6),
            )
            drawPath(
                PathParser().parsePathString("M5 98Q70 82 140 93V105H5").toPath(),
                color = Color(0xFF78C4A8),
            )
            // Clouds
            drawPath(
                PathParser().parsePathString("M18 26q0-5 6-5q4-11 12-2q8-1 8 7M81 16q2-4 7-4q6-10 11 0q6-1 6 4").toPath(),
                color = Color(0xFFFFFDF6),
            )
            val ink = Color(0xFF215F59)
            val outline = Stroke(width = 1.65f, join = StrokeJoin.Round, cap = StrokeCap.Round)

            // Vet Clinic
            val clinicWall = PathParser().parsePathString("M23 90V47L52 25L79 46V90Z").toPath()
            drawPath(clinicWall, color = Color(0xFFFFF8DB))
            drawPath(clinicWall, color = ink, style = outline)

            val clinicRoof = PathParser().parsePathString("M17 48L52 20L85 48L81 53L52 30L21 53Z").toPath()
            drawPath(clinicRoof, color = Color(0xFF459A87))
            drawPath(clinicRoof, color = ink, style = outline)

            val clinicDoor = PathParser().parsePathString("M45 90V68H61V90M30 63H39V75H30Z").toPath()
            drawPath(clinicDoor, color = Color(0xFF9FDBD7))
            drawPath(clinicDoor, color = ink, style = outline)

            val cross = PathParser().parsePathString("M53 43V57M46 50H60").toPath()
            drawPath(cross, color = Color(0xFFDC7038), style = Stroke(width = 5f, cap = StrokeCap.Round))

            // Pet Store
            val storeWall = PathParser().parsePathString("M70 90V56H121V90Z").toPath()
            drawPath(storeWall, color = Color(0xFFFFF7DE))
            drawPath(storeWall, color = ink, style = outline)

            val storeWindow = PathParser().parsePathString("M75 69H88V90H75ZM94 69H115V81H94Z").toPath()
            drawPath(storeWindow, color = Color(0xFF96D8D0))
            drawPath(storeWindow, color = ink, style = outline)

            val awning = PathParser().parsePathString(
                "M67 59L74 45H118L125 59Q121 68 114 60Q107 67 102 60Q96 67 90 60Q84 67 78 60Q71 67 67 59Z",
            ).toPath()
            drawPath(awning, color = Color(0xFFFFAC70))
            val awningStripes = PathParser().parsePathString(
                "M82 46L78 59Q84 66 90 59L91 46M100 46L102 59Q108 66 114 59L110 46",
            ).toPath()
            drawPath(awningStripes, color = Color(0xFFFFF5DB))
            drawPath(awning, color = ink, style = outline)

            // Bushes & Ground line
            val bushes = PathParser().parsePathString(
                "M12 90Q0 67 20 73Q24 57 32 76Q46 73 42 90ZM112 90Q104 77 120 74Q119 58 135 68V90Z",
            ).toPath()
            drawPath(bushes, color = Color(0xFF479D7D))
            drawPath(bushes, color = ink, style = outline)

            drawPath(PathParser().parsePathString("M5 90H140").toPath(), color = ink, style = outline)
        }
    }
}

/**
 * Four-point sparkle star used around the Provider Detail hero avatar in Figma Make.
 */
@Composable
fun SparkleStar(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.50f, 0f)
            lineTo(w * 0.63f, h * 0.38f)
            lineTo(w, h * 0.50f)
            lineTo(w * 0.63f, h * 0.62f)
            lineTo(w * 0.50f, h)
            lineTo(w * 0.37f, h * 0.62f)
            lineTo(0f, h * 0.50f)
            lineTo(w * 0.37f, h * 0.38f)
            close()
        }
        drawPath(path, color = color)
    }
}
