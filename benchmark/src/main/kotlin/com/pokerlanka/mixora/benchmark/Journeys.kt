package com.pokerlanka.mixora.benchmark

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.Until

/** User journeys through Mixora, shared by the baseline profile generator and the benchmarks. */
internal object Journeys {
    private const val SETTLE_MS = 1_500L
    private const val FIND_TIMEOUT_MS = 10_000L

    /** Bottom-bar labels, in the order the journey visits them. Ends on Home. */
    private val TABS = listOf("Search", "Library", "Home")

    /** Starts the app and waits for Home content to load from the network. */
    fun MacrobenchmarkScope.openHome() {
        startActivityAndWait()
        device.wait(Until.hasObject(By.scrollable(true)), FIND_TIMEOUT_MS)
        device.waitForIdle(SETTLE_MS)
    }

    /** Scrolls the current list down and back up. */
    fun MacrobenchmarkScope.scrollList(downFlings: Int = 3) {
        val directions = List(downFlings) { Direction.DOWN } + List(downFlings) { Direction.UP }
        directions.forEach { direction ->
            val list = device.wait(Until.findObject(By.scrollable(true)), FIND_TIMEOUT_MS) ?: return
            // Only a list that recomposed away mid-gesture is skipped. Anything else, such as a
            // missing input-injection permission, must fail the run instead of recording no scroll.
            try {
                list.setGestureMargin(device.displayWidth / 5)
                list.fling(direction)
            } catch (_: StaleObjectException) {
            }
            device.waitForIdle(SETTLE_MS)
        }
    }

    /** Visits each bottom-bar tab and scrolls Library, ending back on Home. */
    fun MacrobenchmarkScope.switchTabs() {
        TABS.forEach { label ->
            // The tab icon carries the label as its content description; the text label may be hidden.
            val tab =
                device.wait(Until.findObject(By.desc(label)), FIND_TIMEOUT_MS)
                    ?: device.findObject(By.text(label))
                    ?: return
            tab.click()
            device.waitForIdle(SETTLE_MS)
            if (label == "Library") scrollList(downFlings = 1)
        }
    }

    /** Opens Settings from the top bar, scrolls it, and leaves with Back. */
    fun MacrobenchmarkScope.openAndCloseSettings() {
        device.wait(Until.findObject(By.desc("Settings")), FIND_TIMEOUT_MS)?.click() ?: return
        device.waitForIdle(SETTLE_MS)
        scrollList(downFlings = 1)
        device.pressBack()
        device.waitForIdle(SETTLE_MS)
    }
}
