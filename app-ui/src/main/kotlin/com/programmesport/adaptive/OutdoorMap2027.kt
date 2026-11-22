package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * Outdoor 2027 v2 — « la carte d'abord » (retour Galaxy 0.47.0).
 *
 * Constat 0.47 : la carte ouvrait sous une rangée de fonds (« Plan IGN · Photos IGN · OSM ») recouverte par le bouton
 * retour, un lien « Topo 25 », une carte encadrée avec « Agrandir », une boussole native cachée sous « Ma position »,
 * une flèche de navigation sur les crédits, et un panneau imposé (« Choisissez votre horizon. » + une phrase qui
 * décrit le panneau) qui dépliait toute l'ancienne page. La carte était étouffée.
 *
 * Réponse : la carte occupe tout l'écran, sans cadre. Une seule rangée en haut : retour, recherche, couches. À droite,
 * la boussole (quand la carte tourne) puis le zoom. En bas à droite, « Ma position » et la précision du GPS au-dessus.
 * En bas à gauche, les crédits de la carte, jamais couverts. Une action principale : « Tracer un parcours ». Le panneau
 * n'apparaît que pour composer ou lire un parcours, ou pour un lieu choisi ; les couches sont une feuille à part.
 *
 * Disposition MESURÉE : chaque commande est mesurée puis placée dans son emplacement ; si deux se recouvriraient (texte
 * à 200 %, paysage, panneau ouvert), la moins essentielle se retire (le zoom d'abord, qui reste offert comme actions
 * TalkBack sur la carte et au pincement) — aucune commande n'en cache une autre. Présentation pure : la carte, la
 * position, le routage et les couches réels sont ceux de l'hôte, passés en paramètres ; rien n'est inventé.
 */

/** État du GPS tel que l'hôte le connaît. La précision n'est dite que si l'hôte la fournit. */
data class OutdoorGps2027(val kind: Kind, val accuracyM: Int? = null) {
    enum class Kind { OFF, SEARCHING, FIX, STALE, UNAVAILABLE }

    /** Précision au-delà de laquelle la position est dite « faible » (choix de lecture, pas une règle de navigation). */
    val poor get() = kind == Kind.FIX && (accuracyM ?: 0) > POOR_M

    /** Le texte de la puce, ou null quand il n'y a rien à dire (GPS éteint). */
    val chipFr: String? get() = when (kind) {
        Kind.OFF -> null
        Kind.SEARCHING -> "Recherche GPS…"
        Kind.FIX -> accuracyM?.let { if (poor) "± $it m · précision faible" else "± $it m" } ?: "Position trouvée"
        Kind.STALE -> "Position ancienne"
        Kind.UNAVAILABLE -> "Position indisponible"
    }

    companion object { const val POOR_M = 50 }
}

/** Ce que le panneau contient quand il est ouvert ; null = carte seule. */
class OutdoorPanel2027(
    val state: OutdoorSheet,
    val onState: (OutdoorSheet) -> Unit,
    val header: @Composable ColumnScope.() -> Unit,
    val body: @Composable ColumnScope.() -> Unit = {},
    val actions: (@Composable () -> Unit)? = null,
    val onDismiss: (() -> Unit)? = null,
    val scrollState: androidx.compose.foundation.ScrollState? = null,
    val actionsWhenPeek: Boolean = false,
)

/** Où chaque commande a été posée (dp), pour les tests de recouvrement et la marge de caméra de l'hôte. */
data class OutdoorChromeLayout2027(val placed: Map<String, IntRect>, val hidden: Set<String>, val camera: PaddingValues)

/**
 * L'écran Outdoor. [map] reçoit la marge de caméra : la partie de la carte que rien ne recouvre (pour recentrer un
 * parcours ou une position sans les cacher sous une commande). [onZoomIn]/[onZoomOut] null : pas de zoom affiché.
 */
