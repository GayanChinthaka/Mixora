/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.pokerlanka.innertube.models.AlbumItem
import com.pokerlanka.innertube.models.ArtistItem
import com.pokerlanka.innertube.models.EpisodeItem
import com.pokerlanka.innertube.models.PlaylistItem
import com.pokerlanka.innertube.models.PodcastItem
import com.pokerlanka.innertube.models.SongItem
import com.pokerlanka.innertube.models.WatchEndpoint
import com.pokerlanka.innertube.models.YTItem
import com.pokerlanka.innertube.pages.BrowseResult
import com.pokerlanka.mixora.LocalNavController
import com.pokerlanka.mixora.LocalPlayerAwareWindowInsets
import com.pokerlanka.mixora.LocalPlayerConnection
import com.pokerlanka.mixora.R
import com.pokerlanka.mixora.constants.AutoRadioQueueKey
import com.pokerlanka.mixora.constants.ListItemHeight
import com.pokerlanka.mixora.constants.ListThumbnailSize
import com.pokerlanka.mixora.constants.ThumbnailCornerRadius
import com.pokerlanka.mixora.extensions.toMediaItem
import com.pokerlanka.mixora.models.toMediaMetadata
import com.pokerlanka.mixora.playback.queues.ListQueue
import com.pokerlanka.mixora.playback.queues.YouTubeQueue
import com.pokerlanka.mixora.ui.component.GenreLoadFailed
import com.pokerlanka.mixora.ui.component.GenreSkeleton
import com.pokerlanka.mixora.ui.component.IconButton
import com.pokerlanka.mixora.ui.component.LocalMenuState
import com.pokerlanka.mixora.ui.component.NavigationTitle
import com.pokerlanka.mixora.ui.component.YouTubeGridItem
import com.pokerlanka.mixora.ui.component.YouTubeListItem
import com.pokerlanka.mixora.ui.component.auroraBackground
import com.pokerlanka.mixora.ui.menu.YouTubeAlbumMenu
import com.pokerlanka.mixora.ui.menu.YouTubeArtistMenu
import com.pokerlanka.mixora.ui.menu.YouTubePlaylistMenu
import com.pokerlanka.mixora.ui.menu.YouTubeSongMenu
import com.pokerlanka.mixora.ui.utils.SnapLayoutInfoProvider
import com.pokerlanka.mixora.ui.utils.backToMain
import com.pokerlanka.mixora.utils.rememberPreference
import com.pokerlanka.mixora.viewmodels.ChartsViewModel
import com.pokerlanka.mixora.viewmodels.RankedSong

private const val SONG_ROWS = 4
private val RankWidth = 36.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChartsScreen(
    navController: NavController,
    viewModel: ChartsViewModel = hiltViewModel(),
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val content by viewModel.content.collectAsStateWithLifecycle()
    val loadFailed by viewModel.loadFailed.collectAsStateWithLifecycle()

    fun play(title: String, songs: List<RankedSong>, startIndex: Int = 0) {
        playerConnection.playQueue(
            ListQueue(
                title = title,
                items = songs.map { it.song.toMediaItem() },
                startIndex = startIndex,
            ),
        )
    }

    Scaffold(
        modifier = Modifier.auroraBackground(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.charts)) },
                navigationIcon = {
                    IconButton(
                        onClick = navController::navigateUp,
                        onLongClick = navController::backToMain,
                    ) {
                        Icon(
                            painterResource(R.drawable.arrow_back),
                            contentDescription = null,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
        containerColor = Color.Transparent,
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.padding(top = paddingValues.calculateTopPadding()),
            contentPadding =
                LocalPlayerAwareWindowInsets.current
                    .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                    .asPaddingValues(),
        ) {
            val charts = content
            if (charts == null) {
                item(key = "charts_placeholder") {
                    if (loadFailed) {
                        GenreLoadFailed(
                            onRetry = viewModel::load,
                            message = stringResource(R.string.page_load_failed),
                        )
                    } else {
                        GenreSkeleton()
                    }
                }
                return@LazyColumn
            }

            val topChart = charts.topChart
            if (topChart != null && charts.showsTopSongs) {
                val songs = charts.topSongs
                item(key = "top_songs_title") {
                    NavigationTitle(
                        title = topChart.title,
                        onClick = { navController.navigate("online_playlist/${topChart.id}") },
                        onPlayAllClick = songs?.let { { play(topChart.title, it) } },
                    )
                }
                item(key = "top_songs") {
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val widthFactor = if (maxWidth * 0.475f >= 320.dp) 0.475f else 0.9f
                        val itemWidth = maxWidth * widthFactor
                        if (songs == null) {
                            SongRowsPlaceholder(itemWidth)
                        } else {
                            TopSongs(
                                songs = songs,
                                itemWidth = itemWidth,
                                widthFactor = widthFactor,
                                onPlay = { play(topChart.title, songs, startIndex = it) },
                            )
                        }
                    }
                }
            }

            shelves(charts.shelves)
        }
    }
}

