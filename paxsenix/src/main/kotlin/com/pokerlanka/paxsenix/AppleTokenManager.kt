package com.pokerlanka.paxsenix

import android.content.SharedPreferences
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import timber.log.Timber
import java.util.Base64

private const val TOKEN_KEY = "apple_music_token"
private const val TOKEN_REQUEST_TIMEOUT_MS = 60_000L
private const val EXPIRY_MARGIN_SECONDS = 3600L

/**
 * Supplies the public token the Apple Music web player uses.
 *
 * Apple replaces it every few weeks and it can only be read out of a script of several megabytes, so
 * it is kept on disk until it expires. The download runs in its own scope because it can outlast the
 * time a single lyrics lookup is given: that lookup may give up, but the next one finds the token.
 */
internal class AppleTokenManager(
    private val httpClient: HttpClient,
    private val preferences: SharedPreferences,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private var pending: Deferred<String>? = null

    @Volatile
    private var cachedToken: String? = preferences.getString(TOKEN_KEY, null)

    suspend fun getToken(): String {
        val request = mutex.withLock {
            cachedToken?.takeIf { isTokenValid(it) }?.let { return it }
            pending?.takeIf { it.isActive } ?: scope.async { fetchToken() }.also { pending = it }
        }
        return request.await()
    }

    fun clearToken() {
        cachedToken = null
        preferences.edit().remove(TOKEN_KEY).apply()
        Timber.d("Cleared cached Apple Music token")
    }

    private suspend fun fetchToken(): String {
        val mainPage = httpClient.get("https://beta.music.apple.com").bodyAsText()
        val scriptPath = SCRIPT_REGEX.find(mainPage)?.value
            ?: throw IllegalStateException("Could not find index JS URL")

        val script = httpClient.get("https://beta.music.apple.com$scriptPath") {
            timeout { requestTimeoutMillis = TOKEN_REQUEST_TIMEOUT_MS }
        }.bodyAsText()
        val token = TOKEN_REGEX.find(script)?.value
            ?: throw IllegalStateException("Could not find token")

        cachedToken = token
        preferences.edit().putString(TOKEN_KEY, token).apply()
        Timber.d("Fetched new Apple Music token")
        return token
    }

    private companion object {
        val SCRIPT_REGEX = Regex("""/assets/index~[^/]+\.js""")
        val TOKEN_REGEX = Regex("""eyJ[A-Za-z0-9\-_=]+\.[A-Za-z0-9\-_=]+\.[A-Za-z0-9\-_=]+""")
    }
}

/** Whether the JWT [token] is still good for at least [EXPIRY_MARGIN_SECONDS]. */
internal fun isTokenValid(
    token: String,
    nowSeconds: Long = System.currentTimeMillis() / 1000,
): Boolean = runCatching {
    val payload = String(Base64.getUrlDecoder().decode(token.split(".")[1]))
    val expiry = Json.parseToJsonElement(payload).jsonObject["exp"]?.jsonPrimitive?.longOrNull
    expiry != null && expiry - EXPIRY_MARGIN_SECONDS > nowSeconds
}.getOrDefault(false)
