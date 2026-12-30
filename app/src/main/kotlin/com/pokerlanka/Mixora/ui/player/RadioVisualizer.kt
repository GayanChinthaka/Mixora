/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pokerlanka.mixora.R
import com.pokerlanka.mixora.constants.PlayerHorizontalPadding
import com.pokerlanka.mixora.constants.RadioVisualizerStyle
import com.pokerlanka.mixora.playback.audio.SoundMeter
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

private const val BANDS = 64
private const val BARS = 48
private const val SHEETS = 4
private const val TAU = 2 * PI.toFloat()

/** As tall as the seek bar of a song with its times, so the controls below stay where they are. */
private val VisualizerHeight = 72.dp

val RadioVisualizerStyle.title: Int
    get() =
        when (this) {
            RadioVisualizerStyle.SWELL -> R.string.visualizer_swell
            RadioVisualizerStyle.MIRROR -> R.string.visualizer_mirror
            RadioVisualizerStyle.BARS -> R.string.visualizer_bars
            RadioVisualizerStyle.WAVE -> R.string.visualizer_wave
            RadioVisualizerStyle.DOTS -> R.string.visualizer_dots
        }

/** Stands where a song has its seek bar, and moves with the station. A swipe changes the style. */
@Composable
fun RadioVisualizer(
    style: RadioVisualizerStyle,
    onStyleChange: (RadioVisualizerStyle) -> Unit,
    isPlaying: Boolean,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    val motion = rememberVisualizerMotion(isPlaying = isPlaying, followsSound = true)
    val pagerState = rememberPagerState(initialPage = style.ordinal) { RadioVisualizerStyle.entries.size }
    val currentOnStyleChange by rememberUpdatedState(onStyleChange)

    // The saved style arrives a moment after the first frame. After a swipe, the pager leads.
    var swiped by remember { mutableStateOf(false) }
    LaunchedEffect(style) {
        if (!swiped) pagerState.scrollToPage(style.ordinal)
    }
    LaunchedEffect(pagerState) {
        pagerState.interactionSource.interactions.collect {
            if (it is DragInteraction.Start) swiped = true
        }
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            if (swiped) currentOnStyleChange(RadioVisualizerStyle.entries[page])
        }
    }

    val description =
        stringResource(R.string.live) + ", " +
            stringResource(RadioVisualizerStyle.entries[pagerState.currentPage].title)
    HorizontalPager(
        state = pagerState,
        modifier =
            modifier
                .fillMaxWidth()
                .height(VisualizerHeight)
                .semantics { contentDescription = description },
    ) { page ->
        val shown = RadioVisualizerStyle.entries[page]
        VisualizerCanvas(
            style = shown,
            motion = motion,
            contentColor = contentColor,
            modifier =
                Modifier
                    .fillMaxSize()
                    // The swell runs from edge to edge, the others keep to the width of the seek bar.
                    .padding(horizontal = if (shown == RadioVisualizerStyle.SWELL) 0.dp else PlayerHorizontalPadding),
        )
    }
}

/** What moves on the screen. All the styles read from one of these, so a swipe shows the same sound twice. */
@Stable
class VisualizerMotion internal constructor() {
    private val bands = FloatArray(BANDS)
    private var loudest = 0.55f

    /** Low tones at the left, high tones at the right. */
    internal val straight = FloatArray(BARS)
    internal val straightPeaks = FloatArray(BARS)

    /** Low tones in the middle, high tones at both sides. */
    internal val mirrored = FloatArray(BARS)
    internal val mirroredPeaks = FloatArray(BARS)

    internal val sheetBands = FloatArray(BANDS)
    internal val sheetEnergy = FloatArray(SHEETS)
    internal val sheetPhase = FloatArray(SHEETS) { it * 1.7f }

    /** 0 when paused, 1 when playing, and on its way in between. */
    internal var presence = 0f
        private set

    /** Read this while drawing: it is what asks for the next picture. */
    internal var seconds by mutableFloatStateOf(0f)
        private set

    internal val isAtRest: Boolean
        get() =
            presence < REST && sheetEnergy.all { it < REST } &&
                straightPeaks.all { it < REST } && mirroredPeaks.all { it < REST }

