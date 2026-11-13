package com.programmesport.adaptive

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.ExperimentalApi
import com.google.ai.edge.litertlm.ExperimentalFlags
import com.google.ai.edge.litertlm.LogSeverity
import com.google.ai.edge.litertlm.ThinkingConfig
import com.programmesport.AssistantFallbackReason
import com.programmesport.ChatConversation
import com.programmesport.ChatReply
import com.programmesport.InferenceBudget
import com.programmesport.LocalInferenceUnavailable
import com.programmesport.RawInferenceMetrics
import com.programmesport.RawInferenceReport
import java.io.File
import kotlinx.coroutines.sync.Mutex

/**
 * Le moteur LiteRT-LM du processus isolé `:inference`, et la conversation persistante qu'il porte.
 *
 * ## Ce que le cycle 0.42 change
 *
 * La 0.41 ouvrait une conversation neuve à chaque message, sur le seul processeur central, et ne
 * rendait rien avant la fin de la génération. Le banc réel l'a mesuré : c'est ce qui faisait
 * dépasser la minute. Ici :
 *
 *  · **une conversation persistante** ([LiteRtChat]) : la préface — instructions et profil — est
 *    préremplie une fois, à l'ouverture de l'Assistant ([prepare]) ; chaque tour n'envoie que le
 *    message ;
 *  · **la diffusion** : chaque fragment part vers l'écran dès qu'il existe ;
 *  · **l'interruption** : [cancel] arrête la génération en cours ;
 *  · **le GPU quand il marche vraiment** : en mode automatique, le GPU est ouvert ET éprouvé par
 *    une génération réelle avant de servir. S'il échoue — exception, ou mort du processus pendant
 *    l'essai — l'échec est consigné sur l'appareil et le processeur central prend le relais, sans
 *    nouvel essai sur ce fichier. Une mort du processus est donc payée une fois, jamais deux.
 *
 * ## Pourquoi l'attente native passe par un fil dédié
 *
 * Un appel JNI bloquant ne s'annule pas. Le travail natif tourne sur un exécuteur à un fil ;
 * l'attente de son résultat, elle, est bornée ([runNative]). Au-delà, le propriétaire natif est
 * mis en quarantaine jusqu'au retour de JNI et à la fermeture sur ce même fil. Aucun second
 * chargement n'est démarré en parallèle ; un JNI bloqué reste un blocage explicite.
 */
internal class NativeInferenceEngine(private val context: Context) {
    private val mutex = Mutex()
    private val releaseEpoch = java.util.concurrent.atomic.AtomicLong()
    private fun requireCurrent(epoch: Long) {
        if (releaseEpoch.get() != epoch) throw kotlinx.coroutines.CancellationException("Native inference retired")
    }

    @Volatile private var chat: LiteRtChat? = null
    private var chatKey: String? = null

    /** Ce qui s'est passé à la dernière ouverture : processeur retenu, raison d'un repli GPU. */
    @Volatile var lastBackendNote: String = ""
        private set

    private val nativeWorker = NativeTaskWorker(::closeEngineOnWorker)

    /** Graphes compilés et poids réorganisés : le second démarrage en profite (0,2 s contre 3,3 s mesurés). */
    private val graphCacheDir: File
        get() = File(context.codeCacheDir, "litertlm-graph").apply { mkdirs() }

    private val backendPrefs
        get() = context.getSharedPreferences(BACKEND_PREFS, Context.MODE_PRIVATE)

    fun releaseEngine() { releaseEpoch.incrementAndGet(); nativeWorker.release() }
    fun close() { releaseEpoch.incrementAndGet(); nativeWorker.close() }

    /** Only invoked on the native owner, after any in-progress JNI call has returned. */
    private fun closeEngineOnWorker() {
        val previous = chat
        chat = null
        chatKey = null
        runCatching { previous?.close() }
        runCatching { previous?.engine?.close() }
    }

    private fun isLowMemory(): Boolean = try {
        val rt = Runtime.getRuntime()
        val availableHeap = rt.maxMemory() - rt.totalMemory() + rt.freeMemory()
        availableHeap < 96 * 1024 * 1024L
    } catch (_: Throwable) {
        false
    }

    private fun isThermalCritical(): Boolean = try {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
        (pm?.currentThermalStatus ?: android.os.PowerManager.THERMAL_STATUS_NONE) >=
            android.os.PowerManager.THERMAL_STATUS_SEVERE
    } catch (_: Throwable) {
        false
    }

