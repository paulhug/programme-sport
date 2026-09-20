package com.programmesport.adaptive

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import com.programmesport.InferenceProcessExit

/**
 * Asks Android why the isolated `:inference` process died.
 *
 * This has to run in the **UI** process: the inference process cannot report its own death, and
 * that is precisely the case the recette keeps hitting. Until this cycle every death surfaced as
 * the same `ENGINE_PROCESS_LOST`, so "killed by the low-memory killer" and "crashed natively"
 * were indistinguishable — the reason three cycles could not establish a root cause
 * (`docs/DIAGNOSTIC-RUNTIME-IA-0.37.md`, défaut D).
 *
 * `getHistoricalProcessExitReasons` reports on every process of the calling package, the
 * `:inference` one included, and needs no permission. Available since API 30; the project's
 * `minSdk` is 34.
 */
internal object InferenceProcessForensics {

    /** Suffix given to the isolated process by `android:process=":inference"`. */
    private const val PROCESS_SUFFIX = ":inference"

    private fun importanceLabel(importance: Int): String = when (importance) {
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND -> "premier plan"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE -> "service de premier plan"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE -> "visible"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_PERCEPTIBLE -> "perceptible"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_SERVICE -> "service"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED -> "en cache"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_GONE -> "déjà terminé"
        else -> "inconnu"
    }

    /**
     * Post-mortems for the inference process, most recent first.
     *
     * @param since when set, only deaths at or after this instant — so a report describes *this*
     *   run rather than an unrelated death from a previous session.
     */
    fun exits(context: Context, since: Long? = null, limit: Int = 5): List<InferenceProcessExit> = try {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val target = context.packageName + PROCESS_SUFFIX
        manager?.getHistoricalProcessExitReasons(context.packageName, 0, 20)
            .orEmpty()
            .filter { it.processName == target }
            .filter { since == null || it.timestamp >= since }
            .sortedByDescending { it.timestamp }
            .take(limit)
            .map { info -> toExit(info) }
    } catch (_: Throwable) {
        emptyList()
    }

    private fun toExit(info: ApplicationExitInfo): InferenceProcessExit = InferenceProcessExit(
        timestamp = info.timestamp,
        reason = info.reason,
        // The system's own wording when it gives one; our label otherwise. Never both, so the
        // report never implies Android said something it did not.
        reasonLabel = InferenceProcessExit.label(info.reason),
        status = info.status,
        importanceLabel = importanceLabel(info.importance),
        pssKb = info.pss,
        rssKb = info.rss,
        description = info.description.orEmpty(),
    )

    /**
     * Last lines of this application's own log, the isolated process and its native library
     * included. An app may only read its own log, which is exactly what is wanted here; a device
     * or ROM that refuses altogether yields null rather than a fabricated tail.
     */
    fun logTail(lines: Int = 120): String? = try {
        val process = Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-t", lines.toString(), "-v", "brief"))
        val text = process.inputStream.bufferedReader().use { it.readText() }
        process.destroy()
        text.takeIf { it.isNotBlank() }
    } catch (_: Throwable) {
        null
    }
}
