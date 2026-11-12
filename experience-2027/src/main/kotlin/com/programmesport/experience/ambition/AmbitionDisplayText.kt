package com.programmesport.experience.ambition

import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.experience.actions.ActionChange
import com.programmesport.experience.actions.ActionView

/** Display vocabulary only. Canonical documents, decisions and source identifiers stay intact. */
object AmbitionDisplayText {
    private val quoted = Regex("«[^»]*»")
    private val capacity = Regex("(?:a\\d+/)?((?:energy|muscle|mechanics|terrain|composition_respiration|skill)\\.[a-z_]+(?::[a-z_]+)?)(?:\\[([^]]*)])?")
    private val internalRef = Regex("\\s*\\(?\\b(?:D-?\\d{2}|C[0-9]|P[0-9]|CW-\\d+)\\b\\)?")
    private val methodVersion = Regex("\\bd\\d+-(?:[a-z]+-)*(?:c\\d+-)?v\\d+\\b")
    private val words = mapOf(
        "C2" to "la compréhension", "C3" to "tes mesures", "C4" to "la composition du chemin",
        "C5" to "les méthodes connues", "ledger" to "ton temps disponible",
        "SportPlanner" to "le planning", "RunningPrograms" to "le moteur de course",
        "GripPrograms" to "le moteur de préhension", "PathMethods" to "les méthodes connues",
        "run_21k" to "l'ancien test de 21 km", "run_42k" to "l'ancien test de 42 km",
        "run_half_marathon_21097p5" to "le test du semi-marathon officiel",
        "run_marathon_42195" to "le test du marathon officiel", "run_10k" to "le test de 10 km",
        "running-flat" to "préparation de course sur terrain plat", "grip-dead-hang" to "préparation de la suspension",
        "OUT_OF_SCOPE" to "Pas encore de séances", "BUILT" to "Séances prêtes", "ADAPTED" to "Adapté",
        "ACCOMPANIED" to "Accompagné", "REFUSED" to "Refus motivé")

    /** Quoted user words are retained verbatim, even when they happen to look like a code. */
    fun text(value: String): String = buildString {
        var start = 0
        quoted.findAll(value).forEach { quote ->
            append(systemText(value.substring(start, quote.range.first)))
            append(quote.value)
            start = quote.range.last + 1
        }
        append(systemText(value.substring(start)))
    }

    private fun systemText(value: String): String {
        val named = capacity.replace(value) { found ->
            val label = AmbitionScenes.capacityName(found.groupValues[1])
            val facets = found.groupValues[2].split(',').mapNotNull { field ->
                when (field.trim()) {
                    "axis=flexion" -> "flexion"
                    "axis=abduction" -> "abduction"
                    "modality=run" -> "course"
                    "modality=walk" -> "marche"
                    "modality=cycle" -> "vélo"
                    "modality=swim" -> "natation"
                    else -> null
                }
            }
            label + facets.takeIf { it.isNotEmpty() }?.joinToString(", ", " (", ")").orEmpty()
        }
        val replaced = methodVersion.replace(words.entries.fold(named) { result, (from, to) ->
            result.replace(Regex("\\b${Regex.escape(from)}\\b"), to)
        }, "méthodes versionnées du catalogue")
        // V1.1 lot 1 : les références de décisions internes (D35, D-12, P4, C6…) ne s'affichent plus.
        return internalRef.replace(replaced, "").replace(Regex(" {2,}"), " ").replace(Regex(" ([.,;:)])"), "$1").replace("( ", "(").trim()
    }

    fun isAdoptionReceipt(value: String?) = value?.startsWith(AmbitionAdoption.NOTES_PREFIX) == true

    /** Legacy adoption notes are a receipt, not words personally typed by the owner. */
    fun adoptionReceipt(value: String): String {
        if (!isAdoptionReceipt(value)) return value
        return value.lineSequence().mapIndexed { index, line ->
            when {
                index == 0 -> line // The exact ambition phrase remains the owner's words.
                line.startsWith("Révision de lecture : ") -> "Lecture de référence conservée dans le journal."
                else -> text(line)
            }
        }.joinToString("\n")
    }

    /** Only the technical notes/coverage of this Ambition P4 preview are projected. */
    fun action(view: ActionView): ActionView = view.copy(changes = view.changes.map { change ->
        when {
            change.labelFr in setOf("Notes", "Notes du chemin") -> ActionChange(change.labelFr,
                adoptionReceipt(change.beforeFr), adoptionReceipt(change.afterFr))
            change.labelFr == "Couverture conditionnelle" -> ActionChange(change.labelFr,
                text(change.beforeFr), text(change.afterFr))
            else -> change
        }
    })
}
