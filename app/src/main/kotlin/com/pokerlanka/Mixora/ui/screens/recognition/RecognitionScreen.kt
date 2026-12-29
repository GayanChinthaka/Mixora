/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.ui.screens.recognition

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.pokerlanka.mixora.LocalDatabase
import com.pokerlanka.mixora.LocalPlayerAwareWindowInsets
import com.pokerlanka.mixora.LocalPlayerConnection
import com.pokerlanka.mixora.R
import com.pokerlanka.mixora.constants.AutoRadioQueueKey
import com.pokerlanka.mixora.constants.HideVideoSongsKey
import com.pokerlanka.mixora.db.entities.RecognitionHistory
import com.pokerlanka.mixora.extensions.toMediaItem
import com.pokerlanka.mixora.models.toMediaMetadata
import com.pokerlanka.mixora.playback.queues.ListQueue
import com.pokerlanka.mixora.playback.queues.YouTubeQueue
import com.pokerlanka.mixora.recognition.RecognizedSongFinder
import com.pokerlanka.mixora.ui.component.IconButton
import com.pokerlanka.mixora.ui.component.auroraBackground
import com.pokerlanka.mixora.ui.component.frostedSurface
import com.pokerlanka.mixora.ui.utils.backToMain
import com.pokerlanka.mixora.utils.SearchRoutes
import com.pokerlanka.mixora.utils.rememberPreference
import com.pokerlanka.shazamkit.models.RecognitionResult
import com.pokerlanka.shazamkit.models.RecognitionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecognitionScreen(
    navController: NavController,
    autoStart: Boolean = false,
) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    val coroutineScope = rememberCoroutineScope()
    val playerConnection = LocalPlayerConnection.current
    val autoRadioQueue by rememberPreference(AutoRadioQueueKey, defaultValue = true)
    val hideVideoSongs by rememberPreference(HideVideoSongsKey, defaultValue = false)
    var isFindingSong by remember { mutableStateOf(false) }

    // Only reset in Ready state: Listening/Processing belong to a running widget-service
    // recognition that must not be cancelled; Success/NoMatch/Error are results pending
    // display and history saving.
    LaunchedEffect(Unit) {
        if (com.pokerlanka.mixora.recognition.MusicRecognitionService.recognitionStatus.value
                is RecognitionStatus.Ready
        ) {
            com.pokerlanka.mixora.recognition.MusicRecognitionService
                .reset()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            com.pokerlanka.mixora.recognition.MusicRecognitionService
                .reset()
        }
    }

    // Observe recognition status from service for real-time updates (Listening -> Processing -> Result)
    val recognitionStatus by com.pokerlanka.mixora.recognition.MusicRecognitionService.recognitionStatus
        .collectAsStateWithLifecycle()

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED,
        )
    }

    var recognitionJob by remember { mutableStateOf<Job?>(null) }

    fun launchRecognition() {
        // A second tap while the page changes must not start a second recording.
        if (recognitionJob?.isActive == true) return
        recognitionJob =
            coroutineScope.launch {
                com.pokerlanka.mixora.recognition.MusicRecognitionService
                    .recognize(context)
            }
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
        ) { isGranted ->
            hasPermission = isGranted
            if (isGranted) {
                launchRecognition()
            }
        }

    fun startRecognition() {
        if (hasPermission) {
            launchRecognition()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(Unit) {
        if (autoStart &&
            com.pokerlanka.mixora.recognition.MusicRecognitionService.recognitionStatus.value
                is RecognitionStatus.Ready
        ) {
            startRecognition()
        }
    }

    fun resetToReady() {
        coroutineScope.launch {
            // Stop the recording first, or its result would show up after the cancel.
            recognitionJob?.cancelAndJoin()
            com.pokerlanka.mixora.recognition.MusicRecognitionService
                .reset()
        }
    }

    fun playOnApp(result: RecognitionResult) {
        if (isFindingSong) return
        isFindingSong = true
        coroutineScope.launch {
            try {
                val found =
                    withContext(Dispatchers.IO) {
                        RecognizedSongFinder.find(result.title, result.artist, hideVideoSongs)
                    }
                val song = found.getOrNull()
                when {
                    found.isFailure -> {
                        Toast.makeText(context, R.string.error_no_internet, Toast.LENGTH_SHORT).show()
                    }

                    song != null && playerConnection != null -> {
                        playerConnection.playQueue(
                            if (autoRadioQueue) {
                                YouTubeQueue.radio(song.toMediaMetadata())
                            } else {
                                ListQueue(
                                    title = song.title,
                                    items = listOf(song.toMediaItem()),
                                )
                            },
                        )
                    }

                    // Nothing is close enough to play without asking, so show what there is.
                    else -> {
                        navController.navigate(SearchRoutes.resultRoute("${result.title} ${result.artist}"))
                    }
                }
            } finally {
                isFindingSong = false
            }
        }
    }

    fun saveToHistory(result: RecognitionResult) {
        // Skip if the widget service already persisted this result to avoid a duplicate entry
        if (com.pokerlanka.mixora.recognition.MusicRecognitionService.resultSavedExternally) return
        coroutineScope.launch(Dispatchers.IO) {
            database.query {
                insert(
                    RecognitionHistory(
                        trackId = result.trackId,
                        title = result.title,
                        artist = result.artist,
                        album = result.album,
                        coverArtUrl = result.coverArtUrl,
                        coverArtHqUrl = result.coverArtHqUrl,
                        genre = result.genre,
                        releaseDate = result.releaseDate,
                        label = result.label,
                        shazamUrl = result.shazamUrl,
                        appleMusicUrl = result.appleMusicUrl,
                        spotifyUrl = result.spotifyUrl,
                        isrc = result.isrc,
                        youtubeVideoId = result.youtubeVideoId,
                        recognizedAt = LocalDateTime.now(),
                    ),
                )
            }
        }
    }

    Scaffold(
        modifier = Modifier.auroraBackground(),
        containerColor = Color.Transparent,
        contentWindowInsets =
            LocalPlayerAwareWindowInsets.current
                .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.recognize_music)) },
                navigationIcon = {
                    IconButton(
                        onClick = { navController.navigateUp() },
                        onLongClick = { navController.backToMain() },
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.arrow_back),
                            contentDescription = null,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { navController.navigate("recognition_history") }) {
                        Icon(
                            painter = painterResource(R.drawable.history),
                            contentDescription = stringResource(R.string.recognition_history),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { paddingValues ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            AnimatedContent(
                targetState = recognitionStatus,
                transitionSpec = {
                    (fadeIn(tween(300)) + scaleIn(tween(300), initialScale = 0.92f))
                        .togetherWith(fadeOut(tween(200)) + scaleOut(tween(200), targetScale = 0.92f))
                },
                // Ready, listening and processing share one orb, which changes in place.
                contentKey = { status ->
                    when (status) {
                        is RecognitionStatus.Ready,
                        is RecognitionStatus.Listening,
                        is RecognitionStatus.Processing,
                        -> "orb"

                        is RecognitionStatus.Success -> "success"

                        is RecognitionStatus.NoMatch -> "no_match"

                        is RecognitionStatus.Error -> "error"
                    }
                },
                contentAlignment = Alignment.Center,
                label = "recognition_content",
            ) { status ->
                when (status) {
                    is RecognitionStatus.Ready -> {
                        OrbState(
                            phase = OrbPhase.READY,
                            onStart = ::startRecognition,
                            onCancel = ::resetToReady,
                        )
                    }

                    is RecognitionStatus.Listening -> {
                        OrbState(
                            phase = OrbPhase.LISTENING,
                            onStart = ::startRecognition,
                            onCancel = ::resetToReady,
                        )
                    }

                    is RecognitionStatus.Processing -> {
                        OrbState(
                            phase = OrbPhase.PROCESSING,
                            onStart = ::startRecognition,
                            onCancel = ::resetToReady,
                        )
                    }

                    is RecognitionStatus.Success -> {
                        SuccessState(
                            result = status.result,
                            isFindingSong = isFindingSong,
                            onPlayOnApp = ::playOnApp,
                            onTryAgain = ::startRecognition,
                            onClose = ::resetToReady,
                            onSaveToHistory = ::saveToHistory,
                        )
                    }

                    is RecognitionStatus.NoMatch -> {
                        FailedState(
                            icon = R.drawable.music_note,
                            title = stringResource(R.string.no_match_found),
                            message = status.message,
                            onTryAgain = ::startRecognition,
                        )
                    }

                    is RecognitionStatus.Error -> {
                        FailedState(
                            icon = R.drawable.error,
                            title = stringResource(R.string.recognition_error),
                            message = status.message,
                            onTryAgain = ::startRecognition,
                        )
                    }
                }
            }
        }
    }
}

