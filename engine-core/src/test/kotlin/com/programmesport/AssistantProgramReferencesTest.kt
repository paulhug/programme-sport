package com.programmesport

import java.time.*
import org.junit.Assert.*
import org.junit.Test

class AssistantProgramReferencesTest {
    private val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val zone = ZoneId.of("Europe/Paris")
    private val before = GoalProgram("same-id", "Cap hiver", defaultPriority = 1.0, created = now, modified = now)
    private val after = before.copy(title = "Cap printemps")
    private fun review(value: GoalProgram, source: GoalProgram = before) = AssistantProgramChanges.review(source, value, emptyList(), false, now, zone)
    private fun reference() = AssistantProgramReferences.from(review(after), 0)
    @Test fun referenceRetainsTheExactParentIdentityAndOnlyNamesFromTheTypedReviewInRam() {
        val ref = reference()
        assertEquals(before.id, ref.id); assertEquals(before.title, ref.beforeName); assertEquals(after.title, ref.afterName); assertEquals(0, ref.sourceStep)
        assertFalse(ref.toString().contains(before.id)); assertFalse(ref.toString().contains(before.title))
        assertFalse(ref.toString().contains(after.title))
        assertEquals(before, review(after).expected)
    }
    @Test fun clearPronounsAndTheExactBeforeOrAfterNameIdentifyTheSameProgramme() {
        val ref = reference()
        for (text in listOf("Mets ce programme en pause", "Mets-le en pause", "Reprends celui-ci", "Retire sa description",
            "Mets le programme Cap printemps en pause", "Mets le programme «Cap hiver» en pause"))
            assertTrue(text, AssistantProgramReferences.accepts(ref, text, listOf(after)))
        assertFalse(AssistantProgramReferences.accepts(ref, "Mets le programme Inconnu en pause", listOf(after)))
        assertFalse(AssistantProgramReferences.accepts(ref, "Mets le programme principal en pause", listOf(after)))
        assertFalse(AssistantProgramReferences.accepts(ref, "Mets le premier programme en pause", listOf(after)))
    }
    @Test fun aCompetingProgrammeWithTheNewOrOldNameRequiresClarificationAndNeverBecomesAnAlias() {
        val ref = reference()
        for (name in listOf(before.title, after.title)) {
            val other = before.copy(id = "another", title = name)
            val text = "Mets le programme $name en pause"
            assertTrue(AssistantProgramReferences.ambiguous(ref, text, listOf(after, other)))
            assertFalse(AssistantProgramReferences.accepts(ref, text, listOf(after, other)))
            assertTrue(AssistantProgramReferences.accepts(ref, "Mets ce programme en pause", listOf(after, other)))
        }
    }
    @Test fun aMissingOrExplicitOtherParentAndAnUnboundDescriptorCannotReuseTheReference() {
        val ref = reference(); val other = before.copy(id = "other-id", title = "Autre cap")
        assertFalse(AssistantProgramReferences.accepts(ref, "Mets ce programme en pause", listOf(other)))
        assertFalse(AssistantProgramReferences.accepts(ref, "Mets le programme Autre cap en pause", listOf(after, other)))
        assertTrue(AssistantProgramReferences.ambiguous(ref, "Mets ce programme Autre cap en pause", listOf(after, other)))
        assertFalse(AssistantProgramReferences.unqualified("Mets mon programme principal en pause"))
        assertFalse(AssistantProgramReferences.unqualified("Mets ce programme-là principal en pause"))
        assertFalse(AssistantProgramReferences.unqualified("Mets celui-ci Inconnu en pause"))
    }
    @Test fun shortNamesAreNamedOnlyAsAnExactQuotedOrExplicitProgrammeIdentity() {
        assertTrue(AssistantProgramReferences.mentions("Renomme le programme X", "X"))
        assertTrue(AssistantProgramReferences.mentions("Renomme «X»", "X"))
        assertFalse(AssistantProgramReferences.mentions("Mets la priorité à 1,2", "A"))
        assertFalse(AssistantProgramReferences.mentions("Choisis AX plutôt", "X"))
        assertFalse(AssistantProgramReferences.mentions("Mets ce programme en pause", "Programme"))
        assertFalse(AssistantProgramReferences.mentions("Mets l’autre programme en pause", "Autre"))
        assertFalse(AssistantProgramReferences.mentions("Mets le programme principal en pause", "Principal"))
        assertTrue(AssistantProgramReferences.mentions("Mets le programme «Principal» en pause", "Principal"))
        assertFalse(AssistantProgramReferences.mentions("Mets la priorité de ce programme à 1,2", "Priorité"))
        assertTrue(AssistantProgramReferences.mentions("Mets le programme Programme en pause", "Programme"))
    }
    @Test fun canonicalChildContainsOnlyTheRequestedLiteralMetadataAndANeutralProgrammeReference() {
        val renamed = AssistantProgramReferences.request(review(after), zone)
        assertEquals("Renomme ce programme «Cap printemps».", renamed)
        assertFalse(renamed.contains(before.id)); assertFalse(renamed.contains(before.title))
        val text = "Un texte exact ; puis mets ce programme en pause."
        assertEquals("Modifie la description de ce programme à «$text».", AssistantProgramReferences.request(review(before.copy(description = text)), zone))
        val closingQuote = "Un texte avec » conservé"
        assertEquals("Modifie la description de ce programme à \"$closingQuote\".", AssistantProgramReferences.request(review(before.copy(description = closingQuote)), zone))
    }
    @Test fun typedPriorityDateAndStatusRemainExactWithoutAddingAChildGoalOrAMeasurement() {
        assertEquals("Mets la priorité de ce programme à 1,2.", AssistantProgramReferences.request(review(before.copy(defaultPriority = 1.2)), zone))
        assertEquals("Retire la priorité de ce programme.", AssistantProgramReferences.request(review(before.copy(defaultPriority = null)), zone))
        val day = LocalDate.of(2027, 3, 20)
        assertEquals("Fixe l’échéance de ce programme au 2027-03-20.", AssistantProgramReferences.request(review(before.copy(defaultDeadline = day.atStartOfDay(zone).toInstant().toEpochMilli())), zone))
        assertEquals("Mets ce programme en pause.", AssistantProgramReferences.request(review(before.copy(status = GoalProgramStatus.PAUSED)), zone))
        assertTrue(runCatching { AssistantProgramReferences.from(review(after), -1) }.isFailure)
    }
}