    private fun applyLogSeverity(verbose: Boolean) {
        runCatching { Engine.setNativeMinLogSeverity(if (verbose) LogSeverity.INFO else LogSeverity.ERROR) }
    }

    private suspend fun <T> runNative(budgetMs: Long, block: () -> T): T? =
        nativeWorker.run(budgetMs, block)

    // ------------------------------------------------------------------------------------------
    // Ouverture du moteur : GPU éprouvé, repli CPU sûr
    // ------------------------------------------------------------------------------------------

    /** Le fichier installé et vérifié, ou la raison exacte de son absence. */
    private suspend fun installedModelFile(expected: InferenceModelIdentity? = null): File {
        val installed = assistantInstalledModel(context) ?: throw LocalInferenceUnavailable(
            AssistantFallbackReason.MODEL_NOT_INSTALLED, "Modèle local absent.",
        )
        val modelFile = installed.file
        expected?.let { requireInferenceIdentity(it, assistantModelIdentity(context, installed.card)) }
        if (!modelFile.isFile || modelFile.length() != installed.expectedBytes) {
            val reason = modelPresenceRefusal(modelFile.isFile, modelFile.length(), installed.expectedBytes)
                ?: AssistantFallbackReason.MODEL_NOT_INSTALLED
            val message = if (reason == AssistantFallbackReason.MODEL_FILE_ALTERED)
                "Le fichier du modèle est présent, mais sa taille ne correspond pas au reçu. Il n'est pas absent."
            else "Modèle local absent."
            throw LocalInferenceUnavailable(reason, message)
        }
        if (!verifyModelWithReceipt(modelFile, installed.expectedBytes, installed.digest, installed.receipt)) {
            releaseEngine()
            // Preserve weights and receipt for local diagnosis. An invalid file cannot run,
            // but deleting gigabytes here would hide the cause and impose another download.
            throw LocalInferenceUnavailable(AssistantFallbackReason.MODEL_FILE_ALTERED, "Empreinte du modèle refusée ; fichier conservé pour diagnostic.")
        }
        expected?.let { requireInferenceIdentity(it, assistantModelIdentity(context)) }
        return modelFile
    }

    /**
     * Le moteur pour ce fichier, cette fenêtre et cette préférence de processeur. Bloquant : à
     * appeler sur le fil natif. Rend la durée d'ouverture (0 si le moteur était déjà ouvert).
     */
    @OptIn(ExperimentalApi::class)
    private fun openChat(modelFile: File, budget: InferenceBudget, preference: String): Pair<LiteRtChat, Long> {
        val key = com.programmesport.AssistantGenerationPolicy.engineKey(modelFile.absolutePath,modelFile.length(),modelFile.lastModified(),budget.maxNumTokens,budget.maxOutputToken,preference)
        chat?.let { if (chatKey == key) return it to 0L }
        closeEngineOnWorker()
        val started = System.nanoTime()
        applyLogSeverity(verbose = false)
        ExperimentalFlags.enableBenchmark = true
        val modelKey = "${modelFile.name}:${modelFile.length()}"
        val prefs = backendPrefs
        // Un essai GPU qui n'a jamais rendu compte a tué le processus : il ne sera pas refait.
        if (prefs.getString("gpu:$modelKey", null) == GPU_ATTEMPTING || prefs.getBoolean("gpu_busy:$modelKey", false)) {
            prefs.edit()
                .putString("gpu:$modelKey", GPU_FAILED)
                .putString("gpu_error:$modelKey", "Le processus d'inférence s'est arrêté pendant l'utilisation du GPU.")
                .putBoolean("gpu_busy:$modelKey", false)
                .commit()
        }
        val gpuState = prefs.getString("gpu:$modelKey", null)
        val tryGpu = when (preference) {
            BACKEND_CPU -> false
            BACKEND_GPU -> true
            else -> gpuState != GPU_FAILED
        }
        if (tryGpu) {
            prefs.edit().putString("gpu:$modelKey", GPU_ATTEMPTING).commit()
            var engine: Engine? = null
            try {
                engine = Engine(EngineConfig(modelPath = modelFile.absolutePath, backend = Backend.GPU(),
                    maxNumTokens = budget.maxNumTokens, cacheDir = graphCacheDir.absolutePath))
                engine.initialize()
                // Une ouverture réussie ne prouve pas qu'une génération réussira : l'essai réel tranche.
                engine.createConversation(ConversationConfig(samplerConfig = LiteRtChat.SAMPLER, maxOutputToken = 8,
                    thinkingConfig = ThinkingConfig(enableThinking = false))).use { probe ->
                    check(probe.sendMessage("Réponds seulement : OK").toString().isNotBlank()) { "le GPU a rendu une réponse vide" }
                }
                prefs.edit().putString("gpu:$modelKey", GPU_OK).remove("gpu_error:$modelKey").commit()
                lastBackendNote = "GPU éprouvé sur cet appareil."
                val opened = LiteRtChat(engine, "GPU", budget.maxNumTokens, budget.maxOutputToken)
                chat = opened
                chatKey = key
                return opened to (System.nanoTime() - started) / 1_000_000L
            } catch (t: Throwable) {
                runCatching { engine?.close() }
                val why = t.message ?: t.javaClass.simpleName
                prefs.edit().putString("gpu:$modelKey", GPU_FAILED).putString("gpu_error:$modelKey", why).commit()
                lastBackendNote = "GPU écarté ($why) : processeur central."
            }
        } else if (gpuState == GPU_FAILED) {
            lastBackendNote = "GPU écarté sur cet appareil (${prefs.getString("gpu_error:$modelKey", "échec antérieur")}) : processeur central."
        } else lastBackendNote = "Processeur central choisi dans les réglages."
        val engine = Engine(EngineConfig(modelPath = modelFile.absolutePath, backend = Backend.CPU(),
            maxNumTokens = budget.maxNumTokens, cacheDir = graphCacheDir.absolutePath))
        try {
            engine.initialize()
            val opened = LiteRtChat(engine, "CPU", budget.maxNumTokens, budget.maxOutputToken)
            chat = opened
            chatKey = key
            return opened to (System.nanoTime() - started) / 1_000_000L
        } catch (failure: Throwable) {
            runCatching { engine.close() }
            throw failure
        }
    }

