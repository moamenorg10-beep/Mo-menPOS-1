package com.moamen.pos.baselineprofile

import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProductGridScrollBenchmark {
    private companion object {
        const val GRID_WAIT_TIMEOUT_MS = 10_000L
        const val SCROLL_COUNT = 5
        const val SWIPE_EDGE_INSET_PX = 20
        const val SWIPE_STEPS = 12
    }

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun scrollProductGrid() {
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        val packageName = "com.moamen.pos.benchmark"

        benchmarkRule.measureRepeated(
            packageName = packageName,
            metrics = listOf(FrameTimingMetric()),
            iterations = 5,
            setupBlock = { startActivityAndWait() },
        ) {
            val grid =
                device.wait(
                    Until.findObject(By.res(packageName, "pos_products_grid")),
                    GRID_WAIT_TIMEOUT_MS,
                )
            assertNotNull("Log in and open the POS screen before running this benchmark.", grid)
            val bounds = requireNotNull(grid).visibleBounds
            repeat(SCROLL_COUNT) {
                device.swipe(
                    bounds.centerX(),
                    bounds.bottom - SWIPE_EDGE_INSET_PX,
                    bounds.centerX(),
                    bounds.top + SWIPE_EDGE_INSET_PX,
                    SWIPE_STEPS,
                )
            }
        }
    }
}
