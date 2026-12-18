package it.ilmiotreno.app.service

import kotlin.math.min
import kotlin.random.Random

/**
 * Calcolo intervallo di polling adattivo (puro, unit-testabile).
 *
 * - Vicino agli eventi (mancanti ≤ 2): ~30s — anche verso la *salita* se non ancora salito
 * - Lontano: intervalli più ampi
 * - Errori: backoff esponenziale + jitter
 */
object AdaptivePoller {

    const val INTERVAL_NEAR_MS = 30_000L
    const val INTERVAL_MID_MS = 60_000L
    const val INTERVAL_FAR_MS = 120_000L
    const val INTERVAL_MAX_BACKOFF_MS = 5 * 60_000L
    const val BASE_ERROR_MS = 30_000L

    /**
     * @param mancanti fermate rilevanti ([TrainLogic.pollMancanti]); negativo se già passata
     * @param consecutiveErrors errori di rete consecutivi (0 = ok)
     * @param random sorgente jitter (iniettabile nei test)
     */
    fun nextIntervalMs(
        mancanti: Int,
        consecutiveErrors: Int = 0,
        random: Random = Random.Default,
    ): Long {
        if (consecutiveErrors > 0) {
            return errorBackoffMs(consecutiveErrors, random)
        }
        return when {
            mancanti <= 2 -> INTERVAL_NEAR_MS
            mancanti <= 5 -> INTERVAL_MID_MS
            else -> INTERVAL_FAR_MS
        }
    }

    fun errorBackoffMs(
        consecutiveErrors: Int,
        random: Random = Random.Default,
    ): Long {
        val exp = min(consecutiveErrors - 1, 4).coerceAtLeast(0)
        val base = BASE_ERROR_MS * (1L shl exp)
        val capped = min(base, INTERVAL_MAX_BACKOFF_MS)
        val jitter = (capped * 0.2).toLong().coerceAtLeast(1L)
        return capped + random.nextLong(0L, jitter + 1L)
    }
}
