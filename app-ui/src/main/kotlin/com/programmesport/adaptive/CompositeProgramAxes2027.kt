package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.programmesport.*

/** One ambition remains one source. Its axes are factual readings, never additional Goal objects. */
@Composable
internal fun CompositeProgramAxes2027(goal: Goal, state: Snapshot, pack: Pack,
    programs: List<GoalProgram> = state.goalPrograms, draft: Boolean = false,
    openTag: String = "composite-program-open-ambition", onOpenAmbition: (() -> Unit)? = null) {
    if (goal.programId != null && programs.none { it.id == goal.programId }) {
        CompositeProgramAxesContent(goal, null, "Le programme parent n’est plus disponible. La phrase reste conservée ; les anciennes valeurs héritées ne remplacent pas ce contexte manquant.",
            draft, openTag, onOpenAmbition)
        return
    }
    val clock = rememberCivilClock(state.settings)
    val reading = computed(goal, programs, state.entries, pack, clock.day, clock.zone.id, clock.refresh) {
        CompositeProgramAxesBinding.read(goal, programs, state, pack, System.currentTimeMillis(), clock.zone)
    }
    CompositeProgramAxesContent(goal, reading.value, reading.error, draft, openTag, onOpenAmbition)
}

@Composable
internal fun CompositeProgramAxesContent(goal: Goal, reading: CompositeProgramAxesRead?, error: String?,
    draft: Boolean = false, openTag: String = "composite-program-open-ambition", onOpenAmbition: (() -> Unit)? = null) {
    val current = reading?.takeIf { it.context.sourceGoal == goal }
    var all by rememberSaveable(goal.id) { mutableStateOf(false) }
    var phrase by rememberSaveable(goal.id) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().testTag("composite-program-axes"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(if (draft) "Les axes de cette ambition · aperçu du brouillon" else "Les axes de cette ambition",
            style = MaterialTheme.typography.titleMedium)
        Text(goal.name, maxLines = if (phrase) Int.MAX_VALUE else 3, overflow = TextOverflow.Ellipsis)
        TextButton({ phrase = !phrase }, Modifier.heightIn(min = 48.dp)) {
            Text(if (phrase) "Réduire la phrase" else "Lire la phrase complète")
        }
        if (current == null) {
            Text(error ?: "Lecture des cibles et des repères…")
        } else {
            Text("${current.axes.size} ${if (current.axes.size == 1) "axe" else "axes"} · une seule ambition conservée", Modifier.testTag("composite-program-axis-count"),
                style = MaterialTheme.typography.labelLarge)
            if (current.axes.isEmpty()) Text("Aucun axe détaillé n’a pu être lu. La phrase reste conservée ; ouvre sa fiche pour la relire.")
            // Only truncate when the existing expansion command is available. With one to three
            // axes there is no such command, so long targets and source facts must remain readable.
            val bounded = !all && current.axes.size > 3
            current.axes.take(if (all) current.axes.size else 3).forEachIndexed { index, axis ->
                Column(Modifier.fillMaxWidth().testTag("composite-program-axis-$index"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(axis.labelFr, style = MaterialTheme.typography.titleSmall)
                    Text(axis.declaredFr, style = MaterialTheme.typography.bodySmall)
                    Text(axis.targetFr, maxLines = if (bounded) 3 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis)
                    Text(axis.measuredFr, maxLines = if (bounded) 3 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall)
                }
                HorizontalDivider()
            }
            if (current.axes.size > 3) TextButton({ all = !all }, Modifier.heightIn(min = 48.dp).testTag("composite-program-all-axes")) {
                Text(if (all) "Réduire les axes" else "Voir les ${current.axes.size} axes")
            }
            Text("Les départs déclarés restent distincts des mesures du journal. Une cible ne confirme pas un niveau actuel.",
                style = MaterialTheme.typography.bodySmall)
        }
        onOpenAmbition?.let { open ->
            OutlinedButton(open, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(openTag)) {
                Text("Ouvrir la fiche Ambition")
            }
        }
    }
}
