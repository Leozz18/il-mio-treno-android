package it.ilmiotreno.app.domain.logic

import it.ilmiotreno.app.domain.model.AndamentoTreno
import it.ilmiotreno.app.domain.model.Avanzamento
import it.ilmiotreno.app.domain.model.BinarioStato
import it.ilmiotreno.app.domain.model.CoordinateStazione
import it.ilmiotreno.app.domain.model.Fermata
import it.ilmiotreno.app.domain.model.GpsContext
import it.ilmiotreno.app.domain.model.GpsPosizione
import it.ilmiotreno.app.domain.model.TipoBinario
import it.ilmiotreno.app.domain.model.TripProgress
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt
import java.text.NumberFormat

/**
 * Logica pura del sito: niente UI, niente rete.
 * Port 1:1 di `_pwa_ref/js/logica.js`.
 */
object TrainLogic {

    private val ZONE_ROME: ZoneId = ZoneId.of("Europe/Rome")

    fun titolo(s: String?): String {
        val lower = (s ?: "").lowercase(Locale.ROOT)
        return Regex("(^|[\\s.'])\\S").replace(lower) { m ->
            m.value.uppercase(Locale.ROOT)
        }
    }

    fun fermataSoppressa(f: Fermata?, soppresse: List<JsonElement>?): Boolean {
        if (f == null) return false
        if (f.soppressa == true || f.tipoFermata == "S") return true
        if (soppresse == null) return false
        return soppresse.any { s ->
            when (s) {
                is JsonPrimitive -> {
                    val str = s.contentOrNull ?: return@any false
                    str == f.id || str == f.stazione
                }
                is JsonObject -> {
                    val id = s["id"]?.jsonPrimitive?.contentOrNull
                    val stazione = s["stazione"]?.jsonPrimitive?.contentOrNull
                    (id != null && id == f.id) || (stazione != null && stazione == f.stazione)
                }
                else -> false
            }
        }
    }

    fun fermataRilevata(f: Fermata?): Boolean =
        f != null && (f.arrivoReale != null || f.partenzaReale != null)

    fun fermataPartita(f: Fermata?, ultima: Boolean = false): Boolean {
        if (f == null) return false
        if (f.partenzaReale != null) return true
        return ultima && f.arrivoReale != null
    }

    fun indiceProssima(fermate: List<Fermata>?, meta: AndamentoTreno = AndamentoTreno()): Int {
        if (fermate.isNullOrEmpty()) return 0
        val ultima = fermate.lastIndex
        if (meta.arrivato) return ultima
        val soppresse = meta.fermateSoppresse

        var ultimoRilevato = -1
        fermate.forEachIndexed { i, f ->
            if (fermataRilevata(f)) ultimoRilevato = i
        }
        val nomeRilev = (meta.stazioneUltimoRilevamento ?: "").trim()
        if (nomeRilev.isNotEmpty() && nomeRilev != "--") {
            val i = fermate.indexOfFirst { it.stazione == nomeRilev }
            if (i > ultimoRilevato) ultimoRilevato = i
        }

        var da = 0
        if (ultimoRilevato >= 0) {
            val f = fermate[ultimoRilevato]
            val lasciata =
                fermataPartita(f, ultima = ultimoRilevato == ultima) ||
                    (meta.inStazione == false && f.arrivoReale == null && f.partenzaReale == null)
            da = if (lasciata) ultimoRilevato + 1 else ultimoRilevato
        }

        for (i in da until fermate.size) {
            val f = fermate[i]
            if (fermataSoppressa(f, soppresse)) continue
            if (fermataPartita(f, ultima = i == ultima)) continue
            return i
        }
        return ultima
    }

    fun statoBinario(f: Fermata?): BinarioStato {
        val effettivo = f?.binarioEffettivoPartenzaDescrizione
        val programmato = f?.binarioProgrammatoPartenzaDescrizione
        if (!effettivo.isNullOrEmpty()) {
            return BinarioStato(numero = effettivo, tipo = TipoBinario.Effettivo, programmato = programmato)
        }
        if (!programmato.isNullOrEmpty()) {
            return BinarioStato(numero = programmato, tipo = TipoBinario.Programmato, programmato = programmato)
        }
        return BinarioStato(numero = "–", tipo = TipoBinario.Assente, programmato = null)
    }

