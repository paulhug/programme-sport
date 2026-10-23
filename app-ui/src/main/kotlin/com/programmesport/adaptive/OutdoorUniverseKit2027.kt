package com.programmesport.adaptive

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.programmesport.experience.outdoor.DayRole
import com.programmesport.experience.outdoor.DayStatus
import com.programmesport.experience.outdoor.ExpeditionKind
import com.programmesport.experience.outdoor.ExpeditionPhase
import com.programmesport.experience.outdoor.OfflineHint
import com.programmesport.experience.outdoor.StopKind

/*
 * Univers Outdoor 2027 — le kit des pages expéditions, relief et carnet. Une identité propre (espace, terrain,
 * manipulation) dans le thème sport : la couleur secondaire porte le PRÉVU (parcours, journées à venir), la tertiaire le
 * VÉCU (traces, journées réalisées). Les pages respirent sur des surfaces arrondies ; une page dit une chose principale,
 * le reste se déplie. Rien ici ne calcule une donnée : ces composants affichent ce qu'on leur passe.
 */

/** Le prévu (parcours, journées à venir) et le vécu (trace, journée réalisée) : deux couleurs, partout dans l'univers. */
internal object OutdoorTone {
    val planned @Composable get() = MaterialTheme.colorScheme.secondary
    val lived @Composable get() = MaterialTheme.colorScheme.tertiary
}

