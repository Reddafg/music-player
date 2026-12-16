package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.PulseMotion
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs

private const val VISUALIZER_BAR_COUNT = 28

/**
 * 60/90/120Hz frame-synchronized audio spectrum visualizer.
 * Collects [spectrumFlow] internally and invalidates only the Draw phase of [Canvas]
 * so parent composables never recompose on audio frames.
 */
@Composable
fun SpectrumVisualizer(
    spectrumFlow: StateFlow<List<Float>>,
    isPlaying: Boolean,
    accentColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val targets = remember { FloatArray(VISUALIZER_BAR_COUNT) { 0.08f } }
    val smoothed = remember { FloatArray(VISUALIZER_BAR_COUNT) { 0.08f } }
    val peaks = remember { FloatArray(VISUALIZER_BAR_COUNT) { 0.1f } }
    var frameTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(spectrumFlow) {
        spectrumFlow.collect { latest ->
            for (i in 0 until VISUALIZER_BAR_COUNT) {
                targets[i] = latest.getOrElse(i) { 0.08f }.coerceIn(0.06f, 1f)
            }
        }
    }

    LaunchedEffect(isPlaying, reducedMotion) {
        if (reducedMotion) {
            for (i in 0 until VISUALIZER_BAR_COUNT) {
                val resting = if (isPlaying) 0.25f + ((i % 5) * 0.1f) else 0.08f
                smoothed[i] = resting
                peaks[i] = resting
            }
            frameTick++
            return@LaunchedEffect
        }

        var lastNanos = 0L
        var settledFrames = 0
        while (true) {
            withFrameNanos { frameNanos ->
                val dt = if (lastNanos == 0L) {
                    0.016f
                } else {
                    ((frameNanos - lastNanos).coerceIn(1_000_000L, 50_000_000L)) / 1_000_000_000f
                }
                lastNanos = frameNanos

                var maxDelta = 0f
                val attackRate = (dt * 24f).coerceAtMost(1f)
                val decayRate = (dt * 11f).coerceAtMost(1f)
                val peakFall = dt * 0.65f

                for (i in 0 until VISUALIZER_BAR_COUNT) {
                    val target = if (isPlaying) targets[i] else 0.07f
                    val current = smoothed[i]
                    val rate = if (target > current) attackRate else decayRate
                    val next = current + (target - current) * rate
                    smoothed[i] = next
                    maxDelta = maxOf(maxDelta, abs(target - next))

                    if (next >= peaks[i]) {
                        peaks[i] = next
                    } else {
                        peaks[i] = (peaks[i] - peakFall).coerceAtLeast(next)
                    }
                }
                frameTick++

                if (!isPlaying && maxDelta < 0.004f) {
                    settledFrames++
                } else {
                    settledFrames = 0
                }
            }
            if (!isPlaying && settledFrames >= 4) break
        }
    }

    val visualizerBrush = remember(accentColor, secondaryColor) {
        Brush.horizontalGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.92f),
                secondaryColor.copy(alpha = 0.96f),
                accentColor.copy(alpha = 0.88f)
            )
        )
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
    ) {
        // Read frameTick strictly in Draw phase to avoid Composition invalidation
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTick

        val totalWidth = size.width
        val totalHeight = size.height
        val slotWidth = totalWidth / VISUALIZER_BAR_COUNT
        val barWidth = (slotWidth * 0.56f).coerceIn(3.dp.toPx(), 9.dp.toPx())
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

        val baseAlpha = if (isPlaying) 0.94f else 0.34f
        val minBarHeight = 4.dp.toPx()

        for (i in 0 until VISUALIZER_BAR_COUNT) {
            val amplitude = smoothed[i].coerceIn(0.06f, 1f)
            val barHeight = (totalHeight * amplitude).coerceAtLeast(minBarHeight)
            val x = i * slotWidth + (slotWidth - barWidth) / 2f
            val y = (totalHeight - barHeight) / 2f

            drawRoundRect(
                brush = visualizerBrush,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = radius,
                alpha = baseAlpha
            )

            if (isPlaying && !reducedMotion) {
                val peakAmp = peaks[i].coerceIn(amplitude, 1f)
                val peakHeight = (totalHeight * peakAmp).coerceAtLeast(minBarHeight)
                val peakY = (totalHeight - peakHeight) / 2f
                if (peakHeight - barHeight > 2.dp.toPx()) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.72f),
                        radius = barWidth * 0.34f,
                        center = Offset(x + barWidth / 2f, peakY)
                    )
                }
            }
        }
    }
}

/**
 * Draw-phase vector morph between a Play triangle (progress = 0f) and two Pause bars (progress = 1f).
 */
