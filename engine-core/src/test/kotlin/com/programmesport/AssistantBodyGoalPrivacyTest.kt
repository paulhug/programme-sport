package com.programmesport

import kotlin.coroutines.*
import org.junit.Assert.*
import org.junit.Test

/** Capture the real runner/tool payload boundary; no model, HTTP call or private fixture. */
class AssistantBodyGoalPrivacyTest {
    private fun immediate(block:suspend ()->Unit) {
        var result:Result<Unit>?=null
        block.startCoroutine(Continuation(EmptyCoroutineContext) {result=it})
        requireNotNull(result) {"Synthetic model calls must finish synchronously"}.getOrThrow()
    }
    private fun body(metric:String="weight",index:Int=0)=Goal("SYNTHETIC-private-body-$metric",
        "SYNTHETIC_PRIVATE_BODY_NAME_$metric",null,metric,70.251+index,
        if(metric in setOf("fat_pct","body_fat","muscle_pct","water_pct"))"%" else if(metric=="waist")"cm" else "kg",
        5.0,null,GoalStatus.ACTIVE,1,1,baseline=83.749+index)
    private val strength=Goal("SYNTHETIC-public-strength","SYNTHETIC_PUBLIC_BARBELL",null,"exercise_bench_load",123.456,"kg",
        10.0,null,GoalStatus.ACTIVE,1,1,baseline=100.456,
        exerciseTarget=ExerciseGoalSpec("bench",GoalMeasure.LOAD,Load(LoadKind.BAR_TOTAL,123.456,tare=20.0),reps=5))
    private fun world(allowed:Boolean,goals:List<Goal> = listOf(body(),strength),programs:List<GoalProgram> = emptyList()):AssistantWorld {
        val settings=AssistantTestProfile.settings.copy(assistantHealthAccess=allowed)
        val base=AssistantTestProfile.world(goals=goals,pain=emptyList(),tests=emptyList(),settings=settings)
        return base.copy(activities=emptyList(),observations=emptyList(),programs=programs,
            input=base.input.copy(activities=emptyList(),goals=goals,pain=emptyList()))
    }
    private class Capture:LocalChatBackend {
        override val modelId="SYNTHETIC_CAPTURE"
        val payloads=mutableListOf<String>()
        override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {
            payloads+=conversation.preface+"\n"+conversation.replay.joinToString()+"\n"+conversation.correction+"\n"+
                conversation.library.values.joinToString()+"\n"+message
            return ChatReply("Je peux expliquer ces notions à partir des faits disponibles.")
        }
    }
    private fun assertPrivateAbsent(payload:String) {
        assertFalse(payload,payload.contains("SYNTHETIC_PRIVATE"))
        assertFalse(payload.replace(',','.'),payload.replace(',','.').contains("83.749"))
        assertFalse(payload.replace(',','.'),payload.replace(',','.').contains("70.251"))
        assertFalse(payload,payload.contains(ContextLabels.amount(body().target!!,body().unit)))
        assertFalse(payload,payload.contains(ContextLabels.amount(body().baseline!!,body().unit)))
    }

    @Test fun nineTypedBodyMeasuresAreWithheldButBarbellKilogramsAndDomainGoalsArePreserved() {
        assertEquals(setOf("weight","fat","fat_pct","body_fat","muscle","muscle_pct","water","water_pct","waist"),AssistantModelPrivacy.BODY_GOAL_METRICS)
        val bodies=AssistantModelPrivacy.BODY_GOAL_METRICS.mapIndexed {i,metric->body(metric,i)}
        val original=world(false,bodies+strength)
        val domain=AssistantModelPrivacy.world(original)
        assertSame(original.goals,domain.goals);assertEquals(original.input.goals,domain.input.goals)
        val model=AssistantModelPrivacy.sources(domain.sources)
        assertEquals(listOf(strength),model.goals)
        assertTrue(model.goals.single().unit=="kg")
        assertFalse(AssistantModelPrivacy.goalContainsHealth(strength.copy(metric="weight")))
        assertEquals(original.input.goals,AssistantModelPrivacy.modelWorld(domain).input.goals)
    }