@Composable
internal fun OutdoorMap2027(
    map: @Composable (Modifier, PaddingValues) -> Unit,
    backLabelFr: String,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onLayers: () -> Unit,
    gps: OutdoorGps2027,
    onLocate: () -> Unit,
    attributionFr: String,
    modifier: Modifier = Modifier,
    searchHintFr: String = "Rechercher un lieu",
    layersActiveFr: String? = null,
    bearing: Float = 0f,
    onResetNorth: () -> Unit = {},
    onZoomIn: (() -> Unit)? = null,
    onZoomOut: (() -> Unit)? = null,
    tracking: Boolean = false,
    primaryFr: String? = "Tracer un parcours",
    onPrimary: (() -> Unit)? = null,
    notice: (@Composable () -> Unit)? = null,
    panel: OutdoorPanel2027? = null,
    secondaryFr: String? = null,
    onSecondary: (() -> Unit)? = null,
    /** Les deux actions restent repliées derrière un bouton rond (côté droit) tant que [actionsCollapsed]. */
    actionsCollapsed: Boolean = false,
    /** Vue 3D : null quand elle n'est pas proposée ; sinon un bouton « 3D » au-dessus de « Ma position ». */
    threeD: Boolean? = null,
    onToggle3D: () -> Unit = {},
    /** Pour les tests et la caméra de l'hôte : appelé à chaque mesure ; n'y écrire aucun état Compose. */
    onLayout: (OutdoorChromeLayout2027) -> Unit = {},
    bottomNotice: (@Composable () -> Unit)? = null,
) {
    var more by rememberSaveable { mutableStateOf(false) }
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val insets = WindowInsets.safeDrawing
    val compassShown = abs(((bearing % 360f) + 360f) % 360f).let { minOf(it, 360f - it) } >= 1f
    SubcomposeLayout(modifier.fillMaxSize().testTag("outdoor-map-screen")) { constraints ->
        val w = constraints.maxWidth; val h = constraints.maxHeight
        val m = 12.dp.roundToPx(); val gap = 8.dp.roundToPx()
        val top = insets.getTop(this); val bottom = insets.getBottom(this)
        val left = insets.getLeft(this, direction); val right = insets.getRight(this, direction)
        val landscape = w > h * 1.15f && w >= 560.dp.roundToPx()
        val loose = Constraints(maxWidth = (w - left - right - 2 * m).coerceAtLeast(0), maxHeight = h)
        fun one(id: String, c: Constraints = loose, content: @Composable () -> Unit) = subcompose(id, content).map { it.measure(c) }.firstOrNull()
        // Mesure sans sémantique (jamais placée) : une commande qui ne tiendra pas ne laisse aucun nœud TalkBack fantôme.
        fun probe(id: String, c: Constraints = loose, content: @Composable () -> Unit) =
            subcompose("$id-probe") { Box(Modifier.clearAndSetSemantics { }) { content() } }.map { it.measure(c) }.first()

        // 1. La rangée du haut, toujours là : retour, recherche, couches.
        val topBar = one("top") { OutdoorTopBar2027(backLabelFr, onBack, searchHintFr, onSearch, onLayers, layersActiveFr) }!!
        val topRect = IntRect(IntOffset(left + m, top + m), androidx.compose.ui.unit.IntSize(topBar.width, topBar.height))
        var cursor = topRect.bottom + gap
        val noticeP = notice?.let { n -> one("notice") { Box(Modifier.fillMaxWidth()) { n() } } }
        val noticeRect = noticeP?.let { IntRect(IntOffset(left + m, cursor), androidx.compose.ui.unit.IntSize(it.width, it.height)).also { r -> cursor = r.bottom + gap } }
        val topBlock = cursor

        // 2. Le panneau : en bas (portrait) ou contre le bord de départ (paysage) ; ses hauteurs en dépendent.
        val full = panel?.state == OutdoorSheet.FULL
        val panelP = panel?.let { p ->
            val maxH = if (landscape) h - topBlock - bottom - m else when (p.state) {
                OutdoorSheet.PEEK -> (h * .42f).roundToInt()
                OutdoorSheet.HALF -> (h * .56f).roundToInt()
                OutdoorSheet.FULL -> h - topRect.bottom - gap
            }
            val pw = if (landscape) minOf(420.dp.roundToPx(), (w * .45f).roundToInt()) else w
            val fixed = landscape || p.state != OutdoorSheet.PEEK
            one("panel", Constraints(minWidth = pw, maxWidth = pw, minHeight = if (fixed) maxH else 0, maxHeight = maxH.coerceAtLeast(0))) {
                OutdoorPanelSurface2027(p, landscape, fixed)
            }
        }
        val panelRect = panelP?.let { p ->
            if (landscape) IntRect(IntOffset(left + m, topBlock), androidx.compose.ui.unit.IntSize(p.width, p.height))
            else IntRect(IntOffset(0, h - p.height), androidx.compose.ui.unit.IntSize(p.width, p.height))
        }
        // Zone libre de la carte : à droite du panneau (paysage), au-dessus (portrait).
        val freeLeft = if (landscape && panelRect != null) panelRect.right + m else left + m
        val freeRight = w - right - m
        val baseline = if (!landscape && panelRect != null) panelRect.top - gap else h - bottom - m

        val placed = linkedMapOf<String, Pair<androidx.compose.ui.layout.Placeable, IntRect>>()
        val hidden = mutableSetOf<String>()
        fun overlaps(r: IntRect) = placed.values.any { (_, o) -> o.overlaps(r) } || r.overlaps(topRect) || (noticeRect?.overlaps(r) ?: false) ||
            (panelRect?.overlaps(r) ?: false)
        fun fits(r: IntRect) = r.left >= 0 && r.top >= topBlock && r.right <= w && r.bottom <= baseline + 1 && !overlaps(r)

        if (!full) {
            // 3. En bas à droite : « Ma position », la précision du GPS au-dessus.
            fun place(id: String, c: Constraints, rectOf: (androidx.compose.ui.layout.Placeable) -> IntRect, content: @Composable () -> Unit): IntRect? {
                val r = rectOf(probe(id, c, content))
                return if (fits(r)) { placed[id] = one(id, c, content)!! to r; r } else { hidden += id; null }
            }
            val locateContent: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    threeD?.let { OutdoorThreeDFab2027(it, onToggle3D) }
                    OutdoorLocateFab2027(gps, tracking, onLocate)
                }
            }
            // When a place is selected, defer mounting optional location chrome until
            // the notice has its space. An unplaced real button must not leave semantics.
            var locateRect = if (bottomNotice == null) place("locate", loose, { p ->
                IntRect(IntOffset(freeRight - p.width, baseline - p.height), androidx.compose.ui.unit.IntSize(p.width, p.height))
            }, locateContent) else {
                val p = probe("locate", loose, locateContent)
                IntRect(IntOffset(freeRight - p.width, baseline - p.height), androidx.compose.ui.unit.IntSize(p.width, p.height))
                    .takeIf { fits(it) }.also { if (it == null) hidden += "locate" }
            }
            val bottomNoticeC = Constraints(maxWidth = (freeRight - freeLeft).coerceAtLeast(0), maxHeight = h)
            val bottomNoticeSize = bottomNotice?.let { probe("bottom-notice", bottomNoticeC, it) }
            fun noticeAbove(edge: Int) = bottomNoticeSize?.let { p ->
                IntRect(IntOffset(freeLeft, edge - gap - p.height), androidx.compose.ui.unit.IntSize(p.width, p.height))
            }
            // Credits stay on the actual visible map edge; controls reserve their space above.
            val creditLeft=if(landscape && panelRect!=null) panelRect.right else left
            val creditBottom=if(!landscape && panelRect!=null) panelRect.top else h-bottom
            val creditC=Constraints(maxWidth=((locateRect?.left ?: freeRight)-gap-creditLeft).coerceAtLeast(0),
                maxHeight=(creditBottom-topBlock).coerceAtLeast(0))
            val credit=probe("attribution",creditC) {OutdoorAttribution2027(attributionFr)}
            val creditRect=IntRect(IntOffset(creditLeft,creditBottom-credit.height),androidx.compose.ui.unit.IntSize(credit.width,credit.height))
            placed["attribution"]=one("attribution",creditC) {OutdoorAttribution2027(attributionFr)}!! to creditRect
            val primaryBase=minOf(baseline,creditRect.top-gap)
            // 4. The primary action sits above the credits, never the other way around.
            if (panel == null && onPrimary != null && primaryFr != null) {
                val collapsedColumn = actionsCollapsed && secondaryFr != null && onSecondary != null && locateRect != null
                val avail = (if (collapsedColumn) freeRight else (locateRect?.left ?: freeRight) - gap) - freeLeft
                val primaryC = Constraints(maxWidth = avail.coerceAtLeast(0))
                val primaryContent: @Composable () -> Unit = if (actionsCollapsed && secondaryFr != null && onSecondary != null) { {
                    // Carte d'abord : un seul bouton rond sur le côté ; il déploie les deux départs, compacts, au-dessus de lui.
                    Column(verticalArrangement=Arrangement.spacedBy(8.dp), horizontalAlignment=Alignment.End) {
                        if (more) {
                            OutdoorPrimary2027(primaryFr, onPrimary)
                            Surface(onClick=onSecondary, shape=RoundedCornerShape(24.dp), color=MaterialTheme.colorScheme.surface, shadowElevation=4.dp,
                                modifier=Modifier.heightIn(min=48.dp).semantics { role = Role.Button }.testTag("outdoor-secondary")) {
                                Row(Modifier.padding(horizontal=16.dp, vertical=10.dp), verticalAlignment=Alignment.CenterVertically,
                                    horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                    Icon(SportIcons.Locate, null, Modifier.size(20.dp))
                                    Text(secondaryFr, style=MaterialTheme.typography.labelLarge, fontWeight=FontWeight.SemiBold)
                                }
                            }
                        }
                        // Recette 19/11 : même teinte que « Ma position », plus petit, dans sa colonne.
                        Surface(onClick={ more = !more }, shape=CircleShape, color=MaterialTheme.colorScheme.surface,
                            contentColor=MaterialTheme.colorScheme.onSurface, shadowElevation=6.dp,
                            modifier=Modifier.padding(end=4.dp).size(48.dp).semantics { contentDescription = if (more) "Masquer les départs" else "Partir : $primaryFr ou $secondaryFr"; role = Role.Button }.testTag("outdoor-more")) {
                            Box(contentAlignment=Alignment.Center) { Icon(if (more) SportIcons.Close else SportIcons.Add, null, Modifier.size(24.dp)) }
                        }
                    }
                } } else { {
                    // Carte d'abord : une pastille compacte ; la seconde action attend d'être déployée.
                    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp), verticalAlignment=Alignment.CenterVertically) {
                            OutdoorPrimary2027(primaryFr,onPrimary)
                            if(secondaryFr!=null && onSecondary!=null) Surface(onClick={ more = !more }, shape=CircleShape,
                                color=MaterialTheme.colorScheme.surface, shadowElevation=4.dp,
                                modifier=Modifier.size(48.dp).semantics { contentDescription = if (more) "Masquer : $secondaryFr" else "Plus : $secondaryFr"; role = Role.Button }.testTag("outdoor-more")) {
                                Box(contentAlignment=Alignment.Center) { Icon(if (more) OutdoorIcons2027.Minus else SportIcons.Add, null, Modifier.size(22.dp)) }
                            }
                        }
                        if(more && secondaryFr!=null && onSecondary!=null) Surface(
                            shape=RoundedCornerShape(24.dp),color=MaterialTheme.colorScheme.surface,shadowElevation=4.dp) {
                            OutlinedButton(onSecondary,Modifier.heightIn(min=48.dp).testTag("outdoor-secondary"),
                                colors=ButtonDefaults.outlinedButtonColors(containerColor=MaterialTheme.colorScheme.surface,
                                    contentColor=MaterialTheme.colorScheme.onSurface)) {Text(secondaryFr)}
                        }
                    }
                } }
                val p = probe("primary", primaryC, primaryContent)
                // Replié : le bouton rond se range contre le bord droit de la zone libre (sous le pouce), pas au milieu de la carte.
                val px = if (actionsCollapsed && secondaryFr != null && onSecondary != null) freeLeft + avail.coerceAtLeast(p.width) - p.width else freeLeft
                val pyBottom = if (collapsedColumn) locateRect!!.top - gap else primaryBase
                val r = IntRect(IntOffset(if (collapsedColumn) freeRight - p.width else px, pyBottom - p.height), androidx.compose.ui.unit.IntSize(p.width, p.height))
                val selectedPlaceFits = noticeAbove(minOf(r.top, locateRect?.top ?: baseline))?.let { fits(it) } ?: true
                if (fits(r) && selectedPlaceFits) placed["primary"] = one("primary", primaryC, primaryContent)!! to r
                else hidden += "primary"
            }
            // The selected place belongs just above the bottom action block.
            // Reserve its measured rectangle before optional GPS/zoom controls.
            bottomNotice?.let { content ->
                var r = noticeAbove(minOf(placed["primary"]?.second?.top ?: primaryBase, locateRect?.top ?: baseline))!!
                if (!fits(r) && locateRect != null) {
                    locateRect = null
                    hidden += "locate"
                    r = noticeAbove(placed["primary"]?.second?.top ?: primaryBase)!!
                }
                if (fits(r)) placed["bottom-notice"] = one("bottom-notice", bottomNoticeC, content)!! to r
                else hidden += "bottom-notice"
                locateRect?.let { r -> placed["locate"] = one("locate", loose, locateContent)!! to r }
            }
            // La précision du GPS au-dessus de « Ma position » ; si l'action principale y passe (texte agrandi), plus haut.
            gps.chipFr?.let { chip ->
                val c = Constraints(maxWidth = (freeRight - freeLeft).coerceAtLeast(0))
                val size = probe("gps", c) { OutdoorGpsChip2027(gps, chip) }
                var r = IntRect(IntOffset(freeRight - size.width, (locateRect?.top ?: baseline) - gap - size.height), androidx.compose.ui.unit.IntSize(size.width, size.height))
                placed["primary"]?.second?.let { pr -> if (r.overlaps(pr)) r = r.translate(0, pr.top - gap - r.bottom) }
                if (fits(r)) placed["gps"] = one("gps", c) { OutdoorGpsChip2027(gps, chip) }!! to r else hidden += "gps"
            }
            // 5. À droite, sous la rangée du haut : la boussole quand la carte tourne.
            var rightTop = topBlock
            if (compassShown) place("compass", loose, { p -> IntRect(IntOffset(freeRight - p.width, rightTop), androidx.compose.ui.unit.IntSize(p.width, p.height)) }) {
                OutdoorCompass2027(bearing, onResetNorth) }?.let { rightTop = it.bottom + gap }
            // 6. Le zoom, centré dans la bande libre à droite ; il se retire s'il n'y tient pas (texte agrandi, paysage).
            if (onZoomIn != null && onZoomOut != null) {
                val floor = listOfNotNull(placed["gps"]?.second?.top, placed["locate"]?.second?.top, baseline).min() - gap
                val band = floor - rightTop
                place("zoom", loose, { z -> if (band < z.height) IntRect(0, -1, 0, -1)
                    else IntRect(IntOffset(freeRight - z.width, rightTop + (band - z.height) / 2), androidx.compose.ui.unit.IntSize(z.width, z.height)) }) {
                    OutdoorZoom2027(onZoomIn, onZoomOut) }
            }
        } else {
            hidden += listOf("locate", "gps", "primary", "attribution", "compass", "zoom")
            if (bottomNotice != null) hidden += "bottom-notice"
        }

        // 7. La carte en dernier, avec la marge de caméra : ce que les commandes et le panneau ne couvrent pas.
        val endUsed = placed.filterKeys { it in setOf("locate", "zoom", "compass", "gps") }.values.minOfOrNull { it.second.left }
        val camera = with(density) {
            PaddingValues(
                start = (freeLeft).toDp(), top = topBlock.toDp(),
                end = (w - (endUsed ?: freeRight) + gap).toDp(),
                bottom = (h - minOf(baseline, placed["bottom-notice"]?.second?.top ?: baseline,
                    placed.values.minOfOrNull { it.second.top }?.takeIf { panel == null } ?: baseline)).toDp())
        }
        val mapP = subcompose("map") {
            Box(Modifier.fillMaxSize().semantics {
                // Le zoom reste accessible sans ses boutons : actions TalkBack sur la carte.
                if (onZoomIn != null && onZoomOut != null) customActions = listOf(
                    CustomAccessibilityAction("Zoomer") { onZoomIn(); true }, CustomAccessibilityAction("Dézoomer") { onZoomOut(); true })
            }) { map(Modifier.fillMaxSize(), camera) }
        }.map { it.measure(Constraints.fixed(w, h)) }
        val layout = OutdoorChromeLayout2027(
            (placed.mapValues { it.value.second } + listOfNotNull("top" to topRect, noticeRect?.let { "notice" to it }, panelRect?.let { "panel" to it }))
                .mapValues { (_, r) -> with(density) { IntRect(r.left.toDp().value.roundToInt(), r.top.toDp().value.roundToInt(), r.right.toDp().value.roundToInt(), r.bottom.toDp().value.roundToInt()) } },
            hidden, camera)
        onLayout(layout)
        layout(w, h) {
            mapP.forEach { it.place(0, 0) }
            placed.values.forEach { (p, r) -> p.place(r.left, r.top) }
            noticeP?.place(noticeRect!!.left, noticeRect.top)
            panelP?.place(panelRect!!.left, panelRect.top)
            topBar.place(topRect.left, topRect.top)
        }
    }
}