    internal fun advance(
        dt: Float,
        isPlaying: Boolean,
        followsSound: Boolean,
    ) {
        val time = seconds + dt
        val heard = isPlaying && followsSound && SoundMeter.hasSound
        when {
            heard -> {
                SoundMeter.readBands(bands)
                val top = bands.max()
                loudest =
                    if (top > loudest) {
                        loudest + (top - loudest) * follow(dt, 13f)
                    } else {
                        max(0.28f, loudest * exp(-dt * 0.48f))
                    }
            }

            isPlaying -> for (i in bands.indices) bands[i] = (madeUpLevel(time, i / (BANDS - 1f)) * 1.5f).coerceAtMost(1f)
            else -> bands.fill(0f)
        }

        presence += ((if (isPlaying) 1f else 0f) - presence) * follow(dt, 8f)
        for (i in 0 until BARS) {
            val position = i / (BARS - 1f)
            val fromMiddle = abs(position - 0.5f) * 2
            val bell = 0.34f + 0.66f * sin(position * PI.toFloat()).coerceAtLeast(0f).pow(0.7f)
            val madeUp = if (isPlaying && !heard) madeUpLevel(time, position) else 0f
            settle(straight, straightPeaks, i, if (heard) levelAt(position) else madeUp, dt, isPlaying)
            settle(
                mirrored,
                mirroredPeaks,
                i,
                if (heard) levelAt(fromMiddle) * (0.45f + 0.55f * bell) else madeUp,
                dt,
                isPlaying,
            )
        }

        // Up at once, down like breath.
        for (i in sheetBands.indices) {
            sheetBands[i] += (bands[i] - sheetBands[i]) * follow(dt, if (bands[i] > sheetBands[i]) 16f else 4.2f)
        }
        for (k in 0 until SHEETS) {
            var sum = 0f
            for (i in k * 14 until k * 14 + 18) sum += sheetBands[i]
            sheetEnergy[k] += (sum / 18 - sheetEnergy[k]) * follow(dt, 9f)
            val speed = 0.55f + 0.28f * k + sheetEnergy[k] * 1.5f
            sheetPhase[k] = (sheetPhase[k] + dt * if (k % 2 == 0) speed else -speed) % (TAU * 20)
        }
        seconds = time
    }

    /** Measured against the loudest tone of late, so quiet speech moves as much as loud music. */
    private fun levelAt(position: Float): Float {
        val at = position.coerceIn(0f, 1f) * (BANDS - 1)
        val left = at.toInt().coerceAtMost(BANDS - 2)
        val band = bands[left] + (bands[left + 1] - bands[left]) * (at - left)
        val share = (band - 0.06f).coerceAtLeast(0f) / max(0.22f, loudest - 0.06f)
        return 0.06f + 0.9f * share.pow(1.5f).coerceAtMost(0.96f)
    }

    private fun settle(
        levels: FloatArray,
        peaks: FloatArray,
        i: Int,
        target: Float,
        dt: Float,
        isPlaying: Boolean,
    ) {
        val speed =
            when {
                !isPlaying -> 7.7f
                target > levels[i] -> 32f
                else -> 15f
            }
        levels[i] += (target - levels[i]) * follow(dt, speed)
        peaks[i] = max(levels[i], peaks[i] - dt * if (isPlaying) 0.48f else 1.2f)
    }

    /** The share of the way to go in [dt] seconds, the same at 60 and at 120 pictures a second. */
    private fun follow(
        dt: Float,
        speed: Float,
    ) = 1 - exp(-dt * speed)

    private companion object {
        const val REST = 0.004f
    }
}

/**
 * Runs while [isPlaying], and after it until everything lies still. Without [followsSound], or when the
 * sound plays on another device, the levels are made up.
 */
