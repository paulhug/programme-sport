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
}

/** Le transport Mistral : réponse progressive, coût réservé puis réglé, aucune clé dans les journaux. */
internal class MistralChatBackend(
    private val apiKey: () -> String?,
    private val ledger: CloudBudgetLedger,
    override val modelId: String = MistralProtocol.DEFAULT_MODEL,
    private val outputTokens: Int = 700,
    private val connect: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
) : LocalChatBackend {
    @Volatile private var current: HttpURLConnection? = null

    fun cancel() { current?.disconnect() }

    override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply = withContext(Dispatchers.IO) {
        val key = apiKey() ?: throw LocalInferenceUnavailable(AssistantFallbackReason.MODEL_NOT_INSTALLED, "Aucune clé Mistral enregistrée.")
        val maxOut = conversation.outputTokens?.coerceAtMost(outputTokens) ?: outputTokens
        val body = MistralProtocol.requestBody(modelId, conversation, message, maxOut)
        val maximum = MistralProtocol.maximumCostMicros(modelId, body.length, maxOut)
        val reservation = runCatching { ledger.reserve(maximum) }.getOrElse {
            throw LocalInferenceUnavailable(AssistantFallbackReason.LOCAL_MODEL_DISABLED, "Plafond mensuel de l'Assistant en ligne atteint.", it)
        }
        val started = System.currentTimeMillis()
        var first = 0L; var input: Int? = null; var output: Int? = null; var finish: String? = null
        val text = StringBuilder()
        var sent = false; var refused = false
        try {
            val connection = connect(URL(MistralProtocol.ENDPOINT)).apply {
                requestMethod = "POST"; doOutput = true; connectTimeout = 15_000; readTimeout = 60_000
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "text/event-stream")
                setRequestProperty("Authorization", "Bearer $key")
            }
            current = connection
            connection.outputStream.use { it.write(body.toByteArray()); it.flush() }
            sent = true
            val status = connection.responseCode
            if (status != 200) {
                // Le fournisseur a accusé réception et rejeté la requête sans l'exécuter : aucun coût.
                refused = true
                val reason = if (status == 401 || status == 403) "Clé Mistral refusée." else "Mistral a répondu $status."
                throw LocalInferenceUnavailable(AssistantFallbackReason.ENGINE_START_FAILED, reason)
            }
            connection.inputStream.bufferedReader().useLines { lines ->
                for (line in lines) {
                    currentCoroutineContext().ensureActive()
                    val event = MistralProtocol.parseLine(line) ?: continue
                    if (event.done) break
                    if (event.text.isNotEmpty()) { if (first == 0L) first = System.currentTimeMillis() - started; text.append(event.text); onChunk(event.text) }
                    event.inputTokens?.let { input = it }; event.outputTokens?.let { output = it }; event.finishReason?.let { finish = it }
                }
            }
        } catch (e: LocalInferenceUnavailable) {
            ledger.settle(reservation, if (!sent || refused) 0 else maximum); throw e
        } catch (e: Exception) {
            // Après l'envoi, l'issue est inconnue : on garde prudemment le maximum réservé. Avant l'envoi, aucun coût.
            ledger.settle(reservation, if (sent) maximum else 0)
            throw LocalInferenceUnavailable(AssistantFallbackReason.ENGINE_START_FAILED, "Assistant en ligne injoignable.", e)
        } finally { current = null }
        val cost = if (input != null && output != null) MistralProtocol.costMicros(modelId, input!!, output!!).coerceAtMost(maximum) else maximum
        ledger.settle(reservation, cost)
        ChatReply(text.toString(), ChatStats(backend = "cloud:mistral", firstTokenMs = first, totalMs = System.currentTimeMillis() - started,
            prefillTokens = input ?: 0, decodeTokens = output ?: 0, hitOutputLimit = finish == "length"), modelId = modelId)
    }
}

