@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.programmesport.adaptive

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.programmesport.experience.copilot.*
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * P1 — TOUT OBJET PEUT SE QUESTIONNER (interface).
 *
 * Le geste : un **appui long** sur n'importe quel objet du Graphe de soi (ou l'action TalkBack « Demander à propos de… »)
 * ouvre la **lentille** : une feuille qui reconnaît l'objet, dit ce que l'application en sait et ce qu'elle ignore,
 * puis ouvre trois portes situées — Comprendre, Expliquer, Préparer. La première porte s'ouvre d'emblée sur la réponse
 * du moteur, en carte vivante, sans attendre aucun modèle. On peut traverser le graphe sans quitter la feuille (les objets
 * liés s'ouvrent dans la même lentille, avec un retour), confier la question au Copilote qui garde l'objet joint, ou
 * exécuter l'action préparée (qui ne fait qu'ouvrir l'écran où elle se valide).
 */
internal val LocalAsk = staticCompositionLocalOf<((SelfNode) -> Unit)?> { null }


/** Titres lisibles en grand texte : césure française plutôt qu'une coupe brute, et équilibre des lignes. */
internal fun androidx.compose.ui.text.TextStyle.readable() = copy(hyphens = androidx.compose.ui.text.style.Hyphens.Auto,
    lineBreak = androidx.compose.ui.text.style.LineBreak.Heading)

/** Une teinte par porte, prise aux univers (aucune couleur hors palette) : comprendre, expliquer, préparer. */
@Composable
internal fun kindColor(k: AskKind) = when (k) {
    AskKind.QUESTION -> universe(Universe.ASSISTANT).accent; AskKind.EXPLAIN -> universe(Universe.HEALTH).accent; AskKind.ACTION -> universe(Universe.TRAINING).accent
}

/**
 * Le geste universel. L'appui long est lu en passe initiale : il ne vole pas le toucher ordinaire de l'objet (qui reste
 * son ouverture) et, une fois reconnu, il consomme la fin du geste pour que l'objet ne s'ouvre pas en plus.
 */
internal fun Modifier.askable(
    node: SelfNode?,
    labelFr: String,
    openAction: (() -> Unit)? = null,
    askActionLabelFr: String = "Demander à propos de $labelFr",
): Modifier = composed {
    val ask = LocalAsk.current
    val haptic = LocalHapticFeedback.current
    val actions = buildList {
        openAction?.let { open -> add(CustomAccessibilityAction("Ouvrir") { open(); true }) }
        if (ask != null && node != null) add(CustomAccessibilityAction(askActionLabelFr) { ask(node); true })
    }
    var modifier = if (actions.isEmpty()) Modifier else Modifier.semantics { customActions = actions }
    if (ask != null && node != null) modifier = modifier.pointerInput(node) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                // AwaitPointerEventScope member, not the kotlinx.coroutines extension.
                val ended = this.withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    while (true) {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        val c = e.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull true
                        if (!c.pressed || c.isConsumed || (c.position - down.position).getDistance() > viewConfiguration.touchSlop) return@withTimeoutOrNull true
                    }
                    @Suppress("UNREACHABLE_CODE") true
                }
                if (ended == null) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    ask(node)
                    do { val e = awaitPointerEvent(PointerEventPass.Initial); e.changes.forEach { it.consume() } } while (e.changes.any { it.pressed })
                }
            }
        }
    modifier
}

/** Ce que la lentille demande à son hôte : naviguer, agir, confier au Copilote. Aucune de ces fonctions n'écrit. */
internal class AskHandlers(
    val act: (AskAction) -> Unit,
    val copilot: (scene: AskScene, prompt: String, card: LiveCard?) -> Unit,
)

@Composable
internal fun AskSheet(stack: List<SelfNode>, world: SelfWorld?, handlers: AskHandlers, push: (SelfNode) -> Unit, pop: () -> Unit, dismiss: () -> Unit) {
    val node = stack.lastOrNull() ?: return
    val scene = remember(node, world) { world?.let { AskComposer.scene(node, it) } }
    // User input belongs to the selected object, independently of its refreshed reading.
    val input = remember(node) { AskInput() }
    // Une mesure de santé lue n'apparaît que dans une fenêtre protégée, comme dans son écran d'origine.
    val window = LocalContext.current.healthActivity()?.window
    val privateHealth = node is SelfNode.HealthMetric && world?.healthAllowed == true
    DisposableEffect(window, privateHealth) {
        val release = if (privateHealth) HealthWindowPrivacy.acquire(window) else ({})
        onDispose { release() }
    }
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = Modifier.testTag("ask-sheet")) {
        androidx.activity.compose.BackHandler(stack.size > 1) { pop() }
        if (scene == null) {
            Text("Ouverture de tes données…", Modifier.padding(24.dp).testTag("ask-loading"))
            return@ModalBottomSheet
        }
        AskContent(scene, stack, world, handlers, push, pop, input)
    }
}