/** Icônes de l'univers, dessinées dans la grammaire de [SportIcons] (grille 24, trait 1,8, extrémités arrondies). */
internal object OutdoorIcons2027 {
    private fun stroked(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round, pathBuilder = block)
        }.build()

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx - r, cy); arcTo(r, r, 0f, true, true, cx + r, cy); arcTo(r, r, 0f, true, true, cx - r, cy); close()
    }

    val RotateLeft = stroked("rotate-left") { moveTo(5f, 9f); arcTo(7.5f, 7.5f, 0f, true, true, 5.5f, 15.5f); moveTo(5f, 4.5f); lineTo(5f, 9f); lineTo(9.5f, 9f) }
    val RotateRight = stroked("rotate-right") { moveTo(19f, 9f); arcTo(7.5f, 7.5f, 0f, true, false, 18.5f, 15.5f); moveTo(19f, 4.5f); lineTo(19f, 9f); lineTo(14.5f, 9f) }
    /** Relever : la vue passe au-dessus (le plan se lève). */
    val TiltRaise = stroked("tilt-raise") { moveTo(4f, 18f); lineTo(20f, 18f); moveTo(7f, 14f); lineTo(17f, 14f); moveTo(12f, 11f); lineTo(12f, 4f); moveTo(9f, 7f); lineTo(12f, 4f); lineTo(15f, 7f) }
    /** Incliner : la vue rase le terrain. */
    val TiltLower = stroked("tilt-lower") { moveTo(4f, 18f); lineTo(20f, 18f); moveTo(7f, 14f); lineTo(17f, 14f); moveTo(12f, 4f); lineTo(12f, 11f); moveTo(9f, 8f); lineTo(12f, 11f); lineTo(15f, 8f) }
    val Plus = stroked("plus") { moveTo(12f, 5f); lineTo(12f, 19f); moveTo(5f, 12f); lineTo(19f, 12f) }
    val Minus = stroked("minus") { moveTo(5f, 12f); lineTo(19f, 12f) }
    val ArrowUp = stroked("arrow-up") { moveTo(12f, 19f); lineTo(12f, 5f); moveTo(6.5f, 10.5f); lineTo(12f, 5f); lineTo(17.5f, 10.5f) }
    val Recenter = stroked("recenter") { circle(12f, 12f, 3f); moveTo(12f, 3f); lineTo(12f, 6f); moveTo(12f, 18f); lineTo(12f, 21f); moveTo(3f, 12f); lineTo(6f, 12f); moveTo(18f, 12f); lineTo(21f, 12f) }
    val Check = stroked("check") { moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7f) }
    val Mountain = stroked("mountain") { moveTo(3f, 19f); lineTo(9.5f, 7f); lineTo(13.5f, 14f); lineTo(16f, 10.5f); lineTo(21f, 19f); close() }
    val Book = stroked("book") { moveTo(12f, 6.5f); curveTo(10f, 5f, 7f, 4.5f, 4f, 5f); lineTo(4f, 18.5f); curveTo(7f, 18f, 10f, 18.5f, 12f, 20f); curveTo(14f, 18.5f, 17f, 18f, 20f, 18.5f); lineTo(20f, 5f); curveTo(17f, 4.5f, 14f, 5f, 12f, 6.5f); close(); moveTo(12f, 6.5f); lineTo(12f, 20f) }
    val Pin = stroked("pin") { moveTo(12f, 21f); curveTo(8f, 16f, 5.5f, 12.8f, 5.5f, 9.5f); arcTo(6.5f, 6.5f, 0f, false, true, 18.5f, 9.5f); curveTo(18.5f, 12.8f, 16f, 16f, 12f, 21f); close(); circle(12f, 9.5f, 2.3f) }
    val Water = stroked("water") { moveTo(12f, 3.5f); curveTo(9f, 8f, 6.5f, 11f, 6.5f, 14.5f); arcTo(5.5f, 5.5f, 0f, false, false, 17.5f, 14.5f); curveTo(17.5f, 11f, 15f, 8f, 12f, 3.5f); close() }
    val Lodging = stroked("lodging") { moveTo(4f, 11f); lineTo(12f, 4.5f); lineTo(20f, 11f); moveTo(6f, 9.5f); lineTo(6f, 19.5f); lineTo(18f, 19.5f); lineTo(18f, 9.5f); moveTo(10f, 19.5f); lineTo(10f, 14f); lineTo(14f, 14f); lineTo(14f, 19.5f) }
    val Tent = stroked("tent") { moveTo(3f, 19.5f); lineTo(12f, 5f); lineTo(21f, 19.5f); close(); moveTo(12f, 5f); lineTo(12f, 19.5f); moveTo(9.5f, 19.5f); lineTo(12f, 14f); lineTo(14.5f, 19.5f) }
    val Bag = stroked("bag") { moveTo(5.5f, 8.5f); lineTo(18.5f, 8.5f); lineTo(17.5f, 20f); lineTo(6.5f, 20f); close(); moveTo(9f, 8.5f); lineTo(9f, 7f); arcTo(3f, 3f, 0f, false, true, 15f, 7f); lineTo(15f, 8.5f) }
    val Info = stroked("info") { circle(12f, 12f, 8.5f); moveTo(12f, 11f); lineTo(12f, 16.5f); moveTo(12f, 7.8f); lineTo(12f, 8f) }
    val Rest = stroked("rest") { moveTo(4f, 17f); lineTo(20f, 17f); moveTo(4f, 17f); lineTo(4f, 9f); moveTo(20f, 17f); lineTo(20f, 12.5f); lineTo(9f, 12.5f); moveTo(9f, 12.5f); lineTo(9f, 10.5f); arcTo(1.5f, 1.5f, 0f, false, true, 10.5f, 9f); lineTo(17f, 9f); arcTo(3f, 3f, 0f, false, true, 20f, 12f); moveTo(6.5f, 11.5f); lineTo(6.5f, 11.6f) }
    val Transfer = stroked("transfer") { moveTo(4f, 9f); lineTo(19f, 9f); moveTo(15.5f, 5.5f); lineTo(19f, 9f); lineTo(15.5f, 12.5f); moveTo(20f, 15.5f); lineTo(5f, 15.5f); moveTo(8.5f, 12f); lineTo(5f, 15.5f); lineTo(8.5f, 19f) }
    val Photo = stroked("photo") { moveTo(4f, 7.5f); lineTo(8f, 7.5f); lineTo(9.5f, 5f); lineTo(14.5f, 5f); lineTo(16f, 7.5f); lineTo(20f, 7.5f); lineTo(20f, 19f); lineTo(4f, 19f); close(); circle(12f, 13f, 3.3f) }
    val Note = stroked("note") { moveTo(5.5f, 4f); lineTo(14.5f, 4f); lineTo(18.5f, 8f); lineTo(18.5f, 20f); lineTo(5.5f, 20f); close(); moveTo(8.5f, 11f); lineTo(15.5f, 11f); moveTo(8.5f, 14.5f); lineTo(15.5f, 14.5f); moveTo(8.5f, 8f); lineTo(11.5f, 8f) }
    val Trace = stroked("trace") { circle(6f, 17.5f, 2f); circle(18f, 6.5f, 2f); moveTo(7.5f, 16f); curveTo(11f, 13f, 7f, 10f, 11f, 8.5f); curveTo(13.5f, 7.6f, 14.5f, 9.5f, 16.3f, 7.6f) }
    val Lock = stroked("lock") { moveTo(6f, 10.5f); lineTo(18f, 10.5f); lineTo(18f, 20f); lineTo(6f, 20f); close(); moveTo(8.5f, 10.5f); lineTo(8.5f, 8f); arcTo(3.5f, 3.5f, 0f, false, true, 15.5f, 8f); lineTo(15.5f, 10.5f) }
    val Calendar = stroked("calendar") { moveTo(4f, 6.5f); lineTo(20f, 6.5f); lineTo(20f, 20f); lineTo(4f, 20f); close(); moveTo(4f, 10.5f); lineTo(20f, 10.5f); moveTo(8.5f, 4f); lineTo(8.5f, 8f); moveTo(15.5f, 4f); lineTo(15.5f, 8f) }
    val Wave = stroked("wave") { moveTo(3f, 9f); curveTo(5.5f, 7f, 7.5f, 7f, 9f, 9f); curveTo(10.5f, 11f, 13.5f, 11f, 15f, 9f); curveTo(16.5f, 7f, 18.5f, 7f, 21f, 9f); moveTo(3f, 15f); curveTo(5.5f, 13f, 7.5f, 13f, 9f, 15f); curveTo(10.5f, 17f, 13.5f, 17f, 15f, 15f); curveTo(16.5f, 13f, 18.5f, 13f, 21f, 15f) }
    val Teacher = stroked("teacher") { circle(9f, 8f, 3f); moveTo(3.5f, 19.5f); curveTo(3.5f, 15.5f, 6f, 13.5f, 9f, 13.5f); curveTo(12f, 13.5f, 14.5f, 15.5f, 14.5f, 19.5f); moveTo(15.5f, 9.5f); lineTo(17.5f, 11.5f); lineTo(21f, 7f) }
    val Watch = stroked("watch") { moveTo(8.5f, 6f); lineTo(9.5f, 3f); lineTo(14.5f, 3f); lineTo(15.5f, 6f); moveTo(8.5f, 18f); lineTo(9.5f, 21f); lineTo(14.5f, 21f); lineTo(15.5f, 18f); circle(12f, 12f, 6f); moveTo(12f, 9.5f); lineTo(12f, 12f); lineTo(13.8f, 13.2f) }

    fun stop(kind: StopKind) = when (kind) {
        StopKind.WATER -> Water
        StopKind.LODGING -> Lodging
        StopKind.BIVOUAC -> Tent
        StopKind.SUPPLY -> Bag
        StopKind.PRACTICAL -> Info
        StopKind.PAUSE -> Pin
    }

    fun role(role: DayRole) = when (role) {
        DayRole.STAGE -> Mountain
        DayRole.REST -> Rest
        DayRole.TRANSFER -> Transfer
    }

    fun kind(kind: ExpeditionKind) = when (kind) {
        ExpeditionKind.RANDONNEE -> Mountain
        ExpeditionKind.TREK -> Tent
        ExpeditionKind.VELO -> Transfer
    }
}

