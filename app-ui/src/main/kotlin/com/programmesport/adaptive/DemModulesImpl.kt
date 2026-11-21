package com.programmesport.adaptive

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.programmesport.MapBounds
import com.programmesport.MapNetworkPolicy
import com.programmesport.MapTileHttp
import com.programmesport.osmdata.OsmModules
import com.programmesport.osmdata.OsmRegion
import com.programmesport.osmdata.OsmRegionCatalog
import com.programmesport.osmdata.RegionBounds
import com.programmesport.regional.DemModuleDownloader
import com.programmesport.regional.DemModulePlan
import com.programmesport.regional.InstalledDem
import com.programmesport.regional.demSourceFor
import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.util.concurrent.CancellationException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * Le plan de relief d'une région : pyramide Terrarium z0..12 si la région tient dans les limites
 * du module, sinon le niveau de détail le plus fin qui y entre (jusqu'à z8). Aucune région du
 * catalogue ne reste sans plan. Pure : aucune lecture disque, aucun réseau.
 */
internal fun demPlanFor(region: OsmRegion): DemModulePlan? {
    val bounds = RegionBounds.of(region.id) ?: return null
    for (zoom in 12 downTo 8) {
        runCatching { DemModulePlan.plan(bounds, zoom) }.getOrNull()?.let { return it }
    }
    return null
}

/** L'état du relief d'une région, tel que l'écran l'affiche. */
internal sealed class DemModuleState {
    data object NotInstalled : DemModuleState()
    data class Waiting(val reasonFr: String) : DemModuleState()
    /** Téléchargement ; [fraction] de 0 à 1 (tuiles complètes reçues sur le total du plan). */
    data class Downloading(val fraction: Float) : DemModuleState()
    data class Ready(val bytes: Long, val maxZoom: Int) : DemModuleState()
    data class Failed(val reasonFr: String, val retryable: Boolean) : DemModuleState()
}

/** Ce que l'écran « Cartes téléchargées » et la carte commandent du relief. */
internal interface DemModuleControls {
    /** États par identifiant de région ; une région absente est [DemModuleState.NotInstalled]. */
    val states: StateFlow<Map<String, DemModuleState>>
    /** Estimation honnête du module (« environ X Mo »), ou null si la région est trop étendue. */
    fun estimateBytes(region: OsmRegion): Long?
    fun download(regionId: String, wifiOnly: Boolean = true)
    fun pause(regionId: String)
    fun delete(regionId: String)
    /** Octets occupés par les modules de relief publiés et en cours. */
    fun installedBytes(): Long
    /** Budget commun aux cartes et données hors ligne : 25 Go, somme OSM + relief. */
    fun remainingBudgetBytes(osmInstalledBytes: Long): Long =
        (OsmModules.BUDGET_BYTES - osmInstalledBytes - installedBytes()).coerceAtLeast(0)

    /** Module local couvrant toute la vue (même règle que [demSourceFor]), sinon null. */
    fun covering(view: MapBounds): InstalledDem?
}

/**
 * Le module « Relief et 3D » de l'application : archives PMTiles raster dans filesDir/dem
 * (données publiques, hors journal chiffré), téléchargées tuile par tuile par WorkManager
 * (Wi-Fi par défaut, batterie et stockage non faibles, une requête à la fois), en cédant la
 * place quand la carte est à l'écran ([OsmModulesImpl.mapInUse]). Reprise après coupure :
 * les tuiles déjà spoolées ne sont pas retéléchargées. Un seul processus : l'état vit ici.
 */
internal class DemModulesImpl private constructor(
    private val context: Context,
    private val osmInstalledBytes: () -> Long,
    private val workManager: () -> WorkManager?,
) : DemModuleControls {
    val demDirectory get() = File(context.filesDir, "dem")
    val stagingRoot get() = File(demDirectory, "staging")
    val engine = DemModuleDownloader(demDirectory, stagingRoot)
    private val mutable = MutableStateFlow<Map<String, DemModuleState>>(emptyMap())
    override val states: StateFlow<Map<String, DemModuleState>> get() = mutable
    private val installed = MutableStateFlow<List<InstalledDem>>(emptyList())

    fun slug(regionId: String) = regionId.replace('/', '-')
    fun set(regionId: String, state: DemModuleState) = mutable.update { it + (regionId to state) }

    /** Relit les archives publiées ; les états non terminaux sont conservés. */
    fun refresh() {
        val ready = runCatching { engine.installed() }.getOrDefault(emptyList())
        installed.value = ready
        val byRegion = ready.mapNotNull { module -> idBySlug[module.slug]?.let { id -> id to module } }.toMap()
        mutable.update { current -> current.filterValues { it !is DemModuleState.Ready } + byRegion.mapValues { (_, m) ->
            DemModuleState.Ready(m.file.length(), m.maxZoom) } }
    }

    private val planCache = java.util.concurrent.ConcurrentHashMap<String, DemModulePlan?>()
    fun plan(region: OsmRegion): DemModulePlan? = planCache.getOrPut(region.id) { demPlanFor(region) }
    override fun estimateBytes(region: OsmRegion): Long? = plan(region)?.estimatedBytes

    override fun download(regionId: String, wifiOnly: Boolean) {
        val region = OsmRegionCatalog.byId(regionId) ?: return
        val current = states.value[regionId]
        if (current is DemModuleState.Ready || current is DemModuleState.Downloading) return
        val plan = plan(region)
        if (plan == null) {
            set(regionId, DemModuleState.Failed("Région trop étendue pour le relief local.", false)); return
        }
        if (plan.estimatedBytes > remainingBudgetBytes(osmInstalledBytes())) {
            set(regionId, DemModuleState.Failed("Pas assez de place dans le budget de 25 Go : supprime une autre région ou un relief.", false))
            return
        }
        set(regionId, DemModuleState.Waiting(if (wifiOnly) "En attente du Wi-Fi et d'une batterie suffisante." else "En attente d'une batterie suffisante."))
        val constraints = Constraints.Builder().setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true).setRequiresStorageNotLow(true).build()
        val request = OneTimeWorkRequestBuilder<DemModuleWorker>().setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.LINEAR, 2, TimeUnit.MINUTES) // pause « carte utilisée » : reprise rapide, sans délai qui double (recette S21+ E2)
            .setInputData(workDataOf("region" to regionId)).addTag(TAG).build()
        workManager()?.enqueueUniqueWork("$TAG-${slug(regionId)}", ExistingWorkPolicy.KEEP, request)
    }

    override fun pause(regionId: String) {
        workManager()?.cancelUniqueWork("$TAG-${slug(regionId)}")
        if (states.value[regionId] !is DemModuleState.Ready)
            set(regionId, DemModuleState.Waiting("En pause : la partie reçue est gardée."))
    }

    override fun delete(regionId: String) {
        workManager()?.cancelUniqueWork("$TAG-${slug(regionId)}")
        File(stagingRoot, slug(regionId)).deleteRecursively()
        runCatching { engine.delete(slug(regionId)) }
        planCache.remove(regionId)
        refresh()
        mutable.update { it - regionId }
    }

    override fun installedBytes(): Long = runCatching {
        if (!demDirectory.isDirectory) 0L else demDirectory.walkTopDown()
            .filter { it.isFile && !Files.isSymbolicLink(it.toPath()) }.sumOf { it.length() }
    }.getOrDefault(0)

    override fun covering(view: MapBounds): InstalledDem? =
        // Même règle que la fonction pure : le module doit couvrir toute la vue.
        installed.value.firstOrNull { demSourceFor(view, listOf(it)) != null }

    /** URL locale « pmtiles://… » du module couvrant la vue (fonction pure du moteur). */
    fun sourceUrl(view: MapBounds): String? = demSourceFor(view, installed.value)

    private val idBySlug = OsmRegionCatalog.ALL.associate { it.id.replace('/', '-') to it.id }
    // Après idBySlug : refresh() le lit (recette S21+ : NPE au démarrage avec un relief déjà installé).
    init { refresh() }

    companion object {
        const val TAG = "dem-module"
        @Volatile private var instance: DemModulesImpl? = null
        @Volatile private var instanceApp: Context? = null
        // Une instance par application (voir OsmModulesImpl.get) : rien ne passe d'une application Robolectric à la suivante.
        fun get(context: Context): DemModulesImpl = instance?.takeIf { instanceApp === context.applicationContext } ?: synchronized(this) {
            instance?.takeIf { instanceApp === context.applicationContext } ?: create(context,
                { runCatching { OsmModulesImpl.get(context.applicationContext).installedBytes() }.getOrDefault(0L) },
                { runCatching { WorkManager.getInstance(context.applicationContext) }.getOrNull() })
                .also { instance = it; instanceApp = context.applicationContext }
        }

        /** Les tests injectent leurs dépendances ; aucune instance unique n'est imposée. */
        internal fun create(context: Context, osmInstalledBytes: () -> Long = { 0L },
            workManager: () -> WorkManager? = { null }): DemModulesImpl =
            DemModulesImpl(context.applicationContext, osmInstalledBytes, workManager)
    }
}

