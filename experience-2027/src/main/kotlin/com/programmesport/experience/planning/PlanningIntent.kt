package com.programmesport.experience.planning

import java.time.Instant
import java.time.ZoneId

/**
 * Ce que l'utilisateur demande au planning (décision §A.4). L'Experience n'écrit rien : chaque intention est traduite
 * par Codex (CW-PLANNING-001) en écriture du journal applicatif sur `SportEngagement` / `EngagementException`, puis
 * `SportPlanner.plan` est rappelé et l'agenda relu. Les jours ([day], [movedDay]) suivent la convention du moteur :
 * epoch ms à minuit local du fuseau de l'engagement. Les identifiants neufs viennent de l'hôte (`newId`).
 */
sealed interface PlanningIntent {
    /** Un engagement par jour coché (« plusieurs jours = un engagement par jour »). */
    data class AddEngagement(val engagements: List<Engagement2027>) : PlanningIntent

    /** « Modifier » (tous les cours) : remplace l'engagement de même id ; ses exceptions sont gardées. */
    data class EditEngagement(val engagement: Engagement2027) : PlanningIntent

    /** « Annuler ce jour-là » : exception CANCELLED. */
    data class CancelOn(val engagementId: String, val day: Long, val exceptionId: String) : PlanningIntent

    /** « Déplacer ce jour-là » : exception MOVED vers [movedDay] à [movedStartMinute]. */
    data class MoveOn(val engagementId: String, val day: Long, val movedDay: Long, val movedStartMinute: Int, val exceptionId: String) : PlanningIntent

    /** « Rétablir ce jour-là » : retire les exceptions de ce jour. */
    data class RestoreOn(val engagementId: String, val day: Long) : PlanningIntent

    data class Suspend(val engagementId: String) : PlanningIntent
    data class Resume(val engagementId: String) : PlanningIntent

    /** « Arrêter ce cours » (confirmé avant) : statut ENDED ; les séances passées restent dans le journal. */
    data class End(val engagementId: String) : PlanningIntent

    /** « Annuler » d'un reçu : Codex écrit une correction qui remplace [of] (`Entry.supersedes`), jamais un effacement. */
    data class Undo(val of: PlanningIntent) : PlanningIntent
}

/**
 * Application d'une intention sur la liste d'engagements, exactement ce que la persistance Codex écrira (aucun calcul de
 * planning). Partagée par le prototype en mémoire et les tests ; [PlanningIntent.Undo] se résout chez l'hôte (il garde
 * l'état d'avant).
 */
object PlanningWrites {
    fun apply(engagements: List<Engagement2027>, intent: PlanningIntent): List<Engagement2027> = when (intent) {
        is PlanningIntent.AddEngagement -> engagements + intent.engagements.filter { n -> engagements.none { it.id == n.id } }
        is PlanningIntent.EditEngagement -> engagements.map { if (it.id == intent.engagement.id) intent.engagement.copy(exceptions = it.exceptions) else it }
        is PlanningIntent.CancelOn -> update(engagements, intent.engagementId) { e ->
            e.copy(exceptions = e.exceptions.filterNot { it.day == intent.day } +
                EngagementException2027(intent.exceptionId, intent.day, EngagementException2027.Kind.CANCELLED))
        }
        is PlanningIntent.MoveOn -> update(engagements, intent.engagementId) { e ->
            e.copy(exceptions = e.exceptions.filterNot { it.day == intent.day } +
                EngagementException2027(intent.exceptionId, intent.day, EngagementException2027.Kind.MOVED, intent.movedStartMinute, intent.movedDay))
        }
        is PlanningIntent.RestoreOn -> update(engagements, intent.engagementId) { e -> e.copy(exceptions = e.exceptions.filterNot { it.day == intent.day }) }
        is PlanningIntent.Suspend -> update(engagements, intent.engagementId) { it.copy(status = Engagement2027.Status.SUSPENDED) }
        is PlanningIntent.Resume -> update(engagements, intent.engagementId) { it.copy(status = Engagement2027.Status.ACTIVE) }
        is PlanningIntent.End -> update(engagements, intent.engagementId) { it.copy(status = Engagement2027.Status.ENDED) }
        is PlanningIntent.Undo -> engagements
    }

    /** Les engagements que l'intention touche (pour relire leurs occurrences). */
    fun touched(intent: PlanningIntent): Set<String> = when (intent) {
        is PlanningIntent.AddEngagement -> intent.engagements.map { it.id }.toSet()
        is PlanningIntent.EditEngagement -> setOf(intent.engagement.id)
        is PlanningIntent.CancelOn -> setOf(intent.engagementId)
        is PlanningIntent.MoveOn -> setOf(intent.engagementId)
        is PlanningIntent.RestoreOn -> setOf(intent.engagementId)
        is PlanningIntent.Suspend -> setOf(intent.engagementId)
        is PlanningIntent.Resume -> setOf(intent.engagementId)
        is PlanningIntent.End -> setOf(intent.engagementId)
        is PlanningIntent.Undo -> touched(intent.of)
    }

    private fun update(list: List<Engagement2027>, id: String, f: (Engagement2027) -> Engagement2027) = list.map { if (it.id == id) f(it) else it }
}

