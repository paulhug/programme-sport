@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.programmesport.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.mergeDescendants
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.experience.actions.ActionChange
import com.programmesport.experience.actions.ActionFacts
import com.programmesport.experience.actions.ActionPresentation
import com.programmesport.experience.copilot.AskAction
import com.programmesport.experience.copilot.SelfNode
import com.programmesport.experience.self.SelfKnowledgeLine
import com.programmesport.experience.self.SelfKnowledgePresentation
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun SelfKnowledge2027(
    presentation: SelfKnowledgePresentation,
    act: (AskAction) -> Unit,
    synthetic: Boolean = false,
) {
    val palette = universe(Universe.TODAY)
    var challengedId by remember { mutableStateOf<String?>(null) }
    val challenged = presentation.beliefs.firstOrNull { it.id == challengedId }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("self-knowledge"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (synthetic) {
            Text(
                "FIXTURE SYNTHÉTIQUE DE TEST — aucune donnée réelle",
                style = SportType.overline,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("self-knowledge-synthetic"),
            )
        }
        Surface(shape = RoundedCornerShape(32.dp), color = androidx.compose.ui.graphics.Color.Transparent, modifier = Modifier.fillMaxWidth()) {
            HeroBackground(palette) {
                Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("CE QUE JE SAIS", style = SportType.overline, color = palette.onHeroMuted)
                    Text(
                        "Ce que je sais de toi",
                        style = MaterialTheme.typography.displaySmall.readable(),
                        color = palette.onHero,
                        modifier = Modifier.fillMaxWidth().semantics { heading() }.testTag("self-knowledge-title"),
                    )
                    Text(
                        "Chaque croyance doit dire de quel type elle est, sur quoi elle repose et quand elle a été revue.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.onHero,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        if (presentation.beliefs.isEmpty()) {
            EmptyCard(
                presentation.emptyReasonFr
                    ?: "Rien n'est encore appris : aucune croyance accompagnée de preuves n'est disponible.",
                "self-knowledge-empty",
            )
        } else {
            presentation.beliefs.forEach { belief ->
                BeliefCard(belief, act, onChallenge = { challengedId = belief.id })
                if (challenged?.id == belief.id) {
                    val action = remember(belief) {
                        ActionPresentation.prepared(
                            ActionFacts(
                                capability = "correct_self_belief",
                                objectFr = belief.statementFr,
                                changes = listOf(ActionChange("Croyance", belief.statementFr, "correction à définir avec toi")),
                                keptFr = "Aucune autre donnée ne change.",
                            ),
                        ).copy(
                            verbFr = "Préparer une correction",
                            provenanceFr = "La capacité de correction n'est pas encore intégrée. Rien n'est écrit.",
                        )
                    }
                    ActionCard2027(
                        view = action,
                        onConfirm = {},
                        onDismiss = { challengedId = null },
                        onUndo = {},
                        confirmLabel = "Correction à venir avec l'intégration",
                        confirmEnabled = false,
                        dismissLabel = "Annuler",
                        modifier = Modifier.testTag("self-correction"),
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.testTag("self-actions")) {
            Text(
                "CE QUE L'IA A FAIT",
                style = SportType.overline,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading() },
            )
            if (presentation.proposals.isEmpty()) {
                EmptyCard(
                    "Le journal des propositions n'est pas encore raccordé à cette page. Aucune action n'est supposée.",
                    "self-actions-empty",
                )
            } else {
                presentation.proposals.forEach { proposal ->
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth().testTag("self-proposal-${proposal.id}"),
                    ) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(proposal.status.labelFr, style = SportType.overline, color = palette.accent)
                            Text(proposal.statementFr, style = MaterialTheme.typography.titleMedium.readable())
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun BeliefCard(
    belief: SelfKnowledgeLine,
    act: (AskAction) -> Unit,
    onChallenge: () -> Unit,
) {
    val reviewed = remember(belief.reviewedOn) {
        DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH).format(belief.reviewedOn)
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.testTag("self-belief-${belief.id}")) {
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    belief.statementFr,
                    style = MaterialTheme.typography.headlineSmall.readable(),
                    modifier = Modifier.fillMaxWidth().semantics { heading() }.testTag("self-belief-statement-${belief.id}"),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Nature : ${belief.nature.labelFr}", style = MaterialTheme.typography.labelLarge)
                    Text("Confiance : ${belief.confidence.labelFr}", style = MaterialTheme.typography.labelLarge)
                }
                Text("Revue le $reviewed", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("self-belief-reviewed-${belief.id}"))
                Text("PREUVES", style = SportType.overline, color = MaterialTheme.colorScheme.onSurfaceVariant)
                belief.evidence.forEachIndexed { index, proof ->
                    ProofLink(proof.labelFr, proof.node, act, "self-proof-${belief.id}-$index")
                }
                OutlinedButton(onClick = onChallenge, modifier = Modifier.testTag("self-belief-challenge-${belief.id}")) {
                    Text("Ce n'est pas vrai")
                }
            }
        }
    }
}

@Composable
private fun ProofLink(labelFr: String, node: SelfNode, act: (AskAction) -> Unit, tag: String) {
    Surface(
        onClick = { act(AskAction.Open(node)) },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
            .askable(node, labelFr)
            .semantics(mergeDescendants = true) { contentDescription = "Ouvrir la preuve : $labelFr" }
            .testTag(tag),
    ) {
        Text(labelFr, Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), style = MaterialTheme.typography.bodyLarge.readable())
    }
}
