package it.ilmiotreno.app.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.ilmiotreno.app.data.repository.LocationRepository
import it.ilmiotreno.app.data.repository.PreferencesRepository
import it.ilmiotreno.app.data.repository.TrainRepository
import it.ilmiotreno.app.data.repository.TripRepository
import it.ilmiotreno.app.domain.logic.TrainLogic
import it.ilmiotreno.app.domain.model.AndamentoTreno
import it.ilmiotreno.app.domain.model.Avanzamento
import it.ilmiotreno.app.domain.model.BinarioStato
import it.ilmiotreno.app.domain.model.CorsaAutocomplete
import it.ilmiotreno.app.domain.model.GpsContext
import it.ilmiotreno.app.domain.model.GpsPosizione
import it.ilmiotreno.app.domain.model.HabitualTrain
import it.ilmiotreno.app.domain.model.TipoBinario
import it.ilmiotreno.app.ui.util.TimeFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class TimelineStopUi(
    val key: String,
    val name: String,
    val timeProgrammed: String?,
    val timeExpected: String?,
    val timeActual: String?,
    val isPassed: Boolean,
    val isCurrent: Boolean,
    val isSalita: Boolean,
    val isDiscesa: Boolean,
    val isSuppressed: Boolean,
)

data class TrainUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val corse: List<CorsaAutocomplete> = emptyList(),
    val showCorsePicker: Boolean = false,
    val habitualTrains: List<HabitualTrain> = emptyList(),
    val selectedCorsa: CorsaAutocomplete? = null,
    val treno: AndamentoTreno? = null,
    val avanzamento: Avanzamento? = null,
    val binario: BinarioStato? = null,
    val previousBinario: BinarioStato? = null,
    val platformChangedBanner: String? = null,
    val salita: String? = null,
    val discesa: String? = null,
    val fermateOptions: List<String> = emptyList(),
    val stops: List<TimelineStopUi> = emptyList(),
    val isHabitual: Boolean = false,
    val isTripActive: Boolean = false,
    /** True se l'utente ha premuto GPS e abbiamo una posizione. */
    val gpsActive: Boolean = false,
    val gpsHint: String? = null,
    /** Segnale one-shot: la UI deve richiedere POST_NOTIFICATIONS prima di startTrip. */
    val requestNotificationPermission: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
    /** Frazione 0..1 da [it.ilmiotreno.app.domain.logic.TrainLogic.tripProgressFraction]. */
    val tripProgress: Float = 0f,
    val nextStopName: String? = null,
    val expectedArrival: String? = null,
)

/**
 * UDF: [uiState] + intent pubblici. Rete su [Dispatchers.IO].
 *
 * Koin tipico:
 * `viewModel { TrainViewModel(get(), get(), get(), get()) }`
 */
