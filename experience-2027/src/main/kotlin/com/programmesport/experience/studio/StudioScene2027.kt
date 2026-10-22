package com.programmesport.experience.studio

import com.programmesport.CombatTraining
import com.programmesport.Step
import com.programmesport.WorkoutBlockMode
import com.programmesport.WorkoutDraft
import com.programmesport.WorkoutGuidedSport
import com.programmesport.WorkoutStudio

/*
 * Studio multisport 2027 — ce que l'atelier dit de la séance en cours, calculé seulement à partir du brouillon canonique
 * (`WorkoutDraft`). Aucune dose, allure ni durée n'est ajoutée ici : les séries et les minutes sont celles que la personne
 * a saisies ; la séance réelle (échauffement, retour au calme, allures) reste celle que `WorkoutStudio.prepare` construit
 * à l'aperçu. Les confirmations sont les mêmes que celles de `WorkoutStudio.Confirmation`, avec les mêmes mots.
 */

/** Une confirmation du jour, demandée avant l'aperçu ; jamais mémorisée dans le modèle. */
enum class StudioConfirmation2027(val labelFr: String) {
    SUPERVISED_POOL("Je nage aujourd’hui dans une piscine surveillée"),
    AUTONOMOUS_SWIMMER("Je sais déjà nager seul et rejoindre le bord en sécurité"),
    INDOOR_BIKE("J’ai un vélo d’intérieur pour cette séance"),
    NON_CONTACT("Sans contact, gestes déjà appris, espace dégagé"),
}

/** Le résumé de l'atelier : des comptes du brouillon, pas une estimation de séance. */
data class StudioSummary2027(
    /** « Ma force durable », ou « Séance sans nom ». */
    val titleFr: String,
    /** « 3 mouvements · 7 séries », « 1 phase guidée · 30 min demandées », « 1 superset ». */
    val linesFr: List<String>,
    /** Vide : rien n'est encore composé. */
    val empty: Boolean,
    /** Les disciplines en jeu, dans l'ordre d'apparition : « Renforcement », « Course »… */
    val disciplinesFr: List<String>,
)

object StudioScene2027 {
    const val UNNAMED_FR = "Séance sans nom"

    fun movements(draft: WorkoutDraft): List<Step> = draft.steps.filter { it.exercise != WorkoutStudio.GUIDED_ANCHOR }

    fun summary(draft: WorkoutDraft): StudioSummary2027 {
        val moves = movements(draft)
        val lines = buildList {
            if (moves.isNotEmpty()) {
                val sets = moves.sumOf { it.sets }
                add("${n(moves.size, "mouvement", "mouvements")} · ${n(sets, "série", "séries")}")
            }
            if (draft.guided.isNotEmpty()) {
                add("${n(draft.guided.size, "phase guidée", "phases guidées")} · ${draft.guided.sumOf { it.minutes }} min demandées")
            }
            val supersets = draft.blocks.count { it.mode == WorkoutBlockMode.SUPERSET }
            val sequential = draft.blocks.size - supersets
            if (supersets > 0) add(n(supersets, "superset", "supersets"))
            if (sequential > 0) add(n(sequential, "bloc successif", "blocs successifs"))
        }
        val disciplines = draft.steps.mapNotNull { s ->
            if (s.exercise == WorkoutStudio.GUIDED_ANCHOR) draft.guided.firstOrNull { it.stepId == s.id }?.sport?.label
            else if (s.exercise == CombatTraining.EXERCISE) "Rounds sans contact" else "Renforcement"
        }.distinct()
        return StudioSummary2027(draft.name.trim().ifEmpty { UNNAMED_FR }, lines, draft.steps.isEmpty(), disciplines)
    }

    /** Pourquoi « Vérifier la séance complète » et l'enregistrement du modèle attendent ; null : rien ne les retient. */
    fun waitingFr(draft: WorkoutDraft, exerciseName: (String) -> String?): String? = when {
        draft.steps.isEmpty() -> "Ajoutez un mouvement ou une phase guidée pour vérifier la séance."
        draft.editing != null -> "Terminez la modification de « ${draft.steps.firstOrNull { it.id == draft.editing }?.let { exerciseName(it.exercise) } ?: "ce mouvement"} » : enregistrez-la ou annulez-la."
        draft.guidedEditing != null -> "Terminez la modification de la phase guidée : enregistrez-la ou annulez-la."
        else -> null
    }

    /** Les confirmations que l'aperçu exigera, d'après le contenu réel du brouillon (règles de `WorkoutStudio`). */
    fun confirmations(draft: WorkoutDraft): List<StudioConfirmation2027> = buildList {
        if (draft.guided.any { it.sport == WorkoutGuidedSport.SWIM }) add(StudioConfirmation2027.SUPERVISED_POOL)
        if (draft.guided.any { it.sport == WorkoutGuidedSport.SWIM && it.swimFocus != "ENDURANCE" }) add(StudioConfirmation2027.AUTONOMOUS_SWIMMER)
        if (draft.guided.any { it.sport == WorkoutGuidedSport.BIKE }) add(StudioConfirmation2027.INDOOR_BIKE)
        if (draft.steps.any { it.exercise == CombatTraining.EXERCISE }) add(StudioConfirmation2027.NON_CONTACT)
    }

    private fun n(v: Int, one: String, many: String) = "$v ${if (v > 1) many else one}"
}
