package com.programmesport.adaptive

import com.programmesport.*

/** Exact exercise identities only. An ambiguous alias leads to a question, never a guessed edit. */
internal object AssistantLiveReplacement {
    data class Prepared(val edit: PlanEdit?, val facts: List<String>, val unavailable: String? = null)

    fun resolve(text: String, world: AssistantWorld, selected: AssistantContextSelection? = null): AssistantIntentResolution? {
        val clean = AssistantSignals.flatten(text).trimEnd('.', '!', '?', ' ')
        val phrase = Regex("^(?:remplace|remplacer|change)\\s+(.+?)\\s+par\\s+(.+?)\\s*$").matchEntire(clean) ?: return null
        val scoped=AssistantSessionScope.live(text,world,selected)
        val session=scoped.session ?: return AssistantIntentResolution(null,requireNotNull(scoped.unavailable))
        val selectedStep=selected?.takeIf {it.kind=="session"}?.reading?.takeIf {it.startsWith("step:")}?.removePrefix("step:")
        if(selectedStep!=null && session.plan.steps.none {it.id==selectedStep})return AssistantIntentResolution(null,
            "L’étape choisie n’est plus dans la prescription courante. Relis la séance avant de préparer son remplacement.")
        fun simplified(value: String) = AssistantSignals.flatten(value)
            .replace(Regex("^(?:(?:l|le|la|les|un|une|des|exercice)\\s+)+"), "").trim()
        fun matches(exercise: Exercise, value: String) = (listOf(exercise.id.replace('_', ' '), exercise.fr) + exercise.aliases)
            .any { simplified(it) == simplified(value) }
        val current = simplified(phrase.groupValues[1]) in setOf("actuel", "courant", "en cours", "cet exercice", "celui ci",
            "ce mouvement", "ce mouvement la", "cet exercice la", "mouvement actuel")
        val targets = session.plan.steps.filter { step ->
            step.block in setOf(Block.MAIN, Block.CORE, Block.MOBILITY) && step.id !in session.done + session.skipped &&
                (selectedStep == null || step.id == selectedStep) &&
                if (current) step.id == session.current else world.pack.exercises.any { it.id == step.exercise && matches(it, phrase.groupValues[1]) }
        }
        val replacements = world.pack.exercises.filter { matches(it, phrase.groupValues[2]) }
        if (targets.size != 1 || replacements.size != 1) return AssistantIntentResolution(null,
            "Donne le nom exact d’un exercice restant et de son remplacement. Tu peux aussi dire « Remplace l’exercice actuel par … ». Rien n’est modifié.")
        val target = targets.single()
        val replacement = replacements.single()
        if (target.exercise == replacement.id) return AssistantIntentResolution(null, "Cet exercice est déjà prévu. Rien n’est modifié.")
        val intent = AssistantExecutableIntent.LiveReplacement(session.id, target.id, replacement.id, AssistantSessionScope.binding(session))
        val prepared = prepare(world.pack, world.input, session, intent, world.now)
        return AssistantIntentResolution(intent.takeIf { prepared.edit != null },
            prepared.unavailable ?: "Le moteur a préparé le remplacement. Vérifie les nouvelles valeurs avant de les appliquer.",
            prepared.facts, "Vérifier ce remplacement".takeIf { prepared.edit != null })
    }

    fun prepare(pack: Pack, input: Input, session: Session,
        intent: AssistantExecutableIntent.LiveReplacement, now: Long): Prepared {
        fun refused(message: String, facts: List<String> = emptyList()) = Prepared(null, facts, message)
        if (session.id != intent.sessionId || session.finished != null) return refused("Cette séance n’est plus en cours.")
        if(AssistantSessionScope.binding(session)!=intent.sourceBinding)return refused("La séance source a changé depuis cette proposition. Demande un nouveau remplacement à partir de son état actuel.")
        val target = session.plan.steps.singleOrNull { it.id == intent.targetStepId }
            ?: return refused("L’exercice choisi n’est plus dans cette séance.")
        val replacement = pack.exercises.singleOrNull { it.id == intent.exerciseId }
            ?: return refused("Le remplacement n’est plus dans la bibliothèque.")
        val suggested = LiveSuggestions(pack, now).propose(input, session, PlanEditKind.REPLACE,
            replacement.id, target.id, target.block)
        val values = suggested.values ?: return refused(suggested.explanation.joinToString(" "), suggested.explanation)
        if (suggested.missing.isNotEmpty()) return refused(
            "Il reste des valeurs à choisir : ${suggested.missing.joinToString(" ; ")}. Ouvre les outils de séance pour les renseigner.", suggested.explanation)
        val load = values.load ?: return refused("La charge du nouvel exercice est inconnue. Choisis-la dans les outils de séance.", suggested.explanation)
        val used = session.plan.steps.map { it.id }.toSet()
        var index = 1
        while ("${target.id}-assistant-$index" in used) index++
        val step = Step(
            id = "${target.id}-assistant-$index", exercise = replacement.id, block = target.block,
            sets = values.sets, reps = values.reps, seconds = values.seconds, distanceM = values.distanceM,
            load = load, rest = values.rest, tempo = values.tempo, rir = values.rir,
            perSide = replacement.unilateral, paceLow = values.paceLow, paceHigh = values.paceHigh,
            instruction = replacement.technique.execution,
            purpose = "Remplacement choisi dans l’Assistant ; seul le réalisé sera compté.",
            hard = LiveSessionEditing.demanding(replacement, values.rir, values.paceLow, input.settings.easyPace),
            dependsOn = SpecificWarmup.remainingPrerequisites(session, target), suggestion = suggested.trace)
        val edit = PlanEdit(PlanEditKind.REPLACE, target.id, step)
        return try {
            val reviewed = LiveSessionEditing.review(pack, input, session, edit, now)
            Prepared(edit, suggested.explanation + listOf("Avant : ${SessionDigest.step(target, pack)}.",
                "Après : ${SessionDigest.step(step, pack)}.") + reviewed)
        } catch (error: IllegalArgumentException) {
            refused(error.message ?: "Ce remplacement ne respecte pas les contraintes de la séance.", suggested.explanation)
        }
    }
}
