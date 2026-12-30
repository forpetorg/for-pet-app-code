@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package com.forpet.app.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.*
import com.forpet.app.data.model.Booking
import com.forpet.app.data.model.BookingStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.*

private val LocalShared = staticCompositionLocalOf<SharedTransitionScope?> { null }
private val LocalRoute = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

@Composable
internal fun <T> MotionRoutes(
    current: T,
    bookings: List<Booking>,
    userId: String?,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    Box(modifier) {
        SharedTransitionLayout(Modifier.fillMaxSize()) {
            val shared = this
            AnimatedContent(
                targetState = current,
                transitionSpec = {
                    (fadeIn(tween(180)) + slideInHorizontally(tween(220)) { it / 16 }) togetherWith
                        (fadeOut(tween(150)) + slideOutHorizontally(tween(180)) { -it / 16 })
                },
                label = "routeTransition",
                modifier = Modifier.fillMaxSize(),
            ) { route ->
                CompositionLocalProvider(LocalShared provides shared, LocalRoute provides this) {
                    content(route)
                }
            }
        }
        key(userId) {
            ConfirmationNotice(bookings, Modifier.align(Alignment.TopCenter))
        }
    }
}

@Composable
internal fun Modifier.providerImage(id: String): Modifier {
    val scope = LocalShared.current ?: return this
    val route = LocalRoute.current ?: return this
    return with(scope) {
        sharedBounds(rememberSharedContentState("photo:$id"), route,
            boundsTransform = { _, _ -> tween(330) })
    }
}

@Composable
internal fun Modifier.pressMotion(tilt: Boolean = false): Modifier {
    var position by remember { mutableStateOf<Offset?>(null) }
    val strength = animateFloatAsState(if (position == null) 0f else 1f, spring(.74f, 650f), label = "Lift")
    val x = animateFloatAsState(position?.x ?: 0f, label = "Tilt X")
    val y = animateFloatAsState(position?.y ?: 0f, label = "Tilt Y")
    return graphicsLayer {
        scaleX = 1f - .018f * strength.value
        scaleY = scaleX
        shadowElevation = 8.dp.toPx() * strength.value
        shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp)
        translationY = -2.dp.toPx() * strength.value
        if (tilt) {
            cameraDistance = 22f * density
            rotationX = -5f * y.value
            rotationY = 5f * x.value
        }
    }.drawWithContent {
        drawContent()
        if (tilt && strength.value > 0f) {
            val center = Offset(size.width * (.5f + x.value * .5f), size.height * (.5f + y.value * .5f))
            drawRoundRect(Brush.radialGradient(listOf(Color.White.copy(.19f * strength.value), Color.Transparent),
                center, size.width * .5f), cornerRadius = CornerRadius(18.dp.toPx()))
        }
    }.pointerInput(tilt) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            try {
                position = Offset(down.position.x * 2 / size.width - 1, down.position.y * 2 / size.height - 1)
                waitForUpOrCancellation()
            } finally { position = null }
        }
    }
}

@Composable
internal fun Modifier.selectionPop(active: Boolean, variant: Int = 0): Modifier {
    var last by remember { mutableStateOf(active) }
    val f = remember { Animatable(1f) }
    LaunchedEffect(active) {
        val play = active && !last
        last = active
        if (play) {
            f.snapTo(0f)
            f.animateTo(1f, tween(380, easing = LinearEasing))
        } else f.snapTo(1f)
    }
    return graphicsLayer {
        val p = sin(f.value * PI.toFloat())
        val bounce = sin(f.value * 2 * PI.toFloat()) * p
        when (variant.mod(3)) {
            0 -> rotationZ = bounce * 22f
            1 -> translationY = -5.dp.toPx() * p
            2 -> rotationY = 34f * bounce
        }
        scaleX = 1f + p * .16f
        scaleY = scaleX
    }
}

@Composable
internal fun SavedMotion(saved: Boolean, content: @Composable () -> Unit) {
    val progress = remember { Animatable(1f) }
    var previous by remember { mutableStateOf(saved) }
    val feedback = LocalHapticFeedback.current
    LaunchedEffect(saved) {
        val pop = saved && !previous
        previous = saved
        if (pop) {
            feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            progress.snapTo(0f)
            progress.animateTo(1f, tween(480))
        } else progress.snapTo(1f)
    }
    Box(contentAlignment = Alignment.Center) {
        Box(Modifier.selectionPop(saved)) { content() }
        if (progress.value < 1f) repeat(5) { i ->
            Icon(Icons.Outlined.Pets, null, tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(9.dp).graphicsLayer {
                    val a = (i * 72 - 90) * PI / 180
                    val r = (10 + 17 * progress.value).dp.toPx()
                    translationX = r * cos(a).toFloat()
                    translationY = r * sin(a).toFloat()
                    rotationZ = i * 72f
                    alpha = 1f - progress.value
                })
        }
    }
}

