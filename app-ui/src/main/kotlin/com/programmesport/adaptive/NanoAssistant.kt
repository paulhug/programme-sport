package com.programmesport.adaptive

import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.prompt.GenerateContentRequest
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.TextPart
import com.programmesport.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** AICore owns weights and execution. Download is exposed only to the explicit Settings action. */
internal interface NanoEngine : AutoCloseable {
    suspend fun status(): Int
    suspend fun name(): String
    suspend fun countTokens(prompt: String): Int
    suspend fun tokenLimit(): Int
    suspend fun download(progress: (downloaded: Long, total: Long?) -> Unit)
    suspend fun generate(prompt: String, outputTokens: Int, chunk: (String) -> Unit)
}

private class MlKitNanoEngine : NanoEngine {
    private val model = Generation.getClient()
    override suspend fun status() = model.checkStatus()
    override suspend fun name() = model.getBaseModelName()
    override suspend fun countTokens(prompt: String) = model.countTokens(GenerateContentRequest.Builder(TextPart(prompt)).build()).totalTokens
    override suspend fun tokenLimit() = model.getTokenLimit()
    override suspend fun download(progress: (Long, Long?) -> Unit) {
        var total: Long? = null
        model.download().collect { status -> when (status) {
            is DownloadStatus.DownloadStarted -> { total = status.bytesToDownload; progress(0, total) }
            is DownloadStatus.DownloadProgress -> progress(status.totalBytesDownloaded, total)
            is DownloadStatus.DownloadFailed -> throw status.e
            is DownloadStatus.DownloadCompleted -> Unit
        } }
    }
    override suspend fun generate(prompt: String, outputTokens: Int, chunk: (String) -> Unit) {
        val request = GenerateContentRequest.Builder(TextPart(prompt)).apply { maxOutputTokens = outputTokens }.build()
        model.generateContentStream(request).collect { response ->
            response.candidates.firstOrNull()?.text?.takeIf { it.isNotEmpty() }?.let(chunk)
        }
    }
    override fun close() = model.close()
}

/** Android adapter only. The existing router and reply guards retain their authority. */
internal class NanoAssistant(private val open: () -> NanoEngine = { MlKitNanoEngine() }) : LocalChatBackend {
    enum class Availability(val textFr: String) {
        UNKNOWN("Gemini Nano : disponibilité non mesurée"),
        AVAILABLE("Gemini Nano : disponible via AICore"),
        DOWNLOADABLE("Gemini Nano : téléchargement requis par AICore, non lancé"),
        DOWNLOADING("Gemini Nano : préparation AICore en cours"),
        UNAVAILABLE("Gemini Nano : indisponible sur cet appareil"),
        ERROR("Gemini Nano : vérification indisponible"),
    }
    val availability = MutableStateFlow(Availability.UNKNOWN)
    data class Preparation(val active: Boolean = false, val downloaded: Long = 0, val total: Long? = null, val error: String? = null)
    val preparation = MutableStateFlow(Preparation())
    override val modelId = "gemini-nano-aicore"
    private val mutex = Mutex()
    private class Request(val task: Deferred<Unit>) {
        val gate = Any()
        var stopped = false
        var closed = false
        val text = StringBuilder()
        var firstMs = 0L
    }
    @Volatile private var active: Request? = null

    /** Bound lock acquisition as well as checkStatus; an active response must not stall the UI probe. */
    suspend fun refresh(): Availability = try {
        withTimeout(STATUS_TIMEOUT_MS) {
            mutex.withLock {
                open().use { statusOf(it.status()) }.also { measured ->
                    availability.value = measured
                    if (measured == Availability.AVAILABLE) preparation.value = Preparation()
                }
            }
        }
    } catch (_: TimeoutCancellationException) {
        currentCoroutineContext().ensureActive()
        Availability.ERROR.also { availability.value = it }
    }
    catch (cancelled: CancellationException) { throw cancelled }
    catch (_: Exception) { Availability.ERROR.also { availability.value = it } }

