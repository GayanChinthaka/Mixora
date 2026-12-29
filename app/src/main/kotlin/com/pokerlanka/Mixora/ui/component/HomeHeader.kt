/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.ui.component

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.Player
import coil3.compose.AsyncImage
import com.pokerlanka.mixora.R
import com.pokerlanka.mixora.constants.SliderStyle
import com.pokerlanka.mixora.models.MediaMetadata
import com.pokerlanka.mixora.playback.PlayerConnection
import com.pokerlanka.mixora.ui.utils.resize
import com.pokerlanka.mixora.utils.joinToArtistString
import com.pokerlanka.mixora.utils.makeTimeString
import kotlinx.coroutines.delay
import java.time.LocalTime

/** Lines the header up with the section titles and grids below it. */
private val HeaderPadding = 12.dp
private val HeaderMaxWidth = 840.dp

private enum class DayPart(
    @StringRes val greeting: Int,
) {
    MORNING(R.string.good_morning),
    AFTERNOON(R.string.good_afternoon),
    EVENING(R.string.good_evening),
    NIGHT(R.string.good_night),
    ;

    companion object {
        fun of(hour: Int): DayPart =
            when (hour) {
                in 5..11 -> MORNING
                in 12..16 -> AFTERNOON
                in 17..20 -> EVENING
                else -> NIGHT
            }
    }
}

@Composable
fun HomeGreeting(modifier: Modifier = Modifier) {
    var hour by remember { mutableIntStateOf(LocalTime.now().hour) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                hour = LocalTime.now().hour
                delay(60_000)
            }
        }
    }
    val dayPart = DayPart.of(hour)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier =
            modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = HeaderPadding)
                .padding(top = 4.dp, bottom = 14.dp),
    ) {
        Text(
            text = stringResource(dayPart.greeting),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.8).sp,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        GreetingFace(sleepy = dayPart == DayPart.NIGHT, modifier = Modifier.size(52.dp))
    }
}

/** The current song, with play and seek in reach. A tap anywhere else opens the full player. */
@Composable
fun HomeNowPlayingCard(
    mediaMetadata: MediaMetadata,
    isPlaying: Boolean,
    playerConnection: PlayerConnection,
    onOpenPlayer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(26.dp)
    val coverShape = RoundedCornerShape(16.dp)
    val playbackState by playerConnection.playbackState.collectAsStateWithLifecycle()
    val artists = mediaMetadata.artists.joinToArtistString(" ${stringResource(R.string.and)} ") { it.name }

    Column(
        modifier =
            modifier
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = HeaderPadding)
                .padding(bottom = 14.dp)
                .widthIn(max = HeaderMaxWidth)
                .fillMaxWidth()
                .frostedSurface(shape, elevation = 6.dp)
                .clickable(onClick = onOpenPlayer)
                .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = remember(mediaMetadata.thumbnailUrl) { mediaMetadata.thumbnailUrl?.resize(240, 240) },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .size(72.dp)
                        .clip(coverShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
            )

            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 14.dp),
            ) {
                Text(
                    text = mediaMetadata.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (artists.isNotBlank()) {
                    Text(
                        text = artists,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface)
                        .clickable {
                            val isCasting = playerConnection.service.castConnectionHandler?.isCasting?.value == true
                            if (!isCasting && playbackState == Player.STATE_ENDED) {
                                playerConnection.seekTo(0L)
                                playerConnection.play()
                            } else {
                                playerConnection.togglePlayPause()
                            }
                        },
            ) {
                Icon(
                    painter = painterResource(if (isPlaying) R.drawable.pause else R.drawable.play),
                    contentDescription = stringResource(if (isPlaying) R.string.pause else R.string.play),
                    tint = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.size(26.dp),
                )
            }
        }

        NowPlayingTimeline(
            mediaMetadata = mediaMetadata,
            playerConnection = playerConnection,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NowPlayingTimeline(
    mediaMetadata: MediaMetadata,
    playerConnection: PlayerConnection,
) {
    var position by remember(mediaMetadata.id) { mutableLongStateOf(0L) }
    var duration by remember(mediaMetadata.id) {
        mutableLongStateOf(mediaMetadata.duration.coerceAtLeast(0) * 1000L)
    }
    var isDragging by remember(mediaMetadata.id) { mutableStateOf(false) }
    var dragPosition by remember(mediaMetadata.id) { mutableFloatStateOf(0f) }

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, mediaMetadata.id) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val cast = playerConnection.service.castConnectionHandler?.takeIf { it.isCasting.value }
                if (cast != null) {
                    position = cast.castPosition.value
                    cast.castDuration.value.takeIf { it > 0 }?.let { duration = it }
                } else {
                    // The player can still be starting up; the next pass picks it up.
                    runCatching { playerConnection.player }.getOrNull()?.let { player ->
                        position = player.currentPosition
                        player.duration.takeIf { it > 0 }?.let { duration = it }
                    }
                }
                delay(500)
            }
        }
    }

    if (duration <= 0L) {
        // A live stream, or a length that is not known yet: there is nothing to seek in.
        Spacer(Modifier.height(8.dp))
        return
    }

    val shown = if (isDragging) dragPosition.toLong() else position.coerceIn(0L, duration)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(horizontal = 2.dp),
    ) {
        TimeLabel(shown)
        Slider(
            value = shown.toFloat(),
            valueRange = 0f..duration.toFloat(),
            onValueChange = {
                isDragging = true
                dragPosition = it
            },
            onValueChangeFinished = {
                if (isDragging) {
                    val target = dragPosition.toLong().coerceIn(0L, duration)
                    playerConnection.seekTo(target)
                    position = target
                    isDragging = false
                }
            },
            thumb = { Spacer(Modifier.size(0.dp)) },
            track = { sliderState ->
                PlayerSliderTrack(
                    sliderState = sliderState,
                    colors =
                        SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
                        ),
                    style = SliderStyle.BALL,
                    trackHeight = 4.dp,
                )
            },
            modifier =
                Modifier
                    .weight(1f)
                    .height(40.dp),
        )
        TimeLabel(duration)
    }
}

@Composable
private fun TimeLabel(millis: Long) {
    Text(
        text = makeTimeString(millis),
        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
    )
}
