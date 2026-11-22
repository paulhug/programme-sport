package com.programmesport.adaptive

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.programmesport.OsmPlaces
import com.programmesport.osmdata.GeofabrikDownload
import com.programmesport.osmdata.LocalOsmIndex
import com.programmesport.osmdata.OsmImporter
import com.programmesport.osmdata.OsmModuleState
import com.programmesport.osmdata.OsmModules
import com.programmesport.osmdata.OsmRegion
import com.programmesport.osmdata.OsmRegionCatalog
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * Le module « Données détaillées » de l'application : fichiers dans filesDir/osm (données publiques, hors journal chiffré),
 * travail en arrière-plan par WorkManager (Wi-Fi par défaut, batterie et stockage non faibles), traitement suspendu tant que
 * la carte est à l'écran ([mapInUse]). Un seul processus : l'état vit ici et le travail le met à jour.
 */
internal class OsmModulesImpl private constructor(internal val context: Context) : OsmModules {
    override val catalog: List<OsmRegion> = OsmRegionCatalog.ALL
    private val mutable = MutableStateFlow<Map<String, OsmModuleState>>(emptyMap())
    override val states: StateFlow<Map<String, OsmModuleState>> get() = mutable

    /** Vrai pendant l'usage de la carte : le traitement cède la place et reprend plus tard. */
    @Volatile var mapInUse: Boolean = false
    private val dir get() = File(context.filesDir, "osm").apply { mkdirs() }
    fun partial(id: String) = File(dir, id.replace('/', '_') + ".osm.pbf.part")
    fun database(id: String) = File(dir, id.replace('/', '_') + ".db")
    private val measures = context.getSharedPreferences("osm-modules", Context.MODE_PRIVATE)

    init { refreshReady() }

    private fun refreshReady() {
        val ready = catalog.mapNotNull { r -> database(r.id).takeIf { it.isFile && it.length() > 0 }?.let { f -> r.id to readyState(r.id, f) } }
        mutable.update { current -> current.filterValues { it !is OsmModuleState.Ready } + ready }
    }

