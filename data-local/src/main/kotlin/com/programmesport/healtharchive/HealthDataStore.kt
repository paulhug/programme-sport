package com.programmesport.healtharchive

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SimpleSQLiteQuery
import java.time.Instant
import java.util.UUID
import java.util.concurrent.CancellationException
import kotlinx.serialization.json.*

/** SQLCipher in production. Each transaction commits the raw chunks AND its exact resume cursor.
 * Pending reads are never returned by current(). All source revisions remain auditable. */
class HealthDataStore(private val db: SupportSQLiteDatabase) {
    private val mutableChanges = kotlinx.coroutines.flow.MutableStateFlow(0L)
    /** Committed source/correction/restore changes only; derived cache writes do not invalidate readers. */
    val changes: kotlinx.coroutines.flow.StateFlow<Long> = mutableChanges
    private var dashboardProjectionPreview=false
    private val dashboardProjectionStore by lazy {HealthDashboardProjectionStore(db,::source,::corrections)}
    private val mutablePresentationEpoch=kotlinx.coroutines.flow.MutableStateFlow(synchronized(gate) {dashboardProjectionStore.presentationEpoch()})
    /** Destructive committed changes invalidate retained UI facts before ordinary refreshes. */
    val presentationEpoch:kotlinx.coroutines.flow.StateFlow<Long> = mutablePresentationEpoch
    fun projectionBounds():Pair<Instant,Instant>? = synchronized(gate) {dashboardProjectionStore.bounds()}
    /** A compact committed SQLCipher view; this getter never opens archive pages or heads. */
    fun dashboardProjection(from:java.time.LocalDate,through:java.time.LocalDate,zone:java.time.ZoneId):HealthDashboardProjection? =
        synchronized(gate) {dashboardProjectionStore.read(from,through,zone)}
    /** Broad graphs stream committed days without collecting their scalar observations. */
    fun dashboardAggregateProjection(from:java.time.LocalDate,through:java.time.LocalDate,zone:java.time.ZoneId,
        series:HealthSeriesId,checkActive:()->Unit = {}):HealthDashboardProjection? =
        synchronized(gate) {dashboardProjectionStore.readAggregate(from,through,zone,series,checkActive)}
    fun dashboardProjectionGeneration():Long? = synchronized(gate) {dashboardProjectionStore.generation()}
    /** One bounded legacy/rule/zone migration batch, explicitly run by a background reader. */
    fun prepareDashboardProjection(zone:java.time.ZoneId,maxRecords:Int=16,checkActive:()->Unit={}):Boolean = tx {
        require(maxRecords in 1..32)
        // Like the import comparator, retain only the currently authenticated page for
        // this bounded batch. No global plaintext cache or larger page/record quota.
        data class CurrentPage(val id:String,val bytes:Int,val digest:String,val batch:ArchiveBatch)
        var currentPage:CurrentPage?=null
        fun load(revision:String):VersionedHealthRecord? = sql("SELECT pageId,item FROM revisions WHERE id=?",revision).use {row->
            if(!row.moveToFirst())null else {
                val id=row.getString(0);val item=row.getInt(1)
                val expected=sql("SELECT byteCount,digest FROM pages WHERE id=?",id).use {it.moveToFirst();it.getInt(0) to it.getString(1)}
                val retained=currentPage?.takeIf {it.id==id && it.bytes==expected.first && it.digest==expected.second}
                    ?: CurrentPage(id,expected.first,expected.second,page(id)).also {currentPage=it}
                withRevisionInfo(listOf(VersionedHealthRecord(revision,retained.batch.upserts[item]))).single()
            }
        }
        try {browseProjectionWrite {dashboardProjectionStore.backfill(zone,maxRecords,checkActive,::load)}}
        finally {currentPage=null}
    }
    /** Portable restore calls these only for heads it actually admitted, in its existing transaction. */
    internal fun portableHeadAdded(key:RecordKey,revision:String?,deleted:Boolean) =
        browseProjectionWrite {dashboardProjectionStore.head(key,revision,deleted)}
    internal fun finishDashboardProjectionChanges() = browseProjectionWrite {dashboardProjectionStore.finish()}
    private var dashboardPrepared = false
    private var windowIndexPrepared = false
    private var correctionStampCache: Pair<String,Map<String,ByteArray>>? = null
    private val fineSessions=java.util.WeakHashMap<HealthFineReadSession,Unit>()
    /** Platform teardown shares the transaction/read gate; it never clears durable facts. */
    internal fun closeResources(closeDatabase: () -> Unit) = synchronized(gate) {
        fineSessions.keys.toList().forEach { it.close() }; fineSessions.clear(); correctionStampCache=null; receiptMemos.clear()
        try { closeDatabase() } finally { mutableChanges.value += 1 }
    }
    companion object {
        private val gate = Any()
        // Gate-guarded metadata-only offsets shared by stores using the same live database handle.
        private val derivedBrowseChanges = java.util.WeakHashMap<SupportSQLiteDatabase,Long>()
        private val json = Json { encodeDefaults = true }
        private const val CHUNK = 256 * 1024 // below Android CursorWindow limits, including 8 MiB records
        const val MAX_BYTES = 1024L * 1024 * 1024
        const val MAX_PAGES = 100_000
        const val SCHEMA_VERSION = 4
        private const val COVERAGE_PRODUCER_RULE = "source-provenance-application-1"
        private const val COVERAGE_PAGE_UNREADABLE = "COVERAGE_SOURCE_PAGE_UNREADABLE"
        /** Hard stop for one streamed receipt. A lower test ceiling can only refuse sooner. */
        const val STREAMING_STAMP_CEILING = 50_000_000
        private const val STREAMING_STAMP_CHUNK = 1_024
        fun configureDatabase(db: SupportSQLiteDatabase) {
            // Assignment returns a row. execSQL rejects SQLITE_ROW on Android/SQLCipher;
            // Robolectric's legacy SQLite shadow used to conceal this startup failure.
            db.query("PRAGMA secure_delete=ON").use {
                check(it.moveToFirst() && it.getInt(0)==1) { "HEALTH_DATA_SECURE_DELETE_UNAVAILABLE" }
            }
        }
        fun createSchema(db: SupportSQLiteDatabase) {
            listOf(
                "CREATE TABLE imports(id TEXT PRIMARY KEY NOT NULL,payload TEXT NOT NULL)",
                "CREATE TABLE pages(id TEXT PRIMARY KEY NOT NULL,runId TEXT NOT NULL,ordinal INTEGER NOT NULL,task TEXT NOT NULL,nextHash TEXT,byteCount INTEGER NOT NULL,digest TEXT NOT NULL,UNIQUE(runId,ordinal))",
                "CREATE INDEX pages_run ON pages(runId,ordinal)",
                "CREATE INDEX pages_token ON pages(runId,task,nextHash)",
                "CREATE TABLE chunks(pageId TEXT NOT NULL,n INTEGER NOT NULL,body BLOB NOT NULL,PRIMARY KEY(pageId,n))",
                "CREATE TABLE revisions(id TEXT PRIMARY KEY NOT NULL,recordKey TEXT NOT NULL,pageId TEXT NOT NULL,item INTEGER NOT NULL,startSecond INTEGER NOT NULL,endSecond INTEGER NOT NULL,decision TEXT NOT NULL)",
                "CREATE INDEX revisions_time ON revisions(startSecond,endSecond)",
                "CREATE INDEX revisions_key ON revisions(recordKey)",
                "CREATE TABLE heads(recordKey TEXT PRIMARY KEY NOT NULL,revision TEXT,deleted INTEGER NOT NULL,deletedAt TEXT)",
                "CREATE TABLE links(parentKey TEXT NOT NULL,childKey TEXT NOT NULL,rule TEXT NOT NULL,PRIMARY KEY(parentKey,childKey,rule))",
                "CREATE TABLE settings(name TEXT PRIMARY KEY NOT NULL,payload TEXT NOT NULL)",
            ).forEach(db::execSQL)
            upgradeSchema(db,1,SCHEMA_VERSION)
        }
        /** Called inside SQLiteOpenHelper's upgrade transaction. Original pages/heads/keys stay
         * untouched. A failure rolls back the whole schema change and retries on next open. */
        fun upgradeSchema(db: SupportSQLiteDatabase,old: Int,new: Int) {
            require(old in 1..3 && new in 2..4 && old<new) { "HEALTH_DATA_MIGRATION_REQUIRED" }
            if(old<2) {
            db.execSQL("ALTER TABLE imports ADD COLUMN status TEXT NOT NULL DEFAULT 'LEGACY'")
            db.execSQL("CREATE INDEX imports_status ON imports(status)")
            db.execSQL("ALTER TABLE revisions ADD COLUMN type TEXT NOT NULL DEFAULT 'UNKNOWN'")
            db.query("SELECT id,recordKey FROM revisions").use { c->while(c.moveToNext()) {
                val k=json.decodeFromString(RecordKey.serializer(),c.getString(1))
                db.execSQL("UPDATE revisions SET type=? WHERE id=?",arrayOf<Any?>(k.type,c.getString(0)))
            } }
            db.execSQL("CREATE INDEX revisions_type_time ON revisions(type,startSecond,endSecond)")
            db.query("SELECT id,payload FROM imports").use { c->while(c.moveToNext()) {
                val run=json.decodeFromString(HealthImportRun.serializer(),c.getString(1))
                db.execSQL("UPDATE imports SET status=? WHERE id=?",arrayOf<Any?>(run.status.name,c.getString(0)))
            } }
            db.execSQL("CREATE TABLE pending_keys(runId TEXT NOT NULL,recordKey TEXT NOT NULL,PRIMARY KEY(runId,recordKey))")
            db.execSQL("CREATE TABLE derivations(id TEXT PRIMARY KEY NOT NULL,scope TEXT NOT NULL,created TEXT NOT NULL,payload TEXT NOT NULL)")
            db.execSQL("CREATE INDEX derivations_scope ON derivations(scope,created)")
            val size=db.query("SELECT COALESCE(SUM(byteCount),0) FROM pages").use { it.moveToFirst();it.getLong(0) }
            db.execSQL("INSERT OR REPLACE INTO settings VALUES('raw_bytes',?)",arrayOf<Any?>(size.toString()))
            }
            if(old<3 && new>=3) {
                // Derived projection lives in SQLCipher too. No raw rewrite and no huge decode
                // in onUpgrade: resumable, bounded backfill runs from the browsing IO boundary.
                db.execSQL("CREATE TABLE browse_records(revision TEXT PRIMARY KEY NOT NULL,payload TEXT,problem TEXT)")
                db.execSQL("CREATE TABLE browse_pages(pageId TEXT PRIMARY KEY NOT NULL,rule TEXT NOT NULL)")
                db.execSQL("CREATE TABLE browse_pending(pageId TEXT PRIMARY KEY NOT NULL)")
                db.execSQL("CREATE INDEX revisions_page ON revisions(pageId,item)")
                db.execSQL("INSERT INTO browse_pending SELECT DISTINCT pageId FROM revisions WHERE type IN ('ExerciseType','ExerciseSessionRecord','SleepType','SleepSessionRecord','DistanceRecord','ActiveCaloriesBurnedRecord','RestingHeartRateRecord')")
            }
            if(old<4 && new>=4) {
                // Provenance metadata is a reconstructible encrypted cache, not a source rewrite.
                // Backfill runs one bounded source page at a time from the coverage IO boundary.
                db.execSQL("CREATE TABLE coverage_producers(revision TEXT PRIMARY KEY NOT NULL,application TEXT,rule TEXT NOT NULL,problem TEXT)")
                db.execSQL("CREATE INDEX coverage_application ON coverage_producers(application,revision)")
            }
        }
    }
    // Historical schema tests can still exercise v2/v3 imports; production opens the current version.
    private val hasBrowseIndex by lazy { sql("SELECT 1 FROM sqlite_master WHERE type='table' AND name='browse_pending'").use { it.moveToFirst() } }
    private val hasCoverageIndex by lazy { sql("SELECT 1 FROM sqlite_master WHERE type='table' AND name='coverage_producers'").use { it.moveToFirst() } }
    private fun indexCoverageProducer(revision: String, raw: RawHealthRecord) {
        if(!hasCoverageIndex)return
        val application = raw.provenance.application?.takeIf { it.isNotBlank() }
        val oversized = application != null && application.toByteArray().size > 4096
        db.execSQL("INSERT OR REPLACE INTO coverage_producers VALUES(?,?,?,?)", arrayOf<Any?>(revision,
            if(oversized)null else application,COVERAGE_PRODUCER_RULE,if(oversized)"COVERAGE_APPLICATION_LIMIT" else null))
    }
    private fun enqueueBrowse(runId: String) {
        val types = HealthBrowseProjection.summaryTypes
        if (hasBrowseIndex) db.execSQL("INSERT OR IGNORE INTO browse_pending SELECT DISTINCT r.pageId FROM revisions r JOIN pages p ON p.id=r.pageId LEFT JOIN browse_pages b ON b.pageId=r.pageId WHERE p.runId=? AND (b.rule IS NULL OR b.rule<>?) AND r.type IN (${types.joinToString(",") { "?" }})",
            (listOf<Any?>(runId, HealthBrowseProjection.VERSION) + types).toTypedArray())
    }
    private fun key(k: RecordKey) = json.encodeToString(RecordKey.serializer(), k)
    private fun runText(r: HealthImportRun) = json.encodeToString(HealthImportRun.serializer(), r)
    private fun sql(s: String, vararg args: Any?) = db.query(SimpleSQLiteQuery(s,args))
    /** Reconstructible physical index, no logical schema/version or source change. Recent
     * windows must not walk every older start time. First creation is atomic and runs at
     * the existing IO boundary; failure propagates and leaves preparation retryable. */
    private fun prepareWindowIndex() {
        if (!windowIndexPrepared) {
            db.execSQL("CREATE INDEX IF NOT EXISTS revisions_type_end_time ON revisions(type,endSecond,startSecond)")
            windowIndexPrepared = true
        }
    }
    private fun save(r: HealthImportRun) { val encoded=runText(r);check(encoded.toByteArray().size<=1_500_000) { "HEALTH_IMPORT_TASK_LIMIT" };db.execSQL("INSERT OR REPLACE INTO imports(id,payload,status) VALUES(?,?,?)", arrayOf<Any?>(r.id,encoded,r.status.name)) }
    private fun <T> tx(commit: Boolean = true, notifyReaders: Boolean = false, block: () -> T): T = synchronized(gate) {
        db.beginTransaction()
        try { block().also { if(commit) db.setTransactionSuccessful() } } finally { db.endTransaction() }
            .also { if(commit && !db.inTransaction()) {
                mutablePresentationEpoch.value=dashboardProjectionStore.presentationEpoch()
                if(notifyReaders)mutableChanges.value += 1
            } }
    }
    private fun <T> importTx(stage: HealthImportStage,block: ()->T): T =
        try { tx(block=block) } catch(t: Throwable) { throw healthStorageFailure(t,stage) }
    /** Portable restore validation and merge use the same encrypted transaction as imports. */
    internal fun <T> portableTransaction(commit:Boolean,block:(SupportSQLiteDatabase)->T):T = tx(commit, notifyReaders=true) {
        val before=dashboardProjectionPreview;dashboardProjectionPreview=before || !commit
        try {block(db).also {if(commit) {
            invalidateHealthConnectDailyTotals()
            browseProjectionWrite {dashboardProjectionStore.invalidatePresentation()}
        }}}
        finally {dashboardProjectionPreview=before}
    }
    internal fun portablePage(id:String):ArchiveBatch = page(id)
    internal fun finishPortableRun(id:String) {
        val run=requireNotNull(run(id));check(run.status==HealthImportStatus.REVIEW)
        save(run.copy(status=HealthImportStatus.CONFIRMED,report=HealthImportReport(run.records,run.records,0,0,0,0,0)))
        db.execSQL("DELETE FROM pending_keys WHERE runId=?",arrayOf<Any?>(id))
        enqueueBrowse(id)
    }
    fun run(id: String): HealthImportRun? = synchronized(gate) {
        sql("SELECT payload FROM imports WHERE id=?",id).use { if(it.moveToFirst()) json.decodeFromString(HealthImportRun.serializer(),it.getString(0)) else null }
    }
    /** Métadonnées des tâches réellement à l'origine d'un lot borné de révisions.
     * Aucune page source/chunk décodée, aucun scan de runs limité aux 100 plus récents.
     * Une portée absente reste inconnue ; elle n'atteste jamais une période lue. */
    fun readingScopes(revisions: List<String>): Map<String, HealthImportReadingScope> = synchronized(gate) {
        require(revisions.size <= 256)
        if (revisions.isEmpty()) return@synchronized emptyMap()
        data class Origin(val revision: String, val run: String, val task: String, val key: RecordKey)
        val origins = sql("SELECT r.id,p.runId,p.task,r.recordKey FROM revisions r JOIN pages p ON p.id=r.pageId WHERE r.id IN (" +
            revisions.joinToString(",") { "?" } + ")", *revisions.toTypedArray()).use { c ->
            buildList { while(c.moveToNext()) add(Origin(c.getString(0),c.getString(1),c.getString(2),
                json.decodeFromString(RecordKey.serializer(),c.getString(3)))) }
        }
        buildMap {
            // Une seule enveloppe d'import décodée à la fois, pas une copie des pages ni une liste de gros runs.
            for ((runId, rows) in origins.groupBy { it.run }) {
                val imported = run(runId) ?: continue
                for (row in rows) HealthImportReadingScopes.of(imported,row.task,row.key)?.let { put(row.revision,it) }
            }
        }
    }
    /** Vue atomique de quelques réglages existants ; aucune écriture ou nouvelle structure persistée. */
    fun settingsSnapshot(names: Set<String>): Map<String,String> = synchronized(gate) {
        require(names.size in 1..32)
        sql("SELECT name,payload FROM settings WHERE name IN (" + names.joinToString(",") { "?" } + ")",
            *names.toTypedArray()).use { c -> buildMap { while(c.moveToNext())put(c.getString(0),c.getString(1)) } }
    }
    fun runs(): List<HealthImportRun> = synchronized(gate) {
        sql("SELECT payload,status FROM imports ORDER BY rowid DESC LIMIT 100").use { c -> buildList { while(c.moveToNext()) {
            // Unreadable pending rows are exposed by pendingImports, not allowed to hide history.
            try { add(json.decodeFromString(HealthImportRun.serializer(),c.getString(0))) }
            catch(t: IllegalArgumentException) { if(c.getString(1)=="CONFIRMED")throw t }
        } } }
    }
    /** First attempt and last confirmed run for each channel, without the history UI's
     * 100-row cutoff. Reads import metadata only; never decodes raw health pages. */
    fun importMilestones(): Map<HealthImportSource,List<HealthImportRun>> = synchronized(gate) {
        val selected=mutableMapOf<HealthImportSource,MutableList<HealthImportRun>>()
        sql("SELECT payload,status FROM imports ORDER BY rowid DESC").use { c->while(c.moveToNext()) {
            val run=try { json.decodeFromString(HealthImportRun.serializer(),c.getString(0)) }
                catch(t:IllegalArgumentException) {
                    if(c.getString(1)=="CONFIRMED")throw t // never describe unreadable confirmed history as empty
                    continue // damaged staging remains visible through pendingImports
                }
            val source=HealthImportIdentity.source(run)
            if(source !in setOf(HealthImportSource.SAMSUNG_DIRECT,HealthImportSource.HEALTH_CONNECT))continue
            val rows=selected.getOrPut(source) { mutableListOf() }
            if(rows.isEmpty() || run.status==HealthImportStatus.CONFIRMED && rows.none { it.status==HealthImportStatus.CONFIRMED })rows.add(run)
            if(selected.size==2 && selected.values.all { rowsForSource->rowsForSource.any { it.status==HealthImportStatus.CONFIRMED } })break
        } }
        selected
    }
    private fun pending(id: String,payload: String,status: String): PendingHealthImport {
        val objectValue=try { Json.parseToJsonElement(payload) as? JsonObject } catch(_: IllegalArgumentException) { null }
        val request=objectValue?.get("request") as? JsonObject ?: JsonObject(emptyMap())
        val declared=(objectValue?.get("source") as? JsonPrimitive)?.contentOrNull?.let { value->HealthImportSource.entries.firstOrNull { it.name==value } } ?: HealthImportSource.UNKNOWN
        val specs=(objectValue?.get("tasks") as? JsonArray)?.mapNotNull { (it as? JsonObject)?.get("spec") as? JsonObject }.orEmpty()
        val source=HealthImportIdentity.source(request,declared,specs)
        val decoded=try { json.decodeFromString(HealthImportRun.serializer(),payload) } catch(_: IllegalArgumentException) { null }
        val pages=sql("SELECT COUNT(*) FROM pages WHERE runId=?",id).use { it.moveToFirst();it.getInt(0) }
        val valid=decoded?.takeIf { it.id==id && it.status.name==status && it.pages==pages && it.records>=0 && it.deletions>=0 &&
            it.tasks.isNotEmpty() && it.tasks.map { t->t.id }.distinct().size==it.tasks.size &&
            it.tasks.all { t->t.validResult && (t.cursor?.let { cursor->cursor.generation==id } ?: true) } &&
            (it.firstTaskId==null || it.tasks.any { t->t.id==it.firstTaskId }) &&
            (it.diagnostic==null || it.tasks.any { t->t.id==it.diagnostic?.taskId }) &&
            (it.status!=HealthImportStatus.REVIEW || it.tasks.all { t->t.settled }) }
        return PendingHealthImport(id,source,request,valid,status,pages,if(valid==null)"INVALID_PENDING_IMPORT" else null)
    }
    /** Source filtering happens before the display bound. A foreign run cannot occupy the slot,
     * exhaust another channel's limit or break its decoding. Unknown rows are reported separately. */
    fun pendingImports(source: HealthImportSource): List<PendingHealthImport> = synchronized(gate) {
        sql("SELECT id,payload,status FROM imports WHERE status NOT IN ('CONFIRMED','CANCELLED') ORDER BY rowid ASC").use { c->buildList {
            while(c.moveToNext() && size<100) {
                val item=pending(c.getString(0),c.getString(1),c.getString(2))
                if(item.source==source)add(item)
            }
        } }
    }
    fun pendingRuns(): List<HealthImportRun> = synchronized(gate) {
        sql("SELECT payload FROM imports WHERE status IN ('READING','PAUSED','REVIEW') ORDER BY rowid DESC LIMIT 101").use { c->
            buildList { while(c.moveToNext())add(json.decodeFromString(HealthImportRun.serializer(),c.getString(0))) }.also { check(it.size<=100) { "HEALTH_PENDING_IMPORT_LIMIT" } }
        }
    }
    /** Dedicated Samsung ownership; a Health Connect ticket never authorizes this channel. */
    fun compareSamsungManualTicket(expected:String?, replacement:String?):Boolean = tx(notifyReaders=true) {
        if(setting("samsung_manual_import_job")!=expected)return@tx false
        setting("samsung_manual_import_job",replacement);true
    }
    private fun samsungOwner(expected:String,runId:String?=null):JsonObject {
        check(setting("samsung_manual_import_job")==expected) { "HEALTH_MANUAL_IMPORT_RETIRED" }
        val owner=json.parseToJsonElement(expected).jsonObject
        check(owner["version"]?.jsonPrimitive?.intOrNull==1 && owner["source"]?.jsonPrimitive?.content=="SAMSUNG_DIRECT")
        check(owner["token"]?.jsonPrimitive?.content?.matches(Regex("[a-f0-9]{32}"))==true &&
            owner["phase"]?.jsonPrimitive?.content=="RUNNING" &&
            (runId==null || owner["runId"]?.jsonPrimitive?.content==runId)) { "HEALTH_MANUAL_IMPORT_RETIRED" }
        return owner
    }
    fun reviveSamsungManualRun(id:String,expected:String) = tx(notifyReaders=true) {
        val owner=samsungOwner(expected,id)
        check(id in owner.getValue("runIds").jsonArray.map {it.jsonPrimitive.content})
        val value=requireNotNull(run(id))
        check(value.status==HealthImportStatus.CANCELLED && value.tasks.isNotEmpty() &&
            HealthImportIdentity.source(value)==HealthImportSource.SAMSUNG_DIRECT)
        save(value.copy(status=HealthImportStatus.PAUSED))
    }
    /** Recovery must find an owned window even after more than 100 earlier failed windows. */
    fun samsungManualWindow(token:String,from:String,until:String):HealthImportRun? = synchronized(gate) {
        require(token.matches(Regex("[a-f0-9]{32}")))
        var found:HealthImportRun?=null
        sql("SELECT payload FROM imports WHERE status NOT IN ('CONFIRMED','CANCELLED')").use {c->while(c.moveToNext()) {
            val value=json.decodeFromString(HealthImportRun.serializer(),c.getString(0))
            if(HealthImportIdentity.source(value)==HealthImportSource.SAMSUNG_DIRECT &&
                value.request["samsungManualToken"]?.jsonPrimitive?.content==token &&
                value.request["from"]?.jsonPrimitive?.content==from && value.request["until"]?.jsonPrimitive?.content==until) {
                check(found==null) { "HEALTH_IMPORT_ALREADY_PENDING" };found=value
            }
        }}
        found
    }
    fun samsungTaskFamily(task:HealthImportTask):String {
        val kind=task.spec["kind"]?.jsonPrimitive?.content.orEmpty()
        val parent=task.parent
        if(parent!=null) {
            check(parent.provider=="samsung_direct" && parent.type=="SleepType" && kind=="ASSOCIATED_SLEEP" &&
                task.spec["child"]?.jsonPrimitive?.content in setOf("BLOOD_OXYGEN","SKIN_TEMPERATURE")) { "HEALTH_IMPORT_SOURCE_MISMATCH" }
            return "RECORD:SLEEP"
        }
        check(kind.matches(Regex("(RECORD|CHANGES|TOTAL):[A-Z0-9_]+"))) { "HEALTH_IMPORT_SOURCE_MISMATCH" }
        return if(kind.startsWith("CHANGES:"))"RECORD:"+kind.substringAfter(':') else kind
    }
    /** Retiring scheduling preserves all source pages and every already-admitted revision. */
    fun retireSamsungManualRuns(expected:String) = tx(notifyReaders=true) {
        check(setting("samsung_manual_import_job")==expected) { "HEALTH_MANUAL_IMPORT_RETIRED" }
        val owner=json.parseToJsonElement(expected).jsonObject
        check(owner["phase"]?.jsonPrimitive?.content in setOf("CANCELLED","FAILED","SUCCEEDED"))
        val token=owner.getValue("token").jsonPrimitive.content
        val ids=(owner["runIds"] as? JsonArray).orEmpty().map {it.jsonPrimitive.content}.toSet()
        val rows=sql("SELECT id FROM imports WHERE status NOT IN ('CONFIRMED','CANCELLED')").use {c->buildList {
            while(c.moveToNext())add(c.getString(0))
        }}
        rows.forEach {id->
            val value=requireNotNull(run(id))
            if(HealthImportIdentity.source(value)==HealthImportSource.SAMSUNG_DIRECT &&
                (id in ids || value.request["samsungManualToken"]?.jsonPrimitive?.content==token))
                save(value.copy(status=HealthImportStatus.CANCELLED))
        }
    }
    fun begin(request: JsonObject, tasks: List<HealthImportTask>, now: Instant = Instant.now(), source: HealthImportSource = HealthImportSource.UNKNOWN, recentRefresh: Boolean = false, samsungTicket:String?=null): HealthImportRun = tx {
        require(tasks.isNotEmpty() && tasks.size <= 50_000 && tasks.map { it.id }.distinct().size == tasks.size)
        require(tasks.all { it.cursor == null && it.result==HealthTaskResult.PENDING })
        if(source!=HealthImportSource.UNKNOWN) {
            require(HealthImportIdentity.source(request,source,tasks.map { it.spec })==source) { "HEALTH_IMPORT_SOURCE_MISMATCH" }
            val pending = pendingImports(source)
            val samsungOwned=if(samsungTicket==null)false else {
                check(source==HealthImportSource.SAMSUNG_DIRECT)
                val owner=samsungOwner(samsungTicket)
                val selection=owner.getValue("choice").jsonObject
                val token=owner.getValue("token").jsonPrimitive.content
                check(request["samsungManualToken"]?.jsonPrimitive?.content==token &&
                    request["automatic"]?.jsonPrimitive?.booleanOrNull==false && request["zone"]==selection["zone"] &&
                    request["route"]==selection["route"] && request["families"]==selection["families"])
                val first=java.time.LocalDate.parse(request.getValue("from").jsonPrimitive.content)
                val last=java.time.LocalDate.parse(request.getValue("until").jsonPrimitive.content)
                check(first>=java.time.LocalDate.parse(selection.getValue("from").jsonPrimitive.content) &&
                    last<=java.time.LocalDate.parse(selection.getValue("until").jsonPrimitive.content) &&
                    java.time.temporal.ChronoUnit.DAYS.between(first,last) in 1..28)
                val ids=(owner["runIds"] as? JsonArray).orEmpty().map {it.jsonPrimitive.content}.toSet()
                pending.all {it.run?.let {r->r.id in ids || r.request["samsungManualToken"]?.jsonPrimitive?.content==token}==true}
            }
            check(pending.isEmpty() || samsungOwned || recentRefresh && pending.all { it.run?.let { run -> HealthRecentRead.allowed(run, request, now) } == true }) { "HEALTH_IMPORT_ALREADY_PENDING" }
            val tokensInUse = source == HealthImportSource.HEALTH_CONNECT && pending.any { item -> item.run?.let { run ->
                (run.request["hcExpected"] as? JsonObject)?.isNotEmpty() == true || run.tasks.any { it.spec["mode"]?.jsonPrimitive?.content == "changes" }
            } == true }
            if (recentRefresh && tokensInUse) require(tasks.none { it.spec["mode"]?.jsonPrimitive?.content == "changes" })

        }
        HealthImportRun(UUID.randomUUID().toString().replace("-",""),request,tasks.map { it.copy(records=0,deletions=0) },now.toString(),source=source).also(::save)
    }
    fun pause(id: String, code: String? = null) = tx {
        val r=requireNotNull(run(id))
        if(r.status == HealthImportStatus.READING || r.status == HealthImportStatus.PAUSED) {
            require(code == null || code.matches(Regex("[A-Z_]{1,80}"))) // codes only, never SDK messages
            save(r.copy(status=HealthImportStatus.PAUSED,errorCodes=(r.errorCodes + listOfNotNull(code)).takeLast(100)))
        }
    }
    /** A previously refused family has no source pages or reserved token. Admit its real
     * reservation and checkpoint together before its first snapshot, without touching others. */
    fun reserveHealthConnectRetry(id: String, type: String, expectedBefore: String?, reserved: String): HealthImportRun = tx {
        require(reserved.isNotBlank())
        val r = requireNotNull(run(id))
        check(r.status == HealthImportStatus.READING && HealthImportIdentity.source(r) == HealthImportSource.HEALTH_CONNECT)
        val family = r.tasks.filter { it.spec["type"]?.jsonPrimitive?.content == type }
        check(family.isNotEmpty() && family.all { it.cursor == null && it.result == HealthTaskResult.PENDING && it.spec["mode"]?.jsonPrimitive?.content == "snapshot" })
        val expected = requireNotNull(r.request["hcExpected"] as? JsonObject)
        check(type !in expected && r.tasks.size < 50_000)
        check(pendingImports(HealthImportSource.HEALTH_CONNECT).filter { it.id != id }.none { item -> item.run?.let { other ->
            (other.request["hcExpected"] as? JsonObject)?.isNotEmpty() == true || other.tasks.any { it.spec["mode"]?.jsonPrimitive?.content == "changes" }
        } == true }) { "HEALTH_IMPORT_ALREADY_PENDING" }
        val before = setting(hcCheckpointName(type))
        check(before == expectedBefore) { "HEALTH_CHANGE_CHECKPOINT_CONFLICT" }
        val reset = r.request["historyGapAcknowledged"]?.jsonPrimitive?.booleanOrNull == true
        val task = HealthImportTask("hc.$type.changes", buildJsonObject {
            put("channel", "health_connect"); put("type", type); put("mode", "changes")
            put("token", if (reset) reserved else before ?: reserved)
        }, records = 0, deletions = 0)
        r.copy(request = JsonObject(r.request + ("hcExpected" to JsonObject(expected + (type to (before?.let(::JsonPrimitive) ?: JsonNull))))),
            tasks = r.tasks + task).also(::save)
    }
    /** Old HC plans can contain thousands of untouched 28-day descriptors. Collapse only
     * their contiguous unread queries; immutable source pages and started task identities win. */
    fun compactUnstartedHealthConnectSnapshots(id:String,expectedTicket:String,checkActive:()->Unit={}):HealthImportRun = tx {
        checkActive()
        check(setting("hc_manual_import_job")==expectedTicket) {"HEALTH_MANUAL_IMPORT_RETIRED"}
        val owner=json.parseToJsonElement(expectedTicket).jsonObject
        check(owner["runId"]?.jsonPrimitive?.content==id && owner["phase"]?.jsonPrimitive?.content=="RUNNING") {"HEALTH_MANUAL_IMPORT_RETIRED"}
        val run=requireNotNull(run(id))
        check(HealthImportIdentity.source(run)==HealthImportSource.HEALTH_CONNECT && run.request["hcExpected"] is JsonObject) {"HEALTH_IMPORT_SOURCE_MISMATCH"}
        check(run.status in setOf(HealthImportStatus.READING,HealthImportStatus.PAUSED,HealthImportStatus.REVIEW,HealthImportStatus.CONFIRMED)) {"HEALTH_IMPORT_NOT_PENDING"}
        if(run.status==HealthImportStatus.CONFIRMED)return@tx run
        val choice=run.request.getValue("hcChoice").jsonObject
        val from=java.time.LocalDate.parse(choice.getValue("from").jsonPrimitive.content)
        val until=java.time.LocalDate.parse(choice.getValue("until").jsonPrimitive.content)
        if(java.time.temporal.ChronoUnit.DAYS.between(from,until)<=366)return@tx run
        val types=choice.getValue("types").jsonArray.map {it.jsonPrimitive.content}.toSet()
        val admitted=(run.request["hcCommittedFamilies"] as? JsonObject)?.keys.orEmpty()
        val retained=sql("SELECT DISTINCT task FROM pages WHERE runId=?",id).use {c->buildSet {
            while(c.moveToNext())add(c.getString(0))
        }} + listOfNotNull(run.firstTaskId,run.diagnostic?.taskId)
        fun untouched(task:HealthImportTask):Boolean {
            if(task.result!=HealthTaskResult.PENDING || task.cursor!=null || task.parent!=null || task.id in retained ||
                task.requests!=0 || task.responses!=0 || task.diagnostic!=null ||
                task.records?.let {it!=0}==true || task.deletions?.let {it!=0}==true)return false
            val spec=task.spec
            val type=spec["type"]?.jsonPrimitive?.content
            if(spec["channel"]?.jsonPrimitive?.content!="health_connect" || spec["mode"]?.jsonPrimitive?.content!="snapshot" ||
                type !in types || type in admitted)return false
            return try {Instant.parse(spec.getValue("from").jsonPrimitive.content)<Instant.parse(spec.getValue("until").jsonPrimitive.content)}
            catch(_:java.time.DateTimeException) {false}
        }
        val shortWindowTypes=setOf("StepsRecord","DistanceRecord","ActiveCaloriesBurnedRecord")
        val existingIds=run.tasks.map {it.id}.toSet()
        val expanded=run.tasks.flatMap {task->
            if(!untouched(task) || task.spec["type"]?.jsonPrimitive?.content !in shortWindowTypes) listOf(task)
            else {
                val a=Instant.parse(task.spec.getValue("from").jsonPrimitive.content)
                val b=Instant.parse(task.spec.getValue("until").jsonPrimitive.content)
                if(java.time.Duration.between(a,b)<=java.time.Duration.ofDays(28)) listOf(task)
                else buildList {
                    var start=a
                    var index=0
                    while(start<b) {
                        checkActive()
                        val end=minOf(start.plus(java.time.Duration.ofDays(28)),b)
                        val splitId=if(index==0)task.id else "${task.id}.window.$index"
                        check(index==0 || splitId !in existingIds) {"HEALTH_IMPORT_TASK_CONFLICT"}
                        add(task.copy(id=splitId,spec=JsonObject(task.spec+mapOf(
                            "from" to JsonPrimitive(start.toString()),"until" to JsonPrimitive(end.toString())))))
                        start=end;index++
                    }
                }
            }
        }
        val compact=ArrayList<HealthImportTask>(expanded.size)
        for(task in expanded) {
            checkActive()
            val previous=compact.lastOrNull()
            val adjacent=task.spec["type"]?.jsonPrimitive?.content !in shortWindowTypes &&
                previous!=null && untouched(previous) && untouched(task) &&
                JsonObject(previous.spec-setOf("from","until"))==JsonObject(task.spec-setOf("from","until")) &&
                Instant.parse(previous.spec.getValue("until").jsonPrimitive.content)==Instant.parse(task.spec.getValue("from").jsonPrimitive.content)
            if(adjacent) {
                val first=requireNotNull(previous)
                compact[compact.lastIndex]=first.copy(spec=JsonObject(first.spec+("until" to task.spec.getValue("until"))))
            } else compact.add(task)
        }
        checkActive()
        check(setting("hc_manual_import_job")==expectedTicket) {"HEALTH_MANUAL_IMPORT_RETIRED"}
        if(compact==run.tasks)run else run.copy(tasks=compact).also(::save)
    }
    fun resume(id: String,retryFailed: Boolean=false,retryTypes: Set<String>?=null,retryTaskIds:Set<String>?=null) = tx {
        val r=requireNotNull(run(id));require(r.status in setOf(HealthImportStatus.READING,HealthImportStatus.PAUSED,HealthImportStatus.REVIEW))
        require(r.tasks.isNotEmpty()) { "HEALTH_IMPORT_INVALID" }
        require(r.status!=HealthImportStatus.REVIEW || r.tasks.all { it.settled }) { "HEALTH_IMPORT_INVALID" }
        val tasks=if(retryFailed)r.tasks.map { if(it.failed && (if(retryTaskIds!=null)it.id in retryTaskIds else retryTypes==null || it.spec["type"]?.jsonPrimitive?.content in retryTypes))it.copy(result=HealthTaskResult.PENDING) else it } else r.tasks
        save(r.copy(tasks=tasks,status=if(tasks.all { it.settled })HealthImportStatus.REVIEW else HealthImportStatus.READING,
            finishedAt=if(tasks.all { it.settled })r.finishedAt else null))
    }
    /** Persist the exact task before its first SDK call, including attempts with zero pages. */
    fun startTask(id: String,taskId: String): HealthImportRun = importTx(HealthImportStage.STORAGE_CURSOR) {
        val r=requireNotNull(run(id));check(r.status==HealthImportStatus.READING)
        val task=r.tasks.single { it.id==taskId };check(!task.settled)
        r.copy(firstTaskId=r.firstTaskId ?: taskId,
            diagnostic=HealthTaskDiagnostic(taskId,(task.cursor?.page ?: 0)+1)).also(::save)
    }
    fun failTask(id: String,diagnostic: HealthTaskDiagnostic): HealthImportRun = importTx(HealthImportStage.STORAGE_CURSOR) {
        val r=requireNotNull(run(id));check(r.status==HealthImportStatus.READING)
        val fault=requireNotNull(diagnostic.fault)
        val task=r.tasks.single { it.id==diagnostic.taskId };check(!task.settled)
        require(diagnostic.page==(task.cursor?.page ?: 0)+1)
        val tasks=r.tasks.map { if(it.id==task.id)it.copy(result=fault.result,diagnostic=diagnostic,
            requests=it.requests+if(diagnostic.requestStarted)1 else 0,
            responses=it.responses+if(diagnostic.responseReceived)1 else 0) else it }
        val done=tasks.all { it.settled }
        r.copy(tasks=tasks,diagnostic=diagnostic,errorCodes=(r.errorCodes+fault.code.name).takeLast(100),
            status=if(fault.stopImport)HealthImportStatus.PAUSED else if(done)HealthImportStatus.REVIEW else HealthImportStatus.READING,
            finishedAt=if(done && !fault.stopImport)Instant.now().toString() else null).also(::save)
    }
    fun append(id: String, taskId: String, batch: ArchiveBatch, extraTasks: List<HealthImportTask> = emptyList(),
        pageDiagnostic: HealthTaskDiagnostic? = null): HealthImportRun {
        var stage=HealthImportStage.STORAGE_APPEND
        try { return tx {
        val r=requireNotNull(run(id)); check(r.status==HealthImportStatus.READING)
        val task=r.tasks.single { it.id==taskId }
        check(!task.settled)
        stage=HealthImportStage.PAGE_VALIDATION
        val ownsCursor = batch.before.generation==id && batch.requestContext==task.spec &&
            if(task.cursor==null) batch.before.page==0L && batch.before.token==null else batch.before==task.cursor
        if (!ownsCursor) throw HealthImportFailure(HealthImportFault(HealthImportCode.HEALTH_IMPORT_STATE_ERROR,
            stage, HealthFailureReason.INVALID_ARGUMENT, HealthTaskResult.LOCAL_ERROR, stopImport = true))
        stage=HealthImportStage.PAGE_VALIDATION;ArchiveLimits.batch(batch)
        stage=HealthImportStage.PAGE_ENCODING
        val bytes=ArchiveCodec.encode(batch)
        try {
        stage=HealthImportStage.STORAGE_QUOTA
        check(r.pages<MAX_PAGES) { "HEALTH_IMPORT_PAGE_LIMIT" }
        val used=requireNotNull(setting("raw_bytes")).toLong()
        check(used+bytes.size<=MAX_BYTES) { "HEALTH_IMPORT_STORAGE_LIMIT" }
        val token=batch.after.token?.let { ArchiveCodec.sha256(it.toByteArray()) }
        if(!batch.after.complete && token!=null) {
            val cycle=sql("SELECT 1 FROM pages WHERE runId=? AND task=? AND nextHash=? LIMIT 1",id,taskId,token).use { it.moveToFirst() }
            check(!cycle) { "HEALTH_CURSOR_CYCLE" }
        }
        val pageId="$id:${r.pages}"
        stage=HealthImportStage.STORAGE_APPEND
        db.execSQL("INSERT INTO pages VALUES(?,?,?,?,?,?,?)", arrayOf<Any?>(pageId,id,r.pages,taskId,token,bytes.size,ArchiveCodec.sha256(bytes)))
        setting("raw_bytes",(used+bytes.size).toString())
        (batch.upserts.map { it.key }+batch.deletions.map { it.key }).forEach {
            db.execSQL("INSERT OR IGNORE INTO pending_keys VALUES(?,?)",arrayOf<Any?>(id,key(it)))
        }
        stage=HealthImportStage.STORAGE_CHUNKS
        var offset=0;var n=0;while(offset<bytes.size) {
            val body=bytes.copyOfRange(offset,minOf(offset+CHUNK,bytes.size))
            try { db.execSQL("INSERT INTO chunks VALUES(?,?,?)",arrayOf<Any?>(pageId,n++,body)) } finally { body.fill(0) };offset+=CHUNK
        }
        stage=HealthImportStage.STORAGE_CURSOR
        val diagnostic=(pageDiagnostic ?: r.diagnostic?.takeIf { it.taskId==taskId })?.copy(stage=stage,fault=null)
        // Older runs did not count per-task records. Never relabel their final empty page as
        // an empty task when preceding pages may have contained records.
        val records=if(task.records==null && task.cursor!=null)null else (task.records ?: 0)+batch.upserts.size
        val deletions=if(task.deletions==null && task.cursor!=null)null else (task.deletions ?: 0)+batch.deletions.size
        val tasks=r.tasks.map { if(it.id==taskId) it.copy(cursor=batch.after,records=records,deletions=deletions,
            requests=it.requests+if(pageDiagnostic?.requestStarted==true)1 else 0,
            responses=it.responses+if(pageDiagnostic?.responseReceived==true)1 else 0,
            result=if(!batch.after.complete)HealthTaskResult.PENDING else if(records==0 && deletions==0)HealthTaskResult.EMPTY else HealthTaskResult.SUCCESS,
            diagnostic=diagnostic) else it }.toMutableList()
        val ids=tasks.map { it.id }.toMutableSet()
        extraTasks.forEach { if(ids.add(it.id)) { require(it.cursor==null);tasks.add(it) } }
        require(tasks.size<=50_000) { "HEALTH_IMPORT_TASK_LIMIT" }
        val done=tasks.all { it.settled }
        r.copy(tasks=tasks,pages=r.pages+1,records=r.records+batch.upserts.size,deletions=r.deletions+batch.deletions.size,
            diagnostic=diagnostic,status=if(done) HealthImportStatus.REVIEW else HealthImportStatus.READING,
            finishedAt=if(done) Instant.now().toString() else null).also(::save)
        } finally { bytes.fill(0) }
        } } catch(t: Throwable) { throw healthStorageFailure(t,stage) }
    }
    /** One provider Changes response can repeat an ID. Its ordered sub-pages and final token
     * commit together, so a crash never leaves a synthetic intermediate cursor resumable. */
    fun appendGroup(id: String,taskId: String,batches: List<ArchiveBatch>,extraTasks: List<HealthImportTask> = emptyList(),
        pageDiagnostic: HealthTaskDiagnostic? = null): HealthImportRun = try { tx {
        require(batches.isNotEmpty() && batches.size<=10_000)
        var result=requireNotNull(run(id))
        batches.forEachIndexed { index,batch -> result=append(id,taskId,batch,
            if(index==batches.lastIndex)extraTasks else emptyList(),if(index==batches.lastIndex)pageDiagnostic else null) }
        result
    } } catch(t: Throwable) { throw healthStorageFailure(t,HealthImportStage.STORAGE_APPEND) }
    fun knows(k: RecordKey): Boolean = synchronized(gate) { head(key(k))!=null }
    fun knowsPending(id: String,k: RecordKey): Boolean = synchronized(gate) {
        sql("SELECT 1 FROM pending_keys WHERE runId=? AND recordKey=?",id,key(k)).use { it.moveToFirst() }
    }
    fun fineReadSession(profile:HealthReadProfile? = null) = synchronized(gate) {HealthFineReadSession(this,profile).also {fineSessions[it]=Unit}}
    /** Page metadata only: callers may read just selected aggregate tasks after confirmation. */
    fun pendingPageOrdinals(id:String,taskIds:Set<String>):List<Int> = synchronized(gate) {
        require(taskIds.size<=50_000)
        val ordinals=mutableListOf<Int>()
        taskIds.chunked(400).forEach {tasks->
            sql("SELECT ordinal FROM pages WHERE runId=? AND task IN (${tasks.joinToString { "?" }}) ORDER BY ordinal LIMIT 20001",
                *(listOf<Any?>(id)+tasks).toTypedArray()).use {c->while(c.moveToNext()) {
                check(ordinals.size<20_000) {"HEALTH_VIEW_LIMIT"}
                ordinals.add(c.getInt(0))
            }}
        }
        ordinals.sorted()
    }
    private fun page(id: String, session: HealthFineReadSession? = null): ArchiveBatch {
        val expected=session?.profile.measure(HealthReadProfile.Phase.PAGE_METADATA) {
            sql("SELECT byteCount,digest FROM pages WHERE id=?",id).use { check(it.moveToFirst());it.getInt(0) to it.getString(1) }
        }
        require(expected.first in 1..ArchiveLimits.MAX_PAGE_BYTES)
        if(session!=null)return session.read(this,id,expected.first,expected.second) { pageBytes(id,expected,session.profile) }
        return pageBytes(id,expected)
    }
    private fun pageBytes(id: String,expected: Pair<Int,String>,profile:HealthReadProfile?=null): ArchiveBatch {
        val bytes=ByteArray(expected.first); var offset=0;var n=0
        profile.measure(HealthReadProfile.Phase.PAGE_BYTES) { sql("SELECT n,body FROM chunks WHERE pageId=? ORDER BY n",id).use { c -> while(c.moveToNext()) {
            check(c.getInt(0)==n++);val b=c.getBlob(1);check(b.size<=CHUNK && offset+b.size<=bytes.size)
            b.copyInto(bytes,offset);offset+=b.size;b.fill(0)
        } }
        }
        return try {
            profile.measure(HealthReadProfile.Phase.PAGE_HASH) {check(offset==bytes.size && ArchiveCodec.sha256(bytes)==expected.second)}
            profile.measure(HealthReadProfile.Phase.PAGE_DECODE) {ArchiveCodec.decode(bytes)}
        } finally { bytes.fill(0) }
    }
    private fun sources(ids: List<String>,detailFrom:Instant?=null,detailUntil:Instant?=null,session: HealthFineReadSession?=null): List<VersionedHealthRecord> {
        if(ids.isEmpty())return emptyList()
        data class Location(val revision: String,val page: String,val item: Int)
        val locations=ids.chunked(400).flatMap { chunk->
            sql("SELECT id,pageId,item FROM revisions WHERE id IN (${chunk.joinToString(",") { "?" }})",*chunk.toTypedArray()).use { c->
                buildList { while(c.moveToNext())add(Location(c.getString(0),c.getString(1),c.getInt(2))) }
            }
        }
        var bytes=0L
        locations.map { it.page }.distinct().chunked(400).forEach { chunk->
            bytes+=sql("SELECT COALESCE(SUM(byteCount),0) FROM pages WHERE id IN (${chunk.joinToString(",") { "?" }})",*chunk.toTypedArray()).use { it.moveToFirst();it.getLong(0) }
        }
        check(detailFrom!=null || bytes<=64L*1024*1024) { "HEALTH_VIEW_BYTE_LIMIT" }
        // One decode per page, no per-record SQL query or repeated parsing of large provider pages.
        val result=mutableMapOf<String,VersionedHealthRecord>();var projectedBytes=0L
        // Metadata IN queries have no request order. Decode in requested-page order:
        // the trailing shared page must remain in the bounded two-page session.
        // The public result below still follows ids exactly, including revisions.
        val requestedOrder=ids.withIndex().associate {it.value to it.index}
        locations.groupBy { it.page }.entries.sortedBy {entry->
            entry.value.minOf {requestedOrder.getValue(it.revision)}
        }.forEach { (id,items)->
            val decoded=page(id,session)
            items.forEach {
                val raw=decoded.upserts[it.item]
                val view=if(detailFrom==null)raw else HealthDetailProjection.slice(raw,detailFrom,requireNotNull(detailUntil))
                if(detailFrom!=null) {
                    projectedBytes+=json.encodeToString(RawHealthRecord.serializer(),view).toByteArray().size
                    check(projectedBytes<=2L*1024*1024) { "HEALTH_VIEW_BYTE_LIMIT" }
                }
                result[it.revision]=VersionedHealthRecord(it.revision,view)
            }
        }
        return withRevisionInfo(ids.mapNotNull { result[it] })
    }
    /** One indexed metadata query per bounded batch; no history payload/page decoding. */
    private fun revisionEvidence(alias:String) = "(SELECT CASE WHEN SUM(decision='NEWER')>=2 THEN 1 WHEN COUNT(*)>100 THEN NULL ELSE 0 END FROM (SELECT decision FROM revisions WHERE recordKey=$alias.recordKey LIMIT 101))"
    private fun withRevisionInfo(records:List<VersionedHealthRecord>):List<VersionedHealthRecord> {
        val metadata=mutableMapOf<String,HealthRevisionInfo>()
        records.map { it.revision }.distinct().chunked(400).forEach { ids ->
            sql("SELECT r.id,h.revision,h.deleted,${revisionEvidence("r")} FROM revisions r LEFT JOIN heads h ON h.recordKey=r.recordKey WHERE r.id IN (${ids.joinToString(",") { "?" }})",*ids.toTypedArray()).use { c ->
                while(c.moveToNext())metadata[c.getString(0)]=HealthRevisionInfo(
                    !c.isNull(1) && c.getInt(2)==0 && c.getString(1)==c.getString(0), if(c.isNull(3))null else c.getInt(3)!=0)
            }
        }
        return records.map { it.copy(revisionInfo=metadata[it.revision]) }
    }
    fun source(revision: String): VersionedHealthRecord? = synchronized(gate) {
        sql("SELECT pageId,item FROM revisions WHERE id=?",revision).use { c ->
            if(!c.moveToFirst()) null else withRevisionInfo(listOf(VersionedHealthRecord(revision,page(c.getString(0)).upserts[c.getInt(1)]))).single()
        }
    }
    fun historyRevisions(k:RecordKey):List<String> = synchronized(gate) {
        sql("SELECT id FROM revisions WHERE recordKey=? ORDER BY rowid DESC LIMIT 100",key(k)).use { c->buildList { while(c.moveToNext())add(c.getString(0)) } }
    }
    fun history(k: RecordKey): List<VersionedHealthRecord> = synchronized(gate) {
        val ids=sql("SELECT id FROM revisions WHERE recordKey=? ORDER BY rowid DESC LIMIT 100",key(k)).use { c -> buildList { while(c.moveToNext()) add(c.getString(0)) } }
        sources(ids)
    }
    private data class Head(val revision: String?, val deleted: Boolean, val deletedAt: String?)
    private fun head(k: String) = sql("SELECT revision,deleted,deletedAt FROM heads WHERE recordKey=?",k).use { c ->
        if(!c.moveToFirst()) null else Head(c.getString(0),c.getInt(1)!=0,c.getString(2))
    }
    /** One global confirmation. Preview runs the exact same decisions in a rolled-back transaction. */
    fun review(id: String): HealthImportReport = apply(id,false)
    fun confirm(id: String, userConfirmed: Boolean): HealthImportReport {
        require(userConfirmed) { "HEALTH_CONFIRMATION_REQUIRED" };return apply(id,true)
    }
    /** Same transaction as admission, including the durable caller's current ownership. */
    fun confirmHealthConnectFamily(id:String,type:String,expectedTicket:String,checkActive:()->Unit={}):HealthImportReport =
        apply(id,true,setOf(type),expectedTicket,checkActive)
    fun compareManualImportTicket(expected:String?,replacement:String?):Boolean = tx(notifyReaders=true) {
        if(setting("hc_manual_import_job")!=expected)return@tx false
        setting("hc_manual_import_job",replacement)
        true
    }
    fun confirmSamsungFamily(id:String,family:String,expectedTicket:String,checkActive:()->Unit={}):HealthImportReport =
        apply(id,true,checkActive=checkActive,samsungFamily=family,samsungTicket=expectedTicket)
    private fun apply(id: String, commit: Boolean, families:Set<String>?=null, expectedTicket:String?=null, checkActive:()->Unit={},
        samsungFamily:String?=null,samsungTicket:String?=null): HealthImportReport = tx(commit, notifyReaders=commit) {
        checkActive()
        val selectedFamilies=families ?: samsungFamily?.let {setOf(it)}
        val samsung=samsungFamily!=null
        if(samsung)samsungOwner(requireNotNull(samsungTicket),id)
        if(expectedTicket!=null) {
            check(setting("hc_manual_import_job")==expectedTicket) { "HEALTH_MANUAL_IMPORT_RETIRED" }
            val owner=json.parseToJsonElement(expectedTicket).jsonObject
            check(owner["token"]?.jsonPrimitive?.content?.matches(Regex("[a-f0-9]{32}"))==true &&
                owner["runId"]?.jsonPrimitive?.content==id && owner["phase"]?.jsonPrimitive?.content=="RUNNING") { "HEALTH_MANUAL_IMPORT_RETIRED" }
        }
        val r=requireNotNull(run(id))
        check(r.status==HealthImportStatus.REVIEW || r.status==HealthImportStatus.CONFIRMED || selectedFamilies!=null && r.status==HealthImportStatus.READING)
        check(!commit || samsungTicket!=null || "samsungManualToken" !in r.request) { "HEALTH_MANUAL_IMPORT_RETIRED" }
        val receiptKey=if(samsung)"samsungCommittedFamilies" else "hcCommittedFamilies"
        val receipts=r.request[receiptKey] as? JsonObject ?: JsonObject(emptyMap())
        if(selectedFamilies!=null) {
            if(samsung) {
                check(HealthImportIdentity.source(r)==HealthImportSource.SAMSUNG_DIRECT)
                val owner=samsungOwner(requireNotNull(samsungTicket),id)
                val selection=owner.getValue("choice").jsonObject
                check(id in owner.getValue("runIds").jsonArray.map {it.jsonPrimitive.content})
                check(r.request.getValue("zone")==selection.getValue("zone") &&
                    (r.request["route"]?.jsonPrimitive?.booleanOrNull ?: false)==selection.getValue("route").jsonPrimitive.boolean &&
                    r.request.getValue("families").jsonArray.map {it.jsonPrimitive.content}.toSet()==selection.getValue("families").jsonArray.map {it.jsonPrimitive.content}.toSet())
                val first=java.time.LocalDate.parse(r.request.getValue("from").jsonPrimitive.content)
                val last=java.time.LocalDate.parse(r.request.getValue("until").jsonPrimitive.content)
                check(first>=java.time.LocalDate.parse(selection.getValue("from").jsonPrimitive.content) &&
                    last<=java.time.LocalDate.parse(selection.getValue("until").jsonPrimitive.content))
                check(samsungFamily in r.request.getValue("families").jsonArray.map {it.jsonPrimitive.content})
            } else check(HealthImportIdentity.source(r)==HealthImportSource.HEALTH_CONNECT && r.request["hcExpected"] is JsonObject)
            check(selectedFamilies.size==1)
            val family=r.tasks.filter {if(samsung)samsungTaskFamily(it) in selectedFamilies else it.spec["type"]?.jsonPrimitive?.content in selectedFamilies}
            check(family.isNotEmpty() && (selectedFamilies.single() in receipts || family.all {it.cursor?.complete==true && !it.failed})) { "HEALTH_IMPORT_NO_COMPLETE_FAMILY" }
        }
        if(selectedFamilies?.size==1 && selectedFamilies.single() in receipts)
            return@tx json.decodeFromJsonElement(HealthImportReport.serializer(),receipts.getValue(selectedFamilies.single()))
        if(r.status==HealthImportStatus.CONFIRMED)return@tx requireNotNull(r.report)
        val hcExpected=r.request["hcExpected"] as? JsonObject
        val hcEligibleTypes = if(samsung)selectedFamilies else if (hcExpected == null) null else r.tasks.groupBy { it.spec["type"]?.jsonPrimitive?.content }
            .filterValues { tasks -> tasks.all { it.cursor?.complete == true && !it.failed } }.keys.filterNotNull()
            .filter {it !in receipts && (selectedFamilies==null || it in selectedFamilies)}.toSet()
        if (commit && hcEligibleTypes != null && hcEligibleTypes.isEmpty()) {
            check(selectedFamilies==null && receipts.isNotEmpty()) { "HEALTH_IMPORT_NO_COMPLETE_FAMILY" }
            return@tx requireNotNull(r.report)
        }
        if(hcExpected!=null) {
            check(r.tasks.all { it.spec["channel"]?.jsonPrimitive?.content=="health_connect" })
            hcExpected.filterKeys {it in requireNotNull(hcEligibleTypes)}.forEach { (type,expected)->check(setting(hcCheckpointName(type))==(expected as? JsonPrimitive)?.contentOrNull) { "HEALTH_CHANGE_CHECKPOINT_CONFLICT" } }
        }
        if(commit) browseProjectionWrite {dashboardProjectionStore.ensure()}
        var fresh=0;var known=0;var updated=0;var conflict=0;var stale=0;var deleted=0
        var seen = if (hcEligibleTypes == null) r.records else 0
        var cachedPageId: String?=null;var cachedPage: ArchiveBatch?=null
        fun oldSource(id: String): RawHealthRecord? = sql("SELECT pageId,item FROM revisions WHERE id=?",id).use { c ->
            if(!c.moveToFirst())null else {
                val pageId=c.getString(0)
                if(cachedPageId!=pageId) { cachedPage=page(pageId);cachedPageId=pageId }
                requireNotNull(cachedPage).upserts[c.getInt(1)]
            }
        }
        val taskTypes=r.tasks.associate {it.id to if(samsung)samsungTaskFamily(it) else it.spec["type"]?.jsonPrimitive?.content}
        val perFamily=mutableMapOf<String,IntArray>()
        val pageRows=sql("SELECT id,task FROM pages WHERE runId=? ORDER BY ordinal",id).use {c->buildList {
            while(c.moveToNext())add(c.getString(0) to c.getString(1))
        }}
        for((pageId,taskId) in pageRows) {
            val family=taskTypes[taskId]
            if(hcEligibleTypes!=null && family !in hcEligibleTypes)continue
            checkActive()
            val before=intArrayOf(seen,fresh,known,updated,conflict,stale,deleted)
            val batch=page(pageId)
            if(hcEligibleTypes!=null)seen+=batch.upserts.size
            val hcOrdered=hcExpected!=null && batch.mode==ImportMode.ORDERED_CHANGES && batch.requestContext?.get("mode")?.jsonPrimitive?.content=="changes"
            if(hcOrdered)check((batch.upserts.map { it.key }+batch.deletions.map { it.key }).all {
                it.provider=="health_connect" && it.type==batch.requestContext?.get("type")?.jsonPrimitive?.content && it.type in hcExpected!!
            })
            if(samsung)check((batch.upserts.map {it.key}+batch.deletions.map {it.key}).all {it.provider=="samsung_direct"}) { "HEALTH_IMPORT_SOURCE_MISMATCH" }
            batch.upserts.forEachIndexed { index, incoming ->
                val k=key(incoming.key);val old=head(k)
                val fingerprint=ArchiveCodec.sourceFingerprint(incoming)
                val revision=ArchiveCodec.revisionId(incoming,fingerprint)
                val previous=old?.revision?.let(::oldSource)
                val decision=if(hcOrdered && old?.deleted==true && (previous?.provenance?.modifiedAt==null || incoming.provenance.modifiedAt?.let { Instant.parse(it)>=Instant.parse(previous.provenance.modifiedAt) }==true))RevisionDecision.NEWER else ArchiveRevisions.decide(previous,incoming,previous?.let(ArchiveCodec::sourceFingerprint)==fingerprint,
                    old?.deleted==true,batch.mode,old?.deletedAt)
                db.execSQL("INSERT OR IGNORE INTO revisions VALUES(?,?,?,?,?,?,?,?)",arrayOf<Any?>(revision,k,pageId,index,
                    Instant.parse(incoming.time.start).epochSecond,Instant.parse(incoming.time.end ?: incoming.time.start).epochSecond,decision.name,incoming.key.type))
                // The import already decoded and validated this raw source. Cache only its
                // exact application identity in the same transaction; cancelled previews roll back.
                indexCoverageProducer(revision,incoming)
                when(decision) {
                    RevisionDecision.NEWER -> {
                        if(old==null)fresh++ else updated++
                        db.execSQL("INSERT OR REPLACE INTO heads VALUES(?,?,0,NULL)",arrayOf<Any?>(k,revision))
                    }
                    RevisionDecision.UNCHANGED -> {
                        known++
                        if(incoming.sourceChangedAt!=null && (previous?.sourceChangedAt==null || Instant.parse(incoming.sourceChangedAt)>Instant.parse(previous.sourceChangedAt)))
                            db.execSQL("UPDATE heads SET revision=? WHERE recordKey=?",arrayOf<Any?>(revision,k))
                    }
                    RevisionDecision.STALE -> stale++
                    RevisionDecision.CONFLICT,RevisionDecision.BLOCKED_BY_TOMBSTONE -> conflict++
                }
                if(commit) {
                    val admitted=head(k)
                    if(old!=null && !old.deleted && admitted?.revision!=old.revision)
                        browseProjectionWrite {dashboardProjectionStore.invalidatePresentation()}
                    val alreadyProjected=admitted!=null && admitted.revision!=null && old!=null &&
                        decision==RevisionDecision.UNCHANGED && revision==admitted.revision && admitted.revision==old.revision && admitted.deleted==old.deleted &&
                        dashboardProjectionStore.containsHead(incoming.key,admitted.revision)
                    if(admitted?.revision!=null && !alreadyProjected) {
                        // An unchanged revision still points at its first immutable source
                        // page, not the later retrieval timestamp of an identical import.
                        val selectedRaw=if(admitted.revision==old?.revision)previous else incoming
                        val selected=selectedRaw?.let {withRevisionInfo(listOf(VersionedHealthRecord(admitted.revision,it))).single()}
                        browseProjectionWrite {dashboardProjectionStore.head(incoming.key,admitted.revision,admitted.deleted,selected)}
                    }
                }
            }
            batch.deletions.forEach { deletion ->
                val k=key(deletion.key);val old=head(k)
                val changed=old?.revision?.let { oldSource(it)?.let { raw -> raw.sourceChangedAt ?: raw.provenance.modifiedAt } }
                if(hcOrdered) {
                    // HC supplies only the ID. The confirmed token CAS establishes change order;
                    // detectedAt remains a local time, never substituted for a provider timestamp.
                    db.execSQL("INSERT OR REPLACE INTO heads VALUES(?,?,1,NULL)",arrayOf<Any?>(k,old?.revision));deleted++
                }
                else if(batch.mode!=ImportMode.ORDERED_CHANGES || deletion.sourceDeletedAt==null) conflict++
                else if(listOfNotNull(changed,old?.deletedAt).any { Instant.parse(deletion.sourceDeletedAt)<=Instant.parse(it) }) stale++
                else {
                    db.execSQL("INSERT OR REPLACE INTO heads VALUES(?,?,1,?)",arrayOf<Any?>(k,old?.revision,deletion.sourceDeletedAt));deleted++
                }
                if(commit && head(k)?.deleted==true) browseProjectionWrite {
                    if(old!=null && !old.deleted)dashboardProjectionStore.invalidatePresentation()
                    dashboardProjectionStore.head(deletion.key,old?.revision,true)
                }
            }
            r.tasks.single { it.id==taskId }.parent?.let { parent -> batch.upserts.forEach { child ->
                db.execSQL("INSERT OR IGNORE INTO links VALUES(?,?,?)",arrayOf<Any?>(key(parent),key(child.key),"samsung-associated-v1"))
            } }
            if(hcEligibleTypes!=null && family!=null) {
                val after=intArrayOf(seen,fresh,known,updated,conflict,stale,deleted)
                val counts=perFamily.getOrPut(family) {IntArray(7)}
                for(i in counts.indices)counts[i]+=after[i]-before[i]
            }
        }
        val delta=HealthImportReport(seen,fresh,known,updated,conflict,stale,deleted)
        fun sum(a:HealthImportReport,b:HealthImportReport)=HealthImportReport(a.records+b.records,
            a.newRecords+b.newRecords,a.alreadyKnown+b.alreadyKnown,a.updates+b.updates,
            a.conflicts+b.conflicts,a.stale+b.stale,a.deletions+b.deletions)
        val report=if(hcEligibleTypes!=null)r.report?.let {sum(it,delta)} ?: delta else delta
        if(commit) {
            if(hcExpected!=null)hcExpected.keys.filter { it in requireNotNull(hcEligibleTypes) }.forEach { type->
                val task=r.tasks.single { it.spec["type"]?.jsonPrimitive?.content==type && it.spec["mode"]?.jsonPrimitive?.content=="changes" }
                check(task.cursor?.complete==true)
                setting(hcCheckpointName(type),requireNotNull(task.cursor?.token))
            }
            val combined=if(hcEligibleTypes==null)receipts else JsonObject(receipts+hcEligibleTypes.associateWith {type->
                val c=perFamily[type] ?: IntArray(7)
                json.encodeToJsonElement(HealthImportReport.serializer(),HealthImportReport(c[0],c[1],c[2],c[3],c[4],c[5],c[6]))
            })
            val complete=hcEligibleTypes==null || taskTypes.values.filterNotNull().all {it in combined}
            checkActive()
            val request=if(hcEligibleTypes==null)r.request else JsonObject(r.request+(receiptKey to combined))
            save(r.copy(request=request,status=if(complete)HealthImportStatus.CONFIRMED else r.status,report=report))
            enqueueBrowse(id)
            if(complete)db.execSQL("DELETE FROM pending_keys WHERE runId=?",arrayOf<Any?>(id))
            finishDashboardProjectionChanges()
        }
        if(selectedFamilies?.size==1 && commit) {
            val c=perFamily[selectedFamilies.single()] ?: IntArray(7)
            HealthImportReport(c[0],c[1],c[2],c[3],c[4],c[5],c[6])
        } else report
    }
    /** Indexed overlap lookup; the precise Instant comparison is done by the contextualizer. */
    fun current(from: Instant, until: Instant, limit: Int = 10_000, types: Set<String>?=null,detailWindow:Boolean=false,
        fineReadSession: HealthFineReadSession?=null): HealthRecordWindow = synchronized(gate) {
        require(from<until && limit in 1..20_000)
        require(fineReadSession==null || detailWindow)
        fineReadSession?.checkOwner(this)
        require(types==null || types.isNotEmpty() && types.size<=80)
        val filter=types?.let { " AND r.type IN (${it.joinToString(",") { "?" }})" }.orEmpty()
        val args=listOf<Any?>(until.epochSecond+1,from.epochSecond)+types.orEmpty().toList()+(limit+1)
        // Key join lets existing revisions_type_time filter first, then current head PK lookup.
        val ids=sql("SELECT r.id FROM heads h JOIN revisions r ON h.recordKey=r.recordKey AND h.revision=r.id WHERE h.deleted=0 AND r.startSecond<? AND r.endSecond>=?"+filter+" ORDER BY r.pageId,r.item LIMIT ?",
            *args.toTypedArray()).use { c -> buildList { while(c.moveToNext()) add(c.getString(0)) } }
        if(detailWindow && ids.size>limit)return@synchronized HealthRecordWindow(emptyList(),true)
        HealthRecordWindow(sources(ids.take(limit),if(detailWindow)from else null,if(detailWindow)until else null,fineReadSession).filter { record->
            val start=Instant.parse(record.raw.time.start);val end=Instant.parse(record.raw.time.end ?: record.raw.time.start)
            start<until && if(end==start)start>=from else end>from
        },ids.size>limit)
    }
    /** Keyset page of current heads that overlap [from, until). Raw records, not a detail slice:
     * a multi-year fold must not copy every sample into a projection just to count them.
     * One page is decoded per call; the caller releases it. Cursor advances by index order. */
    fun overlappingRecords(from: Instant, until: Instant, types: Set<String>, afterPage: String, afterItem: Int,
        limit: Int = 32, session: HealthFineReadSession? = null): HealthOverlapPage = synchronized(gate) {
        require(from<until && limit in 1..64 && types.isNotEmpty() && types.size<=80)
        require(afterPage.length<=180 && afterItem>=-1)
        session?.checkOwner(this)
        val args=listOf<Any?>(until.epochSecond+1, from.epochSecond)+types.toList()+listOf(afterPage, afterPage, afterItem, limit+1)
        data class Located(val id: String, val page: String, val item: Int)
        val located=sql("SELECT r.id,r.pageId,r.item FROM heads h JOIN revisions r ON h.recordKey=r.recordKey AND h.revision=r.id WHERE h.deleted=0 AND r.startSecond<? AND r.endSecond>=? AND r.type IN (${types.joinToString(",") { "?" }}) AND (r.pageId>? OR (r.pageId=? AND r.item>?)) ORDER BY r.pageId,r.item LIMIT ?",
            *args.toTypedArray()).use { c -> buildList { while(c.moveToNext()) add(Located(c.getString(0), c.getString(1), c.getInt(2))) } }
        if(located.isEmpty())return@synchronized HealthOverlapPage(emptyList(), afterPage, afterItem, true)
        val more=located.size>limit
        val page=if(more)located.dropLast(1) else located
        val records=sources(page.map { it.id }, null, null, session).filter { record ->
            val start=Instant.parse(record.raw.time.start);val end=Instant.parse(record.raw.time.end ?: record.raw.time.start)
            start<until && if(end==start)start>=from else end>from
        }
        val last=page.last()
        HealthOverlapPage(records, last.page, last.item, !more)
    }
    /** One historical page at a time; commit its compact projections atomically. Cancellation
     * between pages can resume without re-decoding already indexed years of raw samples. */
    fun indexBrowsePage(from:Instant?=null,until:Instant?=null): Boolean = indexBrowsePages(from,until,1)>0

