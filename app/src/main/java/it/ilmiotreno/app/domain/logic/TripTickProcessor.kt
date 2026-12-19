package it.ilmiotreno.app.domain.logic

import it.ilmiotreno.app.domain.model.AndamentoTreno
import it.ilmiotreno.app.domain.model.BinarioStato
import it.ilmiotreno.app.domain.model.Fermata
import it.ilmiotreno.app.domain.model.GpsContext
import it.ilmiotreno.app.domain.model.TipoBinario
import it.ilmiotreno.app.domain.model.TripSessionState

/**
 * Logica pura di un tick di monitoraggio viaggio (testabile senza Service Android).
 */
object TripTickProcessor {

    /** Timeout di sicurezza: dopo 6 ore il service si ferma da solo. */
    const val SAFETY_TIMEOUT_MS = 6L * 60L * 60L * 1000L

    data class AlertFlags(
        val twoStopsAwayFired: Boolean = false,
        val arrivalFired: Boolean = false,
        val gpsTwoStopsAwayFired: Boolean = false,
        val stopPassedFired: Boolean = false,
        val previousPlatformNumero: String? = null,
    )

    enum class EndReason {
        ARRIVO_REALE_DISCESA,
        TRENO_ARRIVATO,
        STOP_PASSED_HANDLED,
        SAFETY_TIMEOUT,
    }

    data class Result(
        val events: List<AlertEvaluator.AlertEvent>,
        val flags: AlertFlags,
        val shouldEndTrip: Boolean,
        val endReason: EndReason?,
        /** Valore per [AdaptivePoller] (salita se non ancora salito). */
        val pollMancanti: Int,
        val idxProssima: Int,
        val idxSalita: Int,
        val idxDiscesa: Int,
        val currentPlatform: BinarioStato,
    )

    fun process(
        session: TripSessionState,
        andamento: AndamentoTreno,
        gps: GpsContext? = null,
        nowMs: Long = System.currentTimeMillis(),
    ): Result {
        val fermate = andamento.fermate
        val salitaIdx = indexOfStation(fermate, session.salita)
        val discesaIdx = indexOfStation(fermate, session.discesa)
        val idxProssima = TrainLogic.indiceProssima(fermate, andamento)
        val currentPlatform = TrainLogic.statoBinario(fermate.getOrNull(salitaIdx.coerceAtLeast(0)))
        val previousPlatform = session.previousPlatformNumero?.let {
            BinarioStato(numero = it, tipo = TipoBinario.Effettivo)
        }

        val discesaFermata = fermate.getOrNull(discesaIdx)
        val discesaSoppressa = TrainLogic.fermataSoppressa(discesaFermata, andamento.fermateSoppresse)

        val gpsDist = gpsDistanceToDiscesa(gps, discesaFermata)

        val events = AlertEvaluator.evaluate(
            previousPlatform = previousPlatform,
            currentPlatform = currentPlatform,
            viaggioActive = true,
            idxDiscesa = discesaIdx,
            idxProssima = idxProssima,
            gpsDistanceToDiscesaMeters = gpsDist,
            discesaSoppressa = discesaSoppressa,
            arrivato = andamento.arrivato,
            twoStopsAwayFired = session.twoStopsAwayFired,
            arrivalFired = session.arrivalFired,
            gpsTwoStopsAwayFired = session.gpsTwoStopsAwayFired,
            stopPassedFired = session.stopPassedFired,
        )

        var twoStops = session.twoStopsAwayFired
        var arrival = session.arrivalFired
        var gpsTwo = session.gpsTwoStopsAwayFired
        var stopPassed = session.stopPassedFired
        var prevPlat = session.previousPlatformNumero

        for (event in events) {
            when (event) {
                is AlertEvaluator.AlertEvent.PlatformChanged -> prevPlat = event.to
                is AlertEvaluator.AlertEvent.TwoStopsAway -> {
                    twoStops = true
                    if (gpsDist != null &&
                        gpsDist <= AlertEvaluator.GPS_TWO_STOPS_MAX_METERS &&
                        gpsDist > AlertEvaluator.GPS_ARRIVAL_METERS
                    ) {
                        gpsTwo = true
                    }
                }
                is AlertEvaluator.AlertEvent.Arrival -> {
                    arrival = true
                    // Salto da ≥3 fermate a mancanti 0: non emettere TwoStopsAway al tick successivo.
                    twoStops = true
                }
                is AlertEvaluator.AlertEvent.StopPassed -> {
                    stopPassed = true
                    twoStops = true
                }
            }
        }

        if (currentPlatform.tipo == TipoBinario.Effettivo) {
            prevPlat = currentPlatform.numero
        }

        val flags = AlertFlags(
            twoStopsAwayFired = twoStops,
            arrivalFired = arrival,
            gpsTwoStopsAwayFired = gpsTwo,
            stopPassedFired = stopPassed,
            previousPlatformNumero = prevPlat,
        )

        val pollMancanti = TrainLogic.pollMancanti(fermate, andamento, salitaIdx, discesaIdx)

        val (shouldEnd, reason) = decideEnd(
            session = session,
            andamento = andamento,
            discesaFermata = discesaFermata,
            flags = flags,
            nowMs = nowMs,
        )

        return Result(
            events = events,
            flags = flags,
            shouldEndTrip = shouldEnd,
            endReason = reason,
            pollMancanti = pollMancanti,
            idxProssima = idxProssima,
            idxSalita = salitaIdx,
            idxDiscesa = discesaIdx,
            currentPlatform = currentPlatform,
        )
    }

    fun decideEnd(
        session: TripSessionState,
        andamento: AndamentoTreno,
        discesaFermata: Fermata?,
        flags: AlertFlags,
        nowMs: Long = System.currentTimeMillis(),
    ): Pair<Boolean, EndReason?> {
        val started = session.startedAtMs
        if (started != null && nowMs - started >= SAFETY_TIMEOUT_MS) {
            return true to EndReason.SAFETY_TIMEOUT
        }
        if (discesaFermata?.arrivoReale != null) {
            return true to EndReason.ARRIVO_REALE_DISCESA
        }
        if (andamento.arrivato) {
            return true to EndReason.TRENO_ARRIVATO
        }
        // Superata la discesa e avviso già emesso (o catch-up appena fatto in questo tick)
        if (flags.stopPassedFired || flags.arrivalFired) {
            val idxD = indexOfStation(andamento.fermate, session.discesa)
            val idxP = TrainLogic.indiceProssima(andamento.fermate, andamento)
            if (TrainLogic.stopPassed(idxD, idxP) && flags.stopPassedFired) {
                return true to EndReason.STOP_PASSED_HANDLED
            }
        }
        return false to null
    }

    fun indexOfStation(fermate: List<Fermata>, name: String?): Int {
        if (name.isNullOrBlank()) return 0
        val idx = fermate.indexOfFirst {
            TrainLogic.titolo(it.stazione).equals(TrainLogic.titolo(name), ignoreCase = true) ||
                it.stazione.equals(name, ignoreCase = true)
        }
        return if (idx >= 0) idx else 0
    }

    private fun gpsDistanceToDiscesa(gps: GpsContext?, discesa: Fermata?): Double? {
        val pos = gps?.posizione ?: return null
        if (!LocationFreshness.isUsable(pos.at, pos.precisione)) return null
        if (discesa == null) return null
        val coord = gps.coordinate[discesa.id] ?: return null
        return TrainLogic.distanzaMetri(pos, coord)
    }
}
