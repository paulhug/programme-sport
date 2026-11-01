package com.programmesport.adaptive

import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.GenerateContentRequest
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.TextPart
import com.programmesport.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** AICore owns weights and execution. No download, warmup, cloud tools or private model file. */
internal interface NanoEngine : AutoCloseable {
    suspend fun status(): Int
    suspend fun name(): String
    suspend fun generate(prompt: String, outputTokens: Int, chunk: (String) -> Unit)
}

private class MlKitNanoEngine : NanoEngine {
    private val model = Generation.getClient()
    override suspend fun status() = model.checkStatus()
    override suspend fun name() = model.getBaseModelName()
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

    suspend fun refresh(): Availability = mutex.withLock {
        availability.value = try {
            withTimeout(2_000) { open().use { statusOf(it.status()) } }
        } catch (_: TimeoutCancellationException) { Availability.ERROR }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { Availability.ERROR }
        availability.value
    }

    override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply = mutex.withLock {
        coroutineScope {
            val started = System.nanoTime()
            open().use { engine ->
                if (engine.status() != FeatureStatus.AVAILABLE) throw LocalInferenceUnavailable(AssistantFallbackReason.MODEL_NOT_INSTALLED, "Gemini Nano indisponible ; aucun téléchargement lancé.")
                val identity = engine.name().ifBlank { modelId }
                lateinit var request: Request
                val task = async(start = CoroutineStart.LAZY) {
                    engine.generate(prompt(conversation, message), conversation.outputTokens?.coerceIn(1, 512) ?: 256) { piece ->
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

    fun stop() { active?.let { synchronized(it.gate) { it.stopped = true; it.task.cancel() } } }
    override fun forget() { active?.task?.cancel() }

    companion object {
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
