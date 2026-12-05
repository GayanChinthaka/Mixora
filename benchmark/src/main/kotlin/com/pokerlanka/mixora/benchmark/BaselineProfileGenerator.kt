package com.pokerlanka.mixora.benchmark

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.platform.app.InstrumentationRegistry
import com.pokerlanka.mixora.benchmark.Journeys.openAndCloseSettings
import com.pokerlanka.mixora.benchmark.Journeys.openHome
import com.pokerlanka.mixora.benchmark.Journeys.scrollList
import com.pokerlanka.mixora.benchmark.Journeys.switchTabs
import org.junit.Rule
import org.junit.Test

/**
 * Generates Mixora's baseline profile.
 *
 * Connect a phone (MIUI/HyperOS also needs "USB debugging (Security settings)" and
 * "Install via USB" in Developer options), keep it unlocked, then run:
 *   adb shell appops set com.pokerlanka.mixora 10008 allow   # MIUI/HyperOS autostart
 *   adb shell cmd deviceidle whitelist +com.pokerlanka.mixora
 *   ./gradlew :app:generateBaselineProfile --no-configuration-cache
 *
 * Output lands in app/src/main/generated/baselineProfiles. Commit it.
 */
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    /** Startup only, so the startup profile stays a tight subset of the baseline profile. */
    @Test
    fun startup() =
        collect(includeInStartupProfile = true) {
            pressHome()
            startActivityAndWait()
        }

    /** Scrolling the Home feed: list items, thumbnails, shimmer. */
    @Test
    fun scrollHome() =
        collect(includeInStartupProfile = false) {
            pressHome()
            openHome()
            scrollList()
        }

    /** Tab switches and Settings in and out. */
    @Test
    fun navigate() =
        collect(includeInStartupProfile = false) {
            pressHome()
            openHome()
            switchTabs()
            openAndCloseSettings()
        }

    private fun collect(
        includeInStartupProfile: Boolean,
        journey: MacrobenchmarkScope.() -> Unit,
    ) = rule.collect(
        packageName =
            InstrumentationRegistry.getArguments().getString("targetAppId")
                ?: error("targetAppId instrumentation argument was not supplied"),
        includeInStartupProfile = includeInStartupProfile,
        profileBlock = journey,
    )
}