    /** No chat/status call reaches this method. Losing validated Wi-Fi cancels the download flow. */
    suspend fun prepare(wifi: Flow<Boolean>) = mutex.withLock {
        preparation.value = Preparation(active = true)
        try {
            check(wifi.first()) { "Connecte-toi à un réseau Wi-Fi validé, puis réessaie." }
            open().use { engine ->
                val status = engine.status()
                when (status) {
                    FeatureStatus.AVAILABLE -> availability.value = Availability.AVAILABLE
                    FeatureStatus.DOWNLOADABLE -> {
                        availability.value = Availability.DOWNLOADING
                        coroutineScope {
                            val watcher = launch(start = CoroutineStart.UNDISPATCHED) {
                                wifi.collect { check(it) { "Le Wi-Fi a été perdu. Préparation interrompue ; reconnecte-toi puis réessaie." } }
                            }
                            try {
                                currentCoroutineContext().ensureActive()
                                engine.download { bytes, total -> preparation.value = Preparation(true, bytes, total) }
                            }
                            finally { watcher.cancel() }
                        }
                        availability.value = statusOf(engine.status())
                        check(availability.value == Availability.AVAILABLE) { "AICore n'a pas encore confirmé la disponibilité. Vérifie de nouveau." }
                    }
                    else -> {
                        availability.value = statusOf(status)
                        error("Préparation impossible dans l'état actuel d'AICore. Vérifie la disponibilité.")
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            preparation.value = preparation.value.copy(error = "Préparation interrompue. Vérifie la disponibilité avant de réessayer.")
            throw cancelled
        } catch (_: Exception) {
            // Do not expose provider messages or internals in Settings.
            preparation.value = preparation.value.copy(error = "Préparation non terminée. Vérifie le Wi-Fi et la disponibilité, puis réessaie.")
            if (availability.value == Availability.DOWNLOADING) availability.value = Availability.ERROR
        } finally { preparation.value = preparation.value.copy(active = false) }
    }

    override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply = try { mutex.withLock {
        coroutineScope {
            val started = System.nanoTime()
            open().use { engine ->
                var identity = modelId
                lateinit var request: Request
                val task = async(start = CoroutineStart.LAZY) {
                    if (engine.status() != FeatureStatus.AVAILABLE) throw LocalInferenceUnavailable(AssistantFallbackReason.MODEL_NOT_INSTALLED, "Gemini Nano indisponible ; aucun téléchargement lancé.")
                    identity = engine.name().ifBlank { modelId }
                    val bounded = boundedPrompt(engine, conversation, message)
                    currentCoroutineContext().ensureActive()
                    engine.generate(bounded, OUTPUT_TOKENS) { piece ->
                        synchronized(request.gate) {
                            if (!request.closed && !request.stopped) {
                                if (request.text.isEmpty()) request.firstMs = (System.nanoTime() - started) / 1_000_000
                                request.text.append(piece)
                                onChunk(piece)
                            }
                        }
                    }
                }
                request = Request(task)
                active = request
                try {
                    try { task.await() }
                    catch (cancelled: CancellationException) {
                        currentCoroutineContext().ensureActive() // lifecycle cancellation never becomes a voluntary result
                        if (!request.stopped) throw cancelled
                    }
                    synchronized(request.gate) {
                        request.closed = true
                        ChatReply(request.text.toString(), ChatStats(backend = "AICore · $identity", firstTokenMs = request.firstMs,
                            totalMs = (System.nanoTime() - started) / 1_000_000), stopped = request.stopped, modelId = identity)
                    }
                } finally {
                    synchronized(request.gate) { request.closed = true }
                    active = null
                }
            }
        }
    }

    } catch (cancelled: CancellationException) { throw cancelled }
    catch (unavailable: LocalInferenceUnavailable) { throw unavailable }
    catch (_: Exception) {
        throw LocalInferenceUnavailable(AssistantFallbackReason.ENGINE_START_FAILED,
            "Gemini Nano n'a pas répondu. L'application répond seule ; aucun lancement de Gemma.")
    }

    fun stop() { active?.let { synchronized(it.gate) { it.stopped = true; it.task.cancel() } } }
    override fun forget() { active?.task?.cancel() }

    companion object {
        const val STATUS_TIMEOUT_MS = 2_000L
        const val OUTPUT_TOKENS = 256
        const val INPUT_LIMIT_EXCLUSIVE = 3000

        /** Drop whole oldest exchanges, never the current question, preface or its safety instructions. */
        suspend fun boundedPrompt(engine: NanoEngine, conversation: ChatConversation, message: String): String {
            val window = engine.tokenLimit()
            var retained = conversation.replay
            while (true) {
                val candidate = prompt(conversation.copy(replay = retained), message)
                val tokens = engine.countTokens(candidate)
                if (tokens > 0 && tokens < INPUT_LIMIT_EXCLUSIVE && tokens.toLong() + OUTPUT_TOKENS <= window.toLong()) return candidate
                if (retained.isEmpty()) throw LocalInferenceUnavailable(AssistantFallbackReason.CONTEXT_TOO_SMALL,
                    "Les consignes et ta question ne tiennent pas dans le contexte de Gemini Nano ; aucune entrée tronquée n'a été envoyée.")
                retained = retained.drop(1)
            }
        }
        fun statusOf(status: Int) = when (status) {
            FeatureStatus.AVAILABLE -> Availability.AVAILABLE
            FeatureStatus.DOWNLOADABLE -> Availability.DOWNLOADABLE
            FeatureStatus.DOWNLOADING -> Availability.DOWNLOADING
            else -> Availability.UNAVAILABLE
        }
        /** Rebuild from the application's visible history each time; no hidden native conversation. */
        fun prompt(conversation: ChatConversation, message: String) = buildString {
            appendLine(conversation.preface)
            conversation.replay.forEach { (question, answer) -> appendLine("Personne : $question"); appendLine("Assistant : $answer") }
            appendLine("Personne : $message")
            append("Assistant :")
        }
    }
}
