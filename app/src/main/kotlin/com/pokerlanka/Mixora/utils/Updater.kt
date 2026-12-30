/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.utils

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.pokerlanka.mixora.BuildConfig
import com.pokerlanka.mixora.MainActivity
import com.pokerlanka.mixora.R
import com.pokerlanka.mixora.constants.CheckForUpdatesKey
import com.pokerlanka.mixora.constants.LastNotifiedUpdateTimeKey
import com.pokerlanka.mixora.constants.LastNotifiedUpdateVersionKey
import com.pokerlanka.mixora.constants.LastUpdateCheckTimeKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import timber.log.Timber
import java.util.concurrent.TimeUnit

data class ReleaseInfo(
    val tagName: String,
    val name: String,
    val body: String?,
    val publishedAt: String,
    val htmlUrl: String,
    /** Null while the release has no app file yet, or GitHub gives no checksum for it. */
    val apk: ReleaseApk? = null,
)

data class ReleaseApk(
    val url: String,
    val size: Long,
    val sha256: String,
)

object Updater {
    private const val GITHUB_REPO = "GayanChinthaka/Mixora"
    const val GITHUB_RELEASES_URL = "https://github.com/$GITHUB_REPO/releases"
    private const val UPDATE_NOTIFICATION_ID = 2026

    internal val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val semVerRegex =
        Regex("""(?i)\bv?(\d+)\.(\d+)\.(\d+)(?:-([0-9A-Za-z.-]+))?(?:\+[0-9A-Za-z.-]+)?\b""")

    private data class SemVer(
        val major: Int,
        val minor: Int,
        val patch: Int,
        val preRelease: List<String> = emptyList(),
    ) : Comparable<SemVer> {
        override fun compareTo(other: SemVer): Int {
            if (major != other.major) return major.compareTo(other.major)
            if (minor != other.minor) return minor.compareTo(other.minor)
            if (patch != other.patch) return patch.compareTo(other.patch)

            val thisIsStable = preRelease.isEmpty()
            val otherIsStable = other.preRelease.isEmpty()
            if (thisIsStable && !otherIsStable) return 1
            if (!thisIsStable && otherIsStable) return -1

            val maxIndex = minOf(preRelease.size, other.preRelease.size)
            for (i in 0 until maxIndex) {
                val c = preRelease[i].compareTo(other.preRelease[i])
                if (c != 0) return c
            }
            return preRelease.size.compareTo(other.preRelease.size)
        }
    }

    private fun parseSemVerOrNull(text: String): SemVer? {
        val match = semVerRegex.find(text) ?: return null
        val major = match.groupValues.getOrNull(1)?.toIntOrNull() ?: return null
        val minor = match.groupValues.getOrNull(2)?.toIntOrNull() ?: return null
        val patch = match.groupValues.getOrNull(3)?.toIntOrNull() ?: return null
        val preReleaseText = match.groupValues.getOrNull(4)?.takeIf { it.isNotBlank() }
        val preRelease = preReleaseText?.split('.')?.filter { it.isNotBlank() } ?: emptyList()
        return SemVer(major, minor, patch, preRelease)
    }

    fun isUpdateAvailable(latestVersion: String, currentVersion: String): Boolean {
        val latestSemVer = parseSemVerOrNull(latestVersion)
        val currentSemVer = parseSemVerOrNull(currentVersion)
        return if (latestSemVer != null && currentSemVer != null) {
            latestSemVer > currentSemVer
        } else {
            latestVersion.trim() != currentVersion.trim() && latestVersion.isNotBlank()
        }
    }

