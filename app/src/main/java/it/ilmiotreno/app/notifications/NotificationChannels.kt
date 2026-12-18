package it.ilmiotreno.app.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import it.ilmiotreno.app.R
import it.ilmiotreno.app.domain.logic.AlertEvaluator

/**
 * Canali notifica viaggio / avvisi.
 * Idempotente: sicuro chiamare da Application o dal service.
 */
object NotificationChannels {

    const val ONGOING = "trip_ongoing"
    const val ALERT_PLATFORM = "alert_platform"
    const val ALERT_TWO_STOPS = "alert_two_stops"
    const val ALERT_ARRIVAL = "alert_arrival"

    fun ensureCreated(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val app = context.applicationContext
        val nm = app.getSystemService(NotificationManager::class.java) ?: return

        val ongoing = NotificationChannel(
            ONGOING,
            app.getString(R.string.channel_ongoing_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = app.getString(R.string.channel_ongoing_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

        val platform = NotificationChannel(
            ALERT_PLATFORM,
            app.getString(R.string.channel_alert_platform_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = app.getString(R.string.channel_alert_platform_desc)
            enableVibration(true)
            vibrationPattern = AlertEvaluator.VIBRATE_PLATFORM_CHANGED
        }

        val twoStops = NotificationChannel(
            ALERT_TWO_STOPS,
            app.getString(R.string.channel_alert_two_stops_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = app.getString(R.string.channel_alert_two_stops_desc)
            enableVibration(true)
            vibrationPattern = AlertEvaluator.VIBRATE_TWO_STOPS_AWAY
        }

        val arrival = NotificationChannel(
            ALERT_ARRIVAL,
            app.getString(R.string.channel_alert_arrival_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = app.getString(R.string.channel_alert_arrival_desc)
            enableVibration(true)
            vibrationPattern = AlertEvaluator.VIBRATE_ARRIVAL
        }

        nm.createNotificationChannels(listOf(ongoing, platform, twoStops, arrival))
    }
}
