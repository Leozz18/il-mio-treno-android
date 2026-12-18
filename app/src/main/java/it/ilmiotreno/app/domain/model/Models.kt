package it.ilmiotreno.app.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class Fermata(
    val stazione: String = "",
    val id: String = "",
    val arrivo_teorico: Long? = null,
    val partenza_teorica: Long? = null,
    val arrivoReale: Long? = null,
    val partenzaReale: Long? = null,
    val effettiva: Long? = null,
    val tipoFermata: String? = null,
    val actualFermataType: Int? = null,
    val binarioProgrammatoPartenzaDescrizione: String? = null,
    val binarioEffettivoPartenzaDescrizione: String? = null,
    val binarioEffettivoArrivoDescrizione: String? = null,
    val soppressa: Boolean? = null,
)

@Serializable
data class AndamentoTreno(
    val numeroTreno: Int? = null,
    val origine: String? = null,
    val destinazione: String? = null,
    val arrivato: Boolean = false,
    val nonPartito: Boolean = false,
    val inStazione: Boolean? = null,
    val stazioneUltimoRilevamento: String? = null,
    val oraUltimoRilevamento: Long? = null,
    val ritardo: Int = 0,
    /** Stringhe o oggetti `{id, stazione}` come da Viaggiatreno. */
    val fermateSoppresse: List<JsonElement> = emptyList(),
    val fermate: List<Fermata> = emptyList(),
    val compNumeroTreno: String? = null,
    val compOraUltimoRilevamento: String? = null,
)

@Serializable
enum class TipoBinario {
    @SerialName("effettivo")
    Effettivo,

    @SerialName("programmato")
    Programmato,

    @SerialName("assente")
    Assente,
}

@Serializable
data class BinarioStato(
    val numero: String,
    val tipo: TipoBinario,
    val programmato: String? = null,
)

@Serializable
data class Avanzamento(
    val posizione: Double,
    val prossima: Int,
    val da: Int,
    val frazione: Double,
    val stato: String,
    val fonte: String,
)

@Serializable
data class CorsaAutocomplete(
    val label: String = "",
    val numero: String = "",
    val codOrigine: String = "",
    val timestamp: String = "",
)

@Serializable
data class StazioneAutocomplete(
    val nome: String = "",
    val codice: String = "",
)

@Serializable
data class PartenzaBoard(
    val numeroTreno: Int? = null,
    val destinazione: String? = null,
    val ritardo: Int = 0,
    val compOrarioPartenza: String? = null,
    val compNumeroTreno: String? = null,
    val binarioEffettivoPartenzaDescrizione: String? = null,
    val binarioProgrammatoPartenzaDescrizione: String? = null,
)

/** Voce del tabellone partenze Viaggiatreno (campi più comuni). */
@Serializable
data class PartenzaItem(
    val numeroTreno: Int? = null,
    val categoria: String? = null,
    val categoriaDescrizione: String? = null,
    val destinazione: String? = null,
    val origine: String? = null,
    val orarioPartenza: Long? = null,
    val compOrarioPartenza: String? = null,
    val compNumeroTreno: String? = null,
    val binarioEffettivoPartenzaDescrizione: String? = null,
    val binarioProgrammatoPartenzaDescrizione: String? = null,
    val ritardo: Int = 0,
    val codOrigine: String? = null,
    val codiceCliente: Int? = null,
)

/** Stazione con coordinate da elenco regionale / principali. */
@Serializable
data class StazioneElenco(
    val codice: String = "",
    val nome: String = "",
    val lat: Double = 0.0,
    val lon: Double = 0.0,
    val regione: Int? = null,
)

/** Identità di una corsa (numero + origine + timestamp partenza). */
@Serializable
data class TrainKey(
    val numero: String,
    val codOrigine: String,
    val timestamp: String,
) {
    fun toCorsa(label: String = ""): CorsaAutocomplete =
        CorsaAutocomplete(label = label, numero = numero, codOrigine = codOrigine, timestamp = timestamp)

    companion object {
        fun from(corsa: CorsaAutocomplete): TrainKey =
            TrainKey(corsa.numero, corsa.codOrigine, corsa.timestamp)
    }
}

/** Stato UI persistito (tab, ultima corsa, hint scroll, flag avvisi). */
@Serializable
data class PersistedAppState(
    val selectedTab: String = "treno",
    val lastTrainKey: TrainKey? = null,
    val viaggioActive: Boolean = false,
    val salita: String? = null,
    val discesa: String? = null,
    val showScrollHintTreno: Boolean = true,
    val showScrollHintPartenze: Boolean = true,
    val twoStopsAwayFired: Boolean = false,
    val arrivalFired: Boolean = false,
    val gpsTwoStopsAwayFired: Boolean = false,
    val stopPassedFired: Boolean = false,
    val previousPlatformNumero: String? = null,
    val tripStartedAtMs: Long? = null,
)

/** Sessione viaggio per ripristino dopo process death. */
@Serializable
data class TripSessionState(
    val trainKey: TrainKey,
    val viaggioActive: Boolean = true,
    val salita: String? = null,
    val discesa: String? = null,
    val twoStopsAwayFired: Boolean = false,
    val arrivalFired: Boolean = false,
    val gpsTwoStopsAwayFired: Boolean = false,
    val stopPassedFired: Boolean = false,
    val previousPlatformNumero: String? = null,
    /** Epoch ms avvio viaggio (timeout di sicurezza del service). */
    val startedAtMs: Long? = null,
)

/**
 * Stato aggregato UI (in memoria). Combinazione di rete + viaggio + preferenze.
 * Non serializzato: la persistenza usa [PersistedAppState] / [TripSessionState].
 */
data class AppUiState(
    val selectedTab: String = "treno",
    val andamento: AndamentoTreno? = null,
    val selectedCorsa: CorsaAutocomplete? = null,
    val searchResults: List<CorsaAutocomplete> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val viaggioActive: Boolean = false,
    val salita: String? = null,
    val discesa: String? = null,
    val habitualTrains: List<HabitualTrain> = emptyList(),
    val habitualStation: HabitualStation? = null,
    val showScrollHintTreno: Boolean = true,
    val showScrollHintPartenze: Boolean = true,
    val twoStopsAwayFired: Boolean = false,
    val arrivalFired: Boolean = false,
    val gpsTwoStopsAwayFired: Boolean = false,
    val previousPlatformNumero: String? = null,
)

@Serializable
data class CoordinateStazione(
    val lat: Double,
    val lon: Double,
    val nome: String? = null,
)

@Serializable
data class HabitualTrain(
    val numero: String,
    val salita: String,
    val discesa: String,
)

@Serializable
data class HabitualStation(
    val codice: String,
    val nome: String,
)

@Serializable
data class GpsPosizione(
    val lat: Double,
    val lon: Double,
    val precisione: Double? = null,
    val at: Long? = null,
)

/** Contesto GPS opzionale per [it.ilmiotreno.app.domain.logic.TrainLogic.avanzamentoContinuo]. */
data class GpsContext(
    val posizione: GpsPosizione? = null,
    val coordinate: Map<String, CoordinateStazione> = emptyMap(),
)

/** Frazione 0..1 del tratto tra fermata di salita e di discesa (notifiche). */
@Serializable
data class TripProgress(
    val fraction: Double,
)
