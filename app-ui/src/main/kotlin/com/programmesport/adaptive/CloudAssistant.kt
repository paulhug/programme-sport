package com.programmesport.adaptive

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.core.util.AtomicFile
import com.programmesport.AnthropicProtocol
import com.programmesport.AssistantFallbackReason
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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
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

    /** Non-secret process-local identity shared by every owner of this key file. */
    fun accessRevision(): Any = synchronized(lock) { revisions.getOrPut(file.baseFile.absolutePath) { Any() } }
    private fun revokeRevision() { revisions[file.baseFile.absolutePath] = Any() }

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
        // Retire requests using the previous key even if this write ultimately fails.
        revokeRevision()
        val out = file.startWrite()
        try { out.write(encrypted); file.finishWrite(out) } catch (e: Exception) { file.failWrite(out); throw e }
    }

    fun clear() = synchronized(lock) { revokeRevision(); file.delete() }

    private companion object {
        val lock = Any()
        val revisions = mutableMapOf<String, Any>()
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
internal class CloudAssistantPreferences @JvmOverloads constructor(context: Context, private val onAccessRevoked: () -> Unit = {},
    private val commitWebRisk: (android.content.SharedPreferences.Editor) -> Boolean = { it.commit() }) {
    private val prefs = context.getSharedPreferences("assistant-cloud", Context.MODE_PRIVATE)
    /** Chaque changement d'accord se voit : les récits affichés en dépendent (révocation immédiate). */
    private val processPolicy=synchronized(policyLock) {
        policies.getOrPut(prefs) {ProcessPolicy()}.also {policy->
            policy.callbacks.removeAll {it.get()==null}
            if(policy.callbacks.none {it.get()===onAccessRevoked})
                policy.callbacks+=java.lang.ref.WeakReference(onAccessRevoked)
        }
    }
    val changes = processPolicy.changes
    private var policyRevision:Any
        get()=processPolicy.revision
        set(value) {processPolicy.revision=value}
    /** Process-local epoch: revoke then reallow cannot revive a request holding old context. */
    fun accessRevision(): Any = synchronized(policyLock) {policyRevision}
    /** Preference value and its epoch publish under one lock. Notifications run after
     * release: owner cancellation may close transports/native engines or read policy. */
    private fun transition(changed:()->Boolean,retire:()->Boolean,write:()->Unit) {
        val callbacks=synchronized(policyLock) {
            val different=changed()
            val withdraw=different && retire()
            if(different)policyRevision=Any()
            write()
            if(withdraw) {
                processPolicy.callbacks.removeAll {it.get()==null}
                processPolicy.callbacks.mapNotNull {it.get()}
            } else emptyList()
        }
        var failure:Exception?=null
        try {
            callbacks.forEach {callback->
                try {callback()} catch(error:Exception) {
                    // One obsolete observer must not leave another live VM admitted.
                    if(failure==null)failure=error
                }
            }
        } finally {changes.update {it+1}}
        failure?.let {throw it}
    }
    var enabled: Boolean
        get() = synchronized(policyLock) {prefs.getBoolean("enabled", false)}
        set(value) = transition({enabled!=value},{enabled && !value}) {
            prefs.edit().putBoolean("enabled",value).apply()
        }
    val model: String get() = prefs.getString("model", MistralProtocol.DEFAULT_MODEL) ?: MistralProtocol.DEFAULT_MODEL
    /** Consentement séparé : sans lui, l'accès Santé de l'Assistant est coupé quand il répond en ligne. */
    var healthConsent: Boolean
        get() = synchronized(policyLock) {prefs.getBoolean("health", false)}
        set(value) = transition({healthConsent!=value},{healthConsent && !value}) {
            prefs.edit().putBoolean("health",value).apply()
        }
    /** L'IA imposée par la personne (sélecteur de l'Assistant) : AUTO, MISTRAL, CLAUDE, PHONE ou ENGINE. */
    var forced: String
        get() = synchronized(policyLock) {prefs.getString("forced", "AUTO") ?: "AUTO"}
        set(value) = transition({forced!=value},{true}) {
            prefs.edit().putString("forced",value).apply()
        }
    /** Confirmed pre-send markers survive process loss without changing budget/journal schemas. */
    fun webSearchAllowed(period: String, remainingMicros: Long): Boolean = synchronized(webRiskLock) {
        // Only one current-month web response may be in flight or have unknown cost.
        if (webAttempts().values.any { it.first == period }) return@synchronized false
        val recorded = if (prefs.getString("web-overrun-period", null) == period)
            prefs.getLong("web-overrun-reserve", 0L) else 0L
        recorded == 0L || remainingMicros >= Math.multiplyExact(recorded, 2L)
    }

    private fun webAttempts(): Map<String, Pair<String, Long>> {
        val recorded = prefs.all.filterKeys { it.startsWith(WEB_ATTEMPT_PREFIX) }.mapValues { (_, value) ->
            val raw = value as? String ?: error("Marqueur web illisible.")
            val period = raw.substringBefore(':')
            val amount = raw.substringAfter(':').toLongOrNull() ?: error("Marqueur web illisible.")
            require(amount >= 0)
            period to amount
        }
        return recorded + unconfirmedWebAttempts[prefs].orEmpty()
    }

    fun beginWebAttempt(period: String, reservedMicros: Long, remainingBeforeThisReservation: () -> Long = { Long.MAX_VALUE }): String = synchronized(webRiskLock) {
        require(reservedMicros >= 0)
        check(webAttempts().values.none { it.first == period }) { "Une recherche web du mois attend encore son coût confirmé." }
        // Recheck the confirmed-overrun threshold under the same admission lock.
        check(webSearchAllowed(period, remainingBeforeThisReservation())) { "Réserve web renforcée non disponible." }
        val token = WEB_ATTEMPT_PREFIX + java.util.UUID.randomUUID()
        unconfirmedWebAttempts.getOrPut(prefs) { mutableMapOf() }[token] = period to reservedMicros
        check(commitWebRisk(prefs.edit().putString(token, "$period:$reservedMicros"))) { "Armement web non confirmé." }
        token
    }

    fun finishWebAttempt(token: String, chargedPeriod: String, exceeded: Boolean) = synchronized(webRiskLock) {
        val attempt = requireNotNull(webAttempts()[token]) { "Marqueur web inconnu." }
        val edit = prefs.edit().remove(token)
        if (exceeded) {
            val previous = if (prefs.getString("web-overrun-period", null) == chargedPeriod)
                prefs.getLong("web-overrun-reserve", 0L) else 0L
            edit.putString("web-overrun-period", chargedPeriod).putLong("web-overrun-reserve", maxOf(previous, attempt.second))
        }
        check(commitWebRisk(edit)) { "Garde web non confirmée." }
        unconfirmedWebAttempts[prefs]?.remove(token)
        changes.update {it+1}
    }

    private class ProcessPolicy {
        @Volatile var revision:Any=Any()
        val changes=kotlinx.coroutines.flow.MutableStateFlow(0)
        val callbacks=mutableListOf<java.lang.ref.WeakReference<()->Unit>>()
    }
    private companion object {
        val policyLock=Any()
        val policies=java.util.WeakHashMap<android.content.SharedPreferences,ProcessPolicy>()
        const val WEB_ATTEMPT_PREFIX = "web-attempt:"
        val webRiskLock = Any()
        // Non-secret fallback shared by recreated owners if a preference write is refused.
        val unconfirmedWebAttempts = mutableMapOf<android.content.SharedPreferences, MutableMap<String, Pair<String, Long>>>()
    }
    /** Arrêt d'un seul fournisseur, sans retirer sa clé : l'autre et le téléphone prennent le relais. */
    fun paused(provider: String): Boolean = synchronized(policyLock) {prefs.getBoolean("paused-$provider", false)}
    fun setPaused(provider: String, value: Boolean) = transition({paused(provider)!=value},{!paused(provider) && value}) {
        prefs.edit().putBoolean("paused-$provider",value).apply()
    }
}

/**
 * Un tour en ligne, avec ses appels d'outils (D-25, IA-2). Chaque relance réserve puis règle son propre coût ;
 * au plus [com.programmesport.AssistantToolbox.MAX_ROUNDS] relances. Le texte visible part au fil de l'écriture.
 */
/** A possible charge must neither be released nor silently replayed at another provider. */
private class CloudAttempt {
    var transmissionPossible = false
    var status: Int? = null
    val free: Boolean get() = !transmissionPossible || status == 401 || status == 403
}
private fun unavailable(message: String, cause: Throwable, replayBlocked: Boolean): LocalInferenceUnavailable =
    LocalInferenceUnavailable(AssistantFallbackReason.ENGINE_START_FAILED, message,
        if (replayBlocked) CloudReplayBlocked(cause) else cause)

/** Settlement failure or an underestimated receipt must never trigger another paid request or tool. */
private fun settleCloudReceipt(ledger: CloudBudgetLedger, reservation: String, maximum: Long, onExceeded: () -> Unit = {}, confirmedCost: () -> Long) {
    val cost = try {
        confirmedCost().also { ledger.settleConfirmedReceipt(reservation, it) }
    } catch (e: Exception) {
        throw unavailable("Coût du fournisseur non vérifiable ou écriture non confirmée ; tour interrompu.", e, true)
    }
    if (cost > maximum) {
        try { onExceeded() } catch (failure: Exception) {
            throw unavailable("Coût enregistré mais garde du fournisseur non confirmée ; tour interrompu.", failure, true)
        }
        throw unavailable("Le coût confirmé dépasse la réservation ; il est enregistré et ce tour est interrompu.",
            IOException("Confirmed charge exceeds reservation"), true)
    }
}

/** Bound decoded HTTP bytes before BufferedReader can allocate an arbitrarily long SSE line. */
private class CloudResponseInputStream(private val source: java.io.InputStream) : java.io.InputStream() {
    private var remaining = 4 * 1024 * 1024
    private fun account(count: Int): Int {
        if (count > 0) {
            remaining -= count
            if (remaining < 0) throw IOException("Cloud response exceeds transport limit")
        }
        return count
    }
    override fun read(): Int {
        val next = source.read()
        if (next >= 0) account(1)
        return next
    }
    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        account(source.read(buffer, offset, minOf(length, remaining + 1)))
    override fun close() = source.close()
}

private suspend fun streamPost(connect: (URL) -> HttpURLConnection, endpoint: String, headers: Map<String, String>, body: String,
                               attempt: CloudAttempt, onConnection: (HttpURLConnection?) -> Unit,
                               ensureAllowed: () -> Unit, ensureResponseAllowed: () -> Unit, onLine: (String) -> Unit): Int {
    val connection = connect(URL(endpoint)).apply {
        requestMethod = "POST"; doOutput = true; connectTimeout = 15_000; readTimeout = 60_000
        instanceFollowRedirects = false
        setRequestProperty("Content-Type", "application/json")
        headers.forEach { (k, v) -> setRequestProperty(k, v) }
    }
    onConnection(connection)
    try {
        currentCoroutineContext().ensureActive()
        connection.outputStream.use {
            // Opening the stream may block while the person revokes access or stops this provider.
            currentCoroutineContext().ensureActive()
            ensureAllowed()
            // The access/budget store read may itself block while the job is cancelled.
            currentCoroutineContext().ensureActive()
            // Set BEFORE write: even a partial write can reach the provider.
            attempt.transmissionPossible = true
            it.write(body.toByteArray(Charsets.UTF_8))
        }
        currentCoroutineContext().ensureActive()
        val status = connection.responseCode.also { attempt.status = it }
        if (status != 200) return status
        CloudResponseInputStream(connection.inputStream).bufferedReader().useLines { lines ->
            for (line in lines) {
                currentCoroutineContext().ensureActive()
                // A blocking read can finish after the provider was stopped or access revoked.
                // Buffered fragments must pass the same ownership guard as the outgoing body.
                ensureResponseAllowed()
                onLine(line)
            }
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
    private val accessRevision: (() -> Any)? = null,
    private val policyRevision: (() -> Any)? = null,
    /** Réserve web du budget (même règle que Claude) ; la recherche n'a lieu que si elle est permise. */
    private val webSearchAllowed: () -> Boolean = { true },
) : LocalChatBackend {
    private val ownership = CloudRequestOwnership()
    override val supportsTools: Boolean get() = true
    fun cancel() = ownership.cancel()

    override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()
        val owner = ownership.begin()
        val key = apiKey() ?: throw LocalInferenceUnavailable(AssistantFallbackReason.MODEL_NOT_INSTALLED, "Aucune clé Mistral enregistrée.")
        val revision = accessRevision?.invoke()
        val policy = policyRevision?.invoke()
        val tools = conversation.toolbox
        val started = System.currentTimeMillis()
        var first = 0L; var input = 0; var output = 0; var finish: String? = null
        val visible = StringBuilder()
        var extra = kotlinx.serialization.json.JsonArray(emptyList())
        // Parcours publiés : une recherche web Mistral courte et bornée, avant le tour, comptée au budget. Un échec
        // n'arrête pas le tour : il continue sans résultat web, sans lien inventé.
        val web = if (conversation.webSearch && webSearchAllowed()) webSearch(key, message, owner) else null
        val turnMessage = web?.takeIf { it.sources.isNotEmpty() }?.let { r -> message + "\n\nRésultats de la recherche web (pages réellement trouvées, à citer avec leur lien si elles servent) :\n" +
            r.sources.joinToString("\n") { (t, u) -> "- $t — $u" } } ?: message
        for (round in 0..com.programmesport.AssistantToolbox.MAX_ROUNDS) {
            currentCoroutineContext().ensureActive()
            if (!ownership.current(owner) || accessRevision?.let { it() !== revision } == true || policyRevision?.let { it() !== policy } == true)
                throw CancellationException("Accès à l’Assistant en ligne révoqué.")
            val offer = if (round < com.programmesport.AssistantToolbox.MAX_ROUNDS) tools?.specs.orEmpty() else emptyList()
            val body = MistralProtocol.requestBody(modelId, conversation, turnMessage, outputTokens, tools = offer, extraMessages = extra)
            val maximum = MistralProtocol.maximumCostMicros(modelId, body)
            currentCoroutineContext().ensureActive()
            val reservation = runCatching { ledger.reserve(maximum) }.getOrNull()
            if (reservation == null && round > 0) {
                val end = "\n\nJe m'arrête ici : la suite pourrait dépasser ton plafond du mois."
                visible.append(end); onChunk(end)
                break
            }
            if (reservation == null) throw unavailable("Plafond mensuel de Mistral atteint.", IOException("Cloud reservation refused"), false)
            val acc = MistralProtocol.Accumulator()
            val attempt = CloudAttempt()
            val status = try {
                streamPost(connect, MistralProtocol.ENDPOINT, mapOf("Accept" to "text/event-stream", "Authorization" to "Bearer $key"), body, attempt,
                    { ownership.connection(owner, it) }, {
                        if (!ownership.current(owner) || apiKey() != key) throw CancellationException("Accès Mistral révoqué.")
                        ledger.ensureCanTransmit(reservation, maximum)
                        if (!ownership.current(owner) || accessRevision?.let { it() !== revision } == true || policyRevision?.let { it() !== policy } == true)
                            throw CancellationException("Accès Mistral révoqué.")
                    },
                    { if (!ownership.current(owner) || (accessRevision?.let { it() !== revision } ?: (apiKey() != key)) || policyRevision?.let { it() !== policy } == true)
                        throw CancellationException("Accès Mistral révoqué.") }) { line ->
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
                throw unavailable(if (status == 401) "Authentification Mistral refusée (HTTP 401)." else if (status == 403) "Accès Mistral refusé (HTTP 403) ; vérifie les autorisations du compte." else cloudStatusFr("Mistral", status),
                    IOException("HTTP $status"), !attempt.free || round > 0)
            }
            if (!acc.done) throw unavailable("Flux Mistral interrompu ; coût incertain.", IOException("Incomplete SSE"), true)
            settleCloudReceipt(ledger, reservation, maximum) {
                require((acc.inputTokens ?: 0) >= 0 && (acc.outputTokens ?: 0) >= 0)
                if (acc.inputTokens != null && acc.outputTokens != null)
                    MistralProtocol.costMicros(modelId, acc.inputTokens!!, acc.outputTokens!!) else maximum
            }
            input += acc.inputTokens ?: 0; output += acc.outputTokens ?: 0; finish = acc.finishReason
            if (!ownership.current(owner) || accessRevision?.let { it() !== revision } == true || policyRevision?.let { it() !== policy } == true)
                throw CancellationException("Accès à l’Assistant en ligne révoqué.")
            val calls = acc.toolCalls
            if (calls.isEmpty() || tools == null) break
            if (round >= com.programmesport.AssistantToolbox.MAX_ROUNDS) throw unavailable(
                "Limite des tours d'outils atteinte ; aucun nouvel outil exécuté.", IOException("Tool round limit reached"), true)
            val toolContext = currentCoroutineContext()
            suspend fun one(id: String, name: String, args: String) = MistralProtocol.Accumulator.toolResult(id, name, tools.execute(name, args) {
                toolContext.ensureActive()
                if (!ownership.current(owner) || apiKey() != key || accessRevision?.let { it() !== revision } == true || policyRevision?.let { it() !== policy } == true)
                    throw CancellationException("Accès Mistral révoqué pendant les outils.")
            })
            // Séquentiel à dessein : une révocation pendant un outil empêche le suivant de démarrer (CloudToolOwnershipTest).
            val results = calls.map { (id, name, args) -> one(id, name, args) }
            extra = kotlinx.serialization.json.JsonArray(extra + acc.assistantMessage() + results)
        }
        currentCoroutineContext().ensureActive()
        if (!ownership.current(owner) || accessRevision?.let { it() !== revision } == true || policyRevision?.let { it() !== policy } == true)
            throw CancellationException("Accès à l’Assistant en ligne révoqué.")
        ChatReply(visible.toString(), ChatStats(backend = "cloud:mistral", firstTokenMs = first, totalMs = System.currentTimeMillis() - started,
            prefillTokens = input, decodeTokens = output, hitOutputLimit = finish == "length"), modelId = modelId,
            searches = web?.sources.orEmpty().map { (t, u) -> "$t — $u" })
    }

    /** Un appel à l'API Conversations avec web_search : réservé, transmis sous les mêmes gardes, réglé sur l'usage reçu. */
    private suspend fun webSearch(key: String, query: String, owner: CloudRequestOwnership.Ticket): com.programmesport.MistralWebSearch.Result? {
        val maximum = com.programmesport.MistralWebSearch.maximumCostMicros()
        val reservation = runCatching { ledger.reserve(maximum) }.getOrNull() ?: return null
        val attempt = CloudAttempt(); val raw = StringBuilder()
        return try {
            val status = kotlinx.coroutines.withTimeout(WEB_TIMEOUT_MS) {
                streamPost(connect, com.programmesport.MistralWebSearch.ENDPOINT, mapOf("Accept" to "application/json", "Authorization" to "Bearer $key"),
                    com.programmesport.MistralWebSearch.requestBody(query), attempt, { ownership.connection(owner, it) },
                    { if (!ownership.current(owner) || apiKey() != key) throw CancellationException("Accès Mistral révoqué.")
                        ledger.ensureCanTransmit(reservation, maximum) },
                    { if (!ownership.current(owner) || apiKey() != key) throw CancellationException("Accès Mistral révoqué.") }) { raw.append(it).append('\n') }
            }
            if (status != 200) { if (attempt.free) ledger.settle(reservation, 0); null }
            else {
                val result = com.programmesport.MistralWebSearch.parse(raw.toString())
                settleCloudReceipt(ledger, reservation, maximum) { com.programmesport.MistralWebSearch.costMicros(result) }
                result
            }
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            if (attempt.free) ledger.settle(reservation, 0); null
        } catch (e: CancellationException) {
            if (attempt.free) ledger.settle(reservation, 0); throw e
        } catch (_: Exception) {
            // Réponse illisible après envoi : le coût reste réservé (incertain), comme pour un tour de chat.
            if (attempt.free) ledger.settle(reservation, 0); null
        }
    }

    companion object { const val WEB_TIMEOUT_MS = 20_000L }
}

/** D-27 — le transport Anthropic (Claude Sonnet 5.5 / Haiku 5.5), même contrat que Mistral, outils et recherche web compris. */
internal class AnthropicChatBackend(
    private val apiKey: () -> String?,
    private val ledger: CloudBudgetLedger,
    override val modelId: String,
    private val outputTokens: Int = 700,
    private val connect: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
    private val accessRevision: (() -> Any)? = null,
    private val webSearchAllowed: () -> Boolean = { true },
    private val beginWebSearch: (Long) -> String = { "" },
    private val finishWebSearch: (String, Boolean) -> Unit = { _, _ -> },
    private val policyRevision: (() -> Any)? = null,
) : LocalChatBackend {
    private val ownership = CloudRequestOwnership()
    override val supportsTools: Boolean get() = true
    fun cancel() = ownership.cancel()

    override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()
        val owner = ownership.begin()
        val key = apiKey() ?: throw LocalInferenceUnavailable(AssistantFallbackReason.MODEL_NOT_INSTALLED, "Aucune clé Claude enregistrée.")
        val revision = accessRevision?.invoke()
        val policy = policyRevision?.invoke()
        val tools = conversation.toolbox
        val started = System.currentTimeMillis()
        var first = 0L; var input = 0; var output = 0; var stop: String? = null
        val visible = StringBuilder()
        var useWeb = conversation.webSearch
        var extra = kotlinx.serialization.json.JsonArray(emptyList())
        val headers = mapOf("x-api-key" to key, "anthropic-version" to "2023-06-01")
        val webSources = mutableListOf<Pair<String, String>>()
        for (round in 0..com.programmesport.AssistantToolbox.MAX_ROUNDS) {
            currentCoroutineContext().ensureActive()
            if (!ownership.current(owner) || accessRevision?.let { it() !== revision } == true || policyRevision?.let { it() !== policy } == true)
                throw CancellationException("Accès à l’Assistant en ligne révoqué.")
            val offer = if (round < com.programmesport.AssistantToolbox.MAX_ROUNDS) tools?.specs.orEmpty() else emptyList()
            fun requestBody() = AnthropicProtocol.requestBody(modelId, conversation.copy(webSearch = useWeb), message, outputTokens,
                tools = offer, extraMessages = extra)
            var body = requestBody()
            var maximum = AnthropicProtocol.maximumCostMicros(modelId, body)
            currentCoroutineContext().ensureActive()
            var marker: String? = null
            var notice: String? = null
            var reservation: String? = if (useWeb && !webSearchAllowed()) null else
                runCatching { ledger.reserve(maximum) }.getOrNull()
            if (reservation != null && useWeb) {
                try { marker = beginWebSearch(maximum) } catch (cancelled: CancellationException) {
                    ledger.settle(reservation, 0)
                    throw cancelled
                } catch (_: Exception) {
                    // No HTTP was opened: only this proven-untransmitted reservation may be released.
                    ledger.settle(reservation, 0)
                    reservation = null
                }
            }
            if (reservation == null && useWeb) {
                useWeb = false
                notice = "Je ne lance pas de recherche web : elle pourrait dépasser ton plafond du mois.\n\n"
                body = requestBody()
                maximum = AnthropicProtocol.maximumCostMicros(modelId, body)
                currentCoroutineContext().ensureActive()
                reservation = runCatching { ledger.reserve(maximum) }.getOrNull()
            }
            if (reservation == null && round > 0) {
                val end = "\n\nJe m'arrête ici : la suite pourrait dépasser ton plafond du mois."
                visible.append(end); onChunk(end)
                break
            }
            val reserved = reservation ?: throw unavailable(notice ?: "Plafond mensuel de Claude atteint.",
                IOException("Cloud reservation refused"), false)
            // An unfunded dialogue can still use the existing pre-transmission fallback.
            notice?.let { visible.append(it); onChunk(it) }
            fun finishMarker(exceeded: Boolean) {
                marker?.let { finishWebSearch(it, exceeded); marker = null }
            }
            val acc = AnthropicProtocol.Accumulator()
            val attempt = CloudAttempt()
            val status = try {
                streamPost(connect, AnthropicProtocol.ENDPOINT, headers, body, attempt,
                    { ownership.connection(owner, it) }, {
                        if (!ownership.current(owner) || apiKey() != key) throw CancellationException("Accès Claude révoqué.")
                        ledger.ensureCanTransmit(reserved, maximum)
                        if (!ownership.current(owner) || accessRevision?.let { it() !== revision } == true || policyRevision?.let { it() !== policy } == true)
                            throw CancellationException("Accès Claude révoqué.")
                    },
                    { if (!ownership.current(owner) || (accessRevision?.let { it() !== revision } ?: (apiKey() != key)) || policyRevision?.let { it() !== policy } == true)
                        throw CancellationException("Accès Claude révoqué.") }) { line ->
                    val t = acc.feed(line)
                    if (t.isNotEmpty()) { if (first == 0L) first = System.currentTimeMillis() - started; visible.append(t); onChunk(t) }
                }
            } catch (e: CancellationException) {
                if (attempt.free) { ledger.settle(reserved, 0); finishMarker(false) }
                throw e
            } catch (e: Exception) {
                if (attempt.free) { ledger.settle(reserved, 0); finishMarker(false) }
                throw unavailable("Claude injoignable ; coût éventuellement réservé.", e, !attempt.free || round > 0)
            }
            if (status != 200) {
                if (attempt.free) { ledger.settle(reserved, 0); finishMarker(false) }
                throw unavailable(if (status == 401) "Authentification Claude refusée (HTTP 401)." else if (status == 403) "Accès Claude refusé (HTTP 403) ; vérifie les autorisations du compte." else cloudStatusFr("Claude", status),
                    IOException("HTTP $status"), !attempt.free || round > 0)
            }
            acc.error?.let { throw unavailable("Claude : $it ; coût incertain.", IOException("SSE error"), true) }
            if (!acc.done) throw unavailable("Flux Claude interrompu ; coût incertain.", IOException("Incomplete SSE"), true)
            if (useWeb && (!acc.inputUsageReported || !acc.finalOutputUsageReported)) throw unavailable(
                "Usage web non confirmé ; réservation et marqueur conservés.", IOException("Incomplete web usage"), true)
            settleCloudReceipt(ledger, reserved, maximum, onExceeded = { finishMarker(true) }) {
                require(acc.inputTokens >= 0 && acc.cacheRead >= 0 && acc.cacheWrite >= 0 && acc.searches >= 0 && (acc.outputTokens ?: 0) >= 0)
                acc.outputTokens?.let { Math.addExact(AnthropicProtocol.costMicros(modelId, acc.inputTokens, it, acc.cacheRead, acc.cacheWrite),
                    Math.multiplyExact(acc.searches.toLong(), AnthropicProtocol.SEARCH_MICROS)) } ?: maximum
            }
            try { finishMarker(false) } catch (failure: Exception) {
                throw unavailable("Coût enregistré mais retrait du marqueur web non confirmé.", failure, true)
            }
            input += acc.inputTokens + acc.cacheRead + acc.cacheWrite; output += acc.outputTokens ?: 0; stop = acc.stopReason
            if (!ownership.current(owner) || accessRevision?.let { it() !== revision } == true || policyRevision?.let { it() !== policy } == true)
                throw CancellationException("Accès à l’Assistant en ligne révoqué.")
            webSources += acc.webSources
            val uses = acc.toolUses
            if (acc.stopReason != "tool_use" || uses.isEmpty() || tools == null) break
            if (round >= com.programmesport.AssistantToolbox.MAX_ROUNDS) throw unavailable(
                "Limite des tours d'outils atteinte ; aucun nouvel outil exécuté.", IOException("Tool round limit reached"), true)
            val toolContext = currentCoroutineContext()
            suspend fun one(id: String, name: String, args: String) = id to tools.execute(name, args) {
                toolContext.ensureActive()
                if (!ownership.current(owner) || apiKey() != key || accessRevision?.let { it() !== revision } == true || policyRevision?.let { it() !== policy } == true)
                    throw CancellationException("Accès Claude révoqué pendant les outils.")
            }
            val results = uses.map { (id, name, args) -> one(id, name, args) }
            extra = kotlinx.serialization.json.JsonArray(extra + acc.assistantMessage() + AnthropicProtocol.Accumulator.toolResults(results))
        }
        currentCoroutineContext().ensureActive()
        if (!ownership.current(owner) || accessRevision?.let { it() !== revision } == true || policyRevision?.let { it() !== policy } == true)
            throw CancellationException("Accès à l’Assistant en ligne révoqué.")
        ChatReply(visible.toString(), ChatStats(backend = "cloud:anthropic", firstTokenMs = first, totalMs = System.currentTimeMillis() - started,
            prefillTokens = input, decodeTokens = output, hitOutputLimit = stop == "max_tokens"), modelId = modelId,
            searches = webSources.distinctBy { it.second }.take(10).map { (title, url) -> "$title — $url" })
    }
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
                .take((2_000 - com.programmesport.IntentArbiter.SYSTEM.length).coerceAtLeast(0))
            try {
                mistralKey()?.let { ask(it, mistralLedger, mistral(user), true, mistralKey) }
                    ?: claudeKey()?.let { ask(it, claudeLedger, claude(user), false, claudeKey) }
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
        put("max_tokens", kotlinx.serialization.json.JsonPrimitive(50)); put("temperature", kotlinx.serialization.json.JsonPrimitive(0)); put("top_p", kotlinx.serialization.json.JsonPrimitive(1))
        put("response_format", kotlinx.serialization.json.buildJsonObject { put("type", kotlinx.serialization.json.JsonPrimitive("json_object")) })
    }.toString()

    private fun claude(user: String) = kotlinx.serialization.json.buildJsonObject {
        put("model", kotlinx.serialization.json.JsonPrimitive(AnthropicProtocol.HAIKU))
        put("system", kotlinx.serialization.json.JsonPrimitive(com.programmesport.IntentArbiter.SYSTEM))
        put("messages", kotlinx.serialization.json.buildJsonArray {
            add(kotlinx.serialization.json.buildJsonObject { put("role", kotlinx.serialization.json.JsonPrimitive("user")); put("content", kotlinx.serialization.json.JsonPrimitive(user)) })
        })
        put("max_tokens", kotlinx.serialization.json.JsonPrimitive(50))
        put("thinking", kotlinx.serialization.json.buildJsonObject { put("type", kotlinx.serialization.json.JsonPrimitive("disabled")) })
    }.toString()

    private suspend fun ask(key: String, ledger: CloudBudgetLedger, body: String, isMistral: Boolean,
                            currentKey: () -> String?): com.programmesport.IntentVerdict? {
        val model = if (isMistral) "mistral-small-latest" else AnthropicProtocol.HAIKU
        val maximum = if (isMistral) MistralProtocol.maximumCostMicros(model, body)
            else AnthropicProtocol.maximumCostMicros(model, body)
        val reservation = ledger.reserve(maximum)
        val attempt = CloudAttempt()
        var settled = false
        var connection: HttpURLConnection? = null
        try {
            currentCoroutineContext().ensureActive()
            val c = connect(URL(if (isMistral) MistralProtocol.ENDPOINT else AnthropicProtocol.ENDPOINT)).apply {
                requestMethod = "POST"; doOutput = true; connectTimeout = 4_000; readTimeout = 5_000
                instanceFollowRedirects = false
                setRequestProperty("Content-Type", "application/json")
                if (isMistral) setRequestProperty("Authorization", "Bearer $key")
                else { setRequestProperty("x-api-key", key); setRequestProperty("anthropic-version", "2023-06-01") }
            }
            connection = c
            c.outputStream.use {
                currentCoroutineContext().ensureActive()
                if (currentKey() != key) throw CancellationException("Accès à l'arbitre révoqué.")
                ledger.ensureCanTransmit(reservation, maximum)
                currentCoroutineContext().ensureActive()
                attempt.transmissionPossible = true
                it.write(body.toByteArray(Charsets.UTF_8))
            }
            currentCoroutineContext().ensureActive()
            val status = c.responseCode.also { attempt.status = it }
            if (status != 200) {
                if (!attempt.free) throw IOException("HTTP $status")
                return null
            }
            val raw = CloudResponseInputStream(c.inputStream).bufferedReader().use { it.readText() }
            val o = kotlinx.serialization.json.Json.parseToJsonElement(raw) as kotlinx.serialization.json.JsonObject
            val text = if (isMistral) MistralProtocol.parseLine("data: $raw")?.text.orEmpty()
                else (o["content"] as? kotlinx.serialization.json.JsonArray)?.joinToString("") { b ->
                    ((b as? kotlinx.serialization.json.JsonObject)?.get("text") as? kotlinx.serialization.json.JsonPrimitive)?.content.orEmpty() }.orEmpty()
            currentCoroutineContext().ensureActive()
            settleCloudReceipt(ledger, reservation, maximum) {
                val usage = o["usage"] as? kotlinx.serialization.json.JsonObject
                fun count(name: String): Int? = (usage?.get(name) as? kotlinx.serialization.json.JsonPrimitive)?.content?.toIntOrNull()
                if (isMistral) {
                    val input = count("prompt_tokens"); val output = count("completion_tokens")
                    require((input ?: 0) >= 0 && (output ?: 0) >= 0)
                    if (input != null && output != null) MistralProtocol.costMicros(model, input, output) else maximum
                } else {
                    val input = count("input_tokens"); val output = count("output_tokens")
                    val read = count("cache_read_input_tokens") ?: 0; val write = count("cache_creation_input_tokens") ?: 0
                    require((input ?: 0) >= 0 && (output ?: 0) >= 0 && read >= 0 && write >= 0)
                    if (input != null && output != null) AnthropicProtocol.costMicros(model, input, output, read, write) else maximum
                }
            }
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

}

/**
 * D-25 (IA-2) — connecteur Météo : Open-Meteo (gratuit, sans clé, basé en Europe). Seul le nom du lieu part,
 * jamais la position de la personne. Prévision quotidienne, 1 à 7 jours, en mots et en chiffres sourcés.
 */
internal class WeatherTool(private val get: (URL) -> String = { u -> (u.openConnection() as HttpURLConnection).run {
    connectTimeout = 5_000; readTimeout = 8_000; boundedText(inputStream) } }) : com.programmesport.ExternalTool {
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
internal class HealthTool(private val port: com.programmesport.AssistantHealthPort, private val zone: java.time.ZoneId = java.time.ZoneId.systemDefault(),
    private val currentZone:()->java.time.ZoneId={zone},private val now:()->java.time.Instant=java.time.Instant::now) : com.programmesport.ExternalTool {
    override fun requiresHealthAccess(arguments: kotlinx.serialization.json.JsonObject) = true
    override val spec = com.programmesport.ToolSpec("lire_sante",
        "Analyses locales prises en charge : distance courue par mois, sorties vélo récentes, évolution de la FC au repos, comparaison de 5 km et difficulté d’une séance. Pour le sommeil, le poids et les pas, utiliser lire_sante_mesures ; les autres métriques libres se consultent dans Santé.",
        kotlinx.serialization.json.buildJsonObject {
            put("type", kotlinx.serialization.json.JsonPrimitive("object"))
            put("properties", kotlinx.serialization.json.buildJsonObject {
                put("question", kotlinx.serialization.json.buildJsonObject { put("type", kotlinx.serialization.json.JsonPrimitive("string")); put("description", kotlinx.serialization.json.JsonPrimitive("La question prise en charge et la période, par ex. « comment a évolué ma FC au repos ce mois ? »")) })
            })
            put("required", kotlinx.serialization.json.buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive("question")) })
        })

    override suspend fun run(arguments: kotlinx.serialization.json.JsonObject): com.programmesport.ToolOutput {
        val q = (arguments["question"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.take(500) ?: return com.programmesport.ToolOutput("Question manquante.")
        val activeZone=currentZone()
        val scope = com.programmesport.AssistantHealthRequests.parse(q, now(), activeZone)
            ?: return com.programmesport.ToolOutput("Cette demande n’est pas prise en charge par ce connecteur. Consulte la mesure et sa période dans Santé ; je peux lire la distance courue par mois, les sorties vélo récentes, l’évolution de la FC au repos, comparer des 5 km ou examiner la difficulté d’une séance.")
        val answer = port.read(scope)
        if(currentZone()!=activeZone)return com.programmesport.ToolOutput("Le fuseau a changé pendant la lecture. Réessaie pour relire les faits sur les bons jours civils ; aucun chiffre transmis.")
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
    /** La position du téléphone, seulement si la localisation est déjà autorisée ; jamais envoyée au modèle. */
    private val locate: suspend () -> com.programmesport.GeoPoint? = { null },
    /** Allure habituelle de la personne pour une pratique (journal local), ou null si trop peu de sorties. */
    private val personalPace: (String) -> com.programmesport.PersonalPace.Reading? = { null },
    /** Recherche d'un lieu nommé autour d'un point (géocodeur IGN, index des lieux). */
    private val searchNear: suspend (String, com.programmesport.GeoPoint) -> List<com.programmesport.PlaceResult> = { _, _ -> emptyList() },
    /** Étapes génériques (point d'eau, boulangerie…) : lieux OpenStreetMap d'une catégorie, dans une boîte autour du départ. */
    private val osmNear: suspend (com.programmesport.OsmPlaces.Category, com.programmesport.OsmPlaces.Box) -> com.programmesport.OsmPlaces.Parse? = { _, _ -> null },
    private val timeoutMs: Long = 45_000,
    private val now: () -> java.time.ZonedDateTime = { java.time.ZonedDateTime.now() },
    /** Un lieu nommé dans un pays donné (ISO alpha-2), avec son pays ; null s'il n'existe pas dans ce pays. */
    private val geocodeIn: (suspend (String, String) -> Pair<String, com.programmesport.GeoPoint>?)? = null,
    /** Revêtement et éclairage d'un tracé d'après la base locale « Données détaillées » ; null hors couverture. */
    private val surfaceOf: (List<com.programmesport.GeoPoint>) -> com.programmesport.osmdata.RouteSurfaceReading? = { null },
) : com.programmesport.ExternalTool {
    override val spec = com.programmesport.ToolSpec("calculer_itineraire",
        "Calcule de vrais parcours (IGN, OpenStreetMap) et les montre sur la carte d'Explorer. Départ : un lieu nommé, ou « ma position » " +
            "(position du téléphone si la localisation est autorisée). Longueur : distance OU durée. Étapes : des lieux à traverser dans l'ordre " +
            "(« Calanque de Sugiton », « boulangerie », « point d'eau », « toilettes », « point de vue », « plage »…), cherchés près du départ : un nom propre par le géocodeur IGN, une catégorie dans OpenStreetMap ; choisis-les avec tes connaissances ou la " +
            "recherche web quand la personne veut des coins remarquables. Rend les propositions, les étapes trouvées ou non, et une carte à ouvrir. " +
            "Avec nouveaute=true, les boucles privilégient des rues jamais parcourues d'après les traces enregistrées, et chaque proposition indique « X % de rues nouvelles ».",
        kotlinx.serialization.json.buildJsonObject {
            fun prop(type: String, d: String, enum: List<String>? = null) = kotlinx.serialization.json.buildJsonObject {
                put("type", kotlinx.serialization.json.JsonPrimitive(type)); put("description", kotlinx.serialization.json.JsonPrimitive(d))
                enum?.let { e -> put("enum", kotlinx.serialization.json.buildJsonArray { e.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } }) }
                if (type == "array") put("items", kotlinx.serialization.json.buildJsonObject { put("type", kotlinx.serialization.json.JsonPrimitive("string")) })
            }
            put("type", kotlinx.serialization.json.JsonPrimitive("object"))
            put("properties", kotlinx.serialization.json.buildJsonObject {
                put("depart", prop("string", "Lieu de départ nommé, ou « ma position »"))
                put("distance_km", prop("number", "Distance voulue en km"))
                put("duree_min", prop("number", "Durée voulue en minutes, si la personne donne un temps plutôt qu'une distance"))
                put("denivele_m", prop("number", "Dénivelé positif souhaité en mètres, si demandé"))
                put("pratique", prop("string", "Pratique", listOf("course", "trail", "marche", "randonnee", "velo")))
                put("etapes", prop("array", "Lieux à traverser dans l'ordre (au plus 6), seulement si la personne en veut"))
                put("retour", prop("string", "Revenir au départ (boucle) ou finir à la dernière étape", listOf("boucle", "aller_simple")))
                put("arrivee", prop("string", "Lieu d'arrivée nommé pour un trajet d'un point à un autre (aller simple), en France ou à l'étranger"))
                put("pays", prop("string", "Code pays ISO à 2 lettres où doit se trouver l'arrivée (BE, DE…), si la personne le précise : l'arrivée est vérifiée dans ce pays"))
                put("nouveaute", prop("boolean", "true pour privilégier des rues jamais parcourues"))
                put("sans_bitume", prop("boolean", "true pour privilégier les chemins, sentiers et pistes non revêtus (classe les propositions selon la part sans bitume ; données détaillées téléchargées seulement)"))
                put("eclaire", prop("boolean", "true pour privilégier les chemins éclairés (sortie de nuit ; données détaillées téléchargées seulement)"))
            })
            put("required", kotlinx.serialization.json.buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive("depart")) })
        })

    override suspend fun run(arguments: kotlinx.serialization.json.JsonObject): com.programmesport.ToolOutput {
        fun s(k: String) = (arguments[k] as? kotlinx.serialization.json.JsonPrimitive)?.content?.trim()?.takeIf { it.isNotEmpty() }
        val pratique = s("pratique") ?: "course"
        val travel = when (pratique) { "marche", "randonnee" -> com.programmesport.TravelMode.WALK; "velo" -> com.programmesport.TravelMode.BIKE; else -> com.programmesport.TravelMode.RUN }
        val minutes = s("duree_min")?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it in 10.0..720.0 }
        val km = s("distance_km")?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it in 1.0..200.0 }
            ?: minutes?.let { m -> personalPace(pratique)?.let { m / 60.0 * it.kmh } ?: RouteComposition.kmForDuration(m, pratique) }
        // Recette 19/11 : une durée se convertit avec l'allure habituelle de la personne quand le journal la connaît.
        val paceNote = if (minutes != null && s("distance_km") == null) personalPace(pratique)?.let { p ->
            "\nDistance calculée sur ton allure habituelle (${if (pratique == "velo") "${"%.1f".format(java.util.Locale.FRANCE, p.kmh)} km/h" else com.programmesport.PaceFormat.perKm(3600.0 / p.kmh)}, ${p.samples} sorties récentes)."
        } ?: "\nPas d'allure personnelle fiable (moins de 3 sorties comparables, ou aucune depuis 45 jours) : distance estimée sur une allure moyenne pour cette pratique ; dis-le à la personne." else ""
        val wanted = (arguments["etapes"] as? kotlinx.serialization.json.JsonArray).orEmpty()
            .mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.content?.trim()?.takeIf { n -> n.length in 3..120 } }.distinct().take(6)
        val arrival = s("arrivee")?.take(80)
        if (km == null && wanted.isEmpty() && arrival == null) return com.programmesport.ToolOutput("Indique une distance (1 à 200 km), une durée, des étapes ou une arrivée.")
        val place = s("depart")?.take(80) ?: "ma position"
        val (name, origin) = if (RouteComposition.meansHere(place)) {
            val located = runCatching { locate() }
            val here = located.getOrNull()
                ?: return com.programmesport.ToolOutput("Position du téléphone indisponible (${located.exceptionOrNull()?.message ?: "localisation non autorisée ou pas de signal"}). Demande un lieu de départ.")
            "ta position" to here
        } else geocode(place) ?: return com.programmesport.ToolOutput("Lieu introuvable : « $place ».")
        val ascent = s("denivele_m")?.toDoubleOrNull()?.takeIf { it in 0.0..5000.0 }
        val mode = if (pratique == "trail" || pratique == "randonnee") com.programmesport.RunMode.TRAIL else com.programmesport.RunMode.EASY

        val found = mutableListOf<com.programmesport.RouteWaypoint>(); val missing = mutableListOf<String>(); val notes = mutableListOf<String>()
        val radiusM = RouteComposition.searchRadiusM(km)
        var osmUsed = false
        for ((i, stop) in wanted.withIndex()) {
            val previous = found.lastOrNull()?.point ?: origin
            val category = com.programmesport.OsmPlaces.category(stop)
            if (category != null) {
                // Une étape générique : OpenStreetMap, jamais un nom deviné. Un échec ne place aucun lieu.
                val box = (com.programmesport.OsmPlaces.around(origin, radiusM) as? com.programmesport.OsmPlaces.BoxDecision.Ready)?.box
                val parse = box?.let { runCatching { osmNear(category, it) }.getOrNull() }
                osmUsed = osmUsed || parse != null
                val place = parse?.places.orEmpty()
                    .map { it to com.programmesport.GeoPoint(it.lat, it.lon) }
                    .filter { (_, p) -> com.programmesport.RouteMath.distance(origin, p) <= radiusM && found.none { w -> com.programmesport.RouteMath.distance(w.point, p) < 30 } }
                    .sortedWith(compareBy({ (pl, _) -> if (pl.waterFr.startsWith("Potabilité indiquée")) 0 else 1 }, { (_, p) -> com.programmesport.RouteMath.distance(previous, p) }))
                    .firstOrNull()
                if (place == null) missing += stop + if (parse?.failed == true) " (recherche OpenStreetMap indisponible)" else ""
                else {
                    found += com.programmesport.RouteWaypoint("etape-$i", "${category.label} · ${place.first.name}".take(200), place.second)
                    if (category == com.programmesport.OsmPlaces.Category.WATER) notes += "${place.first.name} : ${place.first.waterFr.ifBlank { "Potabilité inconnue." }}"
                }
                continue
            }
            val near = runCatching { searchNear(stop, origin) }.getOrDefault(emptyList())
                .filter { it.point.valid() && com.programmesport.RouteMath.distance(origin, it.point) <= radiusM }
                .minByOrNull { com.programmesport.RouteMath.distance(previous, it.point) }
            if (near == null) missing += stop else found += com.programmesport.RouteWaypoint("etape-$i", near.label.take(200), near.point)
        }
        if (wanted.isNotEmpty() && found.isEmpty()) return com.programmesport.ToolOutput(
            "Aucune des étapes n'a été trouvée à moins de ${radiusM / 1000} km de $name : ${missing.joinToString(", ")}. Propose d'autres noms ou un parcours sans étapes.")
        if (arrival != null) {
            val country = s("pays")?.uppercase()?.takeIf { Regex("^[A-Z]{2}$").matches(it) }
            val end = if (RouteComposition.meansHere(arrival)) runCatching { locate() }.getOrNull()?.let { "ta position" to it }
                else if (country != null && geocodeIn != null) runCatching { geocodeIn!!.invoke(arrival, country) }.getOrNull()
                    ?: return com.programmesport.ToolOutput("« $arrival » n'existe pas en $country d'après le géocodeur (il peut s'agir d'un lieu d'un autre pays). " +
                        "Cherche un lieu de ce pays avec trouver_lieux (catégorie village, pays $country), puis recalcule.")
                else geocode(arrival)
            if (end == null) return com.programmesport.ToolOutput("Lieu d'arrivée introuvable : « $arrival ».")
            if (com.programmesport.RouteMath.distance(found.lastOrNull()?.point ?: origin, end.second) > 150_000) return com.programmesport.ToolOutput(
                "Plus de 150 km à vol d'oiseau jusqu'à ${end.first} : c'est un trajet de plusieurs jours. Utilise preparer_trek (départ, arrivée, pratique) pour le découper en étapes.")
            found += com.programmesport.RouteWaypoint("arrivee", end.first.take(200), end.second)
        }
        val loop = arrival == null && s("retour") != "aller_simple"
        val request = if (found.isEmpty()) com.programmesport.RouteRequest(origin, mode = mode, distanceM = km!! * 1000, desiredAscentM = ascent, travel = travel)
            else com.programmesport.RouteRequest(origin, mode = mode, desiredAscentM = ascent, travel = travel,
                shape = if (loop) com.programmesport.RouteShape.CIRCUIT else com.programmesport.RouteShape.ORDERED, waypoints = found)
        // nouveaute=true : « Découvrir » pour ce calcul seulement ; absent : le choix du planificateur (« Mes classiques » par défaut).
        val novelty = (arguments["nouveaute"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.trim()?.lowercase()
            ?.let { it == "true" || it == "oui" }
        controller.calculate(request, if (novelty == true) RouteNoveltyHistory.DISCOVER_PREFERENCE else if (novelty == false) 0.0 else null)
        val done = kotlinx.coroutines.withTimeoutOrNull(timeoutMs) {
            controller.state.first { !it.loading && (it.routes.isNotEmpty() || it.error != null) }
        } ?: return com.programmesport.ToolOutput("Le calcul prend plus de temps que prévu ; les parcours apparaîtront dans Explorer.",
            listOf(com.programmesport.AssistantAction(com.programmesport.AssistantActions.OPEN_ROUTES, "Voir sur la carte")))
        if (done.routes.isEmpty()) return com.programmesport.ToolOutput("Aucun parcours trouvé : ${done.error ?: "raison inconnue"}.")
        // Filtres « sans bitume » et « éclairé » : la base locale mesure chaque variante, on classe, on ne cache rien.
        val wantUnpaved = (arguments["sans_bitume"] as? kotlinx.serialization.json.JsonPrimitive)?.content == "true"
        val wantLit = (arguments["eclaire"] as? kotlinx.serialization.json.JsonPrimitive)?.content == "true"
        val surfaces = if (wantUnpaved || wantLit) done.routes.take(6).associate { r -> r.id to runCatching { surfaceOf(r.points) }.getOrNull() } else emptyMap()
        val routes = if (surfaces.isEmpty()) done.routes else SurfaceRanking.order(done.routes, surfaces, wantUnpaved, wantLit)
        val surfaceNote = if (surfaces.isEmpty()) "" else SurfaceRanking.footnoteFr(surfaces.values, wantUnpaved, wantLit)
        val lines = routes.take(3).mapIndexed { i, r ->
            "${i + 1}. ${"%.1f".format(java.util.Locale.FRANCE, r.distanceM / 1000)} km" + (r.ascentM?.let { " · D+ ${it.toInt()} m" } ?: "") +
                (r.trailShare?.let { " · sentier ${(it * 100).toInt()} %" } ?: "") +
                (if (surfaces.isEmpty()) "" else " · " + SurfaceRanking.noteFr(surfaces[r.id], wantUnpaved, wantLit)) +
                " · environ ${com.programmesport.PaceFormat.duration(RouteComposition.minutesFor(r.distanceM / 1000, pratique, r.durationEstimateSeconds) * 60L)}" +
                // « X % de rues nouvelles » : un pourcentage, jamais de coordonnées.
                (done.noveltyReadings[r.id]?.let { " · ${RouteNoveltyHistory.label(it)}" } ?: "") + " · source ${r.source}"
        }
        val noveltyNote = if (novelty == true && loopRequested(request) && done.noveltyReadings.isEmpty())
            "\nNouveauté non évaluée : aucune trace enregistrée exploitable sur cet appareil. Dis-le simplement à la personne." else ""
        val stops = if (found.isEmpty()) "" else "\nÉtapes, dans l'ordre : " + found.joinToString(" → ") { it.label } + (if (loop) " → retour au départ" else "") +
            (if (missing.isEmpty()) "" else "\nÉtapes non trouvées près du départ : " + missing.joinToString(", ")) +
            (if (notes.isEmpty()) "" else "\nEau : " + notes.joinToString(" ; ")) +
            (if (osmUsed) "\nLieux : ${com.programmesport.OsmPlaces.LICENCE}." else "")
        val target = when { minutes != null -> "\nDemandé : ${minutes.toInt()} min (≈ ${"%.1f".format(java.util.Locale.FRANCE, km)} km). Compare et dis-le si l'écart est grand."
            km != null && found.isNotEmpty() -> "\nDemandé : ${"%.1f".format(java.util.Locale.FRANCE, km)} km. Compare et dis-le si l'écart est grand."
            else -> "" }
        routes.take(3).forEach { AssistantRouteMemory.keepGeometry(it.id, it.points) }
        val structured = routes.take(3).map { r -> com.programmesport.RouteProposal(r.id, r.name, r.distanceM, r.ascentM,
            RouteComposition.minutesFor(r.distanceM / 1000, pratique, r.durationEstimateSeconds),
            mapOf("course" to "Course","trail" to "Trail","marche" to "Marche","randonnee" to "Randonnée","velo" to "Vélo")[pratique], com.programmesport.RouteProposal.reduce(r.points)) }
        val vigilance = longOutingVigilance(routes.first(), structured.first().durationMin ?: 0)
        val structuredWarned = if (vigilance.isEmpty()) structured else listOf(structured.first().copy(warningsFr = vigilance)) + structured.drop(1)
        return com.programmesport.ToolOutput("Parcours calculés depuis $name (${routes.size} proposition(s), non enregistrés) :\n" + lines.joinToString("\n") + stops + target + paceNote +
            noveltyNote + (if (vigilance.isEmpty()) "" else "\nVigilance (proposition 1, plus de 3 h) : " + vigilance.joinToString(" ")) + surfaceNote,
            listOf(com.programmesport.AssistantAction(com.programmesport.AssistantActions.OPEN_ROUTES, "Voir les parcours sur la carte")), routes = structuredWarned)
    }

    /** La nouveauté ne s'applique qu'aux boucles générées (distance sans étape ni arrivée). */
    private fun loopRequested(request: com.programmesport.RouteRequest) = request.shape == com.programmesport.RouteShape.GENERATED_LOOP && request.venue == null

    /** Sortie de plus de 3 h : eau le long du tracé (OpenStreetMap) et marge avant la nuit pour un départ maintenant. */
    private suspend fun longOutingVigilance(route: com.programmesport.RunningRoute, minutes: Int): List<String> {
        if (minutes <= 180 || route.points.size < 2) return emptyList()
        val box = (com.programmesport.OsmPlaces.decide(route.points) as? com.programmesport.OsmPlaces.BoxDecision.Ready)?.box
        val parse = box?.let { runCatching { osmNear(com.programmesport.OsmPlaces.Category.WATER, it) }.getOrNull() }
        val waters = parse?.takeIf { !it.failed }?.places?.map { com.programmesport.GeoPoint(it.lat, it.lon) }
        val stage = com.programmesport.TrekPlanning.stage(1, route.points)
        val start = now()
        val margin = com.programmesport.OutingPrep.sun(start.toLocalDate(), route.points.first(), start.zone)
            ?.let { com.programmesport.OutingPrep.daylightMarginMinutes(start, minutes, it) }
        // L'hébergement n'a pas de sens pour une sortie à la journée : seules l'eau, le relief et la nuit sont dites.
        return com.programmesport.TrekPlanning.warnings(stage, minutes, null, true, waters, margin).drop(1)
            .map { it.replace("(départ 8 h)", "(départ maintenant)").replace(", départ 8 h)", ", départ maintenant)") }
    }
}

/**
 * IA-6 — préparer une sortie sur le parcours affiché dans Explorer (ou le dernier calculé) : lumière, météo heure par
 * heure sur la durée, points d'eau près du tracé. Les calculs sont ceux d'[com.programmesport.OutingPrep] ; rien n'est écrit.
 */
internal class OutingTool(
    private val controller: RouteController,
    private val water: suspend (com.programmesport.OsmPlaces.Box) -> com.programmesport.OsmPlaces.Parse? = { null },
    private val get: suspend (String) -> String? = { null },
    private val zone: java.time.ZoneId = java.time.ZoneId.systemDefault(),
    private val now: () -> java.time.ZonedDateTime = { java.time.ZonedDateTime.now(zone) },
) : com.programmesport.ExternalTool {
    override val spec = com.programmesport.ToolSpec("preparer_sortie",
        "Prépare la sortie sur le parcours affiché dans Explorer ou le dernier calculé : distance, dénivelé, durée estimée, " +
            "lever et coucher du soleil avec la marge avant la nuit, météo heure par heure pendant la sortie, points d'eau près du tracé.",
        kotlinx.serialization.json.buildJsonObject {
            put("type", kotlinx.serialization.json.JsonPrimitive("object"))
            put("properties", kotlinx.serialization.json.buildJsonObject {
                put("depart", kotlinx.serialization.json.buildJsonObject { put("type", kotlinx.serialization.json.JsonPrimitive("string"))
                    put("description", kotlinx.serialization.json.JsonPrimitive("Heure de départ HH:MM (aujourd'hui, ou demain si l'heure est passée) ; maintenant si absent")) })
                put("duree_min", kotlinx.serialization.json.buildJsonObject { put("type", kotlinx.serialization.json.JsonPrimitive("number"))
                    put("description", kotlinx.serialization.json.JsonPrimitive("Durée prévue en minutes, si la personne la donne ; sinon l'estimation du parcours")) })
            })
        })

    override suspend fun run(arguments: kotlinx.serialization.json.JsonObject): com.programmesport.ToolOutput {
        val state = controller.state.value
        val route = state.selected ?: state.routes.firstOrNull()
            ?: return com.programmesport.ToolOutput("Aucun parcours affiché dans Explorer : calcule-en un d'abord (calculer_itineraire), ou ouvre un parcours enregistré.")
        fun s(k: String) = (arguments[k] as? kotlinx.serialization.json.JsonPrimitive)?.content?.trim()?.takeIf { it.isNotEmpty() }
        val current = now()
        val start = s("depart")?.let { runCatching { java.time.LocalTime.parse(it.replace('h', ':').let { t -> if (t.endsWith(":")) t + "00" else t }.padStart(5, '0')) }.getOrNull() }
            ?.let { t -> current.with(t).let { if (it.isBefore(current.minusMinutes(30))) it.plusDays(1) else it } } ?: current
        val minutes = s("duree_min")?.toDoubleOrNull()?.toInt()?.takeIf { it in 10..1440 }
            ?: route.durationEstimateSeconds?.let { it / 60 }
            ?: RouteComposition.minutesFor(route.distanceM / 1000, when (route.travel) { com.programmesport.TravelMode.WALK -> "randonnee"; com.programmesport.TravelMode.BIKE -> "velo"; else -> "course" }, null)
        val origin = route.points.firstOrNull() ?: route.origin
        val lines = mutableListOf<String>()
        lines += "Parcours « ${route.name.take(80)} » : ${"%.1f".format(java.util.Locale.FRANCE, route.distanceM / 1000)} km" +
            (route.ascentM?.let { " · D+ ${it.toInt()} m" } ?: "") + " · environ $minutes min · source ${route.source}."
        val hm = java.time.format.DateTimeFormatter.ofPattern("HH:mm")
        val sun = com.programmesport.OutingPrep.sun(start.toLocalDate(), origin, zone)
        lines += if (sun == null) "Lumière : pas de lever ni de coucher du soleil ce jour-là à cette latitude." else {
            val margin = com.programmesport.OutingPrep.daylightMarginMinutes(start, minutes, sun)
            "Départ ${hm.format(start)}${if (start.toLocalDate() != current.toLocalDate()) " (demain)" else ""}, retour estimé ${hm.format(start.plusMinutes(minutes.toLong()))}. " +
                "Lever ${hm.format(sun.sunrise)}, coucher ${hm.format(sun.sunset)}. " +
                when { margin >= 30 -> "Retour avant la nuit, avec $margin min de marge."
                    margin >= 0 -> "Retour juste avant la nuit ($margin min de marge) : prends une lampe."
                    else -> "Retour estimé ${-margin} min après le coucher du soleil : lampe frontale indispensable, ou pars plus tôt." } +
                (if (start.isBefore(sun.sunrise)) " Départ avant le lever du soleil." else "")
        }
        val hours = runCatching { get(com.programmesport.OutingPrep.hourlyUrl(origin)) }.getOrNull()?.let(com.programmesport.OutingPrep::parseHourly).orEmpty()
        lines += com.programmesport.OutingPrep.weatherFr(com.programmesport.OutingPrep.window(hours, start.toLocalDateTime(), minutes))
        val box = (com.programmesport.OsmPlaces.decide(route.points.ifEmpty { listOf(origin) }) as? com.programmesport.OsmPlaces.BoxDecision.Ready)?.box
        lines += if (box == null) "Points d'eau : parcours trop étendu pour une recherche OpenStreetMap ; prévois ton eau."
            else { val parse = runCatching { water(box) }.getOrNull()
                com.programmesport.OutingPrep.waterFr(com.programmesport.OutingPrep.waterAlong(route.points, parse?.places.orEmpty()), parse == null || parse.failed) }
        return com.programmesport.ToolOutput(lines.joinToString("\n"),
            listOf(com.programmesport.AssistantAction(com.programmesport.AssistantActions.OPEN_ROUTES, "Voir le parcours sur la carte")))
    }
}

/**
 * IA-6 — commenter une sortie enregistrée : la trace mesurée, lue sur le téléphone ([com.programmesport.outing.TraceCommentary]).
 * Seuls les faits calculés partent au modèle, jamais une position.
 */
internal class TraceTool(private val store: () -> com.programmesport.outing.OutingStore?,
                         private val zone: java.time.ZoneId = java.time.ZoneId.systemDefault()) : com.programmesport.ExternalTool {
    override fun requiresHealthAccess(arguments: kotlinx.serialization.json.JsonObject) = true
    override val spec = com.programmesport.ToolSpec("commenter_sortie",
        "Analyse une sortie enregistrée avec le GPS de l'application (la dernière par défaut, ou celle d'une date) : allure par kilomètre, " +
            "kilomètres les plus rapides et les plus lents, première et seconde moitié, dénivelé mesuré, prévu contre réalisé, coupures.",
        kotlinx.serialization.json.buildJsonObject {
            put("type", kotlinx.serialization.json.JsonPrimitive("object"))
            put("properties", kotlinx.serialization.json.buildJsonObject {
                put("date", kotlinx.serialization.json.buildJsonObject { put("type", kotlinx.serialization.json.JsonPrimitive("string"))
                    put("description", kotlinx.serialization.json.JsonPrimitive("Date de la sortie AAAA-MM-JJ ; la dernière sortie si absent")) })
            })
        })

    override suspend fun run(arguments: kotlinx.serialization.json.JsonObject): com.programmesport.ToolOutput = withContext(Dispatchers.IO) {
        val outings = store() ?: return@withContext com.programmesport.ToolOutput("Enregistrements de sorties indisponibles sur cet appareil.")
        val wanted = (arguments["date"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.let { runCatching { java.time.LocalDate.parse(it.trim()) }.getOrNull() }
        val dated = outings.ids().mapNotNull { id ->
            runCatching { val samples = outings.readJournal(id); samples.firstOrNull()?.let { Triple(id, it.timeMs, samples) } }.getOrNull()
        }.sortedByDescending { it.second }
        val pick = (if (wanted == null) dated.firstOrNull() else dated.firstOrNull { java.time.Instant.ofEpochMilli(it.second).atZone(zone).toLocalDate() == wanted })
            ?: return@withContext com.programmesport.ToolOutput(if (wanted == null) "Aucune sortie enregistrée avec le GPS de l'application." else "Aucune sortie enregistrée le $wanted.")
        val (id, start, samples) = pick
        val meta = runCatching { outings.metadata(id) }.getOrNull()
        val facts = com.programmesport.outing.TraceCommentary.facts(samples, runCatching { outings.readMarks(id) }.getOrDefault(emptyList()), meta?.plannedM)
            ?: return@withContext com.programmesport.ToolOutput("La trace de cette sortie ne contient aucun tronçon mesurable.")
        val day = java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM 'à' HH:mm", java.util.Locale.FRENCH).format(java.time.Instant.ofEpochMilli(start).atZone(zone))
        com.programmesport.ToolOutput("Sortie « ${meta?.title?.take(60) ?: "sans titre"} » (${meta?.kind?.name?.lowercase() ?: "type inconnu"}), $day — trace mesurée par le téléphone :\n" +
            com.programmesport.outing.TraceCommentary.linesFr(facts).joinToString("\n"))
    }
}

/**
 * Mode fantôme pour l'assistant : compare la dernière sortie enregistrée à la plus récente sortie PRÉCÉDENTE sur le même
 * parcours (au moins 80 % des points à moins de 50 m l'un de l'autre, dans les deux sens). Lecture seule, sur le téléphone ;
 * seuls des durées, des distances et des numéros de kilomètre partent au modèle, jamais une position ([TraceComparison]).
 */
internal class CompareOutingTool(private val store: () -> com.programmesport.outing.OutingStore?,
                                 private val zone: java.time.ZoneId = java.time.ZoneId.systemDefault()) : com.programmesport.ExternalTool {
    override fun requiresHealthAccess(arguments: kotlinx.serialization.json.JsonObject) = true
    override val spec = com.programmesport.ToolSpec("comparer_sortie",
        "Compare la dernière sortie enregistrée avec le GPS de l'application à une sortie précédente sur le même parcours " +
            "(traces dont 80 % des points sont à moins de 50 m l'une de l'autre) : écart total de temps, kilomètre le plus rapide et le plus lent, " +
            "écart par kilomètre. Utile pour « suis-je plus rapide que la dernière fois ? ». Ne rend jamais de coordonnées.",
        kotlinx.serialization.json.buildJsonObject {
            put("type", kotlinx.serialization.json.JsonPrimitive("object"))
            put("properties", kotlinx.serialization.json.buildJsonObject {})
        })

    override suspend fun run(arguments: kotlinx.serialization.json.JsonObject): com.programmesport.ToolOutput = withContext(Dispatchers.IO) {
        val outings = store() ?: return@withContext com.programmesport.ToolOutput("Enregistrements de sorties indisponibles sur cet appareil.")
        val read = outings.ids().mapNotNull { id ->
            runCatching {
                val samples = outings.readJournal(id)
                val first = samples.firstOrNull() ?: return@runCatching null
                com.programmesport.outing.TraceComparison.Outing(outings.metadata(id)?.title?.take(60), first.timeMs, samples,
                    runCatching { outings.readMarks(id) }.getOrDefault(emptyList()))
            }.getOrNull()
        }.sortedByDescending { it.startMs }
        val latest = read.firstOrNull() ?: return@withContext com.programmesport.ToolOutput("Aucune sortie enregistrée avec le GPS de l'application.")
        val latestPoints = com.programmesport.outing.TraceComparison.points(latest.samples, latest.marks)
        if (latestPoints.size < 5) return@withContext com.programmesport.ToolOutput("La trace de la dernière sortie ne contient aucun tronçon mesurable.")
        val previous = read.drop(1).firstOrNull { other ->
            com.programmesport.outing.TraceComparison.sameRoute(latestPoints, com.programmesport.outing.TraceComparison.points(other.samples, other.marks))
        } ?: return@withContext com.programmesport.ToolOutput(
            "Aucune sortie précédente sur le même parcours que la dernière (au moins 80 % des points à moins de 50 m l'un de l'autre).")
        val result = com.programmesport.outing.TraceComparison.compare(latest, previous)
            ?: return@withContext com.programmesport.ToolOutput("L'une des deux traces ne contient aucun tronçon mesurable.")
        fun label(o: com.programmesport.outing.TraceComparison.Outing) =
            "« ${o.title ?: "sans titre"} », " + java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", java.util.Locale.FRENCH)
                .format(java.time.Instant.ofEpochMilli(o.startMs).atZone(zone))
        com.programmesport.ToolOutput("Comparaison de sorties — traces mesurées par le téléphone :\n" +
            com.programmesport.outing.TraceComparison.linesFr(result, label(latest), label(previous)).joinToString("\n"))
    }
}

/**
 * Classement des variantes d'un itinéraire selon le revêtement et l'éclairage mesurés sur la base locale « Données détaillées ».
 * Pur et testé. Une variante dont la surface n'est pas assez connue passe après celles qui la connaissent : on ne l'écarte pas
 * (elle reste proposée), on ne lui prête pas non plus un pourcentage inventé.
 */
internal object SurfaceRanking {
    /** En dessous, la surface n'est connue que sur moins d'un tiers du tracé : le pourcentage serait trompeur. */
    const val MIN_KNOWN = 0.34

    private fun score(r: com.programmesport.osmdata.RouteSurfaceReading?, unpaved: Boolean, lit: Boolean): Double {
        if (r == null) return -1.0
        var total = 0.0; var any = false
        val u = r.unpavedShare; val l = r.litShare
        if (unpaved && r.knownSurfaceShare >= MIN_KNOWN && u != null) { total += u; any = true }
        if (lit && l != null) { total += l; any = true }
        return if (any) total else -1.0
    }

    fun order(routes: List<com.programmesport.RunningRoute>, readings: Map<String, com.programmesport.osmdata.RouteSurfaceReading?>,
        unpaved: Boolean, lit: Boolean): List<com.programmesport.RunningRoute> {
        val head = routes.take(6); val rest = routes.drop(6)
        return head.sortedByDescending { score(readings[it.id], unpaved, lit) } + rest // tri stable : à égalité, l'ordre d'origine
    }

    private fun pct(x: Double) = "${Math.round(x * 100)} %"

    fun noteFr(r: com.programmesport.osmdata.RouteSurfaceReading?, unpaved: Boolean, lit: Boolean): String {
        if (r == null) return "revêtement non évalué (aucune région téléchargée ne couvre ce tracé)"
        val parts = ArrayList<String>()
        val u = r.unpavedShare; val l = r.litShare
        if (unpaved) parts += if (u != null && r.knownSurfaceShare >= MIN_KNOWN)
            pct(u) + " sans bitume" + (if (r.knownSurfaceShare < 0.6) " (surface connue sur ${pct(r.knownSurfaceShare)} du tracé)" else "")
            else "revêtement mal connu sur ce tracé"
        if (lit) parts += if (l != null) pct(l) + " éclairé" else "éclairage inconnu sur ce tracé"
        return parts.joinToString(" · ")
    }

    fun footnoteFr(readings: Collection<com.programmesport.osmdata.RouteSurfaceReading?>, unpaved: Boolean, lit: Boolean): String =
        if (readings.all { it == null }) "\nRevêtement et éclairage : non évalués, aucune région téléchargée ne couvre ce parcours (Cartes téléchargées → Données détaillées). Ne dis pas qu'il est sans bitume ou éclairé."
        else "\nClassement ${listOfNotNull("sans bitume".takeIf { unpaved }, "éclairé".takeIf { lit }).joinToString(" et ")} : mesuré sur la base locale OpenStreetMap (ODbL), seulement là où la surface est renseignée ; " +
            "les propositions sans mesure passent après les autres."
}

/** Les règles chiffrées de l'itinéraire composé, pures et testées (DIRECTION-IA §10). */
internal object RouteComposition {
    /** Vitesses prudentes, en km/h, pour convertir une durée en distance (randonnée : 4 km/h hors pauses). */
    private val SPEED = mapOf("course" to 10.0, "trail" to 8.0, "marche" to 4.5, "randonnee" to 4.0, "velo" to 18.0)
    fun kmForDuration(minutes: Double, pratique: String): Double = minutes / 60.0 * (SPEED[pratique] ?: 10.0)
    fun minutesFor(km: Double, pratique: String, estimateSeconds: Int?): Int =
        if (pratique == "marche" || pratique == "randonnee" || estimateSeconds == null) (km / (SPEED[pratique] ?: 10.0) * 60).toInt() else estimateSeconds / 60
    /** Les étapes sont cherchées à mi-distance au plus du départ (entre 2 et 15 km). */
    fun searchRadiusM(km: Double?): Int = ((km ?: 10.0) * 500).coerceIn(2000.0, 15000.0).toInt()
    fun meansHere(place: String): Boolean = Regex("""(?i)^\s*(ma position|ici|position actuelle|autour de moi|l[àa] o[uù] je suis|depuis ici|ma localisation)\s*$""").matches(place)
}

/** Une position récente du téléphone, seulement si la localisation est déjà autorisée. Aucune demande d'autorisation ici. */
@android.annotation.SuppressLint("MissingPermission")
internal suspend fun currentPosition(context: Context): com.programmesport.GeoPoint? {
    val granted = listOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION)
        .any { context.checkSelfPermission(it) == android.content.pm.PackageManager.PERMISSION_GRANTED }
    if (!granted) return null
    val manager = context.getSystemService(android.location.LocationManager::class.java) ?: return null
    val providers = listOf(android.location.LocationManager.FUSED_PROVIDER, android.location.LocationManager.GPS_PROVIDER, android.location.LocationManager.NETWORK_PROVIDER)
        .filter { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }
    val recent = providers.mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
        .filter { System.currentTimeMillis() - it.time < 10 * 60_000L }.maxByOrNull { it.time }
    val location = recent ?: providers.firstOrNull()?.let { provider ->
        kotlinx.coroutines.withTimeoutOrNull(12_000) {
            kotlinx.coroutines.suspendCancellableCoroutine<android.location.Location?> { cont ->
                val signal = android.os.CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                runCatching { manager.getCurrentLocation(provider, signal, context.mainExecutor) { cont.resumeWith(Result.success(it)) } }
                    .onFailure { if (cont.isActive) cont.resumeWith(Result.success(null)) }
            }
        }
    } ?: return null
    return com.programmesport.GeoPoint(location.latitude, location.longitude).takeIf { it.valid() }
}

/** Géocodage d'un lieu nommé par Open-Meteo (gratuit, sans clé). */
internal suspend fun openMeteoGeocode(place: String): Pair<String, com.programmesport.GeoPoint>? = withContext(Dispatchers.IO) {
    runCatching {
        val raw = (URL("https://geocoding-api.open-meteo.com/v1/search?count=1&language=fr&name=" + java.net.URLEncoder.encode(place, "UTF-8"))
            .openConnection() as HttpURLConnection).run { connectTimeout = 5_000; readTimeout = 8_000; boundedText(inputStream) }
        val hit = ((kotlinx.serialization.json.Json.parseToJsonElement(raw) as kotlinx.serialization.json.JsonObject)["results"] as? kotlinx.serialization.json.JsonArray)
            ?.firstOrNull() as? kotlinx.serialization.json.JsonObject ?: return@runCatching null
        fun p(k: String) = (hit[k] as? kotlinx.serialization.json.JsonPrimitive)?.content
        listOfNotNull(p("name"), p("admin1")).joinToString(", ") to com.programmesport.GeoPoint(p("latitude")!!.toDouble(), p("longitude")!!.toDouble())
    }.getOrNull()
}


/** V1.1 lot 8 : une réponse d'outil est lue au plus jusqu'à 1 Mo ; au-delà, elle est refusée au lieu de remplir la mémoire. */
internal fun boundedText(input: java.io.InputStream, limit: Int = 1_000_000): String = input.use { stream ->
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val n = stream.read(buffer)
        if (n < 0) break
        if (out.size() + n > limit) throw java.io.IOException("Réponse trop volumineuse")
        out.write(buffer, 0, n)
    }
    out.toString(Charsets.UTF_8.name())
}

/**
 * Assistant planificateur — trouver des lieux pour s'entraîner (piste, stade, parc, agrès, forêt, hébergement) autour d'un
 * lieu nommé ou de « ma position », dans OpenStreetMap. Le modèle reçoit noms, types et distances, jamais de coordonnées ;
 * les points vont seulement à l'interface (une proposition par lieu, distance nulle).
 */
internal class PlacesTool(
    private val geocode: suspend (String) -> Pair<String, com.programmesport.GeoPoint>? = ::openMeteoGeocode,
    private val locate: suspend () -> com.programmesport.GeoPoint? = { null },
    private val osmNear: suspend (com.programmesport.OsmPlaces.Category, com.programmesport.OsmPlaces.Box) -> com.programmesport.OsmPlaces.Parse? = { _, _ -> null },
    /** La même recherche limitée à un pays (ISO alpha-2) ; par défaut, sans limite. */
    private val osmNearIn: suspend (com.programmesport.OsmPlaces.Category, com.programmesport.OsmPlaces.Box, String?) -> com.programmesport.OsmPlaces.Parse? = { c, b, _ -> osmNear(c, b) },
    /** Hors couverture des données détaillées téléchargées : la phrase qui propose le module de la région, sinon null. */
    private val moduleHint: (com.programmesport.GeoPoint) -> String? = { null },
    /** Lecture des horaires OSM pour « ouvert_maintenant » (provisoire, voir [com.programmesport.osmdata.OpeningHoursChecker]). */
    private val hours: com.programmesport.osmdata.OpeningHoursChecker = com.programmesport.osmdata.OpeningHoursChecker.DEFAULT,
    private val now: () -> java.time.ZonedDateTime = { java.time.ZonedDateTime.now() },
) : com.programmesport.ExternalTool {
    private val kinds = mapOf("village" to com.programmesport.OsmPlaces.Category.VILLAGE,"piste" to com.programmesport.OsmPlaces.Category.TRACK, "stade" to com.programmesport.OsmPlaces.Category.STADIUM,
        "parc" to com.programmesport.OsmPlaces.Category.PARK, "agres" to com.programmesport.OsmPlaces.Category.FITNESS,
        "foret" to com.programmesport.OsmPlaces.Category.FOREST, "hebergement" to com.programmesport.OsmPlaces.Category.LODGING,
        "point_eau" to com.programmesport.OsmPlaces.Category.WATER, "bivouac_van" to com.programmesport.OsmPlaces.Category.VAN)
    override val spec = com.programmesport.ToolSpec("trouver_lieux",
        "Trouve des lieux pour s'entraîner dans OpenStreetMap : piste d'athlétisme (fractionné, VMA, piste), stade, parc, agrès en plein air, forêt, hébergement de randonnée, " +
            "point d'eau, bivouac ou aire de camping-car / van (bivouac_van : aires, campings basiques, bornes de vidange, parkings autorisés aux camping-cars). " +
            "Les règles légales du camping sauvage ne sont pas dans ces données : cherche-les sur le web si on te les demande. Autour d'un lieu nommé ou de « ma position » (position du téléphone si la localisation est autorisée ; « chez moi » = ma position). " +
            "Rend les noms, types et distances, et les place sur la carte.",
        kotlinx.serialization.json.buildJsonObject {
            put("type", kotlinx.serialization.json.JsonPrimitive("object"))
            put("properties", kotlinx.serialization.json.buildJsonObject {
                put("categorie", kotlinx.serialization.json.buildJsonObject { put("type", kotlinx.serialization.json.JsonPrimitive("string"))
                    put("enum", kotlinx.serialization.json.buildJsonArray { kinds.keys.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } }) })
                put("autour_de", kotlinx.serialization.json.buildJsonObject { put("type", kotlinx.serialization.json.JsonPrimitive("string"))
                    put("description", kotlinx.serialization.json.JsonPrimitive("Lieu nommé, ou « ma position »")) })
                put("rayon_km", kotlinx.serialization.json.buildJsonObject { put("type", kotlinx.serialization.json.JsonPrimitive("number"))
                    put("description", kotlinx.serialization.json.JsonPrimitive("Rayon de recherche, 1 à 30 km (5 par défaut)")) })
                put("pays", kotlinx.serialization.json.buildJsonObject { put("type", kotlinx.serialization.json.JsonPrimitive("string"))
                    put("description", kotlinx.serialization.json.JsonPrimitive("Code pays ISO à 2 lettres (BE, DE, IT…) si les lieux doivent être dans ce pays, par ex. un village belge près de la frontière")) })
                put("ouvert_maintenant", kotlinx.serialization.json.buildJsonObject { put("type", kotlinx.serialization.json.JsonPrimitive("boolean"))
                    put("description", kotlinx.serialization.json.JsonPrimitive("true pour ne garder que les lieux dont les horaires OpenStreetMap disent qu'ils sont ouverts maintenant (les lieux sans horaires lisibles sont écartés et comptés)")) })
            })
            put("required", kotlinx.serialization.json.buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive("categorie")) })
        })

    override suspend fun run(arguments: kotlinx.serialization.json.JsonObject): com.programmesport.ToolOutput {
        fun s(k: String) = (arguments[k] as? kotlinx.serialization.json.JsonPrimitive)?.content?.trim()?.takeIf { it.isNotEmpty() }
        val category = kinds[s("categorie")] ?: return com.programmesport.ToolOutput("Catégorie inconnue : choisis parmi ${kinds.keys.joinToString(", ")}.")
        val place = s("autour_de")?.take(80) ?: "ma position"
        val here = RouteComposition.meansHere(place) || Regex("""(?i)^\s*chez moi\s*$""").matches(place)
        val (name, center) = if (here) {
            val located = runCatching { locate() }
            val p = located.getOrNull()
                ?: return com.programmesport.ToolOutput("Position du téléphone indisponible (${located.exceptionOrNull()?.message ?: "localisation non autorisée ou pas de signal"}). Demande un lieu nommé.")
            "ta position" to p
        } else geocode(place) ?: return com.programmesport.ToolOutput("Lieu introuvable : « $place ».")
        var radius = ((s("rayon_km")?.replace(',', '.')?.toDoubleOrNull() ?: 5.0).coerceIn(1.0, 30.0) * 1000).toInt()
        var box: com.programmesport.OsmPlaces.Box? = null
        while (box == null && radius >= 1000) {
            box = (com.programmesport.OsmPlaces.around(center, radius) as? com.programmesport.OsmPlaces.BoxDecision.Ready)?.box
            if (box == null) radius = radius * 2 / 3
        }
        val country = s("pays")?.uppercase()?.takeIf { Regex("^[A-Z]{2}$").matches(it) }
        val parse = box?.let { runCatching { osmNearIn(category, it, country) }.getOrNull() }
        if (parse == null || parse.failed) return com.programmesport.ToolOutput(com.programmesport.OsmPlaces.FAILURE_FR +
            " Service OpenStreetMap indisponible ou saturé : ne cite AUCUN lieu de mémoire ; propose de réessayer dans une minute.")
        val wantOpen = (arguments["ouvert_maintenant"] as? kotlinx.serialization.json.JsonPrimitive)?.content == "true"
        val nearby = parse.places.map { it to com.programmesport.GeoPoint(it.lat, it.lon) }
            .map { (p, g) -> Triple(p, g, com.programmesport.RouteMath.distance(center, g)) }
            .filter { it.third <= radius }.sortedBy { it.third }.distinctBy { it.first.name to (it.third / 50).toInt() }
        // « Ouvert maintenant » : seulement des horaires lus et ouverts ; sans horaires lisibles on ne dit jamais « ouvert ».
        val at = now()
        fun openNow(p: com.programmesport.OsmPlaces.Place): Boolean? = p.openingHours?.let { runCatching { hours.isOpen(it, at) }.getOrNull() }
        val found = (if (wantOpen) nearby.filter { openNow(it.first) == true } else nearby).take(8)
        val unreadable = if (wantOpen) nearby.count { openNow(it.first) == null } else 0
        if (found.isEmpty()) return com.programmesport.ToolOutput(
            if (wantOpen && nearby.isNotEmpty()) "Aucun lieu « ${category.label} » dont les horaires disent qu'il est ouvert maintenant à moins de ${radius / 1000} km de $name " +
                "(${nearby.size} cartographié(s) : ${nearby.size - unreadable} fermé(s), $unreadable sans horaires lisibles). Ne dis pas qu'un lieu est ouvert sans horaires."
            else "Aucun lieu « ${category.label} » cartographié à moins de ${radius / 1000} km de $name. " +
                "Cela ne veut pas dire qu'il n'en existe pas ; propose un rayon plus large ou une autre catégorie.")
        val lines = found.mapIndexed { i, (p, _, d) -> "${i + 1}. ${p.name} · ${category.label} · à ${MapPoiReading.distanceFr(d)}" + (if (wantOpen) " · ouvert maintenant d'après ses horaires (${p.openingHours})" else "") }
        val proposals = found.mapIndexed { i, (p, g, _) -> com.programmesport.RouteProposal("lieu-${category.name.lowercase()}-$i-${g.lat.hashCode() xor g.lon.hashCode()}",
            p.name, 0.0, practiceFr = category.label, points = listOf(g)) }
        return com.programmesport.ToolOutput("Lieux « ${category.label} »${country?.let { " en $it (frontière OpenStreetMap)" } ?: ""} à moins de ${radius / 1000} km de $name, du plus proche au plus loin :\n" +
            lines.joinToString("\n") + "\nSource : ${com.programmesport.OsmPlaces.LICENCE}. Cartographié ne veut pas dire ouvert ou accessible." +
                (if (wantOpen && unreadable > 0) "\n$unreadable autre(s) lieu(x) sans horaires lisibles ont été écartés." else "") +
                (moduleHint(center)?.let { "\n$it" } ?: ""),
            listOf(com.programmesport.AssistantAction(com.programmesport.AssistantActions.OPEN_ROUTES, "Voir sur la carte")), routes = proposals)
    }
}

