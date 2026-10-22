package com.programmesport.experience.today

/*
 * P1-8 (bêta 0.46, B1) — « Fait travailler » d'Aujourd'hui : trois muscles principaux au plus d'abord, le reste à la
 * demande, sans perdre aucun nom ni son rôle. La liste vient telle quelle de [MuscleFocus] (calculée par le compositeur) :
 * rien n'est trié, réordonné ni retiré ici, seulement montré en deux temps.
 */

data class MuscleFocusView(
    /** Les premiers muscles principaux, au plus [MuscleFocusView.SHOWN]. */
    val shownFr: List<String>,
    /** Les principaux suivants, dits « principaux » une fois dépliés. */
    val morePrimaryFr: List<String>,
    /** Les muscles qui travaillent aussi. */
    val secondaryFr: List<String>,
    /** « +5 » ; null quand tout tient déjà dans la ligne. */
    val moreFr: String?,
    /** La phrase complète que TalkBack lit, repliée ou non : aucun nom n'est caché à l'écoute. */
    val spokenFr: String,
) {
    companion object {
        const val SHOWN = 3

        fun of(focus: MuscleFocus): MuscleFocusView {
            val shown = focus.primaryFr.take(SHOWN)
            val morePrimary = focus.primaryFr.drop(SHOWN)
            val hidden = morePrimary.size + focus.secondaryFr.size
            val spoken = buildString {
                append("Fait travailler surtout : ").append(focus.primaryFr.joinToString(", "))
                if (focus.secondaryFr.isNotEmpty()) append(". Aussi : ").append(focus.secondaryFr.joinToString(", "))
                append(".")
                if (focus.coverage < focus.total) append(" Carte partielle : ${focus.coverage} exercices sur ${focus.total}.")
            }
            return MuscleFocusView(shown, morePrimary, focus.secondaryFr, if (hidden > 0) "+$hidden" else null, spoken)
        }
    }
}
