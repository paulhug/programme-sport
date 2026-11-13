package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.copilot.SelfNode
import com.programmesport.experience.pedagogy.EssentialGuides
import com.programmesport.experience.training.SessionRecordedEvidence
import com.programmesport.experience.training.recordedNumberFr
import java.time.Instant

/** Exact canonical session facts. Display labels never become measurements or new prescriptions. */
internal class AssistantSessionEvidence(private val delegate: AssistantObjectReader) : AssistantObjectReader {
    override fun read(selection: AssistantContextSelection, world: AssistantWorld): ObjectReading? {
        // Activity contributions are supplied only by the async canonical modelFacts adapter.
        if (selection.kind == "activity") return null
        if (selection.kind == "exercise" && selection.reading == "technique") {
            val exercise = world.pack.exercises.singleOrNull { it.id == selection.id } ?: return null
            return ObjectReading(exercise.fr, "technique", emptyList(), technique(exercise),
                listOf("Catalogue et repères pédagogiques embarqués ${world.pack.version}"),
                listOf("exercise:${exercise.id}"), listOf("Ces repères de geste ne changent ni ta charge ni ta dose prescrite."))
        }
        val exerciseReading = selection.kind == "session" && selection.reading?.startsWith("exercise:") == true
        val stepReading = selection.kind == "session" && selection.reading?.startsWith("step:") == true
        val reading = delegate.read(if (exerciseReading || stepReading) selection.copy(reading = null) else selection, world) ?: return null
        if (selection.kind == "exercise") {
            val exercise = world.pack.exercises.singleOrNull { it.id == selection.id } ?: return null
            return reading.copy(facts = reading.facts + technique(exercise),
                sources = reading.sources + "Catalogue et repères pédagogiques embarqués ${world.pack.version}",
                limits = reading.limits + "Ces repères de geste ne changent ni ta charge ni ta dose prescrite.")
        }
        val set = if (selection.kind == "set") SelfNode.parse("set:${selection.id}") as? SelfNode.SetRecord else null
        if (selection.kind != "session" && set == null) return reading
        val session = world.input.sessions.singleOrNull { it.id == (set?.sessionId ?: selection.id) } ?: return null
        val required = if (exerciseReading) selection.reading?.removePrefix("exercise:") else null
        val requestedExercise = required?.let { id -> world.pack.exercises.singleOrNull { it.id == id } }
        if (required != null && (requestedExercise == null ||
                session.plan.steps.none { it.exercise == required } && session.actual.none { it.exercise == required })) return null
        val focusedStep = if (stepReading) selection.reading?.removePrefix("step:")?.let { id ->
            session.plan.steps.singleOrNull { it.id == id } ?: session.initialPlan?.steps?.singleOrNull { it.id == id }
        } else null
        if (stepReading && focusedStep == null) return null
        val selectedSet = set?.let { node -> session.actual.singleOrNull { it.id == node.setId } }
        if (set != null && selectedSet == null) return null
        val planned = when {
            focusedStep != null -> listOf(focusedStep)
            selectedSet != null -> session.plan.steps.filter { it.id == selectedSet.step }
            required != null -> session.plan.steps.filter { it.exercise == required }
            else -> session.plan.steps.filterNot { it.id in session.retired }
        }
        val relevantSets = when {
            selectedSet != null -> listOf(selectedSet)
            focusedStep != null -> session.actual.filter { it.step == focusedStep.id }
            required != null -> session.actual.filter { it.exercise == required }
            else -> session.actual
        }
        val shownSteps = planned.take(MAX_STEPS)
        val shownSets = relevantSets.takeLast(MAX_SETS)
        val previous = world.input.sessions.filter { it.id != session.id && it.finished != null &&
            it.plan.name == session.plan.name && it.started < session.started }.maxByOrNull { it.started }
        val mixedTonnage = (session.actual + previous?.actual.orEmpty()).any {
            it.load.kg != null && (it.perSide || it.load.kind !in setOf(LoadKind.BAR_TOTAL, LoadKind.OBJECT))
        }
        val base = if (exerciseReading || stepReading) reading.copy(figures = emptyList(), facts = emptyList(),
            limits = emptyList(), question = null, title = if (stepReading)
                "${world.pack.exercises.firstOrNull { it.id == focusedStep?.exercise }?.fr ?: "Étape choisie"} · prescription de la séance"
            else "${requestedExercise?.fr ?: "Mouvement choisi"} · séance ${session.plan.name}") else if (selectedSet != null) reading.copy(
            // The delegate's known set summary and kg figure use a rounded display formatter.
            // Keep calculated comparisons intact; canonical recorded facts below replace the summary.
            facts = emptyList(),
            figures = if (selection.reading == "set-load") reading.figures.map { figure ->
                selectedSet.load.kg?.takeIf { figure.label == "kg déclarés" }?.let { kg ->
                    figure.copy(value = recordedNumberFr(kg))
                } ?: figure
            } else reading.figures,
        ) else reading.copy(
            facts = reading.facts.filterNot { mixedTonnage && it.startsWith("Tonnage déclaré") },
            limits = reading.limits.filterNot { mixedTonnage && it.startsWith("Tonnage déclaré") })
        fun at(time: Long) = Instant.ofEpochMilli(time).atZone(world.zone).toString()
        val facts = buildList {
            requestedExercise?.let { add("Mouvement explicitement choisi pour la suite : ${it.fr}. La proposition devra réellement le contenir pour être retenue.") }
            add("Séance relue dans son état canonique actuel : ${at(session.started)} ; les valeurs corrigées remplacent les anciennes valeurs.")
            add("${session.actual.size} série${if (session.actual.size == 1) " réellement validée" else "s réellement validées"}. " +
                "${session.corrections.size} correction${if (session.corrections.size == 1) " enregistrée" else "s enregistrées"} ; une absence de valeur n’est jamais un zéro.")
            if (session.finished != null) {
                val activity = SessionReducer.activity(session, world.zone.id)
                add("État du réalisé : ${ActivityFacts.sentenceFr(activity.state)}")
            } else add("Séance encore ouverte ; sa partie à venir n’est pas un résultat.")
            shownSteps.forEach { step ->
                add("Prévu — ${SessionDigest.step(step, world.pack)}. Statut : " + when (step.id) {
                    in session.retired -> "prescription historique retirée de la suite"
                    in session.done -> "étape terminée"
                    in session.skipped -> "étape passée, pas une série réalisée"
                    else -> "étape non terminée"
                } + ".")
            }
            focusedStep?.let { step ->
                add("Charge prescrite pour cette étape : ${step.load.label()}.")
                add("Repos prévu : ${step.rest} s ; un repos prévu n’est pas une durée de repos mesurée.")
                step.tempo?.let { add("Tempo prescrit : $it.") }
                step.rir?.let { add("Marge cible prescrite : $it répétitions en réserve.") }
                if (step.purpose.isNotBlank()) add("Intention de cette étape : ${step.purpose}")
                if (step.id in session.retired || session.plan.steps.none { it.id == step.id })
                    add("Cette prescription est historique : elle ne doit pas être appliquée comme prochaine étape.")
                world.pack.exercises.singleOrNull { it.id == step.exercise }?.let { addAll(technique(it)) }
            }
            shownSets.forEach { result ->
                val name = world.pack.exercises.firstOrNull { it.id == result.exercise }?.fr ?: "Exercice du journal"
                val dose = listOfNotNull(result.reps?.let { "$it répétitions" }, result.seconds?.let { "$it s" },
                    result.distanceM?.let { "${recordedNumberFr(it)} m" }).joinToString(" ; ").ifBlank { "dose non renseignée" }
                val effort = listOfNotNull(result.rpe?.let { "RPE ${recordedNumberFr(it)}/10 déclaré" },
                    result.rir?.let { "$it répétitions en réserve déclarées" }).joinToString(" ; ").ifBlank { "effort ressenti non renseigné" }
                add("Réalisé — $name, série ${result.ordinal} : $dose${if (result.perSide) " par côté" else ""} ; " +
                    "${SessionRecordedEvidence.loadFr(result.load)} ; $effort ; " +
                    (result.realRest?.let { "repos réel $it s" } ?: "repos réel inconnu") +
                    (result.techniqueOk?.let { if (it) " ; technique déclarée correcte" else " ; technique déclarée à revoir" } ?: " ; technique non renseignée") +
                    ". Source : série validée le ${at(result.at)}.")
                if (world.settings.assistantHealthAccess && result.context in setOf("pain", "illness"))
                    add("Contraintes prises en compte — $name, série ${result.ordinal} : " +
                        if (result.context == "pain") "douleur déclarée." else "maladie déclarée.")
            }
        }
        val limits = buildList {
            addAll(base.limits)
            add("Un résultat ne constitue pas une hausse de charge automatique. La prochaine prescription appartient au moteur et reste à confirmer.")
            if (planned.size > shownSteps.size) add("${planned.size - shownSteps.size} étapes supplémentaires ne sont pas détaillées dans ce contexte borné.")
            if (relevantSets.size > shownSets.size) add("${relevantSets.size - shownSets.size} séries plus anciennes ne sont pas détaillées dans ce contexte borné.")
            if (!world.settings.assistantHealthAccess) add("Les contextes Santé des séries ne sont pas transmis.")
            if (mixedTonnage) add("Les charges par main, affichages de machine, charges ajoutées et quantités par côté ne sont pas additionnés comme un tonnage commun.")
        }
        return base.copy(facts = base.facts + facts,
            sources = (base.sources + "Journal canonique des séances ; séries et corrections relues à l’envoi").distinct(),
            entities = (base.entities + "session:${session.id}" + shownSets.map { SelfNode.SetRecord(session.id, it.id).key }).distinct(),
            limits = limits)
    }

    private fun technique(exercise: Exercise): List<String> {
        val guide = EssentialGuides.of(exercise.id)
        return if (guide != null) buildList {
            add("Repères de geste — ${exercise.fr} : ${guide.purposeFr}")
            guide.setup.forEach { add("Installation : $it") }
            guide.execution.forEach { add("Exécution : $it") }
            add("Respiration : ${guide.breathingFr}")
            guide.keyPoints.forEach { add("À vérifier : $it") }
            guide.errors.forEach { add("Erreur fréquente : ${it.errorFr} Correction : ${it.fixFr}") }
            add("Quand arrêter ou adapter : ${guide.stopFr}")
            add("Provenance de la fiche : ${guide.provenance}")
        } else listOf(
            "Installation : ${exercise.technique.setup}", "Exécution : ${exercise.technique.execution}",
            "Respiration : ${exercise.technique.breathing}", "Erreurs fréquentes : ${exercise.technique.errors}",
            "Sécurité du geste : ${exercise.technique.safety}", "Comptage : ${exercise.technique.counting}")
            .filter { it.substringAfter(':').isNotBlank() }
    }

    private companion object {
        const val MAX_STEPS = 24
        const val MAX_SETS = 40
    }
}
