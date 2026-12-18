package it.ilmiotreno.app.data.repository

import it.ilmiotreno.app.data.network.ViaggiatrenoApi
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class TrainRepositoryTest {

    private lateinit var directServer: MockWebServer
    private lateinit var fallbackServer: MockWebServer
    private lateinit var repository: DefaultTrainRepository

    @Before
    fun setUp() {
        directServer = MockWebServer()
        fallbackServer = MockWebServer()
        directServer.start()
        fallbackServer.start()
        val api = ViaggiatrenoApi(
            client = OkHttpClient.Builder().callTimeout(5, TimeUnit.SECONDS).build(),
            directBase = directServer.url("viaggiatreno").toString().trimEnd('/'),
            fallbackBase = fallbackServer.url("api/treno").toString().trimEnd('/'),
        )
        repository = DefaultTrainRepository(api)
    }

    @After
    fun tearDown() {
        directServer.shutdown()
        fallbackServer.shutdown()
    }

    @Test
    fun cercaCorse_updatesStateWithResults() = runTest {
        directServer.enqueue(
            MockResponse()
                .setBody("3665 - X|3665-S02706-1796770800000\n"),
        )

        val corse = repository.cercaCorse("3665")

        assertEquals(1, corse.size)
        val state = repository.state.value
        assertFalse(state.loading)
        assertNull(state.error)
        assertEquals("S02706", state.searchResults[0].codOrigine)
    }

    @Test
    fun andamento_loadsIntoState() = runTest {
        directServer.enqueue(
            MockResponse().setBody(
                """
                {
                  "numeroTreno": 3665,
                  "ritardo": 0,
                  "fermate": [
                    { "stazione": "A", "id": "S00001" },
                    { "stazione": "B", "id": "S00002" }
                  ]
                }
                """.trimIndent(),
            ),
        )

        val data = repository.andamento("3665", "S02706", "1796770800000")

        assertEquals(3665, data.numeroTreno)
        assertNotNull(repository.state.value.andamento)
        assertFalse(repository.state.value.loading)
    }

    @Test
    fun cercaCorse_setsErrorStateOnFailure() = runTest {
        directServer.enqueue(MockResponse().setResponseCode(500).setBody("x"))
        fallbackServer.enqueue(
            MockResponse()
                .setResponseCode(502)
                .setBody("""{"error":"Servizio orari non disponibile."}"""),
        )

        try {
            repository.cercaCorse("3665")
        } catch (_: Exception) {
            // expected — also mirrored in state
        }

        val state = repository.state.value
        assertNotNull(state.error)
        assertTrue(state.searchResults.isEmpty())
        assertFalse(state.loading)
    }
}
