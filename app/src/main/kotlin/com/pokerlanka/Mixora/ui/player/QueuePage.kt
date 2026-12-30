/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.ui.player

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder
import coil3.compose.AsyncImage
import com.pokerlanka.mixora.LocalDatabase
import com.pokerlanka.mixora.LocalPlayerConnection
import com.pokerlanka.mixora.R
import com.pokerlanka.mixora.constants.AutoLoadMoreKey
import com.pokerlanka.mixora.constants.SimilarContent
import com.pokerlanka.mixora.constants.SliderStyle
import com.pokerlanka.mixora.constants.SliderStyleKey
import com.pokerlanka.mixora.constants.SwipeToRemoveSongKey
import com.pokerlanka.mixora.extensions.QueueRemoval
import com.pokerlanka.mixora.extensions.metadata
import com.pokerlanka.mixora.extensions.move
import com.pokerlanka.mixora.extensions.removeFromQueue
import com.pokerlanka.mixora.extensions.restoreToQueue
import com.pokerlanka.mixora.models.MediaMetadata
import com.pokerlanka.mixora.models.isRadio
import com.pokerlanka.mixora.models.isRadioId
import com.pokerlanka.mixora.playback.PlayerConnection
import com.pokerlanka.mixora.ui.component.BottomSheetState
import com.pokerlanka.mixora.ui.component.LocalBottomSheetPageState
import com.pokerlanka.mixora.ui.component.LocalMenuState
import com.pokerlanka.mixora.ui.component.PlayerSliderTrack
import com.pokerlanka.mixora.ui.component.PlayingIndicatorBox
import com.pokerlanka.mixora.ui.component.auroraBackground
import com.pokerlanka.mixora.ui.component.frostedSurface
import com.pokerlanka.mixora.ui.menu.AddToPlaylistDialog
import com.pokerlanka.mixora.ui.menu.QueueMenu
import com.pokerlanka.mixora.ui.menu.SelectionMediaMetadataMenu
import com.pokerlanka.mixora.ui.utils.LIST_THUMBNAIL_SIZE
import com.pokerlanka.mixora.ui.utils.ShowMediaInfo
import com.pokerlanka.mixora.ui.utils.resize
import com.pokerlanka.mixora.utils.joinByBullet
import com.pokerlanka.mixora.utils.makeTimeString
import com.pokerlanka.mixora.utils.rememberEnumPreference
import com.pokerlanka.mixora.utils.rememberPreference
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

private val PagePadding = 20.dp
private val RowInset = 8.dp
private val RowArtSize = 56.dp
private val RowArtShape = RoundedCornerShape(13.dp)
private val RowShape = RoundedCornerShape(20.dp)

/** Songs already played stay in the list, but step back. */
private const val PLAYED_ALPHA = 0.5f

/** Video thumbnails in these sizes are 4:3 pictures with black bars above and below. */
private val BARRED_THUMBNAIL = Regex("""ytimg\.com/.*/(?:hq|sd)?default\.jpg""")

private enum class QueueTab(
    @get:DrawableRes val icon: Int,
    val label: Int,
) {
    PLAYER(R.drawable.music_note, R.string.player),
    LYRICS(R.drawable.lyrics, R.string.lyrics),
    QUEUE(R.drawable.queue_music, R.string.queue),
}

/**
 * The open queue: the songs, with the one that plays lit up, and the controls, on the same lit
 * ground as Home. Lying down, the controls move to the side of the list.
 */
@Composable
fun QueuePage(
    state: BottomSheetState,
    playerBottomSheetState: BottomSheetState,
    onShowLyrics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val controls: @Composable () -> Unit = {
        mediaMetadata?.let { metadata ->
            QueueControls(
                mediaMetadata = metadata,
                playerConnection = playerConnection,
                onTab = { tab ->
                    when (tab) {
                        QueueTab.PLAYER -> state.collapseSoft()
                        QueueTab.LYRICS -> {
                            state.collapseSoft()
                            onShowLyrics()
                        }
                        QueueTab.QUEUE -> Unit
                    }
                },
            )
        }
    }
    val list: @Composable (Modifier) -> Unit = { listModifier ->
        Box(listModifier) {
            UpNext(
                state = state,
                playerBottomSheetState = playerBottomSheetState,
                playerConnection = playerConnection,
                snackbarHostState = snackbarHostState,
            )
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxSize()
                .auroraBackground()
                .windowInsetsPadding(WindowInsets.systemBars),
    ) {
        if (maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize()) {
                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                ) {
                    QueueTopBar(playerConnection, onClose = state::collapseSoft)
                    controls()
                }
                list(
                    Modifier
                        .weight(1.15f)
                        .fillMaxHeight(),
                )
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                QueueTopBar(playerConnection, onClose = state::collapseSoft)
                list(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
                controls()
            }
        }
    }
}

