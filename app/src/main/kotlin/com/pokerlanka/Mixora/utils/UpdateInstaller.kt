/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.utils

import android.app.ActivityManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.annotation.StringRes
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import com.pokerlanka.mixora.BuildConfig
import com.pokerlanka.mixora.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Request
import timber.log.Timber
import java.io.File
import java.io.IOException
import java.security.MessageDigest

sealed interface UpdateState {
    data object Idle : UpdateState

    data class Downloading(
        val percent: Int,
    ) : UpdateState

    /** The checked file is here and waits for the user. */
    data object Ready : UpdateState

    data object Installing : UpdateState

    data class Failed(
        @param:StringRes val message: Int,
    ) : UpdateState
}

/** Fetches a new version inside the app, checks it, and hands it to Android's own installer. */
object UpdateInstaller {
    private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    private const val PART_SUFFIX = ".part"

    /** It outlives the update page, so leaving the page does not stop the download. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    @Volatile
    private var download: Call? = null

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state = _state.asStateFlow()

    private fun updateDir(context: Context) = File(context.cacheDir, "update")

    private fun apkFile(
        context: Context,
        release: ReleaseInfo,
    ) = File(updateDir(context), "${release.tagName}.apk")

    /** Downloads [apk] unless it is here already, then installs it. */
    fun start(
        context: Context,
        release: ReleaseInfo,
        apk: ReleaseApk,
    ) {
        if (job?.isActive == true) return
        val appContext = context.applicationContext
        job =
            scope.launch {
                val file = apkFile(appContext, release)
                try {
                    if (!file.hasSha256(apk.sha256)) {
                        _state.value = UpdateState.Downloading(0)
                        download(apk, file)
                    }
                } catch (e: Exception) {
                    // Cancelling closes the connection, which arrives here as an IOException.
                    if (isActive) {
                        Timber.w(e, "Could not download ${release.tagName}")
                        _state.value = UpdateState.Failed(R.string.update_download_failed)
                    } else {
                        _state.value = UpdateState.Idle
                    }
                    return@launch
                }
                // Android does not let an app in the background open the installer.
                if (isInForeground()) install(appContext, file) else _state.value = UpdateState.Ready
            }
    }

    fun cancelDownload() {
        job?.cancel()
        download?.cancel()
    }

    /** Offers a file that was fetched earlier but not installed. */
    suspend fun findDownloaded(
        context: Context,
        release: ReleaseInfo,
        apk: ReleaseApk,
    ) = withContext(Dispatchers.IO) {
        if (apkFile(context, release).hasSha256(apk.sha256)) {
            _state.compareAndSet(UpdateState.Idle, UpdateState.Ready)
        }
    }

    /** The file has no use once its version runs, and neither has a download that was cut off. */
    fun deleteLeftovers(context: Context) {
        updateDir(context)
            .listFiles()
            ?.filter {
                it.name.endsWith(PART_SUFFIX) ||
                    !Updater.isUpdateAvailable(it.nameWithoutExtension, BuildConfig.VERSION_NAME)
            }?.forEach { it.delete() }
    }

