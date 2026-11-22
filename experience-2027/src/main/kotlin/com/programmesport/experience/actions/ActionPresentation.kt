package com.programmesport.experience.actions

/**
 * P4 — la forme d'une action. Préparée, elle **n'a rien écrit** ; réalisée, elle a un **reçu** et une **annulation**
 * limitée dans le temps. Le mécanisme (brouillon, permis, transaction, annulation canonique) appartient à Codex
 * (`ActionDraft`, `ActionReceipt`, `JournalUndo`) ; cette présentation n'affiche ni révision, ni identifiant, ni jargon.
 */
enum class ActionPhase { PREPARED, WRITING, DONE, UNDOING, UNDONE, REFUSED }

/** Un champ qui change : ce qu'il est, puis ce qu'il deviendra. */
data class ActionChange(val labelFr: String, val beforeFr: String, val afterFr: String)

data class ActionView(
    val phase: ActionPhase,
    /** Le geste, au verbe : « Mettre en pause », « Annuler la séance prévue ». */
    val verbFr: String,
    /** L'objet, nommé : « Semi en 1 h 50 », « Course · mardi 27 octobre, 18:30 ». */
    val objectFr: String,
    val changes: List<ActionChange>,
    /** Ce qui ne bouge pas, dit pour rassurer (« date, unités, sources et contenu »). */
    val keptFr: String?,
    /** Provenance en mots : jamais un numéro de révision. */
    val provenanceFr: String,
    val receiptFr: String? = null,
    /** Secondes restantes pour annuler ; null quand la fenêtre est close ou inexistante. */
    val undoSecondsLeft: Int? = null,
    val refusedFr: String? = null,
) {
    val writes: Boolean get() = phase == ActionPhase.DONE || phase == ActionPhase.UNDONE
}

/** Faits structurés d'une action préparée : ce que Codex devrait fournir directement (contrat C-10). */
data class ActionFacts(val capability: String, val objectFr: String, val changes: List<ActionChange>, val keptFr: String?)

object ActionPresentation {
    const val UNDO_WINDOW_S = 8
    const val PROVENANCE_FR = "Lu à l'instant dans ton journal. Si l'objet change avant ta validation, rien ne sera écrit."

    fun verbFr(capability: String) = when (capability) {
        "complete_goal" -> "Terminer l’objectif"
        "extend_goal_deadline" -> "Prolonger l’échéance"
        "set_ambition_deadline" -> "Modifier l'échéance de l'ambition"
        "pause_goal" -> "Mettre en pause l'objectif"
        "pause_program" -> "Mettre en pause le programme"
        "resume_program" -> "Reprendre le programme"
        "edit_program_metadata" -> "Modifier le programme"
        "adjust_goal_target" -> "Modifier la cible"
        "adjust_composite_target" -> "Modifier cette cible du programme"
        "move_planned_activity" -> "Déplacer la séance prévue"
        "choose_rest_today" -> "Choisir le repos aujourd’hui"
        "cancel_planned_activity" -> "Annuler la séance prévue"
        else -> "Appliquer"
    }

    fun prepared(f: ActionFacts) = ActionView(ActionPhase.PREPARED, verbFr(f.capability), f.objectFr, f.changes, f.keptFr, PROVENANCE_FR)

    /**
     * Lecture des textes actuels d'`ActionDraft` (`before`, `after`) en attendant des champs structurés.
     * Les formats lus sont ceux de `Repository.prepareAction` (PR #181) ; un format inconnu reste affiché tel quel,
     * sans être inventé ni tronqué.
     */
    fun fromDraftStrings(capability: String, before: String, after: String): ActionFacts {
        val objectRaw = before.substringBeforeLast(" : ", before).trim()
        val stateBefore = before.substringAfterLast(" : ", "").trim().trimEnd('.')
        val stateAfter = after.substringAfter("État :", after).substringBefore(";").trim().trimEnd('.')
        val kept = after.substringAfter(";", "").trim().trimEnd('.').removeSuffix(" conservés").removeSuffix(" conservées").ifBlank { null }
        val objectFr = if (capability == "cancel_planned_activity") objectRaw.replace(Regex("\\s*\\([^)]*\\)\\s*$"), "") else objectRaw
        return ActionFacts(capability, objectFr,
            listOf(ActionChange("État", stateBefore.ifBlank { "actuel" }, stateAfter.ifBlank { after })),
            kept?.let { "Conservés : $it." })
    }

    fun writing(v: ActionView) = v.copy(phase = ActionPhase.WRITING)
    fun done(v: ActionView, receiptFr: String, secondsLeft: Int = UNDO_WINDOW_S) =
        v.copy(phase = ActionPhase.DONE, receiptFr = receiptFr, undoSecondsLeft = secondsLeft.takeIf { it > 0 })
    fun tick(v: ActionView, secondsLeft: Int) = v.copy(undoSecondsLeft = secondsLeft.takeIf { it > 0 })
    fun undoing(v: ActionView) = v.copy(phase = ActionPhase.UNDOING)
    fun undone(v: ActionView) = v.copy(phase = ActionPhase.UNDONE, undoSecondsLeft = null,
        receiptFr = "Annulé : ${v.objectFr} retrouve son état d'avant (${v.changes.firstOrNull()?.beforeFr ?: "inchangé"}).")
    fun refused(v: ActionView, reasonFr: String) = v.copy(phase = ActionPhase.REFUSED, refusedFr = reasonFr, undoSecondsLeft = null)
}
