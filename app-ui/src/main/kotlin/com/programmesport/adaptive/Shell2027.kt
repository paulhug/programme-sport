package com.programmesport.adaptive

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * Coque 2027 — « nouvelle civilisation » (refonte du 26/10/2026, carte blanche du propriétaire).
 *
 * Ce qui a changé et pourquoi :
 * - **Quatre espaces et un orbe.** Ce qu'on fait le plus dans une application d'entraînement, c'est lancer ou reprendre
 *   sa séance : ce geste quitte le fond d'une page et devient l'orbe central du dock, toujours à portée de pouce.
 *   Autour : Jour (la synthèse), Entraîner (séances, programmes, exercices), Explorer (la carte et le terrain), Corps
 *   (santé et progrès).
 * - **L'Assistant devient une étincelle** en haut de l'écran : une conversation s'ouvre de partout, sans occuper une
 *   place de destination qu'on visite moins que les autres.
 * - **Une lumière par espace.** Derrière chaque page, une lueur ambiante dans la couleur de l'univers glisse d'un espace
 *   à l'autre et respire doucement ; elle s'arrête si les animations sont réduites.
 * - **Tout se touche.** Cartes et tuiles s'enfoncent sous le doigt et rebondissent (ressort), le dock suit avec un
 *   indicateur qui glisse ; une vibration discrète accompagne le changement d'espace.
 */

/** Un espace du dock : l'identifiant de navigation de l'application, son nom, son icône, son univers et l'étiquette de test. */
data class Space2027(val id: Int, val labelFr: String, val icon: ImageVector, val world: Universe, val tag: String)

/** L'état de l'orbe : lancer la prochaine séance, ou reprendre celle qui est en cours (avancement 0–1). */
sealed interface OrbState {
    data object Start : OrbState
    data class Resume(val fraction: Float, val labelFr: String) : OrbState
}

@Composable
internal fun Dock2027(spaces: List<Space2027>, selected: Int, select: (Int) -> Unit, orb: OrbState, onOrb: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val haptics = LocalSportHaptics.current
    val motion = rememberSportMotion()
    val large = LocalDensity.current.fontScale >= 1.3f
    val half = spaces.size / 2
    BoxWithConstraints(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp), contentAlignment = Alignment.BottomCenter) {
        // Texte agrandi ou écran étroit : deux rangées de deux espaces, aucun nom coupé ; l'orbe reste au-dessus, au centre.
        val grid = large || maxWidth < 330.dp
        Surface(Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(top = 18.dp).testTag("primary-navigation"),
            shape = RoundedCornerShape(30.dp), color = colors.surfaceContainerLow.copy(alpha = .96f), shadowElevation = 14.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant.copy(alpha = .5f))) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp).padding(top = if (grid) 16.dp else 0.dp).selectableGroup()) {
                val rows = if (grid) spaces.chunked(2) else listOf(spaces)
                rows.forEach { row ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
                        row.forEachIndexed { i, space ->
                            if (!grid && i == half) Spacer(Modifier.width(72.dp))
                            DockItem(space, selected == space.id, motion, large, Modifier.weight(1f)) {
                                if (selected != space.id && haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                select(space.id)
                            }
                        }
                    }
                }
            }
        }
        Orb(orb, motion, Modifier.align(Alignment.TopCenter)) {
            if (haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onOrb()
        }
    }
}

@Composable
private fun DockItem(space: Space2027, active: Boolean, motion: Boolean, large: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val world = universe(space.world)
    val emphasis by animateFloatAsState(if (active) 1f else 0f, if (motion) spring(dampingRatio = .7f, stiffness = 400f) else snap(), label = "dock-emphasis")
    val tint by animateColorAsState(if (active) world.accent else colors.onSurfaceVariant, if (motion) tween(260) else snap(), label = "dock-tint")
    Column(modifier.fillMaxHeight().heightIn(min = 56.dp).clip(RoundedCornerShape(22.dp))
        .background(world.tint.copy(alpha = emphasis * .9f))
        .selectable(active, role = Role.Tab, onClick = onClick)
        .semantics { contentDescription = space.labelFr }.testTag("nav-${space.tag}")
        .padding(horizontal = 2.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
        Icon(space.icon, null, Modifier.size(24.dp).graphicsLayer { val s = 1f + .1f * emphasis; scaleX = s; scaleY = s; translationY = -2.dp.toPx() * emphasis }, tint)
        Text(space.labelFr, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 13.sp, letterSpacing = 0.sp),
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, textAlign = TextAlign.Center, maxLines = if (large) 2 else 1,
            softWrap = large, color = if (active) world.onTint else colors.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().testTag("nav-label-${space.tag}"))
    }
}

