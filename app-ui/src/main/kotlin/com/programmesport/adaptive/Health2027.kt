@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.programmesport.adaptive

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.TextUnit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import com.programmesport.AssistantContextSelection
import com.programmesport.AssistantHealthMetricContext
import com.programmesport.HumanDuration
import com.programmesport.ScreenFailures
import com.programmesport.experience.health.*
import com.programmesport.healtharchive.HealthDataFiles
import com.programmesport.healtharchive.HealthDataStore
import com.programmesport.healtharchive.HealthEpisode
import com.programmesport.healtharchive.HealthEpisodeKind
import com.programmesport.healtharchive.RawHealthRecord
import com.programmesport.healtharchive.HealthObservationScope
import com.programmesport.healtharchive.HealthSeriesId
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.collect
import kotlinx.serialization.json.*

/**
 * Santé 2027 — l'univers complet. L'écran ne calcule aucune règle : il lit les données par les
 * lectures bornées de Work (`HealthReading2027`), demande les scènes au moteur pur
 * (`experience-2027`, paquet health) et les dessine (`HealthCharts2027`). Doctrine : HEALTH-2027.
 *
 * Chemin universel : accueil → famille → métrique → période → jour → mesure exacte → enregistrement
 * original (source, appareil, versions). Chaque lieu est sur une pile pure (`HealthNav`), sauvegardée
 * sans aucune valeur de santé ; le retour restaure exactement le lieu précédent, défilement compris.
 *
 * Capacités conservées de l'ancien écran : recherche dans tout l'historique, mesures épinglées
 * (`dashboard_favorites`), fenêtres fines par tranches, agrégats jour par jour sur de longues
 * périodes, preuve de chaque point, épisodes et corrections, couverture, archive, sources,
 * « Comprendre avec l'Assistant », métrique ouverte depuis Aujourd'hui, FLAG_SECURE.
 */
@Composable
internal fun Health2027(
    sources: () -> Unit,
    archive: () -> Unit,
    assistant: (String, AssistantContextSelection?) -> Unit,
    dataOverride: HealthDataStore? = null,
    initialMetricKey: String? = null,
    /** Incrémenté à chaque demande d'ouverture (même métrique deux fois) ; une recréation ne rouvre rien. */
    metricRequest: Long = 0,
    clock: () -> Instant = Instant::now,
    /** Historique long d'une mesure (années → mois → jours, WC-G46-HEALTH-02) ; null tant que l'hôte ne fournit pas la synthèse. */
    openHistory: ((SeriesKey) -> Unit)? = null,
    /** Brief (WC-G46-HEALTH-01) : séances guidées récentes du journal, et la séance « Mobilité et contrôle » si l'hôte sait l'ouvrir. */
    training: List<com.programmesport.experience.health.TrainingFact> = emptyList(),
    openMobility: (() -> Unit)? = null,
    /** Faits de synchronisation déjà lus par l'hôte. Null : l'accueil n'invente ni carte ni autorisation retirée. */
    syncFacts: SyncFacts? = null,
    /** Parcours de vérification d'un aperçu. Jamais une confirmation d'import. */
    review: () -> Unit = sources,
    openHistoryCatchUp: ((BackfillChannel) -> Unit)? = null,
    openProgress: (() -> Unit)? = null,
    /** N'est plus affiché (D-16 : la charge sportive vit dans Jour et Corps, Santé ne montre que des
     * mesures de santé). Le paramètre reste pour l'hôte qui le fournit encore ; l'accueil ne l'invoque plus. */
    top: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val zone = remember { ZoneId.systemDefault() }
    DisposableEffect(context) {
        val release = HealthWindowPrivacy.acquire(context.healthActivity()?.window)
        onDispose { release() }
    }
    var data by remember { mutableStateOf<HealthDataStore?>(null) }
    val presentationEpoch=data?.presentationEpoch?.collectAsState()?.value ?: 0L
    // Destructive/correction/restore commits discard every old presentation slot before
    // an ordinary refresh can retain it. No old masked or cleared value may reappear.
    val reads=remember(data,presentationEpoch) {SanteReads()}
    var bounds by remember(data,presentationEpoch) {mutableStateOf<Pair<LocalDate,LocalDate>?>(null)}
    var boundsKnown by remember(data,presentationEpoch) {mutableStateOf(false)}
    var boundsBusy by remember(data,presentationEpoch) {mutableStateOf(false)}
    var favorites by remember { mutableStateOf<List<String>>(emptyList()) }
    var openFailed by remember { mutableStateOf(false) }
    /** Aucune archive sur l'appareil : rien n'a encore été connecté. D-16 : ce n'est pas une erreur. */
    var archiveAbsent by remember { mutableStateOf(false) }
    var refresh by rememberSaveable { mutableIntStateOf(0) }
    val openingChannels by produceState<HealthOpeningFacts?>(null, data, refresh) {
        value = null
        val store = data
        if (store != null) try { value = withContext(Dispatchers.IO) { healthOpeningFacts(store) } }
        catch (c: kotlinx.coroutines.CancellationException) { throw c }
        catch (t: Throwable) { if (com.programmesport.ScreenFailures.fatal(t)) throw t }
    }
    val actualSyncFacts = syncFacts?.let { facts -> openingChannels?.let {
        facts.copy(openingSync = it.channels, samsungDirectActive = it.samsungDirectActive, now = clock().toEpochMilli())
    } ?: facts.copy(now = clock().toEpochMilli()) }

    var notice by remember { mutableStateOf<String?>(null) }

    // L'horloge avance à la minute, seulement au premier plan : « il y a 5 min » et la journée en cours restent vrais,
    // sans animation permanente ni réveil en arrière-plan.
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    var minute by remember { mutableLongStateOf(clock().epochSecond / 60) }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { while (true) { minute = clock().epochSecond / 60; delay(60_000) } }
    }
    val now = remember(minute, refresh) { clock().atZone(zone) }

    // Retour dans l'app après une absence : une source a pu importer entre-temps ; on relit, sans rien garder de périmé.
    // Archive absente : la vérification est légère (existence du fichier), elle se fait à chaque retour.
    DisposableEffect(lifecycle,reads) {
        var pausedAt = 0L
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> pausedAt = clock().epochSecond
                Lifecycle.Event.ON_RESUME -> if (pausedAt > 0 && (archiveAbsent || clock().epochSecond - pausedAt > 120)) { reads.clear(); refresh++ }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(data,lifecycle) {
        val store=data ?: return@LaunchedEffect
        var observed=store.changes.value
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            store.changes.collect { version ->
                if(version!=observed) {observed=version;refresh++}
            }
        }
    }

    LaunchedEffect(data,presentationEpoch,refresh) {
        val store=data ?: return@LaunchedEffect
        try {
            val known=withContext(Dispatchers.IO) {store.projectionBounds()}
            bounds=known?.let {it.first.atZone(zone).toLocalDate() to it.second.atZone(zone).toLocalDate()}
            boundsKnown=known!=null
        } catch(c:CancellationException) {throw c}
        catch(t:Throwable) {if(ScreenFailures.fatal(t))throw t}
    }

    LaunchedEffect(refresh) {
        try {
            // D-16 : l'écran lit ce qui existe, il ne crée jamais l'archive ni de clé. Une archive
            // absente n'est pas une panne : rien n'a encore été connecté, et elle est dite honnêtement.
            val existing = data ?: withContext(Dispatchers.IO) { dataOverride ?: HealthDataFiles.openExisting(context) }
            if (existing == null) { archiveAbsent = true; return@LaunchedEffect }
            archiveAbsent = false
            // L'univers vit dès l'ouverture : les bornes de l'archive (seulement utiles à « Tout » et à la recherche) arrivent ensuite.
            val d = existing
            data = d
            openFailed = false
            // Une préférence illisible est abandonnée, jamais une cause de plantage.
            favorites = withContext(Dispatchers.IO) { d.setting(SANTE_FAVORITES) }?.let { text ->
                runCatching { (Json.parseToJsonElement(text) as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull } }.getOrNull()
            }.orEmpty().filter { HealthReading2027.parseKey(it) != null }.distinct().take(SANTE_MAX_PINNED)
        } catch (c: CancellationException) { throw c }
        catch (t: Throwable) { if (ScreenFailures.fatal(t)) throw t; if (data == null) openFailed = true }
    }

    var historyKeyText by rememberSaveable { mutableStateOf<String?>(null) }
    var historyVisible by rememberSaveable { mutableStateOf(false) }
    var historyReturnStack by rememberSaveable { mutableStateOf<String?>(null) }
    var historyReturnPage by rememberSaveable { mutableStateOf<String?>(null) }
    var navText by rememberSaveable { mutableStateOf(HealthNav.encode(listOf(HealthNav.Place.Home))) }
    val stack = remember(navText) { HealthNav.decode(navText) }
    val holder = rememberSaveableStateHolder()
    fun go(place: HealthNav.Place) { navText = HealthNav.encode(HealthNav.open(HealthNav.decode(navText), place)) }
    fun swap(place: HealthNav.Place) {
        val current = HealthNav.decode(navText)
        if (HealthNav.encode(listOf(current.last())) == historyReturnPage) historyReturnPage = HealthNav.encode(listOf(place))
        navText = HealthNav.encode(HealthNav.replace(current, place))
    }
    fun back() {
        val current = HealthNav.decode(navText)
        val returnStack = historyReturnStack
        // Le jour peut déjà être ouvert, ou la pile avoir atteint sa limite : sa profondeur n'est pas un point de retour.
        if (returnStack != null && HealthNav.encode(listOf(current.last())) == historyReturnPage) {
            val retained = HealthNav.decode(returnStack).mapIndexed { i, place -> santePageKey(i, place) }
            val pageKey = santePageKey(current.lastIndex, current.last())
            if (pageKey !in retained) holder.removeState(pageKey)
            navText = returnStack
            historyVisible = true
            historyReturnStack = null
            historyReturnPage = null
            return
        }
        if (current.size > 1) holder.removeState(santePageKey(current.lastIndex, current.last()))
        navText = HealthNav.encode(HealthNav.back(current))
    }

    // Métrique ouverte depuis Aujourd'hui : chaque demande est appliquée une fois, puis la navigation appartient à l'utilisateur.
    var consumedRequest by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(initialMetricKey, metricRequest) {
        val request = "$metricRequest|$initialMetricKey"
        if (initialMetricKey == null || request == consumedRequest) return@LaunchedEffect
        consumedRequest = request
        historyVisible = false; historyKeyText = null; historyReturnStack = null; historyReturnPage = null
        val key = HealthReading2027.parseKey(initialMetricKey) ?: return@LaunchedEffect
        val samples = HealthCatalog.spec(key.metric).nature == MetricNature.SAMPLES
        navText = HealthNav.encode(listOf(HealthNav.Place.Home, HealthNav.Place.Metric(key, if (samples) HealthPeriod.DAY else HealthPeriod.MONTH, null)))
    }

    var coverage by rememberSaveable { mutableStateOf(false) }
    var episodeId by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(enabled = coverage || stack.size > 1) { if (coverage) coverage = false else back() }
    if (coverage) {
        androidx.compose.runtime.key(presentationEpoch) {
            HealthDataCoverageScreen({coverage=false},archive,sources,data)
        }
        return
    }

    val d = data
    if (openFailed || d == null) {
        // Same destination identity as the filled page: Santé is reached even when it is empty.
        Box(Modifier.fillMaxSize().testTag("health-2027")) { Page("") {
            openProgress?.let { ProgressEntry(it) }
            when {
                // Vraie erreur de lecture seulement : l'archive existe mais n'a pas pu être ouverte (D-16).
                openFailed -> EmptyState(SportIcons.Archive, "Archive santé indisponible",
                    "Elle n'a pas pu être ouverte. Tes données sont conservées ; rien n'a été modifié.", "Réessayer") { refresh++ }
                // Absence de données, pas une panne : une seule action réelle (D-16), ouvrir la synchronisation.
                archiveAbsent -> EmptyState(SportIcons.Body, "Aucune donnée Santé pour l'instant",
                    "Rien n'a encore été connecté. Samsung Health, Health Connect ou un fichier importé : " +
                        "tes mesures apparaîtront ici, avec leur source.", "Connecter une source", sources)
                else -> SanteLoading("Ouverture de l'archive locale…")
            }
        } }
        return
    }

    fun requestBounds() {
        if(boundsKnown || boundsBusy)return
        boundsBusy=true
        scope.launch {
            try {
                val found=withContext(Dispatchers.IO) {d.projectionBounds() ?: d.bounds()}
                bounds=found?.let {it.first.atZone(zone).toLocalDate() to it.second.atZone(zone).toLocalDate()}
                boundsKnown=true
            } catch(c:CancellationException) {throw c}
            catch(t:Throwable) {if(ScreenFailures.fatal(t))throw t;notice="L’historique est indisponible. Réessaie."}
            finally {boundsBusy=false}
        }
    }
    val historyKey = HealthReading2027.parseKey(historyKeyText.orEmpty())
    LaunchedEffect(historyVisible,historyKey,presentationEpoch) {
        if(historyVisible && historyKey!=null && !boundsKnown)requestBounds()
    }
    if(historyVisible && historyKey!=null && !boundsKnown) {
        BackHandler {historyVisible=false}
        Page("") {SanteLoading("Recherche du début de ton historique…")}
        return
    }
    if (historyVisible && historyKey != null && bounds != null) {
        holder.SaveableStateProvider("history:${HealthReading2027.keyText(historyKey)}:$presentationEpoch") {
            HealthHistoryHost2027(d, historyKey, bounds!!, zone, now.toLocalDate(), refresh,
                onDay = { dayKey, day ->
                    val dayPage = HealthNav.Place.Metric(dayKey, HealthPeriod.DAY, day)
                    historyReturnStack = navText
                    historyReturnPage = HealthNav.encode(listOf(dayPage))
                    historyVisible = false
                    go(dayPage)
                }, onBack = { historyVisible = false }, onCatchUp = openHistoryCatchUp, clock = clock, onAssistant = assistant)
        }
        return
    }
    fun history(key: SeriesKey) {
        if (openHistory != null) openHistory(key)
        else {historyKeyText=HealthReading2027.keyText(key);historyVisible=true;requestBounds()}
    }

    fun pin(key: SeriesKey) {
        val id = HealthReading2027.keyText(key)
        val next = if (id in favorites) favorites - id else (listOf(id) + favorites).take(SANTE_MAX_PINNED)
        scope.launch {
            try {
                withContext(Dispatchers.IO) { d.setting(SANTE_FAVORITES, JsonArray(next.map(::JsonPrimitive)).toString()) }
                favorites = next
                notice = if (id in next) "Épinglée à l'accueil Santé." else "Retirée de l'accueil Santé."
            } catch (c: CancellationException) { throw c }
            catch (t: Throwable) { if (ScreenFailures.fatal(t)) throw t; notice = "Préférence non enregistrée ; rien d'autre n'a changé." }
        }
    }

    val place = stack.lastOrNull { it !is HealthNav.Place.Source } ?: HealthNav.Place.Home
    val index = stack.indexOfLast { it !is HealthNav.Place.Source }.coerceAtLeast(0)
    val previous = stack.take(index).lastOrNull()
    val env = SanteEnv(d, reads, zone, now, refresh, bounds, boundsKnown, favorites, notice,
        backLabel = if (historyReturnStack != null && HealthNav.encode(listOf(place)) == historyReturnPage) "Historique"
            else previous?.let { santePlaceLabel(it) },
        go = ::go, swap = ::swap, back = ::back,
        episode = { episodeId = it }, coverage = { coverage = true }, archive = archive, sources = sources,
        assistant = assistant, pin = ::pin, retry = { reads.clear(); refresh++ }, dismissNotice = { notice = null }, history = ::history,
        training = training, mobility = openMobility, syncFacts = actualSyncFacts, review = review,
        presentationEpoch=presentationEpoch,requestBounds=::requestBounds)

    // Le mouvement dit la profondeur : un lieu plus précis entre par la droite, le retour par la gauche.
    // Une autre période ou la nuit voisine garde la même page (même clé) : rien ne glisse. Mouvement réduit : rien.
    val motion = rememberForegroundMotion()
    AnimatedContent(index to place, Modifier.fillMaxSize().testTag("health-2027"), label = "health-place",
        contentKey = { (i, p) -> santePageKey(i, p) },
        transitionSpec = { depthTransition(motion, if (targetState.first >= initialState.first) 1 else -1) }) { (i, p) ->
        holder.SaveableStateProvider(santePageKey(i, p)) {
            when (p) {
                HealthNav.Place.Home -> SanteHome(env, openProgress)
                is HealthNav.Place.Family -> SanteFamily(env, p)
                is HealthNav.Place.Metric -> SanteMetric(env, p)
                is HealthNav.Place.Night -> SanteNight(env, p)
                is HealthNav.Place.Session -> SanteSession(env, p)
                is HealthNav.Place.Source -> Unit
            }
        }
    }

    episodeId?.let { id ->
        val episode = reads.episode(id)
        if (episode == null) LaunchedEffect(id) { episodeId = null }
        else HealthEpisodeBrowser(d, episode, { revision -> go(HealthNav.Place.Source(revision)) }, { correction ->
            withContext(Dispatchers.IO) { d.correct(correction) }
            episodeId = null
            reads.clear()
            refresh++
            notice = "Correction enregistrée ; les originaux restent conservés."
        }) { episodeId = null }
    }
    (stack.last() as? HealthNav.Place.Source)?.let { SanteSource(env, it.revision) }
}

