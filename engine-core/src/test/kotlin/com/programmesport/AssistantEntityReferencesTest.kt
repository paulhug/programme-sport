package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class AssistantEntityReferencesTest {
    private val a=Goal("source-a","Course régulière",null,"exercise_run_distance",10000.0,"m",1.0,null,GoalStatus.ACTIVE,1,1)
    private val b=a.copy(id="source-b",name="Course longue du dimanche")
    private val programs=listOf(GoalProgram("program-a","Course",created=1,modified=1),GoalProgram("program-b","Course longue du dimanche",created=1,modified=1))
    @Test fun aCompleteDeicticAsideKeepsOnlyTheExactSelectedGoal() {
        val text="Peux-tu laisser cet objectif de côté pendant quelque temps ?"
        assertEquals(a,AssistantEntityReferences.goal(text,listOf(a,b),a.id,a.id))
        assertNull(AssistantEntityReferences.goal(text,listOf(a,b)))
        assertNull(AssistantEntityReferences.goal(text,listOf(a,b),a.id,b.id))
        assertNull(AssistantEntityReferences.goal("Peux-tu laisser cet objectif Course longue de côté pendant quelque temps ?",listOf(a,b),a.id))
        assertNull(AssistantEntityReferences.goal("Peux-tu laisser «cet objectif» de côté pendant quelque temps ?",listOf(a,b),a.id))
    }
    @Test fun anIncompleteDifferentNameCannotFallBackToTheSelectedGoal() {
        assertNull(AssistantEntityReferences.goal("Modifie la cible Course longue à 12 km",listOf(a,b),a.id))
        assertNull(AssistantEntityReferences.goal("Mets mon objectif «Course longue» en pause",listOf(a,b),a.id))
        assertNull(AssistantEntityReferences.goal("Mets Course longue en pause",listOf(a,b),a.id))
        assertEquals(a,AssistantEntityReferences.goal("Mets-le en pause",listOf(a,b),a.id))
    }
    @Test fun aShorterKnownNameCannotConsumeTheBeginningOfAnotherIdentity() {
        val short=a.copy(name="Course")
        assertNull(AssistantEntityReferences.goal("Modifie la cible Course longue à 12 km",listOf(short,b),short.id))
        assertNull(AssistantEntityReferences.program("Mets le programme Course longue en pause",programs,programs[0].id))
        assertNull(AssistantEntityReferences.goal("Mets Course longue en pause",listOf(short,b),short.id))
        assertEquals(b,AssistantEntityReferences.goal("Mets Course longue du dimanche en pause",listOf(short,b)))
        assertEquals(programs[1],AssistantEntityReferences.program("Reprends le programme Course longue du dimanche",programs))
    }
    @Test fun aNamedOtherObjectConflictsWithTheExactScreenContext() {
        assertNull(AssistantEntityReferences.goal("Mets mon objectif Course longue du dimanche en pause",listOf(a,b),a.id))
        assertNull(AssistantEntityReferences.program("Mets le programme Course longue du dimanche en pause",programs,programs[0].id))
    }
    @Test fun identicalNamesNeedAnExactContextAndAnUnqualifiedReference() {
        val same=b.copy(name=a.name)
        assertNull(AssistantEntityReferences.goal("Mets mon objectif Course régulière en pause",listOf(a,same)))
        assertNull(AssistantEntityReferences.goal("Mets mon objectif Course régulière en pause",listOf(a,same),a.id))
        assertEquals(a,AssistantEntityReferences.goal("Mets cet objectif en pause",listOf(a,same),a.id))
        val p=programs[1].copy(title=programs[0].title)
        assertNull(AssistantEntityReferences.program("Reprends le programme Course",listOf(programs[0],p)))
        assertEquals(p,AssistantEntityReferences.program("Reprends ce programme",listOf(programs[0],p),p.id))
    }
    @Test fun exactNamesAndIdsStillResolveAndModelIdsNeverChooseTheSource() {
        assertEquals(b,AssistantEntityReferences.goal("Mets mon objectif Course longue du dimanche en pause",listOf(a,b)))
        assertEquals(b,AssistantEntityReferences.goal("Mets cet objectif en pause pour source-b",listOf(a,b),b.id,b.id))
        assertNull(AssistantEntityReferences.goal("Mets cet objectif en pause",listOf(a,b),a.id,b.id))
        assertNull(AssistantEntityReferences.goal("Mets cet objectif en pause",listOf(a,b),requestedId=b.id))
    }
    @Test fun anIdSubstringIsNotIdentityEvidence() {
        val id=a.copy(id="run",name="Objectif de distance")
        assertNull(AssistantEntityReferences.goal("Mets running en pause",listOf(id)))
        assertEquals(id,AssistantEntityReferences.goal("Mets run en pause",listOf(id)))
    }
    @Test fun aMissingSelectedSourceNeverRetargetsToANamedSurvivor() {
        assertNull(AssistantEntityReferences.goal("Mets mon objectif Course longue du dimanche en pause",listOf(b),a.id))
        assertNull(AssistantEntityReferences.program("Reprends le programme Course longue du dimanche",listOf(programs[1]),programs[0].id))
    }
    @Test fun exactContextStillSupportsScalarAndNestedCompositeValues() {
        assertEquals(a,AssistantEntityReferences.goal("Modifie ma cible à 12 km",listOf(a,b),a.id))
        assertEquals(a,AssistantEntityReferences.goal("Prolonge cet objectif au 20/03/2027",listOf(a,b),a.id))
        val composite=a.copy(metric="free",name="DC 60 vers 140 kg et tractions 6 vers 25")
        assertEquals(composite,AssistantEntityReferences.goal("Modifie ma cible tractions à 30 répétitions",listOf(composite,b),composite.id))
        assertNull(AssistantEntityReferences.goal("Modifie l’ambition Course longue à 12 km",listOf(composite,b),composite.id))
    }
    @Test fun programmeMetadataIdentityTextKeepsItsRealOwner() {
        val p=programs[1]
        assertEquals(p,AssistantEntityReferences.program("Mets la priorité de ce programme à 1,2",programs,p.id))
        assertEquals(p,AssistantEntityReferences.program("Renomme ce programme",programs,p.id))
        assertNull(AssistantEntityReferences.program("Reprends le programme «Course longue»",programs,p.id))
    }
    @Test fun eachCompoundClauseSelectsIndependentlyWithoutBorrowingThePreviousGoal() {
        val clauses=AssistantRequestModes.clauses("Modifie ma cible à 12 km puis mets mon objectif Course longue en pause")
        assertEquals(2,clauses.size)
        assertEquals(a,AssistantEntityReferences.goal(clauses[0].text,listOf(a,b),a.id))
        assertNull(AssistantEntityReferences.goal(clauses[1].text,listOf(a,b),a.id))
    }
}
