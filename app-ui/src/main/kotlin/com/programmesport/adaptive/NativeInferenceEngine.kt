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
import com.programmesport.LocalInferenceUnavailable
import com.programmesport.RawInferenceMetrics
import com.programmesport.RawInferenceReport
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Owns the native LiteRT-LM engine. Only ever instantiated inside the isolated
 * `:inference` process (see [InferenceService]): a native allocation failure or an
 * OS low-memory kill here terminates that process alone, never the UI process.
 * A reduced KV-cache (maxNumTokens) and output budget trade sophistication for the
 * stability/thermal soutenability the project now prioritises over latency.
 */
internal class NativeInferenceEngine(private val context: Context) {
    private val mutex = Mutex()
    private var cachedEngine: Engine? = null

    fun releaseEngine() {
        try {
            cachedEngine?.close()
        } catch (_: Throwable) {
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

    private fun getOrInitEngine(modelFile: java.io.File): Engine {
        cachedEngine?.let { return it }
        Engine.setNativeMinLogSeverity(LogSeverity.INFINITY)
        val config = EngineConfig(
            modelPath = modelFile.absolutePath,
            backend = Backend.CPU(),
            maxNumTokens = 1536,
            cacheDir = ":nocache"
        )
        val engine = Engine(config)
        engine.initialize()
        cachedEngine = engine
        return engine
    }

    /** Human label only; never used to gate the smoke test itself (point 1 of the Galaxy
     *  recette: this path exists precisely to observe the raw model without our own refusal
     *  logic standing in the way, but the thermal reading is still worth recording). */
    private fun thermalStatusLabel(): String = try {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
        when (pm?.currentThermalStatus ?: android.os.PowerManager.THERMAL_STATUS_NONE) {
            android.os.PowerManager.THERMAL_STATUS_NONE -> "NONE"
            android.os.PowerManager.THERMAL_STATUS_LIGHT -> "LIGHT"
            android.os.PowerManager.THERMAL_STATUS_MODERATE -> "MODERATE"
            android.os.PowerManager.THERMAL_STATUS_SEVERE -> "SEVERE"
            android.os.PowerManager.THERMAL_STATUS_CRITICAL -> "CRITICAL"
            android.os.PowerManager.THERMAL_STATUS_EMERGENCY -> "EMERGENCY"
            android.os.PowerManager.THERMAL_STATUS_SHUTDOWN -> "SHUTDOWN"
            else -> "inconnu"
        }
    } catch (_: Throwable) {
        "inconnu"
    }

    private fun systemAvailableRamBytes(): Long = try {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
        val info = android.app.ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(info)
        info.availMem
    } catch (_: Throwable) {
        0L
    }

    /** PSS of *this* isolated `:inference` process only — the figure that actually reflects
     *  the native model's footprint, unlike the system-wide reading above. */
    private fun processPssKb(): Long = try {
        val info = android.os.Debug.MemoryInfo()
        android.os.Debug.getMemoryInfo(info)
        info.totalPss.toLong()
    } catch (_: Throwable) {
        0L
    }

    /**
     * Raw prompt in, raw model output out — deliberately outside `interpret()`'s memory/thermal
     * refusal and 28 s production timeout, both of which are part of the pipeline this smoke
     * test exists to audit rather than reproduce (Galaxy recette, point 1: "Cesser de
     * diagnostiquer Gemma par l'intermédiaire de l'Assistant"). Never throws: every outcome,
     * including a timeout or a native crash, comes back as data inside [RawInferenceMetrics] so
     * a tester always gets a report, not another opaque failure.
     */
    suspend fun rawInfer(prompt: String, timeoutMs: Long): RawInferenceMetrics = mutex.withLock {
        withContext(Dispatchers.Default) {
            val selected = assistantSelectedModel()
            val modelFile = assistantModelFile(context)
            val receiptFile = assistantReceiptFile(context)
            val thermalAtStart = thermalStatusLabel()
            val ramBefore = systemAvailableRamBytes()
            val pssBefore = processPssKb()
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
            var warm = false

            if (!modelFile.isFile || modelFile.length() != selected.bytes) {
                terminationReason = "MODEL_NOT_INSTALLED"
                errorMessage = "Modèle local absent."
            } else if (!verifyModelWithReceipt(modelFile, selected.bytes, selected.sha256, receiptFile)) {
                releaseEngine()
                modelFile.delete()
                receiptFile.delete()
                terminationReason = "MODEL_FILE_ALTERED"
                errorMessage = "Modèle altéré : réinstallation nécessaire."
            } else {
                try {
                    warm = cachedEngine != null
                    val loadStart = System.nanoTime()
                    val engine = getOrInitEngine(modelFile)
                    loadDurationMs = if (warm) 0L else (System.nanoTime() - loadStart) / 1_000_000L
                    pssAfterLoad = processPssKb()
                    coroutineContext.ensureActive()
                    val genStart = System.nanoTime()
                    val outcome = kotlinx.coroutines.withTimeoutOrNull(timeoutMs) {
                        val convConfig = ConversationConfig(
                            systemInstruction = null,
                            automaticToolCalling = false,
                            maxOutputToken = 768,
                            samplerConfig = SamplerConfig(topK = 1, topP = 1.0, temperature = 0.0),
                            thinkingConfig = ThinkingConfig(enableThinking = false),
                        )
                        engine.createConversation(convConfig).use { conversation ->
                            val text = conversation.sendMessage(prompt).toString()
                            // Best-effort: litertlm-android may expose a native benchmark accessor
                            // (initTime/timeToFirstToken/tokensPerSecond) behind a flag this
                            // module cannot verify it can set from Kotlin without risking a build
                            // this environment cannot compile to check. Reflection lets the smoke
                            // test surface it automatically if present, and degrade to the
                            // wall-clock/estimated figures below if it is not — never crash either way.
                            val benchmark = runCatching {
                                conversation.javaClass.methods
                                    .firstOrNull { it.name == "getBenchmarkInfo" && it.parameterCount == 0 }
                                    ?.invoke(conversation)?.toString()
                            }.getOrNull()
                            text to benchmark
                        }
                    }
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
                } catch (t: Throwable) {
                    if (t is OutOfMemoryError || t is Error) releaseEngine()
                    terminationReason = "ERROR"
                    errorClass = t.javaClass.name
                    errorMessage = t.message ?: t.javaClass.simpleName
                }
            }

            val totalDurationMs = (System.nanoTime() - totalStart) / 1_000_000L
            val ramAfter = systemAvailableRamBytes()
            val pssAfter = processPssKb()
            val characters = rawResponse?.length ?: 0
            val estimatedTokens = RawInferenceReport.estimateTokens(characters)
            RawInferenceMetrics(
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
                systemAvailableRamBeforeBytes = ramBefore,
                systemAvailableRamAfterBytes = ramAfter,
                processPssBeforeKb = pssBefore,
                processPssAfterKb = pssAfter,
                processPssPeakKb = maxOf(pssBefore, pssAfterLoad, pssAfter),
            )
        }
    }

    suspend fun interpret(system: String, request: String): String = mutex.withLock {
        withContext(Dispatchers.Default) {
            if (isLowMemory()) throw LocalInferenceUnavailable(
                AssistantFallbackReason.SYSTEM_MEMORY_LOW,
                "Mémoire vive insuffisante pour exécuter l'inférence locale en toute sécurité.",
            )
            if (isThermalCritical()) throw LocalInferenceUnavailable(
                AssistantFallbackReason.DEVICE_TOO_HOT,
                "Appareil en surchauffe : inférence locale temporairement suspendue pour laisser le système refroidir.",
            )
            val selected = assistantSelectedModel()
            val modelFile = assistantModelFile(context)
            val receiptFile = assistantReceiptFile(context)
            if (!modelFile.isFile || modelFile.length() != selected.bytes) throw LocalInferenceUnavailable(
                AssistantFallbackReason.MODEL_NOT_INSTALLED, "Modèle local absent.",
            )
            if (!verifyModelWithReceipt(modelFile, selected.bytes, selected.sha256, receiptFile)) {
                releaseEngine()
                modelFile.delete()
                receiptFile.delete()
                throw LocalInferenceUnavailable(
                    AssistantFallbackReason.MODEL_FILE_ALTERED, "Modèle altéré : réinstallation nécessaire.",
                )
            }
            require(system.length <= 12000 && request.length <= 24000)
            try {
                val engine = getOrInitEngine(modelFile)
                coroutineContext.ensureActive()
                val convConfig = ConversationConfig(
                    systemInstruction = Contents.of(system),
                    automaticToolCalling = false,
                    maxOutputToken = 768,
                    samplerConfig = SamplerConfig(topK = 1, topP = 1.0, temperature = 0.0),
                    thinkingConfig = ThinkingConfig(enableThinking = false)
                )
                engine.createConversation(convConfig).use { conversation ->
                    conversation.sendMessage(request).toString().also { require(it.length <= 32000) }
                }
            } catch (t: Throwable) {
                if (t is OutOfMemoryError || t is Error) {
                    releaseEngine()
                }
                throw t
            }
        }
    }
}
