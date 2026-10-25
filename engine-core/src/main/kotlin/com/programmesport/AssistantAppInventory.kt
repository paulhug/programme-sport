package com.programmesport

/** Read-only answers from the current journal snapshot, never from conversation memory. */
internal object AssistantAppInventory {
    fun read(text: String, world: AssistantWorld): List<String>? {
        val flat = AssistantSignals.flatten(text).trim().trimEnd('?', '.', '!').trim()
        val request = Regex("^(?:quels sont|liste|montre(?: moi)?|affiche(?: moi)?|rappelle(?: moi)?) mes (objectifs|programmes)(?: (?:enregistres|dans l appli|actuels))?$")
            .matchEntire(flat) ?: return null
        return if (request.groupValues[1] == "programmes") {
            val rows = world.programs.sortedBy { it.id }
            listOf("Programmes enregistrés : ${rows.size}.") + rows.take(20).map {
                "${it.title.take(160)} · ${programStatus(it.status)}"
            } + if (rows.size > 20) listOf("20 programmes affichés ; les autres restent consultables dans Entraînement.") else emptyList()
        } else {
            val rows = world.goals.sortedBy { it.id }
            listOf("Objectifs enregistrés : ${rows.size}.") + rows.take(20).map {
                "${it.name.take(160)} · ${goalStatus(it.status)}"
            } + if (rows.size > 20) listOf("20 objectifs affichés ; les autres restent consultables dans Entraînement.") else emptyList()
        }
    }

    private fun goalStatus(status: GoalStatus) = when (status) {
        GoalStatus.ACTIVE -> "actif"
        GoalStatus.MAINTAIN -> "maintien"
        GoalStatus.PAUSED -> "en pause"
        GoalStatus.COMPLETE -> "terminé"
        GoalStatus.ABANDONED -> "abandonné"
        GoalStatus.ARCHIVED -> "archivé"
    }

    private fun programStatus(status: GoalProgramStatus) = when (status) {
        GoalProgramStatus.ACTIVE -> "actif"
        GoalProgramStatus.PAUSED -> "en pause"
        GoalProgramStatus.COMPLETE -> "terminé"
        GoalProgramStatus.ARCHIVED -> "archivé"
    }
}
