/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.ui.player

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pokerlanka.mixora.R
import com.pokerlanka.mixora.ui.component.frostedSurface

/** The three faces of the open player. */
enum class PlayerTab(
    @get:DrawableRes val icon: Int,
    @get:StringRes val label: Int,
) {
    PLAYER(R.drawable.music_note, R.string.player),
    LYRICS(R.drawable.lyrics, R.string.lyrics),
    UP_NEXT(R.drawable.queue_music, R.string.up_next),
}

val PlayerTabsHeight = 50.dp

/**
 * The bar at the foot of the player that leads from one face to the other.
 *
 * @param onPicture whether the bar lies on artwork, where the theme colours could not be read.
 */
@Composable
fun PlayerTabs(
    tabs: List<PlayerTab>,
    selected: PlayerTab,
    onTab: (PlayerTab) -> Unit,
    modifier: Modifier = Modifier,
    onPicture: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val ground =
        if (onPicture) {
            Modifier
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.16f))
                .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
        } else {
            Modifier.frostedSurface(CircleShape)
        }
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(PlayerTabsHeight)
                .then(ground)
                .padding(4.dp)
                .selectableGroup(),
    ) {
        tabs.forEach { tab ->
            val isSelected = tab == selected
            val pill by animateColorAsState(
                targetValue =
                    when {
                        !isSelected -> Color.Transparent
                        onPicture -> Color.White
                        else -> scheme.primary
                    },
                label = "tabPill",
            )
            val content by animateColorAsState(
                targetValue =
                    when {
                        onPicture -> if (isSelected) Color.Black else Color.White
                        isSelected -> scheme.onPrimary
                        else -> scheme.onSurfaceVariant
                    },
                label = "tabContent",
            )
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(pill)
                        .selectable(selected = isSelected, role = Role.Tab) { onTab(tab) },
            ) {
                Icon(
                    painter = painterResource(tab.icon),
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = stringResource(tab.label),
                    style = MaterialTheme.typography.labelLarge,
                    color = content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Runs [action] after a swipe up, and leaves a swipe down to the sheet below, which closes with it. */
@Composable
fun Modifier.onSwipeUp(
    enabled: Boolean,
    action: () -> Unit,
): Modifier {
    val currentAction by rememberUpdatedState(action)
    return pointerInput(enabled) {
        if (!enabled) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var moved = 0f
            val start =
                awaitVerticalTouchSlopOrCancellation(down.id) { change, over ->
                    if (over < 0) {
                        change.consume()
                        moved = over
                    }
                } ?: return@awaitEachGesture
            verticalDrag(start.id) {
                moved += it.positionChange().y
                it.consume()
            }
            if (moved < -48.dp.toPx()) currentAction()
        }
    }
}