    suspend fun getLatestRelease(): Result<ReleaseInfo> = withContext(Dispatchers.IO) {
        var lastException: Exception? = null

        try {
            val request = Request.Builder()
                .url("https://api.github.com/repos/$GITHUB_REPO/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "Mixora-App")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body.string()
                    if (!body.isNullOrBlank()) {
                        val json = JSONObject(body)
                        val tagName = json.optString("tag_name")
                        val name = json.optString("name", tagName)
                        val releaseBody = json.optString("body")
                        val publishedAt = json.optString("published_at")
                        val htmlUrl = json.optString("html_url", GITHUB_RELEASES_URL)

                        var apk: ReleaseApk? = null
                        val assets = json.optJSONArray("assets")
                        if (assets != null) {
                            for (i in 0 until assets.length()) {
                                val asset = assets.getJSONObject(i)
                                val assetName = asset.optString("name")
                                if (assetName.endsWith(".apk", ignoreCase = true)) {
                                    val digest = asset.optString("digest")
                                    if (digest.startsWith("sha256:")) {
                                        apk = ReleaseApk(
                                            url = asset.getString("browser_download_url"),
                                            size = asset.getLong("size"),
                                            sha256 = digest.removePrefix("sha256:"),
                                        )
                                    }
                                    break
                                }
                            }
                        }

                        return@withContext Result.success(
                            ReleaseInfo(
                                tagName = tagName,
                                name = name,
                                body = releaseBody,
                                publishedAt = publishedAt,
                                htmlUrl = htmlUrl,
                                apk = apk,
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            lastException = e
        }

        Result.failure(lastException ?: Exception("Could not fetch latest release"))
    }

    suspend fun checkAutoUpdate(
        context: Context,
        force: Boolean = false,
        onNewVersionFound: ((String) -> Unit)? = null
    ): Result<ReleaseInfo?> = withContext(Dispatchers.IO) {
        try {
            val settings = context.dataStore.data.first()
            val isAutoCheckEnabled = settings[CheckForUpdatesKey] ?: true
            if (!isAutoCheckEnabled && !force) {
                Timber.d("Updater: Auto-check is disabled in settings")
                return@withContext Result.success(null)
            }

            val lastCheckTime = settings[LastUpdateCheckTimeKey] ?: 0L
            val minInterval = TimeUnit.MINUTES.toMillis(15)
            val now = System.currentTimeMillis()

            if (!force && (now - lastCheckTime < minInterval)) {
                Timber.d("Updater: Skipping check, checked recently (${(now - lastCheckTime) / 1000}s ago)")
                return@withContext Result.success(null)
            }

            Timber.i("Updater: Checking for updates from GitHub...")
            val result = getLatestRelease()
            context.safeDataStoreEdit { pref ->
                pref[LastUpdateCheckTimeKey] = now
            }

            result.fold(
                onSuccess = { release ->
                    Timber.i("Updater: Found latest release tag: ${release.tagName}, current: ${BuildConfig.VERSION_NAME}")
                    val isAvailable = isUpdateAvailable(release.tagName, BuildConfig.VERSION_NAME)
                    if (isAvailable) {
                        Timber.i("Updater: New update is available: ${release.tagName}")
                        onNewVersionFound?.invoke(release.tagName)
                        
                        val lastNotifiedVersion = settings[LastNotifiedUpdateVersionKey]
                        val lastNotifiedTime = settings[LastNotifiedUpdateTimeKey] ?: 0L
                        val notifyCooldown = TimeUnit.HOURS.toMillis(12)
                        val shouldNotify = force || (lastNotifiedVersion != release.tagName) || (now - lastNotifiedTime > notifyCooldown)

                        if (shouldNotify) {
                            Timber.i("Updater: Triggering update notification for ${release.tagName}")
                            showUpdateNotification(context, release)
                            context.safeDataStoreEdit { pref ->
                                pref[LastNotifiedUpdateVersionKey] = release.tagName
                                pref[LastNotifiedUpdateTimeKey] = now
                            }
                        } else {
                            Timber.d("Updater: Notification was recently shown for this release")
                        }
                    } else {
                        Timber.i("Updater: App is up to date (${BuildConfig.VERSION_NAME})")
                    }
                    Result.success(if (isAvailable) release else null)
                },
                onFailure = { error ->
                    Timber.w(error, "Updater: Failed to check for updates automatically")
                    Result.failure(error)
                }
            )
        } catch (e: Exception) {
            Timber.e(e, "Updater: Error in checkAutoUpdate")
            Result.failure(e)
        }
    }

    private fun showUpdateNotification(context: Context, release: ReleaseInfo) {
        notify(
            context = context,
            title = context.getString(R.string.update_available_title),
            text = "Mixora ${release.tagName} is available. Tap to view and update.",
            openIntent = Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_UPDATES),
        )
    }

    /** The app closes when it is replaced, so this is the way back in. */
    fun showUpdatedNotification(context: Context) {
        notify(
            context = context,
            title = context.getString(R.string.updated_title, BuildConfig.VERSION_NAME),
            text = context.getString(R.string.updated_desc),
            openIntent = Intent(context, MainActivity::class.java),
        )
    }

    private fun notify(context: Context, title: String, text: String, openIntent: Intent) {
        val channel = NotificationChannel(
            "updates",
            context.getString(R.string.update_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.update_channel_desc)
            enableLights(true)
            enableVibration(true)
        }
        NotificationManagerCompat.from(context).createNotificationChannel(channel)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                Timber.w("Updater: POST_NOTIFICATIONS permission not granted; cannot display notification")
                return
            }
        }

        openIntent.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, "updates")
            .setSmallIcon(R.drawable.small_icon)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(UPDATE_NOTIFICATION_ID, notification)
        }.onFailure {
            Timber.w(it, "Updater: Failed to post update notification")
        }
    }
}
