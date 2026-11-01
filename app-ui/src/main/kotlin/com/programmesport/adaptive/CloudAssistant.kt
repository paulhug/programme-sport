package com.programmesport.adaptive

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.core.util.AtomicFile
import com.programmesport.AnthropicProtocol
import com.programmesport.AssistantFallbackReason
import com.programmesport.CloudRouting
import com.programmesport.ChatConversation
import com.programmesport.ChatReply
import com.programmesport.ChatStats
import com.programmesport.CloudBudgetLedger
import com.programmesport.LocalChatBackend
import com.programmesport.LocalInferenceUnavailable
import com.programmesport.MistralProtocol
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import com.programmesport.RouteController

/**
 * D-25 / D-26 — l'Assistant en ligne (Mistral Large 4), avec la clé personnelle du propriétaire.
 *
 * Sécurité (DIRECTION-IA §3, IA-ASSISTANT-ETAT-ET-PLAN §3) :
 *  · la clé est chiffrée par une clé de l'Android Keystore, dans `noBackupFilesDir` : jamais sauvegardée, jamais exportée ;
 *  · appel direct au fournisseur en HTTPS, aucun serveur intermédiaire ;
 *  · chaque requête réserve son coût maximal dans [CloudBudgetLedger] AVANT l'envoi ; plafond atteint → repli local ;
 *  · la conversation envoyée est celle que le pipeline a déjà filtrée (AssistantModelPrivacy : Santé seulement avec l'accès Santé).
 */
internal class EncryptedCloudKeyStore(context: Context, provider: String = "mistral") {
    // Mistral garde le nom historique ; chaque autre fournisseur a son fichier et sa donnée associée.
    private val file = AtomicFile(File(context.noBackupFilesDir, if (provider == "mistral") "assistant-cloud-key-v1" else "assistant-cloud-key-$provider-v1"))
    private val aad = "Programme Sport cloud assistant key v1 $provider".toByteArray()

    fun present(): Boolean = file.baseFile.exists()

    fun read(): String? = synchronized(lock) {
        if (!file.baseFile.exists()) return null
        runCatching {
            val bytes = file.openRead().use { it.readNBytes(4096) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
            cipher.updateAAD(aad)
            val plain = cipher.doFinal(bytes.copyOfRange(12, bytes.size))
            try { plain.toString(Charsets.UTF_8) } finally { plain.fill(0) }
        }.getOrNull()
    }

    fun save(apiKey: String) = synchronized(lock) {
        val clean = apiKey.trim()
        require(clean.length in 16..512 && clean.none { it.isWhitespace() }) { "Clé invalide." }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key()); cipher.updateAAD(aad)
        val plain = clean.toByteArray()
        val encrypted = try { cipher.iv + cipher.doFinal(plain) } finally { plain.fill(0) }
        val out = file.startWrite()
        try { out.write(encrypted); file.finishWrite(out) } catch (e: Exception) { file.failWrite(out); throw e }
    }

    fun clear() = synchronized(lock) { file.delete() }

    private companion object {
        val lock = Any()
        @Synchronized fun key(): SecretKey {
            val alias = "programme-sport-cloud-key-v1"
            val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            (store.getKey(alias, null) as? SecretKey)?.let { return it }
            return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
                init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256).build())
                generateKey()
            }
        }
    }
}

/** L'interrupteur « Assistant en ligne » : un seul choix, réversible, appareil seulement. */
internal class CloudAssistantPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("assistant-cloud", Context.MODE_PRIVATE)
    var enabled: Boolean
        get() = prefs.getBoolean("enabled", false)
        set(value) { prefs.edit().putBoolean("enabled", value).apply() }
    val model: String get() = prefs.getString("model", MistralProtocol.DEFAULT_MODEL) ?: MistralProtocol.DEFAULT_MODEL
    /** Consentement séparé : sans lui, l'accès Santé de l'Assistant est coupé quand il répond en ligne. */
    var healthConsent: Boolean
        get() = prefs.getBoolean("health", false)
        set(value) { prefs.edit().putBoolean("health", value).apply() }
    /** Arrêt d'un seul fournisseur, sans retirer sa clé : l'autre et le téléphone prennent le relais. */
    fun paused(provider: String): Boolean = prefs.getBoolean("paused-$provider", false)
    fun setPaused(provider: String, value: Boolean) { prefs.edit().putBoolean("paused-$provider", value).apply() }
}

/**
 * Un tour en ligne, avec ses appels d'outils (D-25, IA-2). Chaque relance réserve puis règle son propre coût ;
 * au plus [com.programmesport.AssistantToolbox.MAX_ROUNDS] relances. Le texte visible part au fil de l'écriture.
 */