/**
 * La barre d'une page de l'univers : le retour nomme sa destination (« Journées », « Carnet »), lu en entier par
 * TalkBack ([backDescriptionFr]) ; le titre de la page est en dessous, dans la page.
 */
@Composable
internal fun UniverseTopBar(backFr: String, backDescriptionFr: String, onBack: () -> Unit, tag: String, trailing: (@Composable RowScope.() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onBack, Modifier.heightIn(min = 48.dp).testTag(tag).semantics { contentDescription = backDescriptionFr }) {
            Icon(SportIcons.Back, null, Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text(backFr, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.weight(1f))
        trailing?.invoke(this)
    }
}

/** L'en-tête d'une page : une surligne (nature, étape), le titre sans mot coupé, puis ce qui l'accompagne. */
@Composable
internal fun UniverseHeader(overlineFr: String?, titleFr: String, titleTag: String? = null, content: @Composable ColumnScope.() -> Unit = {}) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        overlineFr?.let { Text(it.uppercase(), style = MaterialTheme.typography.labelMedium, color = OutdoorTone.planned, fontWeight = FontWeight.SemiBold) }
        var m = Modifier.semantics { heading() }
        if (titleTag != null) m = m.testTag(titleTag)
        FitText(titleFr, MaterialTheme.typography.headlineMedium, m, fontWeight = FontWeight.SemiBold)
        content()
    }
}