/** Un reçu (décision D6) : ce qui a été fait, et s'il peut s'annuler. */
data class PlanningReceipt(val textFr: String, val undo: PlanningIntent.Undo?)

/**
 * Les reçus du planning (§A.4) : « Ajouté au planning », « Judo annulé mar. 21 oct. », et ce que le recalcul a changé
 * (« · Une séance a été replacée jeudi »). « Arrêter ce cours » s'est confirmé avant : pas d'« Annuler » trompeur.
 */
object PlanningReceipts {
    /**
     * [engagements] : la liste d'AVANT l'écriture (pour nommer le cours). [before] / [after] : les propositions avant et
     * après le recalcul de `SportPlanner.plan` (le prototype, qui ne recalcule pas, ne les passe pas).
     */
    fun of(
        intent: PlanningIntent,
        engagements: List<Engagement2027>,
        zoneId: String,
        before: List<ProposedSession2027>? = null,
        after: List<ProposedSession2027>? = null,
    ): PlanningReceipt {
        fun label(id: String) = engagements.firstOrNull { it.id == id }?.label ?: "Le cours"
        fun zoneOf(id: String) = ZoneId.of(engagements.firstOrNull { it.id == id }?.zoneId ?: zoneId)
        // Une intention qui ne modifie rien ne doit pas produire un reçu qui dit le contraire.
        val changed = intent !is PlanningIntent.Undo && PlanningWrites.apply(engagements, intent) != engagements
        val missing = changed.not() && PlanningWrites.touched(intent).none { id -> engagements.any { it.id == id } }
        val base = when {
            intent is PlanningIntent.Undo -> "Modification annulée"
            !changed && missing -> "Ce cours n'est plus dans le planning : rien n'a été modifié."
            !changed -> "Rien n'a été modifié."
            else -> when (intent) {
                is PlanningIntent.AddEngagement -> "Ajouté au planning"
                is PlanningIntent.EditEngagement -> "${intent.engagement.label} modifié"
                is PlanningIntent.CancelOn -> "${label(intent.engagementId)} annulé ${day(intent.day, zoneOf(intent.engagementId))}"
                is PlanningIntent.MoveOn -> {
                    val z = zoneOf(intent.engagementId)
                    "${label(intent.engagementId)} déplacé au ${day(intent.movedDay, z)} · ${PlanningWords.hm(intent.movedStartMinute)}"
                }
                is PlanningIntent.RestoreOn -> "${label(intent.engagementId)} rétabli ${day(intent.day, zoneOf(intent.engagementId))}"
                is PlanningIntent.Suspend -> "${label(intent.engagementId)} suspendu"
                is PlanningIntent.Resume -> "${label(intent.engagementId)} repris"
                is PlanningIntent.End -> "${label(intent.engagementId)} arrêté · les séances passées restent dans ton journal"
                is PlanningIntent.Undo -> "Modification annulée"
            }
        }
        val moved = replaced(before, after, ZoneId.of(zoneId))
        val undoable = changed && intent !is PlanningIntent.End && intent !is PlanningIntent.Undo
        return PlanningReceipt(listOfNotNull(base, moved).joinToString(" · "), if (undoable) PlanningIntent.Undo(intent) else null)
    }

    /** « Une séance a été replacée jeudi » / « 2 séances ont été replacées » / rien si le recalcul n'a rien bougé. */
    internal fun replaced(before: List<ProposedSession2027>?, after: List<ProposedSession2027>?, zone: ZoneId): String? {
        if (before == null || after == null) return null
        // L'identité d'une séance placée : le plan qu'elle sert et l'objectif pour lequel elle est
        // placée. Le créneau, lui, peut changer : c'est justement ce qu'on cherche à dire. Deux séances
        // qui échangent leurs créneaux ont bien été replacées ; une séance entièrement nouvelle dans un
        // nouveau créneau n'a rien déplacé, et rien ne le prouve.
        fun identity(p: ProposedSession2027): Pair<String, String?>? {
            val plan = p.proposal.planId ?: return null
            return plan to p.placedForGoalId
        }
        fun slot(p: ProposedSession2027) = p.slot.dayAt to p.slot.startMinute
        val old = before.mapNotNull { p -> identity(p)?.let { it to slot(p) } }.toMap()
        val moved = after.filter { p ->
            val id = identity(p) ?: return@filter false
            old[id]?.let { it != slot(p) } == true
        }
        if (moved.isNotEmpty()) return when (moved.size) {
            1 -> "Une séance a été replacée ${PlanningWords.weekday(PlanningWords.localDate(moved.single().slot.dayAt, zone))}"
            else -> "${moved.size} séances ont été replacées"
        }
        // Rien de démontrable : on ne prétend pas d'un déplacement, on dit que les propositions ont changé.
        val changed = before.map { identity(it) to slot(it) }.toSet() != after.map { identity(it) to slot(it) }.toSet()
        return if (changed) "Les propositions du Coach ont changé" else null
    }

    private fun day(dayAt: Long, zone: ZoneId) = PlanningWords.shortDate(Instant.ofEpochMilli(dayAt).atZone(zone).toLocalDate())
}
