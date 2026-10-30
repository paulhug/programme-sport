package com.programmesport.adaptive

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.programmesport.experience.studio.StudioSummary2027

/*
 * Studio multisport 2027 — les pièces de l'atelier « Composer une séance ». Le Studio a son propre cadre (plein écran,
 * barre de titre d'une ligne, actions principales toujours visibles en bas) au lieu du `FormDialog` commun, dont le titre
 * fixe occupait un quart de l'écran à 200 % : le correctif reste propre au Studio. Rien ici ne valide ni ne calcule une
 * dose : ces composants affichent l'état du brouillon et rendent les commandes de `Builder`.
 */

/** Les trois lieux de l'atelier : la séance telle qu'elle est, l'ajout d'un élément, les modèles conservés. */
internal enum class StudioTab(val labelFr: String) { SESSION("Séance"), COMPOSE("Ajouter"), MODELS("Modèles") }

/** Le dernier retrait, pour le rétablir tant que la séance n'a pas changé depuis ([after]). */
internal data class StudioRemoval(
    val titleFr: String,
    val steps: List<com.programmesport.Step>,
    val blocks: List<com.programmesport.WorkoutBlock>,
    val guided: List<com.programmesport.WorkoutGuidedPart>,
    val after: Triple<List<com.programmesport.Step>, List<com.programmesport.WorkoutBlock>, List<com.programmesport.WorkoutGuidedPart>>,
)

/** Ce que l'on ajoute : un mouvement du catalogue, ou une phase guidée (course, vélo, piscine, marche). */
internal enum class StudioAddKind(val labelFr: String) { MOVEMENT("Un mouvement"), GUIDED("Une phase guidée") }

/**
 * Le cadre du Studio : barre (Fermer, titre, état du brouillon), contenu qui défile, puis les actions qui comptent
 * (enregistrer le modèle, vérifier la séance) fixées en bas. Retour système = [onClose], comme le bouton.
 */
@Composable
internal fun StudioFrame(
    statusFr: String,
    saveFailed: Boolean,
    busy: Boolean,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    bottom: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().testTag("studio"), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().imePadding()) {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        // Grand texte : un titre court et l'état sur une ligne, pour laisser la place au contenu.
                        val large = largeText()
                        FitText(if (large) "Studio" else "Composer une séance", MaterialTheme.typography.titleLarge,
                            Modifier.semantics { heading(); contentDescription = "Studio · Composer une séance" }, fontWeight = FontWeight.SemiBold)
                        Text(statusFr, maxLines = if (large) 1 else 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium, color = if (saveFailed) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("studio-draft-status")
                            .semantics { liveRegion = LiveRegionMode.Polite })
                    }
                    TextButton(onClose, Modifier.heightIn(min = 48.dp).testTag("studio-close"), enabled = !busy) { Text("Fermer") }
                }
                if (saveFailed) OutlinedButton(onRetry, Modifier.padding(horizontal = 20.dp).heightIn(min = 48.dp), enabled = !busy) {
                    Text("Réessayer l’enregistrement")
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
                Surface(color = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 2.dp) {
                    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp), content = bottom)
                }
            }
        }
    }
}

/** L'en-tête de la séance : son nom (champ), son intention, et ce qu'elle contient déjà — des comptes, pas une estimation. */
@Composable
internal fun StudioSummaryCard(summary: StudioSummary2027, nameField: @Composable () -> Unit, intention: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth().testTag("studio-summary")) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("TA SÉANCE", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer, fontWeight = FontWeight.SemiBold)
            nameField()
            if (summary.empty) Text("Rien n’est encore composé. Ajoute un mouvement du catalogue ou une phase guidée.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
            else Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.semantics(mergeDescendants = true) {}) {
                summary.linesFr.forEach { Text(it, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSecondaryContainer) }
                if (summary.disciplinesFr.isNotEmpty()) Text(summary.disciplinesFr.joinToString(" · "), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            // Revue du 30/10 : tant que rien n'est composé, la carte se tait. Enregistrer un modèle vide ou choisir la nature d'une
            // séance vide repoussait sous la ligne de flottaison le seul geste utile : ajouter un premier élément.
            if (!summary.empty) intention()
        }
    }
}

