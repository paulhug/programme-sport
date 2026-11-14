package com.programmesport.adaptive

import com.programmesport.*
import java.time.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** Pure app intent contracts; no inference, native or writer is invoked. */
class AssistantProgramRequestsTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val zone = ZoneId.of("Europe/Paris")
    private val parent = GoalProgram("parent", "Cap sportif", description = "Repères", defaultPriority = 1.0,
        defaultDeadline = now + 86400000L, created = now - 1000, modified = now - 1000)
    private val selected = AssistantContextSelection("program", parent.id)
    private fun world(programs: List<GoalProgram> = listOf(parent), health: Boolean = false): AssistantWorld {
        val settings = Settings(timeZoneId = zone.id, assistantHealthAccess = health)
        return AssistantWorld(pack, Input(emptyList(), emptyList(), emptyList(), pack.equipment, settings), emptyList(), programs,
            settings = settings, now = now, zone = zone)
    }
    private fun resolve(text: String, value: AssistantWorld = world(), context: AssistantContextSelection? = selected) =
        requireNotNull(AssistantIntentOrchestrator.resolve(text, value, context))
    private fun intent(text: String) = resolve(text).intent as AssistantExecutableIntent.ProgramChange
    @Test fun explicitPauseAndResumeAddressOnlyTheExactParentAndNeverItsFirstGoal() {
        val pause = intent("Mets ce programme en pause")
        assertEquals(parent, pause.expected); assertEquals(parent.copy(status = GoalProgramStatus.PAUSED), pause.after)
        assertEquals("pause_program", pause.capability)
        val paused = parent.copy(status = GoalProgramStatus.PAUSED)
        val resume = resolve("Reprends ce programme", world(listOf(paused))).intent as AssistantExecutableIntent.ProgramChange
        assertEquals(paused.copy(status = GoalProgramStatus.ACTIVE), resume.after)
        assertEquals("resume_program", resume.capability)
    }
    @Test fun missingAndAmbiguousContextsCannotChooseTheSoleRemainingOrFirstProgramme() {
        assertNull(resolve("Mets ce programme en pause", world(), AssistantContextSelection("program", "deleted")).intent)
        assertNull(resolve("Mets mon programme en pause", world(), null).intent)
        val other = parent.copy(id = "other", title = "Autre cap")
        assertNull(resolve("Mets Autre cap en pause", world(listOf(parent, other))).intent)
        val named = resolve("Mets le programme Cap sportif en pause", world(listOf(other, parent)), null).intent as AssistantExecutableIntent.ProgramChange
        assertEquals(parent.id, named.expected.id)
    }
    @Test fun quotedMetadataPreservesFullTextAndSemicolonsOrCommandWordsInsideItAreNotActions() {
        val text = "Repères ; puis reprends le programme ; priorité haute, sans inventer."
        val result = intent("Modifie la description de ce programme à «$text»")
        assertEquals(text, result.after.description)
        assertEquals(parent.status, result.after.status)
        assertEquals("Nouveau cap", intent("Renomme ce programme «Nouveau cap»").after.title)
        assertNull(resolve("Renomme ce programme Nouveau cap").intent)
        assertNull(resolve("Renomme ce programme «" + "x".repeat(121) + "»").intent)
    }
    @Test fun newTitleCannotSelectAnotherProgrammeAndAdoptedAmbitionKindRemainsGoal() {
        val other = parent.copy(id = "other", title = "Nouveau cap")
        val renamed = resolve("Renomme ce programme «Nouveau cap»", world(listOf(parent, other))).intent as AssistantExecutableIntent.ProgramChange
        assertEquals(parent.id, renamed.expected.id)
        assertNull(AssistantProgramRequests.resolve("Mets mon programme en pause", world(), AssistantContextSelection("goal", "ambition")))
    }
    @Test fun numericPriorityAndCivilDeadlineAreGroundedAndClearRequestsNeverSwallowAnOppositeValue() {
        assertEquals(1.2, intent("Mets la priorité de ce programme à 1,2").after.defaultPriority!!, 0.0)
        assertNull(intent("Retire la priorité de ce programme").after.defaultPriority)
        assertNull(resolve("Retire la priorité de ce programme à 1,2").intent)
        assertNull(resolve("Mets la priorité de ce programme au maximum").intent)
        assertNull(resolve("Mets la priorité de ce programme à -1").intent)
        assertNull(resolve("Mets la priorité de ce programme à 2").intent)
        assertNull(intent("Retire l’échéance de ce programme").after.defaultDeadline)
        val date = LocalDate.of(2026, 10, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        assertEquals(date, intent("Fixe l’échéance de ce programme au 01/10/2026").after.defaultDeadline)
        assertNull(resolve("Fixe l’échéance de ce programme demain").intent)
        assertNull(resolve("Fixe l’échéance de ce programme au 31/02/2027").intent)
        assertNull(resolve("Fixe l’échéance de ce programme au 01/03/2027 à 18 h").intent)
        assertNull(resolve("Fixe l’échéance de ce programme au 01/03/2027 à 18 heures").intent)
        assertNull(resolve("Fixe l’échéance de ce programme au 01/03/2027 avant la séance").intent)
        assertNull(resolve("Retire l’échéance de ce programme au 01/03/2027").intent)
    }
    @Test fun descriptionRemovalDoesNotReinsertQuotedReplacementAndReadQuestionsAreNeverStatusCommands() {
        assertNull(intent("Retire la description du programme «Cap sportif»").after.description)
        assertNull(AssistantIntentOrchestrator.resolve("Retire la description de ce programme «nouveau texte»", world(), selected)?.intent)  // no action, with or without an explanation
        assertNull(AssistantProgramRequests.resolve("Est-ce que ce programme est en pause ?", world(), selected))
        assertNull(AssistantProgramRequests.resolve("Explique comment reprendre ce programme", world(), selected))
        assertNull(AssistantIntentOrchestrator.resolve("Ne mets pas ce programme en pause", world(), selected)?.intent)  // no action, with or without an explanation
        assertNull(AssistantIntentOrchestrator.resolve("Mets ce programme en pause jusqu’à demain", world(), selected)?.intent)  // no action, with or without an explanation
        assertNull(AssistantIntentOrchestrator.resolve("Mets ce programme en pause le 20/03/2027", world(), selected)?.intent)  // no action, with or without an explanation
        assertNull(AssistantIntentOrchestrator.resolve("Mets ce programme en pause à 18 h", world(), selected)?.intent)  // no action, with or without an explanation
        assertNull(resolve("Reprends ce programme à partir de demain", world(listOf(parent.copy(status = GoalProgramStatus.PAUSED)))).intent)
    }
    @Test fun modelNativeToolUsesTheSameExactEvidenceAndCannotInventAStatusOrId() {
        val text = "Mets ce programme en pause"
        val args = buildJsonObject { put("operation", "pause_program"); put("quote", text); put("program_id", parent.id) }
        assertEquals(resolve(text).actionBinding(), AssistantStructuredActions.resolve(args, text, world(), selected)?.actionBinding())
        assertNull(AssistantStructuredActions.resolve(buildJsonObject { args.forEach { (k,v) -> put(k,v) }; put("program_id", "other") }, text, world(), selected))
        assertNull(AssistantStructuredActions.resolve(buildJsonObject { args.forEach { (k,v) -> put(k,v) }; put("operation", "resume_program") }, text, world(), selected))
    }
    @Test fun privateBodyMetadataIsRefusedBeforeModelAndItsAliasIsNotInTheModelInventory() {
        val secret = parent.copy(title = "PRIVATE-PARENT", description = "Perdre du gras pour atteindre 70 kg")
        val original = world(listOf(secret))
        val result = resolve("Mets ce programme en pause", original)
        assertNull(result.intent); assertTrue(result.facts.any { it.startsWith(AssistantModelPrivacy.BODY_GOAL_MARKER) })
        val message = AssistantStructuredActions.message("Mets ce programme en pause", original, selected)
        assertFalse(message.contains(secret.id)); assertFalse(message.contains("PRIVATE-PARENT")); assertFalse(message.contains("70 kg"))
        val args = buildJsonObject { put("operation", "pause_program"); put("quote", "Mets ce programme en pause"); put("program_id", parent.id) }
        assertTrue(AssistantIntentTool("Mets ce programme en pause", original, selected).requiresHealthAccess(args))

        val allowed = resolve("Mets ce programme en pause", world(listOf(secret), true))
        assertTrue(allowed.intent is AssistantExecutableIntent.ProgramChange)
        assertTrue(allowed.facts.first().startsWith(AssistantModelPrivacy.BODY_GOAL_MARKER))
    }
    @Test fun pauseThenRenameIsARealTwoStepQueueAndEffectKeepsOnlyTheRequestedField() {
        val resolved = resolve("Mets ce programme en pause puis renomme ce programme «Nouveau cap»")
        val sequence = resolved.intent as AssistantExecutableIntent.Sequence
        assertEquals(listOf("pause_program", "edit_program_metadata"), sequence.steps.map { it.capability })
        val fresh = resolve("Renomme ce programme «Nouveau cap»", world(listOf(parent.copy(status = GoalProgramStatus.PAUSED, modified = now))))
        assertEquals(sequence.steps[1].effect, AssistantActionSequences.effect(requireNotNull(fresh.intent)))
        assertNotEquals(sequence.steps[1].binding, fresh.actionBinding())
    }
}
