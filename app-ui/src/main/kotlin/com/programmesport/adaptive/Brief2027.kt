package com.programmesport.adaptive

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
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
    Surface(shape = Calm.cardShape, color = colors.surfaceContainerLow, modifier = Modifier.fillMaxWidth().testTag("brief")) {
        Column(Modifier.padding(Calm.padding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CalmLabel("Ce matin", Modifier.weight(1f))
                if (brief.moreCount > 0) Text("+${brief.moreCount} autre${if (brief.moreCount > 1) "s" else ""}", style = MaterialTheme.typography.labelMedium,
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
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.testTag("brief-rest")) {
                    IconBadge(SportIcons.Moon, universe(Universe.HEALTH).accent, 32.dp)
                    Text("Jour de repos : rien au planning aujourd'hui.", style = MaterialTheme.typography.bodyMedium)
                }
            tomorrow?.let { TomorrowCard(it, act) }
            if (tomorrow != null) Disclosure("Comment c’est calculé", "tomorrow-calculation") {
                Text(tomorrow.sourceFr)
                tomorrow.reservesFr.distinct().forEach { Text(it) }
                tomorrow.loads.map { it.originFr }.distinct().forEach { Text(it) }
            }
        }
    }
}

/** La séance de demain : seulement ce que le planning dit, et ce qu'il ne dit pas. Aucune écriture. */
@Composable
private fun TomorrowCard(t: TomorrowPreview, act: (AskAction) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(18.dp), color = colors.surfaceContainer,
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = t.descriptionFr }.testTag("brief-tomorrow")) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(SportIcons.Today, universe(Universe.TODAY).accent, 32.dp)
                Column(Modifier.weight(1f)) {
                    Text("Demain · ${t.whenFr} · ${t.natureFr}", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant, maxLines=1, overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Text(t.titleFr, style = MaterialTheme.typography.titleSmall, maxLines=1, overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
            }
            if (t.exercisesFr.isNotEmpty()) Text(t.exercisesFr.joinToString(", "), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("brief-tomorrow-exercises"), maxLines=1, overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            val equipment = if (t.equipmentKnown && t.equipmentFr.isEmpty()) "Sans matériel" else t.equipmentFr.takeIf { it.isNotEmpty() }?.joinToString(", ")
            val preparation = listOfNotNull(equipment, t.durationFr).joinToString(" · ")
            if (preparation.isNotBlank()) Text(preparation, style=MaterialTheme.typography.bodySmall, color=colors.onSurfaceVariant, modifier=Modifier.testTag("brief-tomorrow-equipment"), maxLines=1, overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            FilledTonalButton({ act(t.action) }, Modifier.heightIn(min = 48.dp).testTag("brief-tomorrow-open")) { Text(t.actionFr) }
        }
    }
}

@Composable
private fun BriefRow(item: BriefItem, motion: Boolean, act: (AskAction) -> Unit) {
    var why by rememberSaveable(item.id) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    // Une ligne, une phrase : le titre. Le détail, le pourquoi et l'action s'ouvrent au toucher.
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (why) colors.surfaceContainer else Color.Transparent)
        .askable(item.node, item.titleFr).testTag("brief-item-${item.id}"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Surface(onClick = { why = !why }, color = Color.Transparent, shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().semantics {
                contentDescription = "${item.nature.labelFr} : ${item.titleFr}. ${item.detailFr}"
                stateDescription = if (why) "Pourquoi ouvert" else "Toucher pour le pourquoi"
            }.testTag("brief-why-toggle-${item.id}")) {
            Row(Modifier.heightIn(min = 52.dp).padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(natureIcon(item.nature), natureColor(item.nature), 34.dp)
                Column(Modifier.weight(1f)) {
                    Text(item.nature.labelFr, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                    Text(item.titleFr, style = MaterialTheme.typography.titleSmall)
                }
                Icon(SportIcons.ChevronDown, null, Modifier.size(20.dp).rotate(if (why) 180f else 0f), colors.onSurfaceVariant)
            }
        }
        AnimatedVisibility(why, enter = if (motion) expandVertically() + fadeIn() else EnterTransition.None,
            exit = if (motion) shrinkVertically() + fadeOut() else ExitTransition.None) {
            Column(Modifier.padding(start = 50.dp, end = 12.dp, bottom = 12.dp).testTag("brief-why-${item.id}"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(item.detailFr, style = MaterialTheme.typography.bodyMedium)
                item.why.forEach { k ->
                    Column {
                        Text(k.textFr, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        Text(k.sourceFr, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    }
                }
                item.action?.let { a -> FilledTonalButton({ act(a) }, modifier = Modifier.heightIn(min = 48.dp).testTag("brief-action-${item.id}")) { Text(item.actionFr ?: "Ouvrir") } }
            }
        }
    }
}

@Composable
private fun natureColor(n: BriefNature) = when (n) {
    BriefNature.DECISION, BriefNature.APPROACHING -> universe(Universe.TRAINING).accent
    BriefNature.HAPPENED -> universe(Universe.HEALTH).accent
    BriefNature.PLANNED, BriefNature.POSSIBLE -> universe(Universe.TODAY).accent
}

private fun natureIcon(n: BriefNature) = when (n) {
    BriefNature.DECISION -> SportIcons.Decision; BriefNature.HAPPENED -> SportIcons.Check; BriefNature.PLANNED -> SportIcons.Today
    BriefNature.APPROACHING -> SportIcons.Clock; BriefNature.POSSIBLE -> SportIcons.Add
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
    var details by rememberSaveable(w.lineFr) { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val located = remember { listOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION)
        .any { context.checkSelfPermission(it) == android.content.pm.PackageManager.PERMISSION_GRANTED } }
    when {
        !w.consent && located -> TextButton(host.enable, Modifier.heightIn(min = 48.dp).testTag("brief-weather-offer")) {
            Icon(SportIcons.Sun, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Afficher la météo d'ici")
        }
        w.consent && w.lineFr != null -> TextButton({ details=true }, Modifier.heightIn(min = 48.dp).testTag("brief-weather"), contentPadding = PaddingValues(horizontal = 0.dp)) {
            Icon(SportIcons.Sun, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
            Text(com.programmesport.DayWeather.compactLineFr(w.lineFr) + (w.cautionFr?.let { " · $it" } ?: ""), style=MaterialTheme.typography.bodyMedium, maxLines=2, overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        w.consent && w.noteFr != null -> Text(w.noteFr, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, modifier = Modifier.testTag("brief-weather-note"))
    }
    if (details && w.consent && w.lineFr != null) FormDialog("Météo", { details=false }) {
        Text(w.lineFr)
        w.cautionFr?.let { Text(it) }
        Text(com.programmesport.DayWeather.SOURCE_FR)
    }
}
