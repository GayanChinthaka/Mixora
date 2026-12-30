/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.ui.screens.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.pokerlanka.mixora.LocalDatabase
import com.pokerlanka.mixora.R
import com.pokerlanka.mixora.constants.PauseHistoryKey
import com.pokerlanka.mixora.ui.component.DefaultDialog
import com.pokerlanka.mixora.ui.component.Material3SettingsGroup
import com.pokerlanka.mixora.utils.rememberPreference
import com.pokerlanka.mixora.viewmodels.BackupRestoreViewModel
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
fun BackupAndRestore(
    navController: NavController,
    viewModel: BackupRestoreViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    val appName = stringResource(R.string.app_name)
    var pauseHistory by rememberPreference(PauseHistoryKey, defaultValue = false)

    var showRestoreConfirmDialog by rememberSaveable { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var showClearListenDialog by rememberSaveable { mutableStateOf(false) }
    var showClearSearchDialog by rememberSaveable { mutableStateOf(false) }

    val backupLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
            if (uri != null) {
                viewModel.backup(context, uri)
            }
        }
    val restoreLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                pendingRestoreUri = uri
                showRestoreConfirmDialog = true
            }
        }

    SettingsPage(stringResource(R.string.settings_backup), navController) {
        Material3SettingsGroup(
            title = stringResource(R.string.backup_restore),
            items =
                listOf(
                    linkItem(
                        icon = R.drawable.backup,
                        title = stringResource(R.string.action_backup),
                        onClick = {
                            val time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                            backupLauncher.launch("${appName}_$time.backup")
                        },
                    ),
                    linkItem(
                        icon = R.drawable.restore,
                        title = stringResource(R.string.action_restore),
                        onClick = { restoreLauncher.launch(arrayOf("application/octet-stream")) },
                    ),
                ),
        )

        Material3SettingsGroup(
            title = stringResource(R.string.privacy),
            items =
                listOf(
                    switchItem(
                        icon = R.drawable.history,
                        title = stringResource(R.string.pause_history),
                        description = stringResource(R.string.pause_history_desc),
                        checked = pauseHistory,
                        onCheckedChange = { pauseHistory = it },
                    ),
                    linkItem(
                        icon = R.drawable.delete_history,
                        title = stringResource(R.string.clear_listen_history),
                        onClick = { showClearListenDialog = true },
                    ),
                    linkItem(
                        icon = R.drawable.clear_all,
                        title = stringResource(R.string.clear_search_history),
                        onClick = { showClearSearchDialog = true },
                    ),
                ),
        )
    }

    if (showClearListenDialog) {
        ConfirmDialog(
            text = stringResource(R.string.clear_listen_history_confirm),
            onConfirm = { database.query { clearListenHistory() } },
            onDismiss = { showClearListenDialog = false },
        )
    }

    if (showClearSearchDialog) {
        ConfirmDialog(
            text = stringResource(R.string.clear_search_history_confirm),
            onConfirm = { database.query { clearSearchHistory() } },
            onDismiss = { showClearSearchDialog = false },
        )
    }

    if (showRestoreConfirmDialog) {
        DefaultDialog(
            onDismiss = {
                showRestoreConfirmDialog = false
                pendingRestoreUri = null
            },
            icon = {
                Icon(
                    painter = painterResource(R.drawable.restore),
                    contentDescription = null,
                )
            },
            title = { Text(stringResource(R.string.restore_confirm_title)) },
            buttons = {
                TextButton(
                    onClick = {
                        showRestoreConfirmDialog = false
                        pendingRestoreUri = null
                    },
                ) {
                    Text(stringResource(android.R.string.cancel))
                }
                TextButton(
                    onClick = {
                        showRestoreConfirmDialog = false
                        pendingRestoreUri?.let { uri ->
                            viewModel.restore(context, uri)
                        }
                        pendingRestoreUri = null
                    },
                ) {
                    Text(stringResource(R.string.restore))
                }
            },
        ) {
            // Supporting text
            Text(
                text = stringResource(R.string.restore_confirm_message),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun ConfirmDialog(
    text: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    DefaultDialog(
        onDismiss = onDismiss,
        buttons = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
            TextButton(
                onClick = {
                    onDismiss()
                    onConfirm()
                },
            ) { Text(stringResource(android.R.string.ok)) }
        },
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = 18.dp),
        )
    }
}
