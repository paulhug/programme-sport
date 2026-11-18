package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36],application=TestSportApplication::class)
class AssistantProgramIntegrationTest {
    private val now=1_800_000_000_000L
    private val clock=Clock.fixed(Instant.ofEpochMilli(now),ZoneOffset.UTC)
    private fun database()=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()

    @Test fun `assistant declaration enriches matching canonical activity instead of duplicating it`()=runBlocking {
        val db=database();val repo=Repository(db,clock)
        try {
            val watch=Activity("watch","run",now,"UTC",duration=1500,distanceM=5000.0,
                sources=listOf(Source(Origin.IMPORTED,"Health Connect","watch-1",now)))
            repo.put("activity",watch.id,Codec.json.encodeToString(watch),watch.at,"health","watch-1")
            val proposal=AssistantIntake.parse("Aujourd’hui j’ai fait un 5 km, RPE 9",now,ZoneOffset.UTC)
            repo.confirmAssistant(proposal,ContentPack.load(),ZoneOffset.UTC)
            val snapshot=Snapshot(repo.visible.first(),true)
            assertEquals(1,snapshot.activities.size)
            assertEquals(9.0,snapshot.activities.single().rpe!!,0.0)
            assertEquals(1,snapshot.values<com.programmesport.RawActivityObservation>("raw_activity").size)
            assertEquals(2,snapshot.activities.single().sources.size)
        } finally {db.close()}
    }

    @Test fun `planned assistant activity is stored but excluded from adaptive input`()=runBlocking {
        val db=database();val repo=Repository(db,clock)
        try {
            repo.confirmAssistant(AssistantIntake.parse("Je compte courir à 18 h",now,ZoneOffset.UTC),ContentPack.load(),ZoneOffset.UTC)
            val snapshot=Snapshot(repo.visible.first(),true)
            assertEquals(ActivityState.PLANNED,snapshot.activities.single().state)
            assertTrue(snapshot.input(ContentPack.load()).activities.isEmpty())
        } finally {db.close()}
    }

    @Test fun `manual duplicate enriches an imported activity through the universal path`()=runBlocking {
        val db=database();val repo=Repository(db,clock)
        try {
            val imported=Activity("imported","run",now,"UTC",duration=1500,distanceM=5000.0,
                sources=listOf(Source(Origin.IMPORTED,"Strava","s1",now)))
            repo.put("activity",imported.id,Codec.json.encodeToString(imported),now,"health","s1")
            val manual=Activity("manual","run",now+30_000,"UTC",duration=1510,distanceM=5010.0,rpe=8.0,
                sources=listOf(Source(Origin.MANUAL,"Formulaire",at=now)))
            repo.saveActivity(manual)
            val snapshot=Snapshot(repo.visible.first(),true)
            assertEquals(1,snapshot.activities.size)
            assertEquals(8.0,snapshot.activities.single().rpe!!,0.0)
            assertEquals(1,snapshot.values<com.programmesport.RawActivityObservation>("raw_activity").size)
        } finally {db.close()}
    }

