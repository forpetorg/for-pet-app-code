package com.forpet.app.ui.components

import android.animation.ValueAnimator
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.*

internal enum class PupPose { Peek, Curious, Chase, Stretch, Jump, Swipe }

@Composable
internal fun Puppy(
    modifier: Modifier = Modifier,
    pose: PupPose = PupPose.Peek,
    amount: () -> Float = { 0f },
) {
    val teal = MaterialTheme.colorScheme.primary
    val ink = Color(0xFF28211D)
    val ginger = Color(0xFFD98542)
    val fur = Color(0xFFFFD697)
    val cream = Color(0xFFFFF6E5)
    val clock = remember { Animatable(0f) }
    val arrival = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (pose == PupPose.Peek) arrival.animateTo(1f, spring(.75f, 340f))
    }
    var taps by remember { mutableIntStateOf(0) }
    val interactive = pose == PupPose.Peek || pose == PupPose.Curious
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(pose, taps) {
        if (!ValueAnimator.areAnimatorsEnabled()) {
            clock.snapTo(1f)
            return@LaunchedEffect
        }
        do {
            clock.snapTo(0f)
            clock.animateTo(1f, tween(if (pose == PupPose.Chase) 1450 else 1750, easing = LinearEasing))
            if (pose == PupPose.Peek) delay(4600L)
        } while (ValueAnimator.areAnimatorsEnabled() &&
            (pose == PupPose.Chase || pose == PupPose.Peek || pose == PupPose.Jump))
    }
    val touch = if (interactive) Modifier.clickable(onClickLabel = "Play with puppy") {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        taps++
    }.semantics { contentDescription = "Forpet puppy" } else Modifier
    Canvas(modifier.then(touch)) {
        val t = clock.value
        val v = amount().coerceIn(-1.5f, 1.5f)
        val phase = t * 2f * PI.toFloat()
        val chase = pose == PupPose.Chase
        val pull = pose == PupPose.Stretch
        val look = when (pose) {
            PupPose.Swipe -> v
            PupPose.Curious -> sin(phase)
            PupPose.Chase -> 0.8f
            else -> sin(phase) * .65f
        }
        val blink = (abs(t - .62f) * 24f).coerceIn(.08f, 1f)
        val hop = when (pose) {
            PupPose.Peek -> -52f * (1f - arrival.value)
            PupPose.Chase -> abs(sin(phase * 2f)) * 8f
            PupPose.Jump -> abs(sin(phase * 2f)) * 14f
            else -> 0f
        }
        val scale = min(size.width / (if (chase) 182f else 112f), size.height / 112f)
        fun oval(color: Color, x: Float, y: Float, rx: Float, ry: Float) =
            drawOval(color, Offset(x - rx, y - ry), Size(rx * 2f, ry * 2f))
        translate((size.width - (if (chase) 182 else 112) * scale) / 2, (size.height - 112 * scale) / 2) {
            scale(scale, scale, Offset.Zero) {
                if (chase) {
                    val bx = 147f - 20f * cos(phase)
                    oval(ink.copy(.12f), bx, 102f, 12f, 2f)
                    drawCircle(teal, 12f, Offset(bx, 89f - abs(sin(phase)) * 50f))
                    drawCircle(cream, 3f, Offset(bx - 4f, 85f - abs(sin(phase)) * 50f))
                }
                oval(ink.copy(.12f), 56f, 103f, 42f, 4f)
                translate(if (chase) 8f - 8f * cos(phase) else look * 4f, -hop) {
                    // Happy wagging tail peeking behind the puppy's body
                    val wagFreq = if (chase || pose == PupPose.Jump) 4f else 2f
                    val wagAngle = sin(phase * wagFreq) * (if (chase) 26f else 18f)
                    rotate(wagAngle, Offset(78f, 84f)) {
                        oval(ginger, 91f, 70f, 6.5f, 17f)
                        oval(cream, 93f, 57f, 4.5f, 6f)
                    }
                    oval(fur, 56f, 85f, 28f, 17f)
                    oval(teal, 56f, 81f, 28f, 9f)
                    drawCircle(Color(0xFFFFB638), 5f, Offset(56f, 91f))
                    val rise = if (pull) -v * 10 else 0f
                    translate(0f, rise) {
                        rotate(look * 13f, Offset(56f, 63f)) {
                            for (side in listOf(-1, 1)) {
                                val x = 56f + side * 35f
                                rotate(side * (-25f + sin(phase * 3) * 8f), Offset(x, 39f)) {
                                    oval(ginger, x, 39f, 14f, 28f)
                                }
                            }
                            oval(fur, 56f, 50f, 37f, 35f)
                            oval(cream, 56f, 57f, 10f, 24f)
                            oval(ginger, 72f, 44f, 13f, 18f)
                            for (s in listOf(-1, 1)) {
                                val x = 56f + s * 16f + look * 2f
                                oval(ink, x, 48f, 4.8f, 6f * blink)
                                if (blink > .7f) drawCircle(Color.White, 1.6f, Offset(x - 1f, 46f))
                                oval(Color(0xFFF7A184), 56f + s * 24f, 60f, 6f, 3f)
                            }
                            oval(Color(0xFFE76C64), 56f, 76f, 6f, 8f + sin(phase * 3f) * 2f)
                            oval(cream, 47f, 67f, 13f, 10f)
                            oval(cream, 65f, 67f, 13f, 10f)
                            oval(ink, 56f, 61f, 7f, 5f)
                            drawArc(ink, 10f, 160f, false, Offset(44f, 61f), Size(12f, 11f), style = Stroke(2f))
                            drawArc(ink, 10f, 160f, false, Offset(56f, 61f), Size(12f, 11f), style = Stroke(2f))
                        }
                    }
                    for (s in listOf(-1, 1)) {
                        val x = 56f + s * (22f + if (pull) v * 6 else 0f)
                        val y = 97f + if (chase) s * 4f * sin(phase * 2) else 0f
                        oval(cream, x, y, 12f, 8f)
                        for (i in listOf(-1, 1)) drawLine(ginger, Offset(x + i * 3f, y + 3f), Offset(x + i * 3f, y + 7f), 1.3f)
                    }
                }
            }
        }
    }
}

