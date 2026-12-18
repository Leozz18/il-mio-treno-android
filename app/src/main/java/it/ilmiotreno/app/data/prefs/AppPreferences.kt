package it.ilmiotreno.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import it.ilmiotreno.app.domain.model.HabitualStation
import it.ilmiotreno.app.domain.model.HabitualTrain
import it.ilmiotreno.app.domain.model.PersistedAppState
import it.ilmiotreno.app.domain.model.TripSessionState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "il_mio_treno_prefs",
)

fun Context.ilMioTrenoDataStore(): DataStore<Preferences> = appDataStore

/**
 * Persistenza DataStore Preferences con payload JSON (kotlinx.serialization).
 * Usa solo Application context (via DataStore), niente Activity.
 */
class AppPreferences(
    private val dataStore: DataStore<Preferences>,
    private val json: Json,
) {

    val habitualTrains: Flow<List<HabitualTrain>> = dataStore.data
        .map { prefs -> decodeList(prefs[KEY_HABITUAL_TRAINS], HabitualTrain.serializer()) }
        .distinctUntilChanged()

    /** Lista stazioni abituali (UI tabellone); tipicamente 0–1 elementi. */
    val habitualStations: Flow<List<HabitualStation>> = dataStore.data
        .map { prefs ->
            decodeList(prefs[KEY_HABITUAL_STATIONS], HabitualStation.serializer()).ifEmpty {
                // Migrazione da chiave singola legacy
                listOfNotNull(
                    decodeOrNull(prefs[KEY_HABITUAL_STATION], HabitualStation.serializer()),
                )
            }
        }
        .distinctUntilChanged()

    val habitualStation: Flow<HabitualStation?> = habitualStations
        .map { it.firstOrNull() }
        .distinctUntilChanged()

    val persistedUiState: Flow<PersistedAppState> = dataStore.data
        .map { prefs ->
            decodeOrNull(prefs[KEY_UI_STATE], PersistedAppState.serializer())
                ?: PersistedAppState()
        }
        .distinctUntilChanged()

    val tripSession: Flow<TripSessionState?> = dataStore.data
        .map { prefs -> decodeOrNull(prefs[KEY_TRIP_SESSION], TripSessionState.serializer()) }
        .distinctUntilChanged()

    suspend fun setHabitualTrains(trains: List<HabitualTrain>) {
        dataStore.edit { prefs ->
            prefs[KEY_HABITUAL_TRAINS] =
                json.encodeToString(ListSerializer(HabitualTrain.serializer()), trains)
        }
    }

    suspend fun setHabitualStations(stations: List<HabitualStation>) {
        dataStore.edit { prefs ->
            prefs[KEY_HABITUAL_STATIONS] =
                json.encodeToString(ListSerializer(HabitualStation.serializer()), stations)
            prefs.remove(KEY_HABITUAL_STATION)
        }
    }

    suspend fun setHabitualStation(station: HabitualStation?) {
        setHabitualStations(listOfNotNull(station))
    }

    suspend fun setPersistedUiState(state: PersistedAppState) {
        dataStore.edit { prefs ->
            prefs[KEY_UI_STATE] = json.encodeToString(PersistedAppState.serializer(), state)
        }
    }

    suspend fun setTripSession(session: TripSessionState?) {
        dataStore.edit { prefs ->
            if (session == null) {
                prefs.remove(KEY_TRIP_SESSION)
            } else {
                prefs[KEY_TRIP_SESSION] =
                    json.encodeToString(TripSessionState.serializer(), session)
            }
        }
    }

    private fun <T> decodeOrNull(
        raw: String?,
        serializer: kotlinx.serialization.KSerializer<T>,
    ): T? {
        if (raw.isNullOrBlank()) return null
        return try {
            json.decodeFromString(serializer, raw)
        } catch (_: Exception) {
            null
        }
    }

    private fun <T> decodeList(
        raw: String?,
        element: kotlinx.serialization.KSerializer<T>,
    ): List<T> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            json.decodeFromString(ListSerializer(element), raw)
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        private val KEY_HABITUAL_TRAINS = stringPreferencesKey("habitual_trains")
        private val KEY_HABITUAL_STATION = stringPreferencesKey("habitual_station")
        private val KEY_HABITUAL_STATIONS = stringPreferencesKey("habitual_stations")
        private val KEY_UI_STATE = stringPreferencesKey("persisted_ui_state")
        private val KEY_TRIP_SESSION = stringPreferencesKey("trip_session")
    }
}
