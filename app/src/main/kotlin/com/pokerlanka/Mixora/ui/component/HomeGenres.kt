/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pokerlanka.innertube.pages.HomePage
import com.pokerlanka.mixora.R
import com.pokerlanka.mixora.constants.DisableAnimationsKey
import com.pokerlanka.mixora.constants.ThumbnailCornerRadius
import com.pokerlanka.mixora.utils.rememberPreference

private const val CHIP_COLOUR_MS = 180
private const val SKELETON_PULSE_MS = 850
private const val SKELETON_SHELVES = 3
private const val SKELETON_TILES = 6
private val ChipHeight = 38.dp
private val ChipRowPadding = 12.dp

/**
 * The genres of Home. The chosen one fills with colour and is always scrolled fully into view.
 * The arrow at the end stays in place and opens the page with every mood and genre.
 */
@Composable
fun GenreChips(
    chips: List<HomePage.Chip>,
    selected: HomePage.Chip?,
    onClick: (HomePage.Chip) -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val selectedIndex = chips.indexOf(selected)

    LaunchedEffect(selectedIndex) {
        if (selectedIndex < 0) return@LaunchedEffect
        val layout = listState.layoutInfo
        val chip = layout.visibleItemsInfo.firstOrNull { it.index == selectedIndex }
        if (chip == null) {
            listState.scrollToItem(selectedIndex)
            return@LaunchedEffect
        }
        val hiddenAtEnd = chip.offset + chip.size - (layout.viewportEndOffset - layout.afterContentPadding)
        when {
            chip.offset < 0 -> listState.animateScrollBy(chip.offset.toFloat())
            hiddenAtEnd > 0 -> listState.animateScrollBy(hiddenAtEnd.toFloat())
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal)),
    ) {
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = ChipRowPadding),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier =
                Modifier
                    .weight(1f)
                    .fadeAtEnd(ChipRowPadding),
        ) {
            itemsIndexed(chips) { index, chip ->
                val isSelected = index == selectedIndex
                val scheme = MaterialTheme.colorScheme
                val container by animateColorAsState(
                    targetValue = if (isSelected) scheme.onSurface else scheme.surfaceContainerLowest.copy(alpha = 0.55f),
                    animationSpec = tween(CHIP_COLOUR_MS),
                    label = "genreChipContainer",
                )
                val content by animateColorAsState(
                    targetValue = if (isSelected) scheme.surface else scheme.onSurfaceVariant,
                    animationSpec = tween(CHIP_COLOUR_MS),
                    label = "genreChipContent",
                )

                Surface(
                    selected = isSelected,
                    onClick = { onClick(chip) },
                    shape = CircleShape,
                    color = container,
                    contentColor = content,
                    border = BorderStroke(1.dp, scheme.onSurface.copy(alpha = 0.10f)),
                    modifier = Modifier.height(ChipHeight),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    ) {
                        Text(
                            text = chip.title,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        if (chips.isNotEmpty()) {
            val scheme = MaterialTheme.colorScheme
            Surface(
                onClick = onMoreClick,
                shape = CircleShape,
                color = scheme.surfaceContainerLowest.copy(alpha = 0.55f),
                contentColor = scheme.primary,
                border = BorderStroke(1.dp, scheme.onSurface.copy(alpha = 0.10f)),
                modifier =
                    Modifier
                        .padding(end = ChipRowPadding)
                        .size(ChipHeight),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.arrow_forward),
                        contentDescription = stringResource(R.string.mood_and_genres),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

/** Lets the chips fade out before the arrow instead of being cut off by it. */
private fun Modifier.fadeAtEnd(width: Dp): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val fade = width.toPx()
            val isLtr = layoutDirection == LayoutDirection.Ltr
            drawRect(
                brush =
                    Brush.horizontalGradient(
                        colors = if (isLtr) listOf(Color.Black, Color.Transparent) else listOf(Color.Transparent, Color.Black),
                        startX = if (isLtr) size.width - fade else 0f,
                        endX = if (isLtr) size.width else fade,
                    ),
                blendMode = BlendMode.DstIn,
            )
        }

/** Breathing shapes in the places the shelves of a genre will take, so nothing jumps when they come. */
@Composable
fun GenreSkeleton(modifier: Modifier = Modifier) {
    val disableAnimations by rememberPreference(DisableAnimationsKey, defaultValue = false)
    val pulse =
        if (disableAnimations) {
            remember { mutableFloatStateOf(0.7f) }
        } else {
            rememberInfiniteTransition(label = "genreSkeleton").animateFloat(
                initialValue = 0.45f,
                targetValue = 0.9f,
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(SKELETON_PULSE_MS, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse,
                    ),
                label = "genreSkeletonPulse",
            )
        }
    val tone = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.13f)
    val tile = currentGridThumbnailHeight()

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
                .graphicsLayer { alpha = pulse.value }
                .clearAndSetSemantics {},
    ) {
        repeat(SKELETON_SHELVES) { shelf ->
            Box(
                Modifier
                    .padding(horizontal = 12.dp, vertical = 16.dp)
                    .size(width = if (shelf % 2 == 0) 170.dp else 130.dp, height = 20.dp)
                    .clip(CircleShape)
                    .background(tone),
            )
            Row(Modifier.wrapContentWidth(Alignment.Start, unbounded = true)) {
                repeat(SKELETON_TILES) { index ->
                    Column(
                        Modifier
                            .padding(12.dp)
                            .width(tile),
                    ) {
                        Box(
                            Modifier
                                .size(tile)
                                .clip(RoundedCornerShape(ThumbnailCornerRadius))
                                .background(tone),
                        )
                        Spacer(Modifier.height(11.dp))
                        Box(
                            Modifier
                                .size(width = tile * if (index % 2 == 0) 0.85f else 0.65f, height = 12.dp)
                                .clip(CircleShape)
                                .background(tone),
                        )
                        Spacer(Modifier.height(10.dp))
                        Box(
                            Modifier
                                .size(width = tile * 0.5f, height = 10.dp)
                                .clip(CircleShape)
                                .background(tone),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GenreLoadFailed(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    message: String = stringResource(R.string.genre_load_failed),
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 36.dp, vertical = 48.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        FilledTonalButton(onClick = onRetry) {
            Text(stringResource(R.string.try_again))
        }
    }
}
