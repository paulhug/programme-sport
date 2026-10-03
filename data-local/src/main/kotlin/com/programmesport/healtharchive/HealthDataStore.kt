package com.programmesport.healtharchive

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SimpleSQLiteQuery
import java.time.Instant
import java.util.UUID
import kotlinx.serialization.json.*

/** SQLCipher in production. Each transaction commits the raw chunks AND its exact resume cursor.
 * Pending reads are never returned by current(). All source revisions remain auditable. */
class HealthDataStore(private val db: SupportSQLiteDatabase) {
    companion object {
        private val gate = Any()
        private val json = Json { encodeDefaults = true }
        private const val CHUNK = 256 * 1024 // below Android CursorWindow limits, including 8 MiB records
        const val MAX_BYTES = 1024L * 1024 * 1024
        const val MAX_PAGES = 100_000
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
        }
    }
    private fun key(k: RecordKey) = json.encodeToString(RecordKey.serializer(), k)
    private fun runText(r: HealthImportRun) = json.encodeToString(HealthImportRun.serializer(), r)
    private fun sql(s: String, vararg args: Any?) = db.query(SimpleSQLiteQuery(s,args))
    private fun save(r: HealthImportRun) { val encoded=runText(r);check(encoded.toByteArray().size<=1_500_000) { "HEALTH_IMPORT_TASK_LIMIT" };db.execSQL("INSERT OR REPLACE INTO imports VALUES(?,?)", arrayOf<Any?>(r.id,encoded)) }
    private fun <T> tx(commit: Boolean = true, block: () -> T): T = synchronized(gate) {
        db.beginTransaction()
        try { block().also { if(commit) db.setTransactionSuccessful() } } finally { db.endTransaction() }
    }
    fun run(id: String): HealthImportRun? = synchronized(gate) {
        sql("SELECT payload FROM imports WHERE id=?",id).use { if(it.moveToFirst()) json.decodeFromString(HealthImportRun.serializer(),it.getString(0)) else null }
    }
    fun runs(): List<HealthImportRun> = synchronized(gate) {
        sql("SELECT payload FROM imports ORDER BY rowid DESC LIMIT 100").use { c -> buildList { while(c.moveToNext()) add(json.decodeFromString(HealthImportRun.serializer(),c.getString(0))) } }
    }
    fun begin(request: JsonObject, tasks: List<HealthImportTask>, now: Instant = Instant.now()): HealthImportRun = tx {
        require(tasks.isNotEmpty() && tasks.size <= 50_000 && tasks.map { it.id }.distinct().size == tasks.size)
        require(tasks.all { it.cursor == null })
        HealthImportRun(UUID.randomUUID().toString().replace("-",""),request,tasks,now.toString()).also(::save)
    }
    fun pause(id: String, code: String? = null) = tx {
        val r=requireNotNull(run(id))
        if(r.status == HealthImportStatus.READING || r.status == HealthImportStatus.PAUSED) {
            require(code == null || code.matches(Regex("[A-Z_]{1,80}"))) // codes only, never SDK messages
            save(r.copy(status=HealthImportStatus.PAUSED,errorCodes=(r.errorCodes + listOfNotNull(code)).takeLast(100)))
        }
    }
    fun resume(id: String) = tx {
        val r=requireNotNull(run(id));require(r.status in setOf(HealthImportStatus.READING,HealthImportStatus.PAUSED))
        save(r.copy(status=HealthImportStatus.READING))
    }
    fun append(id: String, taskId: String, batch: ArchiveBatch, extraTasks: List<HealthImportTask> = emptyList()): HealthImportRun = tx {
        val r=requireNotNull(run(id)); check(r.status==HealthImportStatus.READING)
        val task=r.tasks.single { it.id==taskId }
        require(batch.before.generation==id && batch.requestContext==task.spec)
        if(task.cursor==null) require(batch.before.page==0L && batch.before.token==null) else require(batch.before==task.cursor)
        check(r.pages<MAX_PAGES) { "HEALTH_IMPORT_PAGE_LIMIT" }
        val bytes=ArchiveCodec.encode(batch)
        val used=sql("SELECT COALESCE(SUM(byteCount),0) FROM pages").use { it.moveToFirst();it.getLong(0) }
        check(used+bytes.size<=MAX_BYTES) { "HEALTH_IMPORT_STORAGE_LIMIT" }
        val token=batch.after.token?.let { ArchiveCodec.sha256(it.toByteArray()) }
        if(!batch.after.complete && token!=null) {
            val cycle=sql("SELECT 1 FROM pages WHERE runId=? AND task=? AND nextHash=? LIMIT 1",id,taskId,token).use { it.moveToFirst() }
            check(!cycle) { "HEALTH_CURSOR_CYCLE" }
        }
        val pageId="$id:${r.pages}"
        db.execSQL("INSERT INTO pages VALUES(?,?,?,?,?,?,?)", arrayOf<Any?>(pageId,id,r.pages,taskId,token,bytes.size,ArchiveCodec.sha256(bytes)))
        try { var offset=0;var n=0;while(offset<bytes.size) {
            val body=bytes.copyOfRange(offset,minOf(offset+CHUNK,bytes.size))
            db.execSQL("INSERT INTO chunks VALUES(?,?,?)",arrayOf<Any?>(pageId,n++,body));body.fill(0);offset+=CHUNK
        } } finally { bytes.fill(0) }
        val tasks=r.tasks.map { if(it.id==taskId) it.copy(cursor=batch.after) else it }.toMutableList()
        val ids=tasks.map { it.id }.toMutableSet()
        extraTasks.forEach { if(ids.add(it.id)) { require(it.cursor==null);tasks.add(it) } }
        require(tasks.size<=50_000) { "HEALTH_IMPORT_TASK_LIMIT" }
        val done=tasks.all { it.cursor?.complete==true }
        r.copy(tasks=tasks,pages=r.pages+1,records=r.records+batch.upserts.size,deletions=r.deletions+batch.deletions.size,
            status=if(done) HealthImportStatus.REVIEW else HealthImportStatus.READING,
            finishedAt=if(done) Instant.now().toString() else null).also(::save)
    }
    private fun page(id: String): ArchiveBatch {
        val expected=sql("SELECT byteCount,digest FROM pages WHERE id=?",id).use { check(it.moveToFirst());it.getInt(0) to it.getString(1) }
        require(expected.first in 1..ArchiveLimits.MAX_PAGE_BYTES)
        val bytes=ByteArray(expected.first); var offset=0;var n=0
        sql("SELECT n,body FROM chunks WHERE pageId=? ORDER BY n",id).use { c -> while(c.moveToNext()) {
            check(c.getInt(0)==n++);val b=c.getBlob(1);check(b.size<=CHUNK && offset+b.size<=bytes.size)
            b.copyInto(bytes,offset);offset+=b.size;b.fill(0)
        } }
        return try { check(offset==bytes.size && ArchiveCodec.sha256(bytes)==expected.second);ArchiveCodec.decode(bytes) } finally { bytes.fill(0) }
    }
    private fun sources(ids: List<String>): List<VersionedHealthRecord> {
        // Cache one page only: bounded memory even for large 8 MiB provider pages.
        var previous: String?=null;var decoded: ArchiveBatch?=null
        return ids.mapNotNull { id ->
            sql("SELECT pageId,item FROM revisions WHERE id=?",id).use { c ->
                if(!c.moveToFirst()) null else {
                    val pageId=c.getString(0)
                    if(pageId!=previous) { decoded=page(pageId);previous=pageId }
                    VersionedHealthRecord(id,requireNotNull(decoded).upserts[c.getInt(1)])
                }
            }
        }
    }
    fun source(revision: String): VersionedHealthRecord? = synchronized(gate) {
        sql("SELECT pageId,item FROM revisions WHERE id=?",revision).use { c ->
            if(!c.moveToFirst()) null else VersionedHealthRecord(revision,page(c.getString(0)).upserts[c.getInt(1)])
        }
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
    private fun apply(id: String, commit: Boolean): HealthImportReport = tx(commit) {
        val r=requireNotNull(run(id));check(r.status==HealthImportStatus.REVIEW || r.status==HealthImportStatus.CONFIRMED)
        if(r.status==HealthImportStatus.CONFIRMED)return@tx requireNotNull(r.report)
        var fresh=0;var known=0;var updated=0;var conflict=0;var stale=0;var deleted=0
        var cachedPageId: String?=null;var cachedPage: ArchiveBatch?=null
        fun oldSource(id: String): RawHealthRecord? = sql("SELECT pageId,item FROM revisions WHERE id=?",id).use { c ->
            if(!c.moveToFirst())null else {
                val pageId=c.getString(0)
                if(cachedPageId!=pageId) { cachedPage=page(pageId);cachedPageId=pageId }
                requireNotNull(cachedPage).upserts[c.getInt(1)]
            }
        }
        for(n in 0 until r.pages) {
            val pageId="$id:$n";val batch=page(pageId)
            batch.upserts.forEachIndexed { index, incoming ->
                val k=key(incoming.key);val old=head(k)
                val fingerprint=ArchiveCodec.sourceFingerprint(incoming)
                val revision=ArchiveCodec.sha256((k+"|"+fingerprint+"|"+incoming.sourceChangedAt.orEmpty()).toByteArray())
                val previous=old?.revision?.let(::oldSource)
                val decision=ArchiveRevisions.decide(previous,incoming,previous?.let(ArchiveCodec::sourceFingerprint)==fingerprint,
                    old?.deleted==true,batch.mode,old?.deletedAt)
                db.execSQL("INSERT OR IGNORE INTO revisions VALUES(?,?,?,?,?,?,?)",arrayOf<Any?>(revision,k,pageId,index,
                    Instant.parse(incoming.time.start).epochSecond,Instant.parse(incoming.time.end ?: incoming.time.start).epochSecond,decision.name))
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
            }
            batch.deletions.forEach { deletion ->
                val k=key(deletion.key);val old=head(k)
                val changed=old?.revision?.let { oldSource(it)?.let { raw -> raw.sourceChangedAt ?: raw.provenance.modifiedAt } }
                if(batch.mode!=ImportMode.ORDERED_CHANGES || deletion.sourceDeletedAt==null) conflict++
                else if(listOfNotNull(changed,old?.deletedAt).any { Instant.parse(deletion.sourceDeletedAt)<=Instant.parse(it) }) stale++
                else {
                    db.execSQL("INSERT OR REPLACE INTO heads VALUES(?,?,1,?)",arrayOf<Any?>(k,old?.revision,deletion.sourceDeletedAt));deleted++
                }
            }
            val taskId=sql("SELECT task FROM pages WHERE id=?",pageId).use { it.moveToFirst();it.getString(0) }
            r.tasks.single { it.id==taskId }.parent?.let { parent -> batch.upserts.forEach { child ->
                db.execSQL("INSERT OR IGNORE INTO links VALUES(?,?,?)",arrayOf<Any?>(key(parent),key(child.key),"samsung-associated-v1"))
            } }
        }
        val report=HealthImportReport(r.records,fresh,known,updated,conflict,stale,deleted)
        if(commit) save(r.copy(status=HealthImportStatus.CONFIRMED,report=report))
        report
    }
    /** Indexed overlap lookup; the precise Instant comparison is done by the contextualizer. */
    fun current(from: Instant, until: Instant, limit: Int = 10_000): HealthRecordWindow = synchronized(gate) {
        require(from<until && limit in 1..20_000)
        val ids=sql("SELECT r.id FROM heads h JOIN revisions r ON h.revision=r.id WHERE h.deleted=0 AND r.startSecond<? AND r.endSecond>=? ORDER BY r.pageId,r.item LIMIT ?",
            until.epochSecond+1,from.epochSecond,limit+1).use { c -> buildList { while(c.moveToNext()) add(c.getString(0)) } }
        HealthRecordWindow(sources(ids.take(limit)),ids.size>limit)
    }
    fun pendingPage(id: String, ordinal: Int): ArchiveBatch = synchronized(gate) {
        val r=requireNotNull(run(id));require(ordinal in 0 until r.pages);page("$id:$ordinal")
    }
    fun links(): List<HealthSourceLink> = synchronized(gate) {
        sql("SELECT parentKey,childKey,rule FROM links").use { c -> buildList { while(c.moveToNext()) add(HealthSourceLink(
            json.decodeFromString(RecordKey.serializer(),c.getString(0)),json.decodeFromString(RecordKey.serializer(),c.getString(1)),c.getString(2))) } }
    }
    fun setting(name: String): String? = synchronized(gate) { sql("SELECT payload FROM settings WHERE name=?",name).use { if(it.moveToFirst())it.getString(0) else null } }
    fun setting(name: String, value: String?) = tx {
        require(name.matches(Regex("[a-z_.]{1,80}")))
        if(value==null)db.execSQL("DELETE FROM settings WHERE name=?",arrayOf<Any?>(name))
        else { require(value.length<=1_000_000);db.execSQL("INSERT OR REPLACE INTO settings VALUES(?,?)",arrayOf<Any?>(name,value)) }
    }
    fun cancel(id: String, userConfirmed: Boolean) = tx {
        require(userConfirmed);val r=requireNotNull(run(id));check(r.status!=HealthImportStatus.CONFIRMED)
        db.execSQL("DELETE FROM chunks WHERE pageId IN (SELECT id FROM pages WHERE runId=?)",arrayOf<Any?>(id))
        db.execSQL("DELETE FROM pages WHERE runId=?",arrayOf<Any?>(id));save(r.copy(status=HealthImportStatus.CANCELLED,tasks=emptyList()))
    }
    fun clear(userConfirmed: Boolean) = tx {
        require(userConfirmed)
        listOf("heads","revisions","links","chunks","pages","imports","settings").forEach { db.execSQL("DELETE FROM $it") }
    }
}
