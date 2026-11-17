@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.programmesport.adaptive

import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.programmesport.Exercise
import com.programmesport.Session
import com.programmesport.anatomy.Highlight
import com.programmesport.anatomy.HighlightRole
import com.programmesport.anatomy.StructureId
import com.programmesport.experience.chapters.*
import com.programmesport.experience.copilot.AskAction
import com.programmesport.experience.copilot.SelfNode
import com.programmesport.experience.copilot.SelfWorld
import com.programmesport.experience.self.SelfKnowledge
import com.programmesport.experience.timeline.LifeTimeline
import com.programmesport.experience.training.DurationView
import com.programmesport.experience.training.SessionReport
import com.programmesport.experience.training.TrainingReports
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * P10 — CHAPITRES, GALERIE, COUP D'ŒIL. L'histoire sportive personnelle comme un livre qu'on feuillette : chaque année
 * est une couverture avec le relief de ses mois ; chaque mois, un chapitre composé de ses vrais moments (premières fois,
 * records battus dans le journal, reprises, objectifs atteints), de son corps estimé et des signatures de ses séances.
 * La Galerie est le mur de toutes les signatures ; le Coup d'œil, ce que l'écran d'accueil montrera hors de l'application.
 * Tout se touche et mène à son objet ; ce qui s'y ouvre (bilan, activité, test) ramène au chapitre.
 */
private val Ink = Color(0xFF0C0810)
private val Violet = Color(0xFFB9A6FF)
private val Teal = Color(0xFF5FE0C0)
private val Gold = Color(0xFFE9B865)
private val Ember = Color(0xFFFF6A4A)

private fun momentColor(k: MomentKind) = when (k) {
    MomentKind.RECORD_LOAD, MomentKind.RECORD_DISTANCE, MomentKind.RECORD_TEST -> Gold
    MomentKind.GOAL -> Teal; MomentKind.RETURN -> Ember; MomentKind.BEGINNING -> Violet; MomentKind.FIRST -> Color.White.copy(alpha = .75f)
}

private data class StoryData(val book: ChapterBook, val reports: Map<String, SessionReport>, val recordSessions: Set<String>, val wall: RecordsWallScene)

/** Hôte : la vue (chapitres, galerie, coup d'œil) et le chapitre ouvert survivent au retour d'un bilan ou d'une activité. */
@Composable
internal fun Story2027(world: SelfWorld?, exercises: Map<String, Exercise>, live: Session?, act: (AskAction) -> Unit, openRecap: (String) -> Unit, preparedBook: ChapterBook? = null, bookPreparedByHost: Boolean = false) {
    val motion = rememberSportMotion()
    var view by rememberSaveable { mutableStateOf("chapters") }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    // Keep the gallery choice while its reading is refreshed; leaving the view still resets it.
    var galleryOnlyRecords by rememberSaveable(view) { mutableStateOf(false) }
    // Retain only the opened IDs while readings change; leaving the view clears them.
    var recordHistoryIds by rememberSaveable(view) { mutableStateOf(emptyList<String>()) }
    val recordsListState = rememberSaveable(view, saver = LazyListState.Saver) { LazyListState() }
    val galleryGridState = rememberSaveable(view, saver = LazyGridState.Saver) { LazyGridState() }
    // Key the state slot with equality, without hashing the complete journal into a movable group.
    // A changed world owns a fresh empty slot immediately; cancelled work retains only its old slot.
    var data by remember(world, preparedBook, bookPreparedByHost) { mutableStateOf<StoryData?>(null) }
    LaunchedEffect(world, preparedBook, bookPreparedByHost) {
        val w = world ?: return@LaunchedEffect
        // The host already owns this computation: do not launch a competing cold read.
        if (bookPreparedByHost && preparedBook == null) return@LaunchedEffect
        withContext(Dispatchers.Main.immediate) {
            data = withContext(Dispatchers.Default) {
                runCatching {
                    val book = preparedBook ?: Chapters.book(w)
                    val reports = w.sessions.filter { it.finished != null }.associate { s ->
                        s.id to TrainingReports.of(s, exercises, DurationView.Elapsed(s.finished!! - s.started), w.zone)
                    }
                    val records = book.years.flatMap { it.months }.flatMap { it.moments }.mapNotNull { (it.node as? SelfNode.SetRecord)?.sessionId }.toSet()
                    StoryData(book, reports, records, RecordsWall.scene(w))
                }.getOrNull()
            }
        }
    }
    BackHandler(enabled = openId != null) { openId = null }
    val tabsScroll = rememberScrollState()
    Column(Modifier.fillMaxSize().testTag("story")) {
        Row(Modifier.fillMaxWidth().rightOverflowFade(tabsScroll).horizontalScroll(tabsScroll).padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("chapters" to "Chapitres", "records" to "Records", "gallery" to "Galerie", "glance" to "Coup d'œil", "self" to "Ce que je sais").forEach { (k, l) ->
                FilterChip(view == k, { view = k; if (k != "chapters") openId = null }, { Text(l) }, Modifier.testTag("story-view-$k"))
            }
        }
        val d = data
        when {
            world != null && d == null && preparedBook != null && view == "chapters" && openId == null ->
                Book2027(preparedBook, act) { openId = it }
            world == null || d == null -> Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                Text("Lecture de ton histoire…", Modifier.testTag("story-loading"))
            }
            view == "gallery" -> Gallery2027(d, openRecap, galleryOnlyRecords, galleryGridState) { galleryOnlyRecords = it }
            view == "records" -> RecordsWall2027(d, act, openRecap, recordHistoryIds, recordsListState) { id ->
                recordHistoryIds = if (id in recordHistoryIds) recordHistoryIds.filterNot { it == id } else recordHistoryIds + id
            }
            view == "glance" -> Glance2027(remember(world, live) { Glance.snapshot(world, live) })
            view == "self" -> SelfKnowledge2027(
                world.knowledge ?: SelfKnowledge.empty("Relecture des sources en cours. Aucun constat ancien affiché."),
                act,
            )
            else -> AnimatedContent(openId?.let(d.book::month), transitionSpec = {
                if (motion) (fadeIn(tween(260)) + slideInVertically(tween(320)) { it / 12 }) togetherWith fadeOut(tween(160))
                else EnterTransition.None togetherWith ExitTransition.None
            }, label = "chapter") { opened ->
                if (opened == null) Book2027(d.book, act) { openId = it }
                else ChapterPage2027(world, d, opened, act, openRecap, { openId = it }, { view = "gallery" }) { openId = null }
            }
        }
    }
}

