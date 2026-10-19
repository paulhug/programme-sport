package com.programmesport.experience.journal

/**
 * Durées d'une activité du journal, dites à l'utilisateur (revue Experience de l'intégration Sport 50/51, PR #99 ;
 * vocabulaire CW-OUTDOOR-005 §2). Le moteur (`ActiveDuration.verdict`) décide si la sortie sert de référence ; ses
 * raisons sont écrites pour le diagnostic (secondes brutes, « ACTIVE », « comportement historique ») : l'écran dit
 * le cas en une phrase, sans nombre de secondes.
 */
object ActivityDurations {
    /** Les cas du verdict du moteur, à exposer par lui en énumération (adaptateur Codex). */
    enum class Case { CONTINUOUS_MEASURED, CONTINUOUS_ELAPSED_ONLY, PAUSES_MEASURED_CONTINUOUS_SPORT, PAUSES_MEASURED, PAUSES_UNMEASURED_CONTINUOUS_SPORT, PAUSES_UNMEASURED, DATA_GAPS, INCOHERENT, NONE, UNDOCUMENTED }

    data class Lines(
        /** « Durée totale » et sa valeur, avec « du départ à l'arrêt, pauses comprises » quand une durée active existe. */
        val totalLabelFr: String, val totalFr: String?, val totalNoteFr: String?,
        /** « Durée active » et sa phrase ; null : le bloc ne s'affiche pas (rien de documenté au-delà du total). */
        val activeFr: String?, val activeNoteFr: String?,
    )

    fun lines(elapsedS: Long?, activeS: Long?, case: Case): Lines {
        val withActive = case != Case.UNDOCUMENTED
        val total = elapsedS?.let(::durationFr)
        return Lines(
            totalLabelFr = if (withActive) "Durée totale" else "Durée",
            totalFr = total ?: "Non renseignée",
            totalNoteFr = if (withActive && total != null) "du départ à l'arrêt, pauses comprises" else null,
            activeFr = if (!withActive) null else activeS?.let(::durationFr) ?: "Non mesurée",
            activeNoteFr = when (case) {
                Case.CONTINUOUS_MEASURED -> "Effort continu, pauses exclues. Sert de référence."
                Case.CONTINUOUS_ELAPSED_ONLY -> "Effort continu attesté. La durée totale sert de référence."
                Case.PAUSES_MEASURED_CONTINUOUS_SPORT -> "Pauses exclues. Sert de référence de volume ; ce n'est pas une course continue."
                Case.PAUSES_MEASURED -> "Pauses exclues. Sert de référence."
                Case.PAUSES_UNMEASURED_CONTINUOUS_SPORT -> "Durée active non mesurée : cette sortie ne sert pas de référence d'allure."
                Case.PAUSES_UNMEASURED -> "Pauses comprises dans la durée. Sert de référence de volume."
                Case.DATA_GAPS -> "Données interrompues : cette sortie ne sert pas de référence."
                Case.INCOHERENT -> "Durées incohérentes : cette sortie ne sert pas de référence."
                Case.NONE -> "Aucune durée enregistrée."
                Case.UNDOCUMENTED -> null
            },
        )
    }

    /** « 52 min », « 1 h 05 », « 45 s » : jamais un nombre de secondes au-delà d'une minute. */
    fun durationFr(seconds: Long): String {
        val s = seconds.coerceAtLeast(0)
        val h = s / 3600; val m = (s % 3600) / 60
        return when {
            s < 60 -> "$s s"
            h == 0L -> "$m min"
            m == 0L -> "$h h"
            else -> "$h h ${"%02d".format(m)}"
        }
    }
}
