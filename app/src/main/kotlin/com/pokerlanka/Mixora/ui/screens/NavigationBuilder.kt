/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.ui.screens

import android.app.Activity
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.dialog
import androidx.navigation.navArgument
import com.pokerlanka.mixora.constants.DarkModeKey
import com.pokerlanka.mixora.constants.PureBlackKey
import com.pokerlanka.mixora.ui.screens.artist.ArtistAlbumsScreen
import com.pokerlanka.mixora.ui.screens.artist.ArtistItemsScreen
import com.pokerlanka.mixora.ui.screens.artist.ArtistScreen
import com.pokerlanka.mixora.ui.screens.artist.ArtistSongsScreen
import com.pokerlanka.mixora.ui.screens.equalizer.EqScreen
import com.pokerlanka.mixora.ui.screens.equalizer.wizard.WizardScreen
import com.pokerlanka.mixora.ui.screens.library.LibraryScreen
import com.pokerlanka.mixora.ui.screens.playlist.AutoPlaylistScreen
import com.pokerlanka.mixora.ui.screens.playlist.CachePlaylistScreen
import com.pokerlanka.mixora.ui.screens.playlist.LocalPlaylistScreen
import com.pokerlanka.mixora.ui.screens.playlist.OnlinePlaylistScreen
import com.pokerlanka.mixora.ui.screens.playlist.TopPlaylistScreen
import com.pokerlanka.mixora.ui.screens.podcast.OnlinePodcastScreen
import com.pokerlanka.mixora.ui.screens.recognition.RecognitionHistoryScreen
import com.pokerlanka.mixora.ui.screens.recognition.RecognitionScreen
import com.pokerlanka.mixora.ui.screens.search.OnlineSearchResult
import com.pokerlanka.mixora.ui.screens.search.SearchScreen
import com.pokerlanka.mixora.ui.screens.settings.AboutScreen
import com.pokerlanka.mixora.ui.screens.settings.AccountSettings
import com.pokerlanka.mixora.ui.screens.settings.AiIntegrationSettings
import com.pokerlanka.mixora.ui.screens.settings.AndroidAutoSettings
import com.pokerlanka.mixora.ui.screens.settings.AppearanceSettings
import com.pokerlanka.mixora.ui.screens.settings.BackupAndRestore
import com.pokerlanka.mixora.ui.screens.settings.ContentSettings
import com.pokerlanka.mixora.ui.screens.settings.DarkMode
import com.pokerlanka.mixora.ui.screens.settings.GestureSettings
import com.pokerlanka.mixora.ui.screens.settings.LyricsSettings
import com.pokerlanka.mixora.ui.screens.settings.PalettePickerScreen
import com.pokerlanka.mixora.ui.screens.settings.PlayerSettings
import com.pokerlanka.mixora.ui.screens.settings.PrivacySettings
import com.pokerlanka.mixora.ui.screens.settings.SettingsScreen
import com.pokerlanka.mixora.ui.screens.settings.StorageSettings
import com.pokerlanka.mixora.ui.screens.settings.StreamSourcesSettings
import com.pokerlanka.mixora.ui.screens.settings.ThemeScreen
import com.pokerlanka.mixora.ui.screens.settings.UpdateScreen

import com.pokerlanka.mixora.utils.rememberEnumPreference
import com.pokerlanka.mixora.utils.rememberPreference

