package com.programmesport.healtharchive

import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteDatabase
import com.programmesport.InputLimits
import com.programmesport.PortableHealthBackup
import java.io.*
import java.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.*

@Serializable data class HealthBackupInventory(val schema:Int=1,val createdAt:String,
    val pages:Int,val revisions:Int,val heads:Int,val deleted:Int,val links:Int,val corrections:Int) {
    override fun toString()="HealthBackupInventory(REDACTED)"
}
@Serializable data class HealthRestoreReport(val inventory:HealthBackupInventory,val addedRevisions:Int,
    val alreadyKnownRevisions:Int,val addedHeads:Int,val retainedLocalHeads:Int,val addedCorrections:Int) {
    override fun toString()="HealthRestoreReport(REDACTED)"
}
@Serializable data class HealthRestoreReceipt(val restoredAt:String,val report:HealthRestoreReport) {
    override fun toString()="HealthRestoreReceipt(REDACTED)"
}
@Serializable private data class PortableHead(val key:RecordKey,val revision:String?,val deleted:Boolean,val deletedAt:String?)
@Serializable private data class PortableLink(val parent:RecordKey,val child:RecordKey,val rule:String)
private data class RestoringRecord(val raw:RawHealthRecord,val decision:String,val revision:String)

/** Logical portable snapshot: immutable source revisions, current heads/tombstones, source links
 * and personal decisions. Provider tokens, unfinished imports, derived audit and auto-sync consent
 * are intentionally excluded. Existing heads and existing personal decisions win on merge.
 * Both preview (rollback) and confirmed merge verify the ENTIRE container in one DB transaction. */
object HealthPortableStore {
    /** Local-only completion ledger. It contains ciphertext digests and flags, never passwords,
     * source URIs or health payloads. Explicit retries resume; nothing runs at application start. */
    fun unifiedRestoreProgress(data:HealthDataStore,id:String):Pair<Boolean,Boolean> = data.portableTransaction(false) {
        require(id.matches(Regex("[0-9a-f]{64}")))
        val all=data.setting("unified_backup_completed")?.let {Json.parseToJsonElement(it).jsonObject}
        val entry=all?.get(id) as? JsonObject
        (entry?.get("journal")?.jsonPrimitive?.booleanOrNull==true) to (entry?.get("health")?.jsonPrimitive?.booleanOrNull==true)
    }
    fun checkUnifiedRestoreProgressCapacity(data:HealthDataStore,id:String) = data.portableTransaction(false) {
        require(id.matches(Regex("[0-9a-f]{64}")))
        val all=data.setting("unified_backup_completed")?.let {Json.parseToJsonElement(it).jsonObject} ?: JsonObject(emptyMap())
        val proposed=JsonObject(all+(id to buildJsonObject {put("journal",true);put("health",true)})).toString()
        check(proposed.length<=1_000_000) {"UNIFIED_BACKUP_PROGRESS_LIMIT"}
    }
    fun markUnifiedRestoreProgress(data:HealthDataStore,id:String,journal:Boolean,health:Boolean) = data.portableTransaction(true) {
        require(id.matches(Regex("[0-9a-f]{64}")))
        val all=data.setting("unified_backup_completed")?.let {Json.parseToJsonElement(it).jsonObject} ?: JsonObject(emptyMap())
        val before=all[id] as? JsonObject
        val entry=buildJsonObject {
            put("journal",journal || before?.get("journal")?.jsonPrimitive?.booleanOrNull==true)
            put("health",health || before?.get("health")?.jsonPrimitive?.booleanOrNull==true)
        }
        val encoded=JsonObject(all+(id to entry)).toString()
        check(encoded.length<=1_000_000) {"UNIFIED_BACKUP_PROGRESS_LIMIT"}
        data.setting("unified_backup_completed",encoded)
    }
    private val json=Json { encodeDefaults=true;ignoreUnknownKeys=false }
    private val magic="PSHSNAP1".toByteArray(Charsets.US_ASCII)
    private const val MAX_ROWS=2_000_000
    private const val FORMAT="HEALTH_BACKUP_FORMAT"
    private val decisions=RevisionDecision.entries.map { it.name }.toSet()+"RESTORED"
    private fun query(db:SupportSQLiteDatabase,sql:String,vararg args:Any?)=db.query(SimpleSQLiteQuery(sql,args))
    private fun count(db:SupportSQLiteDatabase,sql:String)=query(db,sql).use { it.moveToFirst();it.getLong(0).also { n->require(n in 0..MAX_ROWS.toLong()) { "HEALTH_BACKUP_ROW_LIMIT" } }.toInt() }
    private fun key(k:RecordKey)=json.encodeToString(RecordKey.serializer(),k)
    fun lastRestore(data:HealthDataStore):HealthRestoreReceipt?=data.setting("health_restore_receipt")?.let { json.decodeFromString(HealthRestoreReceipt.serializer(),it) }
    private fun validate(i:HealthBackupInventory) {
        require(i.schema==1) { "HEALTH_BACKUP_VERSION" };Instant.parse(i.createdAt)
        require(i.pages in 0..HealthDataStore.MAX_PAGES && i.revisions in 0..MAX_ROWS && i.heads in 0..MAX_ROWS && i.deleted in 0..i.heads &&
            i.links in 0..MAX_ROWS && i.corrections in 0..HealthCorrections.MAX_COMMANDS) { "HEALTH_BACKUP_ROW_LIMIT" }
    }
    private fun bytes(out:DataOutputStream,bytes:ByteArray) { out.writeInt(bytes.size);out.write(bytes) }
    private fun text(out:DataOutputStream,text:String) { val bytes=text.toByteArray();try { bytes(out,bytes) } finally { bytes.fill(0) } }
    private fun bytes(input:DataInputStream,max:Int):ByteArray {
        val n=input.readInt();require(n in 1..max) { FORMAT };return ByteArray(n).also(input::readFully)
    }
    private fun text(input:DataInputStream,max:Int):String {
        val bytes=bytes(input,max)
        return try { InputLimits.utf8(bytes).also { InputLimits.json(it,max) } } finally { bytes.fill(0) }
    }

