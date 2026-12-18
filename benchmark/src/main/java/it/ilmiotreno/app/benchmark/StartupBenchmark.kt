package it.ilmiotreno.app.benchmark

import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Stub macrobenchmark avvio cold/warm.
 * Esegui con buildType `benchmark` sul device.
 */
@RunWith(AndroidJUnit4::class)
class StartupBenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun startupCold() = benchmarkRule.measureRepeated(
        packageName = PACKAGE,
        metrics = listOf(StartupTimingMetric()),
        iterations = 3,
        startupMode = StartupMode.COLD,
    ) {
        startActivityAndWait()
    }

    companion object {
        // defaultConfig applicationId; debug ha suffix .debug
        const val PACKAGE = "it.ilmiotreno.app"
    }
}