// ── Le livre : souvenirs, années, mois ─────────────────────────────────────────────────────────────────────────────────

@Composable
private fun Book2027(book: ChapterBook, act: (AskAction) -> Unit, open: (String) -> Unit) {
    LazyColumn(Modifier.fillMaxSize().testTag("story-book"), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("TON HISTOIRE", style = SportType.overline, color = MaterialTheme.colorScheme.primary)
                Text(book.firstDay?.let { "Depuis le ${DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH).format(it)}" } ?: "Le premier chapitre t'attend",
                    style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
                Text("Tirée de ton journal. Un record bat tout ce qui le précède.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        book.emptyFr?.let { e -> item { EmptyCard(e, "story-empty") } }
        if (book.memories.isNotEmpty()) item { Memories(book.memories, act) }
        items(book.years, key = { it.year }) { shelf -> YearCover(shelf, open, act) }
    }
}

@Composable
internal fun EmptyCard(text: String, tag: String) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().testTag(tag)) {
        Text(text, Modifier.padding(20.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Memories(memories: List<Memory>, act: (AskAction) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("story-memories")) {
        Text("CE JOUR-LÀ", style = SportType.overline, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            memories.forEach { m ->
                val u = universe(Universe.TODAY)
                Surface(onClick = { m.node?.let { act(AskAction.Open(it)) } }, shape = RoundedCornerShape(24.dp), color = Color.Transparent,
                    modifier = Modifier.widthIn(min = 220.dp, max = 300.dp).askable(m.node, m.titleFr).testTag("story-memory-${m.id}")) {
                    HeroBackground(u) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(m.offsetFr.uppercase(Locale.FRENCH), style = SportType.overline, color = u.onHeroMuted)
                            Text(m.titleFr, style = MaterialTheme.typography.titleMedium, color = u.onHero)
                            Text(m.detailFr, style = MaterialTheme.typography.bodySmall, color = u.onHeroMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun YearCover(shelf: YearShelf, open: (String) -> Unit, act: (AskAction) -> Unit) {
    val c = shelf.chapter
    Surface(shape = RoundedCornerShape(32.dp), color = Ink, contentColor = Color.White, modifier = Modifier.fillMaxWidth().testTag("story-year-${shelf.year}")) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${shelf.year}", style = SportType.hero.copy(fontSize = 72.sp, lineHeight = 70.sp),
                    modifier = Modifier.clickable(role = Role.Button) { open(c.id) }.semantics { heading(); contentDescription = "Année ${shelf.year}, ouvrir son chapitre" }
                        .testTag("story-year-open-${shelf.year}"))
                c.kickerFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Gold, modifier = Modifier.padding(bottom = 10.dp).weight(1f)) }
            }
            Figures(c.figures, dark = true)
            MonthRelief(shelf, open)
            Text(c.storyFr, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = .82f))
            c.moments.take(3).forEach { moment ->
                MomentLine(moment, dark = true, onClick = moment.node?.let { node -> { act(AskAction.Open(node)) } })
            }
            TextButton({ open(c.id) }, Modifier.testTag("story-year-read-${shelf.year}")) { Text("Lire l'année", color = Violet) }
        }
    }
}

/** Les mois d'une année en relief : une colonne par mois du journal, hauteur = nombre d'activités ; un mois vide reste un trait. */
@Composable
private fun MonthRelief(shelf: YearShelf, open: (String) -> Unit) {
    val months = shelf.months.reversed()
    val large = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.3f
    val top = months.maxOfOrNull { it.figures.activities }?.coerceAtLeast(1) ?: 1
    val motion = rememberSportMotion()
    val rise = remember(shelf.year, motion) { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(shelf.year, motion) { if (motion) rise.animateTo(1f, tween(900, 120, FastOutSlowInEasing)) }
    Row(Modifier.fillMaxWidth().height(96.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
        months.forEach { m ->
            val n = m.figures.activities
            // Grand texte : l'initiale seule, le nom entier reste dans la description TalkBack.
            val label = Chapters.monthFr(YearMonth.from(m.from)).substringBefore(' ').take(if (large) 1 else 3)
            Column(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) { open(m.id) }
                .askable(SelfNode.Period(m.from, m.until), Chapters.monthFr(YearMonth.from(m.from)),
                    openAction = { open(m.id) }, askActionLabelFr = "Demander")
                .semantics { contentDescription = "${Chapters.monthFr(YearMonth.from(m.from))} : ${if (n == 0) "aucune activité" else "$n activité${if (n > 1) "s" else ""}"}${m.kickerFr?.let { ", $it" } ?: ""}" }
                .testTag("chapter-month-${m.id}"), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                Canvas(Modifier.fillMaxWidth().weight(1f)) {
                    val h = if (n == 0) 0f else (size.height * n / top * rise.value).coerceAtLeast(6f)
                    if (n == 0) drawLine(Color.White.copy(alpha = .25f), Offset(size.width * .2f, size.height - 1f), Offset(size.width * .8f, size.height - 1f), 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f)))
                    else drawRoundRect(Brush.verticalGradient(listOf(if (m.kickerFr != null) Gold else Violet, Violet.copy(alpha = .35f)), size.height - h, size.height),
                        Offset(size.width * .15f, size.height - h), Size(size.width * .7f, h), CornerRadius(6f))
                }
                Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = .6f), maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun Figures(f: ChapterFigures, dark: Boolean) {
    val ink = if (dark) Color.White else MaterialTheme.colorScheme.onSurface
    val muted = if (dark) Color.White.copy(alpha = .62f) else MaterialTheme.colorScheme.onSurfaceVariant
    FlowRow(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("chapter-figures")) {
        @Composable fun fig(v: String, l: String) = Column {
            Text(v, style = SportType.metric.copy(fontSize = 30.sp, lineHeight = 32.sp), color = ink)
            Text(l, style = MaterialTheme.typography.labelSmall, color = muted)
        }
        fig("${f.activities}", if (f.activities > 1) "activités" else "activité")
        fig("${f.activeDays}", if (f.activeDays > 1) "jours actifs" else "jour actif")
        f.distanceM?.let { fig(LifeTimeline.distanceFr(it), "parcourus") }
        f.knownSeconds?.let { fig(LifeTimeline.durationFr(it), if (f.unknownDuration > 0) "connues · ${f.unknownDuration} sans durée" else "d'effort connu") }
    }
}

@Composable
private fun MomentLine(m: Moment, dark: Boolean, onClick: (() -> Unit)?) {
    val muted = if (dark) Color.White.copy(alpha = .62f) else MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
        .askable(m.node, m.titleFr, openAction = onClick, askActionLabelFr = "Demander")
        .semantics { contentDescription = "${m.kind.labelFr}, ${DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH).format(m.day)} : ${m.titleFr}. ${m.detailFr}. Source : ${m.sourceFr}." }
        .padding(vertical = 6.dp).testTag("chapter-moment-${m.id}"),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = 4.dp).size(10.dp).clip(CircleShape).background(momentColor(m.kind)))
        Column(Modifier.weight(1f)) {
            Text("${m.kind.labelFr.uppercase(Locale.FRENCH)} · ${DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH).format(m.day)}", style = SportType.overline, color = momentColor(m.kind))
            Text(m.titleFr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = if (dark) Color.White else MaterialTheme.colorScheme.onSurface)
            Text(m.detailFr, style = MaterialTheme.typography.bodySmall, color = muted)
            Text(m.sourceFr, style = MaterialTheme.typography.labelSmall, color = muted.copy(alpha = .8f))
        }
    }
}

// ── Un chapitre ─────────────────────────────────────────────────────────────────────────────────────────────────────

@Composable
private fun ChapterPage2027(
    world: SelfWorld,
    d: StoryData,
    c: Chapter,
    act: (AskAction) -> Unit,
    openRecap: (String) -> Unit,
    openChapter: (String) -> Unit,
    gallery: () -> Unit,
    close: () -> Unit,
) {
    var share by rememberSaveable { mutableStateOf(false) }
    val u = universe(Universe.TODAY)
    LazyColumn(Modifier.fillMaxSize().testTag("chapter-page"), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { TextButton(close, Modifier.testTag("chapter-back")) { Text("‹ Tous les chapitres") } }
        item {
            Surface(shape = RoundedCornerShape(32.dp), color = Color.Transparent, modifier = Modifier.fillMaxWidth().testTag("chapter-cover")) {
                HeroBackground(u) {
                    Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text((c.kickerFr ?: if (c.scale == ChapterScale.YEAR) "L'année" else "Chapitre").uppercase(Locale.FRENCH), style = SportType.overline, color = u.onHeroMuted,
                            modifier = Modifier.testTag("chapter-kicker"))
                        Text(c.titleFr, style = MaterialTheme.typography.displaySmall, color = u.onHero, modifier = Modifier.semantics { heading() }.testTag("chapter-title"))
                        // IA-6 : un récit rédigé par l'IA en ligne sur les faits du chapitre ; la phrase de l'application reste dessous.
                        val chapterFacts = remember(c) { ChapterFacts.of(c) }
                        val told = rememberNarration(com.programmesport.FactNarrator.Scene.CHAPTER, chapterFacts, c.titleFr, enabled = c.figures.activities > 0)
                        told?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = u.onHero, modifier = Modifier.testTag("chapter-told")) }
                        Text(c.storyFr, style = if (told == null) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodySmall,
                            color = if (told == null) u.onHero else u.onHeroMuted, modifier = Modifier.testTag("chapter-story"))
                        if (told != null) Text("Récit rédigé par l'IA en ligne à partir des faits du chapitre.", style = MaterialTheme.typography.labelSmall, color = u.onHeroMuted)
                        c.comparedFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = u.onHeroMuted, modifier = Modifier.testTag("chapter-compared")) }
                    }
                }
            }
        }
        c.emptyFr?.let { e -> item { EmptyCard(e, "chapter-empty") } }
        if (c.figures.activities > 0) item {
            Surface(shape = RoundedCornerShape(28.dp), color = Ink, contentColor = Color.White, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Figures(c.figures, dark = true)
                    if (c.scale == ChapterScale.MONTH) WeekRelief(Chapters.weeks(world, c))
                    else d.book.years.firstOrNull { it.chapter.id == c.id }?.let { MonthRelief(it, openChapter) }
                    if (c.figures.lanes.size > 1) Text(c.figures.lanes.joinToString(" · ") { "${it.lane.labelFr} ${it.count}" }, style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = .7f))
                }
            }
        }
        val shown = c.moments.filter { it.kind != MomentKind.FIRST }
        val firsts = c.moments.filter { it.kind == MomentKind.FIRST }
        if (shown.isNotEmpty() || firsts.isNotEmpty()) item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.testTag("chapter-moments")) {
                Text("CE QUI S'EST PASSÉ", style = SportType.overline, color = MaterialTheme.colorScheme.onSurfaceVariant)
                shown.forEach { m -> MomentLine(m, dark = false, onClick = m.node?.let { n -> { act(AskAction.Open(n)) } }) }
                if (firsts.isNotEmpty()) Text("Premières fois : " + firsts.joinToString(", ") { it.titleFr }, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp).testTag("chapter-firsts"))
            }
        }
        if (c.periods.isNotEmpty()) item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("chapter-periods")) {
                Text("PÉRIODES", style = SportType.overline, color = MaterialTheme.colorScheme.onSurfaceVariant)
                c.periods.forEach { p ->
                    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Text("${p.kind.labelFr} · ${p.titleFr}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(p.detailFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (c.body.isNotEmpty()) item { ChapterBody(c) }
        if (c.signatures.isNotEmpty()) item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("chapter-signatures")) {
                Text("SIGNATURES · ${c.signatures.size}", style = SportType.overline, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    c.signatures.takeLast(12).reversed().forEach { id -> d.reports[id]?.let { r -> SignatureTile(r, id in d.recordSessions, Modifier.width(112.dp)) { openRecap(id) } } }
                }
                TextButton(gallery, Modifier.testTag("chapter-gallery")) { Text("Toute la galerie") }
            }
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ act(AskAction.OpenTimeline(c.from)) }, Modifier.testTag("chapter-open-thread")) { Text("Voir dans le Fil") }
                if (c.figures.activities > 0) Button({ share = true }, Modifier.testTag("chapter-share")) { Text("Montrer ce chapitre") }
            }
        }
    }
    if (share) ShareSheet(c) { share = false }
}

