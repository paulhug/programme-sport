package com.programmesport.healtharchive
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
/**
 * Archive en mémoire pour le banc desktop : mêmes signatures que data-local (Android/SQLCipher),
 * mêmes règles de fenêtre que les requêtes réelles (début < fin demandée, fin ≥ début demandé).
 * La projection compacte des vues de synthèse est appliquée comme dans Work (HealthBrowseProjection.compact).
 */
class HealthFineReadSession : AutoCloseable { override fun close() {} }
class HealthDataStore(initial: List<VersionedHealthRecord> = emptyList(), private var corr: HealthCorrections = HealthCorrections()) {
    private val records = initial.toMutableList()
    fun add(raw: List<RawHealthRecord>) { raw.forEach { r -> records.removeAll { it.raw.key == r.key }; records += VersionedHealthRecord("rev-${r.key.provider}-${r.key.type}-${r.key.externalId}", r) } }
    fun confirm(id: String, confirmed: Boolean) {}
    private val settings = HashMap<String, String?>()
    fun importMilestones(): Map<HealthImportSource, List<HealthImportRun>> = emptyMap()
    fun pendingImports(source: HealthImportSource): List<PendingHealthImport> = emptyList()
    fun source(revision: String): VersionedHealthRecord? = records.firstOrNull { it.revision == revision }
    fun bounds(): Pair<Instant, Instant>? = if (records.isEmpty()) null else records.minOf { start(it) } to records.maxOf { end(it) }
    fun setting(name: String): String? = settings[name]
    fun setting(name: String, value: String?) { settings[name] = value }
    fun correct(command: HealthCorrection) { corr = HealthCorrections(corr.history + command) }
    fun corrections(): HealthCorrections = corr
    fun prepareDashboardIndex() {}
    fun indexBrowsePage(from: Instant? = null, until: Instant? = null): Boolean = false
    fun overviewRecords(from: Instant, until: Instant, limit: Int = 2000, types: Set<String>? = HealthBrowseProjection.overviewTypes): HealthRecordWindow =
        window(from, until, types, limit) { it.copy(raw = HealthBrowseProjection.compact(it.raw), navigationSummary = true) }
    fun current(from: Instant, until: Instant, limit: Int = 10_000, types: Set<String>? = null, detailWindow: Boolean = false,
                fineReadSession: HealthFineReadSession? = null): HealthRecordWindow = window(from, until, types, limit) { it }
    fun observationDays(from: Instant, until: Instant, zone: ZoneId, types: Set<String> = HealthBrowseProjection.dashboardTypes,
                        checkActive: () -> Unit = {}): List<LocalDate>? = null
    /** Reçus de projection de la base Work U (lecteurs Santé de la branche d'intégration) : changent avec l'archive. */
    fun projectionStamp(from: Instant, until: Instant, types: Set<String>, limit: Int = 20_000): String? = stamp()
    fun streamingProjectionStamp(from: Instant, until: Instant, types: Set<String>, progress: (Long) -> Unit = {}, ceiling: Int = 50_000_000, scopedCorrections: Boolean = false, checkActive: () -> Unit): String? {
        checkActive(); progress(0); return stamp()
    }
    /** Lecture brute réservée aux ajouts de la base d'intégration (stubs-integration), même module au banc. */
    internal fun benchRecords(): List<VersionedHealthRecord> = records
    private fun stamp() = "banc:${records.size}:${records.hashCode()}:${corr.history.size}"
    fun links(parents: Set<RecordKey>? = null): List<HealthSourceLink> = emptyList()
    fun fineReadSession(): HealthFineReadSession = HealthFineReadSession()
    private fun start(r: VersionedHealthRecord) = Instant.parse(r.raw.time.start)
    private fun end(r: VersionedHealthRecord) = Instant.parse(r.raw.time.end ?: r.raw.time.start)
    private fun window(from: Instant, until: Instant, types: Set<String>?, limit: Int, map: (VersionedHealthRecord) -> VersionedHealthRecord): HealthRecordWindow {
        val list = records.filter { (types == null || it.raw.key.type in types) && start(it) < until && (if (start(it) == end(it)) start(it) >= from else end(it) > from) }
            .sortedByDescending { start(it) }
        return HealthRecordWindow(list.take(limit).map(map), list.size > limit)
    }
}
object HealthDataFiles { fun open(context: android.content.Context): HealthDataStore = error("desktop") }
