/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.utils

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pokerlanka.mixora.constants.KeptRadioStationsKey
import com.pokerlanka.mixora.models.RadioStation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val stationJson = Json { ignoreUnknownKeys = true }

private fun decodeStations(saved: String?): List<RadioStation> =
    saved
        ?.let { runCatching { stationJson.decodeFromString<List<RadioStation>>(it) }.getOrNull() }
        .orEmpty()
        // One kept before the app knew it had perhaps no logo, and another address of the same stream.
        .map { LankanStations.byStream(it.streamUrl) ?: it }
        .distinctBy { it.streamUrl }

/** The stations the user keeps, newest first. */
val Context.keptStations: Flow<List<RadioStation>>
    get() =
        dataStore.data
            .map { it[KeptRadioStationsKey] }
            .distinctUntilChanged()
            .map(::decodeStations)

suspend fun Context.toggleKeptStation(station: RadioStation) {
    safeDataStoreEdit { settings ->
        val stations = decodeStations(settings[KeptRadioStationsKey])
        val others = stations.filterNot { it.streamUrl == station.streamUrl }
        settings[KeptRadioStationsKey] =
            stationJson.encodeToString(if (others.size < stations.size) others else listOf(station) + others)
    }
}

@Composable
fun rememberKeptStations(): State<List<RadioStation>> {
    val context = LocalContext.current
    return remember(context) { context.keptStations }.collectAsStateWithLifecycle(emptyList())
}
