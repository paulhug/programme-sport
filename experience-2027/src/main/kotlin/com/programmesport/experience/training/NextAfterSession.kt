package com.programmesport.experience.training

import com.programmesport.EvidenceStatus
import com.programmesport.EpistemicNature
import com.programmesport.Plan
import com.programmesport.SelfReview
import com.programmesport.experience.engines.DecisionExplainer
import com.programmesport.experience.engines.LegacyDecisions
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * D-14 — « Et maintenant » : la fin de la boucle, sous le héros du bilan (docs/BOUCLE-BILAN-ET-SUITE.md).
 * Trois lignes au plus : la prochaine séance, ce qui en découle de celle-ci, ce que la séance apprend.
 * Pur : l'hôte fournit la prochaine intention du planning réel, son plan, et le débrief P8. Aucun texte ne vient d'un modèle ;
 * un lien entre les deux séances n'est dit que si le moteur l'a écrit (épisode ou preuve d'un ajustement de dose).
 */

/** La prochaine intention du planning réel (prévue ou proposée), telle que le Fil la lit. */
data class Upcoming(val titleFr: String, val at: Long, val planId: String?)

enum class NextChange {
    /** Au moins une dose de la prochaine séance découle de celle-ci (épisode ou preuve citant cette séance). */
    CHANGED,
    /** La prochaine séance est lisible et aucune de ses doses ne cite cette séance. */
    UNCHANGED,
    /** Une séance est prévue mais son plan n'est pas lisible ici : rien n'est affirmé. */
    UNKNOWN,
    /** Le planning se recalcule : aucune ancienne proposition n'est donnée pour nouvelle. */
    PENDING,
    /** Rien n'est prévu ni proposé. */
    NONE_PLANNED,
}

data class LearnedLine(val textFr: String, val natureFr: String)

data class NextAfterSessionScene(
    val nextTitleFr: String?,
    val nextWhenFr: String?,
    /** Le plan à ouvrir en aperçu, s'il est lisible. */
    val nextPlanId: String?,
    val change: NextChange,
    val changeFr: String,
    val learned: List<LearnedLine>,
    /** Pourquoi rien n'est retenu, quand la liste est vide ; null s'il y a des constats. */
    val learnedEmptyFr: String?,
    /**
     * #300 — la suite SPORTIVE de cette séance (durée réelle, écart expliqué, contenu proposé).
     * `null` quand aucune proposition sportive n'a été calculée : le bloc « Et maintenant » reste
     * alors exactement ce qu'il était. Champ optionnel : les consommateurs actuels (C5/C6/C7)
     * compilent et se comportent comme avant.
     */
    val sport: NextSportSessionBinding.Scene? = null,
)

object NextAfterSession {
    private val DAY = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH)
    private val HOUR = DateTimeFormatter.ofPattern("H'h'mm", Locale.FRENCH)
    private const val LEARNED_MAX = 2

    fun whenFr(at: Long, now: Long, zone: ZoneId): String {
        val day = Instant.ofEpochMilli(at).atZone(zone)
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val dayFr = when (day.toLocalDate()) {
            today -> "aujourd'hui"
            today.plusDays(1) -> "demain"
            else -> DAY.format(day)
        }
        return "$dayFr à ${HOUR.format(day)}"
    }

    fun of(
        sessionId: String,
        firstSession: Boolean,
        pending: Boolean,
        next: Upcoming?,
        nextPlan: Plan?,
        name: (String) -> String,
        zone: ZoneId,
        now: Long,
        dates: (String) -> Long? = { null },
        debrief: SelfReview? = null,
        /** #300 — la suite sportive, si elle a été calculée ; elle ne change rien à la phrase D-14. */
        sport: NextSportSessionBinding.Scene? = null,
    ): NextAfterSessionScene {
        val (learned, learnedEmpty) = learned(debrief)
        if (pending) return NextAfterSessionScene(null, null, null, NextChange.PENDING, "Calcul de la suite…", learned, learnedEmpty, sport)
        if (next == null) return NextAfterSessionScene(null, null, null, NextChange.NONE_PLANNED,
            "Aucune séance n'est prévue pour l'instant.", learned, learnedEmpty, sport)
        val whenFr = whenFr(next.at, now, zone)
        if (nextPlan == null) return NextAfterSessionScene(next.titleFr, whenFr, null, NextChange.UNKNOWN,
            "Son détail se lit dans le planning.", learned, learnedEmpty, sport)
        val related = nextPlan.steps.filter { s -> s.adjustment?.let { it.episode == sessionId || sessionId in it.evidence } == true }.map { it.id }.toSet()
        val (change, changeFr) = when {
            related.isNotEmpty() -> {
                val lines = DecisionExplainer.of(LegacyDecisions.of(nextPlan, now, dates), name, zone).lines.filter { it.stepId in related }.map { line ->
                    val step = nextPlan.steps.single { it.id == line.stepId }
                    if (TrainingReports.comparableReference(step)) line else line.copy(changeFr = TrainingReports.REFERENCE_CONVENTION_UNKNOWN_FR)
                }
                val first = lines.first()
                val more = (lines.size - 1).takeIf { it > 0 }?.let { " Et $it autre${if (it > 1) "s" else ""} exercice${if (it > 1) "s" else ""}." }.orEmpty()
                NextChange.CHANGED to "Découle de cette séance — ${first.exerciseFr} : ${first.changeFr.trimEnd('.')}.$more"
            }
            firstSession -> NextChange.UNCHANGED to "C'est ta première séance : aucun ajustement de dose de la suite ne cite cette séance."
            else -> NextChange.UNCHANGED to "Aucune dose de ta prochaine séance ne découle de celle-ci."
        }
        return NextAfterSessionScene(next.titleFr, whenFr, nextPlan.id, change, changeFr, learned, learnedEmpty, sport)
    }

    /** Au plus deux constats établis du débrief ; la description de la séance elle-même n'en est pas un. */
    private fun learned(debrief: SelfReview?): Pair<List<LearnedLine>, String?> {
        if (debrief == null) return emptyList<LearnedLine>() to "Le débrief de cette séance n'est pas encore lu."
        val lines = debrief.findings
            .filter { it.method != "SESSION_DEBRIEF" && it.status in setOf(EvidenceStatus.CONSTAT, EvidenceStatus.TENDANCE_CONDITIONNELLE) }
            .take(LEARNED_MAX)
            .map { LearnedLine(it.whyFr, natureFr(it.nature) + if (it.status == EvidenceStatus.TENDANCE_CONDITIONNELLE) " · tendance" else "") }
        val empty = when {
            lines.isNotEmpty() -> null
            debrief.refused -> "Pas assez de données comparables pour en retenir quelque chose."
            else -> "Rien de nouveau à retenir de cette séance."
        }
        return lines to empty
    }

    private fun natureFr(n: EpistemicNature) = when (n) {
        EpistemicNature.MEASUREMENT -> "mesuré"
        EpistemicNature.DECLARATION -> "déclaré"
        EpistemicNature.ESTIMATION -> "estimé"
        EpistemicNature.DEDUCTION -> "déduit"
    }
}
