package com.programmesport.adaptive

import com.programmesport.AnthropicProtocol
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** D10 : vérification gratuite d'une clé, verdict précis, aucune requête facturée. */
class CloudKeyCheckTest {
    private class Fake(private val status: Int, private val body: String, url: URL) : HttpURLConnection(url) {
        val headers = mutableMapOf<String, String>()
        var disconnected = false
        var streamClosed = false
        var stream: ByteArrayInputStream? = null
        override fun setRequestProperty(key: String, value: String) { headers[key] = value }
        override fun getResponseCode() = status
        override fun getInputStream() = object : ByteArrayInputStream(body.toByteArray()) {
            override fun close() { streamClosed = true; super.close() }
        }.also { stream = it }
        override fun getOutputStream() = throw AssertionError("aucun corps envoyé : GET seulement")
        override fun connect() {}; override fun disconnect() { disconnected = true }; override fun usingProxy() = false
    }
    private fun list(vararg ids: String) = """{"data":[${ids.joinToString { "{\"id\":\"$it\"}" }}]}"""

    @Test fun mistralOkWhenTheConfiguredModelExists() = runBlocking {
        var fake: Fake? = null
        val r = CloudKeyCheck.mistral("k-0123456789", "mistral-large-4") { u -> Fake(200, list("mistral-small-latest", "mistral-large-4"), u).also { fake = it } }
        assertEquals(CloudKeyCheck.Verdict.OK, r.verdict)
        assertEquals("GET", fake!!.requestMethod)
        assertEquals("Bearer k-0123456789", fake!!.headers["Authorization"])
        assertTrue(fake!!.url.toString().endsWith("/v1/models"))
        assertFalse("la clé n'apparaît jamais dans le message", r.messageFr.contains("k-0123456789"))
    }

    @Test fun anUnknownModelIsNamed() = runBlocking {
        val r = CloudKeyCheck.mistral("k-0123456789", "mistral-large-4") { u -> Fake(200, list("mistral-large-latest"), u) }
        assertEquals(CloudKeyCheck.Verdict.MODEL_UNKNOWN, r.verdict)
        assertEquals(listOf("mistral-large-4"), r.missingModels)
    }

    @Test fun claudeChecksBothModelsWithItsHeaders() = runBlocking {
        var fake: Fake? = null
        val r = CloudKeyCheck.claude("sk-test") { u -> Fake(200, list(AnthropicProtocol.SONNET), u).also { fake = it } }
        assertEquals(CloudKeyCheck.Verdict.MODEL_UNKNOWN, r.verdict)
        assertEquals(listOf(AnthropicProtocol.HAIKU), r.missingModels)
        assertTrue(r.messageFr.contains(AnthropicProtocol.HAIKU))
        assertFalse("Un seul modèle absent ne doit pas annoncer une panne de toute l’IA en ligne", r.messageFr.contains("L'IA en ligne échouera"))
        assertEquals("sk-test", fake!!.headers["x-api-key"]); assertEquals("2023-06-01", fake!!.headers["anthropic-version"])
    }

    @Test fun refusedKeyNetworkAndOtherStatusesAreDistinct() = runBlocking {
        assertEquals(CloudKeyCheck.Verdict.KEY_REFUSED, CloudKeyCheck.claude("x") { u -> Fake(401, "", u) }.verdict)
        assertEquals(CloudKeyCheck.Verdict.KEY_REFUSED, CloudKeyCheck.claude("x") { u -> Fake(403, "", u) }.verdict)
        assertEquals(CloudKeyCheck.Verdict.OTHER, CloudKeyCheck.claude("x") { u -> Fake(500, "", u) }.verdict)
        assertEquals(CloudKeyCheck.Verdict.NETWORK, CloudKeyCheck.claude("x") { throw IOException("no route") }.verdict)
        assertEquals(CloudKeyCheck.Verdict.OTHER, CloudKeyCheck.claude("x") { u -> Fake(200, "pas du json", u) }.verdict)
    }

    @Test fun redirectsAreReportedWithoutFollowingOrReadingTheirBody() = runBlocking {
        for (status in listOf(301, 302, 303, 307, 308)) {
            var fake: Fake? = null
            var connections = 0
            val result = CloudKeyCheck.claude("synthetic-private-key") { url ->
                connections++
                Fake(status, "synthetic-private-key", url).also { fake = it }
            }
            assertEquals(CloudKeyCheck.Verdict.OTHER, result.verdict)
            assertEquals(1, connections)
            assertFalse(fake!!.instanceFollowRedirects)
            assertNull(fake!!.stream)
            assertTrue(fake!!.disconnected)
            assertFalse(result.messageFr.contains("synthetic-private-key"))
        }
    }

    @Test fun aHugeModelListStopsReadingAtTheBoundAndClosesTheConnection() = runBlocking {
        val body = " ".repeat(CloudKeyCheck.MAX_MODEL_RESPONSE_BYTES + 4096)
        var fake: Fake? = null
        val result = CloudKeyCheck.mistral("synthetic-private-key", "mistral-large-4") { url ->
            Fake(200, body, url).also { fake = it }
        }
        assertEquals(CloudKeyCheck.Verdict.OTHER, result.verdict)
        assertTrue(result.messageFr.contains("trop volumineuse"))
        assertEquals(4095, fake!!.stream!!.available())
        assertTrue(fake!!.streamClosed)
        assertTrue(fake!!.disconnected)
        assertTrue(result.missingModels.isEmpty())
    }

    @Test fun anAcceptedModelListClosesTheResponseStream() = runBlocking {
        var fake: Fake? = null
        val result = CloudKeyCheck.claude("synthetic-private-key") { url ->
            Fake(200, list(AnthropicProtocol.SONNET, AnthropicProtocol.HAIKU), url).also { fake = it }
        }
        assertEquals(CloudKeyCheck.Verdict.OK, result.verdict)
        assertTrue(fake!!.streamClosed)
        assertTrue(fake!!.disconnected)
    }
}
