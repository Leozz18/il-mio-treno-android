package it.ilmiotreno.app.domain.logic

/**
 * Criteri puri per accettare un fix GPS (evita last-known vecchio → falso arrivo).
 */
object LocationFreshness {

    /** Scarta fix più vecchi di 2 minuti. */
    const val MAX_AGE_MS = 120_000L

    /** Scarta accuracy peggiore di 500 m. */
    const val MAX_ACCURACY_METERS = 500.0

    fun isUsable(
        atMs: Long?,
        accuracyMeters: Double?,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean {
        if (atMs == null || atMs <= 0L) return false
        if (nowMs - atMs > MAX_AGE_MS) return false
        if (accuracyMeters != null && accuracyMeters > MAX_ACCURACY_METERS) return false
        return true
    }
}
