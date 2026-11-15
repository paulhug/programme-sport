package com.programmesport.healtharchive

import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteDatabase
import java.math.BigDecimal
import java.time.*
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlinx.serialization.json.*

/** Called only under HealthDataStore's transaction/read gate. Every byte stays in SQLCipher. */
internal class HealthDashboardProjectionStore(private val db:SupportSQLiteDatabase,
    private val source:(String)->VersionedHealthRecord?,private val corrections:()->HealthCorrections) {
    companion object {
        val RULE="health-home-days-3/${HealthBrowseProjection.VERSION}/${HealthDashboard.VERSION}/${HealthEpisodes.VERSION}/${HealthTimeAudit.VERSION}/${com.programmesport.healtharchive.presentation.TrustedHealthDisplay.VERSION}/${EventIdentityResolver.VERSION}/${HealthSleepSummaries.FIELD}/received-intervals-1"
        private val PENDING_RULE="$RULE/pending"
        private const val MAX_PLAIN=12*1024*1024
        private const val MAX_ENCODED=768*1024
        /** The streaming dashboard reader refuses a civil day beyond this many records. */
        const val DENSE_DAY_RECORDS=2000
    }
    private val dirty=linkedSetOf<Pair<String,LocalDate>>()
    private fun sql(s:String,vararg args:Any?)=db.query(SimpleSQLiteQuery(s,args))
    private fun zoneKey(zone:ZoneId)=zone.normalized().id
    private fun exists()=sql("SELECT 1 FROM sqlite_master WHERE type='table' AND name='health_home_zones'").use {it.moveToFirst()}
    private fun zones()=sql("SELECT zone FROM health_home_zones WHERE rule=?",RULE).use {c->buildList {while(c.moveToNext())add(c.getString(0))}}
    fun ensure() {
        if(exists()) {
            db.execSQL("CREATE INDEX IF NOT EXISTS health_home_records_end ON health_home_records(active,endSecond,startSecond)")
            db.execSQL("INSERT OR IGNORE INTO health_home_meta VALUES(0,0)")
            db.execSQL("INSERT OR IGNORE INTO health_home_meta VALUES(1,0)")
            register(ZoneId.systemDefault());return
        }
        listOf(
            "CREATE TABLE IF NOT EXISTS health_home_zones(zone TEXT PRIMARY KEY NOT NULL,rule TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS health_home_meta(id INTEGER PRIMARY KEY NOT NULL,generation INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS health_home_records(recordKey TEXT PRIMARY KEY NOT NULL,revision TEXT,active INTEGER NOT NULL,startSecond INTEGER NOT NULL,endSecond INTEGER NOT NULL,anchor TEXT NOT NULL,startInstant TEXT NOT NULL,endInstant TEXT NOT NULL)",
            "CREATE INDEX IF NOT EXISTS health_home_records_time ON health_home_records(active,startSecond,endSecond)",
            "CREATE INDEX IF NOT EXISTS health_home_records_anchor ON health_home_records(anchor)",
            "CREATE INDEX IF NOT EXISTS health_home_records_end ON health_home_records(active,endSecond,startSecond)",
            "CREATE TABLE IF NOT EXISTS health_home_contributions(recordKey TEXT NOT NULL,zone TEXT NOT NULL,rule TEXT NOT NULL,payload BLOB NOT NULL,PRIMARY KEY(recordKey,zone))",
            "CREATE TABLE IF NOT EXISTS health_home_pending(recordKey TEXT NOT NULL,zone TEXT NOT NULL,PRIMARY KEY(recordKey,zone))",
            "CREATE INDEX IF NOT EXISTS health_home_pending_zone ON health_home_pending(zone,recordKey)",
            "CREATE TABLE IF NOT EXISTS health_home_days(zone TEXT NOT NULL,day TEXT NOT NULL,rule TEXT NOT NULL,generation INTEGER NOT NULL,payload BLOB NOT NULL,PRIMARY KEY(zone,day))",
        ).forEach(db::execSQL)
        db.execSQL("INSERT OR IGNORE INTO health_home_meta VALUES(0,0)")
        db.execSQL("INSERT OR IGNORE INTO health_home_meta VALUES(1,0)")
        register(ZoneId.systemDefault())
    }
    fun register(zone:ZoneId) {
        val z=zoneKey(zone)
        if(sql("SELECT rule FROM health_home_zones WHERE zone=?",z).use {it.moveToFirst() && it.getString(0)==RULE})return
        db.execSQL("INSERT OR REPLACE INTO health_home_zones VALUES(?,?)",arrayOf<Any?>(z,RULE))
        // One resumable migration/zone rebuild, never performed by the fast getter.
        db.execSQL("INSERT OR IGNORE INTO health_home_pending SELECT recordKey,? FROM heads WHERE deleted=0",arrayOf<Any?>(z))
    }
    private fun occupied(a:Instant,b:Instant,zone:ZoneId):List<LocalDate> {
        val first=a.atZone(zone).toLocalDate()
        val last=(if(b>a)b.minusNanos(1) else a).atZone(zone).toLocalDate()
        require(java.time.temporal.ChronoUnit.DAYS.between(first,last)<=36_600) {"HEALTH_HOME_INTERVAL_LIMIT"}
        return generateSequence(first) {it.plusDays(1)}.takeWhile {it<=last}.toList()
    }
    private fun mark(a:Instant,b:Instant,affectedZones:List<String> = zones()) {
        affectedZones.forEach {z->occupied(a,b,ZoneId.of(z)).forEach {day->
            dirty.add(z to day)
            // This derived receipt survives a process death between migration batches.
            // It is never decoded or presented as an empty/complete day.
            db.execSQL("INSERT OR REPLACE INTO health_home_days VALUES(?,?,?,?,?)",
                arrayOf<Any?>(z,day.toString(),PENDING_RULE,0L,byteArrayOf()))
        }}
    }
    /** Only a proven current contribution in every registered zone can skip a repeated head. */
    fun containsHead(key:RecordKey,revision:String):Boolean {
        if(!exists())return false
        val encoded=Json.encodeToString(RecordKey.serializer(),key)
        return sql("SELECT 1 FROM health_home_records r WHERE r.recordKey=? AND r.revision=? AND r.active=1 "+
            "AND EXISTS(SELECT 1 FROM health_home_zones WHERE rule=?) "+
            "AND NOT EXISTS(SELECT 1 FROM health_home_pending WHERE recordKey=r.recordKey) "+
            "AND NOT EXISTS(SELECT 1 FROM health_home_zones z WHERE z.rule=? AND NOT EXISTS("+
            "SELECT 1 FROM health_home_contributions c WHERE c.recordKey=r.recordKey AND c.zone=z.zone AND c.rule=?))",
            encoded,revision,RULE,RULE,RULE).use {it.moveToFirst()}
    }
    fun head(key:RecordKey,revision:String?,deleted:Boolean,provided:VersionedHealthRecord?=null,projectionZone:ZoneId?=null) {
        ensure()
        val affectedZones=projectionZone?.let {listOf(zoneKey(it))} ?: zones()
        val encoded=Json.encodeToString(RecordKey.serializer(),key)
        sql("SELECT startInstant,endInstant FROM health_home_records WHERE recordKey=? AND active=1",encoded).use {c->
            if(c.moveToFirst())mark(Instant.parse(c.getString(0)),Instant.parse(c.getString(1)),affectedZones)
        }
        if(deleted || revision==null) {
            db.execSQL("UPDATE health_home_records SET active=0 WHERE recordKey=?",arrayOf<Any?>(encoded))
            db.execSQL("DELETE FROM health_home_pending WHERE recordKey=?",arrayOf<Any?>(encoded))
            return
        }
        val record=provided ?: requireNotNull(source(revision)) {"HEALTH_HOME_SOURCE_MISSING"}
        val a=Instant.parse(record.raw.time.start);val b=Instant.parse(record.raw.time.end ?: record.raw.time.start)
        db.execSQL("INSERT OR REPLACE INTO health_home_records VALUES(?,?,1,?,?,?,?,?)",arrayOf<Any?>(encoded,revision,a.epochSecond,b.epochSecond,HealthEpisodes.stableId(key),a.toString(),b.toString()))
        val decisions=corrections()
        for(z in affectedZones) {
            val payload=try {pack(HealthDashboardProjectionCodec.record(fold(record,ZoneId.of(z),decisions)))}
                catch(e:IllegalArgumentException) {refusedRecord(record,e)}
                catch(e:IllegalStateException) {refusedRecord(record,e)}
            db.execSQL("INSERT OR REPLACE INTO health_home_contributions VALUES(?,?,?,?)",arrayOf<Any?>(encoded,z,RULE,payload))
            db.execSQL("DELETE FROM health_home_pending WHERE recordKey=? AND zone=?",arrayOf<Any?>(encoded,z))
        }
        mark(a,b,affectedZones)
    }
    fun correction(command:HealthCorrection) {
        ensure()
        val keys=sql("SELECT recordKey,revision FROM health_home_records WHERE active=1 AND anchor IN (${command.anchors.joinToString {"?"}})",*command.anchors.toTypedArray()).use {c->
            buildList {while(c.moveToNext())add(c.getString(0) to c.getString(1))}
        }
        keys.forEach {(key,revision)->head(Json.decodeFromString(RecordKey.serializer(),key),revision,false)}
    }
    fun backfill(zone:ZoneId,maxRecords:Int,checkActive:()->Unit,load:(String)->VersionedHealthRecord?=source):Boolean {
        ensure();register(zone)
        val z=zoneKey(zone)
        val keys=sql("SELECT recordKey FROM health_home_pending WHERE zone=? ORDER BY recordKey LIMIT ?",z,maxRecords).use {c->
            buildList {while(c.moveToNext())add(c.getString(0))}
        }
        for(key in keys) {
            checkActive()
            // Recheck after the cancellation boundary; an admitted replacement never gets
            // overwritten with a stale batch identity, even by a reentrant caller.
            val current=sql("SELECT revision,deleted FROM heads WHERE recordKey=?",key).use {
                if(it.moveToFirst())(if(it.isNull(0))null else it.getString(0)) to (it.getInt(1)!=0) else null to true
            }
            head(Json.decodeFromString(RecordKey.serializer(),key),current.first,current.second,
                if(!current.second)current.first?.let(load) else null,projectionZone=zone)
        }
        // Ordinary batches visit only days touched by this batch. A final empty
        // batch reconciles durable receipts left by a previous process/transaction.
        finish(recoverPersisted=keys.isEmpty());return keys.isNotEmpty()
    }
    fun finish(recoverPersisted:Boolean=true) {
        if(!exists())return
        if(recoverPersisted)sql("SELECT zone,day FROM health_home_days WHERE rule=?",PENDING_RULE).use {c->
            while(c.moveToNext())dirty.add(c.getString(0) to LocalDate.parse(c.getString(1)))
        }
        if(dirty.isEmpty())return
        val generation=sql("SELECT generation FROM health_home_meta WHERE id=0").use {it.moveToFirst();Math.addExact(it.getLong(0),1L)}
        val decisions=corrections()
        var published=false
        for((z,day) in dirty.toList()) {
            val zone=ZoneId.of(z)
            val a=day.atStartOfDay(zone).toInstant();val b=day.plusDays(1).atStartOfDay(zone).toInstant()
            // Current-head metadata includes legacy sources not yet represented in
            // health_home_records. Conservative second bounds may defer an adjacent
            // boundary record, but never publish a partial civil day.
            val pending=sql("SELECT 1 FROM health_home_pending p JOIN heads h ON h.recordKey=p.recordKey "+
                "JOIN revisions r ON r.id=h.revision WHERE p.zone=? AND h.deleted=0 AND r.startSecond<? AND r.endSecond>=? LIMIT 1",
                z,b.epochSecond,a.epochSecond).use {it.moveToFirst()}
            if(pending)continue
            val result=try {buildDay(z,day,decisions)}
                catch(e:IllegalArgumentException) {refusedDay(e)}
                catch(e:IllegalStateException) {refusedDay(e)}
            val payload=try {pack(HealthDashboardProjectionCodec.day(result))}
                catch(e:IllegalStateException) {pack(HealthDashboardProjectionCodec.day(refusedDay(e)))}
            db.execSQL("INSERT OR REPLACE INTO health_home_days VALUES(?,?,?,?,?)",arrayOf<Any?>(z,day.toString(),RULE,generation,payload))
            dirty.remove(z to day);published=true
        }
        if(published)db.execSQL("UPDATE health_home_meta SET generation=? WHERE id=0",arrayOf<Any?>(generation))
        // Unfinished days remain in SQLCipher, rather than accumulating in every
        // subsequent batch's metadata work. On rollback those receipts roll back too.
        dirty.clear()
    }
    private fun buildDay(z:String,day:LocalDate,decisions:HealthCorrections):HealthDashboardDayProjection {
            val zone=ZoneId.of(z);val a=day.atStartOfDay(zone).toInstant();val b=day.plusDays(1).atStartOfDay(zone).toInstant()
            val records=sql("SELECT c.payload FROM health_home_records r JOIN health_home_contributions c ON c.recordKey=r.recordKey WHERE r.active=1 AND c.zone=? AND c.rule=? AND r.startSecond<? AND r.endSecond>=?",z,RULE,b.epochSecond,a.epochSecond).use {c->
                buildList {while(c.moveToNext())add(HealthDashboardProjectionCodec.record(unpack(c.getBlob(0))))}
            }.filter {r-> val start=Instant.parse(r.record.raw.time.start);val end=Instant.parse(r.record.raw.time.end ?: r.record.raw.time.start)
                start<b && (if(start==end)start>=a else end>a)}
                .sortedWith(compareByDescending<HealthDashboardRecordProjection> {Instant.parse(it.record.raw.time.start)}.thenBy {it.record.revision})
            val headers=records.flatMap {it.values}.distinctBy {it.id}
            val values=headers.filter {it.at>=a && it.at<b}
            val descriptors=records.flatMap {it.descriptors}.groupBy {it.key}.map {(_,d)->d.maxBy {it.at}}
            val aggregates=records.flatMap {it.days}.filter {it.day==day}.groupBy {HealthSeriesId.of(it.latest)}.map {(_,parts)->
                val low=parts.minBy {it.minimum.value}.minimum;val high=parts.maxBy {it.maximum.value}.maximum;val last=parts.maxBy {it.latest.at}.latest
                val quantity=if(last.metric in HealthIntervalTotals.metrics)HealthIntervalTotals.inspect(headers,a,b).firstOrNull {it.series==HealthSeriesId.of(last)} else null
                HealthMetricDayAggregate(day,a,b,parts.sumOf {it.count},parts.fold(BigDecimal.ZERO) {sum,p->sum+p.sum},low,high,last,quantity)
            }
            val eventRecords=records.map {it.record}.filter {it.raw.key.type in HealthBrowseProjection.eventTypes}
            val episodes=HealthEpisodes.build(eventRecords,zone=zone,corrections=decisions).filter {it.kind!=HealthEpisodeKind.UNASSIGNED}
            val events=episodes.map {e->event(e,headers)}
            return HealthDashboardDayProjection(values,descriptors,aggregates,events,records.all {it.complete},headers.filter {it.metric in HealthIntervalTotals.metrics},records.flatMap {it.timeIssues}.distinctBy {it.revision})
    }
    private fun refusedDay(failure:RuntimeException):HealthDashboardDayProjection {
        if(failure is java.util.concurrent.CancellationException)throw failure
        if(failure.message!=null && failure.message?.startsWith("HEALTH_")!=true && failure.message?.startsWith("EVENT_")!=true)throw failure
        return HealthDashboardDayProjection(emptyList(),emptyList(),emptyList(),emptyList(),complete=false)
    }
    fun presentationEpoch():Long {
        if(!exists())return 0L
        return sql("SELECT generation FROM health_home_meta WHERE id=1").use {if(it.moveToFirst())it.getLong(0) else 0L}
    }
    fun invalidatePresentation() {
        ensure()
        db.execSQL("UPDATE health_home_meta SET generation=? WHERE id=1",arrayOf<Any?>(Math.addExact(presentationEpoch(),1L)))
    }
    fun clear() {
        val next=Math.addExact(generation() ?: 0L,1L)
        val nextPresentation=Math.addExact(presentationEpoch(),1L)
        ensure()
        listOf("health_home_contributions","health_home_records","health_home_pending","health_home_days","health_home_zones","health_home_meta")
            .forEach {db.execSQL("DELETE FROM $it")}
        db.execSQL("INSERT INTO health_home_meta VALUES(0,?)",arrayOf<Any?>(next))
        db.execSQL("INSERT INTO health_home_meta VALUES(1,?)",arrayOf<Any?>(nextPresentation))
        dirty.clear()
    }
    fun bounds():Pair<Instant,Instant>? {
        if(!exists() || sql("SELECT 1 FROM health_home_pending LIMIT 1").use {it.moveToFirst()})return null
        // Numeric-second indexes locate the extremes. Preserve fractional instants among
        // tied seconds instead of treating differently formatted ISO strings as ordered.
        val first=sql("SELECT startInstant FROM health_home_records WHERE active=1 AND startSecond=(SELECT MIN(startSecond) FROM health_home_records WHERE active=1)").use {c->
            var value:Instant?=null;while(c.moveToNext()) {val at=Instant.parse(c.getString(0));if(value==null || at<value)value=at};value}
        val last=sql("SELECT endInstant FROM health_home_records WHERE active=1 AND endSecond=(SELECT MAX(endSecond) FROM health_home_records WHERE active=1)").use {c->
            var value:Instant?=null;while(c.moveToNext()) {val at=Instant.parse(c.getString(0));if(value==null || at>value)value=at};value}
        return if(first==null || last==null)null else first to last
    }
    fun generation():Long? {
        if(!exists())return null
        return sql("SELECT generation FROM health_home_meta WHERE id=0").use {if(it.moveToFirst())it.getLong(0) else null}
    }
    /** A pending record in another civil window cannot hide already committed days.
     * Unknown source metadata still fails closed, as does any dirty day inside this window. */
    private fun pendingWindow(from:LocalDate,through:LocalDate,zone:ZoneId,z:String):Boolean {
        val start=from.atStartOfDay(zone).toEpochSecond()
        val until=through.plusDays(1).atStartOfDay(zone).toEpochSecond()
        val hasPending=sql("SELECT 1 FROM health_home_pending WHERE zone=? LIMIT 1",z).use {it.moveToFirst()}
        val pending=hasPending && sql("SELECT 1 FROM health_home_pending p LEFT JOIN heads h ON h.recordKey=p.recordKey "+
            "LEFT JOIN revisions r ON r.id=h.revision WHERE p.zone=? AND "+
            "(h.recordKey IS NULL OR (h.deleted=0 AND (r.id IS NULL OR (r.startSecond<? AND r.endSecond>=?)))) LIMIT 1",
            z,until,start).use {it.moveToFirst()}
        return pending || sql("SELECT 1 FROM health_home_days WHERE zone=? AND rule=? AND day>=? AND day<=? LIMIT 1",
            z,PENDING_RULE,from.toString(),through.toString()).use {it.moveToFirst()}
    }

    fun read(from:LocalDate,through:LocalDate,zone:ZoneId):HealthDashboardProjection? {
        require(from<=through)
        if(!exists())return null
        val z=zoneKey(zone)
        if(!sql("SELECT 1 FROM health_home_zones WHERE zone=? AND rule=?",z,RULE).use {it.moveToFirst()})return null
        if(pendingWindow(from,through,zone,z))return null
        val generation=sql("SELECT generation FROM health_home_meta WHERE id=0").use {if(it.moveToFirst())it.getLong(0) else return null}
        var headerCount=0
        var retainedEvents=false
        val days=sql("SELECT payload FROM health_home_days WHERE zone=? AND day>=? AND day<=? AND rule=? ORDER BY day DESC",z,from.toString(),through.toString(),RULE).use {c->
            buildList {
                while(c.moveToNext()) {
                    val day=HealthDashboardProjectionCodec.day(unpack(c.getBlob(0)))
                    // Refuse the whole scalar window before retaining more than the
                    // existing fact budget. Broad graphs have their streaming reader.
                    if(day.values.size>20_000-headerCount) {
                        // Remaining days are decoded one at a time for their event presence only:
                        // nothing beyond the budget is retained, and no archive table is opened.
                        var events=retainedEvents || day.events.isNotEmpty()
                        while(!events && c.moveToNext())events=HealthDashboardProjectionCodec.day(unpack(c.getBlob(0))).events.isNotEmpty()
                        return HealthDashboardProjection(from,through,zone,generation,RULE,false,
                            emptyList(),emptyList(),emptyList(),emptyList(),overBudget=true,overBudgetWithEvents=events)
                    }
                    headerCount+=day.values.size
                    retainedEvents=retainedEvents || day.events.isNotEmpty()
                    add(day)
                }
            }
        }
        val observations=days.flatMap {it.values}.distinctBy {it.id}
        val eventViews=HealthEpisodeViews.singleViews(days.flatMap {it.events},{it.id},{it.identity},{it.observations})
        val complete=days.all {it.complete} && !eventViews.ambiguous
        return HealthDashboardProjection(from,through,zone,generation,RULE,complete,
            observations.filter {it.personalDecision!=HealthPointDecision.EXCLUDED},days.flatMap {it.descriptors}.groupBy {it.key}.map {(_,v)->v.maxBy {it.at}},
            days.flatMap {it.days}.sortedBy {it.day},eventViews.values.sortedByDescending {it.start},
            days.flatMap {it.intervalObservations}.distinctBy {it.id},HealthExclusionCounts.from(observations,complete,HealthObservationScope.SCALAR_HEADERS),
            observations.groupBy {it.at.atZone(zone).toLocalDate()}.mapValues {(_,v)->HealthExclusionCounts.from(v,complete,HealthObservationScope.SCALAR_HEADERS)},
            days.flatMap {it.timeIssues}.distinctBy {it.revision},denseDay=from<through && denseDay(from,through,zone))
    }
    /** A single civil day is proven by its own committed row (one bounded payload, already under the
     *  scalar budget): it stays a complete read. Only a multi-day window holding such a day keeps the
     *  streaming reader's in-bloc refusal (HealthPlatformStoreTest vs HealthDenseContinuityTest).
     *  Mirrors the bounded streaming dashboard reader's per-day page ceiling (more than
     *  [DENSE_DAY_RECORDS] current dashboard records overlapping one civil day). Reads only this
     *  projection's own record table, never archive heads, revisions, pages or browse rows. */
    private fun denseDay(from:LocalDate,through:LocalDate,zone:ZoneId):Boolean {
        val a=from.atStartOfDay(zone).toInstant();val b=through.plusDays(1).atStartOfDay(zone).toInstant()
        val window=arrayOf<Any?>(b.epochSecond+1,a.epochSecond)
        val total=sql("SELECT COUNT(*) FROM health_home_records WHERE active=1 AND startSecond<? AND endSecond>=?",*window)
            .use {if(it.moveToFirst())it.getLong(0) else 0L}
        if(total<=DENSE_DAY_RECORDS)return false
        fun visit(each:(String,List<LocalDate>)->Unit)=sql("SELECT recordKey,startInstant,endInstant FROM health_home_records "+
            "WHERE active=1 AND startSecond<? AND endSecond>=?",*window).use {c->
            while(c.moveToNext()) {
                val start=Instant.parse(c.getString(1));val end=Instant.parse(c.getString(2))
                if(!(start<b && (if(start==end)start>=a else end>a)))continue
                // Same exact civil-day membership as the streaming reader's daily pages.
                val first=maxOf(start,a).atZone(zone).toLocalDate()
                val last=(if(end>start)minOf(end,b).minusNanos(1) else start).atZone(zone).toLocalDate()
                each(c.getString(0),generateSequence(first) {it.plusDays(1)}.takeWhile {it<=last}.toList())
            }
        }
        // First pass: any type. Only days above the ceiling are then checked for dashboard types.
        val any=hashMapOf<LocalDate,Int>()
        visit {_,days->days.forEach {any.merge(it,1,Int::plus)}}
        val candidates=any.filterValues {it>DENSE_DAY_RECORDS}.keys
        if(candidates.isEmpty())return false
        val typed=hashMapOf<LocalDate,Int>()
        visit {key,days->
            val hit=days.filter {it in candidates}
            if(hit.isNotEmpty() && Json.decodeFromString(RecordKey.serializer(),key).type in HealthBrowseProjection.dashboardTypes)
                hit.forEach {typed.merge(it,1,Int::plus)}
        }
        return typed.values.any {it>DENSE_DAY_RECORDS}
    }
    /** One decoded day at a time; graph observations stay in their persisted accumulators. */
    fun readAggregate(from:LocalDate,through:LocalDate,zone:ZoneId,series:HealthSeriesId,
        checkActive:()->Unit):HealthDashboardProjection? {
        require(from<=through)
        if(!exists())return null
        val z=zoneKey(zone)
        if(!sql("SELECT 1 FROM health_home_zones WHERE zone=? AND rule=?",z,RULE).use {it.moveToFirst()})return null
        if(pendingWindow(from,through,zone,z))return null
        val generation=generation() ?: return null
        val aggregates=mutableListOf<HealthMetricDayAggregate>()
        val descriptors=linkedMapOf<String,HealthMetricDescriptor>()
        val issues=linkedMapOf<String,HealthDashboardTimeIssue>()
        var complete=true
        var countsKnown=true
        var excluded=0
        var restored=0
        sql("SELECT payload FROM health_home_days WHERE zone=? AND day>=? AND day<=? AND rule=? ORDER BY day ASC",
            z,from.toString(),through.toString(),RULE).use {cursor->
            while(cursor.moveToNext()) {
                checkActive()
                val day=HealthDashboardProjectionCodec.day(unpack(cursor.getBlob(0)))
                complete=complete && day.complete
                val headers=day.values.filter {HealthSeriesId.of(it)==series}
                if(headers.size>20_000)countsKnown=false
                else {
                    val counts=HealthExclusionCounts.from(headers,day.complete,HealthObservationScope.SCALAR_HEADERS)
                    countsKnown=countsKnown && counts.complete
                    excluded+=counts.excluded ?: 0
                    restored+=counts.restored ?: 0
                }
                aggregates.addAll(day.days.filter {HealthSeriesId.of(it.latest)==series})
                day.descriptors.filter {it.metric==series.metric && it.unit==series.unit && it.sourceKey==series.sourceKey}.forEach {d->
                    if(descriptors[d.key]?.at?.let {it>=d.at}!=true)descriptors[d.key]=d
                }
                day.timeIssues.filter {it.sourceKey==series.sourceKey}.forEach {issues[it.revision]=it}
            }
        }
        checkActive()
        return HealthDashboardProjection(from,through,zone,generation,RULE,complete,emptyList(),descriptors.values.toList(),
            aggregates,emptyList(),
            exclusions=HealthExclusionCounts(if(countsKnown && complete)listOf(HealthSeriesExclusions(series,excluded,restored)) else emptyList(),
                countsKnown && complete,HealthObservationScope.SCALAR_HEADERS),timeIssues=issues.values.toList())
    }
    private fun fold(record:VersionedHealthRecord,zone:ZoneId,decisions:HealthCorrections):HealthDashboardRecordProjection {
        val raw=record.raw
        if(raw.key.type !in HealthBrowseProjection.summaryTypes)return HealthDashboardRecordProjection(
            record.copy(raw=raw.copy(fields=JsonObject(emptyMap())),navigationSummary=true),emptyList(),emptyList(),emptyList())
        val audit=HealthTimeAudit.inspect(raw)
        if(!audit.coherent) {
            val compact=HealthBrowseProjection.compact(raw)
            return HealthDashboardRecordProjection(record.copy(raw=compact,navigationSummary=true),emptyList(),emptyList(),emptyList(),
                timeIssues=listOf(HealthDashboardTimeIssue(raw.key.type,HealthMetricExplorer.sourceKey(raw),record.revision,
                    Instant.parse(raw.time.start),Instant.parse(raw.time.end ?: raw.time.start),audit.issues)))
        }
        val headers=HealthDashboard.values(record,decisions,includeExcluded=true)
        val accumulators=linkedMapOf<Pair<LocalDate,HealthSeriesId>,HealthMetricDayAccumulator>()
        val seen=hashSetOf<String>()
        fun accumulator(metric:String,unit:String,source:String,at:Instant):HealthMetricDayAccumulator {
            val day=at.atZone(zone).toLocalDate()
            return accumulators.getOrPut(day to HealthSeriesId(metric,unit,source)) {HealthMetricDayAccumulator(day,day.atStartOfDay(zone).toInstant(),day.plusDays(1).atStartOfDay(zone).toInstant())}
        }
        val hasSeries=(raw.fields["SERIES_DATA"] as? JsonArray)?.isNotEmpty()==true || (raw.fields["samples"] as? JsonArray)?.isNotEmpty()==true
        headers.forEach {v->if((!hasSeries || v.metric in setOf("skin_temperature_min_source","skin_temperature_max_source") || v.metric in HealthIntervalTotals.metrics) && seen.add(v.path) && v.personalDecision!=HealthPointDecision.EXCLUDED)
            accumulator(v.metric,v.unit,v.sourceKey,v.at).addObservation(v)}
        val anchor=HealthEpisodes.stableId(raw.key)
        if(!decisions.hasPointCorrections(anchor)) {
            val source=HealthMetricExplorer.PointSource(record.revision,raw.key,record.revisionInfo,HealthMetricExplorer.sourceLabel(raw),HealthMetricExplorer.sourceKey(raw))
            HealthEpisodes.visitQuantities(record) {p-> val metric=HealthMetricExplorer.acceptedMetric(p)
                if(metric!=null && seen.add(p.path))accumulator(metric,p.unit,source.identity,p.start).addQuantified(p,source)
            }
        } else HealthEpisodes.visitPoints(record,renderText=false) {p->
            if(seen.add(p.path)) {
                val decision=decisions.pointDecision(p,anchor)
                val v=HealthMetricExplorer.value(p,raw,record.revisionInfo,decision,includeExcluded=true)
                if(v!=null && decision!=HealthPointDecision.EXCLUDED)accumulator(v.metric,v.unit,v.sourceKey,v.at).addObservation(v)
            }
        }
        val compact=record.copy(raw=HealthBrowseProjection.compact(raw),navigationSummary=true)
        return HealthDashboardRecordProjection(compact,headers,HealthMetricExplorer.descriptors(compact),accumulators.values.mapNotNull {it.build()})
    }
    private fun event(e:HealthEpisode,values:List<HealthDashboardValue>):HealthDashboardEvent {
        fun canonical(metric:String,unit:String)=e.canonicalMetrics.firstOrNull {it.metric==metric}?.canonical?.evidence?.takeIf {it.normalizedUnit==unit}?.normalizedValue
        val own=values.filter {it.revision in e.sourceRevisions && it.personalDecision!=HealthPointDecision.EXCLUDED}
        val sleep=e.kind==HealthEpisodeKind.SLEEP
        return HealthDashboardEvent(e.id,e.kind,e.title,e.start,e.end,canonical("duration","s"),canonical("distance","m"),canonical("calories","kcal"),
            e.seeds.map {HealthMetricExplorer.sourceLabel(it.raw)}.distinct(),e.seeds.map {it.raw.key}.distinct().size,
            e.canonicalMetrics.filter {it.conflicting}.map {it.metric},e.confidence==ContextConfidence.PERSONAL_DECISION,e.sourceRevisions.firstOrNull(),e.identityReference,
            own.firstOrNull {it.metric=="sleep_duration" && it.unit=="s"}?.value,own.firstOrNull {it.metric=="sleep_duration"}?.source,
            own.firstOrNull {it.metric=="sleep_score"}?.value,if(sleep)HealthSleepSummaries.episode(e) else null)
    }
    private fun refusedRecord(record:VersionedHealthRecord,failure:RuntimeException):ByteArray {
        if(failure is java.util.concurrent.CancellationException)throw failure
        if(failure.message?.startsWith("HEALTH_")!=true)throw failure
        // A refused derived view never rolls back a valid source import or masquerades as empty.
        val refused=HealthDashboardRecordProjection(record.copy(raw=record.raw.copy(fields=JsonObject(emptyMap())),
            navigationSummary=true,navigationIssue=failure.message),emptyList(),emptyList(),emptyList(),complete=false)
        return pack(HealthDashboardProjectionCodec.record(refused))
    }
    private fun pack(text:String):ByteArray {
        val bytes=text.toByteArray();check(bytes.size<=MAX_PLAIN) {"HEALTH_HOME_PROJECTION_LIMIT"}
        return ByteArrayOutputStream().also {out->GZIPOutputStream(out).use {it.write(bytes)}}.toByteArray().also {check(it.size<=MAX_ENCODED) {"HEALTH_HOME_PROJECTION_LIMIT"}}
    }
    private fun unpack(bytes:ByteArray):String=GZIPInputStream(bytes.inputStream()).use {input->
        val out=ByteArrayOutputStream();val buffer=ByteArray(8192)
        while(true) {val n=input.read(buffer);if(n<0)break;check(out.size()+n<=MAX_PLAIN) {"HEALTH_HOME_PROJECTION_LIMIT"};out.write(buffer,0,n)}
        out.toString(Charsets.UTF_8.name())
    }
}
