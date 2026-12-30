/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.pokerlanka.mixora.R
import com.pokerlanka.mixora.constants.AiApiKeyKey
import com.pokerlanka.mixora.constants.AiCustomEndpointKey
import com.pokerlanka.mixora.constants.AiCustomModelKey
import com.pokerlanka.mixora.constants.AiProvider
import com.pokerlanka.mixora.constants.AiProviderKey
import com.pokerlanka.mixora.constants.AiRomanizationEnabledKey
import com.pokerlanka.mixora.constants.AiSelectedModelKey
import com.pokerlanka.mixora.constants.DEFAULT_LYRICS_TEXT_SIZE
import com.pokerlanka.mixora.constants.EnableLrcLibKey
import com.pokerlanka.mixora.constants.EnablePaxsenixKey
import com.pokerlanka.mixora.constants.EnableDuckDuckGoKey
import com.pokerlanka.mixora.constants.LyricsClickKey
import com.pokerlanka.mixora.constants.LyricsProviderOrderKey
import com.pokerlanka.mixora.constants.LyricsScrollKey
import com.pokerlanka.mixora.constants.LyricsTextPositionKey
import com.pokerlanka.mixora.constants.LyricsTextSizeKey
import com.pokerlanka.mixora.lyrics.LyricsProviderRegistry
import com.pokerlanka.mixora.ui.component.DefaultDialog
import com.pokerlanka.mixora.ui.component.DraggableLyricsProviderItem
import com.pokerlanka.mixora.ui.component.DraggableLyricsProviderList
import com.pokerlanka.mixora.ui.component.EnumDialog
import com.pokerlanka.mixora.ui.component.Material3SettingsGroup
import com.pokerlanka.mixora.ui.component.RomanizationSetupDialog
import com.pokerlanka.mixora.utils.rememberEnumPreference
import com.pokerlanka.mixora.utils.rememberPreference
import kotlin.math.roundToInt