private class AskInput {
    var free by mutableStateOf("")
    var selectedIntent by mutableStateOf<String?>(null)
    var intentChosen by mutableStateOf(false)
    fun chooseIntent(id: String?) {
        selectedIntent = id
        intentChosen = true
    }
}

@Composable
private fun AskContent(scene: AskScene, stack: List<SelfNode>, world: SelfWorld?, handlers: AskHandlers, push: (SelfNode) -> Unit, pop: () -> Unit, input: AskInput) {
    val open = if (input.intentChosen) input.selectedIntent else scene.intents.firstOrNull()?.id
    val colors = MaterialTheme.colorScheme
    val motion = rememberSportMotion()
    val calculationUnknown = when (scene.node) {
        is SelfNode.Muscle, is SelfNode.Route -> scene.unknown
        is SelfNode.HealthMetric -> if (world?.healthAllowed == true) scene.unknown else emptyList()
        else -> emptyList()
    }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (stack.size > 1) {
            val previous = world?.let { AskComposer.scene(stack[stack.size - 2], it).titleFr } ?: "l'objet précédent"
            TextButton(pop, modifier = Modifier.heightIn(min = 48.dp).testTag("ask-back"), contentPadding = PaddingValues(horizontal = 0.dp)) {
                Icon(SportIcons.Back, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Revenir à $previous")
            }
        }
        // L'objet reconnu : sa famille en petit, son nom en grand, sa situation en une phrase.
        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.semantics(mergeDescendants = true) { heading() }.testTag("ask-header")) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AssistantOrb2027(Modifier.size(28.dp))
                CalmLabel(scene.natureFr)
            }
            Text(scene.titleFr, style = MaterialTheme.typography.headlineSmall.readable(), modifier = Modifier.fillMaxWidth().testTag("ask-title"))
            scene.situationFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, modifier = Modifier.testTag("ask-situation")) }
        }
        // Les trois portes d'abord : c'est ce qu'on est venu chercher. Une seule ouverte à la fois, la première d'emblée.
        scene.intents.forEach { intent ->
            val selected = open == intent.id
            Surface(onClick = { input.chooseIntent(if (selected) null else intent.id) }, shape = Calm.cardShape,
                color = if (selected) colors.surfaceContainer else colors.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().testTag("ask-intent-${intent.id}")
                    .semantics { contentDescription = "${intent.kind.labelFr} : ${intent.labelFr}" + if (selected) ", ouvert" else "" }) {
                Column(Modifier.padding(Calm.padding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        IconBadge(kindIcon(intent.kind), kindColor(intent.kind))
                        Column(Modifier.weight(1f)) {
                            Text(intent.kind.labelFr, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                            Text(intent.labelFr, style = MaterialTheme.typography.titleSmall)
                        }
                        Icon(SportIcons.ChevronDown, null, Modifier.size(22.dp).rotate(if (selected) 180f else 0f), colors.onSurfaceVariant)
                    }
                    AnimatedVisibility(selected, enter = if (motion) expandVertically(tween(220)) + fadeIn() else EnterTransition.None,
                        exit = if (motion) shrinkVertically(tween(180)) + fadeOut() else ExitTransition.None) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            LiveCardView(intent.card, push, handlers.act, showCalculation = false)
                            TextButton({ handlers.copilot(scene, intent.copilotFr, intent.card) }, modifier = Modifier.heightIn(min = 48.dp).testTag("ask-copilot-${intent.id}")) {
                                Icon(SportIcons.Assistant, null, Modifier.size(16.dp)); Spacer(Modifier.width(8.dp)); Text("Poursuivre avec le Copilote")
                            }
                        }
                    }
                }
            }
        }
        // Ce que l'application sait : une ligne par repère, sa source dessous en petit ; toucher ouvre l'objet lié.
        if (scene.known.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.testTag("ask-known")) {
            CalmLabel("Tes repères", Modifier.padding(bottom = 4.dp))
            scene.known.forEach { k ->
                val linked = k.ref != null && k.ref != scene.node
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).then(if (linked) Modifier.askOpen { push(k.ref!!) } else Modifier)
                    .padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(SportIcons.Check, null, Modifier.size(18.dp), colors.primary)
                    Column(Modifier.weight(1f)) {
                        Text(k.textFr, style = MaterialTheme.typography.bodyMedium)
                        Text(k.sourceFr, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    }
                    if (linked) CalmChevron()
                }
            }
        }
        if (scene.unknown.isNotEmpty() && calculationUnknown.isEmpty()) Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.testTag("ask-unknown")) {
            CalmLabel("À compléter", Modifier.padding(bottom = 4.dp))
            scene.unknown.forEach { u ->
                Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(SportIcons.Help, null, Modifier.size(18.dp), colors.onSurfaceVariant)
                    Text(u, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, modifier = Modifier.weight(1f))
                }
            }
        }
        if (scene.neighbours.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CalmLabel("Lié à")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                scene.neighbours.forEach { nb ->
                    AssistChip({ push(nb.node) }, { Text(nb.labelFr) }, Modifier.testTag("ask-neighbour-${nb.node.key}"), border = null,
                        colors = AssistChipDefaults.assistChipColors(containerColor = colors.surfaceContainer))
                }
            }
        }
        // Une question libre : le champ et son bouton d'envoi, comme une messagerie.
        if (scene.intents.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextField(input.free, { input.free = it }, Modifier.weight(1f).testTag("ask-free"), placeholder = { Text("Demander autre chose…") },
                shape = RoundedCornerShape(24.dp), minLines = 1, maxLines = 4,
                colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent, focusedContainerColor = colors.surfaceContainer, unfocusedContainerColor = colors.surfaceContainer))
            FilledIconButton({ handlers.copilot(scene, scene.promptPrefixFr + input.free.trim(), null) }, enabled = input.free.isNotBlank(),
                modifier = Modifier.size(52.dp).testTag("ask-free-send").semantics { contentDescription = "Demander au Copilote" }) {
                Icon(SportIcons.Send, null, Modifier.size(22.dp))
            }
        }
        Disclosure("Comment c’est calculé", "ask-calculation") {
            Text("${AskComposer.NO_MODEL_FR} Le Copilote peut commenter la réponse ; il ne recalcule aucun chiffre.")
            scene.intents.mapNotNull { it.card.calculationNote() }.distinct().forEach { Text(it) }
            calculationUnknown.forEach { Text(it) }
        }
    }
}

