package com.programmesport.experience.aquatic

import com.programmesport.Activity
import com.programmesport.ActivityFacts
import com.programmesport.AquaticEvidence
import com.programmesport.AquaticLearning
import com.programmesport.AquaticLesson
import com.programmesport.AquaticSkill

/*
 * N7 — Mon parcours aquatique, présentation 2027. La personne sait se déplacer seule dans l'eau et veut gagner en aisance
 * et en technique. L'écran lui montre où elle en est SANS niveau, médaille ni validation inventée : pour chaque compétence,
 * la nature des preuves qu'elle a elle-même rapportées (déclaration, pratique, observation ou validation d'un enseignant
 * rapportée par elle) et le nombre de séances réelles associées. Une mesure d'appareil n'entre jamais ici.
 */

enum class AquaticFamily2027 { BASICS, SWIMMING, SUPERVISED }

/** Une compétence telle que la carte la montre. */
data class AquaticSkillState2027(
    val skill: AquaticSkill,
    val titleFr: String,
    val family: AquaticFamily2027,
    val teacherRequired: Boolean,
    /** La preuve la plus forte encore établie ; null : aucun bilan, ou seulement des bilans dont la séance a disparu. */
    val strongest: AquaticEvidence?,
    /** Bilans rapportés pour cette compétence (tous, même ceux dont la séance a été retirée). */
    val observations: Int,
    /** Séances réelles encore présentes associées à cette compétence (le moteur : `AquaticLearning.practiced`). */
    val sessions: Int,
    /** Bilans de pratique ou d'enseignant dont la séance associée a été retirée : visibles, plus établis. */
    val orphaned: Int,
    val lastAt: Long?,
    /** Le repère proposé par `AquaticLearning.suggested` : la première compétence sans validation d'enseignant rapportée. */
    val suggested: Boolean,
)

/** Un bilan dans la chronologie. */
data class AquaticEntry2027(
    val lessonId: String,
    val skill: AquaticSkill,
    val titleFr: String,
    val evidence: AquaticEvidence,
    val at: Long,
    val note: String,
    val teacher: String?,
    /** false : la séance associée n'est plus dans le journal ; le bilan reste lisible, il n'établit plus de pratique. */
    val sessionPresent: Boolean,
)

object AquaticJourney2027 {
    /** Du plus simple au plus engageant : l'ordre de la carte. Ce n'est pas une échelle de niveau. */
    val ORDER = listOf(
        AquaticEvidence.DECLARED, AquaticEvidence.PRACTICED, AquaticEvidence.TEACHER_OBSERVED, AquaticEvidence.TEACHER_VALIDATED,
    )

    fun family(skill: AquaticSkill) = when (skill) {
        AquaticSkill.ENTRY, AquaticSkill.BREATHING, AquaticSkill.FLOATING, AquaticSkill.RECOVERY, AquaticSkill.ORIENTATION -> AquaticFamily2027.BASICS
        AquaticSkill.CRAWL, AquaticSkill.ENDURANCE -> AquaticFamily2027.SWIMMING
        AquaticSkill.SUPERVISED_COURSE, AquaticSkill.OBJECT_TRANSPORT -> AquaticFamily2027.SUPERVISED
    }

    fun familyFr(f: AquaticFamily2027) = when (f) {
        AquaticFamily2027.BASICS -> "Aisance dans l'eau"
        AquaticFamily2027.SWIMMING -> "Nage"
        AquaticFamily2027.SUPERVISED -> "Avec un enseignant uniquement"
    }

    /** Ce que dit la preuve, avec qui la porte : la personne rapporte toujours, l'application n'authentifie rien. */
    fun evidenceFr(e: AquaticEvidence) = when (e) {
        AquaticEvidence.DECLARED -> "Déclarée par vous"
        AquaticEvidence.PRACTICED -> "Pratiquée en séance"
        AquaticEvidence.TEACHER_OBSERVED -> "Observée par un enseignant · rapporté par vous"
        AquaticEvidence.TEACHER_VALIDATED -> "Validation d'un enseignant · rapportée par vous"
    }

