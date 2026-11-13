package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.number
import com.programmesport.pace
import com.programmesport.programme.ProgramSheet

/** Phrase readings only: a declared departure is never presented as a measured journal fact. */
@Composable
internal fun CreationProgramAxes2027(sheet: ProgramSheet.Sheet) {
    if (sheet.goals.isEmpty()) return
    Column(Modifier.fillMaxWidth().testTag("creation-program-axes"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("${sheet.goals.size} ${if (sheet.goals.size == 1) "axe" else "axes"} · un seul programme proposé",
            Modifier.testTag("creation-program-axis-count"), style = MaterialTheme.typography.titleMedium)
        sheet.goals.forEachIndexed { index, goal ->
            Column(Modifier.fillMaxWidth().testTag("creation-program-axis-$index"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(goal.labelFr, style = MaterialTheme.typography.titleSmall)
                Text("Départ déclaré : " + (goal.start?.let { creationAxisValue(goal, it) } ?: "non renseigné"),
                    Modifier.testTag("creation-program-departure-$index"))
                goal.peak?.let { Text("Pointe déclarée : ${creationAxisValue(goal, it)}") }
                val target = goal.targets.takeIf { it.isNotEmpty() }?.joinToString(" puis ") { creationAxisValue(goal, it) }
                    ?: "améliorer cette capacité, sans valeur chiffrée"
                Text("Cible : $target" + (goal.windowSeconds?.let { " en $it s" } ?: ""),
                    Modifier.testTag("creation-program-target-$index"))
                goal.realismFr?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            HorizontalDivider()
        }
        Text("Les départs viennent de ta phrase. Les mesures du journal sont relues pour préparer les séances ; une cible ne confirme pas ton niveau actuel.",
            style = MaterialTheme.typography.bodySmall)
    }
}

private fun creationAxisValue(goal: ProgramSheet.Goal, value: Double): String = when (goal.kind) {
    ProgramSheet.Kind.PACE -> pace(Math.round(value).toInt())
    ProgramSheet.Kind.TIME -> "${number(value)} s"
    ProgramSheet.Kind.DISTANCE -> if (value >= 1000) "${number(value / 1000)} km" else "${number(value)} m"
    ProgramSheet.Kind.REPS -> "${number(value)} répétitions"
    else -> "${number(value)} ${goal.unit}".trim()
}
