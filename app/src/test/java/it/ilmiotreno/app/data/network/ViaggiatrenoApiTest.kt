package it.ilmiotreno.app.data.network

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class ViaggiatrenoApiTest {

    private lateinit var directServer: MockWebServer
    private lateinit var fallbackServer: MockWebServer
    private lateinit var api: ViaggiatrenoApi

    @Before
    fun setUp() {
        directServer = MockWebServer()
        fallbackServer = MockWebServer()
        directServer.start()
        fallbackServer.start()
        val client = OkHttpClient.Builder()
            .callTimeout(5, TimeUnit.SECONDS)
            .build()
        api = ViaggiatrenoApi(
            client = client,
            directBase = directServer.url("viaggiatreno").toString().trimEnd('/'),
            fallbackBase = fallbackServer.url("api/treno").toString().trimEnd('/'),
            nowMs = { System.currentTimeMillis() },
        )
    }

    @After
    fun tearDown() {
        directServer.shutdown()
        fallbackServer.shutdown()
    }

    @Test
    fun cercaTreno_parsesPlainTextLinesFromDirect() = runTest {
        directServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    "3665 - CONEGLIANO - 09/12/26|3665-S02706-1796770800000\n" +
                        "3665 - MILANO - 09/12/26|3665-S01700-1796770900000\n",
                ),
        )

        val corse = api.cercaTreno("3665")

        assertEquals(2, corse.size)
        assertEquals("3665", corse[0].numero)
        assertEquals("S02706", corse[0].codOrigine)
        assertEquals("1796770800000", corse[0].timestamp)
        assertTrue(corse[0].label.contains("CONEGLIANO"))
        assertEquals(1, directServer.requestCount)
        assertEquals(0, fallbackServer.requestCount)
    }

    @Test
    fun cercaTreno_fallsBackToVercelJsonWhenDirectFails() = runTest {
        directServer.enqueue(
            MockResponse()
                .setResponseCode(403)
                .setBody("Access Denied"),
        )
        fallbackServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "corse": [
                        {
                          "label": "3665 - CONEGLIANO",
                          "numero": "3665",
                          "codOrigine": "S02706",
                          "timestamp": "1796770800000"
                        }
                      ]
                    }
                    """.trimIndent(),
                ),
        )

        val corse = api.cercaTreno("3665")

        assertEquals(1, corse.size)
        assertEquals("S02706", corse[0].codOrigine)
        assertEquals(1, directServer.requestCount)
        assertEquals(1, fallbackServer.requestCount)
        val fallbackReq = fallbackServer.takeRequest()
        assertTrue(fallbackReq.path!!.contains("action=cerca"))
        assertTrue(fallbackReq.path!!.contains("numero=3665"))
    }

    @Test
    fun cercaTreno_fallsBackWhenDirectReturnsAccessDeniedBody() = runTest {
        directServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("<HTML><BODY>Access Denied</BODY></HTML>"),
        )
        fallbackServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """{"corse":[{"label":"1","numero":"1","codOrigine":"S00001","timestamp":"1234567890123"}]}""",
                ),
        )

        val corse = api.cercaTreno("1")
        assertEquals("S00001", corse.single().codOrigine)
    }

    @Test
    fun cercaTreno_throwsItalianErrorWhenBothFail() = runTest {
        directServer.enqueue(MockResponse().setResponseCode(500).setBody("err"))
        fallbackServer.enqueue(
            MockResponse()
                .setResponseCode(502)
                .setBody("""{"error":"Il servizio orari Viaggiatreno non risponde. Riprova tra poco."}"""),
        )

        try {
            api.cercaTreno("3665")
            fail("expected ApiException")
        } catch (e: ApiException) {
            assertTrue(e.message!!.contains("Viaggiatreno") || e.message!!.contains("orari"))
        }
    }

    @Test
    fun andamento_usesFallbackTrenoWrapper() = runTest {
        directServer.enqueue(MockResponse().setResponseCode(502).setBody("down"))
        fallbackServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "treno": {
                        "numeroTreno": 3665,
                        "origine": "CONEGLIANO",
                        "destinazione": "VENEZIA S. LUCIA",
                        "ritardo": 5,
                        "fermate": [
                          { "stazione": "CONEGLIANO", "id": "S02706" },
                          { "stazione": "VENEZIA MESTRE", "id": "S02593" }
                        ]
                      }
                    }
                    """.trimIndent(),
                ),
        )

        val treno = api.andamento("3665", "S02706", "1796770800000")
        assertEquals(3665, treno.numeroTreno)
        assertEquals(2, treno.fermate.size)
        assertEquals(5, treno.ritardo)
    }
}
