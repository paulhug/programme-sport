package com.programmesport

import org.junit.Assert.*
import org.junit.Test
import kotlinx.serialization.encodeToString

class CoachCycle029Test {
    private val pack=ContentPack.load()
    private val now=1800000000000L
    private val day=86400000L
    private fun input()=Input(emptyList(),emptyList(),emptyList(),pack.equipment,Settings(easyPace=390))
    private fun goal(id:String="weight")=Goal(id,id,"aerobic","weight",72.0,"kg",1.0,null,GoalStatus.ACTIVE,now-100*day,now-100*day,lowerIsBetter=true)
    private fun observation(id:String,value:Double,at:Long,source:String="Balance A",origin:Origin=Origin.MANUAL)=Observation(id,"weight",value,"kg",at,"UTC",Source(origin,source,at=at))
    private fun entry(g:Goal,id:String="e",before:String?=null,recorded:Long=now)=Entry(id,g.id,"goal",g.created,recorded,"UTC",Codec.json.encodeToString(g),before,false)

    @Test fun ObservationSourcesRemainSeparateAndRetainTheirOwnTargetGap() {
        val observations=listOf(observation("a",80.0,now-20*day),observation("b",76.0,now),observation("c",95.0,now-day,"Balance B"),observation("estimated",60.0,now,"Balance A",Origin.ESTIMATED),observation("future",50.0,now+day))
        val rows=GoalProgress.series(pack,goal(),input(),emptyList(),observations,now)
        assertEquals(2,rows.size)
        val a=rows.first {it.label.contains("Balance A")}.review
        assertEquals(listOf("a","b"),a.facts.map {it.evidence})
        assertEquals(4.0,a.remainingToTarget!!,0.0);assertEquals(.5,a.observedProgress!!,0.0)
        assertNull(a.forecast);assertTrue(a.dataIssues.isNotEmpty())
        assertEquals(listOf("c"),rows.first {it.label.contains("Balance B")}.review.facts.map {it.evidence})
    }
    @Test fun WorkResultsStayAccessibleWhenAGuidedTestExists() {
        val g=goal("push").copy(quality="push",metric="exercise_pushup_reps",unit="répétitions",target=70.0,lowerIsBetter=false,exerciseTarget=ExerciseGoalSpec("pushup",GoalMeasure.REPS,windowSeconds=120))
        val p=pack.tests.first {it.id=="pushup_120"}
        val score=TestResult("test",p.id,40.0,now-1000,true,true,context="standardized",version=p.version,attempt="test",seconds=120.0,conditions=BenchmarkConditions("Mêmes appuis",WeightContext(80.0,now-2000,false,"récente"),3))
        val row=SetResult("set","step","pushup",Block.MAIN,1,now,Load(LoadKind.BODYWEIGHT),reps=30,seconds=120,rir=0,techniqueOk=true)
        val activity=Activity("work","strength",now,"UTC",sources=emptyList(),sets=listOf(row))
        val rows=GoalProgress.series(pack,g,input().copy(activities=listOf(activity)),listOf(score),emptyList(),now)
        assertEquals(2,rows.size)
        assertEquals(30.0,rows.first {it.id=="work"}.review.latest!!.value,0.0)
        assertEquals(listOf("test"),rows.first {it.id.startsWith("test:")}.review.facts.map {it.evidence})
        assertTrue(rows.all {it.review.forecast==null})
    }
    @Test fun RegressionBeyondTargetAndAlreadyAchievedBaselineAreNotClampedOrInvented() {
        fun review(a:Double,b:Double)=GoalProgress.analyze(pack,goal(),input(),emptyList(),listOf(observation("a",a,now-day),observation("b",b,now)),now)
        assertEquals(-.5,review(80.0,84.0).observedProgress!!,0.0)
        assertEquals(1.25,review(80.0,70.0).observedProgress!!,0.0)
        assertEquals(-2.0,review(80.0,70.0).remainingToTarget!!,0.0)
        assertNull(review(70.0,69.0).observedProgress)
        assertNull(review(72.0,71.0).observedProgress)
    }
    @Test fun StaleAndInsufficientDataExplainAbstentionWithoutCreatingFacts() {
        val r=GoalProgress.analyze(pack,goal(),input(),emptyList(),listOf(observation("stale",80.0,now-60*day)),now)
        assertNull(r.forecast);assertTrue(r.dataIssues.any {it.contains("ancien",true) || it.contains("28")})
        val empty=GoalProgress.series(pack,goal(),input(),emptyList(),emptyList(),now).single().review
        assertNull(empty.latest);assertNull(empty.remainingToTarget);assertFalse(empty.dataIssues.isEmpty())
    }
    @Test fun OfflineDraftsParseExactTargetsDistancesLoadAndExplicitDates() {
        val ds=GoalDrafts.parse(pack,"5 km en 18:00 avant le 01/04/2027 ; 15 tractions avec +20 kg ; 70 pompes en 2 min ; 10 dips ; améliorer mon grip",now)
        assertEquals(5,ds.size);assertTrue(ds.toString(),ds.all {it.issue==null})
        val gs=ds.map {it.goal!!}
        assertEquals(1080.0,gs[0].target!!,0.0);assertEquals("run_5k_seconds",gs[0].metric)
        assertEquals(GoalDates.parse("01/04/2027"),gs[0].deadline)
        assertEquals(20.0,gs[1].exerciseTarget!!.load.kg!!,0.0)
        assertEquals(120,gs[2].exerciseTarget!!.windowSeconds)
        assertEquals("dips",gs[3].exerciseTarget!!.exercise);assertNull(gs[4].target)
        assertTrue(Journal.validate(gs.mapIndexed {n,g ->entry(g,"e$n")}).joinToString(),Journal.validate(gs.mapIndexed {n,g ->entry(g,"e$n")}).isEmpty())
        assertEquals(ds,GoalDrafts.parse(pack,"5 km en 18:00 avant le 01/04/2027 ; 15 tractions avec +20 kg ; 70 pompes en 2 min ; 10 dips ; améliorer mon grip",now))
    }
    @Test fun DraftParserRejectsAmbiguityUnknownConditionsAndOverflow() {
        listOf("5 km en 18:00 avant avril","5 km en 18:00 avant le 31/02/2027","15 tractions malgré douleur","70 pompes en 9223372036854775807 min","5 km en 0:00","0 km en 18:00","0 pompes","70.5 pompes","15 tractions avec +0 kg","5 km en 18:00 avec vent favorable","5 km en 50","8,5 km en 25").forEach {phrase ->
            assertNull(phrase,GoalDrafts.parse(pack,phrase,now).single().goal)
        }
        assertNull(GoalDrafts.parse(pack,"a".repeat(4001),now).single().goal)
        assertNull(GoalDrafts.parse(pack,List(11){"15 tractions"}.joinToString(";"),now).single().goal)
        assertTrue(GoalDrafts.parse(pack," ",now).isEmpty())
    }
    @Test fun CustomDistanceAndGeneralObjectivesHaveNoInventedPerformance() {
        val ds=GoalDrafts.parse(pack,"8,5 km ; améliorer mon endurance ; améliorer ma mobilité ; améliorer mon tronc ; 18 min au 5 km",now)
        assertTrue(ds.toString(),ds.all {it.goal!=null})
        assertNull(ds.first().goal!!.target);assertEquals("run_custom_8500_seconds",ds.first().goal!!.metric)
        assertEquals(1080.0,ds.last().goal!!.target!!,0.0)
        assertEquals(1500.0,GoalDrafts.parse(pack,"5 km en 25 min",now).single().goal!!.target!!,0.0)
        assertEquals(90.0,GoalDrafts.parse(pack,"5 km en 90 s",now).single().goal!!.target!!,0.0)
        assertTrue(ds.all {it.goal!!.baseline==null && it.goal!!.baselineAt==null})
    }
    @Test fun PreferenceRanksOnlySafeCandidatesAndNeverAddsAPrescription() {
        val i=input();val before=Coach.build(pack,i,emptyList(),now)
        val choice=before.candidates.last()
        val preferred=i.copy(settings=i.settings.copy(coachPreferredPlan=choice.id,coachPreferenceAt=now))
        val after=Coach.build(pack,preferred,emptyList(),now)
        assertEquals(choice,after.sessions.first().plan)
        assertEquals(before.candidates,after.candidates)
        assertTrue(after.sessions.first().reasons.any {it.contains("Choix personnel")})
        val red=Pain("p","dos","bilateral",7,now,"effort",setOf("zone"),redFlag=true)
        assertTrue(Coach.build(pack,preferred.copy(pain=listOf(red)),emptyList(),now).sessions.isEmpty())
        assertTrue(Coach.build(pack,preferred.copy(live=true),emptyList(),now).sessions.isEmpty())
        assertTrue(Coach.build(pack,preferred.copy(declined=true),emptyList(),now).sessions.isEmpty())
    }
    @Test fun QualityPreferenceCannotOverrideUnavailableGearOrRunRestriction() {
        val i=input().let {it.copy(settings=it.settings.copy(coachPreferredQuality="run",coachPreferenceAt=now),pain=listOf(Pain("p","genou","gauche",3,now,"effort",setOf("no_run"))))}
        val r=Coach.build(pack,i,emptyList(),now,true)
        assertTrue(r.sessions.none {it.plan.sport=="run"})
        assertTrue(r.candidates.flatMap {it.steps}.all {s->s.load.kind==LoadKind.BODYWEIGHT && pack.exercises.first {it.id==s.exercise}.equipment.isEmpty()})
        assertTrue(r.notices.any {it.contains("aucune proposition compatible")})
    }
    @Test fun PreferenceExpiresAfter24HoursOrNewRealActivityAndIgnoresFutureRecords() {
        val i=input().let {it.copy(settings=it.settings.copy(coachPreferredQuality="run",coachPreferenceAt=now-1000))}
        fun activity(at:Long)=Activity("a","run",at,"UTC",duration=600,sources=emptyList())
        assertTrue(CoachPreferences.active(i,now))
        assertFalse(CoachPreferences.active(i,now+day))
        assertFalse(CoachPreferences.active(i.copy(activities=listOf(activity(now))),now))
        assertTrue(CoachPreferences.active(i.copy(activities=listOf(activity(now+day))),now))
        assertFalse(CoachPreferences.active(i,now-2000))
    }
    @Test fun BudgetFiltersCompletePlansAndCannotBeOverriddenByPreference() {
        val i=input();val before=Coach.build(pack,i,emptyList(),now)
        val durations=before.candidates.associate {it.id to Coach.estimateMinutes(it)}
        val budget=durations.values.min()
        val limited=i.copy(settings=i.settings.copy(coachMaxMinutes=budget))
        val after=Coach.build(pack,limited,emptyList(),now)
        assertTrue(after.candidates.isNotEmpty())
        assertEquals(before.candidates.filter {durations.getValue(it.id)<=budget},after.candidates)
        assertTrue(after.candidates.all {it.steps.map {s->s.block}.containsAll(Block.entries)})
        val long=before.candidates.maxBy {Coach.estimateMinutes(it)}
        if(Coach.estimateMinutes(long)>budget) assertFalse(Coach.build(pack,limited.copy(settings=limited.settings.copy(coachPreferredPlan=long.id,coachPreferenceAt=now)),emptyList(),now).candidates.any {it.id==long.id})
        assertTrue(Coach.build(pack,i.copy(settings=i.settings.copy(coachMaxMinutes=1)),emptyList(),now).candidates.isEmpty())
    }
    @Test fun ImportedPreferencesRejectMalformedRangesAndContradictoryChoices() {
        val valid=Settings(coachMaxMinutes=30,coachPreferredQuality="run",coachPreferenceAt=now)
        fun issues(s:Settings)=Journal.validate(listOf(Entry("e","preferences","settings",now,now,"UTC",Codec.json.encodeToString(s),null,false)))
        assertTrue(issues(valid).isEmpty())
        listOf(valid.copy(coachMaxMinutes=0),valid.copy(coachMaxMinutes=361),valid.copy(coachPreferenceAt=null),valid.copy(coachPreferredPlan="easy_run"),valid.copy(coachPreferredQuality=" "),valid.copy(coachPreferenceAt=Long.MAX_VALUE),Settings(coachPreferenceAt=now)).forEach {assertTrue(issues(it).isNotEmpty())}
        assertTrue(issues(Settings()).isEmpty())
    }
    @Test fun GoalRevisionsExposeTargetDeadlinePriorityAndStatusWithoutChangingFacts() {
        val a=goal();val b=a.copy(target=70.0,deadline=now+day,priority=1.5,status=GoalStatus.PAUSED,modified=now)
        val rows=CoachInsights.goalHistory(listOf(entry(b,"b","a",now+1),entry(a,"a")))
        assertEquals(b,rows.first().goal)
        assertTrue(rows.first().changes.containsAll(listOf("Cible ou définition modifiée","Échéance modifiée","Priorité modifiée","Statut modifié")))
        assertEquals(listOf("Première révision affichée"),rows.last().changes)
        val deleted=entry(b,"c","b",now+2).copy(deleted=true,payload="null")
        assertTrue(CoachInsights.goalHistory(listOf(entry(a,"a"),entry(b,"b","a",now+1),deleted)).first().deleted)
    }
    @Test fun GoalHistoryRefusesCrossEntityComparisons() {
        try {CoachInsights.goalHistory(listOf(entry(goal("a"),"a"),entry(goal("b"),"b")));fail("mixed goal history accepted")} catch(_:IllegalArgumentException) {}
    }
    @Test fun RecalculationComparesDecisionEvidenceWithoutClaimingCausality() {
        val old=Activity("old","run",now-2*day,"UTC",duration=600,sources=emptyList())
        val next=Activity("new","climb",now-1000,"UTC",duration=3600,sources=emptyList())
        val decision=Decision("d",now-day,"easy_run",emptyList(),evidence=listOf(old.id),applied=true)
        val i=input().copy(activities=listOf(old,next),goals=listOf(goal().copy(modified=now)),decisions=listOf(decision))
        val changes=CoachInsights.changes(i,emptyList(),now)
        assertTrue(changes.any {it.startsWith("1 activité") && it.contains("climb")})
        assertTrue(changes.any {it.startsWith("1 objectif")})
        assertTrue(changes.last().contains("ne prouve pas"))
        val edited=Entry("edit",old.id,"activity",old.at,now-1000,"UTC",Codec.json.encodeToString(old),"old-entry",false)
        assertTrue(CoachInsights.changes(i,emptyList(),now,listOf(edited)).any {it.startsWith("1 activité(s) déjà connue(s)")})
        assertTrue(CoachInsights.changes(i.copy(activities=listOf(next)),emptyList(),now).any {it.contains("plus présente(s)")})
        assertTrue(CoachInsights.changes(i.copy(decisions=emptyList()),emptyList(),now).single().contains("Aucune séance commencée"))
    }
    @Test fun MultisportNeedsUseRecordedContributionsAndPausedGoalsDoNotTakePriority() {
        val i=input().copy(activities=listOf(Activity("climb","climb",now-1000,"UTC",duration=3600,rpe=6.0,sources=emptyList())),goals=listOf(goal("grip").copy(quality="grip",metric="general_grip",status=GoalStatus.PAUSED)))
        val trajectory=Coach.build(pack,i,emptyList(),now)
        val need=CoachInsights.needs(pack,i,trajectory,now).first {it.quality.id=="grip"}
        assertTrue(need.state.coverage>0);assertTrue(need.goalNames.isEmpty())
        assertEquals(trajectory.qualities.getValue("grip"),need.state)
        assertTrue(QualityReview.build(pack,i,"grip",now).events.any {it.activity.id=="climb"})
    }
    @Test fun RecoveryUsesOnlyRelevantPastActivitiesAndNeverCreatesDebt() {
        val g=goal("run").copy(quality="run",metric="run_5k_seconds",unit="s",target=1200.0)
        fun run(id:String,at:Long)=Activity(id,"run",at,"UTC",duration=1200,distanceM=3000.0,sources=emptyList())
        val empty=CoachRecovery.review(pack,input(),g,now)
        assertEquals("Référence à construire",empty.stage);assertNull(empty.volumePercent);assertTrue(empty.blocksHardWork)
        val review=CoachRecovery.review(pack,input().copy(activities=listOf(run("old",now-10*day),run("future",now+day),Activity("bike","bike",now-1000,"UTC",duration=1000,sources=emptyList()))),g,now)
        assertEquals(10,review.gapDays);assertEquals(70,review.volumePercent);assertEquals("Reprise prudente",review.stage)
        assertFalse(review.explanation.contains("rattraper",true))
    }
    @Test fun ExerciseAndQualityRecoveryKeepTheirEvidenceSeparate() {
        val pull=goal("pull").copy(quality="pull",metric="exercise_pullup_reps",exerciseTarget=ExerciseGoalSpec("pullup",GoalMeasure.REPS),lowerIsBetter=false)
        val grip=goal("grip").copy(quality="grip",metric="general_grip",target=null,lowerIsBetter=null)
        val row=SetResult("set","step","pullup",Block.MAIN,1,now-20*day,Load(LoadKind.BODYWEIGHT),reps=5,rir=3,techniqueOk=true)
        val strength=Activity("strength","strength",now-20*day,"UTC",sources=emptyList(),sets=listOf(row))
        val climb=Activity("climb","climb",now-3*day,"UTC",duration=3600,sources=emptyList())
        val i=input().copy(activities=listOf(strength,climb))
        assertEquals(20,CoachRecovery.review(pack,i,pull,now).gapDays)
        assertEquals(3,CoachRecovery.review(pack,i,grip,now).gapDays)
    }
    @Test fun AnatomicalLoadUsesCompletedPastSetsAndKeepsSideUncertaintyVisible() {
        val exercise=pack.exercises.first {it.zones.isNotEmpty()}
        val rows=(1..8).map {n->SetResult("s$n","step",exercise.id,Block.MAIN,n,now-1000,Load(LoadKind.BODYWEIGHT),reps=10,rpe=9.0,techniqueOk=true,perSide=exercise.unilateral)}
        val activity=Activity("done","strength",now-1000,"UTC",sources=emptyList(),sets=rows,planned=mapOf(exercise.id to 4))
        val future=activity.copy(id="future",at=now+day,sets=rows.map {it.copy(id="f-${it.id}",at=now+day)})
        val pain=Pain("p",exercise.zones.first(),"gauche",3,now-1000,"effort",setOf("zone"))
        val review=AnatomicalLoad.review(pack,input().copy(activities=listOf(activity,future),pain=listOf(pain)),now)
        assertTrue(review.zones.any {it.zone in exercise.zones && it.score>=1.0 && it.evidence==listOf("done")})
        assertTrue(review.asymmetryNotices.single().contains("Gauche"))
        assertTrue(review.limitations.any {it.contains("aucune différence",true)})
    }
    @Test fun CoverageRejectsMissingBlocksPaceAndStrengthEffortTargets() {
        val g=goal("run").copy(quality="run",metric="run_5k_seconds")
        val incomplete=Plan("bad","Course incomplète","run",listOf(Step("s","run",Block.MAIN,1,seconds=600,rest=0,instruction="courir",purpose="test")))
        val issues=CoachCoverage.issues(incomplete)
        assertTrue(issues.any {it.contains("allure",true)})
        assertTrue(issues.count {it.startsWith("Bloc") }>=4)
        val row=CoachCoverage.review(pack,listOf(g),listOf(incomplete)).single()
        assertEquals("Prescription incomplète écartée",row.status);assertEquals(0,row.completePlans)
        val none=CoachCoverage.review(pack,listOf(g),emptyList()).single()
        assertEquals("Non couvert maintenant",none.status)
    }
    @Test fun ReturnLadderNeedsThreeActualExposuresBeforeNormalWork() {
        val g=goal("run").copy(quality="run",metric="run_5k_seconds")
        fun run(id:String,daysAgo:Int)=Activity(id,"run",now-daysAgo*day,"UTC",duration=1200,sources=emptyList())
        val first=CoachRecovery.review(pack,input().copy(activities=listOf(run("base",20),run("return-1",2))),g,now)
        assertEquals(1,first.confirmedExposures);assertEquals(80,first.volumePercent);assertTrue(first.blocksHardWork)
        val second=CoachRecovery.review(pack,input().copy(activities=listOf(run("base",20),run("return-1",3),run("return-2",2))),g,now)
        assertEquals(2,second.confirmedExposures);assertEquals(90,second.volumePercent);assertTrue(second.blocksHardWork)
        val third=CoachRecovery.review(pack,input().copy(activities=listOf(run("base",20),run("return-1",4),run("return-2",3),run("return-3",2))),g,now)
        assertEquals(100,third.volumePercent);assertFalse(third.blocksHardWork)
    }
}
