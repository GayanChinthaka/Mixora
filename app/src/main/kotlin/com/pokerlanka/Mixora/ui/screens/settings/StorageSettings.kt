/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.ui.screens.settings

import android.text.format.Formatter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.media3.datasource.cache.Cache
import androidx.navigation.NavController
import coil3.annotation.ExperimentalCoilApi
import coil3.imageLoader
import com.pokerlanka.mixora.LocalDatabase
import com.pokerlanka.mixora.LocalPlayerConnection
import com.pokerlanka.mixora.R
import com.pokerlanka.mixora.constants.AutoDownloadOnLikeKey
import com.pokerlanka.mixora.constants.MaxSongCacheSizeKey
import com.pokerlanka.mixora.extensions.tryOrNull
import com.pokerlanka.mixora.ui.component.ActionPromptDialog
import com.pokerlanka.mixora.ui.component.Material3SettingsGroup
import com.pokerlanka.mixora.ui.component.Material3SettingsItem
import com.pokerlanka.mixora.utils.rememberPreference
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okio.ByteString.Companion.encodeUtf8


@OptIn(ExperimentalCoilApi::class)
@Composable
fun StorageSettings(
    navController: NavController
) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    // None of these exist while the player is still starting, and images have none in incognito.
    val service = LocalPlayerConnection.current?.service
    val imageDiskCache = context.imageLoader.diskCache
    val playerCache = service?.playerCache
    val downloadCache = service?.downloadCache

    val coroutineScope = rememberCoroutineScope()
    val songCacheString = stringResource(R.string.song_cache).lowercase()
    val (maxSongCacheSize, onMaxSongCacheSizeChange) = rememberPreference(
        key = MaxSongCacheSizeKey,
        defaultValue = 1024
    )
    var autoDownloadOnLike by rememberPreference(AutoDownloadOnLikeKey, defaultValue = false)

    var clearDownloads by remember { mutableStateOf(false) }
    var clearCacheDialog by remember { mutableStateOf(false) }
    var clearImageCacheDialog by remember { mutableStateOf(false) }
    var clearRomanizationCacheDialog by remember { mutableStateOf(false) }

    // State for the confirmation dialog
    var showCacheWarningDialog by remember { mutableStateOf(false) }
    var pendingCacheSize by remember { mutableIntStateOf(0) }

    var imageCacheSize by remember { mutableLongStateOf(0L) }
    var playerCacheSize by remember { mutableLongStateOf(0L) }
    var downloadCacheSize by remember { mutableLongStateOf(0L) }
    val playerCacheProgress by animateFloatAsState(
        targetValue =
            if (maxSongCacheSize > 0) (playerCacheSize.toFloat() / (maxSongCacheSize * MB)).coerceIn(0f, 1f) else 0f,
        label = "playerCacheProgress",
    )

    LaunchedEffect(maxSongCacheSize, playerCache) {
        if (maxSongCacheSize == 0) {
            coroutineScope.launch(Dispatchers.IO) { playerCache?.clear() }
        }
    }

    LaunchedEffect(imageDiskCache, playerCache, downloadCache) {
        while (isActive) {
            imageCacheSize = imageDiskCache?.size ?: 0
            playerCacheSize = tryOrNull { playerCache?.cacheSpace } ?: 0
            downloadCacheSize = tryOrNull { downloadCache?.cacheSpace } ?: 0
            delay(500)
        }
    }

    if (clearDownloads) {
        ActionPromptDialog(
            title = stringResource(R.string.clear_all_downloads),
            onDismiss = { clearDownloads = false },
            onConfirm = {
                coroutineScope.launch(Dispatchers.IO) { downloadCache?.clear() }
                clearDownloads = false
            },
            onCancel = { clearDownloads = false },
            content = {
                Text(text = stringResource(R.string.clear_downloads_dialog))
            },
        )
    }
    if (clearCacheDialog) {
        ActionPromptDialog(
            title = stringResource(R.string.clear_song_cache),
            onDismiss = { clearCacheDialog = false },
            onConfirm = {
                coroutineScope.launch(Dispatchers.IO) { playerCache?.clear() }
                clearCacheDialog = false
            },
            onCancel = { clearCacheDialog = false },
            content = {
                Text(text = stringResource(R.string.clear_song_cache_dialog))
            },
        )
    }
    if (clearRomanizationCacheDialog) {
        ActionPromptDialog(
            title = stringResource(R.string.romanization_clear_cache),
            onDismiss = { clearRomanizationCacheDialog = false },
            onConfirm = {
                coroutineScope.launch(Dispatchers.IO) {
                    runCatching { database.clearRomanizedLyricsCache() }
                }
                clearRomanizationCacheDialog = false
            },
            onCancel = { clearRomanizationCacheDialog = false },
            content = {
                Text(text = stringResource(R.string.romanization_clear_cache_desc))
            },
        )
    }
    if (clearImageCacheDialog) {
        ActionPromptDialog(
            title = stringResource(R.string.clear_image_cache),
            onDismiss = { clearImageCacheDialog = false },
            onConfirm = {
                coroutineScope.launch(Dispatchers.IO) {
                    if (imageDiskCache == null) return@launch
                    val urlsToPreserve = mutableSetOf<String>()
                    val downloadedSongs =
                        try {
                            database.downloadedSongsByNameAsc().first()
                        } catch (e: Exception) {
                            emptyList()
                        }
                    downloadedSongs.forEach { song ->
                        song.song.thumbnailUrl?.let { urlsToPreserve.add(it.encodeUtf8().sha256().hex()) }
                        song.album?.thumbnailUrl?.let { urlsToPreserve.add(it.encodeUtf8().sha256().hex()) }
                    }
                    val directory = imageDiskCache.directory.toFile()
                    if (directory.exists() && directory.isDirectory) {
                        directory.listFiles()?.forEach { file ->
                            if (file.isFile && !file.name.startsWith("journal")) {
                                val isPreserved = urlsToPreserve.any { hash -> file.name.startsWith(hash) }
                                if (!isPreserved) {
                                    file.delete()
                                }
                            }
                        }
                    }
                    imageDiskCache.clear()
                }
                clearImageCacheDialog = false
            },
            onCancel = { clearImageCacheDialog = false },
            content = {
                Text(text = stringResource(R.string.clear_image_cache_dialog))
            },
        )
    }

    // Confirmation Dialog
    if (showCacheWarningDialog) {
        AlertDialog(
            onDismissRequest = { showCacheWarningDialog = false },
            title = { Text(stringResource(R.string.cache_size_warning_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.cache_size_warning_message,
                        Formatter.formatShortFileSize(context, playerCacheSize),
                        songCacheString,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onMaxSongCacheSizeChange(pendingCacheSize)
                        showCacheWarningDialog = false
                    },
                ) {
                    Text(
                        stringResource(R.string.cache_size_warning_confirm),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showCacheWarningDialog = false }) {
                    Text(stringResource(id = android.R.string.cancel))
                }
            },
        )
    }

    SettingsPage(stringResource(R.string.settings_storage), navController) {
        Material3SettingsGroup(
            title = stringResource(R.string.downloaded_songs),
            items =
                listOf(
                    switchItem(
                        icon = R.drawable.download,
                        title = stringResource(R.string.auto_download_on_like),
                        description = stringResource(R.string.auto_download_on_like_desc),
                        checked = autoDownloadOnLike,
                        onCheckedChange = { autoDownloadOnLike = it },
                    ),
                    linkItem(
                        icon = R.drawable.clear_all,
                        title = stringResource(R.string.clear_all_downloads),
                        description = Formatter.formatShortFileSize(context, downloadCacheSize),
                        onClick = { clearDownloads = true },
                    ),
                ),
        )

        Material3SettingsGroup(
            title = stringResource(R.string.song_cache),
            items =
                listOf(
                    songCacheSizeItem(
                        size = maxSongCacheSize,
                        used = playerCacheSize,
                        progress = { playerCacheProgress },
                        onChange = { size ->
                            if (size != -1 && size * MB < playerCacheSize) {
                                pendingCacheSize = size
                                showCacheWarningDialog = true
                            } else {
                                onMaxSongCacheSizeChange(size)
                            }
                        },
                    ),
                    linkItem(
                        icon = R.drawable.clear_all,
                        title = stringResource(R.string.clear_song_cache),
                        onClick = { clearCacheDialog = true },
                    ),
                ),
        )

        Material3SettingsGroup(
            title = stringResource(R.string.misc),
            items =
                listOf(
                    linkItem(
                        icon = R.drawable.insert_photo,
                        title = stringResource(R.string.clear_image_cache),
                        description = Formatter.formatShortFileSize(context, imageCacheSize),
                        onClick = { clearImageCacheDialog = true },
                    ),
                    linkItem(
                        icon = R.drawable.language_korean_latin,
                        title = stringResource(R.string.romanization_clear_cache),
                        description = stringResource(R.string.romanization_clear_cache_desc),
                        onClick = { clearRomanizationCacheDialog = true },
                    ),
                ),
        )
    }
}

