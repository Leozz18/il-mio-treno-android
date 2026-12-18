package it.ilmiotreno.app.data.network

import it.ilmiotreno.app.domain.logic.TrainLogic
import it.ilmiotreno.app.domain.model.AndamentoTreno
import it.ilmiotreno.app.domain.model.CoordinateStazione
import it.ilmiotreno.app.domain.model.CorsaAutocomplete
import it.ilmiotreno.app.domain.model.PartenzaItem
import it.ilmiotreno.app.domain.model.StazioneAutocomplete
import it.ilmiotreno.app.domain.model.StazioneElenco
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.CacheControl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap

/**
 * Client Viaggiatreno: prova l'API diretta, in caso di fallimento usa il proxy Vercel.
 * Allineato a `_pwa_ref/api/treno.js` e `_pwa_ref/js/api.js`.
 */
class ViaggiatrenoApi(
    private val client: OkHttpClient,
    private val json: Json = defaultJson,
    private val directBase: String = DIRECT_BASE,
    private val fallbackBase: String = FALLBACK_BASE,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
) {

    private data class MemoryEntry(val at: Long, val status: Int, val body: String)

    private val memoryCache = ConcurrentHashMap<String, MemoryEntry>()

    /**
     * Ultimo schema diretto che ha funzionato (`"https"` / `"http"`).
     * Preferito al tentativo successivo su Viaggiatreno.
     */
    @Volatile
    internal var preferredDirectScheme: String? = null

    suspend fun cercaTreno(numero: String): List<CorsaAutocomplete> = withContext(Dispatchers.IO) {
        requireNumero(numero)
        withFallback(
            direct = {
                val body = fetchDirect("cercaNumeroTrenoTrenoAutocomplete/$numero", live = true)
                parseCorseText(body).also { require(it.isNotEmpty()) { ERR_NESSUNA_CORSA } }
            },
            fallback = {
                val obj = fetchFallbackJson(
                    mapOf("action" to "cerca", "numero" to numero),
                    live = true,
                )
                parseCorseJson(obj).also { require(it.isNotEmpty()) { ERR_NESSUNA_CORSA } }
            },
        )
    }

    suspend fun andamento(numero: String, codOrigine: String, timestamp: String): AndamentoTreno =
        withContext(Dispatchers.IO) {
            requireNumero(numero)
            requireCodice(codOrigine)
            requireTimestamp(timestamp)
            withFallback(
                direct = {
                    val body = fetchDirect(
                        "andamentoTreno/$codOrigine/$numero/$timestamp",
                        live = true,
                    )
                    parseAndamento(body)
                },
                fallback = {
                    val obj = fetchFallbackJson(
                        mapOf(
                            "action" to "andamento",
                            "numero" to numero,
                            "codOrigine" to codOrigine,
                            "timestamp" to timestamp,
                        ),
                        live = true,
                    )
                    val trenoEl = obj["treno"] ?: throw ApiException(ERR_ANDAMENTO_VUOTO)
                    json.decodeFromJsonElement(AndamentoTreno.serializer(), trenoEl).also {
                        if (it.fermate.isEmpty()) throw ApiException(ERR_ANDAMENTO_VUOTO)
                    }
                },
            )
        }

    suspend fun autocompleteStazione(nome: String): List<StazioneAutocomplete> =
        withContext(Dispatchers.IO) {
            val q = nome.trim().uppercase()
            if (q.length < 2) throw ApiException(ERR_STAZIONE_NOME)
            withFallback(
                direct = {
                    val encoded = URLEncoder.encode(q, StandardCharsets.UTF_8.name())
                    val body = fetchDirect("autocompletaStazione/$encoded", live = false)
                    parseStazioniText(body)
                },
                fallback = {
                    val obj = fetchFallbackJson(
                        mapOf("action" to "stazione", "nome" to q),
                        live = false,
                    )
                    parseStazioniJson(obj)
                },
            )
        }

    suspend fun partenze(codice: String): List<PartenzaItem> = withContext(Dispatchers.IO) {
        requireCodice(codice)
        withFallback(
            direct = {
                val dataFmt = URLEncoder.encode(TrainLogic.dataViaggiatreno(), StandardCharsets.UTF_8.name())
                val body = fetchDirect("partenze/$codice/$dataFmt", live = true)
                parsePartenze(body)
            },
            fallback = {
                val obj = fetchFallbackJson(
                    mapOf("action" to "partenze", "codice" to codice),
                    live = true,
                )
                val arr = obj["partenze"]?.jsonArray
                    ?: throw ApiException(ERR_PARTENZE)
                arr.map { json.decodeFromJsonElement(PartenzaItem.serializer(), it) }
            },
        )
    }

    suspend fun regione(codice: String): Int = withContext(Dispatchers.IO) {
        requireCodice(codice)
        withFallback(
            direct = {
                val body = fetchDirect("regione/$codice", live = false)
                parseRegione(body)
            },
            fallback = {
                val obj = fetchFallbackJson(
                    mapOf("action" to "regione", "codice" to codice),
                    live = false,
                )
                val n = obj["regione"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
                if (n == null || n !in 0..30) throw ApiException(ERR_REGIONE)
                n
            },
        )
    }

    suspend fun coordinate(codici: List<String>): Map<String, CoordinateStazione> =
        withContext(Dispatchers.IO) {
            val unici = codici.map { it.trim() }.filter { isCodice(it) }.distinct().take(40)
            if (unici.isEmpty()) throw ApiException(ERR_CODICI)
            withFallback(
                direct = {
                    val out = LinkedHashMap<String, CoordinateStazione>()
                    for (codice in unici) {
                        try {
                            val reg = parseRegione(fetchDirect("regione/$codice", live = false))
                            val body = fetchDirect("dettaglioStazione/$codice/$reg", live = false)
                            val el = json.parseToJsonElement(body).jsonObject
                            val lat = el["lat"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()
                            val lon = el["lon"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()
                            if (lat != null && lon != null && coordValide(lat, lon)) {
                                val nome = el["localita"]?.jsonObject?.get("nomeLungo")
                                    ?.jsonPrimitive?.contentOrNull
                                    ?: el["nomeLungo"]?.jsonPrimitive?.contentOrNull
                                out[codice] = CoordinateStazione(lat, lon, nome)
                            }
                        } catch (_: Exception) {
                            // Singola stazione fallita: continua con le altre.
                        }
                    }
                    out
                },
                fallback = {
                    val obj = fetchFallbackJson(
                        mapOf(
                            "action" to "coordinate",
                            "codici" to unici.joinToString(","),
                        ),
                        live = false,
                    )
                    val coordObj = obj["coordinate"]?.jsonObject ?: emptyMap()
                    coordObj.mapNotNull { (k, v) ->
                        try {
                            k to json.decodeFromJsonElement(CoordinateStazione.serializer(), v)
                        } catch (_: Exception) {
                            null
                        }
                    }.toMap()
                },
            )
        }

    suspend fun elencoStazioni(regione: Int): List<StazioneElenco> = withContext(Dispatchers.IO) {
        if (regione !in 0..30) throw ApiException(ERR_REGIONE_PARAM)
        withFallback(
            direct = {
                val body = fetchDirect("elencoStazioni/$regione", live = false)
                parseElencoDirect(body, regione)
            },
            fallback = {
                val obj = fetchFallbackJson(
                    mapOf("action" to "stazioni", "regione" to regione.toString()),
                    live = false,
                )
                parseElencoFallback(obj)
            },
        )
    }

    // region HTTP

    /**
     * Su Viaggiatreno: prova HTTPS/HTTP (ultimo schema vincente per primo);
     * il chiamante fa fallback Vercel. Altre basi (MockWebServer) restano monoscema.
     */
    private fun fetchDirect(path: String, live: Boolean): String {
        val trimmed = directBase.trimEnd('/')
        val bases = directBasesToTry(trimmed, preferredDirectScheme)
        var lastError: Exception? = null
        for (base in bases) {
            val url = "$base/$path"
            try {
                val entry = getCachedOrFetch(url, live) { noStore ->
                    val builder = Request.Builder().url(url)
                    if (noStore) {
                        builder.cacheControl(CacheControl.Builder().noStore().noCache().build())
                    }
                    execute(builder.build())
                }
                val body = validateBody(entry.status, entry.body)
                preferredDirectScheme = schemeOf(base)
                return body
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: ApiException(ERR_SERVIZIO_RETE)
    }

    internal fun directBasesToTry(
        trimmedBase: String,
        preferredScheme: String? = preferredDirectScheme,
    ): List<String> {
        if (!trimmedBase.contains("viaggiatreno.it", ignoreCase = true)) {
            return listOf(trimmedBase)
        }
        val httpsBase = trimmedBase.replaceFirst("http://", "https://")
        val httpBase = trimmedBase.replaceFirst("https://", "http://")
        return when (preferredScheme?.lowercase()) {
            "http" -> linkedSetOf(httpBase, httpsBase).toList()
            "https" -> linkedSetOf(httpsBase, httpBase).toList()
            else -> linkedSetOf(httpsBase, httpBase).toList()
        }
    }

    internal fun schemeOf(baseUrl: String): String =
        if (baseUrl.startsWith("https", ignoreCase = true)) "https" else "http"

    private fun fetchFallbackJson(params: Map<String, String>, live: Boolean): JsonObject {
        val base = fallbackBase.trimEnd('/').toHttpUrl()
        val urlBuilder = base.newBuilder()
        params.forEach { (k, v) -> urlBuilder.addQueryParameter(k, v) }
        val url = urlBuilder.build()
        val entry = getCachedOrFetch(url.toString(), live) { noStore ->
            val builder = Request.Builder().url(url)
            if (noStore) {
                builder.cacheControl(CacheControl.Builder().noStore().noCache().build())
            }
            execute(builder.build())
        }
        val body = validateBody(entry.status, entry.body)
        val root = try {
            json.parseToJsonElement(body).jsonObject
        } catch (_: Exception) {
            throw ApiException(ERR_SERVIZIO)
        }
        val err = root["error"]?.jsonPrimitive?.contentOrNull
        if (entry.status !in 200..299) {
            throw ApiException(err ?: ERR_SERVIZIO)
        }
        if (!err.isNullOrBlank()) throw ApiException(err)
        return root
    }

    private fun getCachedOrFetch(
        cacheKey: String,
        live: Boolean,
        fetch: (noStore: Boolean) -> MemoryEntry,
    ): MemoryEntry {
        val ttl = if (live) CACHE_LIVE_MS else CACHE_MS
        val hit = memoryCache[cacheKey]
        if (hit != null && nowMs() - hit.at < ttl) return hit
        val entry = fetch(live)
        if (entry.status in 200..299 &&
            entry.body.isNotBlank() &&
            !entry.body.contains("Access Denied", ignoreCase = true)
        ) {
            memoryCache[cacheKey] = entry
        }
        return entry
    }

    private fun execute(request: Request): MemoryEntry {
        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                return MemoryEntry(nowMs(), response.code, body)
            }
        } catch (e: SocketTimeoutException) {
            throw ApiException(ERR_TIMEOUT, e)
        } catch (e: IOException) {
            throw ApiException(ERR_SERVIZIO_RETE, e)
        }
    }

    private fun validateBody(status: Int, body: String): String {
        if (body.contains("Access Denied", ignoreCase = true)) {
            throw ApiException(ERR_ACCESS_DENIED)
        }
        if (status !in 200..299) {
            throw ApiException(ERR_SERVIZIO)
        }
        if (body.isBlank()) throw ApiException(ERR_SERVIZIO)
        return body
    }

    private suspend fun <T> withFallback(
        direct: suspend () -> T,
        fallback: suspend () -> T,
    ): T {
        try {
            return direct()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (directError: Exception) {
            try {
                return fallback()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (fallbackError: Exception) {
                val msg = when (fallbackError) {
                    is ApiException -> fallbackError.message
                    else -> fallbackError.message
                } ?: when (directError) {
                    is ApiException -> directError.message
                    else -> directError.message
                } ?: ERR_SERVIZIO_RETE
                throw ApiException(msg, fallbackError)
            }
        }
    }

    // endregion

    // region Parsing

    private fun parseCorseText(body: String): List<CorsaAutocomplete> =
        body.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { line ->
                val parts = line.split("|", limit = 2)
                val label = parts.getOrNull(0)?.trim().orEmpty()
                val key = parts.getOrNull(1).orEmpty()
                val segs = key.split("-")
                if (segs.size < 3) return@mapNotNull null
                val numero = segs[0]
                val codOrigine = segs[1]
                val timestamp = segs[2]
                if (!isNumero(numero) || !isCodice(codOrigine) || !isTimestamp(timestamp)) {
                    return@mapNotNull null
                }
                CorsaAutocomplete(label, numero, codOrigine, timestamp)
            }
            .toList()

    private fun parseCorseJson(obj: JsonObject): List<CorsaAutocomplete> {
        // Proxy: { corse: [...] }; oppure corpo già lista / ancora text nelle corse
        obj["corse"]?.jsonArray?.let { arr ->
            return arr.map { json.decodeFromJsonElement(CorsaAutocomplete.serializer(), it) }
                .filter { isNumero(it.numero) && isCodice(it.codOrigine) && isTimestamp(it.timestamp) }
        }
        // Fallback se qualcuno restituisce ancora il text plain dentro JSON string
        obj["body"]?.jsonPrimitive?.contentOrNull?.let { return parseCorseText(it) }
        return emptyList()
    }

    private fun parseAndamento(body: String): AndamentoTreno {
        val data = try {
            json.decodeFromString(AndamentoTreno.serializer(), body)
        } catch (_: Exception) {
            throw ApiException(ERR_ANDAMENTO_PARSE)
        }
        if (data.fermate.isEmpty()) throw ApiException(ERR_ANDAMENTO_VUOTO)
        return data
    }

    private fun parseStazioniText(body: String): List<StazioneAutocomplete> =
        body.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { line ->
                val parts = line.split("|", limit = 2)
                val nome = parts.getOrNull(0)?.trim().orEmpty()
                val codice = parts.getOrNull(1)?.trim().orEmpty()
                if (!isCodice(codice)) return@mapNotNull null
                StazioneAutocomplete(nome, codice)
            }
            .toList()

    private fun parseStazioniJson(obj: JsonObject): List<StazioneAutocomplete> {
        val arr = obj["stazioni"]?.jsonArray ?: return emptyList()
        return arr.map { json.decodeFromJsonElement(StazioneAutocomplete.serializer(), it) }
            .filter { isCodice(it.codice) }
    }

    private fun parsePartenze(body: String): List<PartenzaItem> {
        val el = try {
            json.parseToJsonElement(body)
        } catch (_: Exception) {
            throw ApiException(ERR_PARTENZE)
        }
        val arr = el.jsonArray
        return arr.map { json.decodeFromJsonElement(PartenzaItem.serializer(), it) }
    }

    private fun parseRegione(body: String): Int {
        val n = body.trim().toIntOrNull()
        if (n == null || n !in 0..30) throw ApiException(ERR_REGIONE)
        return n
    }

    private fun parseElencoDirect(body: String, regione: Int): List<StazioneElenco> {
        val el = try {
            json.parseToJsonElement(body)
        } catch (_: Exception) {
            throw ApiException(ERR_ELENCO)
        }
        if (el !is JsonArray) throw ApiException(ERR_ELENCO)
        val viste = HashSet<String>()
        val out = ArrayList<StazioneElenco>()
        for (item in el) {
            val o = item.jsonObject
            val codice = o["codiceStazione"]?.jsonPrimitive?.contentOrNull
                ?: o["codStazione"]?.jsonPrimitive?.contentOrNull
                ?: continue
            if (!isCodice(codice) || !viste.add(codice)) continue
            val lat = o["lat"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: continue
            val lon = o["lon"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: continue
            if (!coordValide(lat, lon)) continue
            val nome = o["localita"]?.jsonObject?.get("nomeLungo")?.jsonPrimitive?.contentOrNull
                ?: codice
            val reg = o["codReg"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: regione
            out += StazioneElenco(codice, nome, lat, lon, reg)
        }
        if (out.isEmpty()) throw ApiException(ERR_ELENCO)
        return out
    }

    private fun parseElencoFallback(obj: JsonObject): List<StazioneElenco> {
        val arr = obj["stazioni"]?.jsonArray ?: throw ApiException(ERR_ELENCO)
        val out = arr.mapNotNull { el ->
            val o = el.jsonObject
            // Proxy compact: { c, n, lat, lon, reg } oppure forma diretta
            val codice = o["c"]?.jsonPrimitive?.contentOrNull
                ?: o["codice"]?.jsonPrimitive?.contentOrNull
                ?: o["codiceStazione"]?.jsonPrimitive?.contentOrNull
                ?: return@mapNotNull null
            if (!isCodice(codice)) return@mapNotNull null
            val lat = o["lat"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: return@mapNotNull null
            val lon = o["lon"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: return@mapNotNull null
            val nome = o["n"]?.jsonPrimitive?.contentOrNull
                ?: o["nome"]?.jsonPrimitive?.contentOrNull
                ?: codice
            val reg = o["reg"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
                ?: o["regione"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
            StazioneElenco(codice, nome, lat, lon, reg)
        }
        if (out.isEmpty()) throw ApiException(ERR_ELENCO)
        return out
    }

    // endregion

    private fun requireNumero(numero: String) {
        if (!isNumero(numero)) throw ApiException(ERR_NUMERO)
    }

    private fun requireCodice(codice: String) {
        if (!isCodice(codice)) throw ApiException(ERR_CODICE)
    }

    private fun requireTimestamp(ts: String) {
        if (!isTimestamp(ts)) throw ApiException(ERR_PARAMETRI)
    }

    companion object {
        const val DIRECT_BASE: String =
            "http://www.viaggiatreno.it/infomobilita/resteasy/viaggiatreno"
        const val FALLBACK_BASE: String = "https://il-mio-treno.vercel.app/api/treno"

        private const val CACHE_MS = 20_000L
        private const val CACHE_LIVE_MS = 10_000L

        private const val ERR_NUMERO = "Numero treno non valido."
        private const val ERR_CODICE = "Codice stazione non valido."
        private const val ERR_CODICI = "Codici stazione non validi."
        private const val ERR_PARAMETRI = "Parametri treno non validi."
        private const val ERR_STAZIONE_NOME = "Nome stazione non valido."
        private const val ERR_NESSUNA_CORSA = "Nessuna corsa trovata per questo numero."
        private const val ERR_ANDAMENTO_PARSE =
            "Viaggiatreno non ha restituito dati per questo treno."
        private const val ERR_ANDAMENTO_VUOTO =
            "Nessun dato di circolazione per questo treno."
        private const val ERR_PARTENZE = "Tabellone partenze non disponibile ora."
        private const val ERR_REGIONE = "Regione della stazione non disponibile."
        private const val ERR_REGIONE_PARAM = "Regione non valida."
        private const val ERR_ELENCO = "Elenco stazioni non disponibile ora."
        private const val ERR_ACCESS_DENIED = "Accesso a Viaggiatreno negato. Uso del proxy…"
        private const val ERR_TIMEOUT =
            "Il servizio orari ci sta mettendo troppo a rispondere."
        private const val ERR_SERVIZIO = "Servizio orari non disponibile."
        private const val ERR_SERVIZIO_RETE =
            "Il servizio orari Viaggiatreno non risponde. Riprova tra poco."

        val defaultJson: Json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
            encodeDefaults = true
        }

        fun isNumero(s: String?): Boolean = s != null && Regex("^\\d{1,6}$").matches(s)
        fun isCodice(s: String?): Boolean = s != null && Regex("^S\\d{4,6}$").matches(s)
        fun isTimestamp(s: String?): Boolean = s != null && Regex("^\\d{10,14}$").matches(s)

        fun coordValide(lat: Double, lon: Double): Boolean =
            lat > 35 && lat < 48 && lon > 6 && lon < 19
    }
}

/** Errore API con messaggio in italiano (come la PWA). */
class ApiException(
    message: String,
    cause: Throwable? = null,
) : IOException(message, cause)
