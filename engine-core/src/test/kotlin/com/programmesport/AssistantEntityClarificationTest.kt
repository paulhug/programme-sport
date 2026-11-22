package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class AssistantEntityClarificationTest {
    private val kind=AssistantEntityClarification.Kind.GOAL
    private val options=listOf(AssistantEntityClarification.Option(kind,"source-a","Course régulière"),
        AssistantEntityClarification.Option(kind,"source-b","Course longue du dimanche"))
    @Test fun successiveChoicesRetainTheWholeRequestAndTheOriginalSourceRevisions() {
        val first="Modifie la cible Course à 11 km"
        val second="modifie la cible Course longue à 12 km"
        val original="$first puis $second"
        val heads=mapOf("goal:source-a" to "revision-a","goal:source-b" to "revision-b")
        val initial=AssistantEntityClarification.Continuation(original,original,heads)
        val firstRequest=AssistantEntityClarification.request(original,first,kind)!!
        val afterFirst=initial.resume(firstRequest,"source-a",heads)!!
        assertEquals(original,afterFirst.original)
        assertEquals("Modifie la cible de source-a à 11 km puis $second",afterFirst.text)
        val secondRequest=AssistantEntityClarification.request(afterFirst.text,second,kind)!!
        val afterSecond=afterFirst.resume(secondRequest,"source-b",heads)!!
        assertEquals(original,afterSecond.original)
        assertEquals("Modifie la cible de source-a à 11 km puis Modifie la cible de source-b à 12 km",afterSecond.text)
        assertEquals(heads,afterSecond.heads)
        assertNull("A previous question cannot replace a later choice",afterFirst.resume(firstRequest,"source-b",heads))
        assertNull("A changed source cannot inherit earlier choices",afterFirst.resume(secondRequest,"source-b",heads+("goal:source-a" to "changed")))
    }
    @Test fun aShortExactNameResumesTheOriginalTargetAndUnit() {
        val original="Modifie la cible Course longue à 12,5 km"
        val request=AssistantEntityClarification.request(original,original,kind)!!
        val choice=AssistantEntityClarification.choose("Course longue du dimanche",options)!!
        assertEquals("Modifie la cible de source-b à 12,5 km",request.resumed(choice.id))
        for(connector in listOf("à 12km","à12km","a\u030012km","a\u0300 12km","a 12km")) {
            val text="Modifie la cible Course longue $connector"
            assertTrue(connector,AssistantEntityClarification.request(text,text,kind)!!.resumed(choice.id).endsWith("à 12km"))
            val goal=Goal("source-b","Course longue du dimanche",null,"exercise_run_distance",10000.0,"m",1.0,null,GoalStatus.ACTIVE,1,1)
            assertEquals(connector,goal,AssistantEntityReferences.goal("Modifie ma cible $connector",listOf(goal),goal.id))
        }
    }
    @Test fun naturalTargetVerbsKeepTheAbsoluteValue() {
        for(verb in listOf("Fixe","Monte","Baisse","Augmente","Réduis","Vise","Porte","Descends")) {
            val text="$verb la cible Course longue à 12 km"
            assertEquals(verb,"Modifie la cible de source-b à 12 km",AssistantEntityClarification.request(text,text,kind)!!.resumed("source-b"))
        }
        val relative="Augmente la cible Course longue de 2 km"
        assertNull("A relative change never becomes an absolute target",AssistantEntityClarification.request(relative,relative,kind))
    }
    @Test fun anEmbeddedPrepositionNeverBecomesAnAbsoluteTarget() {
        for(connector in listOf("déjà 12km","voilà 12km","voilà12km","_à 12km","a\u0301 12km")) {
            val text="Modifie la cible Course longue $connector"
            assertNull(connector,AssistantEntityClarification.request(text,text,kind))
        }
    }
    @Test fun anOrdinalIsBoundToTheDisplayedOptionsAndNeverToTheirNames() {
        assertEquals(options[1],AssistantEntityClarification.choose("le deuxième",options))
        assertEquals(options[0],AssistantEntityClarification.choose("1",options))
        assertNull(AssistantEntityClarification.choose("3",options))
        assertNull(AssistantEntityClarification.choose("0",options))
        val numeric=options.mapIndexed {index,option->if(index==0)option.copy(name="2") else option}
        assertEquals(numeric[1],AssistantEntityClarification.choose("2",numeric))
        assertEquals(numeric[0],AssistantEntityClarification.choose("\"2\"",numeric))
        assertNull(AssistantEntityClarification.choose("\"2\"",options))
    }
    @Test fun anOldAgreementDoesNotSelectOrConfirmAnything() {
        for(reply in listOf("oui","ok","d’accord","vas-y","confirme","fais-le","je confirme","non","stop","merci")) {
            assertNull(reply,AssistantEntityClarification.choose(reply,options))
            val namedAgreement=options[0].copy(name=reply)
            assertNull("An agreement remains ambiguous even when it is an object's name: $reply",
                AssistantEntityClarification.choose(reply,listOf(namedAgreement)))
            assertEquals(namedAgreement,AssistantEntityClarification.choose("«$reply»",listOf(namedAgreement)))
        }
    }
    @Test fun equalNamesNeedAnOrdinalOrAnExplicitSourceContext() {
        val same=options.map {it.copy(name="Course")}
        assertNull(AssistantEntityClarification.choose("Course",same))
        assertEquals(same[1],AssistantEntityClarification.choose("2",same))
        assertNull(AssistantEntityClarification.choose("celui-ci",same))
        assertEquals(same[1],AssistantEntityClarification.choose("cet objectif",same,AssistantContextSelection("goal","source-b")))
    }
    @Test fun quotedCommandLikeNamesAreExactReferenceData() {
        val named=options[0].copy(name="Mets Grip en pause")
        assertEquals(named,AssistantEntityClarification.choose("«Mets Grip en pause»",listOf(named)))
        assertNull(AssistantEntityClarification.choose("«Mets Grip en pause»",options))
        assertEquals(options[1],AssistantEntityClarification.choose("\"Course longue du dimanche\"",options))
    }
    @Test fun otherClausesRemainInTheirOriginalOrderAndText() {
        val clause="modifie la cible Course longue à 12 km"
        val original="Prévois du repos aujourd’hui puis $clause puis déplace cette séance demain"
        val request=AssistantEntityClarification.request(original,clause,kind)!!
        assertEquals("Prévois du repos aujourd’hui puis Modifie la cible de source-b à 12 km puis déplace cette séance demain",request.resumed("source-b"))
        assertEquals(3,AssistantRequestModes.clauses(request.resumed("source-b")).size)
    }
    @Test fun sourceChoiceDoesNotEraseConditionsQuestionsOrNegation() {
        for(text in listOf("Ne mets pas Course en pause","Mets Course en pause si je confirme","Explique comment mettre Course en pause"))
            assertNull(text,AssistantEntityClarification.request(text,text,kind))
    }
    @Test fun programmeStatusAndGoalDatesKeepTheirExistingActions() {
        val pause="Mets le programme Course longue en pause"
        assertEquals("Mets le programme program-b en pause",AssistantEntityClarification.request(pause,pause,AssistantEntityClarification.Kind.PROGRAM)!!.resumed("program-b"))
        val date="Prolonge mon objectif Course longue au 20/03/2027"
        assertEquals("Prolonge l’objectif source-b au 20/03/2027",AssistantEntityClarification.request(date,date,kind)!!.resumed("source-b"))
    }
    @Test fun noAxisWindowOrNewMeasureIsInferredFromAChoice() {
        val text="Modifie la cible Course longue à 100 répétitions en 180 secondes"
        assertNull(AssistantEntityClarification.request(text,text,kind))
        assertNull(AssistantEntityClarification.request("Modifie ma cible","Modifie ma cible",kind))
        assertNull(AssistantEntityClarification.request("Mets Course en pause demain","Mets Course en pause demain",kind))
    }
    @Test fun aChoiceNeverInjectsASecondCommandOrReusesAnotherKind() {
        val text="Mets Course en pause"
        val request=AssistantEntityClarification.request(text,text,kind)!!
        assertTrue(runCatching {request.resumed("source-b; termine tout")}.isFailure)
        assertNull(AssistantEntityClarification.choose("ce programme",options,AssistantContextSelection("program","source-b")))
    }
}
