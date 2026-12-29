/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pokerlanka.mixora.constants.NavigationBarHeight
import com.pokerlanka.mixora.ui.screens.Screens
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@Stable
private fun isRouteSelected(currentRoute: String?, screenRoute: String, navigationItems: List<Screens>): Boolean {
    if (currentRoute == null) return false
    if (currentRoute == screenRoute) return true
    if (navigationItems.any { it.route == screenRoute } &&
        currentRoute.startsWith("$screenRoute/")) return true

    // Fix: match the route template, not the resolved route
    if (screenRoute == "search_input" &&
        (currentRoute.startsWith("search/") || currentRoute == "search/{query}")) return true

    return false
}

@Composable
fun AppNavigationRail(
    navigationItems: List<Screens>,
    currentRoute: String?,
    onItemClick: (Screens, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    pureBlack: Boolean = false,
    onSearchLongClick: (() -> Unit)? = null
) {
    val containerColor = if (pureBlack) Color.Black else MaterialTheme.colorScheme.surfaceContainer
    val haptics = LocalHapticFeedback.current
    val viewConfiguration = LocalViewConfiguration.current

    NavigationRail(
        modifier = modifier,
        containerColor = containerColor
    ) {
        Spacer(modifier = Modifier.weight(1f))

        navigationItems.forEach { screen ->
            val isSelected = remember(currentRoute, screen.route) {
                isRouteSelected(currentRoute, screen.route, navigationItems)
            }
            val currentIsSelected by rememberUpdatedState(isSelected)
            val iconRes = remember(isSelected, screen) {
                if (isSelected) screen.iconIdActive else screen.iconIdInactive
            }

            val isSearchItem = screen == Screens.Search && onSearchLongClick != null
            val interactionSource = remember { MutableInteractionSource() }

            // Long press detection using InteractionSource
            if (isSearchItem) {
                LaunchedEffect(interactionSource) {
                    var isLongClick = false
                    interactionSource.interactions.collectLatest { interaction ->
                        when (interaction) {
                            is PressInteraction.Press -> {
                                isLongClick = false
                                delay(viewConfiguration.longPressTimeoutMillis)
                                isLongClick = true
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSearchLongClick.invoke()
                            }
                            is PressInteraction.Release -> {
                                if (!isLongClick) {
                                    onItemClick(screen, currentIsSelected)
                                }
                            }
                            is PressInteraction.Cancel -> {
                                isLongClick = false
                            }
                        }
                    }
                }
            }

            NavigationRailItem(
                selected = isSelected,
                onClick = {
                    if (!isSearchItem) {
                        onItemClick(screen, currentIsSelected)
                    }
                    // For search item, click is handled via InteractionSource
                },
                interactionSource = interactionSource,
                icon = {
                    Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = stringResource(screen.titleId)
                    )
                }
            )
        }

        Spacer(modifier = Modifier.weight(1f))
    }
}

private val TabGap = 4.dp
private const val HIGHLIGHT_FADE_MS = 120
private const val TAB_MOVE_MS = 200

// A frame or two after everything in the bar has come to rest.
private const val PAGE_FOLLOWS_AFTER_MS = TAB_MOVE_MS + 25L
private const val PENDING_TIMEOUT_MS = 500L

/** The two edges of the highlight, counted in tabs, and how much of it is there. */
@Stable
private class TabHighlight(index: Int) {
    val start = Animatable(index.coerceAtLeast(0).toFloat())
    val end = Animatable(index.coerceAtLeast(0).toFloat())
    val presence = Animatable(if (index >= 0) 1f else 0f)

    /** The edge in front arrives first and the one behind catches up, so it stretches on its way. */
    suspend fun moveTo(index: Int) = coroutineScope {
        val target = index.toFloat()
        if (presence.value < 0.05f) {
            start.snapTo(target)
            end.snapTo(target)
        }
        val forward = target > start.value
        launch { presence.animateTo(1f, tween(HIGHLIGHT_FADE_MS)) }
        launch { start.animateTo(target, if (forward) Trail else Lead) }
        launch { end.animateTo(target, if (forward) Lead else Trail) }
    }

    private companion object {
        val Glide = CubicBezierEasing(0.3f, 0f, 0.2f, 1f)
        val Lead = tween<Float>(durationMillis = 150, easing = Glide)
        val Trail = tween<Float>(durationMillis = TAB_MOVE_MS, easing = Glide)
    }
}

/**
 * [selectedIndex] is negative when no tab is selected. The highlight then fades if the selection
 * [isElsewhere], in the search circle, and otherwise stays put: the bar is on its way out.
 */
@Composable
private fun rememberTabHighlight(selectedIndex: Int, isElsewhere: Boolean): TabHighlight {
    val highlight = remember { TabHighlight(selectedIndex) }
    LaunchedEffect(selectedIndex, isElsewhere) {
        when {
            selectedIndex >= 0 -> highlight.moveTo(selectedIndex)
            isElsewhere -> highlight.presence.animateTo(0f, tween(HIGHLIGHT_FADE_MS))
        }
    }
    return highlight
}

