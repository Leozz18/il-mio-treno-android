package it.ilmiotreno.app.data.repository

import android.content.Context
import it.ilmiotreno.app.data.prefs.AppPreferences
import it.ilmiotreno.app.domain.model.TrainKey
import it.ilmiotreno.app.domain.model.TripSessionState
import it.ilmiotreno.app.notifications.AlertNotifier
import it.ilmiotreno.app.service.TripMonitorService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Contratto per avvio/stop monitoraggio viaggio (Foreground Service consumerà gli stessi dati).
 */
interface TripRepository {
    val tripActive: Flow<Boolean>

    suspend fun startTrip(
        numero: String,
        codOrigine: String,
        timestamp: String,
        salita: String,
        discesa: String,
    )

    suspend fun stopTrip()
}

/**
 * Persistenza sessione viaggio su DataStore per process death.
 * Espone anche flag avvisi e ripristino [TripSessionState].
 * Avvia/ferma [TripMonitorService] insieme alla sessione.
 */
class PersistentTripRepository(
    private val preferences: AppPreferences,
    private val scope: CoroutineScope,
    context: Context,
) : TripRepository {

    private val appContext = context.applicationContext

    private val active = MutableStateFlow(false)
    override val tripActive: Flow<Boolean> = active.asStateFlow()

    private val _session = MutableStateFlow<TripSessionState?>(null)
    val session: Flow<TripSessionState?> = _session.asStateFlow()

    init {
        scope.launch { restore() }
    }

    private suspend fun restore() {
        val saved = preferences.tripSession.first()
        _session.value = saved
        if (saved != null && saved.viaggioActive) {
            active.value = true
            TripMonitorService.start(appContext)
        } else {
            val ui = preferences.persistedUiState.first()
            if (ui.viaggioActive && ui.lastTrainKey != null) {
                active.value = true
                _session.value = TripSessionState(
                    trainKey = ui.lastTrainKey,
                    viaggioActive = true,
                    salita = ui.salita,
                    discesa = ui.discesa,
                    twoStopsAwayFired = ui.twoStopsAwayFired,
                    arrivalFired = ui.arrivalFired,
                    gpsTwoStopsAwayFired = ui.gpsTwoStopsAwayFired,
                    stopPassedFired = ui.stopPassedFired,
                    previousPlatformNumero = ui.previousPlatformNumero,
                    startedAtMs = ui.tripStartedAtMs ?: System.currentTimeMillis(),
                )
                TripMonitorService.start(appContext)
            }
        }
    }

    override suspend fun startTrip(
        numero: String,
        codOrigine: String,
        timestamp: String,
        salita: String,
        discesa: String,
    ) {
        val key = TrainKey(numero, codOrigine, timestamp)
        val started = System.currentTimeMillis()
        val session = TripSessionState(
            trainKey = key,
            viaggioActive = true,
            salita = salita,
            discesa = discesa,
            twoStopsAwayFired = false,
            arrivalFired = false,
            gpsTwoStopsAwayFired = false,
            stopPassedFired = false,
            previousPlatformNumero = null,
            startedAtMs = started,
        )
        _session.value = session
        active.value = true
        preferences.setTripSession(session)
        val ui = preferences.persistedUiState.first()
        preferences.setPersistedUiState(
            ui.copy(
                lastTrainKey = key,
                viaggioActive = true,
                salita = salita,
                discesa = discesa,
                twoStopsAwayFired = false,
                arrivalFired = false,
                gpsTwoStopsAwayFired = false,
                stopPassedFired = false,
                previousPlatformNumero = null,
                tripStartedAtMs = started,
            ),
        )
        TripMonitorService.start(appContext)
    }

    override suspend fun stopTrip() {
        // "Termina viaggio" utente: cancella anche gli avvisi (non solo la ongoing).
        AlertNotifier(appContext).cancelAllAlerts()
        clearTripState()
        TripMonitorService.stop(appContext)
    }

    /** Pulisce sessione senza fermare il service (chiamato dal service in chiusura). */
    suspend fun clearTripState() {
        active.value = false
        _session.value = null
        preferences.setTripSession(null)
        val ui = preferences.persistedUiState.first()
        preferences.setPersistedUiState(
            ui.copy(
                viaggioActive = false,
                twoStopsAwayFired = false,
                arrivalFired = false,
                gpsTwoStopsAwayFired = false,
                stopPassedFired = false,
                previousPlatformNumero = null,
                tripStartedAtMs = null,
            ),
        )
    }

    suspend fun updateAlertFlags(
        twoStopsAwayFired: Boolean? = null,
        arrivalFired: Boolean? = null,
        gpsTwoStopsAwayFired: Boolean? = null,
        stopPassedFired: Boolean? = null,
        previousPlatformNumero: String? = null,
        clearPreviousPlatform: Boolean = false,
    ) {
        val current = _session.value ?: return
        val updated = current.copy(
            twoStopsAwayFired = twoStopsAwayFired ?: current.twoStopsAwayFired,
            arrivalFired = arrivalFired ?: current.arrivalFired,
            gpsTwoStopsAwayFired = gpsTwoStopsAwayFired ?: current.gpsTwoStopsAwayFired,
            stopPassedFired = stopPassedFired ?: current.stopPassedFired,
            previousPlatformNumero = when {
                clearPreviousPlatform -> null
                previousPlatformNumero != null -> previousPlatformNumero
                else -> current.previousPlatformNumero
            },
        )
        _session.value = updated
        preferences.setTripSession(updated)
        val ui = preferences.persistedUiState.first()
        preferences.setPersistedUiState(
            ui.copy(
                twoStopsAwayFired = updated.twoStopsAwayFired,
                arrivalFired = updated.arrivalFired,
                gpsTwoStopsAwayFired = updated.gpsTwoStopsAwayFired,
                stopPassedFired = updated.stopPassedFired,
                previousPlatformNumero = updated.previousPlatformNumero,
            ),
        )
    }

    suspend fun currentSession(): TripSessionState? =
        _session.value ?: preferences.tripSession.first()
}
