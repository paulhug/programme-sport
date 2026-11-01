package com.programmesport.adaptive

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.healtharchive.*
import com.programmesport.experience.health.HealthFamily
import java.io.File
import java.math.BigDecimal
import java.time.*
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/**
 * P46-08 (H1/H2/H3) : diagnostic chiffré de la consultation d'une archive dense. Vrais lecteurs,
 * archive synthétique scalaire dense (~72 enregistrements/jour, deux producteurs). Le temps est
 * Framework SQLite/JVM sous Robolectric — jamais SQLCipher/ART/Galaxy.
 *
 * Phases mesurées sur le même magasin : froid (index à construire), chaud (index prêt, caches
 * vidés), retour de période. Attribution interne par étapes repliquées (index, reçu, corrections,
 * jours occupés, fenêtre compacte, regroupement par jour).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthDenseWindowsDiagnosticTest {
    private val zone=ZoneId.of("Europe/Paris")
    private val through=LocalDate.of(2026,9,30)
    private val windowFrom=through.minusDays(119) // 120 jours couverts

    private fun open()=FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration
        .builder(ApplicationProvider.getApplicationContext()).name("SYNTHETIC-dense-win-${UUID.randomUUID()}.db")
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

    private fun quantity(value:String,unit:String)=buildJsonObject { put("value",JsonPrimitive(BigDecimal(value)));put("unit",unit) }
    private fun provenance(id:String,producer:Int)=Provenance("synthetic.producer.$producer",
        deviceId="SYNTHETIC-DEVICE-$producer",manufacturer="SYNTHETIC",model=if(producer==0)"watch" else "phone",
        clientRecordId="SYNTHETIC-$id",clientRecordVersion=1,modifiedAt="2026-10-01T00:00:00Z",sdkVersion="SYNTHETIC")

    /** ~72 enregistrements scalaires par jour : 45 intervalles de pas, 15 SpO2, 10 VFC, 1 sommeil, 1 activité. */
    private fun denseDay(day:LocalDate,index:Int):List<RawHealthRecord> = buildList {
        repeat(45) { step ->
            val start=day.atStartOfDay(zone).plusMinutes(step.toLong()*32L+17).toInstant()
            val end=start.plusSeconds(1800)
            add(RawHealthRecord(RecordKey("health_connect","StepsRecord","SYNTHETIC-steps-$index-$step"),
                MeasureTime(start.toString(),end.toString()),provenance("steps-$index-$step",0),"2026-10-02T00:00:00Z",
                buildJsonObject { put("count",quantity((400+step*7+index%13).toString(),"count")) }))
        }
        repeat(10) { spo ->
            val at=day.atTime(8,0).atZone(zone).plusMinutes(spo.toLong()*90L).toInstant()
            add(RawHealthRecord(RecordKey("health_connect","OxygenSaturationRecord","SYNTHETIC-spo2-$index-$spo"),
                MeasureTime(at.toString()),provenance("spo2-$index-$spo",spo%2),"2026-10-02T00:00:00Z",
                buildJsonObject { put("oxygen",quantity((95+spo%4).toString(),"%")) }))
        }
        repeat(10) { hrv ->
            val at=day.atTime(7,0).atZone(zone).plusMinutes(hrv.toLong()*60L).toInstant()
            add(RawHealthRecord(RecordKey("health_connect","HeartRateVariabilityRmssdRecord","SYNTHETIC-hrv-$index-$hrv"),
                MeasureTime(at.toString()),provenance("hrv-$index-$hrv",0),"2026-10-02T00:00:00Z",
                buildJsonObject { put("rmssd",quantity((28+hrv*3%37).toString(),"ms")) }))
        }
        val sleepStart=day.minusDays(1).atTime(23,0).atZone(zone).toInstant()
        add(RawHealthRecord(RecordKey("health_connect","SleepSessionRecord","SYNTHETIC-sleep-$index"),
            MeasureTime(sleepStart.toString(),sleepStart.plusSeconds(8*3600+1420).toString()),provenance("sleep-$index",0),"2026-10-02T00:00:00Z",
            buildJsonObject { put("title","SYNTHETIC nuit") }))
        val run0=day.atTime(18,0).atZone(zone).toInstant()
        add(RawHealthRecord(RecordKey("health_connect","ExerciseSessionRecord","SYNTHETIC-run-$index"),
            MeasureTime(run0.toString(),run0.plusSeconds(3120).toString()),provenance("run-$index",1),"2026-10-02T00:00:00Z",
            buildJsonObject { put("exerciseType",56);put("title","SYNTHETIC sortie") }))
    }

    private fun fixture():List<RawHealthRecord> {
        val records=ArrayList<RawHealthRecord>()
        var day=windowFrom
        var index=0
        while(!day.isAfter(through)) { records.addAll(denseDay(day,index)); day=day.plusDays(1); index++ }
        return records
    }

    private fun JsonObjectBuilder.putMeasurement(label:String,ms:Double,extra:Pair<String,String>?=null) {
        put(label,buildJsonObject { put("ms",ms); extra?.let { (k,v)->put(k,v) } })
    }

    private suspend fun timed(block:suspend ()->Unit):Double { val at=System.nanoTime(); block(); return (System.nanoTime()-at)/1e6 }
    private fun median(vararg values:Double):Double { val s=values.sorted(); return s[s.size/2] }

    @Test fun denseHomeFamilyAndDoorsMeasured()=runBlocking {
        val helper=open()
        try {
            val records=fixture()
            val firstStore=HealthDataStore(helper.writableDatabase)
            put(firstStore,records)
            val expectedRecords=records.size

            // Fenêtres mesurées.
            val familyFrom=through.minusDays(89)
            val homeFrom=through.minusDays(34)
            val fa=familyFrom.atStartOfDay(zone).toInstant(); val fb=through.plusDays(1).atStartOfDay(zone).toInstant()

            // 1) FROID : premier accès de la base (index compact à construire dans la base, JVM froide).
            //    Les deux étages sont mesurés séparément : construction d'index, puis lecture.
            val coldIndexMs=timed {
                firstStore.prepareDashboardIndex()
                while(firstStore.indexBrowsePage(fa,fb)) { }
            }
            var coldFamily:HealthUniverseRead?=null
            val coldFamilyMs=timed { coldFamily=HealthReading2027.universe(firstStore,familyFrom,through,zone) }
            assertFalse("la fenêtre 90 jours doit être lisible (pas limitée)",coldFamily!!.limited)

            // 0) ÉCHAUFFEMENT JIT complet des chemins mesurés (90 j puis 35 j), résultats ignorés :
            //    toute médiane suivante compare des passes au même degré de réchauffement.
            repeat(3) {
                HealthReading2027.universe(HealthDataStore(helper.writableDatabase),familyFrom,through,zone)
                HealthReading2027.universe(HealthDataStore(helper.writableDatabase),homeFrom,through,zone)
            }

            // 2) CHAUD : lectures répétées sur magasins neufs (cache mémoire vide), médiane de 3.
            suspend fun warmUniverse(from:LocalDate,days:Int):Pair<HealthUniverseRead,Double> {
                var result:HealthUniverseRead?=null
                val ms=(0 until days).map {
                    val store=HealthDataStore(helper.writableDatabase)
                    timed { result=HealthReading2027.universe(store,from,through,zone) }
                }
                return result!! to median(*ms.toDoubleArray())
            }
            val (warmFamily,warmFamilyMs)=warmUniverse(familyFrom,3)
            assertFalse(warmFamily.limited)

            // 3) Accueil 35 jours, chaud, médiane de 3.
            val (home,homeMs)=warmUniverse(homeFrom,3)
            assertFalse(home.limited)

            // 4) Retour à la même fenêtre (cache validé du même magasin) puis portes de séries.
            val cached=HealthDataStore(helper.writableDatabase)
            HealthReading2027.universe(cached,homeFrom,through,zone)
            var homeAgain:HealthUniverseRead?=null
            val homeAgainMs=timed { homeAgain=HealthReading2027.universe(cached,homeFrom,through,zone) }
            var doors:List<FamilySeriesDoor>?=null
            val doorsMs=timed { doors=HealthReading2027.familySeriesDoors(cached,HealthFamily.RECOVERY,familyFrom,through,zone) }
            assertNotNull("les portes de séries doivent s'ouvrir sur cette fenêtre",doors)

            // 5) Attribution par étapes (chaud, fenêtre famille) : coûts réels de chaque étage.
            val warm=HealthDataStore(helper.writableDatabase)
            val a=fa; val b=fb
            val prepMs=timed { warm.prepareDashboardIndex() }
            val stampMs=timed { warm.streamingProjectionStamp(a,b,HealthBrowseProjection.dashboardTypes) {} }
            val correctionsMs=timed { warm.corrections() }
            val occupiedDays=timed { warm.observationDays(a,b,zone) }.let { ms -> warm.observationDays(a,b,zone) to ms }
            val occupied=occupiedDays.first
            val indexWarmMs=timed { while(warm.indexBrowsePage(a,b)){} }
            val compactMs=timed { try { warm.overviewRecords(a,b,types=HealthBrowseProjection.dashboardTypes) } catch(e:IllegalStateException) { null } }
            // Nouveau balayage compact paginé (celui du lecteur) : médiane de 3.
            val pagedMs=median(*(0 until 3).map {
                timed {
                    var cursor:String?=null
                    while(true) { val page=warm.overviewPage(a,b,cursor,256,types=HealthBrowseProjection.dashboardTypes); if(page.next==null) break; cursor=page.next }
                }
            }.toDoubleArray())
            // Regroupement par jour en une passe (nouveau) vs filtre répété (ancien, compté).
            val times=ArrayList<Triple<VersionedHealthRecord,Instant,Instant>>()
            var cursor:String?=null
            while(true) { val page=warm.overviewPage(a,b,cursor,256,types=HealthBrowseProjection.dashboardTypes)
                page.records.forEach { r -> times.add(Triple(r,Instant.parse(r.raw.time.start),Instant.parse(r.raw.time.end ?: r.raw.time.start))) }
                if(page.next==null)break; cursor=page.next }
            val daysList=occupied ?: buildList { var d=familyFrom; while(d<=through) { add(d); d=d.plusDays(1) } }
            val singlePassMs=timed {
                val buckets=HashMap<LocalDate,MutableList<VersionedHealthRecord>>()
                for((record,x,y) in times) {
                    var day=maxOf(familyFrom,x.atZone(zone).toLocalDate())
                    val last=minOf(through,y.atZone(zone).toLocalDate())
                    while(!day.isAfter(last)) {
                        val da=day.atStartOfDay(zone).toInstant(); val db=day.plusDays(1).atStartOfDay(zone).toInstant()
                        if(x<db && (if(x==y)x>=da else y>da)) buckets.getOrPut(day){ArrayList()}.add(record)
                        day=day.plusDays(1)
                    }
                }
            }
            var filterComparisons=0L
            val repeatedMs=timed {
                for(day in daysList) {
                    val da=day.atStartOfDay(zone).toInstant(); val db=day.plusDays(1).atStartOfDay(zone).toInstant()
                    filterComparisons+=times.size
                    times.filter { (_,x,y) -> x<db && (if(x==y)x>=da else y>da) }
                }
            }

            // Égalité des lectures chaudes : mêmes valeurs, mêmes épisodes, mêmes séries.
            assertEquals(coldFamily!!.values.sortedBy { it.id },warmFamily.values.sortedBy { it.id })
            assertEquals(home.values.sortedBy { it.id },homeAgain!!.values.sortedBy { it.id })
            assertEquals(expectedRecords,records.size)

            val out=File("build/reports/health-dense-windows/diagnostic.json");out.parentFile.mkdirs()
            out.writeText(buildJsonObject {
                put("runtime","Robolectric SDK34 native Framework SQLite, not SQLCipher/Galaxy")
                put("fixture","${expectedRecords} enregistrements sur 120 jours, ~67/jour, 2 producteurs")
                put("measurements",buildJsonObject {
                    putMeasurement("coldIndex90d",coldIndexMs)
                    putMeasurement("coldUniverse90d",coldFamilyMs)
                    putMeasurement("warmUniverse90d",warmFamilyMs,"medianOf" to "3")
                    putMeasurement("warmUniverse35d",homeMs,"medianOf" to "3")
                    putMeasurement("warmUniverse35dCached",homeAgainMs)
                    putMeasurement("familyDoors90d",doorsMs)
                    putMeasurement("stepPrepareIndex",prepMs)
                    putMeasurement("stepStamp",stampMs)
                    putMeasurement("stepCorrections",correctionsMs)
                    putMeasurement("stepObservationDays",occupiedDays.second)
                    putMeasurement("stepIndexWarm",indexWarmMs)
                    putMeasurement("stepOverviewRecords2000",compactMs)
                    putMeasurement("stepPagedCompactScan",pagedMs,("medianOf" to "3"))
                    putMeasurement("dayGroupingSinglePass",singlePassMs)
                    putMeasurement("dayFilterRepeatedOld",repeatedMs,"comparisons" to filterComparisons.toString())
                })
            }.toString())
        } finally { helper.close() }
    }
}
