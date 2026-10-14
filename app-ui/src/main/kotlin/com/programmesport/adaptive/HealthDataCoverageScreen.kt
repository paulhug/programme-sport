package com.programmesport.adaptive

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.ScreenFailures
import com.programmesport.healtharchive.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.*

internal fun coverageSourceName(source: HealthImportSource) =
    if (source == HealthImportSource.SAMSUNG_DIRECT) "Samsung direct" else "Health Connect"

internal fun coverageReadTime(value: String, zone: ZoneId): String = runCatching {
    Instant.parse(value).atZone(zone).format(DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm", Locale.FRENCH))
}.getOrDefault("Date de lecture non vérifiable")

private const val ALL_PRODUCERS = "all"
private const val UNKNOWN_PRODUCER = "unknown"
private fun coverageProducerKey(application: String?) = application?.let { "application:$it" } ?: UNKNOWN_PRODUCER

private data class CoverageLocalState(
    val windows: HealthCoverageWindow,
    val milestones: Map<HealthImportSource, List<HealthImportRun>>,
    val pending: Map<HealthImportSource, List<PendingHealthImport>>,
)

/** Entry can live in Santé or the import hub. Metadata only; no provider call or auto-sync. */
@Composable internal fun HealthDataCoverageEntry(onOpen: () -> Unit, dataOverride: HealthDataStore? = null) {
    val context = LocalContext.current
    var lastRead by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(dataOverride) {
        try {
            val date = withContext(Dispatchers.IO) {
                val data = dataOverride ?: HealthDataFiles.open(context)
                data.importMilestones().values.flatten().filter { it.status == HealthImportStatus.CONFIRMED }
                    .mapNotNull { it.finishedAt }.maxByOrNull { Instant.parse(it) }
            }
            lastRead = date?.let { coverageReadTime(it, ZoneId.systemDefault()) }
        } catch (c: CancellationException) { throw c }
        catch (t: Throwable) { if (ScreenFailures.fatal(t)) throw t; failed = true }
    }
    SignatureSurface(SignatureTone.CALM, Modifier.testTag("health-coverage-entry").clickable(role = Role.Button, onClick = onOpen)) {
        Overline("VOS SOURCES, VOTRE HISTORIQUE")
        Text("État de mes données", style = MaterialTheme.typography.headlineSmall)
        Text("Un calendrier pour voir ce qui est présent et ce qui reste à vérifier.", style = MaterialTheme.typography.bodyMedium)
        Text(when {
            failed -> "Bilan local à relire · vos archives restent accessibles"
            lastRead != null -> "Fin des pages confirmées · $lastRead"
            else -> "Couverture, catégories et dernières lectures →"
        }, style = MaterialTheme.typography.labelLarge)
    }
}

/** User-verifiable presence in a bounded month. Source dates and import times remain distinct;
 * an empty cell means no current record begins that day, never 'you did no activity'. */
@Composable internal fun HealthDataCoverageScreen(
    dismiss: () -> Unit,
    archive: () -> Unit,
    sources: () -> Unit,
    dataOverride: HealthDataStore? = null,
    initialMonth: YearMonth = YearMonth.now(),
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val zone = ZoneId.systemDefault()
    var monthText by rememberSaveable { mutableStateOf(initialMonth.toString()) }
    var selectedSource by rememberSaveable { mutableStateOf(HealthImportSource.SAMSUNG_DIRECT.name) }
    var category by rememberSaveable { mutableStateOf("Tout") }
    var producerKey by rememberSaveable { mutableStateOf(ALL_PRODUCERS) }
    var selectedDayText by rememberSaveable { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<CoverageLocalState?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf(false) }
    var information by rememberSaveable { mutableStateOf(false) }
    var producerInformation by rememberSaveable { mutableStateOf(false) }
    val month = YearMonth.parse(monthText)
    val source = HealthImportSource.valueOf(selectedSource)
    val dates = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH)
    val monthLabel = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRENCH)
    val currentMonth = YearMonth.now(zone)
    val through = if (month == currentMonth) LocalDate.now(zone) else month.atEndOfMonth()

    DisposableEffect(context, lifecycle) {
        val release = HealthWindowPrivacy.acquire(context.healthActivity()?.window)
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) retry++ }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); release() }
    }
    LaunchedEffect(monthText, retry, dataOverride) {
        result = null; loading = true; error = false
        try {
            result = withContext(Dispatchers.IO) {
                val data = dataOverride ?: HealthDataFiles.open(context)
                val from = month.atDay(1).atStartOfDay(zone).toInstant()
                val until = through.plusDays(1).atStartOfDay(zone).toInstant()
                // A historical cache is rebuilt only for this displayed month. Bound total work
                // as well as each source page; an incomplete classification stays visible.
                data.retryCoverageProblems(from, until)
                var pages = 0
                var bytes = 0L
                while(pages < 64 && bytes < 64L * 1024 * 1024) {
                    ensureActive()
                    val budget = (64L * 1024 * 1024 - bytes).coerceAtMost(ArchiveLimits.MAX_PAGE_BYTES.toLong()).toInt()
                    val pageBytes = data.indexCoveragePage(from, until, budget) ?: break
                    pages++; bytes += pageBytes; yield()
                }
                val window = data.coverageWindow(month.atDay(1), through, zone)
                ensureActive()
                CoverageLocalState(window, data.importMilestones(), HealthCoverage.sources.associateWith { data.pendingImports(it) })
            }
        } catch (c: CancellationException) { throw c }
        catch (t: Throwable) { if (ScreenFailures.fatal(t)) throw t; error = true }
        finally { loading = false }
    }
    BackHandler { dismiss() }
    Page("État de mes données", "Ce qui est réellement présent sur cet appareil") {
        TextButton(dismiss) { Text("Retour") }
        // Fixed actions remain reachable during slow IO, limited windows and errors.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(archive, Modifier.weight(1f)) { Text("Toutes mes données") }
            OutlinedButton(sources, Modifier.weight(1f)) { Text("Sources et diagnostic") }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HealthCoverage.sources.forEach { item ->
                FilterChip(source == item, {
                    selectedSource = item.name; producerKey = ALL_PRODUCERS; category = "Tout"; selectedDayText = null
                }, label = { Text(coverageSourceName(item)) }, modifier = Modifier.testTag("coverage-source-${item.name}"))
            }
        }
        Text(month.format(monthLabel).replaceFirstChar { it.titlecase(Locale.FRENCH) }, style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().testTag("coverage-month"))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton({ monthText = month.minusMonths(1).toString(); selectedDayText = null }, Modifier.size(48.dp)
                .semantics { contentDescription = "Mois précédent" }.testTag("coverage-previous-month")) { Text("‹", style = MaterialTheme.typography.headlineMedium) }
            TextButton({ monthText = currentMonth.toString(); selectedDayText = null }, enabled = month != currentMonth, modifier = Modifier.weight(1f)) { Text("Revenir à ce mois") }
            IconButton({ monthText = month.plusMonths(1).toString(); selectedDayText = null }, enabled = month < currentMonth, modifier = Modifier.size(48.dp)
                .semantics { contentDescription = "Mois suivant" }.testTag("coverage-next-month")) { Text("›", style = MaterialTheme.typography.headlineMedium) }
        }
        when {
            loading -> {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text("Lecture du calendrier local…", style = MaterialTheme.typography.bodyMedium)
            }
            error -> {
                EmptyState(SportIcons.Sync, "Le bilan ne peut pas être lu", "Aucune absence de données n’est déduite de cette erreur. Vos archives sont conservées.")
                TextButton({ retry++ }) { Text("Réessayer") }
            }
            else -> result?.let { local ->
                val sourceChannel = local.windows.channels.single { it.source == source }
                val canChooseProducer = source == HealthImportSource.HEALTH_CONNECT && sourceChannel.producerCoverageComplete
                val effectiveProducerKey = if(canChooseProducer)producerKey else ALL_PRODUCERS
                val selectedProducer = if(effectiveProducerKey == ALL_PRODUCERS)null else
                    sourceChannel.producers.firstOrNull { coverageProducerKey(it.application) == effectiveProducerKey }
                        ?: HealthCoverageProducer(if(effectiveProducerKey == UNKNOWN_PRODUCER)null else effectiveProducerKey.removePrefix("application:"), emptyList(), emptyMap(), 0)
                val channel = selectedProducer?.let { sourceChannel.copy(days=it.days,categories=it.categories,records=it.records,archiveFrom=null,archiveUntil=null) } ?: sourceChannel
                val producerChoices = sourceChannel.producers + listOfNotNull(selectedProducer?.takeIf { selected -> sourceChannel.producers.none { it.application == selected.application } })
                val unknownNames = HealthProducerLabels.unknownNames(producerChoices.map { it.application })
                fun producerName(application:String?) = if(application == null) "Application non renseignée"
                    else HealthProducerLabels.known(application) ?: unknownNames.getValue(application)
                val producerLabel = selectedProducer?.let { producerName(it.application) }
                if(source == HealthImportSource.HEALTH_CONNECT) {
                    SectionHeader("Applications productrices")
                    Text("Le canal Health Connect et l’application ayant produit chaque enregistrement sont deux informations distinctes.",style=MaterialTheme.typography.bodySmall)
                    if(!sourceChannel.producerCoverageComplete) {
                        HealthSourceState("Classement par application incomplet", if(local.windows.limited) "Ce mois dépasse le plafond du bilan. Les comptes et la provenance ne peuvent pas être établis dans cette vue ; ouvrez toutes les données."
                            else "${coverageRecords(sourceChannel.producerRecordsUnclassified)} ne ${if(sourceChannel.producerRecordsUnclassified==1) "peut" else "peuvent"} pas être ${if(sourceChannel.producerRecordsUnclassified==1) "classé" else "classés"} dans cette vue. ${if(sourceChannel.producerRecordsUnreadable>0) "La source locale de ${coverageRecords(sourceChannel.producerRecordsUnreadable)} ne peut pas être relue. Les enregistrements lisibles restent pris en compte. " else ""}Le calendrier du canal reste consultable ; aucune provenance manquante n’est attribuée à Samsung.",
                            retry=if(local.windows.limited)archive else ({retry++; Unit}),retryLabel=if(local.windows.limited)"Explorer l’archive" else if(sourceChannel.producerRecordsUnreadable>0)"Réessayer la lecture locale" else "Reprendre le classement",modifier=Modifier.testTag("coverage-producer-incomplete"))
                    } else {
                        Row(Modifier.horizontalScroll(rememberScrollState()).testTag("coverage-producer-options"),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            FilterChip(effectiveProducerKey == ALL_PRODUCERS,{producerKey=ALL_PRODUCERS;category="Tout";selectedDayText=null},label={Text("Toutes les applications")},modifier=Modifier.testTag("coverage-producer-all"))
                            producerChoices.forEach { producer ->
                                val key = coverageProducerKey(producer.application)
                                FilterChip(effectiveProducerKey == key,{producerKey=key;category="Tout";selectedDayText=null},
                                    label={Text("${producerName(producer.application)} · ${producer.records}",modifier=Modifier.widthIn(max=240.dp),maxLines=2,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)},modifier=Modifier.testTag("coverage-producer-$key"))
                            }
                        }
                    }
                    producerLabel?.let { label ->
                        Text("Vue filtrée · $label",style=MaterialTheme.typography.titleMedium,modifier=Modifier.testTag("coverage-producer-selected"))
                        if(selectedProducer?.application == null)Text("L’application productrice n’était pas renseignée dans ces enregistrements. Leur origine n’est pas déduite du canal.",style=MaterialTheme.typography.bodySmall)
                        Text("Les dernières lectures ci-dessous concernent le canal Health Connect, toutes applications réunies.",style=MaterialTheme.typography.bodySmall)
                    }
                    if(sourceChannel.producerCoverageComplete && sourceChannel.producers.isNotEmpty()) {
                        TextButton({producerInformation=!producerInformation},modifier=Modifier.testTag("coverage-producer-diagnostic-toggle")) { Text(if(producerInformation)"Masquer les identités source" else "Sources · identités des applications") }
                        if(producerInformation) {
                            Text("Identités déclarées dans provenance.application, sans modification ni attribution supposée.",style=MaterialTheme.typography.bodySmall)
                            producerChoices.forEach { producer ->
                                Text("${producerName(producer.application)} · ${producer.application ?: "Identité non fournie"}",style=MaterialTheme.typography.bodySmall,modifier=Modifier.testTag("coverage-producer-diagnostic-${coverageProducerKey(producer.application)}"))
                            }
                        }
                    }
                }
                val attempts = local.milestones[source].orEmpty()
                val pending = local.pending[source].orEmpty()
                val latest = HealthCoverage.latestAttempt(attempts + pending.mapNotNull { it.run })
                val confirmed = attempts.firstOrNull { it.status == HealthImportStatus.CONFIRMED }
                val pendingProblem = pending.any { it.id == latest?.id && it.problem != null }
                val otherPending = pending.filter { it.id != latest?.id }
                val readState = HealthCoverage.readState(latest, confirmed, pendingProblem)
                SignatureSurface(SignatureTone.AURORA, Modifier.testTag("coverage-summary")) {
                    Overline(coverageSourceName(source))
                    producerLabel?.let { Text(it,style=MaterialTheme.typography.titleLarge) }
                    Text(readState.label, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.testTag("coverage-read-state"))
                    if (local.windows.limited) {
                        Text("Mois trop dense pour ce bilan", style = MaterialTheme.typography.titleLarge)
                        Text("Le plafond de lecture est atteint. Les totaux et les jours absents ne peuvent pas être établis ici ; ouvrez toutes les données.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        Text("${channel.days.size} / ${local.windows.through.dayOfMonth}", style = MaterialTheme.typography.displayMedium, modifier = Modifier.testTag("coverage-days-present"))
                        Text("jours avec au moins un enregistrement source", style = MaterialTheme.typography.bodyMedium)
                        if (month == currentMonth) Text("Ce mois jusqu’à aujourd’hui", style = MaterialTheme.typography.labelMedium)
                        Text("${coverageRecords(channel.records)} · ${channel.categories.size} ${if (channel.categories.size == 1) "catégorie" else "catégories"} dans ce mois", style = MaterialTheme.typography.labelLarge, modifier = Modifier.testTag("coverage-record-count"))
                    }
                    Text("Exhaustivité de la source non vérifiable", style = MaterialTheme.typography.labelLarge, modifier = Modifier.testTag("coverage-completeness"))
                }
                confirmed?.let { run ->
                    Text("Fin des pages confirmées · ${coverageReadTime(run.finishedAt ?: run.startedAt, zone)}. Ce n’est pas l’heure du geste de confirmation.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("coverage-last-confirmed"))
                }
                latest?.let { run ->
                    if (run != confirmed) Text("Dernier essai commencé · ${coverageReadTime(run.startedAt, zone)}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("coverage-latest-attempt"))
                    HealthCoverage.requested(run)?.let { requested ->
                        Text("Période demandée · ${coverageRequestedDate(requested.first, zone)} → ${coverageRequestedDate(requested.second, zone)} (fin exclue)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("coverage-request-window"))
                    }
                    val faults = run.tasks.count { it.failed }
                    if (faults > 0) Text("$faults ${if (faults == 1) "lecture" else "lectures"} de catégorie ou de fenêtre en erreur. Les éléments confirmés antérieurement sont conservés.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    else if (pendingProblem) Text("Un import en attente demande un examen dans Sources et diagnostic.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
                if (otherPending.isNotEmpty()) {
                    Text("${otherPending.size} ${if (latest != null) if (otherPending.size == 1) "autre " else "autres " else ""}${if (otherPending.size == 1) "import en attente conservé" else "imports en attente conservés"}. ${if (otherPending.any { it.problem != null }) "Un import en attente ne peut pas être vérifié ; examinez-le dans Sources et diagnostic." else "Ils restent consultables dans Sources et diagnostic."}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("coverage-other-pending"))
                }
                val archiveFrom = channel.archiveFrom
                val archiveUntil = channel.archiveUntil
                if (archiveFrom != null && archiveUntil != null) {
                    Text("Dates source présentes dans l’archive · ${archiveFrom.atZone(zone).format(dates)} → ${archiveUntil.atZone(zone).format(dates)}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("coverage-archive-range"))
                    Text("Ces bornes ne prouvent pas une présence continue entre les deux dates.", style = MaterialTheme.typography.bodySmall)
                }

                SectionHeader("Le calendrier de vos données")
                if (local.windows.limited) Text("Calendrier non vérifiable pour ce mois : aucun jour n’est présenté comme manquant.", style = MaterialTheme.typography.bodyMedium)
                else {
                    val categories = listOf("Tout") + channel.categories.keys.sorted()
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        categories.forEach { item -> FilterChip(category == item, { category = item; selectedDayText = null }, label = { Text(item) }, modifier = Modifier.testTag("coverage-category-$item")) }
                    }
                    val selectedDay = selectedDayText?.let(LocalDate::parse)
                    HealthCoverageCalendar(month, channel, category, selectedDay, local.windows.through, producerLabel) { selectedDayText = it.toString() }
                    Text("Un jour coloré contient un enregistrement dont la date source commence ce jour. Une case vide indique une absence reçue dans ce canal, pas une absence d’activité ou de mesure chez le fournisseur.", style = MaterialTheme.typography.bodySmall)
                    val presentDays = channel.days.filter { category == "Tout" || (it.categories[category] ?: 0) > 0 }
                    val missingDays = local.windows.through.dayOfMonth - presentDays.size
                    Text("${presentDays.size} ${if (presentDays.size == 1) "jour présent" else "jours présents"} · $missingDays ${if (missingDays == 1) "jour" else "jours"} sans enregistrement reçu${if (category != "Tout") " pour $category" else ""}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.testTag("coverage-gaps"))
                    selectedDay?.let { day ->
                        val bucket = channel.days.firstOrNull { it.day == day }
                        SignatureSurface(SignatureTone.CALM, Modifier.testTag("coverage-selected-day")) {
                            Text(day.format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRENCH)), style = MaterialTheme.typography.titleLarge)
                            producerLabel?.let { Text("Health Connect · $it",style=MaterialTheme.typography.bodyMedium) }
                            val count = if (category == "Tout") bucket?.records ?: 0 else bucket?.categories?.get(category) ?: 0
                            Text(if (count == 0) "Aucun enregistrement reçu dans cette vue" else "${coverageRecords(count)} source", style = MaterialTheme.typography.titleMedium)
                            bucket?.categories?.filter { category == "Tout" || it.key == category }?.forEach { (name, quantity) ->
                                CoverageQuantityRow(name, quantity)
                            }
                            Text("Les séries contenues dans un enregistrement peuvent comporter plusieurs mesures. Ce nombre ne compte pas les échantillons fins.", style = MaterialTheme.typography.bodySmall)
                            TextButton(archive) { Text("Explorer les enregistrements") }
                        }
                    }
                    if (channel.categories.isNotEmpty()) {
                        SectionHeader("Catégories présentes")
                        channel.categories.toSortedMap().forEach { (name, quantity) -> CoverageQuantityRow(name, quantity) { category = name; selectedDayText = null } }
                    }
                }
                if (source == HealthImportSource.HEALTH_CONNECT) Text("La ventilation par application vient uniquement de l’identité productrice conservée avec les sources. « Application non renseignée » indique une valeur absente, tandis qu’un classement incomplet empêche le filtre. Les comptes restent des enregistrements, pas des échantillons ni une preuve d’exhaustivité fournisseur.", style = MaterialTheme.typography.bodySmall)
                TextButton({ information = !information }) { Text(if (information) "Masquer les explications" else "Comment lire ce bilan ?") }
                if (information) {
                    Text("La dernière lecture est datée par le compte rendu d’import, le calendrier par les dates des enregistrements confirmés. Les données en attente, annulées, supprimées par la source ou remplacées par une révision ne gonflent pas ces comptes.", style = MaterialTheme.typography.bodyMedium)
                    Text("« Fenêtre demandée parcourue » signifie que les tâches enregistrées sont terminées. Cela ne démontre ni la totalité des données Samsung sur votre compte, ni le port permanent de la montre. Les jours vides demandent une comparaison avec votre historique réel.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

private fun coverageRecords(count: Int) = "$count ${if (count == 1) "enregistrement" else "enregistrements"}"

private fun coverageRequestedDate(raw: String, zone: ZoneId): String = runCatching {
    Instant.parse(raw).atZone(zone).format(DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm", Locale.FRENCH))
}.getOrElse { runCatching { LocalDate.parse(raw).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH)) }.getOrDefault(raw.take(80)) }

@Composable private fun CoverageQuantityRow(label: String, quantity: Int, open: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().then(if (open == null) Modifier else Modifier.clickable(role = Role.Button, onClick = open)).padding(vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text("$quantity${if (open != null) "  ›" else ""}", style = MaterialTheme.typography.titleMedium)
    }
}

@Composable internal fun HealthCoverageCalendar(month: YearMonth, channel: HealthCoverageChannel, category: String,
    selected: LocalDate?, through: LocalDate = month.atEndOfMonth(), producerLabel:String?=null, select: (LocalDate) -> Unit) {
    val motion = rememberSportMotion()
    val haptics = LocalSportHaptics.current
    val feedback = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val days = channel.days.associateBy { it.day }
    val offset = month.atDay(1).dayOfWeek.value - 1
    val weeks = (offset + month.lengthOfMonth() + 6) / 7
    Column(Modifier.fillMaxWidth().testTag("coverage-calendar"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("L", "M", "M", "J", "V", "S", "D").forEach { label -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Text(label, style = MaterialTheme.typography.labelMedium) } }
        }
        repeat(weeks) { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(7) { weekday ->
                    val number = week * 7 + weekday - offset + 1
                    if (number !in 1..month.lengthOfMonth()) Spacer(Modifier.weight(1f).aspectRatio(1f))
                    else {
                        val day = month.atDay(number)
                        val bucket = days[day]
                        val future = day > through
                        val count = if (category == "Tout") bucket?.records ?: 0 else bucket?.categories?.get(category) ?: 0
                        val target = when {
                            future -> colors.surfaceContainerLow
                            selected == day -> colors.primary
                            count > 0 -> colors.secondaryContainer
                            else -> colors.surfaceContainerHighest
                        }
                        val background by animateColorAsState(target, if (motion) tween(220) else snap(), label = "coverage-day")
                        Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(12.dp)).background(background)
                            .semantics {
                                contentDescription = if (future) "$day · jour à venir" else "$day · ${coverageSourceName(channel.source)}${producerLabel?.let { " · $it" }.orEmpty()} · ${coverageRecords(count)}${if (category != "Tout") " · $category" else ""}"
                                this.selected = selected == day
                            }
                            .clickable(enabled = !future, role = Role.Button) { if (haptics) feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove); select(day) }
                            .testTag("coverage-day-$day"), contentAlignment = Alignment.Center) {
                            Text("$number", style = MaterialTheme.typography.labelLarge, color = if (future) colors.onSurfaceVariant.copy(alpha = .45f) else if (selected == day) colors.onPrimary else if (count > 0) colors.onSecondaryContainer else colors.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
