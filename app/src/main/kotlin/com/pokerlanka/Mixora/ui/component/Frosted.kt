/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pokerlanka.mixora.LocalPageScrolled

private val ColorScheme.isPureBlack: Boolean
    get() = surface.luminance() < 0.001f

/**
 * A pane that reads as frosted glass: an opaque ground, a breath of the theme colour and a
 * rim that catches light at the top. There is no real blur, which would cost too much behind a
 * scrolling list on low-end phones and does not exist before Android 12.
 */
@Composable
fun Modifier.frostedSurface(
    shape: Shape,
    elevation: Dp = 0.dp,
): Modifier {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.surface.luminance() < 0.5f
    val ground =
        when {
            scheme.isPureBlack -> lerp(Color.Black, Color.White, 0.07f)
            isDark -> scheme.surfaceContainerHigh
            else -> scheme.surfaceContainerLowest
        }
    val tint =
        Brush.linearGradient(
            listOf(
                scheme.primary.copy(alpha = if (isDark) 0.14f else 0.10f),
                Color.White.copy(alpha = if (isDark) 0.03f else 0.40f),
                scheme.primary.copy(alpha = 0.06f),
            ),
        )
    val rim =
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (isDark) 0.24f else 0.90f),
                scheme.onSurface.copy(alpha = 0.08f),
                scheme.onSurface.copy(alpha = 0.14f),
            ),
        )

    return this
        .shadow(elevation = elevation, shape = shape, clip = false)
        .clip(shape)
        .background(ground)
        .background(tint)
        .border(1.dp, rim, shape)
}

/**
 * A calm page ground lit by three soft discs in the theme colours. With the dynamic theme on,
 * those colours come from the current artwork, so the light follows the music. It never moves, so
 * scrolling above it costs nothing extra. The pure black theme stays pure black.
 */
@Composable
fun Modifier.auroraBackground(): Modifier {
    val scheme = MaterialTheme.colorScheme
    if (scheme.isPureBlack) return background(Color.Black)

    val isDark = scheme.surface.luminance() < 0.5f
    val ground = scheme.surface
    // The inverse primary is a mid tone in the dark scheme and a pastel in the light one, which is
    // what a glow needs. The primary itself would turn milky on dark and stain a light page.
    val glow = scheme.inversePrimary
    val second = scheme.tertiaryContainer
    val glowAlpha = if (isDark) 0.46f else 0.62f
    val secondAlpha = if (isDark) 0.55f else 0.75f

    return drawWithCache {
        val radius = (minOf(size.width, size.height) * 0.95f).coerceAtLeast(1f)

        fun disc(
            color: Color,
            alpha: Float,
            center: Offset,
        ) = Brush.radialGradient(
            0f to color.copy(alpha = alpha),
            0.45f to color.copy(alpha = alpha * 0.62f),
            0.75f to color.copy(alpha = alpha * 0.20f),
            1f to color.copy(alpha = 0f),
            center = center,
            radius = radius,
        )

        val top = disc(glow, glowAlpha, Offset(size.width, size.height * 0.04f))
        val middle = disc(glow, glowAlpha * 0.30f, Offset(size.width * 0.45f, size.height * 0.45f))
        val bottom = disc(second, secondAlpha, Offset(size.width * 0.10f, size.height * 0.78f))

        onDrawBehind {
            drawRect(ground)
            drawRect(top)
            drawRect(middle)
            drawRect(bottom)
        }
    }
}

/**
 * A top bar that lets [auroraBackground] through. Where the page scrolls under the bar, pass its
 * [state]: the bar then gets a ground as soon as something lies beneath it.
 */
@Composable
fun clearTopAppBarColors(state: ScrollableState? = null): TopAppBarColors {
    val ground = MaterialTheme.colorScheme.surface.copy(alpha = if (state?.canScrollBackward == true) 0.96f else 0f)
    return TopAppBarDefaults.topAppBarColors(containerColor = ground, scrolledContainerColor = ground)
}

/** Does the same for the top bar that the tabs share, which stands outside the page. */
@Composable
fun ClearTopBarUntilScrolled(state: ScrollableState) {
    val pageScrolled = LocalPageScrolled.current
    LaunchedEffect(state, pageScrolled) {
        snapshotFlow { state.canScrollBackward }.collect { pageScrolled.value = it }
    }
}