class TrainViewModel(
    private val trainRepository: TrainRepository,
    private val preferencesRepository: PreferencesRepository,
    private val tripRepository: TripRepository,
    private val locationRepository: LocationRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TrainUiState())
    val uiState: StateFlow<TrainUiState> = _uiState.asStateFlow()

    private var pollJob: Job? = null
    private var gpsPos: GpsPosizione? = null
    private var gpsCoords: Map<String, it.ilmiotreno.app.domain.model.CoordinateStazione> = emptyMap()

    init {
        viewModelScope.launch {
            preferencesRepository.habitualTrains.collect { list ->
                _uiState.update { state ->
                    val numero = state.selectedCorsa?.numero
                        ?: state.treno?.numeroTreno?.toString()
                    state.copy(
                        habitualTrains = list,
                        isHabitual = numero != null && list.any { it.numero == numero },
                    )
                }
            }
        }
        viewModelScope.launch {
            tripRepository.tripActive.collect { active ->
                _uiState.update { it.copy(isTripActive = active) }
            }
        }
    }

    fun onQueryChange(value: String) {
        _uiState.update {
            it.copy(query = value.filter { ch -> ch.isDigit() }.take(6), error = null)
        }
    }

    fun retry() {
        if (_uiState.value.selectedCorsa != null) {
            loadAndamento(resetStops = false)
        } else {
            search()
        }
    }

    fun search() {
        val numero = _uiState.value.query.trim()
        if (numero.isEmpty()) {
            _uiState.update { it.copy(error = "Inserisci il numero del treno") }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(isSearching = true, error = null, showCorsePicker = false, corse = emptyList())
            }
            try {
                val corse = withContext(Dispatchers.IO) {
                    trainRepository.cercaCorse(numero)
                }
                when {
                    corse.isEmpty() -> {
                        _uiState.update {
                            it.copy(
                                isSearching = false,
                                error = "Nessuna corsa trovata per $numero",
                            )
                        }
                    }
                    corse.size == 1 -> {
                        _uiState.update { it.copy(isSearching = false, corse = corse) }
                        selectCorsa(corse.first())
                    }
                    else -> {
                        _uiState.update {
                            it.copy(
                                isSearching = false,
                                corse = corse,
                                showCorsePicker = true,
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSearching = false,
                        error = e.message ?: "Errore ricerca treno",
                    )
                }
            }
        }
    }

    fun dismissCorsePicker() {
        _uiState.update { it.copy(showCorsePicker = false) }
    }

    fun selectCorsa(corsa: CorsaAutocomplete) {
        _uiState.update {
            it.copy(
                selectedCorsa = corsa,
                showCorsePicker = false,
                query = corsa.numero.ifBlank { it.query },
                platformChangedBanner = null,
                previousBinario = null,
            )
        }
        loadAndamento(resetStops = true)
        startPolling()
    }

    fun selectHabitual(train: HabitualTrain) {
        _uiState.update {
            it.copy(
                query = train.numero,
                salita = train.salita,
                discesa = train.discesa,
            )
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSearching = true, error = null) }
            try {
                val corse = withContext(Dispatchers.IO) {
                    trainRepository.cercaCorse(train.numero)
                }
                if (corse.isEmpty()) {
                    _uiState.update {
                        it.copy(isSearching = false, error = "Corsa abituale non trovata oggi")
                    }
                    return@launch
                }
                val corsa = corse.first()
                _uiState.update {
                    it.copy(
                        isSearching = false,
                        selectedCorsa = corsa,
                        salita = train.salita,
                        discesa = train.discesa,
                    )
                }
                loadAndamento(resetStops = false)
                startPolling()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isSearching = false, error = e.message ?: "Errore caricamento abituale")
                }
            }
        }
    }

    /** Apre un treno dalla tab Partenze (solo numero; disambigua se serve). */
    fun openFromDeparture(numero: String) {
        _uiState.update { it.copy(query = numero.filter { ch -> ch.isDigit() }) }
        search()
    }

    fun setSalita(stazione: String) {
        _uiState.update { it.copy(salita = stazione) }
        recomputeDerived()
    }

    fun setDiscesa(stazione: String) {
        _uiState.update { it.copy(discesa = stazione) }
        recomputeDerived()
    }

    fun dismissPlatformBanner() {
        _uiState.update { it.copy(platformChangedBanner = null) }
    }

    fun toggleHabitual() {
        val state = _uiState.value
        val numero = state.selectedCorsa?.numero
            ?: state.treno?.numeroTreno?.toString()
            ?: return
        val salita = state.salita ?: return
        val discesa = state.discesa ?: return
        viewModelScope.launch {
            if (state.isHabitual) {
                preferencesRepository.removeHabitualTrain(numero)
            } else {
                preferencesRepository.upsertHabitualTrain(
                    HabitualTrain(numero = numero, salita = salita, discesa = discesa),
                )
            }
        }
    }

    /**
     * GPS opzionale: aggiorna avanzamento con proiezione sul tratto.
     * La UI deve aver già ottenuto ACCESS_FINE_LOCATION / COARSE.
     */
    fun refreshGps() {
        viewModelScope.launch {
            try {
                val pos = withContext(Dispatchers.IO) { locationRepository.currentPosition() }
                gpsPos = pos
                if (pos == null) {
                    _uiState.update {
                        it.copy(
                            gpsActive = false,
                            gpsHint = "Posizione non disponibile",
                        )
                    }
                    return@launch
                }
                val treno = _uiState.value.treno
                val ids = treno?.fermate?.mapNotNull { f ->
                    f.id.takeIf { it.isNotBlank() }
                }.orEmpty()
                if (ids.isNotEmpty()) {
                    gpsCoords = withContext(Dispatchers.IO) {
                        trainRepository.coordinate(ids)
                    }
                }
                _uiState.update {
                    it.copy(gpsActive = true, gpsHint = "GPS attivo")
                }
                recomputeDerived()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        gpsActive = false,
                        gpsHint = e.message ?: "Errore GPS",
                    )
                }
            }
        }
    }

    /**
     * Avvia/ferma modalità viaggio.
     * POST_NOTIFICATIONS: richiesto dalla UI al primo avvio utile (qui o da Impostazioni),
     * non al launch dell'app — vedi [consumeNotificationPermissionRequest].
     */
    fun toggleTripMode() {
        val state = _uiState.value
        if (state.isTripActive) {
            viewModelScope.launch { tripRepository.stopTrip() }
            return
        }
        val corsa = state.selectedCorsa
        val salita = state.salita
        val discesa = state.discesa
        if (corsa == null || salita.isNullOrBlank() || discesa.isNullOrBlank()) {
            _uiState.update {
                it.copy(error = "Seleziona salita e discesa prima di avviare il viaggio")
            }
            return
        }
        _uiState.update { it.copy(requestNotificationPermission = true) }
    }

    fun consumeNotificationPermissionRequest() {
        _uiState.update { it.copy(requestNotificationPermission = false) }
    }

    /** Chiamato dalla UI dopo (o senza) grant notifiche. */
    fun confirmStartTrip() {
        val state = _uiState.value
        val corsa = state.selectedCorsa ?: return
        val salita = state.salita ?: return
        val discesa = state.discesa ?: return
        viewModelScope.launch {
            tripRepository.startTrip(
                numero = corsa.numero,
                codOrigine = corsa.codOrigine,
                timestamp = corsa.timestamp,
                salita = salita,
                discesa = discesa,
            )
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    private fun loadAndamento(resetStops: Boolean) {
        val corsa = _uiState.value.selectedCorsa ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val treno = withContext(Dispatchers.IO) {
                    trainRepository.andamento(corsa.numero, corsa.codOrigine, corsa.timestamp)
                }
                val options = treno.fermate
                    .filterNot { TrainLogic.fermataSoppressa(it, treno.fermateSoppresse) }
                    .map { TrainLogic.titolo(it.stazione) }
                    .filter { it.isNotBlank() }
                    .distinct()
                val salita = when {
                    !resetStops && !_uiState.value.salita.isNullOrBlank() -> _uiState.value.salita
                    options.isNotEmpty() -> options.first()
                    else -> null
                }
                val discesa = when {
                    !resetStops && !_uiState.value.discesa.isNullOrBlank() -> _uiState.value.discesa
                    options.size > 1 -> options.last()
                    else -> options.firstOrNull()
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        treno = treno,
                        fermateOptions = options,
                        salita = salita,
                        discesa = discesa,
                        isHabitual = it.habitualTrains.any { h -> h.numero == corsa.numero },
                    )
                }
                recomputeDerived()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, error = e.message ?: "Errore andamento treno")
                }
            }
        }
    }

    private fun recomputeDerived() {
        val state = _uiState.value
        val treno = state.treno ?: return
        val fermate = treno.fermate
        val gps = if (state.gpsActive) {
            GpsContext(posizione = gpsPos, coordinate = gpsCoords)
        } else {
            null
        }
        val avv = TrainLogic.avanzamentoContinuo(fermate, treno, System.currentTimeMillis(), gps)
        val salitaIdx = indexOfStation(fermate, state.salita)
        val binarioFermata = fermate.getOrNull(salitaIdx.coerceAtLeast(0))
        val binario = TrainLogic.statoBinario(binarioFermata)

        val prev = state.previousBinario
        val banner = if (TrainLogic.platformChanged(prev, binario)) {
            "Binario cambiato: ${prev?.numero} → ${binario.numero}"
        } else {
            state.platformChangedBanner
        }

        val ritardoMin = treno.ritardo
        val ritardoMs = maxOf(0, ritardoMin).toLong() * 60_000L
        val stops = fermate.mapIndexed { index, f ->
            val name = TrainLogic.titolo(f.stazione)
            val programmed = TimeFormat.hhmm(f.arrivo_teorico ?: f.partenza_teorica)
            val actual = TimeFormat.hhmm(f.arrivoReale ?: f.partenzaReale)
            val expected = when {
                actual != null -> null
                f.effettiva != null -> TimeFormat.hhmm(f.effettiva)
                f.arrivo_teorico != null -> TimeFormat.hhmm(f.arrivo_teorico + ritardoMs)
                f.partenza_teorica != null -> TimeFormat.hhmm(f.partenza_teorica + ritardoMs)
                else -> null
            }
            val suppressed = TrainLogic.fermataSoppressa(f, treno.fermateSoppresse)
            TimelineStopUi(
                key = f.id.ifBlank { "${f.stazione}-$index" },
                name = name,
                timeProgrammed = programmed,
                timeExpected = expected,
                timeActual = actual,
                isPassed = index < avv.prossima || TrainLogic.fermataPartita(f, index == fermate.lastIndex),
                isCurrent = index == avv.prossima,
                isSalita = name.equals(state.salita, ignoreCase = true),
                isDiscesa = name.equals(state.discesa, ignoreCase = true),
                isSuppressed = suppressed,
            )
        }

        val discesaIdx = indexOfStation(fermate, state.discesa)
        val gpsHint = buildGpsHint(state, salitaIdx, discesaIdx, gps)
        val tripProgress = TrainLogic.tripProgressFraction(
            fermate = fermate,
            meta = treno,
            salitaIndex = salitaIdx,
            discesaIndex = discesaIdx,
            gps = gps,
        ).toFloat()
        val nextStopName = fermate.getOrNull(avv.prossima)?.let { TrainLogic.titolo(it.stazione) }
        val expectedArrival = stops.getOrNull(discesaIdx)?.let { stop ->
            stop.timeActual ?: stop.timeExpected ?: stop.timeProgrammed
        }

        _uiState.update {
            it.copy(
                avanzamento = avv,
                binario = binario,
                previousBinario = if (binario.tipo == TipoBinario.Effettivo) binario else prev ?: binario,
                platformChangedBanner = banner,
                stops = stops,
                gpsHint = gpsHint ?: it.gpsHint,
                tripProgress = tripProgress,
                nextStopName = nextStopName,
                expectedArrival = expectedArrival,
            )
        }
    }

    private fun buildGpsHint(
        state: TrainUiState,
        salitaIdx: Int,
        discesaIdx: Int,
        gps: GpsContext?,
    ): String? {
        if (!state.gpsActive || gps?.posizione == null) return state.gpsHint
        val discesaFermata = state.treno?.fermate?.getOrNull(discesaIdx) ?: return null
        val coord = gps.coordinate[discesaFermata.id] ?: return "GPS attivo"
        val dist = TrainLogic.distanzaMetri(gps.posizione!!, coord)
        return "Discesa a ${TrainLogic.fmtDistanza(dist)}"
    }

    private fun indexOfStation(fermate: List<it.ilmiotreno.app.domain.model.Fermata>, name: String?): Int {
        if (name.isNullOrBlank()) return 0
        val idx = fermate.indexOfFirst {
            TrainLogic.titolo(it.stazione).equals(name, ignoreCase = true)
        }
        return if (idx >= 0) idx else 0
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            while (isActive) {
                delay(30_000)
                if (_uiState.value.selectedCorsa != null) {
                    refreshQuiet()
                }
            }
        }
    }

    private suspend fun refreshQuiet() {
        val corsa = _uiState.value.selectedCorsa ?: return
        try {
            val treno = withContext(Dispatchers.IO) {
                trainRepository.andamento(corsa.numero, corsa.codOrigine, corsa.timestamp)
            }
            _uiState.update { it.copy(treno = treno) }
            recomputeDerived()
        } catch (_: Exception) {
            // silenzioso in polling
        }
    }

    override fun onCleared() {
        pollJob?.cancel()
        super.onCleared()
    }
}
