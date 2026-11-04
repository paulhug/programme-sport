package com.programmesport.adaptive

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.programmesport.Session
import com.programmesport.anatomy.AnatomyDetail
import com.programmesport.anatomy.AnatomyLayerMode
import com.programmesport.anatomy.AnatomyPalette2027
import com.programmesport.anatomy.AnatomyRenderer2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.Argb
import com.programmesport.anatomy.BodyView
import com.programmesport.anatomy.Bounds
import com.programmesport.anatomy.HighlightRole
import com.programmesport.anatomy.Tone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Couleurs de l'instrument : un corps d'encre violette, des muscles qui s'allument de l'ambre à la braise. */
private val Holo = Color(0xFF0C0810)
private val HoloEmber = Color(0xFFFF5A3F)
private val HoloAmber = Color(0xFFFF9446)
private val HoloGold = Color(0xFFE9B865)
private val HoloScan = Color(0xFF8C7BFF)

private fun tone(a: Long, b: Long, c: Long) = Tone(Argb.rgb(a), Argb.rgb(b), Argb.rgb(c))

private val HoloPalette: AnatomyPalette2027 = AnatomyPalette2027.DARK.let { d ->
    d.copy(
        background = Argb.rgb(0x0C0810), deep = Argb.rgb(0x1B1428), edge = Argb.rgb(0x05030A), edgeAlpha = .6f,
        fiber = Argb.rgb(0x08060E), fiberAlpha = .3f, shadow = Argb.rgb(0x000000),
        muscle = tone(0x463D63, 0x30294B, 0x1D1832), skin = tone(0x3B3356, 0x2B2442, 0x1B162D),
        tendon = tone(0x544B70, 0x3E365A, 0x2A2442), bone = tone(0x5A5176, 0x433B60, 0x2D2747), joint = tone(0x8C82AE, 0x655C88, 0x463F66),
        roles = d.roles + mapOf(
            HighlightRole.PRIMARY to tone(0xFFC0A8, 0xFF5A3F, 0xB0231F),
            HighlightRole.SECONDARY to tone(0xFFD39A, 0xFF9446, 0xB65A1C),
            HighlightRole.STABILIZER to tone(0xFFE6B8, 0xE9B865, 0x9A7432),
            // Corps numérique : la douleur déclarée a sa propre teinte (rose vif, passée : atténuée), la zone choisie la sienne.
            HighlightRole.SYMPTOM_ACTIVE to tone(0xFFB3C1, 0xFF4D6D, 0xA3132F),
            HighlightRole.SYMPTOM_HISTORY to tone(0xE7B3C0, 0xA8617A, 0x5E2F45),
            HighlightRole.SELECTED to tone(0xD9D2FF, 0x8C7BFF, 0x4B3FB0),
        ),
    )
}

/** Le moteur d'anatomie de l'application, repeint en instrument (même atlas, même taxonomie). */
internal object HoloAnatomy {
    val renderer: AnatomyRenderer2027 by lazy { AnatomyRenderer2027(AnatomyV2.default.taxonomy, TodayAnatomy.shared.renderer.atlas) { HoloPalette } }
}

private fun compileBody(load: BodyLoad2027.Load): NativeDrawOps = compileHolo(load.highlights())

/** Face et dos, au même moteur et à la même palette ; utilisé par le Corps vivant et le Corps numérique. */
internal fun compileHolo(highlights: List<com.programmesport.anatomy.Highlight>): NativeDrawOps {
    val scenes = listOf(BodyView.ANTERIOR, BodyView.POSTERIOR).map {
        HoloAnatomy.renderer.render(it, AnatomyLayerMode.MUSCLES, AnatomyTheme.DARK, highlights, AnatomyDetail.FULL)
    }
    val box = scenes.first().viewBox
    return NativeDrawOps.compile(scenes.map { it.ops }, listOf(0f to 0f, 420f to 0f), Bounds(0f, 0f, 420f + box.width, box.height))
}

/**
 * Les trois états de la lecture du corps vivant : en cours, lisible, ou impossible.
 *
 * L'absence de données est un état LISIBLE (le corps au repos) : elle se lit, elle ne tourne pas.
 * Un échec de lecture est un état à part : il est dit, et aucun muscle n'est montré.
 */
internal sealed interface BodyReading {
    /** Lecture en cours : rien n'est encore connu, donc rien n'est dessiné. */
    data object Reading : BodyReading

    /**
     * La lecture a réussi. [figure] peut être absent : les DONNÉES restent vraies et affichées
     * (elles viennent du journal), seule la figure n'a pas pu être dessinée — les deux ne se
     * confondent pas.
     */
    data class Read(val load: BodyLoad2027.Load, val figure: NativeDrawOps?) : BodyReading

