@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.programmesport.adaptive

import com.programmesport.experience.training.SessionScores
import com.programmesport.experience.today.DayActions

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.programmesport.experience.journal.ActivityOutcome
import com.programmesport.experience.training.*

/** Destinations de l'univers Entraînement (mêmes clés que la navigation de l'application). */
object TrainingPlaces {
    const val GOALS = "coach"; const val PROGRAMS = "programs"; const val ROUTES = "routes"; const val EXERCISES = "exercises"
    const val BUILDER = "builder"; const val RUNNING = "running-program"; const val TESTS = "tests"; const val EQUIPMENT = "equipment"; const val BODY = "body"
}

/**
 * Accueil Entraînement 2027 : ce qui se passe, ce qui vient, ce qui a été fait, puis tout
 * l'univers (programmes, Outdoor, bibliothèque, composer, objectifs, tests, repères, matériel,
 * douleurs, activité libre, historique). Contrat : TRAINING-2027 §1.
 */
@Composable
internal fun TrainingHome2027(
    scene: TrainingHomeScene,
    resumeLive: () -> Unit,
    preview: (String) -> Unit,
    openRecap: (String) -> Unit,
    history: () -> Unit,
    navigate: (String) -> Unit,
    activity: () -> Unit,
    calibration: () -> Unit,
    retry: () -> Unit,
    chooseSession: () -> Unit = {},
    aquatic: (() -> Unit)? = null,
    /** V1.1 : tes programmes en cours, en clair (nom court et premiers objectifs). */
    programs: List<Pair<String, List<String>>> = emptyList(),
) {
    var why by rememberSaveable { mutableStateOf(false) }
    Page("Entraînement") {
        Text(scene.weekFr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("training-home-week"))
        // One creation route. Manual composition remains an explicit advanced choice below.
        var createOpen by rememberSaveable { mutableStateOf(false) }
        Button({ navigate("ambition-new") }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("training-home-create")) {
            Icon(SportIcons.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Créer")
        }
        Text("Une ambition, puis ton programme et ta prochaine séance.", style = MaterialTheme.typography.bodyLarge)
        TextButton({ createOpen = !createOpen }, Modifier.heightIn(min = 48.dp).testTag("training-home-advanced")) {
            Text(if (createOpen) "Replier les autres possibilités" else "Séance ponctuelle ou composition libre")
        }
        if (createOpen) Column(Modifier.fillMaxWidth().testTag("training-home-create-choices"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ createOpen = false; chooseSession() }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Column(Modifier.fillMaxWidth()) { Text("Une séance maintenant"); Text("Selon ton temps, ton matériel et ton envie.", style = MaterialTheme.typography.bodySmall) } }
            OutlinedButton({ createOpen = false; navigate("builder") }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Column(Modifier.fillMaxWidth()) { Text("Composer une séance à la main"); Text("Exercices, séries et charges au choix.", style = MaterialTheme.typography.bodySmall) } }
        }
        programs.forEach { (title, lines) ->
            Surface(shape = RoundedCornerShape(Spacing.panelCorner), color = MaterialTheme.colorScheme.secondaryContainer,
                onClick = { navigate("programs") }, modifier = Modifier.fillMaxWidth().testTag("training-home-program")) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Overline("Ton programme")
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 2)
                    lines.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                    Text("Ouvrir pour voir et placer les séances de la semaine", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        scene.live?.let { live ->
            Surface(shape = RoundedCornerShape(Spacing.panelCorner), color = MaterialTheme.colorScheme.primaryContainer,
                onClick = resumeLive, modifier = Modifier.fillMaxWidth().testTag("training-home-live")) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Overline("Séance en cours · ${live.momentFr}")
                    Text(live.nameFr, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Bar(live.fraction, MaterialTheme.colorScheme.primary)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(live.progressFr, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Button(resumeLive, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("training-home-resume")) {
                        Text(DayActions.RESUME_FR)
                    }
                }
            }
        }
        Column(Modifier.testTag("training-next-session"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (scene.live != null) Text("La prochaine séance sera proposée après celle en cours.",
            Modifier.testTag("training-home-held"), style = MaterialTheme.typography.bodyMedium)
        else when (val hero = scene.hero) {
            is TrainingHero.Next -> TrainingNextHero(hero, why, { why = !why }, { preview(hero.planId) },
                DayActions.available(hero.nameFr, false, false)?.let { e -> e.labelFr to chooseSession })
            is TrainingHero.Computing -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Overline("Prochaine séance")
                Text(hero.messageFr, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            is TrainingHero.Failed -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Overline("Prochaine séance")
                Text(hero.messageFr, style = MaterialTheme.typography.bodyLarge)
                TextButton(retry) { Text("Réessayer le calcul") }
            }
            is TrainingHero.Empty -> EmptyState(SportIcons.Goals, "Pas encore de séance proposée", hero.messageFr, hero.actionFr) { navigate(TrainingPlaces.GOALS) }
        }
            if (scene.hero !is TrainingHero.Next || scene.live != null) DayActions.available((scene.hero as? TrainingHero.Next)?.nameFr, scene.live != null,
                scene.hero is TrainingHero.Computing)?.let { entry ->
                // Un seul geste plein par héros (« Voir la séance complète ») ; changer de séance a la même forme qu'Aujourd'hui.
                FilledTonalButton(chooseSession, Modifier.heightIn(min = 48.dp).testTag("training-home-choose-session")) {
                    Icon(SportIcons.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(entry.labelFr)
                }
            }
        }
        if (scene.live == null && scene.trajectory.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(Spacing.headingGap)) {
            SectionHeader("Ensuite", trailing = { TextButton({ navigate(TrainingPlaces.GOALS) }) { Text("Trajectoire") } })
            scene.trajectoryNoteFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            TrajectoryDeck(scene.trajectory, preview)
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.headingGap)) {
        SectionHeader("Dernières séances", trailing = { TextButton(history, Modifier.testTag("training-home-history")) { Text("Historique") } })
        if (scene.recent.isEmpty()) Text("Aucune séance guidée enregistrée pour l'instant.", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        scene.recent.forEach { r ->
            Row(Modifier.fillMaxWidth().pressScale().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow)
                .clickable { openRecap(r.sessionId) }.padding(horizontal = 14.dp, vertical = 12.dp)
                .semantics(mergeDescendants = true) { }.testTag("training-home-recent-${r.sessionId}"),
                verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val titleLine = with(androidx.compose.ui.platform.LocalDensity.current) { MaterialTheme.typography.titleMedium.lineHeight.toDp() }
                Box(Modifier.heightIn(min = titleLine), contentAlignment = Alignment.Center) { OutcomeDot(r.outcome) }
                Column(Modifier.weight(1f)) {
                    Text(r.nameFr, style = MaterialTheme.typography.titleMedium)
                    Text("${r.dayFr} · ${r.outcomeFr} · ${r.setsFr}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.headingGap)) {
        // Programmes, exercices et terrain ont désormais leurs places (sous-onglets, espace Explorer) : ici, les outils.
        Overline("Outils", Modifier.semantics { heading() })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), maxItemsInEachRow = 2) {
            Place("Objectifs et trajectoire", "Plusieurs objectifs, une même progression", SportIcons.Goals, Modifier.weight(1f), Universe.TRAINING) { navigate(TrainingPlaces.GOALS) }
            Place("Composer une séance", "Exercices, séries, charges, repos", SportIcons.Edit, Modifier.weight(1f), Universe.ASSISTANT) { navigate(TrainingPlaces.BUILDER) }
            Place("Tests physiques", "Course, force et qualités", SportIcons.Tests, Modifier.weight(1f), Universe.HEALTH) { navigate(TrainingPlaces.TESTS) }
            Place("Programme de course adaptatif", "Progression guidée, sans semaine à rattraper", SportIcons.Programs, Modifier.weight(1f), Universe.OUTDOOR) { navigate(TrainingPlaces.RUNNING) }
            Place("Prendre des repères sur un exercice", "Une séance légère pour noter tes repères", SportIcons.Tests, Modifier.weight(1f), Universe.TODAY, calibration)
            aquatic?.let { Place("Natation", "Préparer avant, bilan après", OutdoorIcons2027.Wave, Modifier.weight(1f), Universe.HEALTH, it) }
            Place("Historique des séances", "Bilans, corrections, reprises", SportIcons.Archive, Modifier.weight(1f), Universe.TODAY, history)
            Place("Activité libre", "Garder aussi les séances partielles", SportIcons.Today, Modifier.weight(1f), Universe.OUTDOOR, activity)
            Place("Matériel et charges", "Tes équipements disponibles", SportIcons.Settings, Modifier.weight(1f), Universe.ASSISTANT) { navigate(TrainingPlaces.EQUIPMENT) }
            Place("Douleurs et restrictions", "Carte corporelle et adaptations", SportIcons.Body, Modifier.weight(1f), Universe.TRAINING) { navigate(TrainingPlaces.BODY) }
        }
        }
    }
}

@Composable
private fun Bar(fraction: Float, color: androidx.compose.ui.graphics.Color) {
    val track = MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.fillMaxWidth().height(6.dp)) {
        drawRoundRect(track, Offset.Zero, size, CornerRadius(3f))
        if (fraction > 0f) drawRoundRect(color, Offset.Zero, Size(size.width * fraction, size.height), CornerRadius(3f))
    }
}

@Composable
private fun MiniFrieze(blocks: List<PreviewBlock>) {
    val colors = blocks.map { blockColor(it.block) }
    Canvas(Modifier.fillMaxWidth().height(10.dp).semantics { contentDescription = "Déroulé estimé : " + blocks.joinToString(", ") { "${it.blockFr} ${it.minutesFr}" } }) {
        val gap = 3.dp.toPx()
        blocks.forEachIndexed { i, b ->
            drawRoundRect(colors[i], Offset(size.width * b.start, 0f), Size((size.width * (b.end - b.start) - gap).coerceAtLeast(2f), size.height), CornerRadius(5f))
        }
    }
}

@Composable
internal fun OutcomeDot(outcome: ActivityOutcome, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Box(modifier.size(10.dp).clip(CircleShape).border(1.5.dp, if (outcome.setsAreFacts) c.primary else c.outline, CircleShape)) {
        when {
            outcome.countsAsSession -> Box(Modifier.matchParentSize().background(c.primary))
            outcome.setsAreFacts -> Box(Modifier.fillMaxHeight().fillMaxWidth(.5f).background(c.primary))
        }
    }
}

@Composable
private fun Place(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier,
    world: Universe = Universe.TRAINING, onClick: () -> Unit) {
    // Chaque lieu porte la lumière de son univers : on reconnaît la destination avant de lire son nom.
    val u = universe(world)
    Surface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(Spacing.panelCorner), color = u.tint, contentColor = u.onTint) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(u.brush), contentAlignment = Alignment.Center) {
                Icon(icon, null, Modifier.size(22.dp), u.onHero)
            }
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = u.onTint.copy(alpha = .78f))
        }
    }
}