@Composable
private fun QueueTopBar(
    playerConnection: PlayerConnection,
    onClose: () -> Unit,
) {
    val queueTitle by playerConnection.queueTitle.collectAsStateWithLifecycle()

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = RowInset)
                .height(52.dp),
    ) {
        IconButton(onClick = onClose) {
            Icon(
                painter = painterResource(R.drawable.expand_more),
                contentDescription = stringResource(R.string.close),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(28.dp),
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.weight(1f),
        ) {
            queueTitle?.takeIf { it.isNotBlank() }?.let { title ->
                Text(
                    text = stringResource(R.string.playing_from),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // Keeps the title in the middle.
        Spacer(Modifier.width(48.dp))
    }
}

@Composable
private fun UpNext(
    state: BottomSheetState,
    playerBottomSheetState: BottomSheetState,
    playerConnection: PlayerConnection,
    snackbarHostState: SnackbarHostState,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val menuState = LocalMenuState.current
    val bottomSheetPageState = LocalBottomSheetPageState.current
    val database = LocalDatabase.current
    val coroutineScope = rememberCoroutineScope()

    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
    val playbackState by playerConnection.playbackState.collectAsStateWithLifecycle()
    val shuffleModeEnabled by playerConnection.shuffleModeEnabled.collectAsStateWithLifecycle()
    val queueTitle by playerConnection.queueTitle.collectAsStateWithLifecycle()
    val queueWindows by playerConnection.queueWindows.collectAsStateWithLifecycle()
    val currentWindowIndex by playerConnection.currentWindowIndex.collectAsStateWithLifecycle()
    val automix by playerConnection.service.automixItems.collectAsStateWithLifecycle()
    val swipeRemoveEnabled by rememberPreference(SwipeToRemoveSongKey, defaultValue = true)

    val currentUid = queueWindows.getOrNull(currentWindowIndex)?.uid
    // The list as the finger sees it while a song is being dragged.
    val windows = remember { mutableStateListOf<Timeline.Window>() }
    LaunchedEffect(queueWindows) {
        windows.clear()
        windows.addAll(queueWindows)
    }

    var inSelectMode by rememberSaveable { mutableStateOf(false) }
    val selection =
        rememberSaveable(
            saver =
                listSaver<MutableList<String>, String>(
                    save = { it.toList() },
                    restore = { it.toMutableStateList() },
                ),
        ) { mutableStateListOf() }
    val exitSelection = {
        inSelectMode = false
        selection.clear()
    }
    if (inSelectMode) {
        BackHandler(onBack = exitSelection)
    }

    val lazyListState = rememberLazyListState()
    var dragged by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val reorderableState =
        rememberReorderableLazyListState(lazyListState) { from, to ->
            if (windows.isEmpty()) return@rememberReorderableLazyListState
            val fromIndex = from.index.coerceIn(0, windows.lastIndex)
            val toIndex = to.index.coerceIn(0, windows.lastIndex)
            dragged = (dragged?.first ?: fromIndex) to toIndex
            windows.move(fromIndex, toIndex)
        }
    LaunchedEffect(reorderableState.isAnyItemDragging) {
        if (reorderableState.isAnyItemDragging) return@LaunchedEffect
        val (from, to) = dragged ?: return@LaunchedEffect
        dragged = null
        if (from == to || from !in queueWindows.indices || to !in queueWindows.indices) return@LaunchedEffect
        val player = playerConnection.player
        if (!player.shuffleModeEnabled) {
            player.moveMediaItem(from, to)
        } else {
            val order = queueWindows.map { it.firstPeriodIndex }.toMutableList().move(from, to)
            player.setShuffleOrder(DefaultShuffleOrder(order.toIntArray(), System.currentTimeMillis()))
        }
    }

    // Follows the song, not its index, so that moving or removing other songs leaves the list still.
    LaunchedEffect(currentUid, shuffleModeEnabled, windows.isEmpty()) {
        val index = windows.indexOfFirst { it.uid == currentUid }
        if (index >= 0 && !reorderableState.isAnyItemDragging && !inSelectMode) {
            lazyListState.scrollToItem(index)
        }
    }

    val undoLabel = stringResource(R.string.undo)
    var undoJob by remember { mutableStateOf<Job?>(null) }
    val remove: (Int, String) -> Unit = { index, message ->
        val removal: QueueRemoval = playerConnection.player.removeFromQueue(listOf(index))
        undoJob?.cancel()
        undoJob =
            coroutineScope.launch {
                val result =
                    snackbarHostState.showSnackbar(
                        message = message,
                        actionLabel = undoLabel,
                        duration = SnackbarDuration.Short,
                    )
                if (result == SnackbarResult.ActionPerformed) {
                    playerConnection.player.restoreToQueue(removal)
                }
            }
    }

    val songMenu: (MediaMetadata, (() -> Unit)?) -> Unit = { metadata, onSelect ->
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        menuState.show {
            QueueMenu(
                mediaMetadata = metadata,
                playerBottomSheetState = playerBottomSheetState,
                onShowDetailsDialog = { bottomSheetPageState.show { ShowMediaInfo(metadata.id) } },
                onDismiss = menuState::dismiss,
                onSelect = onSelect,
            )
        }
    }

    val saveable = remember(queueWindows) { queueWindows.mapNotNull { it.mediaItem.metadata }.filterNot { it.isRadio }.distinctBy { it.id } }
    var showSaveDialog by rememberSaveable { mutableStateOf(false) }
    AddToPlaylistDialog(
        isVisible = showSaveDialog,
        initialTextFieldValue = queueTitle,
        onGetSong = {
            database.withTransaction { saveable.forEach(::insert) }
            saveable.map { it.id }
        },
        onGetSongIds = { saveable.map { it.id } },
        onDismiss = { showSaveDialog = false },
    )

    Column(Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = inSelectMode,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "queueHeader",
        ) { selecting ->
            if (selecting) {
                SelectionHeader(
                    count = selection.size,
                    allSelected = selection.isNotEmpty() && windows.all { it.mediaItem.mediaId in selection },
                    onClose = exitSelection,
                    onToggleAll = { all ->
                        selection.clear()
                        if (all) selection.addAll(windows.map { it.mediaItem.mediaId }.distinct())
                    },
                    onMenu = {
                        val selected = windows.filter { it.mediaItem.mediaId in selection }
                        menuState.show {
                            SelectionMediaMetadataMenu(
                                songSelection = selected.mapNotNull { it.mediaItem.metadata },
                                onDismiss = menuState::dismiss,
                                clearAction = exitSelection,
                                currentItems = selected,
                            )
                        }
                    },
                )
            } else {
                val upNext = remember(queueWindows, currentWindowIndex) { queueWindows.drop(currentWindowIndex + 1) }
                UpNextHeader(
                    songsLeft = upNext.size,
                    secondsLeft = remember(upNext) { upNext.sumOf { (it.mediaItem.metadata?.duration ?: 0).coerceAtLeast(0) } },
                    canSave = saveable.isNotEmpty(),
                    onEndlessOff = playerConnection.service::clearAutomix,
                    onSave = { showSaveDialog = true },
                )
            }
        }

        val dismissConnection = remember(state) { state.preUpPostDownNestedScrollConnection }
        LazyColumn(
            state = lazyListState,
            contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
            modifier =
                Modifier
                    .fillMaxSize()
                    .fadingBottom(28.dp)
                    .nestedScroll(dismissConnection),
        ) {
            itemsIndexed(
                items = windows,
                key = { _, window -> window.uid.hashCode() },
            ) { index, window ->
                val metadata = window.mediaItem.metadata
                ReorderableItem(state = reorderableState, key = window.uid.hashCode()) { isDragging ->
                    if (metadata == null) return@ReorderableItem
                    val isCurrent = window.uid == currentUid
                    val mediaId = window.mediaItem.mediaId
                    val toggleSelected = {
                        if (!selection.remove(mediaId)) selection.add(mediaId)
                    }
                    val startSelecting = {
                        inSelectMode = true
                        if (mediaId !in selection) selection.add(mediaId)
                    }
                    val removedMessage = stringResource(R.string.removed_from_queue, metadata.title)
                    val removeThis = {
                        // The list on screen can be a moment behind the player.
                        playerConnection.queueWindows.value
                            .firstOrNull { it.uid == window.uid }
                            ?.let { remove(it.firstPeriodIndex, removedMessage) }
                        Unit
                    }

                    SwipeToRemove(
                        enabled = swipeRemoveEnabled && !inSelectMode && !isCurrent,
                        onRemove = removeThis,
                    ) {
                        QueueSongRow(
                            mediaMetadata = metadata,
                            isCurrent = isCurrent,
                            isPlaying = isCurrent && isPlaying,
                            isLoading = isCurrent && playbackState == Player.STATE_BUFFERING,
                            isLifted = isDragging,
                            isPlayed = index < currentWindowIndex && !inSelectMode,
                            onClick = {
                                when {
                                    inSelectMode -> toggleSelected()
                                    isCurrent -> playerConnection.togglePlayPause()
                                    else -> playerConnection.playFromQueue(window)
                                }
                            },
                            onLongClick = {
                                when {
                                    inSelectMode -> toggleSelected()
                                    // The menu is all about songs.
                                    mediaId.isRadioId -> startSelecting()
                                    else -> songMenu(metadata, startSelecting)
                                }
                            },
                        ) {
                            if (inSelectMode) {
                                Checkbox(
                                    checked = mediaId in selection,
                                    onCheckedChange = { toggleSelected() },
                                )
                            } else {
                                if (!isCurrent) {
                                    RowButton(
                                        icon = R.drawable.close,
                                        description = stringResource(R.string.remove_from_queue),
                                        onClick = removeThis,
                                    )
                                }
                                RowButton(
                                    icon = R.drawable.drag_indicator,
                                    description = stringResource(R.string.drag_to_move),
                                    modifier = Modifier.draggableHandle(),
                                    onClick = {},
                                )
                            }
                        }
                    }
                }
            }

            if (automix.isNotEmpty()) {
                item(key = "automix_title") {
                    Text(
                        text = stringResource(R.string.similar_content),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier =
                            Modifier
                                .padding(start = PagePadding, end = PagePadding, top = 24.dp, bottom = 8.dp)
                                .semantics { heading() },
                    )
                }

                itemsIndexed(
                    items = automix,
                    key = { index, item -> "automix_${index}_${item.mediaId}" },
                ) { index, item ->
                    val metadata = item.metadata ?: return@itemsIndexed
                    QueueSongRow(
                        mediaMetadata = metadata,
                        onClick = { playerConnection.service.playNextAutomix(item, index) },
                        onLongClick = { songMenu(metadata, null) },
                    ) {
                        RowButton(
                            icon = R.drawable.playlist_play,
                            description = stringResource(R.string.play_next),
                            onClick = { playerConnection.service.playNextAutomix(item, index) },
                        )
                        RowButton(
                            icon = R.drawable.playlist_add,
                            description = stringResource(R.string.add_to_queue),
                            onClick = { playerConnection.service.addToQueueAutomix(item, index) },
                        )
                    }
                }
            }
        }
    }
}

/** Lets the list run out softly above the controls. */
private fun Modifier.fadingBottom(height: Dp) =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            drawRect(
                brush =
                    Brush.verticalGradient(
                        colors = listOf(Color.Black, Color.Transparent),
                        startY = size.height - height.toPx(),
                        endY = size.height,
                    ),
                blendMode = BlendMode.DstIn,
            )
        }

/** Jumps to a song of the queue, on the phone or on the Cast device. */
private fun PlayerConnection.playFromQueue(window: Timeline.Window) {
    val castHandler = service.castConnectionHandler
    if (castHandler?.isCasting?.value == true) {
        if (!castHandler.navigateToMediaIfInQueue(window.mediaItem.mediaId)) {
            player.seekToDefaultPosition(window.firstPeriodIndex)
        }
    } else {
        player.seekToDefaultPosition(window.firstPeriodIndex)
        player.playWhenReady = true
    }
}

@Composable
private fun UpNextHeader(
    songsLeft: Int,
    secondsLeft: Int,
    canSave: Boolean,
    onEndlessOff: () -> Unit,
    onSave: () -> Unit,
) {
    var autoLoadMore by rememberPreference(AutoLoadMoreKey, defaultValue = true)
    var similarContent by rememberPreference(SimilarContent, defaultValue = true)
    val endless = autoLoadMore || similarContent

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(start = PagePadding, end = RowInset),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.up_next),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text =
                    joinByBullet(
                        pluralStringResource(R.plurals.n_song, songsLeft, songsLeft),
                        makeTimeString(secondsLeft * 1000L).takeIf { secondsLeft > 0 },
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        EndlessPill(
            isOn = endless,
            onChange = { on ->
                // Both keep the music going past the last song, so one switch turns both.
                autoLoadMore = on
                similarContent = on
                if (!on) onEndlessOff()
            },
        )
        IconButton(onClick = onSave, enabled = canSave, modifier = Modifier.size(44.dp)) {
            HeaderIcon(R.drawable.playlist_add, R.string.add_to_playlist, canSave)
        }
    }
}

