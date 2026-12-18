package it.ilmiotreno.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.ilmiotreno.app.data.repository.LocationRepository
import it.ilmiotreno.app.data.repository.PreferencesRepository
import it.ilmiotreno.app.data.repository.TrainRepository
import it.ilmiotreno.app.domain.logic.TrainLogic
import it.ilmiotreno.app.domain.model.CoordinateStazione
import it.ilmiotreno.app.domain.model.HabitualStation
import it.ilmiotreno.app.domain.model.PartenzaBoard
import it.ilmiotreno.app.domain.model.StazioneAutocomplete
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DeparturesUiState(
    val query: String = "",
    val suggestions: List<StazioneAutocomplete> = emptyList(),
    val showSuggestions: Boolean = false,
    val selectedStation: StazioneAutocomplete? = null,
    val habitualStations: List<HabitualStation> = emptyList(),
    val isHabitual: Boolean = false,
    val departures: List<PartenzaBoard> = emptyList(),
    val isLoading: Boolean = false,
    val isLocating: Boolean = false,
    val nearestHint: String? = null,
    val error: String? = null,
)

/**
 * UDF partenze stazione.
 * Koin: `viewModel { DeparturesViewModel(get(), get(), get()) }`
 */
@OptIn(FlowPreview::class)
class DeparturesViewModel(
    private val trainRepository: TrainRepository,
    private val preferencesRepository: PreferencesRepository,
    private val locationRepository: LocationRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DeparturesUiState())
    val uiState: StateFlow<DeparturesUiState> = _uiState.asStateFlow()

    private val queryFlow = MutableStateFlow("")
    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            preferencesRepository.habitualStations.collect { list ->
                _uiState.update { state ->
                    val codice = state.selectedStation?.codice
                    state.copy(
                        habitualStations = list,
                        isHabitual = codice != null && list.any { it.codice == codice },
                    )
                }
            }
        }
        viewModelScope.launch {
            queryFlow
                .debounce(280)
                .distinctUntilChanged()
                .collect { q ->
                    if (q.length < 2) {
                        _uiState.update {
                            it.copy(suggestions = emptyList(), showSuggestions = false)
                        }
                        return@collect
                    }
                    try {
                        val list = withContext(Dispatchers.IO) {
                            trainRepository.autocompleteStazione(q)
                        }
                        _uiState.update {
                            it.copy(
                                suggestions = list,
                                showSuggestions = list.isNotEmpty(),
                            )
                        }
                    } catch (_: Exception) {
                        _uiState.update {
                            it.copy(suggestions = emptyList(), showSuggestions = false)
                        }
                    }
                }
        }
    }

    fun onQueryChange(value: String) {
        _uiState.update { it.copy(query = value, error = null) }
        queryFlow.value = value.trim()
    }

    fun selectSuggestion(station: StazioneAutocomplete) {
        _uiState.update {
            it.copy(
                selectedStation = station,
                query = TrainLogic.titolo(station.nome),
                showSuggestions = false,
                suggestions = emptyList(),
            )
        }
        loadDepartures(station.codice)
    }

    fun selectHabitual(station: HabitualStation) {
        selectSuggestion(
            StazioneAutocomplete(nome = station.nome, codice = station.codice),
        )
    }

    fun dismissSuggestions() {
        _uiState.update { it.copy(showSuggestions = false) }
    }

    fun toggleHabitual() {
        val station = _uiState.value.selectedStation ?: return
        viewModelScope.launch {
            if (_uiState.value.isHabitual) {
                preferencesRepository.removeHabitualStation(station.codice)
            } else {
                preferencesRepository.upsertHabitualStation(
                    HabitualStation(
                        codice = station.codice,
                        nome = TrainLogic.titolo(station.nome),
                    ),
                )
            }
        }
    }

    /**
     * GPS stazione più vicina. La UI deve aver ottenuto il permesso location.
     */
    fun findNearestStation() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLocating = true, error = null, nearestHint = null) }
            try {
                val pos = withContext(Dispatchers.IO) { locationRepository.currentPosition() }
                if (pos == null) {
                    _uiState.update {
                        it.copy(
                            isLocating = false,
                            error = "Posizione non disponibile",
                        )
                    }
                    return@launch
                }
                val stazioni = withContext(Dispatchers.IO) {
                    trainRepository.stazioniRegione(0)
                }
                if (stazioni.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            isLocating = false,
                            error = "Elenco stazioni non disponibile",
                        )
                    }
                    return@launch
                }
                val nearest = stazioni.minByOrNull { s ->
                    TrainLogic.distanzaMetri(
                        pos,
                        CoordinateStazione(s.lat, s.lon, s.nome),
                    )
                }!!
                val dist = TrainLogic.distanzaMetri(
                    pos,
                    CoordinateStazione(nearest.lat, nearest.lon, nearest.nome),
                )
                val station = StazioneAutocomplete(
                    nome = nearest.nome,
                    codice = nearest.codice,
                )
                _uiState.update {
                    it.copy(
                        isLocating = false,
                        selectedStation = station,
                        query = TrainLogic.titolo(nearest.nome),
                        nearestHint = "Stazione più vicina · ${TrainLogic.fmtDistanza(dist)}",
                        showSuggestions = false,
                    )
                }
                loadDepartures(nearest.codice)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLocating = false,
                        error = e.message ?: "Errore localizzazione",
                    )
                }
            }
        }
    }

    fun refresh() {
        val codice = _uiState.value.selectedStation?.codice ?: return
        loadDepartures(codice)
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    private fun loadDepartures(codice: String) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val list = withContext(Dispatchers.IO) {
                    trainRepository.partenze(codice)
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        departures = list,
                        isHabitual = it.habitualStations.any { h -> h.codice == codice },
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = e.message ?: "Errore caricamento partenze",
                    )
                }
            }
        }
    }
}