/** Les lieux de l'atelier : trois segments égaux (empilés en grand texte) ; le lieu courant est lu comme sélectionné. */
@Composable
internal fun StudioTabs(selected: StudioTab, count: Int, models: Int?, onSelect: (StudioTab) -> Unit) {
    fun label(t: StudioTab) = when (t) {
        StudioTab.SESSION -> if (count > 0) "${t.labelFr} · $count" else t.labelFr
        StudioTab.MODELS -> models?.let { "${t.labelFr} · $it" } ?: t.labelFr
        StudioTab.COMPOSE -> t.labelFr
    }
    @Composable fun Segment(t: StudioTab, m: Modifier) {
        val on = t == selected
        Box(m.heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp))
            .background(if (on) MaterialTheme.colorScheme.surface else androidx.compose.ui.graphics.Color.Transparent)
            .selectable(on, role = androidx.compose.ui.semantics.Role.Tab) { onSelect(t) }.testTag("studio-tab-${t.name}").padding(horizontal = 8.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center) {
            Text(label(t), style = MaterialTheme.typography.labelLarge, fontWeight = if (on) FontWeight.SemiBold else null,
                color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
    val shape = RoundedCornerShape(18.dp)
    val track = Modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(4.dp).selectableGroup()
    if (largeText()) Column(track, verticalArrangement = Arrangement.spacedBy(2.dp)) { StudioTab.entries.forEach { Segment(it, Modifier.fillMaxWidth()) } }
    else Row(track.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(2.dp)) { StudioTab.entries.forEach { Segment(it, Modifier.weight(1f).fillMaxHeight()) } }
}

/** Un titre de section d'atelier, avec une phrase d'explication facultative. */
@Composable
internal fun StudioSection(titleFr: String, detailFr: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(titleFr, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        detailFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        content()
    }
}

/** Une carte calme qui regroupe des champs liés (dose, exécution, charge). */
@Composable
internal fun StudioPanel(titleFr: String, icon: ImageVector? = null, tag: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth().let { if (tag != null) it.testTag(tag) else it }) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                icon?.let { Icon(it, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.secondary) }
                Text(titleFr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            content()
        }
    }
}

/**
 * Un élément de la séance, dans l'ordre réel : numéro, nom, dose telle que saisie, bloc éventuel ; puis les gestes
 * (modifier, grouper) et l'ordre (monter, descendre, retirer) en boutons nommés. [selectedForBlock] : choisi pour un bloc.
 */
@Composable
internal fun StudioElementCard(
    index: Int,
    count: Int,
    titleFr: String,
    detailFr: String,
    groupFr: String?,
    guided: Boolean,
    selectedForBlock: Boolean,
    editingNow: Boolean,
    busy: Boolean,
    tag: String,
    editLabelFr: String,
    onEdit: () -> Unit,
    onGroup: () -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onRemove: () -> Unit,
) {
    val accent = if (guided) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary
    Surface(Modifier.fillMaxWidth().testTag(tag), shape = RoundedCornerShape(24.dp),
        color = if (editingNow || selectedForBlock) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(if (editingNow || selectedForBlock) 2.dp else 1.dp, if (editingNow || selectedForBlock) accent else MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(32.dp).clip(CircleShape).background(accent.copy(alpha = .16f)), contentAlignment = Alignment.Center) {
                    Text("${index + 1}", style = MaterialTheme.typography.labelLarge, color = accent, fontWeight = FontWeight.SemiBold)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(titleFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(detailFr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    groupFr?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = accent) }
                    if (editingNow) Text("En cours de modification", style = MaterialTheme.typography.labelMedium, color = accent)
                }
            }
            // Les gestes sur l'élément à gauche, l'ordre et le retrait à droite ; en grand texte, l'un sous l'autre.
            LabelAndTrailing(labelShare = .4f, label = {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                    TextButton(onEdit, Modifier.heightIn(min = 48.dp), enabled = !busy) { Text(editLabelFr) }
                    if (!guided) TextButton(onGroup, Modifier.heightIn(min = 48.dp), enabled = !busy) { Text(if (selectedForBlock) "Ne plus grouper" else "Grouper") }
                }
            }, trailing = {
                Row {
                    IconButton(onUp, Modifier.size(48.dp).semantics { contentDescription = "Monter dans l’ordre" }, enabled = !busy && index > 0) {
                        Icon(OutdoorIcons2027.ArrowUp, null)
                    }
                    IconButton(onDown, Modifier.size(48.dp).semantics { contentDescription = "Descendre dans l’ordre" }, enabled = !busy && index < count - 1) {
                        Icon(OutdoorIcons2027.ArrowUp, null, Modifier.rotate(180f))
                    }
                    IconButton(onRemove, Modifier.size(48.dp).semantics { contentDescription = "Retirer : $titleFr" }, enabled = !busy) {
                        Icon(SportIcons.Delete, null)
                    }
                }
            })
        }
    }
}

/** Le dernier élément retiré peut être rétabli tant que l'atelier est ouvert ; rien d'autre n'est annulé. */
@Composable
internal fun StudioUndoRemoval(titleFr: String, onUndo: () -> Unit, onDismiss: () -> Unit) {
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.inverseSurface,
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.testTag("studio-undo-removal")) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("« $titleFr » retiré de la séance.", Modifier.weight(1f), color = MaterialTheme.colorScheme.inverseOnSurface,
                style = MaterialTheme.typography.bodyMedium)
            TextButton(onUndo, Modifier.heightIn(min = 48.dp)) { Text("Rétablir", color = MaterialTheme.colorScheme.inversePrimary) }
            IconButton(onDismiss, Modifier.size(48.dp).semantics { contentDescription = "Masquer" }) {
                Icon(SportIcons.Close, null, tint = MaterialTheme.colorScheme.inverseOnSurface)
            }
        }
    }
}

/** Une phrase qui dit pourquoi une action attend (jamais un bouton grisé muet). */
@Composable
internal fun StudioWaiting(textFr: String) {
    Text(textFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag("studio-waiting").semantics { liveRegion = LiveRegionMode.Polite })
}
