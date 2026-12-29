package com.pokerlanka.mixora.ui.utils

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavBackStackEntry

/** How the screen changes between two back stack entries. */
private enum class NavTransitionKind {
    /** Reduced motion between two tabs: swap at once. */
    NONE,

    /** Between two tabs' first screens: a fade with a short slide towards the tab in the bar. */
    TAB,

    /** Into or out of a page: it slides in from the edge. */
    PAGE,
}

/**
 * The NavHost's transitions. A tab fades in while it settles from the side it has in the bar, and
 * is visible from the first frame, so the screen is never empty in between. A page slides in over the page it came from,
 * which drifts a quarter of the way out underneath. Only translation and alpha change, so no
 * page is re-measured during the animation.
 *
 * [tabOrder] holds the tab routes as the bar shows them, from start to end.
 * With [reducedMotion] (a low-RAM phone, battery saver) tabs swap at once and pages slide briskly.
 */
class NavTransitions(
    private val tabOrder: List<String>,
    private val reducedMotion: () -> Boolean = { false },
) {
    private var tabTapTargetId: String? = null

    /**
     * Call right after a tab tap navigates, with the entry it landed on. A tab can reopen on a
     * page deeper in its saved stack, and that switch should still fade like a tab switch.
     */
    fun markTabTap(entryId: String?) {
        tabTapTargetId = entryId
    }

    private fun pageSlide() = if (reducedMotion()) PageSlideBrisk else PageSlide

    private fun AnimatedContentTransitionScope<NavBackStackEntry>.kind(): NavTransitionKind {
        val tapTarget = tabTapTargetId
        if (tapTarget != targetState.id) tabTapTargetId = null
        val fromTab = initialState.destination.route in tabOrder
        val toTab = targetState.destination.route in tabOrder
        val tabSwitch =
            (fromTab && toTab && initialState.destination.route != targetState.destination.route) ||
                tapTarget == targetState.id
        return when {
            tabSwitch && reducedMotion() -> NavTransitionKind.NONE
            tabSwitch -> NavTransitionKind.TAB
            else -> NavTransitionKind.PAGE
        }
    }

    private fun AnimatedContentTransitionScope<NavBackStackEntry>.tabEnter(): EnterTransition {
        val fade = fadeIn(TabFadeIn, initialAlpha = TAB_FIRST_ALPHA)
        val from = tabOrder.indexOf(initialState.destination.route)
        val to = tabOrder.indexOf(targetState.destination.route)
        // A tab that reopens on a deeper page has no place in the bar to come from.
        if (from < 0 || to < 0) return fade
        val towards = if (to > from) SlideDirection.Start else SlideDirection.End
        return fade + slideIntoContainer(towards, TabSettle) { it / TAB_SLIDE_SHARE }
    }

    val enter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        when (kind()) {
            NavTransitionKind.NONE -> EnterTransition.None
            NavTransitionKind.TAB -> tabEnter()
            NavTransitionKind.PAGE -> slideIntoContainer(SlideDirection.Start, pageSlide())
        }
    }

    val exit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        when (kind()) {
            NavTransitionKind.NONE -> ExitTransition.None
            NavTransitionKind.TAB -> fadeOut(TabFadeOut)
            NavTransitionKind.PAGE -> slideOutOfContainer(SlideDirection.Start, pageSlide()) { it / UNDERNEATH_SHARE }
        }
    }

    val popEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        when (kind()) {
            NavTransitionKind.NONE -> EnterTransition.None
            NavTransitionKind.TAB -> tabEnter()
            NavTransitionKind.PAGE -> slideIntoContainer(SlideDirection.End, pageSlide()) { it / UNDERNEATH_SHARE }
        }
    }

    val popExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        when (kind()) {
            NavTransitionKind.NONE -> ExitTransition.None
            NavTransitionKind.TAB -> fadeOut(TabFadeOut)
            NavTransitionKind.PAGE -> slideOutOfContainer(SlideDirection.End, pageSlide())
        }
    }

    private companion object {
        const val UNDERNEATH_SHARE = 4
        const val TAB_SLIDE_SHARE = 10
        const val TAB_FIRST_ALPHA = 0.4f

        /** A page sliding in or out: critically damped (no overshoot), settling in about 250 ms. */
        val PageSlide: FiniteAnimationSpec<IntOffset> =
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 500f, visibilityThreshold = IntOffset(1, 1))

        /** The same slide with reduced motion: over in about 150 ms, so fewer frames are drawn. */
        val PageSlideBrisk: FiniteAnimationSpec<IntOffset> =
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 1400f, visibilityThreshold = IntOffset(1, 1))

        /** The old tab gets out of the way quickly, while the new one is already in sight. */
        val TabFadeOut: FiniteAnimationSpec<Float> = tween(90, easing = LinearEasing)

        val TabFadeIn: FiniteAnimationSpec<Float> = tween(170, easing = LinearOutSlowInEasing)

        /** The short way a new tab has left to go, about 250 ms and without overshoot. */
        val TabSettle: FiniteAnimationSpec<IntOffset> =
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 520f, visibilityThreshold = IntOffset(1, 1))
    }
}