private const val SANTE_FAVORITES = "dashboard_favorites"
private const val SANTE_MAX_PINNED = 12
private val SANTE_SHORT = DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH)
private val SANTE_DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH)
private val SANTE_TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.FRENCH)

private fun santePageKey(index: Int, place: HealthNav.Place): String = "$index|" + when (place) {
    HealthNav.Place.Home -> "H"
    is HealthNav.Place.Family -> "F${place.family.name}"
    is HealthNav.Place.Metric -> "M${HealthReading2027.keyText(place.key)}"
    is HealthNav.Place.Night -> "N"
    is HealthNav.Place.Session -> "A${place.id}"
    is HealthNav.Place.Source -> "S"
}

private fun santePlaceLabel(place: HealthNav.Place): String = when (place) {
    HealthNav.Place.Home -> "Santé"
    is HealthNav.Place.Family -> place.family.titleFr
    is HealthNav.Place.Metric -> HealthCatalog.spec(place.key.metric).shortFr
    is HealthNav.Place.Night -> "Nuit"
    is HealthNav.Place.Session -> "Séance"
    is HealthNav.Place.Source -> "Mesure"
}

private fun santeDayToken(day: LocalDate) = "d:$day"
private fun santeTokenDay(token: String?): LocalDate? = token?.takeIf { it.startsWith("d:") }?.let { runCatching { LocalDate.parse(it.drop(2)) }.getOrNull() }

/** Tout ce qu'un lieu Santé reçoit : données, horloge, préférences et gestes de navigation. */
private class SanteEnv(
    val data: HealthDataStore,
    val reads: SanteReads,
    val zone: ZoneId,
    val now: ZonedDateTime,
    val refresh: Int,
    val bounds: Pair<LocalDate, LocalDate>?,
    /** Les bornes ont été lues (elles peuvent être nulles : archive vide). Avant, ni « Tout » ni la recherche ne lisent. */
    val boundsKnown: Boolean,
    val favorites: List<String>,
    val notice: String?,
    val backLabel: String?,
    val go: (HealthNav.Place) -> Unit,
    val swap: (HealthNav.Place) -> Unit,
    val back: () -> Unit,
    val episode: (String) -> Unit,
    val coverage: () -> Unit,
    val archive: () -> Unit,
    val sources: () -> Unit,
    val assistant: (String, AssistantContextSelection?) -> Unit,
    val pin: (SeriesKey) -> Unit,
    val retry: () -> Unit,
    val dismissNotice: () -> Unit,
    /** Historique long (années, mois, jours) : remplace « fenêtre trop dense » par une échelle plus large. */
    val history: ((SeriesKey) -> Unit)? = null,
    val training: List<com.programmesport.experience.health.TrainingFact> = emptyList(),
    val mobility: (() -> Unit)? = null,
    val syncFacts: SyncFacts? = null,
    val review: () -> Unit = sources,
    val presentationEpoch:Long=0L,
    val requestBounds:()->Unit={},
) {
    val today: LocalDate get() = now.toLocalDate()
    fun age(at: Instant) = HealthHomeComposer(zone).age(at, now)
    override fun toString() = "SanteEnv(REDACTED)"
}

/**
 * Lectures déjà faites pendant la visite : retour arrière instantané. Bornées en nombre, gardées en
 * mémoire seulement, effacées après une correction ou un retour dans l'app.
 */
private class SanteReads {
    private val reads = object : LinkedHashMap<String, Any>(16, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Any>?) = size > 8
    }
    private val episodes = object : LinkedHashMap<String, HealthEpisode>(64, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, HealthEpisode>?) = size > 600
    }

    /** Phases de nuits lues une à une (petites) : elles n'évincent jamais les lectures de lieux. */
    private val phases = object : LinkedHashMap<String, Any>(32, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Any>?) = size > 64
    }
    private fun map(key: String) = if (key.startsWith("phases|")) phases else reads

    @Suppress("UNCHECKED_CAST")
    @Synchronized fun <T> get(key: String): T? = map(key)[key] as T?
    @Synchronized fun put(key: String, value: Any, found: List<HealthEpisode>) { map(key)[key] = value; found.forEach { episodes[it.id] = it } }
    @Synchronized fun episode(id: String): HealthEpisode? = episodes[id]
    @Synchronized fun clear() { reads.clear(); phases.clear(); episodes.clear() }

    /** Mesures fines connues par les lectures de la visite (elles s'ouvrent par jour ou par agrégats). */
    @Synchronized fun fineKeys(): Set<SeriesKey> = reads.values.flatMap { r ->
        when (r) { is SanteHomeRead -> r.universe.fine; is HealthUniverseRead -> r.fine; else -> emptyList() }
    }.map { it.key }.toSet()

    /** La même mesure fournie par d'autres sources, vue pendant la visite (jamais fusionnée). */
    @Synchronized fun otherSources(key: SeriesKey): List<Triple<SeriesKey, String, Int>> = reads.values.flatMap { r ->
        when (r) { is SanteHomeRead -> r.universe.values; is HealthUniverseRead -> r.values; else -> emptyList() }
    }.filter { it.metric == key.metric }.distinctBy { it.id }.groupBy { SeriesKey.of(it) }
        .filterKeys { it != key }.map { (k, list) -> Triple(k, list.first().source, list.size) }.sortedByDescending { it.third }

    override fun toString() = "SanteReads(REDACTED)"
}

private class SanteHomeRead(val universe: HealthUniverseRead, val reads: List<SourceRead>) {
    override fun toString() = "SanteHomeRead(REDACTED)"
}

private sealed interface SanteLoad<out T> {
    data class Pending(val progressFr: String?) : SanteLoad<Nothing>
    class Done<T>(val value: T, val updating: Boolean = false, val updateFailed: Boolean = false) : SanteLoad<T> { override fun toString() = "Done(REDACTED)" }
    data object TooDense : SanteLoad<Nothing>
    data object Unavailable : SanteLoad<Nothing>
}

/** Une lecture Work identifiée par sa clé ; `null` = trop dense (refusée en bloc, jamais partielle). */
@Composable
private fun <T : Any> rememberSanteRead(reads: SanteReads, key: String, episodes: (T) -> List<HealthEpisode> = { emptyList() },
                                        knownIdentity: Any = key, usable: (T) -> Boolean = {true},
                                        read: suspend (progress: (String) -> Unit) -> T?): SanteLoad<T> {
    // Only a generation change within this exact archive/view/zone/period may retain a
    // known read. Changing place or archive creates a fresh slot, never another view's facts.
    var state by remember(reads,knownIdentity) { mutableStateOf<SanteLoad<T>>(reads.get<T>(key)?.let { SanteLoad.Done(it) } ?: SanteLoad.Pending(null)) }
    LaunchedEffect(reads,key,knownIdentity) {
        reads.get<T>(key)?.let {state=SanteLoad.Done(it);return@LaunchedEffect}
        val previous=state as? SanteLoad.Done<T>
        if(previous!=null)state=SanteLoad.Done(previous.value,updating=true)
        try {
            val value=read {if(state !is SanteLoad.Done)state=SanteLoad.Pending(it)}
            state=if(value==null) previous?.let {SanteLoad.Done(it.value,updateFailed=true)} ?: SanteLoad.TooDense
                else if(previous!=null && !usable(value))SanteLoad.Done(previous.value,updateFailed=true)
                else {reads.put(key,value,episodes(value));SanteLoad.Done(value)}
        } catch(c:CancellationException) {throw c}
        catch(t:Throwable) {
            if(ScreenFailures.fatal(t))throw t
            state=previous?.let {SanteLoad.Done(it.value,updateFailed=true)}
                ?: if(healthViewLimit(t))SanteLoad.TooDense else SanteLoad.Unavailable
        }
    }
    return state
}

@Composable
private fun SanteRefreshStatus(state:SanteLoad<*>) {
    val known=state as? SanteLoad.Done ?: return
    if(known.updating || known.updateFailed) Text(
        if(known.updating) "Mise à jour…" else "Actualisation indisponible. Dernière vue conservée.",
        Modifier.testTag("health-refresh-state"),style=MaterialTheme.typography.bodySmall,color=santeMuted())
}

/**
 * Une scène calculée hors du fil principal. `identity` décrit les données et le lieu ; `soft` ne fait
 * que rafraîchir (l'horloge) : l'ancienne scène reste affichée pendant son recalcul, jamais celle d'un autre lieu.
 */
@Composable
private fun <T> rememberSanteScene(identity: String?, soft: Any?, presentationEpoch:Long=0L, compute: () -> T): Result<T>? {
    val state = remember(presentationEpoch) { mutableStateOf<Pair<String, Result<T>>?>(null) }
    LaunchedEffect(presentationEpoch,identity,soft) {
        if (identity == null) return@LaunchedEffect
        val result = withContext(Dispatchers.Default) {
            try { Result.success(compute()) }
            catch (c: CancellationException) { throw c }
            catch (t: Throwable) { if (ScreenFailures.fatal(t)) throw t; Result.failure(t) }
        }
        state.value = identity to result
    }
    return state.value?.takeIf { identity != null && it.first == identity }?.second
}

private suspend fun <T> santeSoftly(block: suspend () -> T): T? = try { block() }
    catch (c: CancellationException) { throw c }
    catch (t: Throwable) { if (ScreenFailures.fatal(t)) throw t; null }

// ——— Typographie et éléments communs ——————————————————————————————————————————————

// Refonte 2026-11 : titres dans la police de l'application (plus de sérif ni d'italique), comme les grandes applications de santé.
@Composable private fun santeTitle() = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold)
@Composable private fun santeNumber() = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold)
// Bêta 0.46 : les valeurs en chasse fixe (« 34,4 °C ») faisaient terminal. Police de l'application, chiffres tabulaires.
@Composable private fun santeMono() = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
@Composable private fun santeMuted() = MaterialTheme.colorScheme.onSurfaceVariant

@Composable
private fun SanteOverline(text: String, color: Color = santeMuted(), modifier: Modifier = Modifier, icon: ImageVector? = null) {
    // Les pages de détail portent la pastille de leur famille devant le surtitre (comme les tuiles de l'accueil).
    if (icon != null) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconBadge(icon, color, 30.dp)
            SanteOverline(text, color, modifier)
        }
        return
    }
    // Un surtitre en casse normale (jamais de capitales calculées).
    Text(text, modifier, color = color, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
}

@Composable
private fun SanteSectionTitle(text: String) {
    Text(text, Modifier.padding(top = 10.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
}

@Composable
private fun SanteNote(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = santeMuted())
}

/** « 58 bpm » → 58 en grand, l'unité à côté ; une durée (« 7 h 07 min ») reste entière. */
private fun santeSplit(valueFr: String): Pair<String, String?> {
    val tail = valueFr.substringAfterLast(' ', "")
    val head = valueFr.substringBeforeLast(' ', valueFr)
    return if (tail.isNotEmpty() && tail.none(Char::isDigit) && head.none(Char::isLetter)) head to tail else valueFr to null
}

/** Un seul texte (lu d'un trait par TalkBack) : le nombre en grand, l'unité et la légende sur la même ligne de base. */
@Composable
private fun SanteBigValue(valueFr: String, captionFr: String?, modifier: Modifier = Modifier) {
    val (number, unit) = santeSplit(valueFr)
    val big = santeNumber(); val small = MaterialTheme.typography.bodyLarge; val muted = santeMuted()
    val tail = listOfNotNull(unit, captionFr).joinToString(" ")
    Text(buildAnnotatedString {
        withStyle(SpanStyle(fontSize = big.fontSize, fontWeight = big.fontWeight, letterSpacing = big.letterSpacing)) { append(number) }
        if (tail.isNotEmpty()) withStyle(SpanStyle(fontSize = small.fontSize, fontWeight = FontWeight.Normal, color = muted)) { append(" $tail") }
    // La hauteur de ligne suit chaque ligne : à 200 %, l'unité repliée ne garde pas la hauteur du grand nombre.
    }, modifier, style = big.copy(lineHeight = TextUnit.Unspecified))
}

/** La nature d'une valeur, en mots (jamais la couleur seule) : observée, calcul, somme non vérifiée, partielle, sans mesure. */
@Composable
private fun SanteNature(nature: ValueNature) {
    val color = when (nature) {
        ValueNature.OBSERVED -> MaterialTheme.colorScheme.tertiary
        ValueNature.CALCULATED -> MaterialTheme.colorScheme.secondary
        ValueNature.RECEIVED_UNVERIFIED, ValueNature.PARTIAL -> MaterialTheme.colorScheme.error
        ValueNature.UNCOVERED -> MaterialTheme.colorScheme.outline
    }
    Row(Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = .14f)).padding(horizontal = 10.dp, vertical = 3.dp)
        .testTag("health-nature-${nature.name.lowercase()}"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(6.dp).background(color, CircleShape))
        Text(nature.labelFr, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** La source montrée et les autres sources de la même mesure lues pendant la visite : un choix, chacune montrée séparément. */
@Composable
private fun SanteSourceSwitch(current: String?, others: List<Triple<SeriesKey, String, Int>>, open: (SeriesKey) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            current?.let { source ->
                Surface(shape=MaterialTheme.shapes.small,color=MaterialTheme.colorScheme.secondaryContainer,
                    contentColor=MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier=Modifier.semantics {contentDescription="Source montrée : $source"}) {
                    Text(source,Modifier.padding(horizontal=8.dp,vertical=6.dp),style=MaterialTheme.typography.labelLarge)
                }
            }
            others.forEach { (k, source, count) ->
                FilterChip(false, { open(k) }, label = { Text(source) }, modifier = Modifier.testTag("health-other-source")
                    .semantics { contentDescription = "Voir la même mesure chez $source, $count mesure${if (count > 1) "s" else ""} lues" })
            }
        }
    }
}

