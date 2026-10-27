package com.programmesport

import kotlin.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class CapabilityCatalogTest {
    private val world get()=AssistantTestProfile.world().copy(
        goals=listOf(AssistantTestProfile.goal.copy(id="mountain",name="Montagne")),
        programs=listOf(GoalProgram("program-mountain","Préparation montagne",created=1,modified=2)))
    private fun context(text:String="",source:CapabilityCaller=CapabilityCaller.INTERFACE,w:AssistantWorld=world)=CapabilityContext(w,source,text)
    private fun encoded(id:String,vararg args:Pair<String,String>)=buildJsonObject {
        put("tools",buildJsonArray {add(buildJsonObject {put("name",id);put("arguments",buildJsonObject {args.forEach {(k,v)->put(k,v)}})})})
    }.toString()
    private fun <T> sync(block:suspend ()->T):T {
        var result:Result<T>?=null;block.startCoroutine(Continuation(EmptyCoroutineContext){result=it});return result!!.getOrThrow()
    }
    @Test fun sameTypedContractExecutesUiAndClosedModelSelections() {
        val pairs=listOf(CapabilityRequest.Goals to encoded("read_goals"),CapabilityRequest.Programs to encoded("read_programs"),
            CapabilityRequest.Calculate("Combien de temps pour 7,5 km à 5:20/km ?") to encoded("calculate_pace","question" to "Combien de temps pour 7,5 km à 5:20/km ?"),
            CapabilityRequest.History("Ai-je déjà couru ?") to encoded("read_history","query" to "Ai-je déjà couru ?"),
            CapabilityRequest.Navigate("goal","mountain") to encoded("navigate","kind" to "goal","id" to "mountain"),
            CapabilityRequest.PauseGoal("mountain") to encoded("pause_goal","id" to "mountain"))
        pairs.forEach {(request,json)->
            val text=when(request) { is CapabilityRequest.Calculate->request.question;is CapabilityRequest.Navigate->"Ouvre l’objectif Montagne";is CapabilityRequest.PauseGoal->"Mets en pause l’objectif Montagne";else->"" }
            val ui=CapabilityCatalog.execute(request,context())
            val ai=CapabilityCatalog.fromModel(json,context(text))
            assertTrue("${ui.capability}: ${ui.message}",ui.succeeded);assertTrue("${ai.capability}: ${ai.message}",ai.succeeded)
            assertEquals(ui.value,ai.value);assertEquals(ui.provenance,ai.provenance)
        }
        val calc=CapabilityCatalog.execute(CapabilityRequest.Calculate("Combien de temps pour 7,5 km à 5:20/km ?"),context()).value as CapabilityValue.Calculation
        assertEquals(7500.0,calc.answer.distanceM!!,0.0);assertEquals(2400.0,calc.answer.durationSeconds!!,0.0)
        assertEquals(320.0,calc.answer.paceSecondsPerKm!!,0.0)
    }
    @Test fun undeclaredOperationsAuthorityAndInvalidShapesNeverExecute() {
        val invalid=listOf(encoded("delete"),encoded("record_measurement","metric" to "weight"),
            encoded("read_goals","consent" to "true"),encoded("read_goals","operation" to "WRITE_LOCAL"),
            encoded("navigate","kind" to "arbitrary_code"),encoded("navigate","kind" to "goal"),
            encoded("read_history"),"{\"tools\":[]}","{\"tools\":[{\"name\":\"read_goals\",\"arguments\":{}}],\"approve\":true}",
            "{\"tools\":[{\"name\":\"read_history\",\"arguments\":{\"query\":23}}]}",
            "{\"tools\":[{\"name\":\"read_goals\",\"arguments\":{}}],\"answer\":\"99 km enregistrés\"}",
            encoded("calculate_pace","question" to "Combien de temps pour 15 km à 4:33/km ?"))
        invalid.forEach {raw->val r=CapabilityCatalog.fromModel(raw,context("Bonjour"));assertNotNull(raw,r.error);assertNull(r.value);assertNull(r.provenance)}
    }
    @Test fun consentCannotBeGrantedByModelAndRevocationIsRechecked() {
        val allowed=world.copy(settings=world.settings.copy(assistantHealthAccess=true))
        val denied=allowed.copy(settings=allowed.settings.copy(assistantHealthAccess=false))
        for(source in CapabilityCaller.entries) {
            val a=CapabilityCatalog.execute(CapabilityRequest.History("Mon sommeil ces derniers mois"),context(source=source,w=allowed))
            assertTrue(a.succeeded);assertTrue(a.provenance!!.entities.any {it.startsWith("observation:")})
            val d=CapabilityCatalog.execute(CapabilityRequest.History("Mon sommeil ces derniers mois"),context(source=source,w=denied))
            assertEquals(CapabilityError.CONSENT_REQUIRED,d.error);assertNull(d.value);assertNull(d.provenance)
        }
        val forged=CapabilityCatalog.fromModel(encoded("read_history","query" to "Mon sommeil","assistantHealthAccess" to "true"),context(w=denied))
        assertEquals(CapabilityError.INVALID_ARGUMENTS,forged.error)
        val sport=CapabilityCatalog.execute(CapabilityRequest.History("Ai-je déjà couru ?"),context(w=denied))
        assertTrue(sport.succeeded);assertFalse(sport.message.contains("sommeil"));assertFalse(sport.provenance!!.entities.any {it.startsWith("observation:")})
    }
    @Test fun noGuessedTargetNoStaleTargetAndNoImplicitApproval() {
        val guess=CapabilityCatalog.fromModel(encoded("pause_goal","id" to "mountain"),context("Bonjour"))
        assertEquals(CapabilityError.AMBIGUOUS,guess.error)
        val absent=CapabilityCatalog.execute(CapabilityRequest.Navigate("goal","mountain"),context(w=world.copy(goals=emptyList())))
        assertEquals(CapabilityError.NOT_FOUND,absent.error)
        val before=world
        val draft=CapabilityCatalog.execute(CapabilityRequest.PauseGoal("mountain"),context(w=before))
        assertTrue(draft.succeeded);assertEquals(GoalStatus.ACTIVE,before.goals.single().status)
        assertEquals(GoalStatus.PAUSED,((draft.value as CapabilityValue.Draft).proposal.intents.single() as AssistantIntent.GoalIdUpdate).status)
        assertTrue(draft.message.contains("avant validation"))
        val paused=before.copy(goals=before.goals.map {it.copy(status=GoalStatus.PAUSED)})
        assertEquals(CapabilityError.UNAVAILABLE,CapabilityCatalog.execute(CapabilityRequest.PauseGoal("mountain"),context(w=paused)).error)
    }
    @Test fun deterministicRequestsUseRunnerAndNeverWaitForGemma()=sync {
        val backend=object:LocalChatBackend {override val modelId="must-not-run"
            override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply=error("Unexpected inference")}
        val cases=mapOf("Quels sont mes objectifs ?" to "read_goals","Quels sont mes programmes ?" to "read_programs",
            "Combien de temps pour 7,5 km à 5:20/km ?" to "calculate_pace","Ai-je déjà couru ?" to "read_history",
            "Ouvre l’objectif Montagne" to "navigate","Mets en pause Montagne" to "pause_goal")
        for((question,id) in cases) {
            val result=AssistantTurnRunner.run(question,world,emptyList(),"synthetic","",backend,true)
            assertEquals(question,id,result.plan.capability?.capability);assertTrue(result.plan.capability!!.succeeded)
            assertEquals(AssistantEngine.DETERMINISTIC,result.report.engine)
            assertNotNull(result.plan.capability!!.provenance)
        }
    }
    @Test fun realRunnerConsumesOnlyClosedSelectionAndNeverStreamsToolText()=sync {
        val chunks=mutableListOf<String>()
        var prompt=""
        val backend=object:LocalChatBackend {override val modelId="synthetic-selection"
            override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {
                prompt=message;val raw=encoded("read_goals");onChunk(raw);return ChatReply(raw)
            }}
        val result=AssistantTurnRunner.run("Consulte le registre de mes ambitions.",world,emptyList(),"synthetic","",backend,true,onChunk=chunks::add)
        assertTrue(prompt.contains("read_goals"));assertTrue(chunks.isEmpty())
        assertEquals("read_goals",result.plan.capability?.capability)
        assertEquals(world.goals,(result.plan.capability!!.value as CapabilityValue.Goals).rows)
        assertFalse(result.answer.contains("\"tools\""));assertTrue(result.plan.proposal.intents.isEmpty())
    }
    @Test fun interruptedSelectionDoesNotProduceDestinationOrDraft()=sync {
        val backend=object:LocalChatBackend {override val modelId="synthetic-stop"
            override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit)=ChatReply(encoded("read_goals"),stopped=true)}
        val result=AssistantTurnRunner.run("Consulte le registre de mes ambitions.",world,emptyList(),"synthetic","",backend,true)
        assertTrue(result.stopped);assertNull(result.plan.capability);assertNull(result.plan.navigation)
        assertTrue(result.plan.proposal.intents.isEmpty())
    }
    @Test fun ambiguousCrossFamilyReferenceDoesNotNavigate() {
        val result=AssistantTurnPlanner.plan("Ouvre Montagne",world)
        assertEquals(CapabilityError.AMBIGUOUS,result.capability?.error);assertNull(result.navigation)
    }

    @Test fun currentRecommendationContainsOnlyInvocableCapabilities() {
        val scene=CopilotRecommendations.current(world)
        assertTrue(scene.text.isNotBlank());assertEquals(world.now,scene.observedAt)
        assertNotNull(scene.current)
        (listOfNotNull(scene.current)+scene.alternatives).forEach {assertTrue(CapabilityCatalog.execute(it,context()).succeeded)}
    }
    @Test fun oversizedSelectionContextFailsExplicitlyWithoutCallingModel()=sync {
        val backend=object:LocalChatBackend {override val modelId="must-not-run"
            override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply=error("Unexpected inference")}
        val result=AssistantTurnRunner.run("z".repeat(3990),world,emptyList(),"synthetic","",backend,true)
        assertEquals(AssistantFallbackReason.CONTEXT_TOO_SMALL,result.report.reason)
        assertNull(result.plan.capability);assertTrue(result.plan.proposal.intents.isEmpty())
    }

    @Test fun deterministicBatchKeepsExactResultsWithoutInference() {
        val context=context();val request=CapabilityRequest.Calculate("Combien de temps pour 7,5 km à 5:20/km ?")
        val started=System.nanoTime()
        repeat(200) {assertEquals(2400.0,(CapabilityCatalog.execute(request,context).value as CapabilityValue.Calculation).answer.durationSeconds!!,0.0)}
        val millis=(System.nanoTime()-started)/1_000_000.0
        val report=java.io.File("build/reports/capability-168/batch.json");report.parentFile.mkdirs()
        report.writeText("""{"kind":"host JVM deterministic batch, not Gemma or Galaxy","operations":200,"totalMs":$millis,"modelCalls":0}""")
    }

    @Test fun historicalMeasuresNeverAverageDifferentUnits() {
        val w=world.copy(settings=world.settings.copy(assistantHealthAccess=true),observations=listOf(
            Observation("kg","weight",70.0,"kg",world.now-100,"UTC",Source(Origin.MANUAL,"fixture",at=world.now)),
            Observation("lb","weight",154.0,"lb",world.now-100,"UTC",Source(Origin.MANUAL,"fixture",at=world.now))))
        val result=CapabilityCatalog.execute(CapabilityRequest.History("Mon poids ce mois"),context(w=w))
        assertTrue(result.succeeded);assertTrue(result.message.contains("70 kg"));assertTrue(result.message.contains("154 lb"))
        assertFalse(result.message.contains("112"))
    }
}
