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
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.pokerlanka.mixora.ui.component.Material3SettingsGroup
import com.pokerlanka.mixora.ui.component.Material3SettingsItem

@Composable
fun AboutScreen(navController: NavController) {
    val context = LocalContext.current

    SettingsPage(stringResource(R.string.about), navController) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.app_logo),
                contentDescription = null,
                modifier = Modifier.size(96.dp),
            )
            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.version_name, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Material3SettingsGroup(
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

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Material3SettingsGroup(
                items =
                    listOf(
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
                    ),
            )
        }

        Text(
            text = AppConstants.COPYRIGHT_TEXT,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
