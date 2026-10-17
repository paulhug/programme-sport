package com.programmesport.adaptive

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Outdoor 2027 — la coque (refonte après la bêta Galaxy 0.46). Référence d'ergonomie : AllTrails (carte dominante,
 * commandes flottantes, panneau contextuel à hauteurs, couches dans une feuille dédiée) ; identité : celle du kit.
 *
 * Principe : la carte occupe tout ; une seule question à la fois dans le panneau (chercher / composer, puis lire un
 * parcours, puis le détail). Rien n'est retiré : les réglages rares (suggestions en ligne, départ mémorisé, fonds en
 * ligne, crédits) vivent dans la feuille des couches ou dans le détail, à un geste, plus sur l'écran d'arrivée.
 *
 * Présentation pure : la carte, le routage, la position et les couches réelles restent ceux de l'hôte (Cursor), passés
 * en paramètres. Aucune donnée inventée.
 */

/** Hauteur du panneau bas : un aperçu (chercher, composer), la moitié (un parcours), le plein (son détail). */
enum class OutdoorSheet { PEEK, HALF, FULL }

/** Une commande flottante sur la carte : ronde, 56 dp, ombrée, toujours nommée pour TalkBack. */
@Composable
internal fun MapFab(icon: ImageVector, descriptionFr: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    badge: String? = null, primary: Boolean = false) {
    val c = MaterialTheme.colorScheme
    Box(modifier) {
        Surface(onClick = onClick, shape = CircleShape, color = if (primary) c.primary else c.surface,
            contentColor = if (primary) c.onPrimary else c.onSurface, shadowElevation = 6.dp,
            modifier = Modifier.size(56.dp).semantics { contentDescription = descriptionFr }) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(24.dp)) }
        }
        badge?.let {
            Surface(shape = CircleShape, color = c.tertiary, contentColor = c.onTertiary,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 2.dp, y = (-2).dp).clearAndSetSemantics { }) {
                Text(it, Modifier.padding(horizontal = 6.dp, vertical = 1.dp), style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * La coque : [map] en plein écran (elle reçoit la marge basse occupée par le panneau, pour garder son sujet visible),
 * [controls] en colonne à droite, [locate] en bas à gauche, et le panneau. Le panneau a trois hauteurs ; sa poignée
 * se tire, se touche (aperçu ↔ moitié) et s'actionne par TalkBack (« Agrandir », « Réduire »). En plein, les commandes
 * flottantes se retirent. [actions] (Télécharger, Commencer…) restent fixes au bas du panneau dès la moitié.
 */
@Composable
internal fun OutdoorShell2027(
    sheet: OutdoorSheet,
    onSheet: (OutdoorSheet) -> Unit,
    map: @Composable (Modifier, PaddingValues) -> Unit,
    modifier: Modifier = Modifier,
    topStart: (@Composable () -> Unit)? = null,
    controls: @Composable ColumnScope.() -> Unit = {},
    locate: (@Composable () -> Unit)? = null,
    peek: @Composable ColumnScope.() -> Unit,
    body: @Composable ColumnScope.() -> Unit = {},
    actions: (@Composable () -> Unit)? = null,
) {
    val density = LocalDensity.current
    val motion = rememberSportMotion() && rememberForegroundMotion()
    var sheetHeight by remember { mutableStateOf(0.dp) }
    BoxWithConstraints(modifier.fillMaxSize().testTag("outdoor-shell")) {
        val full = maxHeight * .94f
        val half = maxHeight * .56f
        map(Modifier.fillMaxSize(), PaddingValues(bottom = sheetHeight))
        AnimatedVisibility(sheet != OutdoorSheet.FULL, Modifier.fillMaxSize(), enter = if(motion) fadeIn() else EnterTransition.None, exit = if(motion) fadeOut() else ExitTransition.None) {
            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))) {
                topStart?.let { Box(Modifier.align(Alignment.TopStart).padding(16.dp)) { it() } }
                Column(Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = sheetHeight + 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.End, content = controls)
                locate?.let { Box(Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = sheetHeight + 16.dp)) { it() } }
            }
        }
        val target = when (sheet) { OutdoorSheet.PEEK -> null; OutdoorSheet.HALF -> half; OutdoorSheet.FULL -> full }
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surface, shadowElevation = 12.dp, tonalElevation = 2.dp,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .then(if (target != null) Modifier.height(target) else Modifier.heightIn(max = half))
                .animateContentSize(if (motion) tween(260) else tween(0))
                .onSizeChanged { sheetHeight = with(density) { it.height.toDp() } }
                .testTag("outdoor-sheet").semantics { stateDescription = when (sheet) {
                    OutdoorSheet.PEEK -> "Panneau réduit"; OutdoorSheet.HALF -> "Panneau à moitié"; OutdoorSheet.FULL -> "Panneau déplié" } },
        ) {
            Column(Modifier.fillMaxWidth()) {
                SheetHandle(sheet, onSheet)
                Column(Modifier.fillMaxWidth().weight(1f, fill = target != null)
                    .then(if (target != null) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                    .padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    peek()
                    if (sheet != OutdoorSheet.PEEK) body()
                    Spacer(Modifier.height(8.dp))
                }
                if (sheet != OutdoorSheet.PEEK && actions != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
                    Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)).testTag("outdoor-actions")) { actions() }
                }
            }
        }
    }
}

