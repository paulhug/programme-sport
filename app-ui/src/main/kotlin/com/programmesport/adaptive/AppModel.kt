package com.programmesport.adaptive

import com.programmesport.experience.actions.*

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings as AndroidSettings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.programmesport.*
import com.programmesport.chemin.c5.D37PracticeRuntime
import java.time.Clock
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.withLock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

open class SportApplication : Application() {
    protected open fun createDatabase(): LocalDatabase = LocalDatabase.open(this)

    private val applicationDatabase by lazy { createDatabase() }
    val repo by lazy { Repository(applicationDatabase, readPracticeProtection = {
        // No sleep source/classifier is connected here. This explicit mode carries no grant
        // and never calls a Health reader; sleep remains unknown on every fresh replay.
        D37PracticeRuntime("sleep:not-read", System.currentTimeMillis(), D37PracticeRuntime.Mode.NOT_READ)
    }) }
    internal val proofSourceReader by lazy { ProofSourceReader(applicationDatabase) }
    val activeSession by lazy { AndroidSessionRuntime(this) }
    val outdoorRecordingScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob()+kotlinx.coroutines.Dispatchers.IO)
    protected open fun createOutingStore() = com.programmesport.outing.OutingStore(
        EncryptedOutingPersistence(java.io.File(noBackupFilesDir,"outdoor-recordings")))
    protected open fun createOutdoorRecordingRuntime() = OutdoorRecordingRuntime(createOutingStore())
    /** Guidage G52–G55 : instantanés de reprise sans coordonnées, purgés après 7 jours ; aucune activité n'y est rangée. */
    protected open fun createOutdoorGuidanceRuntime() = OutdoorGuidanceRuntime(java.io.File(noBackupFilesDir,"outdoor-guidance"),
        roadbooks=OutdoorRoadbookStore(EncryptedOutingPersistence(java.io.File(noBackupFilesDir,"outdoor-roadbooks"))))
    val outdoorGuidance by lazy { createOutdoorGuidanceRuntime().also { it.purgeExpired(); it.output=AndroidGuidanceOutput(this).also {output->output.voicePreference(false);output.hapticsAllowed=false;output.vibrationAllowed=false} } }
    private val outdoorRecordingPresent=MutableStateFlow<OutdoorRecordingRuntime?>(null)
    internal val outdoorRecordingPresence=outdoorRecordingPresent.asStateFlow()
    private val outdoorRecordingOwner = lazy {createOutdoorRecordingRuntime().also {outdoorRecordingPresent.value=it}}
    internal val outdoorRecordingForReset: OutdoorRecordingRuntime get() = outdoorRecordingOwner.value
    val outdoorRecording by lazy { outdoorRecordingOwner.value.also { it.guidance=outdoorGuidance } }
    /** Expéditions, relief et carnet. Même clé de journal Outdoor, dossier distinct des traces GPS. */
    val outdoorUniverse by lazy {
        com.programmesport.experience.outdoor.OutdoorUniverseStore(
            EncryptedOutingPersistence(java.io.File(noBackupFilesDir, "outdoor-universe")),
            cameraReader=EncryptedOutingPersistence.existingOnly(java.io.File(noBackupFilesDir, "outdoor-universe")))
    }
    /** Grille d'altitude du corridor. Même clé, dossier distinct du paquet de carte et du carnet. */
    val offlineAltitude by lazy {
        com.programmesport.experience.outdoor.OfflineAltitudeStore(
            EncryptedOutingPersistence(java.io.File(noBackupFilesDir, "offline-altitude")))
    }
    val sessionPack by lazy { ContentPack.load() }
    private val healthGate = kotlinx.coroutines.sync.Mutex()

    /**
     * La source Health Connect réelle. Remplaçable par une sous-classe pour la même raison que
     * [createDatabase] : sans point d'entrée, les états d'une source de santé — absente,
     * refusée, en panne — ne sont atteignables que sur un appareil physique.
     *
     * C'est ce qui manquait pour voir le crash de « Vérifier maintenant » en JVM : toute la
     * suite tournait sur un fournisseur absent, donc sur un seul des six chemins possibles.
     */
    internal open fun createAmbitionDraftPersistence(): AmbitionDraftPersistence = EncryptedAmbitionDraftStore(this)

    protected open fun createHealthGateway(): HealthGateway = AndroidHealthGateway(this)

    private val healthGateway by lazy { createHealthGateway() }
    protected open fun createBenchmarkHealthGateway(): BenchmarkHealthGateway = AndroidBenchmarkHealthGateway(this)
    internal val benchmarkHealthGateway by lazy { createBenchmarkHealthGateway() }
    private val healthStore by lazy { EncryptedHealthSyncStore(repo) }

    private val assistantHolder=lazy { LocalAssistantRuntime(this) }
    internal val assistantRuntime: LocalAssistantRuntime get()=assistantHolder.value

    /** V1.1 : une sortie GPS démarre ; le modèle local rend sa mémoire (il se recharge à la prochaine demande). */
    internal fun releaseLocalModel() { if (assistantHolder.isInitialized()) runCatching { assistantHolder.value.releaseEngine() } }

    override fun onCreate() {
        super.onCreate()
        // C-15/C-17 : rien n'est lu sans widget posé ; les images de chapitre expirées sont effacées hors du fil principal.
        HomeWidgets.onProcessStart(this)
        outdoorRecordingScope.launch { ChapterShareImage.purge(this@SportApplication) }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW && assistantHolder.isInitialized())
            assistantHolder.value.onTrimMemory(level)
    }

    fun healthImporter(): HealthImporter {
        lateinit var importer: HealthImporter
        importer = HealthImporter(
            healthGateway,
            repo::healthSnapshot,
            { review, choices ->
                val categories = importer.state.value.categories
                repo.importHealth(review, choices, beforeMutation = {
                    val access = withTimeout(30_000) { healthGateway.access() }
                    if (access.availability != HealthAvailability.AVAILABLE ||
                        !access.granted.containsAll(categories)) throw SecurityException()
                })
            },
            HealthSynchronizer(healthGateway, healthStore),
            healthGate,
        )
        return importer
    }

    val healthAuto by lazy {
        HealthAutoController(this, healthGateway, repo, healthStore, healthGate)
    }

    /** Pont archive Santé → aperçu du journal (accord du propriétaire du 21/11/2026) : voir HealthArchiveExerciseBridge. */
    internal val archiveExerciseBridge by lazy {
        val prefs = getSharedPreferences("health-archive-bridge", MODE_PRIVATE)
        HealthArchiveExerciseBridge(healthStore, repo::healthSnapshot,
            sessions = { from, until -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.programmesport.healtharchive.HealthDataFiles.open(this@SportApplication)
                    .current(from, until, limit = 2000, types = setOf("ExerciseSessionRecord")).records.map { it.raw } } },
            distances = { from, until -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.programmesport.healtharchive.HealthDataFiles.open(this@SportApplication)
                    .current(from, until, limit = 5000, types = setOf("DistanceRecord")).records.map { it.raw } } },
            offered = { prefs.getStringSet("offered", emptySet()).orEmpty().toSet() },
            remember = { keys -> prefs.edit().putStringSet("offered", keys.toList().takeLast(20_000).toSet()).remove("through").apply() },
            trace = if (BuildConfig.DEBUG) { m -> android.util.Log.i("HealthBridge", m) } else null)
    }
    /** Sous le même verrou que les lectures Health Connect : l'aperçu n'est jamais écrit par deux chemins à la fois. */
    internal suspend fun offerArchiveExercises(now: Long, zone: String): Int =
        healthGate.withLock { archiveExerciseBridge.offer(now, zone) }
}

/**
 * [entries] sont les têtes lues (tableau de bord ou journal complet). Le tableau de bord exclut les
 * itinéraires : l'état de l'écran les reçoit à part dans [routeHeads], sans changer [entries] ni les
 * révisions qui en dérivent. Aucune tête raw_activity n'est exposée ici : qui en a besoin relit le dépôt.
 */
data class Snapshot(val entries: List<Entry> = emptyList(), val loaded: Boolean = false,
    val routeHeads: List<Entry> = entries.filter { it.kind == "route" }) {
    inline fun <reified T> values(kind: String) =
        entries.filter { it.kind == kind }.map { Codec.json.decodeFromString<T>(it.payload) }

    val routes = routeHeads.filter { it.kind == "route" && !it.deleted }.map { Codec.json.decodeFromString<RunningRoute>(it.payload) }

    val activities = values<Activity>("activity")

    val observations = values<Observation>("observation")

    val goals = values<Goal>("goal")

    val goalPrograms = values<GoalProgram>("goal_program")

    val pain = values<Pain>("pain")

    val equipment = values<Equipment>("equipment")

    val decisions = values<Decision>("decision")

    val sessions = values<Session>("session")

    val tests = values<TestResult>("test")

    val benchmarks = values<BenchmarkRun>("benchmark")

    /**
     * Ce que chaque source a réellement produit la dernière fois. Un compte rendu par source :
     * l'identifiant du connecteur sert de clé, donc le journal ne grossit pas d'une entrée par
     * appui sur « Synchroniser maintenant ».
     */
    val syncRuns = values<SyncRun>("sync_run")

    val liveBenchmark
        get() = benchmarks.firstOrNull { it.finished == null }

    val settings = values<Settings>("settings").firstOrNull() ?: Settings()

    val live
        get() = sessions.firstOrNull { it.finished == null }

    fun input(pack: Pack) =
        Input(
            activities.filter { ActivityFacts.isTrainingInput(it) },
            GoalPrograms.trainingGoals(goalPrograms,goals),
            pain,
            pack.equipment.map { e -> equipment.find { it.id == e.id } ?: e },
            settings,
            decisions,
            live = live != null || liveBenchmark != null,
            sessions = sessions,
        )
}

/** L'état que l'écran lit : têtes du tableau de bord, plus les itinéraires courants qu'il exclut. */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
internal fun screenSnapshots(repo: Repository): kotlinx.coroutines.flow.Flow<Snapshot> =
    kotlinx.coroutines.flow.combine(repo.dashboard, repo.routeHeads) { entries, routes -> entries to routes }
        .mapLatest { (entries, routes) -> withContext(Dispatchers.Default) { Snapshot(entries, true, routes) } }

