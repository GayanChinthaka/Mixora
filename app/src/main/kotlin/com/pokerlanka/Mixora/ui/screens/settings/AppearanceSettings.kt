/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.ui.screens.settings

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.navigation.NavController
import com.pokerlanka.mixora.LocalDatabase
import com.pokerlanka.mixora.R
import com.pokerlanka.mixora.constants.CustomThemeColorKey
import com.pokerlanka.mixora.constants.DarkModeKey
import com.pokerlanka.mixora.constants.PlayerBackgroundStyle
import com.pokerlanka.mixora.constants.PureBlackKey
import com.pokerlanka.mixora.constants.QuickPicks
import com.pokerlanka.mixora.constants.QuickPicksKey
import com.pokerlanka.mixora.constants.RadioVisualizerStyle
import com.pokerlanka.mixora.constants.RadioVisualizerStyleKey
import com.pokerlanka.mixora.constants.RandomizeHomeOrderKey
import com.pokerlanka.mixora.constants.ShowCachedPlaylistKey
import com.pokerlanka.mixora.constants.ShowDownloadedPlaylistKey
import com.pokerlanka.mixora.constants.ShowHistoryPlaylistKey
import com.pokerlanka.mixora.constants.ShowLikedPlaylistKey
import com.pokerlanka.mixora.constants.ShowMostStatsPlaylistsKey
import com.pokerlanka.mixora.constants.ShowTopPlaylistKey
import com.pokerlanka.mixora.constants.ShowUploadedPlaylistKey
import com.pokerlanka.mixora.constants.SliderStyle
import com.pokerlanka.mixora.constants.SliderStyleKey
import com.pokerlanka.mixora.constants.TopSize
import com.pokerlanka.mixora.db.MusicDatabase
import com.pokerlanka.mixora.db.entities.PlaylistEntity
import com.pokerlanka.mixora.ui.component.DefaultDialog
import com.pokerlanka.mixora.ui.component.EnumDialog
import com.pokerlanka.mixora.ui.component.Material3SettingsGroup
import com.pokerlanka.mixora.ui.component.PlayerSliderTrack
import com.pokerlanka.mixora.ui.player.VisualizerCanvas
import com.pokerlanka.mixora.ui.player.rememberVisualizerMotion
import com.pokerlanka.mixora.ui.player.title
import com.pokerlanka.mixora.ui.theme.PlayerSliderColors
import com.pokerlanka.mixora.ui.theme.ThemePalettes
import com.pokerlanka.mixora.ui.theme.ThemeSeedPaletteCodec
import com.pokerlanka.mixora.ui.theme.toThemePalette
import com.pokerlanka.mixora.utils.rememberEnumPreference
import com.pokerlanka.mixora.utils.rememberPreference

enum class DarkMode {
    ON,
    OFF,
    AUTO,
}

/** The playlists the app makes itself, which the library can show or hide. */
private enum class LibraryPlaylist(
    val key: Preferences.Key<Boolean>,
    @get:StringRes val title: Int,
) {
    LIKED(ShowLikedPlaylistKey, R.string.liked),
    DOWNLOADED(ShowDownloadedPlaylistKey, R.string.offline),
    TOP(ShowTopPlaylistKey, R.string.my_top),
    CACHED(ShowCachedPlaylistKey, R.string.cached_playlist),
    UPLOADED(ShowUploadedPlaylistKey, R.string.uploaded_playlist),
    HISTORY(ShowHistoryPlaylistKey, R.string.history),
}