private fun kindIcon(k: AskKind) = when (k) { AskKind.QUESTION -> SportIcons.Help; AskKind.EXPLAIN -> SportIcons.Info; AskKind.ACTION -> SportIcons.Check }

private fun Modifier.askOpen(onClick: () -> Unit) = this.clickable(onClick = onClick)

// ── Les cartes vivantes ─────────────────────────────────────────────────────────────────────────────────────────

private val SHORT = DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH)

/** Une carte du moteur. Ses lignes mènent à leurs objets ; une carte « je ne sais pas » ne dessine rien de faux. */
@Composable
internal fun LiveCardView(card: LiveCard, open: (SelfNode) -> Unit, act: (AskAction) -> Unit, modifier: Modifier = Modifier, showCalculation: Boolean = true) {
    val colors = MaterialTheme.colorScheme
    val tag = when (card) {
        is LiveCard.Figures -> "figures"; is LiveCard.Comparison -> "comparison"; is LiveCard.Trend -> "trend"; is LiveCard.Body -> "body"
        is LiveCard.Profile -> "profile"; is LiveCard.Prepared -> "prepared"; is LiveCard.Unknown -> "unknown"
    }
    val prepared = card is LiveCard.Prepared
    val unknown = card is LiveCard.Unknown
    val action = universe(Universe.TRAINING)
    // Une carte préparée se reconnaît à sa teinte d'action et à son libellé « À confirmer » ; jamais à un cadre pointillé.
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
        .background(when { prepared -> action.tint; unknown -> colors.surfaceContainer; else -> colors.surface })
        .padding(16.dp).testTag("live-card-$tag"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CalmLabel(if (prepared) "À confirmer" else card.titleFr, color = if (prepared) action.onTint else colors.onSurfaceVariant)
        when (card) {
            is LiveCard.Figures -> FlowRow(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.semantics(mergeDescendants = true) {}) {
                card.items.forEach { f ->
                    Column {
                        // Un chiffre se lit en Barlow ; un nom (exercice, zone) reste un mot, jamais un chiffre géant.
                        val numeric = f.valueFr.length <= 9 && f.valueFr.any { it.isDigit() }
                        Text(f.valueFr, style = if (numeric) SportType.metric.copy(fontSize = 30.sp, lineHeight = 32.sp) else MaterialTheme.typography.titleMedium)
                        Text(f.labelFr, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                    }
                }
            }
            is LiveCard.Comparison -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                card.rows.forEach { b -> BarRow(b.labelFr, b.valueFr, b.fraction, b.current, b.ref?.let { r -> { open(r) } }) }
            }
            is LiveCard.Trend -> TrendView(card, open)
            is LiveCard.Body -> {
                val top = card.rows.maxOf { it.weightedSets }.coerceAtLeast(.01)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    card.rows.forEach { r -> BarRow(r.nameFr, AskComposer.num(Math.round(r.weightedSets * 10) / 10.0), (r.weightedSets / top).toFloat(), false,
                        r.ref?.let { ref -> { open(ref) } }, heat = true) }
                }
            }
            is LiveCard.Profile -> ProfileView(card)
            is LiveCard.Prepared -> {
                Text(card.titleFr, style = MaterialTheme.typography.titleMedium)
                card.changesFr.forEach { change ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(SportIcons.ChevronForward, null, Modifier.size(16.dp), colors.onSurfaceVariant)
                        Text(change, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Button({ act(card.action) }, modifier = Modifier.testTag("live-card-confirm")) { Text(card.confirmFr) }
            }
            is LiveCard.Unknown -> Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
                IconBadge(SportIcons.Help, colors.onSurfaceVariant, 40.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(card.reasonFr, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("live-card-reason"))
                    if (card.missingFr.isNotEmpty()) Text("Il manque : ${card.missingFr.joinToString(", ")}.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    if (card.remedy != null && card.remedyFr != null) TextButton({ act(card.remedy!!) }, modifier = Modifier.testTag("live-card-remedy")) { Text(card.remedyFr!!) }
                }
            }
        }
        card.sourceFr?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, modifier = Modifier.testTag("live-card-source")) }
        if (showCalculation) card.calculationNote()?.let { note ->
            Disclosure("Comment c’est calculé", "live-card-calculation") { Text(note) }
        }
    }
}

