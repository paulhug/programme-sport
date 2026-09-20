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