/** A possible charge must neither be released nor silently replayed at another provider. */
private class CloudReplayBlocked(cause: Throwable) : IOException("Traitement fournisseur possible ; aucun nouvel envoi automatique.", cause)
private class CloudAttempt {
    var transmissionPossible = false
    var status: Int? = null
    val free: Boolean get() = !transmissionPossible || status == 401 || status == 403
}
private fun unavailable(message: String, cause: Throwable, replayBlocked: Boolean): LocalInferenceUnavailable =
    LocalInferenceUnavailable(AssistantFallbackReason.ENGINE_START_FAILED, message,
        if (replayBlocked) CloudReplayBlocked(cause) else cause)

private suspend fun streamPost(connect: (URL) -> HttpURLConnection, endpoint: String, headers: Map<String, String>, body: String,
                               attempt: CloudAttempt, onConnection: (HttpURLConnection?) -> Unit, onLine: (String) -> Unit): Int {
    val connection = connect(URL(endpoint)).apply {
        requestMethod = "POST"; doOutput = true; connectTimeout = 15_000; readTimeout = 60_000
        setRequestProperty("Content-Type", "application/json")
        headers.forEach { (k, v) -> setRequestProperty(k, v) }
    }
    onConnection(connection)
    try {
        currentCoroutineContext().ensureActive()
        connection.outputStream.use {
            // Set BEFORE write: even a partial write can reach the provider.
            attempt.transmissionPossible = true
            it.write(body.toByteArray(Charsets.UTF_8))
        }
        currentCoroutineContext().ensureActive()
        val status = connection.responseCode.also { attempt.status = it }
        if (status != 200) return status
        connection.inputStream.bufferedReader().useLines { lines ->
            for (line in lines) { currentCoroutineContext().ensureActive(); onLine(line) }
        }
        return status
    } finally { connection.disconnect(); onConnection(null) }
}

/** Le transport Mistral : réponse progressive, outils de l'application, coût réservé puis réglé, aucune clé dans les journaux. */
internal class MistralChatBackend(
    private val apiKey: () -> String?,
    private val ledger: CloudBudgetLedger,
    override val modelId: String = MistralProtocol.DEFAULT_MODEL,
    private val outputTokens: Int = 700,
    private val connect: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
) : LocalChatBackend {
    @Volatile private var current: HttpURLConnection? = null
    @Volatile private var stopped = false
    override val supportsTools: Boolean get() = true
    fun cancel() { stopped = true; current?.disconnect() }

    override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()
        stopped = false
        val key = apiKey() ?: throw LocalInferenceUnavailable(AssistantFallbackReason.MODEL_NOT_INSTALLED, "Aucune clé Mistral enregistrée.")
        val tools = conversation.toolbox
        val started = System.currentTimeMillis()
        var first = 0L; var input = 0; var output = 0; var finish: String? = null
        val visible = StringBuilder()
        var extra = kotlinx.serialization.json.JsonArray(emptyList())
        for (round in 0..com.programmesport.AssistantToolbox.MAX_ROUNDS) {
            currentCoroutineContext().ensureActive()
            if (stopped) throw CancellationException("Arrêt explicite de l’Assistant en ligne.")
            val offer = if (round < com.programmesport.AssistantToolbox.MAX_ROUNDS) tools?.specs.orEmpty() else emptyList()
            val body = MistralProtocol.requestBody(modelId, conversation, message, outputTokens, tools = offer, extraMessages = extra)
            val maximum = MistralProtocol.maximumCostMicros(modelId, body.length, outputTokens)
            currentCoroutineContext().ensureActive()
            val reservation = runCatching { ledger.reserve(maximum) }.getOrElse {
                throw unavailable("Plafond mensuel de Mistral atteint.", it, round > 0)
            }
            val acc = MistralProtocol.Accumulator()
            val attempt = CloudAttempt()
            val status = try {
                streamPost(connect, MistralProtocol.ENDPOINT, mapOf("Accept" to "text/event-stream", "Authorization" to "Bearer $key"), body, attempt, { current = it }) { line ->
                    val t = acc.feed(line)
                    if (t.isNotEmpty()) { if (first == 0L) first = System.currentTimeMillis() - started; visible.append(t); onChunk(t) }
                }
            } catch (e: CancellationException) {
                if (attempt.free) ledger.settle(reservation, 0)
                throw e
            } catch (e: Exception) {
                if (attempt.free) ledger.settle(reservation, 0)
                throw unavailable("Assistant en ligne injoignable ; coût éventuellement réservé.", e, !attempt.free || round > 0)
            }
            if (status != 200) {
                if (attempt.free) ledger.settle(reservation, 0)
                throw unavailable(if (attempt.free) "Clé Mistral refusée." else "Mistral a répondu $status ; coût incertain.",
                    IOException("HTTP $status"), !attempt.free || round > 0)
            }
            if (!acc.done) throw unavailable("Flux Mistral interrompu ; coût incertain.", IOException("Incomplete SSE"), true)
            val cost = if (acc.inputTokens != null && acc.outputTokens != null) MistralProtocol.costMicros(modelId, acc.inputTokens!!, acc.outputTokens!!).coerceAtMost(maximum) else maximum
            ledger.settle(reservation, cost)
            input += acc.inputTokens ?: 0; output += acc.outputTokens ?: 0; finish = acc.finishReason
            if (stopped) throw CancellationException("Arrêt explicite de l’Assistant en ligne.")
            val calls = acc.toolCalls
            if (calls.isEmpty() || tools == null) break
            val results = calls.map { (id, name, args) -> MistralProtocol.Accumulator.toolResult(id, name, tools.execute(name, args)) }
            extra = kotlinx.serialization.json.JsonArray(extra + acc.assistantMessage() + results)
        }
        ChatReply(visible.toString(), ChatStats(backend = "cloud:mistral", firstTokenMs = first, totalMs = System.currentTimeMillis() - started,
            prefillTokens = input, decodeTokens = output, hitOutputLimit = finish == "length"), modelId = modelId)
    }
}