@Composable
internal fun PawTrail(logo: Boolean = false) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(620, easing = LinearEasing)) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(4) { i ->
            Icon(Icons.Outlined.Pets, null, tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp).graphicsLayer {
                    val p = (progress.value * 6 - i).coerceIn(0f, 1f)
                    rotationZ = if (i % 2 == 0) 60f else 98f
                    translationY = (if (i % 2 == 0) -6 else 6).dp.toPx()
                    alpha = p
                    scaleX = 1.5f - p * .5f
                    scaleY = scaleX
                })
        }
        Box(Modifier.graphicsLayer {
            alpha = (progress.value * 4 - 3).coerceIn(0f, 1f)
            scaleX = .7f + .3f * alpha
            scaleY = scaleX
        }) {
            if (logo) ForpetLogo(markSize = 34.dp, fontSize = 28.sp)
            else Icon(Icons.Outlined.Check, null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
internal fun PuppyLoader() {
    Column(horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Loading" }) {
        Puppy(Modifier.size(132.dp, 78.dp), PupPose.Chase)
        LinearProgressIndicator(Modifier.width(126.dp))
    }
}

internal enum class CatPose { Peek, Curious, Yarn, Blink, Wave }

@Composable
internal fun Kitty(
    modifier: Modifier = Modifier,
    pose: CatPose = CatPose.Peek,
) {
    val teal = MaterialTheme.colorScheme.primary
    val ink = Color(0xFF28211D)
    val coat = Color(0xFF556270)
    val stripe = Color(0xFF3E4A56)
    val cream = Color(0xFFFFF6E5)
    val pink = Color(0xFFF3A7A1)
    val yarnColor = Color(0xFFD98542)
    val clock = remember { Animatable(0f) }
    val arrival = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (pose == CatPose.Peek) arrival.animateTo(1f, spring(.72f, 320f))
    }
    var taps by remember { mutableIntStateOf(0) }
    val interactive = pose == CatPose.Peek || pose == CatPose.Curious || pose == CatPose.Wave
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(pose, taps) {
        if (!ValueAnimator.areAnimatorsEnabled()) {
            clock.snapTo(1f)
            return@LaunchedEffect
        }
        do {
            clock.snapTo(0f)
            clock.animateTo(
                1f,
                tween(if (pose == CatPose.Yarn) 1550 else 1900, easing = LinearEasing),
            )
            if (pose == CatPose.Peek || pose == CatPose.Blink) delay(3800L)
        } while (ValueAnimator.areAnimatorsEnabled() &&
            (pose == CatPose.Yarn || pose == CatPose.Peek || pose == CatPose.Blink || pose == CatPose.Wave))
    }
    val touch = if (interactive) Modifier.clickable(onClickLabel = "Pet the kitty") {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        taps++
    }.semantics { contentDescription = "Forpet kitty" } else Modifier

    Canvas(modifier.then(touch)) {
        val t = clock.value
        val phase = t * 2f * PI.toFloat()
        val playing = pose == CatPose.Yarn
        val waving = pose == CatPose.Wave
        val look = if (playing) 0.7f else sin(phase) * 0.75f
        val blink = (abs(t - 0.58f) * 22f).coerceIn(0.08f, 1f)
        val hop = when (pose) {
            CatPose.Peek -> -48f * (1f - arrival.value)
            CatPose.Yarn -> abs(sin(phase * 2f)) * 5f
            else -> 0f
        }
        val logicalW = if (playing) 182f else 112f
        val scale = min(size.width / logicalW, size.height / 112f)
        fun oval(color: Color, x: Float, y: Float, rx: Float, ry: Float) =
            drawOval(color, Offset(x - rx, y - ry), Size(rx * 2f, ry * 2f))

        translate((size.width - logicalW * scale) / 2f, (size.height - 112f * scale) / 2f) {
            scale(scale, scale, Offset.Zero) {
                // Ground shadow
                oval(ink.copy(0.12f), 56f, 103f, 40f, 4f)

                if (playing) {
                    val bx = 148f - 18f * cos(phase)
                    val by = 90f - abs(sin(phase)) * 34f
                    // Trailing yarn thread
                    val thread = Path().apply {
                        moveTo(86f, 94f)
                        quadraticTo(116f, 108f - abs(sin(phase)) * 12f, bx - 6f, by + 8f)
                    }
                    drawPath(
                        thread,
                        yarnColor.copy(alpha = 0.75f),
                        style = Stroke(width = 2.4f, cap = StrokeCap.Round),
                    )
                    oval(ink.copy(0.12f), bx, 102f, 12f, 2f)
                    drawCircle(yarnColor, 12.5f, Offset(bx, by))
                    // Yarn wrap arcs
                    drawArc(
                        cream.copy(0.55f),
                        phase * 40f,
                        120f,
                        false,
                        Offset(bx - 8f, by - 8f),
                        Size(16f, 16f),
                        style = Stroke(width = 1.8f, cap = StrokeCap.Round),
                    )
                    drawArc(
                        stripe.copy(0.4f),
                        phase * 40f + 160f,
                        110f,
                        false,
                        Offset(bx - 10f, by - 10f),
                        Size(20f, 20f),
                        style = Stroke(width = 1.6f, cap = StrokeCap.Round),
                    )
                }

                translate(if (playing) 6f - 4f * cos(phase) else look * 3f, -hop) {
                    // Gently swaying curled cat tail
                    val tailSway = sin(phase * if (playing) 2f else 1f) * 14f
                    val tailPath = Path().apply {
                        moveTo(80f, 88f)
                        cubicTo(
                            104f,
                            86f,
                            106f + tailSway * 0.4f,
                            56f,
                            92f + tailSway * 0.8f,
                            46f,
                        )
                    }
                    drawPath(
                        tailPath,
                        coat,
                        style = Stroke(width = 9f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    drawCircle(cream, 4.3f, Offset(92f + tailSway * 0.8f, 46f))

                    // Body + collar
                    oval(coat, 56f, 85f, 25f, 17f)
                    oval(cream, 56f, 89f, 13f, 12f)
                    oval(teal, 56f, 79f, 24f, 6.5f)
                    drawCircle(Color(0xFFFFB638), 4.5f, Offset(56f, 86f))

                    // Head with slight curious tilt
                    rotate(look * 10f, Offset(56f, 62f)) {
                        // Pointed cat ears with pink inner triangle
                        for (side in listOf(-1f, 1f)) {
                            val earTilt = side * (sin(phase * 2f) * 4f)
                            rotate(earTilt, Offset(56f + side * 22f, 36f)) {
                                val outerEar = Path().apply {
                                    moveTo(56f + side * 8f, 34f)
                                    lineTo(56f + side * 31f, 12f)
                                    lineTo(56f + side * 35f, 42f)
                                    close()
                                }
                                drawPath(outerEar, coat)
                                val innerEar = Path().apply {
                                    moveTo(56f + side * 14f, 32f)
                                    lineTo(56f + side * 28f, 19f)
                                    lineTo(56f + side * 30f, 37f)
                                    close()
                                }
                                drawPath(innerEar, pink)
                            }
                        }

                        // Round cat face
                        oval(coat, 56f, 50f, 35f, 29f)
                        // Subtle tabby forehead stripes
                        for (i in -1..1) {
                            drawLine(
                                stripe,
                                Offset(56f + i * 7f, 25f),
                                Offset(56f + i * 6f, 34f),
                                strokeWidth = 2.6f,
                                cap = StrokeCap.Round,
                            )
                        }
                        // Cream muzzle & rosy cheeks
                        oval(cream, 56f, 61f, 15f, 11f)
                        for (side in listOf(-1f, 1f)) {
                            oval(pink.copy(alpha = 0.7f), 56f + side * 22f, 57f, 5.5f, 3f)
                            // Eyes (amber-green tint with dark pupil & blink)
                            val ex = 56f + side * 15f + look * 1.8f
                            oval(Color(0xFF9EE0C2), ex, 47f, 6.2f, 6.5f * blink)
                            oval(ink, ex, 47f, 3.2f, 5.2f * blink)
                            if (blink > 0.65f) {
                                drawCircle(Color.White, 1.5f, Offset(ex - 1f, 45f))
                            }
                            // Whiskers
                            for (wy in listOf(-3f, 1f, 5f)) {
                                drawLine(
                                    cream.copy(alpha = 0.9f),
                                    Offset(56f + side * 22f, 59f + wy * 0.6f),
                                    Offset(56f + side * 40f, 58f + wy * 1.3f),
                                    strokeWidth = 1.6f,
                                    cap = StrokeCap.Round,
                                )
                            }
                        }
                        // Triangle nose & cute cat mouth
                        val nose = Path().apply {
                            moveTo(52f, 56f)
                            lineTo(60f, 56f)
                            lineTo(56f, 61f)
                            close()
                        }
                        drawPath(nose, pink)
                        drawArc(
                            ink,
                            10f,
                            160f,
                            false,
                            Offset(47f, 59f),
                            Size(9f, 8f),
                            style = Stroke(1.8f, cap = StrokeCap.Round),
                        )
                        drawArc(
                            ink,
                            10f,
                            160f,
                            false,
                            Offset(56f, 59f),
                            Size(9f, 8f),
                            style = Stroke(1.8f, cap = StrokeCap.Round),
                        )
                    }

                    // Front paws (right paw waves when Wave or bats when Yarn)
                    oval(cream, 39f, 97f, 10f, 7f)
                    if (waving || playing) {
                        val lift = if (waving) -18f + sin(phase * 3f) * 6f else -10f - abs(sin(phase * 2f)) * 12f
                        val reach = if (playing) 8f * abs(sin(phase)) else 0f
                        oval(cream, 74f + reach, 95f + lift, 10f, 7f)
                        oval(pink, 74f + reach, 94f + lift, 4f, 3f)
                    } else {
                        oval(cream, 73f, 97f, 10f, 7f)
                    }
                }
            }
        }
    }
}

@Composable
internal fun KittyLoader() {
    Column(horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Loading" }) {
        Kitty(Modifier.size(132.dp, 78.dp), CatPose.Yarn)
        LinearProgressIndicator(Modifier.width(126.dp))
    }
}

@Composable
internal fun PetDuo(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Bottom,
    ) {
        Puppy(Modifier.size(84.dp), PupPose.Curious)
        Kitty(Modifier.size(82.dp), CatPose.Wave)
    }
}

@Composable
internal fun TreatJar(points: Int) {
    // Each treat represents one completed visit. The exact balance stays beside the jar.
    val fill = remember { Animatable(0f) }
    LaunchedEffect(points) { fill.animateTo((points / 100f).coerceIn(0f, 1f), tween(450)) }
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(26.dp)) {
        val w = size.width / 26
        scale(w, w, Offset.Zero) {
            drawRoundRect(color, Offset(4f, 5f), Size(18f, 19f), CornerRadius(4f), style = Stroke(1.6f))
            drawRoundRect(color, Offset(5f, 1f), Size(16f, 4f), CornerRadius(1f))
            repeat(10) { i ->
                val r = (fill.value * 10 - i).coerceIn(0f, 1f)
                drawCircle(Color(0xFFCF7829), 1.45f * r, Offset(9.5f + i % 2 * 7f, 21f - i / 2 * 3.2f))
            }
        }
    }
}
