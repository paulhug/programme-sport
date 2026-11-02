package com.programmesport.adaptive

import android.database.Cursor
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.SupportSQLiteQuery
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.experience.health.HealthFamily
import com.programmesport.healtharchive.*
import java.io.File
import java.lang.reflect.Proxy
import java.math.BigDecimal
import java.time.*
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/**
 * Banc L1/L5 : consultation d'une archive réellement dense (deux producteurs, ~117 enregistrements/jour,
 * 181 jours de fenêtre famille, historique multi-années) mesurée avec une sonde SQL (requêtes exécutées,
 * enregistrements décodés) et le tas JVM. Robolectric Framework SQLite/JVM — jamais SQLCipher/ART/Galaxy.
 *
 * Phases chaudes (échauffement JIT complet, médiane de 3) : première consultation de la famille dense
 * (refus du tableau de bord après parcours des enregistrements), portes de séries de secours, RETOUR à
 * la famille sans changement (doit ne rien redécoder), retour aux portes, puis nouvel import (la
 * re-consultation suivante est une vraie lecture).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthDenseContinuityBenchmarkTest {
    private val zone=ZoneId.of("Europe/Paris")
    private val through=LocalDate.of(2026,9,30)
    private val familyFrom=through.minusDays(90)
    private val readFrom=familyFrom.minusDays(90)     // fenêtre réellement lue par la famille trimestre
    private val received="2026-10-02T00:00:00Z"

    private class SqlProbe {
        var selects=0L; var decoded=0L
        fun reset(){selects=0;decoded=0}
        private fun invoke(target:Any,m:java.lang.reflect.Method,a:Array<Any?>):Any?=
            try { m.invoke(target,*a) } catch(e:java.lang.reflect.InvocationTargetException) { throw e.cause ?: e }
        private fun cursor(c:Cursor,decodes:Boolean):Cursor=Proxy.newProxyInstance(
            Cursor::class.java.classLoader,arrayOf(Cursor::class.java)){_,m,a->
                val r=invoke(c,m,a ?: arrayOfNulls<Any>(0))
                if(m.name=="moveToNext" && r==java.lang.Boolean.TRUE && decodes)decoded++
                r
            } as Cursor
        fun wrap(db:SupportSQLiteDatabase):SupportSQLiteDatabase=Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,arrayOf(SupportSQLiteDatabase::class.java)){_,m,a->
            val args=a ?: arrayOfNulls<Any>(0)
            if(m.name=="query"){
                selects++
                val sql=(args[0] as? SupportSQLiteQuery)?.sql ?: (args[0] as? String).orEmpty()
                val r=invoke(db,m,args)
                if(r is Cursor) cursor(r,sql.contains("browse_records")) else r
            } else invoke(db,m,args)
        } as SupportSQLiteDatabase
    }

    private fun open()=FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration
        .builder(ApplicationProvider.getApplicationContext()).name("SYNTHETIC-dense-cont-bench-${UUID.randomUUID()}.db")
        .callback(object:SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
            override fun onConfigure(db:SupportSQLiteDatabase)=HealthDataStore.configureDatabase(db)
            override fun onCreate(db:SupportSQLiteDatabase)=HealthDataStore.createSchema(db)
            override fun onUpgrade(db:SupportSQLiteDatabase,a:Int,b:Int)=HealthDataStore.upgradeSchema(db,a,b)
        }).build())

    private fun put(data:HealthDataStore,records:List<RawHealthRecord>) {
        val spec=buildJsonObject { put("legacyArchive","SYNTHETIC") }
        var run=data.begin(spec,listOf(HealthImportTask("synthetic",spec)))
        records.chunked(200).forEachIndexed { index,page ->
            val before=run.tasks.single().cursor ?: ArchiveCursor("synthetic",run.id,null)
            val end=index==records.chunked(200).lastIndex
            run=data.append(run.id,"synthetic",ArchiveBatch(before,before.copy(page=before.page+1,
                token=if(end)null else "SYNTHETIC-${index+1}",complete=end),page,requestContext=spec))
        }
        data.confirm(run.id,true)
    }

    private fun provenance(id:String,producer:Int,version:Long=1)=Provenance("synthetic.producer.$producer",
        deviceId="SYNTHETIC-DEVICE-$producer",manufacturer="SYNTHETIC",model=if(producer==0)"watch" else "phone",
        clientRecordId="SYNTHETIC-$id",clientRecordVersion=version,
        modifiedAt=if(version==1L)"2026-10-01T00:00:00Z" else "2026-10-03T00:00:00Z",sdkVersion="SYNTHETIC")
    private fun quantity(value:String,unit:String)=buildJsonObject { put("value",JsonPrimitive(BigDecimal(value)));put("unit",unit) }
    private fun record(id:String,type:String,start:Instant,end:Instant?,producer:Int,version:Long,fields:JsonObject)=
        RawHealthRecord(RecordKey("health_connect",type,"SYNTHETIC-bench-$id"),
            MeasureTime(start.toString(),end?.toString()),provenance(id,producer,version),received,fields)

    /** Journée dense réaliste : montre (pas par intervalles, SpO₂, VFC, sommeil) + téléphone (activité,
     *  pas recouvrants certains jours). Les dimanches n'ont ni activité ni téléphone : journées partiellement vides. */
    private fun denseDay(day:LocalDate,index:Int):List<RawHealthRecord> = buildList {
        repeat(75){ step ->
            val start=day.atStartOfDay(zone).plusMinutes(step.toLong()*19L+3).toInstant()
            add(record("st0-$index-$step","StepsRecord",start,start.plusSeconds(1080),0,1,
                buildJsonObject { put("count",quantity((300+step*11%613).toString(),"count")) }))
        }
        repeat(22){ spo ->
            val at=day.atTime(8,0).atZone(zone).plusMinutes(spo.toLong()*37L).toInstant()
            add(record("sp-$index-$spo","OxygenSaturationRecord",at,null,spo%2,1,
                buildJsonObject { put("percentage",quantity((95+spo%4).toString(),"%")) }))
        }
        repeat(18){ hrv ->
            val at=day.atTime(7,0).atZone(zone).plusMinutes(hrv.toLong()*45L).toInstant()
            add(record("hv-$index-$hrv","HeartRateVariabilityRmssdRecord",at,null,0,1,
                buildJsonObject { put("heartRateVariabilityMillis",quantity((24+hrv*3%41).toString(),"ms")) }))
        }
        val bed=day.minusDays(1).atTime(23,0).atZone(zone).toInstant()
        add(record("sl-$index","SleepSessionRecord",bed,bed.plusSeconds(8*3600+1420),0,1,
            buildJsonObject { put("title","SYNTHETIC nuit");put("duration",quantity("27360","s")) }))
        if(index%7!=6) {
            val run0=day.atTime(18,0).atZone(zone).toInstant()
            add(record("ex-$index","ExerciseSessionRecord",run0,run0.plusSeconds(3120),1,1,
                buildJsonObject { put("exerciseType",56);put("title","SYNTHETIC sortie") }))
        }
        // Intervalles recouvrants : le téléphone re-compte certains pas déjà comptés par la montre.
        if(index%5==0) repeat(3){ dup ->
            val start=day.atStartOfDay(zone).plusMinutes(120L+dup*19L).toInstant()
            add(record("st1-$index-$dup","StepsRecord",start,start.plusSeconds(1500),1,1,
                buildJsonObject { put("count",quantity((900+dup*37).toString(),"count")) }))
        }
    }

    /** Historique multi-années clairsemé : poids mensuel (révision sur le dernier), VFC hebdomadaire,
     *  nuits traversant les deux changements d'heure 2025. */
    private fun history():List<RawHealthRecord> = buildList {
        var month=LocalDate.of(2024,1,15)
        while(month.isBefore(readFrom)) {
            val at=month.atTime(8,0).atZone(zone).toInstant()
            add(record("w-${month}","WeightRecord",at,null,0,1,buildJsonObject { put("weight",quantity("82.400","kg")) }))
            month=month.plusMonths(1)
        }
        var week=LocalDate.of(2024,1,8)
        while(week.isBefore(readFrom)) {
            val at=week.atTime(7,30).atZone(zone).toInstant()
            add(record("hv-${week}","HeartRateVariabilityRmssdRecord",at,null,0,1,
                buildJsonObject { put("rmssd",quantity("31","ms")) }))
            week=week.plusWeeks(1)
        }
        val dstMarch=LocalDate.of(2025,3,29).atTime(23,0).atZone(zone).toInstant()
        add(record("dst-march","SleepSessionRecord",dstMarch,dstMarch.plusSeconds(8*3600+1420),0,1,
            buildJsonObject { put("title","SYNTHETIC nuit") }))
        val dstOctober=LocalDate.of(2025,10,25).atTime(23,0).atZone(zone).toInstant()
        add(record("dst-october","SleepSessionRecord",dstOctober,dstOctober.plusSeconds(8*3600+1420),0,1,
            buildJsonObject { put("title","SYNTHETIC nuit") }))
    }

    private fun fixture():List<RawHealthRecord> {
        val records=ArrayList<RawHealthRecord>()
        var day=readFrom; var index=0
        while(!day.isAfter(through)) { records.addAll(denseDay(day,index)); day=day.plusDays(1); index++ }
        records.addAll(history())
        // Dernière mesure de poids révisée par le producteur (v2, import distinct ci-dessous).
        return records
    }

    private fun revisionRecord()=record("w-rev","WeightRecord",
        LocalDate.of(2026,9,15).atTime(8,0).atZone(zone).toInstant(),null,0,2,
        buildJsonObject { put("weight",quantity("81.200","kg")) })

    private fun JsonObjectBuilder.putMeasurement(label:String,ms:Double,selects:Long,decoded:Long,heapKb:Long?=null) {
        put(label,buildJsonObject {
            put("ms",ms);put("sqlSelects",selects);put("recordsDecoded",decoded)
            heapKb?.let { put("heapKb",it) }
        })
    }

    private suspend fun timed(block:suspend ()->Unit):Double { val at=System.nanoTime(); block(); return (System.nanoTime()-at)/1e6 }
    private fun median(vararg values:Double):Double { val s=values.sorted(); return s[s.size/2] }
    private fun heapKb():Long { System.gc(); Thread.sleep(50); val rt=Runtime.getRuntime(); return (rt.totalMemory()-rt.freeMemory())/1024 }

    @Test fun denseFamilyDoorsAndReturnMeasured()=runBlocking {
        val helper=open()
        try {
            val raw=helper.writableDatabase
            put(HealthDataStore(raw),fixture())   // import sans sonde : seule la consultation est mesurée
            val probe=SqlProbe()
            val data=HealthDataStore(probe.wrap(raw))
            val a=readFrom.atStartOfDay(zone).toInstant(); val b=through.plusDays(1).atStartOfDay(zone).toInstant()
            withContext(Dispatchers.IO) { data.prepareDashboardIndex(); while(data.indexBrowsePage(a,b)) { } }

            // Échauffement JIT complet des chemins mesurés (fenêtre voisine, résultats ignorés).
            repeat(3) {
                HealthDataStore(raw).let { warm ->
                    readDashboard(warm,readFrom.minusDays(3),through,zone)
                    readHealthSummary(warm,HealthMetricRange(readFrom.atStartOfDay(zone).toInstant(),
                        through.plusDays(1).atStartOfDay(zone).toInstant()),zone,HealthSummaryResolution.MONTH)
                }
            }

            // 1) PREMIÈRE OUVERTURE RÉELLE (store de la visite) : le tableau de bord refuse la famille
            //    dense, puis les portes de la période demandée sont ouvertes immédiatement derrière.
            probe.reset()
            val openRefusalMs=timed { assertTrue(readDashboard(data,readFrom,through,zone).limited) }
            val openRefusalDecoded=probe.decoded; val openRefusalSelects=probe.selects
            probe.reset()
            val openDoorsStart=System.nanoTime()
            val doors=HealthReading2027.familySeriesDoors(data,HealthFamily.ACTIVITY,familyFrom,through,zone)
            val openDoorsMs=(System.nanoTime()-openDoorsStart)/1e6
            assertNotNull(doors)
            val openDoorsDecoded=probe.decoded; val openDoorsSelects=probe.selects

            // 2) Retours : famille (refus déjà prouvé) puis portes (lecture réussie déjà connue).
            probe.reset()
            val returnMs=timed { assertTrue(readDashboard(data,readFrom,through,zone).limited) }
            val returnDecoded=probe.decoded; val returnSelects=probe.selects
            probe.reset()
            val doorsAgainMs=timed {
                assertEquals(doors!!.map { it.key },HealthReading2027.familySeriesDoors(data,HealthFamily.ACTIVITY,familyFrom,through,zone)!!.map { it.key })
            }
            val doorsAgainDecoded=probe.decoded

            // 3) Coûts initiaux purs (stores neufs, médiane de 3) : refus du tableau de bord.
            val firstDecoded=ArrayList<Long>(); val firstSelects=ArrayList<Long>(); val firstMs=ArrayList<Double>()
            repeat(3) {
                val fresh=HealthDataStore(probe.wrap(raw))
                withContext(Dispatchers.IO) { fresh.prepareDashboardIndex() }
                probe.reset()
                firstMs+=timed { assertTrue(readDashboard(fresh,readFrom,through,zone).limited) }
                firstDecoded+=probe.decoded; firstSelects+=probe.selects
            }
            val firstHeap=heapKb()

            // 4) Baseline : portes de la même période sans aucun secours (store neuf, médiane de 3).
            val doorsDecoded=ArrayList<Long>(); val doorsMs=ArrayList<Double>()
            repeat(3) {
                val fresh=HealthDataStore(probe.wrap(raw))
                withContext(Dispatchers.IO) { fresh.prepareDashboardIndex() }
                probe.reset()
                doorsMs+=timed { assertNotNull(HealthReading2027.familySeriesDoors(fresh,HealthFamily.ACTIVITY,familyFrom,through,zone)) }
                doorsDecoded+=probe.decoded
            }

            // 5) Nouvel import : la consultation suivante est une vraie lecture (reçu changé).
            put(HealthDataStore(raw),listOf(revisionRecord()))
            probe.reset()
            val afterImportMs=timed { assertTrue(readDashboard(data,readFrom,through,zone).limited) }
            val afterImportDecoded=probe.decoded
            assertTrue("un import force une re-tentative réelle",afterImportDecoded>1000)

            val out=File("build/reports/health-dense-continuity/benchmark.json");out.parentFile.mkdirs()
            out.writeText(buildJsonObject {
                put("runtime","Robolectric SDK34 native Framework SQLite, not SQLCipher/Galaxy")
                put("fixture","${fixture().size} enregistrements : 181 jours denses ~117/jour, 2 producteurs, historique 2024-2026, journées manquantes, intervalles recouvrants, nuits DST, poids révisé")
                put("measurements",buildJsonObject {
                    putMeasurement("firstOpenDashboardRefusal",openRefusalMs,openRefusalSelects,openRefusalDecoded)
                    putMeasurement("firstOpenDoorsRightAfter",openDoorsMs,openDoorsSelects,openDoorsDecoded)
                    put("firstOpenTotalMs",buildJsonObject { put("ms",openRefusalMs+openDoorsMs) })
                    putMeasurement("familyDenseReturnUnchanged",returnMs,returnSelects,returnDecoded)
                    putMeasurement("doorsReturnUnchanged",doorsAgainMs,0,doorsAgainDecoded)
                    putMeasurement("familyDenseFirstRefusalMedian",median(firstMs[0],firstMs[1],firstMs[2]),
                        firstSelects.max(),firstDecoded.max())
                    putMeasurement("doorsScanWithoutRescueMedian",median(doorsMs[0],doorsMs[1],doorsMs[2]),0,doorsDecoded.max())
                    putMeasurement("familyAfterNewImport",afterImportMs,0,afterImportDecoded)
                    put("heapKbAfterRefusals",firstHeap)
                })
            }.toString())
        } finally { helper.close() }
    }
}