    private fun readyState(id: String, file: File): OsmModuleState = runCatching {
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            fun count(t: String) = db.rawQuery("SELECT COUNT(*) FROM $t", null).use { c -> c.moveToFirst(); c.getInt(0) }
            val date = db.rawQuery("SELECT value FROM meta WHERE key='data_date'", null).use { c -> if (c.moveToFirst()) c.getString(0) else null }
            OsmModuleState.Ready(file.length(), date, count("places"), count("paths"), count("routes"))
        }
    }.getOrElse { OsmModuleState.Failed("Base de la région illisible : supprime-la puis télécharge-la de nouveau.", true) }

    fun set(id: String, state: OsmModuleState) = mutable.update { it + (id to state) }
    fun ready(id: String) { set(id, readyState(id, database(id))) }

    override fun download(regionId: String, wifiOnly: Boolean) {
        val region = OsmRegionCatalog.byId(regionId) ?: return
        val current = states.value[regionId]
        if (current is OsmModuleState.Ready || current is OsmModuleState.Downloading || current is OsmModuleState.Processing) return
        if (region.approxDownloadBytes * 2 > remainingBudgetBytes()) {
            set(regionId, OsmModuleState.Failed("Pas assez de place dans le budget de 25 Go : supprime une autre région.", false)); return
        }
        set(regionId, OsmModuleState.Waiting(if (wifiOnly) "En attente du Wi-Fi et d'une batterie suffisante." else "En attente d'une batterie suffisante."))
        val constraints = Constraints.Builder().setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true).setRequiresStorageNotLow(true).build()
        val request = OneTimeWorkRequestBuilder<OsmModuleWorker>().setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.LINEAR, 2, java.util.concurrent.TimeUnit.MINUTES) // reprise rapide après pause (recette S21+ E2)
            .setInputData(workDataOf("region" to regionId)).addTag(TAG).build()
        WorkManager.getInstance(context).enqueueUniqueWork("$TAG-$regionId", ExistingWorkPolicy.KEEP, request)
    }

    override fun pause(regionId: String) {
        WorkManager.getInstance(context).cancelUniqueWork("$TAG-$regionId")
        if (states.value[regionId] !is OsmModuleState.Ready) set(regionId, OsmModuleState.Waiting("En pause : la partie reçue est gardée."))
    }

    override fun delete(regionId: String) {
        WorkManager.getInstance(context).cancelUniqueWork("$TAG-$regionId")
        synchronized(openDatabases) { openDatabases.remove(regionId)?.close() }
        partial(regionId).delete(); database(regionId).delete(); File(database(regionId).path + "-journal").delete()
        mutable.update { it - regionId }
    }

    override fun installedBytes(): Long = dir.listFiles().orEmpty().sumOf { it.length() }

    // --- Lecture par l'IA ---------------------------------------------------------------------------------------------
    private val openDatabases = HashMap<String, SQLiteDatabase>()
    private fun bounds(id: String, db: SQLiteDatabase): OsmPlaces.Box? = db.rawQuery("SELECT MIN(lat), MIN(lon), MAX(lat), MAX(lon) FROM places", null).use { c ->
        if (c.moveToFirst() && !c.isNull(0)) OsmPlaces.Box(c.getDouble(0), c.getDouble(1), c.getDouble(2), c.getDouble(3)) else null }
    private val boxes = HashMap<String, OsmPlaces.Box>()

    val index = LocalOsmIndex {
        synchronized(openDatabases) {
            states.value.filterValues { it is OsmModuleState.Ready }.keys.mapNotNull { id ->
                val db = openDatabases.getOrPut(id) { SQLiteDatabase.openDatabase(database(id).path, null, SQLiteDatabase.OPEN_READONLY) }
                (boxes[id] ?: bounds(id, db)?.also { boxes[id] = it })?.let { db to it }
            }
        }
    }

    /** Lieux d'une catégorie depuis les bases locales, avec la mesure de latence ; null hors couverture. */
    fun localPlaces(category: OsmPlaces.Category, box: OsmPlaces.Box): OsmPlaces.Parse? {
        val started = System.nanoTime()
        return index.places(category, box)?.also { lastQueryMs = (System.nanoTime() - started) / 1_000_000 }
    }
    @Volatile var lastQueryMs: Long? = null

    /** La région du catalogue qui contient ce point, pour proposer son téléchargement. */
    fun regionHint(lat: Double, lon: Double): OsmRegion? = REGION_CENTERS.minByOrNull { (_, c) ->
        val dLat = c.first - lat; val dLon = (c.second - lon) * kotlin.math.cos(Math.toRadians(lat)); dLat * dLat + dLon * dLon
    }?.takeIf { (_, c) -> kotlin.math.abs(c.first - lat) < 3 && kotlin.math.abs(c.second - lon) < 4 }?.first?.let(OsmRegionCatalog::byId)

    /** La ligne de mesure lisible du diagnostic : durée du traitement, taille de la base, latence de la dernière requête. */
    override fun diagnosticFr(regionId: String): String? {
        val ready = states.value[regionId] as? OsmModuleState.Ready ?: return null
        val ms = measures.getLong("processing_ms_$regionId", -1)
        return listOfNotNull(ms.takeIf { it >= 0 }?.let { "Traitement ${it / 1000} s" }, "base ${ready.databaseBytes / 1_000_000} Mo",
            "${ready.places} lieux, ${ready.paths} chemins, ${ready.routes} itinéraires",
            lastQueryMs?.let { "dernière requête de l'IA $it ms" }).joinToString(" · ")
    }
    fun recordProcessing(regionId: String, ms: Long) { measures.edit().putLong("processing_ms_$regionId", ms).apply() }

    companion object {
        const val TAG = "osm-module"
        @Volatile private var instance: OsmModulesImpl? = null
        // Une instance par application : en production il n'y en a qu'une ; sous Robolectric, chaque test a la sienne
        // et ne doit pas hériter du contexte, des fichiers ni de l'état d'un test précédent.
        fun get(context: Context): OsmModulesImpl {
            val app = context.applicationContext
            instance?.takeIf { it.context === app }?.let { return it }
            return synchronized(this) { instance?.takeIf { it.context === app } ?: OsmModulesImpl(app).also { instance = it } }
        }

        /** Centres approximatifs, pour suggérer la bonne région quand une zone n'est pas couverte. */
        private val REGION_CENTERS = listOf(
            "europe/france/alsace" to (48.3 to 7.5), "europe/france/aquitaine" to (44.6 to -0.4), "europe/france/auvergne" to (45.5 to 3.2),
            "europe/france/basse-normandie" to (49.0 to -0.6), "europe/france/bourgogne" to (47.2 to 4.5), "europe/france/bretagne" to (48.2 to -2.9),
            "europe/france/centre" to (47.5 to 1.7), "europe/france/champagne-ardenne" to (48.9 to 4.4), "europe/france/corse" to (42.1 to 9.1),
            "europe/france/franche-comte" to (47.1 to 6.2), "europe/france/haute-normandie" to (49.4 to 1.0), "europe/france/ile-de-france" to (48.7 to 2.5),
            "europe/france/languedoc-roussillon" to (43.6 to 3.4), "europe/france/limousin" to (45.7 to 1.6), "europe/france/lorraine" to (48.8 to 6.2),
            "europe/france/midi-pyrenees" to (43.7 to 1.4), "europe/france/nord-pas-de-calais" to (50.5 to 2.7), "europe/france/pays-de-la-loire" to (47.4 to -0.8),
            "europe/france/picardie" to (49.6 to 2.8), "europe/france/poitou-charentes" to (46.1 to 0.0), "europe/france/provence-alpes-cote-d-azur" to (44.0 to 6.0),
            "europe/france/rhone-alpes" to (45.4 to 5.6), "europe/belgium" to (50.6 to 4.6), "europe/switzerland" to (46.8 to 8.2), "europe/italy" to (42.8 to 12.5),
            "europe/spain" to (40.2 to -3.6), "europe/germany" to (51.1 to 10.4), "europe/luxembourg" to (49.7 to 6.1), "europe/andorra" to (42.5 to 1.5),
        )
    }
}