/** La rangée du haut : retour (nommé par le lieu d'où l'on vient), la recherche, les couches. */
@Composable
internal fun OutdoorTopBar2027(backLabelFr: String, onBack: () -> Unit, hintFr: String, onSearch: () -> Unit, onLayers: () -> Unit,
                               layersActiveFr: String? = null) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().testTag("outdoor-top"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RoundMapButton(SportIcons.Back, "Retour vers $backLabelFr", onBack, Modifier.testTag("outdoor-back"))
        Surface(onClick = onSearch, shape = RoundedCornerShape(28.dp), color = c.surface, shadowElevation = 4.dp,
            modifier = Modifier.weight(1f).heightIn(min = 52.dp).semantics { role = Role.Button }.testTag("outdoor-search")) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(SportIcons.Search, null, Modifier.size(22.dp), c.onSurfaceVariant)
                // Jamais un mot coupé (« Recherch-er ») ni une barre qui grandit sur la carte (texte 200 %, 360 dp) :
                // la formule la plus longue qui tient sur une ligne, sinon « Rechercher », sinon « Chercher ».
                BoxWithConstraints(Modifier.weight(1f)) {
                    val style = MaterialTheme.typography.bodyLarge
                    val shown = listOf(hintFr, "Rechercher", "Chercher").firstOrNull { lineFits(it, style, constraints.maxWidth) } ?: "Chercher"
                    Text(shown, style = style, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { contentDescription = hintFr })
                }
            }
        }
        RoundMapButton(SportIcons.Layers, "Couches de la carte" + (layersActiveFr?.let { " : $it" } ?: ""), onLayers, Modifier.testTag("outdoor-layers-button"))
    }
}