@Composable
private fun SanteLoading(text: String) = Reading2027(text, tag = "health-loading", announce = false)

@Composable
private fun SanteFailure(env: SanteEnv) {
    EmptyState(SportIcons.Archive, "Lecture indisponible", "Tes données sont conservées ; rien n'a été modifié. Tu peux réessayer ou ouvrir tes sources.", "Réessayer", env.retry)
    TextButton(env.sources) { Text("Sources et imports") }
}

@Composable
private fun SanteTop(env: SanteEnv) {
    env.backLabel?.let { label ->
        // Un lien de retour comme les autres pages 2027 : flèche dessinée, cible de 48 dp, le lieu précédent nommé.
        TextButton(env.back, Modifier.heightIn(min = 48.dp).testTag("health-back"), contentPadding = PaddingValues(horizontal = 0.dp)) {
            Icon(SportIcons.Back, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label)
        }
    }
    env.notice?.let { text ->
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(horizontal = 14.dp, vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically) {
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
            TextButton(env.dismissNotice) { Text("OK") }
        }
    }
}

@Composable
private fun SantePeriods(options: List<HealthPeriod>, current: HealthPeriod, select: (HealthPeriod) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { p -> FilterChip(p == current, { select(p) }, label = { Text(p.labelFr) }, modifier = Modifier.testTag("health-period-${p.name}")) }
    }
}

@Composable
private fun SanteMove(labelFr: String, canPrevious: Boolean, canNext: Boolean, previous: () -> Unit, next: () -> Unit) {
    val before: @Composable () -> Unit = {
        IconButton(previous, enabled = canPrevious, modifier = Modifier.size(48.dp).testTag("health-previous").semantics { contentDescription = "Période précédente" }) {
            Icon(SportIcons.ChevronForward, null, Modifier.size(22.dp).rotate(180f)) }
    }
    val after: @Composable () -> Unit = {
        IconButton(next, enabled = canNext, modifier = Modifier.size(48.dp).testTag("health-next").semantics { contentDescription = "Période suivante" }) {
            Icon(SportIcons.ChevronForward, null, Modifier.size(22.dp)) }
    }
    // Texte agrandi : la période sur sa propre ligne, les deux flèches dessous (elle ne se coupe plus en syllabes).
    if (largeText()) Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(labelFr, style = MaterialTheme.typography.labelLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        ActionPair(Modifier.fillMaxWidth(), start = before, end = after)
    } else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        before()
        Text(labelFr, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        after()
    }
}

@Composable
private fun SanteRow(title: String, subtitle: String?, value: String?, tag: String, onClickLabel: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClickLabel = onClickLabel, onClick = onClick)
        .padding(vertical = 10.dp, horizontal = 2.dp).testTag(tag), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val label: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                subtitle?.let { SanteNote(it) }
            }
        }
        // Texte agrandi : la valeur passe sous le libellé au lieu de le réduire à une colonne de syllabes.
        if (value == null) Box(Modifier.weight(1f)) { label() }
        else LabelAndTrailing(Modifier.weight(1f), spacing = 12.dp, labelShare = .55f, label = label) { Text(value, style = santeMono()) }
        Icon(SportIcons.ChevronForward, null, Modifier.size(16.dp), santeMuted())
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f))
}

@Composable
private fun SanteLineRow(env: SanteEnv, line: MetricLine) {
    // Bêta 0.46 : chaque ligne répétait « Samsung Health · Samsung direct · +4 autres sources ». La date seule ici ; la
    // source est dite une fois dans l'en-tête du groupe, et nommée dans le détail avec les autres sources.
    // Lot B : ce que la valeur est (dernière mesure, ou dernier intervalle pour une quantité) avant sa date.
    val caption = HealthMeasureNature.lineCaptionFr(HealthCatalog.spec(line.key.metric).nature)
    SanteRow(line.labelFr, "$caption · ${line.whenFr}", line.valueFr, "health-line-${line.key.metric}", "Ouvrir ${line.labelFr}") {
        env.go(HealthNav.Place.Metric(line.key, santeDefaultPeriod(line.key), null))
    }
}

/** Une source pour tout le groupe : nommée une fois ; plusieurs : comptées, chacune nommée dans son détail. */
private fun santeSourcesFr(lines: List<MetricLine>): String? = lines.map { it.sourceFr }.distinct().let {
    when (it.size) { 0 -> null; 1 -> it.single(); else -> "${it.size} sources, nommées dans chaque mesure" }
}

/**
 * En-tête d'un groupe de l'accueil : la famille dans sa couleur, une note (source, séances), et « Tout voir » qui
 * ouvre la famille. Il remplace la liste « Explorer » qui relançait les familles déjà montrées (bêta 0.46).
 */
@Composable
private fun SanteGroupHeader(env: SanteEnv, family: HealthFamily, titleFr: String, noteFr: String?) {
    val hue = HealthHues.of(family)
    // Texte agrandi, petit écran : le titre garde ses mots entiers, « Tout voir » passe dessous ; la note prend toute la largeur.
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        LabelAndTrailing(Modifier.fillMaxWidth(), spacing = 8.dp, labelShare = 1f, label = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconBadge(santeFamilyIcon(family), hue, 32.dp)
                Text(titleFr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
        }) {
            TextButton({ env.go(HealthNav.Place.Family(family)) },
                Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Tout voir : ${family.titleFr}" }.testTag("health-family-${family.name}")) {
                Text("Tout voir")
            }
        }
        noteFr?.let { SanteNote(it) }
    }
}

private fun santeDefaultPeriod(key: SeriesKey) =
    if (HealthCatalog.spec(key.metric).nature == MetricNature.SAMPLES) HealthPeriod.DAY else HealthPeriod.MONTH

@Composable
private fun SanteSessionRow(env: SanteEnv, s: SessionView) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClickLabel = "Ouvrir la séance") { env.go(HealthNav.Place.Session(s.id, s.day)) }
        .padding(vertical = 10.dp).testTag("health-session"), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        LabelAndTrailing(Modifier.weight(1f), spacing = 12.dp, labelShare = .55f, stackedGap = 4.dp, label = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(s.titleFr, style = MaterialTheme.typography.bodyLarge)
                SanteNote("${s.whenFr} · ${s.sourcesFr}")
                s.mergedFr?.let { SanteNote(it) }
                s.conflictsFr?.let { SanteNote(it) }
            }
        }) {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(s.durationFr, style = santeMono())
                s.distanceFr?.let { Text(it, style = santeMono()) }
                s.paceFr?.let { SanteNote(it) }
            }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f))
}

// ——— Accueil ———————————————————————————————————————————————————————————————————

@Composable
private fun SanteHome(env: SanteEnv, openProgress: (() -> Unit)? = null) {
    val from = env.today.minusDays(HealthReading2027.HOME_DAYS - 1)
    val viewKey="home|${env.today}|${env.zone}"
    val key="$viewKey|${env.refresh}"
    val state = rememberSanteRead<SanteHomeRead>(env.reads,key,{it.universe.episodes},
        knownIdentity=Triple(env.data,env.presentationEpoch,viewKey),usable={!it.universe.limited || it.universe.values.isNotEmpty() || it.universe.nights.isNotEmpty() || it.universe.activities.isNotEmpty() || it.universe.fine.isNotEmpty()}) { progress ->
        val universe = HealthReading2027.universe(env.data, from, env.today, env.zone, prepareMissing=false) { progress("Lecture de tes dernières semaines · ${SANTE_SHORT.format(it)}") }
        // The home shows duration/date/source only. Detailed phases are read on the
        // existing night-detail gesture, never before this known first image.
        SanteHomeRead(universe,santeSoftly {HealthReading2027.readStatus(env.data,env.today,env.zone)}.orEmpty())
    }
    // Persisted facts get their first frame independently of legacy cache migration.
    LaunchedEffect(env.data,env.presentationEpoch,viewKey,env.refresh) {
        try {
            if(HealthReading2027.prepareHomeWindow(env.data,from,env.today,env.zone))env.retry()
        } catch(c:CancellationException) {throw c}
        catch(t:Throwable) {
            if(com.programmesport.ScreenFailures.fatal(t))throw t
            // The limited/error state stays visible; retry remains explicit.
        }
    }
    val ready = (state as? SanteLoad.Done)?.value
    val partialKnown=ready?.universe?.let {it.limited && (it.values.isNotEmpty() || it.nights.isNotEmpty() || it.activities.isNotEmpty() || it.fine.isNotEmpty())}==true
    val syncMark = env.syncFacts?.let { HealthSync.scene(it).let { s -> "${s.stage}|${HealthSync.permissionReads(it).joinToString { r -> r.kind.name }}" } }
    val scene = rememberSanteScene(ready?.let {viewKey},Triple(env.now,syncMark,ready),env.presentationEpoch) {
        val r = ready!!
        val permission = env.syncFacts?.let { HealthSync.permissionReads(it) }.orEmpty()
        HealthHomeComposer(env.zone).compose(HealthHomeInputs(env.now, from, r.universe.values, r.universe.nights, r.universe.activities,
            r.universe.fine, r.universe.limited,
            intervalObservations = r.universe.intervalObservations, factWindow = r.universe.factWindow,
            reads = (r.reads + permission).distinctBy { it.sourceFr to it.kind }))
    }
    var query by rememberSaveable { mutableStateOf("") }
    var settled by remember { mutableStateOf(query.trim()) }
    LaunchedEffect(query) { delay(350); settled = query.trim() }

    Page("") {
        openProgress?.let { ProgressEntry(it) }
        SanteTop(env)
        val s = scene?.getOrNull()
        Column(Modifier.fillMaxWidth().testTag("health-2027-home"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SanteOverline(s?.dateFr ?: "Santé")
            Text(if(partialKnown) "Tes données enregistrées" else s?.headlineFr ?: "Santé", Modifier.semantics { heading() }.testTag("health-home-headline"),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold))
            s?.lastMeasureFr?.let { SanteNote(it) }
        }
        // Synchronisation réelle : la carte dit l'état, elle ne confirme rien. Un aperçu ouvre la vérification.
        env.syncFacts?.let { facts ->
            val sync = HealthSync.scene(facts)
            HealthSyncGlance2027(sync.glance, {
                if (sync.glance.result?.action == com.programmesport.experience.health.SyncAction.REVIEW &&
                    // Vérification finale : l'aperçu de synchronisation sans source d'archive (séances du pont D-61) ouvre
                    // aussi la revue, au lieu des sources.
                    (facts.result?.reviewSource == "health_connect_legacy" || facts.result?.reviewSource == null)) env.review() else env.sources()
            })
        }
        SanteRefreshStatus(state)
        SanteHcDailyTotals(env,from,env.today)
        // Brief daté, au rythme de la journée (WC-G46-HEALTH-01) : lu dans la scène d'accueil, rien de recalculé.
        val brief = remember(s, env.now.hour, env.training) {
            s?.let { com.programmesport.experience.health.HealthBrief.scene(it, env.training, env.now, env.zone) }
                ?.let { b -> if (b.suggestion?.opening == com.programmesport.experience.health.BriefOpening.MOBILITY && env.mobility == null) b.copy(suggestion = null) else b }
        }
        if (settled.isEmpty() && ready?.universe?.limited!=true) brief?.let { b ->
            // La mention « pas un avis médical » est dite une fois, en bas de page (bêta 0.46 : deux fois).
            HealthBrief2027(b, showBoundary = false) { opening ->
                when (opening) {
                    com.programmesport.experience.health.BriefOpening.SLEEP -> env.go(HealthNav.Place.Family(HealthFamily.SLEEP))
                    com.programmesport.experience.health.BriefOpening.RECOVERY -> env.go(HealthNav.Place.Family(HealthFamily.RECOVERY))
                    com.programmesport.experience.health.BriefOpening.MOBILITY -> env.mobility?.invoke()
                }
            }
        }
        // La recherche comme une barre de recherche One UI : une pilule pleine, sans trait.
        TextField(query, { query = it.take(200) }, Modifier.fillMaxWidth().testTag("health-global-search"), singleLine = true,
            placeholder = { Text("Chercher dans ton historique") }, shape = RoundedCornerShape(28.dp),
            colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, disabledIndicatorColor = Color.Transparent,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer, unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer),
            leadingIcon = { Icon(SportIcons.Search, null) },
            trailingIcon = { if (query.isNotEmpty()) IconButton({ query = "" }, Modifier.semantics { contentDescription = "Effacer" }) { Icon(SportIcons.Close, null, Modifier.size(20.dp)) } })
        if (settled.isNotEmpty()) {
            SanteSearch(env, settled)
            return@Page
        }
        when (state) {
            is SanteLoad.Pending -> SanteLoading(state.progressFr ?: "Lecture de tes dernières semaines…")
            SanteLoad.Unavailable, SanteLoad.TooDense -> SanteFailure(env)
            is SanteLoad.Done -> when {
                scene == null -> SanteLoading("Mise en forme…")
                s == null -> SanteFailure(env)
                else -> SanteHomeContent(env, s, state.value, brief?.basisFr)
            }
        }
    }
}

