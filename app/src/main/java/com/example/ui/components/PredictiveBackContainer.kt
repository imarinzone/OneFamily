package com.example.ui.components

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Official Android / Material 3 Predictive Back interpolators:
 * - Standard Decelerate (`CubicBezierEasing(0f, 0f, 0f, 1f)`) for live gesture progress tracking.
 * - Emphasized Decelerate / Accelerate for commit screen transitions.
 */
val PredictiveBackStandardDecelerateEasing = CubicBezierEasing(0f, 0f, 0f, 1f)
val PredictiveBackEmphasizedDecelerateEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
val PredictiveBackEmphasizedAccelerateEasing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

/**
 * Native Android Material 3 shared-axis / activity transition for [androidx.compose.animation.AnimatedContent]:
 * - On back (`isPop = true`):
 *   - Previous page stays immediately visible in the background (`delayMillis = 0`), gently settling
 *     from 94% -> 100% scale and -14% -> 0% horizontal parallax.
 *   - Foreground popped page stays visually on top (`targetContentZIndex = -1f`) and glides smoothly
 *     off to the right while fading cleanly.
 * - On forward navigation (`isPop = false`):
 *   - Incoming screen slides cleanly in from the right on top (`targetContentZIndex = 1f`).
 *   - Previous screen shifts subtly left (-10%) and recedes slightly (95%) behind the new surface.
 */
fun predictiveBackContentTransform(isPop: Boolean): ContentTransform {
    return if (isPop) {
        val enter = slideInHorizontally(
            animationSpec = tween(
                durationMillis = 280,
                easing = PredictiveBackEmphasizedDecelerateEasing
            ),
            initialOffsetX = { fullWidth -> -(fullWidth * 0.14f).roundToInt() }
        ) + scaleIn(
            initialScale = 0.94f,
            animationSpec = tween(
                durationMillis = 280,
                easing = PredictiveBackEmphasizedDecelerateEasing
            )
        ) + fadeIn(
            initialAlpha = 0.70f,
            animationSpec = tween(
                durationMillis = 220,
                easing = PredictiveBackEmphasizedDecelerateEasing
            )
        )
        val exit = slideOutHorizontally(
            animationSpec = tween(
                durationMillis = 280,
                easing = PredictiveBackEmphasizedDecelerateEasing
            ),
            targetOffsetX = { fullWidth -> (fullWidth * 0.94f).roundToInt() }
        ) + fadeOut(
            animationSpec = tween(
                durationMillis = 200,
                delayMillis = 60,
                easing = PredictiveBackEmphasizedAccelerateEasing
            )
        )
        (enter togetherWith exit).apply {
            // Keep the exiting foreground page above the entering previous page underneath.
            targetContentZIndex = -1f
        }
    } else {
        val enter = slideInHorizontally(
            animationSpec = tween(
                durationMillis = 300,
                easing = PredictiveBackEmphasizedDecelerateEasing
            ),
            initialOffsetX = { fullWidth -> (fullWidth * 0.24f).roundToInt() }
        ) + fadeIn(
            initialAlpha = 0.20f,
            animationSpec = tween(
                durationMillis = 220,
                easing = PredictiveBackEmphasizedDecelerateEasing
            )
        )
        val exit = slideOutHorizontally(
            animationSpec = tween(
                durationMillis = 280,
                easing = PredictiveBackEmphasizedDecelerateEasing
            ),
            targetOffsetX = { fullWidth -> -(fullWidth * 0.10f).roundToInt() }
        ) + scaleOut(
            targetScale = 0.95f,
            animationSpec = tween(
                durationMillis = 280,
                easing = PredictiveBackEmphasizedDecelerateEasing
            )
        ) + fadeOut(
            targetAlpha = 0.40f,
            animationSpec = tween(
                durationMillis = 240,
                easing = PredictiveBackEmphasizedAccelerateEasing
            )
        )
        (enter togetherWith exit).apply {
            targetContentZIndex = 1f
        }
    }
}

