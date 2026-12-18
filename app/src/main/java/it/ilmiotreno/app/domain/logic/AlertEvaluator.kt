package it.ilmiotreno.app.domain.logic

import it.ilmiotreno.app.domain.model.BinarioStato

/**
 * Regole avvisi (PWA + catch-up per polling lento / galleria).
 * Pattern vibrazione = quelli dei canali notifica (ms on/off).
 */
object AlertEvaluator {

    /** Cambio binario effettivo: `[200, 100, 200]`. */
    val VIBRATE_PLATFORM_CHANGED: LongArray = longArrayOf(200, 100, 200)

    /** Mancano due fermate / GPS 900–3000 m: `[150, 80, 150]`. */
    val VIBRATE_TWO_STOPS_AWAY: LongArray = longArrayOf(150, 80, 150)

    /** Prossima = discesa / GPS ≤ 900 m: `[400, 150, 400, 150, 600]`. */
    val VIBRATE_ARRIVAL: LongArray = longArrayOf(400, 150, 400, 150, 600)

    const val GPS_ARRIVAL_METERS = 900.0
    const val GPS_TWO_STOPS_MAX_METERS = 3000.0

    sealed class AlertEvent {
        data class PlatformChanged(val from: String, val to: String) : AlertEvent()
        data object TwoStopsAway : AlertEvent()
        data object Arrival : AlertEvent()
        /** Discesa già superata (indici / orari) senza aver avvisato in tempo. */
        data object StopPassed : AlertEvent()
    }

    /**
     * @param previousPlatform binario mostrato in precedenza
     * @param currentPlatform stato binario attuale (fermata di salita)
     * @param viaggioActive modalità viaggio attiva
     * @param idxDiscesa indice fermata di discesa
     * @param idxProssima [TrainLogic.indiceProssima]
     * @param gpsDistanceToDiscesaMeters distanza GPS alla discesa, se nota e fresca
     * @param discesaSoppressa se la fermata di discesa è soppressa non si avvisa
     * @param arrivato treno arrivato a destinazione
     * @param twoStopsAwayFired già emesso avviso "due fermate"
     * @param arrivalFired già emesso overlay arrivo
     * @param gpsTwoStopsAwayFired già emesso avviso GPS avvicinamento
     * @param stopPassedFired già emesso "hai superato la fermata"
     */
    fun evaluate(
        previousPlatform: BinarioStato?,
        currentPlatform: BinarioStato,
        viaggioActive: Boolean,
        idxDiscesa: Int,
        idxProssima: Int,
        gpsDistanceToDiscesaMeters: Double? = null,
        discesaSoppressa: Boolean = false,
        arrivato: Boolean = false,
        twoStopsAwayFired: Boolean = false,
        arrivalFired: Boolean = false,
        gpsTwoStopsAwayFired: Boolean = false,
        stopPassedFired: Boolean = false,
    ): List<AlertEvent> {
        val out = mutableListOf<AlertEvent>()

        if (TrainLogic.platformChanged(previousPlatform, currentPlatform)) {
            out += AlertEvent.PlatformChanged(
                from = previousPlatform!!.numero,
                to = currentPlatform.numero,
            )
        }

        if (!viaggioActive || discesaSoppressa) return out

        val mancanti = idxDiscesa - idxProssima

        var arrivalEmitted = false
        if (TrainLogic.arrivalNext(idxDiscesa, idxProssima) && !arrivalFired) {
            out += AlertEvent.Arrival
            arrivalEmitted = true
        }

        var stopPassedEmitted = false
        if (TrainLogic.stopPassed(idxDiscesa, idxProssima) && !stopPassedFired) {
            out += AlertEvent.StopPassed
            stopPassedEmitted = true
        }

        // TwoStopsAway solo se non già oltre la discesa e non nello stesso tick di Arrival/StopPassed.
        val suppressTwoStops = mancanti < 0 || arrivalEmitted || stopPassedEmitted
        if (!suppressTwoStops &&
            TrainLogic.twoStopsAway(idxDiscesa, idxProssima) &&
            !twoStopsAwayFired
        ) {
            out += AlertEvent.TwoStopsAway
        }

        val dist = gpsDistanceToDiscesaMeters
        if (dist != null && mancanti >= 0 && !arrivato) {
            if (
                !suppressTwoStops &&
                dist <= GPS_TWO_STOPS_MAX_METERS &&
                dist > GPS_ARRIVAL_METERS &&
                !gpsTwoStopsAwayFired
            ) {
                if (out.none { it is AlertEvent.TwoStopsAway }) {
                    out += AlertEvent.TwoStopsAway
                }
            }
            if (dist <= GPS_ARRIVAL_METERS && !arrivalFired && !arrivalEmitted && !stopPassedEmitted) {
                out += AlertEvent.Arrival
            }
        }

        return out
    }

    fun vibratePattern(event: AlertEvent): LongArray = when (event) {
        is AlertEvent.PlatformChanged -> VIBRATE_PLATFORM_CHANGED
        is AlertEvent.TwoStopsAway -> VIBRATE_TWO_STOPS_AWAY
        is AlertEvent.Arrival, is AlertEvent.StopPassed -> VIBRATE_ARRIVAL
    }
}
