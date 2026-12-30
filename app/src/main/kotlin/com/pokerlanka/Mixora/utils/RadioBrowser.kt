/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.utils

import com.pokerlanka.mixora.models.RadioStation
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

data class RadioQuery(
    val name: String = "",
    val genre: String? = null,
    val language: String? = null,
    val countryCode: String? = null,
)

/** The open station directory at radio-browser.info. It is run by volunteers on several servers. */
@Singleton
class RadioBrowser
@Inject
constructor() {
    private class Answer(
        val stations: List<RadioStation>,
    ) {
        private val storedAt = TimeSource.Monotonic.markNow()

        val isFresh: Boolean
            get() = storedAt.elapsedNow() < MaxAge
    }

    private val answers = ConcurrentHashMap<RadioQuery, Answer>()

    private val json =
        Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
        }

    private val client by lazy {
        HttpClient(OkHttp) {
            engine {
                config {
                    connectTimeout(10, TimeUnit.SECONDS)
                    readTimeout(20, TimeUnit.SECONDS)
                }
            }
        }
    }

    /** What is here already, without a request. */
    fun cached(query: RadioQuery): List<RadioStation>? = answers[query]?.takeIf { it.isFresh }?.stations

    suspend fun stations(query: RadioQuery): Result<List<RadioStation>> {
        cached(query)?.let { return Result.success(it) }
        return try {
            val stations = askServers(query)
            answers.values.removeAll { !it.isFresh }
            answers[query] = Answer(stations)
            Result.success(stations)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** A server that is slow to answer is not waited for alone: the next one is asked as well. */
    private suspend fun askServers(query: RadioQuery): List<RadioStation> =
        coroutineScope {
            val replies = Channel<Result<List<RadioStation>>>(Channel.UNLIMITED)
            val requests = mutableListOf<Job>()
            var failure: Throwable? = null

            for (server in Servers) {
                requests += launch { replies.send(ask(server, query)) }
                val reply = withTimeoutOrNull(NextServerDelay) { replies.receive() } ?: continue
                reply.getOrNull()?.let {
                    coroutineContext.cancelChildren()
                    return@coroutineScope it
                }
                failure = reply.exceptionOrNull()
            }
            launch {
                requests.joinAll()
                replies.close()
            }
            for (reply in replies) {
                reply.getOrNull()?.let {
                    coroutineContext.cancelChildren()
                    return@coroutineScope it
                }
                failure = reply.exceptionOrNull()
            }
            throw failure ?: IOException("No station server answered")
        }

    private suspend fun ask(
        server: String,
        query: RadioQuery,
    ): Result<List<RadioStation>> =
        try {
            withContext(Dispatchers.IO) {
                val response =
                    client.get("https://$server.api.radio-browser.info/json/stations/search") {
                        header(HttpHeaders.UserAgent, "AndroidRadio/1.0")
                        parameter("hidebroken", true)
                        parameter("order", "clickcount")
                        parameter("reverse", true)
                        parameter("limit", STATION_LIMIT)
                        query.name.takeIf { it.isNotBlank() }?.let { parameter("name", it) }
                        query.genre?.let { parameter("tag", it) }
                        query.language?.let { parameter("language", it) }
                        query.countryCode?.let { parameter("countrycode", it) }
                    }
                if (!response.status.isSuccess()) throw IOException("Station server answered ${response.status}")
                Result.success(
                    json
                        .decodeFromString<List<DirectoryEntry>>(response.bodyAsText())
                        .toStations(query),
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    private companion object {
        val Servers = listOf("de2", "fi1", "de1", "all")
        const val STATION_LIMIT = 100
        val NextServerDelay = 4.seconds
        val MaxAge = 10.minutes
    }
}

@Serializable
internal data class DirectoryEntry(
    val name: String = "",
    @SerialName("url_resolved") val streamUrl: String = "",
    val homepage: String = "",
    val codec: String = "",
    val bitrate: Int = 0,
    val hls: Int = 0,
    val favicon: String = "",
    val country: String = "",
    @SerialName("countrycode") val countryCode: String = "",
    val language: String = "",
) {
    /** False for HLS playlists as well: they need a module the app does not have. */
    val isPlayable: Boolean
        get() =
            name.isNotBlank() &&
                hls == 0 &&
                streamUrl.startsWith("http") &&
                !streamUrl.substringBefore('?').endsWith(".m3u8", ignoreCase = true)

    /** Two entries that share one of these are the same station. */
    fun identities(): List<String> =
        listOfNotNull(
            streamKey(streamUrl),
            homepage.host()?.let { "$countryCode ${name.lettersAndDigits()} $it" },
        )

    fun completedBy(other: DirectoryEntry) =
        copy(
            homepage = homepage.ifBlank { other.homepage },
            favicon = favicon.ifBlank { other.favicon },
            language = language.ifBlank { other.language },
        )

    fun toStation(): RadioStation =
        LankanStations.byStream(streamUrl)
            ?: LankanStations.byName(name).takeIf { countryCode == LankanStations.COUNTRY_CODE }
            ?: RadioStation(
                streamUrl = streamUrl,
                name = name.trim(),
                detail = stationDetail(codec, bitrate, country, language.substringBefore(',')),
                iconUrl = favicon.takeIf { it.startsWith("http") } ?: siteIconUrl(homepage),
            )
}

/** The directory is filled in by anyone, so one station can be in it several times, each time half described. */
internal fun List<DirectoryEntry>.toStations(query: RadioQuery): List<RadioStation> {
    val merged = mutableListOf<DirectoryEntry>()
    val positions = HashMap<String, Int>()
    for (entry in this) {
        if (!entry.isPlayable) continue
        val identities = entry.identities()
        val known = identities.firstNotNullOfOrNull(positions::get)
        if (known == null) merged += entry else merged[known] = merged[known].completedBy(entry)
        identities.forEach { positions.putIfAbsent(it, known ?: merged.lastIndex) }
    }
    return (LankanStations.find(query) + merged.map { it.toStation() }).distinctBy { it.streamUrl }
}

internal fun stationDetail(
    codec: String,
    bitrate: Int,
    country: String,
    language: String,
): String {
    val knownCodec = codec.takeUnless { it.isBlank() || it.equals("UNKNOWN", ignoreCase = true) }
    val quality = listOfNotNull(knownCodec, "$bitrate kbps".takeIf { bitrate > 0 }).joinToString(" ")
    val spokenLanguage = language.trim().replaceFirstChar { it.uppercase() }
    return listOf(quality, country.trim(), spokenLanguage).filter { it.isNotEmpty() }.joinToString(" • ")
}

private val AddedTimestamp = Regex("[?&]\\d{10,13}$")

/** The same for addresses that differ only in what servers ignore: a timestamp, or how the first stream is named. */
internal fun streamKey(streamUrl: String): String =
    streamUrl
        .substringAfter("://")
        .replace(AddedTimestamp, "")
        .substringBefore(';')
        .trimEnd('/')
        .removeSuffix("/stream/1")
        .lowercase()

internal fun String.lettersAndDigits(): String = lowercase().filter(Char::isLetterOrDigit)

private fun String.host(): String? =
    substringAfter("://", "")
        .substringBefore('/')
        .substringBefore(':')
        .lowercase()
        .takeIf { '.' in it }

/** Pages about a station rather than of it: their icon says nothing about the station. */
private val SharedSites =
    listOf(
        "facebook.com", "instagram.com", "youtube.com", "twitter.com", "x.com", "blogspot.com", "zeno.fm",
        "tunein.com", "mytuner-radio.com", "onlineradiofm.in", "radio.net", "streema.com", "onlineradiobox.com",
    )

/** The icon of the station's own site, for a station without a logo. */
private fun siteIconUrl(homepage: String): String? =
    homepage
        .host()
        ?.takeUnless { host -> SharedSites.any { host == it || host.endsWith(".$it") } }
        ?.let { "https://www.google.com/s2/favicons?domain=$it&sz=128" }
