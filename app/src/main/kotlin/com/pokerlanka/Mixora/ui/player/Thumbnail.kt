/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import com.pokerlanka.mixora.LocalPlayerConnection
import com.pokerlanka.mixora.R
import com.pokerlanka.mixora.constants.CropAlbumArtKey
import com.pokerlanka.mixora.constants.PlayerBackgroundStyle
import com.pokerlanka.mixora.constants.PlayerBackgroundStyleKey
import com.pokerlanka.mixora.constants.PlayerHorizontalPadding
import com.pokerlanka.mixora.constants.SwipeThumbnailKey
import com.pokerlanka.mixora.constants.ThumbnailCornerRadius
import com.pokerlanka.mixora.models.isRadio
import com.pokerlanka.mixora.models.isRadioId
import com.pokerlanka.mixora.ui.component.CastButton
import com.pokerlanka.mixora.ui.component.StationArtwork
import com.pokerlanka.mixora.utils.makeTimeString
import com.pokerlanka.mixora.utils.rememberEnumPreference
import com.pokerlanka.mixora.utils.rememberPreference
import kotlinx.coroutines.delay

/**
 * Pre-calculated thumbnail dimensions to avoid repeated calculations during recomposition.
 * All values are computed once and cached.
 */
@Immutable
data class ThumbnailDimensions(
    val itemWidth: Dp,
    val containerSize: Dp,
    val thumbnailSize: Dp,
    val cornerRadius: Dp
)

/**
 * Calculate thumbnail dimensions once based on container size.
 * This function is marked as @Stable to indicate it produces stable results.
 * In landscape mode, uses the smaller dimension (height) to ensure square thumbnail fits.
 */
@Stable
private fun calculateThumbnailDimensions(
    containerWidth: Dp,
    containerHeight: Dp = containerWidth,
    horizontalPadding: Dp = PlayerHorizontalPadding,
    cornerRadius: Dp = ThumbnailCornerRadius,
    isLandscape: Boolean = false
): ThumbnailDimensions {
    // In landscape, use height as the constraining dimension for a square thumbnail
    val effectiveSize = if (isLandscape) {
        minOf(containerWidth, containerHeight) - (horizontalPadding * 2)
    } else {
        containerWidth - (horizontalPadding * 2)
    }
    return ThumbnailDimensions(
        itemWidth = containerWidth,
        containerSize = containerWidth,
        thumbnailSize = effectiveSize,
        cornerRadius = cornerRadius * 2
    )
}

/**
 * Get text color based on player background style.
 * Computed once per background style change.
 */
@Stable
@Composable
private fun getTextColor(playerBackground: PlayerBackgroundStyle): Color {
    return when (playerBackground) {
        PlayerBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.onBackground
        PlayerBackgroundStyle.BLUR -> Color.White
        PlayerBackgroundStyle.GRADIENT -> Color.White
    }
}

