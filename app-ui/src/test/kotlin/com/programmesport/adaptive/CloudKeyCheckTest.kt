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
        override fun setRequestProperty(key: String, value: String) { headers[key] = value }
        override fun getResponseCode() = status
        override fun getInputStream() = ByteArrayInputStream(body.toByteArray())
        override fun getOutputStream() = throw AssertionError("aucun corps envoyé : GET seulement")
        override fun connect() {}; override fun disconnect() {}; override fun usingProxy() = false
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
}
