package com.programmesport.experience.training

import com.programmesport.Equipment
import com.programmesport.Exercise
import com.programmesport.Load
import com.programmesport.Plan
import com.programmesport.Step

/**
 * Les mots d'une séance (CV-SEANCE-8, convergence du 18 octobre 2026) : **une seule source** pour l'aperçu
 * ([PlanPreviews]), la carte de proposition ([SessionSwitch.ready]), la séance vivante ([LiveSessions]) et le bilan
 * ([TrainingReports]). Une même séance s'y lit avec le même titre, les mêmes noms d'étape, la même prescription et la
 * même durée ([PlanDurations]).
 *
 * - [request] : la séance vient de « Changer ma séance » (ou de l'Assistant) ; son titre et ses titres d'étape sont
 *   ceux de [OnDemandWords] (`sessionTitleFr`, `stepTitleFr`). Null : séance du programme, noms du catalogue.
 * - [equipment] : le matériel connu (catalogue `Pack.equipment`, puis matériel enregistré) ; il nomme une charge que
 *   rien ne détermine encore : « Charge à choisir sur place (Paire d’haltères) ». Jamais l'identifiant, jamais
 *   « inconnue » ; sans nom connu, « Charge à choisir sur place ».
 *
 * Raccord Work : l'adaptateur de « Changer ma séance » passe `SessionWords(request, hyroxGoal?.name, pack.equipment +
 * state.equipment)` à l'aperçu ; la séance vivante et le bilan le reçoivent quand la session garde sa demande
 * (aujourd'hui, `plan.name` porte déjà le titre fixé à l'acceptation).
 */
data class SessionWords(
    val request: OnDemandRequest2027? = null,
    val hyroxGoalFr: String? = null,
    val equipment: List<Equipment> = emptyList(),
) {
    private val byId: Map<String, Equipment> by lazy { equipment.distinctBy { it.id }.associateBy { it.id } }

    /** Le titre de la séance : celui de [OnDemandWords.sessionTitleFr] pour une séance à la demande, sinon `plan.name`. */
    fun titleFr(plan: Plan): String = request?.let { OnDemandWords.sessionTitleFr(it, hyroxGoalFr) }
        ?: plan.name.trim().ifEmpty { "Séance" }

    /** Le nom d'une étape : rôle d'une séance à la demande, sinon nom du catalogue ; jamais l'identifiant d'exercice. */
    fun stepFr(step: Step, steps: List<Step>, exercise: Exercise?): String {
        val catalog = exercise?.fr?.trim()?.takeIf { it.isNotEmpty() }
        return request?.let { OnDemandWords.stepTitleFr(it, step, steps, catalog) } ?: catalog ?: OnDemandWords.UNNAMED_STEP_FR
    }

    /**
     * Le nom du matériel d'une charge, sans note technique (« Tirage vertical », pas « Tirage vertical · machine
     * dédiée ») : celui de `load.equipment` s'il est connu, sinon le matériel de l'exercice du même type de charge.
     */
    fun equipmentFr(load: Load, exercise: Exercise?): String? {
        val id = load.equipment?.takeIf { it in byId }
            ?: exercise?.equipment?.firstOrNull { byId[it]?.kind == load.kind }
        return id?.let { byId[it] }?.name?.substringBefore(" · ")?.trim()?.takeIf { it.isNotEmpty() }
    }

    /** La prescription d'une étape, avec le nom du matériel pour une charge à choisir sur place. */
    fun prescription(step: Step, exercise: Exercise?): Prescription =
        Prescriptions.of(step, exercise, equipmentFr(step.load, exercise))
}
