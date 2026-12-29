/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.pokerlanka.mixora.constants.DisableAnimationsKey
import com.pokerlanka.mixora.utils.rememberPreference
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

private val Ink = Color(0xFF3B1D0A)
private const val SLEEPY_LID = 0.5f

/** What the face is doing. Read only while drawing, so a movement never recomposes the page. */
@Stable
private class FaceState(sleepy: Boolean) {
    val restingLid = if (sleepy) SLEEPY_LID else 0f

    /** 0 is open, 1 is shut. */
    val lid = Animatable(restingLid)

    /** 0 is a quiet smile, 1 a laugh. */
    val joy = Animatable(0f)
    val look = Animatable(0f)
    val tilt = Animatable(0f)
    val hop = Animatable(0f)

    /** How far the sleeping "z" has drifted: 0 and 1 are both out of sight. */
    val snore = Animatable(0f)

    suspend fun laugh(strength: Float) =
        coroutineScope {
            launch { snore.snapTo(0f) }
            launch { look.animateTo(0f, tween(120)) }
            launch { lid.animateTo(0f, tween(120)) }
            launch {
                hop.animateTo(strength, tween(170))
                hop.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = 320f))
            }
            launch {
                tilt.animateTo(-13f * strength, tween(140))
                tilt.animateTo(11f * strength, tween(190))
                tilt.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = 140f))
            }
            launch {
                joy.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 380f))
                delay(1_400)
                joy.animateTo(0f, tween(320))
                lid.animateTo(restingLid, tween(400))
            }
        }

    suspend fun blink() {
        lid.animateTo(1f, tween(80))
        lid.animateTo(restingLid, tween(140))
    }

    suspend fun glance() {
        look.animateTo(if (Random.nextBoolean()) 1f else -1f, spring(dampingRatio = 0.7f, stiffness = 160f))
        delay(700)
        look.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 160f))
    }

    suspend fun nod() {
        tilt.animateTo(9f, tween(260))
        tilt.animateTo(-6f, tween(320))
        tilt.animateTo(0f, spring(dampingRatio = 0.4f, stiffness = 120f))
    }

    suspend fun snore() {
        snore.snapTo(0f)
        snore.animateTo(1f, tween(2_400, easing = LinearEasing))
        snore.snapTo(0f)
    }
}

/**
 * A little living emoji. It laughs when the page opens and when it is touched, and in between it
 * blinks, glances about and nods. With [sleepy] its eyes droop and it snores now and then. It
 * rests between movements, so it draws nothing most of the time, and it stands still when the user
 * has turned animations off. Decoration only, so screen readers pass it by.
 */
@Composable
fun GreetingFace(
    sleepy: Boolean,
    modifier: Modifier = Modifier,
) {
    val state = remember(sleepy) { FaceState(sleepy) }
    val disableAnimations by rememberPreference(DisableAnimationsKey, defaultValue = false)
    var touches by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current

    // A touch restarts the effect, which cancels whatever movement was under way.
    LaunchedEffect(state, touches, disableAnimations, lifecycleOwner) {
        if (disableAnimations) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (touches == 0) delay(500)
            state.laugh(strength = if (touches == 0) 0.6f else 1f)
            while (true) {
                delay(Random.nextLong(1_800, 4_200))
                state.blink()
                when (Random.nextInt(3)) {
                    0 -> state.glance()
                    1 -> if (sleepy) state.snore() else state.nod()
                    else -> Unit
                }
            }
        }
    }

    Canvas(
        modifier.pointerInput(Unit) {
            detectTapGestures { touches++ }
        },
    ) {
        drawFace(state)
    }
}

private fun DrawScope.drawFace(state: FaceState) {
    val radius = size.minDimension * 0.42f
    val center = Offset(size.width / 2f, size.height * 0.52f)
    val joy = state.joy.value.coerceIn(0f, 1.1f)
    val hop = state.hop.value
    val lid = state.lid.value.coerceIn(0f, 1f)
    val shift = state.look.value * radius * 0.16f

    // The shadow stays on the ground and shrinks while the face is in the air.
    val shadowWidth = radius * (1.5f - 0.5f * hop.coerceIn(0f, 1f))
    drawOval(
        color = Color.Black.copy(alpha = 0.20f),
        topLeft = Offset(center.x - shadowWidth / 2f, center.y + radius * 0.92f),
        size = Size(shadowWidth, radius * 0.20f),
    )

    withTransform({
        translate(top = -radius * 0.30f * hop)
        rotate(state.tilt.value, center)
    }) {
        drawCircle(
            brush =
                Brush.radialGradient(
                    0f to Color(0xFFFFF3A6),
                    0.40f to Color(0xFFFFD93B),
                    0.80f to Color(0xFFFFB31A),
                    1f to Color(0xFFEE8A12),
                    center = Offset(center.x - radius * 0.30f, center.y - radius * 0.40f),
                    radius = radius * 1.55f,
                ),
            radius = radius,
            center = center,
        )

        for (side in listOf(-1f, 1f)) {
            val cheek = Offset(center.x + side * radius * 0.60f + shift * 0.6f, center.y + radius * 0.22f)
            val cheekRadius = radius * 0.24f
            drawCircle(
                brush =
                    Brush.radialGradient(
                        colors = listOf(Color(0xFFFF6A4D).copy(alpha = 0.35f + 0.25f * joy.coerceAtMost(1f)), Color(0x00FF6A4D)),
                        center = cheek,
                        radius = cheekRadius,
                    ),
                radius = cheekRadius,
                center = cheek,
            )
            drawEye(
                center = Offset(center.x + side * radius * 0.35f + shift, center.y - radius * 0.18f),
                radius = radius,
                lid = lid,
                joy = joy,
            )
        }
        drawMouth(Offset(center.x + shift * 0.8f, center.y + radius * 0.24f), radius, joy)
    }

    drawSnore(state.snore.value, center, radius)
}