/** [text] entier tient-il sur une seule ligne de [maxWidth] px dans ce style ? */
@Composable
internal fun lineFits(text: String, style: androidx.compose.ui.text.TextStyle, maxWidth: Int): Boolean =
    androidx.compose.ui.text.rememberTextMeasurer().measure(text, style, maxLines = 1, softWrap = false).size.width <= maxWidth

/** Chaque mot de [text] tient-il sur une ligne de [maxWidth] px dans ce style ? (aucune coupure au milieu d'un mot) */
@Composable
internal fun wordsFit(text: String, style: androidx.compose.ui.text.TextStyle, maxWidth: Int): Boolean {
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    return text.split(' ').filter { it.isNotBlank() }.all { w -> measurer.measure(w, style, maxLines = 1, softWrap = false).size.width <= maxWidth }
}

/** Un bouton rond sur la carte, 48 dp, ombré, toujours nommé. */
@Composable
internal fun RoundMapButton(icon: ImageVector, descriptionFr: String, onClick: () -> Unit, modifier: Modifier = Modifier, active: Boolean = false) {
    val c = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = CircleShape, color = if (active) c.primary else c.surface, contentColor = if (active) c.onPrimary else c.onSurface,
        shadowElevation = 4.dp, modifier = modifier.size(48.dp).semantics { contentDescription = descriptionFr }) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(22.dp)) }
    }
}