/**
 * Assistant planificateur — préparer un trek de plusieurs jours, partout (France et étranger). La ligne départ → via →
 * arrivée est découpée en jours ; près de chaque fin de jour, un hébergement OpenStreetMap est visé ; chaque étape est
 * calculée séparément (planificateur IGN/BRouter, 150 km au plus par appel). Une étape non calculable devient une
 * vigilance, jamais un segment droit inventé. Rien n'est enregistré ; la carte d'Explorer n'est pas modifiée.
 */
internal class TrekTool(
    /** Une étape d'un point à un autre (aller simple) ; null si aucun itinéraire n'est trouvé. */
    private val leg: suspend (com.programmesport.RouteRequest) -> com.programmesport.RunningRoute?,
    private val geocode: suspend (String) -> Pair<String, com.programmesport.GeoPoint>? = ::openMeteoGeocode,
    private val locate: suspend () -> com.programmesport.GeoPoint? = { null },
    private val osmNear: suspend (com.programmesport.OsmPlaces.Category, com.programmesport.OsmPlaces.Box) -> com.programmesport.OsmPlaces.Parse? = { _, _ -> null },
    private val zone: java.time.ZoneId = java.time.ZoneId.systemDefault(),
    private val today: () -> java.time.LocalDate = { java.time.LocalDate.now(zone) },
    private val legTimeoutMs: Long = 45_000,
) : com.programmesport.ExternalTool {
    override val spec = com.programmesport.ToolSpec("preparer_trek",
        "Prépare un trek ou un voyage à vélo de plusieurs jours, en France ou à l'étranger (Alpes, frontières, côtes) : découpe départ → étapes via → arrivée " +
            "en jours, vise un refuge, gîte ou camping cartographié à chaque fin de jour, calcule chaque étape et donne distance, D+, durée, eau, " +
            "hébergement et marge avant la nuit. Signale une mer ou une zone non routable. Pour la météo des jours, utilise ensuite l'outil météo.",
        kotlinx.serialization.json.buildJsonObject {
            fun prop(type: String, d: String) = kotlinx.serialization.json.buildJsonObject {
                put("type", kotlinx.serialization.json.JsonPrimitive(type)); put("description", kotlinx.serialization.json.JsonPrimitive(d))
                if (type == "array") put("items", kotlinx.serialization.json.buildJsonObject { put("type", kotlinx.serialization.json.JsonPrimitive("string")) }) }
            put("type", kotlinx.serialization.json.JsonPrimitive("object"))
            put("properties", kotlinx.serialization.json.buildJsonObject {
                put("depart", prop("string", "Lieu de départ nommé, ou « ma position »"))
                put("arrivee", prop("string", "Lieu d'arrivée"))
                put("via", prop("array", "Lieux à traverser dans l'ordre (au plus 10)"))
                put("jours", prop("number", "Nombre de jours, 1 à 60 ; absent = calculé d'après les km par jour"))
                put("km_par_jour", prop("number", "Distance par jour visée ; sinon 20 (randonnée), 80 (vélo), 70 (bikepacking)"))
                put("pratique", kotlinx.serialization.json.buildJsonObject { put("type", kotlinx.serialization.json.JsonPrimitive("string"))
                    put("enum", kotlinx.serialization.json.buildJsonArray { listOf("randonnee", "trail", "velo", "bikepacking").forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } }) })
                put("date_debut", prop("string", "Premier jour AAAA-MM-JJ, si connu"))
                put("a_partir_etape", prop("number", "Pour un long voyage, numéro de la première étape à préparer (10 étapes par appel) ; 1 par défaut"))
            })
            put("required", kotlinx.serialization.json.buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive("depart")); add(kotlinx.serialization.json.JsonPrimitive("arrivee")) })
        })

    companion object { const val CHUNK = 10; const val PARALLEL_LEGS = 4 }

    private suspend fun where(place: String): Pair<String, com.programmesport.GeoPoint>? =
        if (RouteComposition.meansHere(place)) runCatching { locate() }.getOrNull()?.let { "ta position" to it } else runCatching { geocode(place) }.getOrNull()

    /**
     * Les lieux d'une catégorie autour de plusieurs points, en aussi peu de requêtes que possible : une seule boîte si elle
     * reste sous la limite d'Overpass, sinon des groupes de points voisins (8 au plus). Null si toutes les recherches échouent.
     */
    private suspend fun pool(category: com.programmesport.OsmPlaces.Category, points: List<com.programmesport.GeoPoint>, padM: Int): List<com.programmesport.OsmPlaces.Place>? {
        if (points.isEmpty()) return emptyList()
        fun box(group: List<com.programmesport.GeoPoint>): com.programmesport.OsmPlaces.Box? {
            val dLat = padM / 111_320.0; val midLat = group.map { it.lat }.average()
            val dLon = padM / (111_320.0 * kotlin.math.cos(Math.toRadians(midLat)).coerceAtLeast(0.1))
            return (com.programmesport.OsmPlaces.decide(listOf(com.programmesport.GeoPoint(group.minOf { it.lat } - dLat, group.minOf { it.lon } - dLon),
                com.programmesport.GeoPoint(group.maxOf { it.lat } + dLat, group.maxOf { it.lon } + dLon))) as? com.programmesport.OsmPlaces.BoxDecision.Ready)?.box
        }
        val groups = ArrayDeque(listOf(points)); val boxes = mutableListOf<com.programmesport.OsmPlaces.Box>()
        while (groups.isNotEmpty() && boxes.size + groups.size <= 8) {
            val g = groups.removeFirst(); val b = box(g)
            if (b != null) boxes += b else if (g.size > 1) { groups += g.take(g.size / 2); groups += g.drop(g.size / 2) }
        }
        val parses = boxes.map { b -> runCatching { osmNear(category, b) }.getOrNull() }
        if (parses.none { it != null && !it.failed }) return null
        return parses.filter { it != null && !it.failed }.flatMap { it!!.places }.distinctBy { it.lat to it.lon }
    }

    private fun nearest(places: List<com.programmesport.OsmPlaces.Place>?, p: com.programmesport.GeoPoint, radiusM: Int): Pair<String, com.programmesport.GeoPoint>? =
        places.orEmpty().map { it.name to com.programmesport.GeoPoint(it.lat, it.lon) }
            .filter { com.programmesport.RouteMath.distance(p, it.second) <= radiusM }.minByOrNull { com.programmesport.RouteMath.distance(p, it.second) }


    override suspend fun run(arguments: kotlinx.serialization.json.JsonObject): com.programmesport.ToolOutput {
        fun s(k: String) = (arguments[k] as? kotlinx.serialization.json.JsonPrimitive)?.content?.trim()?.takeIf { it.isNotEmpty() }
        val pratique = s("pratique")?.takeIf { it in setOf("randonnee", "trail", "velo", "bikepacking") } ?: "randonnee"
        val bike = pratique == "velo" || pratique == "bikepacking"
        val (startName, origin) = where(s("depart")?.take(80) ?: "ma position")
            ?: return com.programmesport.ToolOutput("Départ introuvable ou position indisponible. Demande un lieu de départ.")
        val arrival = s("arrivee")?.take(80) ?: return com.programmesport.ToolOutput("Pour préparer un trek depuis $startName, indique l'arrivée " +
            "et, si tu veux, le nombre de jours : par exemple « trek de Ceillac à Briançon en 3 jours ».")
        val end = where(arrival) ?: return com.programmesport.ToolOutput("Lieu d'arrivée introuvable : « $arrival ».")
        val viaNames = (arguments["via"] as? kotlinx.serialization.json.JsonArray).orEmpty()
            .mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.content?.trim()?.takeIf { n -> n.length in 2..80 } }.take(10)
        val vias = mutableListOf<Pair<String, com.programmesport.GeoPoint>>()
        for (v in viaNames) vias += where(v) ?: return com.programmesport.ToolOutput("Étape introuvable : « $v ».")
        val anchors = listOf(origin) + vias.map { it.second } + end.second
        val cap = if (bike) 150.0 else 45.0
        val perDay = (s("km_par_jour")?.replace(',', '.')?.toDoubleOrNull() ?: com.programmesport.TrekPlanning.defaultKmPerDay(pratique)).coerceIn(3.0, cap)
        val askedDays = s("jours")?.toDoubleOrNull()?.toInt()
        if (askedDays != null && askedDays !in 1..60) return com.programmesport.ToolOutput("Indique un nombre de jours entre 1 et 60.")
        val lineKm = com.programmesport.TrekPlanning.lineLengthM(anchors) / 1000
        // Chaque étape reste sous 150 km à vol d'oiseau : au besoin, plus de jours que demandé (et dit).
        val minDays = kotlin.math.ceil(lineKm / 150).toInt().coerceAtLeast(1)
        val days = maxOf(askedDays ?: com.programmesport.TrekPlanning.suggestedDays(anchors, perDay), minDays)
        if (days > 60) return com.programmesport.ToolOutput("Trajet de ${lineKm.toInt()} km à vol d'oiseau : plus de 60 jours d'étapes. Découpe-le en plusieurs treks.")
        val travel = if (bike) com.programmesport.TravelMode.BIKE else com.programmesport.TravelMode.WALK
        val mode = if (bike) com.programmesport.RunMode.EASY else com.programmesport.RunMode.TRAIL
        val practiceFr = mapOf("randonnee" to "Randonnée", "trail" to "Trail", "velo" to "Vélo", "bikepacking" to "Bikepacking")[pratique]
        val start = s("date_debut")?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() }
        val key = "trek-" + Integer.toHexString((anchors.joinToString { "%.3f,%.3f".format(java.util.Locale.ROOT, it.lat, it.lon) } + days + pratique).hashCode())

        // Fins de jour : les via sont des fins imposées quand ils tombent près d'une coupure ; sinon le point de la ligne,
        // rapproché d'un hébergement cartographié à moins de 5 km (vélo : 8 km).
        // Un long voyage (jusqu'à 60 jours, des milliers de km) se prépare par tronçons de $CHUNK étapes. Mesure du 19/11 :
        // 3 recherches OpenStreetMap par étape (garde de 2 s) et des itinéraires en série donnaient ~9 min pour 10 étapes.
        // Désormais : 2 recherches regroupées par tronçon (hébergements, puis eau le long des tracés) et les itinéraires
        // calculés 4 à la fois, chacun depuis la fin prévue de l'étape précédente.
        val first = (s("a_partir_etape")?.toDoubleOrNull()?.toInt() ?: 1).coerceIn(1, days)
        val last = minOf(days, first + CHUNK - 1)
        fun target(d: Int): com.programmesport.GeoPoint = if (d >= days) end.second else if (d <= 0) origin
            else (vias.firstOrNull { com.programmesport.RouteMath.distance(it.second, com.programmesport.TrekPlanning.along(anchors, d.toDouble() / days)) < perDay * 250 }?.second
                ?: com.programmesport.TrekPlanning.along(anchors, d.toDouble() / days))
        val radius = if (bike) 8000 else 5000
        AssistantToolProgress.show("Je cherche les hébergements des étapes $first à $last…")
        val lodgings = pool(com.programmesport.OsmPlaces.Category.LODGING, ((first - 1)..last).map(::target), radius)
        fun snap(d: Int): Pair<com.programmesport.GeoPoint, String?> {
            val t = target(d)
            if (d >= days) return end.second to (nearest(lodgings, end.second, 1000)?.first ?: end.first)
            val via = vias.firstOrNull { it.second == t }
            return nearest(lodgings, t, radius)?.let { it.second to it.first } ?: (t to via?.first)
        }
        val startOfChunk = if (first == 1) origin else snap(first - 1).first
        val ends = (first..last).map(::snap)

        // Les via restent imposés, dans l'ordre, dans l'étape où ils tombent.
        val remainingVias = vias.filter { com.programmesport.RouteMath.distance(origin, it.second) > com.programmesport.RouteMath.distance(origin, startOfChunk) }.toMutableList()
        val requests = ends.mapIndexed { i, e ->
            val n = first + i
            val from = if (i == 0) startOfChunk else ends[i - 1].first
            val passing = remainingVias.takeWhile { v -> com.programmesport.RouteMath.distance(from, v.second) < com.programmesport.RouteMath.distance(from, e.first) && v.second != e.first }
            remainingVias.removeAll(passing.toSet()); remainingVias.removeAll { it.second == e.first }
            com.programmesport.RouteRequest(from, mode = mode, travel = travel, shape = com.programmesport.RouteShape.ORDERED,
                waypoints = passing.mapIndexed { j, v -> com.programmesport.RouteWaypoint("via-$n-$j", v.first.take(200), v.second) } +
                    com.programmesport.RouteWaypoint("fin-$n", (e.second ?: "Fin d'étape $n").take(200), e.first))
        }
        val done = java.util.concurrent.atomic.AtomicInteger(0)
        AssistantToolProgress.show("Je calcule les étapes $first à $last…")
        val gate = kotlinx.coroutines.sync.Semaphore(PARALLEL_LEGS)
        val routes = kotlinx.coroutines.coroutineScope {
            requests.map { r -> async { gate.withPermit {
                kotlinx.coroutines.withTimeoutOrNull(legTimeoutMs) { try { leg(r) } catch (c: kotlinx.coroutines.CancellationException) { throw c } catch (_: Exception) { null } }
                    .also { AssistantToolProgress.show("Étapes calculées : ${done.incrementAndGet()}/${requests.size}…") }
            } } }.awaitAll()
        }
        AssistantToolProgress.show("Je cherche l'eau le long des étapes…")
        val waterPool = pool(com.programmesport.OsmPlaces.Category.WATER,
            routes.filterNotNull().flatMap { r -> r.points.filterIndexed { k, _ -> k % 25 == 0 } + r.points.last() }, 600)

        val proposals = mutableListOf<com.programmesport.RouteProposal>(); val text = mutableListOf<String>()
        var failures = 0; var totalM = 0.0; var withoutLodging = 0; var maxDryKm = 0.0; var maxAltM: Double? = null
        for ((i, e) in ends.withIndex()) {
            val n = first + i
            val route = routes[i]
            val date = (start ?: today()).plusDays((n - 1).toLong())
            val label = "Étape $n${if (start != null) " ($date)" else ""}"
            if (route == null || route.points.size < 2) {
                failures++
                val warn = "Étape non calculée : aucun itinéraire trouvé jusqu'à ${e.second ?: "la fin d'étape"} (mer, frontière fermée aux chemins ou zone sans voie). " +
                    "Prévois un ferry ou un contournement par la terre, ou ajoute une étape via."
                proposals += com.programmesport.RouteProposal("$key#$n", "Étape $n", 0.0, practiceFr = practiceFr, stage = n, endFr = e.second, warningsFr = listOf(warn))
                text += "$label : $warn"
                continue
            }
            val st = com.programmesport.TrekPlanning.stage(n, route.points)
            totalM += st.distanceM
            val minutes = RouteComposition.minutesFor(st.distanceM / 1000, if (bike) "velo" else "randonnee", if (bike) route.durationEstimateSeconds else null) +
                ((st.ascentM ?: 0.0) / (if (bike) 12 else 6)).toInt()
            val lastPoint = st.points.last()
            val near = nearest(lodgings, lastPoint, 1000)
            val waters = waterPool?.map { com.programmesport.GeoPoint(it.lat, it.lon) }
            if (near == null && n < days) withoutLodging++
            maxDryKm = maxOf(maxDryKm, com.programmesport.TrekPlanning.longestDryKm(st.distanceM / 1000, com.programmesport.TrekPlanning.waterKms(st.points, waters.orEmpty())))
            st.points.mapNotNull { it.elevation }.maxOrNull()?.let { a -> maxAltM = maxOf(maxAltM ?: a, a) }
            val margin = com.programmesport.OutingPrep.sun(date, lastPoint, zone)?.let { sun ->
                com.programmesport.OutingPrep.daylightMarginMinutes(date.atTime(8, 0).atZone(zone), minutes, sun) }
            val warnings = com.programmesport.TrekPlanning.warnings(st, minutes, near?.first, lodgings != null, waters, margin)
            AssistantRouteMemory.keepGeometry("$key#$n", st.points)
            proposals += com.programmesport.RouteProposal("$key#$n", "Étape $n", st.distanceM, st.ascentM, minutes, practiceFr,
                com.programmesport.RouteProposal.reduce(st.points), stage = n, endFr = near?.first ?: e.second, warningsFr = warnings)
            text += "$label : ${com.programmesport.TrekPlanning.km(st.distanceM)} km" + (st.ascentM?.let { " · D+ ${it.toInt()} m" } ?: "") +
                " · environ ${minutes / 60} h ${"%02d".format(minutes % 60)}" + " · fin : ${near?.first ?: e.second ?: "point de la ligne, sans hébergement"}" +
                "\n  Eau à prévoir : " + String.format(java.util.Locale.FRANCE, "%.2f", com.programmesport.WaterNeed.liters(minutes / 60.0, null, st.ascentM ?: 0.0)).trimEnd('0').trimEnd(',') + " L" +
                "\n  Vigilance : " + warnings.joinToString(" ")
        }
        if (failures == ends.size && first == 1) return com.programmesport.ToolOutput("Aucune étape n'a pu être calculée de $startName à ${end.first}. " +
            "Le trajet traverse peut-être une mer ou une zone sans chemin : propose un ferry ou un contournement par la terre (ajoute des étapes via), " +
            "ou vérifie les lieux.", routes = proposals)
        val note = listOfNotNull(
            if (askedDays != null && days > askedDays) "Il faut au moins $days jours pour rester sous 150 km par étape." else null,
            if (last < days) "Étapes $first à $last sur $days. Pour la suite, rappelle preparer_trek avec les mêmes paramètres et a_partir_etape=${last + 1}." else null,
            if (failures > 0) "$failures étape(s) non calculée(s) : voir la vigilance ; aucun tracé n'a été inventé." else null,
        ).joinToString(" ")
        return com.programmesport.ToolOutput("Trek de $days jour(s), $practiceFr, de $startName à ${end.first}" +
            (if (vias.isEmpty()) "" else " via " + vias.joinToString(", ") { it.first }) +
            " : ${com.programmesport.TrekPlanning.km(totalM)} km calculés (non enregistré).\n" + text.joinToString("\n") +
            (if (note.isEmpty()) "" else "\n$note") +
            "\nLieux : ${com.programmesport.OsmPlaces.LICENCE} ; cartographié ne veut pas dire ouvert. Dates connues : propose la météo de chaque jour." +
                "\nMatériel conseillé : " + com.programmesport.TrekPackingList.build(com.programmesport.TrekFacts(days - 1, withoutLodging, maxDryKm, maxAltM, null, false)).joinToString(", "),
            listOf(com.programmesport.AssistantAction(com.programmesport.AssistantActions.OPEN_ROUTES, "Voir le trek sur la carte")), routes = proposals)
    }
}