@Composable
fun AppearanceSettings(navController: NavController) {
    val context = LocalContext.current
    val database = LocalDatabase.current

    var darkMode by rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.AUTO)
    var pureBlack by rememberPreference(PureBlackKey, defaultValue = false)
    val customThemeColor by rememberPreference(CustomThemeColorKey, defaultValue = ThemePalettes.Default.id)
    var sliderStyle by rememberEnumPreference(SliderStyleKey, defaultValue = SliderStyle.SLIM)
    var radioVisualizerStyle by rememberEnumPreference(RadioVisualizerStyleKey, defaultValue = RadioVisualizerStyle.SWELL)
    var showMostPlaylists by rememberPreference(ShowMostStatsPlaylistsKey, defaultValue = true)
    var topLength by rememberPreference(TopSize, defaultValue = "50")
    var quickPicks by rememberEnumPreference(QuickPicksKey, defaultValue = QuickPicks.QUICK_PICKS)
    var randomizeHome by rememberPreference(RandomizeHomeOrderKey, defaultValue = true)

    val isDark = if (darkMode == DarkMode.AUTO) isSystemInDarkTheme() else darkMode == DarkMode.ON

    var showSliderDialog by rememberSaveable { mutableStateOf(false) }
    var showVisualizerDialog by rememberSaveable { mutableStateOf(false) }
    var showPlaylistsDialog by rememberSaveable { mutableStateOf(false) }
    var showTopLengthDialog by rememberSaveable { mutableStateOf(false) }
    var showQuickPicksDialog by rememberSaveable { mutableStateOf(false) }

    if (showSliderDialog) {
        SliderStyleDialog(
            current = sliderStyle,
            onSelect = {
                sliderStyle = it
                showSliderDialog = false
            },
            onDismiss = { showSliderDialog = false },
        )
    }
    if (showVisualizerDialog) {
        RadioVisualizerDialog(
            current = radioVisualizerStyle,
            onSelect = {
                radioVisualizerStyle = it
                showVisualizerDialog = false
            },
            onDismiss = { showVisualizerDialog = false },
        )
    }

    if (showPlaylistsDialog) {
        LibraryPlaylistsDialog(onDismiss = { showPlaylistsDialog = false })
    }
    if (showTopLengthDialog) {
        TopLengthDialog(
            current = topLength,
            onSave = {
                topLength = it
                showTopLengthDialog = false
            },
            onDismiss = { showTopLengthDialog = false },
        )
    }
    if (showQuickPicksDialog) {
        EnumDialog(
            onDismiss = { showQuickPicksDialog = false },
            onSelect = {
                quickPicks = it
                showQuickPicksDialog = false
            },
            title = stringResource(R.string.set_quick_picks),
            current = quickPicks,
            values = QuickPicks.entries,
            valueText = { it.label() },
        )
    }

    val paletteName =
        remember(customThemeColor) {
            val palette =
                ThemeSeedPaletteCodec.decodeFromPreference(customThemeColor)?.toThemePalette()
                    ?: ThemePalettes.findById(customThemeColor)
                    ?: ThemePalettes.findByPrimaryColor(customThemeColor)
                    ?: ThemePalettes.Default
            val isCustom =
                palette.id.startsWith("custom") ||
                    palette.id.startsWith("random_") ||
                    customThemeColor.startsWith("seedPalette:")
            if (isCustom) {
                ThemeSeedPaletteCodec.extractNameFromPreference(customThemeColor) ?: context.getString(R.string.palette_custom)
            } else {
                context.getString(palette.nameResId)
            }
        }

    SettingsPage(stringResource(R.string.appearance), navController) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ThemeModeCard(R.string.theme_system_default, R.drawable.time_auto, darkMode == DarkMode.AUTO, Modifier.weight(1f)) {
                darkMode = DarkMode.AUTO
            }
            ThemeModeCard(R.string.theme_dark, R.drawable.dark_mode, darkMode == DarkMode.ON, Modifier.weight(1f)) {
                darkMode = DarkMode.ON
            }
            ThemeModeCard(R.string.theme_light, R.drawable.auto_awesome, darkMode == DarkMode.OFF, Modifier.weight(1f)) {
                darkMode = DarkMode.OFF
            }
        }

        Material3SettingsGroup(
            items =
                buildList {
                    if (isDark) {
                        add(
                            switchItem(
                                icon = R.drawable.contrast,
                                title = stringResource(R.string.pure_black),
                                description = stringResource(R.string.pure_black_desc),
                                checked = pureBlack,
                                onCheckedChange = { pureBlack = it },
                            ),
                        )
                    }
                    add(
                        linkItem(
                            icon = R.drawable.format_paint,
                            title = stringResource(R.string.color_palette),
                            description = paletteName,
                            onClick = { navController.navigate("settings/appearance/palette_picker") },
                        ),
                    )
                    add(
                        linkItem(
                            icon = R.drawable.sliders,
                            title = stringResource(R.string.player_slider_style),
                            description = stringResource(sliderStyle.title),
                            onClick = { showSliderDialog = true },
                        ),
                    )
                    add(
                        linkItem(
                            icon = R.drawable.graphic_eq,
                            title = stringResource(R.string.radio_player_animation),
                            description = stringResource(radioVisualizerStyle.title),
                            onClick = { showVisualizerDialog = true },
                        ),
                    )
                },
        )

        Material3SettingsGroup(
            title = stringResource(R.string.home),
            items =
                listOf(
                    linkItem(
                        icon = R.drawable.home_outlined,
                        title = stringResource(R.string.set_quick_picks),
                        description = quickPicks.label(),
                        onClick = { showQuickPicksDialog = true },
                    ),
                    switchItem(
                        icon = R.drawable.shuffle,
                        title = stringResource(R.string.randomize_home_order),
                        description = stringResource(R.string.randomize_home_order_desc),
                        checked = randomizeHome,
                        onCheckedChange = { randomizeHome = it },
                    ),
                ),
        )

        Material3SettingsGroup(
            title = stringResource(R.string.filter_library),
            items =
                listOf(
                    linkItem(
                        icon = R.drawable.library_music,
                        title = stringResource(R.string.library_playlists),
                        description = stringResource(R.string.library_playlists_desc),
                        onClick = { showPlaylistsDialog = true },
                    ),
                    switchItem(
                        icon = R.drawable.stats,
                        title = stringResource(R.string.show_most_stats_playlists),
                        description = stringResource(R.string.show_most_stats_playlists_desc),
                        checked = showMostPlaylists,
                        onCheckedChange = {
                            showMostPlaylists = it
                            if (!it) database.deleteMostPlaylists()
                        },
                    ),
                    linkItem(
                        icon = R.drawable.trending_up,
                        title = stringResource(R.string.top_length),
                        description = topLength,
                        onClick = { showTopLengthDialog = true },
                    ),
                ),
        )
    }
}