@Composable
fun Thumbnail(
    sliderPositionProvider: () -> Long?,
    modifier: Modifier = Modifier,
    isPlayerExpanded: () -> Boolean = { true },
    isLandscape: Boolean = false,
    onSleepTimerClick: () -> Unit = {},
    sleepTimerEnabled: Boolean = false,
    sleepTimerTimeLeft: Long = 0L,
) {
    val playerConnection = LocalPlayerConnection.current ?: return

    // Collect states from PlayerConnection
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
    val error by playerConnection.error.collectAsState()
    val queueTitle by playerConnection.queueTitle.collectAsStateWithLifecycle()
    val queueWindows by playerConnection.queueWindows.collectAsStateWithLifecycle()
    val currentWindowIndex by playerConnection.currentWindowIndex.collectAsStateWithLifecycle()

    // Preferences
    val swipeThumbnail by rememberPreference(SwipeThumbnailKey, true)
    val cropArtwork by rememberPreference(CropAlbumArtKey, false)
    val playerBackground by rememberEnumPreference(
        key = PlayerBackgroundStyleKey,
        defaultValue = PlayerBackgroundStyle.DEFAULT
    )

    // Pre-calculate text color based on background style
    val textBackgroundColor = getTextColor(playerBackground)

    // Pager state
    val pageCount = if (queueWindows.isNotEmpty()) queueWindows.size else 1
    val initialPage = remember {
        currentWindowIndex.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
    }
    val pagerState = rememberPagerState(
        initialPage = initialPage,
        pageCount = { if (queueWindows.isNotEmpty()) queueWindows.size else 1 }
    )

    val isDragged by pagerState.interactionSource.collectIsDraggedAsState()
    var userSwiped by remember { mutableStateOf(false) }

    LaunchedEffect(isDragged) {
        if (isDragged) {
            userSwiped = true
        }
    }

    // Synchronize pager when currentWindowIndex changes externally
    LaunchedEffect(currentWindowIndex) {
        if (currentWindowIndex in 0 until pagerState.pageCount && !userSwiped) {
            if (pagerState.currentPage != currentWindowIndex) {
                pagerState.animateScrollToPage(currentWindowIndex)
            }
        }
    }

    // Synchronize playback position only when user swipes to a settled page
    LaunchedEffect(pagerState.isScrollInProgress) {
        if (!pagerState.isScrollInProgress && userSwiped) {
            userSwiped = false
            val targetPage = pagerState.settledPage
            val currentIdx = playerConnection.currentWindowIndex.value
            if (targetPage in queueWindows.indices && targetPage != currentIdx) {
                val window = queueWindows[targetPage]
                val isCasting = playerConnection.service.castConnectionHandler?.isCasting?.value == true
                val castHandler = playerConnection.service.castConnectionHandler
                if (isCasting) {
                    val mediaId = window.mediaItem.mediaId
                    val navigated = castHandler?.navigateToMediaIfInQueue(mediaId) ?: false
                    if (!navigated) {
                        playerConnection.player.seekToDefaultPosition(window.firstPeriodIndex)
                    }
                } else {
                    playerConnection.player.seekToDefaultPosition(window.firstPeriodIndex)
                    playerConnection.player.playWhenReady = true
                }
            }
        }
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                // Use hardware layer for entire Thumbnail to ensure smooth 120Hz animations
                compositingStrategy = CompositingStrategy.Offscreen
            }
    ) {
        // Error view
        AnimatedVisibility(
            visible = error != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .padding(32.dp)
                .align(Alignment.Center),
        ) {
            error?.let { playbackError ->
                PlaybackError(
                    error = playbackError,
                    isRadio = mediaMetadata?.isRadio == true,
                    retry = playerConnection.player::prepare,
                )
            }
        }

        // Main thumbnail view
        AnimatedVisibility(
            visible = error == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .fillMaxSize()
                .then(if (!isLandscape) Modifier.statusBarsPadding() else Modifier),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = if (isLandscape) Arrangement.Center else Arrangement.Top
            ) {
                // Now Playing header - hide in landscape mode
                if (!isLandscape) {
                    ThumbnailHeader(
                        queueTitle = queueTitle,
                        albumTitle = mediaMetadata?.album?.title,
                        textColor = textBackgroundColor,
                        onSleepTimerClick = onSleepTimerClick,
                        sleepTimerEnabled = sleepTimerEnabled,
                        sleepTimerTimeLeft = sleepTimerTimeLeft,
                    )
                }

                // Thumbnail content
                BoxWithConstraints(
                    contentAlignment = Alignment.Center,
                    modifier = if (isLandscape) {
                        Modifier.weight(1f, false)
                    } else {
                        Modifier.fillMaxSize()
                    }
                ) {
                    val dimensions = remember(maxWidth, maxHeight, isLandscape) {
                        calculateThumbnailDimensions(
                            containerWidth = maxWidth,
                            containerHeight = maxHeight,
                            isLandscape = isLandscape
                        )
                    }

                    val isScrollEnabled by remember(swipeThumbnail) {
                        derivedStateOf { swipeThumbnail && isPlayerExpanded() }
                    }

                    HorizontalPager(
                        state = pagerState,
                        userScrollEnabled = isScrollEnabled,
                        beyondViewportPageCount = 1,
                        key = { page ->
                            if (page in queueWindows.indices) {
                                val window = queueWindows[page]
                                "${window.firstPeriodIndex}_${window.mediaItem.mediaId}_$page"
                            } else {
                                mediaMetadata?.id ?: page.toString()
                            }
                        },
                        modifier = if (isLandscape) {
                            Modifier.size(dimensions.thumbnailSize + (PlayerHorizontalPadding * 2))
                        } else {
                            Modifier.fillMaxSize()
                        }
                    ) { page ->
                        val window = queueWindows.getOrNull(page)
                        val mediaItem = window?.mediaItem ?: playerConnection.player.currentMediaItem
                        if (mediaItem != null) {
                            ThumbnailItem(
                                item = mediaItem,
                                dimensions = dimensions,
                                textBackgroundColor = textBackgroundColor,
                                playerConnection = playerConnection,
                                isLandscape = isLandscape,
                                cropArtwork = cropArtwork,
                                currentMediaId = mediaMetadata?.id,
                                currentMediaThumbnail = mediaMetadata?.thumbnailUrl
                            )
                        } else {
                            HiddenThumbnailPlaceholder(
                                textBackgroundColor = textBackgroundColor
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Header component showing "Now Playing" and queue/album title.
 */
@Composable
private fun ThumbnailHeader(
    queueTitle: String?,
    albumTitle: String?,
    textColor: Color,
    modifier: Modifier = Modifier,
    onSleepTimerClick: () -> Unit = {},
    sleepTimerEnabled: Boolean = false,
    sleepTimerTimeLeft: Long = 0L,
) {
    val playerConnection = LocalPlayerConnection.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 48.dp)
        ) {
            Text(
                text = stringResource(R.string.now_playing),
                style = MaterialTheme.typography.titleMedium,
                color = textColor
            )
            val playingFrom = queueTitle ?: albumTitle
            if (!playingFrom.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = playingFrom,
                    style = MaterialTheme.typography.titleMedium,
                    color = textColor.copy(alpha = 0.8f),
                    maxLines = 1,
                    modifier = Modifier.basicMarquee()
                )
            }
        }

        IconButton(
            onClick = onSleepTimerClick,
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            if (sleepTimerEnabled) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        painter = painterResource(R.drawable.bedtime),
                        contentDescription = stringResource(R.string.sleep_timer),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = makeTimeString(sleepTimerTimeLeft),
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor,
                        fontSize = 9.sp
                    )
                }
            } else {
                Icon(
                    painter = painterResource(R.drawable.bedtime),
                    contentDescription = stringResource(R.string.sleep_timer),
                    tint = textColor.copy(alpha = 0.7f)
                )
            }
        }
    }
}

