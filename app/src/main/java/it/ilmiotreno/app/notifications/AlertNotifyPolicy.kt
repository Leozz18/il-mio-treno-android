package it.ilmiotreno.app.notifications

/**
 * Due eventi ravvicinati sullo stesso ID (es. due cambi binario) devono
 * ri-vibrare / ri-allertare: niente onlyAlertOnce; cancel prima di notify.
 */
object AlertNotifyPolicy {
    const val ONLY_ALERT_ONCE = false
    fun shouldCancelBeforeRepublish(): Boolean = true
}
