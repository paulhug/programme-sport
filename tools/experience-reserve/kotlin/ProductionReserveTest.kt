package com.programmesport.production

import com.programmesport.*
import com.programmesport.healtharchive.*
import com.programmesport.experience.training.*
import com.programmesport.experience.programs.*
import com.programmesport.experience.outdoor.*
import com.programmesport.experience.health.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import org.junit.Assert.*
import org.junit.Test
import java.util.Locale
import java.util.TimeZone

class ProductionReserveTest {
    @Test fun exportsAreDeterministicAcrossRepeatedCallsLocaleAndTimezone() {
        val locale=Locale.getDefault();val zone=TimeZone.getDefault()
        try {
            val a=ProductionReserveExport.scenarios().toString()
            Locale.setDefault(Locale.US);TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Auckland"))
            assertEquals(a,ProductionReserveExport.scenarios().toString())
            assertEquals(ProductionReserveExport.anatomy(),ProductionReserveExport.anatomy())
        } finally {Locale.setDefault(locale);TimeZone.setDefault(zone)}
    }
    @Test fun sessionStoryReplaysRealActionsAndKeepsActualThroughPauseCodecAndResume() {
        val story=ProductionScenarios.sessions()
        var replay=story.initial
        story.actions.forEachIndexed {index,action ->
            replay=SessionReducer.apply(replay,action)
            assertEquals(story.frames[index+1].session,replay)
        }
        val paused=story.frames.first {it.key=="pause"}
        val resumed=story.frames.last()
        assertTrue(LiveSessions.scene(ProductionScenarios.live(paused)).focus is Focus.Paused)
        assertEquals(paused.session.actual,resumed.session.actual)
        assertEquals(1,resumed.session.actual.size)
        assertEquals(120_000L,resumed.wall-paused.wall)
        assertEquals(resumed.session,Codec.json.decodeFromString<Session>(Codec.json.encodeToString(resumed.session)))
    }
    @Test fun programAndDenseHistoryAreUsableByTheExistingComposerWithoutInventedProgress() {
        val input=ProductionScenarios.programs()
        val scene=ProgramsHub.scene(input)
        assertEquals(250,input.activities.size)
        assertEquals(250,input.activities.map {it.id}.toSet().size)
        assertTrue(input.activities.any {it.duration==null})
        assertTrue(scene.active.any {it.id=="SYNTHETIC-program"})
        assertTrue(scene.resting.any {it.id=="SYNTHETIC-paused-program"})
        assertTrue(scene.active.filter {it.id.startsWith("SYNTHETIC-")}.all {it.gauge==null})
    }
    @Test fun healthRetainsOriginalRevisionsAndSeparatesSourceConflictsAbsenceAndZero() {
        val story=ProductionScenarios.health()
        val current=ProductionScenarios.currentHealth(story)
        val values=current.flatMap {HealthDashboard.values(it)}
        assertEquals(550,story.initial.size)
        assertNotEquals(story.initial.first().fields,story.providerRevisions.single().fields)
        assertEquals(story.initial.first().key,story.providerRevisions.single().key)
        assertEquals("70.125",(story.initial.first().fields["weight"] as kotlinx.serialization.json.JsonObject)["value"].toString())
        val competing=values.filter {it.metric=="resting_heart_rate" && it.at==ProductionScenarios.now.minusSeconds(3600)}
        assertEquals(2,competing.map {it.sourceKey}.toSet().size)
        assertEquals(setOf("58","83"),competing.map {it.value.toPlainString()}.toSet())
        assertTrue(values.any {it.metric=="steps" && it.value.signum()==0})
        assertEquals(67,values.count {it.metric=="weight"})
        assertEquals(true,values.first {it.recordKey==story.initial.first().key}.revisionInfo?.providerRevised)
        assertTrue(values.filter {it.metric=="weight"}.all {it.at < ProductionScenarios.now})
    }
    @Test fun denseGraphUsesOriginalIdsAndDrillsToOneExactSuppliedObservation() {
        val values=ProductionScenarios.currentHealth(ProductionScenarios.health()).flatMap {HealthDashboard.values(it)}
        val key=SeriesKey.of(values.first {it.metric=="resting_heart_rate"})
        val scene=SeriesComposer(ProductionScenarios.zone,budget=40).compose(key,values,
            TimeWindow(ProductionScenarios.now.minusSeconds(4000),ProductionScenarios.now),ProductionScenarios.now)
        assertTrue(scene.dense)
        assertEquals(480,scene.stats!!.count)
        val point=SeriesComposer.inspect(scene,0.5f)!!
        val original=values.single {it.id==point.obs.id}
        assertEquals(original.value,point.obs.value)
        assertEquals(original.revision,point.obs.revision)
        assertTrue(scene.envelopes.all {it.low.obs.id in values.map {v->v.id} && it.high.obs.id in values.map {v->v.id}})
    }
    @Test fun outdoorHasAnActualReliefGapAndOutdatedOfflineMetadataWithoutASafetyClaim() {
        val input=ProductionScenarios.outdoor()
        assertEquals(OfflineCoverage.OUTDATED,input.offline)
        val profile=OutdoorScenes.profile(input.route!!)!!
        assertEquals(2,profile.runs.size);assertEquals(1,profile.gaps.size)
        assertTrue(profile.coverageFraction>0 && profile.coverageFraction<1)
        assertNull(input.route!!.terrain.last().hikingGrade)
        assertNull(input.route!!.terrain.first().access)
        assertNull(input.route!!.durationEstimateSeconds)
        assertTrue(OutdoorScenes.route(input).statuses.any {it.tone==StatusTone.WARNING})
    }
    @Test fun assistantInstallationIsDistinctFromSyntheticInferenceAndHasNoHealthConsent() {
        val states=ProductionScenarios.assistant()
        assertTrue(states.all {!it.healthConsent})
        val lost=states.single {it.key=="process-lost"}
        assertTrue(lost.installationVerified);assertFalse(lost.inferenceOperational)
        assertEquals(AssistantFallbackReason.ENGINE_PROCESS_LOST,lost.reason)
        val conversation=ProductionScenarios.conversation()
        assertEquals(36,conversation.turnCount);assertEquals(36,conversation.replay.size)
        assertTrue(conversation.library.isEmpty())
    }
    @Test fun searchFindsActualExercisesAndDoesNotExposePrivateObjectsWithoutScope() {
        val program=ProductionScenarios.programs().programs.first().copy(id="bench",title="SYNTHETIC private token")
        val input=ObjectSearchInputs(ProductionScenarios.pack,programs=listOf(program))
        assertTrue(ObjectSearchBridge.find("traction",input).hits.any {it.kind==ObjectKind.EXERCISE && it.id=="pullup"})
        assertTrue(ObjectSearchBridge.find("developpe coucher",input).hits.any {it.id=="bench" && it.kind==ObjectKind.EXERCISE})
        val denied=ObjectSearchBridge.find("private token",input)
        assertTrue(denied.hits.isEmpty());assertTrue(ObjectKind.PROGRAM in denied.omittedPrivateKinds)
        val allowed=ObjectSearchBridge.find("private token",input,setOf(ObjectKind.PROGRAM))
        assertEquals(listOf(ObjectHit(ObjectKind.PROGRAM,"bench",program.title)),allowed.hits)
        assertTrue(ObjectSearchBridge.find("traction",input,limit=1).limited)
        assertFalse(ObjectSearchBridge.find("randomabsentword",input).limited)
        assertTrue(ObjectSearchBridge.find(" ",input,setOf(ObjectKind.PROGRAM)).hits.isEmpty())
        assertTrue(ObjectSearchBridge.find("!!!",input,setOf(ObjectKind.PROGRAM)).hits.isEmpty())
        assertTrue(ObjectSearchBridge.find(" ".repeat(200)+"token",input,setOf(ObjectKind.PROGRAM)).hits.isEmpty())
    }
}