    private fun guard() {
        if (isLowMemory()) throw LocalInferenceUnavailable(
            AssistantFallbackReason.SYSTEM_MEMORY_LOW,
            "Mémoire vive insuffisante pour exécuter l'inférence locale en toute sécurité.",
        )
        if (isThermalCritical()) throw LocalInferenceUnavailable(
            AssistantFallbackReason.DEVICE_TOO_HOT,
            "Appareil en surchauffe : inférence locale temporairement suspendue pour laisser le système refroidir.",
        )
    }

    // ------------------------------------------------------------------------------------------
    // Conversation
    // ------------------------------------------------------------------------------------------

    /**
     * Ouvre le moteur et préremplit la préface de [conversation], pendant que la personne écrit.
     * Rend le processeur retenu. Une préparation déjà faite ne coûte rien.
     */
    suspend fun prepare(conversation: ChatConversation, budget: InferenceBudget, preference: String, maxOutput: Int,
        expected: InferenceModelIdentity? = null, onEntered: () -> Unit = {}): String {
        val epoch = releaseEpoch.get()
        // A concurrent raw/chat request is not a preparation proof for this conversation.
        // Wait cancellably, then verify the selected file and perform this preparation.
        mutex.lock()
        try {
            requireCurrent(epoch)
            onEntered()
            guard()
            val modelFile = installedModelFile(expected)
            val opened = runNative(com.programmesport.InferenceBudgets.coldLoadTimeoutMs(budget)) {
                requireCurrent(epoch)
                expected?.let { requireInferenceIdentity(it, assistantModelIdentity(context)) }
                openChat(modelFile, budget, preference).first
            }
                ?: throw LocalInferenceUnavailable(
                    AssistantFallbackReason.TIMEOUT,
                    "Le fichier du modèle est présent, mais son chargement a dépassé le délai prévu. Ce n'est pas une absence de modèle.",
                )
            requireCurrent(epoch)
            runNative(com.programmesport.InferenceBudgets.coldLoadTimeoutMs(budget)) {
                requireCurrent(epoch)
                opened.prepare(conversation.copy(outputTokens=chatOutputLimit(conversation,budget,maxOutput))) }
                ?: throw LocalInferenceUnavailable(
                    AssistantFallbackReason.TIMEOUT,
                    "Le fichier du modèle est chargé, mais la préparation de la conversation a dépassé le délai prévu. Ce n'est pas une absence de modèle.",
                )
            expected?.let { requireInferenceIdentity(it, assistantModelIdentity(context)) }
            requireCurrent(epoch)
            return opened.backend
        } finally {
            mutex.unlock()
        }
    }