@Composable
private fun SanteHomeContent(env: SanteEnv, scene: HealthHomeScene, read: SanteHomeRead, briefBasis: String? = null) {
    val u = read.universe
    if(u.limited && (u.values.isNotEmpty() || u.nights.isNotEmpty() || u.activities.isNotEmpty() || u.fine.isNotEmpty())) {
        // Only published facts: no trend, absence or comparison across a still missing day.
        SanteNote("Tes données enregistrées sont disponibles. La vue est encore incomplète.")
        val published=u.values.filter {!it.at.isAfter(env.now.toInstant())}
        val sourceCounts=published.groupBy {it.metric}.mapValues {(_,values)->values.map {it.sourceKey}.distinct().size}
        val lines=published.groupBy {SeriesKey.of(it)}.map {(_,values)->
            val v=values.maxWith(compareBy<com.programmesport.healtharchive.HealthDashboardValue> {it.at}.thenBy {it.id})
            val spec=HealthCatalog.spec(v.metric,v.family,v.label)
            MetricLine(SeriesKey.of(v),spec.family,spec.shortFr,HealthCatalog.format(v.value,v.unit,spec),
                SANTE_SHORT.format(v.at.atZone(env.zone)),v.source,
                sourceCounts.getValue(v.metric)-1,v.id,v.revision)
        }.groupBy {it.family}
        lines.forEach { (family,known)->
            SanteGroupHeader(env,family,family.titleFr,santeSourcesFr(known))
            known.forEach {SanteLineRow(env,it)}
        }
        val eventFamilies=buildSet {
            if(u.nights.isNotEmpty())add(HealthFamily.SLEEP)
            if(u.activities.isNotEmpty())add(HealthFamily.ACTIVITY)
            u.fine.forEach {add(HealthCatalog.spec(it.key.metric,it.familyName).family)}
        }
        eventFamilies.filterNot {it in lines}.forEach {family->
            SanteGroupHeader(env,family,family.titleFr,null)
        }
        Disclosure("Comment c’est calculé",tag="health-home-calculation") {
            Text("Cette vue utilise uniquement les journées déjà vérifiées. Les autres journées restent indisponibles pendant leur actualisation.")
            Text(SANTE_BOUNDARY_FR)
        }
        return
    }
    fun nightDay(id: String) = u.nights.firstOrNull { it.id == id }?.end?.atZone(env.zone)?.toLocalDate()
    scene.emptyFr?.let { EmptyState(SportIcons.Body, "Pas encore de données Santé", it, "Connecter une source", env.sources) }
    scene.limitedFr?.let { title ->
        EmptyState(SportIcons.Archive, title, scene.missing.firstOrNull()?.textFr ?: scene.headlineFr, "Toutes mes données", env.archive)
    }
    scene.objects.forEach { o ->
        when (o) {
            is HomeObject.Night -> SanteNightObject(env, o)
            is HomeObject.Heart -> SanteHeartObject(env, o, u.fine.filter { it.key.metric == "heart_rate" }.maxByOrNull { it.lastAt })
            is HomeObject.Movement -> SanteMovementObject(env, o)
            is HomeObject.Lines -> SanteLinesObject(env, o)
        }
    }
    val pinned = env.favorites.mapNotNull(HealthReading2027::parseKey)
    if (pinned.isNotEmpty()) {
        SanteSectionTitle("Épinglées")
        Column(Modifier.fillMaxWidth()) { pinned.forEach { k ->
            val latest = u.values.filter { SeriesKey.of(it) == k }.maxByOrNull { it.at }
            val spec = HealthCatalog.spec(k.metric, latest?.family, latest?.label)
            SanteRow(spec.shortFr, latest?.let { "${env.age(it.at)} · ${it.source}" } ?: "Pas de mesure enregistrée depuis le ${SANTE_SHORT.format(u.from)}",
                latest?.let { HealthCatalog.format(it.value, it.unit, spec) }, "health-pinned", "Ouvrir ${spec.shortFr}") {
                env.go(HealthNav.Place.Metric(k, santeDefaultPeriod(k), null))
            }
        } }
    }
    if (scene.changes.isNotEmpty()) {
        SanteSectionTitle("Ce qui a changé")
        Column(Modifier.fillMaxWidth()) { scene.changes.forEach { SanteNoteRow(env, it, SportIcons.Progress, ::nightDay) } }
    }
    if (scene.missing.isNotEmpty() && scene.limitedFr == null) {
        SanteSectionTitle("Ce qui manque")
        // Bêta 0.46 : treize lignes à la minute près. La cause (lecture) en tête, trois manques, le reste sur demande.
        var allMissing by rememberSaveable { mutableStateOf(false) }
        val shown = if (allMissing) scene.missing else scene.missing.take(MISSING_SHOWN)
        Column(Modifier.fillMaxWidth()) {
            shown.forEach { SanteNoteRow(env, it, SportIcons.Help, ::nightDay) }
            if (scene.missing.size > MISSING_SHOWN) TextButton({ allMissing = !allMissing },
                Modifier.heightIn(min = 48.dp).semantics { stateDescription = if (allMissing) "déplié" else "replié" }.testTag("health-missing-more")) {
                Text(if (allMissing) "Afficher moins" else "Voir les ${scene.missing.size - MISSING_SHOWN} autres manques")
            }
        }
    }
    // Les familles déjà montrées s'ouvrent par « Tout voir » ; Explorer ne garde que les autres (aucune répétition).
    val shownFamilies = scene.objects.map { it.family }.toSet()
    val families = scene.families.filter { it.family !in shownFamilies }
    if (families.isNotEmpty()) SanteSectionTitle(if (shownFamilies.isEmpty()) "Explorer" else "Autres familles")
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) { families.forEach { f ->
        Row(Modifier.fillMaxWidth().clip(Calm.cardShape).background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClickLabel = "Ouvrir ${f.family.titleFr}") { env.go(HealthNav.Place.Family(f.family)) }
            .padding(horizontal = 16.dp, vertical = 14.dp).testTag("health-family-${f.family.name}"),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconBadge(santeFamilyIcon(f.family), HealthHues.of(f.family))
            Column(Modifier.weight(1f)) {
                Text(f.family.titleFr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                SanteNote(f.summaryFr)
            }
            CalmChevron()
        }
    } }
    ListRow("", "Toutes mes données", "Mesures originales, versions et corrections", icon = SportIcons.Archive, onClick = env.archive)
    HealthDataCoverageEntry(env.coverage, env.data)
    ListRow("", "Sources et imports", "Samsung Health, Health Connect, fichiers et sauvegardes", icon = SportIcons.Sync, onClick = env.sources)
    Disclosure("Comment c’est calculé", "health-home-calculation") {
        Text(SANTE_BOUNDARY_FR)
        briefBasis?.let { Text(it, Modifier.testTag("health-brief-basis")) }
        Text("Si une lecture est rédigée par l’IA en ligne, elle utilise les lignes affichées et ne constitue pas un diagnostic.")
        Text("Les sources restent distinctes. Les pas d’aujourd’hui additionnent les périodes disponibles ; la journée est encore en cours. Les absences récentes peuvent venir d’une lecture incomplète, pas de tes journées.")
        scene.objects.filterIsInstance<HomeObject.Movement>().forEach { movement ->
            movement.days?.let { Text(it.captionFr) }
            movement.today?.quantityNoteFr?.let { Text(it) }
        }
        scene.objects.filterIsInstance<HomeObject.Lines>().forEach { it.trendNoteFr?.let { note -> Text(note, Modifier.testTag("health-home-trend-note")) } }

    }
}

/** Dite une fois sur l'accueil (le brief ne la répète plus). */
internal const val SANTE_BOUNDARY_FR = "Santé montre ce que tes sources ont mesuré et transmis. Ce n'est ni un avis médical ni un diagnostic : " +
    "un écart décrit tes mesures, pas leur cause. En cas de doute sur ta santé, parles-en à un professionnel."

private const val MISSING_SHOWN = 4

@Composable
private fun SanteNoteRow(env: SanteEnv, note: HomeNote, glyph: ImageVector, nightDay: (String) -> LocalDate?) {
    val key = note.key
    val nightId = note.nightId
    val day = nightId?.let(nightDay)
    val target: (() -> Unit)? = when {
        key != null -> ({ env.go(HealthNav.Place.Metric(key, santeDefaultPeriod(key), null)) })
        nightId != null && day != null -> ({ env.go(HealthNav.Place.Night(nightId, day)) })
        note.kind == NoteKind.READ -> env.coverage
        else -> null
    }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).then(if (target != null) Modifier.clickable(onClickLabel = "Voir le détail", onClick = target) else Modifier)
        .padding(vertical = 10.dp).testTag("health-note-${note.kind.name}"), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(glyph, null, Modifier.size(20.dp), note.family?.let { HealthHues.of(it) } ?: santeMuted())
        Text(note.textFr, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        if (target != null) CalmChevron()
    }
}

/**
 * Une carte d'accueil, comme une tuile de Samsung Health : l'icône de la famille, son nom et « Tout voir » ; dessous la
 * valeur en grand et une seule phrase. Toucher la valeur ouvre son détail.
 */
@Composable
private fun SanteHomeCard(env: SanteEnv, family: HealthFamily, title: String, allLabel: String, tag: String, open: (() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit) {
    val hue = HealthHues.of(family)
    Surface(shape = Calm.cardShape, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth().testTag(tag)) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(santeFamilyIcon(family), hue, 32.dp)
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                TextButton({ env.go(HealthNav.Place.Family(family)) }, Modifier.heightIn(min = 48.dp)
                    .semantics { contentDescription = allLabel }.testTag("health-family-${family.name}")) {
                    Text("Tout voir"); Icon(SportIcons.ChevronForward, null, Modifier.size(16.dp))
                }
            }
            Column(Modifier.fillMaxWidth().padding(end = 12.dp).clip(RoundedCornerShape(12.dp))
                .then(if (open != null) Modifier.clickable(onClickLabel = "Voir le détail", onClick = open) else Modifier),
                verticalArrangement = Arrangement.spacedBy(2.dp), content = content)
        }
    }
}

@Composable
private fun SanteNightObject(env: SanteEnv, o: HomeObject.Night) {
    val n = o.night
    SanteHomeCard(env, HealthFamily.SLEEP, HealthFamily.SLEEP.titleFr, "Voir les nuits", "health-object-SLEEP", { env.go(HealthNav.Place.Night(n.id, n.wakeDay)) }) {
        SanteBigValue(n.providedFr ?: n.windowDurationFr, if (n.providedFr == null) "coucher–réveil" else null)
        SanteNote("${o.whenFr} · ${n.sourcesFr}")
    }
}

@Composable
private fun SanteHeartObject(env: SanteEnv, o: HomeObject.Heart, fine: FineMetricInput?) {
    val line = o.resting ?: o.others.firstOrNull()
    SanteHomeCard(env, HealthFamily.CARDIO, o.titleFr, "Voir le cœur", "health-object-CARDIO", null) {
        if (line != null) {
            // Un seul texte (lu d'un trait) : la valeur en grand, son libellé à côté ; toucher ouvre la mesure.
            SanteBigValue(line.valueFr, line.labelFr, Modifier.fillMaxWidth().testTag("health-line-${line.key.metric}")
                .clickable(onClickLabel = "Ouvrir ${line.labelFr}") { env.go(HealthNav.Place.Metric(line.key, santeDefaultPeriod(line.key), null)) })
            SanteNote(line.sourceFr)
        } else if (o.fineAvailable && fine != null) SanteNote("Mesures détaillées disponibles")
    }
}

@Composable
private fun SanteMovementObject(env: SanteEnv, o: HomeObject.Movement) {
    SanteHomeCard(env, HealthFamily.ACTIVITY, o.titleFr, "Voir le mouvement", "health-object-ACTIVITY", { env.go(HealthNav.Place.Family(HealthFamily.ACTIVITY)) }) {
        val value = o.today?.valueFr ?: o.steps?.valueFr ?: o.lastSession?.durationFr
        value?.let { SanteBigValue(it, null) }
        if (o.today?.quantityNoteFr != null) SanteNote("Total à vérifier")
        else if (o.sessionsThisWeek > 0) SanteNote("${o.sessionsThisWeek} séance${if (o.sessionsThisWeek > 1) "s" else ""} cette semaine")
        else (o.steps?.sourceFr ?: o.lastSession?.sourcesFr)?.let { SanteNote(it) }
    }
}

@Composable
private fun SanteLinesObject(env: SanteEnv, o: HomeObject.Lines) {
    SanteHomeCard(env, o.family, o.titleFr, "Voir les mesures", "health-object-${o.family.name}", null) {
        o.lines.firstOrNull()?.let { line ->
            // Un seul texte (lu d'un trait) : la valeur en grand, son libellé à côté ; toucher ouvre la mesure.
            SanteBigValue(line.valueFr, line.labelFr, Modifier.fillMaxWidth().testTag("health-line-${line.key.metric}")
                .clickable(onClickLabel = "Ouvrir ${line.labelFr}") { env.go(HealthNav.Place.Metric(line.key, santeDefaultPeriod(line.key), null)) })
            SanteNote(line.sourceFr)
        }
    }
}

/** L'icône d'une famille de mesures. */
private val SANTE_FAMILY_ICONS: Map<HealthFamily, ImageVector> by lazy { mapOf(
    HealthFamily.SLEEP to SportIcons.Moon, HealthFamily.CARDIO to SportIcons.Heart, HealthFamily.ACTIVITY to SportIcons.Steps,
    HealthFamily.BODY to SportIcons.Body, HealthFamily.RECOVERY to SportIcons.Flame, HealthFamily.NUTRITION to OutdoorIcons2027.Water,
) }
private fun santeFamilyIcon(f: HealthFamily): ImageVector = SANTE_FAMILY_ICONS[f] ?: SportIcons.Info

// ——— Recherche ——————————————————————————————————————————————————————————————————

@Composable
private fun SanteSearch(env: SanteEnv, query: String) {
    LaunchedEffect(query,env.boundsKnown) {if(query.isNotBlank() && !env.boundsKnown)env.requestBounds()}
    val key = "search|$query|${env.bounds}|${env.refresh}"
    val state: SanteLoad<HealthSearchRead> = if (!env.boundsKnown) SanteLoad.Pending("Ouverture de ton historique…")
    else rememberSanteRead(env.reads, key, { it.episodes }) {
        HealthReading2027.search(env.data, query, env.bounds, env.zone).takeUnless { it.limited }
    }
    var shown by rememberSaveable(query) { mutableIntStateOf(20) }
    var shownMetrics by rememberSaveable(query) { mutableIntStateOf(40) }
    when (state) {
        is SanteLoad.Pending -> SanteLoading("Recherche dans tout ton historique…")
        SanteLoad.TooDense -> EmptyState(SportIcons.Search, "Recherche trop large",
            "Trop de mesures correspondent pour une réponse complète ; aucun résultat partiel n'est montré. Précise une date : « vélo mars 2024 », « poids 2025 ».")
        SanteLoad.Unavailable -> SanteFailure(env)
        is SanteLoad.Done -> {
            val r = state.value
            val series = r.series
            r.excludedScalarHeaders?.takeIf {it>0}?.let {count ->
                SanteNote("$count mesure${if(count>1) "s" else ""} exclue${if(count>1) "s" else ""} par toi.")
            }
            val fine = remember(r) { r.descriptors.filter { it.fine }.filter { d -> series.none { it.key == SeriesKey(d.metric, d.unit, d.sourceKey) } } }
            if (series.isEmpty() && fine.isEmpty() && r.episodes.isEmpty()) {
                EmptyState(SportIcons.Search, "Aucun résultat",
                    if((r.excludedScalarHeaders ?: 0)>0) "Les mesures correspondantes ont été exclues par toi ; les sources restent conservées."
                    else "Aucun résultat pour « $query ». Essaie un autre mot ou une date.")
                return
            }
            if (series.isNotEmpty() || fine.isNotEmpty()) SanteSectionTitle("Mesures")
            Column(Modifier.fillMaxWidth()) { series.take(shownMetrics).forEach { row ->
                val k = row.key
                val first = row.first.at.atZone(env.zone).toLocalDate()
                val last = row.latest
                val lastDay = last.at.atZone(env.zone).toLocalDate()
                val span = ChronoUnit.DAYS.between(first, lastDay)
                val period = when { span < 7 -> HealthPeriod.WEEK; span < 30 -> HealthPeriod.MONTH; span < 91 -> HealthPeriod.QUARTER; else -> HealthPeriod.YEAR }
                val spec = HealthCatalog.spec(k.metric, last.family, last.label)
                SanteRow(spec.shortFr, "${row.count} mesure${if (row.count > 1) "s" else ""} · dernière le ${SANTE_DAY.format(lastDay)} · ${last.source}",
                    HealthCatalog.format(last.value, last.unit, spec), "health-search-metric", "Ouvrir ${spec.shortFr}") {
                    env.go(HealthNav.Place.Metric(k, period, lastDay, last.id))
                }
            }
            fine.take((shownMetrics-series.size).coerceAtLeast(0)).forEach { d ->
                val day = d.at.atZone(env.zone).toLocalDate()
                SanteRow(d.label, "Mesures détaillées · ${d.source} · ${SANTE_DAY.format(day)}", null, "health-search-fine", "Ouvrir la journée") {
                    env.go(HealthNav.Place.Metric(SeriesKey(d.metric, d.unit, d.sourceKey), HealthPeriod.DAY, day))
                }
            } }
            val metricRows = series.size + fine.size
            if(shownMetrics<metricRows) TextButton({ shownMetrics += 40 }, Modifier.testTag("health-search-more-metrics")) {
                Text("Afficher les mesures suivantes (${metricRows-shownMetrics})")
            }
            if (r.episodes.isNotEmpty()) SanteSectionTitle("Nuits et activités · ${r.episodes.size}")
            Column(Modifier.fillMaxWidth()) { r.episodes.take(shown).forEach { e ->
                val wake = e.end.atZone(env.zone).toLocalDate()
                // Durée de l'intervalle reçu ; pour une nuit, c'est la fenêtre coucher → réveil, pas une durée de sommeil.
                val span = HumanDuration.seconds(java.time.Duration.between(e.start, e.end).seconds.coerceAtLeast(0))
                    .let { if (e.kind == HealthEpisodeKind.SLEEP) "coucher–réveil $it" else it }
                SanteRow(e.title, "${DateTimeFormatter.ofPattern("EEE d MMM yyyy · HH:mm", Locale.FRENCH).format(e.start.atZone(env.zone))} · $span · ${e.seeds.size} enregistrement${if (e.seeds.size > 1) "s" else ""}",
                    null, "health-search-episode", "Ouvrir") {
                    if (e.kind == HealthEpisodeKind.SLEEP) env.go(HealthNav.Place.Night(e.id, wake))
                    else env.go(HealthNav.Place.Session(e.id, e.start.atZone(env.zone).toLocalDate()))
                }
            } }
            if (shown < r.episodes.size) TextButton({ shown += 20 }) { Text("Afficher les suivants (${r.episodes.size - shown})") }
        }
    }
}

