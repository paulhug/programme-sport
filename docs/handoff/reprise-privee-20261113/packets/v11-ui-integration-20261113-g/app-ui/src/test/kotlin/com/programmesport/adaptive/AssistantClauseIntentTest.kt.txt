package com.programmesport.adaptive

import com.programmesport.*
import java.time.*
import org.junit.Assert.*
import org.junit.Test

/** No writer/provider: clause binding uses the same real resolver as the screen. */
class AssistantClauseIntentTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val parent = GoalProgram("exact", "Cap hiver", created=now, modified=now)
    private val other = parent.copy(id="other", title="Autre cap")
    private val settings = Settings(timeZoneId="Europe/Paris")
    private val world = AssistantWorld(pack, Input(emptyList(),emptyList(),emptyList(),pack.equipment,settings),
        emptyList(),listOf(parent,other),settings=settings,now=now,zone=ZoneId.of(settings.timeZoneId))
    private val selected = AssistantContextSelection("program",parent.id)
    private fun resolve(text:String) = AssistantIntentOrchestrator.resolve(text,world,selected)
    @Test fun questionsAndConditionsRetainTheReadPipelineAndNeverPrepareProgramChanges() {
        for(text in listOf("Explique comment mettre ce programme en pause", "Mets ce programme en pause seulement si je confirme", "Si je suis disponible, mets ce programme en pause puis renomme ce programme «Été»"))
            assertNull(text,resolve(text))
    }
    @Test fun negativeClauseDoesNotBlockTheIndependentPositiveOrProduceAnAlias() {
        val result = requireNotNull(resolve("Ne renomme pas ce programme «Cap printemps» ; mets ce programme en pause"))
        val steps = (result.intent as AssistantExecutableIntent.Sequence).steps
        assertEquals(1,steps.size);assertEquals(parent.id,steps.single().entity)
        assertEquals("pause_program",steps.single().capability)
        assertNull(steps.single().programSourceStep)
        assertTrue(result.facts.any { it.contains("Ne renomme pas") })
        val alias = resolve("Ne renomme pas ce programme «Cap printemps» ; mets le programme Cap printemps en pause")
        assertNull(alias?.intent)
    }
    @Test fun questionDoesNotShiftTheOwnReceiptIndexOfTheNextRealRenameAndPronoun() {
        val result = requireNotNull(resolve("Explique comment mettre Autre cap en pause ; renomme ce programme «Cap printemps» puis mets ce programme en pause"))
        val steps = (result.intent as AssistantExecutableIntent.Sequence).steps
        assertEquals(2,steps.size); assertEquals(listOf(parent.id,parent.id),steps.map {it.entity})
        assertEquals(0,steps[1].programSourceStep)
        assertEquals("Mets ce programme en pause.",steps[1].requestText)
    }
    @Test fun quotedMetadataIsDataEvenWhenItContainsNegationAndConditionWords() {
        val intent = requireNotNull(resolve("Renomme ce programme «Ne change pas ; seulement si je confirme»")).intent as AssistantExecutableIntent.ProgramChange
        assertEquals("Ne change pas ; seulement si je confirme",intent.after.title)
        assertEquals(parent.status,intent.after.status)
    }

    @Test fun explicitRectificationRetiresTheOldReviewWithoutBorrowingItsEffectOrTarget() {
        val previousText = "Renomme ce programme «Cap printemps»"
        val previousResolution = requireNotNull(resolve(previousText))
        val source = AssistantTurn("previous", "same-thread", now, previousText, previousResolution.explanation, "local",
            actions=previousResolution.plan(previousText).actions,selectedContext=selected)
        val text = "Non, ne renomme pas ce programme «Cap printemps» ; mets ce programme en pause"
        val correction = requireNotNull(AssistantProposalCorrections.resolve(text,world,selected,listOf(source)))
        assertEquals(source,correction.source)
        val steps = (correction.resolution.intent as AssistantExecutableIntent.Sequence).steps
        assertEquals(1,steps.size);assertEquals("pause_program",steps.single().capability)
        assertEquals(parent.id,steps.single().entity);assertNull(steps.single().programSourceStep)
        assertNotNull(AssistantProposalCorrections.action(correction))
        assertEquals(text,correction.prompt)
    }
}