/**
 * L'orbe : la séance au centre de l'application. Sans séance en cours, il lance la prochaine (son dégradé braise tourne
 * lentement, comme une flamme) ; pendant une séance, un anneau blanc dit son avancement et le toucher la reprend.
 */
@Composable
private fun Orb(state: OrbState, motion: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val u = universe(Universe.TRAINING)
    val spin = rememberInfiniteTransition(label = "orb")
    val angle by if (motion) spin.animateFloat(0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "orb-angle")
        else remember { mutableFloatStateOf(0f) }
    val breath by if (motion) spin.animateFloat(.92f, 1f, infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "orb-breath")
        else remember { mutableFloatStateOf(1f) }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) .9f else 1f, if (motion) spring(dampingRatio = .45f, stiffness = 600f) else snap(), label = "orb-press")
    val description = when (state) { OrbState.Start -> "Lancer la prochaine séance"; is OrbState.Resume -> "Reprendre la séance en cours, ${state.labelFr}" }
    Box(modifier.size(68.dp).graphicsLayer { scaleX = press; scaleY = press }
        .drawBehind {
            // Halo : la lumière de la braise, qui respire.
            drawCircle(Brush.radialGradient(listOf(u.hero[1].copy(alpha = .45f), Color.Transparent), radius = size.minDimension * .95f * breath),
                radius = size.minDimension * .95f * breath)
        }
        .shadow(10.dp, CircleShape).clip(CircleShape)
        .drawBehind { rotate(angle) { drawCircle(Brush.sweepGradient(u.hero + u.hero.first())) } }
        .clickable(interactionSource = source, indication = null, onClick = onClick)
        .semantics { contentDescription = description; role = Role.Button }.testTag("dock-orb"),
        contentAlignment = Alignment.Center) {
        when (state) {
            OrbState.Start -> Canvas(Modifier.size(24.dp)) {
                val p = androidx.compose.ui.graphics.Path().apply {
                    moveTo(size.width * .28f, size.height * .14f); lineTo(size.width * .88f, size.height * .5f); lineTo(size.width * .28f, size.height * .86f); close()
                }
                drawPath(p, Color.White)
            }
            is OrbState.Resume -> {
                Canvas(Modifier.matchParentSize().padding(6.dp)) {
                    val s = 4.dp.toPx()
                    drawCircle(Color.White.copy(alpha = .3f), style = Stroke(s))
                    drawArc(Color.White, -90f, 360f * state.fraction.coerceIn(0f, 1f), false, style = Stroke(s, cap = StrokeCap.Round),
                        topLeft = Offset(s / 2, s / 2), size = androidx.compose.ui.geometry.Size(size.width - s, size.height - s))
                }
                Canvas(Modifier.size(18.dp)) {
                    val w = size.width * .3f
                    drawRoundRect(Color.White, Offset(0f, 0f), androidx.compose.ui.geometry.Size(w, size.height), androidx.compose.ui.geometry.CornerRadius(3f))
                    drawRoundRect(Color.White, Offset(size.width - w, 0f), androidx.compose.ui.geometry.Size(w, size.height), androidx.compose.ui.geometry.CornerRadius(3f))
                }
            }
        }
    }
}

