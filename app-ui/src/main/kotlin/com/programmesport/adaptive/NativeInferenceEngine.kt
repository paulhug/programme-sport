package com.programmesport.adaptive

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.LogSeverity
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import com.programmesport.AssistantFallbackReason
import com.programmesport.InferenceBudget
import com.programmesport.LocalInferenceUnavailable
import com.programmesport.RawInferenceMetrics
import com.programmesport.RawInferenceReport
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Owns the native LiteRT-LM engine. Only ever instantiated inside the isolated `:inference`
 * process (see [InferenceService]): a native allocation failure or an OS low-memory kill here
 * terminates that process alone, never the UI process.
 *
 * ## Why the native call does not run on a coroutine dispatcher
 *
 * `conversation.sendMessage(...)` is a **blocking JNI call**, and coroutine cancellation is
 * cooperative: nothing can interrupt it. Until this cycle the call sat inside
 * `withTimeoutOrNull(...)` on `Dispatchers.Default`, which had three consequences, all of them
 * visible in the Galaxy recette (`docs/DIAGNOSTIC-RUNTIME-IA-0.37.md`, défaut B):
 *
 *  1. the timeout could not fire — structured concurrency waits for the child it just
 *     cancelled, and that child was stuck in native code;
 *  2. the surrounding `mutex.withLock` never released, so **every later attempt was doomed
 *     regardless of the model** — exactly the "moteur interrompu puis délai dépassé" sequence
 *     reported twice;
 *  3. a thread of the CPU-sized `Dispatchers.Default` pool was immobilised for good.
 *
 * The work therefore runs on a dedicated single-thread executor, and the budget is applied to
 * *awaiting its result*, which is cancellable. When the budget expires the wedged thread is
 * abandoned rather than awaited, and the engine is marked unusable so the process can be
 * recycled — honest containment instead of a queue of doomed requests.
 */
internal class NativeInferenceEngine(private val context: Context) {
    private val mutex = Mutex()
    private var cachedEngine: Engine? = null

    @Volatile private var nativeExecutor: ExecutorService = newNativeExecutor()

    /** Set when a native call had to be abandoned: the engine object is then unsafe to reuse. */
    @Volatile private var wedged = false