/** Une section : titre (lu comme titre par TalkBack), compte facultatif. */
@Composable
internal fun UniverseSection(titleFr: String, countFr: String? = null, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LabelAndTrailing(label = {
            Text(titleFr, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }, trailing = {
            countFr?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        })
        content()
    }
}

/** La surface d'un objet de l'univers ; [onClick] en fait une cible entière, sans bouton « Ouvrir » répété. */
@Composable
internal fun UniverseCard(
    modifier: Modifier = Modifier,
    emphasis: Boolean = false,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    val color = if (emphasis) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
    val border = if (emphasis) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    var m = modifier.fillMaxWidth().clip(shape)
    if (onClick != null) m = m.clickable(onClickLabel = onClickLabel, role = Role.Button, onClick = onClick)
    Surface(m, shape = shape, color = color, border = border) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

/** Une puce d'état : texte et couleur, jamais la couleur seule. */
@Composable
internal fun UniversePill(textFr: String, color: Color, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Row(modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = .16f)).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        icon?.let { Icon(it, null, Modifier.size(16.dp), tint = color) }
        Text(textFr, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
internal fun phaseColor(phase: ExpeditionPhase): Color = when (phase) {
    ExpeditionPhase.PREPARATION -> OutdoorTone.planned
    ExpeditionPhase.ONGOING -> OutdoorTone.lived
    ExpeditionPhase.ENDED -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
internal fun statusColor(status: DayStatus): Color = when (status) {
    DayStatus.PLANNED -> OutdoorTone.planned
    DayStatus.STARTED, DayStatus.DONE -> OutdoorTone.lived
    DayStatus.INTERRUPTED -> MaterialTheme.colorScheme.error
    DayStatus.SKIPPED -> MaterialTheme.colorScheme.outline
}

@Composable
internal fun offlineColor(hint: OfflineHint): Color = when (hint) {
    OfflineHint.CURRENT -> OutdoorTone.planned
    OfflineHint.PRESENT -> MaterialTheme.colorScheme.onSurfaceVariant
    OfflineHint.ABSENT -> MaterialTheme.colorScheme.outline
    OfflineHint.OUTDATED, OfflineHint.FAILED -> MaterialTheme.colorScheme.error
}

/**
 * Le nœud d'une journée sur la frise : anneau creux = prévue ; disque = commencée ; disque coché = réalisée ;
 * anneau en tirets = non effectuée ; disque barré = interrompue. La forme porte l'état, la couleur le confirme.
 */
@Composable
internal fun DayNode(status: DayStatus, modifier: Modifier = Modifier) {
    val c = statusColor(status)
    val surface = MaterialTheme.colorScheme.surface
    Canvas(modifier.size(28.dp)) {
        val r = size.minDimension / 2 - 2.dp.toPx()
        val w = 2.2.dp.toPx()
        when (status) {
            DayStatus.PLANNED -> drawCircle(c, r, style = Stroke(w))
            DayStatus.SKIPPED -> drawCircle(c, r, style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f))))
            DayStatus.STARTED -> { drawCircle(c.copy(alpha = .25f), r); drawCircle(c, r * .55f) }
            DayStatus.DONE -> {
                drawCircle(c, r)
                val s = r * .9f
                drawLine(surface, Offset(center.x - s * .5f, center.y), Offset(center.x - s * .1f, center.y + s * .4f), w, StrokeCap.Round)
                drawLine(surface, Offset(center.x - s * .1f, center.y + s * .4f), Offset(center.x + s * .55f, center.y - s * .4f), w, StrokeCap.Round)
            }
            DayStatus.INTERRUPTED -> { drawCircle(c, r); drawLine(surface, Offset(center.x - r * .5f, center.y), Offset(center.x + r * .5f, center.y), w, StrokeCap.Round) }
        }
    }
}

