package it.ilmiotreno.app.data.repository

import it.ilmiotreno.app.domain.model.GpsPosizione

/**
 * GPS solo foreground. Implementazione (FusedLocation / LocationManager) via Koin.
 */
interface LocationRepository {
    suspend fun currentPosition(): GpsPosizione?
}

class StubLocationRepository : LocationRepository {
    override suspend fun currentPosition(): GpsPosizione? = null
}