    private fun newNativeExecutor(): ExecutorService =
        Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "inference-native").apply { isDaemon = true }
        }

    /**
     * Compiled-graph cache. Previously `":nocache"`, so every cold start repaid the full
     * preparation of a 3.66 GB model — a prime suspect for the load times that consumed the
     * whole budget (`docs/DIAGNOSTIC-RUNTIME-IA-0.37.md`, défaut C). `codeCacheDir` is the
     * directory Android intends for compiled artefacts and clears on application update, which
     * is exactly the desired invalidation.
     */
    private val graphCacheDir: File
        get() = File(context.codeCacheDir, "litertlm-graph").apply { mkdirs() }

    fun releaseEngine() {
        // Never close an engine whose native call is still in flight on the abandoned thread:
        // that is a native crash waiting to happen. Drop the reference and let the process be
        // recycled instead — the isolation boundary exists precisely to make that cheap.
        if (!wedged) {
            try {
                cachedEngine?.close()
            } catch (_: Throwable) {
            }
        }
        cachedEngine = null
    }

    /** Heap of *this* isolated process only. The system-level check that decides whether the
     *  engine may start at all lives in LocalAssistantRuntime, where InferenceMemoryPolicy is
     *  applied; this one only catches a heap already exhausted inside the engine process. */
    private fun isLowMemory(): Boolean = try {
        val rt = Runtime.getRuntime()
        val availableHeap = rt.maxMemory() - rt.totalMemory() + rt.freeMemory()
        availableHeap < 96 * 1024 * 1024L
    } catch (_: Throwable) {
        false
    }

    /** SEVERE and above (throttling already engaged by the OS) refuses new inference rather than
     *  adding sustained CPU load on top of an already-hot device; below that, no restriction. */
    private fun isThermalCritical(): Boolean = try {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
        (pm?.currentThermalStatus ?: android.os.PowerManager.THERMAL_STATUS_NONE) >=
            android.os.PowerManager.THERMAL_STATUS_SEVERE
    } catch (_: Throwable) {
        false
    }

    private fun engineConfig(modelFile: File, budget: InferenceBudget) = EngineConfig(
        modelPath = modelFile.absolutePath,
        backend = Backend.CPU(),
        maxNumTokens = budget.maxNumTokens,
        cacheDir = graphCacheDir.absolutePath,
    )

    private fun configSummary(budget: InferenceBudget): String =
        "backend CPU · maxNumTokens ${budget.maxNumTokens} · maxOutputToken ${budget.maxOutputToken} · " +
            "cache ${graphCacheDir.absolutePath}"

    /**
     * Native logging was pinned to [LogSeverity.INFINITY], silencing every trace the native
     * library produces — a direct reason the root cause could not be established since the 0.33
     * recette (`docs/DIAGNOSTIC-RUNTIME-IA-0.37.md`, défaut E). Diagnostics runs now let the
     * native side speak, so [InferenceProcessForensics.logTail] has something to collect.
     */
    private fun applyLogSeverity(verbose: Boolean) {
        runCatching {
            Engine.setNativeMinLogSeverity(if (verbose) LogSeverity.INFO else LogSeverity.ERROR)
        }
    }

    private fun getOrInitEngine(modelFile: File, budget: InferenceBudget): Engine {
        cachedEngine?.let { return it }
        val engine = Engine(engineConfig(modelFile, budget))
        engine.initialize()
        cachedEngine = engine
        // A freshly built engine is owned by the current executor, so closing it is safe again.
        wedged = false
        return engine
    }

    /**
     * Runs [block] on the dedicated native thread and waits at most [budgetMs] for it.
     *
     * Returns `null` on expiry **without waiting for the native call**, which is the whole point:
     * a blocking JNI call cannot be cancelled, so the only truthful options are to abandon it or
     * to hang forever. Abandoning it costs one thread in a process built to be disposable.
     */
    private suspend fun <T> runNative(budgetMs: Long, block: () -> T): T? {
        val deferred = CompletableDeferred<Result<T>>()
        val executor = nativeExecutor
        try {
            executor.execute { deferred.complete(runCatching(block)) }
        } catch (t: Throwable) {
            // The executor was discarded between reading it and submitting: the engine is being
            // recycled. Reported as an engine failure, never silently swallowed.
            throw LocalInferenceUnavailable(
                AssistantFallbackReason.ENGINE_START_FAILED,
                "Le moteur d'inférence local est en cours de redémarrage.",
                t,
            )
        }

        val outcome = withTimeoutOrNull(budgetMs) { deferred.await() }
        if (outcome == null) {
            wedged = true
            cachedEngine = null
            runCatching { executor.shutdownNow() }
            nativeExecutor = newNativeExecutor()
            return null
        }
        return outcome.getOrThrow()
    }

    /**
     * Raw prompt in, raw model output out — deliberately outside `interpret()`'s memory/thermal
     * refusal and production timeout, both of which are part of the pipeline this smoke test
     * exists to audit rather than reproduce (Galaxy recette, point 1: "Cesser de diagnostiquer
     * Gemma par l'intermédiaire de l'Assistant"). Never throws: every outcome, including a
     * timeout or a native failure, comes back as data inside [RawInferenceMetrics] so a tester
     * always gets a report, not another opaque failure.
     */
    suspend fun rawInfer(
        prompt: String,
        timeoutMs: Long,
        budget: InferenceBudget,
        system: String? = null,
    ): RawInferenceMetrics {
        // A wedged engine used to make every later attempt hang on a mutex that could not be
        // released. Saying so immediately is both faster and truthful.
        if (!mutex.tryLock()) return busyMetrics(prompt, timeoutMs, budget)
        try {
            return measuredRawInfer(prompt, timeoutMs, budget, system)
        } finally {
            mutex.unlock()
        }
    }

    private fun busyMetrics(prompt: String, timeoutMs: Long, budget: InferenceBudget) = baseMetrics(
        prompt = prompt,
        timeoutMs = timeoutMs,
        budget = budget,
        terminationReason = "ENGINE_BUSY",
        errorMessage = "Une inférence précédente occupe encore le moteur natif. " +
            "Fermer puis rouvrir l'écran relance le processus d'inférence.",
    )

    private fun baseMetrics(
        prompt: String,
        timeoutMs: Long,
        budget: InferenceBudget,
        terminationReason: String,
        errorMessage: String? = null,
    ): RawInferenceMetrics {
        val selected = assistantSelectedCard(context)
        return RawInferenceMetrics(
            prompt = prompt,
            modelId = selected.id,
            modelTitle = selected.title,
            engineWasAlreadyWarm = cachedEngine != null,
            loadDurationMs = 0,
            generationDurationMs = 0,
            totalDurationMs = 0,
            timeoutBudgetMs = timeoutMs,
            timedOut = false,
            terminationReason = terminationReason,
            errorMessage = errorMessage,
            inferencePid = InferenceProcessProbes.pid(),
            engineConfigSummary = configSummary(budget),
        )
    }

    private suspend fun measuredRawInfer(
        prompt: String,
        timeoutMs: Long,
        budget: InferenceBudget,
        system: String? = null,
    ): RawInferenceMetrics {
        applyLogSeverity(verbose = true)
        // Un seul point de résolution : la carte choisie, son fichier, sa taille attendue, son
        // empreinte et son reçu viennent ensemble ou pas du tout. Les trois sites qui les
        // résolvaient séparément pouvaient chacun en manquer un.
        val installed = assistantInstalledModel(context)
        val modelFile = installed?.file

        val thermalAtStart = InferenceProcessProbes.thermalStatusLabel(context)
        val systemBefore = InferenceProcessProbes.systemMemory(context)
        val pssBefore = InferenceProcessProbes.memoryInfo()?.totalPss?.toLong() ?: 0L
        val cacheBytes = InferenceProcessProbes.directorySizeBytes(graphCacheDir)
        val (magic, formatRecognised) = modelFile
            ?.let { InferenceProcessProbes.modelSignature(it) }
            ?: ("" to false)
        var pssAfterLoad = pssBefore
        val totalStart = System.nanoTime()

        var loadDurationMs = 0L
        var generationDurationMs = 0L
        var terminationReason = "ERROR"
        var errorClass: String? = null
        var errorMessage: String? = null
        var rawResponse: String? = null
        var nativeBenchmarkReport: String? = null
        var timedOut = false
        val warm = cachedEngine != null

        if (installed == null || !modelFile!!.isFile || modelFile.length() != installed.expectedBytes) {
            terminationReason = "MODEL_NOT_INSTALLED"
            errorMessage = "Modèle local absent."
        } else if (!verifyModelWithReceipt(modelFile, installed.expectedBytes, installed.digest, installed.receipt)) {
            releaseEngine()
            modelFile.delete()
            installed.receipt.delete()
            terminationReason = "MODEL_FILE_ALTERED"
            errorMessage = "Modèle altéré : réinstallation nécessaire."
        } else {
            try {
                val loadStart = System.nanoTime()
                val engine = runNative(timeoutMs) { getOrInitEngine(modelFile, budget) }
                loadDurationMs = if (warm) 0L else (System.nanoTime() - loadStart) / 1_000_000L
                pssAfterLoad = InferenceProcessProbes.memoryInfo()?.totalPss?.toLong() ?: pssBefore
                if (engine == null) {
                    timedOut = true
                    terminationReason = "TIMEOUT"
                    errorMessage = "Le chargement du modèle n'a pas abouti dans le délai imparti."
                } else {
                    val genStart = System.nanoTime()
                    val remaining = (timeoutMs - loadDurationMs).coerceAtLeast(1_000L)
                    // Cycle 0.38 : le test peut désormais envoyer les instructions réelles de
                    // la production. Le test de la 0.37 n'envoyait qu'une invite nue, donc ne
                    // mesurait jamais la préchauffe qui bloquait l'Assistant.
                    val outcome = runNative(remaining) { generate(engine, system, prompt, budget) }
                    generationDurationMs = (System.nanoTime() - genStart) / 1_000_000L
                    if (outcome == null) {
                        timedOut = true
                        terminationReason = "TIMEOUT"
                        errorMessage = "Aucune réponse du modèle dans le délai imparti."
                    } else {
                        rawResponse = outcome.first
                        nativeBenchmarkReport = outcome.second
                        terminationReason = "COMPLETED"
                    }
                }
            } catch (t: Throwable) {
                if (t is OutOfMemoryError || t is Error) releaseEngine()
                terminationReason = "ERROR"
                errorClass = t.javaClass.name
                errorMessage = t.message ?: t.javaClass.simpleName
            }
        }

        val totalDurationMs = (System.nanoTime() - totalStart) / 1_000_000L
        val systemAfter = InferenceProcessProbes.systemMemory(context)
        val detailed = InferenceProcessProbes.memoryInfo()
        val pssAfter = detailed?.totalPss?.toLong() ?: 0L
        val (rssKb, rssPeakKb) = InferenceProcessProbes.procStatusKb()
        val characters = rawResponse?.length ?: 0
        val estimatedTokens = RawInferenceReport.estimateTokens(characters)

        // La carte du modèle choisi, même quand aucun fichier n'est installé : un rapport qui
        // ne nomme pas le modèle mesuré ne sert à rien dans un comparatif.
        val selected = assistantSelectedCard(context)
        return RawInferenceMetrics(
            prompt = prompt,
            modelId = selected.id,
            modelTitle = selected.title,
            engineWasAlreadyWarm = warm,
            loadDurationMs = loadDurationMs,
            generationDurationMs = generationDurationMs,
            totalDurationMs = totalDurationMs,
            timeoutBudgetMs = timeoutMs,
            timedOut = timedOut,
            terminationReason = terminationReason,
            errorClass = errorClass,
            errorMessage = errorMessage,
            rawResponse = rawResponse,
            responseCharacters = characters,
            estimatedTokens = estimatedTokens,
            estimatedTokensPerSecond = RawInferenceReport.estimateTokensPerSecond(estimatedTokens, generationDurationMs),
            nativeBenchmarkReport = nativeBenchmarkReport,
            thermalStatusAtStart = thermalAtStart,
            systemAvailableRamBeforeBytes = systemBefore?.availMem ?: 0L,
            systemAvailableRamAfterBytes = systemAfter?.availMem ?: 0L,
            processPssBeforeKb = pssBefore,
            processPssAfterKb = pssAfter,
            processPssPeakKb = maxOf(pssBefore, pssAfterLoad, pssAfter),
            inferencePid = InferenceProcessProbes.pid(),
            inferenceProcessStarted = !warm,
            modelPath = modelFile?.absolutePath,
            modelSizeBytes = modelFile?.length() ?: 0L,
            modelFormatMagic = magic,
            modelFormatRecognised = formatRecognised,
            modelCacheHit = cacheBytes > 0,
            modelCacheBytes = cacheBytes,
            engineConfigSummary = configSummary(budget),
            systemCharacters = system?.length ?: 0,
            promptCharacters = prompt.length,
            contextWindowTokens = budget.maxNumTokens,
            outputBudgetTokens = budget.maxOutputToken,
            nativeHeapAllocatedBytes = InferenceProcessProbes.nativeHeapAllocatedBytes(),
            javaHeapUsedBytes = InferenceProcessProbes.javaHeapUsedBytes(),
            javaHeapMaxBytes = InferenceProcessProbes.javaHeapMaxBytes(),
            nativePssKb = detailed?.nativePss?.toLong() ?: 0L,
            dalvikPssKb = detailed?.dalvikPss?.toLong() ?: 0L,
            processRssKb = rssKb,
            processRssPeakKb = rssPeakKb,
            systemTotalRamBytes = systemBefore?.totalMem ?: 0L,
            systemLowMemoryThresholdBytes = systemBefore?.threshold ?: 0L,
            systemLowMemory = systemAfter?.lowMemory ?: false,
            thermalStatusAtEnd = InferenceProcessProbes.thermalStatusLabel(context),
        )
    }

    /**
     * One conversation, one message. Returns the text and, when the library exposes it, its own
     * benchmark accounting — reached by reflection because this module cannot verify from source
     * whether that accessor is enabled in litertlm-android 0.16.0 (see `DECISIONS.md`), and a
     * hard reference would fail a build this environment cannot compile to check.
     */
    private fun generate(
        engine: Engine,
        system: String?,
        request: String,
        budget: InferenceBudget,
    ): Pair<String, String?> {
        val convConfig = ConversationConfig(
            systemInstruction = system?.let { Contents.of(it) },
            automaticToolCalling = false,
            maxOutputToken = budget.maxOutputToken,
            samplerConfig = SamplerConfig(topK = 1, topP = 1.0, temperature = 0.0),
            thinkingConfig = ThinkingConfig(enableThinking = false),
        )
        return engine.createConversation(convConfig).use { conversation ->
            val text = conversation.sendMessage(request).toString()
            val benchmark = runCatching {
                conversation.javaClass.methods
                    .firstOrNull { it.name == "getBenchmarkInfo" && it.parameterCount == 0 }
                    ?.invoke(conversation)?.toString()
            }.getOrNull()
            text to benchmark
        }
    }

    suspend fun interpret(
        system: String,
        request: String,
        budget: InferenceBudget,
        timeoutMs: Long,
    ): String {
        // Same reasoning as rawInfer: refusing immediately beats queueing behind a native call
        // that cannot be cancelled, which is what produced the repeated "délai dépassé".
        if (!mutex.tryLock()) throw LocalInferenceUnavailable(
            AssistantFallbackReason.ENGINE_START_FAILED,
            "Le moteur local traite déjà une demande.",
        )
        return try {
            applyLogSeverity(verbose = false)
            if (isLowMemory()) throw LocalInferenceUnavailable(
                AssistantFallbackReason.SYSTEM_MEMORY_LOW,
                "Mémoire vive insuffisante pour exécuter l'inférence locale en toute sécurité.",
            )
            if (isThermalCritical()) throw LocalInferenceUnavailable(
                AssistantFallbackReason.DEVICE_TOO_HOT,
                "Appareil en surchauffe : inférence locale temporairement suspendue pour laisser le système refroidir.",
            )
            val installed = assistantInstalledModel(context) ?: throw LocalInferenceUnavailable(
                AssistantFallbackReason.MODEL_NOT_INSTALLED, "Modèle local absent.",
            )
            val modelFile = installed.file
            if (!modelFile.isFile || modelFile.length() != installed.expectedBytes)
                throw LocalInferenceUnavailable(
                    AssistantFallbackReason.MODEL_NOT_INSTALLED, "Modèle local absent.",
                )
            if (!verifyModelWithReceipt(modelFile, installed.expectedBytes, installed.digest, installed.receipt)) {
                releaseEngine()
                modelFile.delete()
                installed.receipt.delete()
                throw LocalInferenceUnavailable(
                    AssistantFallbackReason.MODEL_FILE_ALTERED, "Modèle altéré : réinstallation nécessaire.",
                )
            }
            require(system.length <= 12000 && request.length <= 24000)
            try {
                // Le budget couvre le TOUR, pas chaque etape. Il etait applique deux fois —
                // une au chargement, une a la generation — donc le service pouvait travailler
                // jusqu'a 2 x turnTimeoutMs pendant que le client, lui, abandonnait a
                // turnTimeoutMs + 10 s. Consequences observees a chaque recette depuis la
                // 0.34 : l'utilisateur voit « delai depasse », le thread natif continue, et le
                // tour SUIVANT echoue sur `tryLock` avec « le moteur traite deja une demande ».
                // rawInfer faisait deja le calcul correct ; interpret ne le faisait pas.
                val deadline = System.nanoTime() + timeoutMs * 1_000_000L
                fun remaining(): Long = ((deadline - System.nanoTime()) / 1_000_000L).coerceAtLeast(1_000L)
                val engine = runNative(remaining()) { getOrInitEngine(modelFile, budget) }
                    ?: throw LocalInferenceUnavailable(
                        AssistantFallbackReason.TIMEOUT, "Le modèle local n'a pas fini de se charger à temps.",
                    )
                val answer = runNative(remaining()) { generate(engine, system, request, budget) }
                    ?: throw LocalInferenceUnavailable(
                        AssistantFallbackReason.TIMEOUT, "Le modèle local n'a pas répondu dans le délai imparti.",
                    )
                answer.first.also { require(it.length <= 32000) }
            } catch (t: Throwable) {
                if (t is OutOfMemoryError || t is Error) releaseEngine()
                throw t
            }
        } finally {
            mutex.unlock()
        }
    }
}
