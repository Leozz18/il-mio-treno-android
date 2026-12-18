package it.ilmiotreno.app.data.network

import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Test

class ViaggiatrenoApiSchemeTest {

    private fun api(): ViaggiatrenoApi = ViaggiatrenoApi(
        client = OkHttpClient(),
        directBase = "http://www.viaggiatreno.it/infomobilita/resteasy/viaggiatreno",
    )

    @Test
    fun `default prefers https then http`() {
        val bases = api().directBasesToTry(
            "http://www.viaggiatreno.it/infomobilita/resteasy/viaggiatreno",
            preferredScheme = null,
        )
        assertEquals("https", api().schemeOf(bases[0]))
        assertEquals("http", api().schemeOf(bases[1]))
    }

    @Test
    fun `remembers http as preferred first`() {
        val a = api()
        val bases = a.directBasesToTry(
            "http://www.viaggiatreno.it/infomobilita/resteasy/viaggiatreno",
            preferredScheme = "http",
        )
        assertEquals("http", a.schemeOf(bases[0]))
        assertEquals("https", a.schemeOf(bases[1]))
    }

    @Test
    fun `remembers https as preferred first`() {
        val a = api()
        val bases = a.directBasesToTry(
            "https://www.viaggiatreno.it/infomobilita/resteasy/viaggiatreno",
            preferredScheme = "https",
        )
        assertEquals("https", a.schemeOf(bases[0]))
        assertEquals("http", a.schemeOf(bases[1]))
    }
}
