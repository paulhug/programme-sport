package com.programmesport.nav

/**
 * PROPOSITION (côté moteur) de cadence GPS et de regroupement selon l'état du guidage. Work choisit le mécanisme Android
 * (FusedLocationProvider, `setMaxUpdateDelayMillis`, service au premier plan) et mesure l'énergie réelle : rien n'est validé ici.
 * Principe : précision quand une décision approche (manœuvre, hors itinéraire), économie sinon ; jamais plus lent que nécessaire
 * pour détecter un écart avant ~2 × seuil d'entrée hors itinéraire.
 */
object SamplingPolicy {
    data class Recommendation(val intervalMs: Long, val maxBatchDelayMs: Long, val minDisplacementM: Double, val whyFr: String)

    fun recommend(u: LiveGuidance.Update, speedMps: Double?, screenOn: Boolean, offEnterM: Double = 40.0): Recommendation {
        val v = (speedMps ?: 3.0).coerceIn(0.5, 30.0)
        return when {
            u.state == LiveGuidance.State.FINISHED -> Recommendation(60_000, 300_000, 50.0, "Arrivée : suivi minimal.")
            u.state == LiveGuidance.State.PAUSED -> Recommendation(15_000, 60_000, 10.0, "Pause : positions rares, reprise détectée au premier déplacement.")
            u.state == LiveGuidance.State.OFF_ROUTE || u.state == LiveGuidance.State.WAITING_START -> Recommendation(1_000, 0, 0.0, "Hors itinéraire ou départ : chaque seconde compte pour le retour.")
            u.toNextM != null && u.toNextM < 15 * v + 50 -> Recommendation(1_000, 0, 0.0, "Manœuvre dans moins de ~15 s.")
            else -> {
                // Intervalle tel qu'on parcourt au plus offEnterM entre deux positions ; borné 2–10 s.
                val ms = (offEnterM / v * 1000).toLong().coerceIn(2_000, 10_000)
                val toNextS = u.toNextM?.let { (it / v).toLong() } ?: Long.MAX_VALUE
                val batch = if (screenOn) 0L else ((toNextS - 30).coerceAtLeast(0) * 1000).coerceAtMost(60_000)
                Recommendation(ms, batch, (v * ms / 2000.0).coerceAtMost(20.0), "Sur l'itinéraire, manœuvre lointaine : cadence réduite" + if (batch > 0) ", positions regroupées écran éteint." else ".")
            }
        }
    }
}
