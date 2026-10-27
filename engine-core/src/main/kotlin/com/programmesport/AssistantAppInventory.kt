package com.programmesport

/**
 * Read-only answers from the current journal snapshot, never from conversation memory.
 *
 * Three rows by default, active ones first, then « … et N autres, dites « tout » pour la liste ».
 * The whole list (up to [FULL_ROWS]) only when the person asks for it, in the same message
 * (« tous mes objectifs », « détaille mes programmes ») or right after (« tout »).
 */
internal object AssistantAppInventory {

    const val FULL_ROWS = 20

    private const val KIND = "(objectifs?|programmes?)"
    private val REQUESTS = listOf(
        // « Quels sont mes objectifs ? », « Montre-moi mes programmes enregistrés », « Mes objectifs ? »
        Regex("^(?:(?:quels|quelles) sont |c est quoi |rappelle moi |liste(?: moi)? |montre(?: moi)? |affiche(?: moi)? |" +
            "donne moi |dis moi |je veux voir |la liste de |detaille |detaille moi )?(?:tous )?(?:mes|mon) $KIND" +
            "(?: (?:enregistres?|dans l appli(?:cation)?|actuels?|en cours))?$"),
        // « J'ai quels programmes ? », « Quels objectifs j'ai ? », « Quels programmes ai-je ? »
        Regex("^(?:j ai |ai je )?(?:quels|quel) $KIND(?: (?:j ai|ai je|sont enregistres|en cours|actifs))?$"),
        // « Qu'est-ce que j'ai comme objectifs ? », « J'ai quoi comme programmes ? », « Combien d'objectifs j'ai ? »
        Regex("^(?:qu est ce que j ai|j ai quoi|qu ai je) comme $KIND(?: en cours)?$"),
        Regex("^(?:combien d|j ai combien d) $KIND(?: j ai| ai je)?(?: en cours)?$"),
    )

    fun read(text: String, world: AssistantWorld, previous: List<AssistantTurn> = emptyList()): List<String>? {
        val detail = AssistantBrevity.detailRequested(text)
        kind(text)?.let { return rows(it, world, detail) }
        // « Tout » juste après une liste raccourcie : la même liste, en entier.
        val last = previous.lastOrNull() ?: return null
        val short = AssistantSignals.flatten(text).split(' ').size <= 4
        if (!detail || !short) return null
        return kind(last.userText)?.let { rows(it, world, detail = true) }
    }

    internal fun kind(text: String): String? {
        val flat = AssistantSignals.flatten(text).trim().trimEnd('?', '.', '!').trim()
        val match = REQUESTS.firstNotNullOfOrNull { it.matchEntire(flat) } ?: return null
        return if (match.groupValues[1].startsWith("programme")) "programmes" else "objectifs"
    }

    private fun rows(kind: String, world: AssistantWorld, detail: Boolean): List<String> =
        if (kind == "programmes") {
            val rows = world.programs.sortedWith(compareBy({ it.status.ordinal }, { it.id }))
            listOf("Programmes enregistrés : ${rows.size}.") +
                limited(rows.map { "${it.title.take(160)} · ${programStatus(it.status)}" }, detail, "programmes")
        } else {
            val rows = world.goals.sortedWith(compareBy({ it.status.ordinal }, { it.id }))
            listOf("Objectifs enregistrés : ${rows.size}.") +
                limited(rows.map { "${it.name.take(160)} · ${goalStatus(it.status)}" }, detail, "objectifs")
        }

    private fun limited(rows: List<String>, detail: Boolean, noun: String): List<String> =
        if (!detail) AssistantBrevity.items(rows, detail = false, noun = noun)
        else rows.take(FULL_ROWS) + if (rows.size > FULL_ROWS)
            listOf("$FULL_ROWS $noun affichés ; les autres restent consultables dans Entraînement.") else emptyList()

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