/** Les semaines du mois : une barre par semaine ISO, hauteur = activités ; aucune semaine n'est lissée ni inventée. */
@Composable
private fun WeekRelief(weeks: List<Pair<String, Int>>) {
    val top = weeks.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
    Row(Modifier.fillMaxWidth().height(64.dp).testTag("chapter-weeks"), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
        weeks.forEach { (label, n) ->
            Column(Modifier.weight(1f).fillMaxHeight().semantics(mergeDescendants = true) { contentDescription = "Semaine ${label.drop(1)} : $n activité${if (n > 1) "s" else ""}" },
                horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.fillMaxWidth().weight(1f)) {
                    val h = if (n == 0) 2f else size.height * n / top
                    drawRoundRect(if (n == 0) Color.White.copy(alpha = .2f) else Teal, Offset(size.width * .2f, size.height - h), Size(size.width * .6f, h), CornerRadius(5f))
                }
                Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = .55f), maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun ChapterBody(c: Chapter) {
    val ops by produceState<NativeDrawOps?>(null, c.id) {
        withContext(Dispatchers.Main.immediate) {
            value = withContext(Dispatchers.Default) {
                runCatching { compileHolo(c.bodyHighlights.map { (id, v) -> Highlight(StructureId(id), role = when { v >= .6f -> HighlightRole.PRIMARY; v >= .3f -> HighlightRole.SECONDARY; else -> HighlightRole.STABILIZER }, intensity = v.coerceIn(.15f, 1f)) }) }.getOrNull()
            }
        }
    }
    Surface(shape = RoundedCornerShape(28.dp), color = Ink, contentColor = Color.White, modifier = Modifier.fillMaxWidth().testTag("chapter-body")) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("LE CORPS DE CE CHAPITRE · ESTIMATION", style = SportType.overline, color = Color.White.copy(alpha = .7f))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(width = 150.dp, height = 170.dp), contentAlignment = Alignment.Center) {
                    ops?.let { o -> Canvas(Modifier.fillMaxSize()) {
                        drawIntoCanvas { o.draw(it.nativeCanvas, size.width, size.height) }
                        val step = 8.dp.toPx(); var x = -size.height
                        while (x < size.width) { drawLine(Color.White.copy(alpha = .05f), Offset(x, size.height), Offset(x + size.height, 0f), 1.2f); x += step }
                    } } ?: CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    c.body.forEach { (n, v) -> Column { Text(n, style = MaterialTheme.typography.titleSmall, color = Color.White); Text(v, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = .6f)) } }
                }
            }
            Text("Estimé d'après tes séries : pas une fatigue, pas une récupération.", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = .6f))
        }
    }
}