/**
 * « Tu te souviens de ce qu'on avait dit sur… » : recherche plein texte dans les ANCIENS fils de l'Assistant
 * (le fil courant est déjà dans le contexte). Extraits courts et datés ; les faits de santé restent filtrés par la boîte à outils.
 */
internal class ConversationSearchTool(
    private val search: suspend (String) -> List<Triple<Long, String, String>>,
) : com.programmesport.ExternalTool {
    override val spec = com.programmesport.ToolSpec("chercher_conversations",
        "Cherche dans les anciennes conversations avec la personne (autres fils) quand elle fait référence à un échange passé " +
            "(« comme on avait dit », « la dernière fois », « tu te souviens »). Renvoie des extraits datés.",
        kotlinx.serialization.json.buildJsonObject {
            put("type", kotlinx.serialization.json.JsonPrimitive("object"))
            put("properties", kotlinx.serialization.json.buildJsonObject {
                put("requete", kotlinx.serialization.json.buildJsonObject {
                    put("type", kotlinx.serialization.json.JsonPrimitive("string"))
                    put("description", kotlinx.serialization.json.JsonPrimitive("Mots-clés à chercher (ex. « trek Ceillac », « genou »)"))
                })
            })
            put("required", kotlinx.serialization.json.buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive("requete")) })
        })

    override suspend fun run(arguments: kotlinx.serialization.json.JsonObject): com.programmesport.ToolOutput {
        val q = (arguments["requete"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.trim()?.take(120).orEmpty()
        if (q.length < 2) return com.programmesport.ToolOutput("Indique des mots-clés à chercher.")
        val hits = runCatching { search(q) }.getOrDefault(emptyList()).take(6)
        if (hits.isEmpty()) return com.programmesport.ToolOutput("Aucun ancien échange ne correspond à « $q ». Ne prétends pas t'en souvenir.")
        val fmt = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.FRENCH)
        return com.programmesport.ToolOutput("Anciens échanges trouvés pour « $q » :\n" + hits.joinToString("\n") { (at, user, answer) ->
            "- ${java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).format(fmt)} — Toi : « ${user.take(200)} » — Assistant : « ${answer.take(400)} »"
        } + "\nCes extraits datent de leur échange ; ils ne décrivent pas forcément la situation actuelle.")
    }
}

