package com.programmesport.adaptive

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.programmesport.experience.copilot.*

/** Le monde de soi calculé par l'hôte (hors fil principal) et l'exécuteur des actions préparées. */
internal val LocalSelfWorld = compositionLocalOf<SelfWorld?> { null }
internal val LocalAskAct = staticCompositionLocalOf<((AskAction) -> Unit)?> { null }
/** IA-5 : la phrase d'ouverture rédigée par l'IA en ligne à partir des faits du moteur ; null = le moteur seul. */
/** IA-5 : la météo du jour, avec l'accord de la personne. */
internal data class DayWeatherUi(val consent: Boolean, val lineFr: String? = null, val cautionFr: String? = null, val noteFr: String? = null)
internal class DayWeatherHost(val state: kotlinx.coroutines.flow.StateFlow<DayWeatherUi>, val enable: () -> Unit, val disable: () -> Unit, val refresh: () -> Unit)
internal val LocalDayWeather = staticCompositionLocalOf<DayWeatherHost?> { null }
internal val LocalNarrate = staticCompositionLocalOf<(suspend (com.programmesport.FactNarrator.Scene, List<String>, String) -> String?)?> { null }
/** La politique de narration observée (Paramètres) ; sans hôte, le narrateur fourni décide seul. */
internal val LocalNarrationPolicy = compositionLocalOf { NarrationPolicy.UNMANAGED }

/**
 * Le seul accès des écrans aux récits de l'IA (réserve Codex, PR #273). Le récit n'est rendu que tant que le narrateur
 * existe ET que la politique le permet : une révocation le retire dans la même image, et une réponse partie avant ne
 * peut pas le réintroduire (le producteur est annulé, sa valeur remise à zéro, et l'accord relu au retour).
 */
@Composable
internal fun rememberNarration(scene: com.programmesport.FactNarrator.Scene, facts: List<String>, lead: String, enabled: Boolean = true): String? {
    val narrate = LocalNarrate.current
    val allowed = enabled && narrate != null && facts.isNotEmpty() && LocalNarrationPolicy.current.allows(scene)
    val stillAllowed by rememberUpdatedState(allowed)
    val text by produceState<String?>(null, scene, facts, lead, allowed, narrate) {
        value = null
        if (!allowed || narrate == null) return@produceState
        val told = try { narrate(scene, facts, lead) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { null }
        if (stillAllowed) value = told
    }
    return if (allowed) text else null
}

private val SCAN = Color(0xFF8C7BFF)
private val GOLD = Color(0xFFE9B865)
private val AMBER = Color(0xFFFF9446)

/**
 * P2 — LE BRIEF DU MATIN. Un instrument, pas une conversation : chaque ligne porte un glyphe de nature (losange = une
 * décision attend, disque plein = un fait arrivé, anneau = un rendez-vous prévu, anneau marqué = une échéance qui
 * approche, anneau pointillé = une possibilité). Toucher une ligne ouvre son « Pourquoi » (les faits et leurs sources) ;
 * son bouton fait l'action ; l'appui long la questionne. Quand rien ne mérite d'interrompre, une seule ligne calme.
 */
@Composable
internal fun MorningBrief2027(motion: Boolean) {
    val world = LocalSelfWorld.current ?: return
    val act = LocalAskAct.current ?: {}
    val brief = remember(world) { MorningBrief.compose(world) }
    // IA-5 : l'IA en ligne peut redire la phrase d'ouverture, jamais choisir les lignes ni les chiffres (FactNarrator).
    val narrate = LocalNarrate.current
    val weatherHost = LocalDayWeather.current
    val weather = weatherHost?.state?.collectAsState()?.value
    LaunchedEffect(weatherHost, weather?.consent) { weatherHost?.refresh?.invoke() }
    val facts = remember(brief, weather?.lineFr) { MorningBriefFacts.of(brief, weather?.lineFr?.let { l -> l + (weather.cautionFr?.let { " $it" } ?: "") }) }
    val narrated = rememberNarration(com.programmesport.FactNarrator.Scene.MORNING, facts, brief.leadFr, enabled = narrate != null)
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(28.dp), color = colors.surfaceContainerLow, modifier = Modifier.fillMaxWidth().testTag("brief")) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("CE MATIN", style = SportType.overline, color = colors.onSurfaceVariant, modifier = Modifier.weight(1f))
                if (brief.moreCount > 0) Text("+${brief.moreCount} autre${if (brief.moreCount > 1) "s" else ""}", style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant, modifier = Modifier.testTag("brief-more"))
            }
            Text(narrated ?: brief.leadFr, style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("brief-lead"))
            if (weatherHost != null && weather != null) DayWeatherLine(weather, weatherHost)
            if (brief.quiet) {
                brief.lastFactFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.testTag("brief-quiet")) }
            } else brief.items.forEach { BriefRow(it, motion, act) }
            // Un vrai jour de repos se dit sans pression ; la veille au soir, la séance de demain se prépare.
            val rest = remember(world) { Tomorrow.restDay(world) }
            val tomorrow = remember(world) { Tomorrow.preview(world) }
            if (rest && brief.items.none { it.nature == BriefNature.PLANNED || it.nature == BriefNature.POSSIBLE })
                Text("Jour de repos : rien au planning aujourd'hui.", style = MaterialTheme.typography.bodyMedium, color = universe(Universe.HEALTH).accent, modifier = Modifier.testTag("brief-rest"))
            tomorrow?.let { TomorrowCard(it, act) }
            Text((if (narrated != null) MorningBriefFacts.NARRATED_FR else brief.composedByFr) + if (!brief.quiet) " Appui long sur une ligne pour la questionner." else "", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
    }
}

