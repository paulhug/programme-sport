package com.programmesport.experience.today

import com.programmesport.Block
import com.programmesport.Plan
import com.programmesport.anatomy.ExerciseAnatomyCatalog
import com.programmesport.anatomy.Highlight
import com.programmesport.anatomy.HighlightRole
import com.programmesport.anatomy.MuscleRole
import com.programmesport.anatomy.StructureId

/**
 * Carte « ce que la séance fait travailler » : les rôles viennent du catalogue anatomique validé
 * (aucun rôle inventé), pondérés par le nombre de séries prescrites. Seuls les blocs principal et
 * gainage comptent : l'échauffement et la mobilité ne disent pas ce que la séance vise.
 */
object SessionFocus {
    private val COUNTED = setOf(Block.MAIN, Block.CORE)
    private fun weight(role: MuscleRole) = when (role) { MuscleRole.PRIMARY -> 1f; MuscleRole.SECONDARY -> 0.5f; MuscleRole.STABILIZER -> 0.25f }

    fun of(plan: Plan, catalog: ExerciseAnatomyCatalog): MuscleFocus? {
        val steps = plan.steps.filter { it.block in COUNTED }
        if (steps.isEmpty()) return null
        val weights = LinkedHashMap<StructureId, Float>()
        val strongest = HashMap<StructureId, MuscleRole>()
        var covered = 0
        steps.forEach { step ->
            val anatomy = catalog[step.exercise] ?: return@forEach
            covered++
            anatomy.muscles.forEach { (id, role) ->
                weights[id] = (weights[id] ?: 0f) + step.sets.coerceAtLeast(1) * weight(role)
                strongest.merge(id, role) { a, b -> if (a.ordinal <= b.ordinal) a else b }
            }
        }
        if (covered == 0 || weights.isEmpty()) return null
        val max = weights.values.max()
        val taxonomy = catalog.taxonomy
        // Un muscle partie d'un groupe se nomme par son groupe (« vaste latéral » → « quadriceps »).
        fun name(id: StructureId): String = taxonomy.find(id)?.let { s -> s.group?.let { taxonomy.find(it)?.labelFr } ?: s.labelFr } ?: id.value
        fun names(role: MuscleRole) = weights.entries.filter { strongest[it.key] == role }.sortedByDescending { it.value }
            .map { name(it.key) }.distinct()
        // Chaque exercice compté apporte d'abord son muscle principal de référence : le premier que le
        // catalogue anatomique cite pour lui (grand pectoral au développé couché, grand dorsal à la
        // traction). Une séance « tirer et pousser » nomme ainsi les deux, même si le dos cumule plus de séries.
        val representative = steps.sortedByDescending { it.sets }
            .mapNotNull { step -> catalog[step.exercise]?.withRole(MuscleRole.PRIMARY)?.firstOrNull()?.let(::name) }
            .distinct()
        val primary = (representative + names(MuscleRole.PRIMARY)).distinct().take(5)
        val secondary = names(MuscleRole.SECONDARY).filterNot { it in primary }.take(3)
        val highlights = weights.map { (id, w) ->
            Highlight(id, role = when (strongest.getValue(id)) {
                MuscleRole.PRIMARY -> HighlightRole.PRIMARY
                MuscleRole.SECONDARY -> HighlightRole.SECONDARY
                MuscleRole.STABILIZER -> HighlightRole.STABILIZER
            }, intensity = 0.35f + 0.65f * (w / max))
        }
        val partial = if (covered < steps.size) " Carte partielle : $covered exercices sur ${steps.size} ont une anatomie connue." else ""
        val description = buildString {
            append("Muscles principaux de la séance : ").append(primary.joinToString(", ").ifEmpty { "non renseignés" }).append('.')
            if (secondary.isNotEmpty()) append(" Secondaires : ").append(secondary.joinToString(", ")).append('.')
            append(partial)
        }
        return MuscleFocus(primary, secondary, highlights, covered, steps.size, description)
    }
}
