package com.programmesport.adaptive

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class GoalInheritedMetadataDraftTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val ownDate = Instant.parse("2028-02-01T11:22:33.456Z").toEpochMilli()
    private val inheritedDate = Instant.parse("2030-07-14T13:14:15.123Z").toEpochMilli()
    private val parent = GoalProgram("parent", "Programme", defaultPriority = 1.5, defaultDeadline = inheritedDate, created = 10, modified = 20)
    private val source = Goal("goal", "Objectif", null, "weight", 75.0, "kg", 0.5, ownDate, GoalStatus.ACTIVE, 10, 20,
        baseline = 80.0, baselineAt = 11, lowerIsBetter = true, programId = parent.id,
        inheritProgramPriority = true, inheritProgramDeadline = true)
    @Test fun anUntouchedEffectiveValueNeverReplacesTheRawExceptionOrItsFlags() {
        val draft = GoalInheritedMetadataDraft(source, parent, zone)
        assertEquals("1.5", draft.priority)
        assertEquals(GoalDates.display(inheritedDate, zone), draft.deadline)
        assertFalse(draft.changed)
        val edited = source.copy(name = "Nom corrigé", modified = 30)
        assertEquals(edited, draft.apply(edited.copy(priority = 1.5, deadline = inheritedDate, inheritProgramPriority = false, inheritProgramDeadline = false)))
    }
    @Test fun explicitlyChoosingTheSameEffectivePriorityCreatesOnlyAPriorityException() {
        val draft = GoalInheritedMetadataDraft(source, parent, zone)
        draft.choosePriority("1.5")
        val result = draft.apply(source.copy(modified = 30))
        assertEquals(source.copy(priority = 1.5, inheritProgramPriority = false, modified = 30), result)
        assertEquals(ownDate, result.deadline)
        assertTrue(result.inheritProgramDeadline)
    }
    @Test fun clearingAnInheritedDateDoesNotTouchPriorityReferencesOrOtherFields() {
        val draft = GoalInheritedMetadataDraft(source, parent, zone)
        draft.clearDeadline()
        val result = draft.apply(source.copy(modified = 30))
        assertEquals(source.copy(deadline = null, inheritProgramDeadline = false, modified = 30), result)
        assertTrue(result.inheritProgramPriority)
        assertEquals(source.baseline, result.baseline)
    }
    @Test fun rawNullAndInheritedNullStillNeedAnExplicitRemovalIntent() {
        val rawNull = source.copy(deadline = null)
        val inherited = GoalInheritedMetadataDraft(rawNull, parent, zone)
        assertEquals(rawNull, inherited.apply(rawNull))
        inherited.clearDeadline()
        assertEquals(rawNull.copy(inheritProgramDeadline = false), inherited.apply(rawNull))
        val absent = GoalInheritedMetadataDraft(source, parent.copy(defaultDeadline = null), zone)
        assertEquals("", absent.deadline)
        assertEquals(source, absent.apply(source)) // Old own date must NOT become effective again.
        absent.clearDeadline()
        assertEquals(source.copy(deadline = null, inheritProgramDeadline = false), absent.apply(source))
    }
    @Test fun usingTheInheritedDateAsAnOwnChoicePreservesItsExactInstantAndKeepRestoresSourceIntent() {
        val draft = GoalInheritedMetadataDraft(source, parent, zone)
        draft.ownDeadline()
        assertEquals(source.copy(deadline = inheritedDate, inheritProgramDeadline = false), draft.apply(source))
        draft.choosePriority("1.0")
        draft.keepPriority(); draft.keepDeadline()
        assertFalse(draft.changed)
        assertEquals(source, draft.apply(source))
    }
    @Test fun legacyTwoIsNeverNormalisedUnlessAnExplicitCurrentChoiceIsMade() {
        val legacy = source.copy(priority = 2.0, inheritProgramPriority = false)
        val draft = GoalInheritedMetadataDraft(legacy, parent, zone)
        assertEquals("2.0", draft.priority)
        assertEquals(legacy, draft.apply(legacy))
        draft.choosePriority("2.0")
        assertThrows(IllegalArgumentException::class.java) { draft.apply(legacy) }
        draft.choosePriority("1.5")
        assertEquals(legacy.copy(priority = 1.5), draft.apply(legacy))
    }
}
