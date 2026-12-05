package com.pokerlanka.mixora.ui.utils

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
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

    /** Between two tabs' first screens: a fade-through, since neither is deeper than the other. */
    TAB,

    /** Into or out of a page: it slides in from the edge. */
    PAGE,
}

/**
 * The NavHost's transitions. Tabs fade through; a page slides in over the page it came from,
 * which drifts a quarter of the way out underneath. Only translation and alpha change, so no
 * page is re-measured during the animation.
 *
 * With [reducedMotion] (a low-RAM phone, battery saver) tabs swap at once and pages slide briskly.
 */
class NavTransitions(
    private val tabRoutes: Set<String>,
    private val reducedMotion: () -> Boolean = { false },
) {
    private var tabTapTargetId: String? = null

    /**
     * Call right after a tab tap navigates, with the entry it landed on. A tab can reopen on a
     * page deeper in its saved stack, and that switch should still fade through like a tab switch.
     */
    fun markTabTap(entryId: String?) {
        tabTapTargetId = entryId
    }

    private fun pageSlide() = if (reducedMotion()) PageSlideBrisk else PageSlide

    private fun AnimatedContentTransitionScope<NavBackStackEntry>.kind(): NavTransitionKind {
        val tapTarget = tabTapTargetId
        if (tapTarget != targetState.id) tabTapTargetId = null
        val fromTab = initialState.destination.route in tabRoutes
        val toTab = targetState.destination.route in tabRoutes
        val tabSwitch =
            (fromTab && toTab && initialState.destination.route != targetState.destination.route) ||
                tapTarget == targetState.id
        return when {
            tabSwitch && reducedMotion() -> NavTransitionKind.NONE
            tabSwitch -> NavTransitionKind.TAB
            else -> NavTransitionKind.PAGE
        }
    }

    val enter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        when (kind()) {
            NavTransitionKind.NONE -> EnterTransition.None
            NavTransitionKind.TAB -> fadeIn(TabFadeIn)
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
            NavTransitionKind.TAB -> fadeIn(TabFadeIn)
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
        const val TAB_FADE_TOTAL_MS = 300
        const val TAB_FADE_OUT_MS = 90

        /** A page sliding in or out: critically damped (no overshoot), settling in about 250 ms. */
        val PageSlide: FiniteAnimationSpec<IntOffset> =
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 500f, visibilityThreshold = IntOffset(1, 1))

        /** The same slide with reduced motion: over in about 150 ms, so fewer frames are drawn. */
        val PageSlideBrisk: FiniteAnimationSpec<IntOffset> =
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 1400f, visibilityThreshold = IntOffset(1, 1))

        /** Material fade-through: the old tab leaves in the first 30%... */
        val TabFadeOut: FiniteAnimationSpec<Float> = tween(TAB_FADE_OUT_MS, easing = FastOutLinearInEasing)

        /** ...and the new one arrives over the remaining 70%. */
        val TabFadeIn: FiniteAnimationSpec<Float> =
            tween(TAB_FADE_TOTAL_MS - TAB_FADE_OUT_MS, delayMillis = TAB_FADE_OUT_MS, easing = LinearOutSlowInEasing)
    }
}