private fun LiveCard.calculationNote(): String? = when (this) {
    is LiveCard.Figures -> noteFr; is LiveCard.Comparison -> noteFr; is LiveCard.Trend -> noteFr
    is LiveCard.Body -> noteFr; is LiveCard.Profile -> noteFr; is LiveCard.Prepared -> noteFr; is LiveCard.Unknown -> null
}

@Composable
private fun BarRow(label: String, value: String, fraction: Float, current: Boolean, onClick: (() -> Unit)?, heat: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val u = universe(Universe.TODAY)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).then(if (onClick != null) Modifier.askOpen(onClick) else Modifier)
        .semantics(mergeDescendants = true) {}.padding(vertical = 2.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.weight(1f))
            Text(value, style = SportType.metric.copy(fontSize = 22.sp, lineHeight = 24.sp))
        }
        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(colors.surfaceContainerHighest)) {
            Box(Modifier.fillMaxWidth(fraction.coerceIn(.03f, 1f)).fillMaxHeight().clip(RoundedCornerShape(50)).background(
                when { heat -> universe(Universe.TRAINING).accent; current -> u.accent; else -> colors.outline }))
        }
    }
}

@Composable
private fun TrendView(card: LiveCard.Trend, open: (SelfNode) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val pts = card.points
    val lo = pts.minOf { it.value }; val hi = pts.maxOf { it.value }
    val span = (hi - lo).takeIf { it > 0 } ?: 1.0
    val line = universe(Universe.TODAY).accent
    val description = "Évolution, ${pts.size} points : " + pts.joinToString(", ") { "${SHORT.format(it.day)} ${it.valueFr}" }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.fillMaxWidth().height(120.dp).semantics { contentDescription = description }.testTag("live-card-trend-chart")) {
            val pad = 10.dp.toPx()
            fun x(i: Int) = pad + (size.width - 2 * pad) * (if (pts.size == 1) .5f else i / (pts.size - 1f))
            fun y(v: Double) = pad + (size.height - 2 * pad) * (1f - ((v - lo) / span).toFloat())
            drawLine(colors.outlineVariant, Offset(pad, size.height - pad), Offset(size.width - pad, size.height - pad), 1.dp.toPx())
            val path = Path().apply { pts.forEachIndexed { i, p -> if (i == 0) moveTo(x(i), y(p.value)) else lineTo(x(i), y(p.value)) } }
            drawPath(path, line, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
            pts.forEachIndexed { i, p -> drawCircle(if (i == pts.lastIndex) line else colors.surface, 4.5.dp.toPx(), Offset(x(i), y(p.value)))
                drawCircle(line, 4.5.dp.toPx(), Offset(x(i), y(p.value)), style = Stroke(2.dp.toPx())) }
        }
        Row(Modifier.fillMaxWidth()) {
            Text("${SHORT.format(pts.first().day)} · ${pts.first().valueFr}", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text("${SHORT.format(pts.last().day)} · ${pts.last().valueFr} ${card.unitFr}".trim(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
        if (card.lowerIsBetter) Text("Plus bas est meilleur pour cette mesure.", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        pts.last().ref?.let { r -> TextButton({ open(r) }, Modifier.heightIn(min = 48.dp)) { Text("Ouvrir le dernier point") } }
    }
}

@Composable
private fun ProfileView(card: LiveCard.Profile) {
    val colors = MaterialTheme.colorScheme
    val e = card.elevations
    val lo = e.min(); val hi = e.max(); val span = (hi - lo).takeIf { it > 0 } ?: 1.0
    val green = universe(Universe.OUTDOOR).accent
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(Modifier.fillMaxWidth().height(96.dp).semantics { contentDescription = "Relief de ${AskComposer.num(lo)} à ${AskComposer.num(hi)} m d'altitude" }) {
            fun x(i: Int) = size.width * i / (e.size - 1f)
            fun y(v: Double) = size.height * (1f - ((v - lo) / span).toFloat() * .85f)
            val area = Path().apply { moveTo(0f, size.height); e.forEachIndexed { i, v -> lineTo(x(i), y(v)) }; lineTo(size.width, size.height); close() }
            drawPath(area, green.copy(alpha = .18f))
            drawPath(Path().apply { e.forEachIndexed { i, v -> if (i == 0) moveTo(x(i), y(v)) else lineTo(x(i), y(v)) } }, green, style = Stroke(2.dp.toPx()))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Column { Text(com.programmesport.experience.timeline.LifeTimeline.distanceFr(card.distanceM), style = SportType.metric.copy(fontSize = 26.sp)); Text("distance", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant) }
            card.ascentM?.let { Column { Text("${AskComposer.num(it)} m", style = SportType.metric.copy(fontSize = 26.sp)); Text("dénivelé positif", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant) } }
            Column { Text("${AskComposer.num(lo)}–${AskComposer.num(hi)} m", style = SportType.metric.copy(fontSize = 26.sp)); Text("altitude", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant) }
        }
    }
}

/** Dans le Copilote : l'objet joint reste visible, avec sa carte et le retour à l'élément d'origine. */
internal data class AssistantOrigin(val titleFr: String, val natureFr: String, val card: LiveCard?, val back: () -> Unit)

@Composable
internal fun AssistantOriginBanner(origin: AssistantOrigin, showReturn: Boolean = true) {
    var expanded by remember(origin.titleFr) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(20.dp), color = colors.surfaceContainerLow,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().testTag("assistant-origin")) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Le nom de l'objet a sa propre ligne : à 200 %, « Gastrocnémien » ne se coupe plus en deux à côté du bouton.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CalmLabel("À propos · ${origin.natureFr}", Modifier.weight(1f))
                if (showReturn) TextButton(origin.back, modifier = Modifier.testTag("assistant-origin-back")) { Text("Revenir") }
            }
            Text(origin.titleFr, style = MaterialTheme.typography.titleMedium.readable(), modifier = Modifier.fillMaxWidth().testTag("assistant-origin-title"))
            origin.card?.let { card ->
                TextButton({ expanded = !expanded }, modifier = Modifier.testTag("assistant-origin-card-toggle")) {
                    Text(if (expanded) "Masquer les détails" else "Voir les détails : ${card.titleFr.lowercase(Locale.FRENCH)}")
                }
                if (expanded) LiveCardView(card, {}, {})
            }
        }
    }
}
