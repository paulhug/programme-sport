package com.programmesport

import java.time.*
import org.junit.Assert.*
import org.junit.Test

class AssistantProgramChangesTest {
    private val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val zone = ZoneId.of("Europe/Paris")
    private val parent = GoalProgram("parent", "Cap sportif", description = "Performances déclarées", defaultPriority = 1.0,
        defaultDeadline = now + 90 * 86400000L, created = now - 1000, modified = now - 1000, goalOrder = listOf("active", "paused", "complete"))
    private fun child(id: String, status: GoalStatus) = Goal(id, "Repère $id", "aerobic", "exercise_run_distance", 10000.0, "m",
        1.0, now + 86400000L, status, now, now, programId = parent.id, inheritProgramDeadline = true, inheritProgramPriority = true)
    private val children = listOf(child("active", GoalStatus.ACTIVE), child("paused", GoalStatus.PAUSED), child("complete", GoalStatus.COMPLETE))
    private fun review(after: GoalProgram, expected: GoalProgram = parent, goals: List<Goal> = children, health: Boolean = false) =
        AssistantProgramChanges.review(expected, after, goals, health, now, zone)
    private fun refused(after: GoalProgram, expected: GoalProgram = parent) { assertTrue(runCatching { review(after, expected) }.isFailure) }
    @Test fun pauseAndResumeOnlyChangeParentAndPreserveChildOwnStatuses() {
        val paused = review(parent.copy(status = GoalProgramStatus.PAUSED))
        assertEquals("pause_program", paused.capability); assertEquals(setOf(AssistantProgramChanges.Field.STATUS), paused.fields)
        assertSame(parent, paused.expected); assertEquals(parent.copy(status = GoalProgramStatus.PAUSED), paused.after)
        assertTrue(paused.factsFr.any { it.contains("actif → en pause") })
        assertFalse(paused.factsFr.any { it.contains("ACTIVE") || it.contains("PAUSED") })
        val resumed = review(parent, paused.after)
        assertEquals("resume_program", resumed.capability)
        assertTrue(resumed.factsFr.any { it.contains("aucun objectif terminé ou en pause n’est réactivé") })
        assertEquals(listOf(GoalStatus.ACTIVE, GoalStatus.PAUSED, GoalStatus.COMPLETE), children.map { it.status })
    }
    @Test fun legacyPriorityTwoCanBePausedWithoutNormalizationAndExplicitlyRepairedToOnePointFive() {
        val legacy = parent.copy(defaultPriority = 2.0)
        assertFalse(GoalPrograms.valid(legacy))
        val pause = review(legacy.copy(status = GoalProgramStatus.PAUSED), legacy)
        assertEquals(2.0, pause.after.defaultPriority!!, 0.0)
        assertEquals(legacy.copy(status = GoalProgramStatus.PAUSED), pause.after)
        val repaired = review(legacy.copy(defaultPriority = 1.5), legacy)
        assertEquals(setOf(AssistantProgramChanges.Field.PRIORITY), repaired.fields)
        assertEquals(1.5, repaired.after.defaultPriority!!, 0.0); assertEquals(legacy, repaired.expected)
    }
    @Test fun removingParentDeadlineDoesNotReviveOldChildDatesOrChangeOwnDeadlines() {
        val own = child("own", GoalStatus.ACTIVE).copy(inheritProgramDeadline = false)
        val changed = review(parent.copy(defaultDeadline = null), goals = children + own)
        assertEquals("edit_program_metadata", changed.capability)
        children.forEach { assertNull(GoalPrograms.resolve(changed.after, it).deadline) }
        assertEquals(own.deadline, GoalPrograms.resolve(changed.after, own).deadline)
        assertTrue(changed.factsFr.any { it.contains("aucune ancienne date") })
        assertFalse(changed.factsFr.any { it.contains("Échéance héritée de Repère own") })
    }
    @Test fun namesDescriptionAndPriorityRemainExactSingleFieldChanges() {
        val renamed = review(parent.copy(title = "Mon cap — printemps"))
        assertEquals("Mon cap — printemps", renamed.after.title); assertEquals(parent.description, renamed.after.description)
        val description = "Un texte exact ; puis des mots, pas des actions."
        assertEquals(description, review(parent.copy(description = description)).after.description)
        assertNull(review(parent.copy(defaultPriority = null)).after.defaultPriority)
    }
    @Test fun identityOrderSourceDatesAndMultiFieldEditsAreRefused() {
        refused(parent.copy(id = "other")); refused(parent.copy(created = now)); refused(parent.copy(modified = now))
        refused(parent.copy(goalOrder = parent.goalOrder.reversed()))
        refused(parent.copy(title = "Autre", defaultPriority = 1.2)); refused(parent.copy(title = "Autre", status = GoalProgramStatus.PAUSED)); refused(parent)
    }
    @Test fun existingWriterBoundsAndExplicitPastDateArePreservedWithoutClamping() {
        refused(parent.copy(title = " ")); refused(parent.copy(title = "x".repeat(121))); refused(parent.copy(description = "x".repeat(2001)))
        listOf(0.49, 1.51, Double.NaN, Double.POSITIVE_INFINITY).forEach { refused(parent.copy(defaultPriority = it)) }
        val past = review(parent.copy(defaultDeadline = now - 86400000L))
        assertEquals(now - 86400000L, past.after.defaultDeadline)
        assertTrue(past.factsFr.any { it.contains("aucune réussite ni réalisation") })
        refused(parent.copy(defaultDeadline = Long.MAX_VALUE))
        assertEquals(1.5, review(parent.copy(defaultPriority = 1.5)).after.defaultPriority!!, 0.0)
        assertEquals(0.5, review(parent.copy(defaultPriority = 0.5)).after.defaultPriority!!, 0.0)
    }
    @Test fun archiveAndCompleteStayInTheManualLifecycleAndCannotBeImplicitlyResumed() {
        refused(parent.copy(status = GoalProgramStatus.ARCHIVED)); refused(parent.copy(status = GoalProgramStatus.COMPLETE))
        refused(parent, parent.copy(status = GoalProgramStatus.ARCHIVED)); refused(parent, parent.copy(status = GoalProgramStatus.COMPLETE))
    }
    @Test fun privateParentOrChildIsDeniedWithoutConsentWithoutLeakingMetadataInTheRefusal() {
        val secret = parent.copy(title = "PARENT-SECRET", description = "Perdre du gras ; atteindre 70 kg")
        val denied = runCatching { review(secret.copy(status = GoalProgramStatus.PAUSED), secret) }.exceptionOrNull()!!
        val message = requireNotNull(denied.message)
        assertTrue(message.contains(AssistantModelPrivacy.BODY_GOAL_MARKER)); assertFalse(message.contains("PARENT-SECRET")); assertFalse(message.contains("70"))
        val body = children.first().copy(metric = "weight", target = 73.0, unit = "kg", exerciseTarget = null)
        assertTrue(runCatching { review(parent.copy(status = GoalProgramStatus.PAUSED), goals = listOf(body)) }.isFailure)
        assertTrue(review(secret.copy(status = GoalProgramStatus.PAUSED), secret, health = true).factsFr.first().startsWith(AssistantModelPrivacy.BODY_GOAL_MARKER))
    }
    @Test fun privateMetadataCannotBeIntroducedThroughAnOtherwisePublicRename() {
        val privateAfter = parent.copy(description = "Perdre du gras pour atteindre 70 kg")
        refused(privateAfter)
        val allowed = review(privateAfter, health = true)
        assertTrue(allowed.factsFr.first().startsWith(AssistantModelPrivacy.BODY_GOAL_MARKER)); assertEquals(privateAfter, allowed.after)
    }
}