// ——— Famille ————————————————————————————————————————————————————————————————————

private val SANTE_FAMILY_PERIODS = listOf(HealthPeriod.WEEK, HealthPeriod.MONTH, HealthPeriod.QUARTER)


/** The provider's local-day aggregate has no raw record/revision or correction gesture. */
@Composable
private fun SanteHcDailyTotals(env:SanteEnv,from:LocalDate,through:LocalDate) {
    var known by remember(env.data,env.presentationEpoch,from,through,env.zone) {mutableStateOf<HealthConnectDailyRead?>(null)}
    var failed by remember(env.data,env.presentationEpoch,from,through,env.zone) {mutableStateOf(false)}
    var selected by rememberSaveable(from.toString(),through.toString()) {mutableStateOf(through.toString())}
    LaunchedEffect(env.data,env.presentationEpoch,from,through,env.zone,env.refresh) {
        try {known=HealthReading2027.dailyTotals(env.data,from,through,env.zone);failed=false}
        catch(cancelled:CancellationException) {throw cancelled}
        catch(error:Throwable) {if(ScreenFailures.fatal(error))throw error;failed=true}
    }
    val read=known ?: return
    if(!read.knownSource)return
    val day=LocalDate.parse(selected).coerceIn(from,through)
    val labels=remember(read,day,env.zone) {HealthConnectDailyPresentation.labels(read.totals,day,env.zone)}
    val readAt=read.totals.filter {it.day==day.toString() && it.zone==env.zone.id}.maxOfOrNull {Instant.parse(it.readAt)}
    Surface(Modifier.fillMaxWidth().testTag("health-hc-daily-totals"),shape=Calm.cardShape,color=MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(Calm.padding),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            CalmCardHeader(SportIcons.Steps,"Totaux Health Connect",HealthHues.of(HealthFamily.ACTIVITY))
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                IconButton({selected=day.minusDays(1).toString()},enabled=day>from,modifier=Modifier.testTag("health-hc-total-previous").semantics {contentDescription="Jour précédent"}) {
                    Icon(SportIcons.ChevronForward,null,Modifier.size(22.dp).rotate(180f)) }
                Text(SANTE_DAY.format(day),Modifier.testTag("health-hc-total-day"),style=MaterialTheme.typography.titleSmall)
                IconButton({selected=day.plusDays(1).toString()},enabled=day<through,modifier=Modifier.testTag("health-hc-total-next").semantics {contentDescription="Jour suivant"}) {
                    Icon(SportIcons.ChevronForward,null,Modifier.size(22.dp)) }
            }
            labels.forEachIndexed {index,(label,value)->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                    Text(label,Modifier.weight(1f))
                    Text(value,Modifier.testTag("health-hc-total-${HealthConnectDailyPresentation.types[index]}"),style=santeMono())
                }
            }
            if(day==env.today)Text("Journée en cours · mise à jour à la prochaine actualisation.",style=MaterialTheme.typography.bodySmall)
            readAt?.let {Text("Lu le "+it.atZone(env.zone).format(DateTimeFormatter.ofPattern("d MMM à HH:mm",Locale.FRENCH)),style=MaterialTheme.typography.bodySmall)}
            if(failed)Text("Lecture actuelle indisponible. Les totaux enregistrés sont conservés.",style=MaterialTheme.typography.bodySmall)
            if(labels.all {it.second=="Non reçu"})Text("Total journalier non reçu pour cette date.",style=MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun SanteFamily(env: SanteEnv, place: HealthNav.Place.Family) {
    val period = place.period.takeIf { it in SANTE_FAMILY_PERIODS } ?: HealthPeriod.MONTH
    val through = minOf(place.through ?: env.today, env.today)
    val from = period.from(through, null)
    // La période et, avant elle, assez de jours pour situer la plage habituelle (référence personnelle).
    val readFrom = from.minusDays(maxOf(60L, period.days ?: 60L))
    val viewKey="universe|$readFrom|$through|${env.zone}|${place.family}"
    val readKey="$viewKey|${env.refresh}"
    val state = rememberSanteRead<HealthUniverseRead>(env.reads,readKey,{it.episodes},
        knownIdentity=Triple(env.data,env.presentationEpoch,viewKey)) { progress ->
        HealthReading2027.universe(env.data, readFrom, through, env.zone) { progress("Lecture · ${SANTE_SHORT.format(it)}") }.takeUnless { it.limited }
    }
    val ready = (state as? SanteLoad.Done)?.value
    val scene = rememberSanteScene(ready?.let {"$viewKey|$period"},env.now to ready,env.presentationEpoch) {
        val r = ready!!
        FamilyComposer(env.zone).compose(place.family, r.values, from, through, env.now.toInstant(), r.nights, r.activities, r.fine, previous = r.values,
            intervalObservations = r.intervalObservations, factWindow = r.factWindow)
    }
    val hue = HealthHues.of(place.family)
    Page("") {
        SanteTop(env)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SanteOverline(place.family.intentFr, hue, icon = santeFamilyIcon(place.family))
            Text(place.family.titleFr, Modifier.semantics { heading() }.testTag("health-family-title"), style = santeTitle())
        }
        SantePeriods(SANTE_FAMILY_PERIODS, period) { env.swap(place.copy(period = it)) }
        SanteMove("${SANTE_DAY.format(from)} → ${SANTE_DAY.format(through)}", true, through < env.today,
            { env.swap(place.copy(period = period, through = period.move(through, -1))) },
            { env.swap(place.copy(period = period, through = period.move(through, 1).takeIf { it < env.today })) })
        SanteRefreshStatus(state)
        if(place.family==HealthFamily.ACTIVITY)SanteHcDailyTotals(env,maxOf(from,through.minusDays(HealthReading2027.HOME_DAYS-1)),through)
        when (state) {
            is SanteLoad.Pending -> SanteLoading(state.progressFr ?: "Lecture de la période…")
            SanteLoad.TooDense -> SanteFamilyDense(env, place.family, from, through, period) {
                if (period != HealthPeriod.WEEK) env.swap(place.copy(period = HealthPeriod.WEEK)) else env.archive()
            }
            SanteLoad.Unavailable -> SanteFailure(env)
            is SanteLoad.Done -> {
                val s = scene?.getOrNull()
                when {
                    scene == null -> SanteLoading("Mise en forme…")
                    s == null -> SanteFailure(env)
                    else -> {
                        s.emptyFr?.let { EmptyState(SportIcons.Body, "Aucune donnée dans cette période", it) }
                        s.sections.forEach { section ->
                            when (section) {
                                is FamilySection.Sleep -> SanteSleepSection(env, section.scene, ready?.nights.orEmpty())
                                is FamilySection.Series -> SanteSeriesSection(env, section, hue, period, place.through)
                                is FamilySection.Days -> SanteDaysSection(env, section, hue, period, place.through)
                                is FamilySection.Pressure -> SantePressureSection(env, section.scene)
                                is FamilySection.Sessions -> SanteSessionsSection(env, section.scene)
                                is FamilySection.Fine -> SanteFineSection(env, section.entries)
                            }
                        }
                        Disclosure("Comment c’est calculé", "health-family-calculation") {
                            Text("Chaque source reste séparée, sans fusion ni addition entre sources. Les jours sans mesure restent vides. Une lecture trop volumineuse n’affiche pas de résumé partiel ; les mesures originales restent intactes.")
                            Text("Les mesures détaillées s’ouvrent par journée. La tension associe seulement deux valeurs du même enregistrement, sans les rapprocher par leur horaire.")
                            s.sections.forEach { section -> when(section) {
                                is FamilySection.Sleep -> { section.scene.limitsFr.forEach { Text(it) }; section.scene.trend?.let { Text(it.captionFr) } }
                                is FamilySection.Days -> Text(section.scene.captionFr)
                                else -> Unit
                            } }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Le tableau de bord de la famille est refusé. Les séries trouvées par le résumé existant
 * ouvrent l'historique déjà monté. Aucune scène de famille n'est composée à partir d'agrégats.
 */
@Composable
private fun SanteFamilyDense(env: SanteEnv, family: HealthFamily, from: LocalDate, through: LocalDate,
                             period: HealthPeriod, shorten: () -> Unit) {
    val key = "family-doors|$family|$from|$through|${env.refresh}"
    val doors = rememberSanteRead<List<FamilySeriesDoor>>(env.reads, key) {
        HealthReading2027.familySeriesDoors(env.data, family, from, through, env.zone)
    }
    val shortenLabel = if (period != HealthPeriod.WEEK) "Voir une semaine" else "Toutes mes données"
    when (doors) {
        is SanteLoad.Pending -> SanteLoading(doors.progressFr ?: "Recherche des séries de cette famille…")
        is SanteLoad.Unavailable -> SanteFailure(env)
        is SanteLoad.TooDense -> EmptyState(SportIcons.Archive, "Trop de données pour cette vue",
            "Choisis une période plus courte pour voir tes mesures.",
            shortenLabel, shorten)
        is SanteLoad.Done -> {
            val list = doors.value
            if (list.isEmpty()) EmptyState(SportIcons.Archive, "Aucune série de cette famille dans cette période",
                "Essaie une période plus courte.",
                shortenLabel, shorten)
            else {
                EmptyState(SportIcons.Archive, "Ouvre une mesure pour voir le détail",
                    "Ouvre une mesure pour voir son historique.")
                Column(Modifier.fillMaxWidth()) {
                    list.forEachIndexed { index, door ->
                        val spec = HealthCatalog.spec(door.key.metric)
                        val subtitle = if (door.scalarCount == null) {
                            "${door.sourceFr} · mesures détaillées"
                        } else {
                            val excluded = door.excluded?.takeIf { it > 0 }?.let { n ->
                                " · $n exclue${if (n > 1) "s" else ""} par toi"
                            }.orEmpty()
                            val whenFr = door.latestAt?.let { " · dernière le ${SANTE_DAY.format(it.atZone(env.zone))}" }.orEmpty()
                            "${door.scalarCount} mesure${if (door.scalarCount > 1) "s" else ""} enregistrée${if (door.scalarCount > 1) "s" else ""}$whenFr · ${door.sourceFr}$excluded"
                        }
                        val value = if (door.latestValue != null && door.latestUnit != null)
                            HealthCatalog.format(door.latestValue, door.latestUnit, spec) else null
                        SanteRow(spec.shortFr, subtitle, value, "health-family-door-$index", "Ouvrir l'historique de ${spec.shortFr}") {
                            val history = env.history
                            if (history != null && env.boundsKnown && env.bounds != null) history(door.key)
                            else env.go(HealthNav.Place.Metric(door.key, HealthPeriod.YEAR, through))
                        }
                    }
                }
                TextButton(shorten, Modifier.testTag("health-family-shorter")) { Text(shortenLabel) }
            }
        }
    }
}

@Composable
private fun SanteSectionHeader(title: String, sourceFr: String, open: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClickLabel = "Ouvrir le détail de $title", onClick = open).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
            SanteNote(sourceFr)
        }
        Text("Détail", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Icon(SportIcons.ChevronForward, null, Modifier.size(18.dp), MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun SanteSeriesSection(env: SanteEnv, section: FamilySection.Series, hue: Color, period: HealthPeriod, through: LocalDate?) {
    val scene = section.scene
    Column(Modifier.fillMaxWidth().testTag("health-section-${scene.key.metric}"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SanteSectionHeader(scene.titleFr, scene.sourceFr) { env.go(HealthNav.Place.Metric(scene.key, period, through)) }
        if (scene.points.isEmpty()) SanteNote(scene.emptyFr ?: "Aucune mesure dans cette période.")
        else HealthSeriesChart(scene, hue, null, { p -> env.go(HealthNav.Place.Metric(scene.key, period, through, p.obs.id)) },
            height = 150.dp, tag = "health-family-chart-${scene.key.metric}")
        scene.stats?.let { st -> SanteNote("Dernière ${st.latest.valueFr} (${st.latest.atFr}) · plus basse ${st.min.valueFr} · plus haute ${st.max.valueFr} · ${st.count} mesure${if (st.count > 1) "s" else ""}") }
        scene.gapSummaryFr?.let { SanteNote(it) }
        scene.usual?.let { SanteNote(it.textFr) }
        if (section.otherSourcesFr.isNotEmpty()) SanteNote(section.otherSourcesFr.joinToString(" · "))
    }
}

@Composable
private fun SanteDaysSection(env: SanteEnv, section: FamilySection.Days, hue: Color, period: HealthPeriod, through: LocalDate?) {
    val scene = section.scene
    Column(Modifier.fillMaxWidth().testTag("health-section-${scene.key.metric}"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SanteSectionHeader(scene.titleFr, scene.sourceFr) { env.go(HealthNav.Place.Metric(scene.key, period, through)) }
        HealthDaysChart(scene, hue, null, { env.go(HealthNav.Place.Metric(scene.key, period, through, santeDayToken(it.day))) },
            height = 140.dp, tag = "health-family-chart-${scene.key.metric}")
        scene.stats?.let { SanteNote("Moyenne des jours avec valeur : ${it.meanFr} · ${it.daysWithValue} jour${if (it.daysWithValue > 1) "s" else ""} avec valeur") }
        scene.usual?.let { SanteNote(it.textFr) }
        scene.unusual?.let { FactLine(SportIcons.Info, it.textFr, tint = MaterialTheme.colorScheme.primary) }
        if (section.otherSourcesFr.isNotEmpty()) SanteNote(section.otherSourcesFr.joinToString(" · "))
    }
}

@Composable
private fun SanteSleepSection(env: SanteEnv, s: SleepScene, inputs: List<SleepNightInput>) {
    var shown by rememberSaveable { mutableIntStateOf(7) }
    // Une nuit choisie dans un graphe l'est dans les deux (même réveil) ; sauvegardée comme une date, jamais une valeur.
    var pickedText by rememberSaveable { mutableStateOf<String?>(null) }
    val picked = pickedText?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    s.trend?.let { t ->
        SanteSectionTitle("Durées")
        HealthNightTrendChart(t, picked, { pickedText = it.wakeDay.toString() })
        t.slots.firstOrNull { it.wakeDay == picked }?.let { slot -> SanteNightReadout(env, slot.readoutFr, slot.nightId, slot.wakeDay, "health-sleep-trend-readout") }
            ?: SanteNote("Touche ou glisse sur une nuit pour lire ses durées exactes.")
        t.unusual?.let { FactLine(SportIcons.Info, it.textFr, tint = MaterialTheme.colorScheme.primary) }
    }
    s.regularity?.let { r ->
        SanteSectionTitle("Régularité")
        SanteNote("Coucher et réveil, nuit par nuit.")
        HealthRegularityChart(r, picked, { pickedText = it.wakeDay.toString() })
        r.slots.firstOrNull { it.wakeDay == picked }?.let { slot -> SanteNightReadout(env, slot.readoutFr, slot.nightId, slot.wakeDay, "health-sleep-regularity-readout") }
        r.bedSpreadFr?.let { SanteNote(it) }
        r.wakeSpreadFr?.let { SanteNote(it) }
    }
    SanteSectionTitle("Nuits · ${s.nights.size}")
    val hue = HealthHues.of(HealthFamily.SLEEP)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) { s.nights.take(shown).forEach { n -> key(n.id) {
        // Compact source facts suffice for the list; detailed chronology is read when the night opens.
        val view = n
        Surface(onClick = { env.go(HealthNav.Place.Night(view.id, view.wakeDay)) }, color = hue.copy(alpha = .06f), shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().testTag("health-night-row").semantics(mergeDescendants = true) { contentDescription = view.descriptionFr }) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(view.titleFr, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    Text(view.providedFr ?: view.windowDurationFr, style = santeMono())
                }
                SanteNote(listOfNotNull(view.windowFr, if (view.providedFr == null) "coucher–réveil seulement" else null, view.mergedFr).joinToString(" · "))
                when {
                    view.hasPhases -> HealthHypnogram(view, mini = true)
                    view.phasesPending -> Box(Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = .3f)))
                    else -> SanteNote("Phases indisponibles.")
                }
                view.alsoFr?.let { SanteNote(it) }
            }
        }
    } } }
    if (shown < s.nights.size) TextButton({ shown += 14 }) { Text("Afficher plus de nuits (${s.nights.size - shown})") }
}

@Composable
private fun SantePressureSection(env: SanteEnv, p: PressureScene) {
    SanteSectionTitle("Tension")
    SanteNote(p.sourceFr)
    p.emptyFr?.let { SanteNote(it) }
    if (p.pairs.isNotEmpty()) {
        HealthPressureChart(p)
        Column(Modifier.fillMaxWidth()) { p.pairs.takeLast(6).asReversed().forEach { q ->
            SanteRow(q.atFr, "Systolique et diastolique du même enregistrement", "${q.systolic.valueFr.substringBefore(' ')}/${q.diastolic.valueFr}",
                "health-pressure-pair", "Ouvrir la mesure originale") { env.go(HealthNav.Place.Source(q.systolic.revision)) }
        } }
    }
    if (p.unpaired.isNotEmpty()) SanteNote("${p.unpaired.size} valeur${if (p.unpaired.size > 1) "s" else ""} sans sa paire dans le même enregistrement : jamais appariée${if (p.unpaired.size > 1) "s" else ""} par proximité.")
}

/** Lecture exacte d'une nuit choisie dans un graphe, annoncée ; la nuit reçue s'ouvre en un geste. */
@Composable
private fun SanteNightReadout(env: SanteEnv, textFr: String, nightId: String?, wakeDay: LocalDate, tag: String) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }.testTag(tag),
        verticalAlignment = Alignment.CenterVertically) {
        Text(textFr, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        nightId?.let { id -> TextButton({ env.go(HealthNav.Place.Night(id, wakeDay)) }) { Text("Ouvrir") } }
    }
}

@Composable
private fun SanteSessionsSection(env: SanteEnv, a: ActivityScene) {
    var shown by rememberSaveable { mutableIntStateOf(10) }
    SanteSectionTitle("Séances · ${a.sessions.size}")
    HealthWeeksChart(a)
    Column(Modifier.fillMaxWidth()) { a.sessions.take(shown).forEach { SanteSessionRow(env, it) } }
    if (shown < a.sessions.size) TextButton({ shown += 20 }) { Text("Afficher les suivantes (${a.sessions.size - shown})") }
    a.emptyFr?.let { SanteNote(it) }
}

@Composable
private fun SanteFineSection(env: SanteEnv, entries: List<FineMetricInput>) {
    SanteSectionTitle("Mesures détaillées")
    SanteNote("Ouvre une mesure pour consulter les journées.")
    Column(Modifier.fillMaxWidth()) { entries.forEach { e ->
        val day = e.lastAt.atZone(env.zone).toLocalDate()
        SanteRow(e.labelFr, "${e.sourceFr} · dernière ${env.age(e.lastAt)}", null, "health-fine-${e.key.metric}", "Ouvrir la journée") {
            env.go(HealthNav.Place.Metric(e.key, HealthPeriod.DAY, day))
        }
    } }
}

// ——— Détail universel d'une métrique ————————————————————————————————————————————

private val SANTE_METRIC_PERIODS = listOf(HealthPeriod.DAY, HealthPeriod.WEEK, HealthPeriod.MONTH, HealthPeriod.QUARTER, HealthPeriod.YEAR, HealthPeriod.ALL)
private val SANTE_ZOOMS = listOf(0 to "Journée", 360 to "6 h", 60 to "1 h", 15 to "15 min")

private class SanteMetricView(val detail: MetricDetailScene, val heart: HeartDayScene?, val window: SeriesScene?) {
    override fun toString() = "SanteMetricView(REDACTED)"
}

@Composable
private fun SanteMetric(env: SanteEnv, place: HealthNav.Place.Metric) {
    val key = place.key
    val spec = HealthCatalog.spec(key.metric)
    val hue = HealthHues.of(spec.family)
    val through = minOf(place.through ?: env.today, env.today)
    val period = place.period
    LaunchedEffect(period,env.boundsKnown) {if(period==HealthPeriod.ALL && !env.boundsKnown)env.requestBounds()}
    val first = env.bounds?.first
    val fine = spec.nature == MetricNature.SAMPLES || key in env.reads.fineKeys()
    val viewKey="metric|${HealthReading2027.keyText(key)}|$period|$through|${if(period==HealthPeriod.ALL)first else ""}|${env.zone}"
    val readKey="$viewKey|${env.refresh}"
    val state: SanteLoad<HealthReading2027.MetricRead> = if (period == HealthPeriod.ALL && !env.boundsKnown) SanteLoad.Pending("Recherche du début de ton historique…")
    else rememberSanteRead(env.reads,readKey,{(it as? HealthReading2027.MetricRead.Values)?.episodes.orEmpty()},
        knownIdentity=Triple(env.data,env.presentationEpoch,viewKey)) {
        var read = HealthReading2027.metric(env.data, key, fine, period, through, first, env.zone)
        // Une mesure fine inconnue de cette visite (reprise, recherche) : les jours sont relus par agrégats plutôt qu'affichés vides.
        if (!fine && period != HealthPeriod.DAY && read is HealthReading2027.MetricRead.Values && read.values.none { SeriesKey.of(it) == key })
            read = HealthReading2027.metric(env.data, key, true, period, through, first, env.zone)
        read.takeUnless { it is HealthReading2027.MetricRead.Limited }
    }

    // Sélection : une mesure (son identifiant) ou un jour (« d:AAAA-MM-JJ ») ; gardée en changeant d'échelle.
    var selected by rememberSaveable { mutableStateOf(place.inspectedId) }
    LaunchedEffect(place.inspectedId) { if (place.inspectedId != null) selected = place.inspectedId }
    // Tranche d'une journée : zoom dans une journée lue, ou lecture par tranche quand la journée entière est trop dense.
    var zoomLength by rememberSaveable(readKey) { mutableIntStateOf(0) }
    var zoomStart by rememberSaveable(readKey) { mutableLongStateOf(0L) }
    val dayStart = through.atStartOfDay(env.zone).toInstant()
    val dayEnd = through.plusDays(1).atStartOfDay(env.zone).toInstant()
    val sliceWindow = if (period == HealthPeriod.DAY && zoomLength > 0) {
        val a = Instant.ofEpochSecond(zoomStart.coerceIn(dayStart.epochSecond, dayEnd.epochSecond - 60))
        TimeWindow(a, minOf(a.plusSeconds(zoomLength * 60L), dayEnd))
    } else null
    val dayLimited = period == HealthPeriod.DAY && state is SanteLoad.TooDense
    val sliceKey = if (dayLimited && sliceWindow != null) "slice|${HealthReading2027.keyText(key)}|${sliceWindow.from}|${sliceWindow.until}|${env.refresh}" else null
    val slice = if (sliceKey != null && sliceWindow != null) rememberSanteRead<HealthReading2027.MetricRead>(env.reads, sliceKey) {
        HealthReading2027.slice(env.data, sliceWindow.from, sliceWindow.until, fine, env.zone).takeUnless { it is HealthReading2027.MetricRead.Limited }
    } else null

    val ready = (state as? SanteLoad.Done)?.value
    val sliceReady = (slice as? SanteLoad.Done)?.value
    val identity = when {
        ready != null -> "$viewKey|${sliceWindow?.from}|${sliceWindow?.until}"
        sliceReady != null -> "$sliceKey"
        else -> null
    }
    val view = rememberSanteScene(identity,Triple(env.now,ready,sliceReady),env.presentationEpoch) {
        val now = env.now.toInstant()
        val composer = MetricDetailComposer(env.zone)
        val day = TimeWindow(dayStart, dayEnd)
        val values = ((ready ?: sliceReady) as? HealthReading2027.MetricRead.Values)?.values.orEmpty()
        val episodes = ((ready ?: sliceReady) as? HealthReading2027.MetricRead.Values)?.episodes.orEmpty()
        val detail = when (val r = ready ?: sliceReady!!) {
            is HealthReading2027.MetricRead.Values -> composer.compose(key, period, through, now, r.values, r.previous, firstDay = first,
                intervalObservations = r.intervalObservations, factWindow = r.factWindow)
            is HealthReading2027.MetricRead.Aggregates -> composer.compose(key, period, through, now, emptyList(), aggregates = r.days, aggregatesLimited = r.limited, firstDay = first)
            is HealthReading2027.MetricRead.Limited -> error("HEALTH_VIEW_LIMIT")
        }
        // Le contexte et la répartition décrivent une journée entière : jamais calculés sur une tranche.
        val heart = if (ready != null && period == HealthPeriod.DAY && key.metric == "heart_rate" && values.isNotEmpty())
            CardioComposer(env.zone).heartDay(key, values, day, now, HealthReading2027.nights(episodes, values), HealthReading2027.activities(episodes),
                HealthReading2027.latestBefore(values, "resting_heart_rate", dayEnd)) else null
        val window = sliceWindow?.let { SeriesComposer(env.zone).compose(key, values, it, now, titleFr = detail.titleFr) }
        SanteMetricView(detail, heart, window)
    }
    val v = view?.getOrNull()
    val exclusions = when(val r = ready ?: sliceReady) {
        is HealthReading2027.MetricRead.Values -> r.exclusions
        is HealthReading2027.MetricRead.Aggregates -> r.exclusions
        else -> null
    }
    val excluded = exclusions?.takeIf { it.complete }?.series?.firstOrNull { it.series == HealthSeriesId(key.metric,key.unit,key.sourceKey) }?.excluded

    // Lot B : pendant la lecture d'une autre période, le titre et la source restent ceux déjà lus (même mesure, même
    // source) ; le reste de l'en-tête n'est montré qu'avec la période qu'il décrit.
    var lastHeader by remember(env.data,env.presentationEpoch,key) {mutableStateOf<Pair<String,String>?>(null)}
    v?.detail?.let { lastHeader = it.titleFr to it.sourceFr }
    val others = env.reads.otherSources(key)

    Page("") {
        SanteTop(env)
        SanteRefreshStatus(state)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // Bêta 0.46 : la source en surtitre rouge capitales. La famille dans sa couleur ; la source, neutre, sous le titre.
            SanteOverline(spec.family.titleFr, hue, icon = santeFamilyIcon(spec.family))
            Text(v?.detail?.titleFr ?: lastHeader?.first ?: spec.shortFr, Modifier
                .askable(com.programmesport.experience.copilot.SelfNode.HealthMetric(key.metric, spec.shortFr), spec.shortFr)
                .semantics { heading() }.testTag("health-metric-title"), style = santeTitle())
            (v?.detail?.sourceFr ?: lastHeader?.second)?.let { Text(it, Modifier.testTag("health-metric-source"), style = MaterialTheme.typography.bodyMedium, color = santeMuted()) }
            if (dayLimited) sliceWindow?.let { w ->
                SanteNote("${SANTE_DAY.format(through)} · ${SANTE_TIME.format(w.from.atZone(env.zone))} → ${SANTE_TIME.format(w.until.atZone(env.zone))}" +
                    (v?.window?.stats?.let { " · ${it.count} mesure${if (it.count > 1) "s" else ""}" } ?: ""))
            } else v?.detail?.let { SanteNote("${it.periodFr} · ${it.observationsFr}") }
            excluded?.takeIf { it > 0 }?.let { count ->
                SanteNote("$count mesure${if(count>1) "s" else ""} exclue${if(count>1) "s" else ""} par toi" +
                    if(exclusions?.scope == HealthObservationScope.SCALAR_HEADERS) " (mesures résumées de cette période)" else " (cette période)")
            }
        }
        // La même mesure chez d'autres sources, à côté du titre : un geste pour changer de source, jamais une fusion.
        if (others.isNotEmpty()) SanteSourceSwitch(v?.detail?.sourceFr ?: lastHeader?.second, others) { k -> env.swap(place.copy(key = k, inspectedId = null)) }
        SantePeriods(SANTE_METRIC_PERIODS, period) { p ->
            // Vers le jour : celui de la sélection s'il y en a une.
            val selectedDay = santeTokenDay(selected) ?: v?.let { santeFind(it, selected) }?.at?.atZone(env.zone)?.toLocalDate()
            env.swap(place.copy(period = p, through = if (p == HealthPeriod.DAY) (selectedDay ?: place.through) else place.through, inspectedId = null))
        }
        // Toujours atteignable, même pendant une lecture ou devant une période trop dense.
        env.history?.let { history ->
            TextButton({ history(key) }, Modifier.testTag("health-metric-history")) { Text("Tout l'historique, par années et mois") }
        }
        if (period != HealthPeriod.ALL) {
            val label = if (period == HealthPeriod.DAY) SANTE_DAY.format(through) else "${SANTE_DAY.format(period.from(through, first))} → ${SANTE_DAY.format(through)}"
            SanteMove(label, first == null || period.from(through, first) > first, through < env.today,
                { env.swap(place.copy(through = period.move(through, -1), inspectedId = null)) },
                { env.swap(place.copy(through = period.move(through, 1).takeIf { it < env.today }, inspectedId = null)) })
        }
        if (period == HealthPeriod.DAY && (dayLimited || v?.detail?.chart is MetricChart.Points)) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SANTE_ZOOMS.filter { !dayLimited || it.first > 0 }.forEach { (minutes, label) ->
                    FilterChip(zoomLength == minutes, {
                        if (minutes > 0) {
                            val center = v?.let { santeFind(it, selected) }?.at
                                ?: (if (through == env.today) env.now.toInstant() else dayStart.plusSeconds(12 * 3600L))
                            zoomStart = maxOf(dayStart.epochSecond, minOf(center.epochSecond - minutes * 30L, dayEnd.epochSecond - minutes * 60L))
                        }
                        zoomLength = minutes
                    }, label = { Text(label) }, modifier = Modifier.testTag("health-zoom-$minutes"))
                }
            }
            sliceWindow?.let { w ->
                SanteMove("${SANTE_TIME.format(w.from.atZone(env.zone))} → ${SANTE_TIME.format(w.until.atZone(env.zone))}",
                    w.from > dayStart, w.until < dayEnd,
                    { zoomStart = maxOf(dayStart.epochSecond, zoomStart - zoomLength * 60L) },
                    { zoomStart = minOf(dayEnd.epochSecond - zoomLength * 60L, zoomStart + zoomLength * 60L) })
            }
        }
        when {
            dayLimited && sliceWindow == null -> EmptyState(SportIcons.Progress, "Journée trop dense pour une lecture entière",
                "Choisis une période de 6 h, 1 h ou 15 min.")
            dayLimited && slice is SanteLoad.Pending -> SanteLoading("Ouverture des mesures…")
            dayLimited && slice is SanteLoad.TooDense -> EmptyState(SportIcons.Progress, "Encore trop de mesures", "Choisis 15 min pour voir les mesures.")
            dayLimited && slice is SanteLoad.Unavailable -> SanteFailure(env)
            !dayLimited && state is SanteLoad.Pending -> SanteLoading(state.progressFr ?: if (fine && period != HealthPeriod.DAY) "Calcul local des jours observés…" else "Lecture des mesures…")
            !dayLimited && state is SanteLoad.Unavailable -> SanteFailure(env)
            !dayLimited && state is SanteLoad.TooDense -> env.history?.let { history ->
                // Recette 0.46 : la longue période se lit à une échelle plus large plutôt que d'être refusée.
                EmptyState(SportIcons.Progress, "Cette période se lit par mois ou par années",
                    "Ouvre l’historique pour voir les mois et les années.",
                    "Voir l'historique") { history(key) }
            } ?: EmptyState(SportIcons.Progress, "Trop de mesures sur cette période",
                "Choisis une période plus courte.", "Voir un jour") {
                env.swap(place.copy(period = HealthPeriod.DAY, inspectedId = null))
            }
            view == null -> SanteLoading("Mise en forme…")
            v == null -> SanteFailure(env)
            else -> SanteMetricContent(env, place, v, hue, selected) { selected = it }
        }
    }
}