    @Test fun actualCurrentTurnPayloadHasNoPrivateGoalNameTargetBaselineOrLinkedHistoricalProgram()=immediate {
        val privateProgram=GoalProgram("SYNTHETIC-private-program","SYNTHETIC_PRIVATE_HISTORICAL_PROGRAM",created=1,modified=1,
            goalOrder=listOf(body().id,strength.id))
        val original=world(false,listOf(body().copy(programId=privateProgram.id),strength.copy(programId=privateProgram.id)),listOf(privateProgram))
        val capture=Capture()
        AssistantTurnRunner.run("Analyse ma récupération et mon sommeil",original,emptyList(),"synthetic-thread","Synthetic instructions",capture,true)
        assertTrue(capture.payloads.isNotEmpty())
        capture.payloads.forEach(::assertPrivateAbsent)
        assertTrue(capture.payloads.any {"SYNTHETIC_PUBLIC_BARBELL" in it && ContextLabels.amount(strength.target!!,strength.unit) in it})
        assertEquals(2,original.goals.size);assertEquals(1,original.programs.size)
    }

    @Test fun enabledConsentStillSendsExactDeclaredBodyFactsAndMarksThemPrivate()=immediate {
        val original=world(true)
        val capture=Capture()
        val outcome=AssistantTurnRunner.run("Analyse ma récupération et mon sommeil",original,emptyList(),"synthetic-thread","Synthetic instructions",capture,true)
        assertTrue(capture.payloads.any {"SYNTHETIC_PRIVATE_BODY_NAME_weight" in it && ContextLabels.amount(body().baseline!!,body().unit) in it})
        assertTrue(AssistantModelPrivacy.planContainsHealth(outcome.plan))
        val profile=AthleteContext.compose("Mes objectifs",original.sources,4000,original.now,original.zone)
        assertTrue(profile.contains(AssistantModelPrivacy.BODY_GOAL_MARKER))
    }

    @Test fun selectedBodyGoalWithoutConsentNeverCallsABackendAndNeverForwardsItsNameThroughActionLabels()=immediate {
        val original=world(false)
        val capture=Capture()
        val selection=AssistantContextSelection("goal",body().id)
        val evidence=AssistantSelectedContext.resolve(selection,original)
        assertPrivateAbsent(evidence.label+evidence.facts.joinToString()+evidence.actions.joinToString {it.label})
        val outcome=AssistantTurnRunner.run("Explique ce contexte",original,emptyList(),"synthetic-thread","Synthetic instructions",capture,true,selectedContext=selection)
        assertEquals(0,capture.payloads.size)
        assertTrue(AssistantModelPrivacy.planContainsHealth(outcome.plan))
        assertTrue(outcome.plan.actions.any {it.kind==AssistantActions.OPEN_GOAL && it.target==body().id})
        assertEquals(body(),original.goals.first())
    }

    @Test fun modelInventoryAndGoalToolsCannotRecoverBodyFactsButKeepPublicPerformanceGoals()=immediate {
        val original=world(false)
        val tools=AssistantToolbox(CapabilityContext(original,CapabilityCaller.COPILOT,"Liste mes objectifs",emptyList()))
        val inventory=tools.execute("lire_objectifs","{}")
        assertPrivateAbsent(inventory)
        assertTrue(inventory,inventory.contains("SYNTHETIC_PUBLIC_BARBELL"))
        assertFalse(inventory.contains(body().id))
        val denied=tools.execute("preparer_pause_objectif","""{"id":"${body().id}"}""")
        assertPrivateAbsent(denied)
        assertTrue(tools.actions.isEmpty())
        assertEquals(2,original.goals.size)
        assertEquals(original.goals,original.input.goals)
    }

    @Test fun oldBodyNamesAndBaselinesCannotReturnThroughReplayWhileTheCurrentVoluntaryMessageIsExact()=immediate {
        val old=AssistantTestProfile.turn("Perdre du poids : SYNTHETIC_PRIVATE_OLD_BODY_NAME","SYNTHETIC_PRIVATE_OLD_BODY_REPLY").copy(
            healthContextUsed=false,engineFacts=listOf("Contexte personnel : Objectifs enregistrés\nSYNTHETIC_PRIVATE_OLD_BODY_NAME · cible 70.251 kg · repère 83.749 kg"))
        val original=world(false,goals=listOf(strength)) // the old body goal was deleted/renamed
        val capture=Capture()
        val current="Pourquoi le ciel est-il bleu ? SYNTHETIC_VOLUNTARY_CURRENT 72.345 kg"
        AssistantTurnRunner.run(current,original,listOf(old),"synthetic-thread","Synthetic instructions",capture,true)
        assertTrue(capture.payloads.isNotEmpty())
        capture.payloads.forEach(::assertPrivateAbsent)
        assertTrue(capture.payloads.any {current in it})
        assertTrue(old.userText.contains("SYNTHETIC_PRIVATE_OLD_BODY_NAME"))
        assertTrue(old.answer.contains("SYNTHETIC_PRIVATE_OLD_BODY_REPLY"))
    }