@Composable
private fun HeaderIcon(
    @DrawableRes icon: Int,
    description: Int,
    enabled: Boolean,
) = Icon(
    painter = painterResource(icon),
    contentDescription = stringResource(description),
    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.35f),
)

@Composable
private fun EndlessPill(
    isOn: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val ground by animateColorAsState(
        if (isOn) scheme.primary.copy(alpha = 0.22f) else scheme.onSurface.copy(alpha = 0.06f),
        label = "endlessGround",
    )
    val content by animateColorAsState(if (isOn) scheme.onSurface else scheme.onSurfaceVariant, label = "endlessContent")

    Row(
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .height(38.dp)
                .clip(CircleShape)
                .background(ground)
                .toggleable(value = isOn, role = Role.Switch, onValueChange = onChange)
                .padding(horizontal = 13.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.all_inclusive),
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = stringResource(if (isOn) R.string.endless_on else R.string.endless_off),
            style = MaterialTheme.typography.labelLarge,
            color = content,
            maxLines = 1,
        )
    }
}

@Composable
private fun SelectionHeader(
    count: Int,
    allSelected: Boolean,
    onClose: () -> Unit,
    onToggleAll: (Boolean) -> Unit,
    onMenu: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(horizontal = RowInset),
    ) {
        IconButton(onClick = onClose) {
            HeaderIcon(R.drawable.close, R.string.close, true)
        }
        Text(
            text = pluralStringResource(R.plurals.n_selected, count, count),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Checkbox(checked = allSelected, onCheckedChange = onToggleAll)
        IconButton(onClick = onMenu, enabled = count > 0) {
            HeaderIcon(R.drawable.more_vert, R.string.more_options, count > 0)
        }
    }
}