    /** One bounded transaction; raw pages are still decoded and released one at a time. */
    fun indexBrowsePages(from:Instant?=null,until:Instant?=null,maxPages:Int=32,checkActive:()->Unit={}):Int = tx {
        require((from==null)==(until==null) && maxPages in 1..32)
        val ids=(if(from==null)sql("SELECT pageId FROM browse_pending ORDER BY pageId LIMIT ?",maxPages) else
            sql("SELECT DISTINCT p.pageId FROM browse_pending p JOIN revisions r ON r.pageId=p.pageId WHERE r.startSecond<? AND r.endSecond>=? LIMIT ?",until!!.epochSecond+1,from.epochSecond,maxPages)).use { c ->
            buildList { while(c.moveToNext())add(c.getString(0)) }
        }
        for(id in ids) {
        checkActive()
        browseProjectionWrite {
        val rows=sql("SELECT id,item FROM revisions WHERE pageId=? AND type IN (${HealthBrowseProjection.summaryTypes.joinToString(",") { "?" }})",
            *(listOf<Any?>(id)+HealthBrowseProjection.summaryTypes).toTypedArray()).use { c->buildList {
            while(c.moveToNext())add(c.getString(0) to c.getInt(1))
        } }
        // Pages with no summary-bearing records need no JSON decode at all.
        val eligible=rows.isNotEmpty()
        if(eligible) {
            val decoded=page(id)
            rows.forEach { (revision,item)->
                val raw=decoded.upserts[item]
                if(raw.key.type in HealthBrowseProjection.summaryTypes) {
                    var problem:String?=null
                    val compact=try { HealthBrowseProjection.compact(raw) } catch(e:IllegalArgumentException) {
                        // Only projection limits are recoverable here; the original stays accessible.
                        if(e.message !in setOf("HEALTH_VIEW_SESSION_LIMIT","HEALTH_VIEW_SUMMARY_LIMIT"))throw e
                        problem=e.message;raw.copy(fields=JsonObject(emptyMap()))
                    }
                    db.execSQL("INSERT OR REPLACE INTO browse_records VALUES(?,?,?)",arrayOf<Any?>(revision,
                        json.encodeToString(RawHealthRecord.serializer(),compact),problem))
                }
            }
        }
        db.execSQL("INSERT OR REPLACE INTO browse_pages VALUES(?,?)",arrayOf<Any?>(id,HealthBrowseProjection.VERSION))
        db.execSQL("DELETE FROM browse_pending WHERE pageId=?",arrayOf<Any?>(id))
        }
        }
        ids.size
    }
    /** Bounded index projection; raw page bytes are never read by a warm overview. */
    /** Window receipt for multi-batch facts. Detect import/correction/restore/delete mid-read.
     * Bounded current IDs and accepted-version bits only, never all years/raw source payloads. */
    fun projectionStamp(from:Instant,until:Instant,types:Set<String>?=null,limit:Int=20_000):String?=synchronized(gate) {
        require(from<until && (types==null || types.isNotEmpty() && types.size<=80) && limit in 1..20_000)
        projectionIndexStamp(from,until,types,limit) {}
    }
    /** Receipt for a streamed multi-year metric, with constant memory and a separate work
     * budget. Never loads raw records and never changes the overview/fine-window limits.
     * The store gate is released between index pages. Cancellation is checked on each page
     * and every 512 identifiers. Past [ceiling], or if a write lands during the scan, the
     * receipt is withheld: a partial stamp is not published. */
    private data class ReceiptKey(val from:Instant,val until:Instant,val types:Set<String>,val ceiling:Int,val scoped:Boolean)
    private data class ReceiptMemo(val version:Pair<Long,Long>,val stamp:String,val count:Long)
    // Digests only, no health values or raw payload. Both same-connection and external writes invalidate.
    private val receiptMemos=LinkedHashMap<ReceiptKey,ReceiptMemo>(8,.75f,true)
    // The same gate makes stamp admission and optional cache persistence atomic. Canonical
    // writes remain allowed and must still invalidate the complete source receipt.
    private var activeStreamingStamps=0
    private fun rawDatabaseChanges():Long = sql("SELECT total_changes()").use {it.moveToFirst();it.getLong(0)}
    private fun sourceDatabaseChanges():Long = rawDatabaseChanges()-(derivedBrowseChanges[db] ?: 0L)
    /** Existing transaction pins one connection. Only internal browse-table SQL writes here;
     * cancellation/user callbacks stay outside, so imports, corrections and consent still count.
     * SQLite total_changes also counts rolled-back statements: account for them in finally. */
    private inline fun <T> browseProjectionWrite(block:()->T):T {
        check(db.inTransaction())
        val before=rawDatabaseChanges()
        try {return block()} finally {
            val added=rawDatabaseChanges()-before
            check(added>=0)
            derivedBrowseChanges[db]=Math.addExact(derivedBrowseChanges[db] ?: 0L,added)
        }
    }
    private fun databaseVersion():Pair<Long,Long> =
        sourceDatabaseChanges() to
        sql("PRAGMA data_version").use {it.moveToFirst();it.getLong(0)}
    fun streamingProjectionStamp(from:Instant,until:Instant,types:Set<String>,progress:(Long)->Unit={},
        ceiling:Int=STREAMING_STAMP_CEILING,scopedCorrections:Boolean=false,checkActive:()->Unit):String? {
        require(from<until && types.isNotEmpty() && types.size<=80 && ceiling in 1..STREAMING_STAMP_CEILING)
        checkActive()
        synchronized(gate) {activeStreamingStamps++}
        try {
            val key=ReceiptKey(from,until,types.toSet(),ceiling,scopedCorrections)
            val version=synchronized(gate) {prepareWindowIndex();databaseVersion()}
            val hit=synchronized(gate) {receiptMemos[key]?.takeIf {it.version==version}}
            if(hit!=null) {
                checkActive(); if(hit.count>0)progress(hit.count); checkActive()
                return synchronized(gate) {hit.stamp.takeIf {databaseVersion()==version}}
            }
            var count=0L
            val stamp=scanStreamingProjectionStamp(from,until,types,{count=it;progress(it)},ceiling,scopedCorrections,checkActive) ?: return null
            checkActive()
            return synchronized(gate) {
                if(databaseVersion()!=version)null else {
                    receiptMemos[key]=ReceiptMemo(version,stamp,count)
                    while(receiptMemos.size>8)receiptMemos.remove(receiptMemos.keys.first())
                    stamp
                }
            }
        } finally {synchronized(gate) {activeStreamingStamps--}}
    }
    private fun scanStreamingProjectionStamp(from:Instant,until:Instant,types:Set<String>,progress:(Long)->Unit={},
        ceiling:Int=STREAMING_STAMP_CEILING,scopedCorrections:Boolean=false,checkActive:()->Unit):String? {
        require(from<until && types.isNotEmpty() && types.size<=80 && ceiling in 1..STREAMING_STAMP_CEILING)
        val digest=java.security.MessageDigest.getInstance("SHA-256")
        var after="";var count=0;var baseline:Long?=null
        // A monthly projection depends only on corrections anchored to its source records.
        // At most MAX_COMMANDS histories are retained; streamed record IDs remain one page at a time.
        val correctionHashes=if(scopedCorrections) synchronized(gate) {
            prepareWindowIndex()
            baseline=sourceDatabaseChanges()
            val encoded=setting("personal_corrections") ?: "[]"
            correctionStampCache?.takeIf {it.first==encoded}?.second ?: run {
                val commands=corrections().history
                val bySource=linkedMapOf<String,java.security.MessageDigest>()
                for(command in commands) {
                    val hash=ArchiveCodec.sha256(json.encodeToString(HealthCorrection.serializer(),command).toByteArray()).toByteArray()
                    command.anchors.forEach {anchor->
                        bySource.getOrPut(anchor) {java.security.MessageDigest.getInstance("SHA-256")}.update(hash)
                    }
                }
                bySource.mapValues {it.value.digest()}.also {correctionStampCache=encoded to it}
            }
        } else emptyMap()
        while(true) {
            checkActive()
            val page=synchronized(gate) {
                prepareWindowIndex()
                val changes=sourceDatabaseChanges()
                if(baseline==null)baseline=changes else if(changes!=baseline)return@synchronized null
                val room=ceiling-count
                val args=listOf<Any?>(until.epochSecond+1,from.epochSecond)+types.toList()+listOf(after,minOf(STREAMING_STAMP_CHUNK,room)+1)
                val anchorColumn=if(scopedCorrections && correctionHashes.isNotEmpty()) ",r.recordKey" else ""
                sql("SELECT r.id,${revisionEvidence("r")}$anchorColumn FROM heads h JOIN revisions r ON h.recordKey=r.recordKey AND h.revision=r.id WHERE h.deleted=0 AND r.startSecond<? AND r.endSecond>=? AND r.type IN (${types.joinToString(",") {"?"}}) AND r.id>? ORDER BY r.id LIMIT ?",*args.toTypedArray()).use {c->
                    val rows=ArrayList<Pair<String,Byte>>(minOf(STREAMING_STAMP_CHUNK,room))
                    val scopes=ArrayList<ByteArray?>(minOf(STREAMING_STAMP_CHUNK,room))
                    var overflow=false
                    while(c.moveToNext()) {
                        if(count+rows.size>=ceiling) {overflow=true;break}
                        if((count+rows.size+1)%512==1)checkActive()
                        rows.add(c.getString(0) to if(c.isNull(1))2.toByte() else c.getInt(1).toByte())
                        if(scopedCorrections)scopes.add(if(correctionHashes.isEmpty())null else
                            correctionHashes[ArchiveCodec.sha256(c.getString(2).toByteArray())])
                        if(rows.size==STREAMING_STAMP_CHUNK)break
                    }
                    StampChunk(rows,overflow,!overflow && c.moveToNext(),scopes)
                }
            } ?: return null
            if(page.overflow)return null
            for(i in page.rows.indices) {
                val (id,evidence)=page.rows[i]
                digest.update(id.toByteArray());digest.update(0.toByte());digest.update(evidence)
                if(scopedCorrections) {
                    val correction=page.scopes[i]
                    digest.update(if(correction==null)0.toByte() else 1.toByte())
                    correction?.let(digest::update)
                }
            }
            count+=page.rows.size
            if(count>0)progress(count.toLong())
            if(!page.more)break
            if(page.rows.isEmpty())return null
            after=page.rows.last().first
        }
        val corrections=synchronized(gate) {
            val changes=sourceDatabaseChanges()
            if(changes!=baseline)null else if(scopedCorrections)"scoped-corrections-v1" else setting("personal_corrections") ?: "[]"
        } ?: return null
        digest.update(corrections.toByteArray());checkActive()
        val bytes=digest.digest()
        return CharArray(bytes.size*2) {i->"0123456789abcdef"[if(i%2==0)(bytes[i/2].toInt() ushr 4) and 15 else bytes[i/2].toInt() and 15]}.concatToString()
    }
    private class StampChunk(val rows:List<Pair<String,Byte>>,val overflow:Boolean,val more:Boolean,val scopes:List<ByteArray?>)
    private fun projectionIndexStamp(from:Instant,until:Instant,types:Set<String>?,limit:Int,checkActive:()->Unit):String? {
        prepareWindowIndex()
        val digest=java.security.MessageDigest.getInstance("SHA-256")
        var count=0
        val filter=types?.let { " AND r.type IN (${it.joinToString(",") { "?" }})" }.orEmpty()
        val args=listOf<Any?>(until.epochSecond+1,from.epochSecond)+types.orEmpty().toList()+(limit+1)
        sql("SELECT r.id,${revisionEvidence("r")} FROM heads h JOIN revisions r ON h.recordKey=r.recordKey AND h.revision=r.id WHERE h.deleted=0 AND r.startSecond<? AND r.endSecond>=?"+filter+" ORDER BY r.id LIMIT ?",*args.toTypedArray()).use { c ->
            while(c.moveToNext()) {
                if(++count>limit)return null
                if(count%512==1)checkActive()
                digest.update(c.getString(0).toByteArray());digest.update(0.toByte());digest.update(if(c.isNull(1))2.toByte() else c.getInt(1).toByte())
            }
        }
        digest.update((setting("personal_corrections") ?: "[]").toByteArray())
        checkActive()
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
    fun overviewRecords(from:Instant,until:Instant,limit:Int=2000,types:Set<String>?=HealthBrowseProjection.overviewTypes):HealthRecordWindow = synchronized(gate) {
        require(from<until && limit in 1..2000)
        require(types==null || types.isNotEmpty() && types.all { it in HealthBrowseProjection.summaryTypes })
        val filter=types?.let { " AND r.type IN (${it.joinToString(",") { "?" }})" }.orEmpty()
        val args=listOf<Any?>(until.epochSecond+1,from.epochSecond)+types.orEmpty().toList()+(limit+1)
        var bytes=0L;var limited=false
        val records=sql("SELECT r.id,b.payload,b.problem FROM heads h JOIN revisions r ON h.recordKey=r.recordKey AND h.revision=r.id JOIN browse_records b ON b.revision=r.id WHERE h.deleted=0 AND r.startSecond<? AND r.endSecond>=?"+filter+" ORDER BY r.startSecond DESC,r.id LIMIT ?",
            *args.toTypedArray()).use { c->buildList {
                while(c.moveToNext()) {
                    if(size==limit) { limited=true;break }
                    val payload=c.getString(1);bytes+=payload.toByteArray().size
                    check(bytes<=8L*1024*1024) { "HEALTH_VIEW_BYTE_LIMIT" }
                    val raw=json.decodeFromString(RawHealthRecord.serializer(),payload)
                    val a=Instant.parse(raw.time.start);val b=Instant.parse(raw.time.end ?: raw.time.start)
                    if(a<until && (if(a==b)a>=from else b>from))add(VersionedHealthRecord(c.getString(0),raw,navigationSummary=true,navigationIssue=if(c.isNull(2))null else c.getString(2)))
                }
            } }
        HealthRecordWindow(withRevisionInfo(records),limited)
    }
    /** Keyset pagination of existing compact projections. A page is not a complete view.
     * Callers must index the requested window first and hold/check a streaming receipt across
     * all pages. Cursor is the last scanned revision, including exact-time filtered rows. */
    fun overviewPage(from:Instant,until:Instant,after:String?=null,limit:Int=256,
        types:Set<String> = HealthBrowseProjection.dashboardTypes):HealthOverviewPage = synchronized(gate) {
        require(from<until && limit in 1..256 && (after==null || after.length in 1..128))
        require(types.isNotEmpty() && types.all {it in HealthBrowseProjection.summaryTypes})
        val pending=sql("SELECT 1 FROM browse_pending p JOIN revisions r ON r.pageId=p.pageId WHERE r.startSecond<? AND r.endSecond>=? LIMIT 1",
            until.epochSecond+1,from.epochSecond).use {it.moveToFirst()}
        check(!pending) {"HEALTH_OVERVIEW_INDEX_PENDING"}
        val args=listOf<Any?>(until.epochSecond+1,from.epochSecond)+types.toList()+listOf(after ?: "",limit+1)
        var bytes=0L;var scanned=0;var cursor:String?=null;var more=false
        val records=sql("SELECT r.id,b.payload,b.problem FROM heads h JOIN revisions r ON h.recordKey=r.recordKey AND h.revision=r.id JOIN browse_records b ON b.revision=r.id WHERE h.deleted=0 AND r.startSecond<? AND r.endSecond>=? AND r.type IN (${types.joinToString(",") {"?"}}) AND r.id>? ORDER BY r.id LIMIT ?",
            *args.toTypedArray()).use {c->buildList {
                while(c.moveToNext()) {
                    if(scanned==limit) {more=true;break}
                    scanned++;cursor=c.getString(0)
                    val payload=c.getString(1);bytes+=payload.toByteArray().size
                    check(bytes<=8L*1024*1024) {"HEALTH_VIEW_BYTE_LIMIT"}
                    val raw=json.decodeFromString(RawHealthRecord.serializer(),payload)
                    val a=Instant.parse(raw.time.start);val b=Instant.parse(raw.time.end ?: raw.time.start)
                    if(a<until && (if(a==b)a>=from else b>from))add(VersionedHealthRecord(cursor!!,raw,navigationSummary=true,
                        navigationIssue=if(c.isNull(2))null else c.getString(2)))
                }
            }}
        HealthOverviewPage(withRevisionInfo(records),if(more)cursor else null,scanned)
    }
    /** Queue only derived pages requiring the current summary rule. Raw bytes are untouched.
     * Called on opening/reloading the dashboard, outside composition and off the main thread. */
    fun prepareDashboardIndex() = synchronized(gate) {
        prepareWindowIndex()
        if (!dashboardPrepared) {
            tx {browseProjectionWrite {
                val types = HealthBrowseProjection.summaryTypes
                db.execSQL("INSERT OR IGNORE INTO browse_pending SELECT DISTINCT r.pageId FROM revisions r LEFT JOIN browse_pages b ON b.pageId=r.pageId WHERE (b.rule IS NULL OR b.rule<>?) AND r.type IN (${types.joinToString(",") { "?" }})",
                    (listOf<Any?>(HealthBrowseProjection.VERSION) + types).toTypedArray())
            }}
            dashboardPrepared = true
        }
    }
    /** Conservative occupied source dates, not receipt/import dates. Null requires exhaustive fallback. */
    fun observationDays(from: Instant, until: Instant, zone: java.time.ZoneId,
        types: Set<String> = HealthBrowseProjection.dashboardTypes,
        checkActive: () -> Unit = {}): List<java.time.LocalDate>? = synchronized(gate) {
        checkActive()
        require(from < until && types.isNotEmpty() && types.all { it.length in 1..100 })
        if (java.time.Duration.between(from, until) > java.time.Duration.ofDays(36601)) return@synchronized null
        val days = sortedSetOf<java.time.LocalDate>()
        val args = listOf<Any?>(until.epochSecond + 1, from.epochSecond) + types
        var count = 0; var expansions = 0
        sql("SELECT DISTINCT r.startSecond,r.endSecond FROM heads h JOIN revisions r ON h.recordKey=r.recordKey AND h.revision=r.id WHERE h.deleted=0 AND r.startSecond<? AND r.endSecond>=? AND r.type IN (${types.joinToString(",") { "?" }}) LIMIT 100001", *args.toTypedArray()).use { c ->
            while (c.moveToNext()) {
                if (++count > 100000) return@synchronized null
                if (count % 64 == 1) checkActive()
                var day = maxOf(from, Instant.ofEpochSecond(c.getLong(0))).atZone(zone).toLocalDate()
                val last = minOf(until.minusNanos(1), Instant.ofEpochSecond(c.getLong(1)).plusSeconds(1)).atZone(zone).toLocalDate()
                while (day <= last) {
                    if (++expansions > 200000) return@synchronized null
                    if (expansions % 64 == 1) checkActive()
                    days.add(day); day = day.plusDays(1)
                }
            }
        }
        checkActive()
        days.toList()
    }
    /** Actual committed Samsung families in this civil-date window, expressed as HC record
     * types. Null means absence cannot be established within the read budget. Catalogues,
     * permissions, successful empty SDK calls and null aggregate values prove no presence.
     * Only BodyComposition needs scalar source decoding; other types use existing indexes. */
    fun samsungProvidedHealthConnectTypes(from:java.time.LocalDate,until:java.time.LocalDate,
        zone:java.time.ZoneId):Set<String>? = synchronized(gate) {
        require(java.time.temporal.ChronoUnit.DAYS.between(from,until) in 1..36_601) {"HEALTH_DAILY_TOTAL_WINDOW_LIMIT"}
        val begin=from.atStartOfDay(zone).toInstant().epochSecond
        val end=until.atStartOfDay(zone).toInstant().epochSecond
        val prefix="{\"provider\":\"samsung_direct\","
        // Source START dates match coverageWindow. Deleted and superseded revisions do not
        // supply a family, and a foreign provider with an identical type cannot occupy it.
        val predicate="h.deleted=0 AND r.startSecond>=? AND r.startSecond<? AND substr(r.recordKey,1,length(?))=?"
        val mapping=mapOf("BloodGlucoseType" to "BloodGlucoseRecord","BloodOxygenType" to "OxygenSaturationRecord",
            "BloodPressureType" to "BloodPressureRecord","BodyTemperatureType" to "BodyTemperatureRecord",
            "ExerciseType" to "ExerciseSessionRecord","FloorsClimbedType" to "FloorsClimbedRecord",
            "HeartRateType" to "HeartRateRecord","NutritionType" to "NutritionRecord",
            "SkinTemperatureType" to "SkinTemperatureRecord","SleepType" to "SleepSessionRecord",
            "StepsType" to "StepsRecord","WaterIntakeType" to "HydrationRecord")
        val provided=mutableSetOf<String>()
        for((samsung,hc) in mapping) {
            if(sql("SELECT 1 FROM revisions r JOIN heads h ON h.recordKey=r.recordKey AND h.revision=r.id WHERE r.type=? AND $predicate LIMIT 1",
                samsung,begin,end,prefix,prefix).use {it.moveToFirst()})provided.add(hc)
        }
        // Keep the provider cache query bounded independently of any raw HR/sample volume.
        try {
            readProviderDailyTotals("samsung_direct",from,until,zone).filter {it.value!=null}.forEach {provided.add(it.type)}
        } catch(t:IllegalStateException) {
            if(t is CancellationException)throw t
            return@synchronized null
        } catch(t:IllegalArgumentException) {
            return@synchronized null
        }
        val bodyFields=mapOf("WEIGHT" to ("WeightRecord" to "kg"),"HEIGHT" to ("HeightRecord" to "cm"),
            "BODY_FAT" to ("BodyFatRecord" to "%"),"BASAL_METABOLIC_RATE" to ("BasalMetabolicRateRecord" to "kcal/day"),
            "FAT_FREE_MASS" to ("LeanBodyMassRecord" to "kg"))
        // Samsung TOTAL_BODY_WATER is litres; it is not evidence of HC body-water mass kg.
        // No muscle/bone mass, BMI or resting-rate equivalence is inferred from another field.
        var count=0;var decodedBytes=0L
        var retainedId:String?=null;var retained:ArchiveBatch?=null
        sql("SELECT r.recordKey,r.pageId,r.item,p.byteCount FROM revisions r JOIN heads h ON h.recordKey=r.recordKey AND h.revision=r.id JOIN pages p ON p.id=r.pageId WHERE r.type='BodyCompositionType' AND $predicate ORDER BY r.pageId,r.item LIMIT 2001",
            begin,end,prefix,prefix).use {c->while(c.moveToNext()) {
            if(++count>2_000)return@synchronized null
            val pageId=c.getString(1)
            if(pageId!=retainedId) {
                val bytes=c.getInt(3)
                if(bytes !in 1..ArchiveLimits.MAX_PAGE_BYTES || decodedBytes+bytes>ArchiveLimits.MAX_PAGE_BYTES)return@synchronized null
                decodedBytes+=bytes
                retained=try {page(pageId)} catch(t:IllegalStateException) {
                    if(t is CancellationException)throw t
                    return@synchronized null
                }
                    catch(t:IllegalArgumentException) {return@synchronized null}
                retainedId=pageId
            }
            val raw=retained?.upserts?.getOrNull(c.getInt(2)) ?: return@synchronized null
            if(key(raw.key)!=c.getString(0) || raw.key.provider!="samsung_direct" || raw.key.type!="BodyCompositionType")return@synchronized null
            for((field,spec) in bodyFields) {
                val value=raw.fields[field]
                if(value==null || value is JsonNull)continue
                val quantity=value as? JsonObject ?: return@synchronized null
                val number=(quantity["value"] as? JsonPrimitive)?.doubleOrNull
                if(number!=null && number.isFinite() && number>=0 && (quantity["unit"] as? JsonPrimitive)?.content==spec.second)
                    provided.add(spec.first)
            }
            if(bodyFields.values.all {it.first in provided})break
        }}
        provided
    }

    /** Same measurement bounds as [bounds], limited to one import channel. Index only. */
    fun sourceBounds(source: HealthImportSource): Pair<Instant, Instant>? = synchronized(gate) {
        val provider = when (source) {
            HealthImportSource.SAMSUNG_DIRECT -> "samsung_direct"
            HealthImportSource.HEALTH_CONNECT -> "health_connect"
            else -> return@synchronized null
        }
        val prefix = "{\"provider\":\"$provider\","
        sql("SELECT MIN(r.startSecond),MAX(r.endSecond) FROM heads h JOIN revisions r ON h.revision=r.id WHERE h.deleted=0 AND substr(r.recordKey,1,length(?))=?", prefix, prefix).use { c ->
            c.moveToFirst()
            if (c.isNull(0)) null else Instant.ofEpochSecond(c.getLong(0)) to Instant.ofEpochSecond(c.getLong(1))
        }
    }
    /** Range of actual source measurement dates. Import and modification timestamps are excluded. */
    fun bounds():Pair<Instant,Instant>? = synchronized(gate) {
        sql("SELECT MIN(r.startSecond),MAX(r.endSecond) FROM heads h JOIN revisions r ON h.revision=r.id WHERE h.deleted=0").use {
            it.moveToFirst();if(it.isNull(0))null else Instant.ofEpochSecond(it.getLong(0)) to Instant.ofEpochSecond(it.getLong(1))
        }
    }
    /** D-57, committed heads only. A tiny metadata aggregate per provider/type, without
     * decoding pages, imposing a display window or treating pending imports as journal data. */
    fun latestJournalMeasurements(): Map<Pair<String,String>,Instant> = synchronized(gate) {
        buildMap {
            sql("SELECT r.recordKey,MAX(r.endSecond) FROM heads h JOIN revisions r ON h.revision=r.id WHERE h.deleted=0 GROUP BY substr(r.recordKey,1,instr(r.recordKey,',\"externalId\":'))").use { c ->
                while(c.moveToNext()) {
                    val identity=json.parseToJsonElement(c.getString(0)).jsonObject
                    put(identity.getValue("provider").jsonPrimitive.content to identity.getValue("type").jsonPrimitive.content,
                        Instant.ofEpochSecond(c.getLong(1)))
                }
            }
        }
    }
    /** A retry forgets only failed derived cache entries for current heads in this displayed
     * month. Original pages, revisions and previously proven producer identities are untouched. */
    fun retryCoverageProblems(from:Instant,until:Instant) = tx {
        require(from<until && java.time.Duration.between(from,until)<=java.time.Duration.ofDays(42))
        if(hasCoverageIndex)db.execSQL("DELETE FROM coverage_producers WHERE problem=? AND revision IN (SELECT r.id FROM heads h JOIN revisions r ON h.revision=r.id WHERE h.deleted=0 AND r.startSecond>=? AND r.startSecond<?)",
            arrayOf<Any?>(COVERAGE_PAGE_UNREADABLE,from.epochSecond,until.epochSecond))
    }
    /** Rebuild only a source page containing a current head in this date window. One page is
     * at most 8 MiB/250 records, and commits independently so cancellation is resumable.
     * The caller owns the total page/byte budget; no historical-all-years decode is hidden here.
     * A corrupt source page is recorded as unclassified, allowing later valid pages to proceed;
     * retryCoverageProblems makes those failures retryable without inventing unknown producers.
     * Null means no work fits the remaining byte budget, no page needs rebuilding, or no cache. */
    fun indexCoveragePage(from:Instant,until:Instant,byteBudget:Int=ArchiveLimits.MAX_PAGE_BYTES):Int? = tx {
        require(from<until && java.time.Duration.between(from,until)<=java.time.Duration.ofDays(42) && byteBudget in 1..ArchiveLimits.MAX_PAGE_BYTES)
        if(!hasCoverageIndex)return@tx null
        val pageId=sql("SELECT r.pageId FROM heads h JOIN revisions r ON h.revision=r.id LEFT JOIN coverage_producers c ON c.revision=r.id WHERE h.deleted=0 AND r.startSecond>=? AND r.startSecond<? AND (c.revision IS NULL OR c.rule<>?) ORDER BY r.startSecond,r.id LIMIT 1",
            from.epochSecond,until.epochSecond,COVERAGE_PRODUCER_RULE).use { c->if(c.moveToFirst())c.getString(0) else null } ?: return@tx null
        val pageBytes=sql("SELECT byteCount FROM pages WHERE id=?",pageId).use { c->check(c.moveToFirst());c.getInt(0).coerceIn(1,ArchiveLimits.MAX_PAGE_BYTES) }
        if(pageBytes>byteBudget)return@tx null
        val decoded=try { page(pageId) } catch(t:Throwable) {
            // Integrity/encoding failures are per-source-page problems. Storage, cancellation,
            // allocation and fatal failures still propagate to the outer local-read boundary.
            if(t is CancellationException || t !is IllegalArgumentException && t !is IllegalStateException)throw t
            db.execSQL("INSERT OR REPLACE INTO coverage_producers SELECT r.id,NULL,?,? FROM revisions r LEFT JOIN coverage_producers c ON c.revision=r.id WHERE r.pageId=? AND (c.revision IS NULL OR c.rule<>?)",
                arrayOf<Any?>(COVERAGE_PRODUCER_RULE,COVERAGE_PAGE_UNREADABLE,pageId,COVERAGE_PRODUCER_RULE))
            return@tx pageBytes
        }
        sql("SELECT id,item FROM revisions WHERE pageId=?",pageId).use { c->while(c.moveToNext()) {
            indexCoverageProducer(c.getString(0),decoded.upserts[c.getInt(1)])
        } }
        pageBytes
    }
    /** V2 coverage is an index-only presence read. No chunks, raw JSON, sample arrays or
     * derived browse payloads are decoded. Producer identities come from a tiny rebuildable
     * provenance index, with unindexed rows distinct from genuinely missing application names.
     * Current heads exclude cancelled staging,
     * superseded revisions and source deletions. Dates always come from the source index.
     * A record is counted on its source START date, never expanded across its envelope. */
    fun coverageWindow(from:java.time.LocalDate,through:java.time.LocalDate,zone:java.time.ZoneId,
        limit:Int=250_000):HealthCoverageWindow = synchronized(gate) {
        require(from<=through && java.time.temporal.ChronoUnit.DAYS.between(from,through)<=40 && limit in 1..250_000)
        val accumulator=HealthCoverageAccumulator(from,through,zone)
        val begin=from.atStartOfDay(zone).toInstant()
        val end=through.plusDays(1).atStartOfDay(zone).toInstant()
        var read=0
        var limited=false
        val producerColumns=if(hasCoverageIndex)
            "c.revision,c.application,c.rule,c.problem" else "NULL,NULL,NULL,NULL"
        val producerJoin=if(hasCoverageIndex) " LEFT JOIN coverage_producers c ON c.revision=r.id" else ""
        sql("SELECT r.recordKey,r.startSecond,$producerColumns FROM heads h JOIN revisions r ON h.revision=r.id$producerJoin WHERE h.deleted=0 AND r.startSecond>=? AND r.startSecond<? ORDER BY r.startSecond,r.id LIMIT ?",
            begin.epochSecond,end.epochSecond,limit+1).use { c->
            while(c.moveToNext()) {
                if(read++==limit) { limited=true;break }
                val recordKey=json.decodeFromString(RecordKey.serializer(),c.getString(0))
                val indexed=!c.isNull(2) && c.getString(4)==COVERAGE_PRODUCER_RULE && c.isNull(5)
                accumulator.add(recordKey.provider,recordKey.type,Instant.ofEpochSecond(c.getLong(1)),
                    if(c.isNull(3))null else c.getString(3),indexed,producerReadError=!c.isNull(5) && c.getString(5)==COVERAGE_PAGE_UNREADABLE)
            }
        }
        val bounds=HealthCoverage.sources.mapNotNull { source->
            // keys are encoded here by RecordKey.serializer in the canonical field order;
            // exact prefix comparison avoids LIKE's wildcard treatment of underscores.
            val provider=if(source==HealthImportSource.SAMSUNG_DIRECT)"samsung_direct" else "health_connect"
            val prefix="{\"provider\":\"$provider\","
            sql("SELECT MIN(r.startSecond),MAX(r.endSecond) FROM heads h JOIN revisions r ON h.revision=r.id WHERE h.deleted=0 AND substr(r.recordKey,1,length(?))=?",prefix,prefix).use { c->
                c.moveToFirst()
                if(c.isNull(0))null else source to (Instant.ofEpochSecond(c.getLong(0)) to Instant.ofEpochSecond(c.getLong(1)))
            }
        }.toMap()
        accumulator.finish(limited,bounds)
    }
    /** Index-only overview: never decode years of heart-rate samples to list 30 days of episodes. */
    fun measurementDays(from: Instant,until: Instant,zone: java.time.ZoneId,
        covered: List<Pair<Instant,Instant>> = emptyList()): Map<java.time.LocalDate,Int> = synchronized(gate) {
        require(from<until && java.time.Duration.between(from,until)<=java.time.Duration.ofDays(3661) && covered.size<=20_000)
        val intervals=covered.sortedBy { it.first };val prefix=ArrayList<Instant>()
        intervals.forEach { prefix.add(maxOf(prefix.lastOrNull() ?: it.second,it.second)) }
        fun contained(start: Instant,end: Instant): Boolean {
            var lo=0;var hi=intervals.size
            while(lo<hi) { val mid=(lo+hi)/2;if(intervals[mid].first<=start)lo=mid+1 else hi=mid }
            return lo>0 && prefix[lo-1]>=end && (end>start || prefix[lo-1]>start)
        }
        sql("SELECT r.startSecond,r.endSecond FROM heads h JOIN revisions r ON h.revision=r.id WHERE h.deleted=0 AND r.startSecond<? AND r.endSecond>=? AND r.type NOT IN ('ExerciseType','ExerciseSessionRecord','SleepType','SleepSessionRecord') LIMIT 1000001",until.epochSecond,from.epochSecond).use { c->
            val days=sortedMapOf<java.time.LocalDate,Int>();var count=0
            while(c.moveToNext()) {
                check(++count<=1_000_000) { "HEALTH_VIEW_LIMIT" }
                val start=Instant.ofEpochSecond(c.getLong(0));val end=Instant.ofEpochSecond(c.getLong(1))
                if(contained(start,end))continue
                val day=maxOf(from,start).atZone(zone).toLocalDate();days[day]=Math.addExact(days[day] ?: 0,1)
            }
            days
        }
    }
    fun pendingPage(id: String, ordinal: Int): ArchiveBatch = synchronized(gate) {
        val r=requireNotNull(run(id));require(ordinal in 0 until r.pages);page("$id:$ordinal")
    }
    fun links(parents: Set<RecordKey>?=null): List<HealthSourceLink> = synchronized(gate) {
        require(parents==null || parents.size<=20_000)
        val batches=parents?.map(::key)?.chunked(400) ?: listOf(null)
        val result=mutableListOf<HealthSourceLink>()
        batches.forEach { keys->
            val filter=keys?.let { " WHERE parentKey IN (${it.joinToString(",") { "?" }})" }.orEmpty()
            sql("SELECT parentKey,childKey,rule FROM links"+filter+" LIMIT 20001",*keys.orEmpty().toTypedArray()).use { c ->
                while(c.moveToNext()) {
                    check(result.size<20_000) { "HEALTH_LINK_LIMIT" }
                    result.add(HealthSourceLink(json.decodeFromString(RecordKey.serializer(),c.getString(0)),json.decodeFromString(RecordKey.serializer(),c.getString(1)),c.getString(2)))
                }
            }
        }
        result
    }
    fun setting(name: String): String? = synchronized(gate) { sql("SELECT payload FROM settings WHERE name=?",name).use { if(it.moveToFirst())it.getString(0) else null } }
    fun corrections(): HealthCorrections = synchronized(gate) {
        val encoded=setting("personal_corrections") ?: return@synchronized HealthCorrections()
        HealthCorrections(json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(HealthCorrection.serializer()),encoded))
    }
    fun correct(command: HealthCorrection) = tx(notifyReaders=true) {
        command.validate()
        val previous=corrections().history
        val existing=previous.firstOrNull { it.id==command.id }
        if(existing!=null) { require(existing==command) { "HEALTH_CORRECTION_ID_CONFLICT" };return@tx }
        val next=HealthCorrections(previous+command)
        val encoded=json.encodeToString(kotlinx.serialization.builtins.ListSerializer(HealthCorrection.serializer()),next.history)
        require(encoded.toByteArray().size<=900_000) { "HEALTH_CORRECTION_LIMIT" }
        setting("personal_corrections",encoded)
    }
    private fun hcCheckpointName(type: String): String {
        require(type.matches(Regex("[A-Za-z][A-Za-z0-9]{0,59}")))
        return "hc_checkpoint."+type.lowercase(java.util.Locale.ROOT)
    }
    // Rebuildable provider cache in the existing encrypted derivation table. Provenance
    // lives in the provider-specific scope; payloads contain the six daily-value fields.
    // Private scopes use created as an indexed civil-day sort key, not an audit timestamp.
    private fun providerDailyPrefix(source:String)=when(source) {
        "health_connect" -> "hc_daily_total_v1|"
        "samsung_direct" -> "samsung_daily_total_v1|"
        else -> error("HEALTH_DAILY_TOTAL_SOURCE")
    }
    private fun providerDailyScope(source:String,zone:java.time.ZoneId)=providerDailyPrefix(source)+zone.normalized().id
    private fun hcDailyDay(day:java.time.LocalDate)=
        (day.toEpochDay()-java.time.LocalDate.MIN.toEpochDay()).toString().padStart(12,'0')
    private fun providerDailyId(row:HealthProviderDailyTotal)=ArchiveCodec.sha256(
        JsonArray(listOf(providerDailyScope(row.source,java.time.ZoneId.of(row.zone)),row.day,row.type).map(::JsonPrimitive)).toString().toByteArray())