@Composable
fun rememberVisualizerMotion(
    isPlaying: Boolean,
    followsSound: Boolean,
): VisualizerMotion {
    val motion = remember { VisualizerMotion() }
    if (followsSound) {
        DisposableEffect(Unit) {
            SoundMeter.watch()
            onDispose { SoundMeter.unwatch() }
        }
    }
    LaunchedEffect(isPlaying, followsSound) {
        if (isPlaying && followsSound) SoundMeter.expectSound()
        var last = withFrameNanos { it }
        while (isPlaying || !motion.isAtRest) {
            withFrameNanos { now ->
                val dt = ((now - last) / 1e9f).coerceIn(0.001f, 0.06f)
                last = now
                motion.advance(dt, isPlaying, followsSound)
            }
        }
    }
    return motion
}

/** Peaks that wander over a quiet ripple, for when the sound itself is out of reach. */
private fun madeUpLevel(
    t: Float,
    position: Float,
): Float {
    fun hill(
        center: Float,
        width: Float,
    ) = exp(-(position - center) * (position - center) / width)

    val bass = hill(0.5f + 0.14f * sin(t * 1.4f), 0.028f) * (0.35f + 0.65f * max(0f, sin(t * 3.8f)).pow(4))
    val middle =
        hill(0.5f + 0.28f * sin(t * 2.1f + 1.2f), 0.018f) *
            (0.25f + 0.75f * (0.5f + 0.5f * sin(t * 5.3f + position * 4)))
    val high = hill(0.5f + 0.38f * cos(t * 2.9f + 2.4f), 0.012f) * max(0f, sin(t * 7.6f + position * 9)).pow(3)
    val ripple = 0.1f + 0.14f * (0.5f + 0.5f * sin(t * 4.7f + position * 18))
    val envelope = 0.35f + 0.65f * sin(position * PI.toFloat()).coerceAtLeast(0f).pow(0.75f)
    return ((ripple + bass * 0.78f + middle * 0.65f + high * 0.55f) * envelope).coerceIn(0.06f, 0.95f)
}

/** One style, in the colours of the theme. [contentColor] is that of the text on the same background. */
@Composable
fun VisualizerCanvas(
    style: RadioVisualizerStyle,
    motion: VisualizerMotion,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    // The player can have a dark picture behind it in the light theme, where the theme's own tones are too dark.
    val onDark = contentColor.luminance() > 0.5f

    fun readable(color: Color) = if (onDark && color.luminance() < 0.3f) lerp(color, Color.White, 0.55f) else color
    val core = readable(MaterialTheme.colorScheme.primary)
    val second = readable(MaterialTheme.colorScheme.tertiary)
    val tip = lerp(core, contentColor, if (onDark) 0.58f else 0.16f)

    when (style) {
        RadioVisualizerStyle.SWELL ->
            Swell(motion, core, second, gleam = if (onDark) Color.White else core, modifier = modifier)
        RadioVisualizerStyle.MIRROR -> Canvas(modifier) { drawMirror(motion, core, tip, contentColor) }
        RadioVisualizerStyle.BARS -> Canvas(modifier) { drawBars(motion, core, tip, contentColor) }
        RadioVisualizerStyle.WAVE -> {
            val path = remember { Path() }
            Canvas(modifier) { drawWave(motion, core, tip, contentColor, path) }
        }
        RadioVisualizerStyle.DOTS -> Canvas(modifier) { drawDots(motion, core, tip) }
    }
}

private fun blend(
    from: Float,
    to: Float,
    share: Float,
) = from + (to - from) * share

/** A soft light around a bar, which is cheaper than a real blur for every one of them. */
private fun DrawScope.drawGlowingBar(
    brush: Brush,
    glow: Color,
    topLeft: Offset,
    size: Size,
    alpha: Float,
    glowAlpha: Float,
) {
    val spread = 1.5.dp.toPx()
    if (glowAlpha > 0.01f) {
        drawRoundRect(
            color = glow,
            topLeft = Offset(topLeft.x - spread, topLeft.y - spread),
            size = Size(size.width + 2 * spread, size.height + 2 * spread),
            cornerRadius = CornerRadius(size.width / 2 + spread),
            alpha = glowAlpha,
        )
    }
    drawRoundRect(brush, topLeft, size, CornerRadius(size.width / 2), alpha)
}