/**
 * La prochaine séance comme objet (refonte 26/10) : une grande carte braise qu'on reconnaît de loin, son nom en grand,
 * ses repères en pastilles, sa partition, puis les deux seuls gestes utiles — la voir (et la commencer), ou en changer.
 */
@Composable
private fun TrainingNextHero(hero: TrainingHero.Next, why: Boolean, toggleWhy: () -> Unit, open: () -> Unit,
    change: Pair<String, () -> Unit>?) {
    val u = universe(Universe.TRAINING)
    val colors = MaterialTheme.colorScheme
    HeroBackground(u, Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).testTag("training-home-next")) {
        // Sur le dégradé, l'encre de tout le contenu (partition comprise) devient blanche.
        MaterialTheme(colorScheme = colors.copy(onSurface = u.onHero, onSurfaceVariant = u.onHeroMuted, primary = u.onHero,
            outlineVariant = u.onHero.copy(alpha = .30f), outline = u.onHero.copy(alpha = .55f))) {
            CompositionLocalProvider(LocalContentColor provides u.onHero) {
                Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Prochaine séance", style = SportType.overline, color = u.onHeroMuted)
                    FitText(hero.nameFr, MaterialTheme.typography.headlineLarge, Modifier.semantics { heading() }, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = hero.metaFr }) {
                        HeroFigures(hero.metaFr.split(" · "), u)
                    }
                    hero.goalsFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = u.onHeroMuted) }
                    val score = remember(hero.planId, hero.blocks) { SessionScores.of(hero.blocks) }
                    if (score != null) SessionScore2027(score, compact = true, tag = "training-home-score") else MiniFrieze(hero.blocks)
                    hero.issuesFr.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = u.onHero, fontWeight = FontWeight.SemiBold) }
                    Button(open, Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = u.onHero, contentColor = u.accent)) {
                        Text(DayActions.VIEW_SESSION_FR, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    change?.let { (label, act) ->
                        OutlinedButton(act, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("training-home-choose-session"),
                            shape = RoundedCornerShape(20.dp), border = androidx.compose.foundation.BorderStroke(1.5.dp, u.onHero.copy(alpha = .7f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = u.onHero)) {
                            Icon(SportIcons.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(label)
                        }
                    }
                    if (hero.reasonsFr.isNotEmpty()) {
                        TextButton(toggleWhy, Modifier.testTag("training-why"), colors = ButtonDefaults.textButtonColors(contentColor = u.onHero)) {
                            Text(if (why) "Masquer les raisons" else "Pourquoi cette séance ?")
                        }
                        if (why) hero.reasonsFr.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                    }
                }
            }
        }
    }
}