    fun export(data:HealthDataStore,destination:OutputStream,encryptedSpool:File,password:CharArray,checkActive:()->Unit={}):HealthBackupInventory =
        data.portableTransaction(false) { db->
            val corrections=data.corrections().history
            val inventory=HealthBackupInventory(createdAt=Instant.now().toString(),
                pages=count(db,"SELECT COUNT(DISTINCT pageId) FROM revisions"),revisions=count(db,"SELECT COUNT(*) FROM revisions"),
                heads=count(db,"SELECT COUNT(*) FROM heads"),deleted=count(db,"SELECT COUNT(*) FROM heads WHERE deleted=1"),
                links=count(db,"SELECT COUNT(*) FROM links"),corrections=corrections.size)
            validate(inventory)
            PortableHealthBackup.write(destination,encryptedSpool,password,checkActive) { stream->
                val out=DataOutputStream(stream);out.write(magic);text(out,json.encodeToString(HealthBackupInventory.serializer(),inventory))
                var recordCount=0
                query(db,"SELECT DISTINCT pageId FROM revisions ORDER BY pageId").use { pages->while(pages.moveToNext()) {
                    checkActive();val id=pages.getString(0);val original=data.portablePage(id)
                    val selected=ArrayList<Pair<RawHealthRecord,String>>()
                    query(db,"SELECT id,item,decision FROM revisions WHERE pageId=? ORDER BY item",id).use { rows->while(rows.moveToNext()) {
                        val raw=original.upserts.getOrNull(rows.getInt(1)) ?: error(FORMAT)
                        check(ArchiveCodec.revisionId(raw)==rows.getString(0) && rows.getString(2) in decisions) { FORMAT }
                        selected+=raw to rows.getString(2)
                    } }
                    val cursor=ArchiveCursor("portable","snapshot",null)
                    val batch=ArchiveBatch(cursor,cursor.copy(page=1,complete=true),selected.map { it.first })
                    val encoded=ArchiveCodec.encode(batch)
                    try { bytes(out,encoded) } finally { encoded.fill(0) }
                    out.writeInt(selected.size);selected.forEach { out.writeUTF(it.second) };recordCount+=selected.size
                } }
                check(recordCount==inventory.revisions) { FORMAT }
                query(db,"SELECT recordKey,revision,deleted,deletedAt FROM heads ORDER BY recordKey").use { rows->while(rows.moveToNext()) {
                    checkActive();text(out,json.encodeToString(PortableHead.serializer(),PortableHead(
                        json.decodeFromString(RecordKey.serializer(),rows.getString(0)),rows.getString(1),rows.getInt(2)==1,rows.getString(3))))
                } }
                query(db,"SELECT parentKey,childKey,rule FROM links ORDER BY parentKey,childKey,rule").use { rows->while(rows.moveToNext()) {
                    checkActive();text(out,json.encodeToString(PortableLink.serializer(),PortableLink(
                        json.decodeFromString(RecordKey.serializer(),rows.getString(0)),json.decodeFromString(RecordKey.serializer(),rows.getString(1)),rows.getString(2))))
                } }
                text(out,json.encodeToString(ListSerializer(HealthCorrection.serializer()),corrections))
                out.write(magic);checkActive()
            }
            inventory
        }

