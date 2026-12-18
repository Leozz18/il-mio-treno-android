package it.ilmiotreno.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import it.ilmiotreno.app.data.repository.TripRepository
import it.ilmiotreno.app.service.TripMonitorService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Azione notifica "Termina viaggio": ferma sessione e [TripMonitorService].
 */
class StopTripReceiver : BroadcastReceiver(), KoinComponent {

    private val tripRepository: TripRepository by inject()

    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                // stopTrip persiste la chiusura e ferma TripMonitorService
                tripRepository.stopTrip()
            } finally {
                // Garanzia se il service era già in chiusura
                TripMonitorService.stop(app)
                pending.finish()
            }
        }
    }
}