/** La vue 3D en un geste : le relief se lève (caméra inclinée) ou se pose à plat. */
@Composable
internal fun OutdoorThreeDFab2027(on: Boolean, toggle: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(onClick = toggle, shape = CircleShape, color = if (on) c.primary else c.surface, contentColor = if (on) c.onPrimary else c.onSurface,
        shadowElevation = 6.dp, modifier = Modifier.size(48.dp).testTag("outdoor-3d").semantics {
            contentDescription = if (on) "Vue 3D, active : revenir à plat" else "Vue 3D du relief"; role = Role.Button
        }) {
        Box(contentAlignment = Alignment.Center) { Text("3D", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold) }
    }
}

/** « Ma position » : suit la position quand elle est active (pleine), sinon l'active. */
@Composable
internal fun OutdoorLocateFab2027(gps: OutdoorGps2027, tracking: Boolean, onLocate: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val on = tracking && gps.kind == OutdoorGps2027.Kind.FIX
    Surface(onClick = onLocate, shape = CircleShape, color = if (on) c.primary else c.surface, contentColor = if (on) c.onPrimary else c.onSurface,
        shadowElevation = 6.dp, modifier = Modifier.size(56.dp).testTag("outdoor-locate").semantics {
            contentDescription = if (on) "Ma position, suivie" else "Ma position"
            gps.chipFr?.let { stateDescription = it }
        }) {
        Box(contentAlignment = Alignment.Center) { Icon(SportIcons.Locate, null, Modifier.size(24.dp)) }
    }
}

/** La précision du GPS, en clair, au-dessus de « Ma position » ; ambre quand elle est faible. */
@Composable
internal fun OutdoorGpsChip2027(gps: OutdoorGps2027, textFr: String) {
    val c = MaterialTheme.colorScheme
    val warn = gps.poor || gps.kind == OutdoorGps2027.Kind.STALE || gps.kind == OutdoorGps2027.Kind.UNAVAILABLE
    Surface(shape = RoundedCornerShape(16.dp), color = if (warn) c.tertiaryContainer else c.surface, contentColor = if (warn) c.onTertiaryContainer else c.onSurface,
        shadowElevation = 2.dp, modifier = Modifier.testTag("outdoor-gps").semantics { liveRegion = LiveRegionMode.Polite; contentDescription = "GPS : $textFr" }) {
        Text(textFr, Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
    }
}

/** La boussole : l'aiguille nord suit l'orientation de la carte ; un toucher remet le nord en haut. */
@Composable
internal fun OutdoorCompass2027(bearing: Float, onReset: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val north = Color(0xFFD1453B)
    Surface(onClick = onReset, shape = CircleShape, color = c.surface, shadowElevation = 4.dp,
        modifier = Modifier.size(48.dp).testTag("outdoor-compass").semantics {
            contentDescription = "Boussole : carte tournée de ${((bearing % 360f + 360f) % 360f).roundToInt()}°. Toucher pour remettre le nord en haut"
        }) {
        Canvas(Modifier.fillMaxSize().padding(10.dp).rotate(-bearing)) {
            val cx = size.width / 2; val cy = size.height / 2; val r = size.minDimension / 2
            val n = Path().apply { moveTo(cx, cy - r); lineTo(cx + r * .32f, cy); lineTo(cx - r * .32f, cy); close() }
            val s = Path().apply { moveTo(cx, cy + r); lineTo(cx + r * .32f, cy); lineTo(cx - r * .32f, cy); close() }
            drawPath(n, north); drawPath(s, c.onSurfaceVariant.copy(alpha = .55f))
            drawCircle(c.surface, r * .12f, Offset(cx, cy))
        }
    }
}

/** Le zoom : deux boutons de 48 dp dans une même pilule. */
@Composable
internal fun OutdoorZoom2027(onIn: () -> Unit, onOut: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(24.dp), color = c.surface, shadowElevation = 4.dp, modifier = Modifier.width(48.dp).testTag("outdoor-zoom")) {
        Column {
            Box(Modifier.size(48.dp).clickable(onClickLabel = "Zoomer", onClick = onIn).semantics { contentDescription = "Zoomer" }.testTag("outdoor-zoom-in"),
                contentAlignment = Alignment.Center) { Icon(SportIcons.ZoomIn, null, Modifier.size(22.dp)) }
            HorizontalDivider(Modifier.padding(horizontal = 10.dp), color = c.outlineVariant)
            Box(Modifier.size(48.dp).clickable(onClickLabel = "Dézoomer", onClick = onOut).semantics { contentDescription = "Dézoomer" }.testTag("outdoor-zoom-out"),
                contentAlignment = Alignment.Center) { Icon(SportIcons.ZoomOut, null, Modifier.size(22.dp)) }
        }
    }
}