@Composable
internal fun Modifier.tabIndicator(index: Int, count: Int): Modifier {
    val floating = animateFloatAsState(index.toFloat(), spring(.82f, 490f), label = "Current tab")
    val tint = MaterialTheme.colorScheme.primaryContainer
    val ink = MaterialTheme.colorScheme.onPrimaryContainer
    return drawBehind {
        val step = size.width / count
        val cx = (floating.value + .5f) * step
        val x = if (layoutDirection == LayoutDirection.Ltr) cx else size.width - cx
        val cy = 20.dp.toPx()
        val w = min(step, 64.dp.toPx())
        drawRoundRect(tint, Offset(x - w / 2, cy - 16.dp.toPx()), Size(w, 32.dp.toPx()), CornerRadius(20.dp.toPx()))
        val origin = Offset(x - w * .31f, cy)
        drawCircle(ink, 3.dp.toPx(), origin + Offset(0f, 2.dp.toPx()))
        for (i in -1..1) drawCircle(ink, 1.25.dp.toPx(), origin + Offset((i * 3).dp.toPx(), (-3 + abs(i)).dp.toPx()))
    }
}

@Composable
internal fun Modifier.newMessage(animate: Boolean): Modifier {
    val y = remember { Animatable(if (animate) 1f else 0f) }
    LaunchedEffect(Unit) { if (animate) y.animateTo(0f, spring(.82f, 500f)) }
    return graphicsLayer {
        translationY = 16.dp.toPx() * y.value
        alpha = (1f - y.value).coerceIn(0f, 1f)
    }
}

internal fun newlyConfirmed(bookings: List<Booking>, previous: Map<String, BookingStatus>): Booking? =
    bookings.firstOrNull { it.status == BookingStatus.CONFIRMED && previous[it.id] == BookingStatus.WAITING }

@Composable
private fun ConfirmationNotice(bookings: List<Booking>, modifier: Modifier = Modifier) {
    var previous by remember { mutableStateOf(bookings.associate { it.id to it.status }) }
    var confirmed by remember { mutableStateOf<Booking?>(null) }
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(bookings) {
        val changed = newlyConfirmed(bookings, previous)
        previous = bookings.associate { it.id to it.status }
        if (changed != null) {
            confirmed = changed
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        } else if (previous[confirmed?.id] != BookingStatus.CONFIRMED) confirmed = null
    }
    confirmed?.let { booking ->
        LaunchedEffect(booking.id) { delay(2600); confirmed = null }
        Surface(modifier.padding(12.dp), shape = MaterialTheme.shapes.large, shadowElevation = 5.dp) {
            Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                PawTrail()
                Text("Confirmed · " + booking.providerSnapshot.businessName,
                    style = MaterialTheme.typography.titleSmall, maxLines = 2)
            }
        }
    }
}

// Capture the outgoing palette once. Never duplicate the account screen or its effects.
internal class ThemeReveal {
    var origin = Offset.Zero
    var center = Offset.Zero
    var previous by mutableStateOf<ImageBitmap?>(null)
    val radius = Animatable(1f)
}

@Composable
internal fun rememberThemeReveal(selection: Any): ThemeReveal {
    val state = remember { ThemeReveal() }
    LaunchedEffect(selection) {
        if (state.previous != null) {
            try { state.radius.animateTo(1f, tween(390)) }
            finally { state.previous = null }
        }
    }
    LaunchedEffect(state.previous) {
        // Drop a captured frame even if a preference write fails.
        if (state.previous != null) {
            delay(1000)
            state.previous = null
        }
    }
    return state
}

@Composable
internal fun Modifier.themeSurface(state: ThemeReveal, layer: androidx.compose.ui.graphics.layer.GraphicsLayer): Modifier =
    onGloballyPositioned { state.origin = it.positionInRoot() }.drawWithContent {
        layer.record { this@drawWithContent.drawContent() }
        drawLayer(layer)
        state.previous?.let { old ->
            val r = size.maxDimension * 1.45f * state.radius.value
            val clip = Path().apply { addOval(Rect(state.center, r)) }
            clipPath(clip, ClipOp.Difference) { drawImage(old) }
        }
    }

@Composable
internal fun ThemeSwitch(
    labels: List<String>, selected: Int, state: ThemeReveal,
    layer: androidx.compose.ui.graphics.layer.GraphicsLayer, change: (Int) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var capturing by remember { mutableStateOf(false) }
    SegmentedPillToggle(labels, selected, { index ->
        if (index != selected && !capturing && state.previous == null) {
            capturing = true
            scope.launch {
                try {
                    coordinates?.takeIf { it.isAttached }?.let { c ->
                        state.center = c.positionInRoot() - state.origin + Offset(c.size.width * (index + .5f) / labels.size, c.size.height / 2f)
                    }
                    if (android.animation.ValueAnimator.areAnimatorsEnabled()) {
                        state.radius.snapTo(0f)
                        state.previous = runCatching { layer.toImageBitmap() }.getOrNull()
                    }
                    change(index)
                } finally { capturing = false }
            }
        }
    }, Modifier.onGloballyPositioned { coordinates = it })
}