/** Retrouve l'observation sélectionnée parmi ce que la vue connaît (points, plages, extrêmes). */
private fun santeFind(v: SanteMetricView, id: String?): ObservationView? {
    if (id == null || id.startsWith("d:")) return null
    val scenes = listOfNotNull(v.window, v.heart?.series, (v.detail.chart as? MetricChart.Points)?.scene)
    scenes.forEach { s ->
        s.points.firstOrNull { it.obs.id == id }?.let { return it.obs }
        s.envelopes.firstOrNull { it.low.obs.id == id || it.high.obs.id == id }?.let { e -> return if (e.low.obs.id == id) e.low.obs else e.high.obs }
        s.stats?.let { st -> listOf(st.min, st.max, st.latest).firstOrNull { it.id == id }?.let { return it } }
    }
    return v.detail.inspected?.obs?.takeIf { it.id == id }
}

@Composable
private fun SanteMetricContent(env: SanteEnv, place: HealthNav.Place.Metric, v: SanteMetricView, hue: Color, selected: String?, select: (String) -> Unit) {
    val detail = v.detail
    val key = place.key
    val points = v.window ?: v.heart?.series ?: (detail.chart as? MetricChart.Points)?.scene
    val days = (detail.chart as? MetricChart.Days)?.scene?.takeIf { v.window == null }
    // Lot B : la valeur d'abord, puis le graphe. Sans sélection, la lecture montre la dernière mesure observée (ou, pour
    // des jours, la moyenne des jours avec valeur, dite calcul) ; un toucher sur le graphe la remplace par la mesure exacte.
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }.testTag("health-readout"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val obs = if (points != null) santeFind(v, selected) else null
        val slot = days?.slots?.firstOrNull { it is DaySlot.Present && it.day == santeTokenDay(selected) } as? DaySlot.Present
        when {
            obs != null -> {
                SanteNature(ValueNature.OBSERVED)
                SanteBigValue(obs.valueFr, null)
                Text("${obs.atFr} · ${obs.sourceFr}", style = MaterialTheme.typography.bodyMedium)
                if (obs.providerRevised == true) SanteNote("révisé par la source")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ env.go(HealthNav.Place.Source(obs.revision)) }, Modifier.testTag("health-point-evidence")) { Text("Mesure originale") }
                    if (place.period != HealthPeriod.DAY) TextButton({ env.go(HealthNav.Place.Metric(key, HealthPeriod.DAY, obs.at.atZone(env.zone).toLocalDate(), obs.id)) }) { Text("Voir cette journée") }
                }
            }
            slot != null -> {
                SanteNature(HealthMeasureNature.of(slot.kind, slot.partial))
                SanteBigValue(slot.valueFr, null)
                Text("${slot.dayFr} · ${slot.kind.captionFr}", style = MaterialTheme.typography.bodyMedium)
                SanteNote(if (slot.kind in setOf(DayValueKind.SUM_OF_INTERVALS,DayValueKind.RECEIVED_UNVERIFIED)) "${slot.count} intervalle${if (slot.count > 1) "s" else ""} enregistré${if (slot.count > 1) "s" else ""}"
                    else "${slot.count} mesure${if (slot.count > 1) "s" else ""} enregistrée${if (slot.count > 1) "s" else ""}")
                slot.quantityNoteFr?.let { SanteNote("Total à vérifier") }
                if (slot.partial) SanteNote("Journée partielle.")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ env.go(HealthNav.Place.Metric(key, HealthPeriod.DAY, slot.day)) }, Modifier.testTag("health-open-day")) { Text("Voir cette journée") }
                    TextButton({ env.go(HealthNav.Place.Source(slot.evidenceRevision)) }, Modifier.testTag("health-point-evidence")) { Text("Mesure originale") }
                }
            }
            points?.stats != null -> {
                val last = points.stats!!.latest
                SanteNature(ValueNature.OBSERVED)
                SanteBigValue(last.valueFr, null)
                Text("Dernière mesure de la période · ${last.atFr}", Modifier.testTag("health-readout-summary"), style = MaterialTheme.typography.bodyMedium)
                SanteNote("Touche ou glisse sur le graphe pour lire une autre mesure ; TalkBack : actions « suivante » et « précédente ».")
            }
            days?.stats != null -> {
                val st = days.stats!!
                SanteNature(ValueNature.CALCULATED)
                SanteBigValue(st.meanFr, null)
                Text("Moyenne des ${st.daysWithValue} jour${if (st.daysWithValue > 1) "s" else ""} avec valeur", Modifier.testTag("health-readout-summary"), style = MaterialTheme.typography.bodyMedium)
                SanteNote("Touche un jour pour lire sa valeur.")
            }
            // Des jours reçus sans moyenne possible (sommes non vérifiées, journée en cours) : le dernier jour reçu, tel quel.
            days?.slots?.lastOrNull { it is DaySlot.Present } != null -> {
                val last = days.slots.last { it is DaySlot.Present } as DaySlot.Present
                SanteNature(HealthMeasureNature.of(last.kind, last.partial))
                SanteBigValue(last.valueFr, null)
                Text("Dernier jour enregistré · ${last.dayFr} · ${last.kind.captionFr}", Modifier.testTag("health-readout-summary"), style = MaterialTheme.typography.bodyMedium)
                SanteNote("Touche un jour pour lire sa valeur.")
            }
            else -> {
                SanteNature(ValueNature.UNCOVERED)
                Text("Aucune mesure dans cette période", Modifier.testTag("health-readout-summary"), style = MaterialTheme.typography.titleMedium)
                SanteNote("Choisis une autre période.")
            }
        }
    }

    if (points != null) {
        if (points.points.isEmpty()) EmptyState(SportIcons.Progress, "Aucune mesure ici", points.emptyFr ?: "Aucune mesure sur cette période.")
        else HealthSeriesChart(points, hue, selected, { select(it.obs.id) }, height = 190.dp, tag = "health-metric-chart",
            context = v.heart?.context.orEmpty().takeIf { v.window == null }.orEmpty())
    }
    days?.let { d -> HealthDaysChart(d, hue, santeTokenDay(selected), { select(santeDayToken(it.day)) }, height = 180.dp, tag = "health-metric-chart") }
    days?.let { d ->
        val total = d.slots.count { it is DaySlot.Present || it is DaySlot.Absent }
        val present = d.slots.count { it is DaySlot.Present }
        if (total > 0) Text(HealthMeasureNature.coverageFr(present, total), Modifier.testTag("health-coverage-line"),
            style = MaterialTheme.typography.labelLarge, color = santeMuted())
    }

    // Repères : extrêmes et dernière mesure, chacun ouvrable ; calculs dits comme tels.
    points?.stats?.let { st ->
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AssistChip({ select(st.min.id) }, label = { Text("Plus basse ${st.min.valueFr}") }, modifier = Modifier.testTag("health-find-min"))
            AssistChip({ select(st.max.id) }, label = { Text("Plus haute ${st.max.valueFr}") }, modifier = Modifier.testTag("health-find-max"))
            AssistChip({ select(st.latest.id) }, label = { Text("Dernière ${st.latest.valueFr}") })
        }
        SanteNote("Moyenne ${st.meanFr} sur ${st.count} mesure${if (st.count > 1) "s" else ""}.")
        points.gapSummaryFr?.let { SanteNote(it) }
        points.usual?.let { SanteNote(it.textFr) }
        if (points.sampledOut > 0) SanteNote("${points.sampledOut} mesures regroupées sur la courbe.")
    }
    days?.let { d ->
        d.stats?.let { st ->
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip({ select(santeDayToken(st.lowest.day)) }, label = { Text("Plus bas ${st.lowest.valueFr}") }, modifier = Modifier.testTag("health-find-min"))
                AssistChip({ select(santeDayToken(st.highest.day)) }, label = { Text("Plus haut ${st.highest.valueFr}") }, modifier = Modifier.testTag("health-find-max"))
            }
            SanteNote("Moyenne des jours avec valeur : ${st.meanFr} · ${st.daysWithValue} jour${if (st.daysWithValue > 1) "s" else ""} avec valeur, ${st.daysAbsent} sans.")
        }
        d.usual?.let { SanteNote(it.textFr) }
        d.unusual?.let { FactLine(SportIcons.Info, it.textFr, tint = MaterialTheme.colorScheme.primary) }
    }

    v.heart?.let { h ->
        h.restingFr?.let { SanteNote(it) }
        if (h.context.isNotEmpty()) {
            SanteSectionTitle("Nuits et séances")
            Column(Modifier.fillMaxWidth()) { h.context.forEach { c ->
                SanteRow(c.labelFr, if (c.sleep) "Nuit enregistrée" else "Séance enregistrée", null, "health-context", "Ouvrir") {
                    if (c.sleep) env.go(HealthNav.Place.Night(c.id, c.end.atZone(env.zone).toLocalDate()))
                    else env.go(HealthNav.Place.Session(c.id, c.start.atZone(env.zone).toLocalDate()))
                }
            } }
        }
        h.distribution?.let { dist ->
            SanteSectionTitle("Répartition des mesures de la journée")
            HealthDistributionChart(dist, hue)
        }
    }

    detail.comparison?.let { c ->
        SanteSectionTitle("Par rapport à la période précédente")
        Text(c.deltaFr, style = santeNumber().copy(fontSize = 28.sp))
    }


    val pinned = HealthReading2027.keyText(key) in env.favorites
    val from = place.period.from(minOf(place.through ?: env.today, env.today), env.bounds?.first)
    val selection = remember(key, from, place.through) {
        val until = minOf(place.through ?: env.today, env.today).plusDays(1).atStartOfDay(env.zone).toInstant().toEpochMilli()
        runCatching { AssistantContextSelection("health_metric", healthMetric = AssistantHealthMetricContext(key.metric, key.sourceKey, key.unit,
            from.atStartOfDay(env.zone).toInstant().toEpochMilli(), until)) }.getOrNull()
    }
    SanteSectionTitle("Aller plus loin")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton({ env.pin(key) }, Modifier.testTag("health-pin")) { Text(if (pinned) "Retirer de l'accueil" else "Épingler à l'accueil") }
        if (selection != null) TextButton({ env.assistant("Explique ces données.", selection) }, Modifier.testTag("health-explain")) { Text("Comprendre avec l'Assistant") }
        TextButton(env.archive) { Text("Toutes mes données") }
        TextButton(env.coverage) { Text("Sources et couverture") }
    }
    Disclosure("Comment c’est calculé", "health-metric-calculation") {
        Text(detail.natureFr)
        Text("Les dates sont celles des mesures fournies par la source. Les originaux et leurs versions restent consultables. Les moyennes locales ne sont pas pondérées par le temps. Les sources restent séparées, sans addition entre sources.")
        Text("Une journée peut être partielle si elle est en cours ou si sa lecture est incomplète. Une absence ne devient pas une valeur nulle. À grande échelle, chaque groupe conserve sa plus basse et sa plus haute mesure réelles ; ouvre un jour pour les voir toutes.")
        Text("Le fond coloré situe les nuits et séances enregistrées, sans établir de cause.")
        days?.let { d -> Text(d.captionFr); d.slots.filterIsInstance<DaySlot.Present>().firstOrNull { it.day == santeTokenDay(selected) }?.quantityNoteFr?.let { Text(it) } }
        v.heart?.distribution?.let { Text(it.captionFr) }
        detail.comparison?.let { Text(it.textFr) }
    }
}

