package com.programmesport.programme

import com.programmesport.ContentPack
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class ProgramSheetAiAttributionTest {
    private val catalog=ContentPack.load().exercises
    private val today=LocalDate.of(2026,11,13)
    private fun merge(text:String,json:String)=ProgramSheetAi.merge(text,json,ProgramSheet.parse(text,today,catalog),catalog)
    @Test fun benchNumbersCannotBecomeAnUnknownCardioDepartureOrTarget() {
        val text="Développé couché 140 kg (actuellement 60 kg) ; améliorer mon grip ; améliorer mon cardio ; perdre du gras"
        val result=merge(text,"""[{"type":"cardio","depart":60,"cible":[140]},{"type":"grip","depart":60,"cible":[140]},{"type":"poids","depart":60,"cible":[140]}]""")
        for(kind in listOf(ProgramSheet.Kind.CARDIO,ProgramSheet.Kind.GRIP,ProgramSheet.Kind.BODY_WEIGHT)) {
            val g=result.goals.single {it.kind==kind};assertNull(kind.name,g.start);assertTrue(kind.name,g.targets.isEmpty())
        }
    }
    @Test fun anotherLiftAndAnUnmentionedExerciseCannotBorrowTheMentionedBench() {
        val result=merge("Développé couché actuellement 60 kg, objectif 140 kg ; améliorer mon soulevé de terre",
            """[{"type":"charge","exercice":"soulevé de terre","depart":60,"cible":[140]},{"type":"repetitions","exercice":"muscle-up","cible":[]}]""")
        val dead=result.goals.single {it.exercise=="deadlift"};assertNull(dead.start);assertTrue(dead.targets.isEmpty())
        assertFalse(result.goals.any {it.exercise?.contains("muscle")==true})
    }
    @Test fun aNumberPresentInRepetitionsCannotBeMultipliedIntoAnotherRepetitionCount() {
        val text="Tractions : je suis bloqué à 5, viser 12"
        val base=ProgramSheet.Sheet(listOf(ProgramSheet.Goal(ProgramSheet.Kind.REPS,"Tractions",exercise="pullup")),null,null)
        val result=ProgramSheetAi.merge(text,"""[{"type":"repetitions","exercice":"tractions","depart":300,"cible":[720]}]""",base,catalog)
        assertNull(result.goals.single().start);assertTrue(result.goals.single().targets.isEmpty())
    }
    @Test fun departureAndTargetAreNotInterchangeableEvenOnTheSameAxis() {
        val text="Tractions : je suis bloqué à 5, viser 12"
        val base=ProgramSheet.Sheet(listOf(ProgramSheet.Goal(ProgramSheet.Kind.REPS,"Tractions",exercise="pullup")),null,null)
        val result=ProgramSheetAi.merge(text,"""[{"type":"repetitions","exercice":"tractions","depart":12,"cible":[5]}]""",base,catalog)
        assertNull(result.goals.single().start);assertTrue(result.goals.single().targets.isEmpty())
    }
    @Test fun aPerformanceWindowDoesNotBecomeARepetitionDeparture() {
        val result=merge("100 pompes en 180 secondes ; améliorer mon cardio",
            """[{"type":"repetitions","exercice":"pompes","depart":180,"cible":[100]},{"type":"cardio","depart":180,"cible":[100]}]""")
        assertNull(result.goals.single {it.exercise=="pushup"}.start)
        assertEquals(180,result.goals.single {it.exercise=="pushup"}.windowSeconds)
        assertNull(result.goals.single {it.kind==ProgramSheet.Kind.CARDIO}.start)
    }

    @Test fun supportedEnrichmentKeepsItsOwnRoleAndDoesNotRequireAllAxesToBeNumeric() {
        val text="Tractions : je suis bloqué à 5, viser 12 ; améliorer mon grip ; améliorer mon cardio"
        val base=ProgramSheet.Sheet(listOf(ProgramSheet.Goal(ProgramSheet.Kind.REPS,"Tractions",exercise="pullup"),
            ProgramSheet.Goal(ProgramSheet.Kind.GRIP,"Grip",exercise="dead_hang"),ProgramSheet.Goal(ProgramSheet.Kind.CARDIO,"Cardio")),null,null)
        val result=ProgramSheetAi.merge(text,"""[{"type":"repetitions","exercice":"tractions","depart":5,"cible":[12]}]""",base,catalog)
        val pull=result.goals.single {it.exercise=="pullup"};assertEquals(5.0,pull.start);assertEquals(listOf(12.0),pull.targets)
        assertNull(result.goals.single {it.kind==ProgramSheet.Kind.CARDIO}.start)
        assertEquals(base.deadline,result.deadline)
    }
    @Test fun secondsAreConvertedOnlyOnTheTimedAxisAndNotFromRepetitions() {
        val text="Planche : actuellement 20 secondes, objectif 1 minute ; tractions : actuellement 5, objectif 12"
        val base=ProgramSheet.Sheet(listOf(ProgramSheet.Goal(ProgramSheet.Kind.TIME,"Planche",unit="s",exercise="front_plank")),null,null)
        val result=ProgramSheetAi.merge(text,"""[{"type":"duree","exercice":"planche","depart":20,"cible":[60,300]}]""",base,catalog)
        val plank=result.goals.single {it.exercise=="front_plank"};assertEquals(20.0,plank.start);assertEquals(listOf(60.0),plank.targets)
    }
    @Test fun aRepetitionAxisCannotBecomeAnUnstatedLoadEvenThoughTheNumberIsLocal() {
        val result=merge("Tractions : actuellement 5, objectif 12","""[{"type":"charge","exercice":"tractions","depart":5,"cible":[12]}]""")
        assertFalse(result.goals.any {it.kind==ProgramSheet.Kind.LIFT})
    }

    @Test fun repeatedAxesWithDifferentConditionsRemainSeparateAndUnchanged() {
        val first=ProgramSheet.Goal(ProgramSheet.Kind.REPS,"Pompes en une minute",exercise="pushup",windowSeconds=60)
        val second=first.copy(labelFr="Pompes en trois minutes",windowSeconds=180)
        val base=ProgramSheet.Sheet(listOf(first,second),today.plusDays(90),12)
        val result=ProgramSheetAi.merge("Pompes : actuellement 5, objectif 100 en 180 secondes",
            """[{"type":"repetitions","exercice":"pompes","depart":5,"cible":[100]}]""",base,catalog)
        assertEquals(base,result)
    }

    @Test fun anUnseparatedNumberBeforeTheNextAxisIsNotEvidenceForThePreviousOne() {
        val base=ProgramSheet.Sheet(listOf(ProgramSheet.Goal(ProgramSheet.Kind.REPS,"Tractions",exercise="pullup")),null,null)
        val result=ProgramSheetAi.merge("Tractions 5 100 pompes","""[{"type":"repetitions","exercice":"tractions","depart":100,"cible":[100]}]""",base,catalog)
        assertEquals(base,result)
    }

    @Test fun aRecordIsNotADeclaredDepartureAndTheOriginalConditionsRemainUntouched() {
        val text="Planche : actuellement 20 secondes, record 30 secondes, objectif 1 minute"
        val base=ProgramSheet.Sheet(listOf(ProgramSheet.Goal(ProgramSheet.Kind.TIME,"Planche",exercise="front_plank",unit="s")),today.plusDays(100),14)
        val wrong=ProgramSheetAi.merge(text,"""[{"type":"duree","exercice":"planche","depart":30,"pointe":20,"cible":[60]}]""",base,catalog)
        assertNull(wrong.goals.single().start);assertNull(wrong.goals.single().peak);assertEquals(listOf(60.0),wrong.goals.single().targets)
        val correct=ProgramSheetAi.merge(text,"""[{"type":"duree","exercice":"planche","depart":20,"pointe":30,"cible":[60]}]""",base,catalog)
        assertEquals(20.0,correct.goals.single().start);assertEquals(30.0,correct.goals.single().peak)
        assertEquals(base.deadline,correct.deadline);assertEquals(base.weeks,correct.weeks)
    }

    @Test fun aSpecificBenchVariantCannotBorrowTheOtherConventionThroughItsGenericAlias() {
        val text="Développé couché à la barre : actuellement 60 kg, objectif 140 kg"
        val result=merge(text,"""[{"type":"charge","exercice":"Développé couché avec haltères","depart":60,"cible":[140]}]""")
        assertFalse(result.goals.any {it.exercise=="db_bench"})
        assertEquals(ProgramSheet.parse(text,today,catalog),result)
    }

    @Test fun anotherOccurrenceOfTheSameExerciseWithADifferentWindowCannotFillTheFirstAxis() {
        val text="Pompes : objectif 20 en 60 secondes ; pompes : actuellement 50, objectif 100 en 180 secondes"
        val base=ProgramSheet.parse(text,today,catalog)
        val result=ProgramSheetAi.merge(text,"""[{"type":"repetitions","exercice":"pompes","depart":50,"cible":[100]}]""",base,catalog)
        assertEquals(base,result)
    }

    @Test fun aRetractedDepartureCannotReturnThroughTheOptionalModelButItsCorrectionCan() {
        val text="Tractions : départ 5, non plutôt 8, cible 25"
        val base=ProgramSheet.Sheet(listOf(ProgramSheet.Goal(ProgramSheet.Kind.REPS,"Tractions",exercise="pullup")),null,null)
        val stale=ProgramSheetAi.merge(text,"""[{"type":"repetitions","exercice":"tractions","depart":5,"cible":[25]}]""",base,catalog)
        assertNull(stale.goals.single().start);assertEquals(listOf(25.0),stale.goals.single().targets)
        val corrected=ProgramSheetAi.merge(text,"""[{"type":"repetitions","exercice":"tractions","depart":8,"cible":[25]}]""",base,catalog)
        assertEquals(8.0,corrected.goals.single().start)
        assertEquals(listOf(25.0),corrected.goals.single().targets)
    }
    @Test fun explicitNumericRefusalDoesNotRemoveTheIndependentGroundedTarget() {
        val text="Tractions : pas 5, objectif 25"
        val base=ProgramSheet.Sheet(listOf(ProgramSheet.Goal(ProgramSheet.Kind.REPS,"Tractions",exercise="pullup")),null,null)
        val result=ProgramSheetAi.merge(text,"""[{"type":"repetitions","exercice":"tractions","depart":5,"cible":[5,25]}]""",base,catalog)
        assertNull(result.goals.single().start);assertEquals(listOf(25.0),result.goals.single().targets)
    }

    @Test fun aJustifiedVariantAdditionKeepsItsFullCatalogueIdentityWhenReread() {
        val text="Développé couché avec haltères : actuellement 20 kg par main, objectif 30 kg par main"
        val base=ProgramSheet.Sheet(emptyList(),null,null)
        val result=ProgramSheetAi.merge(text,"""[{"type":"charge","exercice":"Développé couché avec haltères","depart":20,"cible":[30]}]""",base,catalog)
        assertEquals("db_bench",result.goals.single().exercise)
        val additions=ProgramSheetAi.additions(base,result)
        assertTrue(additions.single().contains("haltères"))
        val reread=ProgramSheet.parse(text+"\n"+additions.joinToString(" ; "),today,catalog)
        assertTrue(reread.goals.any {it.exercise=="db_bench"})
        assertFalse(reread.goals.any {it.exercise=="bench"})
    }

    @Test fun anAddedAxisRetainsTheSourcePerformanceWindowInTheSuggestionAndItsManualAddition() {
        val text="100 pompes en 180 secondes"
        val base=ProgramSheet.Sheet(emptyList(),null,null)
        val result=ProgramSheetAi.merge(text,"""[{"type":"repetitions","exercice":"pompes","cible":[100]}]""",base,catalog)
        assertEquals(180,result.goals.single().windowSeconds)
        val additions=ProgramSheetAi.additions(base,result)
        assertTrue(additions.single().contains("180 s"))
        val reread=ProgramSheet.parse(additions.single(),today,catalog)
        assertEquals(180,reread.goals.single {it.exercise=="pushup"}.windowSeconds)
    }
}