/**
 * Wraps an in-app screen or sub-destination with live Android Predictive Back gesture preview:
 * - Intercepts back gesture progress via [PredictiveBackHandler] only when [enabled] is true.
 * - When [opaqueBackdrop] is true, wraps the foreground page in an opaque themed surface so it
 *   cleanly covers the underlying page during horizontal back/forward transitions.
 * - When [backgroundPreview] is supplied and a live predictive swipe is in progress, renders the
 *   previous page behind the shrinking/sliding foreground card (without duplicate test semantics).
 */
@Composable
fun PredictiveBackSurface(
    enabled: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    opaqueBackdrop: Boolean = false,
    backgroundPreview: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val resetScope = rememberCoroutineScope()
    val backProgress = remember { Animatable(0f) }
    val verticalOffsetPx = remember { Animatable(0f) }
    var swipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    var initialTouchY by remember { mutableFloatStateOf(Float.NaN) }

    LaunchedEffect(enabled) {
        if (!enabled) {
            backProgress.snapTo(0f)
            verticalOffsetPx.snapTo(0f)
            initialTouchY = Float.NaN
        }
    }

    PredictiveBackHandler(enabled = enabled) { progressFlow ->
        initialTouchY = Float.NaN
        try {
            progressFlow.collect { backEvent ->
                swipeEdge = backEvent.swipeEdge
                if (initialTouchY.isNaN()) {
                    initialTouchY = backEvent.touchY
                }
                val eased = PredictiveBackStandardDecelerateEasing.transform(
                    backEvent.progress.coerceIn(0f, 1f)
                )
                backProgress.snapTo(eased)
                verticalOffsetPx.snapTo(backEvent.touchY - initialTouchY)
            }
            onBack()
            resetScope.launch {
                backProgress.snapTo(0f)
                verticalOffsetPx.snapTo(0f)
            }
        } catch (e: CancellationException) {
            resetScope.launch {
                launch {
                    backProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
                }
                launch {
                    verticalOffsetPx.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
                }
            }
            throw e
        }
    }

    val progress = backProgress.value.coerceIn(0f, 1f)
    val scrimColor = if (progress > 0.001f) {
        MaterialTheme.colorScheme.scrim.copy(alpha = 0.22f * (1f - progress * 0.55f))
    } else {
        Color.Transparent
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (progress > 0.001f && backgroundPreview != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clearAndSetSemantics {}
                    .graphicsLayer {
                        val bgScale = 0.94f + 0.06f * progress
                        scaleX = bgScale
                        scaleY = bgScale
                        alpha = 0.72f + 0.28f * progress
                    }
            ) {
                AppDecoratedBackground(modifier = Modifier.fillMaxSize()) {
                    backgroundPreview()
                }
            }
        }

        if (progress > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrimColor)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (progress > 0.001f) {
                        val scale = 1f - 0.10f * progress
                        scaleX = scale
                        scaleY = scale

                        val marginPx = 8.dp.toPx()
                        val maxShiftX = ((size.width / 20f) - marginPx).coerceAtLeast(0f)
                        val direction = if (swipeEdge == BackEventCompat.EDGE_RIGHT) -1f else 1f
                        translationX = direction * maxShiftX * progress

                        val maxShiftY = ((size.height / 20f) - marginPx).coerceAtLeast(0f)
                        val rawDeltaY = verticalOffsetPx.value * 0.25f
                        translationY = if (maxShiftY > 0f) {
                            rawDeltaY.coerceIn(-maxShiftY, maxShiftY)
                        } else {
                            0f
                        }

                        shape = RoundedCornerShape(28.dp * progress)
                        clip = true
                        shadowElevation = 18.dp.toPx() * progress
                    }
                }
        ) {
            if (opaqueBackdrop) {
                AppDecoratedBackground(modifier = Modifier.fillMaxSize()) {
                    content()
                }
            } else {
                content()
            }
        }
    }
}