/** La poignée : tirer (vers le haut agrandit), toucher (aperçu ↔ moitié), ou les actions TalkBack. */
@Composable
private fun SheetHandle(sheet: OutdoorSheet, onSheet: (OutdoorSheet) -> Unit) {
    var drag by remember { mutableFloatStateOf(0f) }
    val up = when (sheet) { OutdoorSheet.PEEK -> OutdoorSheet.HALF; OutdoorSheet.HALF -> OutdoorSheet.FULL; OutdoorSheet.FULL -> null }
    val down = when (sheet) { OutdoorSheet.FULL -> OutdoorSheet.HALF; OutdoorSheet.HALF -> OutdoorSheet.PEEK; OutdoorSheet.PEEK -> null }
    val threshold = with(LocalDensity.current) { 32.dp.toPx() }
    Box(Modifier.fillMaxWidth().heightIn(min = 32.dp)
        .draggable(rememberDraggableState { drag += it }, Orientation.Vertical,
            onDragStarted = { drag = 0f },
            onDragStopped = { v -> if (drag < -threshold || v < -800f) up?.let(onSheet) else if (drag > threshold || v > 800f) down?.let(onSheet) })
        .clickable(onClickLabel = "Agrandir ou réduire") { onSheet(if (sheet == OutdoorSheet.PEEK) OutdoorSheet.HALF else OutdoorSheet.PEEK) }
        .semantics(mergeDescendants = true) {
            contentDescription = "Poignée du panneau"
            customActions = listOfNotNull(up?.let { CustomAccessibilityAction("Agrandir le panneau") { onSheet(it); true } },
                down?.let { CustomAccessibilityAction("Réduire le panneau") { onSheet(it); true } })
        }.testTag("outdoor-sheet-handle"), contentAlignment = Alignment.Center) {
        Box(Modifier.padding(vertical = 12.dp).size(width = 40.dp, height = 4.dp).clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .45f)))
    }
}

