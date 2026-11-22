package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.Goal
import com.programmesport.Coach
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.experience.copilot.SelfNode
import com.programmesport.outing.OutdoorKind

/** Semantic compatibility only. This is never a programme membership or an activity/session attribution. */
internal object OutdoorProgrammeAmbitions {
    fun compatible(goals: List<Goal>, kind: OutdoorKind): List<Goal> {
        if (kind != OutdoorKind.RUN) return emptyList()
        return goals.filter { goal ->
            AmbitionAdoption.isAmbition(goal) && Coach.active(goal) &&
                "run" in AmbitionUnderstanding.understand(goal.name).disciplines
        }
    }
}

@Composable
internal fun OutdoorProgrammeAmbitions2027(goals: List<Goal>, recording: OutdoorRecordedView,
    outcome: OutdoorProgramPaceView?) {
    val kind = recording.metadata?.kind ?: OutdoorKind.RUN
    val compatible = remember(goals, kind) { OutdoorProgrammeAmbitions.compatible(goals, kind) }
    if (compatible.isEmpty()) return
    val ask = LocalAsk.current
    val review = LocalWeekReview.current
    Column(Modifier.fillMaxWidth().testTag("outdoor-program-ambitions"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("À comparer avec tes ambitions de course", style = MaterialTheme.typography.titleMedium)
        compatible.take(3).forEach { goal ->
            if (ask == null) Text(goal.name)
            else OutlinedButton({ ask(SelfNode.Goal(goal.id)) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(goal.name)
            }
        }
        Text("Ces ambitions contiennent de la course. Ce rapprochement ne démontre pas qu'une séance précise de leur programme a été réalisée.",
            style = MaterialTheme.typography.bodySmall)
        if (outcome != null && review != null) OutlinedButton(review, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Ouvrir le bilan de la semaine")
        }
    }
}