@OptIn(ExperimentalMaterial3Api::class)
fun NavGraphBuilder.navigationBuilder(
    navController: NavHostController,
    scrollBehavior: TopAppBarScrollBehavior,
    latestVersionName: String,
    activity: Activity,
    snackbarHostState: SnackbarHostState,
) {
    page(Screens.Home.route) {
        HomeScreen(snackbarHostState = snackbarHostState)
    }

    page(Screens.Search.route) { backStackEntry ->
        val pureBlackEnabled by rememberPreference(PureBlackKey, defaultValue = false)
        val darkTheme by rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.AUTO)
        val isSystemInDarkTheme = isSystemInDarkTheme()
        val useDarkTheme =
            remember(darkTheme, isSystemInDarkTheme) {
                if (darkTheme == DarkMode.AUTO) isSystemInDarkTheme else darkTheme == DarkMode.ON
            }
        val pureBlack =
            remember(pureBlackEnabled, useDarkTheme) {
                pureBlackEnabled && useDarkTheme
            }
        SearchScreen(
            pureBlack = pureBlack,
            savedStateHandle = backStackEntry.savedStateHandle
        )
    }

    page(Screens.Library.route) {
        LibraryScreen()
    }

    page("history") {
        HistoryScreen(navController)
    }

    page("stats") {
        StatsScreen(navController)
    }

    page("mood_and_genres") {
        MoodAndGenresScreen(navController)
    }

    page("account") {
        AccountScreen(navController)
    }

    page("new_release") {
        NewReleaseScreen(navController)
    }

    page("charts_screen") {
        ChartsScreen(navController)
    }

    page(
        route = "browse/{browseId}",
        arguments =
            listOf(
                navArgument("browseId") {
                    type = NavType.StringType
                },
            ),
    ) {
        BrowseScreen(
            navController,
            it.arguments?.getString("browseId"),
        )
    }

    page(
        route = "search/{query}",
        arguments =
            listOf(
                navArgument("query") {
                    type = NavType.StringType
                },
            ),
    ) { backStackEntry ->
        OnlineSearchResult(
            savedStateHandle = backStackEntry.savedStateHandle
        )

    }

    page(
        route = "album/{albumId}",
        arguments =
            listOf(
                navArgument("albumId") {
                    type = NavType.StringType
                },
            ),
    ) {
        AlbumScreen(navController)
    }

    page(
        route = "artist/{artistId}?isPodcastChannel={isPodcastChannel}",
        arguments =
            listOf(
                navArgument("artistId") {
                    type = NavType.StringType
                },
                navArgument("isPodcastChannel") {
                    type = NavType.BoolType
                    defaultValue = false
                },
            ),
    ) {
        ArtistScreen(navController)
    }

    page(
        route = "artist/{artistId}/songs",
        arguments =
            listOf(
                navArgument("artistId") {
                    type = NavType.StringType
                },
            ),
    ) {
        ArtistSongsScreen(navController)
    }

    page(
        route = "artist/{artistId}/albums",
        arguments =
            listOf(
                navArgument("artistId") {
                    type = NavType.StringType
                },
            ),
    ) {
        ArtistAlbumsScreen(navController, scrollBehavior)
    }

    page(
        route = "artist/{artistId}/items?browseId={browseId}?params={params}",
        arguments =
            listOf(
                navArgument("artistId") {
                    type = NavType.StringType
                },
                navArgument("browseId") {
                    type = NavType.StringType
                    nullable = true
                },
                navArgument("params") {
                    type = NavType.StringType
                    nullable = true
                },
            ),
    ) {
        ArtistItemsScreen(navController)
    }

    page(
        route = "online_playlist/{playlistId}",
        arguments =
            listOf(
                navArgument("playlistId") {
                    type = NavType.StringType
                },
            ),
    ) {
        OnlinePlaylistScreen(navController)
    }

    page(
        route = "online_podcast/{podcastId}",
        arguments =
            listOf(
                navArgument("podcastId") {
                    type = NavType.StringType
                },
            ),
    ) {
        OnlinePodcastScreen(navController, scrollBehavior)
    }

    page(
        route = "local_playlist/{playlistId}",
        arguments =
            listOf(
                navArgument("playlistId") {
                    type = NavType.StringType
                },
            ),
    ) {
        LocalPlaylistScreen(navController)
    }

    page(
        route = "auto_playlist/{playlist}",
        arguments =
            listOf(
                navArgument("playlist") {
                    type = NavType.StringType
                },
            ),
    ) {
        AutoPlaylistScreen(navController)
    }

    page(
        route = "cache_playlist/{playlist}",
        arguments =
            listOf(
                navArgument("playlist") {
                    type = NavType.StringType
                },
            ),
    ) {
        CachePlaylistScreen(navController)
    }

    page(
        route = "top_playlist/{top}",
        arguments =
            listOf(
                navArgument("top") {
                    type = NavType.StringType
                },
            ),
    ) {
        TopPlaylistScreen(navController)
    }

    page(
        route = "youtube_browse/{browseId}?params={params}",
        arguments =
            listOf(
                navArgument("browseId") {
                    type = NavType.StringType
                    nullable = true
                },
                navArgument("params") {
                    type = NavType.StringType
                    nullable = true
                },
            ),
    ) {
        YouTubeBrowseScreen(navController)
    }

    page("settings") {
        SettingsScreen(navController, latestVersionName)
    }

    page("settings/appearance") {
        AppearanceSettings(navController, activity, snackbarHostState)
    }

    page("settings/appearance/theme") {
        ThemeScreen(navController)
    }

    page("settings/appearance/palette_picker") {
        PalettePickerScreen(navController)
    }

    page("settings/appearance/skin") {
        PalettePickerScreen(navController)
    }

    page("settings/content") {
        ContentSettings(navController)
    }

    page("settings/player") {
        PlayerSettings(navController)
    }

    page("settings/gestures") {
        GestureSettings(navController)
    }

    page("settings/gesture") {
        GestureSettings(navController)
    }

    page("settings/lyrics") {
        LyricsSettings(navController)
    }

    page("settings/stream_sources") {
        StreamSourcesSettings(navController)
    }

    page("settings/storage") {
        StorageSettings(navController)
    }

    page("settings/privacy") {
        PrivacySettings(navController)
    }

    page("settings/backup_restore") {
        BackupAndRestore(navController)
    }

    page("settings/account") {
        AccountSettings(
            navController = navController
        )
    }


    page("settings/about") {
        AboutScreen(navController)
    }

    page("settings/ai_integration") {
        AiIntegrationSettings(navController)
    }



    page("settings/updates") {
        UpdateScreen(navController)
    }

    page("login") {
        LoginScreen(navController)
    }

    page("equalizer") {
        EqScreen()
    }

    page("eq_wizard") {
        WizardScreen(onNavigateBack = {
            navController.popBackStack()
        })
    }

    page(
        route = "recognition?autoStart={autoStart}",
        arguments =
            listOf(
                navArgument("autoStart") {
                    type = NavType.BoolType
                    defaultValue = false
                },
            ),
    ) {
        RecognitionScreen(navController, it.arguments?.getBoolean("autoStart") ?: false)
    }

    page("recognition_history") {
        RecognitionHistoryScreen(navController)
    }
    page("settings/android_auto") {
        AndroidAutoSettings(navController)
    }
}

/**
 * Adds a screen as [composable] does, over an opaque backdrop. A page slides in over the page it
 * came from (see NavTransitions), so a screen that paints no background of its own, such as
 * Privacy, showed the previous page through it for the whole slide. The backdrop is the colour
 * MainActivity's Scaffold already shows behind every page, so a page at rest looks the same.
 */
private fun NavGraphBuilder.page(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
) {
    composable(route = route, arguments = arguments) { entry ->
        val transitionScope = this
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            transitionScope.content(entry)
        }
    }
}