// ——— Nuit ———————————————————————————————————————————————————————————————————————

@Composable
private fun SanteNight(env: SanteEnv, place: HealthNav.Place.Night) {
    val readKey = "universe|${place.wakeDay.minusDays(1)}|${place.wakeDay}|${env.refresh}"
    fun target(nights: List<SleepNightInput>) = nights.firstOrNull { it.id == place.id }
        ?: nights.filter { place.id == HealthNav.ANY_NIGHT && it.end.atZone(env.zone).toLocalDate() == place.wakeDay }.maxByOrNull { it.end }
    val state = rememberSanteRead<HealthUniverseRead>(env.reads, readKey, { it.episodes }) {
        val u = HealthReading2027.night(env.data, place.wakeDay, env.zone).takeUnless { it.limited } ?: return@rememberSanteRead null
        val target = target(u.nights)
        val group = listOfNotNull(target)
        val detailed = group.takeIf { it.isNotEmpty() }?.let { g -> santeSoftly { HealthReading2027.withPhases(env.data, g, env.zone) } }.orEmpty().associateBy { it.id }
        u.copy(nights = u.nights.map { detailed[it.id] ?: it })
    }
    val ready = (state as? SanteLoad.Done)?.value
    val input = ready?.let { target(it.nights) }
    val scene = rememberSanteScene(ready?.let { "$readKey|${place.id}" },env.now,env.presentationEpoch) {
        SleepComposer(env.zone).compose(ready!!.nights, place.wakeDay.minusDays(1), place.wakeDay, env.now.toInstant(), input?.id)
    }
    val night = scene?.getOrNull()?.nights?.firstOrNull { it.id == input?.id }
    val heartKey = ready?.fine?.filter { it.key.metric == "heart_rate" }?.maxByOrNull { it.lastAt }?.key
    val hue = HealthHues.of(HealthFamily.SLEEP)
    var band by remember(place.id) { mutableStateOf<SleepStageBand?>(null) }
    Page("") {
        SanteTop(env)
        SanteOverline("Nuit", hue, icon = SportIcons.Moon)
        // Nuit par nuit, datées par leur réveil ; rien avant le début de l'archive, qui n'est pas une absence.
        SanteMove("Réveil le ${SANTE_DAY.format(place.wakeDay)}", env.bounds?.first?.let { place.wakeDay > it } ?: true, place.wakeDay < env.today,
            { env.swap(HealthNav.Place.Night(HealthNav.ANY_NIGHT, place.wakeDay.minusDays(1))) },
            { env.swap(HealthNav.Place.Night(HealthNav.ANY_NIGHT, place.wakeDay.plusDays(1))) })
        when {
            state is SanteLoad.Pending -> SanteLoading("Lecture de la nuit…")
            state is SanteLoad.Unavailable || state is SanteLoad.TooDense -> SanteFailure(env)
            ready != null && input == null && place.id == HealthNav.ANY_NIGHT -> EmptyState(SportIcons.Body, "Pas de nuit enregistrée",
                "Pas de nuit enregistrée le ${SANTE_DAY.format(place.wakeDay)}.")
            scene == null -> SanteLoading("Mise en forme…")
            night == null -> EmptyState(SportIcons.Body, "Nuit introuvable",
                "Elle n'apparaît plus dans les données lues : elle a pu être corrigée, rapprochée d'une autre ou retirée. Les originaux restent dans Toutes mes données.",
                "Toutes mes données", env.archive)
            else -> {
                Text(night.titleFr, Modifier.semantics { heading() }.testTag("health-night-title"), style = santeTitle())
                Text("${night.windowFr} · ${night.windowDurationFr} entre coucher et réveil", style = MaterialTheme.typography.bodyMedium)
                night.providedFr?.let {
                    SanteBigValue(it, "de sommeil")
                    SanteNote(input?.providedSourceFr ?: "Source non précisée")
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOfNotNull(night.asleepFr, night.awakeFr, night.awakeningsFr).forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                }
                if (night.hasPhases) {
                    HealthHypnogram(night, mini = false, onBand = { band = it })
                    Column(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
                        band?.let { b ->
                            Text(b.labelFr, style = MaterialTheme.typography.bodyMedium)
                            TextButton({ env.go(HealthNav.Place.Source(b.revision)) }, Modifier.testTag("health-point-evidence")) { Text("Mesure originale de cette phase") }
                        } ?: SanteNote("Touche une phase pour lire ses horaires exacts.")
                    }
                    if (night.partialPhases) SanteNote("Phases disponibles sur une partie de la nuit.")
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        night.stageTotalsFr.forEach { (stage, duration) ->
                            Row(Modifier.fillMaxWidth()) {
                                Text(stage, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                Text(duration, style = santeMono())
                            }
                        }
                    }
                } else if (night.phasesPending) SanteNote("Le détail des phases est indisponible pour l’instant.")
                else SanteNote("Phases indisponibles pour cette nuit.")
                night.scoreFr?.let { SanteNote(it) }
                night.warnings.forEach { SanteNote(it) }
                SanteNote(night.sourcesFr)
                night.mergedFr?.let { SanteNote(it) }
                night.alsoFr?.let { SanteNote(it) }
                if (input != null && heartKey != null) SanteEpisodeHeart(env, "night|${input.id}", input.start, input.end, heartKey,
                    "Cœur pendant la nuit", "aucune n'est attribuée à une phase de sommeil")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ env.episode(night.id) }, Modifier.testTag("health-night-episode")) { Text("Sources et corrections") }
                    night.evidenceRevision?.let { rev -> TextButton({ env.go(HealthNav.Place.Source(rev)) }) { Text("Enregistrement original") } }
                }
                Disclosure("Comment c’est calculé", "health-night-calculation") {
                    Text("La durée de sommeil vient de la source. Le temps entre coucher et réveil inclut les périodes d’éveil ; ces durées restent distinctes. Les phases manquantes ne sont pas reconstituées.")
                    Text("Les mesures cardiaques restent celles de leur source ; elles ne sont pas attribuées aux phases du sommeil.")
                }
            }
        }
    }
}

