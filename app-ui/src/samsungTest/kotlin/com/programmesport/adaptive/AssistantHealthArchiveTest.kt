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
class AssistantHealthArchiveTest {
    private val now=Instant.parse("2026-10-04T10:00:00Z")
    private fun scope(q:String)=AssistantHealthRequests.parse(q,now,ZoneOffset.UTC)!!
    private fun exercise(day:String,id:String,kind:String="BIKING"):RawHealthRecord {
        val at=Instant.parse("${day}T08:00:00Z")
        return RawHealthRecord(RecordKey("samsung_direct","ExerciseType",id),MeasureTime(at.toString(),at.plusSeconds(3600).toString()),
            Provenance("SYNTHETIC",sdkVersion="SYNTHETIC",modifiedAt=now.toString()),now.toString(),buildJsonObject {
                put("EXERCISE_TYPE",kind);put("privateNote","SYNTHETIC SECRET DO NOT EXPOSE")
                putJsonArray("SESSIONS") { add(buildJsonObject {
                    put("exerciseType",kind);put("startTime",at.toString());put("endTime",at.plusSeconds(3600).toString())
                    put("distance",buildJsonObject { put("value",20000);put("unit","m") })
                    putJsonArray("log") { repeat(100) { n->add(buildJsonObject {
                        put("timestamp",at.plusSeconds(n.toLong()).toString());put("latitude",48.123);put("longitude",2.345)
                    }) } }
                }) }
            })
    }
    @Test fun recentSearchCrossesEmptyMonthsAndReopensWithoutMovingMarchToImportDate()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val raws=(1..6).map { exercise("2026-03-0$it","SYNTHETIC-$it") }
            db.data.confirm(EpisodeFixtures.put(db.data,raws).id,true);db.reopen()
            val adapter=AssistantHealthArchive { db.data }
            val a=adapter.read(scope("montre-moi mes dernières sorties vélo"))
            assertTrue(a.text,a.text.contains("2026-03-06"));assertTrue(a.text.contains("2026-03-02"))
            assertFalse(a.text.contains("2026-03-01"));assertFalse(a.text.contains("2026-10-04"))
            assertFalse(a.facts.joinToString().contains("SECRET"));assertFalse(a.facts.joinToString().contains("48.123"))
            // Warm derived summaries survive restart and contain no GPS. Raw archive remains intact.
            db.reopen();assertEquals(a,AssistantHealthArchive { db.data }.read(scope("montre-moi mes dernières sorties vélo")))
            assertEquals(raws.toSet(),db.data.current(Instant.parse("2026-03-01T00:00:00Z"),now).records.map { it.raw }.toSet())
        } finally { db.helper.close() }
    }
    @Test fun restingRecordsUseDedicatedIndexedFamilyAndIgnoreOrdinaryHeartRate()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val r=listOf("01","02","03","25","26","27").mapIndexed { i,day->
                RawHealthRecord(RecordKey("health_connect","RestingHeartRateRecord","SYNTHETIC-$i"),MeasureTime("2026-09-${day}T06:00:00Z"),
                    Provenance("SYNTHETIC",sdkVersion="SYNTHETIC",deviceId="WATCH"),now.toString(),buildJsonObject {
                        put("beatsPerMinute",buildJsonObject { put("value",if(i<3)60 else 55);put("unit","bpm") })
                    })
            }+exercise("2026-09-10","SYNTHETIC-SPORT")
            db.data.confirm(EpisodeFixtures.put(db.data,r).id,true);db.reopen()
            val a=AssistantHealthArchive { db.data }.read(scope("comment a évolué ma FC au repos en septembre ?"))
            assertTrue(a.text,a.text.contains("60 → 55 bpm"));assertFalse(a.facts.joinToString().contains("SYNTHETIC-SPORT"))
        } finally { db.helper.close() }
    }
    @Test fun disabledAccessAndUnrelatedQuestionsNeverOpenArchiveAndCannotCreateJournalObjects()=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(db);var reads=0
            val port=AssistantHealthPort { reads++;AssistantHealthAnalysis.unavailable("Archive synthétique vide.") }
            repo.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=false)),now.toEpochMilli())
            val disabled=interpretAssistant(repo,Snapshot(repo.current(),true),ContentPack.load(),null,"combien ai-je couru en septembre ?","off",health=port)
            assertEquals(0,reads);assertTrue(disabled.turn.answer.contains("désactivé"));assertTrue(disabled.proposal.intents.isEmpty())
            interpretAssistant(repo,Snapshot(emptyList(),true),ContentPack.load(),null,"Bonjour","other",health=port)
            assertEquals(0,reads)
            val a=interpretAssistant(repo,Snapshot(emptyList(),true),ContentPack.load(),null,"combien ai-je couru en septembre ?","on",health=port)
            assertEquals(1,reads);assertTrue(a.turn.answer.contains("Je peux"));assertTrue(a.proposal.intents.isEmpty())
            assertTrue(repo.current().all { it.kind in setOf("settings","assistant_turn") })
            val reopened=Repository(db).conversation("on").single()
            assertEquals(a.turn.answer,reopened.answer);assertEquals(a.turn.engineFacts,reopened.engineFacts)
        } finally { db.close() }
    }
}
