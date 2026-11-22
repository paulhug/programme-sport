@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.programmesport.adaptive

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.programmesport.experience.training.OnDemandLines2027
import com.programmesport.experience.training.RefusalAction2027
import com.programmesport.experience.training.RefusalScene2027
import com.programmesport.experience.training.SessionSwitch
import com.programmesport.experience.training.SwitchConfirmScene
import com.programmesport.experience.training.SwitchOnSiteScene
import com.programmesport.experience.training.SwitchProposal
import com.programmesport.experience.training.SwitchScene
import com.programmesport.experience.training.SwitchStep
import com.programmesport.experience.training.SwitchTile

/**
 * « Changer ma séance » (redressement après la bêta 0.46) : une question par écran, de grandes tuiles, un toucher
 * avance ; le fil (« Musculation · Full Body · 45 min ») dit ce qui est déjà choisi ; la séance prévue reste à un
 * toucher (« Garder … ») à chaque étape. Présentation pure de `SessionSwitch` : l'hôte garde les réponses, demande la
 * proposition au moteur et lance la séance.
 *
 * Étendu (CV-SEANCE-3, 4, 7, 8) : pratique, confirmation ponctuelle (case jamais cochée d'office pour la natation),
 * matériel (« Choisir sur place »), « Autre durée », refus prévisible avec ses actions, proposition unique avec
 * « À savoir », « Voir la séance complète » et « Commencer ». Les nouveaux gestes ont des valeurs par défaut : un hôte
 * qui ne les raccorde pas encore garde l'ancien parcours.
 */
@Composable
internal fun SessionSwitch2027(
    scene: SwitchScene,
    onTile: (String) -> Unit,
    onBack: () -> Unit,
    onStart: () -> Unit,
    onDetail: () -> Unit,
    onKeep: () -> Unit,
    modifier: Modifier = Modifier,
    onConfirm: (Boolean) -> Unit = {},
    onContinue: () -> Unit = {},
    onToggleOnSite: (String) -> Unit = {},
    onOtherMinutes: (Int) -> Unit = {},
    onRefusalAction: (RefusalAction2027) -> Unit = {},
    onElsewhere: () -> Unit = {},
) {
    val motion = rememberForegroundMotion()
    Column(modifier.fillMaxWidth().testTag("switch"), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconButton(onBack, Modifier.size(48.dp).testTag("switch-back")) {
                Icon(if (scene.step == SwitchStep.SPORT) SportIcons.Close else SportIcons.Back, scene.backFr)
            }
            SwitchProgress(scene.questionIndex, scene.questionCount, Modifier.weight(1f))
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(scene.crumbFr ?: scene.titleFr, Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("switch-crumb"),
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(scene.questionFr, Modifier.semantics { heading() }.testTag("switch-question"), style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold)
            if (scene.step == SwitchStep.SPORT) Text(scene.promiseFr, Modifier.testTag("switch-promise"),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // Avancer entre par la droite, revenir par la gauche ; mouvement réduit : rien ne glisse.
        AnimatedContent(scene, transitionSpec = { depthTransition(motion, if (targetState.step.ordinal >= initialState.step.ordinal) 1 else -1) },
            contentKey = { it.step to (it.proposal?.javaClass) }, label = "switch-step") { s ->
            when (s.step) {
                SwitchStep.SPORT -> TileGrid(s.tiles, if (largeText()) 1 else 2, onTile)
                SwitchStep.PRACTICE, SwitchStep.TYPE -> TileGrid(s.tiles, 1, onTile)
                SwitchStep.CONFIRM -> s.confirm?.let { ConfirmPane(it, onConfirm, onContinue, onElsewhere) }
                SwitchStep.DURATION -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    DurationTiles(s.tiles, onTile)
                    s.otherMinutes?.let { OtherDuration(it, onOtherMinutes) }
                }
                SwitchStep.EQUIPMENT -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TileGrid(s.tiles, 1, onTile)
                    s.onSite?.let { OnSitePane(it, onToggleOnSite, onContinue) }
                }
                SwitchStep.REFUSED -> s.refusal?.let { RefusalPane(it, onRefusalAction) }
                SwitchStep.PROPOSAL -> ProposalPane(s.proposal, onStart, onDetail, onBack, onRefusalAction, s.canStart)
            }
        }
        scene.keepFr?.let {
            TextButton(onKeep, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("switch-keep")) { Text(it, style = MaterialTheme.typography.bodyLarge) }
        }
    }
}

