/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pokerlanka.mixora.R
import kotlinx.coroutines.launch

internal const val DOUBLE_TAP_SEEK_STEP_SECONDS = 5
internal const val DOUBLE_TAP_SEEK_STEP_MS = 5_000L
internal const val DOUBLE_TAP_SEEK_TIMEOUT_MS = 400L
internal const val SEEK_OVERLAY_DURATION_MS = 800L
internal const val SEEK_RESET_AFTER_FADE_MS = 400L
internal const val SEEK_ZONE_FRACTION = 1f / 3f

private const val SEEK_BACKDROP_SCRIM_ALPHA = 0.24f
private const val SEEK_RIPPLE_ALPHA = 0.15f
private const val SEEK_RIPPLE_PULSE_ALPHA = 0.28f
private const val CENTER_TAP_BACKING_ALPHA = 0.48f
private const val CENTER_TAP_HIGHLIGHT_ALPHA = 0.14f
private const val CENTER_TAP_INITIAL_SCALE = 0.82f
private const val CENTER_TAP_TARGET_SCALE = 1.12f
private const val CENTER_TAP_FADE_DELAY_MS = 100
private const val CENTER_TAP_FADE_DURATION_MS = 360
private val CenterTapCircleSize = 84.dp
private val CenterTapIconSize = 40.dp
private val ChevronTravel = 20.dp
private val ChevronSize = 26.dp

internal enum class ThumbnailTapZone { BACK, CENTER, FORWARD }

internal enum class SeekTapOutcome {
    NONE,
    TOGGLE_PLAY_PAUSE,
    SEEK_BACK,
    SEEK_FORWARD,
}

/** Maps a horizontal tap position to the left back, center play/pause, or right forward zone. */
internal fun thumbnailTapZoneOf(
    x: Float,
    width: Float,
    sideFraction: Float = SEEK_ZONE_FRACTION,
): ThumbnailTapZone =
    when {
        width <= 0f || sideFraction <= 0f -> ThumbnailTapZone.CENTER
        x < width * sideFraction -> ThumbnailTapZone.BACK
        x > width * (1f - sideFraction) -> ThumbnailTapZone.FORWARD
        else -> ThumbnailTapZone.CENTER
    }

/** Resolves whether a tap triggers play/pause, continues an active seek streak, or waits for a double tap. */
internal fun resolveSeekTap(
    zone: ThumbnailTapZone,
    pendingZone: ThumbnailTapZone?,
    isSeekBackActive: Boolean,
    isSeekForwardActive: Boolean,
): SeekTapOutcome =
    when (zone) {
        ThumbnailTapZone.CENTER -> SeekTapOutcome.TOGGLE_PLAY_PAUSE
        ThumbnailTapZone.BACK ->
            if (isSeekBackActive || pendingZone == ThumbnailTapZone.BACK) {
                SeekTapOutcome.SEEK_BACK
            } else {
                SeekTapOutcome.NONE
            }
        ThumbnailTapZone.FORWARD ->
            if (isSeekForwardActive || pendingZone == ThumbnailTapZone.FORWARD) {
                SeekTapOutcome.SEEK_FORWARD
            } else {
                SeekTapOutcome.NONE
            }
    }

/** Computes the clamped seek destination, building onto [pendingTargetMs] across rapid taps. */
internal fun computeSeekTargetMs(
    currentPositionMs: Long,
    pendingTargetMs: Long?,
    durationMs: Long?,
    deltaMs: Long,
    continuing: Boolean,
): Long {
    val base = if (continuing && pendingTargetMs != null) pendingTargetMs else currentPositionMs.coerceAtLeast(0L)
    val rawTarget = (base + deltaMs).coerceAtLeast(0L)
    val validDuration = durationMs?.takeIf { it > 0L }
    return if (validDuration != null) rawTarget.coerceAtMost(validDuration) else rawTarget
}

