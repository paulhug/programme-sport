package com.programmesport.adaptive

import com.programmesport.AssistantContextSelection
import com.programmesport.AssistantNavigation
import com.programmesport.experience.copilot.CopilotReadings
import com.programmesport.experience.copilot.SelfNode

/** Exact ephemeral proof supplied by ProgramProgress. It is never reconstructed from a date or a label. */
internal sealed interface ProgressSource {
    val id: String
    data class RecordedActivity(override val id: String) : ProgressSource
    data class RecordedSet(override val id: String, val activityId: String) : ProgressSource
    data class RecordedTest(override val id: String) : ProgressSource
    data class RecordedObservation(override val id: String) : ProgressSource
}

internal data class ResolvedProgressSource(val navigation: AssistantNavigation, val question: AssistantScreenQuestion?,
    val labelFr: String, val questionLabelFr: String = "Demander sur ce repère")

internal object ProgressSources {
    /** Resolve once more against the live snapshot at the gesture; deleted/ambiguous parents have no destination. */
    fun resolve(source: ProgressSource, snapshot: Snapshot): ResolvedProgressSource? {
        if (source.id.isBlank() || source.id.length > 200) return null
        val prompt = "Explique ce repère, sa source et ce qu'il permet de conclure."
        fun question(selection: AssistantContextSelection?) = selection?.let { AssistantScreenQuestion(prompt, it) }
        return when (source) {
            is ProgressSource.RecordedActivity -> snapshot.activities.singleOrNull { it.id == source.id }?.let {
                ResolvedProgressSource(AssistantNavigation("activity", it.id),
                    question(AssistantContextSelection("activity", it.id)), "Ouvrir l'activité source", "Demander sur l'activité source")
            }
            is ProgressSource.RecordedSet -> {
                val activity = snapshot.activities.singleOrNull { it.id == source.activityId } ?: return null
                val set = activity.sets.singleOrNull { it.id == source.id } ?: return null
                // Exact set membership AND unchanged canonical values; no temporal matching with a session.
                val session = snapshot.sessions.singleOrNull { s -> s.finished != null && s.actual.singleOrNull { it.id == set.id } == set }
                val setSelection = session?.takeIf { '/' !in it.id && '/' !in set.id && it.id.length + set.id.length + 1 <= 200 }
                    ?.let { CopilotReadings.selection(SelfNode.SetRecord(it.id, set.id), reading = "set-load") }
                if (session != null && setSelection != null)
                    ResolvedProgressSource(AssistantNavigation("session", session.id), question(setSelection), "Ouvrir la séance source")
                else ResolvedProgressSource(AssistantNavigation("activity", activity.id),
                    AssistantScreenQuestion("Explique l'activité source de ce repère et les limites de sa comparaison.",
                        AssistantContextSelection("activity", activity.id)), "Ouvrir l'activité source", "Demander sur l'activité source")
            }
            is ProgressSource.RecordedTest -> snapshot.tests.singleOrNull { it.id == source.id }?.let {
                ResolvedProgressSource(AssistantNavigation("test", it.id),
                    question(CopilotReadings.selection(SelfNode.Test(it.id))), "Ouvrir le test source")
            }
            is ProgressSource.RecordedObservation -> snapshot.observations.singleOrNull { it.id == source.id }?.let {
                // A manual observation has no archive source selector. Never manufacture a health_metric context.
                ResolvedProgressSource(AssistantNavigation("observation", it.id), null, "Ouvrir la mesure source")
            }
        }
    }
}
