package it.ilmiotreno.app.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class AdaptivePollerTest {

    private val noJitter = Random(seed = 0)

    @Test
    fun `near events use 30s when mancanti le 2`() {
        assertEquals(30_000L, AdaptivePoller.nextIntervalMs(0, 0, noJitter))
        assertEquals(30_000L, AdaptivePoller.nextIntervalMs(1, 0, noJitter))
        assertEquals(30_000L, AdaptivePoller.nextIntervalMs(2, 0, noJitter))
        assertEquals(30_000L, AdaptivePoller.nextIntervalMs(-1, 0, noJitter))
    }

    @Test
    fun `mid range uses 60s`() {
        assertEquals(60_000L, AdaptivePoller.nextIntervalMs(3, 0, noJitter))
        assertEquals(60_000L, AdaptivePoller.nextIntervalMs(5, 0, noJitter))
    }

    @Test
    fun `far uses 120s`() {
        assertEquals(120_000L, AdaptivePoller.nextIntervalMs(6, 0, noJitter))
        assertEquals(120_000L, AdaptivePoller.nextIntervalMs(20, 0, noJitter))
    }

    @Test
    fun `errors override distance with exponential backoff`() {
        val e1 = AdaptivePoller.nextIntervalMs(mancanti = 0, consecutiveErrors = 1, random = noJitter)
        val e2 = AdaptivePoller.nextIntervalMs(mancanti = 0, consecutiveErrors = 2, random = noJitter)
        val e3 = AdaptivePoller.nextIntervalMs(mancanti = 0, consecutiveErrors = 3, random = noJitter)
        assertTrue(e1 >= AdaptivePoller.BASE_ERROR_MS)
        assertTrue(e2 >= e1)
        assertTrue(e3 >= e2)
        assertTrue(e3 <= AdaptivePoller.INTERVAL_MAX_BACKOFF_MS * 1.25)
    }

    @Test
    fun `backoff caps at max`() {
        val high = AdaptivePoller.errorBackoffMs(consecutiveErrors = 20, random = noJitter)
        assertTrue(high <= AdaptivePoller.INTERVAL_MAX_BACKOFF_MS * 1.25)
    }

    @Test
    fun `jitter is deterministic with fixed random`() {
        val a = AdaptivePoller.errorBackoffMs(2, Random(42))
        val b = AdaptivePoller.errorBackoffMs(2, Random(42))
        assertEquals(a, b)
    }

    @Test
    fun `near boarding uses 30s when poll mancanti to salita is small`() {
        // Simula TrainLogic.pollMancanti verso salita = 1
        assertEquals(30_000L, AdaptivePoller.nextIntervalMs(1, 0, noJitter))
        // Lontano dalla salita ancora → 120s
        assertEquals(120_000L, AdaptivePoller.nextIntervalMs(8, 0, noJitter))
    }
}