    /** Compatibility API: callers and portable HC cache payloads keep their six-field shape. */
    fun putHealthConnectDailyTotals(rows:List<HealthConnectDailyTotal>,expectedTicket:String?=null,
        checkActive:()->Unit={}) = putHealthProviderDailyTotals(rows.map {it.withSource("health_connect")},expectedTicket,checkActive)

    /** Atomic replacement within a provider only. A timestamp never chooses between providers.
     * Samsung writes require its existing manual ticket; no raw record or HC origin is invented. */
    fun putHealthProviderDailyTotals(rows:List<HealthProviderDailyTotal>,expectedTicket:String?=null,
        checkActive:()->Unit={}) = tx(notifyReaders=true) {
        require(rows.size<=112) {"HEALTH_DAILY_TOTAL_BATCH_LIMIT"}
        require(rows.map {it.source}.distinct().size<=1) {"HEALTH_DAILY_TOTAL_SOURCE"}
        checkActive()
        val source=rows.firstOrNull()?.source ?: if(expectedTicket!=null &&
            setting("samsung_manual_import_job")==expectedTicket)"samsung_direct" else "health_connect"
        val ticketSetting=if(source=="samsung_direct")"samsung_manual_import_job" else "hc_manual_import_job"
        check(source!="samsung_direct" || expectedTicket!=null) {"HEALTH_MANUAL_IMPORT_RETIRED"}
        if(expectedTicket!=null) {
            check(setting(ticketSetting)==expectedTicket) {"HEALTH_MANUAL_IMPORT_RETIRED"}
            val valid=try {
                val owner=if(source=="samsung_direct")samsungOwner(expectedTicket) else json.parseToJsonElement(expectedTicket).jsonObject
                val choice=owner.getValue("choice").jsonObject
                val selected=choice.getValue(if(source=="samsung_direct")"families" else "types").jsonArray.map {it.jsonPrimitive.content}.toSet()
                val zone=java.time.ZoneId.of(choice.getValue("zone").jsonPrimitive.content).normalized()
                val from=java.time.LocalDate.parse(choice.getValue("from").jsonPrimitive.content)
                val until=java.time.LocalDate.parse(choice.getValue("until").jsonPrimitive.content)
                owner["phase"]?.jsonPrimitive?.content=="RUNNING" &&
                    choice["automatic"]?.jsonPrimitive?.booleanOrNull!=true &&
                    owner["token"]?.jsonPrimitive?.content?.matches(Regex("[a-f0-9]{32}"))==true &&
                    rows.all { (if(source=="samsung_direct")samsungDailyFamily(it.type) else it.type) in selected &&
                        java.time.ZoneId.of(it.zone).normalized()==zone &&
                        java.time.LocalDate.parse(it.day)>=from && java.time.LocalDate.parse(it.day)<until}
            } catch(_:Exception) {false}
            check(valid) {"HEALTH_MANUAL_IMPORT_RETIRED"}
        }
        var used=setting("derivation_bytes")?.toLong() ?: sql(
            "SELECT COALESCE(SUM(length(CAST(payload AS BLOB))),0) FROM derivations").use {it.moveToFirst();it.getLong(0)}
        var changed=false
        rows.forEach {row->
            checkActive()
            val id=providerDailyId(row)
            val scope=providerDailyScope(row.source,java.time.ZoneId.of(row.zone))
            val previous=sql("SELECT scope,payload FROM derivations WHERE id=?",id).use {
                if(!it.moveToFirst())null else {
                    check(it.getString(0)==scope) {"HEALTH_DAILY_TOTAL_CACHE_CONFLICT"}
                    it.getString(1)
                }
            }
            if(previous!=null) {
                val known=json.decodeFromString(HealthConnectDailyTotal.serializer(),previous).withSource(source)
                check(providerDailyId(known)==id) {"HEALTH_DAILY_TOTAL_CACHE_CONFLICT"}
                if(Instant.parse(row.readAt)<=Instant.parse(known.readAt))return@forEach
            }
            val payload=json.encodeToString(HealthConnectDailyTotal.serializer(),row.withoutSource())
            val next=used-(previous?.toByteArray()?.size ?: 0)+payload.toByteArray().size
            check(next in 0..64L*1024*1024) {"HEALTH_DERIVATION_BUDGET"}
            checkActive()
            db.execSQL("INSERT OR REPLACE INTO derivations(id,scope,created,payload) VALUES(?,?,?,?)",
                arrayOf<Any?>(id,scope,hcDailyDay(java.time.LocalDate.parse(row.day)),payload))
            used=next;changed=true
        }
        if(changed) {
            setting("derivation_bytes",used.toString())
            browseProjectionWrite {dashboardProjectionStore.invalidatePresentation()}
        }
        checkActive()
        if(expectedTicket!=null)check(setting(ticketSetting)==expectedTicket) {"HEALTH_MANUAL_IMPORT_RETIRED"}
    }