    /** source must be a new stream on the same app-private ciphertext file for each invocation. */
    fun restore(data:HealthDataStore,source:InputStream,password:CharArray,confirmed:Boolean,checkActive:()->Unit={}):HealthRestoreReport =
        restoreWithCompletion(data,source,password,confirmed,checkActive)

    /** Completion metadata shares the data transaction; no format, consent or cipher changes. */
    fun restoreWithCompletion(data:HealthDataStore,source:InputStream,password:CharArray,confirmed:Boolean,
        checkActive:()->Unit={},beforeCommit:()->Unit={}):HealthRestoreReport =
        data.portableTransaction(confirmed) { db->
            // A short-lived table INSIDE SQLCipher, not SQLite's potentially clear temp database.
            // The enclosing transaction removes it on failure/process death. It bounds memory
            // while rejecting duplicate incoming identities even if already present locally.
            db.execSQL("CREATE TABLE portable_restore_seen(kind TEXT NOT NULL,id TEXT NOT NULL,PRIMARY KEY(kind,id))")
            fun seen(kind:String,id:String) {
                require(!query(db,"SELECT 1 FROM portable_restore_seen WHERE kind=? AND id=?",kind,id).use { it.moveToFirst() }) { "HEALTH_BACKUP_DUPLICATE" }
                db.execSQL("INSERT INTO portable_restore_seen VALUES(?,?)",arrayOf<Any?>(kind,id))
            }
            // Cleanup must always run. A DROP failure must not mask the primary restore
            // refusal (wrong password, corruption, cancellation); on success it must surface.
            var primary:Throwable?=null
            try {
                val report=PortableHealthBackup.read(source,password) { stream,_->
                val input=DataInputStream(stream);val prefix=ByteArray(magic.size);input.readFully(prefix);require(prefix.contentEquals(magic)) { FORMAT }
                val inventory=json.decodeFromString(HealthBackupInventory.serializer(),text(input,4096));validate(inventory)
                var run:HealthImportRun?=null
                val spec=buildJsonObject { put("legacyArchive",true);put("portableSnapshot",1) }
                var added=0;var known=0;var total=0;var newHeads=0;var retainedHeads=0;var deletedHeads=0
                fun append(records:List<RestoringRecord>,end:Boolean=false) {
                    if(run==null && records.isEmpty())return
                    if(run==null)run=data.begin(buildJsonObject { put("legacyArchive",true);put("portableSnapshot",1);put("createdAt",inventory.createdAt) },
                        listOf(HealthImportTask("portable",spec)))
                    val current=run!!;val before=current.tasks.single().cursor ?: ArchiveCursor("portable",current.id,null)
                    val batch=ArchiveBatch(before,before.copy(page=before.page+1,token=if(end)null else "restore-${before.page+1}",complete=end),
                        records.map { it.raw },requestContext=spec)
                    val parts=ArchivePagePartitioner.split(batch)
                    run=data.appendGroup(current.id,"portable",parts)
                    val identities=java.util.IdentityHashMap<RawHealthRecord,RestoringRecord>()
                    records.forEach { identities[it.raw]=it }
                    parts.forEachIndexed { pageIndex,part->part.upserts.forEachIndexed { index,raw->
                        val restored=identities.getValue(raw)
                        db.execSQL("INSERT INTO revisions VALUES(?,?,?,?,?,?,?,?)",arrayOf<Any?>(restored.revision,key(raw.key),"${current.id}:${current.pages+pageIndex}",index,
                            Instant.parse(raw.time.start).epochSecond,Instant.parse(raw.time.end ?: raw.time.start).epochSecond,restored.decision,raw.key.type))
                        added++
                    } }
                }
                repeat(inventory.pages) {
                    checkActive();val encoded=bytes(input,ArchiveLimits.MAX_PAGE_BYTES)
                    val batch=try { ArchiveCodec.decode(encoded) } finally { encoded.fill(0) }
                    require(batch.deletions.isEmpty() && batch.mode==ImportMode.SNAPSHOT && batch.before.stream=="portable" && batch.before.generation=="snapshot" &&
                        batch.before.page==0L && batch.before.token==null && batch.after.complete && batch.after.token==null && batch.requestContext==null && batch.upserts.isNotEmpty()) { FORMAT }
                    require(input.readInt()==batch.upserts.size) { FORMAT }
                    val incoming=batch.upserts.map { raw->val decision=input.readUTF();require(decision in decisions) { FORMAT };RestoringRecord(raw,decision,ArchiveCodec.revisionId(raw)) }
                    total+=incoming.size;require(total<=inventory.revisions) { FORMAT }
                    val existing=query(db,"SELECT id,recordKey FROM revisions WHERE id IN (${incoming.joinToString(",") { "?" }})",*incoming.map { it.revision }.toTypedArray()).use { rows->
                        buildMap { while(rows.moveToNext())put(rows.getString(0),rows.getString(1)) }
                    }
                    val novel=incoming.filter { record->
                        seen("revision",record.revision)
                        existing[record.revision]?.let { require(it==key(record.raw.key)) { FORMAT };known++ }
                        record.revision !in existing
                    }
                    if(novel.isNotEmpty())append(novel)
                }
                require(total==inventory.revisions) { FORMAT }
                repeat(inventory.heads) {
                    checkActive();val head=json.decodeFromString(PortableHead.serializer(),text(input,16*1024));ArchiveLimits.key(head.key)
                    seen("head",ArchiveCodec.sha256(key(head.key).toByteArray()))
                    require(head.deleted || head.revision!=null) { FORMAT };head.deletedAt?.let(Instant::parse)
                    require(head.deleted || head.deletedAt==null) { FORMAT }
                    head.revision?.let { id->
                        require(id.matches(Regex("[0-9a-f]{64}"))) { FORMAT }
                        require(query(db,"SELECT 1 FROM portable_restore_seen WHERE kind='revision' AND id=?",id).use { it.moveToFirst() }) { FORMAT }
                        require(query(db,"SELECT recordKey FROM revisions WHERE id=?",id).use { it.moveToFirst() && it.getString(0)==key(head.key) }) { FORMAT }
                    }
                    val local=query(db,"SELECT revision,deleted,deletedAt FROM heads WHERE recordKey=?",key(head.key)).use { c->
                        if(c.moveToFirst())Triple(c.getString(0),c.getInt(1)==1,c.getString(2)) else null
                    }
                    if(local==null) {
                        db.execSQL("INSERT INTO heads VALUES(?,?,?,?)",arrayOf<Any?>(key(head.key),head.revision,if(head.deleted)1 else 0,head.deletedAt));newHeads++
                        if(confirmed)data.portableHeadAdded(head.key,head.revision,head.deleted)
                    } else if(local!=Triple(head.revision,head.deleted,head.deletedAt))retainedHeads++
                    if(head.deleted)deletedHeads++
                }
                require(deletedHeads==inventory.deleted) { FORMAT }
                repeat(inventory.links) {
                    checkActive();val link=json.decodeFromString(PortableLink.serializer(),text(input,32*1024))
                    ArchiveLimits.key(link.parent);ArchiveLimits.key(link.child);require(link.rule.length in 1..160) { FORMAT }
                    seen("link",ArchiveCodec.sha256((key(link.parent)+"|"+key(link.child)+"|"+link.rule).toByteArray()))
                    db.execSQL("INSERT OR IGNORE INTO links VALUES(?,?,?)",arrayOf<Any?>(key(link.parent),key(link.child),link.rule))
                }
                val incoming=HealthCorrections(json.decodeFromString(ListSerializer(HealthCorrection.serializer()),text(input,900_000))).history
                require(incoming.size==inventory.corrections) { FORMAT }
                val local=data.corrections().history;val localById=local.associateBy { it.id }
                incoming.forEach { c->localById[c.id]?.let { require(it==c) { "HEALTH_CORRECTION_ID_CONFLICT" } } }
                val addedCommands=incoming.filter { it.id !in localById }
                val merged=HealthCorrections(addedCommands+local)
                val commands=json.encodeToString(ListSerializer(HealthCorrection.serializer()),merged.history)
                require(commands.toByteArray().size<=900_000) { "HEALTH_CORRECTION_LIMIT" }
                if(addedCommands.isNotEmpty())data.setting("personal_corrections",commands)
                val end=ByteArray(magic.size);input.readFully(end);require(end.contentEquals(magic) && input.read()==-1) { FORMAT }
                if(run!=null) { append(emptyList(),end=true);data.finishPortableRun(run!!.id) }
                checkActive()
                HealthRestoreReport(inventory,added,known,newHeads,retainedHeads,addedCommands.size)
                }
                if(confirmed) {
                    data.finishDashboardProjectionChanges()
                    data.setting("health_restore_receipt",json.encodeToString(HealthRestoreReceipt.serializer(),HealthRestoreReceipt(Instant.now().toString(),report)))
                    beforeCommit()
                }
                report
            } catch(t:Throwable) {
                primary=t;throw t
            } finally {
                try { db.execSQL("DROP TABLE IF EXISTS portable_restore_seen") }
                catch(cleanup:Throwable) {
                    if(primary!=null) primary!!.addSuppressed(cleanup) else throw cleanup
                }
            }
        }
}
