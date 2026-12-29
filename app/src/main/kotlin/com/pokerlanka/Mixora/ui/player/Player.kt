/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.ui.player

import androidx.activity.compose.BackHandler
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pokerlanka.innertube.models.MediaInfo
import com.pokerlanka.mixora.models.isRadio
import com.pokerlanka.mixora.models.isRadioId
import com.pokerlanka.mixora.models.toRadioStation
import com.pokerlanka.mixora.ui.utils.MediaDateCache
import com.pokerlanka.mixora.ui.utils.formatMediaDate
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Player.STATE_ENDED
import androidx.navigation.NavController
import androidx.palette.graphics.Palette
import com.pokerlanka.mixora.LocalNavController
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.pokerlanka.mixora.LocalDatabase
import com.pokerlanka.mixora.LocalDownloadUtil
import com.pokerlanka.mixora.LocalPlayerConnection
import com.pokerlanka.mixora.R
import com.pokerlanka.mixora.constants.DarkModeKey
import com.pokerlanka.mixora.constants.DisableBlurKey
import com.pokerlanka.mixora.constants.KeepScreenOn
import com.pokerlanka.mixora.constants.LyricsBackgroundStyle
import com.pokerlanka.mixora.constants.LyricsBackgroundStyleKey
import com.pokerlanka.mixora.constants.PlayerBackgroundStyle
import com.pokerlanka.mixora.constants.PlayerButtonsStyle
import com.pokerlanka.mixora.constants.PlayerHorizontalPadding
import com.pokerlanka.mixora.constants.QueuePeekHeight
import com.pokerlanka.mixora.constants.SleepTimerDefaultKey
import com.pokerlanka.mixora.constants.SleepTimerFadeOutKey
import com.pokerlanka.mixora.constants.SleepTimerStopAfterCurrentSongKey
import com.pokerlanka.mixora.constants.SliderStyle
import com.pokerlanka.mixora.constants.SliderStyleKey
import com.pokerlanka.mixora.constants.ThumbnailCornerRadius
import com.pokerlanka.mixora.db.entities.LyricsEntity
import com.pokerlanka.mixora.extensions.metadata
import com.pokerlanka.mixora.extensions.togglePlayPause
import com.pokerlanka.mixora.extensions.toggleRepeatMode
import com.pokerlanka.mixora.models.MediaMetadata
import com.pokerlanka.mixora.ui.component.ActionPromptDialog
import com.pokerlanka.mixora.ui.component.BottomSheet
import com.pokerlanka.mixora.ui.component.ActionPromptDialog
import com.pokerlanka.mixora.ui.component.BottomSheetState
import com.pokerlanka.mixora.ui.component.LocalBottomSheetPageState
import com.pokerlanka.mixora.ui.component.LocalMenuState
import com.pokerlanka.mixora.ui.component.Lyrics
import com.pokerlanka.mixora.ui.component.PlayerSliderTrack
import com.pokerlanka.mixora.ui.component.rememberBottomSheetState
import com.pokerlanka.mixora.ui.menu.PlayerMenu
import com.pokerlanka.mixora.ui.screens.settings.DarkMode
import com.pokerlanka.mixora.ui.theme.PlayerColorExtractor
import com.pokerlanka.mixora.ui.theme.PlayerSliderColors
import com.pokerlanka.mixora.ui.utils.ShowMediaInfo
import com.pokerlanka.mixora.ui.utils.ShowOffsetDialog
import com.pokerlanka.mixora.utils.makeTimeString
import com.pokerlanka.mixora.utils.rememberEnumPreference
import com.pokerlanka.mixora.utils.rememberKeptStations
import com.pokerlanka.mixora.utils.rememberPreference
import com.pokerlanka.mixora.utils.safeDataStoreEdit
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import kotlin.math.max
import kotlin.math.roundToInt
import com.pokerlanka.mixora.ui.component.Icon as MIcon
import com.pokerlanka.mixora.utils.toggleKeptStation


/**
 * Container/content colours for the player's round action buttons.
 *
 * [onDarkBackground] forces the light-on-dark pairing that the blur, gradient and lyrics-thumbnail
 * backdrops all need, regardless of the app theme.
 */
@Composable
private fun playerButtonColors(
    playerButtonsStyle: PlayerButtonsStyle,
    onDarkBackground: Boolean,
    useDarkTheme: Boolean,
): Pair<Color, Color> =
    when (playerButtonsStyle) {
        PlayerButtonsStyle.DEFAULT ->
            if (onDarkBackground || useDarkTheme) {
                Pair(Color.White, Color.Black)
            } else {
                Pair(Color.Black, Color.White)
            }

        PlayerButtonsStyle.PRIMARY ->
            Pair(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)

        PlayerButtonsStyle.TERTIARY ->
            Pair(MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.onTertiary)
    }

/**
 * Neutral backdrop used before palette extraction finishes, or when the track has no artwork.
 */
private val LyricsThumbnailFallbackGradient =
    listOf(
        Color(0xFF202020),
        Color(0xFF141414),
        Color(0xFF050505),
    )

/**
 * Backdrop for the inline lyrics pane in [LyricsBackgroundStyle.THUMBNAIL] (art shown sharp) and
 * [LyricsBackgroundStyle.BLUR] (art blurred): the album art
 * behind a palette-derived vertical gradient, then darkened so white lyrics stay legible over any
 * artwork.
 */
