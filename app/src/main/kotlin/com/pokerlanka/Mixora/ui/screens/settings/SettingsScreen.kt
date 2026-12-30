/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.ui.screens.settings

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import com.pokerlanka.mixora.R
import com.pokerlanka.mixora.ui.component.Material3SettingsGroup

private enum class SettingsSubject(
    @get:DrawableRes val icon: Int,
    @get:StringRes val title: Int,
    @get:StringRes val description: Int,
    val route: String,
) {
    ACCOUNT(R.drawable.account, R.string.account, R.string.settings_account_desc, "settings/account"),
    APPEARANCE(R.drawable.palette, R.string.appearance, R.string.settings_appearance_desc, "settings/appearance"),
    PLAYER(R.drawable.play, R.string.player_and_audio, R.string.settings_player_desc, "settings/player"),
    LYRICS(R.drawable.lyrics, R.string.lyrics, R.string.settings_lyrics_desc, "settings/lyrics"),
    MUSIC(R.drawable.music_note, R.string.settings_music, R.string.settings_music_desc, "settings/music"),
    STORAGE(R.drawable.storage, R.string.settings_storage, R.string.settings_storage_desc, "settings/storage"),
    ANDROID_AUTO(R.drawable.ic_android_auto, R.string.android_auto, R.string.settings_android_auto_desc, "settings/android_auto"),
    BACKUP(R.drawable.restore, R.string.settings_backup, R.string.settings_backup_desc, "settings/backup_restore"),
    UPDATES(R.drawable.update, R.string.updates, R.string.settings_updates_desc, "settings/updates"),
    ABOUT(R.drawable.info, R.string.about, R.string.settings_about_desc, "settings/about"),
}

@Composable
fun SettingsScreen(navController: NavController) {
    val context = LocalContext.current
    val hasAndroidAuto =
        remember {
            runCatching { context.packageManager.getPackageInfo("com.google.android.projection.gearhead", 0) }.isSuccess
        }

    val groups =
        listOf(
            listOf(SettingsSubject.ACCOUNT),
            listOf(SettingsSubject.APPEARANCE, SettingsSubject.PLAYER, SettingsSubject.LYRICS, SettingsSubject.MUSIC),
            listOfNotNull(SettingsSubject.STORAGE, SettingsSubject.ANDROID_AUTO.takeIf { hasAndroidAuto }),
            listOf(SettingsSubject.BACKUP, SettingsSubject.UPDATES, SettingsSubject.ABOUT),
        )

    SettingsPage(stringResource(R.string.settings), navController) {
        groups.forEach { subjects ->
            Material3SettingsGroup(
                items =
                    subjects.map { subject ->
                        linkItem(
                            icon = subject.icon,
                            title = stringResource(subject.title),
                            description = stringResource(subject.description),
                            onClick = { navController.navigate(subject.route) },
                        )
                    },
            )
        }
    }
}