/** L'action principale de la carte seule. */
@Composable
internal fun OutdoorPrimary2027(labelFr: String, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = RoundedCornerShape(28.dp), color = c.primary, contentColor = c.onPrimary, shadowElevation = 6.dp,
        modifier = Modifier.heightIn(min = 48.dp).semantics { role = Role.Button }.testTag("outdoor-primary")) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(SportIcons.Routes, null, Modifier.size(20.dp))
            Text(labelFr, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

/**
 * Les crédits de la carte (IGN, OpenStreetMap…), lisibles sur tout fond et jamais couverts. Mention légale, pas un
 * contenu à lire : leur texte suit l'agrandissement réel, avec repli vertical quand la largeur manque.
 */
@Composable
internal fun OutdoorAttribution2027(textFr: String) {
    AttributionText(textFr,LocalDensity.current)
}

@Composable
private fun AttributionText(textFr: String, fullDensity: androidx.compose.ui.unit.Density) {
    val dark = MaterialTheme.colorScheme.background.luminance() < .2f
    val background = if (dark) Color(0xFF111312).copy(alpha = .85f) else Color(0xFFF4F5F2).copy(alpha = .9f)
    val foreground = if (dark) Color(0xFFC9CDC9) else Color(0xFF4A4F4B)
    val compact=when {
        // Recette S21+ : en fond Routes, le libellé court taisait OpenFreeMap. Avec une surcouche IGN, la ligne unique reste
        // « © IGN · © OSM » (une ligne même à 300 % de police) et OpenFreeMap figure dans le détail ⓘ.
        "OpenFreeMap" in textFr && "IGN" !in textFr -> "© OpenFreeMap · © OSM"
        "IGN" in textFr && "OpenStreetMap" in textFr -> "© IGN · © OSM"
        "OpenStreetMap" in textFr -> "© OpenStreetMap"
        "IGN" in textFr -> "© IGN · Géoplateforme"
        else -> textFr
    }
    var creditsOpen by remember {mutableStateOf(false)}
    val uri=LocalUriHandler.current
    val style=MaterialTheme.typography.labelSmall
    val measurer=androidx.compose.ui.text.rememberTextMeasurer()
    val measured=measurer.measure(compact,style=style,softWrap=false,maxLines=1)
    val rowWidth=with(LocalDensity.current) {measured.size.width.toDp()}+12.dp+48.dp
    @Composable fun CreditLabel(modifier:Modifier=Modifier,onLayout:(androidx.compose.ui.text.TextLayoutResult)->Unit={}) {
        // onTextLayout : la décision et la sémantique portent sur la mise en page réellement rendue
        // (sans lui, le nœud texte simple reconstruit sa sémantique à la largeur de contrainte).
        Text(compact,modifier.padding(horizontal=6.dp,vertical=2.dp).testTag("outdoor-attribution-label"),
            style=style,color=foreground,onTextLayout=onLayout)
    }
    @Composable fun Info(modifier:Modifier=Modifier) {
        TextButton({creditsOpen=true},modifier.sizeIn(minWidth=48.dp,minHeight=48.dp)
            .semantics {contentDescription="Afficher les crédits de la carte"}.testTag("outdoor-attribution-info"),
            contentPadding=PaddingValues(0.dp)) {Text("ⓘ",color=foreground)}
    }
    BoxWithConstraints(Modifier.clip(RoundedCornerShape(6.dp)).background(background).testTag("outdoor-attribution")) {
        // La mesure préalable n'est qu'une estimation : si le libellé réellement rendu dans la rangée
        // déborde ou passe à la ligne, repli vertical (mention légale jamais coupée).
        val fontScale=LocalDensity.current.fontScale
        var rowOverflow by remember(compact,maxWidth,fontScale,style) {mutableStateOf(false)}
        if(rowOverflow || maxWidth<rowWidth) Column {
            CreditLabel(Modifier.fillMaxWidth())
            Info(Modifier.align(Alignment.End))
        } else Row(verticalAlignment=Alignment.CenterVertically) {
            CreditLabel(Modifier.weight(1f,fill=false)) {layout ->
                if(layout.hasVisualOverflow || layout.lineCount>1)rowOverflow=true
            }
            Info()
        }
    }
    if(creditsOpen) CompositionLocalProvider(LocalDensity provides fullDensity) {
        AlertDialog(onDismissRequest={creditsOpen=false},title={Text("À propos de la carte")},
        text={Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(textFr,Modifier.fillMaxWidth())
            if("OpenStreetMap" in textFr) TextButton({uri.openUri("https://www.openstreetmap.org/copyright")}) {Text("OpenStreetMap ↗")}
            if("OpenFreeMap" in textFr) TextButton({uri.openUri("https://openfreemap.org/")}) {Text("OpenFreeMap ↗")}
            if("OpenMapTiles" in textFr) TextButton({uri.openUri("https://www.openmaptiles.org/")}) {Text("OpenMapTiles ↗")}
            if("IGN" in textFr) TextButton({uri.openUri("https://cartes.gouv.fr")}) {Text("IGN · Géoplateforme ↗")}
        }},confirmButton={TextButton({creditsOpen=false}) {Text("Fermer")}})
    }
}