    /** Un tour : [onChunk] reçoit chaque fragment, le retour porte le texte entier et les mesures. */
    suspend fun chat(
        conversation: ChatConversation,
        message: String,
        budget: InferenceBudget,
        preference: String,
        maxOutput: Int,
        expected: InferenceModelIdentity? = null,
        onEntered: () -> Unit = {},
        stop: NativeChatStop = NativeChatStop(),
        onChunk: (String) -> Unit,
    ): ChatReply {
        val epoch = releaseEpoch.get()
        // Preparation may still hold the gate while the first message arrives. Wait
        // cancellably inside the client's bounded request instead of reporting a fake
        // unavailable model. Unlock only after this request actually acquired the gate.
        if (stop.requested) return ChatReply("", stopped = true, modelId = expected?.modelId)
        mutex.lock()
        try {
            requireCurrent(epoch)
            if (stop.requested) return ChatReply("", stopped = true, modelId = expected?.modelId)
            onEntered()
            guard()
            require(conversation.preface.length <= 12_000 && message.length <= 16_000)
            val modelFile = installedModelFile(expected)
            // Cold open has its own budget. Generation then receives the whole turn, not the
            // remainder of a clock already spent mapping the file.
            val (opened, startMs) = runNative(com.programmesport.InferenceBudgets.coldLoadTimeoutMs(budget)) {
                requireCurrent(epoch)
                expected?.let { requireInferenceIdentity(it, assistantModelIdentity(context)) }
                openChat(modelFile, budget, preference)
            }
                ?: throw LocalInferenceUnavailable(
                    AssistantFallbackReason.TIMEOUT,
                    "Le fichier du modèle est présent, mais son chargement a dépassé le délai prévu. Ce n'est pas une absence de modèle.",
                )
            val modelKey = "${modelFile.name}:${modelFile.length()}"
            val onGpu = opened.backend == "GPU"
            if (onGpu) backendPrefs.edit().putBoolean("gpu_busy:$modelKey", true).commit()
            val reply = try {
                requireCurrent(epoch)
                runNative(budget.turnTimeoutMs + LiteRtChat.CANCEL_GRACE_MS) {
                    requireCurrent(epoch)
                    opened.send(conversation.copy(outputTokens=chatOutputLimit(conversation,budget,maxOutput)), message, budget.turnTimeoutMs,
                        { chunk -> if (releaseEpoch.get() == epoch) onChunk(chunk) }, stop)
                } ?: throw LocalInferenceUnavailable(
                    AssistantFallbackReason.TIMEOUT,
                    "Le modèle local n'a pas répondu dans le délai imparti. Le fichier est toujours installé.",
                )
            } finally {
                if (onGpu) backendPrefs.edit().putBoolean("gpu_busy:$modelKey", false).commit()
            }
            expected?.let { requireInferenceIdentity(it, assistantModelIdentity(context)) }
            requireCurrent(epoch)
            return reply.copy(stats = reply.stats.copy(engineStartMs = startMs))
        } catch (t: Throwable) {
            if (t is OutOfMemoryError || t is Error) releaseEngine()
            throw t
        } finally {
            mutex.unlock()
        }
    }

    /** Arrête la génération en cours. Appelable depuis n'importe quel fil, sans attendre le verrou. */
    fun cancel() {
        chat?.cancel()
    }

    /** La conversation du moteur sera reconstruite au prochain tour, depuis l'historique enregistré. */
    fun forget() = releaseEngine()

    /** Oublie les échecs GPU consignés : la prochaine ouverture en mode automatique réessaiera. */
    fun resetGpuVerdicts() {
        val prefs = backendPrefs
        prefs.edit().apply { prefs.all.keys.filter { it.startsWith("gpu") }.forEach { remove(it) } }.commit()
        lastBackendNote = "Échecs GPU oubliés : le prochain démarrage réessaiera le GPU."
    }

    // ------------------------------------------------------------------------------------------
    // Test brut (Diagnostics)
    // ------------------------------------------------------------------------------------------

    /**
     * Invite brute, réponse brute, mesures — sans le pipeline de l'Assistant, pour séparer « le
     * modèle » de « ce qu'on lui envoie ». Ne lève jamais : tout échec est une valeur du rapport.
     * Ferme la conversation persistante d'abord : un moteur ne garde qu'une conversation vivante.
     */
    suspend fun rawInfer(
        prompt: String,
        timeoutMs: Long,
        budget: InferenceBudget,
        system: String? = null,
        preference: String = BACKEND_AUTO,
    ): RawInferenceMetrics {
        val epoch = releaseEpoch.get()
        if (!mutex.tryLock()) return baseMetrics(prompt, timeoutMs, budget, "ENGINE_BUSY",
            "Une inférence précédente occupe encore le moteur natif. Le moteur restera indisponible tant que cet appel n'est pas terminé.")
        try {
            requireCurrent(epoch)
            return measuredRawInfer(prompt, timeoutMs, budget, system, preference, epoch)
        } finally {
            mutex.unlock()
        }
    }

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
            engineWasAlreadyWarm = chat != null,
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