/** Trois segments ; TalkBack lit « Question 2 sur 3 ». */
@Composable
private fun SwitchProgress(index: Int, count: Int, modifier: Modifier) {
    Row(modifier.semantics(mergeDescendants = true) { contentDescription = "Question $index sur $count" }.testTag("switch-progress"),
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) { i ->
            Box(Modifier.weight(1f).height(4.dp).background(
                if (i < index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(2.dp)))
        }
    }
}

@Composable
private fun TileGrid(tiles: List<SwitchTile>, columns: Int, onTile: (String) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { t -> ChoiceTile(t, Modifier.weight(1f).fillMaxHeight(), onTile) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Une tuile : le titre, puis le détail ou la raison d'indisponibilité (jamais une tuile grisée muette). */
@Composable
private fun ChoiceTile(t: SwitchTile, modifier: Modifier, onTile: (String) -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f),
        modifier = modifier.heightIn(min = 72.dp)
            .selectable(t.selected, enabled = t.enabled, role = Role.Button) { onTile(t.id) }
            .semantics { if (!t.enabled) stateDescription = "indisponible" }
            .testTag("switch-tile-${t.id}")) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp).alpha(if (t.enabled) 1f else .62f),
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)) {
            Text(t.titleFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            t.detailFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
private fun DurationTiles(tiles: List<SwitchTile>, onTile: (String) -> Unit) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
        maxItemsInEachRow = if (largeText()) 2 else 4) {
        tiles.forEach { t -> DurationTile(t, Modifier.weight(1f), onTile) }
    }
}

/** Le nombre en grand, l'unité dessous (« 45 / min ») : jamais « 45 » et « min » coupés au hasard ; « 1 h 15 » d'un bloc. */
@Composable
private fun DurationTile(t: SwitchTile, modifier: Modifier, onTile: (String) -> Unit) {
    val minutes = t.titleFr.endsWith(" min")
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f),
        modifier = modifier.heightIn(min = 72.dp).selectable(t.selected, enabled = t.enabled, role = Role.Button) { onTile(t.id) }
            .semantics(mergeDescendants = true) { contentDescription = t.titleFr }.testTag("switch-tile-${t.id}")) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Text(if (minutes) t.titleFr.removeSuffix(" min") else t.titleFr, style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            if (minutes) Text("min", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ProposalPane(p: SwitchProposal?, onStart: () -> Unit, onDetail: () -> Unit, onBack: () -> Unit, onRefusalAction: (RefusalAction2027) -> Unit, canStart: Boolean) {
    when (p) {
        is SwitchProposal.Ready -> Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f),
            modifier = Modifier.fillMaxWidth().testTag("switch-proposal")) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(p.titleFr, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("switch-proposal-title"))
                // Une seule durée, écrite comme l'aperçu, la séance et le bilan (PlanDurations, CV-SEANCE-8).
                Text(listOfNotNull(com.programmesport.experience.training.PlanDurations.approxFr(p.minutes), p.intensityFr?.let { "intensité $it" })
                    .joinToString(" · "), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (p.blocksFr.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "Déroulé : " + p.blocksFr.joinToString(", puis ") }) {
                    p.blocksFr.forEachIndexed { i, b ->
                        Text(b, Modifier.background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        if (i < p.blocksFr.lastIndex) Icon(SportIcons.ChevronForward, null, Modifier.align(Alignment.CenterVertically), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (p.highlightsFr.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    p.highlightsFr.forEach { Text("· $it", style = MaterialTheme.typography.bodyMedium) }
                }
                p.gapFr?.takeIf { g -> p.know?.linesFr?.contains(g) != true }?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("switch-gap")) }
                p.know?.takeIf { it.linesFr.isNotEmpty() || it.engineFr.isNotEmpty() }?.let { KnowBlock(it) }
                p.whyFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                OutlinedButton(onDetail, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("switch-detail")) { Text(SessionSwitch.SEE_FULL_FR) }
                p.startRefusedFr?.let { Text(it, Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.testTag("switch-start-error"),
                    style = MaterialTheme.typography.bodyMedium) }
                Button(onStart, Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("switch-start"), enabled = canStart) { Text(SessionSwitch.START_FR) }
            }
        }
        is SwitchProposal.Refused -> RefusalPane(p.scene, onRefusalAction)
        is SwitchProposal.None -> Column(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.testTag("switch-none"),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(p.reasonFr, style = MaterialTheme.typography.bodyLarge)
            OutlinedButton(onBack, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("switch-none-back")) { Text("Modifier mes choix") }
        }
        SwitchProposal.Preparing, null -> Reading2027("Le moteur compose une séance avec tes choix…", tag = "switch-preparing")
    }
}

