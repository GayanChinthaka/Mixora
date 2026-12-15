/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.pokerlanka.mixora.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.pokerlanka.innertube.utils.parseCookieString
import com.pokerlanka.mixora.App
import com.pokerlanka.mixora.LocalPlayerAwareWindowInsets
import com.pokerlanka.mixora.LocalSyncUtils
import com.pokerlanka.mixora.R
import com.pokerlanka.mixora.constants.AccountChannelHandleKey
import com.pokerlanka.mixora.constants.AccountEmailKey
import com.pokerlanka.mixora.constants.AccountNameKey
import com.pokerlanka.mixora.constants.DataSyncIdKey
import com.pokerlanka.mixora.constants.InnerTubeCookieKey
import com.pokerlanka.mixora.constants.UseLoginForBrowse
import com.pokerlanka.mixora.constants.VisitorDataKey
import com.pokerlanka.mixora.constants.YtmSyncKey
import com.pokerlanka.mixora.ui.component.DefaultDialog
import com.pokerlanka.mixora.ui.component.IconButton
import com.pokerlanka.mixora.ui.component.TokenEditorDialog
import com.pokerlanka.mixora.ui.screens.Screens
import com.pokerlanka.mixora.ui.utils.backToMain
import com.pokerlanka.mixora.utils.dataStore
import com.pokerlanka.mixora.utils.safeDataStoreEdit
import com.pokerlanka.mixora.viewmodels.HomeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

private val AccountContentMaxWidth = 840.dp
private val AvatarSize = 72.dp
private val RowIconSize = 40.dp

/** Narrower than the default, so "Advanced Login" fits in half of a phone-width card. */
private val AccountButtonPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)

/** The preferences this page shows, read as one value so the page has them before its first frame. */
@Immutable
private data class AccountPreferences(
    val innerTubeCookie: String,
    val visitorData: String,
    val dataSyncId: String,
    val accountName: String,
    val accountEmail: String,
    val accountChannelHandle: String,
    val useLoginForBrowse: Boolean,
    val ytmSync: Boolean,
) {
    val isLoggedIn: Boolean = "SAPISID" in parseCookieString(innerTubeCookie)
}

private fun Preferences.toAccountPreferences() =
    AccountPreferences(
        innerTubeCookie = this[InnerTubeCookieKey].orEmpty(),
        visitorData = this[VisitorDataKey].orEmpty(),
        dataSyncId = this[DataSyncIdKey].orEmpty(),
        accountName = this[AccountNameKey].orEmpty(),
        accountEmail = this[AccountEmailKey].orEmpty(),
        accountChannelHandle = this[AccountChannelHandleKey].orEmpty(),
        useLoginForBrowse = this[UseLoginForBrowse] ?: true,
        ytmSync = this[YtmSyncKey] ?: true,
    )

