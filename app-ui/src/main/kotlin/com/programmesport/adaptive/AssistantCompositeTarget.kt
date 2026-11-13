package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.programme.CompositeTargetRevision
import com.programmesport.programme.ProgramSheet
import com.programmesport.programme.CanonicalProgramContext
import java.time.Instant

/** Selects a declared absolute target. The domain alone rewrites and reparses the full document. */
internal object AssistantCompositeTarget {
    fun resolve(original: String, expected: Goal, raw: Double, world: AssistantWorld): AssistantIntentResolution? {
        val today = Instant.ofEpochMilli(world.now).atZone(world.zone).toLocalDate()
        if (ProgramSheet.parse(expected.name, today, world.pack.exercises).goals.size < 2) return null
        fun reject(message: String) = AssistantIntentResolution(null, "$message Rien n’est modifié.")
        val context = try { CanonicalProgramContext.resolve(expected, world.programs, world.now, world.zone, world.pack.exercises) }
            catch (_: IllegalArgumentException) { return reject("Relis les métadonnées canoniques de cette ambition et de son programme parent.") }
        val effective = world.input.goals.singleOrNull { it.id == expected.id }
        if (!context.trainingEnabled || effective != context.effectiveGoal)
            return reject("Cette ambition ou son programme parent est en pause, ou sa lecture effective n’est plus disponible. Relis le programme.")
        val sheet = ProgramSheet.read(requireNotNull(effective), today, world.pack.exercises, world.zone)
        if (!Coach.active(expected)) return reject("Cette ambition n’est plus active.")
        val explicitTarget = Regex("(?:\\b(?:a|à|vers|pour)\\s+|=\\s*)(\\d+(?:[.,]\\d+)?)\\s*[^.,;!?]*$", RegexOption.IGNORE_CASE)
            .find(original)?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()
        if (explicitTarget != raw) return reject("Indique la nouvelle cible absolue, par exemple « à 150 kg ». Une variation ne suffit pas.")
        val clean = " ${AssistantSignals.flatten(original).replace(Regex("[^a-z0-9]+"), " ").trim()} "
        fun mentioned(value: String): Boolean {
            val key = AssistantSignals.flatten(value).replace(Regex("[^a-z0-9]+"), " ").trim()
            return key.length >= 3 && clean.contains(" $key ")
        }
        val choices = sheet.goals.filter { item ->
            val exercise = world.pack.exercises.firstOrNull { it.id == item.exercise }
            (listOf(item.labelFr, item.exercise.orEmpty()) + listOfNotNull(exercise?.fr, exercise?.en) +
                exercise?.aliases.orEmpty()).any(::mentioned) ||
                when (item.kind) {
                    ProgramSheet.Kind.REPS -> when (item.exercise) {
                        "pullup" -> mentioned("traction") || mentioned("tractions")
                        "pushup" -> mentioned("pompe") || mentioned("pompes")
                        else -> false
                    }
                    ProgramSheet.Kind.BODY_WEIGHT -> mentioned("poids") || mentioned("composition corporelle") || mentioned("gras")
                    ProgramSheet.Kind.GRIP -> mentioned("grip")
                    ProgramSheet.Kind.CARDIO -> mentioned("cardio")
                    else -> false
                }
        }
        val chosen = choices.singleOrNull() ?: return reject("Précise un seul objectif du programme : ${sheet.goals.joinToString { it.labelFr }}.")
        if (chosen.targets.isEmpty()) return reject("${chosen.labelFr} n’a pas encore de cible mesurée déclarée. Choisis d’abord sa mesure dans le programme.")
        // A time window, deadline, load convention or baseline is a separate request, never discarded.
        if (Regex("\\b(?:en|pendant|avant|apres|depart|actuellement|pointe|echeance|par main|barre)\\b")
                .containsMatchIn(AssistantSignals.flatten(original)))
            return reject("Cette demande change aussi une fenêtre, un départ ou une condition. Précise uniquement la cible à réviser ; les conditions existantes seront conservées.")
        val index = if (chosen.targets.size == 1) 0 else {
            val old = Regex("\\bde\\s+(\\d+(?:[.,]\\d+)?)\\s*(?:kg|repetitions?|reps?)?\\s+(?:a|à|vers)\\b", RegexOption.IGNORE_CASE)
                .find(original)?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()
            chosen.targets.indices.singleOrNull { chosen.targets[it] == old }
                ?: return reject("Ce repère comporte plusieurs paliers. Indique la cible actuelle exacte à remplacer et la nouvelle cible.")
        }
        if (chosen.kind !in setOf(ProgramSheet.Kind.LIFT, ProgramSheet.Kind.REPS, ProgramSheet.Kind.BODY_WEIGHT))
            return reject("Cette unité demande une sélection explicite dans le programme avant révision.")
        if (chosen.unit == "kg" && !Regex("\\b(?:kg|kilos?|kilogrammes?|grammes?|g)\\b", RegexOption.IGNORE_CASE).containsMatchIn(original))
            return reject("Indique explicitement l’unité de cette cible (${chosen.unit}).")
        val scalar = expected.copy(unit = chosen.unit.ifEmpty { "repetitions" })
        val value = AssistantDurableRequests.targetFromEvidence(scalar, raw, original)
            ?: return reject("La valeur doit être absolue, positive et exprimée dans l’unité existante.")
        if (value == chosen.targets[index] || chosen.kind == ProgramSheet.Kind.REPS && value % 1.0 != 0.0)
            return reject("Choisis une nouvelle cible différente, avec un nombre entier pour les répétitions.")
        val prefix = if (chosen.kind == ProgramSheet.Kind.BODY_WEIGHT) "Objectif corporel — " else ""
        return AssistantIntentResolution(AssistantExecutableIntent.CompositeTarget(expected,
            CompositeTargetRevision.Selection(chosen, index), value),
            "Je peux faire vérifier cette cible dans le programme complet, avant toute confirmation.",
            context.factsFr + listOf(prefix + "Cible actuelle : ${ProgramSheet.lineFr(chosen)}",
                prefix + "Nouvelle cible demandée : $value ${chosen.unit.ifEmpty { "répétitions" }} (palier ${index + 1}).",
                "Les autres cibles, départs, fenêtres et conditions seront relus et conservés par la revue du domaine."),
            "Vérifier la cible du programme")
    }
}