/** « À savoir » : trois lignes au plus, puis, en petit, les mots du moteur non reconnus. */
@Composable
internal fun KnowBlock(k: OnDemandLines2027, tag: String = "switch-know") {
    Column(Modifier.fillMaxWidth().testTag(tag), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(k.titleFr, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        k.linesFr.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
        k.engineFr.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** La case de confirmation ponctuelle : toute la ligne se touche (48 dp), « Continuer » attend la case cochée. */
@Composable
private fun ConfirmPane(c: SwitchConfirmScene, onConfirm: (Boolean) -> Unit, onContinue: () -> Unit, onElsewhere: () -> Unit) {
    Column(Modifier.fillMaxWidth().testTag("switch-confirm"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(c.checked, role = Role.Checkbox) { onConfirm(it) }.testTag("switch-confirm-box"),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Checkbox(c.checked, null)
            Text(c.labelFr, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        }
        c.requiredFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("switch-confirm-required")) }
        Text("Pour cette séance seulement : ton profil ne change pas.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onContinue, Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("switch-continue"), enabled = c.continueEnabled) { Text("Continuer") }
        c.elsewhereFr?.let { TextButton(onElsewhere, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("switch-elsewhere")) { Text(it) } }
    }
}

/** « Choisir sur place » : une case par matériel, puis « Continuer ». */
@Composable
private fun OnSitePane(o: SwitchOnSiteScene, onToggle: (String) -> Unit, onContinue: () -> Unit) {
    Column(Modifier.fillMaxWidth().testTag("switch-onsite"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(o.introFr, style = MaterialTheme.typography.bodyMedium)
        o.items.forEach { t ->
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(t.selected, enabled = t.enabled, role = Role.Checkbox) { onToggle(t.id) }
                .testTag("switch-onsite-${t.id}"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Checkbox(t.selected, null, enabled = t.enabled)
                Column(Modifier.weight(1f)) {
                    Text(t.titleFr, style = MaterialTheme.typography.bodyLarge)
                    t.detailFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
        Button(onContinue, Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("switch-continue")) { Text("Continuer") }
    }
}

/** « Autre durée » : de 5 en 5 min, dans les bornes du moteur. */
@Composable
private fun OtherDuration(range: IntRange, onMinutes: (Int) -> Unit) {
    var m by remember(range) { mutableIntStateOf(((range.first + range.last) / 2 / 5 * 5).coerceIn(range)) }
    Column(Modifier.fillMaxWidth().testTag("switch-other"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton({ m = (m - 5).coerceIn(range) }, Modifier.size(56.dp).testTag("switch-other-less"), enabled = m - 5 >= range.first,
                contentPadding = PaddingValues(0.dp)) { Text("−") }
            Text(SessionSwitch.minutesFr(m), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }.testTag("switch-other-value"), textAlign = TextAlign.Center)
            OutlinedButton({ m = (m + 5).coerceIn(range) }, Modifier.size(56.dp).testTag("switch-other-more"), enabled = m + 5 <= range.last,
                contentPadding = PaddingValues(0.dp)) { Text("+") }
        }
        Button({ onMinutes(m) }, Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("switch-other-ok")) { Text("Choisir ${SessionSwitch.minutesFr(m)}") }
    }
}

/** « Pas de séance guidée pour l'instant » : une phrase par refus connu, ses actions, puis les mots du moteur en petit. */
@Composable
private fun RefusalPane(r: RefusalScene2027, onAction: (RefusalAction2027) -> Unit) {
    Column(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.testTag("switch-refusal"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(r.titleFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        r.linesFr.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
        r.actions.forEachIndexed { i, a ->
            val m = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("switch-refusal-action-${a.action.name}")
            if (i == 0) Button({ onAction(a) }, m) { Text(a.labelFr) } else OutlinedButton({ onAction(a) }, m) { Text(a.labelFr) }
        }
        r.engineFr.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