/** Pulls a row to the right to take it out. The red ground shows only where the row has left. */
@Composable
private fun SwipeToRemove(
    enabled: Boolean,
    onRemove: () -> Unit,
    content: @Composable () -> Unit,
) {
    val dismissState = rememberSwipeToDismissBoxState(positionalThreshold = { it * 0.4f })
    val currentOnRemove by rememberUpdatedState(onRemove)
    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue == SwipeToDismissBoxValue.StartToEnd) currentOnRemove()
    }

    SwipeToDismissBox(
        state = dismissState,
        gesturesEnabled = enabled,
        enableDismissFromEndToStart = false,
        backgroundContent = {
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .drawWithContent {
                            val swiped = runCatching { dismissState.requireOffset() }.getOrDefault(0f)
                            if (swiped > 0f) clipRect(right = swiped) { this@drawWithContent.drawContent() }
                        }.padding(horizontal = RowInset)
                        .clip(RowShape)
                        .background(MaterialTheme.colorScheme.errorContainer),
            ) {
                Icon(
                    painter = painterResource(R.drawable.delete),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            }
        },
        content = { content() },
    )
}

@Composable
private fun QueueSongRow(
    mediaMetadata: MediaMetadata,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    isLoading: Boolean = false,
    isLifted: Boolean = false,
    isPlayed: Boolean = false,
    trailing: @Composable RowScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val ground by animateColorAsState(
        when {
            isLifted -> scheme.surfaceContainerHighest
            isCurrent -> scheme.onSurface.copy(alpha = 0.12f)
            else -> Color.Transparent
        },
        label = "rowGround",
    )
    val scale by animateFloatAsState(if (isLifted) 0.98f else 1f, label = "rowScale")
    val divider = scheme.onSurface.copy(alpha = 0.10f)
    val showDivider = !isCurrent && !isLifted

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = RowInset)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }.clip(RowShape)
                .background(ground)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .drawBehind {
                    if (showDivider) {
                        val start = (PagePadding - RowInset + RowArtSize + 13.dp).toPx()
                        drawLine(
                            color = divider,
                            start = Offset(start, size.height),
                            end = Offset(size.width - 12.dp.toPx(), size.height),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                }.alpha(if (isPlayed) PLAYED_ALPHA else 1f)
                .padding(start = PagePadding - RowInset, top = 7.dp, bottom = 7.dp, end = 4.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            SongArt(mediaMetadata.thumbnailUrl, Modifier.size(RowArtSize))
            PlayingIndicatorBox(
                isActive = isCurrent,
                playWhenReady = isPlaying,
                isLoading = isLoading,
                modifier =
                    Modifier
                        .size(RowArtSize)
                        .clip(RowArtShape)
                        .background(Color.Black.copy(alpha = 0.5f)),
            )
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = mediaMetadata.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text =
                    joinByBullet(
                        mediaMetadata.artists.joinToString { it.name },
                        makeTimeString(mediaMetadata.duration * 1000L)
                            .takeIf { mediaMetadata.duration > 0 && !mediaMetadata.isRadio },
                    ),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        trailing()
    }
}

@Composable
private fun SongArt(
    url: String?,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .clip(RowArtShape)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
    ) {
        Icon(
            painter = painterResource(R.drawable.music_note),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(22.dp),
        )
        AsyncImage(
            model = url?.resize(LIST_THUMBNAIL_SIZE, LIST_THUMBNAIL_SIZE),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        val zoom = if (url != null && BARRED_THUMBNAIL.containsMatchIn(url)) 4f / 3f else 1f
                        scaleX = zoom
                        scaleY = zoom
                    },
        )
    }
}

