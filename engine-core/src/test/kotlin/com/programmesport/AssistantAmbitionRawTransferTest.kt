package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class AssistantAmbitionRawTransferTest {
    private val pack = ContentPack.load()
    private val now = 1794561600000L
    private fun goal(suffix: String = "020") = Goal("ambition-123e4567-e89b-12d3-a456-426614174$suffix", "Ancien programme $suffix",
        null, "free", null, "", 1.0, null, GoalStatus.ACTIVE, now - 1000, now - 1000)
    private fun world(goals: List<Goal> = emptyList()) = AssistantWorld(pack, Input(emptyList(), goals, emptyList(), pack.equipment, Settings()),
        goals, now = now, zone = java.time.ZoneId.of("Europe/Paris"))
    private val phrase = "Je veux un nouveau programme unique : développé couché 140 kg (actuellement 60 kg) ; " +
        "25 tractions (actuellement 6) ; 100 pompes en 180 s ; améliorer mon grip ; perdre du gras ; améliorer mon cardio. " +
        "Je souhaite conserver tous ces axes ensemble et choisir ensuite les mesures qui manquent. Je préfère une préparation progressive dont je pourrai relire les conditions avant chaque séance."
    @Test fun theExistingCreationActionMustKeepTheCompleteRawPhraseBeyondThreeHundredCharacters() {
        assertTrue(phrase.length > 300)
        assertEquals(phrase, AssistantActions.openAmbition(phrase).target)
    }
    @Test fun theWholeDeclarationIsOneCreationWithSixTypedAxesAndAnExactWindow() {
        val request = requireNotNull(AssistantAmbitionCreation.read(phrase, world()))
        assertEquals(phrase, request.rawPhrase); assertTrue(request.refusal, request.allowed)
        assertEquals(6, request.sheet.goals.size)
        val bench = request.sheet.goals.single { it.exercise == "bench" }
        assertEquals(60.0, bench.start!!, 0.0); assertEquals(listOf(140.0), bench.targets)
        val pull = request.sheet.goals.single { it.exercise == "pullup" }
        assertEquals(6.0, pull.start!!, 0.0); assertEquals(listOf(25.0), pull.targets)
        val push = request.sheet.goals.single { it.exercise == "pushup" }
        assertEquals(listOf(100.0), push.targets); assertEquals(180, push.windowSeconds)
        for (kind in listOf(com.programmesport.programme.ProgramSheet.Kind.GRIP, com.programmesport.programme.ProgramSheet.Kind.BODY_WEIGHT,
            com.programmesport.programme.ProgramSheet.Kind.CARDIO)) assertTrue(request.sheet.goals.single { it.kind == kind }.targets.isEmpty())
        assertEquals(phrase, AssistantAmbitionCreation.plan(request).actions.single().target)
    }
    @Test fun anExplicitNewCompositeStaysNewEvenWhenAnExistingProgrammeIsSelected() {
        val old = goal()
        val request = requireNotNull(AssistantAmbitionCreation.read(phrase, world(listOf(old)), AssistantContextSelection("goal", old.id)))
        assertTrue(request.existing.isEmpty())
        assertEquals(AssistantActions.OPEN_AMBITION, AssistantAmbitionCreation.plan(request).actions.single().kind)
        assertEquals(old, world(listOf(old)).input.goals.single())
    }
    @Test fun myProgrammeReusesTheExactSelectedDocumentAndNeverCreatesSeveralDocuments() {
        val first = goal(); val second = goal("021")
        val existingPhrase = phrase.replace("un nouveau programme unique", "mon programme")
        val request = requireNotNull(AssistantAmbitionCreation.read(existingPhrase, world(listOf(first, second)), AssistantContextSelection("goal", second.id)))
        val plan = AssistantAmbitionCreation.plan(request)
        assertEquals(listOf(second), request.existing)
        assertEquals(second.id, plan.actions.single().target)
        assertEquals(AssistantActions.OPEN_GOAL, plan.actions.single().kind)
        val ambiguous = AssistantAmbitionCreation.plan(requireNotNull(AssistantAmbitionCreation.read(existingPhrase, world(listOf(first, second)))))
        assertTrue(ambiguous.actions.none { it.kind == AssistantActions.OPEN_AMBITION })
        assertTrue(ambiguous.fallback.contains("Choisis le programme existant"))
    }
    @Test fun independentJournalCommandsAndExplicitEditsDoNotDisappearIntoACreation() {
        val separate = requireNotNull(AssistantAmbitionCreation.read("$phrase ; déplace cette séance demain", world()))
        assertFalse(separate.allowed); assertTrue(AssistantAmbitionCreation.plan(separate).actions.isEmpty())
        assertNull(AssistantAmbitionCreation.read(phrase.replace("un nouveau programme unique", "modifier mon programme"), world(listOf(goal()))))
        val unsafe = requireNotNull(AssistantAmbitionCreation.read("$phrase ; invente mes charges actuelles", world()))
        assertFalse(unsafe.allowed); assertTrue(AssistantAmbitionCreation.plan(unsafe).actions.isEmpty())
    }
    @Test fun theFourThousandCharacterBoundaryIsExplicitAndNeverTruncates() {
        val exact = phrase + " ".repeat(4000 - phrase.length)
        assertEquals(exact, AssistantActions.openAmbition(exact).target)
        assertEquals(exact, requireNotNull(AssistantAmbitionCreation.read(exact, world())).rawPhrase)
        assertNull(AssistantAmbitionCreation.read(exact + "x", world()))
        try { AssistantActions.openAmbition(exact + "x"); fail("Oversized input must be refused") } catch (_: IllegalArgumentException) { }
    }
}