/**
 * Individual thumbnail item in the carousel.
 */
@Composable
private fun ThumbnailItem(
    item: MediaItem,
    dimensions: ThumbnailDimensions,
    textBackgroundColor: Color,
    playerConnection: com.pokerlanka.mixora.playback.PlayerConnection,
    isLandscape: Boolean = false,
    cropArtwork: Boolean = false,
    currentMediaId: String? = null,
    currentMediaThumbnail: String? = null,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current

    // Center play/pause circular ripple state
    var centerTapPulseKey by remember { mutableIntStateOf(0) }
    var centerTapIsPlaying by remember { mutableStateOf(true) }

    // Double-tap seek state (kept inside the thumbnail so the curved ripple aligns to the art)
    var showSeekBack by remember { mutableStateOf(false) }
    var showSeekForward by remember { mutableStateOf(false) }
    var backSeekSeconds by remember { mutableIntStateOf(0) }
    var forwardSeekSeconds by remember { mutableIntStateOf(0) }
    var seekPulseKey by remember { mutableIntStateOf(0) }
    var pendingTargetMs by remember { mutableStateOf<Long?>(null) }
    var pendingTapZone by remember { mutableStateOf<ThumbnailTapZone?>(null) }
    var pendingTapNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(currentMediaId) {
        centerTapPulseKey = 0
        showSeekBack = false
        showSeekForward = false
        backSeekSeconds = 0
        forwardSeekSeconds = 0
        seekPulseKey = 0
        pendingTargetMs = null
        pendingTapZone = null
    }

    LaunchedEffect(pendingTapZone, pendingTapNonce) {
        if (pendingTapZone != null) {
            delay(DOUBLE_TAP_SEEK_TIMEOUT_MS)
            pendingTapZone = null
        }
    }

    LaunchedEffect(seekPulseKey) {
        if (seekPulseKey > 0) {
            delay(SEEK_OVERLAY_DURATION_MS)
            showSeekBack = false
            showSeekForward = false
            pendingTargetMs = null
            // Reset the numeric read-out only after AnimatedVisibility finishes fading out.
            delay(SEEK_RESET_AFTER_FADE_MS)
            backSeekSeconds = 0
            forwardSeekSeconds = 0
        }
    }

    fun toggleCenterPlayPause() {
        val castHandler = playerConnection.service.castConnectionHandler
        val isCasting = castHandler?.isCasting?.value == true
        val castIsPlaying = castHandler?.castIsPlaying?.value == true
        val playbackState = playerConnection.playbackState.value

        val willBePlaying =
            if (isCasting) {
                if (castIsPlaying) {
                    castHandler.pause()
                    false
                } else {
                    castHandler.play()
                    true
                }
            } else if (playbackState == Player.STATE_ENDED) {
                playerConnection.player.seekTo(0, 0)
                playerConnection.player.playWhenReady = true
                true
            } else {
                val nextPlaying = !playerConnection.player.playWhenReady
                playerConnection.togglePlayPause()
                nextPlaying
            }

        centerTapIsPlaying = willBePlaying
        centerTapPulseKey++
    }

    fun performSeek(forward: Boolean) {
        // Live sound has nothing to go back or forward to.
        if (playerConnection.mediaMetadata.value?.isRadio == true) return
        val castHandler = playerConnection.service.castConnectionHandler
        val isCasting = castHandler?.isCasting?.value == true
        val currentPosition =
            if (isCasting) {
                castHandler.castPosition.value
            } else {
                playerConnection.player.currentPosition
            }
        val rawDuration =
            if (isCasting) {
                castHandler.castDuration.value
            } else {
                playerConnection.player.duration
            }
        val metadataDuration =
            playerConnection.mediaMetadata.value
                ?.duration
                ?.takeIf { it > 0 }
                ?.toLong()
                ?.times(1000L)
        val durationMs = rawDuration.takeIf { it > 0L && it != C.TIME_UNSET } ?: metadataDuration

        val continuing = if (forward) showSeekForward else showSeekBack
        val deltaMs = if (forward) DOUBLE_TAP_SEEK_STEP_MS else -DOUBLE_TAP_SEEK_STEP_MS
        val targetMs =
            computeSeekTargetMs(
                currentPositionMs = currentPosition,
                pendingTargetMs = pendingTargetMs,
                durationMs = durationMs,
                deltaMs = deltaMs,
                continuing = continuing,
            )
        pendingTargetMs = targetMs

        if (forward) {
            showSeekBack = false
            backSeekSeconds = 0
            forwardSeekSeconds =
                if (continuing) {
                    forwardSeekSeconds + DOUBLE_TAP_SEEK_STEP_SECONDS
                } else {
                    DOUBLE_TAP_SEEK_STEP_SECONDS
                }
            showSeekForward = true
        } else {
            showSeekForward = false
            forwardSeekSeconds = 0
            backSeekSeconds =
                if (continuing) {
                    backSeekSeconds + DOUBLE_TAP_SEEK_STEP_SECONDS
                } else {
                    DOUBLE_TAP_SEEK_STEP_SECONDS
                }
            showSeekBack = true
        }

        seekPulseKey++
        playerConnection.seekTo(targetMs)
        haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
    }

    Box(
        modifier = modifier
            .then(
                if (isLandscape) {
                    Modifier.size(dimensions.thumbnailSize + (PlayerHorizontalPadding * 2))
                } else {
                    Modifier
                        .width(dimensions.itemWidth)
                        .fillMaxSize()
                }
            )
            .padding(horizontal = PlayerHorizontalPadding)
            .graphicsLayer {
                // Render entire thumbnail item on separate hardware layer for smooth animations
                compositingStrategy = CompositingStrategy.Offscreen
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(dimensions.thumbnailSize)
                .clip(RoundedCornerShape(dimensions.cornerRadius))
        ) {
            val artworkUriToUse = if (item.mediaId == currentMediaId && !currentMediaThumbnail.isNullOrBlank()) {
                currentMediaThumbnail
            } else {
                item.mediaMetadata.artworkUri?.toString()
            }

            if (item.mediaId.isRadioId) {
                StationArtwork(
                    iconUrl = artworkUriToUse,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                ThumbnailImage(
                    artworkUri = artworkUriToUse,
                    cropArtwork = cropArtwork
                )
            }

            // Center play/pause circular fade-out ripple with icon
            CenterTapRipple(
                pulseKey = centerTapPulseKey,
                isPlaying = centerTapIsPlaying,
                modifier = Modifier.matchParentSize(),
            )

            // Touch zone detector (left 1/3 back, center 1/3 play/pause, right 1/3 forward).
            // Sits beneath CastButton so Cast taps are not intercepted.
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .pointerInput(item.mediaId) {
                        detectTapGestures(
                            onTap = { offset ->
                                val zone = thumbnailTapZoneOf(offset.x, size.width.toFloat())
                                when (
                                    resolveSeekTap(
                                        zone = zone,
                                        pendingZone = pendingTapZone,
                                        isSeekBackActive = showSeekBack,
                                        isSeekForwardActive = showSeekForward,
                                    )
                                ) {
                                    SeekTapOutcome.TOGGLE_PLAY_PAUSE -> {
                                        pendingTapZone = null
                                        toggleCenterPlayPause()
                                    }

                                    SeekTapOutcome.SEEK_BACK -> {
                                        pendingTapZone = null
                                        performSeek(forward = false)
                                    }

                                    SeekTapOutcome.SEEK_FORWARD -> {
                                        pendingTapZone = null
                                        performSeek(forward = true)
                                    }

                                    SeekTapOutcome.NONE -> {
                                        pendingTapZone = zone
                                        pendingTapNonce++
                                    }
                                }
                            }
                        )
                    }
            )

            SeekAnimationOverlay(
                showSeekBack = showSeekBack,
                showSeekForward = showSeekForward,
                backSeekSeconds = backSeekSeconds,
                forwardSeekSeconds = forwardSeekSeconds,
                pulseKey = seekPulseKey,
                modifier = Modifier.matchParentSize(),
            )

            // Cast button at top-right corner of thumbnail
            CastButton(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                tintColor = textBackgroundColor
            )
        }
    }
}

/**
 * Placeholder shown when thumbnail is hidden.
 */
@Composable
private fun HiddenThumbnailPlaceholder(
    textBackgroundColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.small_icon),
            contentDescription = null,
            modifier = Modifier.size(120.dp)
        )
    }
}

/**
 * Actual thumbnail image with caching and hardware layer rendering.
 */
@Composable
private fun ThumbnailImage(
    artworkUri: String?,
    cropArtwork: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                // Use offscreen compositing for hardware acceleration during animations
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(artworkUri)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .networkCachePolicy(CachePolicy.ENABLED)
                .build(),
            contentDescription = null,
            contentScale = if (cropArtwork) ContentScale.Crop else ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
    }
}
