package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class AssistantHealthMetricArchiveTest {
    private val from=Instant.parse("2026-03-04T10:00:00Z")
    private fun raw(id:Int,at:Instant=from,values:List<Double> = listOf(62.25,101.125,68.0),device:String="SYNTHETIC-WATCH"):RawHealthRecord =
        EpisodeFixtures.record(id,"HeartRateRecord",buildJsonObject {
            put("privateNote","SYNTHETIC SECRET EXPORT GPS")
            put("samples",buildJsonArray { values.forEachIndexed { index,number -> add(buildJsonObject {
                put("time",at.plusSeconds(index+1L).plusNanos(123456789).toString())
                put("beatsPerMinute",buildJsonObject { put("value",number);put("unit","bpm") })
            }) } })
        }).copy(time=MeasureTime(at.toString(),at.plusSeconds(3600).toString()),
            provenance=Provenance("com.secret.application",deviceId=device,sdkVersion="SYNTHETIC",modifiedAt=EpisodeFixtures.t.toString()))
    private fun context(record:RawHealthRecord,until:Instant=from.plusSeconds(3600))=
        AssistantHealthMetricContext("heart_rate",HealthMetricExplorer.sourceKey(record),"bpm",from.toEpochMilli(),until.toEpochMilli())
    private fun scope(c:AssistantHealthMetricContext)=AssistantHealthScope(AssistantHealthNeed.METRIC,
        Instant.ofEpochMilli(c.from),Instant.ofEpochMilli(c.until),ZoneOffset.UTC,true,metric=c)

    @Test fun selectionReReadsCorrectionsAndRevisionsAtSendAndKeepsSourceUnitAndRawArchiveSeparate()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val original=raw(801)
            val competing=raw(802,values=listOf(900.25),device="SYNTHETIC-OTHER-DEVICE")
            db.data.confirm(EpisodeFixtures.put(db.data,listOf(original,competing)).id,true)
            val selected=context(original) // Selection made before the correction and new revision.
            val point=HealthEpisodes.points(db.data.current(from,from.plusSeconds(3600)).records.first { it.raw.key==original.key })
                .single { it.evidence.normalizedValue?.compareTo(java.math.BigDecimal("101.125"))==0 }
            db.data.correct(HealthCorrection.exclude(point))
            val changed=raw(801,values=listOf(64.5,101.125,68.0)).copy(sourceChangedAt=EpisodeFixtures.t.plusSeconds(60).toString(),
                provenance=original.provenance.copy(modifiedAt=EpisodeFixtures.t.plusSeconds(60).toString()))
            db.data.confirm(EpisodeFixtures.put(db.data,listOf(changed)).id,true)
            db.reopen()
            val adapter=AssistantHealthArchive { db.data }
            val answer=adapter.read(scope(selected))
            assertTrue(answer.text,answer.text.contains("2 observations"))
            assertTrue(answer.text.contains("64,5 bpm"));assertTrue(answer.text.contains("66,25 bpm"))
            assertTrue(answer.text.contains("04/03/2026 10:00:03.123456789"))
            listOf("101,125","900,25","com.secret.application","OTHER-DEVICE","EXPORT GPS",selected.sourceKey).forEach { assertFalse(answer.text,answer.text.contains(it)) }
            assertTrue(answer.facts.none { "SECRET" in it || "SYNTHETIC" in it || selected.sourceKey in it })
            val missing=adapter.read(scope(selected.copy(unit="kg")))
            assertTrue(missing.text.contains("Aucune observation"));assertFalse(missing.text.contains("0 kg"))
            assertEquals(changed,db.data.current(from,from.plusSeconds(3600)).records.single { it.raw.key==original.key }.raw)
        } finally { db.helper.close() }
    }

    @Test fun longFineWindowUsesTrueCountsExtremaAndWeightedMeanWithoutFillingEmptyDays()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val first=raw(803,values=listOf(60.0,60.0,60.0))
            val second=raw(804,at=from.plusSeconds(86400),values=listOf(100.0))
            db.data.confirm(EpisodeFixtures.put(db.data,listOf(first,second)).id,true)
            val answer=AssistantHealthArchive { db.data }.read(scope(context(first,from.plusSeconds(3*86400))))
            assertTrue(answer.text,answer.text.contains("4 observations exploitables sur 2 jours observés"))
            assertTrue(answer.text.contains("Moyenne des observations : 70 bpm"))
            assertTrue(answer.text.contains("Maximum observé : 100 bpm"))
            assertTrue(answer.text.contains("05/03/2026 10:00:01.123456789"))
            assertFalse(answer.text,Regex("(?<![0-9,.])(?:80|0) bpm\\b").containsMatchIn(answer.text))
        } finally { db.helper.close() }
    }

    @Test fun disabledAbsentAndOversizedAccessNeverCallPortAndSelectionOnlyAppliesToChosenMessage()=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(db);var calls=0;var seen:AssistantHealthScope?=null
            val port=AssistantHealthPort { request -> calls++;seen=request;AssistantHealthMetricAnalysis.answer(request.metric!!,request.zone,null) }
            val selected=AssistantContextSelection("health_metric",healthMetric=context(raw(805)))
            repo.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=false)))
            val disabled=interpretAssistant(repo,Snapshot(repo.current(),true),ContentPack.load(),null,"Explique ces données.","disabled",port,selected)
            assertEquals(0,calls);assertTrue(disabled.turn.answer.contains("désactivé"));assertTrue(disabled.proposal.intents.isEmpty())
            val absent=interpretAssistant(repo,Snapshot(emptyList(),true),ContentPack.load(),null,"Explique ces données.","absent",selectedContext=selected)
            assertTrue(absent.turn.answer.contains("pas disponible"));assertFalse(absent.turn.answer.contains("0 bpm"))
            val tooLong=selected.copy(healthMetric=selected.healthMetric!!.copy(from=from.minusSeconds(12*366L*86400).toEpochMilli()))
            val large=interpretAssistant(repo,Snapshot(emptyList(),true),ContentPack.load(),null,"Explique ces données.","long",port,tooLong)
            assertEquals(0,calls);assertTrue(large.turn.answer.contains("trop longue"))
            val first=interpretAssistant(repo,Snapshot(emptyList(),true),ContentPack.load(),null,"Explique ces données.","chosen",port,selected)
            assertEquals(1,calls);assertEquals(selected.healthMetric,seen!!.metric);assertEquals(AssistantHealthNeed.METRIC,seen!!.need)
            assertEquals(selected,first.turn.selectedContext);assertTrue(first.turn.answer.contains("Aucune observation"))
            val second=interpretAssistant(repo,Snapshot(emptyList(),true),ContentPack.load(),null,"Pourquoi le ciel est bleu ?","chosen",port)
            assertEquals(1,calls);assertNull(second.turn.selectedContext);assertTrue(second.turn.engineFacts.none { "Contexte explicitement choisi" in it })
            listOf("J’ai mal à l’épaule","Ma cheville me fait mal","J’ai des palpitations").forEachIndexed { index,question ->
                val pain=interpretAssistant(repo,Snapshot(emptyList(),true),ContentPack.load(),null,question,"pain-$index",port,selected)
                assertEquals(question,1,calls);assertEquals(question,AssistantTopic.PAIN,pain.plan.topic)
            }
            assertTrue(repo.current().all { it.kind in setOf("settings","assistant_turn") })
            assertEquals(selected,repo.conversation("chosen").first().selectedContext)
        } finally { db.close() }
    }

    @Test fun livePermissionIsCheckedBeforeOpenAndRevocationBeforeDeliveryWithdrawsFacts()=runBlocking {
        var opens=0
        val denied=AssistantHealthArchive(permitted={false},open={opens++;error("SYNTHETIC forbidden open")})
        val blocked=denied.read(scope(context(raw(806))))
        assertEquals(0,opens);assertTrue(blocked.text.contains("désactivé"))
        val db=SyntheticHealthDatabase()
        try {
            val record=raw(807)
            db.data.confirm(EpisodeFixtures.put(db.data,listOf(record)).id,true)
            var checks=0
            val adapter=AssistantHealthArchive(permitted={++checks==1},open={opens++;db.data})
            val withdrawn=adapter.read(scope(context(record)))
            assertEquals(1,opens);assertEquals(2,checks)
            assertTrue(withdrawn.text.contains("désactivé"));assertFalse(withdrawn.text.contains("101,125"))
            assertTrue(withdrawn.facts.none { "Minimum observé" in it })
        } finally { db.helper.close() }
    }

    @Test fun limitedReaderNeverDeliversAReassuringSubset()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val records=(1..2001).map { raw(9000+it,values=listOf(80.0)) }
            db.data.confirm(EpisodeFixtures.put(db.data,records).id,true)
            val answer=AssistantHealthArchive { db.data }.read(scope(context(records.first())))
            assertTrue(answer.text,answer.text.contains("limitée ou non vérifiable"))
            assertFalse(answer.text.contains("80 bpm"));assertFalse(answer.facts.any { "Moyenne des observations" in it })
            assertEquals(2001,db.data.current(from,from.plusSeconds(3600),limit=3000).records.size)
        } finally { db.helper.close() }
    }
}