    @Test fun excludedPrivateGoalInRelevanceHintsStaysLocalInsteadOfLeakingItsName()=immediate {
        val original=world(false)
        val capture=Capture()
        val outcome=AssistantTurnRunner.run("Explique la course, pas pour mon objectif",original,emptyList(),"synthetic-thread","Synthetic instructions",capture,true)
        capture.payloads.forEach(::assertPrivateAbsent)
        assertTrue(outcome.plan.facts.any {AssistantModelPrivacy.BODY_GOAL_MARKER in it})
        assertEquals(0,capture.payloads.size)
    }

    @Test fun freeMixedBodyProgramCannotBypassTypedBodyPrivacyThroughItsSavedPhrase()=immediate {
        val program=body().copy(id="ambition-00000000-0000-0000-0000-000000000001",metric="free",unit="",target=null,baseline=null,
            name="Perdre du poids de 83,749 kg à 70,251 kg ; courir 10 km en 50 minutes")
        val original=world(false,listOf(program,strength))
        assertTrue(AssistantModelPrivacy.goalContainsHealth(program))
        val capture=Capture()
        AssistantTurnRunner.run("Analyse ma récupération et mon sommeil",original,emptyList(),"synthetic-thread","Synthetic instructions",capture,true)
        assertTrue(capture.payloads.isNotEmpty())
        capture.payloads.forEach(::assertPrivateAbsent)
        assertEquals(program,original.goals.first())
    }
    @Test fun freeBenchKilogramsRemainPublicButMixedBodyCompositionIsPrivate()=immediate {
        val public=strength.copy(metric="free",exerciseTarget=null,name="Bench 140 kg",target=null,baseline=null)
        val mixed=public.copy(id="mixed",name="Bench 140 kg et perdre du gras / 80 kg")
        assertFalse(AssistantModelPrivacy.goalContainsHealth(public))
        assertTrue(AssistantModelPrivacy.goalContainsHealth(mixed))
        assertEquals(listOf(public),AssistantModelPrivacy.modelGoals(listOf(public,mixed),false))
        val capture=Capture()
        val current="Explique Bench 140 kg et perdre du gras / 80 kg : texte volontaire courant"
        AssistantTurnRunner.run(current,world(false,listOf(public,mixed)),emptyList(),"synthetic-thread","Synthetic instructions",capture,true)
        assertTrue(capture.payloads.isNotEmpty())
        assertTrue(capture.payloads.any {current in it})
        assertEquals(mixed.name,"Bench 140 kg et perdre du gras / 80 kg")
    }

    @Test fun oldBarbellProfileDoesNotMaskVoluntaryHistoricalUserText() {
        val old=AssistantTestProfile.turn("Bench 140 kg", "Une réponse ancienne").copy(healthContextUsed=false,
            engineFacts=listOf("Objectifs enregistrés\nBench 140 kg · cible 140 kg · repère 100 kg"))
        val replay=AssistantModelPrivacy.history(listOf(old),false,listOf(strength)).single()
        assertEquals(old.userText,replay.userText)
        assertEquals("Bench 140 kg",old.userText)
    }

    @Test fun knownBodyGoalMentionInOnlyTheOldUserMessageIsWithheldWithoutEditingJournal() {
        val old=AssistantTestProfile.turn("Explique ${body().name}","Réponse sans détail").copy(healthContextUsed=false,
            engineFacts=emptyList(),selectedContext=null)
        val replay=AssistantModelPrivacy.history(listOf(old),false,listOf(body(),strength)).single()
        assertPrivateAbsent(replay.userText+replay.answer)
        assertTrue(old.userText.contains(body().name))
        assertEquals("Réponse sans détail",old.answer)
    }

}