@Composable
fun MorphPlayPauseIcon(
    isPlaying: Boolean,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val morph by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else PulseMotion.standardTween(false, 220),
        label = "play_pause_morph"
    )
    val leftPath = remember { Path() }
    val rightPath = remember { Path() }

    Canvas(modifier = modifier.size(26.dp)) {
        val w = size.width
        val h = size.height
        val p = morph.coerceIn(0f, 1f)

        fun mapX(fraction: Float): Float {
            val f = if (isRtl && p < 0.99f) lerp(1f - fraction, fraction, p) else fraction
            return w * f
        }

        // Left half: left triangle quad (p=0) -> left pause bar (p=1)
        val lLeft = mapX(lerp(0.24f, 0.21f, p))
        val lRight = mapX(lerp(0.55f, 0.40f, p))
        val lTopOuter = h * lerp(0.16f, 0.17f, p)
        val lTopInner = h * lerp(0.34f, 0.17f, p)
        val lBotOuter = h * lerp(0.84f, 0.83f, p)
        val lBotInner = h * lerp(0.66f, 0.83f, p)

        leftPath.reset()
        leftPath.moveTo(lLeft, lTopOuter)
        leftPath.lineTo(lRight, lTopInner)
        leftPath.lineTo(lRight, lBotInner)
        leftPath.lineTo(lLeft, lBotOuter)
        leftPath.close()

        // Right half: right triangle tip (p=0) -> right pause bar (p=1)
        val rLeft = mapX(lerp(0.54f, 0.60f, p))
        val rRight = mapX(lerp(0.84f, 0.79f, p))
        val rTopInner = h * lerp(0.34f, 0.17f, p)
        val rTopOuter = h * lerp(0.50f, 0.17f, p)
        val rBotInner = h * lerp(0.66f, 0.83f, p)
        val rBotOuter = h * lerp(0.50f, 0.83f, p)

        rightPath.reset()
        rightPath.moveTo(rLeft, rTopInner)
        rightPath.lineTo(rRight, rTopOuter)
        rightPath.lineTo(rRight, rBotOuter)
        rightPath.lineTo(rLeft, rBotInner)
        rightPath.close()

        drawPath(path = leftPath, color = tint)
        drawPath(path = rightPath, color = tint)

        // Subtle rounded stroke gives Samsung One UI soft rounded corners
        val stroke = Stroke(width = w * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(path = leftPath, color = tint, style = stroke)
        drawPath(path = rightPath, color = tint, style = stroke)
    }
}

/**
 * Favorite heart button with overshoot spring bounce and a soft radial burst when liked.
 */
@Composable
fun BouncyFavoriteButton(
    isFavorite: Boolean,
    contentDescription: String,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    inactiveTint: Color = Color.White,
    activeTint: Color = Color(0xFFFF4D79)
) {
    val reducedMotion = LocalReducedMotion.current
    val haptic = LocalHapticFeedback.current
    val scale = remember { Animatable(1f) }
    val ringProgress = remember { Animatable(0f) }
    var userTriggered by remember { mutableStateOf(false) }

    LaunchedEffect(isFavorite) {
        if (userTriggered && !reducedMotion) {
            if (isFavorite) {
                ringProgress.snapTo(0f)
                scale.snapTo(0.82f)
                scale.animateTo(
                    targetValue = 1.28f,
                    animationSpec = tween(110, easing = FastOutSlowInEasing)
                )
                scale.animateTo(
                    targetValue = 1f,
                    animationSpec = PulseMotion.bouncySpring(false)
                )
            } else {
                scale.snapTo(0.9f)
                scale.animateTo(1f, animationSpec = PulseMotion.quickSpring(false))
            }
            userTriggered = false
        }
    }

    LaunchedEffect(isFavorite, userTriggered) {
        if (userTriggered && isFavorite && !reducedMotion) {
            ringProgress.snapTo(0.05f)
            ringProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(360, easing = PulseMotion.EmphasizedEasing)
            )
            ringProgress.snapTo(0f)
        }
    }

    Box(
        modifier = modifier.minimumInteractiveComponentSize(),
        contentAlignment = Alignment.Center
    ) {
        if (!reducedMotion) {
            Canvas(modifier = Modifier.size(44.dp)) {
                val p = ringProgress.value
                if (p > 0.01f && p < 0.99f) {
                    drawCircle(
                        color = activeTint.copy(alpha = (1f - p) * 0.55f),
                        radius = (size.minDimension * 0.25f) + (size.minDimension * 0.3f * p),
                        style = Stroke(width = 2.5.dp.toPx() * (1f - p * 0.6f))
                    )
                }
            }
        }
        IconButton(
            onClick = {
                userTriggered = true
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onToggle()
            }
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = contentDescription,
                tint = if (isFavorite) activeTint else inactiveTint,
                modifier = Modifier
                    .size(28.dp)
                    .graphicsLayer {
                        val s = scale.value
                        scaleX = s
                        scaleY = s
                    }
            )
        }
    }
}

@Composable
fun MiniPlayingIndicator(
    isPlaying: Boolean,
    color: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current

    if (isPlaying && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "mini_eq")
        val b1State = transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(
                animation = tween(360, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "b1"
        )
        val b2State = transition.animateFloat(
            initialValue = 0.9f,
            targetValue = 0.3f,
            animationSpec = infiniteRepeatable(
                animation = tween(440, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "b2"
        )
        val b3State = transition.animateFloat(
            initialValue = 0.4f,
            targetValue = 0.85f,
            animationSpec = infiniteRepeatable(
                animation = tween(310, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "b3"
        )
        Canvas(modifier = modifier.size(18.dp)) {
            val barWidth = size.width / 5f
            val gap = barWidth * 0.7f
            val radius = CornerRadius(barWidth / 2f, barWidth / 2f)
            for (idx in 0..2) {
                val factor = when (idx) {
                    0 -> b1State.value
                    1 -> b2State.value
                    else -> b3State.value
                }
                val h = size.height * factor
                val x = idx * (barWidth + gap) + barWidth * 0.35f
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, size.height - h),
                    size = Size(barWidth, h),
                    cornerRadius = radius
                )
            }
        }
    } else {
        Canvas(modifier = modifier.size(18.dp)) {
            val barWidth = size.width / 5f
            val gap = barWidth * 0.7f
            val radius = CornerRadius(barWidth / 2f, barWidth / 2f)
            for (idx in 0..2) {
                val factor = when (idx) {
                    0 -> 0.45f
                    1 -> 0.72f
                    else -> 0.38f
                }
                val h = size.height * factor
                val x = idx * (barWidth + gap) + barWidth * 0.35f
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, size.height - h),
                    size = Size(barWidth, h),
                    cornerRadius = radius
                )
            }
        }
    }
}
