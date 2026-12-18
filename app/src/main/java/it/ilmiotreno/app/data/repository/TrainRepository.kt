package it.ilmiotreno.app.data.repository

import it.ilmiotreno.app.data.network.ApiException
import it.ilmiotreno.app.data.network.ViaggiatrenoApi
import it.ilmiotreno.app.domain.model.AndamentoTreno
import it.ilmiotreno.app.domain.model.CoordinateStazione
import it.ilmiotreno.app.domain.model.CorsaAutocomplete
import it.ilmiotreno.app.domain.model.PartenzaBoard
import it.ilmiotreno.app.domain.model.PartenzaItem
import it.ilmiotreno.app.domain.model.StazioneAutocomplete
import it.ilmiotreno.app.domain.model.TrainKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Accesso Viaggiatreno (diretto + fallback proxy).
 */
interface TrainRepository {
    suspend fun cercaCorse(numero: String): List<CorsaAutocomplete>

    suspend fun andamento(
        numero: String,
        codOrigine: String,
        timestamp: String,
    ): AndamentoTreno

    suspend fun autocompleteStazione(nome: String): List<StazioneAutocomplete>

    suspend fun partenze(codiceStazione: String): List<PartenzaBoard>

    suspend fun coordinate(codici: List<String>): Map<String, CoordinateStazione>

    /** Elenco stazioni (es. regione 0 = principali) per GPS nearest. */
    suspend fun stazioniRegione(regione: Int = 0): List<StazioneGeo>
}

data class StazioneGeo(
    val codice: String,
    val nome: String,
    val lat: Double,
    val lon: Double,
)

data class TrainRepoState(
    val andamento: AndamentoTreno? = null,
    val selectedCorsa: CorsaAutocomplete? = null,
    val searchResults: List<CorsaAutocomplete> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
)

/**
 * Implementazione reale: wrappa [ViaggiatrenoApi] + StateFlow in-memory per search/andamento.
 */
class DefaultTrainRepository(
    private val api: ViaggiatrenoApi,
) : TrainRepository {

    private val _state = MutableStateFlow(TrainRepoState())
    val state: StateFlow<TrainRepoState> = _state.asStateFlow()

    override suspend fun cercaCorse(numero: String): List<CorsaAutocomplete> {
        _state.update { it.copy(loading = true, error = null) }
        return try {
            val corse = api.cercaTreno(numero.trim())
            _state.update {
                it.copy(loading = false, searchResults = corse, error = null)
            }
            corse
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update {
                it.copy(loading = false, searchResults = emptyList(), error = e.messageItaliano())
            }
            throw e
        }
    }

    override suspend fun andamento(
        numero: String,
        codOrigine: String,
        timestamp: String,
    ): AndamentoTreno {
        _state.update {
            it.copy(
                loading = true,
                error = null,
                selectedCorsa = CorsaAutocomplete(
                    numero = numero,
                    codOrigine = codOrigine,
                    timestamp = timestamp,
                ),
            )
        }
        return try {
            val data = api.andamento(numero, codOrigine, timestamp)
            _state.update { it.copy(loading = false, andamento = data, error = null) }
            data
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(loading = false, error = e.messageItaliano()) }
            throw e
        }
    }

    override suspend fun autocompleteStazione(nome: String): List<StazioneAutocomplete> =
        api.autocompleteStazione(nome)

    override suspend fun partenze(codiceStazione: String): List<PartenzaBoard> =
        api.partenze(codiceStazione).map { it.toBoard() }

    override suspend fun coordinate(codici: List<String>): Map<String, CoordinateStazione> =
        api.coordinate(codici)

    override suspend fun stazioniRegione(regione: Int): List<StazioneGeo> =
        api.elencoStazioni(regione).map {
            StazioneGeo(codice = it.codice, nome = it.nome, lat = it.lat, lon = it.lon)
        }

    suspend fun refreshAndamento() {
        val corsa = _state.value.selectedCorsa
            ?: throw ApiException("Nessuna corsa selezionata.")
        andamento(corsa.numero, corsa.codOrigine, corsa.timestamp)
    }

    suspend fun selectCorsa(corsa: CorsaAutocomplete): AndamentoTreno {
        _state.update { it.copy(selectedCorsa = corsa) }
        return andamento(corsa.numero, corsa.codOrigine, corsa.timestamp)
    }

    suspend fun selectTrainKey(key: TrainKey): AndamentoTreno =
        selectCorsa(key.toCorsa())

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    private fun PartenzaItem.toBoard(): PartenzaBoard = PartenzaBoard(
        numeroTreno = numeroTreno,
        destinazione = destinazione,
        ritardo = ritardo,
        compOrarioPartenza = compOrarioPartenza,
        compNumeroTreno = compNumeroTreno,
        binarioEffettivoPartenzaDescrizione = binarioEffettivoPartenzaDescrizione,
        binarioProgrammatoPartenzaDescrizione = binarioProgrammatoPartenzaDescrizione,
    )

    private fun Throwable.messageItaliano(): String =
        (this as? ApiException)?.message
            ?: message
            ?: "Il servizio orari Viaggiatreno non risponde. Riprova tra poco."
}
