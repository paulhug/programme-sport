package com.programmesport

import java.io.File
import kotlin.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** Synthetic/replayed outputs only. This reporter never labels a stub as Gemma inference. */
class LocalBrain167ReplayTest {
    private fun <T> sync(block:suspend ()->T):T {
        var result:Result<T>?=null
        block.startCoroutine(Continuation(EmptyCoroutineContext) {result=it})
        return result!!.getOrThrow()
    }
    private fun resource(name:String)=javaClass.getResourceAsStream(name)!!.bufferedReader().use {Json.parseToJsonElement(it.readText())}
    @Test fun reportIndependentAndHistoricalResponsesThroughProduction() {
        val independent=resource("/local-brain-167/independent.json").jsonArray
        val rows=buildJsonArray {
            independent.forEach { element ->
                val row=element.jsonObject
                val result=AssistantReplyGuard.review(row.getValue("raw").jsonPrimitive.content,row.getValue("grounding").jsonPrimitive.content,
                    health=row["health"]?.jsonPrimitive?.boolean ?: false)
                add(buildJsonObject {
                    row.forEach { (k,v)->put(k,v) }
                    put("actual",result.text);put("usable",result.usable)
                    put("matches",result.text==row.getValue("safe").jsonPrimitive.content)
                    put("rules",buildJsonArray {result.checks.forEach {add(it.rule)}})
                    put("removed",buildJsonArray {result.removed.forEach {item ->add(buildJsonObject {put("text",item.text);put("rule",item.rule)})}})
                })
            }
        }
        val historical=buildJsonArray {
            for(name in listOf("gemma-e2b-baseline.json","gemma-e2b-contract-v2.json","gemma-e4b-baseline.json","gemma-e4b-contract-v2.json")) {
                val corpus=resource("/$name").jsonObject
                corpus.getValue("cases").jsonArray.forEach {element ->
                    val row=element.jsonObject
                    val raw=row.getValue("answer").jsonPrimitive.content
                    val result=AssistantReplyGuard.review(raw,row.getValue("input").jsonPrimitive.content)
                    add(buildJsonObject {
                        put("recording",name);put("id",row.getValue("id"));put("raw",raw)
                        put("final",result.text);put("usable",result.usable)
                        put("rules",buildJsonArray {result.checks.forEach {add(it.rule)}})
                    put("removed",buildJsonArray {result.removed.forEach {item ->add(buildJsonObject {put("text",item.text);put("rule",item.rule)})}})
                        put("historicalTotalSeconds",row.getValue("seconds"))
                        put("notice","Historical output replay only; original prompt differs from current pipeline. No new inference or TTFT.")
                    })
                }
            }
        }
        val pipeline=buildJsonArray {
            val world=AssistantTestProfile.historyWorld()
            val previous=mutableListOf<AssistantTurn>()
            listOf("Combien de temps pour 7,5 km à 5:20/km ?","Je vise un semi-marathon et je veux progresser en tractions.",
                "Mets-le en pause.","Reformule sans changer mes objectifs.","Qu’ai-je fait récemment ?",
                "Je ne veux rien enregistrer.","Pourquoi cette séance ?").forEachIndexed {index,user ->
                var calls=0;var sent=""
                val backend=object:LocalChatBackend {
                    override val modelId="SYNTHETIC-REPLAY-NOT-GEMMA"
                    override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {
                        calls++;sent=message
                        return ChatReply("Peux-tu préciser ce que tu souhaites examiner ?")
                    }
                    override fun forget()=Unit
                }
                val start=System.nanoTime()
                val result=sync {AssistantTurnRunner.run(user,world,previous,"synthetic-167",ContentPack.assistantChatInstructions(),backend,true)}
                add(buildJsonObject {
                    put("user",user);put("backendCalls",calls);put("prompt",sent);put("final",result.answer)
                    put("topic",result.plan.topic.name);put("engine",result.report.engine.name);put("fallback",result.report.reason.name)
                    put("grounding",buildJsonArray {result.plan.facts.forEach {add(it)}})
                    put("proposedIntents",result.plan.proposal.intents.size)
                    put("hostHarnessMs",(System.nanoTime()-start)/1_000_000);put("inferenceMeasured",false)
                })
                previous+=AssistantTurn("synthetic-$index","synthetic-167",world.now+index,user,result.answer,"synthetic",
                    engineReport=result.report,engineFacts=result.plan.facts,actions=result.plan.actions)
            }
        }
        assertEquals(12,rows.size);assertEquals(60,historical.size);assertEquals(7,pipeline.size)
        val out=File("build/reports/local-brain-167").apply {mkdirs()}
        File(out,"replay.json").writeText(Json {prettyPrint=true}.encodeToString(JsonObject.serializer(),buildJsonObject {
            put("kind","synthetic + historical replay, NOT new Gemma inference")
            put("independent",rows);put("historical",historical);put("pipeline",pipeline)
        }))
    }
}
