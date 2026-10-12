package com.programmesport.healtharchive
import java.time.Instant
/**
 * Ajouts de la base d'intégration (`cursor/android-convergence-2027`, data-local de Work U) que la branche de référence
 * Claude n'a pas : compilés seulement quand ses lecteurs Santé sont présents (voir compose-check.sh). Même fenêtre et même
 * pagination par identifiant de révision que la requête réelle, sur l'archive en mémoire du banc.
 */
fun HealthDataStore.overviewPage(from: Instant, until: Instant, after: String? = null, limit: Int = 256,
    types: Set<String> = HealthBrowseProjection.dashboardTypes): HealthOverviewPage {
    val page = benchRecords().filter { it.raw.key.type in types && (after == null || it.revision > after) }.sortedBy { it.revision }
    val taken = page.take(limit)
    val inside = taken.filter { r ->
        val a = Instant.parse(r.raw.time.start); val b = Instant.parse(r.raw.time.end ?: r.raw.time.start)
        a < until && (if (a == b) a >= from else b > from)
    }.map { it.copy(raw = HealthBrowseProjection.compact(it.raw), navigationSummary = true) }
    return HealthOverviewPage(inside, if (page.size > limit) taken.last().revision else null, taken.size)
}