/**
 * MixTube-style double-tap seek indicator for the player thumbnail: a curved side ripple paired
 * with chasing double-chevron arrows and the accumulated seconds (`-5`, `+10`, etc.).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SeekAnimationOverlay(
    showSeekBack: Boolean,
    showSeekForward: Boolean,
    backSeekSeconds: Int,
    forwardSeekSeconds: Int,
    pulseKey: Int,
    modifier: Modifier = Modifier,
    zoneFraction: Float = SEEK_ZONE_FRACTION,
) {
    val fadeSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val backdropAlpha by animateFloatAsState(
        targetValue = if (showSeekBack || showSeekForward) SEEK_BACKDROP_SCRIM_ALPHA else 0f,
        animationSpec = fadeSpec,
        label = "seekBackdropAlpha",
    )

    // Force LTR so CenterStart/CenterEnd always map to physical left/right regardless of locale.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .drawBehind {
                    if (backdropAlpha > 0f) {
                        drawRect(Color.Black.copy(alpha = backdropAlpha))
                    }
                },
        ) {
            SeekZoneRipple(
                visible = showSeekBack,
                forward = false,
                pulseKey = pulseKey,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .fillMaxWidth(zoneFraction),
            )

            SeekZoneRipple(
                visible = showSeekForward,
                forward = true,
                pulseKey = pulseKey,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .fillMaxWidth(zoneFraction),
            )

            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .fillMaxWidth(zoneFraction),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedVisibility(
                    visible = showSeekBack,
                    enter = fadeIn(fadeSpec),
                    // Exit instantly when switching to forward (no overlap), otherwise fade normally.
                    exit = if (showSeekForward) fadeOut(snap()) else fadeOut(fadeSpec),
                ) {
                    SeekChevronLabel(forward = false, seconds = backSeekSeconds)
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .fillMaxWidth(zoneFraction),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedVisibility(
                    visible = showSeekForward,
                    enter = fadeIn(fadeSpec),
                    // Exit instantly when switching to backward (no overlap), otherwise fade normally.
                    exit = if (showSeekBack) fadeOut(snap()) else fadeOut(fadeSpec),
                ) {
                    SeekChevronLabel(forward = true, seconds = forwardSeekSeconds)
                }
            }
        }
    }
}

/**
 * The tinted curved zone that flashes behind a double-tap seek.
 *
 * Drawn as an oversized circle clipped to the zone so the outer edge sits flush against the border
 * while the inner edge bulges smoothly inward.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SeekZoneRipple(
    visible: Boolean,
    forward: Boolean,
    pulseKey: Int,
    modifier: Modifier = Modifier,
) {
    val rippleAlpha = remember { Animatable(0f) }
    val fadeSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    LaunchedEffect(visible, pulseKey) {
        if (visible) {
            rippleAlpha.snapTo(SEEK_RIPPLE_PULSE_ALPHA)
            rippleAlpha.animateTo(SEEK_RIPPLE_ALPHA, fadeSpec)
        } else {
            rippleAlpha.animateTo(0f, fadeSpec)
        }
    }

    Canvas(
        modifier = modifier.graphicsLayer { alpha = rippleAlpha.value },
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Smallest radius whose circle covers both corners on the outer edge without leaving gaps.
        val radius = w / 2f + (h * h) / (8f * w)
        val centerX = if (forward) radius else w - radius

        clipRect(left = 0f, top = 0f, right = w, bottom = h) {
            drawCircle(
                color = Color.White,
                radius = radius,
                center = Offset(centerX, h / 2f),
            )
        }
    }
}

@Composable
private fun SeekChevronLabel(
    forward: Boolean,
    seconds: Int,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "chevron")

    val progress =
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(800, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
            label = "chevronProgress",
        )

    val chevronModifier =
        Modifier.graphicsLayer {
            val value = progress.value
            val travel = ChevronTravel.toPx() * LinearOutSlowInEasing.transform(value)
            translationX = if (forward) travel else -travel
            alpha =
                when {
                    value < 0.2f -> value * 5f
                    value > 0.5f -> (1f - value) * 2f
                    else -> 1f
                }.coerceIn(0f, 1f)
        }

    val text =
        stringResource(
            if (forward) R.string.player_seek_seconds_forward else R.string.player_seek_seconds_back,
            seconds,
        )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (!forward) {
            SeekChevron(forward = false, modifier = chevronModifier)
        }
        Text(
            text = text,
            color = Color.White,
            style =
                MaterialTheme.typography.titleMedium.copy(
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.45f),
                        offset = Offset(0f, 1f),
                        blurRadius = 6f,
                    ),
                ),
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        if (forward) {
            SeekChevron(forward = true, modifier = chevronModifier)
        }
    }
}

@Composable
private fun SeekChevron(
    forward: Boolean,
    modifier: Modifier = Modifier,
) {
    Icon(
        painter =
            painterResource(
                if (forward) R.drawable.double_arrow_right else R.drawable.double_arrow_left,
            ),
        contentDescription = null,
        tint = Color.White,
        modifier = modifier.size(ChevronSize),
    )
}

/**
 * Centered circular play/pause feedback pulse shown when tapping the middle zone of the thumbnail.
 */
@Composable
internal fun CenterTapRipple(
    pulseKey: Int,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val rippleAlpha = remember { Animatable(0f) }
    val rippleScale = remember { Animatable(CENTER_TAP_INITIAL_SCALE) }
    val isVisible by remember { derivedStateOf { rippleAlpha.value > 0f } }

    LaunchedEffect(pulseKey) {
        if (pulseKey <= 0) {
            rippleAlpha.snapTo(0f)
            return@LaunchedEffect
        }
        rippleAlpha.snapTo(1f)
        rippleScale.snapTo(CENTER_TAP_INITIAL_SCALE)
        launch {
            rippleAlpha.animateTo(
                targetValue = 0f,
                animationSpec =
                    tween(
                        durationMillis = CENTER_TAP_FADE_DURATION_MS,
                        delayMillis = CENTER_TAP_FADE_DELAY_MS,
                        easing = FastOutSlowInEasing,
                    ),
            )
        }
        launch {
            rippleScale.animateTo(
                targetValue = CENTER_TAP_TARGET_SCALE,
                animationSpec =
                    tween(
                        durationMillis = CENTER_TAP_FADE_DELAY_MS + CENTER_TAP_FADE_DURATION_MS,
                        easing = FastOutSlowInEasing,
                    ),
            )
        }
    }

    if (isVisible) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(CenterTapCircleSize)
                        .graphicsLayer {
                            alpha = rippleAlpha.value
                            scaleX = rippleScale.value
                            scaleY = rippleScale.value
                        },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Dark backing + light highlight keep both the circle and icon visible on any artwork.
                    drawCircle(color = Color.Black.copy(alpha = CENTER_TAP_BACKING_ALPHA))
                    drawCircle(color = Color.White.copy(alpha = CENTER_TAP_HIGHLIGHT_ALPHA))
                }
                Icon(
                    painter = painterResource(if (isPlaying) R.drawable.ic_widget_play else R.drawable.ic_widget_pause),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(CenterTapIconSize),
                )
            }
        }
    }
}
