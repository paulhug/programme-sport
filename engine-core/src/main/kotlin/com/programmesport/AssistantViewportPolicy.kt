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
    fun valid(saved: AssistantViewport): Boolean {
        fun anchor(id: String?, offset: Int, count: Int) =
            offset >= 0 && count in 0..2000 && (id == null || id.length in 1..200)
        return saved.lastSeen >= 0 && anchor(saved.anchor, saved.offset, saved.loadedCount) &&
            (saved.historical?.let { anchor(it.anchor, it.offset, it.loadedCount) } != false)
    }
    fun restore(saved: AssistantViewport?, now: Long,
        resumeWindowMs: Long = DEFAULT_RESUME_WINDOW_MS): AssistantViewport? {
        require(resumeWindowMs >= 0)
        return saved?.takeIf { valid(it) && now >= it.lastSeen && now - it.lastSeen <= resumeWindowMs }
    }
}