    private fun configSummary(budget: InferenceBudget): String =
        "backend ${chat?.backend ?: "non ouvert"} · maxNumTokens ${budget.maxNumTokens} · " +
            "maxOutputToken ${budget.maxOutputToken} · cache ${graphCacheDir.absolutePath}" +
            lastBackendNote.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()

    private suspend fun measuredRawInfer(
        prompt: String,
        timeoutMs: Long,
        budget: InferenceBudget,
        system: String?,
        preference: String,
        epoch: Long,
    ): RawInferenceMetrics {
        val installed = assistantInstalledModel(context)
        val modelFile = installed?.file
        val thermalAtStart = InferenceProcessProbes.thermalStatusLabel(context)
        val systemBefore = InferenceProcessProbes.systemMemory(context)
        val pssBefore = InferenceProcessProbes.memoryInfo()?.totalPss?.toLong() ?: 0L
        val cacheBytes = InferenceProcessProbes.directorySizeBytes(graphCacheDir)
        val (magic, formatRecognised) = modelFile?.let { InferenceProcessProbes.modelSignature(it) } ?: ("" to false)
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
        val warm = chat != null

        if (installed == null || !modelFile!!.isFile) {
            terminationReason = "MODEL_NOT_INSTALLED"
            errorMessage = "Modèle local absent."
        } else if (modelFile.length() != installed.expectedBytes) {
            terminationReason = "MODEL_FILE_ALTERED"
            errorMessage = "Le fichier du modèle est présent, mais sa taille ne correspond pas au reçu. Il n'est pas absent."
        } else if (!verifyModelWithReceipt(modelFile, installed.expectedBytes, installed.digest, installed.receipt)) {
            releaseEngine()
            // Retain the mismatching file/receipt as diagnostic evidence.
            terminationReason = "MODEL_FILE_ALTERED"
            errorMessage = "Empreinte du modèle refusée ; fichier conservé pour diagnostic."
        } else {
            try {
                val loadStart = System.nanoTime()
                val opened = runNative(timeoutMs) {
                    requireCurrent(epoch)
                    applyLogSeverity(verbose = true)
                    openChat(modelFile, budget, preference).first.also { it.invalidate() }
                }
                loadDurationMs = if (warm) 0L else (System.nanoTime() - loadStart) / 1_000_000L
                pssAfterLoad = InferenceProcessProbes.memoryInfo()?.totalPss?.toLong() ?: pssBefore
                if (opened == null) {
                    timedOut = true
                    terminationReason = "TIMEOUT"
                    errorMessage = "Le chargement du modèle n'a pas abouti dans le délai imparti."
                } else {
                    val genStart = System.nanoTime()
                    val remaining = (timeoutMs - loadDurationMs).coerceAtLeast(1_000L)
                    requireCurrent(epoch)
                    val outcome = runNative(remaining) { requireCurrent(epoch); generateOnce(opened.engine, system, prompt, budget) }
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
                if (t is kotlinx.coroutines.CancellationException) throw t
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

    /** Une conversation jetable, un message ; le compte rendu natif quand le moteur le fournit. */
    @OptIn(ExperimentalApi::class)
    private fun generateOnce(engine: Engine, system: String?, request: String, budget: InferenceBudget): Pair<String, String?> {
        val config = ConversationConfig(
            systemInstruction = system?.let { Contents.of(it) },
            automaticToolCalling = false,
            maxOutputToken = budget.maxOutputToken,
            samplerConfig = LiteRtChat.SAMPLER,
            thinkingConfig = ThinkingConfig(enableThinking = false),
        )
        return engine.createConversation(config).use { conversation ->
            val text = conversation.sendMessage(request).toString()
            val benchmark = runCatching { conversation.getBenchmarkInfo().toString() }.getOrNull()
            text to benchmark
        }
    }

    companion object {
        const val BACKEND_PREFS = "inference-backend"
        const val BACKEND_AUTO = "auto"
        const val BACKEND_CPU = "cpu"
        const val BACKEND_GPU = "gpu"
        private const val GPU_ATTEMPTING = "attempting"
        private const val GPU_OK = "ok"
        private const val GPU_FAILED = "failed"
    }
}
