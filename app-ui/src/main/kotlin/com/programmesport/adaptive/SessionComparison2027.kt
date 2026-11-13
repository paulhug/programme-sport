package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
internal fun SessionComparison2027(
    sessionId: String,
    blocks: List<SessionComparisonBlock>,
    busy: Boolean,
    openSource: (String) -> Unit,
    ask: ((SessionComparisonRow) -> Unit)? = null,
) {
    if (blocks.isEmpty()) return
    val gestureCurrent = trainingGestureCurrent()
    val source = LocalTrainingSource.current
    val sourceCurrent = LocalTrainingSourceCurrent.current
    val latestBlocks by rememberUpdatedState(blocks)
    fun current() = gestureCurrent() && latestBlocks == blocks && (source == null || sourceCurrent(source))
    Column(Modifier.fillMaxWidth().testTag("session-comparison"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader("Prévu et réalisé")
        blocks.forEach { block ->
            var expanded by rememberSaveable(sessionId, block.role.name) {
                mutableStateOf(block.role !in setOf(ComparisonRole.WARMUP, ComparisonRole.COOLDOWN))
            }
            Surface(shape = RoundedCornerShape(Spacing.panelCorner), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f),
                modifier = Modifier.fillMaxWidth().testTag("session-comparison-block-${block.role.name}")) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(block.role.titleFr, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    Text("${block.validatedSets} séries validées · ${block.retainedSets} prévues dans la séance retenue",
                        style = MaterialTheme.typography.titleSmall)
                    if (block.initialSets != block.retainedSets)
                        Text("Au départ : ${block.initialSets} séries. Les adaptations et les séries déjà faites restent distinguées.",
                            style = MaterialTheme.typography.bodySmall)
                    TextButton({ expanded = !expanded }, modifier = Modifier.testTag("session-comparison-toggle-${block.role.name}")) {
                        Text(if (expanded) "Replier ce bloc" else "Comparer ce bloc")
                    }
                    if (expanded) block.rows.forEach { row ->
                        ComparisonExercise(sessionId, row, busy, { if (current()) openSource(row.stepId) }, ask?.let { action -> { if (current()) action(row) } })
                    }
                }
            }
        }
    }
}

@Composable
private fun ComparisonExercise(sessionId: String, row: SessionComparisonRow, busy: Boolean, source: () -> Unit, ask: (() -> Unit)?) {
    var details by rememberSaveable(sessionId, row.stepId) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().testTag("session-comparison-row-${row.stepId}"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalDivider()
        Text(row.nameFr, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        Text(row.statusFr, style = MaterialTheme.typography.labelLarge)
        val planned: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(row.plannedLabelFr, style = SportType.overline, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(row.plannedFr, style = MaterialTheme.typography.bodyMedium)
            }
        }
        val actual: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Réalisé validé", style = SportType.overline, color = MaterialTheme.colorScheme.onSurfaceVariant)
                row.actualFactsFr.take(if (details) row.actualFactsFr.size else 1).forEach {
                    Text(it, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (largeText()) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            planned(Modifier.fillMaxWidth()); actual(Modifier.fillMaxWidth())
        } else Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            planned(Modifier.weight(1f)); actual(Modifier.weight(1f))
        }
        row.signalsFr.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
        if (row.actualFactsFr.size > 1) TextButton({ details = !details }, modifier = Modifier.testTag("session-comparison-details-${row.stepId}")) {
            Text(if (details) "Replier les doses et ressentis" else "Comparer les doses et ressentis")
        }
        TextButton(source, modifier = Modifier.testTag("session-comparison-source-${row.stepId}")) { Text("Voir les séries sources") }
        ask?.let { action ->
            OutlinedButton(action, enabled = !busy, modifier = Modifier.fillMaxWidth().testTag("session-comparison-ask-${row.stepId}")) {
                Text(if (row.role in setOf(ComparisonRole.WARMUP, ComparisonRole.COOLDOWN)) "Comprendre ce bloc avec l’IA" else "Préparer la suite avec l’IA")
            }
        }
    }
}
