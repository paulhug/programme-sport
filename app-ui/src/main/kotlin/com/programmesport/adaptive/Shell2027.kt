package com.programmesport.adaptive

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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

/** Une action rapide du menu radial de l'orbe (appui long) ; aussi offerte à TalkBack comme action personnalisée. */
data class QuickAction2027(val labelFr: String, val icon: ImageVector, val tag: String, val run: () -> Unit)

/** L'état de l'orbe : lancer la prochaine séance, ou reprendre celle qui est en cours (avancement 0–1). */
sealed interface OrbState {
    data object Start : OrbState
    data class Resume(val fraction: Float, val labelFr: String) : OrbState
}

@Composable
internal fun Dock2027(spaces: List<Space2027>, selected: Int, select: (Int) -> Unit, orb: OrbState, onOrb: () -> Unit,
    quick: List<QuickAction2027> = emptyList(), intent: com.programmesport.experience.copilot.OrbIntent? = null) {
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
        Orb(orb, motion, Modifier.align(Alignment.TopCenter), quick, intent, onLong = { if (haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress) }) {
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
private fun Orb(state: OrbState, motion: Boolean, modifier: Modifier, quick: List<QuickAction2027> = emptyList(),
    intent: com.programmesport.experience.copilot.OrbIntent? = null, onLong: () -> Unit = {}, onClick: () -> Unit) {
    // L'orbe incarné (P2) et l'orbe-humeur (§8.2) : son halo dit ce qui est réellement prêt. Braise = une séance proposée
    // ou prévue aujourd'hui ; sarcelle = jour de repos (orbe et halo de l'univers Corps) ;
    // ambre = une décision attend ; indigo = l'Assistant rédige ; voile pâle = le moteur prépare (rien ne s'exécute) ;
    // halo bas = rien n'attend. Le geste ne dépend jamais d'un calcul lent : il reste immédiat.
    val mood = intent?.mood
    var radial by remember { mutableStateOf(false) }
    // Repos : l'orbe prend la sarcelle de l'univers Corps ; sinon la braise d'Entraîner.
    val u = universe(if (state is OrbState.Start && mood == com.programmesport.experience.copilot.OrbMood.REST) Universe.HEALTH else Universe.TRAINING)
    val spin = rememberInfiniteTransition(label = "orb")
    val angle by if (motion) spin.animateFloat(0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "orb-angle")
        else remember { mutableFloatStateOf(0f) }
    // Une décision attend : le halo pulse plus ample (le losange et la description le disent aussi, sans mouvement).
    val breath by if (motion) spin.animateFloat(if (mood == com.programmesport.experience.copilot.OrbMood.DECISION) .78f else .92f, 1f, infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "orb-breath")
        else remember { mutableFloatStateOf(1f) }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) .9f else 1f, if (motion) spring(dampingRatio = .45f, stiffness = 600f) else snap(), label = "orb-press")
    val description = when (state) {
        OrbState.Start -> intent?.let { i -> listOfNotNull(i.labelFr, i.mood.descriptionFr.takeIf { i.mood != com.programmesport.experience.copilot.OrbMood.QUIET }, i.detailFr).distinct().joinToString(". ") }
            ?: "Lancer la prochaine séance"
        is OrbState.Resume -> "Reprendre la séance en cours, ${state.labelFr}"
    }
    val halo = when (mood) {
        com.programmesport.experience.copilot.OrbMood.DECISION -> Color(0xFFFF9446)
        com.programmesport.experience.copilot.OrbMood.RECOMMENDATION -> Color(0xFFFF5A3F)
        com.programmesport.experience.copilot.OrbMood.REST -> Universes.palette(Universe.HEALTH, true).accent
        com.programmesport.experience.copilot.OrbMood.GENERATING -> Color(0xFF6B5BFF)
        com.programmesport.experience.copilot.OrbMood.PREPARING -> Color.White
        else -> u.hero[1]
    }
    val primaryOrb = MaterialTheme.colorScheme.primary
    val haloAlpha = .5f * when (mood) { com.programmesport.experience.copilot.OrbMood.QUIET -> .22f; com.programmesport.experience.copilot.OrbMood.PREPARING -> .18f; null, com.programmesport.experience.copilot.OrbMood.LIVE -> .45f; else -> .6f }
    Box(modifier.size(68.dp).graphicsLayer { scaleX = press; scaleY = press }
        .drawBehind {
            // Halo : la lumière de la braise, qui respire.
            drawCircle(Brush.radialGradient(listOf(halo.copy(alpha = haloAlpha), Color.Transparent), radius = size.minDimension * .95f * breath),
                radius = size.minDimension * .95f * breath)
        }
        .shadow(10.dp, CircleShape).clip(CircleShape)
        // Peau 2026-11 : un disque plein de la couleur d'action, sans dégradé tournant.
        .drawBehind { drawCircle(primaryOrb) }
        .combinedClickable(interactionSource = source, indication = null, onLongClickLabel = if (quick.isNotEmpty()) "Actions rapides" else null,
            onLongClick = if (quick.isNotEmpty()) ({ onLong(); radial = true }) else null, onClick = onClick)
        .semantics {
            contentDescription = description; role = Role.Button
            if (quick.isNotEmpty()) customActions = quick.map { a -> CustomAccessibilityAction(a.labelFr) { a.run(); true } }
        }.testTag("dock-orb").then(if (mood != null) Modifier.semantics { stateDescription = mood.descriptionFr } else Modifier),
        contentAlignment = Alignment.Center) {
        if (radial) androidx.compose.ui.window.Popup(alignment = Alignment.Center, onDismissRequest = { radial = false },
            properties = androidx.compose.ui.window.PopupProperties(focusable = true)) {
            RadialMenu(quick, motion) { a -> radial = false; a.run() }
        }
        when {
            state is OrbState.Start && mood == com.programmesport.experience.copilot.OrbMood.GENERATING ->
                AssistantOrb2027(Modifier.size(34.dp).testTag("dock-orb-generating"), thinking = true)
            state is OrbState.Start && mood == com.programmesport.experience.copilot.OrbMood.DECISION -> Canvas(Modifier.size(22.dp).testTag("dock-orb-decision")) {
                val p = androidx.compose.ui.graphics.Path().apply {
                    moveTo(size.width / 2, 0f); lineTo(size.width, size.height / 2); lineTo(size.width / 2, size.height); lineTo(0f, size.height / 2); close()
                }
                drawPath(p, Color.White)
            }
            state is OrbState.Start && mood == com.programmesport.experience.copilot.OrbMood.REST -> Canvas(Modifier.size(22.dp).testTag("dock-orb-rest")) {
                // Un croissant : le repos, sans flèche ni appel à l'action.
                val r = size.minDimension / 2
                val moon = androidx.compose.ui.graphics.Path().apply { addOval(androidx.compose.ui.geometry.Rect(center, r)) }
                val bite = androidx.compose.ui.graphics.Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset(center.x + r * .45f, center.y - r * .25f), r * .85f)) }
                drawPath(androidx.compose.ui.graphics.Path.combine(androidx.compose.ui.graphics.PathOperation.Difference, moon, bite), Color.White)
            }
            state is OrbState.Start -> Canvas(Modifier.size(24.dp)) {
                val p = androidx.compose.ui.graphics.Path().apply {
                    moveTo(size.width * .28f, size.height * .14f); lineTo(size.width * .88f, size.height * .5f); lineTo(size.width * .28f, size.height * .86f); close()
                }
                drawPath(p, Color.White)
                // Une proposition prête : un anneau d'or ; une préparation : un anneau pointillé, sans avancement.
                if (mood == com.programmesport.experience.copilot.OrbMood.RECOMMENDATION)
                    drawCircle(Color(0xFFE9B865), size.minDimension * .95f, style = Stroke(2.dp.toPx()))
                if (mood == com.programmesport.experience.copilot.OrbMood.PREPARING)
                    drawCircle(Color.White.copy(alpha = .7f), size.minDimension * .95f,
                        style = Stroke(1.5.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 6f))))
            }
            state is OrbState.Resume -> {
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

/** Les actions de l'orbe gardent leur place et leur texte, même avec une grande police. */
@Composable
internal fun RadialMenu(quick: List<QuickAction2027>, motion: Boolean, pick: (QuickAction2027) -> Unit) {
    val u = universe(Universe.TRAINING)
    val halo = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(Unit) { if (motion) halo.animateTo(1f, tween(260)) }
    Box(Modifier.widthIn(max = 400.dp).fillMaxWidth().testTag("orb-radial"), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val r = size.minDimension / 2 * halo.value
            if (r.isFinite() && r > 0f) {
                drawCircle(Brush.radialGradient(listOf(u.hero[1].copy(alpha = .38f), u.hero[2].copy(alpha = .12f), Color.Transparent), center, r), r, center)
            }
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            quick.chunked(2).forEachIndexed { rowIndex, row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEachIndexed { columnIndex, a ->
                        val i = rowIndex * 2 + columnIndex
                        val k = remember { Animatable(if (motion) 0f else 1f) }
                        LaunchedEffect(Unit) {
                            if (motion) { kotlinx.coroutines.delay(40L * i); k.animateTo(1f, tween(220)) }
                        }
                        Surface(onClick = { pick(a) }, shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shadowElevation = 8.dp,
                            modifier = Modifier.weight(1f).graphicsLayer { alpha = k.value.coerceIn(0f, 1f) }
                                .semantics { contentDescription = a.labelFr }.testTag("orb-quick-${a.tag}")) {
                            Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.size(58.dp).clip(CircleShape)
                                    .background(if (i == 0) u.brush else Brush.linearGradient(listOf(u.tint, u.tint))),
                                    contentAlignment = Alignment.Center) {
                                    Icon(a.icon, null, Modifier.size(24.dp), if (i == 0) u.onHero else u.onTint)
                                }
                                Text(a.labelFr, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** L'étincelle de l'Assistant, en haut de l'écran : une conversation à portée de partout. */
@Composable
internal fun AssistantSpark(onClick: () -> Unit) {
    // Peau 2026-11 : une pastille sobre, sans dégradé ; l'étincelle garde la couleur d'action.
    val c = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = RoundedCornerShape(50), color = c.surfaceContainerHigh,
        modifier = Modifier.heightIn(min = 40.dp).pressScale().semantics { contentDescription = "Assistant" }.testTag("nav-assistant")) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(SportIcons.Assistant, null, Modifier.size(18.dp), c.primary)
            Text("Assistant", style = MaterialTheme.typography.labelLarge, color = c.onSurface, fontWeight = FontWeight.SemiBold)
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
    val motion = rememberSportMotion()
    // Jour : la lueur suit le ciel du moment, avec les seules teintes de la bible (aurore, braise d'Entraîner, aurore
    // sombre). Un réveil par changement de moment, pas de ticker ; ailleurs, la lueur de l'espace.
    val sky = if (world == Universe.TODAY) rememberSkyMoment() else null
    val (skyA, skyB) = sky?.let { skyColors(it, dark) } ?: (u.hero[0] to u.hero[2])
    val a by animateColorAsState(skyA, if (motion) tween(700) else snap(), label = "ambient-a")
    val b by animateColorAsState(skyB, if (motion) tween(700) else snap(), label = "ambient-b")
    val drift = rememberInfiniteTransition(label = "ambient")
    val t by if (motion) drift.animateFloat(0f, 1f, infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Reverse), label = "ambient-t")
        else remember { mutableFloatStateOf(.5f) }
    val alpha = (if (dark) .34f else .20f) * if (sky == com.programmesport.experience.today.SkyMoment.NIGHT) .75f else 1f
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val c1 = Offset(w * (.15f + .25f * t), size.height * .02f)
        val c2 = Offset(w * (.95f - .25f * t), size.height * .12f)
        val r = w * .95f
        drawCircle(Brush.radialGradient(listOf(a.copy(alpha = alpha), Color.Transparent), c1, r), r, c1)
        drawCircle(Brush.radialGradient(listOf(b.copy(alpha = alpha * .9f), Color.Transparent), c2, r * .85f), r * .85f, c2)
    }
}

@Composable
private fun rememberSkyMoment(): com.programmesport.experience.today.SkyMoment {
    var now by remember { mutableStateOf(java.time.LocalTime.now()) }
    LaunchedEffect(now) {
        kotlinx.coroutines.delay(com.programmesport.experience.today.SkyMoment.millisUntilNext(now) + 1_000)
        now = java.time.LocalTime.now()
    }
    return com.programmesport.experience.today.SkyMoment.at(now)
}

/** Les deux lueurs du ciel : uniquement des teintes de héros existantes (Jour, Entraîner), claires ou sombres. */
internal fun skyColors(sky: com.programmesport.experience.today.SkyMoment, dark: Boolean): Pair<Color, Color> {
    val today = Universes.palette(Universe.TODAY, dark).hero
    return when (sky) {
        com.programmesport.experience.today.SkyMoment.DAWN -> today[0] to today[2]
        com.programmesport.experience.today.SkyMoment.DAY -> today[1] to today[2]
        com.programmesport.experience.today.SkyMoment.DUSK -> Universes.palette(Universe.TRAINING, dark).hero[0] to today[0]
        com.programmesport.experience.today.SkyMoment.NIGHT -> Universes.palette(Universe.TODAY, true).hero.let { it[0] to it[1] }
    }
}

/** Sous-onglets d'un espace, en haut de la page (Entraîner : Séances · Ambitions · Fiches). */
@Composable
internal fun SpaceTabs(world: Universe, items: List<Pair<String, String>>, selected: String, select: (String) -> Unit) {
    val u = universe(world)
    val motion = rememberSportMotion()
    val colors = MaterialTheme.colorScheme
    // Grand texte : chaque libellé garde sa taille réelle sur une ligne, et la rangée défile (l'onglet actif est amené
    // dans le champ). Taille normale : trois parts égales. Jamais de mot coupé ni de libellé réduit en microtexte.
    // Dès 115 % : trois parts égales ne tiendraient plus « Programmes » sur 360 dp.
    val large = LocalDensity.current.fontScale > 1.15f
    val scroll = rememberScrollState()
    val keyIndex = items.indexOfFirst { it.first == selected }
    LaunchedEffect(large, keyIndex) { if (large && keyIndex > 0) scroll.scrollTo((scroll.maxValue * keyIndex / (items.size - 1).coerceAtLeast(1))) }
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.pageMargin, vertical = 6.dp).clip(RoundedCornerShape(50))
        .background(colors.surfaceContainerHigh.copy(alpha = .7f)).then(if (large) Modifier.horizontalScroll(scroll) else Modifier)
        .padding(4.dp).selectableGroup().testTag("space-tabs"),
        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        items.forEach { (key, label) ->
            val displayLabel = if (world == Universe.TRAINING && key == "exercises") "Fiches" else label
            val active = key == selected
            val fill by animateColorAsState(if (active) u.accent else Color.Transparent, if (motion) tween(240) else snap(), label = "space-tab")
            val ink by animateColorAsState(if (active) u.onAccent else colors.onSurfaceVariant, if (motion) tween(240) else snap(), label = "space-tab-ink")
            Box((if (large) Modifier else Modifier.weight(1f)).heightIn(min = 40.dp).clip(RoundedCornerShape(50)).background(fill)
                .selectable(active, role = Role.Tab) { if (!active) select(key) }.testTag("space-tab-$key"),
                contentAlignment = Alignment.Center) {
                Text(displayLabel, style = MaterialTheme.typography.labelLarge, color = ink, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1, softWrap = false, modifier = Modifier.padding(horizontal = if (large) 16.dp else 6.dp, vertical = 8.dp))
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
