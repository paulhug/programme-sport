package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Exact journal source of a chosen screen, including parent membership and live privacy settings. */
internal object AssistantScreenContextSource {
    private const val changed = "L’élément choisi ou son autorisation a changé. Reviens à sa source actuelle ; aucun autre objet ne le remplace."
    private fun scope(selection: AssistantContextSelection, rows: List<Entry>): Map<String, Entry>? {
        val kind = when (selection.kind) {
            "program" -> "goal_program"
            "goal", "activity", "session", "route", "test" -> selection.kind
            else -> return null
        }
        val source = rows.singleOrNull { it.kind == kind && it.entity == selection.id && !it.deleted } ?: return emptyMap()
        val selected = mutableListOf(source)
        selected += rows.filter { it.kind == "settings" && it.entity == "preferences" }
        if (selection.kind == "program") {
            val parent = Codec.json.decodeFromString<GoalProgram>(source.payload)
            selected += rows.filter { it.kind == "goal" && !it.deleted }.filter {
                it.entity in parent.goalOrder || Codec.json.decodeFromString<Goal>(it.payload).programId == selection.id
            }
        }
        if (selection.kind == "goal") {
            val goal = Codec.json.decodeFromString<Goal>(source.payload)
            goal.programId?.let { parent -> selected += rows.filter { it.kind == "goal_program" && it.entity == parent } }
        }
        return selected.associateBy { "${it.kind}:${it.entity}" }
    }
    fun unchanged(selection: AssistantContextSelection, before: List<Entry>, after: List<Entry>): Boolean = try {
        val expected = scope(selection, before)
        expected == null || expected.isNotEmpty() && expected == scope(selection, after)
    } catch (_: Exception) { false }

    suspend fun refusal(repo: Repository, state: Snapshot, selection: AssistantContextSelection?, lease: AssistantCommitLease): String? {
        if (selection == null || selection.kind !in setOf("program", "goal", "activity", "session", "route", "test")) return null
        if (!repo.assistantCommitCurrent(lease)) throw CancellationException("ASSISTANT_COMMIT_INVALIDATED")
        val rows = withContext(Dispatchers.IO) { repo.current() }
        if (!repo.assistantCommitCurrent(lease)) throw CancellationException("ASSISTANT_COMMIT_INVALIDATED")
        return if (unchanged(selection, (state.entries + state.routeHeads).distinct(), rows)) null else changed
    }
    fun outcome(text: String, reason: String): AssistantTurnRunner.Outcome {
        val plan = AssistantIntentResolution(null, reason).plan(text)
        return AssistantTurnRunner.Outcome(reason, plan, AssistantEngineReport(engine = AssistantEngine.DETERMINISTIC,
            reason = AssistantFallbackReason.COMPUTED_ANSWER, detail = "Contexte exact indisponible à la publication ; aucun remplacement d’objet.",
            intent = plan.topic.label))
    }
}