/** Bars that grow both ways from the middle, with a dot that marks the last peak. */
private fun DrawScope.drawMirror(
    motion: VisualizerMotion,
    core: Color,
    tip: Color,
    contentColor: Color,
) {
    motion.seconds
    val on = motion.presence
    val step = size.width / BARS
    val bar = step * 0.48f
    val middle = size.height / 2
    val brush = Brush.verticalGradient(listOf(tip, core, tip), startY = 0f, endY = size.height)
    val line = 1.dp.toPx()
    drawRect(lerp(contentColor, tip, on), Offset(0f, middle - line / 2), Size(size.width, line), alpha = 0.16f)
    for (i in 0 until BARS) {
        val level = motion.mirrored[i]
        val height = max(size.height * 0.07f, level * size.height * 0.84f)
        val x = i * step + (step - bar) / 2
        drawGlowingBar(
            brush = brush,
            glow = core,
            topLeft = Offset(x, middle - height / 2),
            size = Size(bar, height),
            alpha = blend(0.28f, 0.4f + 0.6f * level, on),
            glowAlpha = 0.18f * on * level,
        )
        val peak = motion.mirroredPeaks[i]
        if (peak > 0.14f) {
            val away = peak * size.height * 0.42f + bar * 0.65f
            val radius = bar * 0.38f
            if (away < middle - radius) {
                drawCircle(tip, radius, Offset(x + bar / 2, middle - away), alpha = 0.8f * on)
                drawCircle(tip, radius, Offset(x + bar / 2, middle + away), alpha = 0.8f * on)
            }
        }
    }
}

/** Bars that stand on a floor, with caps that fall after them. */
private fun DrawScope.drawBars(
    motion: VisualizerMotion,
    core: Color,
    tip: Color,
    contentColor: Color,
) {
    motion.seconds
    val on = motion.presence
    val step = size.width / BARS
    val bar = step * 0.52f
    val line = 1.dp.toPx()
    val cap = max(1.5.dp.toPx(), bar * 0.45f)
    val floor = size.height - 2 * line
    val room = floor - 3 * cap
    val brush = Brush.verticalGradient(listOf(tip, core), startY = 0f, endY = size.height)
    drawRect(contentColor, Offset(0f, size.height - line), Size(size.width, line), alpha = 0.12f)
    for (i in 0 until BARS) {
        val level = motion.straight[i]
        val height = max(size.height * 0.06f, level * room)
        val x = i * step + (step - bar) / 2
        drawGlowingBar(
            brush = brush,
            glow = core,
            topLeft = Offset(x, floor - height),
            size = Size(bar, height),
            alpha = blend(0.25f, 0.5f + 0.5f * level, on),
            glowAlpha = 0.16f * on * level,
        )
        val peak = motion.straightPeaks[i]
        if (peak > 0.12f) {
            drawRoundRect(
                color = tip,
                topLeft = Offset(x, floor - peak * room - 2 * cap),
                size = Size(bar, cap),
                cornerRadius = CornerRadius(line),
                alpha = on,
            )
        }
    }
}

/** Two ribbons, one behind the other, that swing around the middle. */
private fun DrawScope.drawWave(
    motion: VisualizerMotion,
    core: Color,
    tip: Color,
    contentColor: Color,
    path: Path,
) {
    val time = motion.seconds
    val on = motion.presence
    val step = size.width / BARS
    val middle = size.height / 2
    val line = 1.dp.toPx()
    drawRect(lerp(contentColor, tip, on), Offset(0f, middle - line / 2), Size(size.width, line), alpha = 0.16f)

    fun side(
        scale: Float,
        shift: Float,
        color: Color,
        fill: Float,
        stroke: Float,
        direction: Float,
        strength: Float,
    ) {
        fun x(i: Int) = i * step + step / 2

        fun y(i: Int): Float {
            val swing = 0.78f + 0.22f * sin(time * 5.2f + i / (BARS - 1f) * 11 + shift)
            return middle + direction * max(line, motion.mirrored[i] * size.height * 0.46f * scale * swing)
        }
        path.reset()
        path.moveTo(0f, middle)
        for (i in 0 until BARS - 1) {
            path.quadraticTo(x(i), y(i), (x(i) + x(i + 1)) / 2, (y(i) + y(i + 1)) / 2)
        }
        path.lineTo(x(BARS - 1), y(BARS - 1))
        path.lineTo(size.width, middle)
        val shown = blend(0.3f, 1f, on) * strength
        drawPath(path, color, alpha = fill * shown)
        drawPath(path, color, alpha = 0.16f * on * strength, style = Stroke(stroke * 3.5f, cap = StrokeCap.Round))
        drawPath(path, color, alpha = shown, style = Stroke(stroke, cap = StrokeCap.Round))
    }

    val thin = 1.2.dp.toPx()
    val thick = 1.8.dp.toPx()
    side(0.68f, 1.8f, core, 0.13f, thin, direction = -1f, strength = 1f)
    side(0.68f, 1.8f, core, 0.13f, thin, direction = 0.85f, strength = 0.6f)
    side(1f, 0f, tip, 0.18f, thick, direction = -1f, strength = 1f)
    side(1f, 0f, tip, 0.18f, thick, direction = 0.85f, strength = 0.6f)
}