    fun evidenceShortFr(e: AquaticEvidence) = when (e) {
        AquaticEvidence.DECLARED -> "Déclarée"
        AquaticEvidence.PRACTICED -> "Pratiquée"
        AquaticEvidence.TEACHER_OBSERVED -> "Observée"
        AquaticEvidence.TEACHER_VALIDATED -> "Validation rapportée"
    }

    private fun observed(activities: List<Activity>) =
        activities.filter { it.sport == "swim" && ActivityFacts.isObserved(it) }.map { it.id }.toSet()

    fun skills(lessons: List<AquaticLesson>, activities: List<Activity>): List<AquaticSkillState2027> {
        val present = observed(activities)
        val suggested = AquaticLearning.suggested(lessons)
        return AquaticLearning.guides.map { (skill, guide) ->
            val own = lessons.filter { it.skill == skill }
            val established = own.flatMap { l ->
                l.observations.filter { o -> o.evidence == AquaticEvidence.DECLARED || l.activityId in present }
            }
            val orphaned = own.sumOf { l -> l.observations.count { o -> o.evidence != AquaticEvidence.DECLARED && l.activityId !in present } }
            AquaticSkillState2027(
                skill = skill,
                titleFr = guide.title,
                family = family(skill),
                teacherRequired = guide.teacherRequired,
                strongest = established.maxByOrNull { ORDER.indexOf(it.evidence) }?.evidence,
                observations = own.sumOf { it.observations.size },
                sessions = AquaticLearning.practiced(lessons, activities, skill),
                orphaned = orphaned,
                lastAt = own.flatMap { it.observations }.maxOfOrNull { it.at },
                suggested = skill == suggested,
            )
        }
    }

    /** « Pratiquée en séance · 2 séances · 3 bilans » ; « Pas encore de bilan ». Aucun mot de niveau. */
    fun stateFr(s: AquaticSkillState2027): String {
        if (s.observations == 0) return "Pas encore de bilan"
        val parts = buildList {
            add(s.strongest?.let(::evidenceFr) ?: "Bilans sans séance encore présente")
            if (s.sessions > 0) add(if (s.sessions > 1) "${s.sessions} séances" else "1 séance")
            add(if (s.observations > 1) "${s.observations} bilans" else "1 bilan")
        }
        return parts.joinToString(" · ")
    }

    fun timeline(lessons: List<AquaticLesson>, activities: List<Activity>): List<AquaticEntry2027> {
        val present = observed(activities)
        return lessons.flatMap { l ->
            l.observations.map { o ->
                AquaticEntry2027(l.id, o.skill, AquaticLearning.guides.getValue(o.skill).title, o.evidence, o.at, o.note, o.teacher,
                    o.evidence == AquaticEvidence.DECLARED || l.activityId in present)
            }
        }.sortedByDescending { it.at }
    }

    /** La phrase d'en-tête de la progression : des comptes, jamais un score. */
    fun summaryFr(states: List<AquaticSkillState2027>): String {
        val reports = states.sumOf { it.observations }
        if (reports == 0) return "Aucun bilan pour l'instant. La carte se remplit après vos séances, avec vos propres constats."
        val skills = states.count { it.observations > 0 }
        val teacher = states.count { it.strongest == AquaticEvidence.TEACHER_OBSERVED || it.strongest == AquaticEvidence.TEACHER_VALIDATED }
        return buildString {
            append(if (reports > 1) "$reports bilans" else "1 bilan")
            append(" sur ")
            append(if (skills > 1) "$skills compétences" else "1 compétence")
            if (teacher > 0) append(" · ${if (teacher > 1) "$teacher compétences" else "1 compétence"} avec un avis d'enseignant rapporté")
            append(".")
        }
    }
}
