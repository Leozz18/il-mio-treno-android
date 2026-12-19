package it.ilmiotreno.app.di

import it.ilmiotreno.app.data.network.HttpClients
import it.ilmiotreno.app.data.network.ViaggiatrenoApi
import it.ilmiotreno.app.data.prefs.AppPreferences
import it.ilmiotreno.app.data.prefs.ilMioTrenoDataStore
import it.ilmiotreno.app.data.repository.AppStateRepository
import it.ilmiotreno.app.data.repository.DataStorePreferencesRepository
import it.ilmiotreno.app.data.repository.DefaultTrainRepository
import it.ilmiotreno.app.data.repository.AndroidLocationRepository
import it.ilmiotreno.app.data.repository.LocationRepository
import it.ilmiotreno.app.data.repository.PersistentTripRepository
import it.ilmiotreno.app.data.repository.PreferencesRepository
import it.ilmiotreno.app.data.repository.TrainRepository
import it.ilmiotreno.app.data.repository.TripRepository
import it.ilmiotreno.app.notifications.AlertNotifier
import it.ilmiotreno.app.ui.theme.AppearanceStore
import it.ilmiotreno.app.ui.viewmodel.DeparturesViewModel
import it.ilmiotreno.app.ui.viewmodel.SettingsViewModel
import it.ilmiotreno.app.ui.viewmodel.TrainViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.Json
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module

/**
 * Networking, DataStore, repository e ViewModel.
 * Location: [AndroidLocationRepository] via LocationManager.
 */
val appModule = module {

    single(named("appScope")) {
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    }

    single<Json> { ViaggiatrenoApi.defaultJson }

    single { HttpClients.create(androidContext()) }

    single {
        ViaggiatrenoApi(
            client = get(),
            json = get(),
        )
    }

    single { androidContext().ilMioTrenoDataStore() }

    single {
        AppPreferences(
            dataStore = get(),
            json = get(),
        )
    }

    single { DefaultTrainRepository(api = get()) }
    single<TrainRepository> { get<DefaultTrainRepository>() }

    single<PreferencesRepository> {
        DataStorePreferencesRepository(preferences = get())
    }

    single {
        PersistentTripRepository(
            preferences = get(),
            scope = get(named("appScope")),
            context = androidContext(),
        )
    }
    single<TripRepository> { get<PersistentTripRepository>() }

    single {
        AppStateRepository(
            trainRepository = get(),
            tripRepository = get(),
            preferences = get(),
            scope = get(named("appScope")),
        )
    }

    single<LocationRepository> { AndroidLocationRepository(androidContext()) }

    single { AlertNotifier(androidContext()) }

    single { AppearanceStore(androidContext()) }

    viewModel { TrainViewModel(get(), get(), get(), get()) }
    viewModel { DeparturesViewModel(get(), get(), get()) }
    viewModel { SettingsViewModel(androidContext(), get()) }
}
