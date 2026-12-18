package it.ilmiotreno.app.service

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import it.ilmiotreno.app.data.repository.LocationRepository
import it.ilmiotreno.app.data.repository.PersistentTripRepository
import it.ilmiotreno.app.data.repository.TrainRepository
import it.ilmiotreno.app.domain.logic.AlertEvaluator
import it.ilmiotreno.app.domain.logic.TrainLogic
import it.ilmiotreno.app.domain.model.AndamentoTreno
import it.ilmiotreno.app.domain.model.BinarioStato
import it.ilmiotreno.app.domain.model.GpsContext
import it.ilmiotreno.app.domain.model.TipoBinario
import it.ilmiotreno.app.domain.model.TripSessionState
import it.ilmiotreno.app.notifications.AlertNotifier
import it.ilmiotreno.app.notifications.NotificationChannels
import it.ilmiotreno.app.notifications.TripNotificationRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.koin.android.ext.android.inject
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Foreground Service specialUse: polling andamento + notifica ongoing + avvisi.
 */
class TripMonitorService : Service() {

    private val trainRepository: TrainRepository by inject()
    private val tripRepository: PersistentTripRepository by inject()
    private val locationRepository: LocationRepository by inject()

    private val serviceJob = SupervisorJob()
    private val scope = CoroutineScope(serviceJob + Dispatchers.Default)
    private val tickMutex = Mutex()

    private lateinit var alertNotifier: AlertNotifier
    private var pollJob: Job? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private val online = AtomicBoolean(true)
    private var consecutiveErrors = 0
    private var lastAndamento: AndamentoTreno? = null
    private var gpsCoords: Map<String, it.ilmiotreno.app.domain.model.CoordinateStazione> = emptyMap()
    private var ending = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        alertNotifier = AlertNotifier(applicationContext)
        NotificationChannels.ensureCreated(applicationContext)
        registerNetworkCallback()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val placeholder = TripNotificationRenderer.buildOngoing(
            applicationContext,
            TripNotificationRenderer.snapshotFrom(
                andamento = AndamentoTreno(compNumeroTreno = "…"),
                salita = null,
                discesa = null,
            ),
        )
        startAsForeground(placeholder)

        scope.launch {
            val session = tripRepository.currentSession()
            if (session == null || !session.viaggioActive) {
                endTripAndStop(clearSession = false)
                return@launch
            }
            ensurePollLoop()
            tickOnce()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        ending = true
        unregisterNetworkCallback()
        pollJob?.cancel()
        serviceJob.cancel()
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        super.onDestroy()
    }

