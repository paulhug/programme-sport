package com.programmesport.adaptive

import com.programmesport.AnthropicProtocol
import com.programmesport.MistralProtocol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.io.ByteArrayOutputStream
import java.io.InputStream

/**
 * D10 (Claude) : vérifier une clé d'IA en ligne SANS coût. Interroge la liste des modèles du fournisseur
 * (GET, aucun jeton facturé), puis dit précisément : clé acceptée et modèles disponibles, clé refusée,
 * modèle configuré inconnu, réseau ou autre statut. La clé ne quitte jamais cette fonction ; rien n'est journalisé.
 */
internal object CloudKeyCheck {
    enum class Verdict { OK, KEY_REFUSED, MODEL_UNKNOWN, NETWORK, OTHER }
    data class Result(val verdict: Verdict, val messageFr: String, val missingModels: List<String> = emptyList())

    const val MISTRAL_MODELS = "https://api.mistral.ai/v1/models"
    const val ANTHROPIC_MODELS = "https://api.anthropic.com/v1/models?limit=1000"
    internal const val MAX_MODEL_RESPONSE_BYTES = 1024 * 1024

    suspend fun mistral(key: String, model: String, connect: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection }) =
        check("Mistral", MISTRAL_MODELS, mapOf("Authorization" to "Bearer $key"), listOf(model), connect)

    suspend fun claude(key: String, connect: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection }) =
        check("Claude", ANTHROPIC_MODELS, mapOf("x-api-key" to key, "anthropic-version" to "2023-06-01"),
            listOf(AnthropicProtocol.SONNET, AnthropicProtocol.HAIKU), connect)

    internal suspend fun check(name: String, url: String, headers: Map<String, String>, wanted: List<String>,
                               connect: (URL) -> HttpURLConnection): Result = withContext(Dispatchers.IO) {
        val (status, body) = try {
            val c = connect(URL(url)).apply {
                requestMethod = "GET"; connectTimeout = 10_000; readTimeout = 15_000
                // Credentials belong only to the configured provider endpoint.
                // A redirect is a status to report, never a second authenticated request.
                instanceFollowRedirects = false
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            try {
                val s = c.responseCode
                val bytes = if (s == 200) c.inputStream.use(::readModelList) else byteArrayOf()
                if (bytes.size > MAX_MODEL_RESPONSE_BYTES) return@withContext Result(
                    Verdict.OTHER, "$name a répondu, mais la liste des modèles est trop volumineuse. Aucun coût.")
                s to bytes.toString(Charsets.UTF_8)
            } finally { c.disconnect() }
        } catch (e: kotlin.coroutines.cancellation.CancellationException) { throw e }
        catch (_: Exception) {
            return@withContext Result(Verdict.NETWORK, "$name injoignable : vérifie le réseau. Aucun coût.")
        }
        when (status) {
            200 -> {
                val ids = runCatching {
                    Json.parseToJsonElement(body).jsonObject["data"]!!.jsonArray
                        .mapNotNull { it.jsonObject["id"]?.jsonPrimitive?.contentOrNull }.toSet()
                }.getOrElse { return@withContext Result(Verdict.OTHER, "$name a répondu, mais la liste des modèles est illisible. Aucun coût.") }
                val missing = wanted.filter { it !in ids }
                if (missing.isEmpty()) Result(Verdict.OK, "Clé $name acceptée. Modèles disponibles : ${wanted.joinToString()}. Aucun coût.")
                else Result(Verdict.MODEL_UNKNOWN, "Clé $name acceptée, mais ce modèle n'est pas disponible sur ton compte : ${missing.joinToString()}. " +
                    "Les autres modèles peuvent rester disponibles.", missing)
            }
            401 -> Result(Verdict.KEY_REFUSED, "Clé $name refusée (401) : elle est fausse, expirée ou révoquée. Remplace-la.")
            403 -> Result(Verdict.KEY_REFUSED, "Clé $name sans autorisation (403) : vérifie les droits ou la facturation du compte.")
            429 -> Result(Verdict.OTHER, "$name limite les requêtes (429) : réessaie dans un moment. La clé semble valide.")
            else -> Result(Verdict.OTHER, "$name a répondu $status. Aucun coût.")
        }
    }

    // InputStream.readNBytes(int) is unavailable on older supported Android versions.
    private fun readModelList(input: InputStream): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (output.size() <= MAX_MODEL_RESPONSE_BYTES) {
            val count = input.read(buffer, 0, minOf(buffer.size, MAX_MODEL_RESPONSE_BYTES + 1 - output.size()))
            if (count < 0) break
            if (count == 0) throw java.io.IOException("Model list read made no progress")
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }
}
