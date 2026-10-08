package com.programmesport

import kotlinx.serialization.Serializable

/** Position metadata only. Transcript stays in the encrypted repository. */
@Serializable
data class AssistantHistoryAnchor(val anchor: String, val offset: Int, val loadedCount: Int)

@Serializable
data class AssistantViewport(val anchor: String?, val offset: Int, val loadedCount: Int,
    val atBottom: Boolean, val lastSeen: Long, val historical: AssistantHistoryAnchor? = null)

object AssistantViewportPolicy {
    const val DEFAULT_RESUME_WINDOW_MS = 6 * 60 * 60 * 1000L
    fun restore(saved: AssistantViewport?, now: Long,
        resumeWindowMs: Long = DEFAULT_RESUME_WINDOW_MS): AssistantViewport? {
        require(resumeWindowMs >= 0)
        return saved?.takeIf { now >= it.lastSeen && now - it.lastSeen <= resumeWindowMs &&
            it.offset >= 0 && it.loadedCount in 0..2000 &&
            (it.anchor == null || it.anchor.length in 1..200) }
    }
}
