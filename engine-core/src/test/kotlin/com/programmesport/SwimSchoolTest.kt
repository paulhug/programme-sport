package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class SwimSchoolTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val input = Input(emptyList(), emptyList(), emptyList(), pack.equipment.map { it.copy(confirmed = true) },
        Settings(), emptyList(), false, false, emptyList())
    private fun model(length: Double = 25.0, focus: String = "BREATHING"): WorkoutTemplate {
        val part = WorkoutGuidedPart("pool", WorkoutGuidedSport.SWIM, 30, swimFocus = focus, poolLengthM = length)
        return WorkoutTemplate("school", "École personnelle", steps = listOf(WorkoutStudio.anchor(part)), guided = listOf(part))
    }
    @Test fun technicalSchoolUsesTheCanonicalSessionAndNeedsFreshPoolAndAutonomyConfirmations() {
        val model = model()
        assertTrue(runCatching { WorkoutStudio.prepare(model, pack, input, now) }.isFailure)
        assertTrue(runCatching { WorkoutStudio.prepare(model, pack, input, now, confirmation = WorkoutStudio.Confirmation(supervisedPool = true)) }.isFailure)
        val consent = WorkoutStudio.Confirmation(supervisedPool = true, autonomousSwimmer = true)
        val plan = WorkoutStudio.prepare(model, pack, input, now, confirmation = consent)
        val main = plan.steps.filter { it.exercise == "swim_freestyle" }
        assertEquals(3, main.size)
        assertEquals(listOf(60,60,0), main.map { it.rest })
        assertTrue(main.all { it.seconds!! <= 60 && it.distanceM == null && it.instruction.contains("25 m") })
        assertEquals(0, SwimSchool.progress(emptyList()).sessions)
        val activity = Activity("a", "swim", now, "UTC", targets = plan.steps, sources = emptyList(),
            sets = main.mapIndexed { n,s -> SetResult("r$n",s.id,s.exercise,s.block,1,now,Load(LoadKind.BODYWEIGHT),
                seconds=45,techniqueOk=true) })
        assertEquals(SwimSchool.Progress(1,1,"BREATHING"), SwimSchool.progress(listOf(activity)))
        assertEquals("BREATHING",SwimSchool.suggestedFocus(listOf(activity)))
        val three=(1..3).map { activity.copy(id="a$it",at=now+it) }
        assertEquals("ALIGNMENT",SwimSchool.suggestedFocus(three))
        assertEquals("BREATHING",SwimSchool.suggestedFocus(three.dropLast(1)))
        val partial = activity.copy(sets = activity.sets.dropLast(1))
        assertEquals(0, SwimSchool.progress(listOf(partial)).confirmed)
        assertEquals(1, SwimSchool.progress(listOf(partial)).sessions)
        assertEquals(3, MultisportJournal.realized(pack, activity).phases.size)
        assertTrue(runCatching { WorkoutStudio.prepare(model, pack, input.copy(equipment=emptyList()), now, confirmation=consent) }.isFailure)
    }
    @Test fun poolLengthAndFocusSurviveTemplatesWithoutPretendingToMeasureDistance() {
        for (length in listOf(20.0,25.0,33.33,50.0)) {
            val t=model(length,"COORDINATION")
            assertTrue(WorkoutStudio.valid(t))
            val plan=WorkoutStudio.prepare(t,pack,input,now,confirmation=WorkoutStudio.Confirmation(supervisedPool=true,autonomousSwimmer=true))
            assertTrue(plan.steps.filter { it.exercise=="swim_freestyle" }.all { it.distanceM==null })
        }
        assertFalse(WorkoutStudio.valid(model(Double.NaN)))
    }
}
