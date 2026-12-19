package it.ilmiotreno.app.notifications

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.PendingIntentCompat
import it.ilmiotreno.app.R
import it.ilmiotreno.app.domain.logic.TrainLogic
import it.ilmiotreno.app.domain.model.AndamentoTreno
import it.ilmiotreno.app.domain.model.BinarioStato
import it.ilmiotreno.app.domain.model.GpsContext
import it.ilmiotreno.app.domain.model.TipoBinario
import it.ilmiotreno.app.ui.MainActivity

/**
 * Snapshot per la notifica ongoing del viaggio.
 */
data class TripNotificationSnapshot(
    val trainNumber: String,
    val nextStopName: String?,
    val platform: BinarioStato?,
    val delayMinutes: Int,
    val progressPercent: Int,
    val salitaName: String?,
    val discesaName: String?,
)

object TripNotificationRenderer {

    const val NOTIFICATION_ID_ONGOING = 1001
    const val ACTION_STOP_TRIP = "it.ilmiotreno.app.action.STOP_TRIP"

    fun snapshotFrom(
        andamento: AndamentoTreno,
        salita: String?,
        discesa: String?,
        nowMs: Long = System.currentTimeMillis(),
        gps: GpsContext? = null,
    ): TripNotificationSnapshot {
        val fermate = andamento.fermate
        val salitaIdx = indexOfStation(fermate, salita)
        val discesaIdx = indexOfStation(fermate, discesa).coerceAtLeast(salitaIdx)
        val prossima = TrainLogic.indiceProssima(fermate, andamento)
        val nextName = fermate.getOrNull(prossima)?.let { TrainLogic.titolo(it.stazione) }
        val binario = TrainLogic.statoBinario(fermate.getOrNull(salitaIdx.coerceAtLeast(0)))
        val fraction = TrainLogic.tripProgressFraction(
            fermate = fermate,
            meta = andamento,
            salitaIndex = salitaIdx.coerceAtLeast(0),
            discesaIndex = discesaIdx,
            now = nowMs,
            gps = gps,
        )
        val numero = andamento.compNumeroTreno
            ?: andamento.numeroTreno?.toString()
            ?: "—"
        return TripNotificationSnapshot(
            trainNumber = numero,
            nextStopName = nextName,
            platform = binario,
            delayMinutes = andamento.ritardo,
            progressPercent = (fraction * 100).toInt().coerceIn(0, 100),
            salitaName = salita,
            discesaName = discesa,
        )
    }

    fun buildOngoing(context: Context, snapshot: TripNotificationSnapshot): Notification {
        val app = context.applicationContext
        NotificationChannels.ensureCreated(app)

        val contentIntent = PendingIntentCompat.getActivity(
            app,
            0,
            Intent(app, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT,
            false,
        )

        val stopIntent = PendingIntentCompat.getBroadcast(
            app,
            1,
            Intent(app, StopTripReceiver::class.java).setAction(ACTION_STOP_TRIP),
            PendingIntent.FLAG_UPDATE_CURRENT,
            false,
        )

        val title = "Treno ${snapshot.trainNumber}"
        val text = buildContentText(snapshot)
        val shortCritical = snapshot.nextStopName?.let { "Prossima: $it" }
            ?: "Viaggio in corso"

        if (Build.VERSION.SDK_INT >= 36) {
            val progressive = tryBuildProgressStyleNotification(
                app = app,
                title = title,
                text = text,
                shortCritical = shortCritical,
                percent = snapshot.progressPercent,
                contentIntent = contentIntent,
                stopIntent = stopIntent,
            )
            if (progressive != null) return progressive
        }

        return NotificationCompat.Builder(app, NotificationChannels.ONGOING)
            .setSmallIcon(R.drawable.ic_stat_train)
            .setColor(it.ilmiotreno.app.ui.theme.AppearanceStore.notificationAccent(app))
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setProgress(100, snapshot.progressPercent, false)
            .setContentIntent(contentIntent)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, "Termina viaggio", stopIntent)
            .build()
    }

    private fun buildContentText(snapshot: TripNotificationSnapshot): String {
        val parts = mutableListOf<String>()
        snapshot.nextStopName?.let { parts += "Prossima: $it" }
        snapshot.platform?.let { p ->
            when (p.tipo) {
                TipoBinario.Effettivo -> parts += "Binario ${p.numero}"
                TipoBinario.Programmato -> parts += "Binario ${p.numero} (programmato)"
                TipoBinario.Assente -> Unit
            }
        }
        when {
            snapshot.delayMinutes > 0 -> parts += "Ritardo ${snapshot.delayMinutes} min"
            snapshot.delayMinutes < 0 -> parts += "Anticipo ${-snapshot.delayMinutes} min"
            else -> parts += "In orario"
        }
        if (!snapshot.discesaName.isNullOrBlank()) {
            parts += "Discesa: ${snapshot.discesaName}"
        }
        return parts.joinToString(" · ")
    }

