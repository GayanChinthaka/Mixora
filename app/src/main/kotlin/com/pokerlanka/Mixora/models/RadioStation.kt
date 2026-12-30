/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.models

import androidx.compose.runtime.Immutable
import com.pokerlanka.mixora.utils.LankanStations
import kotlinx.serialization.Serializable

/**
 * A live station. It plays from [streamUrl] itself, so its media id carries that address behind
 * [RADIO_ID_PREFIX]; everything that treats an id as a YouTube id has to leave these alone.
 */
@Immutable
@Serializable
data class RadioStation(
    val streamUrl: String,
    val name: String,
    /** Quality, country and language in one line. */
    val detail: String = "",
    val iconUrl: String? = null,
) {
    val mediaId: String
        get() = RADIO_ID_PREFIX + streamUrl

    fun toMediaMetadata() =
        MediaMetadata(
            id = mediaId,
            title = name,
            artists = listOf(MediaMetadata.Artist(id = null, name = detail)),
            duration = -1,
            thumbnailUrl = iconUrl,
        )
}

private const val RADIO_ID_PREFIX = "radio:"

val String.isRadioId: Boolean
    get() = startsWith(RADIO_ID_PREFIX)

/** The address a station plays from, or null when the id is a song's. */
val String.radioStreamUrl: String?
    get() = takeIf { isRadioId }?.removePrefix(RADIO_ID_PREFIX)

val MediaMetadata.isRadio: Boolean
    get() = id.isRadioId

fun MediaMetadata.toRadioStation(): RadioStation? =
    id.radioStreamUrl?.let { url ->
        LankanStations.byStream(url) ?: RadioStation(
            streamUrl = url,
            name = title,
            detail = artists.firstOrNull()?.name.orEmpty(),
            iconUrl = thumbnailUrl,
        )
    }