    /** La lecture a échoué : le corps n'est pas affiché, l'échec est dit. */
    data class Failed(val reason: String) : BodyReading
}

/** La lecture réelle du corps : le catalogue des muscles, puis le dessin. */
internal suspend fun readBody(sessions: List<Session>, now: Long): BodyReading = try {
    val load = BodyLoad2027.of(sessions, TodayAnatomy.shared.catalog, now)
    BodyReading.Read(load, runCatching { compileBody(load) }.getOrNull())
} catch (e: Exception) {
    BodyReading.Failed("Lecture du corps impossible. Tes données sont conservées ; reviens dans cette vue pour réessayer.")
}

/**
 * Le Corps vivant : l'accueil s'ouvre sur ton corps, face et dos, et ce que tes séries enregistrées des 7 derniers jours
 * ont fait travailler s'y allume — de l'or (un peu) à la braise (beaucoup). Un balayage lumineux parcourt la figure à
 * l'ouverture, comme un instrument qui lit. Toucher ouvre le détail muscle par muscle. Sans série, le corps reste froid
 * et le dit ; rien n'est jamais allumé sans fait du journal.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LivingBody2027(
    sessions: List<Session>,
    now: Long,
    motion: Boolean,
    /**
     * La lecture du corps. Injectable pour prouver les trois états (chargement, données, erreur)
     * sans dépendre d'un atlas cassé ; par défaut, la lecture réelle.
     */
    read: suspend (List<Session>, Long) -> BodyReading = { s, n -> readBody(s, n) },
) {
    // La lecture courante est retenue hors des clés : une lambda recréée à chaque recomposition
    // ne doit jamais relancer la lecture (sinon l'écran oscille entre lecture et résultat).
    val currentRead by rememberUpdatedState(read)
    val readingState by produceState<BodyReading>(BodyReading.Reading, sessions, now / 3_600_000) {
        // Own UI publication explicitly; reading and rendering remain on Default.
        withContext(Dispatchers.Main.immediate) {
            value = withContext(Dispatchers.Default) {
                runCatching { currentRead(sessions, now) }.getOrElse {
                    BodyReading.Failed("Lecture du corps impossible. Tes données sont conservées ; reviens dans cette vue pour réessayer.")
                }
            }
        }
    }
    val reading: BodyReading = readingState
    var details by rememberSaveable { mutableStateOf(false) }
    val load = (reading as? BodyReading.Read)?.load
    val ops = (reading as? BodyReading.Read)?.figure
    // Le mouvement réduit : aucune animation infinie n'est créée. La figure est fixe, lue telle quelle.
    val sweep: Float
    val glow: Float
    if (motion) {
        val scan = rememberInfiniteTransition(label = "body-scan")
        sweep = scan.animateFloat(-.15f, 1.15f, infiniteRepeatable(tween(3200, 600, LinearEasing), RepeatMode.Restart), label = "body-sweep").value
        glow = scan.animateFloat(.7f, 1f, infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "body-glow").value
    } else {
        sweep = 0f
        glow = 1f
    }
    Surface(onClick = { if (load != null) details = true }, shape = RoundedCornerShape(32.dp), color = Holo, contentColor = Color.White,
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription = when (val state = reading) {
                is BodyReading.Read -> state.load.descriptionFr
                is BodyReading.Failed -> state.reason
                BodyReading.Reading -> "Lecture du corps en cours"
            }
        }.testTag("living-body")) {
        Box(Modifier.fillMaxWidth()) {
            // Fond d'instrument : lueur braise derrière la figure, trame fine, lumière violette en haut.
            Canvas(Modifier.matchParentSize()) {
                val c = Offset(size.width / 2, size.height * .45f)
                drawCircle(Brush.radialGradient(listOf(HoloEmber.copy(alpha = .22f * (if (motion) glow else 1f)), Color.Transparent), c, size.width * .6f), size.width * .6f, c)
                drawCircle(Brush.radialGradient(listOf(HoloScan.copy(alpha = .18f), Color.Transparent), Offset(size.width, 0f), size.width * .7f), size.width * .7f, Offset(size.width, 0f))
                val step = 22.dp.toPx()
                var y = 0f
                while (y < size.height) { drawLine(Color.White.copy(alpha = .035f), Offset(0f, y), Offset(size.width, y), 1f); y += step }
            }
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("TON CORPS · ${BodyLoad2027.WINDOW_DAYS} DERNIERS JOURS", style = SportType.overline, color = Color.White.copy(alpha = .62f), modifier = Modifier.weight(1f))
                    if (load != null && !load.resting) Text("Détail", style = MaterialTheme.typography.labelLarge, color = HoloAmber, modifier = Modifier.testTag("living-body-details"))
                }
                Box(Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) {
                    if (ops != null) Canvas(Modifier.fillMaxSize()) {
                        drawIntoCanvas { ops.draw(it.nativeCanvas, size.width, size.height) }
                        // Balayage : une bande de lumière qui descend sur la figure (immobile si les animations sont réduites).
                        if (motion) {
                            val y = size.height * sweep
                            val band = 46.dp.toPx()
                            drawRect(Brush.verticalGradient(listOf(Color.Transparent, HoloScan.copy(alpha = .20f), Color.Transparent), y - band, y + band),
                                Offset(0f, y - band), androidx.compose.ui.geometry.Size(size.width, band * 2))
                            drawLine(HoloScan.copy(alpha = .55f), Offset(0f, y), Offset(size.width, y), 1.5f)
                        }
                    } else when (val state = reading) {
                        // Les données sont vraies même sans figure : elles restent affichées, la figure est dite absente.
                        is BodyReading.Read -> Text("Figure indisponible — les données ci-dessous restent exactes.",
                            style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = .82f),
                            modifier = Modifier.testTag("living-body-no-figure"))
                        is BodyReading.Failed -> Text(state.reason, style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("living-body-error"))
                        BodyReading.Reading -> CircularProgressIndicator(color = HoloAmber, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                    }
                }
                if (load != null) {
                    if (load.resting) {
                        Text("Corps au repos", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("Aucune série enregistrée ces ${BodyLoad2027.WINDOW_DAYS} derniers jours. Ta prochaine séance l'allumera.",
                            style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = .72f))
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(26.dp), verticalAlignment = Alignment.Bottom) {
                            BodyFigure("${load.sets}", if (load.sets > 1) "séries enregistrées" else "série enregistrée")
                            BodyFigure("${load.muscles.size}", if (load.muscles.size > 1) "muscles sollicités" else "muscle sollicité")
                        }
                        Text("Le plus sollicité : ${load.muscles.first().labelFr.lowercase()}", style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = .82f))
                    }
                    HeatLegend()
                }
            }
        }
    }
    if (details && load != null && !load.resting) ModalBottomSheet(onDismissRequest = { details = false },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        LocalOpenDigitalBody.current?.let { open ->
            Button({ details = false; open() }, modifier = Modifier.padding(horizontal = Spacing.pageMargin).testTag("living-body-open-digital")) {
                Text("Traverser le temps dans le Corps numérique")
            }
        }
        BodyDetails(load)
    }
}