    fun distanzaMetri(a: CoordinateStazione, b: CoordinateStazione): Double {
        val r = 6_371_000.0
        fun rad(g: Double) = g * Math.PI / 180.0
        val dLat = rad(b.lat - a.lat)
        val dLon = rad(b.lon - a.lon)
        val h =
            sin(dLat / 2).let { it * it } +
                cos(rad(a.lat)) * cos(rad(b.lat)) * sin(dLon / 2).let { it * it }
        return 2 * r * asin(sqrt(h))
    }

    fun distanzaMetri(a: GpsPosizione, b: CoordinateStazione): Double =
        distanzaMetri(CoordinateStazione(a.lat, a.lon), b)

    fun fmtDistanza(m: Double): String {
        if (m < 950) {
            val rounded = max(50, (round(m / 50.0) * 50).toInt())
            return "circa $rounded m"
        }
        val nf = NumberFormat.getNumberInstance(Locale.ITALIAN).apply {
            maximumFractionDigits = 1
        }
        return "circa ${nf.format(m / 1000.0)} km"
    }

    /**
     * Data nel formato che vuole l'endpoint partenze di Viaggiatreno,
     * es. "Thu Dec 10 2026 12:45:00 GMT+0100". Fuso Europe/Rome (ora legale inclusa).
     */
    fun dataViaggiatreno(now: Instant = Instant.now()): String {
        val zdt = now.atZone(ZONE_ROME)
        val giorni = arrayOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        val mesi = arrayOf(
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
        )
        val dow = if (zdt.dayOfWeek == DayOfWeek.SUNDAY) 0 else zdt.dayOfWeek.value
        val day = zdt.dayOfMonth.toString().padStart(2, '0')
        val hour = zdt.hour.toString().padStart(2, '0')
        val minute = zdt.minute.toString().padStart(2, '0')
        val second = zdt.second.toString().padStart(2, '0')
        val totalSec = zdt.offset.totalSeconds
        val sign = if (totalSec >= 0) "+" else "-"
        val abs = kotlin.math.abs(totalSec)
        val oh = abs / 3600
        val om = (abs % 3600) / 60
        val gmt = "GMT$sign${oh.toString().padStart(2, '0')}${om.toString().padStart(2, '0')}"
        return "${giorni[dow]} ${mesi[zdt.monthValue - 1]} $day ${zdt.year} $hour:$minute:$second $gmt"
    }

    fun dataViaggiatreno(nowMs: Long): String = dataViaggiatreno(Instant.ofEpochMilli(nowMs))

    private fun clamp01(x: Double): Double = min(1.0, max(0.0, x))

    private fun arrivoPrevisto(f: Fermata?, ritardoMs: Long): Long? {
        if (f?.effettiva != null) return f.effettiva
        if (f?.arrivo_teorico != null) return f.arrivo_teorico + ritardoMs
        if (f?.partenza_teorica != null) return f.partenza_teorica + ritardoMs
        return null
    }

    private fun partenzaPrevista(f: Fermata?, ritardoMs: Long): Long? {
        if (f?.partenzaReale != null) return f.partenzaReale
        if (f?.partenza_teorica != null) return f.partenza_teorica + ritardoMs
        return arrivoPrevisto(f, ritardoMs)
    }

    fun frazioneGpsSulTratto(
        posizione: GpsPosizione?,
        a: CoordinateStazione?,
        b: CoordinateStazione?,
        maxDistanzaMetri: Double = 2000.0,
    ): Double? {
        if (posizione == null || a == null || b == null) return null
        val rad = Math.PI / 180.0
        val kx = 111_320.0 * cos(a.lat * rad)
        val ky = 110_540.0
        val bx = (b.lon - a.lon) * kx
        val by = (b.lat - a.lat) * ky
        val px = (posizione.lon - a.lon) * kx
        val py = (posizione.lat - a.lat) * ky
        val len2 = bx * bx + by * by
        if (len2 == 0.0) return null
        val t = (px * bx + py * by) / len2
        if (t < -0.05 || t > 1.05) return null
        val distLinea = hypot(px - t * bx, py - t * by)
        if (distLinea > maxDistanzaMetri) return null
        return clamp01(t)
    }

