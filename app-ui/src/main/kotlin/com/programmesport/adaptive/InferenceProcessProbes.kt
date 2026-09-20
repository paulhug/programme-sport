package com.programmesport.adaptive

import android.content.Context
import java.io.File

/**
 * Every reading the 0.36 recette asked for, taken **inside** the isolated `:inference` process —
 * the only place where the native model's own footprint is observable. The UI process sees
 * nothing of it, which is why three cycles could only say "mémoire ou système" without ever
 * naming which (`docs/DIAGNOSTIC-RUNTIME-IA-0.37.md`, défaut D).
 *
 * Each probe answers with a neutral value when the platform refuses rather than throwing: a
 * missing measurement must never be what prevents the report from reaching the tester.
 */
internal object InferenceProcessProbes {

    fun pid(): Int = android.os.Process.myPid()

    fun thermalStatusLabel(context: Context): String = try {
        val manager = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
        when (manager?.currentThermalStatus ?: android.os.PowerManager.THERMAL_STATUS_NONE) {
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

    fun systemMemory(context: Context): android.app.ActivityManager.MemoryInfo? = try {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
        android.app.ActivityManager.MemoryInfo().also { manager?.getMemoryInfo(it) }
    } catch (_: Throwable) {
        null
    }

    fun memoryInfo(): android.os.Debug.MemoryInfo? = try {
        android.os.Debug.MemoryInfo().also { android.os.Debug.getMemoryInfo(it) }
    } catch (_: Throwable) {
        null
    }

    fun nativeHeapAllocatedBytes(): Long = try {
        android.os.Debug.getNativeHeapAllocatedSize()
    } catch (_: Throwable) {
        0L
    }

    fun javaHeapUsedBytes(): Long = try {
        Runtime.getRuntime().let { it.totalMemory() - it.freeMemory() }
    } catch (_: Throwable) {
        0L
    }

    fun javaHeapMaxBytes(): Long = try {
        Runtime.getRuntime().maxMemory()
    } catch (_: Throwable) {
        0L
    }

    /**
     * Resident set and its historical peak, from `/proc/self/status`. PSS apportions shared
     * pages and therefore understates a model whose weights are mmap'd; `VmHWM` is the figure
     * that says how large this process ever actually got — the one the low-memory killer reacts
     * to. Readable for one's own process without any permission.
     */
    fun procStatusKb(): Pair<Long, Long> = try {
        var rss = 0L
        var peak = 0L
        File("/proc/self/status").forEachLine { line ->
            when {
                line.startsWith("VmRSS:") -> rss = firstNumber(line)
                line.startsWith("VmHWM:") -> peak = firstNumber(line)
            }
        }
        rss to peak
    } catch (_: Throwable) {
        0L to 0L
    }

    private fun firstNumber(line: String): Long =
        line.filter { it.isDigit() || it == ' ' }.trim().takeWhile { it.isDigit() }.toLongOrNull() ?: 0L

    /**
     * First bytes of the weights file, as hexadecimal.
     *
     * Integrity itself is already guaranteed upstream by the catalogue SHA-256 and its receipt;
     * this exists for the one failure mode a digest check reports only as "altered": a download
     * that stored an HTML error page or a truncated text response under the model's name. So the
     * verdict is `false` only when the content is *recognisably* not a binary model, and `null`
     * — never `true` — otherwise: this build has no verified magic number for `.litertlm` to
     * compare against, and claiming one would be exactly the fabricated provenance `DECISIONS.md`
     * forbids.
     */
    fun modelSignature(file: File): Pair<String?, Boolean?> = try {
        val head = ByteArray(16)
        val read = file.inputStream().use { it.read(head) }
        if (read <= 0) {
            null to null
        } else {
            val bytes = head.copyOf(read)
            val hex = bytes.joinToString(" ") { "%02x".format(it) }
            val asText = String(bytes, Charsets.US_ASCII).trimStart().lowercase()
            val looksLikeText = asText.startsWith("<!doctype") || asText.startsWith("<html") ||
                asText.startsWith("<?xml") || asText.startsWith("{") || asText.startsWith("error")
            hex to if (looksLikeText) false else null
        }
    } catch (_: Throwable) {
        null to null
    }

    fun directorySizeBytes(directory: File): Long = try {
        if (!directory.isDirectory) 0L
        else directory.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    } catch (_: Throwable) {
        0L
    }
}
