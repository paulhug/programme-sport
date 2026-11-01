@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.programmesport.experience.health.BriefOpening
import com.programmesport.experience.health.HealthBriefScene

/**
 * Le brief Santé (WC-G46-HEALTH-01), en tête de l'accueil : un court texte daté, au rythme de la
 * journée, qui n'invente rien — lignes de faits sourcés, changements démontrables rattachés à leur
 * mesure, au plus une ouverture facultative. Un filet à gauche, pas une carte de plus.
 */
@Composable
internal fun HealthBrief2027(scene: HealthBriefScene, showBoundary: Boolean = true, open: (BriefOpening) -> Unit) {
    val accent = MaterialTheme.colorScheme.secondary
    // Le filet est dessiné, pas mesuré : à 200 %, la hauteur intrinsèque (FlowRow) coupait la dernière ligne (« sans autre… »).
    val rule = accent.copy(alpha = .7f)
    Box(Modifier.fillMaxWidth().testTag("health-brief")
        .semantics(mergeDescendants = false) { contentDescription = "${scene.titleFr}, ${scene.datedFr}. ${scene.lines.joinToString(" ") { it.textFr }}" }
        .drawBehind { drawRoundRect(rule, size = Size(3.dp.toPx(), size.height), cornerRadius = CornerRadius(2.dp.toPx())) }) {
        Column(Modifier.fillMaxWidth().padding(start = 17.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Texte agrandi : la date passe sous le titre au lieu de se réduire à une colonne de syllabes.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(scene.titleFr, style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic),
                    modifier = Modifier.align(androidx.compose.ui.Alignment.Bottom).testTag("health-brief-title"))
                Text(scene.datedFr, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(androidx.compose.ui.Alignment.Bottom).padding(bottom = 3.dp).testTag("health-brief-date"))
            }
            // IA-6 : une lecture rédigée par l'IA en ligne à partir des lignes, avec le consentement Santé en ligne (vérifié par l'hôte).
            val narrate = LocalNarrate.current
            val facts = remember(scene) { scene.lines.map { it.textFr } + scene.basisFr }
            val narrated by produceState<String?>(null, scene) {
                value = if (narrate == null || scene.lines.isEmpty()) null
                    else runCatching { narrate(com.programmesport.FactNarrator.Scene.HEALTH, facts, scene.titleFr) }.getOrNull()
            }
            narrated?.let { text ->
                Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("health-brief-narrated"))
                Text("Lecture rédigée par l'IA en ligne à partir des lignes ci-dessous ; rien n'y est diagnostiqué.", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            scene.lines.forEachIndexed { i, line ->
                Text(line.textFr, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("health-brief-line-$i"))
            }
            scene.suggestion?.let { s ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(s.textFr, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = accent)
                    TextButton({ open(s.opening) }, Modifier.offset(x = (-12).dp).testTag("health-brief-open")) { Text(s.actionFr) }
                }
            }
            Text(scene.basisFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("health-brief-basis"))
            // L'hôte qui dit déjà la limite (accueil Santé, en bas de page) ne la fait pas répéter ici.
            if (showBoundary) Text(scene.boundaryFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