    fun frazioneGpsSulTratto(
        posizione: CoordinateStazione?,
        a: CoordinateStazione?,
        b: CoordinateStazione?,
        maxDistanzaMetri: Double = 2000.0,
    ): Double? {
        if (posizione == null) return null
        return frazioneGpsSulTratto(
            GpsPosizione(posizione.lat, posizione.lon),
            a,
            b,
            maxDistanzaMetri,
        )
    }

    fun avanzamentoContinuo(
        fermate: List<Fermata>?,
        meta: AndamentoTreno = AndamentoTreno(),
        now: Long = System.currentTimeMillis(),
        gps: GpsContext? = null,
    ): Avanzamento {
        if (fermate.isNullOrEmpty()) {
            return Avanzamento(0.0, 0, 0, 0.0, "non-partito", "tempo")
        }
        val ultima = fermate.lastIndex
        val prossima = indiceProssima(fermate, meta)
        val ritardoMs = max(0, meta.ritardo).toLong() * 60_000L

        if (meta.arrivato || (prossima == ultima && fermate[ultima].arrivoReale != null)) {
            return Avanzamento(
                posizione = ultima.toDouble(),
                prossima = ultima,
                da = ultima,
                frazione = 1.0,
                stato = "arrivato",
                fonte = "tempo",
            )
        }

        val fProssima = fermate[prossima]
        if (fProssima.arrivoReale != null && fProssima.partenzaReale == null) {
            return Avanzamento(
                posizione = prossima.toDouble(),
                prossima = prossima,
                da = prossima,
                frazione = 0.0,
                stato = "in-stazione",
                fonte = "tempo",
            )
        }

        var da = -1
        for (i in (prossima - 1) downTo 0) {
            if (fermate[i].partenzaReale != null) {
                da = i
                break
            }
        }
        if (da < 0) {
            if (meta.nonPartito || prossima == 0) {
                return Avanzamento(
                    posizione = 0.0,
                    prossima = prossima,
                    da = 0,
                    frazione = 0.0,
                    stato = "non-partito",
                    fonte = "tempo",
                )
            }
            da = max(0, prossima - 1)
        }

        data class Punto(val i: Int, var t: Long)

        val t0 = partenzaPrevista(fermate[da], ritardoMs)
        val punti = mutableListOf(Punto(da, t0 ?: 0L))

        for (i in (da + 1)..prossima) {
            val t = arrivoPrevisto(fermate[i], ritardoMs)
            if (t != null) punti.add(Punto(i, t))
        }
        if (punti.size < 2 || t0 == null) {
            return Avanzamento(
                posizione = da.toDouble(),
                prossima = prossima,
                da = da,
                frazione = 0.0,
                stato = "in-viaggio",
                fonte = "tempo",
            )
        }

        for (k in 1 until punti.size) {
            punti[k].t = max(punti[k].t, punti[k - 1].t + 30_000L)
        }

        var posizione: Double
        if (now <= punti[0].t) {
            posizione = da.toDouble()
        } else if (now >= punti.last().t) {
            posizione = prossima.toDouble()
        } else {
            var k = 0
            while (k < punti.size - 2 && now > punti[k + 1].t) k++
            val a = punti[k]
            val b = punti[k + 1]
            val denom = (b.t - a.t).toDouble()
            val frac = if (denom == 0.0) 0.0 else clamp01((now - a.t).toDouble() / denom)
            posizione = a.i + (b.i - a.i) * frac
        }
        posizione = min(posizione, prossima - 0.02)
        posizione = max(posizione, da.toDouble())
        var fonte = "tempo"

        val pos = gps?.posizione
        val coord = gps?.coordinate ?: emptyMap()
        if (
            pos != null &&
            now - (pos.at ?: 0L) < 30_000L &&
            (pos.precisione == null || pos.precisione <= 150.0) &&
            coord[fermate[da].id] != null &&
            coord[fProssima.id] != null
        ) {
            val tGps = frazioneGpsSulTratto(pos, coord[fermate[da].id], coord[fProssima.id])
            if (tGps != null) {
                val posGps = da + (prossima - da) * tGps
                if (kotlin.math.abs(posGps - posizione) <= 0.6) {
                    posizione = min(posizione * 0.35 + posGps * 0.65, prossima - 0.02)
                    posizione = max(posizione, da.toDouble())
                    fonte = "gps+tempo"
                }
            }
        }

        val frazione =
            if (prossima > da) clamp01((posizione - da) / (prossima - da)) else 0.0
        return Avanzamento(
            posizione = posizione,
            prossima = prossima,
            da = da,
            frazione = frazione,
            stato = "in-viaggio",
            fonte = fonte,
        )
    }

