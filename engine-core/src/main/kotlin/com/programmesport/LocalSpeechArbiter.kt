package com.programmesport

/** One speech turn across training and navigation. Interrupted turns are never queued for replay. */
class LocalSpeechArbiter {
    data class Turn(val owner: String, val sequence: Long, val priority: Int, val text: String, val at: Long)
    var current: Turn? = null
        private set
    private var sequence = 0L

    fun offer(owner: String, priority: Int, text: String, at: Long): Turn? {
        require(owner.isNotBlank() && text.isNotBlank() && at >= 0)
        val old = current
        if (old != null && old.owner != owner && old.priority >= priority) return null
        return Turn(owner, ++sequence, priority, text, at).also { current = it }
    }
    fun fresh(turn: Turn, now: Long) = current == turn && now - turn.at in 0..5000
    fun finish(turn: Turn): Boolean {
        if (current != turn) return false
        current = null
        return true
    }
    fun stop(owner: String): Boolean {
        if (current?.owner != owner) return false
        current = null
        return true
    }
    fun interrupt() { current = null }

    companion object {
        const val TRAINING = 10
        const val OUTDOOR = 20
        const val CRITICAL = 30
    }
}