/** Le travail d'une région : téléchargement (reprise, MD5), puis import en base, cédant la place quand la carte est utilisée. */
internal class OsmModuleWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val modules = OsmModulesImpl.get(applicationContext)
        val id = inputData.getString("region") ?: return Result.failure()
        val region = OsmRegionCatalog.byId(id) ?: return Result.failure()
        val partial = modules.partial(id)
        modules.set(id, OsmModuleState.Downloading(partial.takeIf { it.isFile }?.length() ?: 0, null))
        when (val got = GeofabrikDownload().fetch(region, partial) { done, total -> modules.set(id, OsmModuleState.Downloading(done, total)) }) {
            is GeofabrikDownload.Result.Failed -> {
                modules.set(id, OsmModuleState.Failed(got.reasonFr, got.retryable))
                return if (got.retryable && runAttemptCount < 5) Result.retry() else Result.failure()
            }
            is GeofabrikDownload.Result.Done -> Unit
        }
        if (modules.mapInUse) { modules.set(id, OsmModuleState.Waiting("Traitement repoussé : la carte est utilisée.")); return Result.retry() }
        modules.set(id, OsmModuleState.Processing(0f))
        val target = modules.database(id); val building = File(target.path + ".building").apply { delete() }
        val started = System.currentTimeMillis()
        val db = OsmImporter.open(building)
        val finished = try {
            OsmImporter(db, onProgress = { f -> modules.set(id, OsmModuleState.Processing(f)) }, keepGoing = { !modules.mapInUse && !isStopped })
                .import({ partial.inputStream() }, partial.length())
            !modules.mapInUse && !isStopped
        } catch (e: Exception) {
            modules.set(id, OsmModuleState.Failed("Traitement impossible : ${e.javaClass.simpleName}.", true)); false
        } finally { db.close() }
        if (!finished) { building.delete(); if (modules.states.value[id] !is OsmModuleState.Failed)
            modules.set(id, OsmModuleState.Waiting("Traitement repoussé : la carte est utilisée.")); return Result.retry() }
        if (!building.renameTo(target)) { modules.set(id, OsmModuleState.Failed("Écriture de la base impossible.", true)); return Result.retry() }
        modules.recordProcessing(id, System.currentTimeMillis() - started)
        partial.delete() // le PBF n'est plus utile : seule la base reste, pour tenir dans le budget
        modules.ready(id)
        return Result.success()
    }
}
