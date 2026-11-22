package com.programmesport.adaptive

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class ProgramGoalNavigationTest {
    private val parent = GoalProgram("p", "Parent exact", defaultPriority = 1.0, created = 10, modified = 20)
    private val child = Goal("g", "Objectif source", null, "weight", 75.0, "kg", 1.0, null,
        GoalStatus.ACTIVE, 10, 20, baseline = 80.0, baselineAt = 11, lowerIsBetter = true, programId = parent.id)
    private fun opened(navigation: ProgramGoalNavigation): ProgramGoalNavigation.Source {
        assertTrue(navigation.open(parent, child, ProgramGoalNavigation.Destination.ROADMAP))
        return requireNotNull(navigation.source)
    }
    @Test fun identicalNamesNeverRetargetAParentOrGoalAndDetachStopsTheOldRoadmap() {
        val nav = ProgramGoalNavigation(parent.id)
        val source = opened(nav)
        val other = parent.copy(id = "other")
        assertNull(nav.roadmapGoal(source, listOf(other), listOf(child)))
        assertNull(nav.roadmapGoal(source, listOf(parent, other), listOf(child.copy(programId = other.id))))
        assertNull(nav.roadmapGoal(source, listOf(parent), listOf(child.copy(id = "other-goal"))))
        assertSame(source, nav.source)
        assertEquals(parent.id, nav.programId)
        assertTrue(nav.notice(source, listOf(parent), listOf(child.copy(programId = null)))!!.contains("plus rattaché"))
    }
    @Test fun renamedParentAndUpdatedSourceRemainExplicitWithoutMutatingTheOpeningFacts() {
        val nav = ProgramGoalNavigation(parent.id)
        val source = opened(nav)
        val renamed = parent.copy(title = "Parent renommé")
        val fresh = child.copy(baseline = 79.0)
        assertTrue(nav.notice(source, listOf(renamed), listOf(fresh))!!.contains("Parent renommé"))
        assertEquals(fresh, nav.roadmapGoal(source, listOf(renamed), listOf(fresh)))
        assertEquals(parent, source.program)
        assertEquals(child, source.goal)
        assertFalse(nav.open(renamed, fresh, ProgramGoalNavigation.Destination.EDIT))
    }
    @Test fun oldCloseCannotDismissTheNextEditorOrCloseAnOngoingSubmission() {
        val nav = ProgramGoalNavigation(parent.id)
        val first = opened(nav)
        nav.close(first)
        assertTrue(nav.open(parent, child, ProgramGoalNavigation.Destination.EDIT))
        val second = requireNotNull(nav.source)
        nav.close(first)
        assertSame(second, nav.source)
        second.pending = true
        nav.close(second)
        assertSame(second, nav.source)
        second.pending = false
        nav.close(second)
        assertNull(nav.source)
    }
    @Test fun missingParentAndGoalCannotBeReplacedByASameNamedObject() {
        val nav = ProgramGoalNavigation(parent.id)
        val source = opened(nav)
        assertNotNull(nav.notice(source, emptyList(), listOf(child)))
        assertNotNull(nav.notice(source, listOf(parent), emptyList()))
        assertFalse(ProgramGoalNavigation("other").open(parent, child, ProgramGoalNavigation.Destination.EDIT))
        assertFalse(ProgramGoalNavigation(parent.id).open(parent, child.copy(programId = null), ProgramGoalNavigation.Destination.EDIT))
    }
    @Test fun keepingOneSourceConflictDoesNotAskAgainOnRotationButNeverAuthorizesAWrite() {
        val holder = GoalEditorContinuity(child, parent)
        val updated = parent.copy(title = "Parent renommé")
        holder.observe(child, updated)
        assertTrue(holder.conflict)
        holder.keepDraft(child, updated)
        holder.observe(child, updated) // Same retained holder after Activity recreation.
        assertFalse(holder.conflict)
        assertFalse(holder.matches(child, updated))
        holder.observe(child, updated.copy(description = "Autre modification"))
        assertTrue(holder.conflict)
        assertEquals(child, holder.source)
        assertEquals(parent, holder.parent)
    }
    @Test fun acknowledgedDetachKeepsRawSourcesUntilExplicitReloadAndStillGuardsAnAbsentParent() {
        val holder = GoalEditorContinuity(child, parent)
        val detached = child.copy(programId = null)
        holder.observe(detached, null)
        holder.keepDraft(detached, null)
        holder.observe(detached, null)
        assertFalse(holder.conflict)
        assertFalse(holder.matches(detached, null))
        holder.reload(detached, null)
        assertTrue(holder.matches(detached, null))
        holder.observe(child, parent)
        assertTrue(holder.conflict)
        val missingParent = GoalEditorContinuity(child, null)
        assertTrue(missingParent.matches(child, null))
        assertFalse(missingParent.matches(child, parent))
    }
}
