package com.programmesport.adaptive

import android.database.Cursor
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.SupportSQLiteQuery
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.experience.health.HealthFamily
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.presentation.TrustedHealthDisplay
import java.lang.reflect.Proxy
import java.math.BigDecimal
import java.time.*
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/**
 * Continuité de consultation dense (L1–L4) : une fenêtre refusée par le tableau de bord puis
 * résumée par les portes de séries ne doit pas être re-balayée tant que l'archive n'a pas changé ;
 * import, correction, changement de fenêtre ou annulation forcent une vraie nouvelle tentative.
 * Mesure par sonde SQL : requêtes exécutées et enregistrements réellement décodés
 * (lignes browse_records). Aucune valeur de santé n'est journalisée : la sonde ne compte que des nombres.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthDenseContinuityTest {
    private val zone=ZoneId.of("Europe/Paris")
    private val through=LocalDate.of(2026,9,30)
    private val denseDay=LocalDate.of(2026,9,28)
    private val received="2026-10-02T00:00:00Z"

    /** Sonde de lectures physiques : appels query() et enregistrements décodés (browse_records).
     * Transparente pour les exceptions : la cause réelle est toujours déballée. */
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
        .builder(ApplicationProvider.getApplicationContext()).name(ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()))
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
    private fun steps(id:String,day:LocalDate,minute:Int,count:Int,producer:Int):RawHealthRecord {
        val start=day.atStartOfDay(zone).plusMinutes(minute.toLong()).toInstant()
        return RawHealthRecord(RecordKey("health_connect","StepsRecord","SYNTHETIC-facts-$id"),
            MeasureTime(start.toString(),start.plusSeconds(1800).toString()),provenance(id,producer),received,
            buildJsonObject { put("count",quantity(count.toString(),"count")) })
    }
    private fun spo2(id:String,at:Instant,producer:Int):RawHealthRecord =
        RawHealthRecord(RecordKey("health_connect","OxygenSaturationRecord","SYNTHETIC-facts-$id"),
            MeasureTime(at.toString()),provenance(id,producer),received,
            buildJsonObject { put("oxygen",quantity("96","%")) })
    /** Exercice à session unique décalée de l'enveloppe : incohérent à l'audit, importable tel quel. */
    private fun incoherentExercise(id:String,at:Instant):RawHealthRecord =
        RawHealthRecord(RecordKey("health_connect","ExerciseSessionRecord","SYNTHETIC-facts-$id"),
            MeasureTime(at.toString(),at.plusSeconds(3600).toString()),provenance(id,0),received,
            buildJsonObject {
                put("exerciseType",56);put("title","SYNTHETIC sortie")
                put("SESSIONS",buildJsonArray { add(buildJsonObject {
                    put("startTime",at.plusSeconds(600).toString());put("endTime",at.plusSeconds(1800).toString()) }) })
            })

    /** Un jour réellement trop dense (2001 intervalles du même producteur) + voisins normaux à deux producteurs. */
    private fun denseFixture():List<RawHealthRecord> {
        val list=ArrayList<RawHealthRecord>()
        repeat(2001){ i ->
            val start=denseDay.atStartOfDay(zone).plusSeconds(i.toLong()*42).toInstant()
            list+=RawHealthRecord(RecordKey("health_connect","StepsRecord","SYNTHETIC-dense-$i"),
                MeasureTime(start.toString(),start.plusSeconds(30).toString()),provenance("dense-$i",0),received,
                buildJsonObject { put("count",quantity((400+i%97).toString(),"count")) })
        }
        // Jours voisins : le second producteur et des journées sans données gardent la fixture réaliste.
        list+=spo2("next-0",through.minusDays(2).atTime(9,0).atZone(zone).toInstant(),1)
        list+=spo2("next-1",through.minusDays(1).atTime(9,0).atZone(zone).toInstant(),1)
        list+=steps("neighbor-0",through.minusDays(1),600,2500,0)
        return list
    }

    /** Index prêt avant la mesure (comme le banc #269) : le refus mesuré est un refus de plafond, pas un refus transitoire. */
    private suspend fun warmIndex(data:HealthDataStore,from:LocalDate,throughDay:LocalDate) {
        val a=from.atStartOfDay(zone).toInstant(); val b=throughDay.plusDays(1).atStartOfDay(zone).toInstant()
        withContext(Dispatchers.IO) { data.prepareDashboardIndex(); while(data.indexBrowsePage(a,b)) { } }
    }

    @Test fun refusedDenseWindowIsNotRescannedWhenNothingChanged()=runBlocking {
        val probe=SqlProbe()
        val helper=open()
        try {
            val data=HealthDataStore(probe.wrap(helper.writableDatabase))
            put(data,denseFixture())
            val from=denseDay.minusDays(30)
            warmIndex(data,from,through)
            // Première consultation : la fenêtre est refusée après un vrai parcours des enregistrements.
            probe.reset()
            val first=readDashboard(data,from,through,zone)
            assertTrue("la fenêtre dense doit être refusée en bloc",first.limited)
            assertTrue("la première tentative décode réellement les enregistrements (decoded=${probe.decoded})",probe.decoded>=2001)
            // Re-consultation de la même fenêtre, archive inchangée : le refus est déjà prouvé,
            // aucun enregistrement ne doit être redécodé.
            probe.reset()
            val second=readDashboard(data,from,through,zone)
            assertTrue(second.limited)
            assertEquals("un refus déjà connu ne doit rien redécoder",0L,probe.decoded)
            // Le refus reste honnête : aucune valeur, aucun épisode, jamais un extrait partiel.
            assertTrue(second.values.isEmpty() && second.episodes.isEmpty() && second.intervalObservations.isEmpty())
        } finally { helper.close() }
    }

    @Test fun doorsStayUsableAndCachedOnTheDenseWindow()=runBlocking {
        val probe=SqlProbe()
        val helper=open()
        try {
            val data=HealthDataStore(probe.wrap(helper.writableDatabase))
            put(data,denseFixture())
            val from=denseDay.minusDays(30)
            warmIndex(data,from,through)
            assertTrue(readDashboard(data,from,through,zone).limited)
            // Les portes de séries (second lecteur, autres plafonds) restent utilisables.
            probe.reset()
            val doors=HealthReading2027.familySeriesDoors(data,HealthFamily.ACTIVITY,from,through,zone)
            assertNotNull("le résumé de secours doit réussir là où le tableau de bord refuse",doors)
            assertTrue(doors!!.isNotEmpty())
            assertTrue("la série de pas doit être proposée",doors.any { it.key.metric=="steps" })
            assertTrue(probe.decoded>2001)
            // Retour sur les portes : lecture réussie déjà connue, rien n'est redécodé.
            probe.reset()
            val doorsAgain=HealthReading2027.familySeriesDoors(data,HealthFamily.ACTIVITY,from,through,zone)
            assertEquals(doors.map { it.key },doorsAgain!!.map { it.key })
            assertEquals(0L,probe.decoded)
        } finally { helper.close() }
    }

    @Test fun aDifferentWindowIsReallyAttemptedAgain()=runBlocking {
        val probe=SqlProbe()
        val helper=open()
        try {
            val data=HealthDataStore(probe.wrap(helper.writableDatabase))
            put(data,denseFixture())
            val from=denseDay.minusDays(30)
            warmIndex(data,from,through)
            assertTrue(readDashboard(data,from,through,zone).limited)
            // Fenêtre différente contenant le jour dense : vraie nouvelle tentative (toujours refusée).
            probe.reset()
            val shorter=readDashboard(data,denseDay.minusDays(2),through,zone)
            assertTrue(shorter.limited)
            assertTrue("une autre fenêtre est réellement tentée",probe.decoded>=2001)
            // Fenêtre sans le jour dense : lecture normale, la mémoire de refus ne fuit pas ailleurs.
            val afterDense=readDashboard(data,LocalDate.of(2026,10,1),LocalDate.of(2026,10,2),zone)
            assertEquals(0,afterDense.values.size) // aucune donnée après le jour dense
            assertFalse(afterDense.limited)
        } finally { helper.close() }
    }

    @Test fun newImportAfterConsultationInvalidatesTheKnownRefusal()=runBlocking {
        val probe=SqlProbe()
        val helper=open()
        try {
            val data=HealthDataStore(probe.wrap(helper.writableDatabase))
            put(data,denseFixture())
            val from=denseDay.minusDays(30)
            warmIndex(data,from,through)
            assertTrue(readDashboard(data,from,through,zone).limited)
            // Nouvel import pendant/après la consultation : la re-consultation est une vraie lecture.
            put(data,listOf(steps("late-0",through.minusDays(3),700,3100,0)))
            probe.reset()
            val afterImport=readDashboard(data,from,through,zone)
            assertTrue(afterImport.limited)
            assertTrue("un nouvel import force une re-tentative réelle",probe.decoded>=2001)
            // Et le nouveau refus est à son tour connu : la suite ne redécode plus.
            probe.reset()
            assertTrue(readDashboard(data,from,through,zone).limited)
            assertEquals(0L,probe.decoded)
        } finally { helper.close() }
    }

    @Test fun personalCorrectionInvalidatesTheKnownRefusal()=runBlocking {
        val probe=SqlProbe()
        val helper=open()
        try {
            val data=HealthDataStore(probe.wrap(helper.writableDatabase))
            put(data,denseFixture())
            val from=denseDay.minusDays(30)
            warmIndex(data,from,through)
            assertTrue(readDashboard(data,from,through,zone).limited)
            // Exclusion personnelle d'une mesure : la re-consultation est une vraie lecture.
            val day=through.minusDays(1)
            val a=day.atStartOfDay(zone).toInstant(); val b=day.plusDays(1).atStartOfDay(zone).toInstant()
            val record=data.current(a,b).records.single { it.raw.key.type=="StepsRecord" }
            val field=record.raw.fields["count"] as JsonObject
            val evidence=TrustedHealthDisplay.quantity(record.raw,"fields.count",field)!!
            val point=EpisodeMetricPoint(record.revision,record.raw.key,"fields.count","steps",
                Instant.parse(record.raw.time.start),Instant.parse(record.raw.time.end ?: record.raw.time.start),evidence)
            data.correct(HealthCorrection.exclude(point))
            probe.reset()
            val after=readDashboard(data,from,through,zone)
            assertTrue(after.limited)
            assertTrue("une correction personnelle force une re-tentative réelle",probe.decoded>=2001)
            probe.reset()
            assertTrue(readDashboard(data,from,through,zone).limited)
            assertEquals(0L,probe.decoded)
        } finally { helper.close() }
    }

    @Test fun cancelledFirstAttemptIsNeverRememberedAsRefusal()=runBlocking {
        val probe=SqlProbe()
        val helper=open()
        try {
            val data=HealthDataStore(probe.wrap(helper.writableDatabase))
            put(data,denseFixture())
            val from=denseDay.minusDays(30)
            warmIndex(data,from,through)
            // Interruption pendant la lecture : aucune publication, aucune mémorisation du refus.
            try {
                readDashboard(data,from,through,zone) { throw CancellationException("SYNTHETIC-cancel") }
                fail("une lecture interrompue ne peut pas publier un résultat")
            } catch(expected:CancellationException) { }
            probe.reset()
            val real=readDashboard(data,from,through,zone)
            assertTrue(real.limited)
            assertTrue("après une interruption, la tentative suivante est un vrai parcours",probe.decoded>=2001)
            probe.reset()
            assertTrue(readDashboard(data,from,through,zone).limited)
            assertEquals(0L,probe.decoded)
        } finally { helper.close() }
    }

    @Test fun incoherentRecordRefusesWholeSummaryWithoutRescan()=runBlocking {
        val probe=SqlProbe()
        val helper=open()
        try {
            val data=HealthDataStore(probe.wrap(helper.writableDatabase))
            val day=LocalDate.of(2026,9,20)
            put(data,listOf(
                steps("s0",day,480,3000,0),steps("s1",day.plusDays(1),480,3200,0),steps("s2",day.plusDays(2),480,3400,0),
                incoherentExercise("bad",day.plusDays(1).atTime(18,0).atZone(zone).toInstant())))
            val range=HealthMetricRange(day.atStartOfDay(zone).toInstant(),day.plusDays(3).atStartOfDay(zone).toInstant())
            val from=day; val throughDay=day.plusDays(2)
            warmIndex(data,from,throughDay)
            // Le tableau de bord reste lisible (l'audit ne le refuse pas) : le refus est bien celui du résumé.
            assertFalse(readDashboard(data,from,throughDay,zone).limited)
            probe.reset()
            val first=readHealthSummary(data,range,zone,HealthSummaryResolution.MONTH)
            assertTrue("une session incohérente refuse le résumé en bloc",first.limited)
            assertTrue(probe.decoded>=4)
            // Re-consultation : le refus déterministe est connu, rien n'est redécodé.
            probe.reset()
            val second=readHealthSummary(data,range,zone,HealthSummaryResolution.MONTH)
            assertTrue(second.limited)
            assertEquals("un refus de résumé déjà connu ne doit rien redécoder",0L,probe.decoded)
        } finally { helper.close() }
    }

    @Test fun exclusionAfterConsultationInvalidatesDoorsAndStaysExact()=runBlocking {
        val probe=SqlProbe()
        val helper=open()
        try {
            val data=HealthDataStore(probe.wrap(helper.writableDatabase))
            val day=LocalDate.of(2026,9,26)
            put(data,listOf(steps("d0",day,480,3000,0),steps("d1",day.plusDays(1),480,3200,0),
                steps("d2",day.plusDays(2),480,3400,0)))
            val from=day; val throughDay=day.plusDays(2)
            warmIndex(data,from,throughDay)
            // Première consultation : portes rendues et déjà connues (lecture réussie).
            val doors=HealthReading2027.familySeriesDoors(data,HealthFamily.ACTIVITY,from,throughDay,zone)!!
            val steps0=doors.single { it.key.metric=="steps" }
            assertEquals(3L,steps0.scalarCount)
            assertEquals(0,steps0.excluded)
            // Exclusion personnelle de la dernière mesure : l'ancien résultat est invalidé…
            val a=throughDay.atStartOfDay(zone).toInstant(); val b=throughDay.plusDays(1).atStartOfDay(zone).toInstant()
            val record=data.current(a,b).records.single { it.raw.key.type=="StepsRecord" }
            val field=record.raw.fields["count"] as JsonObject
            val evidence=TrustedHealthDisplay.quantity(record.raw,"fields.count",field)!!
            val point=EpisodeMetricPoint(record.revision,record.raw.key,"fields.count","steps",
                Instant.parse(record.raw.time.start),Instant.parse(record.raw.time.end ?: record.raw.time.start),evidence)
            data.correct(HealthCorrection.exclude(point))
            // …la re-consultation est une vraie lecture et rend le résultat exact :
            // trois observations reçues, une exclue par toi, deux dans les comptes.
            probe.reset()
            val doorsAgain=HealthReading2027.familySeriesDoors(data,HealthFamily.ACTIVITY,from,throughDay,zone)!!
            assertTrue("une correction force une relecture réelle des portes",probe.decoded>0)
            val steps1=doorsAgain.single { it.key.metric=="steps" }
            assertEquals(2L,steps1.scalarCount)
            assertEquals(1,steps1.excluded)
        } finally { helper.close() }
    }
}