/** D-27 — le transport Anthropic (Claude Sonnet 5.5 / Haiku 5.5), même contrat que Mistral, outils et recherche web compris. */
internal class AnthropicChatBackend(
    private val apiKey: () -> String?,
    private val ledger: CloudBudgetLedger,
    override val modelId: String,
    private val outputTokens: Int = 700,
    private val connect: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
) : LocalChatBackend {
    @Volatile private var current: HttpURLConnection? = null
    @Volatile private var stopped = false
    override val supportsTools: Boolean get() = true
    fun cancel() { stopped = true; current?.disconnect() }

    override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()
        stopped = false
        val key = apiKey() ?: throw LocalInferenceUnavailable(AssistantFallbackReason.MODEL_NOT_INSTALLED, "Aucune clé Claude enregistrée.")
        val tools = conversation.toolbox
        val started = System.currentTimeMillis()
        var first = 0L; var input = 0; var output = 0; var stop: String? = null
        val visible = StringBuilder()
        var extra = kotlinx.serialization.json.JsonArray(emptyList())
        val headers = mapOf("x-api-key" to key, "anthropic-version" to "2023-06-01")
        for (round in 0..com.programmesport.AssistantToolbox.MAX_ROUNDS) {
            currentCoroutineContext().ensureActive()
            if (stopped) throw CancellationException("Arrêt explicite de l’Assistant en ligne.")
            val offer = if (round < com.programmesport.AssistantToolbox.MAX_ROUNDS) tools?.specs.orEmpty() else emptyList()
            val body = AnthropicProtocol.requestBody(modelId, conversation, message, outputTokens, tools = offer, extraMessages = extra)
            val maximum = AnthropicProtocol.maximumCostMicros(modelId, body.length, outputTokens, conversation.webSearch)
            currentCoroutineContext().ensureActive()
            val reservation = runCatching { ledger.reserve(maximum) }.getOrElse {
                throw unavailable("Plafond mensuel de Claude atteint.", it, round > 0)
            }
            val acc = AnthropicProtocol.Accumulator()
            val attempt = CloudAttempt()
            val status = try {
                streamPost(connect, AnthropicProtocol.ENDPOINT, headers, body, attempt, { current = it }) { line ->
                    val t = acc.feed(line)
                    if (t.isNotEmpty()) { if (first == 0L) first = System.currentTimeMillis() - started; visible.append(t); onChunk(t) }
                }
            } catch (e: CancellationException) {
                if (attempt.free) ledger.settle(reservation, 0)
                throw e
            } catch (e: Exception) {
                if (attempt.free) ledger.settle(reservation, 0)
                throw unavailable("Claude injoignable ; coût éventuellement réservé.", e, !attempt.free || round > 0)
            }
            if (status != 200) {
                if (attempt.free) ledger.settle(reservation, 0)
                throw unavailable(if (attempt.free) "Clé Claude refusée." else "Claude a répondu $status ; coût incertain.",
                    IOException("HTTP $status"), !attempt.free || round > 0)
            }
            acc.error?.let { throw unavailable("Claude : $it ; coût incertain.", IOException("SSE error"), true) }
            if (!acc.done) throw unavailable("Flux Claude interrompu ; coût incertain.", IOException("Incomplete SSE"), true)
            val cost = acc.outputTokens?.let { (AnthropicProtocol.costMicros(modelId, acc.inputTokens, it, acc.cacheRead, acc.cacheWrite) +
                acc.searches * AnthropicProtocol.SEARCH_MICROS).coerceAtMost(maximum) } ?: maximum
            ledger.settle(reservation, cost)
            input += acc.inputTokens + acc.cacheRead + acc.cacheWrite; output += acc.outputTokens ?: 0; stop = acc.stopReason
            if (stopped) throw CancellationException("Arrêt explicite de l’Assistant en ligne.")
            val uses = acc.toolUses
            if (acc.stopReason != "tool_use" || uses.isEmpty() || tools == null) break
            val results = uses.map { (id, name, args) -> id to tools.execute(name, args) }
            extra = kotlinx.serialization.json.JsonArray(extra + acc.assistantMessage() + AnthropicProtocol.Accumulator.toolResults(results))
        }
        ChatReply(visible.toString(), ChatStats(backend = "cloud:anthropic", firstTokenMs = first, totalMs = System.currentTimeMillis() - started,
            prefillTokens = input, decodeTokens = output, hitOutputLimit = stop == "max_tokens"), modelId = modelId)
    }
}