private fun DrawScope.drawTabHighlight(highlight: TabHighlight, tabCount: Int, color: Color) {
    val presence = highlight.presence.value
    if (presence <= 0f || tabCount == 0) return
    val gap = TabGap.toPx()
    val tabWidth = (size.width - gap * (tabCount - 1)) / tabCount
    val left = highlight.start.value * (tabWidth + gap)
    val width = (highlight.end.value * (tabWidth + gap) + tabWidth - left).coerceAtLeast(size.height)
    drawRoundRect(
        color = color,
        topLeft = Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - left - width else left, 0f),
        size = Size(width, size.height),
        cornerRadius = CornerRadius(size.height / 2f),
        alpha = presence
    )
}

/**
 * The phone navigation: a floating pill with the tabs, and search in a circle of its own. The page
 * stays visible around both and fades out towards the bottom edge.
 */
@Composable
fun AppNavigationBar(
    navigationItems: List<Screens>,
    currentRoute: String?,
    onItemClick: (Screens, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onSearchLongClick: (() -> Unit)? = null
) {
    val scrim = MaterialTheme.colorScheme.surface
    val tabs = remember(navigationItems) { navigationItems.filter { it != Screens.Search } }
    val routeTab = navigationItems.firstOrNull { isRouteSelected(currentRoute, it.route, navigationItems) }

    // Building a page takes several frames' worth of time on a slow phone, and an animation that
    // runs meanwhile stutters. So a tap moves the highlight at once, and the page follows when the
    // highlight has arrived. Of several quick taps only the last one opens its page.
    var pendingTab by remember { mutableStateOf<Screens?>(null) }
    var pendingOpen by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val currentOnItemClick by rememberUpdatedState(onItemClick)

    LaunchedEffect(routeTab) {
        if (pendingTab == routeTab) pendingTab = null
    }

    val onTabClick: (Screens) -> Unit = { screen ->
        when (screen) {
            pendingTab -> Unit
            routeTab -> {
                pendingOpen?.cancel()
                // Coming back before the other page opened is not a request to scroll to the top.
                if (pendingTab == null) currentOnItemClick(screen, true)
                pendingTab = null
            }
            else -> {
                pendingOpen?.cancel()
                pendingTab = screen
                pendingOpen = scope.launch {
                    delay(PAGE_FOLLOWS_AFTER_MS)
                    currentOnItemClick(screen, false)
                    // Normally the new route has cleared this long before.
                    delay(PENDING_TIMEOUT_MS)
                    pendingTab = null
                }
            }
        }
    }

    val shownTab = pendingTab ?: routeTab
    val isSearchSelected = shownTab == Screens.Search
    val highlight = rememberTabHighlight(
        selectedIndex = tabs.indexOf(shownTab),
        isElsewhere = isSearchSelected
    )
    val highlightColor = MaterialTheme.colorScheme.secondaryContainer

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(scrim.copy(alpha = 0f), scrim.copy(alpha = 0.92f))))
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
                .height(NavigationBarHeight)
                .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(TabGap),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .frostedSurface(CircleShape, elevation = 6.dp)
                    .padding(5.dp)
                    .drawBehind { drawTabHighlight(highlight, tabs.size, highlightColor) }
            ) {
                tabs.forEach { screen ->
                    FloatingNavigationItem(
                        screen = screen,
                        isSelected = screen == shownTab,
                        showLabel = true,
                        onClick = { onTabClick(screen) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }

            if (Screens.Search in navigationItems) {
                val searchBackground by animateColorAsState(
                    targetValue = if (isSearchSelected) highlightColor else highlightColor.copy(alpha = 0f),
                    animationSpec = tween(HIGHLIGHT_FADE_MS),
                    label = "searchBackground"
                )
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(1f, matchHeightConstraintsFirst = true)
                        .frostedSurface(CircleShape, elevation = 6.dp)
                        .padding(5.dp)
                ) {
                    FloatingNavigationItem(
                        screen = Screens.Search,
                        isSelected = isSearchSelected,
                        showLabel = false,
                        onClick = { onTabClick(Screens.Search) },
                        onLongClick = onSearchLongClick,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(searchBackground, CircleShape)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FloatingNavigationItem(
    screen: Screens,
    isSelected: Boolean,
    showLabel: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null
) {
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(TAB_MOVE_MS),
        label = "navItemContent"
    )
    // Read while drawing only. The icon of the tab that is picked swells a little as it lands.
    val iconScale = animateFloatAsState(
        targetValue = if (isSelected) 1.08f else 1f,
        animationSpec = tween(TAB_MOVE_MS),
        label = "navItemIcon"
    )
    val title = stringResource(screen.titleId)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(CircleShape)
            .combinedClickable(
                role = Role.Tab,
                onLongClick = onLongClick,
                onClick = onClick
            )
            .semantics { selected = isSelected }
    ) {
        Icon(
            painter = painterResource(if (isSelected) screen.iconIdActive else screen.iconIdInactive),
            // The visible label already names the tab.
            contentDescription = if (showLabel) null else title,
            tint = contentColor,
            modifier = Modifier
                .size(24.dp)
                .graphicsLayer {
                    scaleX = iconScale.value
                    scaleY = iconScale.value
                }
        )
        if (showLabel) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
