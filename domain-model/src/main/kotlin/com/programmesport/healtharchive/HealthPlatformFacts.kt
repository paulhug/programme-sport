package com.programmesport.healtharchive

import java.math.BigDecimal
import java.time.*

/** Record revision evidence, not an import timestamp or a personal correction. Null means unread. */
data class HealthRevisionInfo(val current: Boolean, val providerRevised: Boolean?) {
    override fun toString() = "HealthRevisionInfo(REDACTED)"
}
data class HealthSeriesId(val metric: String, val unit: String, val sourceKey: String) {
    override fun toString() = "HealthSeriesId(REDACTED)"
    companion object { fun of(v: HealthDashboardValue) = HealthSeriesId(v.metric, v.unit, v.sourceKey) }
}
enum class HealthPointDecision { INCLUDED, EXCLUDED, RESTORED }
enum class HealthObservationScope { SCALAR_HEADERS, WINDOW_OBSERVATIONS }
data class HealthSeriesExclusions(val series: HealthSeriesId, val excluded: Int, val restored: Int) {
    override fun toString() = "HealthSeriesExclusions(REDACTED)"
}
data class HealthExclusionCounts(val series: List<HealthSeriesExclusions>, val complete: Boolean,
    val scope: HealthObservationScope = HealthObservationScope.WINDOW_OBSERVATIONS) {
    val excluded: Int? get() = if (complete) series.sumOf { it.excluded } else null
    val restored: Int? get() = if (complete) series.sumOf { it.restored } else null
    override fun toString() = "HealthExclusionCounts(REDACTED)"
    companion object {
        fun from(values: List<HealthDashboardValue>, complete: Boolean,
            scope: HealthObservationScope = HealthObservationScope.WINDOW_OBSERVATIONS): HealthExclusionCounts {
            require(values.size <= 20_000) { "HEALTH_FACT_POINT_LIMIT" }
            if (!complete) return HealthExclusionCounts(emptyList(), false, scope)
            // One observation across transport replays / metadata-only provider revisions.
            val groups = values.distinctBy { it.observationKey ?: it.id }.groupBy(HealthSeriesId::of)
            return HealthExclusionCounts(groups.map { (s, v) -> HealthSeriesExclusions(s,
                v.count { it.personalDecision == HealthPointDecision.EXCLUDED },
                v.count { it.personalDecision == HealthPointDecision.RESTORED }) }, true, scope)
        }
    }
}

/** A reference to the EXISTING resolver result. No new threshold, comparison or grouping. */
data class HealthEpisodeIdentity(val eventId: String, val observations: List<String>,
    val grouped: List<EventIdentityDecision>, val unresolved: List<EventIdentityDecision>,
    val distinct: List<EventIdentityDecision>) {
    override fun toString() = "HealthEpisodeIdentity(REDACTED)"
    companion object {
        fun of(e: HealthEpisode) = HealthEpisodeIdentity(e.id,
            e.seeds.map { HealthEpisodes.stableId(it.raw.key) }.distinct(), e.identity,
            e.identityCandidates, e.identityOptions.filter { it.kind == EventIdentityKind.DISTINCT })
    }
}