@Composable
fun AccountSettings(
    navController: NavController,
    onClose: () -> Unit = { navController.navigateUp() },
    latestVersionName: String = "",
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    val accountLabel = stringResource(R.string.account)
    val generalLabel = "General"
    val integrationLabel = "Integration"
    val miscLabel = "Misc"
    val loginLabel = stringResource(R.string.login)

    // rememberPreference reports its default for the first frame, so this page used to draw as
    // logged out and then grow the General section while it slid in, on every visit and every
    // return from a sub-page. DataStore already holds these in memory: read them before the first
    // frame instead.
    val preferencesFlow =
        remember(context) {
            context.dataStore.data
                .map { it.toAccountPreferences() }
                .distinctUntilChanged()
        }
    val initialPreferences = remember(preferencesFlow) { runBlocking(Dispatchers.IO) { preferencesFlow.first() } }
    val preferences by preferencesFlow.collectAsStateWithLifecycle(initialPreferences)
    val isLoggedIn = preferences.isLoggedIn

    fun <T> setPreference(
        key: Preferences.Key<T>,
        value: T,
    ) {
        coroutineScope.launch { context.safeDataStoreEdit { it[key] = value } }
    }

    // Reuse Home's instance: a fresh one would rerun auto sync and the account fetch from its init.
    val homeEntry =
        remember(navController) {
            runCatching { navController.getBackStackEntry(Screens.Home.route) }.getOrNull()
        }
    val viewModel: HomeViewModel = if (homeEntry != null) hiltViewModel(homeEntry) else hiltViewModel()
    val accountNameFromViewModel by viewModel.accountName.collectAsStateWithLifecycle()
    val accountImageUrl by viewModel.accountImageUrl.collectAsStateWithLifecycle()

    val displayName =
        when {
            accountNameFromViewModel != "Guest" -> accountNameFromViewModel
            preferences.accountName.isNotBlank() -> preferences.accountName
            isLoggedIn -> accountLabel
            else -> loginLabel
        }

    var showTokenEditor by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var removeSyncedDataOnLogout by remember { mutableStateOf(false) }
    var isLoggingOut by remember { mutableStateOf(false) }
    val syncUtils = LocalSyncUtils.current

    Scaffold(
        modifier =
            Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    Text(
                        text = accountLabel,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        onLongClick = navController::backToMain,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.arrow_back),
                            contentDescription = null,
                        )
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(
                        LocalPlayerAwareWindowInsets.current.only(
                            WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                        ),
                    ),
        ) {
            LazyColumn(
                modifier =
                    Modifier
                        .fillMaxHeight()
                        .widthIn(max = AccountContentMaxWidth)
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                contentPadding =
                    PaddingValues(
                        start = 16.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        end = 16.dp,
                        bottom = 32.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                item {
                    AccountSummaryCard(
                        isLoggedIn = isLoggedIn,
                        accountName = displayName,
                        accountEmail = preferences.accountEmail,
                        accountHandle = preferences.accountChannelHandle,
                        accountImageUrl = accountImageUrl,
                        onLogin = { navController.navigate("login") },
                        onLogout = {
                            removeSyncedDataOnLogout = false
                            showLogoutDialog = true
                        },
                        onAdvancedLogin = { showTokenEditor = true },
                    )
                }

                item {
                    AnimatedVisibility(
                        visible = isLoggedIn,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        ExpressiveSectionCard(title = generalLabel) {
                            ExpressiveSwitchRow(
                                icon = painterResource(R.drawable.add_circle),
                                title = stringResource(R.string.more_content),
                                subtitle = stringResource(R.string.show_more_content_desc),
                                checked = preferences.useLoginForBrowse,
                                onCheckedChange = { setPreference(UseLoginForBrowse, it) },
                                index = 0,
                                count = 2,
                            )

                            ExpressiveSwitchRow(
                                icon = painterResource(R.drawable.cached),
                                title = stringResource(R.string.yt_sync),
                                subtitle = stringResource(R.string.sync_youtube_desc),
                                checked = preferences.ytmSync,
                                onCheckedChange = { setPreference(YtmSyncKey, it) },
                                index = 1,
                                count = 2,
                            )
                        }
                    }
                }

                item {
                    ExpressiveSectionCard(title = integrationLabel) {
                        ExpressiveActionRow(
                            icon = painterResource(R.drawable.discover_tune),
                            title = stringResource(R.string.ai_integration),
                            subtitle = stringResource(R.string.ai_integration_desc),
                            onClick = { navController.navigate("settings/ai_integration") },
                            index = 0,
                            count = 1,
                        )
                    }
                }

                item {
                    ExpressiveSectionCard(title = miscLabel) {
                        ExpressiveActionRow(
                            icon = painterResource(R.drawable.security),
                            title = stringResource(R.string.privacy),
                            subtitle = stringResource(R.string.privacy_desc),
                            onClick = { navController.navigate("settings/privacy") },
                            index = 0,
                            count = 1,
                        )
                    }
                }
            }
        }
    }

    if (showTokenEditor) {
        TokenEditorDialog(
            innerTubeCookie = preferences.innerTubeCookie,
            visitorData = preferences.visitorData,
            dataSyncId = preferences.dataSyncId,
            accountNamePref = preferences.accountName,
            accountEmail = preferences.accountEmail,
            accountChannelHandle = preferences.accountChannelHandle,
            onInnerTubeCookieChange = { setPreference(InnerTubeCookieKey, it) },
            onPoTokenChange = {},
            onVisitorDataChange = { setPreference(VisitorDataKey, it) },
            onDataSyncIdChange = { setPreference(DataSyncIdKey, it) },
            onAccountNameChange = { setPreference(AccountNameKey, it) },
            onAccountEmailChange = { setPreference(AccountEmailKey, it) },
            onAccountChannelHandleChange = { setPreference(AccountChannelHandleKey, it) },
            onDismiss = { showTokenEditor = false },
        )
    }

    if (showLogoutDialog) {
        DefaultDialog(
            onDismiss = {
                if (!isLoggingOut) {
                    showLogoutDialog = false
                }
            },
            icon = {
                Icon(
                    painter = painterResource(R.drawable.account),
                    contentDescription = null,
                )
            },
            title = { Text(stringResource(R.string.logout_dialog_title)) },
            horizontalAlignment = Alignment.Start,
            buttons = {
                TextButton(
                    enabled = !isLoggingOut,
                    onClick = { showLogoutDialog = false },
                ) {
                    Text(stringResource(R.string.cancel))
                }
                TextButton(
                    enabled = !isLoggingOut,
                    onClick = {
                        isLoggingOut = true
                        coroutineScope.launch {
                            try {
                                syncUtils.logout(clearSyncedData = removeSyncedDataOnLogout)
                                App.forgetAccount(context)
                                showLogoutDialog = false
                                removeSyncedDataOnLogout = false
                            } finally {
                                isLoggingOut = false
                            }
                        }
                    },
                ) {
                    Text(stringResource(R.string.action_logout))
                }
            },
        ) {
            Text(
                text = stringResource(R.string.logout_dialog_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(enabled = !isLoggingOut) {
                            removeSyncedDataOnLogout = !removeSyncedDataOnLogout
                        }
                        .padding(vertical = 8.dp, horizontal = 4.dp),
            ) {
                Checkbox(
                    checked = removeSyncedDataOnLogout,
                    onCheckedChange = null,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.logout_remove_synced_data),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = stringResource(R.string.logout_remove_synced_data_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountSummaryCard(
    isLoggedIn: Boolean,
    accountName: String,
    accountEmail: String,
    accountHandle: String,
    accountImageUrl: String?,
    onLogin: () -> Unit,
    onLogout: () -> Unit,
    onAdvancedLogin: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    Surface(
                        modifier = Modifier.size(AvatarSize),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        if (isLoggedIn && !accountImageUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = accountImageUrl,
                                contentDescription = null,
                                modifier =
                                    Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape),
                                contentScale = ContentScale.Crop,
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter =
                                        painterResource(
                                            if (isLoggedIn) R.drawable.account else R.drawable.login,
                                        ),
                                    contentDescription = null,
                                    modifier = Modifier.size(32.dp),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }

                    if (isLoggedIn) {
                        Surface(
                            modifier = Modifier.size(24.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(R.drawable.check),
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = accountName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (accountHandle.isNotBlank()) {
                        Text(
                            text = accountHandle,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (accountEmail.isNotBlank() || !isLoggedIn) {
                        Text(
                            text = accountEmail.ifBlank { "Not logged in" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Two equal halves: a row of three intrinsic-width buttons overflowed a phone-width
            // card and squeezed the last one into a tall, invisible column.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onAdvancedLogin,
                    modifier = Modifier.weight(1f),
                    contentPadding = AccountButtonPadding,
                ) {
                    AccountButtonLabel(stringResource(R.string.advanced_login))
                }

                if (isLoggedIn) {
                    FilledTonalButton(
                        onClick = onLogout,
                        modifier = Modifier.weight(1f),
                        contentPadding = AccountButtonPadding,
                        colors =
                            ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                    ) {
                        AccountButtonLabel(stringResource(R.string.action_logout))
                    }
                } else {
                    Button(
                        onClick = onLogin,
                        modifier = Modifier.weight(1f),
                        contentPadding = AccountButtonPadding,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.login),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        AccountButtonLabel(stringResource(R.string.login))
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountButtonLabel(text: String) {
    Text(
        text = text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun ExpressiveSectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            content = content,
        )
    }
}

@Composable
private fun ExpressiveActionRow(
    icon: Painter,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
    index: Int,
    count: Int,
) {
    SegmentedListItem(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        colors =
            ListItemDefaults.segmentedColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        leadingContent = {
            ExpressiveRowIcon(icon = icon, tint = MaterialTheme.colorScheme.primary)
        },
        trailingContent = {
            Icon(
                painter = painterResource(R.drawable.navigate_next),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        supportingContent =
            subtitle?.let { supportingText ->
                {
                    Text(
                        text = supportingText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
    ) {
        Text(
            text = title,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ExpressiveSwitchRow(
    icon: Painter,
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    index: Int,
    count: Int,
) {
    SegmentedListItem(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = Modifier.fillMaxWidth(),
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        colors =
            ListItemDefaults.segmentedColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        leadingContent = {
            ExpressiveRowIcon(
                icon = icon,
                tint = MaterialTheme.colorScheme.primary,
                emphasized = checked,
            )
        },
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = null,
            )
        },
        supportingContent =
            subtitle?.let { supportingText ->
                {
                    Text(
                        text = supportingText,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
    ) {
        Text(
            text = title,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ExpressiveRowIcon(
    icon: Painter,
    tint: Color,
    emphasized: Boolean = false,
) {
    Surface(
        modifier = Modifier.size(RowIconSize),
        shape = MaterialTheme.shapes.medium,
        color =
            if (emphasized) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHighest
            },
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
                painter = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = tint,
            )
        }
    }
}