private const val MB = 1024 * 1024L
private val SONG_CACHE_SIZES = listOf(0, 128, 256, 512, 1024, 2048, 4096, 8192, -1)

private fun Cache.clear() = keys.forEach { removeResource(it) }

@Composable
private fun songCacheSizeItem(
    size: Int,
    used: Long,
    progress: () -> Float,
    onChange: (Int) -> Unit,
) = Material3SettingsItem(
    icon = painterResource(R.drawable.cached),
    title = { Text(stringResource(R.string.max_song_cache_size)) },
    description = {
        val context = LocalContext.current
        // Follows the finger; the size is stored, and old songs cleared, only when it is let go.
        var dragged by remember(size) { mutableIntStateOf(SONG_CACHE_SIZES.indexOf(size).coerceAtLeast(0)) }
        val shown = SONG_CACHE_SIZES[dragged]
        Column {
            Text(
                when (shown) {
                    0 -> stringResource(R.string.off)
                    -1 -> stringResource(R.string.unlimited)
                    else -> Formatter.formatShortFileSize(context, shown * MB)
                },
            )
            Slider(
                value = dragged.toFloat(),
                onValueChange = { dragged = it.roundToInt() },
                onValueChangeFinished = {
                    onChange(shown)
                    // Back to the stored size, which moves here once the new one is accepted.
                    dragged = SONG_CACHE_SIZES.indexOf(size).coerceAtLeast(0)
                },
                steps = SONG_CACHE_SIZES.size - 2,
                valueRange = 0f..SONG_CACHE_SIZES.lastIndex.toFloat(),
            )
            if (size > 0) {
                LinearProgressIndicator(
                    progress = progress,
                    modifier = Modifier.fillMaxWidth(),
                    strokeCap = StrokeCap.Round,
                )
            }
            Text(stringResource(R.string.song_cache_used, Formatter.formatShortFileSize(context, used)))
        }
    },
)