    private fun startAsForeground(notification: android.app.Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                TripNotificationRenderer.NOTIFICATION_ID_ONGOING,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(TripNotificationRenderer.NOTIFICATION_ID_ONGOING, notification)
        }
    }

    private fun ensurePollLoop() {
        if (pollJob?.isActive == true) return
        pollJob = scope.launch {
            while (isActive && !ending) {
                val session = tripRepository.currentSession()
                if (session == null || !session.viaggioActive) {
                    endTripAndStop(clearSession = false)
                    break
                }
                val mancanti = computeMancanti(session, lastAndamento)
                val wait = if (!online.get()) {
                    // Offline: attesa lunga senza wake aggressivo; NetworkCallback riprende.
                    AdaptivePoller.INTERVAL_FAR_MS
                } else {
                    AdaptivePoller.nextIntervalMs(mancanti, consecutiveErrors)
                }
                delay(wait)
                if (!isActive || ending) break
                if (online.get()) {
                    tickOnce()
                }
            }
        }
    }

    private suspend fun tickOnce() = tickMutex.withLock {
        if (ending) return
        val session = tripRepository.currentSession()
        if (session == null || !session.viaggioActive) {
            endTripAndStop(clearSession = false)
            return
        }

        val key = session.trainKey
        val andamento = try {
            trainRepository.andamento(key.numero, key.codOrigine, key.timestamp)
        } catch (_: Exception) {
            consecutiveErrors++
            updateOngoingFromCache(session)
            return
        }
        consecutiveErrors = 0
        lastAndamento = andamento

        val gpsPos = runCatching { locationRepository.currentPosition() }.getOrNull()
        val ids = andamento.fermate.mapNotNull { f -> f.id.takeIf { it.isNotBlank() } }
        if (ids.isNotEmpty() && (gpsCoords.isEmpty() || gpsPos != null)) {
            runCatching {
                gpsCoords = trainRepository.coordinate(ids)
            }
        }
        val gps = if (gpsPos != null) {
            GpsContext(posizione = gpsPos, coordinate = gpsCoords)
        } else {
            null
        }

        val snapshot = TripNotificationRenderer.snapshotFrom(
            andamento = andamento,
            salita = session.salita,
            discesa = session.discesa,
            gps = gps,
        )
        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify(
            TripNotificationRenderer.NOTIFICATION_ID_ONGOING,
            TripNotificationRenderer.buildOngoing(applicationContext, snapshot),
        )

        evaluateAndNotify(session, andamento, gps)

        val arrivalHandled = tripRepository.currentSession()?.arrivalFired == true
        val atDiscesa = isArrivedAtDiscesa(andamento, session)
        if (atDiscesa && arrivalHandled) {
            // Arrivo gestito: chiudi monitoraggio senza lasciare orphan
            endTripAndStop(clearSession = true)
        }
    }

    private suspend fun evaluateAndNotify(
        session: TripSessionState,
        andamento: AndamentoTreno,
        gps: GpsContext?,
    ) {
        val fermate = andamento.fermate
        val salitaIdx = indexOfStation(fermate, session.salita)
        val discesaIdx = indexOfStation(fermate, session.discesa)
        val idxProssima = TrainLogic.indiceProssima(fermate, andamento)
        val currentPlatform = TrainLogic.statoBinario(fermate.getOrNull(salitaIdx.coerceAtLeast(0)))
        val previousPlatform = session.previousPlatformNumero?.let {
            BinarioStato(numero = it, tipo = TipoBinario.Effettivo)
        }

        val discesaFermata = fermate.getOrNull(discesaIdx)
        val discesaSoppressa = TrainLogic.fermataSoppressa(discesaFermata, andamento.fermateSoppresse)
        val gpsDist = if (gps?.posizione != null && discesaFermata != null) {
            val coord = gps.coordinate[discesaFermata.id]
            if (coord != null) TrainLogic.distanzaMetri(gps.posizione!!, coord) else null
        } else {
            null
        }

        val events = AlertEvaluator.evaluate(
            previousPlatform = previousPlatform,
            currentPlatform = currentPlatform,
            viaggioActive = true,
            idxDiscesa = discesaIdx,
            idxProssima = idxProssima,
            gpsDistanceToDiscesaMeters = gpsDist,
            discesaSoppressa = discesaSoppressa,
            arrivato = andamento.arrivato,
            twoStopsAwayFired = session.twoStopsAwayFired,
            arrivalFired = session.arrivalFired,
            gpsTwoStopsAwayFired = session.gpsTwoStopsAwayFired,
        )

        val trainLabel = andamento.compNumeroTreno
            ?: andamento.numeroTreno?.toString()
            ?: session.trainKey.numero

        var twoStops = session.twoStopsAwayFired
        var arrival = session.arrivalFired
        var gpsTwo = session.gpsTwoStopsAwayFired
        var prevPlat = session.previousPlatformNumero

        for (event in events) {
            when (event) {
                is AlertEvaluator.AlertEvent.PlatformChanged -> {
                    alertNotifier.notifyPlatformChanged(event.from, event.to, trainLabel)
                    prevPlat = event.to
                }
                is AlertEvaluator.AlertEvent.TwoStopsAway -> {
                    alertNotifier.notifyTwoStopsAway(session.discesa, trainLabel)
                    twoStops = true
                    if (gpsDist != null &&
                        gpsDist <= AlertEvaluator.GPS_TWO_STOPS_MAX_METERS &&
                        gpsDist > AlertEvaluator.GPS_ARRIVAL_METERS
                    ) {
                        gpsTwo = true
                    }
                }
                is AlertEvaluator.AlertEvent.Arrival -> {
                    alertNotifier.notifyArrival(session.discesa, trainLabel)
                    arrival = true
                }
            }
        }

        if (currentPlatform.tipo == TipoBinario.Effettivo) {
            prevPlat = currentPlatform.numero
        }

        tripRepository.updateAlertFlags(
            twoStopsAwayFired = twoStops,
            arrivalFired = arrival,
            gpsTwoStopsAwayFired = gpsTwo,
            previousPlatformNumero = prevPlat,
        )
    }

    private fun updateOngoingFromCache(session: TripSessionState) {
        val andamento = lastAndamento ?: AndamentoTreno(
            numeroTreno = session.trainKey.numero.toIntOrNull(),
            compNumeroTreno = session.trainKey.numero,
        )
        val snapshot = TripNotificationRenderer.snapshotFrom(
            andamento = andamento,
            salita = session.salita,
            discesa = session.discesa,
        )
        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify(
            TripNotificationRenderer.NOTIFICATION_ID_ONGOING,
            TripNotificationRenderer.buildOngoing(applicationContext, snapshot),
        )
    }

    private fun computeMancanti(session: TripSessionState, andamento: AndamentoTreno?): Int {
        if (andamento == null) return 3
        val discesaIdx = indexOfStation(andamento.fermate, session.discesa)
        val prossima = TrainLogic.indiceProssima(andamento.fermate, andamento)
        return discesaIdx - prossima
    }

    private fun isArrivedAtDiscesa(andamento: AndamentoTreno, session: TripSessionState): Boolean {
        if (andamento.arrivato) return true
        val discesaIdx = indexOfStation(andamento.fermate, session.discesa)
        val f = andamento.fermate.getOrNull(discesaIdx) ?: return false
        return f.arrivoReale != null
    }

    private fun indexOfStation(
        fermate: List<it.ilmiotreno.app.domain.model.Fermata>,
        name: String?,
    ): Int {
        if (name.isNullOrBlank()) return 0
        val idx = fermate.indexOfFirst {
            TrainLogic.titolo(it.stazione).equals(name, ignoreCase = true)
        }
        return if (idx >= 0) idx else 0
    }

    private suspend fun endTripAndStop(clearSession: Boolean) {
        if (ending) return
        ending = true
        pollJob?.cancel()
        if (clearSession) {
            // clearTripState evita stopService ricorsivo mentre siamo già in chiusura
            runCatching { tripRepository.clearTripState() }
        }
        alertNotifier.cancelAllAlerts()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun registerNetworkCallback() {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return
        online.set(isNetworkUsable(cm))
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val wasOffline = !online.getAndSet(true)
                if (wasOffline) {
                    scope.launch { tickOnce() }
                }
            }

            override fun onLost(network: Network) {
                online.set(isNetworkUsable(cm))
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities,
            ) {
                online.set(
                    networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                        networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
                )
            }
        }
        networkCallback = callback
        runCatching { cm.registerNetworkCallback(request, callback) }
    }

    private fun unregisterNetworkCallback() {
        val callback = networkCallback ?: return
        networkCallback = null
        val cm = getSystemService(ConnectivityManager::class.java) ?: return
        runCatching { cm.unregisterNetworkCallback(callback) }
    }

    private fun isNetworkUsable(cm: ConnectivityManager): Boolean {
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    companion object {
        fun start(context: Context) {
            val app = context.applicationContext
            val intent = Intent(app, TripMonitorService::class.java)
            ContextCompat.startForegroundService(app, intent)
        }

        fun stop(context: Context) {
            val app = context.applicationContext
            runCatching {
                app.stopService(Intent(app, TripMonitorService::class.java))
            }
        }
    }
}