/** Le champ de recherche du panneau : il ouvre la recherche de lieux (R10) ; il ne cherche rien lui-même. */
@Composable
internal fun OutdoorSearchField2027(placeholderFr: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(onClick = onClick, shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .6f),
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp).semantics { role = Role.Button }.testTag("outdoor-search")) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(SportIcons.Search, null, Modifier.size(22.dp), MaterialTheme.colorScheme.onSurfaceVariant)
            Text(placeholderFr, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Les trois façons de composer un parcours (forme demandée au moteur de Cursor, jamais calculée ici). */
enum class RouteMode2027(val labelFr: String, val detailFr: String) {
    LOOP("Boucle", "Revient au départ"),
    A_TO_B("A → B", "D'un point à un autre"),
    STAGES("Étapes", "Par points de passage"),
}

/** Choisir la forme du parcours : trois tuiles (icône au-dessus du mot), une sélectionnée ; jamais un mot coupé. */
@Composable
internal fun RouteModePicker2027(selected: RouteMode2027?, onSelect: (RouteMode2027) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    // Trois tuiles côte à côte tant que chaque mot y tient (bêta : « Boucl-e », « Étape-s » à 200 % sur 320 dp) ; sinon
    // trois lignes pleine largeur, l'icône à gauche du mot.
    BoxWithConstraints(modifier.fillMaxWidth()) {
    val each = (constraints.maxWidth - with(LocalDensity.current) { (20.dp + 36.dp).roundToPx() }) / 3
    val side = RouteMode2027.entries.all { wordsFit(it.labelFr, MaterialTheme.typography.labelLarge, each) }
    if (!side) Column(Modifier.fillMaxWidth().selectableGroup().testTag("outdoor-modes"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RouteMode2027.entries.forEach { m ->
            val on = m == selected
            Surface(shape = RoundedCornerShape(18.dp), color = if (on) c.primaryContainer else c.surfaceVariant.copy(alpha = .45f),
                contentColor = if (on) c.onPrimaryContainer else c.onSurface, border = if (on) BorderStroke(1.5.dp, c.primary) else null,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).selectable(on, role = Role.RadioButton) { onSelect(m) }
                    .semantics { contentDescription = "${m.labelFr} : ${m.detailFr}" }.testTag("outdoor-mode-${m.name.lowercase()}")) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(when (m) { RouteMode2027.LOOP -> SportIcons.Loop; RouteMode2027.A_TO_B -> SportIcons.PointToPoint; RouteMode2027.STAGES -> SportIcons.Stages },
                        null, Modifier.size(24.dp))
                    Text(m.labelFr, style = MaterialTheme.typography.labelLarge, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium)
                }
            }
        }
    } else
    Row(Modifier.fillMaxWidth().selectableGroup().testTag("outdoor-modes"), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        RouteMode2027.entries.forEach { m ->
            val on = m == selected
            Surface(shape = RoundedCornerShape(18.dp), color = if (on) c.primaryContainer else c.surfaceVariant.copy(alpha = .45f),
                contentColor = if (on) c.onPrimaryContainer else c.onSurface,
                border = if (on) BorderStroke(1.5.dp, c.primary) else null,
                modifier = Modifier.weight(1f).heightIn(min = 72.dp)
                    .selectable(on, role = Role.RadioButton) { onSelect(m) }
                    .semantics { contentDescription = "${m.labelFr} : ${m.detailFr}" }.testTag("outdoor-mode-${m.name.lowercase()}")) {
                Column(Modifier.padding(vertical = 12.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(when (m) { RouteMode2027.LOOP -> SportIcons.Loop; RouteMode2027.A_TO_B -> SportIcons.PointToPoint; RouteMode2027.STAGES -> SportIcons.Stages },
                        null, Modifier.size(26.dp))
                    Text(m.labelFr, style = MaterialTheme.typography.labelLarge, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium)
                }
            }
        }
    }
}
}

/** Un chiffre d'un parcours : icône, valeur, et son nom (lu par TalkBack, montré en petit). */
data class RouteStat2027(val icon: ImageVector?, val valueFr: String, val labelFr: String)

/**
 * Le parcours choisi, en tête du panneau : son nom (qui ouvre la fiche), « Fermer », et au plus quatre chiffres en
 * grille de deux (distance, D+, D−, durée estimée). La valeur d'abord, son nom dessous — lisible d'un coup d'œil.
 */