internal data class AmbitionPathFeedReadState(val headIds: List<String> = emptyList(),
    val scene: com.programmesport.experience.ambition.AmbitionPathFeedScene = com.programmesport.experience.ambition.AmbitionPathFeedScene(),
    val loading: Boolean = false)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AppModel(app: Application) : AndroidViewModel(app) {
    internal val unifiedBackupHandoff = UnifiedBackupHandoff()
    internal val assistantViewports = AssistantViewportStore(app.applicationContext)
    // One installation mutex/native connection per application, including when Android replaces
    // the Activity's ViewModel. A retired ViewModel must not race another writer on install.tmp.
    internal val nanoAssistant = NanoAssistant()
    internal val localAssistant = (app as SportApplication).assistantRuntime


    // Document picker payloads/passwords remain private process memory across Activity recreation.
    internal val outdoorBackupBytes = androidx.compose.runtime.mutableStateOf<ByteArray?>(null)
    internal val outdoorBackupPassword = androidx.compose.runtime.mutableStateOf(CharArray(0))
    internal val outdoorBackupMessage = androidx.compose.runtime.mutableStateOf<String?>(null)
    internal val outdoorDocumentError = androidx.compose.runtime.mutableStateOf<String?>(null)
    internal val outdoorDocumentRevision = androidx.compose.runtime.mutableIntStateOf(0)

    // Trace document requests survive Activity recreation in private memory, never a Bundle.
    internal val outdoorTraceExportId = androidx.compose.runtime.mutableStateOf<String?>(null)
    internal val outdoorTraceBackupId = androidx.compose.runtime.mutableStateOf<String?>(null)
    internal val outdoorTraceBackupMode = androidx.compose.runtime.mutableStateOf<String?>(null)
    internal val outdoorTraceBackupBytes = androidx.compose.runtime.mutableStateOf<ByteArray?>(null)
    internal val outdoorTraceBackupBusy = androidx.compose.runtime.mutableStateOf(false)
    internal val outdoorTraceBackupPicker = androidx.compose.runtime.mutableStateOf(false)
    internal val outdoorTraceReturnToOuting = androidx.compose.runtime.mutableStateOf<String?>(null)
    internal val outdoorTraceMessage = androidx.compose.runtime.mutableStateOf<String?>(null)

    /** « Changer ma séance » : choix et proposition revue, au-delà d'une recréation d'Activity. */
    internal val sessionSwitchRetention = SessionSwitchRetention()

    /**
     * La même feuille ouverte depuis l'Assistant. Instance séparée : fermer l'une
     * ne jette pas la proposition déjà revue sur Aujourd'hui ou Entraînement.
     * Le fil propriétaire est en mémoire de processus, jamais dans un Bundle.
     */
    internal val assistantSessionSwitchRetention = SessionSwitchRetention()
    internal val assistantOnDemandOwner = androidx.compose.runtime.mutableStateOf<String?>(null)
    internal val assistantOnDemand = androidx.compose.runtime.mutableStateOf<OnDemandConversationState?>(null)

    internal fun openAssistantOnDemand(conversation: String, demand: OnDemandConversationState) {
        if (conversation != assistantConversation.value) return
        if (assistantOnDemandOwner.value != conversation || assistantOnDemand.value != demand)
            assistantSessionSwitchRetention.clear()
        assistantOnDemandOwner.value = conversation
        assistantOnDemand.value = demand
    }

    internal fun closeAssistantOnDemand() {
        assistantOnDemandOwner.value = null
        assistantOnDemand.value = null
        assistantSessionSwitchRetention.clear()
    }

    // Private import preview stays in memory across Activity recreation, never in Bundle/backup.
    internal val activityImportPreview = androidx.compose.runtime.mutableStateOf<List<RawActivityObservation>>(emptyList())
    internal val activityImportSelected = androidx.compose.runtime.mutableStateOf<Set<String>>(emptySet())
    internal val activityImportReading = androidx.compose.runtime.mutableStateOf(false)
    internal val activityImportError = androidx.compose.runtime.mutableStateOf<String?>(null)
    internal val activityImportFailure = androidx.compose.runtime.mutableStateOf<String?>(null)
    private var activityImportJob: Job? = null
    private var activityImportGeneration = 0L

    internal fun cancelActivityFileRead() {
        activityImportGeneration++
        activityImportJob?.cancel()
        activityImportJob = null
        activityImportReading.value = false
    }

    internal fun readActivityFile(uri: Uri) {
        cancelActivityFileRead()
        val generation = activityImportGeneration
        activityImportReading.value = true
        activityImportError.value = null
        activityImportFailure.value = null
        activityImportJob = viewModelScope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) {
                    val owner = currentCoroutineContext()
                    requireNotNull(getApplication<Application>().contentResolver.openInputStream(uri)).use {
                        InputLimits.read(it, TcxActivityImport.MAX_BYTES) { owner.ensureActive() }
                    }
                }
                val parsed = try {
                    withContext(Dispatchers.Default) {
                        val owner=currentCoroutineContext()
                        TcxActivityImport.parse(bytes,System.currentTimeMillis()) {owner.ensureActive()}
                    }
                } finally { bytes.fill(0) }
                if (generation == activityImportGeneration) {
                    activityImportPreview.value = parsed
                    activityImportSelected.value = parsed.map { it.id }.toSet()
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                if (generation == activityImportGeneration) activityImportError.value = when (e) {
                    is SecurityException -> "Accès au fichier refusé. Choisis-le à nouveau depuis son fournisseur."
                    is java.io.IOException -> "Lecture interrompue. Vérifie que le fichier est disponible, puis réessaye."
                    else -> "Fichier non importé : vérifie le format TCX, ses dates et sa taille (16 Mo maximum)."
                }
            } finally {
                if (generation == activityImportGeneration) {
                    activityImportReading.value = false
                    activityImportJob = null
                }
            }
        }
    }

    internal val cloudBudget = CloudBudgetLedger(EncryptedCloudBudgetStore(app))
    /** D-25 / D-26 : l'Assistant en ligne (Mistral Large 4), clé personnelle chiffrée, plafond mensuel. */
    internal val cloudKeys = EncryptedCloudKeyStore(app)
    internal val cloudPreferences = CloudAssistantPreferences(app, onAccessRevoked = ::invalidateAssistantPresentation)
    internal val assistantRoutingNote = MutableStateFlow<String?>(null)
    internal val assistantForced = MutableStateFlow(cloudPreferences.forced)
    internal fun forceResponder(choice: String) {
        if (AssistantResponderChoice.options.none { it.id == choice }) return
        cloudPreferences.forced = choice; assistantForced.value = choice
        assistantRoutingNote.value = null
    }
    internal val cloudAssistant = MistralChatBackend({ if (cloudPreferences.enabled && mistralOn()) cloudKeys.read() else null }, cloudBudget, accessRevision = cloudKeys::accessRevision, policyRevision = cloudPreferences::accessRevision,
        webSearchAllowed = { cloudPreferences.webSearchAllowed(cloudBudget.snapshot().period, cloudBudget.remainingMicros()) })
    /** D-27 : Claude (Sonnet pour les tours exigeants, Haiku au-delà de 80 % du plafond), avec son propre registre. */
    internal val claudeKeys = EncryptedCloudKeyStore(app, "anthropic")
    internal val claudeBudget = CloudBudgetLedger(EncryptedCloudBudgetStore(app, name = "assistant-cloud-budget-anthropic-v1"))
    private val claudeBackends = mutableMapOf<String, AnthropicChatBackend>()
    private fun claudeBackend(model: String) = synchronized(claudeBackends) { claudeBackends.getOrPut(model) { AnthropicChatBackend({ if (cloudPreferences.enabled && claudeOn()) claudeKeys.read() else null }, claudeBudget, model, accessRevision = claudeKeys::accessRevision, policyRevision = cloudPreferences::accessRevision,
        webSearchAllowed = { cloudPreferences.webSearchAllowed(claudeBudget.snapshot().period, claudeBudget.remainingMicros()) },
        beginWebSearch = { reserve -> cloudPreferences.beginWebAttempt(claudeBudget.snapshot().period, reserve) {
            Math.addExact(claudeBudget.remainingMicros(), reserve)
        } },
        finishWebSearch = { token, exceeded -> cloudPreferences.finishWebAttempt(token, claudeBudget.snapshot().period, exceeded) }) } }
    internal val cloudArbiter = CloudArbiter({ if (cloudPreferences.enabled && mistralOn()) cloudKeys.read() else null }, cloudBudget, { if (cloudPreferences.enabled && claudeOn()) claudeKeys.read() else null }, claudeBudget)
    /** Une clé présente ET le fournisseur non mis en pause par la personne (Paramètres → Assistant). */
    internal fun mistralOn(): Boolean = cloudKeys.present() && !cloudPreferences.paused("mistral")
    internal fun claudeOn(): Boolean = claudeKeys.present() && !cloudPreferences.paused("anthropic")
    internal fun cloudActive(): Boolean = cloudPreferences.enabled && (mistralOn() || claudeOn())
    /**
     * « Qui répond » se décide UNE fois, au début du message (DIRECTION-IA §10) : l'IA en ligne seulement si elle est
     * activée, qu'une clé existe, que le réseau répond et qu'un plafond laisse de la marge. Sinon, le modèle du téléphone
     * répond d'emblée, avec ses propres consignes, sans attendre un délai réseau ni recevoir des consignes d'outils.
     */
    internal fun assistantRouting(phoneModelInstalled: Boolean, text: String = ""): AssistantRouting.Decision = AssistantRouting.decide(AssistantRouting.Facts(
        needsTools = AssistantRouting.needsTools(text),
        onlineEnabled = cloudPreferences.enabled, mistralKey = mistralOn(), claudeKey = claudeOn(),
        network = cloudPreferences.enabled && networkAvailable(),
        mistralBudget = budgetOf(cloudBudget, mistralOn()), claudeBudget = budgetOf(claudeBudget, claudeOn()),
        phoneModelInstalled = phoneModelInstalled,
        choice = runCatching { AssistantRouting.Choice.valueOf(cloudPreferences.forced) }.getOrDefault(AssistantRouting.Choice.AUTO),
    ))
    internal fun cloudUsable(): Boolean = assistantRouting(false).responder == AssistantRouting.Responder.ONLINE
    /** A context read started before Send cannot later warm a second responder. */
    internal fun shouldPrewarmAssistant(phoneModelInstalled: Boolean): Boolean =
        assistantPending.value == null && assistantRouting(phoneModelInstalled).prewarmPhone
    internal fun networkAvailable(): Boolean = runCatching {
        val cm = getApplication<android.app.Application>().getSystemService(android.net.ConnectivityManager::class.java)
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return@runCatching false
        caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) && caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }.getOrDefault(false)
    internal fun pauseCloudProvider(provider: String, paused: Boolean) {
        require(provider in setOf("mistral", "anthropic"))
        cloudPreferences.setPaused(provider, paused)
        if (paused) {
            if (provider == "mistral") cloudAssistant.cancel()
            else synchronized(claudeBackends) { claudeBackends.values.forEach { it.cancel() } }
        }
    }
    private fun budgetOf(ledger: CloudBudgetLedger, keyPresent: Boolean): CloudRouting.Budget = runCatching {
        val s = ledger.snapshot()
        val committed = s.spentMicros + s.reservations.values.sumOf { it.maximumMicros }
        val used = if (s.ceilingMicros <= 0) 1.0 else committed.toDouble() / s.ceilingMicros
        CloudRouting.Budget(keyPresent && s.ceilingMicros > committed, used)
    }.getOrDefault(CloudRouting.Budget(false, 1.0))
    private val weatherPrefs = app.getSharedPreferences("day-weather", 0)
    private val dayWeatherState = MutableStateFlow(readDayWeather())
    private fun readDayWeather() = DayWeatherUi(consent = weatherPrefs.getBoolean("consent", false),
        lineFr = weatherPrefs.getString("line", null)?.takeIf { weatherPrefs.getString("day", null) == java.time.LocalDate.now().toString() },
        cautionFr = weatherPrefs.getString("caution", null)?.takeIf { weatherPrefs.getString("day", null) == java.time.LocalDate.now().toString() })
    /**
     * IA-5 — la météo du jour dans le brief : seulement après l'accord de la personne (« Afficher la météo d'ici »),
     * position arrondie à 10 km, rafraîchie au plus toutes les 3 h. Un échec laisse le brief tel quel.
     */
    internal val dayWeatherHost = DayWeatherHost(dayWeatherState.asStateFlow(),
        enable = { weatherPrefs.edit().putBoolean("consent", true).apply(); dayWeatherState.value = readDayWeather(); refreshDayWeather(force = true) },
        disable = { weatherPrefs.edit().clear().apply(); dayWeatherState.value = readDayWeather() },
        refresh = { refreshDayWeather(force = false) })
    private fun refreshDayWeather(force: Boolean) {
        if (!weatherPrefs.getBoolean("consent", false)) return
        val today = java.time.LocalDate.now()
        val fresh = weatherPrefs.getString("day", null) == today.toString() && System.currentTimeMillis() - weatherPrefs.getLong("at", 0) < 3 * 3_600_000L
        if (fresh && !force) return
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val at = runCatching { currentPosition(getApplication()) }.getOrNull()
            if (at == null) { dayWeatherState.value = readDayWeather().copy(noteFr = "Position indisponible : météo non affichée."); return@launch }
            val weather = runCatching {
                (java.net.URL(DayWeather.url(at)).openConnection() as java.net.HttpURLConnection).run {
                    connectTimeout = 5_000; readTimeout = 8_000
                    try { inputStream.bufferedReader().readText() } finally { disconnect() }
                }
            }.getOrNull()?.let { DayWeather.parse(it, today) }
            if (weather == null) { dayWeatherState.value = readDayWeather().copy(noteFr = "Météo indisponible pour le moment."); return@launch }
            weatherPrefs.edit().putString("day", today.toString()).putLong("at", System.currentTimeMillis())
                .putString("line", weather.lineFr()).putString("caution", weather.cautionFr()).apply()
            dayWeatherState.value = readDayWeather()
        }
    }
    private val fieldGuidePrefs = app.getSharedPreferences("field-guides", 0)
    /** D-30 : les fiches terrain mises en favori, sur l'appareil seulement. */
    /** Politique de narration observable : les écrans retirent un récit dès qu'un accord tombe (Paramètres). */
    internal val narrationPolicy: StateFlow<NarrationPolicy> by lazy {
        combine(cloudPreferences.changes, state,
            androidx.compose.runtime.snapshotFlow {narrationPrivateScenes.value},
            narrationPresentationRevision) { _, _, _, _ -> currentNarrationPolicy() }
            .onEach { narrationMemory.forgetDisallowed(it) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, currentNarrationPolicy())
    }
    internal val fieldGuideFavorites = MutableStateFlow(fieldGuidePrefs.getStringSet("favorites", emptySet())!!.toSet())
    internal fun toggleFieldGuideFavorite(id: String) {
        val next = fieldGuideFavorites.value.let { if (id in it) it - id else it + id }
        fieldGuidePrefs.edit().putStringSet("favorites", next).apply()
        fieldGuideFavorites.value = next
    }
    /** Compteurs quotidiens seulement (aucun texte) ; les récits des versions précédentes y sont effacés au démarrage. */
    private val narrationPrefs = app.getSharedPreferences("assistant-narration", 0).also { NarrationLegacy.purge(it) }
    private val narrationLock = kotlinx.coroutines.sync.Mutex()
    internal companion object { const val ONLINE_NARRATION_KEY = "online-enabled" }
    /** Les récits : en mémoire vive seulement, jamais écrits sur le disque. */
    private val narrationMemory = NarrationMemory()
    private val narrationPresentationRevision=MutableStateFlow(0L)
    internal fun refreshNarrationPresentation() {narrationPresentationRevision.update {it+1}}
    // Only scene flags, no health values or text. Sticky for pinned legacy hosts.
    private val narrationPrivateScenes=androidx.compose.runtime.mutableStateOf<Set<FactNarrator.Scene>>(emptySet())
    /** La politique de narration du moment, lue directement (les accords comme ils sont, pas comme ils étaient). */
    internal fun currentNarrationPolicy(): NarrationPolicy {
        // V1.1 : l'IA rédige partout, d'abord sur le téléphone (rien ne sort, rien n'est facturé).
        val local = state.value.settings.localAssistantEnabled
        val gestures=journalGestureAuthority
        val presentation=gestures?.capture()
        val settingsRevision=state.value.entries.firstOrNull {it.kind=="settings" && it.entity=="preferences"}?.id
        return NarrationPolicy(
            online = local || cloudPreferences.enabled,
            health = state.value.settings.assistantHealthAccess && (local || cloudPreferences.enabled && cloudPreferences.healthConsent),
            local=local,active=gestures==null || presentation!=null,
            revision=Triple(assistantGeneration,settingsRevision,presentation),privateScenesSeen=narrationPrivateScenes.value)
    }
    /** Gemma s'il est installé, sinon Gemini Nano ; null sans modèle du téléphone. */
    private fun phoneBackend(expectedGeneration:Long): LocalChatBackend? {
        if (!state.value.settings.localAssistantEnabled) return null
        val gemma = if (runCatching { localAssistant.installed() }.getOrDefault(false)) localAssistant.backendForGeneration(expectedGeneration) else null
        val nano = if (nanoAssistant.availability.value == NanoAssistant.Availability.AVAILABLE) nanoAssistant else null
        return gemma?.let { LocalChain(it, nano) } ?: nano
    }
    /**
     * IA-5 — une phrase d'ouverture rédigée par l'IA à partir des faits du moteur (brief, bilan, Santé, récits).
     * Même faits = aucun nouvel appel (mémoire vive, 40 phrases) ; plafond par scène et 30 appels par jour au plus ;
     * V1.1 : le modèle du téléphone d'abord. Rien ne part, et rien n'est rendu, si la politique ne le permet pas au moment de
     * l'appel ET au retour de la réponse. null = le texte du moteur reste.
     */
    internal suspend fun narrate(scene: FactNarrator.Scene, facts: List<String>, lead: String): String? {
        if(facts.isEmpty())return null
        val request=FactNarrator.request(scene,facts,lead,state.value.goals)
        // Register before cache/model admission, including a currently refused request.
        if(request.health && scene !in narrationPrivateScenes.value)
            narrationPrivateScenes.value=narrationPrivateScenes.value+scene
        val initial=currentNarrationPolicy().authorization()
        val lease=NarrationRequestPrivacy.Lease.capture(request,initial) ?: return null
        val settingsRevision=state.value.entries.firstOrNull {it.kind=="settings" && it.entity=="preferences"}?.id
        val modelGeneration=localAssistant.requestGeneration()
        suspend fun authorization():NarrationRequestPrivacy.Authorization {
            val current=currentNarrationPolicy().authorization()
            if(!lease.current(current) || localAssistant.requestGeneration()!=modelGeneration)return current.copy(active=false)
            // Canonical immutable head also retires a withdrawn/reopened consent that a
            // conflated StateFlow did not observe. These reads never call a health SDK.
            val canonical=repo.currentKinds(setOf("settings")).singleOrNull {
                it.kind=="settings" && it.entity=="preferences" && !it.deleted
            }
            val allowed=canonical?.takeIf {it.id==settingsRevision}?.let {
                val settings=Codec.json.decodeFromString<Settings>(it.payload)
                settings.localAssistantEnabled && (!request.health || settings.assistantHealthAccess)
            }==true
            return currentNarrationPolicy().authorization().let {
                if(allowed && localAssistant.requestGeneration()==modelGeneration)it else it.copy(active=false)
            }
        }
        return narrationLock.withLock {
            try {
                kotlinx.coroutines.withTimeout(45_000) {
                    NarrationRequestPrivacy.generate(request,lease,::authorization,
                        backend={phoneBackend(modelGeneration)},
                        cached={r,p->narrationMemory.get(r,p)},
                        publish={r,text,p->narrationMemory.put(r,text,p)})
                }
            } catch(e:kotlinx.coroutines.TimeoutCancellationException) {null}
              catch(e:CancellationException) {throw e}
              catch(e:Exception) {null}
        }
        // Automatic screen narration never selects an online fallback.
    }

    internal fun onlineBackend(local: LocalChatBackend?): LocalChatBackend = DualCloudBackend(
        mistral = if (mistralOn()) cloudAssistant else null, mistralBudget = { budgetOf(cloudBudget, mistralOn()) },
        claude = { model -> if (claudeOn()) claudeBackend(model) else null }, claudeBudget = { budgetOf(claudeBudget, claudeOn()) },
        local = local)
    private val conversationPreferences=app.getSharedPreferences("assistant-conversation",0)
    internal val assistantConversation=MutableStateFlow(conversationPreferences.getString("current",null) ?: java.util.UUID.randomUUID().toString().also {
        conversationPreferences.edit().putString("current",it).apply()
    })
    internal fun newAssistantConversation() {
        openAssistantConversation(java.util.UUID.randomUUID().toString())
    }
    internal fun openAssistantConversation(id:String) {
        require(id.length in 1..200)
        conversationPreferences.edit().putString("current",id).apply()
        if (assistantConversation.value != id) {
            invalidateAssistantPresentation()
            assistantDraft = ""
            assistantResumeNote = null
            closeAssistantOnDemand()
        }
        assistantConversation.value=id
    }
    /**
     * Le brouillon de l'Assistant (politique Claude SEC-O1, `AssistantDraftPolicy`) : tenu ici, il survit
     * à la rotation et à la sortie de l'écran sans jamais entrer dans l'état sauvegardé (Bundle) ; effacé
     * à l'envoi, au changement de fil et à l'effacement de son fil. État Compose : saisie synchrone.
     */
    internal var assistantDraft by androidx.compose.runtime.mutableStateOf("")
    /** Derived temporal context, held outside Bundle until the first send after resume. */
    internal var assistantResumeNote: String? = null
    /**
     * Le tour de l'Assistant en cours, tenu par le modèle de vue et non par l'écran.
     *
     * Tenu par l'écran, il était annulé dès que la personne quittait l'Assistant ou tournait le
     * téléphone : le message tapé disparaissait du fil, et la génération native continuait pour
     * rien. Ici le tour va jusqu'au bout, s'enregistre, et l'écran rouvert le retrouve.
     */
    internal val assistantPending = MutableStateFlow<String?>(null)
    internal val assistantPendingContext = MutableStateFlow<AssistantContextSelection?>(null)
    internal val assistantStreamed = MutableStateFlow("")
    internal val assistantFailed = MutableStateFlow<String?>(null)
    internal val assistantFailedContext = MutableStateFlow<AssistantContextSelection?>(null)
    internal val assistantTurns = MutableStateFlow(0)
    /** RAM acknowledgement of the exact request's committed canonical turn, never guessed from its words. */
    internal var assistantRequestIdentity by androidx.compose.runtime.mutableStateOf<Any?>(null)
        private set
    internal val assistantCommittedTurn = MutableStateFlow<Pair<Any, String>?>(null)
    /** L'action qu'un « oui » vient d'accepter, et le tour qui la portait : l'écran l'exécute. */
    internal val assistantAccepted = MutableStateFlow<Pair<AssistantAction, AssistantTurn>?>(null)
    internal val assistantDestination = MutableStateFlow<AssistantNavigation?>(null)
    /** Transient structured result for future cards; cleared with the conversation/consent lease. */
    internal val assistantCapabilityResult = MutableStateFlow<CapabilityResult?>(null)
    private var assistantJob: Job? = null
    /** UI actions retain the request they were rendered for, including queued accessibility clicks. */
    internal var assistantStopAction by androidx.compose.runtime.mutableStateOf<() -> Unit>({})
        private set
    private var assistantResponder: AssistantRouting.Responder? = null
    private var assistantLease: AssistantCommitLease? = null
    private var assistantGeneration = 0L
    /** Read-only volatile presentation owner for queued IME/UI callbacks; never persisted. */
    internal val assistantPresentationEpoch: Long get() = assistantGeneration

    internal fun sendToAssistant(prompt: String, state: Snapshot, conversation: String, selectedContext:AssistantContextSelection?=null, clarificationSource:AssistantTurn?=null, clarificationRequest:String?=null): Boolean {
        if (prompt.isBlank() || conversation != assistantConversation.value || assistantPending.value != null) return false
        val requestIdentity = Any()
        assistantRequestIdentity = requestIdentity
        assistantCommittedTurn.value = null
        // A new admitted instruction owns the next review, including an ambiguous one.
        // Retiring the old card synchronously also rejects a queued « Valider » callback.
        // An already admitted write keeps its receipt through dismissActionDraft's phase guard.
        dismissActionDraft()
        assistantFailed.value = null
        assistantFailedContext.value = null
        assistantStreamed.value = ""
        assistantPendingContext.value = selectedContext
        assistantPending.value = prompt
        val generation = assistantGeneration
        val localModelGeneration = localAssistant.requestGeneration()
        val lease = repo.beginAssistantCommit(conversation)
        assistantLease = lease
        val resumeNote = assistantResumeNote
        assistantResumeNote = null
        val requestJob = viewModelScope.launch {
            try {
                localAssistant.budget = InferenceBudgets.byId(state.settings.inferenceBudgetId)
                localAssistant.backendPreference = state.settings.assistantBackend
                val forced = cloudPreferences.forced
                // V1.1 lot 2 : Gemma installé et vérifié répond d'abord, Gemini Nano ensuite. Statut seulement : aucune
                // préparation, génération ni téléchargement n'est lancé ici.
                val gemma = if (state.settings.localAssistantEnabled && runCatching { localAssistant.installed() }.getOrDefault(false)) localAssistant.backendForGeneration(localModelGeneration) else null
                if (state.settings.localAssistantEnabled && (nanoAssistant.availability.value == NanoAssistant.Availability.UNKNOWN || forced == "PHONE" || forced == "AUTO" || !cloudUsable())) nanoAssistant.refresh()
                val nano = if (state.settings.localAssistantEnabled && nanoAssistant.availability.value == NanoAssistant.Availability.AVAILABLE) nanoAssistant else null
                // Recette du 20/11 : en Auto, Gemma installé ne passe jamais la main à Gemini Nano quand l'IA en ligne peut
                // relayer ; l'ordre est Gemma, puis Mistral (ou Claude). Nano ne reste qu'un secours sans IA en ligne.
                val onlineRelay = forced == "AUTO" && cloudPreferences.enabled && (mistralOn() || claudeOn())
                val phone: LocalChatBackend? = gemma?.let { if (onlineRelay) it else LocalChain(it, nano) } ?: nano
                val routing = assistantRouting(phone != null, clarificationRequest ?: prompt)
                assistantResponder = routing.responder
                assistantRoutingNote.value = AssistantResponderChoice.noteFr(forced, routing.why.name, mistralOn(), claudeOn(), phone != null,
                    if (gemma != null) "Gemma 4" else "Gemini Nano")
                val cloud = routing.responder == AssistantRouting.Responder.ONLINE
                // Gemma reste chargé quand c'est lui qui répond ; il est libéré pour l'IA en ligne, Nano ou l'application seule.
                if (!(routing.responder == AssistantRouting.Responder.PHONE && gemma != null)) localAssistant.releaseEngine()
                val before = repo.conversation(conversation, 2)
                if (generation != assistantGeneration) return@launch
                val backend = when {
                    cloud && forced == "MISTRAL" -> DualCloudBackend(cloudAssistant, { budgetOf(cloudBudget, mistralOn()) },
                        { null }, { CloudRouting.Budget(false, 1.0) }, null)
                    cloud && forced == "CLAUDE" -> DualCloudBackend(null, { CloudRouting.Budget(false, 1.0) },
                        { model -> claudeBackend(model) }, { budgetOf(claudeBudget, claudeOn()) }, null)
                    cloud -> onlineBackend(if (routing.phoneAsSafetyNet) phone else null)
                    // Auto : le téléphone d'abord ; un échec ou un refus à tort passe la main à l'IA en ligne, dans le même tour.
                    routing.responder == AssistantRouting.Responder.PHONE && phone != null && forced == "AUTO" ->
                        LocalWithCloudRelay(phone, { if (cloudPreferences.enabled && (mistralOn() || claudeOn())) onlineBackend(null) else null })
                    routing.responder == AssistantRouting.Responder.PHONE -> phone
                    else -> null
                }
                // Sans consentement Santé en ligne, la Santé ne part pas chez le fournisseur : accès coupé pour ce tour.
                val forbidHealth = cloud && !cloudPreferences.healthConsent
                // D43: create lazy tools only; consent is checked live again inside each authorized repository read.
                val cheminHealthAllowed = { !forbidHealth && state.settings.assistantHealthAccess &&
                    this@AppModel.state.value.settings.assistantHealthAccess &&
                    (!cloud || cloudPreferences.enabled && cloudPreferences.healthConsent) }
                val healthPolicyRevision = cloudPreferences.accessRevision()
                val healthReadToken = Any()
                val healthReadRevision: () -> Any = {
                    if (generation == assistantGeneration && (!cloud || cloudPreferences.accessRevision() === healthPolicyRevision)) healthReadToken else Any()
                }
                val healthReadZone = { java.time.ZoneId.systemDefault() }
                val healthSettingsRevision = state.entries.firstOrNull { it.kind == "settings" && it.entity == "preferences" }?.id
                val healthReadAllowed: suspend () -> Boolean = {
                    !forbidHealth && this@AppModel.state.value.settings.assistantHealthAccess &&
                        (!cloud || cloudPreferences.enabled && cloudPreferences.healthConsent) &&
                        healthAssistantReadAllowed(healthSettingsRevision, repo.currentKinds(setOf("settings")))
                }
                // La position est lue maintenant, application au premier plan, et seulement si la demande la désigne :
                // un tour qui continue après le passage en arrière-plan ne lit plus jamais le GPS.
                AssistantTurnService.start(getApplication())
                AssistantToolProgress.begin()
                // Une demande de parcours, de lieux ou de trek réussie devient « ce parcours » pour la suite du fil.
                val remember: (String, kotlinx.serialization.json.JsonObject, com.programmesport.ToolOutput) -> Unit = { name, args, out ->
                    if (out.routes.isNotEmpty() && name in setOf("calculer_itineraire", "trouver_lieux", "preparer_trek"))
                        lastPlannerCall[conversation] = LocalPlannerRequests.Call(name, args) }
                val wrapTool: (com.programmesport.ExternalTool) -> com.programmesport.ExternalTool = { AssistantToolProgress.wrap(it, remember) }
                val sentPosition = if (LocalPlannerRequests.mentionsHere(prompt)) runCatching { currentPosition(getApplication()) }.getOrNull() else null
                val cheminTools = listOf(
                    CheminTool(repo, pack, com.programmesport.experience.ambition.AmbitionScenes::capacityName, cheminHealthAllowed, publicationAllowed = healthReadAllowed),
                    PourquoiCheminTool(repo, pack, com.programmesport.experience.ambition.AmbitionScenes::capacityName, cheminHealthAllowed, publicationAllowed = healthReadAllowed))
                // Sans IA en ligne : les mêmes outils, appelés directement (calculs réseau, aucun modèle en ligne).
                val plannerTools by lazy { listOf(
                    RouteTool(routeController, personalPace = { practice -> com.programmesport.PersonalPace.read(state.activities, practice, System.currentTimeMillis()) }, locate = { sentPosition ?: throw java.lang.IllegalStateException(positionIssueFr(getApplication())) },
                        geocode = { q -> assistantPlace(q) },
                        geocodeIn = { q, country -> assistantPlace(q, country) },
                        searchNear = { query, around -> placeSearch.search(query, placesOnly = true, around = around) },
                        osmNear = { category, box -> assistantOsm(category, box) },
                        surfaceOf = { points -> osmModules.index.routeSurface(points) }),
                    PlacesTool(geocode = { q -> assistantPlace(q) }, moduleHint = ::osmModuleHint, locate = { sentPosition ?: throw java.lang.IllegalStateException(positionIssueFr(getApplication())) },
                        osmNear = { category, box -> assistantOsm(category, box) }),
                    WeatherTool(),
                    MarkedRoutesTool(geocode = { q -> assistantPlace(q) }, locate = { sentPosition ?: throw java.lang.IllegalStateException(positionIssueFr(getApplication())) }, routes = { box, kinds -> osmModules.index.markedRoutes(box, kinds) },
                        moduleHint = ::osmModuleHint),
                    TrekTool(leg = { request -> legMemo.get(request.toString()) { placeSearch.compute(request).firstOrNull() } },
                        geocode = { q -> assistantPlace(q) }, locate = { sentPosition ?: throw java.lang.IllegalStateException(positionIssueFr(getApplication())) },
                        osmNear = { category, box -> assistantOsm(category, box) })
                ).map(wrapTool).associateBy { it.spec.name } }
                val localPlanner: suspend (String) -> com.programmesport.ToolOutput? = { text ->
                    // Une relance (« et en vélo ? », « plus court ») reprend la dernière demande de ce fil.
                    (LocalPlannerRequests.parse(text)?.let { LocalPlannerRequests.withThreadPlace(it, text, lastPlannerCall[conversation]) }
                        ?: LocalPlannerRequests.followUp(text, lastPlannerCall[conversation])
                        // Le modèle du téléphone choisit l'outil (JSON validé) quand les règles fixes n'ont pas compris.
                        ?: backend?.takeIf { LocalToolRouter.toolish(text) }?.let { LocalToolRouter.choose(it, text) })?.let { call ->
                        plannerTools[call.tool]?.run(call.arguments) } }
                val result = interpretAssistant(repo, state, pack, backend, clarificationRequest ?: prompt, conversation, cloudEnabled = cloud, forbidHealth = forbidHealth,
                    localPlanner = if (cloud) null else localPlanner,
                    relay = if (!cloud && forced == "AUTO" && routing.responder == AssistantRouting.Responder.PHONE &&
                        cloudPreferences.enabled && (mistralOn() || claudeOn())) onlineBackend(null) else null,
                    routeContext = lastPlannerCall[conversation]?.takeIf { LocalPlannerRequests.refersToPrevious(prompt) }?.let { "outil ${it.tool}, arguments ${it.arguments}" },
                    clarificationSource = clarificationSource, persistedText = if(clarificationRequest!=null)prompt else null,
                    arbiter = null, // Intent routing is local; no invisible paid preflight request.
                    externalTools = cheminTools + if (!cloud) emptyList() else listOfNotNull<com.programmesport.ExternalTool>(WeatherTool(),
                        MarkedRoutesTool(geocode = { q -> assistantPlace(q) }, locate = { sentPosition ?: throw java.lang.IllegalStateException(positionIssueFr(getApplication())) }, routes = { box, kinds -> osmModules.index.markedRoutes(box, kinds) },
                            moduleHint = ::osmModuleHint), RouteTool(routeController, locate = { sentPosition ?: throw java.lang.IllegalStateException(positionIssueFr(getApplication())) },
                        geocode = { q -> assistantPlace(q) },
                        geocodeIn = { q, country -> assistantPlace(q, country) },
                        searchNear = { query, around -> placeSearch.search(query, placesOnly = true, around = around) },
                        osmNear = { category, box -> assistantOsm(category, box) },
                        surfaceOf = { points -> osmModules.index.routeSurface(points) }),
                        PlacesTool(geocode = { q -> assistantPlace(q) }, moduleHint = ::osmModuleHint, locate = { sentPosition ?: throw java.lang.IllegalStateException(positionIssueFr(getApplication())) },
                            osmNear = { category, box -> assistantOsm(category, box) },
                            osmNearIn = { category, box, country -> assistantOsm(category, box, country) }),
                        TrekTool(leg = { request -> legMemo.get(request.toString()) { placeSearch.compute(request).firstOrNull() } },
                            geocode = { q -> assistantPlace(q) },
                            locate = { sentPosition ?: throw java.lang.IllegalStateException(positionIssueFr(getApplication())) },
                            osmNear = { category, box -> assistantOsm(category, box) }),
                        ConversationSearchTool(search = { q ->
                            val words = q.lowercase().split(Regex("\\s+")).filter { it.length >= 3 }
                            repo.conversations(limit = 5, query = q).filter { it.id != conversation }.flatMap { c ->
                                repo.conversation(c.id, 30).filter { t -> !AssistantPrivacyPolicy.privateTurn(t) && t.healthContextUsed != true && words.any { w -> t.userText.lowercase().contains(w) || t.answer.lowercase().contains(w) } }
                                    .takeLast(2).map { t -> Triple(t.at, t.userText, t.answer) }
                            }
                        }),
                        TraceTool({ runCatching { (getApplication<android.app.Application>() as SportApplication).outdoorRecording.store }.getOrNull() }),
                        CompareOutingTool({ runCatching { (getApplication<android.app.Application>() as SportApplication).outdoorRecording.store }.getOrNull() }),
                        OutingTool(routeController,
                            water = { box -> osmSearch.lookup(box, OsmPlaces.Category.WATER, java.time.LocalDate.now(java.time.ZoneOffset.UTC).toString()) },
                            get = { url -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching {
                                (java.net.URL(url).openConnection() as java.net.HttpURLConnection).run {
                                    connectTimeout = 5_000; readTimeout = 8_000; try { boundedText(inputStream) } finally { disconnect() } }
                            }.getOrNull() } }),
                        // Santé : seulement avec l'accès Santé de l'Assistant ET le consentement Santé en ligne.
                        if (!forbidHealth && state.settings.assistantHealthAccess) HealthTool(AssistantHealthArchive.forApplication(getApplication(), accessRevision = healthReadRevision, currentZone = healthReadZone, permitted = healthReadAllowed), currentZone = healthReadZone) else null,
                        // Sommeil, poids, pas (HealthFacts, GLM) : mêmes deux accords, réévalués à chaque lecture.
                        if (!forbidHealth && state.settings.assistantHealthAccess) HealthFactsTool(
                            open = { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.programmesport.healtharchive.HealthDataFiles.open(getApplication()) } },
                            permitted = healthReadAllowed,
                            currentZone = healthReadZone, accessRevision = healthReadRevision) else null).map(wrapTool),
                    health=AssistantHealthArchive.forApplication(getApplication(), accessRevision = healthReadRevision, currentZone = healthReadZone, permitted = healthReadAllowed),selectedContext=selectedContext, lease=lease,
                    resumeNote = resumeNote ?: assistantViewports.load(conversation)?.let { viewport ->
                        com.programmesport.experience.assistant.AssistantResume.plan(java.time.Instant.ofEpochMilli(viewport.lastSeen),
                            java.time.ZonedDateTime.now(), viewport.atBottom, viewport.anchor != null).contextNoteFr
                    }) { chunk ->
                    if (generation == assistantGeneration) assistantStreamed.update { it + chunk }
                }
                if (!result.discarded && generation == assistantGeneration && conversation == assistantConversation.value) {
                    assistantCommittedTurn.value = requestIdentity to result.turn.id
                    assistantDestination.value = result.plan.navigation
                    assistantCapabilityResult.value = result.plan.capability
                }
                if (!result.discarded) result.plan.accepted?.let { accepted ->
                    val owner = before.lastOrNull { accepted in it.actions } ?: before.lastOrNull()
                    if (owner != null && generation == assistantGeneration) assistantAccepted.value = accepted to owner
                }
            } catch (e: CancellationException) {
                // A forced Stop can leave no committed answer. Keep the submitted message
                // available for an explicit retry, but never revive a retired thread or consent.
                if (generation == assistantGeneration && conversation == assistantConversation.value) {
                    assistantFailed.value = prompt
                    assistantFailedContext.value = selectedContext
                    assistantResumeNote = assistantResumeNote ?: resumeNote
                }
                throw e
            } catch (_: Throwable) {
                if (generation == assistantGeneration && conversation == assistantConversation.value) {
                    assistantFailed.value = prompt
                    assistantFailedContext.value = selectedContext
                    assistantResumeNote = assistantResumeNote ?: resumeNote
                }
            } finally {
                AssistantTurnService.stop(getApplication())
                AssistantToolProgress.end()
                // V1.1 lot 9 : Gemma reste chargé pour enchaîner les messages, puis libère la mémoire après 5 min sans tour.
                repo.closeAssistantCommit(lease)
                if (assistantLease === lease) assistantLease = null
                if (generation == assistantGeneration) {
                    assistantResponder = null
                    assistantPending.value = null
                    assistantPendingContext.value = null
                    assistantStreamed.value = ""
                    assistantTurns.update { it + 1 }
                }
            }
        }
        assistantJob = requestJob
        assistantStopAction = {
            if (assistantJob === requestJob && requestJob.isActive && assistantLease === lease &&
                conversation == assistantConversation.value && repo.assistantCommitCurrent(lease)) stopAssistant()
        }
        return true
    }

    /** Purge commits first; then invalidate presentation callbacks and release inference resources.
     * Repository leases also reject commits from another/recreated owner using this database. */
    internal suspend fun purgeAssistantConversation(conversation: String) = eraseAssistant(conversation) { repo.deleteConversation(conversation) }

    /** Repository transaction owns the one Experience ticket policy; no competing UI mutex/gate. */
    internal suspend fun eraseAssistant(conversation: String?, erase: suspend () -> Unit) {
        invalidateJournalRecovery()
        erase()
        if (conversation == null || conversation == assistantConversation.value) {
            invalidateAssistantPresentation()
            assistantDraft = ""
            closeAssistantOnDemand()
        }
        if (conversation == null) newAssistantConversation()
    }

    private fun invalidateAssistantPresentation() {
        dismissActionDraft()
        assistantGeneration++
        assistantLease?.let(repo::closeAssistantCommit)
        assistantLease = null
        assistantJob?.cancel()
        assistantJob = null
        assistantStopAction = {}
        assistantRequestIdentity = null
        assistantCommittedTurn.value = null
        nanoAssistant.stop()
        localAssistant.stop()
        cloudAssistant.cancel(); synchronized(claudeBackends) { claudeBackends.values.forEach { it.cancel() } }
        nanoAssistant.forget()
        localAssistant.forget()
        assistantPending.value = null
        assistantPendingContext.value = null
        assistantStreamed.value = ""
        assistantFailed.value = null
        assistantFailedContext.value = null
        assistantAccepted.value = null
        assistantDestination.value = null
        assistantCapabilityResult.value = null
        assistantTurns.update { it + 1 }
    }

    /** « Arrêter » : une réponse rendue est conservée ; sinon le message reste disponible pour réessayer. */
    internal fun stopAssistant() {
        nanoAssistant.stop()
        localAssistant.stop()
        cloudAssistant.cancel(); synchronized(claudeBackends) { claudeBackends.values.forEach { it.cancel() } }
        val job = assistantJob
        // Cloud cancellation must also stop the gaps between HTTP/tool rounds.
        if (assistantResponder != AssistantRouting.Responder.PHONE) job?.cancel()
        else viewModelScope.launch { delay(4_000); if (job?.isActive == true) job.cancel() }
    }

    private val assistantGateway = AssistantGateway(cloudBudget=cloudBudget)
    /** Option « Découvrir » : index des traces enregistrées (200 au plus, lecture seule, en cache, hors fil principal). */
    internal val routeNoveltyHistory = RouteNoveltyHistory.forRuntime { (app as SportApplication).outdoorRecording }
    /** Référence du mode fantôme : en mémoire seulement, jamais enregistrée. */
    internal val ghostSession = GhostSession()
    val routeController = RouteController(viewModelScope, app.cacheDir).also { it.noveltyHistory = { routeNoveltyHistory.index() } }
    /** La recherche de lieux de l'Assistant (étapes d'un itinéraire), séparée de celle d'Explorer pour ne pas effacer son état. */
    /** OpenStreetMap pour l'Assistant : même porte qu'Explorer (un appel toutes les 2 s au plus, sans cache en clair). */
    private val osmSearch by lazy { MapHttp(java.io.File(app.cacheDir, "osm-gate"), minimumIntervalMillis = 2000).let { http ->
        OsmSearch { url -> http.text(url, ttlSeconds = 0, cacheResponse = false, retryTransient = false, channel = MapChannel.PLACES) } } }
    /** La dernière demande de parcours, lieux ou trek par fil, pour reprendre une relance. Mémoire vive seulement. */
    private val lastPlannerCall = java.util.concurrent.ConcurrentHashMap<String, LocalPlannerRequests.Call>()
    /** Hors couverture : propose le module de la région (une phrase), jamais quand il est déjà prêt. */
    private fun osmModuleHint(p: GeoPoint): String? = osmModules.regionHint(p.lat, p.lon)
        ?.takeIf { osmModules.states.value[it.id] !is com.programmesport.osmdata.OsmModuleState.Ready }
        ?.let { "Pour plus de précision (surfaces, horaires), télécharge le module « Données détaillées » de ${it.nameFr} (Cartes téléchargées)." }
    /** Module « Données détaillées » (cartes téléchargeables) : écran « Cartes téléchargées » et lecture par l'IA. */
    internal val osmModules: OsmModulesImpl by lazy { OsmModulesImpl.get(app) }
    /** Module « Relief et 3D » : relief hors ligne par région, pour l'écran des cartes et la source terrain. */
    internal val demModules: DemModulesImpl by lazy { DemModulesImpl.get(app) }
    private val placeMemo = SessionMemo<Pair<String, GeoPoint>>()
    private val osmMemo = SessionMemo<OsmPlaces.Parse>()
    /** Étapes de trek déjà calculées dans la session (même départ, mêmes points, même pratique). */
    private val legMemo = SessionMemo<RunningRoute>(capacity = 120)
    /** Lieu nommé (avec pays éventuel), mémorisé pour la session. */
    private suspend fun assistantPlace(query: String, country: String? = null): Pair<String, GeoPoint>? =
        placeMemo.get("${country.orEmpty()}|${query.trim().lowercase()}") { placeSearch.resolvePlace(query, country = country)?.let { it.label to it.point } }
    /** Lieux OpenStreetMap d'une catégorie dans une boîte, mémorisés pour la session (succès seulement). */
    private suspend fun assistantOsm(category: OsmPlaces.Category, box: OsmPlaces.Box, country: String? = null): OsmPlaces.Parse? =
        // Les données détaillées téléchargées d'abord ; Overpass seulement hors couverture (ou pour un filtre par pays).
        (if (country == null) runCatching { osmModules.localPlaces(category, box) }.getOrNull()?.takeIf { it.places.isNotEmpty() } else null)
            ?: osmMemo.get("${category.name}|${box.key}|${country.orEmpty()}", keepIf = { !it.failed }) {
            osmAssistant.lookup(box, category, java.time.LocalDate.now(java.time.ZoneOffset.UTC).toString(), country) }
    /** L'Assistant : une demande Overpass en erreur transitoire (408, 5xx) est retentée une fois, après le délai de politesse. */
    private val osmAssistant by lazy { MapHttp(java.io.File(app.cacheDir, "osm-gate"), minimumIntervalMillis = 2000).let { http ->
        OsmSearch { url -> http.text(url, ttlSeconds = 0, cacheResponse = false, retryTransient = true, channel = MapChannel.PLACES) } } }
    private val placeSearch by lazy { MapHttp(java.io.File(app.cacheDir, "map-responses")).let { http -> RouteService(get = { http.text(it) }) } }
    val pack = (app as SportApplication).sessionPack

    /**
     * Dernière proposition du coach, avec l'empreinte qualifiée de ses entrées.
     * Mémoire du processus seulement : un journal restauré sans cette empreinte n'est pas déclaré périmé.
     */
    @Volatile var proposalStamp: ProposalStamp? = null

    internal fun noteProposal(trajectory: CoachTrajectory, input: Input, tests: List<TestResult>, now: Long) {
        proposalStamp = ProposalFreshness.stamp(trajectory, pack, input, tests, now)
    }
    internal val sessionPreviewCatalogueDigest: String by lazy { com.programmesport.experience.training.SessionPreviewAuthority.catalogueDigest(pack) }
    /** Journal sources a session preview depends on; display markers (an editorial seen today, written in the
     *  background) are never a source and must not void an open preview. */
    // The Studio draft is re-saved after its preview opens; a custom-studio start re-prepares from its verified
    // preparation and refuses any prescription that differs from the preview, so the draft row is not a source here.
    // Audit du 21/11 (preuve : « heads={assistant_turn=29} ») : chaque tour de l'Assistant rendait la séance du jour non
    // démarrable. Un tour de conversation n'entre pas dans la prescription ; il ne périme plus l'aperçu.
    // Vérification finale du S21+ : l'aperçu est capturé depuis le tableau de bord, qui n'a JAMAIS les têtes route,
    // raw_activity, outdoor_activity_link, assistant_turn, editorial_* (EventDao.observeDashboard), alors que le départ relit
    // le journal complet. Après une sortie (raw_activity, outdoor_activity_link), l'aperçu restait périmé à chaque essai.
    // La comparaison porte sur le même ensemble des deux côtés ; une nouvelle activité (« activity ») le périme toujours.
    internal fun previewHeadIds(entries: List<Entry>): Set<String> = entries.filterNot {
        it.kind in PREVIEW_IGNORED_KINDS || it.deleted }.map { it.id }.toSet()
    private val PREVIEW_IGNORED_KINDS = setOf("route", "raw_activity", "outdoor_activity_link", "assistant_turn",
        "editorial_shown", "editorial_favorite", "workout_draft")
    private fun requireSessionPreview(review: com.programmesport.experience.training.SessionPreviewReview, shown: Plan, heads: List<Entry>) {
        val settings = heads.singleOrNull { it.kind == "settings" }?.let { Codec.json.decodeFromString<Settings>(it.payload) } ?: Settings()
        val ids = previewHeadIds(heads); val now = System.currentTimeMillis(); val zone = AmbitionPathFeedClock.presentationZone(settings)
        if (!com.programmesport.experience.training.SessionPreviewAuthority.isCurrent(review, shown, ids, now, zone,
                sessionPreviewCatalogueDigest, dataEpoch.value)) {
            // Audit du 21/11 (« Commencer cette séance » refusé 3 fois sur 3) : en debug, la raison exacte, sans aucune valeur.
            if (BuildConfig.DEBUG) {
                val kinds = heads.associate { it.id to it.kind }
                val changed = ((ids - review.headIds) + (review.headIds - ids)).map { kinds[it] ?: "retiré" }.groupingBy { it }.eachCount()
                android.util.Log.w("SessionStart", "preview stale: plan=${review.shown == shown} heads=$changed day=${review.day}/" +
                    "${java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()} zone=${review.zoneId}/${zone.id} " +
                    "catalogue=${review.catalogueDigest == sessionPreviewCatalogueDigest} epoch=${review.epoch}/${dataEpoch.value}")
            }
            throw PublicOperationRefusal("L’aperçu, le budget, le matériel ou le programme a changé. Relis une nouvelle proposition avant de commencer.",
                IllegalArgumentException("START_PREVIEW_STALE"))
        }
    }
    val repo = (app as SportApplication).repo
    private val ambitionAtelierOwner = lazy {
        AmbitionAtelierController(viewModelScope, repo, pack, (app as SportApplication).createAmbitionDraftPersistence(),
            onReceipt = { receipt -> offerUndo(receipt.undo); message.value = receipt.message },
            onError = { reason -> message.value = reason },
            readWithModel = { text -> readAmbitionWithPhoneModel(text) })
    }
    internal val ambitionAtelier by ambitionAtelierOwner
    /** Do not instantiate or read a private draft merely because the locked shell is composed. */
    internal fun setAmbitionPresentationActive(active: Boolean) {
        if (ambitionAtelierOwner.isInitialized()) ambitionAtelierOwner.value.setInteractive(active)
    }

    /** Gemma s'il est installé, sinon Gemini Nano ; jamais l'IA en ligne pour cette lecture d'arrière-plan. */
    private suspend fun readAmbitionWithPhoneModel(text: String): String? {
        if (!state.value.settings.localAssistantEnabled) return null
        val gemma = if (runCatching { localAssistant.installed() }.getOrDefault(false)) localAssistant.backendForGeneration() else null
        val nano = if (nanoAssistant.availability.value == NanoAssistant.Availability.AVAILABLE) nanoAssistant else null
        val backend: LocalChatBackend = gemma?.let { LocalChain(it, nano) } ?: nano ?: return null
        val conversation = ChatConversation("ambition-sheet-${text.hashCode()}", com.programmesport.programme.ProgramSheetAi.SYSTEM,
            emptyList(), 0, outputTokens = 400)
        return backend.chat(conversation, com.programmesport.programme.ProgramSheetAi.message(text)) {}.text
    }
    private val ambitionDeclarationOwner = lazy {
        AmbitionDeclarationController(viewModelScope, repo, pack,
            onReceipt = { receipt -> offerUndo(receipt.undo); message.value = receipt.message; ambitionAtelier.refresh() },
            onError = { reason -> message.value = reason })
    }
    internal val ambitionDeclarations by ambitionDeclarationOwner
    private val ambitionPlacementOwner = lazy {
        AmbitionPlacementController(viewModelScope, repo, pack,
            onReceipt = { receipt -> offerUndo(receipt.undo); message.value = receipt.message },
            onError = { reason -> message.value = reason })
    }
    internal val ambitionPlacement by ambitionPlacementOwner
    internal val ambitionPracticeSavedGoalId = MutableStateFlow<String?>(null)
    private val ambitionPracticeOwner = lazy {
        D37PracticeController(viewModelScope, repo, pack,
            selections = com.programmesport.chemin.c6.AmbitionProtocols::selections,
            readProtection = { it.practiceRuntime },
            onReceipt = { receipt -> offerUndo(receipt.undo); message.value = receipt.message },
            onSaved = { id -> ambitionPracticeSavedGoalId.value = id; readAmbitionPage(id) })
    }
    internal val ambitionPractice by ambitionPracticeOwner
    private val proofSourceOwner = lazy {
        ProofSourceController(viewModelScope, (app as SportApplication).proofSourceReader, pack)
    }
    internal val proofInspector by proofSourceOwner
    private val ambitionRevisionOwner = lazy {
        AmbitionRevisionController(viewModelScope, repo, pack, AmbitionRevisionBinding::scene,
            onReceipt = { receipt -> offerUndo(receipt.undo); message.value = receipt.message },
            onError = { reason -> message.value = reason })
    }
    internal val ambitionRevision by ambitionRevisionOwner
    internal val ambitionPathFeedRead = MutableStateFlow(AmbitionPathFeedReadState())
    private var ambitionPathFeedJob: Job? = null
    private var ambitionPathFeedGeneration = 0L
    internal fun readAmbitionPathFeed(headIds: List<String>, goalIds: List<String>) {
        val token = ++ambitionPathFeedGeneration
        ambitionPathFeedJob?.cancel()
        val ids = goalIds.distinct().sorted()
        // A changed canonical snapshot immediately removes the previous scene, including errors.
        ambitionPathFeedRead.value = AmbitionPathFeedReadState(headIds.toList(), loading = ids.isNotEmpty())
        if (ids.isEmpty()) return
        ambitionPathFeedJob = viewModelScope.launch {
            try {
                val scene = withContext(Dispatchers.Default) { AmbitionPathFeedBinding.load(repo, pack, ids) }
                if (token == ambitionPathFeedGeneration)
                    ambitionPathFeedRead.value = AmbitionPathFeedReadState(headIds.toList(), scene)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (token == ambitionPathFeedGeneration) ambitionPathFeedRead.value = AmbitionPathFeedReadState(headIds.toList(),
                    com.programmesport.experience.ambition.AmbitionPathFeedScene(unavailable = ids.map {
                        com.programmesport.experience.ambition.AmbitionPathFeedError(it, "Je ne peux pas relire ce chemin pour le moment.") }))
            }
        }
    }
    internal val ambitionPage = MutableStateFlow<com.programmesport.experience.ambition.AmbitionPageScene?>(null)
    internal val ambitionPageReading = MutableStateFlow(false)
    private var ambitionPageJob: Job? = null
    private var ambitionPageRequest = 0L
    internal fun readAmbitionPage(id: String) {
        val request = ++ambitionPageRequest
        ambitionPageJob?.cancel()
        ambitionPage.value = null
        ambitionPageReading.value = true
        ambitionPageJob = viewModelScope.launch {
            try {
                val page = withContext(Dispatchers.Default) { AmbitionPageBinding.read(repo, pack, id) }
                if (ambitionPageRequest == request) ambitionPage.value = page
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                message.value = "Cette ambition ne peut pas être relue."
            } finally { if (ambitionPageRequest == request) ambitionPageReading.value = false }
        }
    }
    internal val objectSearch by lazy { AppObjectSearch(pack, repo) }
    val activeSession = (app as SportApplication).activeSession
    private val sessionOwner = activeSession.runtime.attach()
    internal val regionalMaps by lazy {RegionalMapController(app,viewModelScope)}
    internal val regionalDownload by lazy {
        val transport=RegionVectorSdkDownloadTransport(app)
        RegionalMapDownloadController(regionalMaps,transport::fetch)
    }
    /** Contour d'une commune recherchée (IGN ADMIN EXPRESS), mis en cache un jour. */
    internal val communeOutlines by lazy {
        val http=MapHttp(java.io.File(app.cacheDir,"map-responses"),minimumIntervalMillis=200)
        CommuneOutlineService { url -> http.text(url, ttlSeconds=86400, cacheResponse=true) }
    }
    internal val offlineMaps by lazy {
        val http=MapHttp(java.io.File(app.cacheDir,"map-responses"),minimumIntervalMillis=200)
        val altitude=RouteService { url -> http.text(url, ttlSeconds=86400, cacheResponse=true) }
        val relief=WorldRelief(altitude::sourcedElevations) { url, range ->
            http.binary(url, MapChannel.RELIEF, range, if (range == null) "image/png" else "image/tiff", 3_000_000)
        }
        val grids=(app as SportApplication).offlineAltitude
        OfflineRouteController(viewModelScope,OfflineMapFiles.open(app),OfflineMapService(get={ http.text(it,ttlSeconds=0,cacheResponse=false) }),
            prepareAltitude={ route ->
                val fetchedOn = java.time.LocalDate.now(java.time.ZoneOffset.UTC).toString()
                com.programmesport.experience.outdoor.AltitudeCorridor2027.prepareWorld(route, { points -> relief.cells(points, fetchedOn) }, grids, System.currentTimeMillis())
            }) { route->
            repo.put("route",route.id,Codec.json.encodeToString(route),route.computedAt)
        }
    }
    val health = (app as SportApplication).healthImporter()
    /** Les séances de l'archive Santé rejoignent l'aperçu à confirmer, puis l'aperçu est relu. Rien n'est écrit au journal. */
    suspend fun refreshHealthPreview() {
        runCatching { (getApplication<Application>() as SportApplication)
            .offerArchiveExercises(System.currentTimeMillis(), java.time.ZoneId.systemDefault().id) }
            .onSuccess { if (BuildConfig.DEBUG) android.util.Log.i("HealthBridge", "offered=$it") }
            .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it
                if (BuildConfig.DEBUG) android.util.Log.w("HealthBridge", "bridge failed: ${it::class.java.simpleName}: ${it.message?.take(160)}", it) }
        health.refresh()
    }
    val healthAuto = (app as SportApplication).healthAuto
    val message = MutableStateFlow<String?>(null)
    internal val trajectoryController by lazy { TrajectorySimulationController(viewModelScope,pack,
        snapshot={repo.sportSnapshot(pack)},updates=sportState.filterNotNull()) }
    val trajectorySimulation get()=trajectoryController.result
    internal val trajectoryState get()=trajectoryController.state
    fun simulateTrajectory(horizonDays:Int=14) = trajectoryController.submit(
        listOf(FewerConditionalProposalsHypothesis("one-less","Une proposition conditionnelle de moins",1)),horizonDays)
    fun simulateTrajectory(hypotheses:List<TrajectoryHypothesis>,horizonDays:Int)=trajectoryController.submit(hypotheses,horizonDays)

    val actionView = MutableStateFlow<ActionView?>(null)
    val actionDraft = MutableStateFlow<ActionDraft?>(null)
    val actionReviewHeads = MutableStateFlow<List<String>?>(null)
    val actionReceipt = MutableStateFlow<ActionReceipt?>(null)
    private var actionPreparation: Job? = null
    fun prepareAmbitionDeadline(expected: Goal, deadline: Long?) {
        if (actionView.value?.phase in setOf(ActionPhase.WRITING, ActionPhase.UNDOING)) return
        dismissActionDraft()
        actionPreparation = viewModelScope.launch {
            try {
                val (prepared, heads) = withContext(Dispatchers.IO) {
                    val current = repo.current()
                    repo.prepareAmbitionDeadline(expected, deadline) to actionVisibleHeads(current)
                }
                actionReviewHeads.value = heads
                actionDraft.value = prepared
                actionReceipt.value = null
                val zone = ZoneId.of(state.value.settings.timeZoneId ?: ZoneId.systemDefault().id)
                actionView.value = ActionPresentation.prepared(ActionFacts(prepared.capability, prepared.objectFr,
                    prepared.changes(zone).map { ActionChange(it.labelFr, it.beforeFr, it.afterFr) }, prepared.keptFr))
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                message.value = "Cette échéance ne peut pas être préparée."
            }
        }
    }
    private fun prepareAssistantReviewedAction(prepare: suspend () -> ActionDraft) =
        prepareAssistantReviewedAction(prepare, null, {})

    private fun prepareAssistantReviewedAction(prepare: suspend () -> ActionDraft,
        onError: ((String) -> Unit)?, onPrepared: () -> Unit) {
        val preparationEpoch = dataEpoch.value
        if(actionView.value?.phase in setOf(ActionPhase.WRITING, ActionPhase.UNDOING)) {
            val reason="Une confirmation est en cours. Attends sa fin avant de préparer cette modification."
            message.value=reason;onError?.invoke(reason);return
        }
        dismissActionDraft()
        actionReceipt.value = null
        actionPreparation = viewModelScope.launch {
            try {
                val (prepared, heads) = withContext(Dispatchers.IO) {
                    val current = repo.current()
                    prepare() to actionVisibleHeads(current)
                }
                if (dataEpoch.value != preparationEpoch) {
                    onError?.invoke("Les données ont changé. Rouvre la proposition avant de la préparer.")
                    return@launch
                }
                actionReviewHeads.value = heads
                actionDraft.value = prepared
                actionReceipt.value = null
                val zone = AmbitionPathFeedClock.presentationZone(state.value.settings)
                actionView.value = ActionPresentation.prepared(ActionFacts(prepared.capability, prepared.objectFr,
                    prepared.changes(zone).map { ActionChange(it.labelFr, it.beforeFr, it.afterFr) }, prepared.keptFr))
                onPrepared()
            } catch(error: Exception) {
                if(error is CancellationException) {
                    onError?.invoke("La préparation a été interrompue. Tes saisies sont conservées.")
                    throw error
                }
                if (dataEpoch.value != preparationEpoch) {
                    onError?.invoke("Les données ont changé. Tes saisies n’ont pas été enregistrées.")
                    return@launch
                }
                val reason = if(error is IllegalArgumentException) error.message?.take(300)
                    ?: "La proposition doit être relue avant de confirmer."
                    else "Cet aperçu n’est pas disponible. Relis la proposition avant de réessayer."
                message.value=reason
                onError?.invoke(reason)
            }
        }
    }
    fun prepareAssistantProgramChange(expected: GoalProgram, after: GoalProgram, turnId: String? = null) =
        prepareAssistantReviewedAction { repo.prepareAssistantProgramChange(expected, after, turnId) }
    fun prepareAssistantGoalTarget(expected: Goal, target: Double, turnId: String? = null) =
        prepareAssistantReviewedAction { repo.prepareAssistantGoalTarget(expected, target, turnId, pack) }
    fun prepareAssistantCompositeTarget(review: com.programmesport.programme.CompositeTargetRevision.Review, turnId: String? = null) =
        prepareAssistantReviewedAction { repo.prepareAssistantCompositeTarget(review, pack, turnId) }
    fun prepareAssistantActivityMove(expected: Activity, at: Long, zone: String, turnId: String? = null,
        onError: ((String) -> Unit)? = null, onPrepared: () -> Unit = {}) =
        prepareAssistantReviewedAction({ repo.prepareAssistantActivityMove(expected, at, zone, turnId, pack) }, onError, onPrepared)
    fun prepareAssistantRestToday(turnId: String? = null) =
        prepareAssistantReviewedAction { repo.prepareAssistantRestToday(turnId) }

    /** A simulation proposes only its exact declared weekly budget, through the existing review. */
    internal fun prepareSimulationWeeklyBudget(reading:SimulationReading,hypothesisId:String) {
        fun current(snapshot:SportJournalSnapshot?):Boolean = snapshot!=null &&
            trajectoryController.current(snapshot,System.currentTimeMillis())===reading &&
            trajectoryController.state.value.selectedId==hypothesisId
        val hypothesis=reading.request.hypotheses.singleOrNull {it.id==hypothesisId} as? ReplaceWeeklyMinutesHypothesis
        if(hypothesis==null || !current(sportState.value)) {
            message.value="La comparaison a changé. Recalcule-la avant de préparer ces disponibilités."
            return
        }
        prepareCapabilityAction(CapabilityRequest.ReplaceWeeklyBudget(hypothesis.minutesByDay?.toMap()),
            reviewSource={
                val fresh=repo.sportSnapshot(pack)
                current(fresh) && TrajectoryWeeklyBudgetReview.prepare(reading.request,reading.report,hypothesisId,
                    TrajectoryBinding.facts(fresh)) is TrajectoryWeeklyBudgetReview.Ready
            },reviewCurrent={current(sportState.value)})
    }

    fun prepareCapabilityAction(request:CapabilityRequest,turnId:String?=null,expectedGoal:Goal?=null,
        expectedProgram:GoalProgram?=null,guardExpectedProgram:Boolean=false,
        onError:((String)->Unit)?=null,reviewSource:(suspend ()->Boolean)?=null,reviewCurrent:(()->Boolean)?=null,onPrepared:()->Unit={}) {
        if(actionView.value?.phase in setOf(ActionPhase.WRITING,ActionPhase.UNDOING)) {
            val refusal="Une confirmation est en cours. Attends sa fin avant de préparer cette modification."
            message.value=refusal
            onError?.invoke(refusal)
            return
        }
        dismissActionDraft()
        actionPreparation=viewModelScope.launch {
            try {
                val preparedResult=withContext(Dispatchers.IO) {
                    val heads=repo.current()
                    require(reviewSource?.invoke()!=false) { "La comparaison a changé. Recalcule-la avant de préparer ces disponibilités." }
                    val draft = if (request is CapabilityRequest.ExtendGoalDeadline)
                        repo.prepareGoalDeadlineExtension(request.id, request.deadline, expectedGoal,
                            expectedProgram, guardExpectedProgram, turnId)
                    else {
                        val result=CapabilityUi.invoke(request,Snapshot(heads,true),pack)
                        repo.prepareAction(requireNotNull(result.value) {result.message},turnId,pack,expectedGoal=expectedGoal,
                            expectedProgram=expectedProgram,guardExpectedProgram=guardExpectedProgram)
                    }
                    // Preparing is read-only, but may suspend behind another journal transaction.
                    // Re-read before publication: never bind an old comparison to newer draft guards.
                    if(reviewSource!=null) require(reviewSource()) {
                        "La comparaison a changé. Recalcule-la avant de préparer ces disponibilités."
                    }
                    draft to actionVisibleHeads(heads)
                }
                if(reviewCurrent!=null) require(reviewCurrent()) {
                    "La comparaison a changé. Recalcule-la avant de préparer ces disponibilités."
                }
                val prepared=preparedResult.first
                actionReviewHeads.value=preparedResult.second
                actionDraft.value=prepared
                actionReceipt.value=null
                val zone=java.time.ZoneId.of(state.value.settings.timeZoneId ?: java.time.ZoneId.systemDefault().id)
                actionView.value=ActionPresentation.prepared(ActionFacts(prepared.capability,prepared.objectFr,
                    prepared.changes(zone).map {ActionChange(it.labelFr,it.beforeFr,it.afterFr)},prepared.keptFr))
                onPrepared()
            } catch(e:Exception) {
                if(e is CancellationException) throw e
                message.value=if(e is IllegalArgumentException)e.message?.take(300) ?: "Aperçu indisponible" else "Aperçu indisponible"
                onError?.invoke(message.value ?: "Aperçu indisponible")
            }
        }
    }
    fun dismissActionDraft() {
        if(actionView.value?.phase in setOf(ActionPhase.WRITING,ActionPhase.UNDOING))return
        actionPreparation?.cancel();actionPreparation=null;actionDraft.value=null;actionReviewHeads.value=null;actionView.value=null
    }
    private var journalGestureAuthority:JournalGestureAuthority?=null
    internal fun bindJournalGestureAuthority(authority:JournalGestureAuthority) {journalGestureAuthority=authority}
    internal fun journalGestureAccepted(lease:JournalGestureAuthority.Lease?):Boolean =
        journalGestureAuthority?.accepts(lease) ?: (lease==null)
    internal fun dismissActionDraftFromGesture(draft:ActionDraft?,receipt:JournalUndo?,lease:JournalGestureAuthority.Lease?) {
        if(!journalGestureAccepted(lease))return
        if(actionDraft.value!==draft || draft==null && actionReceipt.value?.undo!==receipt)return
        dismissActionDraft()
    }
    /** Programmatic immediate command. Rendered callbacks always pass their captured lease. */
    internal fun confirmCapabilityAction(draft:ActionDraft) = confirmCapabilityAction(draft,journalGestureAuthority?.capture())
    internal fun confirmCapabilityAction(draft:ActionDraft,gesture:JournalGestureAuthority.Lease?) {
        // Admission is synchronous. A transaction already accepted here may finish after lock.
        if(!journalGestureAccepted(gesture))return
        var started=false
        run(onError={reason -> if(started)actionView.value=actionView.value?.let {ActionPresentation.refused(it,reason)} }) {
            require(actionDraft.value===draft) { "Cette proposition a été remplacée." }
            started=true
            actionDraft.value=null
            actionView.value=actionView.value?.let(ActionPresentation::writing)
            val permit=assistantGateway.approveReviewed(draft.request,false)
            val receipt=repo.confirmAction(draft,assistantGateway,permit)
            actionReceipt.value=receipt
            actionView.value=actionView.value?.let {ActionPresentation.done(it,receipt.message,repo.undoSecondsLeft(receipt.undo))}
            offerUndo(receipt.undo)
            assistantTurns.value++
        }
    }

    val journalUndo = MutableStateFlow<JournalUndo?>(null)
    internal val journalUndoSecondsLeft = MutableStateFlow(0)
    private fun offerUndo(receipt: JournalUndo) {
        val left=repo.undoSecondsLeft(receipt)
        if(left<=0)return // A late receipt cannot return after its journal was replaced.
        journalUndo.value=receipt
        journalUndoSecondsLeft.value=left
        viewModelScope.launch {
            while(journalUndo.value===receipt) {
                val left=repo.undoSecondsLeft(receipt)
                journalUndoSecondsLeft.value=left
                if(actionReceipt.value?.undo===receipt && actionView.value?.phase==ActionPhase.DONE)
                    actionView.value=actionView.value?.let {ActionPresentation.tick(it,left)}
                if(left<=0) {journalUndo.value=null;break}
                delay(100)
            }
        }
    }
    fun dismissJournalUndo(receipt: JournalUndo?) { if(journalUndo.value===receipt) { journalUndo.value=null; journalUndoSecondsLeft.value=0 } }
    internal fun undoJournalChange(receipt:JournalUndo) = undoJournalChange(receipt,journalGestureAuthority?.capture())
    internal fun undoJournalChange(receipt: JournalUndo,gesture:JournalGestureAuthority.Lease?) {
        if(!journalGestureAccepted(gesture))return
        val epoch=dataEpoch.value
        val renderedAction=actionReceipt.value
        val card=renderedAction?.undo===receipt
        fun presentationCurrent()=dataEpoch.value==epoch &&
            (journalUndo.value==null || journalUndo.value===receipt) && (!card || actionReceipt.value===renderedAction)
        run(onError={reason -> if(card && presentationCurrent())actionView.value=actionView.value?.copy(phase=ActionPhase.DONE,undoSecondsLeft=null,refusedFr="Annulation refusée : $reason") }) {
            if(!presentationCurrent())return@run
            require(journalUndo.value===receipt) { "Le délai d’annulation est terminé." }
            if(card && presentationCurrent())actionView.value=actionView.value?.let(ActionPresentation::undoing)
            try {repo.undoJournalChange(receipt)} catch(failure:Exception) {
                if(failure is CancellationException)throw failure
                if(!presentationCurrent())return@run
                throw failure
            }
            // An accepted transaction may finish after hiding. Its receipt must not clear
            // a replacement journal or a newer action presented while it was suspended.
            if(!presentationCurrent())return@run
            if(card)actionView.value=actionView.value?.let(ActionPresentation::undone)
            if(actionReceipt.value===renderedAction)actionReceipt.value=null
            journalUndo.value=null; journalUndoSecondsLeft.value=0
            assistantTurns.value++
            if(!card)message.value="Action annulée ; les éléments ont été restaurés."
        }
    }

    val busy = MutableStateFlow(false)
    val prepared = MutableStateFlow<Backup?>(null)
    val journalRecoveryPoints = MutableStateFlow<List<AutomaticJournalBackup>?>(null)
    val journalRecoveryError = MutableStateFlow<String?>(null)
    private var journalRecoveryGeneration = 0L
    val backupNeedsPassword = MutableStateFlow(false)
    val backupImportError = MutableStateFlow<String?>(null)
    // Cache is excluded from Android backup. Dispose leftovers from a killed process.
    private val backupImportDirectory = SportBackupStaging.prepare(getApplication<Application>().cacheDir)
    @Volatile private var pendingEncryptedBackup: BackupImportFile? = null
    private var exportPassword: CharArray? = null
    // A 20,000-point GPX can exceed Binder's saved-state budget. Keep the temporary
    // export in this ViewModel, never in rememberSaveable or SavedStateHandle.
    private var pendingRouteExport: RunningRoute? = null
    private var longExport: LongGpx.Session? = null
    internal val routeUiIdentity = java.util.UUID.randomUUID().toString() // Volatile controller owner, never a route identity.
    internal val routePlannerPrivateDraft = RoutePlannerPrivateDraft()
    private var searchContext by androidx.compose.runtime.mutableStateOf(GlobalSearchContext())
    internal var globalSearchContext: GlobalSearchContext
        get() = searchContext
        set(value) {
            if(searchContext.personal && !value.personal)objectSearch.revokePersonal()
            searchContext=value
        }
    val dataEpoch = MutableStateFlow(0L)
    val rawActivityCount=repo.rawActivityCount.stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000),0)
    val state =
        screenSnapshots(repo)
            .catch {
                message.value =
                    "Le journal ne peut pas être ouvert. Aucune donnée n’a été réinitialisée."
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Snapshot())

    init {bindOutdoorProgramRevisions(viewModelScope,(app as SportApplication).outdoorRecordingPresence,state)}

    val sportState = repo.observeSportSnapshots(pack)
        .catch { message.value = "Le planning sportif ne peut pas être lu. Aucune donnée n’a été réinitialisée." }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun startPlannedSession(slot: SportPlanner.FreeSlot, shown: SessionOnDemandProposal, done: () -> Unit) = run {
        val fresh = repo.sportSnapshot(pack)
        val clock = activeSession.runtime.clock.now()
        val zone = AmbitionPathFeedClock.presentationZone(fresh.input.settings)
        val today = java.time.Instant.ofEpochMilli(clock.wall).atZone(zone).toLocalDate()
        require(java.time.Instant.ofEpochMilli(slot.dayAt).atZone(zone).toLocalDate() == today) { "Cette séance est proposée pour un autre jour." }
        require(!fresh.input.live) { "Termine la séance ou le test en cours avant de commencer." }
        val current = SportPlanningBinding.input(pack, fresh, clock.wall, zone.id).second.proposals
            .singleOrNull { it.slot == slot }?.proposal
        require(current != null && current.acceptable() && current.plan?.plan?.steps == shown.plan?.plan?.steps && current.plan?.plan?.calibration == shown.plan?.plan?.calibration && current.plan?.estimatedMinutes == shown.plan?.estimatedMinutes) { "Le planning a changé ; consulte la nouvelle proposition." }
        val plan = requireNotNull(current.plan).plan
        val session = SessionReducer.start(UUID.randomUUID().toString(), plan, clock.wall, clock)
        repo.start(session, Decision(UUID.randomUUID().toString(), clock.wall, plan.id,
            listOf("Séance proposée au planning, commencée après confirmation.")), fresh.entries.filterNot { it.deleted }.map { it.id }.toSet())
        if (!activeSession.startFromVisibleUi(session.id)) message.value = "Séance enregistrée ; service de fond indisponible."
        done()
    }

    /**
     * V1.1 lot 8 : sans sauvegarde Android et avec une clé liée à l'appareil, un changement de téléphone
     * efface tout si aucun export n'a été fait. Rappel discret, au plus une fois par semaine, sans toucher
     * au chiffrement : jamais d'export depuis 30 jours (ou jamais) alors que le journal contient des données.
     */
    private val exportReminder = app.getSharedPreferences("export-reminder", 0)
    private fun remindExportIfDue() {
        val now = System.currentTimeMillis(); val day = 86_400_000L
        val last = exportReminder.getLong("last-export", 0L)
        val reminded = exportReminder.getLong("last-reminder", 0L)
        val hasData = state.value.activities.isNotEmpty() || state.value.goals.isNotEmpty()
        val installed = runCatching { getApplication<Application>().packageManager
            .getPackageInfo(getApplication<Application>().packageName, 0).firstInstallTime }.getOrDefault(now)
        // Pas de rappel la première semaine : le journal vient d'être créé.
        if (!hasData || now - installed < 7 * day || now - last < 30 * day || now - reminded < 7 * day) return
        exportReminder.edit().putLong("last-reminder", now).apply()
        message.value = if (last == 0L) "Pense à exporter une sauvegarde chiffrée (écran « Sauvegarde et restauration ») : sans elle, un changement de téléphone efface ton journal."
            else "Ta dernière sauvegarde chiffrée date de plus d’un mois : pense à en exporter une nouvelle (écran « Sauvegarde et restauration »)."
    }

    init {
        viewModelScope.launch { delay(15_000); runCatching { remindExportIfDue() } }
        viewModelScope.launch { nanoAssistant.refresh() }
        // Revocation also releases the cached native conversation and any pending old generation.
        viewModelScope.launch {
            var previous: Boolean? = null
            state.collect { snapshot ->
                if (snapshot.loaded) {
                    val allowed = snapshot.settings.assistantHealthAccess
                    if (previous == true && !allowed) invalidateAssistantPresentation()
                    previous = allowed
                }
            }
        }
    }

    private class PublicOperationRefusal(val publicSentence: String, cause: Exception) : Exception(cause)

    fun run(onError: ((String) -> Unit)? = null, silentWhenBusy: Boolean = false, task: suspend () -> Unit) {
        // V1.1 lot 7 : un geste pendant une opération en cours n'est plus perdu en silence,
        // sauf la répétition d'un geste de séance (double appui) : la première action suffit.
        if (busy.value) {
            if (silentWhenBusy) return
            val refusal = "Une opération est en cours : réessaie dans un instant."
            message.value = refusal
            onError?.invoke(refusal)
            return
        }
        busy.value = true
        viewModelScope.launch {
            try {
                task()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                // Audit du 21/11 : ce message générique cachait la cause. En debug, la pile complète va au journal système.
                if (BuildConfig.DEBUG) android.util.Log.w("AppOperation", "operation failed: ${e::class.java.name}: ${e.message?.take(200)}", e)
                message.value = when (e) {
                    is PublicOperationRefusal -> e.publicSentence
                    is SessionActionSafety.Refusal -> e.reason.publicSentence
                    else -> "L'opération n'a pas pu être terminée. Relis l'état actuel avant de réessayer."
                }
                onError?.invoke(message.value!!)
            } finally {
                busy.value = false
            }
        }
    }

    fun save(
        kind: String,
        id: String,
        json: String,
        at: Long = System.currentTimeMillis(),
        onSaved: () -> Unit = {},
    ) = run {
        repo.put(kind, id, json, at)
        message.value = "Enregistré sur cet appareil"
        onSaved()
    }

    fun saveGoal(expected: Goal?, value: Goal, onError: ((String) -> Unit)? = null, onSaved: () -> Unit = {}) = run(onError) {
        repo.saveGoal(expected, value)
        message.value = "Objectif enregistré sur cet appareil"
        onSaved()
    }

    fun saveGoal(expected: Goal?, value: Goal, expectedProgram: GoalProgram?,
        onError: ((String) -> Unit)? = null, onSaved: () -> Unit = {}) = run(onError) {
        repo.saveGoal(expected, value, expectedProgram)
        message.value = "Objectif enregistré sur cet appareil"
        onSaved()
    }

    fun updateSettings(change: Settings.() -> Settings) = run {
        repo.updateSettings { current -> current.change() }
        message.value = "Enregistré sur cet appareil"
    }

    /** The UI admitted a foreground gesture; source/epoch still bind its transaction. */
    internal fun updateConsentSettings(expectedHeadId:String?,expectedEpoch:Long,change:Settings.()->Settings) = run {
        if(dataEpoch.value!=expectedEpoch)return@run
        val saved=repo.updateSettingsIfCurrent(expectedHeadId,verifySource={dataEpoch.value==expectedEpoch}) {current->current.change()}
        if(saved)message.value="Enregistré sur cet appareil"
    }

    fun confirmGoalDrafts(goals: List<Goal>, done: () -> Unit) = run {
        repo.createGoals(goals)
        message.value="${goals.size} objectif(s) enregistré(s) après confirmation"
        done()
    }

    fun saveGoalProgram(program: GoalProgram, goals: List<Goal>, expectedGoals: Map<String, Goal?>? = null,
        onError: ((String) -> Unit)? = null, done: () -> Unit = {}) = run(onError) {
        repo.saveGoalProgram(program, goals, expectedGoals)
        message.value = "Programme d’objectifs enregistré"
        done()
    }

    fun editGoalProgram(expectedProgram: GoalProgram, value: GoalProgram, expectedGoals: List<Goal>,
        changedGoals: List<Goal>, onError: ((String) -> Unit)? = null, onSaved: () -> Unit = {}) = run(onError) {
        offerUndo(repo.editGoalProgram(expectedProgram, value, expectedGoals, changedGoals))
        message.value = "Programme enregistré sur cet appareil"
        onSaved()
    }

    fun confirmAssistant(proposal: AssistantProposal, turnId: String? = null, done: () -> Unit = {}) = run {
        val request = GatewayRequest(AssistantOperation.WRITE_LOCAL,
            AssistantGateway.digest(proposal.toString().toByteArray()), DataSensitivity.HEALTH)
        val permit = assistantGateway.approveReviewed(request, false)
        check(assistantGateway.consume(request, permit)) { "Confirmation expirée : relis la proposition." }
        val count=repo.confirmAssistant(proposal,pack,turnId=turnId)
        message.value=if(proposal.intents.any { it is AssistantIntent.ProgramCreate })"Programme enregistré · Voir le programme dans la conversation"
            else "$count information(s) enregistrée(s) · Ouvre la fiche depuis le reçu"
        done()
    }

    internal fun activityCourseChoices(sport: String, at: Long, existing: ActivityCourseRef?): List<ActivityCourses.Choice> {
        val snapshot = sportState.value ?: return emptyList()
        return ActivityCourses.choices(pack, snapshot.input, snapshot.engagements, sport, at, existing)
    }

    fun saveActivity(activity: Activity, done: () -> Unit = {}) = run {
        repo.saveActivity(activity, pack)
        message.value="Activité rapprochée et enregistrée"
        done()
    }

    /** The accepted operation owns its epoch; its form owns delivery of the current receipt. */
    private fun saveJournalForm(label: String, onError: ((String) -> Unit)?, onSaved: () -> Unit,
        write: suspend (() -> Unit) -> JournalUndo) {
        val expectedEpoch = dataEpoch.value
        run(onError) {
            val receipt = withContext(Dispatchers.IO) {
                write {
                    require(dataEpoch.value == expectedEpoch) { "Les données ont été remplacées. Rouvre le formulaire avant de confirmer." }
                }
            }
            if (dataEpoch.value == expectedEpoch) {
                offerUndo(receipt)
                message.value = label
                onSaved()
            }
        }
    }

    fun saveObservation(expected: Observation?, value: Observation, onError: ((String) -> Unit)? = null,
        onSaved: () -> Unit = {}) = saveJournalForm("Mesure enregistrée sur cet appareil", onError, onSaved) {
        repo.saveObservation(expected, value, verifySource = it)
    }

    fun savePain(expected: Pain?, value: Pain, onError: ((String) -> Unit)? = null,
        onSaved: () -> Unit = {}) = saveJournalForm("Signalement enregistré sur cet appareil", onError, onSaved) {
        repo.savePain(expected, value, verifySource = it)
    }

    fun saveEquipment(expected: Equipment?, value: Equipment, onError: ((String) -> Unit)? = null,
        onSaved: () -> Unit = {}) = saveJournalForm("Matériel enregistré sur cet appareil", onError, onSaved) {
        repo.saveEquipment(expected, value, verifySource = it)
    }

    fun saveActivity(expected: Activity?, value: Activity, onError: ((String) -> Unit)? = null,
        onSaved: () -> Unit = {}) = saveJournalForm("Activité enregistrée sur cet appareil", onError, onSaved) {
        repo.saveActivity(expected, value, pack, verifySource = it)
    }

    fun coachBudget(minutes: Int?) = run {
        repo.updateCoach {it.copy(coachMaxMinutes=minutes)}
        message.value="Budget de temps enregistré"
    }

    fun coachGoals(goalIds: Set<String>) = run {
        require(goalIds.size <= 100 && goalIds.all { id -> id.isNotBlank() && id.length <= 200 })
        repo.updateCoach { it.copy(coachGoalIds=goalIds) }
        message.value=if(goalIds.isEmpty()) "Aucun objectif ciblé ; le Coach conserve seulement l’entretien compatible" else
            "${goalIds.size} objectif(s) suivis ensemble par le Coach"
    }

    fun coachPreference(plan: String?=null, quality: String?=null) = run {
        require(plan==null || quality==null)
        require(quality==null || pack.qualities.any {it.id==quality})
        repo.updateCoach { if(plan==null && quality==null) CoachPreferences.cleared(it) else it.copy(
            coachPreferredPlan=plan,coachPreferredQuality=quality,coachPreferenceAt=System.currentTimeMillis()) }
        message.value="Préférence enregistrée ; les restrictions restent prioritaires"
    }

    fun delete(kind: String, id: String) = run {
        repo.delete(kind, id)
        // Parcours retiré : son roadbook déclaré (coordonnées comprises) est effacé de l'appareil.
        if (kind == "route") (getApplication<Application>() as? SportApplication)?.outdoorGuidance?.forgetStored(id)
        message.value = "Supprimé de l’affichage ; correction conservée dans le journal"
    }

    /** Retire un entraînement de l'historique affiché et des calculs, pas les objectifs. */
    fun deleteWorkout(id: String,done:()->Unit = {}) = run {
        offerUndo(repo.deleteWorkout(id))
        done()
        message.value = "Entraînement retiré des calculs. Le journal garde la trace de la suppression. Les objectifs et les autres séances restent."
    }

    /** Suppression depuis un bilan relu : source affichée, jamais une nouvelle révision choisie par ID. */
    internal fun deleteReviewedWorkout(id: String, expectedHeads: Set<String>, expectedDataEpoch: Long, done: () -> Unit = {}, onError: (String) -> Unit = {}) = run(onError) {
        require(dataEpoch.value == expectedDataEpoch) { "Les données ont été remplacées. Rouvre le bilan avant de supprimer." }
        val receipt = repo.deleteWorkout(id, expectedHeads, verifySource = { dataEpoch.value == expectedDataEpoch })
        if (dataEpoch.value != expectedDataEpoch) return@run
        offerUndo(receipt)
        done()
        message.value = "Entraînement retiré des calculs. Le journal garde la trace de la suppression. Les objectifs et les autres séances restent."
    }

    /**
     * « Pas aujourd'hui » : une décision, aucune activité.
     * Les objectifs restent. Une séance libre explicitement demandée ensuite n'est pas bloquée.
     */
    fun declineToday(declined: Boolean) = run {
        val now = System.currentTimeMillis()
        val decision = Decision(
            UUID.randomUUID().toString(),
            now,
            null,
            listOf(if (declined) DayChoice.REST_REASON else DayChoice.RESUME_REASON),
        )
        repo.put("decision", decision.id, Codec.json.encodeToString(decision), now)
        message.value = if (declined)
            "Aucune séance imposée aujourd’hui. Tes objectifs restent. Une séance libre reste possible."
        else "Les propositions du jour sont de nouveau visibles."
    }

    /**
     * Supprime un objectif et les références qui le désignent.
     *
     * [delete] posait une pierre tombale sur la seule entrée visée : l'identifiant restait dans
     * le `goalOrder` de son programme et dans les objectifs suivis du coach. Le nettoyage est
     * transactionnel côté dépôt (`Repository.deleteGoal`), le calcul est pur
     * (`GoalLifecycle.deletingGoal`).
     */
    fun deleteGoal(id: String) = run {
        repo.deleteGoal(id)
        message.value = "Objectif supprimé ; tes séances et mesures sont conservées"
    }

    /** Supprime un programme et détache ses objectifs, qui redeviennent des objectifs libres. */
    fun deleteGoalProgram(id: String) = run {
        offerUndo(repo.deleteGoalProgram(id))
        message.value = "Programme supprimé ; ses objectifs restent, désormais libres"
    }

    /** Exact displayed programme; its acknowledgement belongs to the original data epoch. */
    fun deleteGoalProgram(expected: GoalProgram, onError: (String) -> Unit = {}, onSaved: () -> Unit = {}) {
        val epoch = dataEpoch.value
        run(onError) {
            val receipt = withContext(Dispatchers.IO) {
                repo.deleteGoalProgram(expected) {
                    require(dataEpoch.value == epoch) { "Les données ont changé. Rouvre le programme avant de supprimer." }
                }
            }
            if (dataEpoch.value == epoch) {
                offerUndo(receipt)
                message.value = "Programme supprimé ; ses objectifs restent, désormais libres"
                onSaved()
            }
        }
    }

    /**
     * Efface une catégorie entière de données locales.
     *
     * Appelé uniquement depuis l'écran Gestion des données, après l'authentification système
     * indépendante du modèle : aucun texte reçu par l'Assistant n'atteint ce chemin.
     */
    fun deleteCategory(categoryId: String) = run {
        invalidateJournalRecovery()
        if (categoryId == "editorial") EditorialInterimMigration.eraseSource(getApplication<Application>())
        var erased = 0
        if (categoryId == "conversations") eraseAssistant(null) { erased = repo.deleteCategory(categoryId) }
        else erased = repo.deleteCategory(categoryId)
        globalSearchContext = GlobalSearchContext()
        dataEpoch.value++
        message.value = "$erased entrée(s) effacée(s) sur cet appareil"
    }

    /**
     * Consigne ce qu'une tentative de synchronisation a réellement produit.
     *
     * Volontairement hors de [run] : la synchronisation gère déjà son propre indicateur
     * d'activité, et un compte rendu perdu parce qu'une autre opération occupait le verrou
     * ramènerait le défaut corrigé — un écran qui oublie ce qui vient de se passer.
     */
    internal suspend fun recordSyncRun(entry: SyncRun) {
        repo.put("sync_run", entry.connectorId, Codec.json.encodeToString(entry), entry.at)
    }

    /**
     * La dernière action d'écran qui a échoué, telle que le mode développeur l'affiche.
     *
     * Une phrase pour la personne vit dans [message] ; la trace vit ici, et seulement ici.
     * Elle n'entre pas au journal : un échec d'écran n'est pas une donnée de l'utilisateur, et
     * y écrire au moment où une écriture vient d'échouer serait la pire idée possible.
     */
    val lastScreenFailure = MutableStateFlow<String?>(null)

    /**
     * Ce que l'application dit quand une action d'écran échoue.
     *
     * Appelée par [launchGuarded]. Elle ne fait que rapporter : elle ne réessaie pas, ne
     * répare pas, et n'affirme pas que l'état est intact au-delà de ce qui est vrai — la phrase
     * de [ScreenFailures] dit que le journal n'a pas été modifié, ce que garantit le caractère
     * transactionnel des écritures du dépôt.
     */
    internal fun reportScreenFailure(action: String, error: Throwable) {
        message.value = ScreenFailures.sentence(action, error)
        lastScreenFailure.value = ScreenFailures.trace(error)
    }

    /**
     * Supprime une mesure à l'unité.
     *
     * Manque identifié au cycle 0.35 et resté ouvert jusqu'ici : les mesures étaient créables,
     * et ni modifiables ni supprimables autrement qu'en effaçant toute leur catégorie. Une
     * valeur fausse n'avait donc que deux issues, toutes deux mauvaises.
     *
     * `repo.delete` pose une pierre tombale plutôt que d'effacer la ligne : la mesure quitte
     * les courbes et les tendances, et le journal garde la trace de son existence et de sa
     * suppression. C'est le même mécanisme que pour une activité ou un objectif.
     */
    fun deleteObservation(observation: Observation) = run {
        repo.delete("observation", observation.id)
        message.value = "Mesure supprimée"
    }

    /** Archive ou désarchive un objectif : il quitte les propositions sans quitter l'historique. */
    fun archiveGoal(goal: Goal, archived: Boolean) = run {
        repo.archiveGoal(goal, archived)
        message.value = if (archived) "Objectif archivé" else "Objectif réactivé"
    }

    fun setGoalStatus(goal: Goal, status: GoalStatus) {
        if(status in setOf(GoalStatus.PAUSED,GoalStatus.COMPLETE)) {
            prepareCapabilityAction(if(status==GoalStatus.PAUSED) CapabilityRequest.PauseGoal(goal.id) else CapabilityRequest.CompleteGoal(goal.id))
            return
        }
        dismissActionDraft()
        run {
            repo.setGoalStatus(goal.id,status)
            message.value=if(status==GoalStatus.ACTIVE) "Objectif réactivé" else "Objectif mis à jour"
        }
    }

    fun setProgramStatus(program: GoalProgram, status: GoalProgramStatus,
        onError: ((String) -> Unit)? = null, onSaved: () -> Unit = {}) {
        val epoch = dataEpoch.value
        run(onError) {
            val receipt = withContext(Dispatchers.IO) {
                repo.setGoalProgramStatus(program, status) {
                    require(dataEpoch.value == epoch) { "Les données ont changé. Rouvre le programme avant de confirmer." }
                }
            }
            if (dataEpoch.value != epoch) return@run
            offerUndo(receipt)
            message.value = when (status) {
                GoalProgramStatus.PAUSED -> "Programme mis en pause"
                GoalProgramStatus.ARCHIVED -> "Programme archivé"
                GoalProgramStatus.ACTIVE -> "Programme réactivé"
                else -> "Programme mis à jour"
            }
            onSaved()
        }
    }

    fun benchmarkClock() =
        BenchmarkClock(
            System.currentTimeMillis(),
            SystemClock.elapsedRealtime(),
            AndroidSettings.Global.getInt(
                    getApplication<Application>().contentResolver,
                    AndroidSettings.Global.BOOT_COUNT,
                    -1,
                )
                .let { if (it < 0) "unknown" else it.toString() },
        )

    private var shuttlePlayer: ShuttlePlayer? = null
    private var shuttleId: String? = null
    private var shuttleScreen: String? = null

    fun shuttleScreenVisible(id: String, visible: Boolean) {
        if (visible) shuttleScreen = id
        else if (shuttleScreen == id) {
            shuttleScreen = null
            interruptShuttleAudio("Cadence interrompue : écran du test quitté ou verrouillé.")
        }
    }

    fun hasShuttleAudio(id: String) = shuttleId == id && shuttlePlayer != null

    private fun closeShuttleAudio() {
        shuttlePlayer?.close()
        shuttlePlayer = null
        shuttleId = null
    }

    fun interruptShuttleAudio(reason: String) {
        val id = shuttleId ?: return
        closeShuttleAudio()
        recordShuttleAudioFailure(id, reason)
    }

    fun recordShuttleAudioFailure(id: String, reason: String) {
        val observed = benchmarkClock()
        viewModelScope.launch {
            try {
                repo.recordBenchmarkAudio(
                    BenchmarkAction(
                        "$id-audio-failure",
                        id,
                        BenchmarkActionKind.AUDIO_FAILED,
                        observed,
                        note = reason,
                    )
                )
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                message.value =
                    "Cadence arrêtée. Le signalement n’a pas pu être enregistré : indique cet écart au résultat."
            }
        }
    }

    private suspend fun prepareShuttle(id: String): ShuttlePlayer {
        closeShuttleAudio()
        val player =
            ShuttlePlayer(
                getApplication(),
                { reason -> interruptShuttleAudio(reason) },
                {
                    viewModelScope.launch {
                        busy.first { !it }
                        benchmarkAction(id, BenchmarkActionKind.STOP)
                    }
                },
            )
        try {
            player.prepare(getApplication())
            require(shuttleScreen == id) {
                "Reviens à l’écran du test avant de démarrer la cadence."
            }
        } catch (e: Exception) {
            player.close()
            throw e
        }
        shuttlePlayer = player
        shuttleId = id
        return player
    }

    internal val outdoorCamera by lazy {
        OutdoorCameraOwner({ getApplication<SportApplication>().outdoorUniverse }, viewModelScope)
    }

    override fun onCleared() {
        unifiedBackupHandoff.close()
        if (ambitionDeclarationOwner.isInitialized()) ambitionDeclarationOwner.value.dispose()
        ambitionPathFeedJob?.cancel()
        if (ambitionPlacementOwner.isInitialized()) ambitionPlacementOwner.value.dispose()
        if (ambitionPracticeOwner.isInitialized()) ambitionPracticeOwner.value.dispose()
        if (proofSourceOwner.isInitialized()) proofSourceOwner.value.close()
        if (ambitionRevisionOwner.isInitialized()) ambitionRevisionOwner.value.close()
        nanoAssistant.forget()
        activeSession.runtime.detach(sessionOwner)
        cancelBackupImport()
        discardBackupPreview()
        cancelBackupExport()
        pendingRouteExport = null
        longExport = null
        closeShuttleAudio()
        outdoorBackupBytes.value?.fill(0)
        outdoorTraceBackupBytes.value?.fill(0)
        outdoorBackupPassword.value.fill('\u0000')
        super.onCleared()
    }

    fun startBenchmark(
        protocol: TestProtocol,
        conditions: BenchmarkConditions,
        onSaved: () -> Unit,
    ) = run {
        val state = Snapshot(repo.current(), true)
        val clock = benchmarkClock()
        val attempt =
            BenchmarkPlanning(pack, clock.wall)
                .create(
                    UUID.randomUUID().toString(),
                    protocol,
                    conditions,
                    state.input(pack),
                    state.benchmarks,
                    clock,
                )
        repo.startBenchmark(attempt, state.entries.map { it.id }.toSet())
        onSaved()
    }

    internal val benchmarkHealth = kotlinx.coroutines.flow.MutableStateFlow<BenchmarkHealthReading?>(null)
    private var benchmarkHealthJob: kotlinx.coroutines.Job? = null
    private var benchmarkHealthGeneration = 0L
    private var benchmarkHealthId: String? = null

    /** A read-only lookup never owns the screen's saving/busy state. */
    fun refreshBenchmarkHealth(id: String) {
        val generation = ++benchmarkHealthGeneration
        benchmarkHealthJob?.cancel()
        if (benchmarkHealthId != id) benchmarkHealth.value = null
        benchmarkHealthId = id
        benchmarkHealthJob = viewModelScope.launch {
            val attempt = Snapshot(repo.current(), true).benchmarks.find { it.id == id } ?: return@launch
            val reading = getApplication<SportApplication>().benchmarkHealthGateway.read(attempt)
            val current = Snapshot(repo.current(), true).benchmarks.find { it.id == id }
            if (generation == benchmarkHealthGeneration && current == attempt) benchmarkHealth.value = reading
        }
    }

    /** Re-read grants and measures immediately before an explicitly accepted proposal is saved. */
    fun confirmBenchmarkHealth(id: String, expected: BenchmarkHealthProposal, accepted: () -> Unit) {
        viewModelScope.launch {
            val attempt = Snapshot(repo.current(), true).benchmarks.find { it.id == id } ?: return@launch
            val fresh = getApplication<SportApplication>().benchmarkHealthGateway.read(attempt)
            val current = Snapshot(repo.current(), true).benchmarks.find { it.id == id }
            if (current == attempt && fresh.proposal == expected) accepted()
            else {
                if (benchmarkHealthId == id) benchmarkHealth.value = fresh
                message.value = "Les mesures ou leur autorisation ont changé. Vérifie la proposition ou poursuis avec ta saisie manuelle."
            }
        }
    }

    fun benchmarkAction(
        id: String,
        kind: BenchmarkActionKind,
        fact: BenchmarkWarmupFact? = null,
        value: Double? = null,
        seconds: Double? = null,
        reps60: Int? = null,
        rpe: Double? = null,
        respected: Boolean = false,
        note: String? = null,
        correctionReason: String? = null,
        distanceM: Double? = null,
        heartRate: Int? = null,
        onSaved: () -> Unit = {},
    ) = run {
        val snapshot = Snapshot(repo.current(), true)
        val attempt = requireNotNull(snapshot.benchmarks.find { it.id == id })
        var clock = benchmarkClock()
        if (kind == BenchmarkActionKind.BEGIN) {
            val errors =
                BenchmarkPlanning(pack, clock.wall)
                    .errors(
                        attempt.protocol,
                        snapshot.input(pack).copy(live = snapshot.live != null),
                        snapshot.benchmarks,
                        id,
                    )
            require(errors.isEmpty()) { errors.joinToString(" ; ") }
        }
        val audio =
            if (
                kind == BenchmarkActionKind.BEGIN &&
                    attempt.protocol.guided?.mode == BenchmarkMode.SHUTTLE
            )
                prepareShuttle(id)
            else null
        if (audio != null) clock = benchmarkClock()
        val closingShuttle =
            kind in
                setOf(
                    BenchmarkActionKind.STOP,
                    BenchmarkActionKind.INTERRUPT,
                    BenchmarkActionKind.DISCARD,
                ) && shuttleId == id
        if (closingShuttle) closeShuttleAudio()
        try {
            repo.actBenchmark(
                BenchmarkAction(
                    UUID.randomUUID().toString(),
                    id,
                    kind,
                    clock,
                    fact,
                    value,
                    seconds,
                    reps60,
                    rpe,
                    respected,
                    note,
                    correctionReason,
                    distanceM,
                    heartRate,
                ),
                snapshot.entries.map { it.id }.toSet(),
            )
        } catch (e: Exception) {
            if (audio != null) closeShuttleAudio()
            if (closingShuttle)
                recordShuttleAudioFailure(id, "Cadence arrêtée ; la saisie d’arrêt n’a pas abouti.")
            throw e
        }
        if (audio != null) {
            if (audio.start()) {
                try {
                    repo.recordBenchmarkAudio(
                        BenchmarkAction(
                            "$id-audio-start",
                            id,
                            BenchmarkActionKind.AUDIO_STARTED,
                            benchmarkClock(),
                        )
                    )
                } catch (e: Exception) {
                    interruptShuttleAudio("Le départ audio n’a pas pu être confirmé.")
                    throw e
                }
            } else
                interruptShuttleAudio(
                    "Son indisponible au départ : volume coupé ou accès audio refusé."
                )
        }
        if (kind in setOf(BenchmarkActionKind.SAVE, BenchmarkActionKind.DISCARD)) {
            healthAuto.afterSession()
            message.value =
                "Test enregistré. Retrouve le résultat dans Progrès → Tests physiques et résultats."
        }
        onSaved()
    }

    private fun repeatCandidate(id: String, input: Input): Plan? {
        val session = input.sessions.find { it.id == id && it.finished != null } ?: return null
        val activity = input.activities.find { it.id == id } ?: return null
        val candidate =
            PrescriptionPlanning(pack, System.currentTimeMillis()).repeat(session, activity)
        return Engine(pack.copy(templates = listOf(candidate)), Clock.systemUTC())
            .recommend(input)
            .plans
            .find { it.id == candidate.id }
    }

    fun prepareNext(sessionId: String, onReady: (Plan) -> Unit) = run {
        val candidate = repeatCandidate(sessionId, Snapshot(repo.current(), true).input(pack))
        requireNotNull(candidate) {
            "Cette suite n’est pas compatible avec les références, restrictions ou disponibilités actuelles. Consulte les propositions d’Aujourd’hui."
        }
        onReady(candidate)
    }

    fun deferCoach(plan: Plan) = run {
        val snapshot=Snapshot(repo.current(),true)
        val now=System.currentTimeMillis()
        require(Coach.build(pack,snapshot.input(pack),snapshot.tests,now).candidates.any { it.id==plan.id }) { "La trajectoire a changé ; consulte la nouvelle proposition." }
        val decision=Decision(UUID.randomUUID().toString(),now,null,listOf("Pas aujourd’hui : besoins recalculés sans dette."),deferredPlan=plan.id)
        repo.put("decision",decision.id,Codec.json.encodeToString(decision),now)
        message.value="Proposition écartée pour aujourd’hui ; aucune séance à rattraper."
    }

    internal fun persistWorkoutDraft(draft: WorkoutDraft, onError: (String) -> Unit, onSaved: () -> Unit) =
        run(onError) {
            require(WorkoutStudio.valid(draft)) { "Vérifie les champs du brouillon." }
            val payload = Codec.json.encodeToString(draft)
            val old = repo.currentKinds(setOf(WorkoutStudio.DRAFT)).firstOrNull { it.entity == WorkoutStudio.CURRENT }
            if (old?.payload != payload) repo.put(WorkoutStudio.DRAFT, WorkoutStudio.CURRENT, payload)
            onSaved()
        }

    internal fun saveWorkoutTemplate(draft: WorkoutDraft, onError: (String) -> Unit, onSaved: (WorkoutDraft) -> Unit) =
        run(onError) { onSaved(repo.saveWorkoutTemplate(draft)) }

    internal fun deleteWorkoutTemplate(id: String, revision: String, onError: (String) -> Unit, onDeleted: (String) -> Unit) =
        run(onError) { onDeleted(repo.deleteWorkoutTemplate(id, revision)) }

    internal fun restoreWorkoutTemplate(template: WorkoutTemplate, revision: String, onError: (String) -> Unit, onRestored: () -> Unit) =
        run(onError) { repo.restoreWorkoutTemplate(template, revision); onRestored() }

    private var studioPreparation: Pair<WorkoutTemplate, WorkoutStudio.Confirmation>? = null

    internal fun prepareWorkout(draft: WorkoutDraft, confirmation: WorkoutStudio.Confirmation,
        onError: (String) -> Unit, onReady: (Plan) -> Unit) =
        run(onError) {
            studioPreparation = null
            require(WorkoutStudio.valid(draft)) { "Vérifie les champs du brouillon." }
            val snapshot = Snapshot(repo.current(), true)
            val template = WorkoutStudio.template(draft, draft.templateId ?: UUID.randomUUID().toString())
            val plan = WorkoutStudio.prepare(template, pack, snapshot.input(pack), System.currentTimeMillis(), snapshot.tests, confirmation)
            repo.put(WorkoutStudio.DRAFT, WorkoutStudio.CURRENT, Codec.json.encodeToString(draft))
            studioPreparation = template to confirmation
            onReady(plan)
        }

    /** A planned activity becomes the same session/activity identity, never a second journal fact. */
    fun startAdoptedActivity(id:String, shown:Plan, onError:(String)->Unit={}, onSaved:()->Unit={},
        expectedPreview: com.programmesport.experience.training.SessionPreviewReview? = null) = run(onError) {
        val snapshot=Snapshot(repo.current(),true)
        expectedPreview?.let { requireSessionPreview(it, shown, snapshot.entries) }
        val activity=requireNotNull(snapshot.activities.find {it.id==id}) { "La séance prévue n’existe plus." }
        val approved=WeekActions.adoptedPlan(activity)
        require(approved==shown) { "La séance prévue a changé : relis son aperçu." }
        val clock=activeSession.runtime.clock.now()
        approved.steps.forEach { step ->
            require(pack.exercises.any {it.id==step.exercise}) { "Un exercice n’existe plus dans le catalogue : actualise la proposition." }
            require(step.load.valid() && AdjustmentValidation.valid(step)) { "La prescription doit être vérifiée à nouveau." }
            SessionActionSafety.check(Session(id,approved,clock.wall,step.id),Action("planned-safety",id,ActionKind.VALIDATE,clock.wall,clock.mono,clock.boot),snapshot.pain,pack)
        }
        val adoptedAt=activity.sources.mapNotNull {it.at}.maxOrNull()
        require(adoptedAt==null || snapshot.entries.none {it.kind=="equipment" && it.recorded>adoptedAt}) { "Le matériel a changé depuis cette prescription. Actualise la proposition avant de commencer." }
        val session=SessionReducer.start(id,approved,clock.wall,clock)
        repo.start(session,Decision(UUID.randomUUID().toString(),clock.wall,approved.id,approved.reasons,applied=true),
            snapshot.entries.map {it.id}.toSet(),expectedPlannedActivity=activity,
            verifyPreview = { heads -> expectedPreview?.let { requireSessionPreview(it, shown, heads) } })
        if(!activeSession.startFromVisibleUi(id)) message.value="Séance enregistrée ; service de fond indisponible."
        onSaved()
    }

    // Preview provenance is volatile and belongs to this ViewModel, never a saved plan authority.
    private val nextSportPreview = java.util.concurrent.atomic.AtomicReference<com.programmesport.experience.training.NextSportSessionStart.Request?>()
    internal fun prepareNextSportSessionPreview(source: Session, minutes: Int, shown: Plan, renderedHeads: Set<String>) {
        nextSportPreview.set(com.programmesport.experience.training.NextSportSessionStart.Request(source, minutes, shown, renderedHeads.toSet()))
    }

    /** A session proposed right now by an adopted ambition's path (C4), recomputed from the current journal. */
    private suspend fun programmeCandidate(plan: Plan, snapshot: Snapshot): Plan? = withContext(Dispatchers.Default) {
        for (goal in snapshot.goals) {
            if (!com.programmesport.chemin.c6.AmbitionAdoption.isAmbition(goal) || !Coach.active(goal)) continue
            val page = try { AmbitionPageBinding.read(repo, pack, goal.id) } catch (e: IllegalArgumentException) { continue }
            page.path.sessions.firstOrNull { it.candidate.plan == plan }?.let { return@withContext plan }
        }
        null
    }

    fun start(plan: Plan, onError: (String) -> Unit = {}, onSaved: () -> Unit = {},
        expectedPreview: com.programmesport.experience.training.SessionPreviewReview? = null) =
        run(onError) {
            val nextSportRequest = nextSportPreview.get()?.takeIf { it.shown.id == plan.id }
            if (com.programmesport.experience.training.NextSportSessionStart.requiresPreviewContext(plan) && nextSportRequest == null)
                throw PublicOperationRefusal(
                    "Rouvre le bilan pour relire cette proposition avant de commencer.",
                    IllegalArgumentException("NEXT_SPORT_PREVIEW_CONTEXT_MISSING"))
            val snapshot = Snapshot(repo.current(), true)
            expectedPreview?.let { requireSessionPreview(it, plan, snapshot.entries) }
            val input = snapshot.input(pack)
            // Engine and coach computations stay off the UI thread: a six-axis programme is heavy to recompute.
            val (compatible, coachCandidates) = withContext(Dispatchers.Default) {
                Engine(pack, Clock.systemUTC()).recommend(input).plans.firstOrNull { it.id == plan.id } to
                    Coach.build(pack,input,snapshot.tests,System.currentTimeMillis()).candidates
            }
            val nextSportClock = nextSportRequest?.let { activeSession.runtime.clock.now() }
            val nextSportApproved = nextSportRequest?.let { request ->
                val at = requireNotNull(nextSportClock).wall
                com.programmesport.experience.training.NextSportSessionStart.approve(pack,
                    input.copy(declined = DayChoice.declined(snapshot.decisions, snapshot.activities, at,
                        AmbitionPathFeedClock.presentationZone(snapshot.settings))), snapshot.tests,
                    snapshot.sessions.singleOrNull { it.id == request.source.id }, actionVisibleHeads(snapshot.entries).toSet(), plan, request, at)
                    ?: throw PublicOperationRefusal(
                        "La prescription a changé depuis l’aperçu. Reviens au bilan pour vérifier la nouvelle séance avant de commencer.",
                        IllegalArgumentException("NEXT_SPORT_PREVIEW_CHANGED"))
            }
            val planned = if (nextSportApproved == null && plan.id.startsWith("on-demand-")) {
                val planningSnapshot = repo.sportSnapshot(pack)
                val planningNow = System.currentTimeMillis()
                val zone = ZoneId.of(planningSnapshot.input.settings.timeZoneId ?: java.time.ZoneId.systemDefault().id)
                val today = java.time.Instant.ofEpochMilli(planningNow).atZone(zone).toLocalDate()
                SportPlanningBinding.input(pack, planningSnapshot, planningNow, zone.id).second.proposals.filter {
                    java.time.Instant.ofEpochMilli(it.slot.dayAt).atZone(zone).toLocalDate() == today
                }.mapNotNull { it.proposal.plan?.plan }.firstOrNull { it.steps == plan.steps && it.calibration == plan.calibration }?.copy(id = plan.id)
            } else null
            val approved = nextSportApproved ?: planned ?:
                coachCandidates.firstOrNull { it.id==plan.id && it.steps==plan.steps && it.calibration==plan.calibration }
                    ?: compatible
                    ?: if (plan.id.startsWith("custom-studio-")) {
                        val (template, proof) = requireNotNull(studioPreparation?.takeIf { "custom-studio-${it.first.id}" == plan.id }) {
                            "Rouvre le Studio et vérifie la séance : les confirmations ne sont pas conservées après fermeture."
                        }
                        WorkoutStudio.prepare(template, pack, input, System.currentTimeMillis(), snapshot.tests, proof)
                    } else if (plan.id.startsWith("custom-running-")) {
                        input.goals.asSequence().mapNotNull { goal ->
                            RunningGoals.protocol(pack, goal)?.let {
                                RunningPrograms.build(
                                    pack,
                                    input,
                                    snapshot.tests,
                                    System.currentTimeMillis(),
                                    goal.id,
                                ).plans.find { it.id == plan.id }
                            }
                        }.firstOrNull()
                    } else if (plan.id.startsWith("custom-")) {
                        val customPack = pack.copy(templates = listOf(plan))
                        Engine(customPack, Clock.systemUTC()).recommend(input).plans.find {
                            it.id == plan.id
                        }
                    } else if (plan.id.startsWith("repeat-"))
                        repeatCandidate(plan.id.removePrefix("repeat-"), input)
                    else programmeCandidate(plan, snapshot)
            // Audit du 21/11 : ce refus tombait dans la phrase générique ; il est typé pour être lu tel quel.
            if (approved == null) throw PublicOperationRefusal(
                "Cette séance n’est plus proposée avec tes informations actuelles. Reviens à l’accueil pour voir la séance du jour à jour.",
                IllegalArgumentException("START_PLAN_NOT_RECOMPUTED"))
            if (approved.steps != plan.steps || approved.calibration != plan.calibration) throw PublicOperationRefusal(
                "La prescription a changé depuis l’aperçu. Reviens aux propositions pour vérifier la nouvelle séance avant de commencer.",
                IllegalArgumentException("PRESCRIPTION_PREVIEW_CHANGED"))
            if (expectedPreview != null && approved != plan) throw PublicOperationRefusal(
                "Le contenu complet de la proposition a changé. Reviens aux choix pour vérifier la nouvelle séance.",
                IllegalArgumentException("START_PREVIEW_CONTENT_CHANGED"))
            val sessionClock = nextSportClock ?: activeSession.runtime.clock.now()
            val now = sessionClock.wall
            val session = SessionReducer.start(UUID.randomUUID().toString(), approved, now, sessionClock)
            val rec =
                Engine(pack, Clock.fixed(java.time.Instant.ofEpochMilli(now), ZoneId.of("UTC")))
                    .recommend(input)
            val addressed =
                approved.steps
                    .filter { it.block in setOf(Block.MAIN, Block.CORE, Block.MOBILITY) }
                    .flatMap { s ->
                        pack.exercises.find { it.id == s.exercise }?.transfers?.keys ?: emptySet()
                    }
                    .toSet()
            val feasible =
                (rec.plans + coachCandidates)
                    .flatMap { it.steps }
                    .flatMap { s ->
                        pack.exercises.find { it.id == s.exercise }?.transfers?.keys ?: emptySet()
                    }
                    .toSet()
            val missed =
                feasible
                    .filter {
                        it !in addressed &&
                            rec.qualities[it]?.urgency?.let { u -> u >= pack.policy.urgent } == true
                    }
                    .toSet()
            val decision =
                Decision(
                    UUID.randomUUID().toString(),
                    now,
                    approved.id,
                    approved.reasons,
                    rec.excluded,
                    missed,
                    input.activities.map { it.id },
                    applied = true,
                )
            repo.start(session, decision, snapshot.entries.map { it.id }.toSet(), verifyPreview = { heads ->
                expectedPreview?.let { requireSessionPreview(it, plan, heads) }
            })
            if (nextSportRequest != null) nextSportPreview.compareAndSet(nextSportRequest, null)
            if (plan.id.startsWith("custom-studio-")) studioPreparation = null
            if (!activeSession.startFromVisibleUi(session.id)) message.value = "Séance enregistrée ; service de fond indisponible."
            onSaved()
        }

    /** First submaximal assessment uses the ordinary session journal, never a maximal score. */
    internal fun startFirstAssessment(
        shown: Plan,
        grip: FirstAssessment.GripWidth,
        technique: FirstAssessment.DeclaredTechnique,
        barConfirmed: Boolean,
        onError: (String) -> Unit = {},
        onSaved: () -> Unit = {},
    ) = run(onError) {
        require(barConfirmed) { "Confirme la barre disponible pour cette séance." }
        val snapshot = Snapshot(repo.current(), true)
        val input = snapshot.input(pack)
        val sessionClock = activeSession.runtime.clock.now()
        val now = sessionClock.wall
        val report = FirstAssessment.build(pack, input.copy(equipment = input.equipment.map {
            if (it.id == "pullbar") it.copy(confirmed = true) else it
        }), now, grip, technique)
        val approved = requireNotNull(report.plan) { report.blockers.joinToString("\n") }
        require(approved == shown) { "Le contexte a changé. Consulte à nouveau la première évaluation." }
        val session = SessionReducer.start(UUID.randomUUID().toString(), approved, now, sessionClock)
        val decision = Decision(UUID.randomUUID().toString(), now, approved.id,
            listOf("Première évaluation sous-maximale démarrée explicitement ; aucun score maximal créé."), applied = true)
        repo.start(session, decision, snapshot.entries.map { it.id }.toSet())
        if (!activeSession.startFromVisibleUi(session.id)) message.value = "Séance enregistrée ; service de fond indisponible."
        onSaved()
    }

    private val onDemandGate = OnDemandStartGate()

    /**
     * Écriture du journal seulement après « Commencer » sur une proposition encore valide.
     * Le verrou refuse un second départ de la même proposition. La douleur, le matériel
     * et une séance déjà ouverte sont relus avant l'écriture. Le programme et les objectifs
     * ne sont pas modifiés.
     */
    internal fun startOnDemand(
        session: Session,
        pack: Pack,
        facts: OnDemandLocalFacts,
        view: SessionChangeView,
        bodyweightOnly: Boolean,
        onError: (String) -> Unit = {},
        onSaved: () -> Unit = {},
        expectedDataEpoch: Long = dataEpoch.value,
    ) {
        if (busy.value) {
            val msg = "Une opération est déjà en cours."
            message.value = msg
            onError(msg)
            return
        }
        run(onError) {
            val snapshot = Snapshot(repo.current(), true)
            val fresh = onDemandFacts(snapshot, facts.declinedToday)
            if (dataEpoch.value != expectedDataEpoch || sessionContextFingerprint(facts, bodyweightOnly) != sessionContextFingerprint(fresh, bodyweightOnly)) {
                if (BuildConfig.DEBUG) android.util.Log.w("SessionStart", "on-demand facts changed: epoch=${dataEpoch.value == expectedDataEpoch}")
                throw PublicOperationRefusal("Les faits de cet aperçu ont changé. Relance la consultation avant de commencer.",
                    IllegalArgumentException("ON_DEMAND_FACTS_CHANGED"))
            }
            // Audit du 21/11 (n° 5) : la séance à la demande partait sans horloge de séance, d'où « Reprendre une séance
            // conservée » et « Durée inconnue » dès le départ. Elle reçoit la même ancre que toute séance démarrée.
            val clock = activeSession.runtime.clock.now()
            val session = if (session.timing != null) session else session.copy(started = clock.wall,
                timing = SessionTiming(clock, issue = if (clock.boot == "unknown") SessionClockIssue.UNKNOWN_ORIGIN else null))
            val refusal = SessionChange.guardedWrite(
                onDemandGate, pack, fresh, view, session, bodyweightOnly,
            ) {
                val decision = Decision(
                    UUID.randomUUID().toString(),
                    session.started,
                    session.plan.id,
                    listOf("Séance à la demande commencée par une action explicite.") + view.confirmationNotes(),
                    applied = true,
                )
                repo.start(session, decision, snapshot.entries.map { it.id }.toSet(), verifyPreview = {
                    require(dataEpoch.value == expectedDataEpoch) { "Les données ont été remplacées. Relis une nouvelle proposition." }
                })
            }
            if (refusal != null) {
                if (BuildConfig.DEBUG) android.util.Log.w("SessionStart", "on-demand refused: $refusal")
                throw PublicOperationRefusal(refusal, IllegalStateException("ON_DEMAND_START_REFUSED"))
            }
            if (!activeSession.startFromVisibleUi(session.id)) message.value = "Séance enregistrée ; service de fond indisponible."
            onSaved()
        }
    }

    fun annotateInterruption(sessionId: String,kind: SessionInterruptionKind) = run {
        try {
            repo.annotateInterruption(sessionId,SessionInterruption(UUID.randomUUID().toString(),System.currentTimeMillis(),kind))
            message.value="Interruption notée ; aucune cause physiologique supposée."
        } catch(c: CancellationException) { throw c }
        catch(t: Throwable) {
            if(ScreenFailures.fatal(t))throw t
            // The shared action wrapper must not display a decoding exception containing a session.
            message.value="Interruption non enregistrée. La séance reste conservée ; réessaye."
        }
    }

    fun action(
        kind: ActionKind,
        result: SetResult? = null,
        target: String? = null,
        sessionId: String? = null,
        owner: SessionOwner = sessionOwner,
        onSaved: () -> Unit = {},
    ) = run(silentWhenBusy = true) {
        val s =
            requireNotNull(
                if (sessionId == null) state.value.live
                else state.value.sessions.find { it.id == sessionId }
            )
        val command = activeSession.runtime.action(s, kind, result, target)
        commitSessionCommand(s, command, owner, onSaved)
    }

    /** Screen commands carry the rendered revision, so a competing notification/edit refuses stale input. */
    internal fun sessionCommand(s: Session, command: SessionCommand, owner: SessionOwner, onSaved: () -> Unit = {}) = run {
        commitSessionCommand(s, command, owner, onSaved)
    }

    private suspend fun commitSessionCommand(s: Session, command: SessionCommand, owner: SessionOwner, onSaved: () -> Unit) {
        SessionActionSafety.check(s, command.action, state.value.pain, pack)
        var attachedAtCommit = false
        val outcome = activeSession.runtime.command(command, owner) { attachedAtCommit = activeSession.runtime.attached(owner) }
        require(outcome in setOf(RuntimeCommandStatus.APPLIED, RuntimeCommandStatus.REPLAY, RuntimeCommandStatus.NO_CHANGE)) {
            sessionRefusal(outcome)
        }
        if (command.action.kind in setOf(ActionKind.RESUME, ActionKind.RESET_SESSION) && outcome == RuntimeCommandStatus.APPLIED)
            activeSession.startFromVisibleUi(s.id)
        // The callback belongs to the screen that sent the command (FINISH opens its recap) and
        // is decided on the committed write, before that screen can leave the composition.
        if (attachedAtCommit) onSaved()
        if (outcome != RuntimeCommandStatus.NO_CHANGE) awaitRendered(command.action.session, command.action.id)
        if (command.action.kind in setOf(ActionKind.FINISH, ActionKind.ABORT) && outcome == RuntimeCommandStatus.APPLIED) healthAuto.afterSession()
    }

    /**
     * CW-UX27-002. `busy` is the screen's input gate and each next command carries the rendered
     * revision. Keep the gate closed until the rendered snapshot carries the committed action:
     * releasing it on the durable write alone let an immediate resume be built from the
     * pre-pause revision and be refused STALE. Bounded; the write is already durable.
     */
    private suspend fun awaitRendered(sessionId: String, actionId: String) {
        val rendered = withTimeoutOrNull(5_000) {
            state.first { snap -> snap.sessions.any { it.id == sessionId && actionId in it.actions } }
        }
        if (rendered == null) activeSession.runtime.diagnostics.count("render_publication_timeout")
    }

    private fun sessionRefusal(outcome: RuntimeCommandStatus) = when (outcome) {
        RuntimeCommandStatus.STALE -> "La séance a changé entre-temps ; la commande n’a pas été engagée. Relis la séance conservée."
        RuntimeCommandStatus.CLOSED -> "La séance est déjà close ; la commande n’a pas été engagée."
        RuntimeCommandStatus.DETACHED -> "Cet écran n’est plus rattaché à la séance ; la commande n’a pas été engagée. Rouvre la séance."
        RuntimeCommandStatus.INVALID -> "La commande n’a pas été engagée : elle n’est pas valide pour la séance conservée."
        RuntimeCommandStatus.WRITE_FAILED -> "La commande n’a pas pu être enregistrée ; la séance conservée est inchangée. Réessaye."
        else -> "La commande n’a pas été engagée ; relis la séance conservée."
    }

    fun suggestLiveEdit(
        original: Session,
        kind: PlanEditKind,
        exercise: String,
        target: String?,
        block: Block,
        onError: (String) -> Unit,
        onReady: (LiveSuggestion) -> Unit,
    ) =
        run(onError) {
            val snapshot = Snapshot(repo.current(), true)
            require(snapshot.live == original) {
                "La séance a changé. Ferme puis rouvre l’adaptation."
            }
            onReady(
                LiveSuggestions(pack, System.currentTimeMillis())
                    .propose(
                        snapshot.input(pack),
                        original,
                        kind,
                        exercise,
                        target,
                        block,
                    )
            )
        }

    fun reviewLiveBudget(original: Session, shown: LiveBudgetProposal, minutes: Int, basis: LiveBudgetBasis,
        requestedAt: BenchmarkClock, onError: (String) -> Unit, onReady: (LiveBudgetCommitReview) -> Unit) = run(onError) {
        val snapshot = repo.sportSnapshot(pack)
        require(snapshot.input.sessions.singleOrNull { it.finished == null } == original) {
            "La séance a changé. Rouvre la réduction depuis sa version actuelle."
        }
        val reviewed = LiveBudgetAdaptation.review(pack, snapshot.input, original, shown, minutes, basis,
            activeSession.runtime.clock.now(), requestedAt)
        onReady(LiveBudgetCommitReview(reviewed, snapshot.entries.map { it.id }.toSet()))
    }

    fun applyLiveBudget(review: LiveBudgetCommitReview, onError: (String) -> Unit, onSaved: () -> Unit) = run(onError) {
        val outcome = activeSession.runtime.budget(review.budget, review.revisions, pack, sessionOwner)
        require(outcome == RuntimeCommandStatus.APPLIED || outcome == RuntimeCommandStatus.REPLAY) {
            "La séance, le journal ou le budget a changé. Relis la proposition avant de confirmer."
        }
        // Runtime awaited its canonical observer. The UI state must also publish the complete plan.
        val source = review.budget.source
        val committed = activeSession.runtime.state.value.session
        if (committed?.id == source.id) committed.actions.lastOrNull { it !in source.actions }?.let {
            awaitRendered(source.id, it)
        }
        if (activeSession.runtime.attached(sessionOwner)) onSaved()
    }

    fun reviewLiveEdit(
        original: Session,
        edit: PlanEdit,
        onError: (String) -> Unit,
        onReady: (LiveEditReview) -> Unit,
    ) =
        run(onError) {
            val snapshot = Snapshot(repo.current(), true)
            val live = requireNotNull(snapshot.live)
            require(live == original) { "La séance a changé. Ferme puis rouvre l’adaptation." }
            val notes =
                LiveSessionEditing.review(
                    pack,
                    snapshot.input(pack),
                    live,
                    edit,
                    System.currentTimeMillis(),
                )
            onReady(LiveEditReview(live.id, edit, snapshot.entries.map { it.id }.toSet(), notes))
        }

    fun applyLiveEdit(review: LiveEditReview, onError: (String) -> Unit, onSaved: () -> Unit) =
        run(onError) {
            val snapshot = Snapshot(repo.current(), true)
            require(snapshot.entries.map { it.id }.toSet() == review.revisions) {
                "Le journal a changé ; vérifie à nouveau l’adaptation."
            }
            val live = requireNotNull(snapshot.live?.takeIf { it.id == review.session })
            LiveSessionEditing.review(
                pack,
                snapshot.input(pack),
                live,
                review.edit,
                System.currentTimeMillis(),
            )
            val command = activeSession.runtime.action(live, ActionKind.EDIT_PLAN, edit = review.edit, journalRevisions = review.revisions)
            val outcome = activeSession.runtime.command(command, sessionOwner)
            require(outcome == RuntimeCommandStatus.APPLIED || outcome == RuntimeCommandStatus.REPLAY) { "La séance a changé ; vérifie l’adaptation." }
            awaitRendered(live.id, command.action.id)
            if (activeSession.runtime.attached(sessionOwner)) onSaved()
        }

    fun undoLiveEdit(session: Session, onError: (String) -> Unit = {}) =
        run(onError) {
            val snapshot = Snapshot(repo.current(), true)
            require(snapshot.live == session) {
                "La séance a changé ; relis la dernière adaptation."
            }
            val command = activeSession.runtime.action(session, ActionKind.UNDO_PLAN_EDIT, journalRevisions = snapshot.entries.map { it.id }.toSet())
            val outcome = activeSession.runtime.command(command, sessionOwner)
            require(outcome == RuntimeCommandStatus.APPLIED || outcome == RuntimeCommandStatus.REPLAY) { "La séance a changé ; relis la dernière adaptation." }
            awaitRendered(session.id, command.action.id)
        }

    fun boot(): String =
        activeSession.runtime.clock.now().boot

    fun prepareBackupExport(password: CharArray) {
        try {
            require(EncryptedBackup.passwordValid(password))
            cancelBackupExport()
            exportPassword = password.copyOf()
        } finally {
            password.fill('\u0000')
        }
    }

    fun cancelBackupExport() {
        exportPassword?.fill('\u0000')
        exportPassword = null
    }

    fun exportBackup(uri: Uri?) {
        val password = exportPassword
        exportPassword = null
        if (uri == null || password == null || busy.value) {
            password?.fill('\u0000')
            if (uri != null) message.value = "Recommence l'export et saisis le mot de passe."
            return
        }
        run {
            try {
                withContext(Dispatchers.IO) {
                    EditorialInterimMigration.migrate(getApplication<Application>(), repo)
                    val plaintext =
                        Codec.json.encodeToString(repo.backup()).toByteArray(Charsets.UTF_8)
                    // Digest taken before the plaintext is wiped: the verified read-back below
                    // must prove the saved file decodes to exactly this journal, not merely that
                    // the write call returned (same rule as the health archive export).
                    val expectedDigest =
                        java.security.MessageDigest.getInstance("SHA-256").digest(plaintext)
                    val file =
                        try {
                            EncryptedBackup.encrypt(plaintext, password)
                        } finally {
                            plaintext.fill(0)
                        }
                    try {
                        currentCoroutineContext().ensureActive()
                        requireNotNull(
                                getApplication<Application>()
                                    .contentResolver
                                    .openOutputStream(uri, "wt")
                            )
                            .use { it.write(file) }
                        // A successful write call alone does not establish that the provider kept
                        // a complete usable file. Read the saved bytes back, require them identical
                        // to what was written, then decrypt them and compare the plaintext digest
                        // before announcing success.
                        currentCoroutineContext().ensureActive()
                        val saved =
                            requireNotNull(
                                getApplication<Application>().contentResolver.openInputStream(uri)
                            ).use { input ->
                                val context = currentCoroutineContext()
                                InputLimits.read(input, EncryptedBackup.MAX_BYTES) {
                                    context.ensureActive()
                                }
                            }
                        if (!saved.contentEquals(file)) throw PublicOperationRefusal(
                            "Export incomplet : le fichier choisi n’a pas conservé la sauvegarde complète. Recommence l’export ; le journal est intact.",
                            IllegalArgumentException("BACKUP_EXPORT_BYTES_MISMATCH"))
                        val reread = EncryptedBackup.decrypt(saved, password)
                        try {
                            if (!java.security.MessageDigest.getInstance("SHA-256")
                                    .digest(reread).contentEquals(expectedDigest)) throw PublicOperationRefusal(
                                "Export incomplet : la sauvegarde écrite ne se relit pas fidèlement. Recommence l’export ; le journal est intact.",
                                IllegalArgumentException("BACKUP_EXPORT_DIGEST_MISMATCH"))
                        } finally {
                            reread.fill(0)
                        }
                    } finally {
                        file.fill(0)
                    }
                }
                exportReminder.edit().putLong("last-export", System.currentTimeMillis()).apply()
                message.value =
                    "Sauvegarde chiffrée exportée. Conserve son mot de passe séparément."
            } finally {
                password.fill('\u0000')
            }
        }
    }

    /** Legacy internal caller explicitly exports the current journal; Main supplies a picker ticket. */
    fun exportCsv(uri:Uri) {
        val owner=CsvExportRequestOwner({dataEpoch.value},repo::captureJournalSource,repo::journalSourceCurrent)
        val ticket=owner.begin(owner.capture()) ?: return
        owner.launch(ticket);owner.returned(ticket)
        exportCsv(uri,owner,ticket)
    }

    internal fun exportCsv(uri:Uri,owner:CsvExportRequestOwner,ticket:CsvExportRequestOwner.Ticket) {
        if(!owner.admit(ticket))return
        run(onError={owner.finish(ticket)}) {
            try {
                withContext(Dispatchers.IO) {
                    val active=currentCoroutineContext()
                    fun checkSource() {
                        active.ensureActive()
                        if(!owner.current(ticket))throw CsvExportRetired()
                    }
                    checkSource()
                    require(uri.scheme=="content") {"CSV_EXPORT_DESTINATION_REFUSED"}
                    EditorialInterimMigration.migrate(getApplication<Application>(),repo)
                    checkSource()
                    val text=Journal.csv(repo.backup().entries)
                    checkSource()
                    val destination=requireNotNull(getApplication<Application>().contentResolver.openOutputStream(uri,"wt"))
                    SourceCheckedCsvOutput(destination,::checkSource).bufferedWriter().use {out->
                            checkSource() // The provider's opener may suspend across a source replacement.
                            var offset=0
                            while(offset<text.length) {
                                checkSource();val end=minOf(text.length,offset+8192)
                                out.append(text,offset,end);offset=end
                            }
                            checkSource();out.flush()
                        }
                    checkSource()
                    val saved=requireNotNull(getApplication<Application>().contentResolver.openInputStream(uri)).use {input->
                        InputLimits.read(input,InputLimits.BACKUP_BYTES) {checkSource()}
                    }
                    try {
                        checkSource()
                        if(saved.toString(Charsets.UTF_8)!=text)throw PublicOperationRefusal(
                            "Export CSV incomplet : le fichier choisi n’a pas conservé le texte complet. Recommence l’export ; le journal est intact.",
                            IllegalArgumentException("CSV_EXPORT_BYTES_MISMATCH"))
                    } finally {saved.fill(0)}
                }
                if(owner.current(ticket))message.value="CSV non chiffré exporté à ta demande."
            } catch(retired:CsvExportRetired) {
                // Source retired: never publish success or erase a user-owned destination.
            } catch(failure:Exception) {
                if(failure is CancellationException)throw failure
                if(owner.current(ticket))throw failure
            } finally {owner.finish(ticket)}
        }
    }

    fun cancelBackupImport() {
        pendingEncryptedBackup?.close()
        pendingEncryptedBackup = null
        backupNeedsPassword.value = false
        backupImportError.value = null
    }

    fun unlockBackup(password: CharArray) {
        val file = pendingEncryptedBackup
        if (file == null || busy.value) {
            password.fill('\u0000')
            return
        }
        backupImportError.value = null
        run(onError = { backupImportError.value = it }) {
            var checked: Backup? = null
            try {
                withContext(Dispatchers.IO) {
                    val context = currentCoroutineContext()
                    checked = checkedBackup(file.inspect(password, backupImportDirectory) {
                        context.ensureActive()
                        if (pendingEncryptedBackup !== file) throw kotlinx.coroutines.CancellationException("Import annulé")
                    })
                    withContext(Dispatchers.Main) {
                        if (pendingEncryptedBackup === file) {
                            prepared.value = checked
                            checked = null
                            cancelBackupImport()
                        }
                    }
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                // Only expose the codec's fixed public refusal, never parser payloads or IDs.
                val refusal = if (error.message == EncryptedBackup.FAILURE) EncryptedBackup.FAILURE
                    else "La sauvegarde n’a pas pu être vérifiée. Vérifie le fichier et réessaie."
                throw PublicOperationRefusal(refusal, error)
            } finally {
                (checked?.entries as? java.io.Closeable)?.close()
                password.fill('\u0000')
            }
        }
    }

    fun prepareRouteExport(route: RunningRoute) {
        require(RouteMath.valid(route)) { "Parcours invalide." }
        longExport = null
        pendingRouteExport = route
    }

    fun exportPreparedRoute(uri: Uri?) {
        val route = pendingRouteExport
        pendingRouteExport = null
        longExport = null
        if (uri == null) return
        if (route == null || busy.value) {
            message.value = "Recommence l’export depuis le parcours : la préparation n’est plus disponible."
            return
        }
        exportRoute(uri, route)
    }

    fun exportRoute(uri: Uri, route: RunningRoute) = run {
        withContext(Dispatchers.IO) {
            requireNotNull(
                    getApplication<Application>().contentResolver.openOutputStream(uri, "wt")
                )
                .bufferedWriter()
                .use { it.write(RouteMath.gpx(route)) }
        }
        message.value = "Parcours GPX exporté ; aucune activité réalisée n’a été créée"
    }

    /** Parcours qui ne tient pas dans l'export historique d'un seul fichier valide. */
    fun beginLongExport(route: RunningRoute): LongGpx.Session {
        val segments = route.segments.ifEmpty { listOf(route.points) }
        val exchange = LongGpx.exchange(segments, route.name.ifBlank { "Parcours prévu" })
        val session = if (exchange.rejoined == null || exchange.parts.isEmpty()) {
            LongGpx.Session(
                emptyList(),
                emptyList(),
                saved = 0,
                cancelled = true,
                refusal = exchange.noticesFr.lastOrNull()
                    ?: "Pas de tracé exportable : aucune géométrie n'est inventée.",
            )
        } else LongGpx.session(exchange)
        longExport = session.takeIf { it.bytes.isNotEmpty() && !it.cancelled }
        pendingRouteExport = null
        return session
    }

    fun hasPendingLongExport(): Boolean = longExport != null

    fun cancelLongExport(): String {
        val notice = (longExport ?: LongGpx.Session(emptyList(), emptyList(), 0, cancelled = true)).cancel().noticeFr()
        longExport = null
        return notice
    }

    /** Écrit la partie suivante. [done] reçoit le texte et le nom du fichier encore à demander, ou null si c'est fini. */
    fun writeLongPart(uri: Uri, done: (notice: String, nextName: String?) -> Unit) {
        val session = longExport
        if (session == null || session.pendingName() == null) {
            done("Aucun export en cours.", null)
            return
        }
        if (busy.value) {
            longExport = null
            done(session.cancel().noticeFr(), null)
            return
        }
        val index = session.saved
        run({
            if (longExport === session) {
                longExport = null
                done("Export interrompu : l’écriture a échoué. Ce n’est pas un export complet.", null)
            }
        }) {
            withContext(Dispatchers.IO) {
                requireNotNull(getApplication<Application>().contentResolver.openOutputStream(uri, "wt"))
                    .use { it.write(session.bytes[index]) }
            }
            // Une annulation, restauration ou nouvelle préparation retire aussi la publication tardive.
            if (longExport !== session) return@run
            val next = session.acknowledgeSaved()
            longExport = if (next.complete) null else next
            done(next.noticeFr(), if (next.complete) null else next.pendingName())
        }
    }

    fun importLongParts(uris: List<Uri>, travel: TravelMode) {
        if (uris.isEmpty()) {
            message.value = "Import annulé : aucune partie lue. Rien n’est assemblé."
            return
        }
        routeController.loadImported(
            read = {
                val files = uris.map { uri ->
                    requireNotNull(getApplication<Application>().contentResolver.openInputStream(uri)).use { input ->
                        val context = currentCoroutineContext()
                        InputLimits.read(input, GpxImport.MAX_BYTES) { context.ensureActive() }
                    }
                }
                listOf(LongGpx.restore(files, "Parcours prévu", travel, System.currentTimeMillis()))
            },
            loaded = { routes ->
                val holes = routes.single().segments.count { it.size < 2 }
                val holesNote = if (holes > 0) " $holes trou(s) conservé(s), sans droite ajoutée." else ""
                message.value = "Parcours prévu reconstruit, non réalisé.$holesNote Une partie manquante n’aurait pas été complétée."
            },
        )
    }

    /** GPX reçu par « Partager » : importé par l'écran Itinéraire une fois ouvert (son ouverture remet le planificateur à zéro). */
    val pendingSharedGpx = kotlinx.coroutines.flow.MutableStateFlow<Uri?>(null)

    fun importGpx(uri: Uri, travel: TravelMode = TravelMode.RUN) = routeController.loadImported(
        read = {
                val bytes =
                    requireNotNull(
                            getApplication<Application>().contentResolver.openInputStream(uri)
                        )
                        .use { input ->
                            val context = currentCoroutineContext()
                            InputLimits.read(input, GpxImport.MAX_BYTES) { context.ensureActive() }
                        }
                if (LongGpx.isClosedPart(bytes)) {
                    listOf(LongGpx.restore(listOf(bytes), "Parcours prévu", travel, System.currentTimeMillis()))
                } else {
                    GpxImport.parse(bytes, System.currentTimeMillis()).map { it.copy(travel = travel) }
                }
        },
        loaded = { routes ->
            val holes = routes.sumOf { it.segments.count { segment -> segment.size < 2 } }
            message.value = if (holes > 0) {
                "Parcours prévu ouvert, non réalisé. $holes trou(s) conservé(s), sans droite ajoutée."
            } else {
                "${routes.size} trace(s) GPX ouverte(s). Enregistre les parcours à conserver."
            }
        },
    )

    fun discardBackupPreview() {
        if (!releaseBackupPreview())
            message.value = "L'aperçu est fermé, mais le nettoyage de certains fichiers temporaires reste incomplet."
    }

    private fun releaseBackupPreview(): Boolean {
        val previous = prepared.value
        prepared.value = null
        return try { (previous?.entries as? java.io.Closeable)?.close(); true }
        catch (_: Exception) { false }
    }

    private fun invalidateJournalRecovery() {
        journalRecoveryGeneration++
        journalRecoveryPoints.value = null
        journalRecoveryError.value = null
        discardBackupPreview()
    }

    fun loadJournalRecovery() = run(onError = { journalRecoveryError.value = it }) {
        journalRecoveryError.value = null
        val generation = journalRecoveryGeneration
        val points = withContext(Dispatchers.IO) { repo.automaticJournalBackups() }
        if (generation == journalRecoveryGeneration) journalRecoveryPoints.value = points
    }

    /** Consultation prepares the existing verified preview; only its protected confirmation writes. */
    fun inspectJournalRecovery(id: String) = run(onError = { journalRecoveryError.value = it }) {
        journalRecoveryError.value = null
        discardBackupPreview()
        cancelBackupImport()
        val generation = journalRecoveryGeneration
        var checked: Backup? = null
        try {
            withContext(Dispatchers.IO) {
                checked = checkedBackup(repo.prepareAutomaticJournalBackup(id))
                currentCoroutineContext().ensureActive()
            }
            if (generation == journalRecoveryGeneration) {
                prepared.value = checked
                checked = null
            }
        } finally {
            (checked?.entries as? java.io.Closeable)?.close()
        }
    }

    fun inspect(uri: Uri) = run {
        discardBackupPreview()
        cancelBackupImport()
        var capture: BackupImportFile? = null
        var checked: Backup? = null
        try {
            withContext(Dispatchers.IO) {
                val context = currentCoroutineContext()
                capture = requireNotNull(getApplication<Application>().contentResolver.openInputStream(uri)).use {
                    BackupImportFile.capture(it, backupImportDirectory) { context.ensureActive() }
                }
            }
            if (capture!!.encrypted) {
                pendingEncryptedBackup = capture
                capture = null
                backupNeedsPassword.value = true
            } else {
                withContext(Dispatchers.IO) {
                    val context = currentCoroutineContext()
                    checked = checkedBackup(capture!!.inspect(null, backupImportDirectory) { context.ensureActive() })
                }
                prepared.value = checked
                checked = null
            }
        } finally {
            capture?.close()
            (checked?.entries as? java.io.Closeable)?.close()
        }
    }

    private fun checkedBackup(checked: Backup): Backup {
        try {
            val benchmarks =
                Journal.visible(checked.entries).asSequence()
                    .filter { it.kind == "benchmark" }
                    .map { Codec.json.decodeFromString<BenchmarkRun>(it.payload) }
            require(
                benchmarks.all { r ->
                    r.finished != null ||
                        r.protocol in pack.tests &&
                            r.warmup.all { s ->
                                s.exercise == null || pack.exercises.any { it.id == s.exercise }
                            }
                }
            ) {
                "Le protocole nécessaire au test en cours n’est pas disponible dans cette version."
            }
            val sessions =
                Journal.visible(checked.entries).asSequence()
                    .filter { it.kind == "session" }
                    .map { Codec.json.decodeFromString<Session>(it.payload) }
            require(
                sessions.all { s ->
                    s.finished != null ||
                        s.plan.steps.all { step -> pack.exercises.any { it.id == step.exercise } }
                }
            ) {
                "Le contenu nécessaire à une séance en cours n’est pas disponible dans cette version."
            }
            return checked
        } catch (error: Throwable) {
            (checked.entries as? java.io.Closeable)?.close()
            throw error
        }
    }

    /** The unified entry borrows the existing validator and protected repository transaction. */
    internal fun validateUnifiedJournal(backup:Backup):Backup = checkedBackup(backup)
    internal suspend fun commitUnifiedJournal(backup:Backup,completionDigest:String?=null):JournalRestoreReceipt {
        checkedBackup(backup)
        return if(completionDigest==null)repo.restore(backup) else repo.restoreWithUnifiedCompletion(backup,completionDigest)
    }
    private var unifiedRestoreAutoStopFailed=false
    internal suspend fun noteUnifiedJournalCommitted() {
        journalRecoveryGeneration++;journalRecoveryPoints.value=null;journalRecoveryError.value=null
        invalidateAssistantPresentation();discardBackupPreview();health.discardPreview()
        routeController.invalidate();routePlannerPrivateDraft.clear();ghostSession.clear();closeShuttleAudio();globalSearchContext=GlobalSearchContext()
        try {healthAuto.disable();unifiedRestoreAutoStopFailed=false}catch(t:Exception) {
            unifiedRestoreAutoStopFailed=true
            message.value="Le journal est restauré. Vérifie les réglages de synchronisation automatique."
        }
    }
    internal fun finishUnifiedRestore() {
        message.value="Restauration terminée. Les données du fichier ont été vérifiées."+
            if(unifiedRestoreAutoStopFailed)" Vérifie les réglages de synchronisation automatique." else ""
        unifiedRestoreAutoStopFailed=false
        dataEpoch.value++
    }

    fun restore() = restore(prepared.value)

    fun restore(expected: Backup?) = run {
        if (expected == null || prepared.value !== expected)
            throw PublicOperationRefusal("L'aperçu a changé. Examine à nouveau la sauvegarde avant de confirmer.",
                IllegalStateException("BACKUP_PREVIEW_CHANGED"))
        val b = expected
        cancelBackupImport()
        cancelBackupExport()
        pendingRouteExport = null
        longExport = null
        // Restore validates and commits atomically before any persistent preference changes.
        // Legacy editorial preferences remain intact; TodayEditorial.load owns their migration.
        val restored = try { repo.restore(b) }
        catch (error: IllegalArgumentException) {
            val refusal = when (error.message) {
                "RESTORE_NEWER_REVISION_CONFLICT" ->
                    "Cette sauvegarde ne contient pas les corrections locales les plus récentes. Le journal a été conservé."
                "RESTORE_DELETED_ENTITY_CONFLICT", "RESTORE_DELETION_HISTORY_REQUIRED" ->
                    "Cette sauvegarde ne respecte pas les suppressions protégées. Le journal a été conservé."
                "RESTORE_HEALTH_CONSENT_CONFLICT" ->
                    "Cette sauvegarde contient un ancien accord Santé révoqué sur cet appareil. Le journal a été conservé."
                "RESTORE_EVENT_ID_CONFLICT" ->
                    "Cette sauvegarde contient un événement incompatible avec le journal actuel. Le journal a été conservé."
                else -> throw error
            }
            throw PublicOperationRefusal(refusal, error)
        }
        journalRecoveryGeneration++
        journalRecoveryPoints.value = null
        journalRecoveryError.value = null
        invalidateAssistantPresentation()
        val previewCleanupIncomplete = !releaseBackupPreview()
        health.discardPreview()
        routeController.invalidate()
        routePlannerPrivateDraft.clear();ghostSession.clear()
        closeShuttleAudio()
        globalSearchContext = GlobalSearchContext()
        dataEpoch.value++
        val restoredMessage = "Sauvegarde restaurée : ${restored.restoredEntryCount} événement(s). " +
            "L'état précédent est disponible dans Gestion des données." +
            if (restored.temporaryCleanupIncomplete || previewCleanupIncomplete)
                " Le nettoyage de certains fichiers temporaires reste incomplet." else ""
        message.value = restoredMessage
        val synchronizationStopped = try { healthAuto.disable(); true }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { false }
        if (!synchronizationStopped)
            message.value = "$restoredMessage La synchronisation automatique n'a pas pu être arrêtée ; vérifie ses réglages."
    }

    fun reset() = run {
        try {
            OutdoorLocalDataReset.purge(getApplication<SportApplication>()) {
                offlineMaps.stopAndJoin()
                regionalMaps.stopAndJoin()
            }
        } catch (refused: OutdoorLocalResetRefused) {
            val sentence = when (refused.problem) {
                OutdoorLocalResetProblem.RECORDING_NOT_STOPPED ->
                    "Termine ou abandonne l'enregistrement de sortie avant de réinitialiser les données."
                OutdoorLocalResetProblem.PURGE_INCOMPLETE ->
                    "L'effacement des données de sortie n'est pas terminé. Certaines données peuvent déjà avoir été effacées ; vérifie l'état actuel avant de réessayer."
            }
            throw PublicOperationRefusal(sentence, refused)
        }
        invalidateJournalRecovery()
        EditorialInterimMigration.eraseSource(getApplication<Application>())
        withContext(Dispatchers.IO) { OfflineMapFiles.purge(getApplication<Application>()) }
        withContext(Dispatchers.IO) { SamsungArchiveFiles.purge(getApplication<Application>()) }
        cancelBackupImport()
        cancelBackupExport()
        pendingRouteExport = null
        longExport = null
        healthAuto.disable()
        routeController.invalidate()
        routePlannerPrivateDraft.clear();ghostSession.clear()
        val atelier = if (ambitionAtelierOwner.isInitialized()) ambitionAtelierOwner.value else null
        atelier?.pauseForReset()
        try {
            eraseAssistant(null) { repo.reset() }
            if (atelier != null) atelier.eraseAfterReset()
            else withContext(Dispatchers.IO) {
                getApplication<SportApplication>().createAmbitionDraftPersistence().clear()
            }
        } finally { atelier?.resumeAfterReset() }
        discardBackupPreview()
        health.discardPreviewAfterErasure()
        closeShuttleAudio()
        globalSearchContext = GlobalSearchContext()
        // The same VM survives the form epoch; an old SAF read must not restore its private review after erasure.
        cancelActivityFileRead()
        activityImportPreview.value = emptyList()
        activityImportSelected.value = emptySet()
        activityImportError.value = null
        activityImportFailure.value = null
        dataEpoch.value++
        val erasedMessage = "Données locales effacées"
        val incompleteCleanup = "$erasedMessage. Le nettoyage du fond de carte reste incomplet ; ferme la carte puis réessaie la réinitialisation."
        message.value = "$erasedMessage. Nettoyage du fond de carte en cours."
        try {
            val legacyCleared = withContext(Dispatchers.IO) {
                listOf("map-responses", "map-tiles", "regional-download-staging").map {
                    java.io.File(getApplication<Application>().cacheDir, it).deleteRecursively()
                }.all { it }
            }
            val result = MapLibreRasterCaching.purge(getApplication<Application>())
            message.value = when {
                legacyCleared && result.contentCleared && result.sdk == MapLibreSdkPurge.ACKNOWLEDGED -> erasedMessage
                result.sdk == MapLibreSdkPurge.PENDING -> "$erasedMessage. Le nettoyage du fond de carte se poursuit."
                else -> incompleteCleanup
            }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) {
            // Data deletion is already committed; cache cleanup cannot turn it into a refusal.
            message.value = incompleteCleanup
        }
    }
}

/** Recette S21+ : « non autorisée » s'affichait alors que seule la localisation du téléphone était coupée. */
internal fun positionIssueFr(app: android.content.Context): String {
    val granted = androidx.core.content.ContextCompat.checkSelfPermission(app, android.Manifest.permission.ACCESS_FINE_LOCATION) ==
        android.content.pm.PackageManager.PERMISSION_GRANTED || androidx.core.content.ContextCompat.checkSelfPermission(app,
        android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
    val systemOn = runCatching { androidx.core.location.LocationManagerCompat.isLocationEnabled(
        app.getSystemService(android.location.LocationManager::class.java)) }.getOrDefault(true)
    return when {
        !granted -> "localisation non autorisée pour l'application"
        !systemOn -> "localisation du téléphone coupée dans les réglages Android"
        else -> "pas encore de position GPS"
    }
}