/**
 * D-27 — l'aiguillage à deux fournisseurs : [CloudRouting] choisit l'ordre selon le tour (exigeant ou courant) et
 * les plafonds ; chaque échec passe au suivant, puis au modèle local. Rien n'est envoyé à un fournisseur sans clé.
 */
internal class DualCloudBackend(
    private val mistral: LocalChatBackend?,
    private val mistralBudget: () -> CloudRouting.Budget,
    private val claude: (String) -> LocalChatBackend?,
    private val claudeBudget: () -> CloudRouting.Budget,
    private val local: LocalChatBackend?,
) : LocalChatBackend {
    @Volatile private var lastModel: String = mistral?.modelId ?: local?.modelId ?: "aucun"
    override val modelId: String get() = lastModel
    override val supportsTools: Boolean get() = true

    override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
        val mb = if (mistral == null) CloudRouting.Budget(false, 1.0) else mistralBudget()
        val cb = claudeBudget()
        for (choice in CloudRouting.order(conversation.demanding, mb, cb)) {
            val backend = (if (choice.provider == CloudRouting.Provider.MISTRAL) mistral else claude(choice.model)) ?: continue
            var emitted = false
            try {
                return backend.chat(conversation, message) { emitted = true; onChunk(it) }.also { lastModel = backend.modelId }
            } catch (e: LocalInferenceUnavailable) {
                if (emitted || e.cause is CloudReplayBlocked) throw e
            }
        }
        val fallback = local ?: throw LocalInferenceUnavailable(AssistantFallbackReason.MODEL_NOT_INSTALLED, "Aucun modèle disponible.")
        // Le modèle du téléphone n'a ni outils ni recherche web.
        return fallback.chat(conversation.copy(toolbox = null, webSearch = false, offlineMessage = null), conversation.offlineMessage ?: message, onChunk).also { lastModel = fallback.modelId }
    }

    override fun forget() { local?.forget() }
}

/**
 * L'aiguillage D-25 : en ligne d'abord quand l'interrupteur est actif et la clé présente ; au moindre échec
 * (réseau, clé refusée, plafond atteint), le modèle local reprend le même tour. Hors ligne, le local seul.
 */
internal class RoutedChatBackend(private val cloud: MistralChatBackend?, private val local: LocalChatBackend?) : LocalChatBackend {
    @Volatile private var lastModel: String = cloud?.modelId ?: local?.modelId ?: "aucun"
    override val modelId: String get() = lastModel
    override val supportsTools: Boolean get() = cloud != null

    override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
        if (cloud != null) {
            var emitted = false
            try {
                return cloud.chat(conversation, message) { emitted = true; onChunk(it) }.also { lastModel = cloud.modelId }
            } catch (e: LocalInferenceUnavailable) {
                if (emitted || local == null || e.cause is CloudReplayBlocked) throw e
            }
        }
        val backend = local ?: throw LocalInferenceUnavailable(AssistantFallbackReason.MODEL_NOT_INSTALLED, "Aucun modèle disponible.")
        return backend.chat(conversation.copy(toolbox = null, webSearch = false, offlineMessage = null), conversation.offlineMessage ?: message, onChunk).also { lastModel = backend.modelId }
    }

    override fun forget() { local?.forget() }
}


/**
 * D-25 (IA-3) — l'arbitre en ligne : Mistral Small (crédits de l'abonnement) sinon Claude Haiku, réponse JSON courte,
 * délai borné. Échec, absence de clé ou plafond atteint : aucun verdict, l'aiguillage du moteur reste tel quel.
 */