/**
 * Parcours balisés (GR, PR, boucles de course, véloroutes) autour d'un lieu, lus dans les données détaillées téléchargées.
 * Sans module couvrant la zone, l'outil le dit et propose le téléchargement : aucun itinéraire n'est inventé.
 */
internal class MarkedRoutesTool(
    private val geocode: suspend (String) -> Pair<String, com.programmesport.GeoPoint>?,
    private val locate: suspend () -> com.programmesport.GeoPoint? = { null },
    private val routes: (com.programmesport.OsmPlaces.Box, Set<String>) -> List<com.programmesport.osmdata.LocalOsmIndex.MarkedRoute>?,
    private val moduleHint: (com.programmesport.GeoPoint) -> String? = { null },
) : com.programmesport.ExternalTool {
    override val spec = com.programmesport.ToolSpec("parcours_balises",
        "Itinéraires balisés autour d'un lieu ou de « ma position » : GR, PR, boucles de course, véloroutes et VTT, depuis les données détaillées hors ligne. " +
            "Rend nom, numéro, longueur et tracé.",
        kotlinx.serialization.json.buildJsonObject {
            put("type", kotlinx.serialization.json.JsonPrimitive("object"))
            put("properties", kotlinx.serialization.json.buildJsonObject {
                put("autour_de", kotlinx.serialization.json.buildJsonObject { put("type", kotlinx.serialization.json.JsonPrimitive("string")) })
                put("pratique", kotlinx.serialization.json.buildJsonObject { put("type", kotlinx.serialization.json.JsonPrimitive("string"))
                    put("enum", kotlinx.serialization.json.buildJsonArray { listOf("randonnee", "course", "velo", "vtt").forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } }) })
                put("rayon_km", kotlinx.serialization.json.buildJsonObject { put("type", kotlinx.serialization.json.JsonPrimitive("number")) })
            })
        })

    override suspend fun run(arguments: kotlinx.serialization.json.JsonObject): com.programmesport.ToolOutput {
        fun s(k: String) = (arguments[k] as? kotlinx.serialization.json.JsonPrimitive)?.content?.trim()?.takeIf { it.isNotEmpty() }
        val place = s("autour_de") ?: "ma position"
        val (name, center) = if (RouteComposition.meansHere(place) || place.equals("chez moi", true))
            (runCatching { locate() }.getOrNull()?.let { "ta position" to it } ?: return com.programmesport.ToolOutput("Position du téléphone indisponible : indique un lieu."))
            else geocode(place) ?: return com.programmesport.ToolOutput("Lieu introuvable : « $place ».")
        val kinds = when (s("pratique")) { "velo" -> setOf("bicycle"); "vtt" -> setOf("mtb"); "course" -> setOf("running", "foot", "hiking"); else -> setOf("hiking", "foot") }
        val radius = ((s("rayon_km")?.toDoubleOrNull() ?: 8.0).coerceIn(1.0, 20.0)) * 1000
        val dLat = radius / 111_320.0; val dLon = radius / (111_320.0 * kotlin.math.cos(Math.toRadians(center.lat)).coerceAtLeast(.1))
        val box = com.programmesport.OsmPlaces.Box(center.lat - dLat, center.lon - dLon, center.lat + dLat, center.lon + dLon)
        val found = routes(box, kinds) ?: return com.programmesport.ToolOutput("Les parcours balisés se lisent dans les données détaillées hors ligne, absentes pour cette zone. " +
            (moduleHint(center) ?: "Télécharge le module de la région dans Cartes téléchargées.") + " Ne cite aucun itinéraire de mémoire.")
        val usable = found.filter { it.segments.any { s -> s.size >= 2 } }
        if (usable.isEmpty()) return com.programmesport.ToolOutput("Aucun parcours balisé (${kinds.joinToString("/")}) cartographié à moins de ${(radius / 1000).toInt()} km de $name.")
        val label = mapOf("hiking" to "Randonnée", "foot" to "Pédestre", "running" to "Course", "bicycle" to "Vélo", "mtb" to "VTT")
        val proposals = usable.map { r ->
            val title = listOfNotNull(r.ref, r.name).joinToString(" · ").ifBlank { label[r.route] ?: "Parcours balisé" }
            val all = r.segments.flatten()
            AssistantRouteMemory.keepGeometry("balise-${r.osmId}", all)
            com.programmesport.RouteProposal("balise-${r.osmId}", title.take(120), r.lengthM, practiceFr = label[r.route], points = com.programmesport.RouteProposal.reduce(all))
        }
        val lines = usable.mapIndexed { i, r -> "${i + 1}. ${listOfNotNull(r.ref, r.name).joinToString(" · ").ifBlank { "Sans nom" }} · ${label[r.route]} · " +
            "${com.programmesport.TrekPlanning.km(r.lengthM)} km cartographiés dans la région" }
        return com.programmesport.ToolOutput("Parcours balisés autour de $name (données détaillées hors ligne, ${com.programmesport.OsmPlaces.LICENCE}) :\n" + lines.joinToString("\n") +
            "\nLa longueur est celle des tronçons présents dans la région téléchargée.",
            listOf(com.programmesport.AssistantAction(com.programmesport.AssistantActions.OPEN_ROUTES, "Voir sur la carte")), routes = proposals)
    }
}


/** Libellé lisible d'un refus HTTP du fournisseur cloud ; garde la mention de coût incertain. */
internal fun cloudStatusFr(provider: String, status: Int): String = when {
    status == 429 -> "$provider est saturé pour l'instant (trop de demandes) ; réessaie dans une minute. Coût incertain."
    status in 500..599 -> "$provider est momentanément en panne (erreur $status) ; réessaie plus tard. Coût incertain."
    status == 400 || status == 413 -> "$provider a refusé la demande, sans doute trop longue (erreur $status). Coût incertain."
    else -> "$provider a répondu une erreur $status ; coût incertain."
}