/** La carte est utilisée : le téléchargement cède la place et reprendra plus tard. */
internal class DemMapPaused : RuntimeException("map in use")

/** Une tuile Terrarium n'est pas arrivée : réessayable, la reprise garde tout. */
internal class DemTileFailed(message: String) : RuntimeException(message)

/** Le travail d'une région : tuiles Terrarium une à une par le transport de tuiles admis,
 * assemblage PMTiles relu en entier, publication atomique. Cède la place à la carte. */
internal class DemModuleWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val modules = DemModulesImpl.get(applicationContext)
        val id = inputData.getString("region") ?: return Result.failure()
        val region = OsmRegionCatalog.byId(id) ?: return Result.failure()
        val plan = modules.plan(region)
        if (plan == null) {
            modules.set(id, DemModuleState.Failed("Région trop étendue pour le relief local.", false))
            return Result.failure()
        }
        modules.set(id, DemModuleState.Downloading(0f))
        val http = MapTileHttp()
        try {
            val module = modules.engine.download(
                plan, modules.slug(id), "Relief ${region.nameFr}", Instant.now(), explicitUserAction = true,
                checkActive = {
                    if (isStopped) throw CancellationException("worker stopped")
                    if (OsmModulesImpl.get(applicationContext).mapInUse) throw DemMapPaused()
                },
                fetch = { tile, limit ->
                    val url = MapNetworkPolicy.TERRAIN_TILES
                        .replace("{z}", tile.z.toString()).replace("{x}", tile.x.toString()).replace("{y}", tile.y.toString())
                    val response = http.response(url)
                    if (response.status != 200 || response.body.isEmpty())
                        throw DemTileFailed("Terrarium a répondu ${response.status} : réessaie plus tard.")
                    if (response.body.size > limit) throw DemTileFailed("Tuile de relief trop volumineuse.")
                    DemModuleDownloader.FetchedTile(response.body, response.downloadedBytes.coerceIn(1, limit))
                },
                onProgress = { done, total -> modules.set(id, DemModuleState.Downloading((done.toFloat() / total).coerceIn(0f, 1f))) },
            )
            modules.refresh()
            modules.set(id, DemModuleState.Ready(module.file.length(), module.maxZoom))
            return Result.success()
        } catch (paused: DemMapPaused) {
            modules.set(id, DemModuleState.Waiting("En pause : la carte est utilisée. La partie reçue est gardée."))
            return Result.retry()
        } catch (interrupted: CancellationException) {
            if (!isStopped) throw interrupted
            modules.set(id, DemModuleState.Waiting("En pause : la partie reçue est gardée."))
            return Result.retry()
        } catch (failed: DemTileFailed) {
            modules.set(id, DemModuleState.Failed(failed.message ?: "Téléchargement interrompu.", true))
            return if (runAttemptCount < 5) Result.retry() else Result.failure()
        } catch (refused: IllegalArgumentException) {
            modules.set(id, DemModuleState.Failed(refused.message ?: "Relief refusé.", false))
            return Result.failure()
        } catch (broken: Exception) {
            modules.set(id, DemModuleState.Failed("Relief interrompu : ${broken.javaClass.simpleName}.", true))
            return if (runAttemptCount < 5) Result.retry() else Result.failure()
        }
    }
}
