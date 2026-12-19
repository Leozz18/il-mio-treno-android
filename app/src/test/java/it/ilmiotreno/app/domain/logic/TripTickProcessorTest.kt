package it.ilmiotreno.app.domain.logic

import it.ilmiotreno.app.domain.model.AndamentoTreno
import it.ilmiotreno.app.domain.model.BinarioStato
import it.ilmiotreno.app.domain.model.Fermata
import it.ilmiotreno.app.domain.model.GpsContext
import it.ilmiotreno.app.domain.model.GpsPosizione
import it.ilmiotreno.app.domain.model.TipoBinario
import it.ilmiotreno.app.domain.model.TrainKey
import it.ilmiotreno.app.domain.model.TripSessionState
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TripTickProcessorTest {

    private val key = TrainKey("3665", "S02706", "1796770800000")

    private fun fermate(): List<Fermata> = listOf(
        Fermata(stazione = "CONEGLIANO", id = "S1", binarioEffettivoPartenzaDescrizione = "3"),
        Fermata(stazione = "SPRESIANO", id = "S2"),
        Fermata(stazione = "TREVISO CENTRALE", id = "S3"),
        Fermata(stazione = "PREGANZIOL", id = "S4"),
        Fermata(stazione = "MOGLIANO VENETO", id = "S5"),
        Fermata(stazione = "VENEZIA MESTRE", id = "S6"),
    )

    private fun session(
        salita: String = "SPRESIANO",
        discesa: String = "VENEZIA MESTRE",
        startedAtMs: Long = System.currentTimeMillis(),
        twoStops: Boolean = false,
        arrival: Boolean = false,
        stopPassed: Boolean = false,
        prevPlat: String? = null,
    ) = TripSessionState(
        trainKey = key,
        salita = salita,
        discesa = discesa,
        twoStopsAwayFired = twoStops,
        arrivalFired = arrival,
        stopPassedFired = stopPassed,
        previousPlatformNumero = prevPlat,
        startedAtMs = startedAtMs,
    )

    private fun andamento(
        modifiche: Map<Int, Fermata.() -> Fermata> = emptyMap(),
        nonPartito: Boolean = false,
        arrivato: Boolean = false,
    ): AndamentoTreno {
        val base = fermate()
        val f = base.mapIndexed { i, fermata ->
            modifiche[i]?.invoke(fermata) ?: fermata
        }
        return AndamentoTreno(
            numeroTreno = 3665,
            fermate = f,
            nonPartito = nonPartito,
            arrivato = arrivato,
            fermateSoppresse = emptyList(),
        )
    }

    @Test
    fun `discesa saltata with twoStopsAwayFired false emits only StopPassed`() {
        // Discesa Preganziol (3); treno già oltre → mancanti < 0; nessun TwoStopsAway/Arrival
        val t = System.currentTimeMillis()
        val and = andamento(
            mapOf(
                0 to { copy(partenzaReale = t) },
                1 to { copy(partenzaReale = t) },
                2 to { copy(partenzaReale = t) },
                3 to { copy(partenzaReale = t) },
            ),
        )
        val result = TripTickProcessor.process(
            session(discesa = "PREGANZIOL", twoStops = false, arrival = false, stopPassed = false),
            and,
        )
        assertTrue(TrainLogic.stopPassed(result.idxDiscesa, result.idxProssima))
        assertEquals(
            listOf(AlertEvaluator.AlertEvent.StopPassed),
            result.events.filter {
                it is AlertEvaluator.AlertEvent.TwoStopsAway ||
                    it is AlertEvaluator.AlertEvent.Arrival ||
                    it is AlertEvaluator.AlertEvent.StopPassed
            },
        )
        assertTrue(result.flags.stopPassedFired)
        assertFalse(result.flags.arrivalFired)
        assertTrue(result.flags.twoStopsAwayFired)
        assertTrue(result.shouldEndTrip)
        assertEquals(TripTickProcessor.EndReason.STOP_PASSED_HANDLED, result.endReason)
    }

    @Test
    fun `arrival only when mancanti exactly zero — no TwoStopsAway same tick`() {
        val t = System.currentTimeMillis()
        val and = andamento(
            mapOf(
                0 to { copy(partenzaReale = t) },
                1 to { copy(partenzaReale = t) },
                2 to { copy(partenzaReale = t) },
                3 to { copy(partenzaReale = t) },
                4 to { copy(partenzaReale = t) },
            ),
        )
        val result = TripTickProcessor.process(
            session(discesa = "VENEZIA MESTRE", twoStops = false, arrival = false),
            and,
        )
        assertEquals(0, result.idxDiscesa - result.idxProssima)
        assertTrue(result.events.any { it is AlertEvaluator.AlertEvent.Arrival })
        assertFalse(result.events.any { it is AlertEvaluator.AlertEvent.TwoStopsAway })
        assertFalse(result.events.any { it is AlertEvaluator.AlertEvent.StopPassed })
        assertTrue(result.flags.twoStopsAwayFired)
        assertTrue(result.flags.arrivalFired)
    }

    @Test
    fun `second tick after Arrival with flags emits no events`() {
        val t = System.currentTimeMillis()
        // Tick 1: salto da 3 fermate a mancanti 0 (prossima = discesa Mestre)
        val and = andamento(
            mapOf(
                0 to { copy(partenzaReale = t) },
                1 to { copy(partenzaReale = t) },
                2 to { copy(partenzaReale = t) },
                3 to { copy(partenzaReale = t) },
                4 to { copy(partenzaReale = t) },
            ),
        )
        val tick1 = TripTickProcessor.process(
            session(discesa = "VENEZIA MESTRE", twoStops = false, arrival = false),
            and,
        )
        assertEquals(0, tick1.idxDiscesa - tick1.idxProssima)
        assertEquals(
            listOf(AlertEvaluator.AlertEvent.Arrival),
            tick1.events.filter {
                it is AlertEvaluator.AlertEvent.TwoStopsAway ||
                    it is AlertEvaluator.AlertEvent.Arrival ||
                    it is AlertEvaluator.AlertEvent.StopPassed
            },
        )
        assertTrue(tick1.flags.twoStopsAwayFired)
        assertTrue(tick1.flags.arrivalFired)

        val tick2 = TripTickProcessor.process(
            session(
                discesa = "VENEZIA MESTRE",
                twoStops = tick1.flags.twoStopsAwayFired,
                arrival = tick1.flags.arrivalFired,
                stopPassed = tick1.flags.stopPassedFired,
            ),
            and,
        )
        assertTrue(tick2.events.isEmpty())
    }

    @Test
    fun `two stops fires only when mancanti is 1`() {
        val t = System.currentTimeMillis()
        // Partito fino a Preganziol (3); prossima = Mogliano (4); discesa Mestre (5) → mancanti = 1
        val and = andamento(
            mapOf(
                0 to { copy(partenzaReale = t) },
                1 to { copy(partenzaReale = t) },
                2 to { copy(partenzaReale = t) },
                3 to { copy(partenzaReale = t) },
            ),
        )
        val result = TripTickProcessor.process(
            session(discesa = "VENEZIA MESTRE", twoStops = false, arrival = false),
            and,
        )
        assertEquals(1, result.idxDiscesa - result.idxProssima)
        assertTrue(result.events.any { it is AlertEvaluator.AlertEvent.TwoStopsAway })
        assertFalse(result.events.any { it is AlertEvaluator.AlertEvent.Arrival })
        assertFalse(result.events.any { it is AlertEvaluator.AlertEvent.StopPassed })
    }

    @Test
    fun `arrivoReale on discesa ends trip even if arrivalFired false`() {
        val t = System.currentTimeMillis()
        val and = andamento(
            mapOf(
                0 to { copy(partenzaReale = t) },
                5 to { copy(arrivoReale = t) },
            ),
        )
        val result = TripTickProcessor.process(session(arrival = false), and)
        assertTrue(result.shouldEndTrip)
        assertEquals(TripTickProcessor.EndReason.ARRIVO_REALE_DISCESA, result.endReason)
    }

    @Test
    fun `safety timeout ends trip`() {
        val and = andamento(nonPartito = true)
        val started = 1_000L
        val now = started + TripTickProcessor.SAFETY_TIMEOUT_MS + 1
        val result = TripTickProcessor.process(
            session(startedAtMs = started),
            and,
            nowMs = now,
        )
        assertTrue(result.shouldEndTrip)
        assertEquals(TripTickProcessor.EndReason.SAFETY_TIMEOUT, result.endReason)
    }

    @Test
    fun `platform change before boarding still detected`() {
        val and = andamento(nonPartito = true)
        val sess = session(
            salita = "CONEGLIANO",
            discesa = "VENEZIA MESTRE",
            prevPlat = "1",
        )
        // Conegliano ha binario effettivo 3
        val result = TripTickProcessor.process(sess, and)
        assertTrue(
            result.events.any {
                it is AlertEvaluator.AlertEvent.PlatformChanged && it.from == "1" && it.to == "3"
            },
        )
    }

    @Test
    fun `poll mancanti uses salita when not boarded`() {
        val and = andamento(nonPartito = true)
        // Salita Spreaiano (1), treno all'origine → poll verso salita = 1
        val result = TripTickProcessor.process(
            session(salita = "SPRESIANO", discesa = "VENEZIA MESTRE"),
            and,
        )
        assertEquals(1, result.pollMancanti)
        assertEquals(AdaptivePollerNearExpectation.NEAR, when {
            result.pollMancanti <= 2 -> AdaptivePollerNearExpectation.NEAR
            else -> AdaptivePollerNearExpectation.FAR
        })
    }

    @Test
    fun `stale gps does not trigger arrival`() {
        val t = System.currentTimeMillis()
        val and = andamento(
            mapOf(0 to { copy(partenzaReale = t) }),
        )
        val staleGps = GpsContext(
            posizione = GpsPosizione(
                lat = 45.482,
                lon = 12.232,
                precisione = 20.0,
                at = t - LocationFreshness.MAX_AGE_MS - 1_000L,
            ),
            coordinate = mapOf("S6" to it.ilmiotreno.app.domain.model.CoordinateStazione(45.482, 12.232)),
        )
        val result = TripTickProcessor.process(
            session(salita = "CONEGLIANO", discesa = "VENEZIA MESTRE"),
            and,
            gps = staleGps,
            nowMs = t,
        )
        assertFalse(result.events.any { it is AlertEvaluator.AlertEvent.Arrival })
    }

    private enum class AdaptivePollerNearExpectation { NEAR, FAR }
}

class AlertEvaluatorThresholdTest {

    @Test
    fun `arrival exact zero stopPassed when negative`() {
        assertTrue(TrainLogic.twoStopsAway(5, 4)) // mancanti 1
        assertTrue(TrainLogic.twoStopsAway(5, 5)) // mancanti 0 (helper); AlertEvaluator lo sopprime se Arrival
        assertFalse(TrainLogic.twoStopsAway(5, 6)) // mancanti < 0
        assertTrue(TrainLogic.arrivalNext(5, 5))
        assertFalse(TrainLogic.arrivalNext(5, 6))
        assertTrue(TrainLogic.stopPassed(5, 6))
        assertFalse(TrainLogic.stopPassed(5, 5))
    }
}

class LocationFreshnessTest {

    @Test
    fun `rejects old or inaccurate fixes`() {
        val now = 1_000_000L
        assertTrue(LocationFreshness.isUsable(now - 60_000, 50.0, now))
        assertFalse(LocationFreshness.isUsable(now - LocationFreshness.MAX_AGE_MS - 1, 50.0, now))
        assertFalse(LocationFreshness.isUsable(now - 10_000, 501.0, now))
        assertFalse(LocationFreshness.isUsable(null, 20.0, now))
    }
}
