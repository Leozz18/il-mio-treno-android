package it.ilmiotreno.app.notifications

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.PendingIntentCompat
import it.ilmiotreno.app.R
import it.ilmiotreno.app.domain.logic.AlertEvaluator
import it.ilmiotreno.app.ui.MainActivity
import it.ilmiotreno.app.ui.screens.ArrivalAlertActivity

/**
 * Notifiche ad alta priorità per cambio binario, due fermate, arrivo.
 * Vibrazione esplicita oltre al pattern del canale (alcuni OEM ignorano il canale).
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
        vibrate(AlertEvaluator.VIBRATE_PLATFORM_CHANGED)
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
        vibrate(AlertEvaluator.VIBRATE_TWO_STOPS_AWAY)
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
        vibrate(AlertEvaluator.VIBRATE_ARRIVAL)
    }

    fun cancelAllAlerts() {
        val nm = app.getSystemService(NotificationManager::class.java) ?: return
        nm.cancel(ID_PLATFORM)
        nm.cancel(ID_TWO_STOPS)
        nm.cancel(ID_ARRIVAL)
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
            .setOnlyAlertOnce(true)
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
        nm.notify(id, notification)
    }

    private fun vibrate(pattern: LongArray) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = app.getSystemService(VibratorManager::class.java)
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            app.getSystemService(Vibrator::class.java)
        } ?: return
        if (!vibrator.hasVibrator()) return
        // AlertEvaluator: on/off (stile Web); VibrationEffect: off/on → prefisso 0
        val waveform = LongArray(pattern.size + 1)
        waveform[0] = 0L
        pattern.copyInto(waveform, destinationOffset = 1)
        val effect = VibrationEffect.createWaveform(waveform, -1)
        vibrator.vibrate(effect)
    }

    companion object {
        const val ID_PLATFORM = 2001
        const val ID_TWO_STOPS = 2002
        const val ID_ARRIVAL = 2003
    }
}
