package com.programmesport.chemin.c5

import com.programmesport.*
import java.time.ZoneId

/** D37 technical skill proxy. Replaces an explicitly declared existing descent, never adds a dose. */
object TechnicalDescent {
    const val SCOPE = "terrain.technical_descent:declared_practice"
    const val METHOD = "method:technical_descent_practice_v1"
    enum class TerrainStage { DRY_ROLLING, ROOTS_AND_STONES, STEEP }
    data class Request(val startAt: Long, val zoneId: String, val segmentStepId: String,
        val routeId: String, val existingDescentDeclared: Boolean?, val markedTrail: Boolean?, val dry: Boolean?,
        val stage: TerrainStage?, val stageExplicitlyConfirmed: Boolean, val poles: Boolean?)

    fun apply(existing: D37ExistingEasyOuting, journal: SelfJournal, now: Long, request: Request): D37PracticeReport {
        val base = existing.plan
        val notes = listOf("Cette pratique remplace un segment existant, sans volume ajouté ni vitesse prescrite.",
            "Au plus une fois par 7 jours : règle de prudence de Claude, pas une dose scientifique.",
            "Un stage ou un club de trail reste conseillé pour le savoir-faire technique.")
        fun refused(reason: String) = D37PracticeReport(base, null, false, listOf(reason), notes)
        val zone = runCatching { ZoneId.of(request.zoneId) }.getOrNull() ?: return refused("Précise le fuseau de la sortie.")
        D37PracticeHistory.commonBlockers(base, journal, now, request.startAt, zone).firstOrNull()?.let { return refused(it) }
        val activities = D37PracticeHistory.canonical(journal, now) ?: return refused("Relis le journal : les sorties prévues et réalisées ne sont pas cohérentes.")
        if (request.routeId.isBlank() || request.routeId.length > 200 || request.existingDescentDeclared != true)
            return refused("Choisis un segment de descente déjà présent dans cette sortie et déclare son itinéraire.")
        if (request.markedTrail != true) return refused("La descente technique reste sur un sentier balisé. Hors sentier ou terrain inconnu : refusé.")
        if (request.dry != true) return refused("Commence sur sol sec. Sol mouillé ou état inconnu : la descente technique attend.")
        if (request.stage == null || !request.stageExplicitlyConfirmed || request.poles == null)
            return refused("Déclare le terrain choisi et les bâtons oui ou non. Aucun passage de palier n'est automatique.")
        D35Downhill.spacingBlockers(journal, now, request.startAt).firstOrNull()?.let { return refused(it) }
        if (!D37PracticeHistory.spacing(activities, D37PracticeHistory.DESCENT, now, request.startAt, zone, 7))
            return refused("Garde au moins 7 jours entre les pratiques de descente technique, prévues ou réalisées.")
        val tomorrow = D37PracticeHistory.day(request.startAt, zone).plusDays(1)
        if (D37PracticeHistory.hardOn(activities, journal, now, tomorrow, zone))
            return refused("Une séance difficile est prévue à J+1 : garde cette sortie sans descente technique.")
        val step = base.steps.singleOrNull { it.id == request.segmentStepId && it.exercise == "run" && it.block == Block.MAIN }
            ?: return refused("Le segment de descente choisi n'est plus présent dans la sortie facile.")
        if (base.steps.any { step.id in it.dependsOn }) return refused("Ce segment a des dépendances : relis la sortie avant de le modifier.")
        val changed = step.copy(id = D37PracticeHistory.DESCENT + request.stage.name.lowercase() + "/" + step.id,
            paceLow = null, paceHigh = null,
            instruction = "Regarde loin.\nGarde des pas courts.\nUtilise les bras pour l'équilibre.\n" +
                (if (request.poles) "Bâtons déclarés : tu peux les utiliser.\n" else "Pratique sans bâtons, comme déclaré.\n") +
                "Reste sur le terrain déclaré ; arrête à toute douleur ou si le sol devient mouillé.",
            purpose = "Pratique technique sur la descente existante, pas un niveau mesuré.",
            presentation = StepPresentation(step.exercise, step.block, "Descente technique"))
        val plan = base.copy(steps = base.steps.map { if (it.id == step.id) changed else it })
        return D37PracticeReport(base, plan, true, emptyList(), notes)
    }
}