    /**
     * Frazione 0..1 del progresso tra salita e discesa, basata su [avanzamentoContinuo]
     * con posizione clampata nell'intervallo [salitaIndex, discesaIndex].
     */
    fun tripProgressFraction(
        fermate: List<Fermata>?,
        meta: AndamentoTreno = AndamentoTreno(),
        salitaIndex: Int,
        discesaIndex: Int,
        now: Long = System.currentTimeMillis(),
        gps: GpsContext? = null,
    ): Double {
        val avv = avanzamentoContinuo(fermate, meta, now, gps)
        val lo = salitaIndex.toDouble()
        val hi = discesaIndex.toDouble()
        if (hi <= lo) return if (avv.posizione >= hi) 1.0 else 0.0
        val clamped = avv.posizione.coerceIn(lo, hi)
        return ((clamped - lo) / (hi - lo)).coerceIn(0.0, 1.0)
    }

    fun tripProgress(
        fermate: List<Fermata>?,
        meta: AndamentoTreno = AndamentoTreno(),
        salitaIndex: Int,
        discesaIndex: Int,
        now: Long = System.currentTimeMillis(),
        gps: GpsContext? = null,
    ): TripProgress = TripProgress(
        fraction = tripProgressFraction(fermate, meta, salitaIndex, discesaIndex, now, gps),
    )

    /** Helper avvisi: binario effettivo diverso dal precedente. */
    fun platformChanged(previous: BinarioStato?, current: BinarioStato): Boolean =
        previous != null &&
            current.tipo == TipoBinario.Effettivo &&
            current.numero != previous.numero

    /** Helper avvisi: `mancanti == 1` (mancano due fermate alla discesa). */
    /**
     * Due fermate (o catch-up fino a `mancanti == 0`): `0 <= mancanti <= 1`.
     * Con `mancanti < 0` non si usa: vale [stopPassed] (vedi [AlertEvaluator]).
     */
    fun twoStopsAway(idxDiscesa: Int, idxProssima: Int): Boolean {
        val mancanti = idxDiscesa - idxProssima
        return mancanti in 0..1
    }

    /**
     * Arrivo: solo se la prossima fermata è esattamente la discesa (`mancanti == 0`).
     * Se già superata → [stopPassed], non Arrival.
     */
    fun arrivalNext(idxDiscesa: Int, idxProssima: Int): Boolean =
        idxDiscesa - idxProssima == 0

    /** Discesa già superata secondo gli indici (`mancanti < 0`). */
    fun stopPassed(idxDiscesa: Int, idxProssima: Int): Boolean =
        idxDiscesa - idxProssima < 0

    /**
     * L'utente non ha ancora lasciato la salita: intervallo polling sulla distanza
     * dalla salita (binario può cambiare).
     */
    fun notYetBoarded(fermate: List<Fermata>, salitaIdx: Int, idxProssima: Int): Boolean {
        if (fermate.isEmpty() || salitaIdx !in fermate.indices) return true
        val salita = fermate[salitaIdx]
        val lasciata = fermataPartita(salita, ultima = salitaIdx == fermate.lastIndex)
        return !lasciata && idxProssima <= salitaIdx
    }

    /**
     * Mancanti rilevanti per il polling adattivo: verso la salita se non ancora salito,
     * altrimenti verso la discesa.
     */
    fun pollMancanti(
        fermate: List<Fermata>,
        meta: AndamentoTreno,
        salitaIdx: Int,
        discesaIdx: Int,
    ): Int {
        val prossima = indiceProssima(fermate, meta)
        return if (notYetBoarded(fermate, salitaIdx, prossima)) {
            salitaIdx - prossima
        } else {
            discesaIdx - prossima
        }
    }
}