/** La fréquence cardiaque fine pendant un épisode (nuit, séance) : une fenêtre ≤ 25 h, lacunes coupées, jamais d'interprétation. */
@Composable
private fun SanteEpisodeHeart(env: SanteEnv, id: String, start: Instant, end: Instant, key: SeriesKey, titleFr: String, limitFr: String) {
    val readKey = "episodeheart|$id|${env.refresh}"
    val state = rememberSanteRead<HealthMetricRead>(env.reads, readKey) { HealthReading2027.episodeHeart(env.data, start, end, env.zone) }
    val ready = (state as? SanteLoad.Done)?.value
    val scene = rememberSanteScene(ready?.let { readKey },env.now,env.presentationEpoch) {
        SeriesComposer(env.zone).compose(key, ready!!.values, TimeWindow(start, end), env.now.toInstant(), titleFr = titleFr)
    }?.getOrNull()
    var selected by rememberSaveable(id) { mutableStateOf<String?>(null) }
    SanteSectionTitle(titleFr)
    when {
        state is SanteLoad.Pending -> SanteLoading("Lecture des mesures de l'épisode…")
        state is SanteLoad.TooDense -> SanteNote("Trop de mesures. Ouvre la fréquence cardiaque sur une période plus courte.")
        state is SanteLoad.Unavailable -> SanteNote("Mesures cardiaques indisponibles pour l’instant.")
        scene == null -> Unit
        scene.points.isEmpty() -> SanteNote(scene.emptyFr ?: "Aucune fréquence cardiaque enregistrée pendant cet épisode.")
        else -> {
            HealthSeriesChart(scene, HealthHues.of(HealthFamily.CARDIO), selected, { selected = it.obs.id }, height = 150.dp, tag = "health-episode-heart")
            scene.points.firstOrNull { it.obs.id == selected }?.obs?.let { o ->
                Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically) {
                    Text("${o.valueFr} · ${o.atFr}", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    TextButton({ env.go(HealthNav.Place.Source(o.revision)) }) { Text("Original") }
                }
            }
            scene.stats?.let { SanteNote("De ${it.min.valueFr} à ${it.max.valueFr} · ${it.count} mesure${if (it.count > 1) "s" else ""} · moyenne ${it.meanFr}") }
            scene.gapSummaryFr?.let { SanteNote(it) }
            SanteNote(scene.sourceFr)
        }
    }
}

// ——— Séance ———————————————————————————————————————————————————————————————————

@Composable
private fun SanteSession(env: SanteEnv, place: HealthNav.Place.Session) {
    val readKey = "universe|${place.day}|${place.day}|${env.refresh}"
    val state = rememberSanteRead<HealthUniverseRead>(env.reads, readKey, { it.episodes }) {
        HealthReading2027.universe(env.data, place.day, place.day, env.zone).takeUnless { it.limited }
    }
    val ready = (state as? SanteLoad.Done)?.value
    val input = ready?.activities?.firstOrNull { it.id == place.id }
    val view = rememberSanteScene(ready?.let { "$readKey|${place.id}" },null,env.presentationEpoch) {
        ActivityComposer(env.zone).compose(listOfNotNull(input), place.day, place.day).sessions.firstOrNull()
    }?.getOrNull()
    val heartKey = ready?.fine?.filter { it.key.metric == "heart_rate" }?.maxByOrNull { it.lastAt }?.key
    val hue = HealthHues.of(HealthFamily.ACTIVITY)
    Page("") {
        SanteTop(env)
        SanteOverline("Séance", hue, icon = SportIcons.Steps)
        when {
            state is SanteLoad.Pending -> SanteLoading("Lecture de la séance…")
            state is SanteLoad.Unavailable || state is SanteLoad.TooDense -> SanteFailure(env)
            ready != null && input == null -> EmptyState(SportIcons.Progress, "Séance introuvable",
                "Elle n'apparaît plus dans les données lues : elle a pu être corrigée, rapprochée d'une autre ou retirée. Les originaux restent dans Toutes mes données.",
                "Toutes mes données", env.archive)
            view == null -> SanteLoading("Mise en forme…")
            else -> {
                Text(view.titleFr, Modifier.semantics { heading() }.testTag("health-session-title"), style = santeTitle())
                SanteNote(view.whenFr)
                SanteBigValue(view.durationFr, null)
                SanteNote(view.durationCaptionFr)
                Column(Modifier.fillMaxWidth()) {
                    listOfNotNull(view.distanceFr?.let { "Distance" to it }, view.paceFr?.let { "Allure" to it }, view.caloriesFr?.let { "Énergie déclarée" to it })
                        .forEach { (label, value) ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                                Text(value, style = santeMono())
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f))
                        }
                }
                SanteNote(view.sourcesFr)
                view.mergedFr?.let { SanteNote(it) }
                view.conflictsFr?.let { SanteNote(it) }
                if (heartKey != null) SanteEpisodeHeart(env, "session|${view.id}", view.start, view.end, heartKey,
                    "Cœur pendant la séance", "aucune zone ni effort n'en est déduit")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ env.episode(view.id) }, Modifier.testTag("health-session-episode")) { Text("Sources et corrections") }
                    view.evidenceRevision?.let { rev -> TextButton({ env.go(HealthNav.Place.Source(rev)) }) { Text("Enregistrement original") } }
                }
                Disclosure("Comment c’est calculé", "health-session-calculation") {
                    Text("La durée peut inclure les pauses ; la durée d’activité et le temps écoulé restent distincts. Les mesures cardiaques restent celles de leur source ; elles ne déterminent ni une zone ni un effort.")
                }
            }
        }
    }
}

// ——— Enregistrement original ———————————————————————————————————————————————————

@Composable
private fun SanteSource(env: SanteEnv, revision: String) {
    var record by remember(env.data,env.presentationEpoch,revision) {mutableStateOf<RawHealthRecord?>(null)}
    var failed by remember(env.data,env.presentationEpoch,revision) {mutableStateOf(false)}
    LaunchedEffect(env.data,env.presentationEpoch,revision,env.refresh) {
        try {
            record = withContext(Dispatchers.IO) { env.data.source(revision)?.raw }
            failed = record == null
        } catch (c: CancellationException) { throw c }
        catch (t: Throwable) {if(ScreenFailures.fatal(t))throw t;record=null;failed=true}
    }
    val r = record
    if (r != null) SamsungRecordDetail(r, dismiss = env.back)
    else FormDialog("Mesure originale", env.back) {
        Text(if (failed) "Enregistrement introuvable ou illisible ; aucune donnée n'a été modifiée." else "Ouverture de l'enregistrement original…")
    }
}

/**
 * Accueil Santé branché sur l'état de synchronisation déjà tenu par l'hôte.
 * La relance est la même lecture d'état que le centre : elle ne confirme aucun import.
 */
@Composable
internal fun Health2027Connected(
    vm: AppModel,
    sources: () -> Unit,
    review: () -> Unit,
    archive: () -> Unit,
    assistant: (String, AssistantContextSelection?) -> Unit,
    initialMetricKey: String? = null,
    metricRequest: Long = 0,
    training: List<com.programmesport.experience.health.TrainingFact> = emptyList(),
    openMobility: (() -> Unit)? = null,
    openHistoryCatchUp: ((BackfillChannel) -> Unit)? = null,
    openProgress: (() -> Unit)? = null,
    /** N'est plus affiché (D-16 : la charge sportive vit dans Jour et Corps, Santé ne montre que des
     * mesures de santé). Le paramètre reste pour l'hôte qui le fournit encore ; l'accueil ne l'invoque plus. */
    top: (@Composable () -> Unit)? = null,
) {
    val importState by vm.health.state.collectAsState()
    val autoState by vm.healthAuto.preferences.state.collectAsState()
    val autoAccess by vm.healthAuto.access.collectAsState()
    val autoError by vm.healthAuto.error.collectAsState()
    val now = remember(importState, autoState, autoAccess, autoError) { System.currentTimeMillis() }
    LaunchedEffect(Unit) {
        runGuarded(vm, "l'état des lectures Santé") {
            vm.refreshHealthPreview()
            vm.healthAuto.refresh()
        }
    }
    val facts = remember(importState, autoState, autoAccess, autoError, now) {
        healthSyncFacts(autoAccess ?: importState.access, autoState, importState.review != null, importState.busy, autoError, now)
    }
    val snapshot by vm.state.collectAsState()
    val resultFacts = rememberHealthSyncResult(vm, snapshot, facts)
    Health2027(sources, archive, assistant, initialMetricKey = initialMetricKey, metricRequest = metricRequest,
        training = training, openMobility = openMobility, syncFacts = resultFacts, review = review, openHistoryCatchUp = openHistoryCatchUp, openProgress = openProgress, top = top)
}

@Composable private fun ProgressEntry(open: () -> Unit) {
    SignatureSurface(SignatureTone.CALM, modifier = Modifier.testTag("health-progress-entry")) {
        Text("Progrès", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        Text("Ton évolution dans Santé & Progrès", style = MaterialTheme.typography.titleMedium)
        Text("Mesures, objectifs, comparaisons et journal d’entraînement.")
        OutlinedButton(open, Modifier.fillMaxWidth()) { Text("Ouvrir Progrès") }
    }
}
