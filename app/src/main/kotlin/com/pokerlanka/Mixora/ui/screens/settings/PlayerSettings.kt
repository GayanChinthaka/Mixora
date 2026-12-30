/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import com.pokerlanka.mixora.LocalPlayerConnection
import com.pokerlanka.mixora.R
import com.pokerlanka.mixora.constants.AudioNormalizationKey
import com.pokerlanka.mixora.constants.AudioQuality
import com.pokerlanka.mixora.constants.AudioQualityKey
import com.pokerlanka.mixora.constants.AutoSkipNextOnErrorKey
import com.pokerlanka.mixora.constants.CrossfadeDurationKey
import com.pokerlanka.mixora.constants.CrossfadeEnabledKey
import com.pokerlanka.mixora.constants.CrossfadeGaplessKey
import com.pokerlanka.mixora.constants.EnableGoogleCastKey
import com.pokerlanka.mixora.constants.EndlessMusicKey
import com.pokerlanka.mixora.constants.KeepScreenOn
import com.pokerlanka.mixora.constants.PauseOnMute
import com.pokerlanka.mixora.constants.PersistentQueueKey
import com.pokerlanka.mixora.constants.PreventDuplicateTracksInQueueKey
import com.pokerlanka.mixora.constants.ResumeOnBluetoothConnectKey
import com.pokerlanka.mixora.constants.SkipSilenceKey
import com.pokerlanka.mixora.constants.SwipeThumbnailKey
import com.pokerlanka.mixora.constants.SwipeToRemoveSongKey
import com.pokerlanka.mixora.ui.component.EnumDialog
import com.pokerlanka.mixora.ui.component.Material3SettingsGroup
import com.pokerlanka.mixora.ui.component.Material3SettingsItem
import com.pokerlanka.mixora.utils.rememberEnumPreference
import com.pokerlanka.mixora.utils.rememberPreference
import kotlin.math.roundToInt

private const val MAX_CROSSFADE_SECONDS = 15