/**
 * La carte 4:5 du chapitre, telle qu'elle partira : le bitmap rendu par [ChapterShareImage] depuis [Chapters.shareFr],
 * jamais une seconde mise en page. TalkBack en lit le texte exact.
 */
@Composable
internal fun ChapterCard2027(chapter: Chapter, image: Bitmap?) {
    val text = remember(chapter) { Chapters.shareFr(chapter) }
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().aspectRatio(4f / 5f).clip(RoundedCornerShape(32.dp))
            .semantics { contentDescription = "Image du chapitre : $text" }.testTag("chapter-share-card"),
    ) {
        if (image == null) Box(contentAlignment = Alignment.Center) { CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(28.dp)) }
        else Image(image.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().testTag("chapter-share-image"))
    }
}

/**
 * Montrer : on voit exactement l'image et le texte qui partiront, et ce qui reste privé, avant le partage du téléphone.
 * L'image passe par un URI temporaire en lecture seule ; annuler le sélecteur l'efface aussitôt.
 */
@Composable
private fun ShareSheet(c: Chapter, dismiss: () -> Unit) {
    val text = remember(c.id) { Chapters.shareFr(c) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val image by produceState<Bitmap?>(null, c.id) {
        withContext(Dispatchers.Main.immediate) {
            value = withContext(Dispatchers.Default) { runCatching { ChapterShareImage.render(context, c) }.getOrNull() }
        }
    }
    // Survit à la rotation : le retour du sélecteur retrouve son fichier.
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    val chooser = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        pending?.let { ChapterShareImage.finished(context, it) }
        pending = null
        dismiss()
    }
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), modifier = Modifier.testTag("chapter-share-sheet")) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Ce qui sera montré", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            ChapterCard2027(c, image)
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                Text(text, Modifier.padding(16.dp).testTag("chapter-share-text"), style = MaterialTheme.typography.bodyMedium)
            }
            Text("Reste privé : le corps estimé, les douleurs, la santé et tes notes. Rien ne part sans ton choix dans le partage du téléphone ; l'image n'est pas enregistrée dans ta galerie.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("chapter-share-private"))
            Button({
                val bitmap = image ?: return@Button
                scope.launch {
                    failed = false
                    val name = withContext(Dispatchers.IO) { runCatching { ChapterShareImage.prepare(context, bitmap) }.getOrNull() }
                    if (name == null) { failed = true; return@launch }
                    pending = name
                    runCatching { chooser.launch(ChapterShareImage.chooser(context, name, c.titleFr)) }
                        .onFailure { ChapterShareImage.delete(context, name); pending = null; failed = true }
                }
            }, Modifier.fillMaxWidth().testTag("chapter-share-image-send"), enabled = image != null && pending == null) { Text("Partager l'image") }
            if (failed) Text("L'image n'a pas pu être préparée ; rien n'est parti. Le partage du texte reste possible.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite }.testTag("chapter-share-image-failed"))
            OutlinedButton({
                runCatching { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), c.titleFr)) }
                dismiss()
            }, Modifier.fillMaxWidth().testTag("chapter-share-send")) { Text("Partager le texte") }
            TextButton(dismiss, Modifier.fillMaxWidth().testTag("chapter-share-cancel")) { Text("Annuler") }
        }
    }
}

