package it.ilmiotreno.app.data.repository

import it.ilmiotreno.app.data.prefs.AppPreferences
import it.ilmiotreno.app.domain.model.HabitualStation
import it.ilmiotreno.app.domain.model.HabitualTrain
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * Persistenza abituali (DataStore + JSON).
 */
interface PreferencesRepository {
    val habitualTrains: Flow<List<HabitualTrain>>
    val habitualStations: Flow<List<HabitualStation>>

    suspend fun upsertHabitualTrain(train: HabitualTrain)
    suspend fun removeHabitualTrain(numero: String)
    suspend fun upsertHabitualStation(station: HabitualStation)
    suspend fun removeHabitualStation(codice: String)
}

class DataStorePreferencesRepository(
    private val preferences: AppPreferences,
) : PreferencesRepository {

    override val habitualTrains: Flow<List<HabitualTrain>> = preferences.habitualTrains
    override val habitualStations: Flow<List<HabitualStation>> = preferences.habitualStations

    override suspend fun upsertHabitualTrain(train: HabitualTrain) {
        val next = preferences.habitualTrains.first()
            .filterNot { it.numero == train.numero } + train
        preferences.setHabitualTrains(next)
    }

    override suspend fun removeHabitualTrain(numero: String) {
        preferences.setHabitualTrains(
            preferences.habitualTrains.first().filterNot { it.numero == numero },
        )
    }

    override suspend fun upsertHabitualStation(station: HabitualStation) {
        val next = preferences.habitualStations.first()
            .filterNot { it.codice == station.codice } + station
        preferences.setHabitualStations(next)
    }

    override suspend fun removeHabitualStation(codice: String) {
        preferences.setHabitualStations(
            preferences.habitualStations.first().filterNot { it.codice == codice },
        )
    }
}
