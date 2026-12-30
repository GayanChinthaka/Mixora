/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.pokerlanka.mixora.LocalPlayerAwareWindowInsets
import com.pokerlanka.mixora.LocalPlayerConnection
import com.pokerlanka.mixora.R
import com.pokerlanka.mixora.constants.CountryCodeToName
import com.pokerlanka.mixora.constants.ListThumbnailSize
import com.pokerlanka.mixora.constants.ThumbnailCornerRadius
import com.pokerlanka.mixora.extensions.toMediaItem
import com.pokerlanka.mixora.models.RadioStation
import com.pokerlanka.mixora.playback.queues.ListQueue
import com.pokerlanka.mixora.ui.component.ChipsRow
import com.pokerlanka.mixora.ui.component.GenreLoadFailed
import com.pokerlanka.mixora.ui.component.IconButton
import com.pokerlanka.mixora.ui.component.ItemThumbnail
import com.pokerlanka.mixora.ui.component.ListDialog
import com.pokerlanka.mixora.ui.component.ListItem
import com.pokerlanka.mixora.ui.component.StationArtwork
import com.pokerlanka.mixora.ui.component.auroraBackground
import com.pokerlanka.mixora.ui.component.frostedSurface
import com.pokerlanka.mixora.ui.utils.backToMain
import com.pokerlanka.mixora.utils.rememberKeptStations
import com.pokerlanka.mixora.utils.toggleKeptStation
import com.pokerlanka.mixora.viewmodels.RadioStations
import com.pokerlanka.mixora.viewmodels.RadioTab
import com.pokerlanka.mixora.viewmodels.RadioViewModel
import kotlinx.coroutines.launch

/** What the directory is asked for, and what the user reads. */
private val Genres =
    listOf(
        "pop", "rock", "news", "talk", "oldies", "80s", "90s", "dance", "electronic", "hiphop", "jazz",
        "classical", "bollywood", "lofi", "chillout", "ambient", "country", "blues", "reggae", "metal",
        "christian", "islamic", "buddhist", "sports",
    ).map { it to it.replaceFirstChar(Char::uppercase) }

private val Languages =
    listOf(
        "sinhala", "tamil", "english", "hindi", "arabic", "bengali", "chinese", "dutch", "french", "german",
        "gujarati", "indonesian", "italian", "japanese", "kannada", "korean", "malayalam", "marathi", "nepali",
        "portuguese", "punjabi", "russian", "spanish", "telugu", "turkish", "urdu",
    ).map { it to it.replaceFirstChar(Char::uppercase) }

private val Countries = CountryCodeToName.toList().sortedBy { it.second }

private enum class Picker { GENRE, LANGUAGE, COUNTRY }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadioScreen(
    navController: NavController,
    viewModel: RadioViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val playerConnection = LocalPlayerConnection.current ?: return
    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()

    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val found by viewModel.stations.collectAsStateWithLifecycle()
    val keptStations by rememberKeptStations()
    val keptUrls = remember(keptStations) { keptStations.mapTo(HashSet()) { it.streamUrl } }

    var openPicker by rememberSaveable { mutableStateOf<Picker?>(null) }

    val radioTitle = stringResource(R.string.radio)

    Scaffold(
        modifier = Modifier.auroraBackground(),
        topBar = {
            TopAppBar(
                title = { Text(radioTitle) },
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
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(top = paddingValues.calculateTopPadding()),
            contentPadding =
                LocalPlayerAwareWindowInsets.current
                    .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                    .asPaddingValues(),
        ) {
            item(key = "search") {
                StationSearchField(
                    name = filter.name,
                    isCleared = filter.tab == RadioTab.MINE,
                    onNameChange = viewModel::setName,
                )
            }
            item(key = "tabs") {
                ChipsRow(
                    chips =
                        listOf(
                            RadioTab.MINE to stringResource(R.string.my_stations),
                            RadioTab.NEAR_YOU to stringResource(R.string.near_you),
                            RadioTab.WORLD to stringResource(R.string.world),
                        ),
                    currentValue = filter.tab,
                    onValueUpdate = { tab -> tab?.let(viewModel::setTab) },
                )
            }
            if (filter.tab != RadioTab.MINE) {
                item(key = "filters") {
                    val countryCode =
                        if (filter.tab == RadioTab.NEAR_YOU) viewModel.nearCountryCode else filter.countryCode
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp),
                    ) {
                        PickerChip(
                            label = stringResource(R.string.genre),
                            chosen = Genres.firstOrNull { it.first == filter.genre }?.second,
                            onClick = { openPicker = Picker.GENRE },
                        )
                        PickerChip(
                            label = stringResource(R.string.language),
                            chosen = Languages.firstOrNull { it.first == filter.language }?.second,
                            onClick = { openPicker = Picker.LANGUAGE },
                        )
                        PickerChip(
                            label = stringResource(R.string.country),
                            chosen = countryCode?.let { CountryCodeToName[it] ?: it },
                            onClick = { openPicker = Picker.COUNTRY },
                        )
                    }
                }
            }

            val stations =
                when (val result = found.takeUnless { filter.tab == RadioTab.MINE }) {
                    null -> keptStations
                    is RadioStations.Loaded -> result.stations
                    RadioStations.Loading -> {
                        item(key = "loading") {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxWidth().padding(48.dp),
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                        return@LazyColumn
                    }
                    RadioStations.Failed -> {
                        item(key = "load_failed") {
                            GenreLoadFailed(
                                onRetry = viewModel::retry,
                                message = stringResource(R.string.stations_load_failed),
                            )
                        }
                        return@LazyColumn
                    }
                }

            if (stations.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text =
                            stringResource(
                                if (filter.tab == RadioTab.MINE) R.string.no_kept_stations else R.string.no_stations_found,
                            ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(48.dp),
                    )
                }
            }
            itemsIndexed(
                items = stations,
                key = { _, station -> station.mediaId },
            ) { index, station ->
                val isActive = station.mediaId == mediaMetadata?.id
                StationRow(
                    station = station,
                    isActive = isActive,
                    isPlaying = isPlaying,
                    isKept = station.streamUrl in keptUrls,
                    onKeepClick = { coroutineScope.launch { context.toggleKeptStation(station) } },
                    modifier =
                        Modifier.clickable {
                            if (isActive) {
                                playerConnection.togglePlayPause()
                            } else {
                                playerConnection.playQueue(
                                    ListQueue(
                                        title = radioTitle,
                                        items = stations.map { it.toMediaMetadata().toMediaItem() },
                                        startIndex = index,
                                    ),
                                )
                            }
                        },
                )
            }
        }
    }

    when (openPicker) {
        Picker.GENRE -> PickerDialog(Genres, filter.genre, viewModel::setGenre) { openPicker = null }
        Picker.LANGUAGE -> PickerDialog(Languages, filter.language, viewModel::setLanguage) { openPicker = null }
        Picker.COUNTRY ->
            PickerDialog(
                options = Countries,
                chosen = if (filter.tab == RadioTab.NEAR_YOU) viewModel.nearCountryCode else filter.countryCode,
                onChoose = viewModel::setCountry,
            ) { openPicker = null }
        null -> Unit
    }
}

