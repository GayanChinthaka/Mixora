package com.pokerlanka.mixora.benchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import com.pokerlanka.mixora.benchmark.Journeys.openHome
import com.pokerlanka.mixora.benchmark.Journeys.scrollList
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Frame times while scrolling, the number that says whether the UI feels smooth.
 *
 * frameDurationCpuMs is how long the app took to produce each frame; frameOverrunMs is how far
 * past its deadline each frame finished (above 0 is a dropped frame).
 *
 * Setup on MIUI/HyperOS is the same as for [StartupBenchmark].
 */
@RunWith(AndroidJUnit4::class)
class ScrollBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun scrollHome() =
        measure(
            setup = { openHome() },
        )

    @Test
    fun scrollLibrary() =
        measure(
            setup = {
                openHome()
                device.wait(Until.findObject(By.desc("Library")), 10_000L)?.click()
                device.waitForIdle(1_500L)
            },
        )

    private fun measure(setup: MacrobenchmarkScope.() -> Unit) =
        rule.measureRepeated(
            packageName =
                InstrumentationRegistry.getArguments().getString("targetAppId")
                    ?: error("targetAppId instrumentation argument was not supplied"),
            metrics = listOf(FrameTimingMetric()),
            compilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
            // The setup block opens the app itself; only the scrolling is measured.
            startupMode = null,
            iterations = 5,
            setupBlock = {
                pressHome()
                setup()
            },
        ) {
            scrollList(downFlings = 3)
        }
}
