package it.ilmiotreno.app.notifications

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.PendingIntentCompat
import it.ilmiotreno.app.R
import it.ilmiotreno.app.ui.MainActivity
import it.ilmiotreno.app.ui.screens.ArrivalAlertActivity

/**
 * Notifiche ad alta priorità. Vibrazione **solo** dai pattern dei canali
 * (rispetta le impostazioni utente; niente doppia vibrazione).
 */
class AlertNotifier(
    context: Context,
) {
    private val app = context.applicationContext

    fun notifyPlatformChanged(from: String, to: String, trainNumber: String? = null) {
        NotificationChannels.ensureCreated(app)
        val title = "Cambio binario"
        val text = buildString {
            append("Binario $from → $to")
            if (!trainNumber.isNullOrBlank()) append(" · Treno $trainNumber")
        }
        val notification = baseAlertBuilder(NotificationChannels.ALERT_PLATFORM, title, text)
            .setContentIntent(openAppIntent())
            .build()
        notify(ID_PLATFORM, notification)
    }

    fun notifyTwoStopsAway(discesaName: String?, trainNumber: String? = null) {
        NotificationChannels.ensureCreated(app)
        val title = "Mancano due fermate"
        val text = buildString {
            if (!discesaName.isNullOrBlank()) {
                append("Prossima discesa: $discesaName")
            } else {
                append("Preparati: mancano due fermate alla discesa")
            }
            if (!trainNumber.isNullOrBlank()) append(" · Treno $trainNumber")
        }
        val notification = baseAlertBuilder(NotificationChannels.ALERT_TWO_STOPS, title, text)
            .setContentIntent(openAppIntent())
            .build()
        notify(ID_TWO_STOPS, notification)
    }

    /**
     * Arrivo: full-screen intent verso [ArrivalAlertActivity] dove consentito;
     * altrimenti heads-up ad alta priorità.
     */
    fun notifyArrival(discesaName: String?, trainNumber: String? = null) {
        NotificationChannels.ensureCreated(app)
        val station = discesaName?.takeIf { it.isNotBlank() } ?: "la tua fermata"
        val title = "Prossima fermata: $station"
        val text = "È la tua fermata di discesa"
            .let { if (!trainNumber.isNullOrBlank()) "$it · Treno $trainNumber" else it }

        val fullScreen = PendingIntentCompat.getActivity(
            app,
            10,
            Intent(app, ArrivalAlertActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(ArrivalAlertActivity.EXTRA_STATION, station)
                putExtra(ArrivalAlertActivity.EXTRA_TRAIN, trainNumber.orEmpty())
            },
            PendingIntent.FLAG_UPDATE_CURRENT,
            false,
        )

        val builder = baseAlertBuilder(NotificationChannels.ALERT_ARRIVAL, title, text)
            .setContentIntent(openAppIntent())
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)

        if (fullScreen != null) {
            builder.setFullScreenIntent(fullScreen, true)
        }

        notify(ID_ARRIVAL, builder.build())
    }

    fun notifyStopPassed(discesaName: String?, trainNumber: String? = null) {
        NotificationChannels.ensureCreated(app)
        val station = discesaName?.takeIf { it.isNotBlank() } ?: "la tua fermata"
        val title = "Hai superato $station"
        val text = "La fermata di discesa è già passata"
            .let { if (!trainNumber.isNullOrBlank()) "$it · Treno $trainNumber" else it }
        val notification = baseAlertBuilder(NotificationChannels.ALERT_ARRIVAL, title, text)
            .setContentIntent(openAppIntent())
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .build()
        notify(ID_STOP_PASSED, notification)
    }

    fun cancelAllAlerts() {
        val nm = app.getSystemService(NotificationManager::class.java) ?: return
        nm.cancel(ID_PLATFORM)
        nm.cancel(ID_TWO_STOPS)
        nm.cancel(ID_ARRIVAL)
        nm.cancel(ID_STOP_PASSED)
    }

    private fun baseAlertBuilder(
        channelId: String,
        title: String,
        text: String,
    ): NotificationCompat.Builder =
        NotificationCompat.Builder(app, channelId)
            .setSmallIcon(R.drawable.ic_stat_train)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setOnlyAlertOnce(AlertNotifyPolicy.ONLY_ALERT_ONCE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)

    private fun openAppIntent(): PendingIntent? =
        PendingIntentCompat.getActivity(
            app,
            2,
            Intent(app, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT,
            false,
        )

    private fun notify(id: Int, notification: android.app.Notification) {
        val nm = app.getSystemService(NotificationManager::class.java) ?: return
        if (AlertNotifyPolicy.shouldCancelBeforeRepublish()) {
            nm.cancel(id)
        }
        nm.notify(id, notification)
    }

    companion object {
        const val ID_PLATFORM = 2001
        const val ID_TWO_STOPS = 2002
        const val ID_ARRIVAL = 2003
        const val ID_STOP_PASSED = 2004
    }
}
