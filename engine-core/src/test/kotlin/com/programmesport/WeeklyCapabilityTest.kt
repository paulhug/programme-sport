package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class WeeklyCapabilityTest {
    private val pack=ContentPack.load()
    private val now=1_800_000_000_000L
    @Test fun exactDeepSquatPredicateKeepsUnknownRulesAndHistoricalSetsIntact() {
        val step=Step("s","back_squat",Block.MAIN,1,5,rest=60,instruction="",purpose="")
        val plan=Plan("p","SYNTHETIC","strength",listOf(step))
        val session=Session("s",plan,now,step.id)
        val action=Action("a",session.id,ActionKind.VALIDATE,now,0,"fixture")
        val pain=Pain("p","genou","left",3,now-1,"effort",setOf("no_deep_squat"))
        assertThrows(IllegalArgumentException::class.java) { SessionActionSafety.check(session,action,listOf(pain),pack) }
        SessionActionSafety.check(session,action,listOf(pain.copy(rules=setOf("no_kipping"))),pack)
        SessionActionSafety.check(session,action,listOf(pain.copy(status="resolved")),pack)
        SessionActionSafety.check(session,action,listOf(pain.copy(until=now-1)),pack)
        assertEquals(plan,session.plan);assertTrue(session.actual.isEmpty())
        assertFalse(RestrictionGate.isDeepSquat("box_squat"));assertFalse(RestrictionGate.isDeepSquat("split_squat"))
    }
    @Test fun modelCannotChooseUnaskedBudgetOrGrantItselfAReviewPermit() {
        val world=AssistantTestProfile.world()
        val raw="""{"tools":[{"name":"modify_weekly_budget","arguments":{"minutes":"1=30,3=60"}}]}"""
        val refused=CapabilityCatalog.fromModel(raw,CapabilityContext(world,CapabilityCaller.COPILOT,"Bonjour"))
        assertEquals(CapabilityError.AMBIGUOUS,refused.error)
        val valid=CapabilityCatalog.fromModel(raw,CapabilityContext(world,CapabilityCaller.COPILOT,"Prépare mes disponibilités : 1=30,3=60"))
        assertTrue(valid.message,valid.succeeded)
        assertTrue(valid.value is CapabilityValue.WeeklyBudget)
        assertEquals(1,valid.actions.count {it.kind==AssistantActions.REVIEW})
        assertEquals(world.settings,world.input.settings)
        assertFalse(CapabilityCatalog.fromModel(raw.dropLast(1)+",\"approve\":true}",CapabilityContext(world,CapabilityCaller.COPILOT,"Prépare mes disponibilités : 1=30,3=60")).succeeded)
    }
    @Test fun sameCanonicalRecordsSeparateRepetitionsLoadKindsAndKeepPastDespiteCurrentRestriction() {
        fun activity(id:String,kg:Double,reps:Int,kind:LoadKind=LoadKind.BAR_TOTAL)=Activity(id,"strength",now, "UTC",sources=listOf(Source(Origin.MANUAL,"SYNTHETIC",at=now)),sets=listOf(
            SetResult(id,"s","back_squat",Block.MAIN,1,now+id.last().code,Load(kind,kg,tare=20.0),reps=reps,techniqueOk=true)))
        val acts=listOf(activity("a1",60.0,5),activity("a2",70.0,3),activity("a3",65.0,5),activity("a4",90.0,5,LoadKind.MACHINE))
        val wall=JournalNovelties.recordsWall(acts,emptyList(),emptyList(),java.time.ZoneId.of("UTC"))
        val improved=wall.rows.filter {it.status==RecordStatus.BEATEN}
        assertEquals(1,improved.size);assertEquals(65.0,improved.single().value!!,0.0)
        assertTrue(improved.single().protocol.contains("reps:5"))
        assertEquals(4,wall.rows.size)
    }
    @Test fun guideCandidatesNeedTheActualAdmissionRegistryAndReservedGuidesStayUnavailable() {
        assertFalse(PedagogyContracts.offer("bear_crawl").guideAvailable)
        assertFalse(PedagogyContracts.offer("hanging_knee").guideAvailable)
        val admitted=setOf("farmer","db_step_up","leg_press","lat_pulldown")
        admitted.forEach { assertTrue(it,PedagogyContracts.offer(it,admittedGuides=admitted).guideAvailable) }
        assertFalse(PedagogyContracts.offer("burpee",admittedGuides=setOf("burpee")).guideAvailable)
        assertFalse(PedagogyContracts.offer("farmer",listOf("zone"),admitted).guideAvailable)
    }
    @Test fun chapterCacheStopsAtAFutureRestrictionAndKeepsFullPackContentInItsIdentity() {
        SelfMemory.clear()
        val at=java.time.Instant.parse("2026-11-08T09:00:00Z").toEpochMilli()
        val pain=Pain("later","genou","left",3,at+1000,"effort",setOf("no_deep_squat"))
        val input=Input(emptyList(),emptyList(),listOf(pain),pack.equipment,Settings(timeZoneId="Europe/Paris"))
        val journal=SelfJournal(input)
        val before=SelfModel.sundayChapter(pack,journal,at)
        assertTrue(before.facts.restrictions.none {it.id==pain.id})
        val after=SelfModel.sundayChapter(pack,journal,at+1001)
        assertTrue(after.facts.restrictions.any {it.id==pain.id})
        val changed=pack.copy(templates=pack.templates.map {it.copy(name=it.name+" changed")})
        val revised=SelfModel.sundayChapter(changed,journal,at+1001)
        assertNotSame(after,revised)
    }

}