    private suspend fun download(
        apk: ReleaseApk,
        file: File,
    ) {
        val dir = file.parentFile!!
        dir.deleteRecursively()
        dir.mkdirs()
        val part = File(dir, file.name + PART_SUFFIX)
        val digest = MessageDigest.getInstance("SHA-256")

        val call = Updater.httpClient.newCall(Request.Builder().url(apk.url).build())
        download = call
        currentCoroutineContext().ensureActive()
        call.execute().use { response ->
            if (!response.isSuccessful) throw IOException("The server answered ${response.code}")
            val input = response.body.byteStream()
            part.outputStream().use { output ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var received = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    currentCoroutineContext().ensureActive()
                    received += count
                    if (received > apk.size) throw IOException("The file is larger than the release says")
                    output.write(buffer, 0, count)
                    digest.update(buffer, 0, count)
                    _state.value = UpdateState.Downloading((received * 100 / apk.size).toInt())
                }
            }
        }
        if (digest.hex() != apk.sha256) {
            part.delete()
            throw IOException("The file does not match its checksum")
        }
        if (!part.renameTo(file)) throw IOException("Could not keep the file")
    }

    private fun install(
        context: Context,
        file: File,
    ) {
        _state.value = UpdateState.Installing
        try {
            commitSession(context, file)
        } catch (e: Exception) {
            Timber.w(e, "Could not start an install session")
            openInstaller(context, file)
        }
    }

    private fun commitSession(
        context: Context,
        file: File,
    ) {
        val installer = context.packageManager.packageInstaller
        installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } }

        val params =
            PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setSize(file.length())
                // A debug build has an id of its own, so there the release goes in beside it.
                if (!BuildConfig.DEBUG) setAppPackageName(context.packageName)
                // Android still asks the first time; after that Mixora is its own installer.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                }
            }
        val sessionId = installer.createSession(params)
        try {
            installer.openSession(sessionId).use { session ->
                session.openWrite("mixora", 0, file.length()).use { output ->
                    file.inputStream().use { it.copyTo(output) }
                    session.fsync(output)
                }
                val result =
                    Intent(context, UpdateReceiver::class.java)
                        .setAction(UpdateReceiver.ACTION_INSTALL_RESULT)
                        .putExtra(UpdateReceiver.EXTRA_FILE, file.path)
                // The system writes its answer into this intent, so it has to stay mutable.
                val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                session.commit(
                    PendingIntent
                        .getBroadcast(context, sessionId, result, PendingIntent.FLAG_UPDATE_CURRENT or mutable)
                        .intentSender,
                )
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(sessionId) }
            throw e
        }
    }

    internal fun onInstallResult(
        context: Context,
        result: Intent,
    ) {
        val file = result.getStringExtra(UpdateReceiver.EXTRA_FILE)?.let(::File) ?: return
        val status = result.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        if (status > PackageInstaller.STATUS_SUCCESS) {
            Timber.w("Install answered $status: ${result.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)}")
        }
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                _state.value = UpdateState.Ready
                val question = IntentCompat.getParcelableExtra(result, Intent.EXTRA_INTENT, Intent::class.java)
                val isAsked =
                    question != null &&
                        runCatching {
                            context.startActivity(question.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }.isSuccess
                if (!isAsked) openInstaller(context, file)
            }
            // Only a debug build is still here to see this: it has installed the release beside itself.
            PackageInstaller.STATUS_SUCCESS -> {
                file.delete()
                _state.value = UpdateState.Idle
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> _state.value = UpdateState.Ready
            PackageInstaller.STATUS_FAILURE_STORAGE ->
                _state.value = UpdateState.Failed(R.string.update_no_space)
            PackageInstaller.STATUS_FAILURE_CONFLICT,
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE,
            PackageInstaller.STATUS_FAILURE_INVALID,
            -> _state.value = UpdateState.Failed(R.string.update_refused)
            // Some phone makers block install sessions, but not their own installer window.
            else -> openInstaller(context, file)
        }
    }

    private fun openInstaller(
        context: Context,
        file: File,
    ) {
        _state.value =
            try {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)
                context.startActivity(
                    Intent(Intent.ACTION_VIEW)
                        .setDataAndType(uri, APK_MIME_TYPE)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                UpdateState.Ready
            } catch (e: Exception) {
                Timber.w(e, "Could not open the installer")
                UpdateState.Failed(R.string.update_refused)
            }
    }

    private fun isInForeground(): Boolean {
        val process = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(process)
        return process.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
    }

    private fun File.hasSha256(expected: String): Boolean {
        if (!isFile) return false
        val digest = MessageDigest.getInstance("SHA-256")
        inputStream().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.hex() == expected
    }

    private fun MessageDigest.hex() = digest().joinToString("") { "%02x".format(it) }
}

/** Hears how an install went, and wakes up once the new version is in. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        when (intent.action) {
            ACTION_INSTALL_RESULT -> UpdateInstaller.onInstallResult(context, intent)
            // The app closes when it is replaced. App.onCreate has deleted the file by now or is about to.
            Intent.ACTION_MY_PACKAGE_REPLACED ->
                if (context.isOwnInstaller()) Updater.showUpdatedNotification(context)
        }
    }

    /** False after an install from a computer or a file manager, which needs no word from the app. */
    private fun Context.isOwnInstaller(): Boolean {
        val installer =
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    packageManager.getInstallSourceInfo(packageName).installingPackageName
                } else {
                    @Suppress("DEPRECATION")
                    packageManager.getInstallerPackageName(packageName)
                }
            }.getOrNull()
        return installer == packageName
    }

    companion object {
        const val ACTION_INSTALL_RESULT = "com.pokerlanka.mixora.action.INSTALL_RESULT"
        const val EXTRA_FILE = "file"
    }
}