/**
 * Un avis court sous la rangée du haut (autorisation, réseau) : un titre de quelques mots (trois lignes au plus, même à
 * 200 %), une action, la fermeture. L'explication longue vit derrière l'action, jamais sur la carte. À texte agrandi,
 * les boutons passent sous le titre au lieu de le réduire à une colonne de syllabes.
 */
@Composable
internal fun OutdoorNotice2027(textFr: String, actionFr: String? = null, onAction: (() -> Unit)? = null, onDismiss: (() -> Unit)? = null) {
    val c = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(16.dp), color = c.secondaryContainer, contentColor = c.onSecondaryContainer, shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth().testTag("outdoor-notice")) {
        LabelAndTrailing(Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), spacing = 4.dp, labelShare = .6f, stackedEnd = true, label = {
            Text(textFr, Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (actionFr != null && onAction != null) TextButton(onAction, Modifier.heightIn(min = 48.dp)) { Text(actionFr, maxLines = 1) }
                if (onDismiss != null) IconButton(onDismiss, Modifier.size(48.dp).semantics { contentDescription = "Fermer l'avis" }) {
                    Icon(SportIcons.Close, null, Modifier.size(18.dp))
                }
            }
        }
    }
}

/** Le panneau : une poignée (tirer, toucher, TalkBack), son en-tête, son corps défilant, ses actions fixes. */
@Composable
private fun OutdoorPanelSurface2027(p: OutdoorPanel2027, docked: Boolean, fixed: Boolean) {
    Surface(shape = if (docked) RoundedCornerShape(28.dp) else RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surface, shadowElevation = 12.dp, tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth().then(if (fixed) Modifier.fillMaxHeight() else Modifier).testTag("outdoor-sheet").semantics {
            stateDescription = when (p.state) { OutdoorSheet.PEEK -> "Panneau réduit"; OutdoorSheet.HALF -> "Panneau à moitié"; OutdoorSheet.FULL -> "Panneau déplié" }
        }) {
        Column(Modifier.fillMaxWidth()) {
            if (!docked) PanelHandle2027(p.state, p.onState, p.onDismiss)
            Column(Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(p.scrollState ?: rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = if (docked) 16.dp else 0.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                p.header(this)
                if (docked || p.state != OutdoorSheet.PEEK) p.body(this)
            }
            if ((docked || p.state != OutdoorSheet.PEEK || p.actionsWhenPeek) && p.actions != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
                Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)).testTag("outdoor-actions")) { p.actions.invoke() }
            }
        }
    }
}

@Composable
private fun PanelHandle2027(sheet: OutdoorSheet, onSheet: (OutdoorSheet) -> Unit, onDismiss: (() -> Unit)? = null) {
    var drag by remember { mutableFloatStateOf(0f) }
    val up = when (sheet) { OutdoorSheet.PEEK -> OutdoorSheet.HALF; OutdoorSheet.HALF -> OutdoorSheet.FULL; OutdoorSheet.FULL -> null }
    val down = when (sheet) { OutdoorSheet.FULL -> OutdoorSheet.HALF; OutdoorSheet.HALF -> OutdoorSheet.PEEK; OutdoorSheet.PEEK -> null }
    val threshold = with(LocalDensity.current) { 32.dp.toPx() }
    Box(Modifier.fillMaxWidth().heightIn(min = 32.dp)
        .draggable(rememberDraggableState { drag += it }, Orientation.Vertical, onDragStarted = { drag = 0f },
            // Recette du 20/11 : glisser vers le bas un panneau déjà réduit le ferme et rend la carte libre.
            onDragStopped = { v -> if (drag < -threshold || v < -800f) up?.let(onSheet)
                else if (drag > threshold || v > 800f) { if (down != null) onSheet(down) else onDismiss?.invoke() } })
        .clickable(onClickLabel = "Agrandir ou réduire") { onSheet(if (sheet == OutdoorSheet.PEEK) OutdoorSheet.HALF else OutdoorSheet.PEEK) }
        .semantics(mergeDescendants = true) {
            contentDescription = "Poignée du panneau"
            customActions = listOfNotNull(up?.let { CustomAccessibilityAction("Agrandir le panneau") { onSheet(it); true } },
                down?.let { CustomAccessibilityAction("Réduire le panneau") { onSheet(it); true } },
                onDismiss?.takeIf { down == null }?.let { CustomAccessibilityAction("Fermer le panneau") { it(); true } })
        }.testTag("outdoor-sheet-handle"), contentAlignment = Alignment.Center) {
        Box(Modifier.padding(vertical = 12.dp).size(width = 40.dp, height = 4.dp).clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .45f)))
    }
}