    private fun samsungDailyFamily(type:String)=when(type) {
        "StepsRecord" -> "TOTAL:STEPS_TOTAL"
        "DistanceRecord" -> "TOTAL:ACTIVITY_SUMMARY_TOTAL_DISTANCE"
        "ActiveCaloriesBurnedRecord" -> "TOTAL:ACTIVITY_SUMMARY_TOTAL_ACTIVE_CALORIES_BURNED"
        "TotalCaloriesBurnedRecord" -> "TOTAL:ACTIVITY_SUMMARY_TOTAL_CALORIES_BURNED"
        else -> error("HEALTH_DAILY_TOTAL_UNIT")
    }
    private fun HealthConnectDailyTotal.withSource(source:String)=
        HealthProviderDailyTotal(source,type,day,zone,value,unit,readAt)
    private fun HealthProviderDailyTotal.withoutSource()=HealthConnectDailyTotal(type,day,zone,value,unit,readAt)

    fun healthConnectDailyTotals(from:java.time.LocalDate,until:java.time.LocalDate,zone:java.time.ZoneId):List<HealthConnectDailyTotal> =
        readProviderDailyTotals("health_connect",from,until,zone).map {it.withoutSource()}

    /** Both sources retain their own rows; selection belongs to the consumer, never addition.
     * A combined read shares the existing 20k-row budget instead of doubling it per source. */
    fun healthProviderDailyTotals(from:java.time.LocalDate,until:java.time.LocalDate,zone:java.time.ZoneId):List<HealthProviderDailyTotal> = synchronized(gate) {
        val hc=readProviderDailyTotals("health_connect",from,until,zone)
        val samsung=readProviderDailyTotals("samsung_direct",from,until,zone,20_000-hc.size)
        hc+samsung
    }
    private fun readProviderDailyTotals(source:String,from:java.time.LocalDate,until:java.time.LocalDate,
        zone:java.time.ZoneId,limit:Int=20_000):List<HealthProviderDailyTotal> = synchronized(gate) {
        require(java.time.temporal.ChronoUnit.DAYS.between(from,until) in 1..36_601) {"HEALTH_DAILY_TOTAL_WINDOW_LIMIT"}
        val scope=providerDailyScope(source,zone)
        sql("SELECT id,payload FROM derivations WHERE scope=? AND created>=? AND created<? ORDER BY created,id LIMIT ?",
            scope,hcDailyDay(from),hcDailyDay(until),limit+1).use {cursor->
            buildList {
                while(cursor.moveToNext()) {
                    check(size<limit) {"HEALTH_VIEW_LIMIT"}
                    val row=json.decodeFromString(HealthConnectDailyTotal.serializer(),cursor.getString(1)).withSource(source)
                    val day=java.time.LocalDate.parse(row.day)
                    check(providerDailyId(row)==cursor.getString(0) && providerDailyScope(row.source,java.time.ZoneId.of(row.zone))==scope &&
                        day>=from && day<until) {"HEALTH_DAILY_TOTAL_CACHE_CONFLICT"}
                    add(row.copy(zone=zone.id))
                }
            }
        }
    }