@Composable
private fun RowButton(
    @DrawableRes icon: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(onClick = onClick, modifier = modifier.size(40.dp)) {
        Icon(
            painter = painterResource(icon),
            contentDescription = description,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun QueueControls(
    mediaMetadata: MediaMetadata,
    playerConnection: PlayerConnection,
    onTab: (QueueTab) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
    val playbackState by playerConnection.playbackState.collectAsStateWithLifecycle()
    val repeatMode by playerConnection.repeatMode.collectAsStateWithLifecycle()
    val shuffleModeEnabled by playerConnection.shuffleModeEnabled.collectAsStateWithLifecycle()
    val canSkipPrevious by playerConnection.canSkipPrevious.collectAsStateWithLifecycle()
    val canSkipNext by playerConnection.canSkipNext.collectAsStateWithLifecycle()

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = PagePadding)
                .padding(top = 4.dp, bottom = 10.dp),
    ) {
        if (!mediaMetadata.isRadio) {
            QueueSeekBar(mediaMetadata, playerConnection)
        }

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            ControlButton(
                icon = R.drawable.shuffle,
                description = stringResource(R.string.shuffle),
                iconSize = 22.dp,
                tint = if (shuffleModeEnabled) scheme.primary else scheme.onSurfaceVariant,
                onClick = playerConnection::toggleShuffleMode,
            )
            ControlButton(
                icon = R.drawable.skip_previous,
                description = stringResource(R.string.previous),
                iconSize = 34.dp,
                enabled = canSkipPrevious,
                onClick = playerConnection::seekToPrevious,
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(scheme.onSurface)
                        .clickable(role = Role.Button) {
                            if (playbackState == Player.STATE_ENDED && !playerConnection.isCastingNow()) {
                                playerConnection.player.seekTo(0, 0)
                                playerConnection.player.playWhenReady = true
                            } else {
                                playerConnection.togglePlayPause()
                            }
                        },
            ) {
                if (playbackState == Player.STATE_BUFFERING) {
                    CircularProgressIndicator(
                        color = scheme.surface,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(28.dp),
                    )
                } else {
                    val showPause = isPlaying && playbackState != Player.STATE_ENDED
                    Icon(
                        painter = painterResource(if (showPause) R.drawable.pause else R.drawable.play),
                        contentDescription = stringResource(if (showPause) R.string.pause else R.string.play),
                        tint = scheme.surface,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }
            ControlButton(
                icon = R.drawable.skip_next,
                description = stringResource(R.string.next),
                iconSize = 34.dp,
                enabled = canSkipNext,
                onClick = playerConnection::seekToNext,
            )
            ControlButton(
                icon = if (repeatMode == Player.REPEAT_MODE_ONE) R.drawable.repeat_one else R.drawable.repeat,
                description =
                    stringResource(
                        when (repeatMode) {
                            Player.REPEAT_MODE_ONE -> R.string.repeat_mode_one
                            Player.REPEAT_MODE_ALL -> R.string.repeat_mode_all
                            else -> R.string.repeat_mode_off
                        },
                    ),
                iconSize = 22.dp,
                tint = if (repeatMode == Player.REPEAT_MODE_OFF) scheme.onSurfaceVariant else scheme.primary,
                onClick = playerConnection::toggleRepeatMode,
            )
        }

        Spacer(Modifier.height(12.dp))

        QueueTabs(
            tabs = if (mediaMetadata.isRadio) QueueTab.entries - QueueTab.LYRICS else QueueTab.entries,
            onTab = onTab,
        )
    }
}

private fun PlayerConnection.isCastingNow() = service.castConnectionHandler?.isCasting?.value == true

@Composable
private fun ControlButton(
    @DrawableRes icon: Int,
    description: String,
    iconSize: Dp,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(50.dp)) {
        Icon(
            painter = painterResource(icon),
            contentDescription = description,
            tint = if (enabled) tint else tint.copy(alpha = 0.35f),
            modifier = Modifier.size(iconSize),
        )
    }
}

/** Reads the position by itself, so that only the bar is drawn again while a song plays. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QueueSeekBar(
    mediaMetadata: MediaMetadata,
    playerConnection: PlayerConnection,
) {
    val sliderStyle by rememberEnumPreference(SliderStyleKey, SliderStyle.SLIM)
    val lifecycleOwner = LocalLifecycleOwner.current
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember(mediaMetadata.id) {
        mutableLongStateOf(mediaMetadata.duration.coerceAtLeast(0) * 1000L)
    }
    var dragPosition by remember(mediaMetadata.id) { mutableStateOf<Long?>(null) }
    // A Cast device reports the old position for a moment after a seek.
    var holdUntil by remember { mutableLongStateOf(0L) }

    LaunchedEffect(mediaMetadata.id, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                val castHandler = playerConnection.service.castConnectionHandler
                if (castHandler?.isCasting?.value == true) {
                    if (System.currentTimeMillis() >= holdUntil) position = castHandler.castPosition.value
                    castHandler.castDuration.value.takeIf { it > 0 }?.let { duration = it }
                } else {
                    position = playerConnection.player.currentPosition
                    playerConnection.player.duration.takeIf { it > 0 }?.let { duration = it }
                }
                delay(500)
            }
        }
    }

    val scheme = MaterialTheme.colorScheme
    val shown = (dragPosition ?: position).coerceIn(0L, duration.coerceAtLeast(0L))
    Column {
        Slider(
            value = shown.toFloat(),
            valueRange = 0f..duration.coerceAtLeast(1L).toFloat(),
            onValueChange = { dragPosition = it.toLong() },
            onValueChangeFinished = {
                dragPosition?.let {
                    position = it
                    holdUntil = System.currentTimeMillis() + 1500
                    playerConnection.seekTo(it)
                }
                dragPosition = null
            },
            thumb = { Spacer(Modifier.size(0.dp)) },
            track = { sliderState ->
                PlayerSliderTrack(
                    sliderState = sliderState,
                    colors =
                        SliderDefaults.colors(
                            activeTrackColor = scheme.onSurface,
                            inactiveTrackColor = scheme.onSurface.copy(alpha = 0.20f),
                            thumbColor = scheme.onSurface,
                        ),
                    style = sliderStyle,
                )
            },
            modifier = Modifier.height(28.dp),
        )
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = makeTimeString(shown),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
            )
            Text(
                text = if (duration > 0) makeTimeString(duration) else "",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun QueueTabs(
    tabs: List<QueueTab>,
    onTab: (QueueTab) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(50.dp)
                .frostedSurface(CircleShape)
                .padding(4.dp),
    ) {
        tabs.forEach { tab ->
            val selected = tab == QueueTab.QUEUE
            val content = if (selected) scheme.onPrimary else scheme.onSurfaceVariant
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(if (selected) scheme.primary else Color.Transparent)
                        .selectable(selected = selected, role = Role.Tab) { onTab(tab) },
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
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