// ── Le mur des records ──────────────────────────────────────────────────────────────────────────────────────────────

/**
 * Le mur des records (DIRECTION-CLAUDE §8.3) : chaque record réel, son chiffre en Barlow géant et son unité à côté, sa
 * date, ce qu'il a battu, son historique et la signature de sa séance. Toucher ouvre la source ; TalkBack lit la ligne
 * entière et propose les mêmes gestes en actions.
 */
@Composable
private fun RecordsWall2027(d: StoryData, act: (AskAction) -> Unit, openRecap: (String) -> Unit,
    historyIds: List<String>, listState: LazyListState, toggleHistory: (String) -> Unit) {
    val wall = d.wall
    LazyColumn(Modifier.fillMaxSize().testTag("records-wall"), state = listState, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("MUR DES RECORDS", style = SportType.overline, color = MaterialTheme.colorScheme.primary)
                Text(if (wall.records.isEmpty()) "Aucun record pour l'instant" else "${wall.records.size} record${if (wall.records.size > 1) "s" else ""}, chacun prouvé par ton journal",
                    style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                Text(wall.ruleFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("records-rule"))
            }
        }
        wall.emptyFr?.let { e -> item { EmptyCard(e, "records-empty") } }
        items(wall.records, key = { it.id }) { r ->
            RecordCard(r, r.sessionId?.let(d.reports::get), act, openRecap, r.id in historyIds) { toggleHistory(r.id) }
        }
    }
}

