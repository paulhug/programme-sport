package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.programmesport.experience.pedagogy.ExerciseSheetScene

/**
 * Le texte d'une fiche d'exercice 2027 (contrat PEDAGOGY-2027) : même ordre pour tout le catalogue,
 * niveau et provenance dits, chaque erreur suivie de sa correction quand elle existe — jamais d'une
 * correction inventée. La dose reste celle de la séance.
 */
@Composable
internal fun ExerciseSheet2027(scene: ExerciseSheetScene) {
    Column(Modifier.fillMaxWidth().testTag("exercise-sheet"), verticalArrangement = Arrangement.spacedBy(28.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Overline(scene.tierFr, Modifier.testTag("exercise-sheet-tier"))
            scene.purposeFr?.let { Text(it, style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("exercise-sheet-purpose")) }
        }
        scene.coachedFr?.let { coached ->
            Tinted("À apprendre accompagné", "exercise-sheet-coached", MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = .55f)) {
                Text(coached, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Steps("01 · Préparer", "Avant de commencer", scene.setup, "exercise-sheet-setup")
        Steps("02 · Exécuter", "Le geste, pas à pas", scene.execution, "exercise-sheet-steps")
        if (scene.keyPoints.isNotEmpty()) Tinted("Mes repères", "exercise-sheet-keypoints") {
            scene.keyPoints.forEach { Bullet(it) }
        }
        Section("Respiration et rythme") {
            Text(scene.breathingFr, style = MaterialTheme.typography.bodyMedium)
            scene.tempoFr?.let { Labeled("Rythme, si la séance n’en fixe pas", it) }
            scene.countingFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            Text(scene.doseNoteFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (scene.errors.isNotEmpty()) Section("Erreurs fréquentes", Modifier.testTag("exercise-sheet-errors"), overline = "03 · Affiner") {
            scene.errors.forEach { e ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(e.errorFr, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    e.fixFr?.let { Text("→ $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary) }
                }
            }
        }
        scene.feelFr?.let { feel -> Section("Où ça travaille") { Text(feel, style = MaterialTheme.typography.bodyMedium) } }
        Tinted("Quand s’arrêter", "exercise-sheet-stop", MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = .55f)) {
            Text(scene.stopFr, style = MaterialTheme.typography.bodyMedium)
        }
        Section("Adapter") {
            Labeled("Plus facile", scene.easierFr)
            scene.harderFr?.let { Labeled("Plus difficile", it) }
        }
        Text(scene.provenanceFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("exercise-sheet-provenance"))
    }
}

@Composable
private fun Section(title: String, modifier: Modifier = Modifier, overline: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        overline?.let { Overline(it) }
        Text(title, style = if (overline != null) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
        content()
    }
}

@Composable
private fun Tinted(title: String, tag: String, color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f),
    content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(Spacing.panelCorner), color = color, modifier = Modifier.fillMaxWidth().testTag(tag)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
            content()
        }
    }
}

/**
 * Où mène « Lire le geste pas à pas » (CV-GUIDES-2) : les étapes écrites de la fiche. Fourni par la page qui monte la fiche ;
 * `null` ailleurs, et le bouton ne s'affiche pas.
 */
internal val LocalSheetSteps = staticCompositionLocalOf<BringIntoViewRequester?> { null }

@Composable
private fun Steps(overline: String, title: String, steps: List<String>, tag: String) {
    if (steps.isEmpty()) return
    val anchor = LocalSheetSteps.current?.takeIf { tag == "exercise-sheet-steps" }
    Column(Modifier.fillMaxWidth().then(anchor?.let { Modifier.bringIntoViewRequester(it) } ?: Modifier).testTag(tag),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Overline(overline)
        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        steps.forEachIndexed { i, text ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
                    Text("${i + 1}", Modifier.padding(horizontal = 11.dp, vertical = 5.dp), style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold)
                }
                Text(text, Modifier.weight(1f).padding(top = 3.dp), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun Bullet(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("•", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Labeled(label: String, text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