    /**
     * API 36+ [Notification.ProgressStyle] via reflection (compileSdk 35).
     * Fallback null se classi/metodi assenti.
     */
    private fun tryBuildProgressStyleNotification(
        app: Context,
        title: String,
        text: String,
        shortCritical: String,
        percent: Int,
        contentIntent: PendingIntent?,
        stopIntent: PendingIntent?,
    ): Notification? {
        return try {
            val builderClass = Class.forName("android.app.Notification\$Builder")
            val progressStyleClass = Class.forName("android.app.Notification\$ProgressStyle")
            val segmentClass = Class.forName("android.app.Notification\$ProgressStyle\$Segment")
            val pointClass = Class.forName("android.app.Notification\$ProgressStyle\$Point")

            val builderCtor = builderClass.getConstructor(Context::class.java, String::class.java)
            val builder = builderCtor.newInstance(app, NotificationChannels.ONGOING)

            builderClass.getMethod("setSmallIcon", Int::class.javaPrimitiveType)
                .invoke(builder, R.drawable.ic_stat_train)
            try {
                builderClass.getMethod("setColor", Int::class.javaPrimitiveType)
                    .invoke(builder, it.ilmiotreno.app.ui.theme.AppearanceStore.notificationAccent(app))
            } catch (_: Throwable) {
                // colore accento opzionale
            }
            builderClass.getMethod("setContentTitle", CharSequence::class.java)
                .invoke(builder, title)
            builderClass.getMethod("setContentText", CharSequence::class.java)
                .invoke(builder, text)
            builderClass.getMethod("setOngoing", Boolean::class.javaPrimitiveType)
                .invoke(builder, true)
            builderClass.getMethod("setOnlyAlertOnce", Boolean::class.javaPrimitiveType)
                .invoke(builder, true)
            builderClass.getMethod("setCategory", String::class.java)
                .invoke(builder, Notification.CATEGORY_TRANSPORT)
            builderClass.getMethod("setVisibility", Int::class.javaPrimitiveType)
                .invoke(builder, Notification.VISIBILITY_PUBLIC)
            if (contentIntent != null) {
                builderClass.getMethod("setContentIntent", PendingIntent::class.java)
                    .invoke(builder, contentIntent)
            }

            try {
                builderClass.getMethod("setRequestPromotedOngoing", Boolean::class.javaPrimitiveType)
                    .invoke(builder, true)
            } catch (_: Throwable) {
                // API opzionale
            }
            try {
                builderClass.getMethod("setShortCriticalText", CharSequence::class.java)
                    .invoke(builder, shortCritical)
            } catch (_: Throwable) {
                // API opzionale
            }

            val style = progressStyleClass.getDeclaredConstructor().newInstance()
            val segmentCtor = segmentClass.getConstructor(Int::class.javaPrimitiveType)
            val segment = segmentCtor.newInstance(100)
            progressStyleClass.getMethod("addProgressSegment", segmentClass)
                .invoke(style, segment)

            val clamped = percent.coerceIn(0, 100)
            if (clamped in 1..99) {
                val pointCtor = pointClass.getConstructor(Int::class.javaPrimitiveType)
                val point = pointCtor.newInstance(clamped)
                progressStyleClass.getMethod("addProgressPoint", pointClass)
                    .invoke(style, point)
            }
            try {
                progressStyleClass.getMethod("setProgress", Int::class.javaPrimitiveType)
                    .invoke(style, clamped)
            } catch (_: Throwable) {
                // setProgress può mancare su alcune bozze API
            }

            builderClass.getMethod("setStyle", Notification.Style::class.java)
                .invoke(builder, style as Notification.Style)

            if (stopIntent != null) {
                val actionClass = Class.forName("android.app.Notification\$Action\$Builder")
                val actionBuilder = actionClass
                    .getConstructor(Int::class.javaPrimitiveType, CharSequence::class.java, PendingIntent::class.java)
                    .newInstance(0, "Termina viaggio", stopIntent)
                val action = actionClass.getMethod("build").invoke(actionBuilder)
                builderClass.getMethod("addAction", Class.forName("android.app.Notification\$Action"))
                    .invoke(builder, action)
            }

            builderClass.getMethod("build").invoke(builder) as Notification
        } catch (_: Throwable) {
            null
        }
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
}
