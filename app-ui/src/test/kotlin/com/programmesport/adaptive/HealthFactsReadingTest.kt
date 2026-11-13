package com.programmesport.adaptive

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.presentation.TrustedHealthDisplay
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
 * Faits Santé exploitables (H1–H5) : archive synthétique à deux producteurs, jours sans données,
 * intervalles de pas recouvrants, nuits vues par deux sources, poids exclu puis révisé, nuits
 * traversant les changements d'heure, fenêtre refusée trop longue. Identité avec les données
 * sources, aucun total inventé, messages de refus sans valeur de santé.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthFactsReadingTest {
    private val zone=ZoneId.of("Europe/Paris")
    private val today=LocalDate.of(2026,9,30)
    private val received="2026-10-02T00:00:00Z"

    private fun open()=FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration
        .builder(ApplicationProvider.getApplicationContext()).name("SYNTHETIC-facts-${UUID.randomUUID()}.db")
        .callback(object:SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
            override fun onConfigure(db:SupportSQLiteDatabase)=HealthDataStore.configureDatabase(db)
            override fun onCreate(db:SupportSQLiteDatabase)=HealthDataStore.createSchema(db)
            override fun onUpgrade(db:SupportSQLiteDatabase,a:Int,b:Int)=HealthDataStore.upgradeSchema(db,a,b)
        }).build())

    private fun put(data:HealthDataStore,records:List<RawHealthRecord>) {
        val spec=buildJsonObject { put("legacyArchive","SYNTHETIC") }
        var run=data.begin(spec,listOf(HealthImportTask("synthetic",spec)))
        records.chunked(100).forEachIndexed { index,page ->
            val before=run.tasks.single().cursor ?: ArchiveCursor("synthetic",run.id,null)
            val end=index==records.chunked(100).lastIndex
            run=data.append(run.id,"synthetic",ArchiveBatch(before,before.copy(page=before.page+1,
                token=if(end)null else "SYNTHETIC-${index+1}",complete=end),page,requestContext=spec))
        }
        data.confirm(run.id,true)
    }

    private fun provenance(id:String,producer:Int,version:Long=1)=Provenance("synthetic.producer.$producer",
        deviceId="SYNTHETIC-DEVICE-$producer",manufacturer="SYNTHETIC",model=if(producer==0)"watch" else "phone",
        clientRecordId="SYNTHETIC-$id",clientRecordVersion=version,
        modifiedAt=if(version==1L)"2026-10-01T00:00:00Z" else "2026-10-03T00:00:00Z",sdkVersion="SYNTHETIC")
    private fun record(id:String,type:String,start:Instant,end:Instant?,producer:Int,version:Long=1,fields:JsonObject) =
        RawHealthRecord(RecordKey("health_connect",type,"SYNTHETIC-facts-$id"),
            MeasureTime(start.toString(),end?.toString()),provenance(id,producer,version),received,fields)
    private fun quantity(value:String,unit:String)=buildJsonObject { put("value",JsonPrimitive(BigDecimal(value)));put("unit",unit) }
    private fun steps(id:String,day:LocalDate,fromMinute:Int,toMinute:Int,count:Int,producer:Int):RawHealthRecord {
        val start=day.atStartOfDay(zone).plusMinutes(fromMinute.toLong()).toInstant()
        return record(id,"StepsRecord",start,day.atStartOfDay(zone).plusMinutes(toMinute.toLong()).toInstant(),producer,
            fields=buildJsonObject { put("count",quantity(count.toString(),"count")) })
    }
    private fun sleep(id:String,bed:Instant,hours:Long,producer:Int,providedMinutes:Int?=null):RawHealthRecord =
        record(id,"SleepSessionRecord",bed,bed.plusSeconds(hours*3600+1400),producer,
            fields=buildJsonObject {
                put("title","SYNTHETIC nuit")
                providedMinutes?.let { put("duration",quantity((it*60).toString(),"s")) }
            })
    private fun weight(id:String,at:Instant,kg:String,producer:Int,version:Long=1):RawHealthRecord =
        record(id,"WeightRecord",at,null,producer,version,buildJsonObject { put("weight",quantity(kg,"kg")) })

    /** Neuf jours : producteur 0 quotidien, producteur 1 un jour sur trois ; trous laissés vides. */
    private fun baseRecords():List<RawHealthRecord> {
        val list=ArrayList<RawHealthRecord>()
        val days=(0 until 9).map { today.minusDays(it.toLong()) }
        // Pas : producteur 0 chaque jour ; producteur 1 les jours 0, 3, 6 (recouvrement le jour 3).
        days.forEachIndexed { index,day ->
            list+=steps("st0-$index",day,480,510,3000+index*11,0)
            if(index%3==0) list+=steps("st1-$index",day,495,525,1000+index*7,1)
        }
        // Nuits : chaque nuit de producteur 0 ; la nuit du jour 2 vue aussi par le producteur 1.
        days.forEachIndexed { index,day ->
            val bed=day.minusDays(1).atTime(23,0).atZone(zone).toInstant()
            if(index==2) {
                list+=sleep("sl0-$index",bed,8,0,providedMinutes=462)
                list+=sleep("sl1-$index",bed.plusSeconds(180),8,1,providedMinutes=null)
            } else list+=sleep("sl0-$index",bed,8,0,providedMinutes=450+index)
        }
        // Poids : producteur 0 aux jours 7, 4 puis 1 (chronologie 23→29 septembre) ;
        // jour 4 sera exclu par correction, jour 1 sera révisé ensuite (v2).
        list+=weight("w-late",days[1].atTime(8,0).atZone(zone).toInstant(),"80.900",0)
        list+=weight("w-mid",days[4].atTime(8,0).atZone(zone).toInstant(),"81.400",0)
        list+=weight("w-early",days[7].atTime(8,0).atZone(zone).toInstant(),"82.100",0)
        // Nuits traversant les changements d'heure (29 mars et 25 octobre 2025, déjà dans l'archive étendue).
        val dstMarch=LocalDate.of(2025,3,29).atTime(23,0).atZone(zone).toInstant()
        val dstOctober=LocalDate.of(2025,10,25).atTime(23,0).atZone(zone).toInstant()
        list+=sleep("dst-march",dstMarch,8,0,providedMinutes=430)
        list+=sleep("dst-october",dstOctober,8,0,providedMinutes=440)
        return list
    }

    /** Révision fournisseur ultérieure de la mesure la plus récente (même clé, version 2) — import séparé. */
    private fun revisionRecords():List<RawHealthRecord> =
        listOf(weight("w-late",today.minusDays(1).atTime(8,0).atZone(zone).toInstant(),"80.700",0,version=2))

    @Test fun nineDaysTwoProducersSleepWeightStepsStayExact()=runBlocking {
        val helper=open()
        try {
            val data=HealthDataStore(helper.writableDatabase)
            put(data,baseRecords())
            put(data,revisionRecords())
            val window=HealthFacts.Window.lastDays(9,today)

            // ——— PAS : deux séries séparées, jamais additionnées (H2).
            val stepsRead=HealthFacts.steps(data,window,zone)
            assertFalse(stepsRead.limited)
            val series=stepsRead.data!!
            assertEquals(2,series.size)
            val watch=series.single { s -> s.sourceKey.contains("producer.0") }
            val phone=series.single { s -> s.sourceKey.contains("producer.1") }
            assertEquals(9,watch.days.size)
            assertEquals(3,phone.days.size)
            // Jours sans données absents, jamais zéro : les jours du producteur 1 sont 0, 3 et 6.
            assertEquals(listOf(0,3,6).map { today.minusDays(it.toLong()) }.sorted(),phone.days.map { it.day })
            // Le jour 3, producteur 0 seul est propre ; producteur 1 recouvre SES PROPRES bornes ? Non :
            // chaque série est inspectée séparément ; le recouvrement croisé n'invalide aucun total.
            val watchDay0=watch.days.first { it.day==today }
            assertEquals(BigDecimal(3000),watchDay0.receivedTotal)
            assertTrue(watchDay0.issues.isEmpty())
            val phoneDay0=phone.days.first { it.day==today }
            assertEquals(BigDecimal(1000),phoneDay0.receivedTotal)
            val phoneDay3=phone.days.first { it.day==today.minusDays(3) }
            assertEquals(BigDecimal(1021),phoneDay3.receivedTotal)
            val phoneDay6=phone.days.first { it.day==today.minusDays(6) }
            assertEquals(BigDecimal(1042),phoneDay6.receivedTotal)
            // Unité et couverture portées par chaque jour.
            assertEquals("count",watch.days.first().unit)
            assertTrue(watch.days.first().covered)

            // ——— SOMMEIL : trois dimensions distinctes ; deux producteurs jamais fusionnés sans décision (H2).
            val sleepRead=HealthFacts.sleepNights(data,window,zone)
            assertFalse(sleepRead.limited)
            val nights=sleepRead.data!!
            // 9 nuits de la montre + la même nuit vue par le téléphone : le résolveur d'identité
            // ne fusionne jamais automatiquement deux producteurs ; deux observations restent deux nuits.
            assertEquals(10,nights.size)
            assertEquals(nights.map { it.bedAt }.sortedDescending(),nights.map { it.bedAt })
            val sameNight=nights.filter { n -> n.bedAt.atZone(zone).toLocalDate()==today.minusDays(3) }
            assertEquals(2,sameNight.size)
            assertTrue(sameNight.all { n -> n.sourcesFr.size==1 && n.observations==1 })
            // La montre fournit une durée (462 min) ; le téléphone n'en fournit aucune : absence ≠ zéro.
            val watchNight=sameNight.single { n -> n.providedSeconds!=null }
            assertEquals(462*60,watchNight.providedSeconds!!.intValueExact())
            assertTrue("la durée fournie vient de la montre",watchNight.providedSourceFr!!.contains("watch"))
            assertNull(sameNight.single { n -> n.providedSeconds==null }.providedSeconds)
            // La fenêtre coucher→réveil est la session déclarée, distincte de la durée fournie.
            assertEquals(8*3600+1400,watchNight.windowSeconds!!.intValueExact())
            // Les phases viennent du résumé compact : état, jamais de décodage ici.
            assertNotNull(watchNight.phasesState)

            // ——— POIDS : dernière mesure, révision visible, aucune interpolation (H2).
            val weightRead=HealthFacts.weight(data,window,zone)
            assertFalse(weightRead.limited)
            val facts=weightRead.data!!
            // La mesure la plus récente (jour 1) est révisée : une seule tête courante à 80.700.
            val late=facts.measures.filter { m -> m.at.atZone(zone).toLocalDate()==today.minusDays(1) }
            assertEquals(1,late.size)
            // La normalisation d'unité peut réduire l'échelle (80.700 → 80.7) : identité numérique.
            assertEquals(0,BigDecimal("80.700").compareTo(late.single().value))
            assertTrue(late.single().providerRevised==true)
            // Dernière mesure = 80.700 ; évolution 82.100 (jour 7) → 80.700 (jour 1) de la même série.
            assertEquals(0,BigDecimal("80.700").compareTo(facts.latest!!.value))
            assertEquals(0,BigDecimal("-1.400").compareTo(facts.change))
            assertEquals(3,facts.measures.size)
            assertEquals(3,facts.daysWithMeasure.size)

            // Identité avec les données sources : les pas du jour 0 producteur 0 sont exactement 3000.
            val original=data.current(today.atStartOfDay(zone).toInstant(),today.plusDays(1).atStartOfDay(zone).toInstant())
            val sourceSteps=original.records.filter { it.raw.key.type=="StepsRecord" }
                .mapNotNull { HealthDashboard.values(it,HealthCorrections(emptyList()),includeExcluded=true).firstOrNull { v -> v.metric=="steps" && v.sourceKey.contains("producer.0") } }
            assertEquals(BigDecimal(3000),sourceSteps.first().value)
            assertEquals(watchDay0.receivedTotal,sourceSteps.first().value)
        } finally { helper.close() }
    }

    @Test fun excludedWeightStaysVisibleAndNeverLatest()=runBlocking {
        val helper=open()
        try {
            val data=HealthDataStore(helper.writableDatabase)
            put(data,baseRecords())
            put(data,revisionRecords())
            // Exclure la mesure du jour 4 (81.400) — point reconstruit comme HealthDashboard.values.
            val day4=today.minusDays(4).atTime(8,0).atZone(zone).toInstant()
            val record4=data.current(day4,day4.plusSeconds(1)).records.single { it.raw.key.type=="WeightRecord" }
            val quantityField=record4.raw.fields["weight"] as JsonObject
            val evidence=TrustedHealthDisplay.quantity(record4.raw,"fields.weight",quantityField)!!
            val point=EpisodeMetricPoint(record4.revision,record4.raw.key,"fields.weight","weight",
                Instant.parse(record4.raw.time.start),Instant.parse(record4.raw.time.end ?: record4.raw.time.start),evidence)
            data.correct(HealthCorrection.exclude(point))
            val facts=HealthFacts.weight(data,HealthFacts.Window.lastDays(9,today),zone).data!!
            // L'exclusion est conservée comme compte par série ; la valeur exclue reste dans
            // l'archive (fiche source), jamais dans les mesures ni la dernière.
            assertEquals(1,facts.excludedSeries.size)
            val excludedSeries=facts.excludedSeries.single()
            assertEquals(1,excludedSeries.excludedCount)
            assertTrue(excludedSeries.sourceKey.contains("producer.0"))
            assertEquals("kg",excludedSeries.unit)
            assertEquals(2,facts.measures.size)
            assertEquals(2,facts.daysWithMeasure.size)
            assertEquals(0,BigDecimal("80.700").compareTo(facts.latest!!.value))
            // L'évolution ne saute pas par la valeur exclue : 82.100 → 80.700 reste la même série.
            assertEquals(0,BigDecimal("-1.400").compareTo(facts.change))
        } finally { helper.close() }
    }

    @Test fun overlappingSameProducerStepsInvalidateDayTotalHonestly()=runBlocking {
        val helper=open()
        try {
            val data=HealthDataStore(helper.writableDatabase)
            put(data,baseRecords())
            // Même producteur 0 : un second intervalle recouvre le premier le jour 1.
            put(data,listOf(steps("st0-overlap",today.minusDays(1),485,520,999,0)))
            val series=HealthFacts.steps(data,HealthFacts.Window.lastDays(9,today),zone).data!!
                .single { s -> s.sourceKey.contains("producer.0") }
            val day1=series.days.first { it.day==today.minusDays(1) }
            // Total absent, problème listé : aucun total partiel présenté comme complet.
            assertNull(day1.receivedTotal)
            assertTrue(day1.issues.contains("OVERLAP"))
            // Les autres jours restent exacts.
            assertEquals(BigDecimal(3000),series.days.first { it.day==today }.receivedTotal)
        } finally { helper.close() }
    }

    @Test fun dstNightsKeepRealDurations()=runBlocking {
        val helper=open()
        try {
            val data=HealthDataStore(helper.writableDatabase)
            put(data,baseRecords())
            val read=HealthFacts.sleepNights(data,HealthFacts.Window.between(LocalDate.of(2025,3,28),LocalDate.of(2025,3,31)),zone)
            assertFalse(read.limited)
            val march=read.data!!.single { n -> n.bedAt.atZone(zone).toLocalDate()==LocalDate.of(2025,3,29) }
            // Le passage à l'heure d'été : 8 h déclarées = 28 800 s réels, la fenêtre reste exacte.
            assertEquals(8*3600+1400,march.windowSeconds!!.intValueExact())
            assertEquals(430*60,march.providedSeconds!!.intValueExact())
            val october=HealthFacts.sleepNights(data,HealthFacts.Window.between(LocalDate.of(2025,10,24),LocalDate.of(2025,10,27)),zone)
                .data!!.single { n -> n.bedAt.atZone(zone).toLocalDate()==LocalDate.of(2025,10,25) }
            assertEquals(8*3600+1400,october.windowSeconds!!.intValueExact())
            assertEquals(440*60,october.providedSeconds!!.intValueExact())
        } finally { helper.close() }
    }

    @Test fun tooLongWindowRefusesEntirelyWithoutLeakingValues()=runBlocking {
        val helper=open()
        try {
            val data=HealthDataStore(helper.writableDatabase)
            put(data,baseRecords())
            // Plus de 36 600 jours : la lecture bornée refuse en bloc.
            val window=HealthFacts.Window.between(LocalDate.of(1800,1,1),LocalDate.of(2200,1,1))
            val read=HealthFacts.steps(data,window,zone)
            assertTrue(read.limited)
            assertNull(read.data)
            assertNotNull(read.refusalFr)
            assertNotNull(read.suggestionFr)
            // Aucune valeur de santé dans le refus ; les limites restent génériques.
            listOf(read.refusalFr!!,read.suggestionFr!!,read.limitsFr).forEach { text ->
                assertFalse("le message ne doit contenir aucune valeur de mesure", Regex("\\d+([.,]\\d+)?").containsMatchIn(text.replace(Regex("(7|30|90) jours"),"jours")))
                assertFalse(text.contains("kg"));assertFalse(text.contains("count"))
            }
        } finally { helper.close() }
    }

    @Test fun redactedToStringEverywhere() {
        val measure=HealthFacts.WeightMeasure(Instant.EPOCH,BigDecimal("123.456"),"kg","s","k","r",null)
        assertEquals("HealthFacts.WeightMeasure(REDACTED)",measure.toString())
        val day=HealthFacts.StepsDay(LocalDate.of(2026,9,30),"count",3,BigDecimal(9000),emptyList(),true)
        assertEquals("HealthFacts.StepsDay(REDACTED)",day.toString())
        val night=HealthFacts.SleepNight("id",Instant.EPOCH,Instant.EPOCH.plusSeconds(1),null,null,null,null,null,
            null,null,null,emptyList(),emptyList(),0,emptyList())
        assertEquals("HealthFacts.SleepNight(REDACTED)",night.toString())
        val read=HealthFacts.Read<List<HealthFacts.SleepNight>>(HealthFacts.Window.today(LocalDate.of(2026,9,30)),zone,emptyList(),false,null,null,"limites")
        assertEquals("HealthFacts.Read(REDACTED)",read.toString())
    }
}