private enum class OrbPhase { READY, LISTENING, PROCESSING }

private val OrbAreaSize = 300.dp
private val OrbSize = 160.dp

@Composable
private fun OrbState(
    phase: OrbPhase,
    onStart: () -> Unit,
    onCancel: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier.size(OrbAreaSize),
            contentAlignment = Alignment.Center,
        ) {
            Crossfade(
                targetState = phase,
                animationSpec = tween(400),
                label = "orb_surroundings",
            ) { shown ->
                when (shown) {
                    OrbPhase.READY -> StillRings()
                    OrbPhase.LISTENING -> SoundWaves()
                    OrbPhase.PROCESSING -> TurningArc()
                }
            }

            Orb(
                phase = phase,
                onClick = {
                    when (phase) {
                        OrbPhase.READY -> onStart()
                        OrbPhase.LISTENING -> onCancel()
                        OrbPhase.PROCESSING -> {}
                    }
                },
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text =
                stringResource(
                    when (phase) {
                        OrbPhase.READY -> R.string.tap_to_recognize
                        OrbPhase.LISTENING -> R.string.listening
                        OrbPhase.PROCESSING -> R.string.processing
                    },
                ),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )

        // One height for every phase, so that the orb stays where it is.
        Box(
            modifier = Modifier.height(72.dp),
            contentAlignment = Alignment.Center,
        ) {
            when (phase) {
                OrbPhase.READY -> {
                    Text(
                        text = stringResource(R.string.recognize_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }

                OrbPhase.LISTENING -> {
                    Box(
                        modifier =
                            Modifier
                                .height(48.dp)
                                .frostedSurface(CircleShape)
                                .clickable(role = Role.Button, onClick = onCancel)
                                .padding(horizontal = 28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.cancel),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                OrbPhase.PROCESSING -> {}
            }
        }
    }
}

@Composable
private fun Orb(
    phase: OrbPhase,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier =
            Modifier
                .size(OrbSize)
                .shadow(elevation = 12.dp, shape = CircleShape, clip = false)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(scheme.primary, scheme.tertiary)))
                // Light from above, as on the frosted panes.
                .background(
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.22f),
                        0.55f to Color.Transparent,
                    ),
                ).border(
                    width = 1.dp,
                    brush =
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.08f)),
                        ),
                    shape = CircleShape,
                ).clickable(
                    enabled = phase != OrbPhase.PROCESSING,
                    role = Role.Button,
                    onClick = onClick,
                ),
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(
            targetState = phase == OrbPhase.PROCESSING,
            label = "orb_icon",
        ) { processing ->
            Icon(
                painter = painterResource(if (processing) R.drawable.music_note else R.drawable.mic),
                contentDescription = stringResource(R.string.recognize_music),
                modifier = Modifier.size(64.dp),
                tint = scheme.onPrimary,
            )
        }
    }
}