internal class CloudArbiter(
    private val mistralKey: () -> String?, private val mistralLedger: CloudBudgetLedger,
    private val claudeKey: () -> String?, private val claudeLedger: CloudBudgetLedger,
    private val connect: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
    private val timeoutMs: Long = 6_000,
) {
    suspend fun verdict(text: String, previousAnswer: String?): com.programmesport.IntentVerdict? =
        kotlinx.coroutines.withTimeoutOrNull(timeoutMs) { withContext(Dispatchers.IO) {
            val user = com.programmesport.IntentArbiter.request(text, previousAnswer)
            try {
                mistralKey()?.let { ask(it, mistralLedger, mistral(user), true) }
                    ?: claudeKey()?.let { ask(it, claudeLedger, claude(user), false) }
            } catch (e: CancellationException) { throw e }
              catch (_: CloudReplayBlocked) { null }
              catch (_: Exception) { null }
        } }

    private fun mistral(user: String) = kotlinx.serialization.json.buildJsonObject {
        put("model", kotlinx.serialization.json.JsonPrimitive("mistral-small-latest"))
        put("messages", kotlinx.serialization.json.buildJsonArray {
            add(kotlinx.serialization.json.buildJsonObject { put("role", kotlinx.serialization.json.JsonPrimitive("system")); put("content", kotlinx.serialization.json.JsonPrimitive(com.programmesport.IntentArbiter.SYSTEM)) })
            add(kotlinx.serialization.json.buildJsonObject { put("role", kotlinx.serialization.json.JsonPrimitive("user")); put("content", kotlinx.serialization.json.JsonPrimitive(user)) })
        })
        put("max_tokens", kotlinx.serialization.json.JsonPrimitive(40)); put("temperature", kotlinx.serialization.json.JsonPrimitive(0)); put("top_p", kotlinx.serialization.json.JsonPrimitive(1))
        put("response_format", kotlinx.serialization.json.buildJsonObject { put("type", kotlinx.serialization.json.JsonPrimitive("json_object")) })
    }.toString()

    private fun claude(user: String) = kotlinx.serialization.json.buildJsonObject {
        put("model", kotlinx.serialization.json.JsonPrimitive(AnthropicProtocol.HAIKU))
        put("system", kotlinx.serialization.json.JsonPrimitive(com.programmesport.IntentArbiter.SYSTEM))
        put("messages", kotlinx.serialization.json.buildJsonArray {
            add(kotlinx.serialization.json.buildJsonObject { put("role", kotlinx.serialization.json.JsonPrimitive("user")); put("content", kotlinx.serialization.json.JsonPrimitive(user)) })
        })
        put("max_tokens", kotlinx.serialization.json.JsonPrimitive(60))
        put("thinking", kotlinx.serialization.json.buildJsonObject { put("type", kotlinx.serialization.json.JsonPrimitive("disabled")) })
    }.toString()

    private suspend fun ask(key: String, ledger: CloudBudgetLedger, body: String, isMistral: Boolean): com.programmesport.IntentVerdict? {
        val reservation = ledger.reserve(ARBITER_MAX_MICROS)
        val attempt = CloudAttempt()
        var settled = false
        var connection: HttpURLConnection? = null
        try {
            currentCoroutineContext().ensureActive()
            val c = connect(URL(if (isMistral) MistralProtocol.ENDPOINT else AnthropicProtocol.ENDPOINT)).apply {
                requestMethod = "POST"; doOutput = true; connectTimeout = 4_000; readTimeout = 5_000
                setRequestProperty("Content-Type", "application/json")
                if (isMistral) setRequestProperty("Authorization", "Bearer $key")
                else { setRequestProperty("x-api-key", key); setRequestProperty("anthropic-version", "2023-06-01") }
            }
            connection = c
            c.outputStream.use { attempt.transmissionPossible = true; it.write(body.toByteArray(Charsets.UTF_8)) }
            currentCoroutineContext().ensureActive()
            val status = c.responseCode.also { attempt.status = it }
            if (status != 200) {
                if (!attempt.free) throw IOException("HTTP $status")
                return null
            }
            val raw = c.inputStream.bufferedReader().readText()
            val o = kotlinx.serialization.json.Json.parseToJsonElement(raw) as kotlinx.serialization.json.JsonObject
            val text = if (isMistral) MistralProtocol.parseLine("data: $raw")?.text.orEmpty()
                else (o["content"] as? kotlinx.serialization.json.JsonArray)?.joinToString("") { b ->
                    ((b as? kotlinx.serialization.json.JsonObject)?.get("text") as? kotlinx.serialization.json.JsonPrimitive)?.content.orEmpty() }.orEmpty()
            currentCoroutineContext().ensureActive()
            ledger.settle(reservation, ARBITER_MAX_MICROS)
            settled = true
            return com.programmesport.IntentArbiter.parse(text)
                ?: throw CloudReplayBlocked(IOException("Arbitrage reçu mais non interprétable."))
        } catch (e: CancellationException) { throw e }
          catch (e: Exception) { if (!attempt.free) throw CloudReplayBlocked(e) else return null }
        finally {
            if (!settled && attempt.free) ledger.settle(reservation, 0)
            connection?.disconnect()
        }
    }

    private companion object {
        /** Un arbitrage lit environ 400 jetons et en écrit 20 : moins d'un millième d'euro ; on réserve large. */
        const val ARBITER_MAX_MICROS = 1_000L
    }
}