    @Test fun `program and child edits are committed together with inheritance intact`()=runBlocking {
        val db=database();val repo=Repository(db,clock)
        try {
            val program=GoalProgram("p","Sélection",defaultPriority=1.5,created=now,modified=now)
            val goal=Goal("g","20 tractions","pull","reps",20.0,"rep",1.0,null,GoalStatus.ACTIVE,now,now)
            repo.put("goal",goal.id,Codec.json.encodeToString(goal))
            repo.saveGoalProgram(program,listOf(GoalPrograms.attach(program,goal,now+1)))
            val snapshot=Snapshot(repo.visible.first(),true)
            assertEquals(program,snapshot.goalPrograms.single())
            assertEquals("p",snapshot.goals.single().programId)
            assertEquals(1.5,GoalPrograms.resolve(program,snapshot.goals.single()).priority,0.0)
            assertEquals(1.5,snapshot.input(ContentPack.load()).goals.single().priority,0.0)
            assertEquals(1.0,snapshot.goals.single().priority,0.0)
            repo.saveGoalProgram(program.copy(title="Sélection 2027",modified=now+2),emptyList())
            assertEquals(listOf("Sélection 2027","Sélection"),repo.goalProgramHistory("p").map {it.program.title})
        } finally {db.close()}
    }
    @Test fun `explicit activity binding cannot enrich a different compatible activity`() = runBlocking {
        val db=database(); val repo=Repository(db,clock)
        try {
            val a=Activity("a","run",now,"UTC",distanceM=5000.0,sources=emptyList())
            val b=a.copy(id="b")
            for (value in listOf(a,b)) repo.put("activity",value.id,Codec.json.encodeToString(value),now)
            val proposal=AssistantProposal("compléter b",listOf(AssistantIntent.CompletedActivity("run",5000.0,7.0,now,"b")),emptyList())
            repo.confirmAssistant(proposal,ContentPack.load(),ZoneOffset.UTC)
            val values=Snapshot(repo.visible.first(),true).activities.associateBy {it.id}
            assertEquals(2,values.size)
            assertNull(values.getValue("a").rpe)
            assertEquals(7.0,values.getValue("b").rpe!!,0.0)
        } finally {db.close()}
    }
    @Test fun `stale composer cannot overwrite a changed goal or partially create its program`(): Unit = runBlocking {
        val db=database();val repo=Repository(db,clock)
        try {
            val goal=Goal("g","Grip",null,"custom_progress",null,"",1.0,null,GoalStatus.ACTIVE,now,now)
            repo.put("goal",goal.id,Codec.json.encodeToString(goal))
            repo.put("goal",goal.id,Codec.json.encodeToString(goal.copy(name="Grip corrigé",modified=now+1)))
            val program=GoalProgram("p","Programme",created=now,modified=now)
            var rejected=false
            try {repo.saveGoalProgram(program,listOf(goal.copy(programId="p")),mapOf("g" to goal))}
            catch(_:IllegalArgumentException) {rejected=true}
            assertTrue(rejected)
            val snapshot=Snapshot(repo.visible.first(),true)
            assertTrue(snapshot.goalPrograms.isEmpty())
            assertEquals("Grip corrigé",snapshot.goals.single().name)
        } finally {db.close()}
    }
    @Test fun `file reimport is idempotent and enriches without replacing manual facts`() = runBlocking {
        val db=database();val repo=Repository(db,clock)
        try {
            val manual=Activity("manual","run",now,"UTC",duration=1200,distanceM=5000.0,rpe=6.0,sources=listOf(Source(Origin.MANUAL,"Formulaire",at=now)))
            repo.put("activity",manual.id,Codec.json.encodeToString(manual),now)
            val imported=manual.copy(id="external",distanceM=5100.0,rpe=null,sources=listOf(Source(Origin.IMPORTED,"TCX",at=now)))
            val raw=RawActivityObservation("tcx:fixture:0",imported,receivedAt=now)
            assertEquals(1,repo.importActivityFile(listOf(raw)))
            assertEquals(0,repo.importActivityFile(listOf(raw)))
            val snapshot=Snapshot(repo.visible.first(),true)
            assertEquals(1,snapshot.activities.size)
            assertEquals(5000.0,snapshot.activities.single().distanceM!!,0.0)
            assertEquals(6.0,snapshot.activities.single().rpe!!,0.0)
            assertEquals(1,snapshot.values<com.programmesport.RawActivityObservation>("raw_activity").size)
        } finally {db.close()}
    }
    @Test fun `ambiguous activity confirmation rolls back every proposed fact`(): Unit = runBlocking {
        val db=database();val repo=Repository(db,clock)
        try {
            val a=Activity("a","run",now,"UTC",distanceM=5000.0,sources=emptyList())
            for(value in listOf(a,a.copy(id="b"))) repo.put("activity",value.id,Codec.json.encodeToString(value),now)
            val proposal=AssistantIntake.parse("Aujourd’hui j’ai fait un 5 km, RPE 9",now,ZoneOffset.UTC)
            var rejected=false
            try {repo.confirmAssistant(proposal,ContentPack.load(),ZoneOffset.UTC)}
            catch(_:IllegalArgumentException) {rejected=true}
            assertTrue(rejected)
            val snapshot=Snapshot(repo.visible.first(),true)
            assertEquals(2,snapshot.activities.size)
            assertTrue(snapshot.activities.all {it.rpe==null})
            assertTrue(snapshot.values<com.programmesport.RawActivityObservation>("raw_activity").isEmpty())
        } finally {db.close()}
    }
    @Test fun `program pause preserves children and rejects stale confirmation`(): Unit = runBlocking {
        val db=database();val repo=Repository(db,clock)
        try {
            val program=GoalProgram("p","Escalade hiver",created=now,modified=now)
            val goal=Goal("g","Grip",null,"custom_progress",null,"",1.0,null,GoalStatus.ACTIVE,now,now,programId="p")
            repo.saveGoalProgram(program,listOf(goal))
            val proposal=AssistantProposal("Mets Escalade hiver en pause",listOf(AssistantIntent.ProgramIdUpdate("p",GoalProgramStatus.PAUSED,program)),emptyList())
            repo.confirmAssistant(proposal,ContentPack.load(),ZoneOffset.UTC)
            val snapshot=Snapshot(repo.visible.first(),true)
            assertEquals(GoalProgramStatus.PAUSED,snapshot.goalPrograms.single().status)
            assertEquals(goal,snapshot.goals.single())
            assertTrue(snapshot.input(ContentPack.load()).goals.isEmpty())
            var rejected=false
            try {repo.confirmAssistant(proposal,ContentPack.load(),ZoneOffset.UTC)}
            catch(_:IllegalArgumentException) {rejected=true}
            assertTrue(rejected)
            assertEquals(2,repo.goalProgramHistory("p").size)
        } finally {db.close()}
    }
    @Test fun `manual declaration cannot silently choose between duplicate activities`(): Unit = runBlocking {
        val db=database();val repo=Repository(db,clock)
        try {
            val activity=Activity("a","run",now,"UTC",distanceM=5000.0,sources=emptyList())
            for(value in listOf(activity,activity.copy(id="b"))) repo.put("activity",value.id,Codec.json.encodeToString(value),now)
            var rejected=false
            try {repo.saveActivity(activity.copy(id="new",rpe=7.0))}
            catch(_:IllegalArgumentException) {rejected=true}
            assertTrue(rejected)
            val snapshot=Snapshot(repo.visible.first(),true)
            assertEquals(2,snapshot.activities.size)
            assertTrue(snapshot.activities.all {it.rpe==null})
            assertTrue(snapshot.values<com.programmesport.RawActivityObservation>("raw_activity").isEmpty())
        } finally {db.close()}
    }
    @Test fun `assistant program composition commits together and stale attachment writes nothing`(): Unit = runBlocking {
        val db=database();val repo=Repository(db,clock)
        try {
            val goal=Goal("g","Adresse",null,"custom_progress",null,"",1.0,null,GoalStatus.ACTIVE,now,now)
            repo.put("goal",goal.id,Codec.json.encodeToString(goal))
            val proposal=AssistantProposal("Programme équilibre",listOf(AssistantIntent.ProgramCreate("Équilibre",null,listOf("Jonglage","Appui unipodal"),listOf(goal))),emptyList())
            repo.confirmAssistant(proposal,ContentPack.load(),ZoneOffset.UTC)
            val snapshot=Snapshot(repo.visible.first(),true)
            val program=snapshot.goalPrograms.single()
            assertEquals(3,snapshot.goals.size)
            assertTrue(snapshot.goals.all {it.programId==program.id})
            var rejected=false
            try {repo.confirmAssistant(proposal,ContentPack.load(),ZoneOffset.UTC)}
            catch(_:IllegalArgumentException) {rejected=true}
            assertTrue(rejected)
            val after=Snapshot(repo.visible.first(),true)
            assertEquals(1,after.goalPrograms.size)
            assertEquals(3,after.goals.size)
        } finally {db.close()}
    }
}