    /** Portable format intentionally excludes every rebuildable provider cache. */
    private fun invalidateHealthConnectDailyTotals() {
        val sources=listOf("health_connect","samsung_direct")
        if(sources.none {source->
            val prefix=providerDailyPrefix(source)
            sql("SELECT 1 FROM derivations WHERE scope>=? AND scope<? LIMIT 1",prefix,prefix.dropLast(1)+"}").use {it.moveToFirst()}
        })return
        for(source in sources) {
            val prefix=providerDailyPrefix(source)
            db.execSQL("DELETE FROM derivations WHERE scope>=? AND scope<?",arrayOf<Any?>(prefix,prefix.dropLast(1)+"}"))
        }
        val used=sql("SELECT COALESCE(SUM(length(CAST(payload AS BLOB))),0) FROM derivations").use {it.moveToFirst();it.getLong(0)}
        setting("derivation_bytes",used.toString())
    }

    fun healthConnectCheckpoint(type: String)=setting(hcCheckpointName(type))
    /** Only small reference/rule projections belong here; all payloads remain under SQLCipher.
     * Identical rebuilds are idempotent. Changed associations append an audit revision. */
    fun recordDerivations(entries: List<Pair<String,JsonObject>>,now: Instant=Instant.now()) = tx {
        require(entries.size<=20_000)
        val encoded=entries.map { (scope,payload)->
            require(scope.length in 1..180)
            payload.toString().also { require(it.toByteArray().size<=256*1024) { "HEALTH_DERIVATION_LIMIT" } }.let { Triple(scope,it,ArchiveCodec.sha256((scope+"|"+it).toByteArray())) }
        }
        check(encoded.sumOf { it.second.toByteArray().size.toLong() }<=8L*1024*1024) { "HEALTH_DERIVATION_LIMIT" }
        val unique=encoded.distinctBy { it.third }
        val existing=mutableSetOf<String>()
        unique.map { it.third }.chunked(400).forEach { ids->
            sql("SELECT id FROM derivations WHERE id IN (${ids.joinToString { "?" }})",*ids.toTypedArray()).use { c->while(c.moveToNext())existing.add(c.getString(0)) }
        }
        val fresh=unique.filter { it.third !in existing }
        val used=setting("derivation_bytes")?.toLong() ?: sql("SELECT COALESCE(SUM(length(CAST(payload AS BLOB))),0) FROM derivations").use { it.moveToFirst();it.getLong(0) }
        val added=fresh.sumOf { it.second.toByteArray().size.toLong() }
        // Never erase old evidence to make room. The UI keeps the raw path available and explicitly
        // reports an unavailable audit when this independent metadata budget is exhausted.
        check(used+added<=64L*1024*1024) { "HEALTH_DERIVATION_BUDGET" }
        fresh.forEach { (scope,payload,id)->db.execSQL("INSERT INTO derivations VALUES(?,?,?,?)",arrayOf<Any?>(id,scope,now.toString(),payload)) }
        setting("derivation_bytes",(used+added).toString())
    }
    fun derivations(scope: String): List<JsonObject> = synchronized(gate) {
        sql("SELECT payload FROM derivations WHERE scope=? ORDER BY created DESC LIMIT 100",scope).use { c->
            buildList { while(c.moveToNext())add(Json.parseToJsonElement(c.getString(0)).jsonObject) }
        }
    }
    /** Read/modify/write of one control setting shares the archive transaction gate. */
    fun updateSetting(name: String, update: (String?) -> String?): String? = tx(notifyReaders=name=="personal_corrections") {
        val value = update(setting(name))
        setting(name, value)
        value
    }
    /** These three disposable projections are optional. Leave their write to a later read
     * when a source stamp is active; no canonical/source/consent setting can use this path. */
    fun trySaveFineProjectionCache(name:String,value:String):Boolean = synchronized(gate) {
        require(name in setOf("health_fine_cache_a","health_fine_cache_b","health_fine_cache_c"))
        require(value.length<=1_000_000)
        if(activeStreamingStamps>0)false else {setting(name,value);true}
    }
    fun setting(name: String, value: String?) = tx(notifyReaders=name=="personal_corrections") {
        val previousCommands=if(name=="personal_corrections" && !dashboardProjectionPreview)corrections().history else emptyList()
        val canonicalHcCheckpoint = name.startsWith("hc_checkpoint.") &&
            name.removePrefix("hc_checkpoint.").matches(Regex("[a-z][a-z0-9]{0,59}"))
        require(name.matches(Regex("[a-z_.]{1,80}")) || canonicalHcCheckpoint)
        if(value==null)db.execSQL("DELETE FROM settings WHERE name=?",arrayOf<Any?>(name))
        else { require(value.length<=1_000_000);db.execSQL("INSERT OR REPLACE INTO settings VALUES(?,?)",arrayOf<Any?>(name,value)) }
        if(name=="personal_corrections" && !dashboardProjectionPreview) {
            val nextCommands=corrections().history
            val changed=(previousCommands.filter {it !in nextCommands}+nextCommands.filter {it !in previousCommands}).distinctBy {it.id}
            if(changed.isNotEmpty())browseProjectionWrite {
                changed.forEach {dashboardProjectionStore.correction(it)}
                dashboardProjectionStore.finish()
                dashboardProjectionStore.invalidatePresentation()
            }
        }
    }
    fun cancel(id: String, userConfirmed: Boolean, source: HealthImportSource? = null) = tx {
        require(userConfirmed)
        val item=sql("SELECT payload,status FROM imports WHERE id=?",id).use { c->
            check(c.moveToFirst())
            val payload=c.getString(0)
            val decoded=try { Json.parseToJsonElement(payload) as? JsonObject } catch(_: IllegalArgumentException) { null }
            check((decoded?.get("status") as? JsonPrimitive)?.contentOrNull!="CONFIRMED") { "HEALTH_IMPORT_ALREADY_CONFIRMED" }
            pending(id,payload,c.getString(1))
        }
        check(item.storedStatus !in setOf("CONFIRMED","CANCELLED")) { "HEALTH_IMPORT_NOT_PENDING" }
        if(source!=null)check(source!=HealthImportSource.UNKNOWN && item.source==source) { "HEALTH_IMPORT_SOURCE_MISMATCH" }
        // Also reject inconsistent/corrupt metadata pointing to already-confirmed source pages.
        check(!sql("SELECT 1 FROM revisions r JOIN pages p ON r.pageId=p.id WHERE p.runId=? LIMIT 1",id).use { it.moveToFirst() }) { "HEALTH_IMPORT_ALREADY_CONFIRMED" }
        val reclaimed=sql("SELECT COALESCE(SUM(byteCount),0) FROM pages WHERE runId=?",id).use { it.moveToFirst();it.getLong(0) }
        db.execSQL("DELETE FROM chunks WHERE pageId IN (SELECT id FROM pages WHERE runId=?)",arrayOf<Any?>(id))
        db.execSQL("DELETE FROM pages WHERE runId=?",arrayOf<Any?>(id));db.execSQL("DELETE FROM pending_keys WHERE runId=?",arrayOf<Any?>(id))
        setting("raw_bytes",(requireNotNull(setting("raw_bytes")).toLong()-reclaimed).toString())
        if(item.run!=null)save(requireNotNull(item.run).copy(status=HealthImportStatus.CANCELLED,tasks=emptyList()))
        else db.execSQL("UPDATE imports SET status='CANCELLED' WHERE id=?",arrayOf<Any?>(id))
    }
    fun clear(userConfirmed: Boolean) = tx(notifyReaders=true) {
        require(userConfirmed)
        (listOfNotNull(if(hasCoverageIndex)"coverage_producers" else null) + listOf("browse_records","browse_pages","browse_pending","heads","revisions","links","chunks","pages","imports","pending_keys","derivations","settings")).forEach { db.execSQL("DELETE FROM $it") }
        browseProjectionWrite {dashboardProjectionStore.clear()}
        setting("raw_bytes","0")
        fineSessions.keys.toList().forEach {it.close()};fineSessions.clear()
        correctionStampCache=null
    }
}
