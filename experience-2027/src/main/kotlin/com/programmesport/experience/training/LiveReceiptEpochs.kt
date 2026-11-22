package com.programmesport.experience.training

/** Cache ownership in RAM. Epochs increase within one owner; a different VM starts its own sequence. */
class LiveReceiptEpochs {
    enum class Observation { ADVANCED, CURRENT, STALE }
    private var owner: Any? = null
    private var highest: Long? = null

    /** True means the cache belongs to another flow, even if its numeric epoch happens to be equal. */
    fun bind(nextOwner: Any): Boolean {
        if (owner === nextOwner) return false
        owner = nextOwner
        highest = null
        return true
    }

    fun observe(value: Long): Observation {
        val previous = highest
        if (previous != null && value < previous) return Observation.STALE
        if (value == previous) return Observation.CURRENT
        highest = value
        return Observation.ADVANCED
    }
}