@Composable
fun PlayerSettings(navController: NavController) {
    val playerConnection = LocalPlayerConnection.current

    var audioQuality by rememberEnumPreference(AudioQualityKey, defaultValue = AudioQuality.AUTO)
    var crossfadeEnabled by rememberPreference(CrossfadeEnabledKey, defaultValue = false)
    var crossfadeDuration by rememberPreference(CrossfadeDurationKey, defaultValue = 5f)
    var crossfadeGapless by rememberPreference(CrossfadeGaplessKey, defaultValue = true)
    var skipSilence by rememberPreference(SkipSilenceKey, defaultValue = false)
    var audioNormalization by rememberPreference(AudioNormalizationKey, defaultValue = true)
    var endlessMusic by rememberPreference(EndlessMusicKey, defaultValue = true)
    var persistentQueue by rememberPreference(PersistentQueueKey, defaultValue = true)
    var preventDuplicates by rememberPreference(PreventDuplicateTracksInQueueKey, defaultValue = false)
    var autoSkipOnError by rememberPreference(AutoSkipNextOnErrorKey, defaultValue = false)
    var swipeToChangeSong by rememberPreference(SwipeThumbnailKey, defaultValue = true)
    var swipeToRemoveSong by rememberPreference(SwipeToRemoveSongKey, defaultValue = true)
    var pauseOnMute by rememberPreference(PauseOnMute, defaultValue = false)
    var resumeOnBluetooth by rememberPreference(ResumeOnBluetoothConnectKey, defaultValue = false)
    var keepScreenOn by rememberPreference(KeepScreenOn, defaultValue = false)
    var googleCast by rememberPreference(EnableGoogleCastKey, defaultValue = true)

    var showAudioQualityDialog by remember { mutableStateOf(false) }
    if (showAudioQualityDialog) {
        EnumDialog(
            onDismiss = { showAudioQualityDialog = false },
            onSelect = {
                audioQuality = it
                showAudioQualityDialog = false
            },
            title = stringResource(R.string.audio_quality),
            current = audioQuality,
            values = AudioQuality.entries,
            valueText = { it.label() },
        )
    }

    SettingsPage(stringResource(R.string.player_and_audio), navController) {
        Material3SettingsGroup(
            title = stringResource(R.string.settings_sound),
            items =
                buildList {
                    add(
                        linkItem(
                            icon = R.drawable.graphic_eq,
                            title = stringResource(R.string.audio_quality),
                            description = audioQuality.label(),
                            onClick = { showAudioQualityDialog = true },
                        ),
                    )
                    add(
                        crossfadeItem(
                            seconds = if (crossfadeEnabled) crossfadeDuration.roundToInt() else 0,
                            onChange = { seconds ->
                                crossfadeEnabled = seconds > 0
                                if (seconds > 0) crossfadeDuration = seconds.toFloat()
                            },
                        ),
                    )
                    if (crossfadeEnabled) {
                        add(
                            switchItem(
                                icon = R.drawable.album,
                                title = stringResource(R.string.crossfade_gapless),
                                description = stringResource(R.string.crossfade_gapless_desc),
                                checked = crossfadeGapless,
                                onCheckedChange = { crossfadeGapless = it },
                            ),
                        )
                    }
                    add(
                        switchItem(
                            icon = R.drawable.fast_forward,
                            title = stringResource(R.string.skip_silence),
                            description = stringResource(R.string.skip_silence_desc),
                            checked = skipSilence,
                            onCheckedChange = { skipSilence = it },
                        ),
                    )
                    add(
                        switchItem(
                            icon = R.drawable.volume_up,
                            title = stringResource(R.string.audio_normalization),
                            checked = audioNormalization,
                            onCheckedChange = { audioNormalization = it },
                        ),
                    )
                },
        )

        Material3SettingsGroup(
            title = stringResource(R.string.queue),
            items =
                listOf(
                    switchItem(
                        icon = R.drawable.all_inclusive,
                        title = stringResource(R.string.endless_music),
                        description = stringResource(R.string.endless_music_desc),
                        checked = endlessMusic,
                        onCheckedChange = {
                            endlessMusic = it
                            if (!it) playerConnection?.service?.clearAutomix()
                        },
                    ),
                    switchItem(
                        icon = R.drawable.queue_music,
                        title = stringResource(R.string.persistent_queue),
                        description = stringResource(R.string.persistent_queue_desc),
                        checked = persistentQueue,
                        onCheckedChange = { persistentQueue = it },
                    ),
                    switchItem(
                        icon = R.drawable.queue_music,
                        title = stringResource(R.string.prevent_duplicate_tracks_in_queue),
                        description = stringResource(R.string.prevent_duplicate_tracks_in_queue_desc),
                        checked = preventDuplicates,
                        onCheckedChange = { preventDuplicates = it },
                    ),
                    switchItem(
                        icon = R.drawable.skip_next,
                        title = stringResource(R.string.auto_skip_next_on_error),
                        description = stringResource(R.string.auto_skip_next_on_error_desc),
                        checked = autoSkipOnError,
                        onCheckedChange = { autoSkipOnError = it },
                    ),
                ),
        )

        Material3SettingsGroup(
            title = stringResource(R.string.gestures),
            items =
                listOf(
                    switchItem(
                        icon = R.drawable.swipe,
                        title = stringResource(R.string.swipe_to_change_song),
                        description = stringResource(R.string.swipe_to_change_song_desc),
                        checked = swipeToChangeSong,
                        onCheckedChange = { swipeToChangeSong = it },
                    ),
                    switchItem(
                        icon = R.drawable.swipe,
                        title = stringResource(R.string.swipe_song_to_remove),
                        checked = swipeToRemoveSong,
                        onCheckedChange = { swipeToRemoveSong = it },
                    ),
                ),
        )

        Material3SettingsGroup(
            title = stringResource(R.string.misc),
            items =
                listOf(
                    switchItem(
                        icon = R.drawable.volume_off_pause,
                        title = stringResource(R.string.pause_music_when_media_is_muted),
                        checked = pauseOnMute,
                        onCheckedChange = { pauseOnMute = it },
                    ),
                    switchItem(
                        icon = R.drawable.bluetooth,
                        title = stringResource(R.string.resume_on_bluetooth_connect),
                        checked = resumeOnBluetooth,
                        onCheckedChange = { resumeOnBluetooth = it },
                    ),
                    switchItem(
                        icon = R.drawable.screenshot,
                        title = stringResource(R.string.keep_screen_on_when_player_is_expanded),
                        checked = keepScreenOn,
                        onCheckedChange = { keepScreenOn = it },
                    ),
                    switchItem(
                        icon = R.drawable.cast,
                        title = stringResource(R.string.google_cast),
                        description = stringResource(R.string.google_cast_description),
                        checked = googleCast,
                        onCheckedChange = { googleCast = it },
                    ),
                ),
        )
    }
}

@Composable
private fun AudioQuality.label() =
    stringResource(
        when (this) {
            AudioQuality.AUTO -> R.string.audio_quality_auto
            AudioQuality.HIGH -> R.string.audio_quality_high
            AudioQuality.LOW -> R.string.audio_quality_low
        },
    )

/** One slider for the switch and the length: 0 is off. */
@Composable
private fun crossfadeItem(
    seconds: Int,
    onChange: (Int) -> Unit,
) = Material3SettingsItem(
    icon = painterResource(R.drawable.linear_scale),
    title = { Text(stringResource(R.string.crossfade)) },
    description = {
        var dragged by remember(seconds) { mutableFloatStateOf(seconds.toFloat()) }
        val shown = dragged.roundToInt()
        Column {
            Text(stringResource(R.string.crossfade_desc))
            Text(if (shown == 0) stringResource(R.string.off) else pluralStringResource(R.plurals.seconds, shown, shown))
            Slider(
                value = dragged,
                onValueChange = { dragged = it },
                onValueChangeFinished = { onChange(shown) },
                valueRange = 0f..MAX_CROSSFADE_SECONDS.toFloat(),
                steps = MAX_CROSSFADE_SECONDS - 1,
            )
        }
    },
)
