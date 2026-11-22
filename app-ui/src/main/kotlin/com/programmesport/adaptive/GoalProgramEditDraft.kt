package com.programmesport.adaptive

import androidx.compose.runtime.*
import com.programmesport.*

internal enum class ProgramEditKind { DEFAULTS, BATCH, ATTACH, DETACH }
internal data class ProgramEditReview(val program: GoalProgram, val goals: List<Goal>, val summary: String)

/** Complete source ownership, including children which a mutation does NOT rewrite.
 * A new canonical child therefore invalidates an old 'apply to all' review.
 */
internal class GoalProgramEditDraft(
    val source: GoalProgram,
    children: List<Goal>,
    val kind: ProgramEditKind = ProgramEditKind.DEFAULTS,
    val selected: Set<String> = emptySet(),
    val external: Goal? = null,
) {
    class Submission(val review: ProgramEditReview)
    val children = children.filter { it.programId == source.id }.toList()
    val expectedGoals = this.children + listOfNotNull(external)
    val fields = VolatileUiStateMemory()
    var revision by mutableLongStateOf(0L)
        private set
    private var currentReview by mutableStateOf<ProgramEditReview?>(null)
    var review: ProgramEditReview?
        get() = currentReview
        set(value) {
            if (pending != null || accepted != null) return
            currentReview = value
            revision++
        }
    var conflict by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var pending by mutableStateOf<Submission?>(null)
        private set
    var accepted by mutableStateOf<Submission?>(null)
        private set
    private var acknowledged: Submission? = null
    private var epoch: Long? = null
    fun ownsEpoch(current: Long): Boolean {
        if (epoch == null) epoch = current
        return epoch == current
    }
    fun begin(expected: ProgramEditReview): Submission? {
        if (pending != null || accepted != null || review !== expected) return null
        return Submission(expected).also { pending = it; revision++; error = null }
    }
    fun fail(ticket: Submission, reason: String) {
        if (pending === ticket) { pending = null; revision++; error = reason }
    }
    fun complete(ticket: Submission) {
        if (pending === ticket) { pending = null; accepted = ticket; revision++; error = null }
    }
    fun acknowledge(ticket: Submission): Boolean {
        if (accepted !== ticket || acknowledged === ticket) return false
        acknowledged = ticket
        return true
    }
    init {
        require(this.children.map { it.id }.distinct().size == this.children.size)
        require(external == null || external.programId == null && this.children.none { it.id == external.id })
    }
    fun matches(snapshot: Snapshot): Boolean =
        snapshot.goalPrograms.singleOrNull { it.id == source.id } == source &&
            snapshot.goals.filter { it.programId == source.id }.associateBy { it.id } == children.associateBy { it.id } &&
            (external == null || snapshot.goals.singleOrNull { it.id == external.id } == external)

    fun defaults(value: GoalProgram, priority: Boolean, deadline: Boolean, now: Long) {
        require(value.id == source.id && value.created == source.created)
        val affected = GoalPrograms.changeDefaults(source, children, now, value.defaultPriority,
            value.defaultDeadline, priority, deadline).second.filter { next -> children.single { it.id == next.id } != next }
        review = ProgramEditReview(value, affected,
            if (priority || deadline) "Les choix d’héritage cochés s’appliquent à tous les ${children.size} objectifs de cette version."
            else "Les paramètres du programme changent. Les valeurs propres et les exceptions des objectifs restent conservées.")
    }
    fun batch(values: List<Goal>, now: Long) {
        require(selected.isNotEmpty() && children.map { it.id }.containsAll(selected)) {
            "La sélection ne correspond plus aux objectifs rattachés. Reviens au programme pour la refaire."
        }
        require(values.map { it.id }.toSet() == children.map { it.id }.toSet())
        require(values.filter { it.id !in selected }.all { next -> children.single { it.id == next.id } == next })
        review = ProgramEditReview(source.copy(modified = now), values.filter { next -> children.single { it.id == next.id } != next },
            "Seuls les ${selected.size} objectifs sélectionnés changent. Les autres objectifs et leurs exceptions restent conservés.")
    }
    fun attachment(now: Long) {
        val goal = requireNotNull(external)
        review = ProgramEditReview(source.copy(goalOrder = (source.goalOrder + goal.id).distinct(), modified = now),
            listOf(GoalPrograms.attach(source, goal, now)),
            "« ${goal.name} » sera rattaché avec l’héritage des valeurs communes. Ses performances, sa cible et ses références restent inchangées.")
    }
    fun detachment(now: Long) {
        val goal = children.single { it.id in selected }
        review = ProgramEditReview(source.copy(goalOrder = source.goalOrder - goal.id, modified = now),
            listOf(goal.copy(programId = null, inheritProgramPriority = false, inheritProgramDeadline = false, modified = now)),
            "« ${goal.name} » reste enregistré. Il retrouve ses propres priorité et échéance ; les valeurs héritées du programme cessent de s’appliquer. Aucune performance ni séance n’est supprimée.")
    }
    /** Reload is explicit; an invalid attachment or incomplete selection never becomes a partial action. */
    fun reloaded(snapshot: Snapshot): GoalProgramEditDraft? {
        val program = snapshot.goalPrograms.singleOrNull { it.id == source.id } ?: return null
        val freshChildren = snapshot.goals.filter { it.programId == program.id }
        val freshExternal = external?.let { old -> snapshot.goals.singleOrNull { it.id == old.id && it.programId == null } ?: return null }
        if (kind in setOf(ProgramEditKind.BATCH, ProgramEditKind.DETACH) && !freshChildren.map { it.id }.containsAll(selected)) return null
        return GoalProgramEditDraft(program, freshChildren, kind, selected, freshExternal).also {
            when (kind) {
                ProgramEditKind.ATTACH -> it.attachment(System.currentTimeMillis())
                ProgramEditKind.DETACH -> it.detachment(System.currentTimeMillis())
                else -> Unit
            }
        }
    }
}