/** Two quiet rings around the orb while it waits for a tap. */
@Composable
private fun StillRings() {
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(OrbAreaSize)) {
        val orbRadius = OrbSize.toPx() / 2
        drawCircle(color.copy(alpha = 0.08f), radius = orbRadius + 44.dp.toPx())
        drawCircle(color.copy(alpha = 0.12f), radius = orbRadius + 20.dp.toPx())
    }
}

/** Rings that leave the orb and fade out, one after the other. */
@Composable
private fun SoundWaves() {
    val color = MaterialTheme.colorScheme.primary
    val progress =
        rememberInfiniteTransition(label = "waves").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing)),
            label = "wave_progress",
        )
    // The state is read while drawing, so a frame redraws the rings without a recomposition.
    Canvas(Modifier.size(OrbAreaSize)) {
        val from = OrbSize.toPx() / 2
        val to = size.minDimension / 2
        repeat(WAVE_COUNT) { index ->
            val wave = (progress.value + index.toFloat() / WAVE_COUNT) % 1f
            val radius = from + (to - from) * wave
            drawCircle(color.copy(alpha = 0.20f * (1f - wave)), radius = radius)
            drawCircle(
                color = color.copy(alpha = 0.45f * (1f - wave)),
                radius = radius,
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }
    }
}