@Composable
private fun RecordCard(r: WallRecord, report: SessionReport?, act: (AskAction) -> Unit, openRecap: (String) -> Unit,
    history: Boolean, toggleHistory: () -> Unit) {
    val openSource = { r.node?.let { act(AskAction.Open(it)) } ?: Unit }
    // Le chiffre géant garde 88 dp quelle que soit la taille de texte : déjà lisible à bout de bras, il ne déborde jamais.
    val heroSize = with(androidx.compose.ui.platform.LocalDensity.current) { 88.dp.toSp() }
    val heroLine = with(androidx.compose.ui.platform.LocalDensity.current) { 84.dp.toSp() }
    Surface(onClick = openSource, shape = RoundedCornerShape(28.dp), color = Ink, contentColor = Color.White,
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            role = Role.Button
            contentDescription = r.descriptionFr
            stateDescription = if (history) "Historique ouvert" else "Historique fermé"
            customActions = listOfNotNull(
                androidx.compose.ui.semantics.CustomAccessibilityAction("Ouvrir la source") { openSource(); true },
                report?.let { androidx.compose.ui.semantics.CustomAccessibilityAction("Ouvrir le bilan de la séance") { openRecap(r.sessionId!!); true } },
                androidx.compose.ui.semantics.CustomAccessibilityAction(if (history) "Masquer l'historique" else "Voir l'historique") { toggleHistory(); true },
            )
        }.testTag("record-${r.id}")) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${r.family.labelFr.uppercase(Locale.FRENCH)} · ${r.protocolFr.uppercase(Locale.FRENCH)}", style = SportType.overline, color = Gold)
            Text(r.titleFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            // Le chiffre en Barlow géant, son unité plus petite à côté ; borné en grand texte pour ne jamais couper.
            FlowRow(verticalArrangement = Arrangement.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(r.valueFr, style = SportType.hero.copy(fontSize = heroSize, lineHeight = heroLine),
                    maxLines = 1, softWrap = false, modifier = Modifier.testTag("record-value-${r.id}"))
                Column(Modifier.padding(bottom = 10.dp)) {
                    Text(r.unitFr, style = SportType.metricUnit, color = Color.White.copy(alpha = .8f))
                    r.detailFr?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = .8f)) }
                }
            }
            Text("Le ${RecordsWallDates.fr(r.day)} · ${if(r.lowerIsBetter) "en dessous de" else "au-dessus de"} ${r.previous.valueFr} ${r.unitFr} (${RecordsWallDates.fr(r.previous.day)})",
                style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = .78f))
            Text(r.sourceFr, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = .6f))
            RecordSteps(r)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (report != null) Surface(onClick = { openRecap(r.sessionId!!) }, shape = RoundedCornerShape(18.dp), color = Color.White.copy(alpha = .06f),
                    modifier = Modifier.size(56.dp).testTag("record-signature-${r.id}")) {
                    SignatureArt(report, Modifier.fillMaxSize().padding(4.dp), animate = false, rings = false)
                }
                TextButton(toggleHistory, Modifier.heightIn(min = 48.dp).testTag("record-history-toggle-${r.id}")) {
                    Text(if (history) "Masquer l'historique" else "Historique · ${r.improvements} amélioration${if (r.improvements > 1) "s" else ""}", color = Violet)
                }
            }
            if (history) Column(Modifier.testTag("record-history-${r.id}"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                r.history.reversed().forEachIndexed { i, step ->
                    val first = i == r.history.lastIndex
                    Text("${RecordsWallDates.fr(step.day)} · ${step.valueFr} ${r.unitFr}${step.detailFr?.let { " $it" } ?: ""}${if (first) " · première référence" else ""}",
                        style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = if (i == 0) 1f else .7f))
                }
            }
        }
    }
}

/** Les améliorations successives, de la première référence au record : une marche d'or par amélioration. */
@Composable
private fun RecordSteps(r: WallRecord) {
    val values = r.history.map { it.value }
    val lo = values.min(); val hi = values.max()
    Canvas(Modifier.fillMaxWidth().height(28.dp)) {
        val n = values.size
        val stepW = size.width / n
        values.forEachIndexed { i, v ->
            val f = if (hi == lo) 1f else ((v - lo) / (hi - lo)).toFloat()
            val h = size.height * (.25f + .75f * if (r.lowerIsBetter) 1f - f else f)
            drawRoundRect(if (i == n - 1) Gold else Color.White.copy(alpha = if (i == 0) .25f else .45f), Offset(i * stepW + 2f, size.height - h),
                Size(stepW - 4f, h), CornerRadius(4f))
        }
    }
}

