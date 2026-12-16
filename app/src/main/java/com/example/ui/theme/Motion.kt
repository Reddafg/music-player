package com.example.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * Tracks whether Android system reduced-motion / animator scale = 0 is active.
 */
val LocalReducedMotion = compositionLocalOf { false }

@Composable
fun ProvideMotionPreferences(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val reducedMotion = remember(context) {
        val scale = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        }.getOrDefault(1f)
        scale <= 0f
    }
    CompositionLocalProvider(LocalReducedMotion provides reducedMotion) {
        content()
    }
}

object PulseMotion {
    val EmphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val StandardEasing = FastOutSlowInEasing

    fun <T> quickSpring(reducedMotion: Boolean) = if (reducedMotion) {
        snap<T>()
    } else {
        spring<T>(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMedium
        )
    }

    fun <T> bouncySpring(reducedMotion: Boolean) = if (reducedMotion) {
        snap<T>()
    } else {
        spring<T>(
            dampingRatio = 0.52f,
            stiffness = Spring.StiffnessMediumLow
        )
    }

    fun <T> standardTween(reducedMotion: Boolean, durationMs: Int = 240) = if (reducedMotion) {
        snap<T>()
    } else {
        tween<T>(durationMillis = durationMs, easing = EmphasizedEasing)
    }

    fun <T> fastTween(reducedMotion: Boolean, durationMs: Int = 180) = if (reducedMotion) {
        snap<T>()
    } else {
        tween<T>(durationMillis = durationMs, easing = StandardEasing)
    }
}

/**
 * Hardware-accelerated subtle press scale animation (Draw phase via graphicsLayer, zero recompositions).
 */
fun Modifier.pressScale(
    pressed: Boolean,
    targetScale: Float = 0.96f
): Modifier = composed {
    val reducedMotion = LocalReducedMotion.current
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) targetScale else 1f,
        animationSpec = PulseMotion.quickSpring(reducedMotion),
        label = "press_scale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Hardware-accelerated clickable with subtle press feedback and ripple.
 */
fun Modifier.springClickable(
    enabled: Boolean = true,
    targetScale: Float = 0.97f,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    this
        .pressScale(pressed = pressed, targetScale = targetScale)
        .clickable(
            interactionSource = interactionSource,
            indication = androidx.compose.material3.ripple(),
            enabled = enabled,
            onClick = onClick
        )
}

/**
 * Subtle staggered entrance reveal for top-level / hero sections without delaying interaction.
 */
@Composable
fun AnimatedEntrance(
    delayMillis: Int = 0,
    content: @Composable () -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    if (reducedMotion) {
        content()
        return
    }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (delayMillis > 0) kotlinx.coroutines.delay(delayMillis.toLong())
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 220, easing = PulseMotion.EmphasizedEasing)
        )
    }
    Box(
        modifier = Modifier.graphicsLayer {
            val p = progress.value
            alpha = p
            translationY = (1f - p) * 18f
        }
    ) {
        content()
    }
}

/**
 * Lightweight Draw-phase shimmer brush for loading skeletons.
 */
@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp)
) {
    val reducedMotion = LocalReducedMotion.current
    val baseColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlightColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)

    if (reducedMotion) {
        Box(
            modifier = modifier
                .clip(shape)
                .background(baseColor)
        )
        return
    }

    val transition = rememberInfiniteTransition(label = "shimmer")
    val translateState = transition.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_x"
    )
    val shimmerColors = remember(highlightColor) {
        listOf(Color.Transparent, highlightColor, Color.Transparent)
    }

    Box(
        modifier = modifier
            .clip(shape)
            .drawWithCache {
                val width = size.width.coerceAtLeast(1f)
                val height = size.height.coerceAtLeast(1f)
                val bandHalfWidth = width * 0.4f
                onDrawBehind {
                    drawRect(color = baseColor)
                    val startX = translateState.value * width
                    val brush = Brush.linearGradient(
                        colors = shimmerColors,
                        start = Offset(startX - bandHalfWidth, 0f),
                        end = Offset(startX + bandHalfWidth, height)
                    )
                    drawRect(brush = brush)
                }
            }
    )
}

@Composable
fun HomeLoadingSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Quick action pills skeleton
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(3) {
                ShimmerBox(
                    modifier = Modifier
                        .width(106.dp)
                        .height(44.dp),
                    shape = RoundedCornerShape(20.dp)
                )
            }
        }
        // Horizontal carousel skeleton
        ShimmerBox(
            modifier = Modifier
                .width(170.dp)
                .height(24.dp),
            shape = RoundedCornerShape(8.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            repeat(3) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShimmerBox(
                        modifier = Modifier.size(138.dp),
                        shape = RoundedCornerShape(22.dp)
                    )
                    ShimmerBox(
                        modifier = Modifier
                            .width(110.dp)
                            .height(14.dp),
                        shape = RoundedCornerShape(6.dp)
                    )
                    ShimmerBox(
                        modifier = Modifier
                            .width(76.dp)
                            .height(12.dp),
                        shape = RoundedCornerShape(6.dp)
                    )
                }
            }
        }
        // Track rows skeleton
        ShimmerBox(
            modifier = Modifier
                .width(150.dp)
                .height(24.dp),
            shape = RoundedCornerShape(8.dp)
        )
        repeat(4) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ShimmerBox(
                    modifier = Modifier.size(54.dp),
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth(0.7f)
                            .height(15.dp),
                        shape = RoundedCornerShape(6.dp)
                    )
                    ShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth(0.45f)
                            .height(12.dp),
                        shape = RoundedCornerShape(6.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                ShimmerBox(
                    modifier = Modifier.size(28.dp),
                    shape = CircleShape
                )
            }
        }
    }
}