/** La bande d'une expédition : un segment par journée, dans l'ordre ; lue comme les comptes ([descriptionFr]). */
@Composable
internal fun DayStrip(statuses: List<DayStatus>, descriptionFr: String, modifier: Modifier = Modifier) {
    val colors = statuses.map { statusColor(it) }
    val empty = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier.fillMaxWidth().height(8.dp).semantics { contentDescription = descriptionFr }) {
        if (statuses.isEmpty()) return@Canvas
        val gap = 3.dp.toPx()
        val w = (size.width - gap * (statuses.size - 1)) / statuses.size
        statuses.forEachIndexed { i, s ->
            val x = i * (w + gap)
            val color = when (s) { DayStatus.PLANNED -> empty; DayStatus.SKIPPED -> empty.copy(alpha = .5f); else -> colors[i] }
            drawRoundRect(color, Offset(x, 0f), androidx.compose.ui.geometry.Size(w, size.height), androidx.compose.ui.geometry.CornerRadius(size.height / 2))
        }
    }
}

/**
 * Un bloc qui se déplie : l'information secondaire reste à un geste (TalkBack lit « déplié » ou « replié »). Le
 * mouvement suit l'ouverture ; mouvement réduit : apparition immédiate.
 */
@Composable
internal fun Disclosure(
    titleFr: String,
    tag: String,
    initiallyOpen: Boolean = false,
    detailFr: String? = null,
    icon: ImageVector? = null,
    /** Ouverture tenue par l'hôte (une autre page peut demander de l'ouvrir) ; null : l'état est propre au bloc. */
    openState: MutableState<Boolean>? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val own = rememberSaveable(tag) { mutableStateOf(initiallyOpen) }
    var open by (openState ?: own)
    val motion = rememberForegroundMotion()
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).heightIn(min = 52.dp)
                .toggleable(open, role = Role.Button) { open = it }
                .semantics { stateDescription = if (open) "déplié" else "replié" }
                .testTag(tag).padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            icon?.let { Icon(it, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            Column(Modifier.weight(1f)) {
                Text(titleFr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                detailFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Icon(SportIcons.ChevronDown, null, Modifier.size(22.dp).rotate(if (open) 180f else 0f), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AnimatedVisibility(open,
            enter = if (motion) expandVertically(tween(220)) + fadeIn(tween(180)) else EnterTransition.None,
            exit = if (motion) shrinkVertically(tween(180)) + fadeOut(tween(120)) else ExitTransition.None) {
            Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
        }
    }
}

/** Une ligne de fait : icône, phrase telle que reçue. */
@Composable
internal fun FactLine(icon: ImageVector?, textFr: String, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    strong: Boolean = false) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (icon != null) Icon(icon, null, Modifier.padding(top = 1.dp).size(20.dp), tint = tint) else Spacer(Modifier.width(20.dp))
        Text(textFr, Modifier.weight(1f), style = if (strong) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
            fontWeight = if (strong) FontWeight.Medium else null)
    }
}

/** Une petite note de garantie, discrète mais lisible (provenance, limite) : jamais retirée, seulement posée plus bas. */
@Composable
internal fun QuietNote(textFr: String, modifier: Modifier = Modifier) {
    Text(textFr, modifier, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Un bouton-icône de 48 dp, toujours nommé ; [descriptionFr] est la phrase lue (« Tourner à gauche »). */
@Composable
internal fun UniverseIconButton(icon: ImageVector, descriptionFr: String, tag: String, enabled: Boolean = true, onClick: () -> Unit) {
    FilledTonalIconButton(onClick, Modifier.size(48.dp).testTag(tag).semantics { contentDescription = descriptionFr }, enabled = enabled,
        colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest)) {
        Icon(icon, null, Modifier.size(22.dp))
    }
}

/** Un choix parmi quelques tuiles (nature d'expédition, vue 2D/3D) : sélection lue, cible entière. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> ChoiceTiles(options: List<T>, selected: T, label: (T) -> String, tag: (T) -> String, icon: ((T) -> ImageVector)? = null,
    enabled: (T) -> Boolean = { true }, onSelect: (T) -> Unit) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o ->
            val on = o == selected
            val ok = enabled(o)
            val shape = RoundedCornerShape(16.dp)
            Row(
                Modifier.widthIn(min = 96.dp).heightIn(min = 48.dp).clip(shape)
                    .background(if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow)
                    .border(1.dp, if (on) OutdoorTone.planned else MaterialTheme.colorScheme.outlineVariant, shape)
                    .selectable(on, ok, Role.RadioButton) { onSelect(o) }.testTag(tag(o)).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val tint = if (!ok) MaterialTheme.colorScheme.outline else if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                icon?.let { Icon(it(o), null, Modifier.size(20.dp), tint = tint) }
                Text(label(o), style = MaterialTheme.typography.labelLarge, color = tint, fontWeight = if (on) FontWeight.SemiBold else null)
            }
        }
    }
}

/** Une écriture interrompue : la phrase, et relire ce qui est conservé. La couleur d'erreur est méritée ici. */
@Composable
internal fun UniverseError(textFr: String, onRetry: () -> Unit) {
    Surface(Modifier.fillMaxWidth().semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite },
        shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.errorContainer) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(textFr, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.testTag("ou-error"))
            OutlinedButton(onRetry, Modifier.heightIn(min = 48.dp)) { Text("Relire les données conservées") }
        }
    }
}

/** Un nombre borné, à saisir ou à ajuster d'un pas ; le champ garde son tag pour les parcours qui le tapent. */
@Composable
internal fun Stepper(valueFr: String, onValue: (String) -> Unit, labelFr: String, tag: String, range: IntRange) {
    val n = valueFr.toIntOrNull()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        UniverseIconButton(OutdoorIcons2027.Minus, "Une journée de moins", "$tag-less", enabled = n != null && n > range.first) { onValue(((n ?: range.first) - 1).coerceIn(range).toString()) }
        androidx.compose.material3.OutlinedTextField(valueFr, { onValue(it.filter(Char::isDigit).take(3)) }, Modifier.width(120.dp).testTag(tag),
            label = { Text(labelFr) }, singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
        UniverseIconButton(OutdoorIcons2027.Plus, "Une journée de plus", "$tag-more", enabled = n == null || n < range.last) { onValue(((n ?: (range.first - 1)) + 1).coerceIn(range).toString()) }
    }
}

/** Un repère « prévu » / « vécu » pour les dessins de tracé : un trait et son mot. */
@Composable
internal fun TraceLegend(items: List<Pair<String, Color>>) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        items.forEach { (label, color) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.width(18.dp).height(4.dp).clip(CircleShape).background(color))
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