/** Columns of small lights, as on an old hi-fi. */
private fun DrawScope.drawDots(
    motion: VisualizerMotion,
    core: Color,
    tip: Color,
) {
    motion.seconds
    val on = motion.presence
    val step = size.width / BARS
    val rows = (size.height / 7.dp.toPx()).toInt().coerceIn(5, 10)
    val row = size.height / rows
    val dot = Size(step * 0.56f, row * 0.56f)
    val corner = CornerRadius(dot.minDimension / 2)
    for (i in 0 until BARS) {
        val x = i * step + (step - dot.width) / 2

        fun top(r: Int) = size.height - (r + 1) * row + (row - dot.height) / 2
        val lit = (motion.straight[i] * rows).roundToInt().coerceIn(1, rows)
        for (r in 0 until lit) {
            val share = r / (rows - 1f)
            drawRoundRect(
                color = if (share > 0.65f) tip else core,
                topLeft = Offset(x, top(r)),
                size = dot,
                cornerRadius = corner,
                alpha = blend(0.25f, 0.5f + 0.5f * share, on),
            )
        }
        val peak = (motion.straightPeaks[i] * rows).toInt().coerceAtMost(rows - 1)
        if (peak >= lit) drawRoundRect(tip, Offset(x, top(peak)), dot, corner, alpha = 0.8f * on)
    }
}

/**
 * Sheets of frosted glass, one behind the other, from the bass at the back to the bright tones in front.
 * They rise with the sound and lie down when it stops. Taken from the player of 1-wave (GPL-3.0).
 */
@Composable
private fun Swell(
    motion: VisualizerMotion,
    glow: Color,
    second: Color,
    gleam: Color,
    modifier: Modifier = Modifier,
) {
    val fills = remember { List(SHEETS) { Path() } }
    val edges = remember { List(SHEETS) { Path() } }

    fun DrawScope.sheets(range: IntRange) {
        motion.seconds
        for (k in range) drawSheet(motion, k, lerp(glow, second, k / (SHEETS - 1f)), gleam, fills[k], edges[k])
    }
    Box(
        modifier
            // It stands above the buttons here, not at the foot of the screen, so it melts away below.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(BottomFade, blendMode = BlendMode.DstIn)
            },
    ) {
        // The two at the back melt behind the two in front. Before Android 12 there is no blur, and they stay sharp.
        Canvas(Modifier.matchParentSize().blur(4.dp, BlurredEdgeTreatment.Unbounded)) { sheets(0..1) }
        Canvas(Modifier.matchParentSize()) {
            sheets(2 until SHEETS)
            val line = 1.dp.toPx()
            drawRect(
                color = glow,
                topLeft = Offset(0f, size.height * 0.6f),
                size = Size(size.width, line),
                alpha = 0.3f * (1 - motion.presence),
            )
        }
    }
}

