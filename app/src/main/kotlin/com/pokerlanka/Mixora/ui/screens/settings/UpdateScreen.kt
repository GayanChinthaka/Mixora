/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.pokerlanka.mixora.BuildConfig
import com.pokerlanka.mixora.R
import com.pokerlanka.mixora.constants.AppConstants
import com.pokerlanka.mixora.constants.CheckForUpdatesKey
import com.pokerlanka.mixora.constants.LastUpdateCheckTimeKey
import com.pokerlanka.mixora.ui.component.Material3SettingsGroup
import com.pokerlanka.mixora.ui.component.Material3SettingsItem
import com.pokerlanka.mixora.utils.ReleaseInfo
import com.pokerlanka.mixora.utils.Updater
import com.pokerlanka.mixora.utils.rememberPreference
import kotlinx.coroutines.launch


@Composable
fun UpdateScreen(
    navController: NavController,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val (autoCheckUpdates, onAutoCheckUpdatesChange) = rememberPreference(
        CheckForUpdatesKey,
        defaultValue = true
    )
    val (_, onLastUpdateCheckTimeChange) = rememberPreference(
        LastUpdateCheckTimeKey,
        defaultValue = 0L
    )

    var isChecking by remember { mutableStateOf(false) }
    var latestRelease by remember { mutableStateOf<ReleaseInfo?>(null) }
    var checkError by remember { mutableStateOf<String?>(null) }

    val isUpdateAvailable = remember(latestRelease) {
        val release = latestRelease ?: return@remember false
        Updater.isUpdateAvailable(release.tagName, BuildConfig.VERSION_NAME)
    }

    fun checkForUpdates(silent: Boolean = false) {
        if (isChecking) return
        isChecking = true
        checkError = null

        coroutineScope.launch {
            try {
                val releaseResult = Updater.getLatestRelease()

                releaseResult.onSuccess { release ->
                    latestRelease = release
                    onLastUpdateCheckTimeChange(System.currentTimeMillis())
                    if (!silent && !Updater.isUpdateAvailable(release.tagName, BuildConfig.VERSION_NAME)) {
                        Toast.makeText(context, R.string.app_up_to_date, Toast.LENGTH_SHORT).show()
                    }
                }.onFailure { error ->
                    checkError = error.message ?: "Failed to check for updates"
                    if (!silent) {
                        Toast.makeText(context, R.string.could_not_fetch_updates, Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                checkError = e.message
            } finally {
                isChecking = false
            }
        }
    }

    LaunchedEffect(Unit) {
        checkForUpdates(silent = true)
    }

    SettingsPage(stringResource(R.string.settings_updates), navController) {
        ElevatedCard(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.elevatedCardColors(
                containerColor = if (isUpdateAvailable) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isUpdateAvailable) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    },
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isChecking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(36.dp),
                                color = if (isUpdateAvailable) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                strokeWidth = 3.dp
                            )
                        } else {
                            Icon(
                                painter = painterResource(
                                    if (isUpdateAvailable) R.drawable.update else R.drawable.check
                                ),
                                contentDescription = null,
                                tint = if (isUpdateAvailable) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                Text(
                    text = when {
                        isChecking -> stringResource(R.string.checking_for_updates)
                        isUpdateAvailable -> stringResource(R.string.update_available_title)
                        else -> "Mixora is up to date!"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isUpdateAvailable) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = if (isUpdateAvailable && latestRelease != null) {
                        "Version ${latestRelease?.tagName} is available (Current: v${BuildConfig.VERSION_NAME})"
                    } else {
                        "Installed: v${BuildConfig.VERSION_NAME}"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isUpdateAvailable) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )

                if (checkError != null && !isChecking) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = checkError ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(Modifier.height(20.dp))

                if (isUpdateAvailable && latestRelease != null) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Button(
                            onClick = {
                                val downloadUrl = latestRelease?.downloadUrl ?: latestRelease?.htmlUrl ?: Updater.GITHUB_RELEASES_URL
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(downloadUrl))
                                context.startActivity(intent)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.download),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.download_update))
                        }

                        OutlinedButton(
                            onClick = { checkForUpdates(silent = false) },
                            enabled = !isChecking,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.sync),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.check_for_updates_button))
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = { checkForUpdates(silent = false) },
                        enabled = !isChecking,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.sync),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.check_for_updates_button))
                    }
                }
            }
        }

        Material3SettingsGroup(
            items =
                buildList {
                    add(
                        switchItem(
                            icon = R.drawable.sync,
                            title = stringResource(R.string.check_for_updates),
                            description = stringResource(R.string.auto_check_updates_desc),
                            checked = autoCheckUpdates,
                            onCheckedChange = onAutoCheckUpdatesChange,
                        ),
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        add(
                            linkItem(
                                icon = R.drawable.link,
                                title = stringResource(R.string.default_links),
                                description = stringResource(R.string.settings_links_desc),
                                onClick = {
                                    try {
                                        context.startActivity(
                                            Intent(
                                                Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS,
                                                Uri.parse("package:${context.packageName}"),
                                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                        )
                                    } catch (e: Exception) {
                                        Toast.makeText(context, R.string.open_app_settings_error, Toast.LENGTH_LONG).show()
                                    }
                                },
                            ),
                        )
                    }
                },
        )

        Material3SettingsGroup(
            title = stringResource(R.string.about),
            items =
                listOf(
                    Material3SettingsItem(
                        leadingContent = {
                            val fallback = painterResource(R.drawable.person)
                            AsyncImage(
                                model = AppConstants.DEVELOPER_AVATAR_URL,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                placeholder = fallback,
                                fallback = fallback,
                                error = fallback,
                                modifier = Modifier.size(40.dp).clip(CircleShape),
                            )
                        },
                        title = { Text(AppConstants.DEVELOPER_NAME) },
                        description = { Text(stringResource(R.string.developer)) },
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.business),
                        title = { Text(AppConstants.COMPANY_NAME) },
                        description = { Text(stringResource(R.string.company)) },
                    ),
                ),
        )

        Text(
            text = AppConstants.COPYRIGHT_TEXT,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
