/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import com.pokerlanka.mixora.LocalNavController
import com.pokerlanka.mixora.LocalPageScrolled
import com.pokerlanka.mixora.LocalPlayerAwareWindowInsets
import com.pokerlanka.mixora.R
import com.pokerlanka.mixora.ui.component.auroraBackground
import com.pokerlanka.mixora.ui.component.frostedSurface
import com.pokerlanka.mixora.viewmodels.ExploreViewModel

private const val NEW_RELEASES_BROWSE_ID = "FEmusic_new_releases"

@Composable
fun ExploreScreen(
    // Not read here: it loads what the pages behind the cards show.
    @Suppress("UNUSED_PARAMETER") viewModel: ExploreViewModel = hiltViewModel(),
) {
    val navController = LocalNavController.current

    val listState = rememberLazyListState()

    // The top bar is clear over the cards and needs a ground once the page moves under it.
    val pageScrolled = LocalPageScrolled.current
    LaunchedEffect(listState, pageScrolled) {
        snapshotFlow {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
        }.collect { pageScrolled.value = it }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val scrollToTop =
        backStackEntry?.savedStateHandle?.getStateFlow("scrollToTop", false)?.collectAsStateWithLifecycle()
    LaunchedEffect(scrollToTop?.value) {
        if (scrollToTop?.value == true) {
            listState.animateScrollToItem(0)
            backStackEntry?.savedStateHandle?.set("scrollToTop", false)
        }
    }

    LazyColumn(
        state = listState,
        contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
        modifier =
            Modifier
                .fillMaxSize()
                .auroraBackground(),
    ) {
        item(key = "explore_cards") {
            ExploreCards(
                onNewReleasesClick = { navController.navigate("youtube_browse/$NEW_RELEASES_BROWSE_ID") },
                onChartsClick = { navController.navigate("charts_screen") },
                onMoodsClick = { navController.navigate("mood_and_genres") },
                onRadioClick = { navController.navigate("radio") },
            )
        }
    }
}

@Composable
private fun ExploreCards(
    onNewReleasesClick: () -> Unit,
    onChartsClick: () -> Unit,
    onMoodsClick: () -> Unit,
    onRadioClick: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier =
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        ExploreCardRow { cardModifier ->
            ExploreCard(R.drawable.album, stringResource(R.string.new_releases), onNewReleasesClick, cardModifier)
            ExploreCard(R.drawable.trending_up, stringResource(R.string.charts), onChartsClick, cardModifier)
        }
        ExploreCardRow { cardModifier ->
            ExploreCard(R.drawable.music_note, stringResource(R.string.mood_and_genres), onMoodsClick, cardModifier)
            ExploreCard(R.drawable.radio, stringResource(R.string.radio), onRadioClick, cardModifier)
        }
    }
}

/** Cards side by side, all as wide as each other and as tall as the tallest. */
@Composable
private fun ExploreCardRow(content: @Composable (cardModifier: Modifier) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.height(IntrinsicSize.Min),
    ) {
        content(
            Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
    }
}

@Composable
private fun ExploreCard(
    @DrawableRes icon: Int,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            modifier
                .heightIn(min = 64.dp)
                .frostedSurface(RoundedCornerShape(24.dp))
                .clickable(onClick = onClick)
                .padding(12.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .size(36.dp)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), CircleShape),
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