/** La séance de demain : seulement ce que le planning dit, et ce qu'il ne dit pas. Aucune écriture. */
@Composable
private fun TomorrowCard(t: TomorrowPreview, act: (AskAction) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(22.dp), color = colors.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = t.descriptionFr }.testTag("brief-tomorrow")) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("DEMAIN · ${t.whenFr} · ${t.natureFr.uppercase(java.util.Locale.FRENCH)}", style = SportType.overline, color = SCAN)
            Text(t.titleFr, style = MaterialTheme.typography.titleSmall)
            if (t.exercisesFr.isNotEmpty()) Text(t.exercisesFr.joinToString(" · "), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("brief-tomorrow-exercises"))
            Text(if (t.equipmentFr.isEmpty()) "Aucun matériel indiqué" else "À préparer : ${t.equipmentFr.joinToString(", ")}",
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.testTag("brief-tomorrow-equipment"))
            t.loads.forEach { load ->
                val kind=runCatching { com.programmesport.LoadKind.valueOf(load.loadKind) }.getOrNull()
                val value=if(load.bodyweight) "poids du corps" else if(load.kilograms==null || kind==null) "charge non renseignée" else com.programmesport.Load(kind,load.kilograms).label()
                Text("${load.reps?.let { "$it répétitions · " }.orEmpty()}$value",style=MaterialTheme.typography.bodyMedium,
                    modifier=Modifier.testTag("brief-tomorrow-load-${load.stepId}"))
                Text(load.originFr,style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
            }
            t.reservesFr.forEach { Text(it, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant) }
            Text(t.sourceFr, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            FilledTonalButton({ act(t.action) }, Modifier.heightIn(min = 48.dp).testTag("brief-tomorrow-open")) { Text(t.actionFr) }
        }
    }
}

