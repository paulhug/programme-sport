package com.programmesport.chemin.c4

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.chemin.c4.composition.PathPrescriptionCritic
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** D49 uses actual existing solver plans; another distance never becomes a marathon measure. */
class D49MarathonBaseTest {
    private val pack=ContentPack.load()
    private val now=1_800_000_000_000L
    private val day=86_400_000L
    private val phrase="Marathon de Paris en 3 h 15 l'an prochain"
    private val prerequisite="Les séances à allure marathon viendront avec une mesure : un semi ou une sortie test."
    private fun facts():PathFacts {
        val runs=listOf(3L,7L,11L).map { ago->Activity("SYNTHETIC-run-$ago","run",now-ago*day,"UTC",
            duration=2700,distanceM=6000.0,rpe=4.0,sources=listOf(Source(Origin.MANUAL,"SYNTHETIC · réalisé",at=now-ago*day))) }
        val p=pack.tests.single {it.id=="run_10k"}
        val reference=TestResult("SYNTHETIC-10k",p.id,3600.0,now-2*day,true,true,context="standardized",version=p.version,
            attempt="SYNTHETIC-10k",conditions=BenchmarkConditions("route",warmupDose=1,
                course=BenchmarkCourse("road",true,true,300,390)),seconds=3600.0,distanceM=10000.0,lowerIsBetter=true)
        return PathFacts(pack,SelfJournal(Input(runs,emptyList(),emptyList(),pack.equipment.map {it.copy(confirmed=true)},
            Settings(easyPace=390,timeZoneId="UTC",weeklyMinutes=(1..7).associateWith {180},windows=listOf("00:00","23:59"))),
            tests=listOf(reference),entries=runs.map { a -> Entry("SYNTHETIC-rev-${a.id}",a.id,"activity",a.at,a.at,"UTC",Codec.json.encodeToString(a)) } +
                Entry("SYNTHETIC-rev-${reference.id}",reference.id,"test",reference.at,reference.at,"UTC",Codec.json.encodeToString(reference))),now,"SYNTHETIC-d49-revision",true)
    }
    private fun project(f:PathFacts):PathProject {
        val q=AmbitionProtocols.catalogue(f,phrase).single {it.requirement.selection.capacityId=="energy.aerobic_base"}
        val p=q.options.single {it.protocol.id=="run_marathon_42195"}.protocol
        val configuration=AmbitionProtocols.configure(phrase,pack,listOf(AmbitionProtocolChoice(q.requirement.id,p.id,p.version,mapOf("terrain" to "road"))))
        return CheminProjector.project(AmbitionUnderstanding.understand(phrase),f,AmbitionProtocols.selections(phrase,f,configuration))
    }
    @Test fun exactMarathonChoiceKeepsMeasurementUnknownButOffersOnlyExistingBaseWithRealProvenance() {
        val f=facts();val before=f.copy();val p=project(f)
        val requirement=p.requirements.single {it.selection.capacityId=="energy.aerobic_base"}
        val state=p.capacities.states.single {it.selection==requirement.selection}
        assertEquals(CapacityNature.UNKNOWN,state.nature);assertNull(state.value)
        assertEquals("run_marathon_42195_seconds",state.selection.metric)
        assertEquals(PathSeal.BUILT,p.seal)
        assertTrue(p.sessions.any {it.plan.id.startsWith("custom-running-easy-")})
        assertTrue(p.sessions.none {it.plan.id.startsWith("custom-running-specific-")})
        val offer=PathMethods.evaluate(listOf(requirement),f).single()
        val direct=RunningPrograms.build(pack,f.journal.input.copy(goals=listOf(offer.goal!!)),emptyList(),now,offer.goal!!.id)
        assertNull(direct.reference)
        assertEquals(direct.plans,offer.plans)
        assertEquals(setOf("SYNTHETIC-run-3","SYNTHETIC-run-7","SYNTHETIC-run-11","SYNTHETIC-10k"),offer.sources.map {it.id}.toSet())
        assertTrue(offer.sources.all {it.revision == "SYNTHETIC-rev-${it.id}"})
        assertTrue(offer.declarationCriteriaFr.any {it.contains("dont ton 10 km du")})
        assertTrue(p.chapters.any {prerequisite in it.entryCriteriaFr || prerequisite in it.exitCriteriaFr})
        assertEquals(emptyList<String>(),PathPrescriptionCritic.violations(p,f))
        assertEquals(before,f)
    }
    @Test fun changesToTenKilometreValueNeverChangeAnyMarathonBaseDoseOrCreateASpecificPace() {
        val f=facts();val before=project(f)
        val changed=f.copy(journal=f.journal.copy(tests=f.journal.tests.map {it.copy(value=2400.0,seconds=2400.0)}))
        assertEquals(before.sessions.map {it.plan},project(changed).sessions.map {it.plan})
        assertTrue(project(changed).capacities.states.filter {it.selection.capacityId=="energy.aerobic_base"}.all {it.value==null})
    }
    @Test fun explicitUnknownProtocolIsNeverSilentlyReplacedByTheBaseMethod() {
        val f=facts();val q=AmbitionProtocols.catalogue(f,phrase).first()
        val unknown=AmbitionProtocols.configure(phrase,pack,listOf(AmbitionProtocolChoice(q.requirement.id)))
        val p=CheminProjector.project(AmbitionUnderstanding.understand(phrase),f,AmbitionProtocols.selections(phrase,f,unknown))
        assertTrue(p.sessions.isEmpty())
        assertNull(p.requirements.single {it.selection.capacityId=="energy.aerobic_base"}.selection.scopeId)
    }
    @Test fun baseStillObeysConfirmationRestLivePainAndUnavailableRunningGuards() {
        val f=facts();val input=f.journal.input
        val blocked=listOf(f.copy(understandingConfirmed=false),
            f.copy(journal=f.journal.copy(input=input.copy(declined=true))),
            f.copy(journal=f.journal.copy(input=input.copy(live=true))),
            f.copy(journal=f.journal.copy(input=input.copy(settings=input.settings.copy(easyPace=null)))),
            f.copy(journal=f.journal.copy(input=input.copy(settings=input.settings.copy(availability=mapOf("run" to "paused"))))),
            f.copy(journal=f.journal.copy(input=input.copy(pain=listOf(Pain("red","genou","gauche",5,now-1,"effort",setOf("no_impact"),redFlag=true))))))
        blocked.forEach {assertTrue(project(it).sessions.isEmpty())}
    }
    @Test fun missingPastRealizationsDoNotInventProvenanceAndFutureOrHistoricalTestsAreNotCited() {
        val f=facts()
        for (tests in listOf(emptyList(),f.journal.tests.map {it.copy(at=now+1)},f.journal.tests.map {it.copy(at=now-150*day)})) {
            val noFacts=f.copy(journal=f.journal.copy(input=f.journal.input.copy(activities=emptyList()),tests=tests))
            assertTrue(project(noFacts).sessions.isEmpty())
        }
    }
}
