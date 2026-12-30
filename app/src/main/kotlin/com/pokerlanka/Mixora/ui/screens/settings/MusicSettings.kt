/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.ui.screens.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.pokerlanka.mixora.R
import com.pokerlanka.mixora.constants.ContentCountryKey
import com.pokerlanka.mixora.constants.CountryCodeToName
import com.pokerlanka.mixora.constants.HideExplicitKey
import com.pokerlanka.mixora.constants.HideVideoSongsKey
import com.pokerlanka.mixora.constants.HideYoutubeShortsKey
import com.pokerlanka.mixora.constants.SYSTEM_DEFAULT
import com.pokerlanka.mixora.db.entities.Song
import com.pokerlanka.mixora.ui.component.EnumDialog
import com.pokerlanka.mixora.ui.component.Material3SettingsGroup
import com.pokerlanka.mixora.ui.menu.AddToPlaylistDialogOnline
import com.pokerlanka.mixora.ui.menu.CsvColumnMappingDialog
import com.pokerlanka.mixora.ui.menu.CsvImportProgressDialog
import com.pokerlanka.mixora.ui.menu.LoadingScreen
import com.pokerlanka.mixora.utils.rememberPreference
import com.pokerlanka.mixora.viewmodels.BackupRestoreViewModel
import com.pokerlanka.mixora.viewmodels.ConvertedSongLog
import com.pokerlanka.mixora.viewmodels.CsvImportState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** What music the app shows, and playlists brought in from elsewhere. */
@Composable
fun MusicSettings(
    navController: NavController,
    viewModel: BackupRestoreViewModel = hiltViewModel(),
) {
    var contentCountry by rememberPreference(ContentCountryKey, defaultValue = "system")
    var hideExplicit by rememberPreference(HideExplicitKey, defaultValue = false)
    var hideVideoSongs by rememberPreference(HideVideoSongsKey, defaultValue = false)
    var hideYoutubeShorts by rememberPreference(HideYoutubeShortsKey, defaultValue = false)

    var showCountryDialog by rememberSaveable { mutableStateOf(false) }
    if (showCountryDialog) {
        EnumDialog(
            onDismiss = { showCountryDialog = false },
            onSelect = {
                contentCountry = it
                showCountryDialog = false
            },
            title = stringResource(R.string.content_country),
            current = contentCountry,
            values = listOf(SYSTEM_DEFAULT) + CountryCodeToName.keys,
            valueText = { countryName(it) },
        )
    }

    val importedSongs = remember { mutableStateListOf<Song>() }
    var showChoosePlaylistDialogOnline by rememberSaveable {
        mutableStateOf(false)
    }

    var currentImportSong by rememberSaveable { mutableStateOf("") }
    var isProgressStarted by rememberSaveable {
        mutableStateOf(false)
    }

    var progressPercentage by rememberSaveable {
        mutableIntStateOf(0)
    }

    // CSV column mapping state
    var csvImportState by remember { mutableStateOf<CsvImportState?>(null) }
    var showCsvColumnMapping by rememberSaveable { mutableStateOf(false) }
    var showCsvImportProgress by rememberSaveable { mutableStateOf(false) }
    var csvImportProgress by rememberSaveable { mutableIntStateOf(0) }
    val csvRecentLogs = remember { mutableStateListOf<ConvertedSongLog>() }
    var pendingCsvUri by remember { mutableStateOf<Uri?>(null) }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val importPlaylistFromCsv =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            pendingCsvUri = uri
            val previewState = viewModel.previewCsvFile(context, uri)
            csvImportState = previewState
            showCsvColumnMapping = true
        }
    val importM3uLauncherOnline =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            val result = viewModel.loadM3UOnline(context, uri)
            importedSongs.clear()
            importedSongs.addAll(result)

            if (importedSongs.isNotEmpty()) {
                showChoosePlaylistDialogOnline = true
            }
        }

    SettingsPage(stringResource(R.string.settings_music), navController) {
        Material3SettingsGroup(
            items =
                listOf(
                    linkItem(
                        icon = R.drawable.location_on,
                        title = stringResource(R.string.content_country),
                        description = countryName(contentCountry),
                        onClick = { showCountryDialog = true },
                    ),
                    switchItem(
                        icon = R.drawable.explicit,
                        title = stringResource(R.string.hide_explicit),
                        checked = hideExplicit,
                        onCheckedChange = { hideExplicit = it },
                    ),
                    switchItem(
                        icon = R.drawable.slow_motion_video,
                        title = stringResource(R.string.hide_video_songs),
                        checked = hideVideoSongs,
                        onCheckedChange = { hideVideoSongs = it },
                    ),
                    switchItem(
                        icon = R.drawable.hide_image,
                        title = stringResource(R.string.hide_youtube_shorts),
                        checked = hideYoutubeShorts,
                        onCheckedChange = { hideYoutubeShorts = it },
                    ),
                ),
        )

        Material3SettingsGroup(
            title = stringResource(R.string.import_playlist),
            items =
                listOf(
                    linkItem(
                        icon = R.drawable.playlist_add,
                        title = stringResource(R.string.import_online),
                        onClick = { importM3uLauncherOnline.launch(arrayOf("audio/*")) },
                    ),
                    linkItem(
                        icon = R.drawable.playlist_add,
                        title = stringResource(R.string.import_csv),
                        onClick = {
                            importPlaylistFromCsv.launch(
                                arrayOf("text/csv", "text/comma-separated-values", "application/csv", "text/plain"),
                            )
                        },
                    ),
                ),
        )
    }

    AddToPlaylistDialogOnline(
        isVisible = showChoosePlaylistDialogOnline,
        allowSyncing = false,
        initialTextFieldValue = "",
        songs = importedSongs,
        onDismiss = { showChoosePlaylistDialogOnline = false },
        onProgressStart = { newVal -> isProgressStarted = newVal },
        onPercentageChange = { newPercentage -> progressPercentage = newPercentage },
        onSongChange = { currentImportSong = it },
    )

    LoadingScreen(
        isVisible = isProgressStarted,
        value = progressPercentage,
        songTitle = currentImportSong,
    )

    // CSV column mapping dialog
    csvImportState?.let { state ->
        CsvColumnMappingDialog(
            isVisible = showCsvColumnMapping,
            csvState = state,
            onDismiss = {
                showCsvColumnMapping = false
                csvImportState = null
            },
            onConfirm = { mappingState ->
                showCsvColumnMapping = false
                csvImportState = mappingState
                pendingCsvUri?.let { uri ->
                    showCsvImportProgress = true
                    coroutineScope.launch(Dispatchers.Default) {
                        val result =
                            viewModel.importPlaylistFromCsv(
                                context,
                                uri,
                                mappingState,
                                onProgress = { progress ->
                                    csvImportProgress = progress
                                },
                                onLogUpdate = { logs ->
                                    csvRecentLogs.clear()
                                    csvRecentLogs.addAll(logs)
                                },
                            )
                        importedSongs.clear()
                        importedSongs.addAll(result)
                        if (result.isNotEmpty()) {
                            showCsvImportProgress = false
                            csvImportProgress = 0
                            csvRecentLogs.clear()
                            showChoosePlaylistDialogOnline = true
                        }
                    }
                }
            },
        )
    }

    // CSV import progress dialog
    CsvImportProgressDialog(
        isVisible = showCsvImportProgress,
        progress = csvImportProgress,
        recentLogs = csvRecentLogs.toList(),
        onDismiss = {
            // Cannot dismiss while importing
        },
    )
}

@Composable
private fun countryName(code: String) = CountryCodeToName[code] ?: stringResource(R.string.system_default)