/** An arc that runs around the orb while the song is looked up. */
@Composable
private fun TurningArc() {
    val color = MaterialTheme.colorScheme.primary
    val rotation =
        rememberInfiniteTransition(label = "arc").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing)),
            label = "arc_rotation",
        )
    Canvas(Modifier.size(OrbAreaSize)) {
        val radius = OrbSize.toPx() / 2 + 20.dp.toPx()
        val stroke = 4.dp.toPx()
        drawCircle(color.copy(alpha = 0.14f), radius = radius, style = Stroke(width = stroke))
        rotate(rotation.value) {
            drawArc(
                brush =
                    Brush.sweepGradient(
                        0f to Color.Transparent,
                        0.7f to color,
                        1f to color,
                    ),
                // Clear of the seam at 0 degrees, where the round cap would show the other colour.
                startAngle = 8f,
                sweepAngle = 240f,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2, radius * 2),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
    }
}

private const val WAVE_COUNT = 3

@Composable
private fun SuccessState(
    result: RecognitionResult,
    isFindingSong: Boolean,
    onPlayOnApp: (RecognitionResult) -> Unit,
    onTryAgain: () -> Unit,
    onClose: () -> Unit,
    onSaveToHistory: (RecognitionResult) -> Unit,
) {
    // Save to history when success is shown
    LaunchedEffect(result) {
        onSaveToHistory(result)
    }

    ResultPane {
        val coverShape = RoundedCornerShape(24.dp)
        AsyncImage(
            model = result.coverArtHqUrl ?: result.coverArtUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .size(220.dp)
                    .shadow(elevation = 16.dp, shape = coverShape, clip = false)
                    .clip(coverShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = result.title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = result.artist,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        result.album?.let { album ->
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = album,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = { onPlayOnApp(result) },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(52.dp),
        ) {
            if (isFindingSong) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.5.dp,
                )
            } else {
                ButtonLabel(R.drawable.play, stringResource(R.string.play_on_app))
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            FilledTonalButton(
                onClick = onTryAgain,
                modifier =
                    Modifier
                        .weight(1f)
                        .height(48.dp),
            ) {
                ButtonLabel(R.drawable.mic, stringResource(R.string.re_listen))
            }

            FilledTonalButton(
                onClick = onClose,
                modifier =
                    Modifier
                        .weight(1f)
                        .height(48.dp),
            ) {
                ButtonLabel(R.drawable.close, stringResource(R.string.close))
            }
        }
    }
}

@Composable
private fun FailedState(
    @DrawableRes icon: Int,
    title: String,
    message: String,
    onTryAgain: () -> Unit,
) {
    ResultPane {
        Box(
            modifier =
                Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.errorContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.onErrorContainer,
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onTryAgain,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(52.dp),
        ) {
            ButtonLabel(R.drawable.refresh, stringResource(R.string.try_again))
        }
    }
}

/** The glass pane that holds the answer, good or bad. */
@Composable
private fun ResultPane(content: @Composable ColumnScope.() -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier =
            Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .frostedSurface(RoundedCornerShape(32.dp))
                .padding(24.dp),
        content = content,
    )
}

@Composable
private fun ButtonLabel(
    @DrawableRes icon: Int,
    text: String,
) {
    Icon(
        painter = painterResource(icon),
        contentDescription = null,
        modifier = Modifier.size(18.dp),
    )
    Spacer(modifier = Modifier.width(8.dp))
    Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