@Composable
internal fun RouteSummary2027(titleFr: String, stats: List<RouteStat2027>, onOpen: (() -> Unit)?, onClose: () -> Unit,
    modifier: Modifier = Modifier, subtitleFr: String? = null) {
    Column(modifier.fillMaxWidth().testTag("outdoor-summary"), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f).then(if (onOpen != null) Modifier.clip(RoundedCornerShape(12.dp))
                .selectable(false, onClick = onOpen, role = Role.Button) else Modifier), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FitText(titleFr + if (onOpen != null) " ›" else "", MaterialTheme.typography.headlineSmall,
                    Modifier.semantics { heading() }, fontWeight = FontWeight.SemiBold)
                subtitleFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Surface(onClick = onClose, shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .7f),
                modifier = Modifier.size(48.dp).semantics { contentDescription = "Fermer ce parcours" }.testTag("outdoor-summary-close")) {
                Box(contentAlignment = Alignment.Center) { Icon(SportIcons.Close, null, Modifier.size(22.dp)) }
            }
        }
        // Deux colonnes : la grille d'AllTrails, sans troncature (à 200 %, chaque case grandit).
        stats.take(4).chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                row.forEach { s ->
                    Column(Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = "${s.labelFr} : ${s.valueFr}" }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            s.icon?.let { Icon(it, null, Modifier.size(18.dp), MaterialTheme.colorScheme.onSurfaceVariant) }
                            Text(s.valueFr, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        }
                        Text(s.labelFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/**
 * Les deux actions d'un parcours, fixes au bas du panneau : la secondaire (télécharger pour hors ligne) et la
 * principale (commencer). Jamais « Téléchar… » : à grande taille de texte, elles s'empilent (ActionPair du kit).
 */
@Composable
internal fun OutdoorRouteActions2027(secondaryFr: String?, onSecondary: () -> Unit, primaryFr: String, onPrimary: () -> Unit) {
    // Deux pilules de même largeur ; en grand texte (≥ 130 %), empilées sur toute la largeur, la principale en bas,
    // sous le pouce. Le libellé passe à la ligne plutôt que d'être coupé.
    val stacked = LocalDensity.current.fontScale >= 1.3f
    val secondary: @Composable (Modifier) -> Unit = { m ->
        if (secondaryFr != null) OutlinedButton(onSecondary, m.heightIn(min = 52.dp).testTag("outdoor-action-secondary"), shape = RoundedCornerShape(26.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)) {
            Icon(SportIcons.Download, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(secondaryFr)
        }
    }
    val primary: @Composable (Modifier) -> Unit = { m ->
        Button(onPrimary, m.heightIn(min = 52.dp).testTag("outdoor-action-primary"), shape = RoundedCornerShape(26.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)) {
            Icon(SportIcons.Locate, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
            Text(primaryFr, fontWeight = FontWeight.SemiBold)
        }
    }
    if (stacked) Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        secondary(Modifier.fillMaxWidth()); primary(Modifier.fillMaxWidth())
    } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (secondaryFr != null) secondary(Modifier.weight(1f)); primary(Modifier.weight(1f))
    }
}

/** Une couche proposée par l'hôte. [unavailableFr] : pourquoi elle ne s'active pas (hors ligne, non téléchargée…). */
data class MapLayer2027(val id: String, val titleFr: String, val detailFr: String?, val selected: Boolean, val unavailableFr: String? = null)
data class MapLayerSection2027(val titleFr: String, val exclusive: Boolean, val layers: List<MapLayer2027>)
data class MapLayerTab2027(val titleFr: String, val sections: List<MapLayerSection2027>)

/**
 * La feuille des couches : des onglets (« Carte de base », « Calques », « Hors ligne »…), des sections, et pour chaque
 * couche une vignette, son nom, ce qu'elle montre et son état (choix unique pour les fonds, cases pour les calques).
 * C'est aussi là que vivent les réglages rares de la carte, à un geste, plus sur l'écran d'arrivée.
 */
@Composable
internal fun MapLayersSheet2027(tabs: List<MapLayerTab2027>, tab: Int, onTab: (Int) -> Unit, onToggle: (MapLayer2027) -> Unit,
    thumbnail: @Composable (MapLayer2027) -> Unit, modifier: Modifier = Modifier, onClose: (() -> Unit)? = null,
    footer: @Composable ColumnScope.() -> Unit = {}) {
    val c = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().testTag("outdoor-layers"), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Couches de la carte", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            onClose?.let { close ->
                Surface(onClick = close, shape = CircleShape, color = c.surfaceVariant.copy(alpha = .7f),
                    modifier = Modifier.size(48.dp).semantics { contentDescription = "Fermer les couches" }.testTag("outdoor-layers-close")) {
                    Box(contentAlignment = Alignment.Center) { Icon(SportIcons.Close, null, Modifier.size(22.dp)) }
                }
            }
        }
        // Onglets en pilule : l'onglet choisi est une surface pleine, les autres du texte.
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(c.surfaceVariant.copy(alpha = .55f)).padding(4.dp)
            .selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            tabs.forEachIndexed { i, t ->
                val on = i == tab
                Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).background(if (on) c.surface else c.surfaceVariant.copy(alpha = 0f))
                    .selectable(on, role = Role.Tab) { onTab(i) }.testTag("outdoor-layers-tab-$i"), contentAlignment = Alignment.Center) {
                    Text(t.titleFr, Modifier.padding(horizontal = 8.dp, vertical = 10.dp), style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = if (on) c.onSurface else c.onSurfaceVariant)
                }
            }
        }
        tabs.getOrNull(tab)?.sections?.forEach { section ->
            Text(section.titleFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
            Column(Modifier.then(if (section.exclusive) Modifier.selectableGroup() else Modifier), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                section.layers.forEach { l -> LayerRow(l, section.exclusive, onToggle, thumbnail) }
            }
        }
        footer()
    }
}