/** En-tête de panneau : un titre, éventuellement « Fermer ». Jamais une phrase qui décrit le panneau lui-même. */
@Composable
internal fun OutdoorPanelTitle2027(titleFr: String, onClose: (() -> Unit)?, closeFr: String = "Fermer") {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(titleFr, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        onClose?.let { close ->
            Surface(onClick = close, shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .7f),
                modifier = Modifier.size(48.dp).semantics { contentDescription = closeFr }.testTag("outdoor-panel-close")) {
                Box(contentAlignment = Alignment.Center) { Icon(SportIcons.Close, null, Modifier.size(22.dp)) }
            }
        }
    }
}

/** Une façon de se déplacer, proposée par l'hôte (Course, Marche, Vélo…). */
data class TravelChoice2027(val key: String, val labelFr: String)

/** Le point de départ : ce que l'hôte a retenu, dit en clair (« Ma position », un lieu, des coordonnées). */
data class StartChoice2027(val labelFr: String?, val onMyPosition: () -> Unit, val onPickOnMap: () -> Unit, val picking: Boolean = false)

/**
 * Le panneau « Tracer un parcours » : la forme (Boucle · A → B · Étapes), la façon de se déplacer, le départ ; puis
 * [extra] (réglages propres au mode, fournis par l'hôte) ; puis l'import GPX et les parcours enregistrés, en lignes.
 */
@Composable
internal fun OutdoorPlanBody2027(mode: RouteMode2027?, onMode: (RouteMode2027) -> Unit, travel: List<TravelChoice2027>, travelKey: String?,
                                 onTravel: (String) -> Unit, start: StartChoice2027, onImportGpx: (() -> Unit)?, onSaved: (() -> Unit)?,
                                 savedCountFr: String? = null, extra: @Composable ColumnScope.() -> Unit = {}) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        RouteModePicker2027(mode, onMode)
        if (travel.isNotEmpty()) BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Trois puces côte à côte tant que chaque mot y tient ; sinon l'une sous l'autre, jamais « Mar-che ».
            val each = (constraints.maxWidth - with(LocalDensity.current) { (16.dp * (travel.size - 1) + 32.dp * travel.size).roundToPx() }) / travel.size
            val row = travel.all { wordsFit(it.labelFr, MaterialTheme.typography.labelLarge, each) }
            val chip: @Composable (TravelChoice2027, Modifier) -> Unit = { t, m ->
                FilterChip(t.key == travelKey, { onTravel(t.key) }, label = { Text(t.labelFr) }, modifier = m.heightIn(min = 48.dp).testTag("outdoor-travel-${t.key}"))
            }
            if (row) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { travel.forEach { chip(it, Modifier.weight(1f)) } }
            else Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) { travel.forEach { chip(it, Modifier.fillMaxWidth()) } }
        }
        Column(Modifier.fillMaxWidth().testTag("outdoor-start"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Départ", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(start.labelFr ?: "Pas encore choisi", style = MaterialTheme.typography.bodyLarge,
                color = if (start.labelFr == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("outdoor-start-label"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(start.onMyPosition, Modifier.heightIn(min = 48.dp).testTag("outdoor-start-me")) {
                    Icon(SportIcons.Locate, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Ma position")
                }
                OutlinedButton(start.onPickOnMap, Modifier.heightIn(min = 48.dp).testTag("outdoor-start-map")) {
                    Text(if (start.picking) "Touche la carte…" else "Choisir sur la carte")
                }
            }
        }
        extra()
        if (onImportGpx != null || onSaved != null) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
        onSaved?.let { ListRow("", "Mes parcours enregistrés", savedCountFr ?: "Ouvrir un parcours déjà préparé", icon = SportIcons.Routes, onClick = it) }
        onImportGpx?.let { ListRow("", "Importer un fichier GPX", "Un tracé ; le fond de carte n'y est pas", icon = SportIcons.Download, onClick = it) }
    }
}

/** Un lieu trouvé par la recherche de l'hôte. */
data class PlaceResult2027(val id: String, val nameFr: String, val detailFr: String?, val distanceFr: String?, val icon: androidx.compose.ui.graphics.vector.ImageVector? = null)

/**
 * La recherche, au-dessus de la carte (plein écran) : le champ en haut, les résultats de l'hôte dessous. Elle se ferme
 * par la flèche ou le retour ; choisir un lieu la ferme et recentre la carte (côté hôte).
 */
@Composable
internal fun OutdoorSearchOverlay2027(query: String, onQuery: (String) -> Unit, results: List<PlaceResult2027>, onPick: (PlaceResult2027) -> Unit,
                                      onClose: () -> Unit, statusFr: String? = null, hintFr: String = "Rechercher un lieu") {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Surface(Modifier.fillMaxSize().testTag("outdoor-search-overlay"), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RoundMapButton(SportIcons.Back, "Fermer la recherche", onClose, Modifier.testTag("outdoor-search-close"))
                OutlinedTextField(query, { onQuery(it.take(120)) }, Modifier.weight(1f).focusRequester(focus).testTag("outdoor-search-field"),
                    singleLine = true, placeholder = { Text(hintFr) }, leadingIcon = { Icon(SportIcons.Search, null) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { results.firstOrNull()?.let(onPick) }), // V1.1 : « Rechercher » prend le premier lieu proposé.
                    shape = RoundedCornerShape(28.dp))
            }
            statusFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }) }
            LazyColumn(Modifier.fillMaxWidth().testTag("outdoor-search-results")) {
                items(results, key = { it.id }) { r ->
                    ListRow("", r.nameFr, listOfNotNull(r.detailFr, r.distanceFr).joinToString(" · ").ifEmpty { null }, icon = r.icon, onClick = { onPick(r) })
                }
            }
        }
    }
}

/** Marge de caméra la plus grande des deux (hôte qui combine son propre panneau). */
internal fun PaddingValues.bottomDp(): Dp = calculateBottomPadding()
