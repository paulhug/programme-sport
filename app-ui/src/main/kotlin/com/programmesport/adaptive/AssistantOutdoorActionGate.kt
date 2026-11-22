package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException

/** One explicit gesture; source validation must finish before any cartographic request or transfer. */
internal class AssistantOutdoorActionGate {
    enum class Result { APPLIED, BUSY, STALE }
    private var checking = false
    suspend fun run(current: () -> Boolean, validate: suspend () -> Boolean, action: () -> Unit): Result {
        if (checking) return Result.BUSY
        if (!current()) return Result.STALE
        checking = true
        return try {
            val valid = try { validate() }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { false }
            if (valid && current()) { action(); Result.APPLIED } else Result.STALE
        } finally { checking = false }
    }
}

internal suspend fun assistantOutdoorSourceCurrent(repo: Repository, source: Entry, settings: Entry?,
    lease: AssistantCommitLease, current: () -> Boolean,
    load: suspend () -> List<Entry> = { withContext(Dispatchers.IO) { repo.current() } }): Boolean {
    if (!current() || !repo.assistantCommitCurrent(lease)) return false
    val rows = load()
    return current() && repo.assistantCommitCurrent(lease) &&
        rows.singleOrNull { it.kind == "assistant_turn" && it.entity == source.entity } == source &&
        rows.singleOrNull { it.kind == "settings" && it.entity == "preferences" } == settings
}
