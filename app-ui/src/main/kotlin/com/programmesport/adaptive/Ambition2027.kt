package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.Goal
import com.programmesport.GoalStatus
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The host supplies only canonical ambitions. Opening one uses the existing goal detail. */
@Composable
internal fun Ambition2027(
    goals: List<Goal>,
    onNewAmbition: () -> Unit,
    onOpenGoal: (Goal) -> Unit,
    modifier: Modifier = Modifier,
    draftPhrase: String? = null,
    onResumeDraft: () -> Unit = onNewAmbition,
    zoneId: String = "UTC",
    onAsk: (() -> Unit)? = null,
) {
    val palette = universe(Universe.TRAINING)
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
        .testTag("ambition-list"), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Surface(shape = RoundedCornerShape(32.dp), color = androidx.compose.ui.graphics.Color.Transparent) {
            HeroBackground(palette) {
                Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Entraîner", style = SportType.overline, color = palette.onHeroMuted)
                    FitText("Tes ambitions", MaterialTheme.typography.headlineLarge, color = palette.onHero)
                    Text("Choisis une ambition pour retrouver ton programme et ta prochaine séance.", color = palette.onHero,
                        style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        Button(onNewAmbition, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ambition-new")) { Text("Créer") }
        Text("Rien ne change sans ta validation.", Modifier.testTag("ambition-list-guarantee"))
        if (draftPhrase != null) {
            OutlinedButton(onResumeDraft, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ambition-resume-draft")) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Reprendre ma création")
                    if (draftPhrase.isNotBlank()) Text(draftPhrase, style = MaterialTheme.typography.bodyMedium, maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
            }
        }
        if (goals.isEmpty()) {
            Text("Quelle sera ta première ambition ?", style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.testTag("ambition-list-empty"))
        } else {
            val groups = listOf(
                "Tes programmes en cours" to goals.filter { it.status in setOf(GoalStatus.ACTIVE, GoalStatus.MAINTAIN) },
                "En pause" to goals.filter { it.status == GoalStatus.PAUSED },
                "Ton historique" to goals.filter { it.status in setOf(GoalStatus.COMPLETE, GoalStatus.ABANDONED, GoalStatus.ARCHIVED) },
            )
            groups.filter { it.second.isNotEmpty() }.forEach { (title, group) ->
            Text(title, style = MaterialTheme.typography.titleMedium)
            group.forEach { goal ->
                val status = when (goal.status) {
                    GoalStatus.ACTIVE -> "En cours"; GoalStatus.MAINTAIN -> "En entretien"; GoalStatus.PAUSED -> "En pause"
                    GoalStatus.COMPLETE -> "Terminée"; GoalStatus.ABANDONED -> "Abandonnée"; GoalStatus.ARCHIVED -> "Archivée"
                }
                val date = goal.deadline?.let {
                    DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH).format(Instant.ofEpochMilli(it).atZone(ZoneId.of(zoneId)))
                }
                ListRow("◇", goal.name, "$status · ${date?.let { "Échéance : $it" } ?: "Sans échéance enregistrée"}",
                    Modifier.heightIn(min = 48.dp).testTag("ambition-goal-${goal.id}"), onClick = { onOpenGoal(goal) })
                HorizontalDivider()
            }
            }
        }
        onAsk?.let { ask -> TextButton(ask, Modifier.heightIn(min = 48.dp)) { Text("Demander à l'IA") } }
    }
}
