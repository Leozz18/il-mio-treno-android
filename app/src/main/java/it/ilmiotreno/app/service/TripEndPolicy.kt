package it.ilmiotreno.app.service

/**
 * Politica di chiusura del monitoraggio viaggio (pura, testabile).
 *
 * Nelle chiusure automatiche (arrivo, fermata superata, timeout) le notifiche
 * di avviso devono restare visibili; si rimuove solo la ongoing.
 * Gli avvisi si cancellano solo su "Termina viaggio" avviato dall'utente.
 */
object TripEndPolicy {

    fun cancelAlertNotifications(userInitiatedStop: Boolean): Boolean = userInitiatedStop

    fun cancelOngoingNotification(): Boolean = true
}
