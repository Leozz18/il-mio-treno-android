package it.ilmiotreno.app.benchmark

import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Stub macrobenchmark scroll timeline fermate.
 */
@RunWith(AndroidJUnit4::class)
class ScrollBenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun scrollTimeline() = benchmarkRule.measureRepeated(
        packageName = StartupBenchmark.PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        iterations = 3,
        startupMode = StartupMode.WARM,
    ) {
        startActivityAndWait()
        val scrollable = device.findObject(By.scrollable(true))
        scrollable?.swipe(Direction.DOWN, 0.8f)
    }
}