@Composable
private fun BodyFigure(value: String, label: String) {
    Column {
        Text(value, style = SportType.hero.copy(fontSize = 56.sp, lineHeight = 54.sp), color = Color.White)
        Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = .66f))
    }
}

@Composable
private fun HeatLegend() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.width(72.dp).height(6.dp).clip(RoundedCornerShape(50)).background(Brush.horizontalGradient(listOf(HoloGold, HoloAmber, HoloEmber))))
        Text("peu → beaucoup · estimé d'après tes séries, pas une mesure", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = .55f))
    }
}

/** Le détail : chaque muscle sollicité, sa chaleur et ses séries pondérées par rôle. */
@Composable
private fun BodyDetails(load: BodyLoad2027.Load) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.pageMargin).padding(bottom = 28.dp)
        .testTag("living-body-sheet"), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Ce que tes séries ont fait travailler", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        Text("${load.sets} série${if (load.sets > 1) "s" else ""} sur ${load.sessions} séance${if (load.sessions > 1) "s" else ""} ces ${BodyLoad2027.WINDOW_DAYS} derniers jours. " +
            "Un muscle principal compte une série, un secondaire une demi, un stabilisateur un quart. Appui long sur un muscle pour le questionner." +
            if (load.mappedSets < load.sets) " ${load.sets - load.mappedSets} série${if (load.sets - load.mappedSets > 1) "s" else ""} sans fiche anatomique ne colore${if (load.sets - load.mappedSets > 1) "nt" else ""} rien." else "",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        load.muscles.forEach { m ->
            // P1 : chaque muscle se questionne (appui long ou action TalkBack « Demander »).
            Column(Modifier.askable(com.programmesport.experience.copilot.SelfNode.Muscle(m.id.value), m.labelFr)
                .semantics(mergeDescendants = true) { }.testTag("living-body-muscle-${m.id.value}"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(m.labelFr, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Text(com.programmesport.number(Math.round(m.weightedSets * 10) / 10.0), style = SportType.metric.copy(fontSize = 22.sp, lineHeight = 22.sp))
                }
                Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                    Box(Modifier.fillMaxWidth(m.intensity.coerceAtLeast(.04f)).fillMaxHeight().clip(RoundedCornerShape(50))
                        .background(Brush.horizontalGradient(listOf(HoloGold, HoloAmber, HoloEmber))))
                }
            }
        }
    }
}