/** L'étincelle de l'Assistant, en haut de l'écran : une conversation à portée de partout. */
@Composable
internal fun AssistantSpark(onClick: () -> Unit) {
    val u = universe(Universe.ASSISTANT)
    Surface(onClick = onClick, shape = RoundedCornerShape(50), color = Color.Transparent,
        modifier = Modifier.heightIn(min = 40.dp).pressScale().semantics { contentDescription = "Assistant" }.testTag("nav-assistant")) {
        Row(Modifier.background(u.brush).padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(SportIcons.Assistant, null, Modifier.size(18.dp), u.onHero)
            Text("Assistant", style = MaterialTheme.typography.labelLarge, color = u.onHero, fontWeight = FontWeight.SemiBold)
        }
    }
}

/**
 * La lueur ambiante d'un espace : deux nappes de la couleur de l'univers en haut de la page, qui dérivent lentement.
 * Elle passe d'un univers à l'autre en fondu ; immobile quand les animations sont réduites.
 */
@Composable
internal fun AmbientBackdrop(world: Universe, modifier: Modifier = Modifier) {
    val u = universe(world)
    val dark = MaterialTheme.colorScheme.background.let { it.red + it.green + it.blue < 1f }
    val a by animateColorAsState(u.hero[0], tween(700), label = "ambient-a")
    val b by animateColorAsState(u.hero[2], tween(700), label = "ambient-b")
    val motion = rememberSportMotion()
    val drift = rememberInfiniteTransition(label = "ambient")
    val t by if (motion) drift.animateFloat(0f, 1f, infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Reverse), label = "ambient-t")
        else remember { mutableFloatStateOf(.5f) }
    val alpha = if (dark) .34f else .20f
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val c1 = Offset(w * (.15f + .25f * t), size.height * .02f)
        val c2 = Offset(w * (.95f - .25f * t), size.height * .12f)
        val r = w * .95f
        drawCircle(Brush.radialGradient(listOf(a.copy(alpha = alpha), Color.Transparent), c1, r), r, c1)
        drawCircle(Brush.radialGradient(listOf(b.copy(alpha = alpha * .9f), Color.Transparent), c2, r * .85f), r * .85f, c2)
    }
}

/** Sous-onglets d'un espace, en haut de la page (Entraîner : Séances · Programmes · Exercices). */
@Composable
internal fun SpaceTabs(world: Universe, items: List<Pair<String, String>>, selected: String, select: (String) -> Unit) {
    val u = universe(world)
    val motion = rememberSportMotion()
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.pageMargin, vertical = 6.dp).clip(RoundedCornerShape(50))
        .background(colors.surfaceContainerHigh.copy(alpha = .7f)).padding(4.dp).selectableGroup().testTag("space-tabs"),
        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        items.forEach { (key, label) ->
            val active = key == selected
            val fill by animateColorAsState(if (active) u.accent else Color.Transparent, if (motion) tween(240) else snap(), label = "space-tab")
            val ink by animateColorAsState(if (active) u.onAccent else colors.onSurfaceVariant, if (motion) tween(240) else snap(), label = "space-tab-ink")
            Box(Modifier.weight(1f).heightIn(min = 40.dp).clip(RoundedCornerShape(50)).background(fill)
                .selectable(active, role = Role.Tab) { if (!active) select(key) }.testTag("space-tab-$key"),
                contentAlignment = Alignment.Center) {
                // Aucun mot coupé en grand texte : le libellé rétrécit plutôt que de casser « Séance|s ».
                Box(Modifier.padding(horizontal = 6.dp, vertical = 8.dp)) {
                    FitText(label, MaterialTheme.typography.labelLarge, color = ink, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, minScale = .4f)
                }
            }
        }
    }
}

/** Un objet touchable s'enfonce sous le doigt et rebondit en le relâchant (ressort) ; immobile si les animations sont réduites. */
internal fun Modifier.pressScale(): Modifier = composed {
    val motion = rememberSportMotion()
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) .96f else 1f, if (motion) spring(dampingRatio = .5f, stiffness = 700f) else snap(), label = "press")
    this.graphicsLayer { scaleX = scale; scaleY = scale }.pointerInputPress { pressed = it }
}

private fun Modifier.pointerInputPress(onPress: (Boolean) -> Unit): Modifier = this.pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val e = awaitPointerEvent(PointerEventPass.Initial)
            onPress(e.changes.any { it.pressed })
        }
    }
}