private object RecordsWallDates {
    private val D = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH)
    fun fr(d: java.time.LocalDate): String = D.format(d)
}

// ── La Galerie ──────────────────────────────────────────────────────────────────────────────────────────────────────

@Composable
private fun SignatureTile(r: SessionReport, record: Boolean, modifier: Modifier = Modifier, open: () -> Unit) {
    Surface(onClick = open, shape = RoundedCornerShape(22.dp), color = Ink, contentColor = Color.White,
        modifier = modifier.askable(SelfNode.Session(r.sessionId), r.titleFr, openAction = open, askActionLabelFr = "Demander")
            .semantics { role = Role.Button; contentDescription = "${r.titleFr}, ${r.dateFr} : ${r.totals.setsDone} série${if (r.totals.setsDone > 1) "s" else ""}${if (record) ", record de charge" else ""}. Ouvrir le bilan." }
            .testTag("gallery-tile-${r.sessionId}")) {
        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box {
                SignatureArt(r, Modifier.fillMaxWidth(), animate = false, rings = false)
                if (record) Box(Modifier.align(Alignment.TopEnd).size(10.dp).clip(CircleShape).background(Gold))
            }
            Text(r.dateFr.substringAfter(' '), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = .72f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Gallery2027(d: StoryData, openRecap: (String) -> Unit, onlyRecords: Boolean,
    gridState: LazyGridState, chooseRecords: (Boolean) -> Unit) {
    // Le plus récent d'abord : les mois du livre, puis leurs séances closes dans l'ordre inverse du temps.
    val byMonth = d.book.years.flatMap { it.months }.map { m -> m to m.signatures.reversed().filter { it in d.reports && (!onlyRecords || it in d.recordSessions) } }
        .filter { it.second.isNotEmpty() }
    LazyVerticalGrid(GridCells.Adaptive(104.dp), Modifier.fillMaxSize().testTag("gallery"), state = gridState, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("GALERIE DES SIGNATURES", style = SportType.overline, color = MaterialTheme.colorScheme.primary)
                Text(if (d.reports.isEmpty()) "Ta galerie se remplira avec tes séances."
                    else "${d.reports.size} œuvre${if (d.reports.size > 1) "s" else ""}, chacune dessinée par une séance réelle", style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!onlyRecords, { chooseRecords(false) }, { Text("Toutes") }, Modifier.testTag("gallery-all"))
                    FilterChip(onlyRecords, { chooseRecords(true) }, { Text("Avec un record") }, Modifier.testTag("gallery-records"),
                        leadingIcon = { Box(Modifier.size(8.dp).clip(CircleShape).background(Gold)) })
                }
            }
        }
        if (d.reports.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
            EmptyCard("Aucune séance guidée close pour l'instant : chaque bilan ajoute ici sa signature.", "gallery-empty")
        } else if (byMonth.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
            EmptyCard("Aucune séance avec un record de charge dans le journal.", "gallery-empty-records")
        }
        byMonth.forEach { (chapter, list) ->
            item(span = { GridItemSpan(maxLineSpan) }, key = "h-${chapter.id}") {
                Text("${chapter.titleFr} · ${list.size}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 8.dp).semantics { heading() }.testTag("gallery-month-${chapter.id}"))
            }
            items(list, key = { it }) { id ->
                SignatureTile(d.reports[id]!!, id in d.recordSessions) { openRecap(id) }
            }
        }
    }
}

// ── Le Coup d'œil ───────────────────────────────────────────────────────────────────────────────────────────────────

@Composable
private fun Glance2027(g: GlanceSnapshot) {
    LazyColumn(Modifier.fillMaxSize().testTag("glance"), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("COUP D'ŒIL", style = SportType.overline, color = MaterialTheme.colorScheme.primary)
                Text("Ton écran d'accueil, sans ouvrir l'application", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                Text("Le widget de ton écran d'accueil.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("glance-pending"))
            }
        }
        item { val ops = rememberGlanceFigure(g); Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Wallpaper { Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { GlanceSmall(g, ops, Modifier.weight(1f)); Spacer(Modifier.weight(1f)) } }
            Wallpaper { GlanceWide(g, ops) }
        } }
        g.live?.let { l -> item { LiveNotice(l) } }
        item { Text(g.privacyFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("glance-privacy")) }
        item { GlancePin() }
    }
}

/**
 * Poser le widget sans quitter l'application, quand le lanceur le permet (aucune permission). Sinon, le geste du
 * téléphone est dit : appui long sur l'écran d'accueil, puis Widgets.
 */
@Composable
private fun GlancePin() {
    val context = LocalContext.current
    val manager = remember { android.appwidget.AppWidgetManager.getInstance(context) }
    val supported = remember { runCatching { manager.isRequestPinAppWidgetSupported }.getOrDefault(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("glance-pin")) {
        if (supported) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ runCatching { manager.requestPinAppWidget(android.content.ComponentName(context, GlanceSmallWidget::class.java), null, null) } },
                    Modifier.testTag("glance-pin-small")) { Text("Ajouter le petit") }
                Button({ runCatching { manager.requestPinAppWidget(android.content.ComponentName(context, GlanceWideWidget::class.java), null, null) } },
                    Modifier.testTag("glance-pin-wide")) { Text("Ajouter le grand") }
            }
        } else Text("Pour l'ajouter : appui long sur l'écran d'accueil, puis Widgets, puis Programme Sport.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("glance-pin-manual"))
    }
}