enum class LyricsPosition {
    LEFT,
    CENTER,
    RIGHT,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsSettings(
    navController: NavController,
) {
    val (enableLrclib, onEnableLrclibChange) = rememberPreference(key = EnableLrcLibKey, defaultValue = true)
    val (enablePaxsenix, onEnablePaxsenixChange) = rememberPreference(key = EnablePaxsenixKey, defaultValue = true)
    val (enableDuckDuckGo, onEnableDuckDuckGoChange) = rememberPreference(key = EnableDuckDuckGoKey, defaultValue = true)
    val (lyricsProviderOrder, onLyricsProviderOrderChange) = rememberPreference(
        key = LyricsProviderOrderKey,
        defaultValue = LyricsProviderRegistry.serializeProviderOrder(LyricsProviderRegistry.getDefaultProviderOrder())
    )

    val (lyricsPosition, onLyricsPositionChange) =
        rememberEnumPreference(
            LyricsTextPositionKey,
            defaultValue = LyricsPosition.CENTER,
        )
    val (lyricsClick, onLyricsClickChange) = rememberPreference(LyricsClickKey, defaultValue = true)
    val (lyricsScroll, onLyricsScrollChange) =
        rememberPreference(
            LyricsScrollKey,
            defaultValue = true,
        )

    val (aiRomanizationEnabled, onAiRomanizationEnabledChange) =
        rememberPreference(AiRomanizationEnabledKey, defaultValue = false)

    // Mirrors AiServiceConfig.canCallApi plus the model check in AiTextService.complete, so the
    // switch is offered exactly when a romanization request could actually succeed. Without this
    // the toggle could be turned on against no provider and then silently do nothing.
    val aiProvider by rememberEnumPreference(AiProviderKey, AiProvider.NONE)
    val (aiApiKey, _) = rememberPreference(AiApiKeyKey, defaultValue = "")
    val (aiCustomEndpoint, _) = rememberPreference(AiCustomEndpointKey, defaultValue = "")
    val (aiSelectedModel, _) = rememberPreference(AiSelectedModelKey, defaultValue = "")
    val (aiCustomModel, _) = rememberPreference(AiCustomModelKey, defaultValue = "")
    val aiModel = if (aiProvider == AiProvider.CUSTOM) aiCustomModel else aiSelectedModel
    val aiConfigured =
        aiProvider != AiProvider.NONE &&
            aiApiKey.isNotBlank() &&
            aiModel.isNotBlank() &&
            (aiProvider != AiProvider.CUSTOM || aiCustomEndpoint.isNotBlank())
    var showRomanizationSetupDialog by rememberSaveable { mutableStateOf(false) }
    val (lyricsTextSize, onLyricsTextSizeChange) = rememberPreference(LyricsTextSizeKey, defaultValue = DEFAULT_LYRICS_TEXT_SIZE)

    var showLyricsTextSizeDialog by remember { mutableStateOf(false) }
    var showLyricsPositionDialog by remember { mutableStateOf(false) }
    var showProviderDialog by rememberSaveable { mutableStateOf(false) }

    val providerDisplayNames =
        mapOf(
            "Paxsenix" to "Paxsenix",
            "LrcLib" to "LrcLib",
            "YouTubeSubtitle" to "YouTube Subtitles",
            "YouTube" to "YouTube Music",
            "DuckDuckGo" to "DuckDuckGo",
        )

    if (showRomanizationSetupDialog) {
        RomanizationSetupDialog(
            onDismiss = { showRomanizationSetupDialog = false },
            onSetUp = {
                showRomanizationSetupDialog = false
                navController.navigate("settings/ai_integration")
            },
        )
    }

    if (showProviderDialog) {
        val defaultOrder = LyricsProviderRegistry.getDefaultProviderOrder()
        val currentOrder = LyricsProviderRegistry.deserializeProviderOrder(lyricsProviderOrder)
        val normalizedOrder = currentOrder.filter { it in defaultOrder } +
            defaultOrder.filter { it !in currentOrder }

        val toggleableProviders = listOf("LrcLib", "Paxsenix", "DuckDuckGo")

        val isProviderEnabled: (String) -> Boolean = { id ->
            when (id) {
                "Paxsenix" -> enablePaxsenix
                "LrcLib" -> enableLrclib
                "DuckDuckGo" -> enableDuckDuckGo
                else -> true
            }
        }
        val setProviderEnabled: (String, Boolean) -> Unit = { id, value ->
            when (id) {
                "Paxsenix" -> onEnablePaxsenixChange(value)
                "LrcLib" -> onEnableLrclibChange(value)
                "DuckDuckGo" -> onEnableDuckDuckGoChange(value)
                else -> Unit
            }
        }

        val providerDescriptions =
            mapOf(
                "Paxsenix" to stringResource(R.string.enable_paxsenix_desc),
                "LrcLib" to stringResource(R.string.enable_lrclib_desc),
                "DuckDuckGo" to stringResource(R.string.enable_duckduckgo_desc),
            )
        val lyricsIcon = painterResource(R.drawable.lyrics)
        val draggableItems = remember { mutableStateListOf<DraggableLyricsProviderItem>() }

        LaunchedEffect(
            normalizedOrder,
            enablePaxsenix,
            enableLrclib,
            enableDuckDuckGo,
            aiConfigured,
        ) {
            val ordered = normalizedOrder.filter { it in toggleableProviders } +
                toggleableProviders.filter { it !in normalizedOrder }
            draggableItems.clear()
            draggableItems.addAll(
                ordered.mapNotNull { providerName ->
                    LyricsProviderRegistry.getProviderByName(providerName) ?: return@mapNotNull null
                    DraggableLyricsProviderItem(
                        id = providerName,
                        name = providerDisplayNames[providerName] ?: providerName,
                        icon = lyricsIcon,
                        enabled = isProviderEnabled(providerName),
                        description = providerDescriptions[providerName],
                    )
                },
            )
        }

        AlertDialog(
            // Keep the dialog inset from the screen edges; the tall draggable list otherwise
            // stretches it nearly full width and it stops reading as a dialog.
            modifier = Modifier.padding(horizontal = 24.dp),
            onDismissRequest = { showProviderDialog = false },
            title = { Text(stringResource(R.string.lyrics_provider_selection)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp),
                ) {
                    Text(
                        stringResource(R.string.lyrics_provider_priority_desc),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(bottom = 8.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    DraggableLyricsProviderList(
                        items = draggableItems,
                        onItemsReordered = { reorderedItems ->
                            // Providers without a switch keep their existing relative order and
                            // stay after the toggleable ones, matching the previous behaviour.
                            val reordered = reorderedItems.map { it.id }
                            val rest = normalizedOrder.filter { it !in toggleableProviders }
                            onLyricsProviderOrderChange(
                                LyricsProviderRegistry.serializeProviderOrder(reordered + rest),
                            )
                        },
                        onToggle = setProviderEnabled,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                    Text(
                        text = stringResource(R.string.youtube_music_lyrics_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showProviderDialog = false },
                ) {
                    Text(stringResource(R.string.close))
                }
            },
        )
    }

    if (showLyricsPositionDialog) {
        EnumDialog(
            onDismiss = { showLyricsPositionDialog = false },
            onSelect = {
                onLyricsPositionChange(it)
                showLyricsPositionDialog = false
            },
            title = stringResource(R.string.lyrics_text_position),
            current = lyricsPosition,
            values = LyricsPosition.values().toList(),
            valueText = {
                when (it) {
                    LyricsPosition.LEFT -> stringResource(R.string.left)
                    LyricsPosition.CENTER -> stringResource(R.string.center)
                    LyricsPosition.RIGHT -> stringResource(R.string.right)
                }
            },
        )
    }

    if (showLyricsTextSizeDialog) {
        var tempTextSize by remember { mutableFloatStateOf(lyricsTextSize) }

        DefaultDialog(
            onDismiss = {
                tempTextSize = lyricsTextSize
                showLyricsTextSizeDialog = false
            },
            buttons = {
                TextButton(
                    onClick = {
                        tempTextSize = DEFAULT_LYRICS_TEXT_SIZE
                    },
                ) {
                    Text(stringResource(R.string.reset))
                }

                Spacer(modifier = Modifier.weight(1f))

                TextButton(
                    onClick = {
                        tempTextSize = lyricsTextSize
                        showLyricsTextSizeDialog = false
                    },
                ) {
                    Text(stringResource(android.R.string.cancel))
                }
                TextButton(
                    onClick = {
                        onLyricsTextSizeChange(tempTextSize)
                        showLyricsTextSizeDialog = false
                    },
                ) {
                    Text(stringResource(android.R.string.ok))
                }
            },
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.lyrics_text_size),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(bottom = 16.dp),
                )

                Text(
                    text = "${tempTextSize.roundToInt()} sp",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(bottom = 16.dp),
                )

                Slider(
                    value = tempTextSize,
                    onValueChange = { tempTextSize = it },
                    valueRange = 12f..48f,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    val setRomanization: (Boolean) -> Unit = { enabled ->
        if (aiConfigured) onAiRomanizationEnabledChange(enabled) else showRomanizationSetupDialog = true
    }

    SettingsPage(stringResource(R.string.lyrics), navController) {
        Material3SettingsGroup(
            items =
                listOf(
                    linkItem(
                        icon = R.drawable.lyrics,
                        title = stringResource(R.string.lyrics_provider_selection),
                        description = stringResource(R.string.lyrics_providers_desc),
                        onClick = { showProviderDialog = true },
                    ),
                ),
        )

        Material3SettingsGroup(
            title = stringResource(R.string.lyrics_romanization),
            items =
                listOf(
                    switchItem(
                        icon = R.drawable.language_korean_latin,
                        title = stringResource(R.string.lyrics_romanization),
                        description =
                            stringResource(
                                if (aiConfigured) R.string.romanization_ai_enable_desc else R.string.romanization_requires_ai,
                            ),
                        // Off without a provider, even if the stored choice is on: it cannot run.
                        checked = aiRomanizationEnabled && aiConfigured,
                        onCheckedChange = setRomanization,
                    ),
                    linkItem(
                        icon = R.drawable.discover_tune,
                        title = stringResource(R.string.ai_integration),
                        description = stringResource(R.string.ai_integration_desc),
                        onClick = { navController.navigate("settings/ai_integration") },
                    ),
                ),
        )

        Material3SettingsGroup(
            title = stringResource(R.string.lyrics_display),
            items =
                listOf(
                    linkItem(
                        icon = R.drawable.lyrics,
                        title = stringResource(R.string.lyrics_text_size),
                        description = "${lyricsTextSize.roundToInt()} sp",
                        onClick = { showLyricsTextSizeDialog = true },
                    ),
                    linkItem(
                        icon = R.drawable.lyrics,
                        title = stringResource(R.string.lyrics_text_position),
                        description =
                            stringResource(
                                when (lyricsPosition) {
                                    LyricsPosition.LEFT -> R.string.left
                                    LyricsPosition.CENTER -> R.string.center
                                    LyricsPosition.RIGHT -> R.string.right
                                },
                            ),
                        onClick = { showLyricsPositionDialog = true },
                    ),
                    switchItem(
                        icon = R.drawable.lyrics,
                        title = stringResource(R.string.lyrics_click_change),
                        checked = lyricsClick,
                        onCheckedChange = onLyricsClickChange,
                    ),
                    switchItem(
                        icon = R.drawable.lyrics,
                        title = stringResource(R.string.lyrics_auto_scroll),
                        checked = lyricsScroll,
                        onCheckedChange = onLyricsScrollChange,
                    ),
                ),
        )
    }
}