/**
 * Les quantités d'une séance (« ≈ 27 min », « 10 étapes ») en chiffres de tableau de bord, les qualités (« facile »)
 * en puces. À placer dans un FlowRow sur un héros ; le texte complet reste lu par le nœud parent.
 */
@Composable
internal fun FlowRowScope.HeroFigures(parts: List<String>, u: UniversePalette) {
    val clean = parts.map { it.trim() }.filter { it.isNotBlank() }
    clean.forEach { part ->
        val approx = part.startsWith("≈")
        val figure = heroDose(part.removePrefix("≈").trim()) ?: return@forEach
        Column(Modifier.padding(end = 10.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                if (approx) Text("≈", style = MaterialTheme.typography.titleMedium, color = u.onHeroMuted, modifier = Modifier.padding(end = 2.dp, bottom = 6.dp))
                Text(figure.first, style = SportType.hero.copy(fontSize = 46.sp, lineHeight = 44.sp), color = u.onHero)
            }
            Text(figure.second, style = MaterialTheme.typography.labelMedium, color = u.onHeroMuted)
        }
    }
    clean.filter { heroDose(it.removePrefix("≈").trim()) == null }.forEach { chip ->
        Text(chip, Modifier.align(Alignment.Bottom).clip(RoundedCornerShape(50)).background(u.onHero.copy(alpha = .16f))
            .padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.labelLarge, color = u.onHero)
    }
}


