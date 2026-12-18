package it.ilmiotreno.app.ui.util

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object TimeFormat {
    private val ZONE_ROME: ZoneId = ZoneId.of("Europe/Rome")
    private val HH_MM: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", Locale.ITALIAN)

    fun hhmm(epochMs: Long?): String? {
        if (epochMs == null || epochMs <= 0L) return null
        return Instant.ofEpochMilli(epochMs).atZone(ZONE_ROME).format(HH_MM)
    }
}
