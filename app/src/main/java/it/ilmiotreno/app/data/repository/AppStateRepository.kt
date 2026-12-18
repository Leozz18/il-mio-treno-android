package it.ilmiotreno.app.data.repository

import it.ilmiotreno.app.data.prefs.AppPreferences
import it.ilmiotreno.app.domain.model.AppUiState
import it.ilmiotreno.app.domain.model.HabitualStation
import it.ilmiotreno.app.domain.model.HabitualTrain
import it.ilmiotreno.app.domain.model.PersistedAppState
import it.ilmiotreno.app.domain.model.TripSessionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Single source of truth aggregato: train StateFlow + viaggio + preferenze.
 * Pensato per Service / process death; la UI Compose usa i ViewModel dedicati.
 */
class AppStateRepository(
    private val trainRepository: DefaultTrainRepository,
    private val tripRepository: PersistentTripRepository,
    private val preferences: AppPreferences,
    private val scope: CoroutineScope,
) {

    private data class PrefsSlice(
        val trains: List<HabitualTrain>,
        val station: HabitualStation?,
        val ui: PersistedAppState,
    )

    private data class TripSlice(
        val active: Boolean,
        val session: TripSessionState?,
    )

    val uiState: StateFlow<AppUiState> = combine(
        trainRepository.state,
        combine(tripRepository.tripActive, tripRepository.session) { active, session ->
            TripSlice(active, session)
        },
        combine(
            preferences.habitualTrains,
            preferences.habitualStation,
            preferences.persistedUiState,
        ) { trains, station, ui ->
            PrefsSlice(trains, station, ui)
        },
    ) { train, trip, prefs ->
        AppUiState(
            selectedTab = prefs.ui.selectedTab,
            andamento = train.andamento,
            selectedCorsa = train.selectedCorsa,
            searchResults = train.searchResults,
            loading = train.loading,
            error = train.error,
            viaggioActive = trip.active,
            salita = trip.session?.salita ?: prefs.ui.salita,
            discesa = trip.session?.discesa ?: prefs.ui.discesa,
            habitualTrains = prefs.trains,
            habitualStation = prefs.station,
            showScrollHintTreno = prefs.ui.showScrollHintTreno,
            showScrollHintPartenze = prefs.ui.showScrollHintPartenze,
            twoStopsAwayFired = trip.session?.twoStopsAwayFired ?: prefs.ui.twoStopsAwayFired,
            arrivalFired = trip.session?.arrivalFired ?: prefs.ui.arrivalFired,
            gpsTwoStopsAwayFired = trip.session?.gpsTwoStopsAwayFired
                ?: prefs.ui.gpsTwoStopsAwayFired,
            previousPlatformNumero = trip.session?.previousPlatformNumero
                ?: prefs.ui.previousPlatformNumero,
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = AppUiState(),
    )

    fun setSelectedTab(tab: String) {
        scope.launch {
            val ui = preferences.persistedUiState.first()
            preferences.setPersistedUiState(ui.copy(selectedTab = tab))
        }
    }

    suspend fun persistUiHints(
        showScrollHintTreno: Boolean? = null,
        showScrollHintPartenze: Boolean? = null,
    ) {
        val ui = preferences.persistedUiState.first()
        preferences.setPersistedUiState(
            ui.copy(
                showScrollHintTreno = showScrollHintTreno ?: ui.showScrollHintTreno,
                showScrollHintPartenze = showScrollHintPartenze ?: ui.showScrollHintPartenze,
            ),
        )
    }
}