private fun LazyListScope.shelves(shelves: List<BrowseResult.Item>) {
    shelves.forEachIndexed { index, shelf ->
        item(key = "shelf_title_$index") {
            NavigationTitle(title = shelf.title.orEmpty())
        }
        item(key = "shelf_list_$index") {
            LazyRow(
                contentPadding =
                    WindowInsets.systemBars
                        .only(WindowInsetsSides.Horizontal)
                        .asPaddingValues(),
            ) {
                items(
                    items = shelf.items.distinctBy { it.id },
                    key = { it.id },
                ) { item ->
                    ShelfItem(item)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShelfItem(item: YTItem) {
    val navController = LocalNavController.current
    val menuState = LocalMenuState.current
    val haptic = LocalHapticFeedback.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
    val autoRadioQueue by rememberPreference(AutoRadioQueueKey, defaultValue = true)
    val coroutineScope = rememberCoroutineScope()

    YouTubeGridItem(
        item = item,
        isActive = item.id == mediaMetadata?.id || item.id == mediaMetadata?.album?.id,
        isPlaying = isPlaying,
        coroutineScope = coroutineScope,
        modifier =
            Modifier.combinedClickable(
                onClick = {
                    when (item) {
                        is SongItem ->
                            if (item.id == mediaMetadata?.id) {
                                playerConnection.togglePlayPause()
                            } else {
                                playerConnection.playQueue(
                                    if (autoRadioQueue) {
                                        YouTubeQueue(
                                            item.endpoint ?: WatchEndpoint(videoId = item.id),
                                            item.toMediaMetadata(),
                                        )
                                    } else {
                                        ListQueue(title = item.title, items = listOf(item.toMediaItem()))
                                    },
                                )
                            }

                        is EpisodeItem ->
                            playerConnection.playQueue(
                                ListQueue(
                                    title = item.title,
                                    items = listOf(item.toMediaMetadata().toMediaItem()),
                                ),
                            )

                        is AlbumItem -> navController.navigate("album/${item.id}")
                        is ArtistItem -> navController.navigate("artist/${item.id}")
                        is PlaylistItem -> navController.navigate("online_playlist/${item.id}")
                        is PodcastItem -> navController.navigate("online_podcast/${item.id}")
                    }
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuState.show {
                        when (item) {
                            is SongItem -> YouTubeSongMenu(song = item, onDismiss = menuState::dismiss)
                            is EpisodeItem -> YouTubeSongMenu(song = item.asSongItem(), onDismiss = menuState::dismiss)
                            is AlbumItem -> YouTubeAlbumMenu(albumItem = item, onDismiss = menuState::dismiss)
                            is ArtistItem -> YouTubeArtistMenu(artist = item, onDismiss = menuState::dismiss)
                            is PlaylistItem ->
                                YouTubePlaylistMenu(
                                    playlist = item,
                                    coroutineScope = coroutineScope,
                                    onDismiss = menuState::dismiss,
                                )

                            is PodcastItem ->
                                YouTubePlaylistMenu(
                                    playlist = item.asPlaylistItem(),
                                    coroutineScope = coroutineScope,
                                    onDismiss = menuState::dismiss,
                                )
                        }
                    }
                },
            ),
    )
}

/** The songs in columns of four, to be read downwards and then sideways. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TopSongs(
    songs: List<RankedSong>,
    itemWidth: Dp,
    widthFactor: Float,
    onPlay: (index: Int) -> Unit,
) {
    val menuState = LocalMenuState.current
    val haptic = LocalHapticFeedback.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()

    val gridState = rememberLazyGridState()
    val snapLayoutInfoProvider =
        remember(gridState, widthFactor) {
            SnapLayoutInfoProvider(
                lazyGridState = gridState,
                positionInLayout = { layoutSize, itemSize ->
                    (layoutSize * widthFactor / 2f - itemSize / 2f)
                },
            )
        }

    LazyHorizontalGrid(
        state = gridState,
        rows = GridCells.Fixed(SONG_ROWS),
        flingBehavior = rememberSnapFlingBehavior(snapLayoutInfoProvider),
        contentPadding =
            WindowInsets.systemBars
                .only(WindowInsetsSides.Horizontal)
                .asPaddingValues(),
        modifier =
            Modifier
                .fillMaxWidth()
                .height(ListItemHeight * SONG_ROWS),
    ) {
        itemsIndexed(
            items = songs,
            key = { _, ranked -> ranked.song.id },
        ) { index, (rank, song) ->
            val showMenu = {
                menuState.show {
                    YouTubeSongMenu(
                        song = song,
                        onDismiss = menuState::dismiss,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .width(itemWidth)
                        .combinedClickable(
                            onClick = {
                                if (song.id == mediaMetadata?.id) {
                                    playerConnection.togglePlayPause()
                                } else {
                                    onPlay(index)
                                }
                            },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                showMenu()
                            },
                        ),
            ) {
                Text(
                    text = rank.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (rank <= 3) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    modifier = Modifier.width(RankWidth),
                )
                YouTubeListItem(
                    item = song,
                    isActive = song.id == mediaMetadata?.id,
                    isPlaying = isPlaying,
                    isSwipeable = false,
                    trailingContent = {
                        IconButton(onClick = showMenu, onLongClick = {}) {
                            Icon(
                                painter = painterResource(R.drawable.more_vert),
                                contentDescription = null,
                            )
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** Holds the place of the songs, so the shelves below do not move when they come. */
@Composable
private fun SongRowsPlaceholder(itemWidth: Dp) {
    val tone = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.13f)
    Column(Modifier.clearAndSetSemantics {}) {
        repeat(SONG_ROWS) { row ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier =
                    Modifier
                        .width(itemWidth)
                        .height(ListItemHeight)
                        .padding(start = RankWidth + 8.dp),
            ) {
                Box(
                    Modifier
                        .size(ListThumbnailSize)
                        .clip(RoundedCornerShape(ThumbnailCornerRadius))
                        .background(tone),
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier
                            .size(width = if (row % 2 == 0) 170.dp else 130.dp, height = 12.dp)
                            .clip(CircleShape)
                            .background(tone),
                    )
                    Box(
                        Modifier
                            .size(width = 90.dp, height = 10.dp)
                            .clip(CircleShape)
                            .background(tone),
                    )
                }
            }
        }
    }
}
