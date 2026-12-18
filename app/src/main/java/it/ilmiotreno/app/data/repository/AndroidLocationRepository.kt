package it.ilmiotreno.app.data.repository

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import it.ilmiotreno.app.domain.model.GpsPosizione
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * GPS via [LocationManager] (nessuna dipendenza Play Services).
 * Solo se permesso concesso; last-known + eventuale single update.
 */
class AndroidLocationRepository(
    context: Context,
) : LocationRepository {

    private val app = context.applicationContext

    override suspend fun currentPosition(): GpsPosizione? {
        if (!hasLocationPermission()) return null
        val lm = app.getSystemService(LocationManager::class.java) ?: return null

        val last = bestLastKnown(lm)
        if (last != null && isFresh(last)) {
            return last.toGps()
        }

        val fresh = withTimeoutOrNull(SINGLE_UPDATE_TIMEOUT_MS) {
            requestSingleUpdate(lm)
        }
        return fresh?.toGps() ?: last?.toGps()
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(app, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(app, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED ||
            coarse == PackageManager.PERMISSION_GRANTED
    }

    private fun bestLastKnown(lm: LocationManager): Location? {
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
        )
        var best: Location? = null
        for (provider in providers) {
            if (!lm.isProviderEnabled(provider)) continue
            val loc = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: continue
            if (best == null || loc.time > best.time) best = loc
        }
        return best
    }

    private fun isFresh(location: Location): Boolean =
        System.currentTimeMillis() - location.time < FRESH_MAX_AGE_MS

    private suspend fun requestSingleUpdate(lm: LocationManager): Location? =
        suspendCancellableCoroutine { cont ->
            val provider = when {
                lm.isProviderEnabled(LocationManager.GPS_PROVIDER) &&
                    ContextCompat.checkSelfPermission(
                        app,
                        Manifest.permission.ACCESS_FINE_LOCATION,
                    ) == PackageManager.PERMISSION_GRANTED -> LocationManager.GPS_PROVIDER
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) ->
                    LocationManager.NETWORK_PROVIDER
                else -> {
                    cont.resume(null)
                    return@suspendCancellableCoroutine
                }
            }

            val mainHandler = Handler(Looper.getMainLooper())
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    cleanup()
                    if (cont.isActive) cont.resume(location)
                }

                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

                override fun onProviderEnabled(provider: String) = Unit
                override fun onProviderDisabled(provider: String) = Unit

                fun cleanup() {
                    runCatching { lm.removeUpdates(this) }
                }
            }

            cont.invokeOnCancellation {
                mainHandler.post { listener.cleanup() }
            }

            mainHandler.post {
                try {
                    @Suppress("DEPRECATION")
                    lm.requestSingleUpdate(provider, listener, Looper.getMainLooper())
                } catch (_: SecurityException) {
                    if (cont.isActive) cont.resume(null)
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }

    private fun Location.toGps(): GpsPosizione = GpsPosizione(
        lat = latitude,
        lon = longitude,
        precisione = if (hasAccuracy()) accuracy.toDouble() else null,
        at = time,
    )

    companion object {
        private const val FRESH_MAX_AGE_MS = 60_000L
        private const val SINGLE_UPDATE_TIMEOUT_MS = 8_000L
    }
}
