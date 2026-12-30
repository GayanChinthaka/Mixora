/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pokerlanka.mixora.LocalPlayerConnection
import com.pokerlanka.mixora.R
import com.pokerlanka.mixora.constants.PlayerBackgroundStyle
import com.pokerlanka.mixora.constants.PlayerHorizontalPadding
import com.pokerlanka.mixora.models.isRadio
import com.pokerlanka.mixora.ui.component.BottomSheet
import com.pokerlanka.mixora.ui.component.BottomSheetState

@Composable
fun Queue(
    state: BottomSheetState,
    playerBottomSheetState: BottomSheetState,
    modifier: Modifier = Modifier,
    TextBackgroundColor: Color,
    textButtonColor: Color,
    iconButtonColor: Color,
    showInlineLyrics: Boolean,
    playerBackground: PlayerBackgroundStyle = PlayerBackgroundStyle.DEFAULT,
    onToggleLyrics: () -> Unit = {},
    onShowPlayer: () -> Unit = {},
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
    val queueWindows by playerConnection.queueWindows.collectAsStateWithLifecycle()
    // A station plays alone, so there is no list to open until the user adds something behind it.
    val showsQueue = mediaMetadata?.isRadio != true || queueWindows.size > 1

    BottomSheet(
        state = state,
        modifier = modifier,
        background = {
            Box(Modifier.fillMaxSize().background(Color.Unspecified))
        },
        isExpandable = !showInlineLyrics && showsQueue,
        collapsedContent = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PlayerHorizontalPadding, vertical = 12.dp)
                        .windowInsetsPadding(
                            WindowInsets.systemBars.only(
                                WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal,
                            ),
                        ),
            ) {
                val buttonHeight = 44.dp
                val iconSize = 22.dp

                if (showsQueue) {
                    // 1. List / Queue Button (50% width). On the lyrics screen this tab leads
                    // back to the player instead of opening the queue.
                    PlayerQueueButton(
                        icon = if (showInlineLyrics) R.drawable.music_note else R.drawable.queue_music,
                        text = stringResource(if (showInlineLyrics) R.string.player else R.string.queue),
                        onClick = { if (showInlineLyrics) onShowPlayer() else state.expandSoft() },
                        isActive = false,
                        shape = CircleShape,
                        modifier =
                            Modifier
                                .weight(1f)
                                .height(buttonHeight),
                        textButtonColor = textButtonColor,
                        iconButtonColor = iconButtonColor,
                        iconSize = iconSize,
                        textBackgroundColor = TextBackgroundColor,
                        playerBackground = playerBackground,
                    )
                }

                if (mediaMetadata?.isRadio != true) {
                    // 2. Lyrics Button (50% width)
                    PlayerQueueButton(
                        icon = R.drawable.lyrics,
                        text = stringResource(R.string.lyrics),
                        onClick = { onToggleLyrics() },
                        isActive = showInlineLyrics,
                        shape = CircleShape,
                        modifier =
                            Modifier
                                .weight(1f)
                                .height(buttonHeight),
                        textButtonColor = textButtonColor,
                        iconButtonColor = iconButtonColor,
                        iconSize = iconSize,
                        textBackgroundColor = TextBackgroundColor,
                        playerBackground = playerBackground,
                    )
                }
            }
        },
    ) {
        QueuePage(
            state = state,
            playerBottomSheetState = playerBottomSheetState,
            onShowLyrics = { if (!showInlineLyrics) onToggleLyrics() },
        )
    }
}

@Composable
private fun PlayerQueueButton(
    icon: Int,
    onClick: () -> Unit,
    isActive: Boolean,
    enabled: Boolean = true,
    shape: Shape,
    modifier: Modifier = Modifier,
    text: String? = null,
    textButtonColor: Color,
    iconButtonColor: Color,
    iconSize: androidx.compose.ui.unit.Dp,
    textBackgroundColor: Color,
    playerBackground: PlayerBackgroundStyle,
) {
    val buttonModifier =
        Modifier
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick)

    val alphaFactor = if (enabled) 1f else 0.35f

    val appliedModifier =
        if (isActive) {
            modifier.then(buttonModifier.background(textButtonColor)).alpha(alphaFactor)
        } else {
            when (playerBackground) {
                PlayerBackgroundStyle.BLUR, PlayerBackgroundStyle.GRADIENT -> {
                    modifier
                        .then(
                            buttonModifier
                                .background(Color.White.copy(alpha = 0.16f))
                                .border(
                                    width = 1.dp,
                                    color = Color.White.copy(alpha = 0.25f),
                                    shape = shape,
                                ),
                        ).alpha(alphaFactor)
                }

                PlayerBackgroundStyle.DEFAULT -> {
                    modifier
                        .then(
                            buttonModifier
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                                .border(
                                    width = 1.dp,
                                    color = textButtonColor.copy(alpha = 0.3f),
                                    shape = shape,
                                ),
                        ).alpha(alphaFactor)
                }
            }
        }

    val baseTint =
        if (isActive) {
            iconButtonColor
        } else {
            when (playerBackground) {
                PlayerBackgroundStyle.BLUR, PlayerBackgroundStyle.GRADIENT -> {
                    Color.White
                }

                PlayerBackgroundStyle.DEFAULT -> {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                }
            }
        }
    val finalTint = if (enabled) baseTint else baseTint.copy(alpha = 0.5f)

    Box(
        modifier = appliedModifier,
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        ) {
            Icon(
                painter = painterResource(id = icon),
                contentDescription = null,
                modifier = Modifier.size(iconSize),
                tint = finalTint,
            )
            if (!text.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = text,
                    color = finalTint,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