/** Un fond d'écran neutre pour montrer le widget dans son contexte. */
@Composable
private fun Wallpaper(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Brush.linearGradient(listOf(Color(0xFF1C2A3A), Color(0xFF3A2D4F), Color(0xFF203B3A)))).padding(16.dp)) { content() }
}

/** La figure du coup d'œil, compilée une seule fois et partagée par les deux tailles. */
@Composable
private fun rememberGlanceFigure(g: GlanceSnapshot): NativeDrawOps? {
    val ops by produceState<NativeDrawOps?>(null, g.highlights) {
        withContext(Dispatchers.Main.immediate) {
            value = withContext(Dispatchers.Default) {
                runCatching { compileHolo(g.highlights.map { (id, v) -> Highlight(StructureId(id), role = if (v >= .6f) HighlightRole.PRIMARY else HighlightRole.SECONDARY, intensity = v.coerceIn(.2f, 1f)) }) }.getOrNull()
            }
        }
    }
    return ops
}

@Composable
private fun GlanceFigure(ops: NativeDrawOps?, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) { ops?.let { o -> Canvas(Modifier.fillMaxSize().testTag("glance-figure")) { drawIntoCanvas { o.draw(it.nativeCanvas, size.width, size.height) } } } }
}

@Composable
private fun GlanceSmall(g: GlanceSnapshot, ops: NativeDrawOps?, modifier: Modifier) {
    Surface(shape = RoundedCornerShape(26.dp), color = Ink.copy(alpha = .92f), contentColor = Color.White,
        modifier = modifier.aspectRatio(1f).semantics { contentDescription = "Widget petit : ${g.weekFr}. ${g.body.joinToString(", ")}" }.testTag("glance-small")) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            GlanceFigure(ops, Modifier.weight(1f).fillMaxHeight())
            Column(horizontalAlignment = Alignment.End) {
                Text("${g.weekCount}", style = SportType.metric, maxLines = 1, softWrap = false)
                Text("cette\nsemaine", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = .7f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
            }
        }
    }
}

@Composable
private fun GlanceWide(g: GlanceSnapshot, ops: NativeDrawOps?) {
    Surface(shape = RoundedCornerShape(26.dp), color = Ink.copy(alpha = .92f), contentColor = Color.White,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = g.descriptionFr }.testTag("glance-wide")) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                GlanceFigure(ops, Modifier.size(width = 84.dp, height = 110.dp))
                Text("7 j · estimé", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = .6f), maxLines = 1, softWrap = false)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val l = g.live
                if (l != null) {
                    Text("EN COURS", style = SportType.overline, color = Ember)
                    Text(l.titleFr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2)
                    l.currentFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = .75f)) }
                    LinearProgressIndicator({ if (l.planned == 0) 0f else l.done.toFloat() / l.planned }, Modifier.fillMaxWidth().testTag("glance-live-progress"), color = Ember, trackColor = Color.White.copy(alpha = .15f))
                    Text(l.progressFr, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = .7f))
                } else if (g.next != null) {
                    Text(g.next!!.natureFr.uppercase(Locale.FRENCH), style = SportType.overline, color = Violet)
                    Text(g.next!!.titleFr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, modifier = Modifier.testTag("glance-next"))
                    Text(g.next!!.whenFr, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = .75f))
                } else {
                    Text("RIEN DE PRÉVU", style = SportType.overline, color = Violet)
                    Text("Aucune séance au planning", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("glance-nothing"))
                }
                Text(g.weekFr, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = .7f))
                Text(g.chapterFr, style = MaterialTheme.typography.labelSmall, color = Gold)
            }
        }
    }
}

/** La notification d'une séance en cours : son avancement, sans rien d'autre ; la notification Android réelle porte le même `GlanceLive`. */
@Composable
private fun LiveNotice(l: GlanceLive) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("NOTIFICATION DE SÉANCE EN COURS", style = SportType.overline, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest, modifier = Modifier.fillMaxWidth().testTag("glance-notification")) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Programme Sport", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Text(listOfNotNull(l.currentFr, l.progressFr).joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                LinearProgressIndicator({ if (l.planned == 0) 0f else l.done.toFloat() / l.planned }, Modifier.fillMaxWidth())
            }
        }
    }
}

/** Les faits d'un chapitre que l'IA en ligne peut raconter : la phrase de l'application, la comparaison, les moments, les périodes. */
internal object ChapterFacts {
    fun of(c: Chapter): List<String> = listOfNotNull(c.storyFr, c.kickerFr?.let { "Période marquante : $it" }, c.comparedFr) +
        c.moments.take(6).map { "Moment du ${it.day} : ${it.titleFr} · ${it.detailFr}" } +
        c.periods.take(3).map { "${it.titleFr} : ${it.detailFr}" }
}
