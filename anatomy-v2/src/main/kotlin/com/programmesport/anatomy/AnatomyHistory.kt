package com.programmesport.anatomy

/**
 * Synthèse par endroit des symptômes déclarés. Elle compte et date ; elle ne conclut rien.
 *
 * Seuil de récurrence identique à celui du triage de Work (`PainTriage` : au moins trois
 * signalements d'une même zone sur 28 jours), pour que les deux moteurs disent la même chose.
 */
object AnatomyHistory {
    const val WINDOW_DAYS = 28
    const val RECURRENCE_REPORTS = 3
    private const val DAY_MS = 86_400_000L

    enum class Trend(val labelFr: String) {
        RISING("en hausse"),
        STABLE("stable"),
        FALLING("en baisse"),
        UNKNOWN("tendance inconnue"),
    }

    data class SiteHistory(
        /** Site ramené à la région fine (un signalement « soléaire » et un « mollet » se regroupent). */
        val site: BodySite,
        val reports: Int,
        val firstAt: Long,
        val lastAt: Long,
        val maxIntensity: Int?,
        val lastIntensity: Int?,
        val trend: Trend,
        val recurring: Boolean,
        /** Au moins un signalement non résolu dans la fenêtre. */
        val active: Boolean,
    ) {
        override fun toString() = "SiteHistory(REDACTED)"
    }

    fun summarize(taxonomy: AnatomyTaxonomy, reports: List<SymptomReport>, now: Long, windowDays: Int = WINDOW_DAYS): List<SiteHistory> {
        val from = now - windowDays * DAY_MS
        val inWindow = reports.filter { it.at in from..now }
        val bySite = linkedMapOf<BodySite, MutableList<SymptomReport>>()
        inWindow.sortedBy { it.at }.forEach { r ->
            r.sites.sites.map { AnatomySites.withLaterality(taxonomy, taxonomy.fineRegionOf(it.structure), it.side) }
                .distinct()
                .forEach { bySite.getOrPut(it) { mutableListOf() } += r }
        }
        return bySite.map { (site, list) ->
            val intensities = list.mapNotNull { it.intensity }
            SiteHistory(
                site = site,
                reports = list.size,
                firstAt = list.first().at,
                lastAt = list.last().at,
                maxIntensity = intensities.maxOrNull(),
                lastIntensity = list.lastOrNull { it.intensity != null }?.intensity,
                trend = trend(intensities),
                recurring = list.size >= RECURRENCE_REPORTS,
                active = list.any { it.resolvedAt == null || it.resolvedAt > now },
            )
        }.sortedWith(compareByDescending<SiteHistory> { it.active }.thenByDescending { it.lastAt })
    }

    /** Moyenne de la seconde moitié contre la première ; un écart d'un point au moins fait une tendance. */
    private fun trend(values: List<Int>): Trend {
        if (values.size < 2) return Trend.UNKNOWN
        val half = values.size / 2
        val early = values.take(half).average()
        val late = values.drop(half).average()
        return when {
            late - early >= 1.0 -> Trend.RISING
            early - late >= 1.0 -> Trend.FALLING
            else -> Trend.STABLE
        }
    }
}
