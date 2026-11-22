package com.programmesport

import java.time.Instant
import java.time.ZoneId

/** Read-only admission to the existing programme metadata/status writers and ordinary P4 review. */
object AssistantProgramChanges {
    enum class Field { TITLE, DESCRIPTION, PRIORITY, DEADLINE, STATUS }
    data class Review(val expected: GoalProgram, val after: GoalProgram, val fields: Set<Field>, val factsFr: List<String>) {
        override fun toString() = "AssistantProgramChanges.Review(REDACTED)"
        val capability: String get() = when {
            fields == setOf(Field.STATUS) && after.status == GoalProgramStatus.PAUSED -> "pause_program"
            fields == setOf(Field.STATUS) && after.status == GoalProgramStatus.ACTIVE -> "resume_program"
            else -> "edit_program_metadata"
        }
    }
    fun fields(expected: GoalProgram, after: GoalProgram): Set<Field> = buildSet {
        if (expected.title != after.title) add(Field.TITLE)
        if (expected.description != after.description) add(Field.DESCRIPTION)
        if (expected.defaultPriority != after.defaultPriority) add(Field.PRIORITY)
        if (expected.defaultDeadline != after.defaultDeadline) add(Field.DEADLINE)
        if (expected.status != after.status) add(Field.STATUS)
    }
    fun privateProgram(program: GoalProgram, goals: List<Goal>): Boolean =
        AssistantModelPrivacy.modelPrograms(listOf(program), goals, false).isEmpty()

    fun review(expected: GoalProgram, after: GoalProgram, goals: List<Goal>, healthAllowed: Boolean, now: Long, zone: ZoneId): Review {
        val privateValue = privateProgram(expected, goals) || privateProgram(after, goals)
        require(healthAllowed || !privateValue) {
            "${AssistantModelPrivacy.BODY_GOAL_MARKER} l’accès Santé est désactivé. Ouvre la fiche du programme pour gérer ses données localement."
        }
        require(after == expected.copy(title = after.title, description = after.description, defaultPriority = after.defaultPriority,
            defaultDeadline = after.defaultDeadline, status = after.status)) {
            "L’identité, l’ordre des objectifs et les dates de source du programme doivent rester inchangés."
        }
        val fields = fields(expected, after)
        require(fields.isNotEmpty()) { "Cette valeur est déjà enregistrée ; aucune modification n’est nécessaire." }
        require(fields.size == 1) { "Précise un changement à la fois pour relire chaque effet avant sa confirmation." }
        if (Field.STATUS !in fields) require(GoalPrograms.valid(after)) { "Relis les métadonnées du programme avant de préparer ce changement." }
        if (Field.STATUS in fields) require(expected.status in setOf(GoalProgramStatus.ACTIVE, GoalProgramStatus.PAUSED) &&
            after.status in setOf(GoalProgramStatus.ACTIVE, GoalProgramStatus.PAUSED)) {
            "Ce changement de cycle de vie se fait depuis la fiche du programme."
        }
        val children = GoalPrograms.children(expected, goals)
        fun day(at: Long?) = at?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate().toString() } ?: "aucune"
        fun status(value: GoalProgramStatus) = when (value) {
            GoalProgramStatus.ACTIVE -> "actif"
            GoalProgramStatus.PAUSED -> "en pause"
            GoalProgramStatus.COMPLETE -> "terminé"
            GoalProgramStatus.ARCHIVED -> "archivé"
        }
        val facts = buildList {
            add((if (privateValue) "${AssistantModelPrivacy.BODY_GOAL_MARKER} " else "") + "Programme relu : ${expected.title}. ${children.size} objectifs rattachés conservés.")
            when (fields.single()) {
                Field.TITLE -> add("Nom : ${expected.title} → ${after.title}.")
                Field.DESCRIPTION -> add("Description : ${expected.description ?: "non renseignée"} → ${after.description ?: "non renseignée"}.")
                Field.STATUS -> {
                    add("État du programme : ${status(expected.status)} → ${status(after.status)}.")
                    add(if (after.status == GoalProgramStatus.PAUSED) "Ses objectifs quittent les propositions habituelles ; leurs états propres et le réalisé restent conservés."
                        else "Seuls les objectifs dont l’état propre permet l’entraînement peuvent retrouver les propositions habituelles ; aucun objectif terminé ou en pause n’est réactivé.")
                }
                Field.PRIORITY -> {
                    add("Priorité par défaut : ${expected.defaultPriority ?: "non renseignée"} → ${after.defaultPriority ?: "non renseignée"}.")
                    val affected = children.count { it.inheritProgramPriority }
                    add("$affected objectifs héritent de ce réglage ; leurs priorités propres restent enregistrées.")
                }
                Field.DEADLINE -> {
                    add("Échéance par défaut : ${day(expected.defaultDeadline)} → ${day(after.defaultDeadline)} (${zone.id}).")
                    after.defaultDeadline?.let { at ->
                        if (Instant.ofEpochMilli(at).atZone(zone).toLocalDate() < Instant.ofEpochMilli(now).atZone(zone).toLocalDate())
                            add("La date déclarée précède le jour civil courant ; aucune réussite ni réalisation n’en est déduite.")
                    }
                    children.filter { it.inheritProgramDeadline }.forEach { child ->
                        add("Échéance héritée de ${child.name} : ${day(GoalPrograms.resolve(expected, child).deadline)} → ${day(GoalPrograms.resolve(after, child).deadline)}.")
                    }
                    add("Les échéances propres des autres objectifs restent inchangées ; retirer l’échéance héritée ne réactive aucune ancienne date.")
                }
            }
            add("Aucun objectif réécrit, aucune séance créée ni réalisée. Confirmation encore nécessaire.")
        }
        return Review(expected, after, fields, facts)
    }
}
