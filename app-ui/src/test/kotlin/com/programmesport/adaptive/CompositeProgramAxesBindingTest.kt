package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.programme.ProgramSheet
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

internal object CompositeAxesFixture {
    val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    val pack = ContentPack.load()
    const val phrase = "Perdre du poids de 84 kg à 78 kg puis 72 kg ; améliorer mon cardio ; faire 25 tractions (actuellement 5) ; faire 140 kg au développé couché (actuellement 60 kg, pointe à 80 kg) ; améliorer mon grip ; passer de 5:55/km à 5:10/km puis 5:05/km. Échéance au 30/03/2027."
    val goal = Goal("ambition-12345678-1234-1234-1234-123456789abc", phrase, null, "free", null, "", 0.5, null,
        GoalStatus.ACTIVE, 10, 20, programId = "parent", inheritProgramDeadline = true, inheritProgramPriority = true)
    val parent = GoalProgram("parent", "Une ambition, plusieurs axes", defaultPriority = 1.5,
        defaultDeadline = Instant.parse("2030-07-14T13:14:15.123Z").toEpochMilli(), created = 10, modified = 20,
        goalOrder = listOf(goal.id))
    fun state(goal: Goal = this.goal, parent: GoalProgram = this.parent, observations: List<Observation> = emptyList()): Snapshot = Snapshot(
        listOf(Entry("goal-head", goal.id, "goal", 20, 20, "UTC", Codec.json.encodeToString(goal)),
            Entry("parent-head", parent.id, "goal_program", 20, 20, "UTC", Codec.json.encodeToString(parent))) +
            observations.map { Entry("event-${it.id}", it.id, "observation", it.at, it.at, it.zone, Codec.json.encodeToString(it)) }, true)
    fun read(state: Snapshot = state(), at: Long = now) = CompositeProgramAxesBinding.read(state.goals.single(),
        state.goalPrograms, state, pack, at, ZoneOffset.UTC)
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class CompositeProgramAxesBindingTest {
    @Test fun allSixAxesRemainOneCanonicalGoalWithTheirOwnTargetsAndUnknownMeasurements() {
        val state = CompositeAxesFixture.state()
        val before = state.entries
        val reading = CompositeAxesFixture.read(state)
        assertEquals(6, reading.axes.size)
        assertEquals(ProgramSheet.Kind.entries.filter { it in setOf(ProgramSheet.Kind.BODY_WEIGHT, ProgramSheet.Kind.CARDIO,
            ProgramSheet.Kind.REPS, ProgramSheet.Kind.LIFT, ProgramSheet.Kind.GRIP, ProgramSheet.Kind.PACE) }.toSet(), reading.axes.map { it.goal.kind }.toSet())
        val weight = reading.axes.single { it.goal.kind == ProgramSheet.Kind.BODY_WEIGHT }
        assertEquals(84.0, weight.goal.start!!, 0.0)
        assertEquals(listOf(78.0, 72.0), weight.goal.targets)
        assertTrue(weight.declaredFr.contains("84 kg"))
        assertEquals("Mesure : aucun repère disponible pour cet axe", weight.measuredFr)
        val pull = reading.axes.single { it.goal.kind == ProgramSheet.Kind.REPS }
        assertEquals(5.0, pull.goal.start!!, 0.0)
        assertEquals(listOf(25.0), pull.goal.targets)
        assertNull(pull.point)
        val lift = reading.axes.single { it.goal.kind == ProgramSheet.Kind.LIFT }
        assertTrue(lift.declaredFr.contains("Pointe déclarée : 80 kg"))
        assertEquals(listOf(140.0), lift.goal.targets)
        val pace = reading.axes.single { it.goal.kind == ProgramSheet.Kind.PACE }
        assertEquals(355.0, pace.goal.start!!, 0.0)
        assertEquals(listOf(310.0, 305.0), pace.goal.targets)
        assertTrue(reading.axes.all { it.point == null })
        assertEquals(before, state.entries)
        assertEquals(listOf(CompositeAxesFixture.goal), state.goals)
        assertEquals(listOf(CompositeAxesFixture.parent), state.goalPrograms)
    }
    @Test fun declaredStartTargetAndLastMeasuredWeightNeverBecomeTheSameFactOrBestHistoricalMinimum() {
        val now = CompositeAxesFixture.now
        fun observation(id: String, value: Double, at: Long) = Observation(id, "weight", value, "kg", at,
            "Pacific/Auckland", Source(Origin.MANUAL, "Saisie volontaire", at = at))
        val state = CompositeAxesFixture.state(observations = listOf(observation("older", 82.0, now - 2000),
            observation("newer", 86.0, now - 1000), observation("future", 70.0, now + 1000)))
        val reading = CompositeAxesFixture.read(state)
        val weight = reading.axes.single { it.goal.kind == ProgramSheet.Kind.BODY_WEIGHT }
        assertTrue(weight.declaredFr.contains("84 kg"))
        assertTrue(weight.targetFr.contains("78 kg puis 72 kg"))
        assertEquals("newer", weight.point!!.sourceId)
        assertEquals(86.0, weight.point.value, 0.0)
        assertTrue(weight.measuredFr.contains("86 kg"))
        assertTrue(weight.measuredFr.contains("Pacific/Auckland"))
        assertFalse(weight.measuredFr.contains("70 kg"))
        assertTrue(reading.axes.filter { it.goal.kind != ProgramSheet.Kind.BODY_WEIGHT }.all { it.point == null })
    }
    @Test fun inheritedCanonicalCalendarNeverResurrectsTheHistoricalDateInThePhrase() {
        val reading = CompositeAxesFixture.read()
        assertEquals(2030, reading.context.sheet.deadline!!.year)
        assertNull(reading.context.sourceGoal.deadline)
        assertEquals(1.5, reading.context.resolved.priority, 0.0)
        val noDate = CompositeAxesFixture.parent.copy(defaultDeadline = null)
        val cleared = CompositeAxesFixture.read(CompositeAxesFixture.state(parent = noDate))
        assertNull(cleared.context.sheet.deadline)
        assertEquals(6, cleared.axes.size)
        assertEquals(CompositeAxesFixture.phrase, cleared.context.sourceGoal.name)
        assertTrue(cleared.context.citedDates.any { it.year == 2027 })
    }
    @Test fun aDraftParentChangesOnlyDisplayedMetadataWithoutConvertingDeclaredLevelsToMeasurements() {
        val state = CompositeAxesFixture.state()
        val draftParent = CompositeAxesFixture.parent.copy(id = "draft-parent", title = "Brouillon", defaultPriority = 1.0)
        val draftGoal = CompositeAxesFixture.goal.copy(programId = draftParent.id)
        val reading = CompositeProgramAxesBinding.read(draftGoal, listOf(draftParent), state,
            CompositeAxesFixture.pack, CompositeAxesFixture.now, ZoneOffset.UTC)
        assertEquals(draftParent, reading.context.program)
        assertEquals(1.0, reading.context.resolved.priority, 0.0)
        assertEquals(6, reading.axes.size)
        assertTrue(reading.axes.all { it.point == null })
        assertEquals(listOf(CompositeAxesFixture.goal), state.goals)
        assertEquals(listOf(CompositeAxesFixture.parent), state.goalPrograms)
    }
    @Test fun anAbsentInheritedParentCannotResurrectAnOldOwnDeadlineOrPretendToBeAnIndependentProgramme() {
        val old = CompositeAxesFixture.goal.copy(deadline = Instant.parse("2031-01-01T00:00:00Z").toEpochMilli())
        val state = CompositeAxesFixture.state(old)
        assertThrows(IllegalArgumentException::class.java) {
            CompositeProgramAxesBinding.read(old, emptyList(), state, CompositeAxesFixture.pack,
                CompositeAxesFixture.now, ZoneOffset.UTC)
        }
        assertEquals(old, state.goals.single())
        assertTrue(old.inheritProgramDeadline)
        assertEquals("parent", old.programId)
    }

}
