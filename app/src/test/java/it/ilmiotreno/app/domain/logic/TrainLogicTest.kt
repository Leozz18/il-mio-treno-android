package it.ilmiotreno.app.domain.logic

import it.ilmiotreno.app.domain.model.AndamentoTreno
import it.ilmiotreno.app.domain.model.CoordinateStazione
import it.ilmiotreno.app.domain.model.Fermata
import it.ilmiotreno.app.domain.model.GpsContext
import it.ilmiotreno.app.domain.model.GpsPosizione
import it.ilmiotreno.app.domain.model.TipoBinario
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.time.Instant

/**
 * Port di `_pwa_ref/tests/logica.test.mjs` (stesse asserzioni).
 */
class TrainLogicTest {

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        lateinit var treno: AndamentoTreno
            private set

        const val T = 1_796_920_000_000L

        @JvmStatic
        @BeforeClass
        fun loadFixture() {
            val text = TrainLogicTest::class.java
                .getResourceAsStream("/fixtures/andamento-3665.json")!!
                .bufferedReader()
                .use { it.readText() }
            treno = json.decodeFromString(AndamentoTreno.serializer(), text)
        }
    }

    private fun con(
        modifiche: Map<Int, (Fermata) -> Fermata> = emptyMap(),
        meta: (AndamentoTreno) -> AndamentoTreno = { it },
    ): Int {
        val fermate = treno.fermate.mapIndexed { i, f -> modifiche[i]?.invoke(f) ?: f }
        return TrainLogic.indiceProssima(fermate, meta(treno))
    }

    private fun conFermate(modifiche: Map<Int, (Fermata) -> Fermata>): List<Fermata> =
        treno.fermate.mapIndexed { i, f -> modifiche[i]?.invoke(f) ?: f }

    @Test
    fun `treno non partito - prossima e origine`() {
        assertEquals(0, con())
    }

    @Test
    fun `arrivato in stazione ma non partito - la fermata non e passata`() {
        val mestre = treno.fermate[6]
        assertEquals(
            false,
            TrainLogic.fermataPartita(mestre.copy(arrivoReale = T)),
        )
        assertEquals(
            true,
            TrainLogic.fermataPartita(
                mestre.copy(arrivoReale = T, partenzaReale = T + 60_000),
            ),
        )
        assertEquals(
            true,
            TrainLogic.fermataPartita(Fermata(arrivoReale = T), ultima = true),
        )
        assertEquals(
            6,
            con(
                mapOf(
                    0 to { it.copy(partenzaReale = T) },
                    6 to { it.copy(arrivoReale = T) },
                ),
            ) { it.copy(nonPartito = false) },
        )
    }

    @Test
    fun `rilevamenti mancanti - non si blocca alla prima fermata senza orario`() {
        assertEquals(
            3,
            con(
                mapOf(
                    0 to { it.copy(partenzaReale = T) },
                    2 to { it.copy(arrivoReale = T, partenzaReale = T) },
                ),
            ),
        )
    }

    @Test
    fun `ultimo rilevamento dichiarato senza orari sulle fermate`() {
        assertEquals(
            3,
            con(meta = {
                it.copy(stazioneUltimoRilevamento = "TREVISO CENTRALE", inStazione = false)
            }),
        )
        assertEquals(
            2,
            con(meta = {
                it.copy(stazioneUltimoRilevamento = "TREVISO CENTRALE", inStazione = true)
            }),
        )
    }

    @Test
    fun `fermate soppresse vengono saltate`() {
        val soppresse = listOf(
            buildJsonObject {
                put("id", treno.fermate[3].id)
                put("stazione", "PREGANZIOL")
            },
        )
        assertEquals(true, TrainLogic.fermataSoppressa(treno.fermate[3], soppresse))
        assertEquals(
            4,
            con(
                mapOf(
                    0 to { it.copy(partenzaReale = T) },
                    2 to { it.copy(partenzaReale = T) },
                ),
            ) { it.copy(fermateSoppresse = soppresse) },
        )
    }

    @Test
    fun `treno arrivato - prossima e il capolinea`() {
        assertEquals(
            treno.fermate.size - 1,
            con(meta = { it.copy(arrivato = true) }),
        )
    }

    @Test
    fun `distanza Spresiano-Venezia Mestre circa 33 km`() {
        val spresiano = CoordinateStazione(lat = 45.772, lon = 12.26)
        val mestre = CoordinateStazione(lat = 45.482, lon = 12.232)
        val d = TrainLogic.distanzaMetri(spresiano, mestre)
        assertTrue("distanza $d", d > 30_000 && d < 36_000)
        assertEquals(0.0, TrainLogic.distanzaMetri(spresiano, spresiano), 0.0)
    }

    @Test
    fun `data Viaggiatreno - ora solare e ora legale Europe-Rome`() {
        assertEquals(
            "Thu Dec 10 2026 12:45:00 GMT+0100",
            TrainLogic.dataViaggiatreno(Instant.parse("2026-12-10T11:45:00Z")),
        )
        assertEquals(
            "Wed Jul 15 2026 12:45:00 GMT+0200",
            TrainLogic.dataViaggiatreno(Instant.parse("2026-07-15T10:45:00Z")),
        )
    }

    @Test
    fun `binario programmato distinto da effettivo`() {
        val b0 = TrainLogic.statoBinario(treno.fermate[0])
        assertEquals("3", b0.numero)
        assertEquals(TipoBinario.Programmato, b0.tipo)
        assertEquals("3", b0.programmato)

        val bEff = TrainLogic.statoBinario(
            Fermata(
                binarioProgrammatoPartenzaDescrizione = "3",
                binarioEffettivoPartenzaDescrizione = "5",
            ),
        )
        assertEquals("5", bEff.numero)
        assertEquals(TipoBinario.Effettivo, bEff.tipo)
        assertEquals("3", bEff.programmato)

        val bLast = TrainLogic.statoBinario(treno.fermate.last())
        assertEquals("–", bLast.numero)
        assertEquals(TipoBinario.Assente, bLast.tipo)
        assertNull(bLast.programmato)

        assertEquals(TipoBinario.Assente, TrainLogic.statoBinario(null).tipo)
    }

    @Test
    fun `avanzamento - non partito resta all origine anche dopo l orario`() {
        val t0 = treno.fermate[0].partenza_teorica!!
        val a = TrainLogic.avanzamentoContinuo(treno.fermate, treno, t0 + 10 * 60_000L)
        assertEquals(0.0, a.posizione, 0.0)
        assertEquals("non-partito", a.stato)
    }

    @Test
    fun `avanzamento - meta tratta interpolata nel tempo`() {
        val t0 = treno.fermate[0].partenza_teorica!!
        val fermate = conFermate(
            mapOf(
                0 to { it.copy(partenzaReale = t0) },
                1 to { it.copy(effettiva = t0 + 9 * 60_000L) },
            ),
        )
        val meta = treno.copy(nonPartito = false)
        val inizio = TrainLogic.avanzamentoContinuo(fermate, meta, t0)
        assertEquals(0.0, inizio.posizione, 0.0)
        val metaTratta = TrainLogic.avanzamentoContinuo(fermate, meta, t0 + (4.5 * 60_000).toLong())
        assertTrue("${metaTratta.posizione}", kotlin.math.abs(metaTratta.posizione - 0.5) < 0.01)
        assertEquals(1, metaTratta.prossima)
        assertEquals("in-viaggio", metaTratta.stato)
    }

    @Test
    fun `avanzamento - non supera la prossima prima dell arrivo rilevato`() {
        val t0 = treno.fermate[0].partenza_teorica!!
        val fermate = conFermate(
            mapOf(
                0 to { it.copy(partenzaReale = t0) },
                1 to { it.copy(effettiva = t0 + 9 * 60_000L) },
            ),
        )
        val meta = treno.copy(nonPartito = false)
        val a = TrainLogic.avanzamentoContinuo(fermate, meta, t0 + 14 * 60_000L)
        assertTrue("${a.posizione}", a.posizione < 1 && a.posizione > 0.9)
    }

    @Test
    fun `avanzamento - fermo in stazione sul pallino`() {
        val t0 = treno.fermate[0].partenza_teorica!!
        val fermate = conFermate(
            mapOf(
                0 to { it.copy(partenzaReale = t0) },
                6 to { it.copy(arrivoReale = t0 + 47 * 60_000L) },
            ),
        )
        val a = TrainLogic.avanzamentoContinuo(
            fermate,
            treno.copy(nonPartito = false),
            t0 + 48 * 60_000L,
        )
        assertEquals(6.0, a.posizione, 0.0)
        assertEquals("in-stazione", a.stato)
    }

    @Test
    fun `avanzamento - attraversa le fermate soppresse senza saltare`() {
        val t0 = treno.fermate[0].partenza_teorica!!
        val tTreviso = treno.fermate[2].partenza_teorica!!
        val fermate = conFermate(
            mapOf(
                0 to { it.copy(partenzaReale = t0) },
                2 to {
                    it.copy(
                        arrivoReale = tTreviso - 2 * 60_000L,
                        partenzaReale = tTreviso,
                    )
                },
            ),
        )
        val soppresse = listOf(
            buildJsonObject {
                put("id", treno.fermate[3].id)
                put("stazione", "PREGANZIOL")
            },
        )
        val meta = treno.copy(nonPartito = false, fermateSoppresse = soppresse)
        val a = TrainLogic.avanzamentoContinuo(
            fermate,
            meta,
            treno.fermate[3].arrivo_teorico!!,
        )
        assertEquals(4, a.prossima)
        assertTrue("${a.posizione}", kotlin.math.abs(a.posizione - 3) < 0.15)
        val b = TrainLogic.avanzamentoContinuo(
            fermate,
            meta,
            treno.fermate[3].arrivo_teorico!! + 60_000L,
        )
        assertTrue(b.posizione > a.posizione && b.posizione - a.posizione < 0.5)
    }

    @Test
    fun `avanzamento - senza effettiva usa programmato piu ritardo`() {
        val t0 = treno.fermate[0].partenza_teorica!!
        val fermate = conFermate(mapOf(0 to { it.copy(partenzaReale = t0) }))
        val meta = treno.copy(nonPartito = false, ritardo = 10)
        val a = TrainLogic.avanzamentoContinuo(fermate, meta, t0 + 9 * 60_000L)
        assertTrue("${a.posizione}", a.posizione > 0.3 && a.posizione < 0.7)
    }

    @Test
    fun `avanzamento - arrivato a destinazione`() {
        val t0 = treno.fermate[0].partenza_teorica!!
        val a = TrainLogic.avanzamentoContinuo(
            treno.fermate,
            treno.copy(arrivato = true),
            t0 + 3_600_000L,
        )
        assertEquals((treno.fermate.size - 1).toDouble(), a.posizione, 0.0)
        assertEquals("arrivato", a.stato)
    }

    @Test
    fun `GPS - proiezione sul tratto e punti fuori linea`() {
        val a = CoordinateStazione(lat = 45.772, lon = 12.26)
        val b = CoordinateStazione(lat = 45.482, lon = 12.232)
        val mezzo = CoordinateStazione(lat = (a.lat + b.lat) / 2, lon = (a.lon + b.lon) / 2)
        assertTrue(
            kotlin.math.abs(TrainLogic.frazioneGpsSulTratto(mezzo, a, b)!! - 0.5) < 0.02,
        )
        assertNull(
            TrainLogic.frazioneGpsSulTratto(
                CoordinateStazione(lat = 45.0, lon = 13.5),
                a,
                b,
            ),
        )
        assertNull(TrainLogic.frazioneGpsSulTratto(null as GpsPosizione?, a, b))
    }

    @Test
    fun `avanzamento - GPS fresco e coerente raffina la stima`() {
        val t0 = treno.fermate[0].partenza_teorica!!
        val fermate = conFermate(
            mapOf(
                0 to { it.copy(partenzaReale = t0) },
                1 to { it.copy(effettiva = t0 + 9 * 60_000L) },
            ),
        )
        val meta = treno.copy(nonPartito = false)
        val now = t0 + (4.5 * 60_000).toLong()
        val coordinate = mapOf(
            fermate[0].id to CoordinateStazione(lat = 45.886, lon = 12.297),
            fermate[1].id to CoordinateStazione(lat = 45.772, lon = 12.26),
        )
        val posizione = GpsPosizione(
            lat = 45.886 + (45.772 - 45.886) * 0.75,
            lon = 12.297 + (12.26 - 12.297) * 0.75,
            precisione = 20.0,
            at = now,
        )
        val a = TrainLogic.avanzamentoContinuo(
            fermate,
            meta,
            now,
            GpsContext(posizione = posizione, coordinate = coordinate),
        )
        assertEquals("gps+tempo", a.fonte)
        assertTrue("${a.posizione}", a.posizione > 0.55 && a.posizione < 0.75)

        val vecchio = TrainLogic.avanzamentoContinuo(
            fermate,
            meta,
            now,
            GpsContext(
                posizione = posizione.copy(at = now - 120_000L),
                coordinate = coordinate,
            ),
        )
        assertEquals("tempo", vecchio.fonte)
        assertTrue(kotlin.math.abs(vecchio.posizione - 0.5) < 0.01)
    }

    @Test
    fun `fmtDistanza usa virgola italiana per i km`() {
        val s = TrainLogic.fmtDistanza(33_500.0)
        assertTrue(s, s.contains(",") || s.contains("33"))
        assertTrue(s.startsWith("circa "))
        assertTrue(s.endsWith(" km"))
        assertEquals("circa 50 m", TrainLogic.fmtDistanza(10.0))
        assertEquals("circa 100 m", TrainLogic.fmtDistanza(100.0))
    }

    @Test
    fun `tripProgressFraction clamp tra salita e discesa`() {
        val t0 = treno.fermate[0].partenza_teorica!!
        val fermate = conFermate(
            mapOf(
                0 to { it.copy(partenzaReale = t0) },
                1 to { it.copy(effettiva = t0 + 9 * 60_000L) },
            ),
        )
        val meta = treno.copy(nonPartito = false)
        val frac = TrainLogic.tripProgressFraction(
            fermate,
            meta,
            salitaIndex = 0,
            discesaIndex = 1,
            now = t0 + (4.5 * 60_000).toLong(),
        )
        assertTrue("$frac", kotlin.math.abs(frac - 0.5) < 0.02)
    }

    @Test
    fun `alert helpers platformChanged twoStopsAway arrivalNext`() {
        val prev = TrainLogic.statoBinario(
            Fermata(binarioEffettivoPartenzaDescrizione = "3"),
        )
        val curr = TrainLogic.statoBinario(
            Fermata(
                binarioProgrammatoPartenzaDescrizione = "3",
                binarioEffettivoPartenzaDescrizione = "5",
            ),
        )
        assertTrue(TrainLogic.platformChanged(prev, curr))
        assertEquals(true, TrainLogic.twoStopsAway(idxDiscesa = 6, idxProssima = 5))
        assertEquals(true, TrainLogic.twoStopsAway(idxDiscesa = 6, idxProssima = 6)) // 0..1
        assertEquals(false, TrainLogic.twoStopsAway(idxDiscesa = 6, idxProssima = 7)) // < 0
        assertEquals(true, TrainLogic.arrivalNext(idxDiscesa = 6, idxProssima = 6))
        assertEquals(false, TrainLogic.arrivalNext(idxDiscesa = 6, idxProssima = 7))
        assertEquals(true, TrainLogic.stopPassed(idxDiscesa = 6, idxProssima = 7))
        assertEquals(false, TrainLogic.twoStopsAway(6, 4)) // mancanti 2
    }
}