private fun DrawScope.drawEye(
    center: Offset,
    radius: Float,
    lid: Float,
    joy: Float,
) {
    val halfWidth = radius * 0.12f
    val halfHeight = radius * 0.19f
    val line = Stroke(width = radius * 0.09f, cap = StrokeCap.Round)

    if (joy > 0.55f || lid > 0.85f) {
        // Laughing eyes arch up, shut eyes hang down.
        val bend = if (joy > 0.55f) -halfHeight * 1.3f else halfHeight * 0.7f
        val ends = if (joy > 0.55f) center.y + halfHeight * 0.35f else center.y
        val arc =
            Path().apply {
                moveTo(center.x - halfWidth * 1.4f, ends)
                quadraticTo(center.x, ends + bend, center.x + halfWidth * 1.4f, ends)
            }
        drawPath(arc, Ink, style = line)
        return
    }

    val open = 1f - lid * 0.85f
    drawOval(
        color = Ink,
        topLeft = Offset(center.x - halfWidth, center.y - halfHeight * open),
        size = Size(halfWidth * 2f, halfHeight * 2f * open),
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.95f),
        radius = halfWidth * 0.42f * open,
        center = Offset(center.x - halfWidth * 0.25f, center.y - halfHeight * 0.40f * open),
    )
}

private fun DrawScope.drawMouth(
    corner: Offset,
    radius: Float,
    joy: Float,
) {
    val halfWidth = radius * (0.36f + 0.12f * joy)
    val left = Offset(corner.x - halfWidth, corner.y)
    val right = Offset(corner.x + halfWidth, corner.y)
    val upperBend = corner.y + radius * (0.36f - 0.26f * joy)
    val lowerBend = corner.y + radius * (0.36f + 0.72f * joy)
    val line = Stroke(width = radius * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round)

    if (joy <= 0.05f) {
        val smile =
            Path().apply {
                moveTo(left.x, left.y)
                quadraticTo(corner.x, upperBend, right.x, right.y)
            }
        drawPath(smile, Ink, style = line)
        return
    }

    val mouth =
        Path().apply {
            moveTo(left.x, left.y)
            quadraticTo(corner.x, upperBend, right.x, right.y)
            quadraticTo(corner.x, lowerBend, left.x, left.y)
            close()
        }
    drawPath(mouth, Color(0xFF7A1712))
    clipPath(mouth) {
        drawCircle(
            color = Color(0xFFFF7088),
            radius = radius * 0.26f,
            center = Offset(corner.x, (corner.y + lowerBend) / 2f + radius * 0.16f),
        )
    }
    drawPath(mouth, Ink, style = Stroke(width = radius * 0.05f, join = StrokeJoin.Round))
}

/** A "z" that rises from the sleeping face and fades. */
private fun DrawScope.drawSnore(
    progress: Float,
    center: Offset,
    radius: Float,
) {
    if (progress <= 0f || progress >= 1f) return
    val side = radius * (0.20f + 0.22f * progress)
    val at = Offset(center.x + radius * (0.70f + 0.25f * progress), center.y - radius * (0.45f + 0.65f * progress))
    val alpha = if (progress < 0.2f) progress / 0.2f else 1f - (progress - 0.2f) / 0.8f
    val letter =
        Path().apply {
            moveTo(at.x, at.y)
            lineTo(at.x + side, at.y)
            lineTo(at.x, at.y + side)
            lineTo(at.x + side, at.y + side)
        }
    drawPath(
        path = letter,
        color = Color(0xFF9DB2FF),
        alpha = alpha.coerceIn(0f, 1f),
        style = Stroke(width = radius * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}