@Composable
private fun LayerRow(l: MapLayer2027, exclusive: Boolean, onToggle: (MapLayer2027) -> Unit, thumbnail: @Composable (MapLayer2027) -> Unit) {
    val c = MaterialTheme.colorScheme
    val enabled = l.unavailableFr == null
    val select = if (exclusive) Modifier.selectable(l.selected, enabled = enabled, role = Role.RadioButton) { onToggle(l) }
        else Modifier.toggleable(l.selected, enabled = enabled, role = Role.Checkbox) { onToggle(l) }
    Surface(shape = RoundedCornerShape(20.dp), color = if (l.selected) c.primaryContainer.copy(alpha = .35f) else c.surface,
        border = BorderStroke(if (l.selected) 1.5.dp else 1.dp, if (l.selected) c.primary else c.outlineVariant),
        modifier = Modifier.fillMaxWidth().then(select).testTag("outdoor-layer-${l.id}")) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(64.dp).clip(RoundedCornerShape(14.dp))) { thumbnail(l) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(l.titleFr, style = MaterialTheme.typography.titleMedium, color = if (enabled) c.onSurface else c.onSurfaceVariant)
                (l.unavailableFr ?: l.detailFr)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
            }
            if (exclusive) RadioButton(l.selected, null, enabled = enabled) else Checkbox(l.selected, null, enabled = enabled)
        }
    }
}

/** Un fond de carte ou un calque en vignette, quand l'hôte n'a pas d'aperçu : une teinte et un tracé, jamais une fausse carte. */
@Composable
internal fun LayerSwatch2027(color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier.fillMaxSize().background(color)) {
        val p = androidx.compose.ui.graphics.Path().apply {
            moveTo(size.width * .1f, size.height * .8f)
            cubicTo(size.width * .35f, size.height * .2f, size.width * .6f, size.height * .95f, size.width * .9f, size.height * .25f)
        }
        drawPath(p, androidx.compose.ui.graphics.Color.White.copy(alpha = .85f), style = androidx.compose.ui.graphics.drawscope.Stroke(4.dp.toPx()))
    }
}

/** Marge de la carte occupée par le panneau, pour l'hôte qui veut recentrer au-dessus. */
internal fun PaddingValues.sheetBottom(): Dp = calculateBottomPadding()