/**
 * Les séances suivantes en pile de cartes (voiture du futur, 26/10) : la prochaine au-dessus, les suivantes dessous,
 * légèrement décalées. On les chasse du pouce, à gauche ou à droite, et la suivante monte ; toucher la carte du dessus
 * ouvre son aperçu. TalkBack : actions « séance suivante » et « précédente » sur la pile. Animations réduites : la carte
 * change sans glisser.
 */
@Composable
private fun TrajectoryDeck(items: List<TrajectoryItem>, preview: (String) -> Unit) {
    if (items.isEmpty()) return
    val n = items.size
    val u = universe(Universe.TRAINING)
    val motion = rememberSportMotion()
    var top by rememberSaveable(items.map { it.planId }) { mutableIntStateOf(0) }
    val drag = remember { androidx.compose.animation.core.Animatable(0f) }
    val scope = rememberCoroutineScope()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val large = density.fontScale >= 1.3f
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val widthPx = with(density) { maxWidth.toPx() }
        fun advance(step: Int) { top = ((top + step) % n + n) % n }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.fillMaxWidth().padding(top = 30.dp).semantics {
                customActions = listOf(
                    CustomAccessibilityAction("Séance suivante") { advance(1); true },
                    CustomAccessibilityAction("Séance précédente") { advance(-1); true },
                )
            }.testTag("training-home-deck")) {
                for (depth in (minOf(2, n - 1)) downTo 0) {
                    val item = items[(top + depth) % n]
                    val isTop = depth == 0
                    val lift = if (isTop) 0f else (kotlin.math.abs(drag.value) / widthPx).coerceIn(0f, 1f)
                    val d = depth - lift
                    Surface(onClick = { if (isTop) preview(item.planId) }, enabled = isTop, shape = RoundedCornerShape(28.dp),
                        color = if (isTop) Color.Transparent else u.hero[depth.coerceAtMost(2)].copy(alpha = if (depth == 1) .55f else .32f),
                        contentColor = if (isTop) u.onHero else u.onTint, shadowElevation = (8 - depth * 3).coerceAtLeast(0).dp,
                        modifier = Modifier.fillMaxWidth().zIndex(10f - depth).graphicsLayer {
                            translationX = if (isTop) drag.value else 0f
                            translationY = -d * 15.dp.toPx()
                            val sc = 1f - d * .07f; scaleX = sc; scaleY = sc
                            rotationZ = if (isTop) drag.value / widthPx * 9f else 0f
                            alpha = if (depth == 2) (1f - (1f - lift) * .4f) else 1f
                        }.then(if (isTop && n > 1) Modifier.pointerInput(top) {
                            detectHorizontalDragGestures(onDragEnd = {
                                scope.launch {
                                    val v = drag.value
                                    if (kotlin.math.abs(v) > widthPx * .28f) {
                                        if (motion) drag.animateTo(kotlin.math.sign(v) * widthPx * 1.3f, androidx.compose.animation.core.tween(180))
                                        advance(1); drag.snapTo(0f)
                                    } else if (motion) drag.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = .6f, stiffness = 500f)) else drag.snapTo(0f)
                                }
                            }) { change, dx -> change.consume(); scope.launch { drag.snapTo(drag.value + dx) } }
                        } else Modifier).testTag(if (isTop) "training-home-trajectory-${item.rank}" else "training-home-deck-under-$depth")) {
                        Box(if (isTop) Modifier.background(u.brush) else Modifier) {
                            Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                Text("${item.rank}", style = SportType.hero.copy(fontSize = if (large) 48.sp else 64.sp, lineHeight = if (large) 48.sp else 60.sp),
                                    color = if (isTop) u.onHero else u.onTint.copy(alpha = .5f))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (isTop) Text("Ensuite", style = SportType.overline, color = u.onHeroMuted)
                                    Text(item.nameFr, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(item.metaFr, style = MaterialTheme.typography.bodySmall, color = if (isTop) u.onHeroMuted else u.onTint.copy(alpha = .75f))
                                    // Chantier F — la justification du Coach, mot pour mot : on sait ce qui est
                                    // proposé, et pourquoi.
                                    if (isTop) item.whyFr.firstOrNull()?.let { why ->
                                        Text(why, style = MaterialTheme.typography.bodySmall, color = u.onHeroMuted,
                                            modifier = Modifier.testTag("training-home-trajectory-why"))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (n > 1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                items.indices.forEach { i ->
                    val on = i == top
                    Box(Modifier.padding(horizontal = 3.dp).height(6.dp).width(if (on) 22.dp else 6.dp).clip(RoundedCornerShape(50))
                        .background(if (on) u.accent else MaterialTheme.colorScheme.outlineVariant))
                }
                Spacer(Modifier.width(10.dp))
                Text("glisser pour feuilleter", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