/**
 * D-25 (IA-2) — connecteur Météo : Open-Meteo (gratuit, sans clé, basé en Europe). Seul le nom du lieu part,
 * jamais la position de la personne. Prévision quotidienne, 1 à 7 jours, en mots et en chiffres sourcés.
 */
internal class WeatherTool(private val get: (URL) -> String = { u -> (u.openConnection() as HttpURLConnection).run {
    connectTimeout = 5_000; readTimeout = 8_000; inputStream.bufferedReader().readText() } }) : com.programmesport.ExternalTool {
    override val spec = com.programmesport.ToolSpec("meteo",
        "Prévisions météo d'un lieu nommé (ville, sommet, région) pour 1 à 7 jours : températures, pluie, vent. Source : Open-Meteo.",
        kotlinx.serialization.json.buildJsonObject {
            put("type", kotlinx.serialization.json.JsonPrimitive("object"))
            put("properties", kotlinx.serialization.json.buildJsonObject {
                put("lieu", kotlinx.serialization.json.buildJsonObject { put("type", kotlinx.serialization.json.JsonPrimitive("string")); put("description", kotlinx.serialization.json.JsonPrimitive("Le lieu, par ex. « Chamonix »")) })
                put("jours", kotlinx.serialization.json.buildJsonObject { put("type", kotlinx.serialization.json.JsonPrimitive("integer")); put("description", kotlinx.serialization.json.JsonPrimitive("Nombre de jours, 1 à 7")) })
            })
            put("required", kotlinx.serialization.json.buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive("lieu")) })
        })

    override suspend fun run(arguments: kotlinx.serialization.json.JsonObject): com.programmesport.ToolOutput = withContext(Dispatchers.IO) {
        val place = (arguments["lieu"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.trim()?.take(80)
            ?: return@withContext com.programmesport.ToolOutput("Lieu manquant.")
        val days = ((arguments["jours"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toIntOrNull() ?: 3).coerceIn(1, 7)
        val geo = kotlinx.serialization.json.Json.parseToJsonElement(get(URL("https://geocoding-api.open-meteo.com/v1/search?count=1&language=fr&name=" +
            java.net.URLEncoder.encode(place, "UTF-8")))) as kotlinx.serialization.json.JsonObject
        val hit = (geo["results"] as? kotlinx.serialization.json.JsonArray)?.firstOrNull() as? kotlinx.serialization.json.JsonObject
            ?: return@withContext com.programmesport.ToolOutput("Lieu introuvable : « $place ».")
        fun p(o: kotlinx.serialization.json.JsonObject, k: String) = (o[k] as? kotlinx.serialization.json.JsonPrimitive)?.content
        val name = listOfNotNull(p(hit, "name"), p(hit, "admin1"), p(hit, "country")).joinToString(", ")
        val forecast = kotlinx.serialization.json.Json.parseToJsonElement(get(URL("https://api.open-meteo.com/v1/forecast?latitude=${p(hit, "latitude")}&longitude=${p(hit, "longitude")}" +
            "&daily=temperature_2m_max,temperature_2m_min,precipitation_sum,precipitation_probability_max,wind_speed_10m_max,weather_code&timezone=auto&forecast_days=$days"))) as kotlinx.serialization.json.JsonObject
        val daily = forecast["daily"] as? kotlinx.serialization.json.JsonObject ?: return@withContext com.programmesport.ToolOutput("Prévision indisponible.")
        fun col(k: String) = (daily[k] as? kotlinx.serialization.json.JsonArray)?.map { (it as? kotlinx.serialization.json.JsonPrimitive)?.content }.orEmpty()
        val dates = col("time"); val hi = col("temperature_2m_max"); val lo = col("temperature_2m_min"); val rain = col("precipitation_sum")
        val prob = col("precipitation_probability_max"); val wind = col("wind_speed_10m_max"); val code = col("weather_code")
        val lines = dates.indices.map { i ->
            "${dates[i]} : ${sky(code.getOrNull(i)?.toDoubleOrNull()?.toInt())}, ${lo.getOrNull(i)} à ${hi.getOrNull(i)} °C, pluie ${rain.getOrNull(i)} mm" +
                (prob.getOrNull(i)?.let { " (risque $it %)" } ?: "") + ", vent jusqu'à ${wind.getOrNull(i)} km/h"
        }
        com.programmesport.ToolOutput("Météo pour $name (source Open-Meteo, prévision du ${java.time.LocalDate.now()}) :\n" + lines.joinToString("\n"))
    }

    private fun sky(code: Int?) = when (code) {
        0 -> "ciel clair"; 1, 2 -> "peu nuageux"; 3 -> "couvert"; 45, 48 -> "brouillard"; in 51..57 -> "bruine"; in 61..67 -> "pluie"
        in 71..77 -> "neige"; in 80..82 -> "averses"; 85, 86 -> "averses de neige"; in 95..99 -> "orages"; else -> "temps indéterminé"
    }
}

/** D-25 (IA-2) — connecteur Santé : l'archive locale, lue par le code de confiance ; offert seulement avec les deux consentements. */
internal class HealthTool(private val port: com.programmesport.AssistantHealthPort, private val zone: java.time.ZoneId = java.time.ZoneId.systemDefault()) : com.programmesport.ExternalTool {
    override val spec = com.programmesport.ToolSpec("lire_sante",
        "Analyses locales prises en charge : distance courue par mois, sorties vélo récentes, évolution de la FC au repos, comparaison de 5 km et difficulté d’une séance. Les autres métriques libres ne sont pas prises en charge ; les consulter dans Santé.",
        kotlinx.serialization.json.buildJsonObject {
            put("type", kotlinx.serialization.json.JsonPrimitive("object"))
            put("properties", kotlinx.serialization.json.buildJsonObject {
                put("question", kotlinx.serialization.json.buildJsonObject { put("type", kotlinx.serialization.json.JsonPrimitive("string")); put("description", kotlinx.serialization.json.JsonPrimitive("La question prise en charge et la période, par ex. « comment a évolué ma FC au repos ce mois ? »")) })
            })
            put("required", kotlinx.serialization.json.buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive("question")) })
        })

    override suspend fun run(arguments: kotlinx.serialization.json.JsonObject): com.programmesport.ToolOutput {
        val q = (arguments["question"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.take(500) ?: return com.programmesport.ToolOutput("Question manquante.")
        val scope = com.programmesport.AssistantHealthRequests.parse(q, java.time.Instant.now(), zone)
            ?: return com.programmesport.ToolOutput("Cette demande n’est pas prise en charge par ce connecteur. Consulte la mesure et sa période dans Santé ; je peux lire la distance courue par mois, les sorties vélo récentes, l’évolution de la FC au repos, comparer des 5 km ou examiner la difficulté d’une séance.")
        val answer = port.read(scope)
        return com.programmesport.ToolOutput((listOf(answer.text) + answer.facts.take(20)).joinToString("\n"))
    }
}

/**
 * D-25 (IA-4) — connecteur Carte : l'IA fait calculer de VRAIS parcours par le planificateur d'Explorer (IGN, BRouter),
 * à partir d'un lieu nommé, d'une distance, d'un dénivelé et d'une pratique. Les parcours restent dans le planificateur :
 * la carte « Voir sur la carte » les affiche. Rien n'est enregistré ; le départ est le lieu dit, jamais la position GPS.
 */
internal class RouteTool(
    private val controller: RouteController,
    private val geocode: suspend (String) -> Pair<String, com.programmesport.GeoPoint>? = ::openMeteoGeocode,
    private val timeoutMs: Long = 45_000,
) : com.programmesport.ExternalTool {
    override val spec = com.programmesport.ToolSpec("calculer_itineraire",
        "Calcule de vrais parcours en boucle avec le planificateur de la carte (IGN, OpenStreetMap) depuis un lieu nommé : distance, dénivelé, pratique. Rend les propositions et une carte pour les voir.",
        kotlinx.serialization.json.buildJsonObject {
            fun prop(type: String, d: String, enum: List<String>? = null) = kotlinx.serialization.json.buildJsonObject {
                put("type", kotlinx.serialization.json.JsonPrimitive(type)); put("description", kotlinx.serialization.json.JsonPrimitive(d))
                enum?.let { e -> put("enum", kotlinx.serialization.json.buildJsonArray { e.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } }) }
            }
            put("type", kotlinx.serialization.json.JsonPrimitive("object"))
            put("properties", kotlinx.serialization.json.buildJsonObject {
                put("depart", prop("string", "Lieu de départ nommé (ville, quartier, lieu-dit)"))
                put("distance_km", prop("number", "Distance voulue en km"))
                put("denivele_m", prop("number", "Dénivelé positif souhaité en mètres, si demandé"))
                put("pratique", prop("string", "Pratique", listOf("course", "trail", "marche", "velo")))
            })
            put("required", kotlinx.serialization.json.buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive("depart")); add(kotlinx.serialization.json.JsonPrimitive("distance_km")) })
        })

    override suspend fun run(arguments: kotlinx.serialization.json.JsonObject): com.programmesport.ToolOutput {
        fun s(k: String) = (arguments[k] as? kotlinx.serialization.json.JsonPrimitive)?.content?.trim()
        val place = s("depart")?.take(80) ?: return com.programmesport.ToolOutput("Lieu de départ manquant.")
        val km = s("distance_km")?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it in 1.0..200.0 } ?: return com.programmesport.ToolOutput("Distance entre 1 et 200 km attendue.")
        val ascent = s("denivele_m")?.toDoubleOrNull()?.takeIf { it in 0.0..5000.0 }
        val (name, origin) = geocode(place) ?: return com.programmesport.ToolOutput("Lieu introuvable : « $place ».")
        val pratique = s("pratique") ?: "course"
        val request = com.programmesport.RouteRequest(origin,
            mode = if (pratique == "trail") com.programmesport.RunMode.TRAIL else com.programmesport.RunMode.EASY,
            distanceM = km * 1000, desiredAscentM = ascent,
            travel = when (pratique) { "marche" -> com.programmesport.TravelMode.WALK; "velo" -> com.programmesport.TravelMode.BIKE; else -> com.programmesport.TravelMode.RUN })
        controller.calculate(request)
        val done = kotlinx.coroutines.withTimeoutOrNull(timeoutMs) {
            controller.state.first { !it.loading && (it.routes.isNotEmpty() || it.error != null) }
        } ?: return com.programmesport.ToolOutput("Le calcul prend plus de temps que prévu ; les parcours apparaîtront dans Explorer.",
            listOf(com.programmesport.AssistantAction(com.programmesport.AssistantActions.OPEN_ROUTES, "Voir sur la carte")))
        if (done.routes.isEmpty()) return com.programmesport.ToolOutput("Aucun parcours trouvé : ${done.error ?: "raison inconnue"}.")
        val lines = done.routes.take(3).mapIndexed { i, r ->
            "${i + 1}. ${"%.1f".format(java.util.Locale.FRANCE, r.distanceM / 1000)} km" + (r.ascentM?.let { " · D+ ${it.toInt()} m" } ?: "") +
                (r.trailShare?.let { " · sentier ${(it * 100).toInt()} %" } ?: "") + (r.durationEstimateSeconds?.let { " · environ ${it / 60} min" } ?: "") + " · source ${r.source}"
        }
        return com.programmesport.ToolOutput("Parcours calculés depuis $name (${done.routes.size} proposition(s), non enregistrés) :\n" + lines.joinToString("\n"),
            listOf(com.programmesport.AssistantAction(com.programmesport.AssistantActions.OPEN_ROUTES, "Voir les parcours sur la carte")))
    }
}

/** Géocodage d'un lieu nommé par Open-Meteo (gratuit, sans clé). */
internal suspend fun openMeteoGeocode(place: String): Pair<String, com.programmesport.GeoPoint>? = withContext(Dispatchers.IO) {
    runCatching {
        val raw = (URL("https://geocoding-api.open-meteo.com/v1/search?count=1&language=fr&name=" + java.net.URLEncoder.encode(place, "UTF-8"))
            .openConnection() as HttpURLConnection).run { connectTimeout = 5_000; readTimeout = 8_000; inputStream.bufferedReader().readText() }
        val hit = ((kotlinx.serialization.json.Json.parseToJsonElement(raw) as kotlinx.serialization.json.JsonObject)["results"] as? kotlinx.serialization.json.JsonArray)
            ?.firstOrNull() as? kotlinx.serialization.json.JsonObject ?: return@runCatching null
        fun p(k: String) = (hit[k] as? kotlinx.serialization.json.JsonPrimitive)?.content
        listOfNotNull(p("name"), p("admin1")).joinToString(", ") to com.programmesport.GeoPoint(p("latitude")!!.toDouble(), p("longitude")!!.toDouble())
    }.getOrNull()
}