private fun MusicDatabase.deleteMostPlaylists() =
    transaction {
        listOf(PlaylistEntity.WEEKLY_MOST_PLAYLIST_ID, PlaylistEntity.MONTHLY_MOST_PLAYLIST_ID).forEach { id ->
            clearPlaylist(id)
            delete(PlaylistEntity(id = id, name = ""))
        }
    }

@Composable
private fun QuickPicks.label() =
    stringResource(
        when (this) {
            QuickPicks.QUICK_PICKS -> R.string.quick_picks
            QuickPicks.LAST_LISTEN -> R.string.last_song_listened
        },
    )

private val SliderStyle.title: Int
    get() =
        when (this) {
            SliderStyle.SLIM -> R.string.slim
            SliderStyle.BALL -> R.string.ball
            SliderStyle.LINE -> R.string.line
        }

@Composable
private fun ThemeModeCard(
    @StringRes title: Int,
    @DrawableRes icon: Int,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = if (isSelected) colors.primaryContainer else colors.surfaceContainerHigh,
                contentColor = if (isSelected) colors.onPrimaryContainer else colors.onSurface,
            ),
        border =
            if (isSelected) {
                BorderStroke(2.dp, colors.primary)
            } else {
                BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.5f))
            },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(28.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(title),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SliderStyleDialog(
    current: SliderStyle,
    onSelect: (SliderStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    val previewColors =
        PlayerSliderColors.getSliderColors(
            MaterialTheme.colorScheme.primary,
            PlayerBackgroundStyle.DEFAULT,
            isSystemInDarkTheme(),
        )

    DefaultDialog(
        onDismiss = onDismiss,
        buttons = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            SliderStyle.entries.forEach { style ->
                val shape = RoundedCornerShape(16.dp)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier =
                        Modifier
                            .aspectRatio(1f)
                            .weight(1f)
                            .clip(shape)
                            .border(
                                1.dp,
                                if (style == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                shape,
                            ).clickable { onSelect(style) }
                            .padding(12.dp),
                ) {
                    Slider(
                        value = 0.5f,
                        onValueChange = {},
                        thumb = { Spacer(Modifier.size(0.dp)) },
                        track = { sliderState ->
                            PlayerSliderTrack(
                                sliderState = sliderState,
                                colors = previewColors,
                                style = style,
                                trackHeight = 3.dp,
                            )
                        },
                        colors = previewColors,
                        enabled = false,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = stringResource(style.title),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun RadioVisualizerDialog(
    current: RadioVisualizerStyle,
    onSelect: (RadioVisualizerStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    val motion = rememberVisualizerMotion(isPlaying = true, followsSound = false)

    DefaultDialog(
        onDismiss = onDismiss,
        title = { Text(stringResource(R.string.radio_player_animation)) },
        buttons = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            RadioVisualizerStyle.entries.forEach { style ->
                val shape = RoundedCornerShape(16.dp)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .border(
                                1.dp,
                                if (style == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                shape,
                            ).selectable(selected = style == current, role = Role.RadioButton) { onSelect(style) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    VisualizerCanvas(
                        style = style,
                        motion = motion,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(44.dp),
                    )
                    Text(
                        text = stringResource(style.title),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryPlaylistsDialog(onDismiss: () -> Unit) {
    DefaultDialog(
        onDismiss = onDismiss,
        title = { Text(stringResource(R.string.library_playlists)) },
        horizontalAlignment = Alignment.Start,
        buttons = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.ok)) }
        },
    ) {
        LibraryPlaylist.entries.forEach { playlist ->
            var shown by rememberPreference(playlist.key, defaultValue = true)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .toggleable(value = shown, role = Role.Checkbox, onValueChange = { shown = it })
                        .padding(vertical = 12.dp, horizontal = 4.dp),
            ) {
                Checkbox(checked = shown, onCheckedChange = null)
                Spacer(Modifier.width(16.dp))
                Text(stringResource(playlist.title), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun TopLengthDialog(
    current: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var length by rememberSaveable { mutableFloatStateOf(current.toFloatOrNull() ?: 50f) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.top_length)) },
        text = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(length.toInt().toString())
                Slider(
                    value = length,
                    onValueChange = { length = it },
                    valueRange = 1f..100f,
                    steps = 98,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(length.toInt().toString()) }) { Text(stringResource(R.string.save)) }
        },
    )
}