@Composable
private fun StationSearchField(
    name: String,
    isCleared: Boolean,
    onNameChange: (String) -> Unit,
) {
    // The field keeps its own text: one that comes back through a flow moves the cursor while typing.
    var text by rememberSaveable { mutableStateOf(name) }
    LaunchedEffect(isCleared) {
        if (isCleared) text = ""
    }
    val focusManager = LocalFocusManager.current
    val textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface)

    fun change(value: String) {
        text = value
        onNameChange(value)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .frostedSurface(CircleShape)
                .heightIn(min = 48.dp)
                .padding(start = 18.dp, end = 4.dp),
    ) {
        BasicTextField(
            value = text,
            onValueChange = ::change,
            textStyle = textStyle,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
            decorationBox = { innerTextField ->
                if (text.isEmpty()) {
                    Text(
                        text = stringResource(R.string.station_name),
                        style = textStyle,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                }
                innerTextField()
            },
            modifier = Modifier.weight(1f),
        )
        if (text.isNotEmpty()) {
            IconButton(onClick = { change("") }, onLongClick = {}) {
                Icon(
                    painter = painterResource(R.drawable.close),
                    contentDescription = stringResource(R.string.close),
                )
            }
        }
    }
}

@Composable
private fun PickerChip(
    label: String,
    chosen: String?,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = chosen != null,
        onClick = onClick,
        label = { Text(chosen ?: label) },
        trailingIcon = {
            Icon(
                painter = painterResource(R.drawable.expand_more),
                contentDescription = null,
                modifier = Modifier.size(FilterChipDefaults.IconSize),
            )
        },
        colors = FilterChipDefaults.filterChipColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = CircleShape,
        border = null,
    )
}

@Composable
private fun PickerDialog(
    options: List<Pair<String, String>>,
    chosen: String?,
    onChoose: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val anyLabel = stringResource(R.string.any)
    ListDialog(onDismiss = onDismiss) {
        items(listOf<Pair<String?, String>>(null to anyLabel) + options) { (value, label) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .fillParentMaxWidth()
                        .clickable {
                            onChoose(value)
                            onDismiss()
                        }.padding(horizontal = 24.dp, vertical = 14.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (value == chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (value == chosen) {
                    Icon(
                        painter = painterResource(R.drawable.done),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun StationRow(
    station: RadioStation,
    isActive: Boolean,
    isPlaying: Boolean,
    isKept: Boolean,
    onKeepClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ListItem(
        title = station.name,
        subtitle = station.detail,
        isActive = isActive,
        thumbnailContent = {
            Box(Modifier.size(ListThumbnailSize)) {
                val shape = RoundedCornerShape(ThumbnailCornerRadius)
                StationArtwork(
                    iconUrl = station.iconUrl,
                    modifier = Modifier.fillMaxSize().clip(shape),
                )
                // Only for the sign that it is loading or playing.
                if (isActive) {
                    ItemThumbnail(
                        thumbnailUrl = null,
                        isActive = true,
                        isPlaying = isPlaying,
                        shape = shape,
                    )
                }
            }
        },
        trailingContent = {
            IconButton(onClick = onKeepClick, onLongClick = {}) {
                Icon(
                    painter = painterResource(if (isKept) R.drawable.favorite else R.drawable.favorite_border),
                    contentDescription = stringResource(if (isKept) R.string.remove_station else R.string.keep_station),
                    tint = if (isKept) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        modifier = modifier,
    )
}
