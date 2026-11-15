package com.programmesport.healtharchive

data class HealthEpisodeViewRead<T>(val values: List<T>, val ambiguous: Boolean) {
    override fun toString() = "HealthEpisodeViewRead(REDACTED)"
}

/** A day/window may publish {A}, then {A,B}, for the same immutable source A. Keep the
 * complete resolved view once. Neither matching dates nor supplier preference proves identity. */
object HealthEpisodeViews {
    fun <T> singleViews(values: List<T>, id: (T) -> String, identity: (T) -> HealthEpisodeIdentity?,
        details: (T) -> Int = { 0 }): HealthEpisodeViewRead<T> {
        data class View<T>(val value: T, val index: Int, val identity: HealthEpisodeIdentity?, val observations: Set<String>)
        val ordered = values.mapIndexed { index, value ->
            val reference = identity(value)
            View(value, index, reference, reference?.observations.orEmpty().toSet())
        }.sortedWith(compareByDescending<View<T>> { it.observations.size }.thenByDescending { details(it.value) }.thenBy { it.index })
        val kept = mutableListOf<View<T>>()
        val bySource = mutableMapOf<String, MutableSet<Int>>()
        val byId = mutableMapOf<String, Int>()
        var ambiguous = false
        for (view in ordered) {
            val overlaps = view.observations.flatMap { bySource[it].orEmpty() }.toSet()
            val provedView = overlaps.any { index ->
                val prior = kept[index]
                val anchors = prior.observations + view.observations
                // The same immutable object published by two days (same id, exactly the same
                // observations) is always a proved redundancy, even when its identity is still
                // unresolved against a sibling event: unresolved identity only blocks collapsing
                // a PARTIAL view (strict observation subset, another id) of that event.
                val sameObject = id(view.value)==id(prior.value) && view.observations==prior.observations
                (sameObject || (view.observations.all { it in prior.observations } &&
                    prior.identity?.unresolved.orEmpty().isEmpty() && view.identity?.unresolved.orEmpty().isEmpty())) &&
                    (prior.identity?.distinct.orEmpty() + view.identity?.distinct.orEmpty()).none { it.left in anchors && it.right in anchors }
            }
            // The same derived event published by several civil days (a night crossing midnight) is one
            // view repeated, not a contradiction: same event ID, same observations and the same identity
            // decisions, including any still-unresolved candidate pair, which stays visible on the kept view.
            val repeatedView = view.identity != null && overlaps.any { index ->
                val prior = kept[index]
                id(prior.value) == id(view.value) && prior.observations == view.observations &&
                    prior.identity?.eventId == view.identity.eventId &&
                    prior.identity?.grouped.orEmpty().toSet() == view.identity.grouped.toSet() &&
                    prior.identity?.unresolved.orEmpty().toSet() == view.identity.unresolved.toSet() &&
                    prior.identity?.distinct.orEmpty().toSet() == view.identity.distinct.toSet()
            }
            if (provedView || repeatedView) continue
            if (overlaps.isNotEmpty()) ambiguous = true
            // A contradictory same-ID projection cannot yield a valid count. Preserve the
            // fullest view for navigation; report the whole calculation as unresolved.
            if (id(view.value) in byId) continue
            val index = kept.size
            kept += view; byId[id(view.value)] = index
            view.observations.forEach { bySource.getOrPut(it) { mutableSetOf() } += index }
        }
        return HealthEpisodeViewRead(kept.sortedBy { it.index }.map { it.value }, ambiguous)
    }
}