@Composable
private fun BriefRow(item: BriefItem, motion: Boolean, act: (AskAction) -> Unit) {
    var why by rememberSaveable(item.id) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(if (why) colors.surfaceContainerHigh else Color.Transparent)
        .askable(item.node, item.titleFr).testTag("brief-item-${item.id}"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(onClick = { why = !why }, color = Color.Transparent, shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth().semantics {
                contentDescription = "${item.nature.labelFr} : ${item.titleFr}. ${item.detailFr}"
                stateDescription = if (why) "Pourquoi ouvert" else "Toucher pour le pourquoi"
            }.testTag("brief-why-toggle-${item.id}")) {
            Row(Modifier.padding(horizontal = 6.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                NatureGlyph(item.nature, motion)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(item.nature.labelFr.uppercase(java.util.Locale.FRENCH), style = SportType.overline, color = natureColor(item.nature))
                    Text(item.titleFr, style = MaterialTheme.typography.titleSmall)
                    Text(item.detailFr, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
        }
        AnimatedVisibility(why) {
            Column(Modifier.padding(start = 50.dp, end = 12.dp, bottom = 10.dp).testTag("brief-why-${item.id}"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("POURQUOI", style = SportType.overline, color = colors.onSurfaceVariant)
                item.why.forEach { k ->
                    Column {
                        Text(k.textFr, style = MaterialTheme.typography.bodySmall)
                        Text(k.sourceFr, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    }
                }
                item.action?.let { a -> FilledTonalButton({ act(a) }, modifier = Modifier.testTag("brief-action-${item.id}")) { Text(item.actionFr ?: "Ouvrir") } }
            }
        }
    }
}

private fun natureColor(n: BriefNature) = when (n) {
    BriefNature.DECISION -> AMBER; BriefNature.HAPPENED -> GOLD; BriefNature.PLANNED -> SCAN
    BriefNature.APPROACHING -> Color(0xFFFF5A3F); BriefNature.POSSIBLE -> Color(0xFF4FD1C5)
}

@Composable
private fun NatureGlyph(n: BriefNature, motion: Boolean) {
    val c = natureColor(n)
    val t = rememberInfiniteTransition(label = "brief-glyph")
    val pulse by t.animateFloat(.55f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "brief-pulse")
    val a = if (motion && n == BriefNature.DECISION) pulse else 1f
    Canvas(Modifier.size(30.dp)) {
        val r = size.minDimension / 2 - 3.dp.toPx(); val s = 2.dp.toPx()
        when (n) {
            BriefNature.DECISION -> {
                drawCircle(c.copy(alpha = .18f * a), size.minDimension / 2)
                drawPath(Path().apply { moveTo(center.x, center.y - r * .8f); lineTo(center.x + r * .8f, center.y); lineTo(center.x, center.y + r * .8f); lineTo(center.x - r * .8f, center.y); close() }, c.copy(alpha = a))
            }
            BriefNature.HAPPENED -> drawCircle(c, r * .75f)
            BriefNature.PLANNED -> drawCircle(c, r * .8f, style = Stroke(s))
            BriefNature.APPROACHING -> { drawCircle(c, r * .8f, style = Stroke(s)); drawLine(c, center, Offset(center.x, center.y - r * .8f), s) }
            BriefNature.POSSIBLE -> drawCircle(c, r * .8f, style = Stroke(s, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f))))
        }
    }
}

/** Les faits du brief que l'IA en ligne peut redire (titres et détails déjà composés par le moteur). */
internal object MorningBriefFacts {
    const val NARRATED_FR = "Phrase d'ouverture rédigée par l'IA en ligne à partir des lignes ci-dessous ; lignes et chiffres viennent de l'application."
    fun of(brief: BriefScene, weatherFr: String? = null): List<String> =
        brief.items.map { "${it.nature.labelFr} : ${it.titleFr} · ${it.detailFr}" } + listOfNotNull(brief.lastFactFr?.let { "Dernier fait : $it" }, weatherFr)
}

/** La météo du jour : une offre tant que la personne n'a pas accepté, puis une ligne sourcée. Aucune demande d'autorisation ici. */
@Composable
private fun DayWeatherLine(w: DayWeatherUi, host: DayWeatherHost) {
    val colors = MaterialTheme.colorScheme
    val context = androidx.compose.ui.platform.LocalContext.current
    val located = remember { listOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION)
        .any { context.checkSelfPermission(it) == android.content.pm.PackageManager.PERMISSION_GRANTED } }
    when {
        !w.consent && located -> TextButton(host.enable, Modifier.heightIn(min = 48.dp).testTag("brief-weather-offer")) { Text("Afficher la météo d'ici") }
        w.consent && w.lineFr != null -> Column(Modifier.testTag("brief-weather"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(w.lineFr + (w.cautionFr?.let { " · $it" } ?: ""), style = MaterialTheme.typography.bodyMedium)
            Text(com.programmesport.DayWeather.SOURCE_FR, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
        w.consent && w.noteFr != null -> Text(w.noteFr, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, modifier = Modifier.testTag("brief-weather-note"))
    }
}

