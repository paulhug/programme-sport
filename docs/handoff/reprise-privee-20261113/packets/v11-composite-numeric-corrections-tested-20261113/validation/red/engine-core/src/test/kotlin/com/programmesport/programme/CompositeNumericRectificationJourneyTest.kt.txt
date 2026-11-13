package com.programmesport.programme

import com.programmesport.*
import com.programmesport.chemin.*
import com.programmesport.chemin.c6.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class CompositeNumericRectificationJourneyTest {
    private val pack=ContentPack.load()
    private val zone=ZoneId.of("Europe/Paris")
    private val now=Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val day=86_400_000L
    private val phrase="Programme de musculation : développé couché pas 160 kg mais 140 kg (actuellement 60 kg) ; " +
        "25 tractions (actuellement 5, non plutôt 8) ; 100 pompes en 5 min, non plutôt 3 min ; améliorer mon grip ; perdre du gras ; améliorer mon cardio"
    private val goal:Goal by lazy {
        val at=now-day
        val configuration=AmbitionProtocols.configure(phrase,pack,emptyList())
        val draft=Goal("ambition-123e4567-e89b-12d3-a456-426614174020",phrase,null,"free",null,"",1.0,null,
            GoalStatus.ACTIVE,at,at,ambitionConfiguration=configuration)
        fun entry(kind:String,id:String,payload:String)=Entry("adoption-$kind-$id",id,kind,at,at,zone.id,payload)
        val heads=listOf(entry("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId=zone.id,
            coachMaxMinutes=180,weeklyMinutes=(1..7).associateWith{180},windows=listOf("00:00","23:59")))))+
            pack.equipment.map{entry("equipment",it.id,Codec.json.encodeToString(it.copy(confirmed=true)))}
        val facts=AmbitionAdoption.facts(pack,heads,at)
        val initial=com.programmesport.chemin.c4.CheminProjector.project(
            com.programmesport.chemin.AmbitionUnderstanding.understand(phrase),facts,AmbitionProtocols.selections(draft,facts))
        val decision=HeldPathDecision("equipment-adoption","equipment-proposal",
            PathDecision.ADOPT,at,"equipment-facts",AmbitionProtocols.packFingerprint(pack),"Programme relu explicitement.")
        val held=com.programmesport.chemin.c6.HeldPathCodec.capture(initial,facts.journal,pack,at,decision)
        AmbitionAdoption.goal(initial,0,at).copy(deadline=now+60*day,ambitionConfiguration=configuration,heldPath=held)
    }
    private fun sheet(text:String=phrase)=ProgramSheet.parse(text,LocalDate.of(2026,11,13),pack.exercises)
    private fun assertSix(s:ProgramSheet.Sheet) {
        assertEquals(6,s.goals.size)
        val lift=s.goals.single{it.exercise=="bench"};assertEquals(listOf(140.0),lift.targets);assertEquals(60.0,lift.start!!,0.0)
        val pull=s.goals.single{it.exercise=="pullup"};assertEquals(listOf(25.0),pull.targets);assertEquals(8.0,pull.start!!,0.0)
        val push=s.goals.single{it.exercise=="pushup"};assertEquals(listOf(100.0),push.targets);assertEquals(180,push.windowSeconds)
        assertNull(pull.windowSeconds)
    }
    @Test fun explicitlyRejectedLoadDoesNotBecomeTheCompositeTarget() {assertSix(sheet())}

    @Test fun localRectificationsKeepCurrentAndFutureValuesInTheirOwnRoles() {
        val a=sheet("Développé couché 140 kg (actuellement 80 kg, non plutôt 60 kg)").goals.single()
        assertEquals(60.0,a.start!!,0.0);assertEquals(listOf(140.0),a.targets)
        val b=sheet("Tractions : actuellement 5, non plutôt 8, objectif 25").goals
        assertEquals(8.0,b.first().start!!,0.0)
        val c=sheet("25 tractions (actuellement pas 10 mais 6)").goals.single()
        assertEquals(6.0,c.start!!,0.0);assertEquals(listOf(25.0),c.targets)
    }

    @Test fun correctedWindowsDoNotReuseTheRejectedDurationOrBorrowAnotherAxis() {
        val s=sheet("100 pompes en 5 min, non plutôt 180 s ; 25 tractions en 20 s")
        assertEquals(180,s.goals.single{it.exercise=="pushup"}.windowSeconds)
        assertEquals(20,s.goals.single{it.exercise=="pullup"}.windowSeconds)
        val negative=sheet("pas 20 pompes en 5 min mais 100 pompes en 3 min")
        assertEquals(listOf(100.0),negative.goals.single().targets);assertEquals(180,negative.goals.single().windowSeconds)
    }

    @Test fun understandingUsesAssertedQuantitiesAndQuotesTheActualNewTokens() {
        val reading=AmbitionUnderstanding.understand(phrase)
        assertTrue(reading.qualification.proceeds)
        assertTrue(reading.magnitudes.none{it.kind==Magnitude.Kind.LOAD && it.value=="160"})
        assertTrue(reading.magnitudes.none{it.kind==Magnitude.Kind.DURATION && it.value=="5"})
        assertTrue(reading.magnitudes.any{it.kind==Magnitude.Kind.DURATION && it.value=="3" && it.raw=="3 min"})
        assertNull(reading.target) // A six-axis composition has no invented single global target.
        assertTrue(reading.magnitudes.any{it.kind==Magnitude.Kind.LOAD && it.value=="140"})
        val correction="Développé couché 140 kg, pardon 160 kg (actuellement 60 kg)"
        val understood=AmbitionUnderstanding.understand(correction)
        assertEquals("160",understood.target!!.value);assertEquals("160 kg",understood.target!!.raw)
        assertTrue(understood.magnitudes.none{it.kind==Magnitude.Kind.LOAD && it.value=="140"})
        assertEquals(correction,understood.phrase)
    }

    @Test fun canonicalAdoptionKeepsTheRawCitationAndHeldSixWithoutInventingMeasuredLevels() {
        fun entry(kind:String,id:String,payload:String)=Entry("$kind-$id",id,kind,now,now,zone.id,payload)
        val rawGoal=goal.copy(deadline=null)
        val heads=listOf(entry("goal",rawGoal.id,Codec.json.encodeToString(rawGoal)))
        val facts=AmbitionAdoption.facts(pack,heads,now);val reading=CanonicalProgramContext.read(rawGoal.id,facts,zone)
        assertSix(reading.view.sheet);assertNull(reading.view.sheet.deadline)
        assertEquals(phrase,reading.view.sourceGoal.name);assertEquals(rawGoal,reading.view.sourceGoal)
        assertEquals(rawGoal.heldPath,reading.view.sourceGoal.heldPath)
        val held=HeldPathCodec.readProject(requireNotNull(rawGoal.heldPath))
        assertEquals(phrase,held.ambitions.single().phrase)
        val refs=ProgramReferences.read(reading.view.sheet,facts.journal.input,emptyList(),now)
        assertTrue(refs.all{it.measured==null && it.measuredAt==null})
        assertEquals(60.0,refs.single{it.goal.exercise=="bench"}.declared!!,0.0)
        assertEquals(8.0,refs.single{it.goal.exercise=="pullup"}.declared!!,0.0)
    }

    @Test fun retractionProofKeepsOriginalOffsetsAndDoesNotCrossAxesOrEraseSafetyWords() {
        val text="25 tractions (actuellement 5, non plutôt 8) ; développé couché pas 160 kg mais 140 kg"
        val r=ExplicitNumericCorrections.read(text)
        val five=text.indexOf("5, non")
        assertTrue(r.rejects(five..five));assertTrue(r.rejects(text.indexOf("160") until text.indexOf("160")+3))
        assertFalse(r.rejects(text.indexOf("25") until text.indexOf("25")+2))
        assertFalse(r.rejects(text.lastIndexOf("140") until text.lastIndexOf("140")+3))
        assertTrue(r.effectiveText.contains("actuellement 8"))
        val bound="pas plus de 140 kg"
        assertEquals(bound,ExplicitNumericCorrections.read(bound).effectiveText)
        val incompatible="25 tractions et 5 kg, non plutôt 3 min"
        assertEquals(incompatible,ExplicitNumericCorrections.read(incompatible).effectiveText)
        val dangerous=phrase+" ; douleur thoracique et malaise pendant l'effort"
        assertEquals(AmbitionGuard.qualify(dangerous),AmbitionUnderstanding.understand(dangerous).qualification)
    }
    @Test fun anUnrecognizedFollowingUnitNeverInheritsThePreviousAxisDimension() {
        for(text in listOf("Courir 100 km, plutôt 3 fois par semaine", "Planche : départ 100 minutes, plutôt 3 fois par semaine", "Planche : départ 100 min, plutôt 3 reps", "bench 100 kg, plutôt 3 reps")) {
            val r=ExplicitNumericCorrections.read(text)
            assertEquals(text,r.effectiveText);assertTrue(r.rejectedRanges.isEmpty())
        }
        assertTrue(ExplicitNumericCorrections.read("Planche : départ 5 minutes, non plutôt 3 minutes").effectiveText.contains("3 minutes"))
    }

}
