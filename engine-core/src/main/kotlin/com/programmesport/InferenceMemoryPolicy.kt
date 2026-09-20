package com.programmesport

/**
 * What the OS reports about system memory at the moment an inference is requested.
 * Mirrors `android.app.ActivityManager.MemoryInfo` so the decision itself stays a pure
 * function, testable without an Android runtime.
 */
data class SystemMemorySnapshot(
    /** Memory the system considers available right now. */
    val availableBytes: Long,
    /** Total physical memory of the device. */
    val totalBytes: Long,
    /** Level under which the system starts killing background processes (`MemoryInfo.threshold`). */
    val lowMemoryThresholdBytes: Long,
    /** The system already declares itself under memory pressure (`MemoryInfo.lowMemory`). */
    val systemLowMemory: Boolean,
)

sealed interface MemoryVerdict {
    data object Allow : MemoryVerdict
    data class Refuse(val reason: AssistantFallbackReason, val message: String) : MemoryVerdict
}

/**
 * Decides whether starting a local inference is safe.
 *
 * The 0.33 guard compared available memory against the *size of the weights file*
 * (3.66 GB + 512 MB), which made the local model unusable on a healthy phone. That was wrong
 * twice over, and both errors are corrected here:
 *
 *  1. LiteRT-LM **memory-maps** the weights. Those pages are file-backed page cache, evictable
 *     by the kernel — not an anonymous allocation the process must win upfront. Sizing a RAM
 *     guard on the file length is a category error.
 *  2. `availableBytes` is not "free RAM". Android deliberately keeps memory populated with
 *     caches, so on a healthy 8–12 GB device it commonly sits between 2 and 4 GB. A threshold
 *     of 4.17 GB is therefore almost never met.
 *
 * What genuinely has to fit is the **anonymous working set**: KV cache, activations and
 * runtime scratch. At `maxNumTokens = 1536` (the value [NativeInferenceEngine] configures)
 * that is on the order of 600–700 MB for this model, so [WORKING_SET_BYTES] is set slightly
 * above the estimate rather than at the size of the model.
 *
 * The guard can afford to be calibrated rather than paranoid precisely because the containment
 * added in 0.33 is real: the engine runs in the isolated `:inference` process, so if this
 * estimate is ever wrong the OS kills that process alone and the UI reports an ordinary error.
 * Being conservative here does not buy safety — it only guarantees the model is never used.
 */
object InferenceMemoryPolicy {
    /** Anonymous memory the engine is expected to allocate (KV cache + activations + scratch). */
    const val WORKING_SET_BYTES: Long = 768L * 1024 * 1024

    /** Headroom kept above the working set so the foreground app is not the next process killed. */
    const val SAFETY_MARGIN_BYTES: Long = 256L * 1024 * 1024

    /** Used when the platform reports no usable threshold: a conservative share of total RAM. */
    private const val FALLBACK_THRESHOLD_RATIO = 0.06

    fun requiredAvailableBytes(snapshot: SystemMemorySnapshot): Long {
        val threshold = snapshot.lowMemoryThresholdBytes
            .takeIf { it > 0 && it < snapshot.totalBytes }
            ?: (snapshot.totalBytes * FALLBACK_THRESHOLD_RATIO).toLong()
        return threshold + WORKING_SET_BYTES + SAFETY_MARGIN_BYTES
    }

    fun decide(snapshot: SystemMemorySnapshot): MemoryVerdict {
        if (snapshot.systemLowMemory) return MemoryVerdict.Refuse(
            AssistantFallbackReason.SYSTEM_MEMORY_LOW,
            "Le système signale une pression mémoire : l'inférence locale est différée pour ne pas " +
                "risquer de faire fermer une autre application.",
        )
        val required = requiredAvailableBytes(snapshot)
        if (snapshot.availableBytes < required) return MemoryVerdict.Refuse(
            AssistantFallbackReason.SYSTEM_MEMORY_LOW,
            "Mémoire disponible insuffisante (${mib(snapshot.availableBytes)} Mo libres, " +
                "${mib(required)} Mo nécessaires) : compréhension déterministe utilisée pour ce message.",
        )
        return MemoryVerdict.Allow
    }

    private fun mib(bytes: Long): Long = bytes / (1024 * 1024)
}