private fun DrawScope.drawSheet(
    motion: VisualizerMotion,
    k: Int,
    color: Color,
    gleam: Color,
    fill: Path,
    edge: Path,
) {
    val energy = motion.sheetEnergy[k]
    val shown = (energy * 5).coerceAtMost(1f)
    if (shown < 0.01f) return
    val phase = motion.sheetPhase[k]
    val bands = motion.sheetBands
    val w = size.width
    val h = size.height
    // The shades were made for a sheet of 170 dp.
    val scale = (h / 170.dp.toPx()).coerceIn(0.35f, 1f) * density
    val waves = 0.8f + 0.42f * k
    val base = h * (0.96f - 0.035f * k)
    val steps = 48

    edge.reset()
    var lastX = 0f
    var lastY = 0f
    for (i in 0..steps) {
        val u = i / steps.toFloat()
        val arch = 0.35f + 0.65f * sin(u * PI.toFloat())
        val long = 0.5f + 0.5f * sin(u * waves * TAU + phase)
        val short = 0.5f + 0.5f * sin(u * waves * 1.85f * TAU - phase * 0.7f + k)
        val at = (abs(u - 0.5f) * 30 + k * 14).coerceAtMost(BANDS - 2f)
        val left = at.toInt()
        val own = bands[left] + (bands[left + 1] - bands[left]) * (at - left)
        val rise = 0.95f * energy * (0.55f * long + 0.45f * short) + 0.45f * own * own
        val x = w * (u * 1.12f - 0.06f)
        // Past the top it bends instead of being cut.
        val y = base - h * (0.12f + 0.78f * tanh(rise * arch * (1.12f - 0.13f * k)))
        if (i == 0) edge.moveTo(x, y) else edge.quadraticTo(lastX, lastY, (lastX + x) / 2, (lastY + y) / 2)
        lastX = x
        lastY = y
    }
    edge.lineTo(lastX, lastY)
    fill.reset()
    fill.addPath(edge)
    fill.lineTo(w * 1.06f, h)
    fill.lineTo(-w * 0.06f, h)
    fill.close()

    val top = h * (0.72f - 0.55f * energy)
    // A shadow on what lies behind.
    for ((away, width) in SheetShadow) {
        translate(top = -away * scale) {
            drawPath(edge, Color.Black, alpha = 0.055f * shown, style = Stroke(width * scale))
        }
    }
    // The milky body.
    drawPath(
        fill,
        Brush.verticalGradient(
            0f to lerp(color, gleam, 0.3f).copy(alpha = 0.40f * shown),
            0.45f to color.copy(alpha = 0.24f * shown),
            1f to color.copy(alpha = 0.05f * shown),
            startY = top,
            endY = h,
        ),
    )
    drawPath(
        fill,
        Brush.verticalGradient(
            0f to gleam.copy(alpha = 0.17f * shown),
            0.6f to gleam.copy(alpha = 0.03f * shown),
            1f to gleam.copy(alpha = 0f),
            startY = top,
            endY = h,
        ),
    )
    // The bevel, lit from above.
    clipPath(fill) {
        drawPath(edge, lerp(color, gleam, 0.35f), alpha = 0.11f * shown, style = Stroke(44 * scale))
        drawPath(edge, gleam, alpha = 0.15f * shown, style = Stroke(15 * scale))
        translate(top = 6.5f * scale) {
            drawPath(edge, Color.Black, alpha = 0.10f * shown, style = Stroke(3.2f * scale))
        }
    }
    // A gleam that wanders along the edge.
    val spot = 0.5f + 0.5f * sin(phase * 0.35f + k)
    drawPath(
        edge,
        Brush.horizontalGradient(
            0f to gleam.copy(alpha = 0.10f * shown),
            (spot - 0.17f).coerceIn(0.01f, 0.97f) to gleam.copy(alpha = 0.30f * shown),
            spot.coerceIn(0.02f, 0.98f) to gleam.copy(alpha = 0.98f * shown),
            (spot + 0.13f).coerceIn(0.03f, 0.99f) to gleam.copy(alpha = 0.36f * shown),
            1f to gleam.copy(alpha = 0.10f * shown),
        ),
        style = Stroke(1.4.dp.toPx(), cap = StrokeCap.Round),
    )
}

private val BottomFade = Brush.verticalGradient(0.55f to Color.Black, 1f to Color.Transparent)

/** How far above the edge each shadow lies, and how wide it is. */
private val SheetShadow = listOf(5f to 20f, 3f to 11f, 1.5f to 5f)