/** D-27 — le transport Anthropic (Claude Sonnet 5.5 / Haiku 5.5), même contrat que Mistral. */
internal class AnthropicChatBackend(
    private val apiKey: () -> String?,
    private val ledger: CloudBudgetLedger,
    override val modelId: String,
    private val outputTokens: Int = 700,
    private val connect: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
) : LocalChatBackend {
    @Volatile private var current: HttpURLConnection? = null
    fun cancel() { current?.disconnect() }

    override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply = withContext(Dispatchers.IO) {
        val key = apiKey() ?: throw LocalInferenceUnavailable(AssistantFallbackReason.MODEL_NOT_INSTALLED, "Aucune clé Claude enregistrée.")
        val maxOut = conversation.outputTokens?.coerceAtMost(outputTokens) ?: outputTokens
        val body = AnthropicProtocol.requestBody(modelId, conversation, message, maxOut)
        val maximum = AnthropicProtocol.maximumCostMicros(modelId, body.length, maxOut, conversation.webSearch)
        val reservation = runCatching { ledger.reserve(maximum) }.getOrElse {
            throw LocalInferenceUnavailable(AssistantFallbackReason.LOCAL_MODEL_DISABLED, "Plafond mensuel de Claude atteint.", it)
        }
        val started = System.currentTimeMillis()
        var first = 0L; var input = 0; var cacheRead = 0; var cacheWrite = 0; var output: Int? = null; var stop: String? = null; var searches = 0
        val text = StringBuilder(); var sent = false; var refused = false
        try {
            val connection = connect(URL(AnthropicProtocol.ENDPOINT)).apply {
                requestMethod = "POST"; doOutput = true; connectTimeout = 15_000; readTimeout = 60_000
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("x-api-key", key)
                setRequestProperty("anthropic-version", "2023-06-01")
            }
            current = connection
            connection.outputStream.use { it.write(body.toByteArray()); it.flush() }
            sent = true
            val status = connection.responseCode
            if (status != 200) {
                // Le fournisseur a accusé réception et rejeté la requête sans l'exécuter : aucun coût.
                refused = true
                throw LocalInferenceUnavailable(AssistantFallbackReason.ENGINE_START_FAILED,
                    if (status == 401 || status == 403) "Clé Claude refusée." else "Claude a répondu $status.")
            }
            connection.inputStream.bufferedReader().useLines { lines ->
                for (line in lines) {
                    currentCoroutineContext().ensureActive()
                    val e = AnthropicProtocol.parseLine(line) ?: continue
                    e.error?.let { throw LocalInferenceUnavailable(AssistantFallbackReason.ENGINE_START_FAILED, "Claude : $it") }
                    if (e.text.isNotEmpty()) { if (first == 0L) first = System.currentTimeMillis() - started; text.append(e.text); onChunk(e.text) }
                    e.inputTokens?.let { input = it }; e.cacheRead?.let { cacheRead = it }; e.cacheWrite?.let { cacheWrite = it }
                    e.outputTokens?.let { output = it }; e.stopReason?.let { stop = it }; e.searches?.let { searches = it }
                    if (e.done) break
                }
            }
        } catch (e: LocalInferenceUnavailable) {
            // Un refus HTTP ne coûte rien ; après l'envoi (même un usage reçu avant une erreur SSE), maximum retenu.
            ledger.settle(reservation, if (!sent || refused) 0 else maximum); throw e
        } catch (e: Exception) {
            ledger.settle(reservation, if (sent) maximum else 0)
            throw LocalInferenceUnavailable(AssistantFallbackReason.ENGINE_START_FAILED, "Claude injoignable.", e)
        } finally { current = null }
        val cost = output?.let { (AnthropicProtocol.costMicros(modelId, input, it, cacheRead, cacheWrite) + searches * AnthropicProtocol.SEARCH_MICROS).coerceAtMost(maximum) } ?: maximum
        ledger.settle(reservation, cost)
        ChatReply(text.toString(), ChatStats(backend = "cloud:anthropic", firstTokenMs = first, totalMs = System.currentTimeMillis() - started,
            prefillTokens = input + cacheRead + cacheWrite, decodeTokens = output ?: 0, hitOutputLimit = stop == "max_tokens"), modelId = modelId)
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

    override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
        val mb = if (mistral == null) CloudRouting.Budget(false, 1.0) else mistralBudget()
        val cb = claudeBudget()
        for (choice in CloudRouting.order(conversation.demanding, mb, cb)) {
            val backend = (if (choice.provider == CloudRouting.Provider.MISTRAL) mistral else claude(choice.model)) ?: continue
            var emitted = false
            try {
                return backend.chat(conversation, message) { emitted = true; onChunk(it) }.also { lastModel = backend.modelId }
            } catch (e: LocalInferenceUnavailable) {
                if (emitted) throw e
            }
        }
        val fallback = local ?: throw LocalInferenceUnavailable(AssistantFallbackReason.MODEL_NOT_INSTALLED, "Aucun modèle disponible.")
        return fallback.chat(conversation, message, onChunk).also { lastModel = fallback.modelId }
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

    override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
        if (cloud != null) {
            var emitted = false
            try {
                return cloud.chat(conversation, message) { emitted = true; onChunk(it) }.also { lastModel = cloud.modelId }
            } catch (e: LocalInferenceUnavailable) {
                if (emitted || local == null) throw e
            }
        }
        val backend = local ?: throw LocalInferenceUnavailable(AssistantFallbackReason.MODEL_NOT_INSTALLED, "Aucun modèle disponible.")
        return backend.chat(conversation, message, onChunk).also { lastModel = backend.modelId }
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
            runCatching { mistralKey()?.let { ask(it, mistralLedger, mistral(user), true) } }.getOrNull()
                ?: runCatching { claudeKey()?.let { ask(it, claudeLedger, claude(user), false) } }.getOrNull()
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

    private fun ask(key: String, ledger: CloudBudgetLedger, body: String, isMistral: Boolean): com.programmesport.IntentVerdict? {
        val reservation = ledger.reserve(ARBITER_MAX_MICROS)
        var sent = false
        try {
            val c = connect(URL(if (isMistral) MistralProtocol.ENDPOINT else AnthropicProtocol.ENDPOINT)).apply {
                requestMethod = "POST"; doOutput = true; connectTimeout = 4_000; readTimeout = 5_000
                setRequestProperty("Content-Type", "application/json")
                if (isMistral) setRequestProperty("Authorization", "Bearer $key")
                else { setRequestProperty("x-api-key", key); setRequestProperty("anthropic-version", "2023-06-01") }
            }
            c.outputStream.use { it.write(body.toByteArray()); it.flush() }
            sent = true
            if (c.responseCode != 200) {
                ledger.settle(reservation, ARBITER_MAX_MICROS); return null
            }
            val raw = c.inputStream.bufferedReader().readText()
            val o = kotlinx.serialization.json.Json.parseToJsonElement(raw) as kotlinx.serialization.json.JsonObject
            val text = if (isMistral) MistralProtocol.parseLine("data: $raw")?.text.orEmpty()
                else (o["content"] as? kotlinx.serialization.json.JsonArray)?.joinToString("") { b ->
                    ((b as? kotlinx.serialization.json.JsonObject)?.get("text") as? kotlinx.serialization.json.JsonPrimitive)?.content.orEmpty() }.orEmpty()
            ledger.settle(reservation, ARBITER_MAX_MICROS)
            return com.programmesport.IntentArbiter.parse(text)
        } catch (e: Exception) {
            // Issue inconnue après l'envoi (réponse perdue, interruption) : la réservation est réglée au maximum.
            ledger.settle(reservation, if (sent) ARBITER_MAX_MICROS else 0)
            return null
        }
    }

    private companion object {
        /** Un arbitrage lit environ 400 jetons et en écrit 20 : moins d'un millième d'euro ; on réserve large. */
        const val ARBITER_MAX_MICROS = 1_000L
    }
}