@Composable
private fun LyricsThumbnailBackground(
    thumbnailUrl: String?,
    gradientColors: List<Color>,
    blur: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = if (gradientColors.isNotEmpty()) gradientColors else LyricsThumbnailFallbackGradient
    val backgroundBrush =
        remember(colors, blur) {
            Brush.verticalGradient(
                listOf(
                    // Light enough that the artwork shows through; the black layer and bottom scrim
                    // below keep the white lyrics readable.
                    colors.getOrElse(0) { LyricsThumbnailFallbackGradient[0] }.copy(alpha = if (blur) 0.55f else 0.35f),
                    colors.getOrElse(1) { LyricsThumbnailFallbackGradient[1] }.copy(alpha = if (blur) 0.35f else 0.15f),
                    colors.getOrElse(2) { LyricsThumbnailFallbackGradient[2] }.copy(alpha = if (blur) 0.75f else 0.70f),
                ),
            )
        }
    val bottomScrim =
        remember {
            Brush.verticalGradient(
                listOf(
                    Color.Transparent,
                    Color.Black.copy(alpha = 0.28f),
                ),
            )
        }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(LyricsThumbnailFallbackGradient.last()),
    ) {
        AnimatedContent(
            targetState = thumbnailUrl,
            transitionSpec = { fadeIn(tween(700)) togetherWith fadeOut(tween(700)) },
            label = "lyricsThumbnailBackground",
        ) { url ->
            if (url != null) {
                AsyncImage(
                    model = url,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            // Thumbnail shows the art sharp and dimmed; Blur blurs it instead. The dark
                            // layers above keep the white lyrics readable either way.
                            .let { if (blur) it.blur(46.dp) else it.alpha(0.85f) },
                )
            }
        }
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(backgroundBrush),
        )
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    // The sharp art keeps its full detail, so Thumbnail needs a much heavier dim than
                    // Blur for the white lyrics to stand out against it.
                    .background(Color.Black.copy(alpha = if (blur) 0.18f else 0.62f)),
        )
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(bottomScrim),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BottomSheetPlayer(
    state: BottomSheetState,
    navController: NavController,
    modifier: Modifier = Modifier,
    pureBlack: Boolean,
) {
    val context = LocalContext.current
    val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val menuState = LocalMenuState.current
    val sleepTimerDefaultSetTemplate = stringResource(R.string.sleep_timer_default_set)
    val coroutineScope = rememberCoroutineScope()
    val copiedTitleStr = stringResource(R.string.copied_title)
    val copiedArtistStr = stringResource(R.string.copied_artist)
    val bottomSheetPageState = LocalBottomSheetPageState.current
    val playerConnection = LocalPlayerConnection.current ?: return

    val playerBackground = PlayerBackgroundStyle.DEFAULT
    val playerButtonsStyle = PlayerButtonsStyle.DEFAULT
    val hidePlayerThumbnail = false
    val cropAlbumArt = false
    val useNewPlayerDesign = true

    var showInlineLyrics by rememberSaveable {
        mutableStateOf(false)
    }

    val lyricsBackgroundStyle by rememberEnumPreference(LyricsBackgroundStyleKey, LyricsBackgroundStyle.THEME)

    // Apple-Music styled lyrics backdrop: only while the lyrics pane is actually on screen.
    val isLyricsThumbnailBg = showInlineLyrics && lyricsBackgroundStyle != LyricsBackgroundStyle.THEME

    var isFullScreen by rememberSaveable {
        mutableStateOf(false)
    }

    val isSystemInDarkTheme = isSystemInDarkTheme()
    val darkTheme by rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.AUTO)
    val useDarkTheme =
        remember(darkTheme, isSystemInDarkTheme) {
            if (darkTheme == DarkMode.AUTO) isSystemInDarkTheme else darkTheme == DarkMode.ON
        }

    val shouldUseDarkButtonColors =
        remember(playerBackground, useDarkTheme, isLyricsThumbnailBg) {
            when {
                isLyricsThumbnailBg -> true
                playerBackground == PlayerBackgroundStyle.BLUR || playerBackground == PlayerBackgroundStyle.GRADIENT -> true
                else -> useDarkTheme
            }
        }

    val isPlaying by playerConnection.isPlaying.collectAsState()
    val isKeepScreenOn by rememberPreference(KeepScreenOn, false)
    val (disableBlur) = rememberPreference(DisableBlurKey, false)
    // The lyrics pane always keeps the screen awake, playing or paused, so the user can read along
    // without touching the phone. The setting only covers the plain expanded player.
    val keepScreenOn = (isPlaying && isKeepScreenOn) || showInlineLyrics

    DisposableEffect(
        playerBackground,
        state.isExpanded,
        useDarkTheme,
        keepScreenOn,
        isFullScreen,
        isLyricsThumbnailBg,
    ) {
        val window = (context as? android.app.Activity)?.window
        if (window != null && state.isExpanded) {
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)

            when {
                isLyricsThumbnailBg -> {
                    insetsController.isAppearanceLightStatusBars = false
                }

                playerBackground == PlayerBackgroundStyle.BLUR || playerBackground == PlayerBackgroundStyle.GRADIENT -> {
                    insetsController.isAppearanceLightStatusBars = false
                }

                else -> {
                    insetsController.isAppearanceLightStatusBars = !useDarkTheme
                }
            }

            if (isFullScreen) {
                insetsController.hide(WindowInsetsCompat.Type.statusBars())
                insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                insetsController.show(WindowInsetsCompat.Type.statusBars())
            }

            if (keepScreenOn && state.isExpanded) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }

        onDispose {
            if (window != null) {
                val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                insetsController.isAppearanceLightStatusBars = !useDarkTheme
                insetsController.show(WindowInsetsCompat.Type.statusBars())
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    BackHandler(enabled = state.isExpanded) {
        if (isFullScreen) {
            isFullScreen = false
        } else if (showInlineLyrics) {
            showInlineLyrics = false
        } else {
            state.collapseSoft()
        }
    }

    val themeOnBackgroundColor =
        when (playerBackground) {
            PlayerBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.secondary
            PlayerBackgroundStyle.GRADIENT,
            PlayerBackgroundStyle.BLUR -> MaterialTheme.colorScheme.onSurface
        }
    val onBackgroundColor = if (isLyricsThumbnailBg) Color.White else themeOnBackgroundColor
    val useBlackBackground =
        remember(isSystemInDarkTheme, darkTheme, pureBlack) {
            val useDarkTheme =
                if (darkTheme == DarkMode.AUTO) isSystemInDarkTheme else darkTheme == DarkMode.ON
            useDarkTheme && pureBlack
        }

    val playbackState by playerConnection.playbackState.collectAsState()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
    val currentSong by playerConnection.currentSong.collectAsStateWithLifecycle(initialValue = null)
    val keptStations by rememberKeptStations()
    val automix by playerConnection.service.automixItems.collectAsStateWithLifecycle()
    val repeatMode by playerConnection.repeatMode.collectAsStateWithLifecycle()
    val canSkipPrevious by playerConnection.canSkipPrevious.collectAsStateWithLifecycle()
    val canSkipNext by playerConnection.canSkipNext.collectAsStateWithLifecycle()
    val isMuted by playerConnection.isMuted.collectAsStateWithLifecycle()

    val sliderStyle by rememberEnumPreference(SliderStyleKey, SliderStyle.SLIM)

    // Cast state - safely access castConnectionHandler to prevent crashes during service lifecycle changes
    val castHandler =
        remember(playerConnection) {
            try {
                playerConnection.service.castConnectionHandler
            } catch (e: Exception) {
                null
            }
        }
    val isCasting by castHandler?.isCasting?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }
    val castPosition by castHandler?.castPosition?.collectAsStateWithLifecycle() ?: remember { mutableLongStateOf(0L) }
    val castDuration by castHandler?.castDuration?.collectAsStateWithLifecycle() ?: remember { mutableLongStateOf(0L) }
    val castIsPlaying by castHandler?.castIsPlaying?.collectAsState() ?: remember { mutableStateOf(false) }

    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(state.isExpanded) {
        if (state.isExpanded) {
            delay(100)
            try {
                focusRequester.requestFocus()
            } catch (e: Exception) {
                // Ignore if focus request fails
            }
        }
    }

    var lastMediaId by rememberSaveable {
        mutableStateOf(mediaMetadata?.id)
    }

    LaunchedEffect(mediaMetadata?.id) {
        val currentId = mediaMetadata?.id
        if (currentId != null && lastMediaId != null && currentId != lastMediaId || currentId?.isRadioId == true) {
            showInlineLyrics = false
            isFullScreen = false
        }
        lastMediaId = currentId
    }

    LaunchedEffect(state.isCollapsed, state.isDismissed) {
        if (state.isCollapsed || state.isDismissed) {
            showInlineLyrics = false
            isFullScreen = false
        }
    }

    // Use Cast state when casting, otherwise local player
    val effectiveIsPlaying = if (isCasting) castIsPlaying else isPlaying

    // Use State objects for position/duration to pass to MiniPlayer without causing recomposition
    // These states persist across playback state changes to ensure continuous progress updates.
    // Seed from the player's current values so re-entering composition on resume shows the real
    // time immediately instead of flashing 0:00 until the first poll fires. runCatching guards the
    // player-not-ready race; the poll loop corrects duration if it isn't known yet.
    val positionState = remember { mutableLongStateOf(runCatching { playerConnection.player.currentPosition }.getOrDefault(0L)) }
    val durationState = remember {
        mutableLongStateOf(
            (mediaMetadata?.duration?.takeIf { it > 0 }?.toLong()?.times(1000L))
                ?: runCatching { playerConnection.player.duration }.getOrDefault(0L).coerceAtLeast(0L),
        )
    }

    // Convenience accessors for local use
    var position by positionState
    var duration by durationState

    val effectivePosition by remember {
        derivedStateOf {
            if (isCasting) {
                castPosition
            } else {
                position
            }
        }
    }

    var sliderPosition by remember {
        mutableStateOf<Long?>(null)
    }
    // Track when we last manually set position to avoid Cast overwriting it
    var lastManualSeekTime by remember { mutableLongStateOf(0L) }

    var gradientColors by remember {
        mutableStateOf<List<Color>>(emptyList())
    }
    val gradientColorsCache = remember { mutableMapOf<String, List<Color>>() }

    LaunchedEffect(canSkipNext, automix.isNotEmpty()) {
        if (!canSkipNext && automix.isNotEmpty()) {
            playerConnection.service.addToQueueAutomix(automix[0], 0)
        }
    }

    val defaultGradientColors = listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surfaceVariant)
    val fallbackColor = MaterialTheme.colorScheme.surface.toArgb()

    LaunchedEffect(mediaMetadata?.id, playerBackground, isLyricsThumbnailBg) {
        if (playerBackground == PlayerBackgroundStyle.GRADIENT || isLyricsThumbnailBg) {
            val currentMetadata = mediaMetadata
            if (currentMetadata != null && currentMetadata.thumbnailUrl != null) {
                val cachedColors = gradientColorsCache[currentMetadata.id]
                if (cachedColors != null) {
                    gradientColors = cachedColors
                    return@LaunchedEffect
                }
                withContext(Dispatchers.IO) {
                    val request =
                        ImageRequest
                            .Builder(context)
                            .data(currentMetadata.thumbnailUrl)
                            .size(100, 100)
                            .allowHardware(false)
                            .memoryCacheKey("gradient_${currentMetadata.id}")
                            .build()

                    val result = runCatching { context.imageLoader.execute(request) }.getOrNull()
                    if (result != null) {
                        val bitmap = result.image?.toBitmap()
                        if (bitmap != null) {
                            val palette =
                                withContext(Dispatchers.Default) {
                                    Palette
                                        .from(bitmap)
                                        .maximumColorCount(8)
                                        .resizeBitmapArea(100 * 100)
                                        .generate()
                                }
                            val extractedColors =
                                PlayerColorExtractor.extractGradientColors(
                                    palette = palette,
                                    fallbackColor = fallbackColor,
                                )
                            gradientColorsCache[currentMetadata.id] = extractedColors
                            withContext(Dispatchers.Main) { gradientColors = extractedColors }
                        }
                    }
                }
            }
        } else {
            gradientColors = emptyList()
        }
    }

    val themeTextBackgroundColor =
        when (playerBackground) {
            PlayerBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.onBackground
            PlayerBackgroundStyle.BLUR -> Color.White
            PlayerBackgroundStyle.GRADIENT -> Color.White
        }

    val TextBackgroundColor by animateColorAsState(
        targetValue = if (isLyricsThumbnailBg) Color.White else themeTextBackgroundColor,
        label = "TextBackgroundColor",
    )

    val icBackgroundColor by animateColorAsState(
        targetValue =
            if (isLyricsThumbnailBg) {
                Color.Black
            } else {
                when (playerBackground) {
                    PlayerBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.surface
                    PlayerBackgroundStyle.BLUR -> Color.Black
                    PlayerBackgroundStyle.GRADIENT -> Color.Black
                }
            },
        label = "icBackgroundColor",
    )

    val playerBackgroundIsDark =
        playerBackground == PlayerBackgroundStyle.BLUR || playerBackground == PlayerBackgroundStyle.GRADIENT

    // Kept separate from the pair below: the queue sheet draws on its own themed surface and must not
    // inherit the forced-light foreground the lyrics backdrop needs.
    val themeButtonColors = playerButtonColors(playerButtonsStyle, playerBackgroundIsDark, useDarkTheme)
    val (themeTextButtonColor, themeIconButtonColor) = themeButtonColors

    val (textButtonColor, iconButtonColor) =
        if (isLyricsThumbnailBg) {
            playerButtonColors(playerButtonsStyle, onDarkBackground = true, useDarkTheme = useDarkTheme)
        } else {
            themeButtonColors
        }

    // Separate colors for Previous/Next buttons in PRIMARY/TERTIARY modes
    val (sideButtonContainerColor, sideButtonContentColor) =
        when {
            isLyricsThumbnailBg || playerBackgroundIsDark -> {
                when (playerButtonsStyle) {
                    PlayerButtonsStyle.DEFAULT -> {
                        Pair(
                            Color.White.copy(alpha = 0.2f),
                            Color.White,
                        )
                    }

                    PlayerButtonsStyle.PRIMARY -> {
                        Pair(
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }

                    PlayerButtonsStyle.TERTIARY -> {
                        Pair(
                            MaterialTheme.colorScheme.tertiaryContainer,
                            MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
            }

            else -> {
                when (playerButtonsStyle) {
                    PlayerButtonsStyle.DEFAULT -> {
                        Pair(
                            MaterialTheme.colorScheme.surfaceContainerHighest,
                            MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    PlayerButtonsStyle.PRIMARY -> {
                        Pair(
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }

                    PlayerButtonsStyle.TERTIARY -> {
                        Pair(
                            MaterialTheme.colorScheme.tertiaryContainer,
                            MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
            }
        }

    val download by LocalDownloadUtil.current
        .getDownload(mediaMetadata?.id ?: "")
        .collectAsStateWithLifecycle(initialValue = null)

    val sleepTimerEnabled =
        remember(
            playerConnection.service.sleepTimer?.triggerTime,
            playerConnection.service.sleepTimer?.pauseWhenSongEnd,
        ) {
            playerConnection.service.sleepTimer?.isActive ?: false
        }

    var sleepTimerTimeLeft by remember {
        mutableLongStateOf(0L)
    }

    LaunchedEffect(sleepTimerEnabled) {
        if (sleepTimerEnabled) {
            while (isActive) {
                sleepTimerTimeLeft =
                    if (playerConnection.service.sleepTimer?.pauseWhenSongEnd == true) {
                        playerConnection.player.duration - playerConnection.player.currentPosition
                    } else {
                        (playerConnection.service.sleepTimer?.triggerTime ?: 0L) - System.currentTimeMillis()
                    }
                delay(1000L)
            }
        }
    }

    val scope = rememberCoroutineScope()
    var showSleepTimerDialog by remember {
        mutableStateOf(false)
    }

    val sleepTimerDefault by rememberPreference(SleepTimerDefaultKey, 30f)
    var sleepTimerValue by remember { mutableFloatStateOf(sleepTimerDefault) }
    val isAtDefault by remember {
        derivedStateOf { sleepTimerValue.roundToInt() == sleepTimerDefault.roundToInt() }
    }
    LaunchedEffect(sleepTimerDefault) { sleepTimerValue = sleepTimerDefault }
    val sleepTimerStopAfterCurrentSong by rememberPreference(SleepTimerStopAfterCurrentSongKey, false)
    val sleepTimerFadeOut by rememberPreference(SleepTimerFadeOutKey, false)


    if (showSleepTimerDialog) {
        ActionPromptDialog(
            title = stringResource(R.string.sleep_timer),
            onDismiss = { showSleepTimerDialog = false },
            onConfirm = {
                showSleepTimerDialog = false
                playerConnection.service.sleepTimer?.start(
                    minute = sleepTimerValue.roundToInt(),
                    stopAfterCurrentSong = sleepTimerStopAfterCurrentSong,
                    fadeOut = sleepTimerFadeOut,
                )
            },
            onCancel = { showSleepTimerDialog = false },
            onReset = { sleepTimerValue = sleepTimerDefault },
            content = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text =
                            pluralStringResource(
                                R.plurals.minute,
                                sleepTimerValue.roundToInt(),
                                sleepTimerValue.roundToInt(),
                            ),
                        style = MaterialTheme.typography.bodyLarge,
                    )

                    Spacer(Modifier.height(16.dp))

                    Slider(
                        value = sleepTimerValue,
                        onValueChange = { sleepTimerValue = it },
                        valueRange = 5f..120f,
                        steps = (120 - 5) / 5 - 1,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Spacer(Modifier.height(8.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isAtDefault) {
                            Button(
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    scope.launch {
                                        context.safeDataStoreEdit { settings ->
                                            settings[SleepTimerDefaultKey] = sleepTimerValue
                                        }
                                    }
                                    Toast.makeText(
                                        context,
                                        String.format(sleepTimerDefaultSetTemplate, sleepTimerValue.roundToInt()),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                },
                                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            ) {
                                Text(
                                    text = stringResource(R.string.set_as_default),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            FilledTonalButton(
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    scope.launch {
                                        context.safeDataStoreEdit { settings ->
                                            settings[SleepTimerDefaultKey] = sleepTimerValue
                                        }
                                    }
                                    Toast.makeText(
                                        context,
                                        String.format(sleepTimerDefaultSetTemplate, sleepTimerValue.roundToInt()),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                },
                            ) {
                                Text(
                                    text = stringResource(R.string.set_as_default),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            onClick = {
                                showSleepTimerDialog = false
                                playerConnection.service.sleepTimer?.start(minute = -1)
                            },
                        ) {
                            Text(
                                text = stringResource(R.string.end_of_song),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            },
        )
    }

    var showChoosePlaylistDialog by rememberSaveable {
        mutableStateOf(false)
    }

    // Position update - handles local playback
    // When casting, we use castPosition directly to avoid sync issues
    // Use isPlaying instead of playbackState to ensure continuous updates during playback
    val isSheetCollapsed = state.isCollapsed
    LaunchedEffect(isPlaying, isCasting, isSheetCollapsed) {
        if (!isCasting && isPlaying) {
            // The mini player only shows a thin progress line, so it does not need the full player's rate.
            val pollIntervalMs = if (isSheetCollapsed) 1_000L else 100L
            while (isActive) {
                delay(pollIntervalMs)
                if (sliderPosition == null) { // Only update if user isn't dragging
                    position = playerConnection.player.currentPosition
                    // Don't clobber a valid (metadata-derived) duration with 0/UNSET mid-resolve.
                    playerConnection.player.duration.takeIf { it > 0 }?.let { duration = it }
                }
            }
        }
    }

    // Also update position when playback state changes (e.g., song change, seek)
    LaunchedEffect(playbackState, mediaMetadata?.id) {
        if (!isCasting) {
            position = playerConnection.player.currentPosition
            // Prefer the song's known duration (from metadata, available instantly from the restored
            // queue) so the slider range is right even when restored paused / before the stream
            // resolves; fall back to the player's duration once it is known.
            duration = (mediaMetadata?.duration?.takeIf { it > 0 }?.toLong()?.times(1000L))
                ?: playerConnection.player.duration
        }
    }

    // Auto-switch from repeat one to repeat all when song ends naturally
    var previousMediaId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(playbackState, mediaMetadata?.id) {
        val currentId = mediaMetadata?.id

        // Only switch from REPEAT_ONE to REPEAT_ALL when playback naturally ended
        // (i.e., the player transitioned to ENDED state and then moved to next track).
        // Do NOT switch on manual skips.
        if (currentId != null &&
            currentId != previousMediaId &&
            previousMediaId != null &&
            playbackState == Player.STATE_ENDED &&
            repeatMode == Player.REPEAT_MODE_ONE) {
            playerConnection.player.setRepeatMode(Player.REPEAT_MODE_ALL)
        }

        previousMediaId = currentId
    }

    // When casting, use Cast position/duration directly
    // But wait a bit after manual seeks to let Cast catch up
    LaunchedEffect(isCasting, castPosition, castDuration) {
        if (isCasting && sliderPosition == null) {
            val timeSinceManualSeek = System.currentTimeMillis() - lastManualSeekTime
            if (timeSinceManualSeek > 1500) {
                // Only update from Cast if we haven't manually seeked recently
                position = castPosition
                if (castDuration > 0) duration = castDuration
            }
        }
    }

    val dismissedBound = QueuePeekHeight + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()

    val queueSheetState =
        rememberBottomSheetState(
            dismissedBound = dismissedBound,
            expandedBound = state.expandedBound,
            collapsedBound = dismissedBound + 1.dp,
            initialAnchor = 1,
        )

    val bottomSheetBackgroundColor =
        when (playerBackground) {
            PlayerBackgroundStyle.BLUR, PlayerBackgroundStyle.GRADIENT -> {
                MaterialTheme.colorScheme.surfaceContainer
            }

            else -> {
                if (useBlackBackground) {
                    Color.Black
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                }
            }
        }

    val backgroundAlphaModifier = Modifier.graphicsLayer { alpha = state.progress.coerceIn(0f, 1f) }

    BottomSheet(
        state = state,
        modifier = modifier,
        background = {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(bottomSheetBackgroundColor),
            ) {
                // BottomSheet fades this layer to zero while collapsed, so the blurred artwork would be drawn for nothing.
                if (isSheetCollapsed) return@Box
                if (isLyricsThumbnailBg) {
                    LyricsThumbnailBackground(
                        thumbnailUrl = mediaMetadata?.thumbnailUrl,
                        gradientColors = gradientColors,
                        blur = lyricsBackgroundStyle == LyricsBackgroundStyle.BLUR,
                        modifier = backgroundAlphaModifier,
                    )
                } else {
                    when (playerBackground) {
                        PlayerBackgroundStyle.BLUR -> {
                            AnimatedContent(
                                targetState = mediaMetadata?.thumbnailUrl,
                                transitionSpec = {
                                    fadeIn(tween(800)).togetherWith(fadeOut(tween(800)))
                                },
                                label = "blurBackground",
                            ) { thumbnailUrl ->
                                if (thumbnailUrl != null) {
                                    Box(modifier = backgroundAlphaModifier) {
                                        AsyncImage(
                                            model =
                                                ImageRequest
                                                    .Builder(context)
                                                    .data(thumbnailUrl)
                                                    .size(100, 100)
                                                    .allowHardware(false)
                                                    .build(),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier =
                                                Modifier
                                                    .fillMaxSize()
                                                    .let { if (disableBlur) it else it.blur(if (useDarkTheme) 150.dp else 100.dp) },
                                        )
                                        Box(
                                            modifier =
                                                Modifier
                                                    .fillMaxSize()
                                                    .background(Color.Black.copy(alpha = 0.3f)),
                                        )
                                    }
                                }
                            }
                        }

                        PlayerBackgroundStyle.GRADIENT -> {
                            AnimatedContent(
                                targetState = gradientColors,
                                transitionSpec = {
                                    fadeIn(tween(800)).togetherWith(fadeOut(tween(800)))
                                },
                                label = "gradientBackground",
                            ) { colors ->
                                if (colors.isNotEmpty()) {
                                    val gradientColorStops =
                                        if (colors.size >= 3) {
                                            arrayOf(
                                                0.0f to colors[0],
                                                0.5f to colors[1],
                                                1.0f to colors[2],
                                            )
                                        } else {
                                            arrayOf(
                                                0.0f to colors[0],
                                                0.6f to colors[0].copy(alpha = 0.7f),
                                                1.0f to Color.Black,
                                            )
                                        }
                                    Box(
                                        Modifier
                                            .fillMaxSize()
                                            .then(backgroundAlphaModifier)
                                            .background(Brush.verticalGradient(colorStops = gradientColorStops))
                                            .background(Color.Black.copy(alpha = 0.2f)),
                                    )
                                }
                            }
                        }

                        else -> {
                            PlayerBackgroundStyle.DEFAULT
                        }
                    }
                }
            }
        },
        onDismiss = {
            playerConnection.stop()
        },
        collapsedContent = {
            MiniPlayer(
                positionState = positionState,
                durationState = durationState,
                onClick = { state.expandSoft() },
            )
        },
    ) {
        val controlsContent: @Composable ColumnScope.(MediaMetadata) -> Unit = { mediaMetadata ->
            val mediaInfo by produceState<MediaInfo?>(initialValue = null, mediaMetadata.id) {
                value = if (mediaMetadata.isRadio) null else MediaDateCache.getMediaInfo(mediaMetadata.id)
            }
            val station = remember(mediaMetadata) { mediaMetadata.toRadioStation() }
            val isStationKept = station != null && keptStations.any { it.streamUrl == station.streamUrl }
            val shareLink = station?.streamUrl ?: "https://music.youtube.com/watch?v=${mediaMetadata.id}"
            val mediaDate = formatMediaDate(
                uploadDate = mediaInfo?.uploadDate,
                relativeDate = mediaInfo?.relativeDate,
                year = currentSong?.song?.year,
            )

            val playPauseRoundness by animateDpAsState(
                targetValue = if (isPlaying) 24.dp else 36.dp,
                animationSpec = tween(durationMillis = 90, easing = LinearEasing),
                label = "playPauseRoundness",
            )

            val onPlayPauseClick: () -> Unit = {
                if (isCasting) {
                    if (castIsPlaying) {
                        castHandler?.pause()
                    } else {
                        castHandler?.play()
                    }
                } else if (playbackState == STATE_ENDED) {
                    playerConnection.player.seekTo(0, 0)
                    playerConnection.player.playWhenReady = true
                } else {
                    playerConnection.togglePlayPause()
                }
            }
            val isBuffering = playbackState == Player.STATE_BUFFERING || (playbackState == Player.STATE_IDLE && effectiveIsPlaying)

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PlayerHorizontalPadding),
            ) {
                // Fullscreen lyrics drop the song info so the lyrics get the room.
                if (isFullScreen) {
                    Spacer(modifier = Modifier.weight(1f))
                } else {
                    AnimatedContent(
                        targetState = showInlineLyrics,
                        label = "ThumbnailAnimation",
                    ) { showLyrics ->
                        if (showLyrics) {
                            Row {
                                if (hidePlayerThumbnail) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .size(56.dp)
                                                .clip(RoundedCornerShape(ThumbnailCornerRadius))
                                                .background(MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.small_icon),
                                            contentDescription = null,
                                            modifier =
                                                Modifier
                                                    .size(32.dp)
                                        )
                                    }
                                } else {
                                    AsyncImage(
                                        model = mediaMetadata.thumbnailUrl,
                                        contentDescription = null,
                                        contentScale = if (cropAlbumArt) ContentScale.Crop else ContentScale.Fit,
                                        modifier =
                                            Modifier
                                                .size(56.dp)
                                                .clip(RoundedCornerShape(ThumbnailCornerRadius)),
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                            }
                        } else {
                            Spacer(modifier = Modifier.width(0.dp))
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                    ) {
                        AnimatedContent(
                            targetState = mediaMetadata.title,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "",
                        ) { title ->
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = TextBackgroundColor,
                                modifier =
                                    Modifier
                                        .basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp)
                                        .combinedClickable(
                                            enabled = true,
                                            indication = null,
                                            interactionSource = remember { MutableInteractionSource() },
                                            onClick = {
                                                val albumId = mediaMetadata.album?.id
                                                    ?: currentSong?.album?.id
                                                    ?: currentSong?.song?.albumId
                                                if (albumId != null) {
                                                    navController.navigate("album/$albumId")
                                                    state.collapseSoft()
                                                }
                                            },
                                            onLongClick = {
                                                val clip = ClipData.newPlainText(copiedTitleStr, title)
                                                clipboardManager.setPrimaryClip(clip)
                                                Toast
                                                    .makeText(context, copiedTitleStr, Toast.LENGTH_SHORT)
                                                    .show()
                                            },
                                        ),
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (mediaMetadata.explicit) MIcon.Explicit()

                            if (mediaMetadata.artists.any { it.name.isNotBlank() }) {
                                val annotatedString =
                                    buildAnnotatedString {
                                        mediaMetadata.artists.forEachIndexed { index, artist ->
                                            val tag = "artist_${artist.id.orEmpty()}"
                                            pushStringAnnotation(tag = tag, annotation = artist.id.orEmpty())
                                            withStyle(SpanStyle(color = TextBackgroundColor, fontSize = 16.sp)) {
                                                append(artist.name)
                                            }
                                            pop()
                                            if (index != mediaMetadata.artists.lastIndex) append(", ")
                                        }
                                    }

                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp)
                                            .padding(end = 12.dp),
                                ) {
                                    var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
                                    var clickOffset by remember { mutableStateOf<Offset?>(null) }
                                    Text(
                                        text = annotatedString,
                                        style = MaterialTheme.typography.titleMedium.copy(color = TextBackgroundColor),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        onTextLayout = { layoutResult = it },
                                        modifier =
                                            Modifier
                                                .pointerInput(Unit) {
                                                    awaitPointerEventScope {
                                                        while (true) {
                                                            val event = awaitPointerEvent()
                                                            val tapPosition = event.changes.firstOrNull()?.position
                                                            if (tapPosition != null) {
                                                                clickOffset = tapPosition
                                                            }
                                                        }
                                                    }
                                                }.combinedClickable(
                                                    enabled = true,
                                                    indication = null,
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    onClick = {
                                                        val tapPosition = clickOffset
                                                        val layout = layoutResult
                                                        if (tapPosition != null && layout != null) {
                                                            val offset = layout.getOffsetForPosition(tapPosition)
                                                            annotatedString
                                                                .getStringAnnotations(offset, offset)
                                                                .firstOrNull()
                                                                ?.let { ann ->
                                                                    val artistId = ann.item
                                                                    if (artistId.isNotBlank()) {
                                                                        navController.navigate("artist/$artistId")
                                                                        state.collapseSoft()
                                                                    }
                                                                }
                                                        }
                                                    },
                                                    onLongClick = {
                                                        val clip =
                                                            ClipData.newPlainText(
                                                                copiedArtistStr,
                                                                annotatedString,
                                                            )
                                                        clipboardManager.setPrimaryClip(clip)
                                                        Toast
                                                            .makeText(
                                                                context,
                                                                copiedArtistStr,
                                                                Toast.LENGTH_SHORT,
                                                            ).show()
                                                    },
                                                ),
                                    )
                                }
                            }
                        }

                        if (mediaDate != null) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = mediaDate.dateText,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = TextBackgroundColor.copy(alpha = 0.7f),
                                    fontSize = 12.sp,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                if (useNewPlayerDesign) {
                    val shareShape =
                        RoundedCornerShape(
                            topStart = 50.dp,
                            bottomStart = 50.dp,
                            topEnd = 3.dp,
                            bottomEnd = 3.dp,
                        )

                    val favShape =
                        RoundedCornerShape(
                            topStart = 3.dp,
                            bottomStart = 3.dp,
                            topEnd = 50.dp,
                            bottomEnd = 50.dp,
                        )

                    val middleShape = RoundedCornerShape(3.dp)

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Fullscreen lyrics hide the main controls, so play/pause moves up here.
                        AnimatedVisibility(visible = isFullScreen) {
                            FilledIconButton(
                                onClick = onPlayPauseClick,
                                shape = CircleShape,
                                colors =
                                    IconButtonDefaults.filledIconButtonColors(
                                        containerColor = textButtonColor,
                                        contentColor = iconButtonColor,
                                    ),
                                modifier = Modifier.size(42.dp),
                            ) {
                                if (isBuffering) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = iconButtonColor,
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(
                                        painter =
                                            painterResource(
                                                if (effectiveIsPlaying && playbackState != STATE_ENDED) R.drawable.pause else R.drawable.play,
                                            ),
                                        contentDescription =
                                            if (effectiveIsPlaying) stringResource(R.string.pause) else stringResource(R.string.play),
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                        }

                        AnimatedContent(targetState = showInlineLyrics, label = "ShareButton") { showLyrics ->
                            if (showLyrics) {
                                FilledIconButton(
                                    onClick = { isFullScreen = !isFullScreen },
                                    shape = CircleShape,
                                    colors =
                                        IconButtonDefaults.filledIconButtonColors(
                                            containerColor = textButtonColor,
                                            contentColor = iconButtonColor,
                                        ),
                                    modifier = Modifier.size(42.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(if (isFullScreen) R.drawable.fullscreen_exit else R.drawable.fullscreen),
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            } else {
                                FilledIconButton(
                                    onClick = {
                                        val intent =
                                            Intent().apply {
                                                action = Intent.ACTION_SEND
                                                type = "text/plain"
                                                putExtra(
                                                    Intent.EXTRA_TEXT,
                                                    shareLink,
                                                )
                                            }
                                        context.startActivity(Intent.createChooser(intent, null))
                                    },
                                    shape = CircleShape,
                                    colors =
                                        IconButtonDefaults.filledIconButtonColors(
                                            containerColor = textButtonColor,
                                            contentColor = iconButtonColor,
                                        ),
                                    modifier = Modifier.size(42.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.share),
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                        }

                        AnimatedContent(targetState = showInlineLyrics, label = "LikeButton") { showLyrics ->
                            if (showLyrics) {
                                val currentLyrics by playerConnection.currentLyrics.collectAsStateWithLifecycle(initialValue = null)
                                FilledIconButton(
                                    onClick = {
                                        menuState.show {
                                            com.pokerlanka.mixora.ui.menu.LyricsMenu(
                                                lyricsProvider = { currentLyrics },
                                                songProvider = { currentSong?.song },
                                                mediaMetadataProvider = { mediaMetadata },
                                                onDismiss = menuState::dismiss,
                                                onShowOffsetDialog = {
                                                    bottomSheetPageState.show {
                                                        ShowOffsetDialog(
                                                            songProvider = { currentSong?.song },
                                                        )
                                                    }
                                                },
                                            )
                                        }
                                    },
                                    shape = CircleShape,
                                    colors =
                                        IconButtonDefaults.filledIconButtonColors(
                                            containerColor = textButtonColor,
                                            contentColor = iconButtonColor,
                                        ),
                                    modifier = Modifier.size(42.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.more_horiz),
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            } else {
                                // For episodes, show saved state (inLibrary); for songs, show liked state
                                val isEpisode = currentSong?.song?.isEpisode == true
                                val isFavorite =
                                    when {
                                        station != null -> isStationKept
                                        isEpisode -> currentSong?.song?.inLibrary != null
                                        else -> currentSong?.song?.liked == true
                                    }
                                FilledIconButton(
                                    onClick = {
                                        if (station != null) {
                                            coroutineScope.launch { context.toggleKeptStation(station) }
                                        } else {
                                            playerConnection.toggleLike()
                                        }
                                    },
                                    shape = CircleShape,
                                    colors =
                                        IconButtonDefaults.filledIconButtonColors(
                                            containerColor = textButtonColor,
                                            contentColor = iconButtonColor,
                                        ),
                                    modifier = Modifier.size(42.dp),
                                ) {
                                    Icon(
                                        painter =
                                            painterResource(
                                                if (isFavorite) {
                                                    R.drawable.favorite
                                                } else {
                                                    R.drawable.favorite_border
                                                },
                                            ),
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                        }

                        if (!showInlineLyrics) {
                            PlayerMoreMenuButton(
                                mediaMetadata = mediaMetadata,
                                state = state,
                                textButtonColor = textButtonColor,
                                iconButtonColor = iconButtonColor,
                            )
                        }
                    }
                } else {
                    AnimatedContent(targetState = showInlineLyrics, label = "ShareButton") { showLyrics ->
                        if (showLyrics) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(textButtonColor)
                                        .clickable { isFullScreen = !isFullScreen },
                            ) {
                                Icon(
                                    painter = painterResource(if (isFullScreen) R.drawable.fullscreen_exit else R.drawable.fullscreen),
                                    contentDescription = null,
                                    tint = iconButtonColor,
                                    modifier =
                                        Modifier
                                            .align(Alignment.Center)
                                            .size(24.dp),
                                )
                            }
                        } else {
                            Box(
                                modifier =
                                    Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(textButtonColor)
                                        .clickable {
                                            val intent =
                                                Intent().apply {
                                                    action = Intent.ACTION_SEND
                                                    type = "text/plain"
                                                    putExtra(
                                                        Intent.EXTRA_TEXT,
                                                        shareLink,
                                                    )
                                                }
                                            context.startActivity(Intent.createChooser(intent, null))
                                        },
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.share),
                                    contentDescription = null,
                                    tint = iconButtonColor,
                                    modifier =
                                        Modifier
                                            .align(Alignment.Center)
                                            .size(24.dp),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.size(12.dp))

                    AnimatedContent(targetState = showInlineLyrics, label = "LikeButton") { showLyrics ->
                        if (showLyrics) {
                            val currentLyrics by playerConnection.currentLyrics.collectAsStateWithLifecycle(initialValue = null)
                            Box(
                                modifier =
                                    Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(textButtonColor)
                                        .clickable {
                                            menuState.show {
                                                com.pokerlanka.mixora.ui.menu.LyricsMenu(
                                                    lyricsProvider = { currentLyrics },
                                                    songProvider = { currentSong?.song },
                                                    mediaMetadataProvider = { mediaMetadata },
                                                    onDismiss = menuState::dismiss,
                                                    onShowOffsetDialog = {
                                                        bottomSheetPageState.show {
                                                            ShowOffsetDialog(
                                                                songProvider = { currentSong?.song },
                                                            )
                                                        }
                                                    },
                                                )
                                            }
                                        },
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.more_horiz),
                                    contentDescription = null,
                                    tint = iconButtonColor,
                                    modifier =
                                        Modifier
                                            .align(Alignment.Center)
                                            .size(24.dp),
                                )
                            }
                        } else {
                            PlayerMoreMenuButton(
                                mediaMetadata = mediaMetadata,
                                state = state,
                                textButtonColor = textButtonColor,
                                iconButtonColor = iconButtonColor,
                            )
                        }
                    }
                }
            }

            // Fullscreen lyrics keep only the top button row: no seek bar or timestamps.
            AnimatedVisibility(
                visible = !isFullScreen,
                enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(Modifier.height(24.dp))

                    val sliderColors =
                        PlayerSliderColors.getSliderColors(
                            textButtonColor,
                            if (isLyricsThumbnailBg) PlayerBackgroundStyle.BLUR else playerBackground,
                            useDarkTheme,
                        )
                    val sliderValue = (sliderPosition ?: effectivePosition).toFloat()
                    val sliderValueRange = 0f..(if (duration == C.TIME_UNSET) 0f else duration.toFloat())
                    val onSliderValueChange: (Float) -> Unit = {
                        sliderPosition = it.toLong()
                    }
                    val onSliderValueChangeFinished: () -> Unit = {
                        sliderPosition?.let {
                            if (isCasting) {
                                castHandler?.seekTo(it)
                                lastManualSeekTime = System.currentTimeMillis()
                            } else {
                                playerConnection.player.seekTo(it)
                            }
                            position = it
                        }
                        sliderPosition = null
                    }

                    if (mediaMetadata.isRadio) {
                        LiveLabel(
                            color = TextBackgroundColor,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        )
                    } else {
                        Slider(
                            value = sliderValue,
                            valueRange = sliderValueRange,
                            onValueChange = onSliderValueChange,
                            onValueChangeFinished = onSliderValueChangeFinished,
                            thumb = { Spacer(modifier = Modifier.size(0.dp)) },
                            track = { sliderState ->
                                PlayerSliderTrack(
                                    sliderState = sliderState,
                                    colors = sliderColors,
                                    style = sliderStyle,
                                    trackHeight = 3.dp,
                                )
                            },
                            modifier = Modifier.padding(horizontal = PlayerHorizontalPadding),
                        )

                        Spacer(Modifier.height(4.dp))

                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = PlayerHorizontalPadding + 4.dp),
                        ) {
                            Text(
                                text = makeTimeString(sliderPosition ?: effectivePosition),
                                style = MaterialTheme.typography.labelMedium,
                                color = TextBackgroundColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )

                            Text(
                                text = if (duration != C.TIME_UNSET) makeTimeString(duration) else "",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextBackgroundColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(Modifier.height(24.dp))
                }
            }

            AnimatedVisibility(
                visible = !isFullScreen,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Top) + slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            ) {
                Column {
                    val shuffleModeEnabled by playerConnection.shuffleModeEnabled.collectAsStateWithLifecycle()

                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = PlayerHorizontalPadding),
                    ) {
                        // One live station has no order to shuffle and no end to repeat from.
                        if (!mediaMetadata.isRadio) {
                            // 1. Shuffle Button
                            FilledIconButton(
                                onClick = {
                                    playerConnection.toggleShuffleMode()
                                },
                                shape = CircleShape,
                                colors =
                                    IconButtonDefaults.filledIconButtonColors(
                                        containerColor = if (shuffleModeEnabled) textButtonColor else sideButtonContainerColor,
                                        contentColor = if (shuffleModeEnabled) iconButtonColor else sideButtonContentColor.copy(alpha = 0.5f),
                                    ),
                                modifier = Modifier.size(46.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.shuffle),
                                    contentDescription = stringResource(R.string.shuffle),
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }

                        // 2. Previous Button
                        FilledIconButton(
                            onClick = playerConnection::seekToPrevious,
                            enabled = canSkipPrevious,
                            shape = CircleShape,
                            colors =
                                IconButtonDefaults.filledIconButtonColors(
                                    containerColor = sideButtonContainerColor,
                                    contentColor = sideButtonContentColor,
                                ),
                            modifier = Modifier.size(54.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.skip_previous),
                                contentDescription = null,
                                modifier = Modifier.size(28.dp),
                            )
                        }

                        // 3. Play/Pause Button (Larger)
                        FilledIconButton(
                            onClick = onPlayPauseClick,
                            shape = CircleShape,
                            colors =
                                IconButtonDefaults.filledIconButtonColors(
                                    containerColor = textButtonColor,
                                    contentColor = iconButtonColor,
                                ),
                            modifier =
                                Modifier
                                    .size(68.dp)
                                    .focusRequester(focusRequester),
                        ) {
                            if (isBuffering) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(32.dp),
                                    color = iconButtonColor,
                                    strokeWidth = 3.dp,
                                )
                            } else {
                                Icon(
                                    painter =
                                        painterResource(
                                            if (effectiveIsPlaying && playbackState != STATE_ENDED) R.drawable.pause else R.drawable.play,
                                        ),
                                    contentDescription =
                                        if (effectiveIsPlaying) stringResource(R.string.pause) else stringResource(R.string.play),
                                    modifier = Modifier.size(34.dp),
                                )
                            }
                        }

                        // 4. Next Button
                        FilledIconButton(
                            onClick = playerConnection::seekToNext,
                            enabled = canSkipNext,
                            shape = CircleShape,
                            colors =
                                IconButtonDefaults.filledIconButtonColors(
                                    containerColor = sideButtonContainerColor,
                                    contentColor = sideButtonContentColor,
                                ),
                            modifier = Modifier.size(54.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.skip_next),
                                contentDescription = null,
                                modifier = Modifier.size(28.dp),
                            )
                        }

                        if (!mediaMetadata.isRadio) {
                            // 5. Repeat Button
                            FilledIconButton(
                                onClick = {
                                    playerConnection.toggleRepeatMode()
                                },
                                shape = CircleShape,
                                colors =
                                    IconButtonDefaults.filledIconButtonColors(
                                        containerColor = if (repeatMode != Player.REPEAT_MODE_OFF) textButtonColor else sideButtonContainerColor,
                                        contentColor = if (repeatMode != Player.REPEAT_MODE_OFF) iconButtonColor else sideButtonContentColor.copy(alpha = 0.5f),
                                    ),
                                modifier = Modifier.size(46.dp),
                            ) {
                                Icon(
                                    painter =
                                        painterResource(
                                            when (repeatMode) {
                                                Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ALL -> R.drawable.repeat
                                                Player.REPEAT_MODE_ONE -> R.drawable.repeat_one
                                                else -> R.drawable.repeat
                                            },
                                        ),
                                    contentDescription = stringResource(
                                        when (repeatMode) {
                                            Player.REPEAT_MODE_OFF -> R.string.repeat_mode_off
                                            Player.REPEAT_MODE_ONE -> R.string.repeat_mode_one
                                            Player.REPEAT_MODE_ALL -> R.string.repeat_mode_all
                                            else -> R.string.repeat_mode_off
                                        }
                                    ),
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        when (LocalConfiguration.current.orientation) {
            Configuration.ORIENTATION_LANDSCAPE -> {
                // Calculate vertical padding like OuterTune
                val density = LocalDensity.current
                val verticalPadding =
                    max(
                        WindowInsets.systemBars.getTop(density),
                        WindowInsets.systemBars.getBottom(density),
                    )
                val verticalPaddingDp = with(density) { verticalPadding.toDp() }
                val verticalWindowInsets = WindowInsets(left = 0.dp, top = verticalPaddingDp, right = 0.dp, bottom = verticalPaddingDp)

                Row(
                    modifier =
                        Modifier
                            .windowInsetsPadding(
                                WindowInsets.systemBars.only(WindowInsetsSides.Horizontal).add(verticalWindowInsets),
                            ).padding(bottom = 24.dp)
                            .fillMaxSize(),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier =
                            Modifier
                                .weight(1f)
                                .nestedScroll(state.preUpPostDownNestedScrollConnection),
                    ) {
                        // Remember lambdas to prevent unnecessary recomposition
                        val currentSliderPosition by rememberUpdatedState(sliderPosition)
                        val sliderPositionProvider = remember { { currentSliderPosition } }
                        val isExpandedProvider = remember(state) { { state.isExpanded } }
                        AnimatedContent(
                            targetState = showInlineLyrics,
                            label = "Lyrics",
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                        ) { showLyrics ->
                            if (showLyrics) {
                                InlineLyricsView(
                                    mediaMetadata = mediaMetadata,
                                    showLyrics = showLyrics,
                                    positionProvider = { effectivePosition },
                                )
                            } else {
                                Thumbnail(
                                    sliderPositionProvider = sliderPositionProvider,
                                    modifier = Modifier.animateContentSize(),
                                    isPlayerExpanded = isExpandedProvider,
                                    isLandscape = true,
                                    onSleepTimerClick = {
                                        if (sleepTimerEnabled) {
                                            playerConnection.service.sleepTimer?.clear()
                                        } else {
                                            showSleepTimerDialog = true
                                        }
                                    },
                                    sleepTimerEnabled = sleepTimerEnabled,
                                    sleepTimerTimeLeft = sleepTimerTimeLeft,
                                )
                            }
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier =
                            Modifier
                                .weight(if (showInlineLyrics) 0.65f else 1f, false)
                                .animateContentSize()
                                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top)),
                    ) {
                        Spacer(Modifier.weight(1f))

                        mediaMetadata?.let {
                            controlsContent(it)
                        }

                        Spacer(Modifier.weight(1f))
                    }
                }
            }

            else -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier =
                        Modifier
                            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
                            .padding(bottom = queueSheetState.collapsedBound)
                            .animateContentSize(),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.weight(1f),
                    ) {
                        // Remember lambdas to prevent unnecessary recomposition
                        val currentSliderPosition by rememberUpdatedState(sliderPosition)
                        val sliderPositionProvider = remember { { currentSliderPosition } }
                        val isExpandedProvider = remember(state) { { state.isExpanded } }
                        AnimatedContent(
                            targetState = showInlineLyrics,
                            label = "Lyrics",
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                        ) { showLyrics ->
                            if (showLyrics) {
                                InlineLyricsView(
                                    mediaMetadata = mediaMetadata,
                                    showLyrics = showLyrics,
                                    positionProvider = { effectivePosition },
                                )
                            } else {
                                Thumbnail(
                                    sliderPositionProvider = sliderPositionProvider,
                                    modifier = Modifier.nestedScroll(state.preUpPostDownNestedScrollConnection),
                                    isPlayerExpanded = isExpandedProvider,
                                    onSleepTimerClick = {
                                        if (sleepTimerEnabled) {
                                            playerConnection.service.sleepTimer?.clear()
                                        } else {
                                            showSleepTimerDialog = true
                                        }
                                    },
                                    sleepTimerEnabled = sleepTimerEnabled,
                                    sleepTimerTimeLeft = sleepTimerTimeLeft,
                                )
                            }
                        }
                    }

                    mediaMetadata?.let {
                        controlsContent(it)
                    }

                    Spacer(Modifier.height(30.dp))
                }
            }
        }

        Queue(
            state = queueSheetState,
            playerBottomSheetState = state,
            background =
                if (useBlackBackground) {
                    Color.Black
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
            onBackgroundColor = onBackgroundColor,
            TextBackgroundColor = TextBackgroundColor,
            textButtonColor = textButtonColor,
            iconButtonColor = iconButtonColor,
            pureBlack = pureBlack,
            showInlineLyrics = showInlineLyrics,
            playerBackground = if (isLyricsThumbnailBg) PlayerBackgroundStyle.BLUR else playerBackground,
            onToggleLyrics = {
                showInlineLyrics = !showInlineLyrics
                if (!showInlineLyrics) {
                    isFullScreen = false
                }
            },
            onShowPlayer = {
                isFullScreen = false
                showInlineLyrics = false
            },
        )
    }
}

/** Stands where a song has its seek bar. */
@Composable
private fun LiveLabel(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            modifier
                .background(color.copy(alpha = 0.12f), CircleShape)
                .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Box(
            Modifier
                .size(8.dp)
                .background(Color(0xFFFF3B30), CircleShape),
        )
        Text(
            text = stringResource(R.string.live),
            style = MaterialTheme.typography.labelLarge,
            color = color,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun InlineLyricsView(
    mediaMetadata: MediaMetadata?,
    showLyrics: Boolean,
    positionProvider: () -> Long,
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val currentLyrics by playerConnection.currentLyrics.collectAsStateWithLifecycle(initialValue = null)
    val lyrics = remember(currentLyrics) { currentLyrics?.lyrics?.trim() }
    val lyricsBackgroundStyle by rememberEnumPreference(LyricsBackgroundStyleKey, LyricsBackgroundStyle.THEME)
    // The thumbnail backdrop is always dark, so the lyrics have to be forced light on top of it.
    val lyricsTextColor = if (lyricsBackgroundStyle != LyricsBackgroundStyle.THEME) Color.White else null
    val context = LocalContext.current
    val database = LocalDatabase.current
    val coroutineScope = rememberCoroutineScope()
    val entryPoint = remember(context) {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            com.pokerlanka.mixora.di.LyricsHelperEntryPoint::class.java,
        )
    }
    val lyricsHelper = remember(entryPoint) { entryPoint.lyricsHelper() }
    // Fetch state is tracked per track id: a fetch still running for the previous song must not
    // drive this song's spinner or provider label.
    val activeFetches by lyricsHelper.activeFetches.collectAsStateWithLifecycle()
    val currentSearchingProvider = mediaMetadata?.id?.let { activeFetches[it] }
    val isHelperFetching = mediaMetadata?.id?.let { activeFetches.containsKey(it) } == true
    var initialFetchDone by remember(mediaMetadata?.id) { mutableStateOf(false) }

    LaunchedEffect(mediaMetadata?.id) {
        val metadata = mediaMetadata ?: return@LaunchedEffect
        val existing = withContext(Dispatchers.IO) {
            database.lyrics(metadata.id).first()
        }
        if (existing != null && existing.lyrics.isNotBlank() && existing.lyrics != LyricsEntity.LYRICS_NOT_FOUND) {
            initialFetchDone = true
            return@LaunchedEffect
        }

        try {
            val fetchedLyricsWithProvider = lyricsHelper.getLyrics(metadata)
            if (fetchedLyricsWithProvider.lyrics != LyricsEntity.LYRICS_NOT_FOUND && fetchedLyricsWithProvider.lyrics.isNotBlank()) {
                withContext(Dispatchers.IO) {
                    database.upsert(
                        LyricsEntity(
                            id = metadata.id,
                            lyrics = fetchedLyricsWithProvider.lyrics,
                            provider = fetchedLyricsWithProvider.provider,
                        )
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.tag("InlineLyricsView").w(e, "Lyrics fetch failed for ${metadata.id}")
        } finally {
            initialFetchDone = true
        }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        when {
            lyrics != null && lyrics != LyricsEntity.LYRICS_NOT_FOUND -> {
                val lyricsContent: @Composable () -> Unit = {
                    Lyrics(
                        sliderPositionProvider = positionProvider,
                        modifier = Modifier.padding(horizontal = 24.dp),
                        showLyrics = showLyrics,
                        textColorOverride = lyricsTextColor,
                    )
                }
                ProvideTextStyle(
                    value =
                        MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                        ),
                ) {
                    lyricsContent()
                }
            }

            isHelperFetching || !initialFetchDone -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    if (lyricsTextColor != null) {
                        ContainedLoadingIndicator(
                            indicatorColor = lyricsTextColor,
                            containerColor = Color.White.copy(alpha = 0.16f),
                        )
                    } else {
                        ContainedLoadingIndicator()
                    }
                    if (!currentSearchingProvider.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Searching lyrics on : $currentSearchingProvider",
                            style = MaterialTheme.typography.bodySmall,
                            color = (lyricsTextColor ?: MaterialTheme.colorScheme.onSurface).copy(alpha = 0.8f),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            else -> {
                Text(
                    text = stringResource(R.string.lyrics_not_found),
                    style = MaterialTheme.typography.bodyMedium,
                    color = (lyricsTextColor ?: MaterialTheme.colorScheme.onSurface).copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun PlayerMoreMenuButton(
    mediaMetadata: MediaMetadata,
    state: BottomSheetState,
    textButtonColor: Color,
    iconButtonColor: Color,
) {
    val navController = LocalNavController.current
    val menuState = LocalMenuState.current
    val bottomSheetPageState = LocalBottomSheetPageState.current

    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(textButtonColor)
                .clickable {
                    menuState.show {
                        PlayerMenu(
                            mediaMetadata = mediaMetadata,
                            playerBottomSheetState = state,
                            onShowDetailsDialog = {
                                mediaMetadata.id.let {
                                    bottomSheetPageState.show {
                                        ShowMediaInfo(it)
                                    }
                                }
                            },
                            onDismiss = menuState::dismiss,
                        )
                    }
                },
    ) {
        Image(
            painter = painterResource(R.drawable.more_horiz),
            contentDescription = null,
            colorFilter = ColorFilter.tint(iconButtonColor),
        )
    }
}
