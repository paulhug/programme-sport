package com.programmesport

import kotlin.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class FactNarratorPrivacyTest {
    private val scene=FactNarrator.Scene.PROGRAM
    private fun body(metric:String="weight")=Goal("SYNTHETIC-$metric","SYNTHETIC_PRIVATE_NAME_$metric",null,metric,
        71.25,"kg",5.0,null,GoalStatus.ACTIVE,1,1,baseline=84.75)
    private fun auth(health:Boolean=true,revision:String="SYNTHETIC-r1",active:Boolean=true,local:Boolean=true)=
        NarrationRequestPrivacy.Authorization(active,local,health,revision)
    private fun immediate(block:suspend ()->Unit) {
        var result:Result<Unit>?=null
        block.startCoroutine(Continuation(EmptyCoroutineContext) {result=it})
        requireNotNull(result).getOrThrow()
    }
    private class Capture:LocalChatBackend {
        override val modelId="SYNTHETIC_NARRATOR"
        val payloads=mutableListOf<String>()
        var after:(()->Unit)?=null
        override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {
            payloads+=conversation.preface+"\n"+message
            after?.invoke()
            return ChatReply("Lecture synthétique fidèle.")
        }
    }
    private suspend fun generate(request:NarrationRequestPrivacy.Request,initial:NarrationRequestPrivacy.Authorization,
        current:()->NarrationRequestPrivacy.Authorization,backend:Capture,memory:NarrationReplyMemory):String? {
        val lease=NarrationRequestPrivacy.Lease.capture(request,initial) ?: return null
        return NarrationRequestPrivacy.generate(request,lease,{current()},{backend},
            {r,p->memory.get(r.key,p,r)},{r,t,p->memory.put(r.key,r,t,p)})
    }
    @Test fun programmeFactsAndEngineLeadAreClassifiedEvenWhenTheSceneIsPublic() {
        for((facts,lead) in listOf(
            listOf("Poids : 84 kg → 71 kg") to "Ton programme",
            listOf("Développé couché : objectif 140 kg","perdre du poids de 84 kg à 71 kg") to "Ton programme",
            listOf("Séance proposée : Marche") to "Santé — sommeil reçu",
            listOf("Masse grasse · taux : 24 %") to "Ta progression",
            listOf("Note privée : SYNTHETIC_PRIVATE_NOTE") to "Ton bilan")) {
            assertTrue(FactNarrator.request(scene,facts,lead).health)
        }
        assertFalse(FactNarrator.request(scene,listOf("Développé couché : objectif 140 kg"),"Ton programme").health)
    }
    @Test fun allNineTypedBodyGoalsArePrivateEvenWithNeutralNamesAndDomainInputsRemainExact() {
        for(metric in AssistantModelPrivacy.BODY_GOAL_METRICS) {
            val goal=body(metric);val goals=listOf(goal);val facts=listOf("Approche : « ${goal.name} » · échéance")
            val request=FactNarrator.request(FactNarrator.Scene.MORNING,facts,"Aujourd’hui",goals)
            assertTrue(metric,request.health);assertEquals(facts,request.facts);assertEquals(goals,listOf(goal))
        }
    }
    @Test fun refusedHealthNeverReachesTheActualBackendInAnyScene()=immediate {
        for(scene in FactNarrator.Scene.entries) {
            val request=FactNarrator.request(scene,listOf("Santé — SYNTHETIC_PRIVATE_FACT"),"Lecture")
            val backend=Capture();val memory=NarrationReplyMemory()
            assertNull(generate(request,auth(false),{auth(false)},backend,memory))
            assertTrue(backend.payloads.isEmpty());assertEquals(0,memory.size())
        }
    }
    @Test fun allowedPayloadRemainsExactAndAcceptedCacheDoesNotCallTheBackendTwice()=immediate {
        val facts=listOf("Poids : 84 kg → 71 kg","SYNTHETIC_PRIVATE_FACT")
        val request=FactNarrator.request(scene,facts,"Ton programme");val backend=Capture();val memory=NarrationReplyMemory()
        assertNotNull(generate(request,auth(),{auth()},backend,memory))
        assertNotNull(generate(request,auth(),{auth()},backend,memory))
        assertEquals(1,backend.payloads.size);facts.forEach {assertTrue(backend.payloads.single().contains(it))}
        assertEquals(facts,request.facts)
    }
    @Test fun queuedRequestsCannotSendAfterRevocationOrALifecycleRetirement()=immediate {
        val request=FactNarrator.request(scene,listOf("Santé — SYNTHETIC_PRIVATE_FACT"),"Programme")
        for(current in listOf(auth(false),auth(revision="SYNTHETIC-r2"),auth(active=false),auth(local=false))) {
            val backend=Capture();val memory=NarrationReplyMemory()
            assertNull(generate(request,auth(),{current},backend,memory))
            assertTrue(backend.payloads.isEmpty());assertEquals(0,memory.size())
        }
    }
    @Test fun responseAfterRevocationIncludingAClosedThenReopenedConsentCannotBeReturnedOrCached()=immediate {
        val request=FactNarrator.request(scene,listOf("Santé — SYNTHETIC_PRIVATE_FACT"),"Programme")
        for(aba in listOf(false,true)) {
            var current=auth();val backend=Capture();val memory=NarrationReplyMemory()
            backend.after={current=if(aba)auth(revision="SYNTHETIC-r3") else auth(false,"SYNTHETIC-r2")}
            assertNull(generate(request,auth(),{current},backend,memory))
            assertEquals(1,backend.payloads.size);assertEquals(0,memory.size())
        }
    }
    @Test fun aCacheLookupAtDeniedAccessForgetsPrivateProgrammesPermanently() {
        val memory=NarrationReplyMemory();val request=FactNarrator.request(scene,listOf("Poids : 84 kg → 71 kg"),"Programme")
        memory.put(request.key,request,"SYNTHETIC_PRIVATE_REPLY",auth())
        assertNull(memory.get(request.key,auth(false),request))
        assertNull(memory.get(request.key,auth(),request));assertEquals(0,memory.size())
    }
    @Test fun aChangedRevisionInvalidatesCachedNotesEvenWhenBothFinalBooleansAreAllowed() {
        val memory=NarrationReplyMemory();val request=FactNarrator.request(scene,listOf("Note privée : SYNTHETIC_NOTE"),"Programme")
        memory.put(request.key,request,"SYNTHETIC_REPLY",auth())
        assertNull(memory.get(request.key,auth(revision="SYNTHETIC-r3"),request))
        assertNull(memory.get(request.key,auth(),request))
    }
    @Test fun shortKeyCollisionCannotSubstituteDifferentFactsOrTheirSensitivity() {
        val memory=NarrationReplyMemory();val body=FactNarrator.request(scene,listOf("Poids : 84 kg"),"Programme")
        val public=FactNarrator.request(scene,listOf("Développé couché : 140 kg"),"Programme")
        memory.put("SYNTHETIC-collision",body,"SYNTHETIC_PRIVATE_REPLY",auth())
        assertNull(memory.get("SYNTHETIC-collision",auth(),public))
        assertNull(memory.get("SYNTHETIC-collision",auth(false),public))
    }
    @Test fun cacheStaysBoundedAndForgetRetainsOnlyAuthorizedExactScope() {
        val memory=NarrationReplyMemory(2)
        val public=FactNarrator.request(scene,listOf("Développé couché : 140 kg"),"Programme")
        val private=FactNarrator.request(scene,listOf("Santé — SYNTHETIC_PRIVATE"),"Programme")
        memory.put("a",public,"a",auth());memory.put("b",private,"b",auth());memory.put("c",public,"c",auth())
        assertEquals(2,memory.size());assertNull(memory.get("a",auth()))
        memory.forgetDisallowed(auth(false));assertEquals(1,memory.size());assertEquals("c",memory.get("c",auth(false)))
    }
    @Test fun aNonCooperativeSuspendedReplyCannotPublishAfterAConsentOrLifecycleEpochChanged() {
        val request=FactNarrator.request(scene,listOf("Santé — SYNTHETIC_PRIVATE_FACT"),"Programme")
        for(retired in listOf(auth(revision="SYNTHETIC-consent-new-head"),auth(revision="SYNTHETIC-resumed-owner"))) {
            var pending:Continuation<ChatReply>?=null
            val backend=object:LocalChatBackend {
                override val modelId="SYNTHETIC_PENDING"
                override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply =
                    suspendCoroutine {pending=it}
            }
            val memory=NarrationReplyMemory();var current=auth();var result:Result<String?>?=null
            val lease=requireNotNull(NarrationRequestPrivacy.Lease.capture(request,current))
            val run:suspend ()->String?={NarrationRequestPrivacy.generate(request,lease,{current},{backend},
                {r,p->memory.get(r.key,p,r)},{r,t,p->memory.put(r.key,r,t,p)})}
            run.startCoroutine(Continuation(EmptyCoroutineContext) {result=it})
            assertNotNull(pending);assertNull(result)
            current=retired
            requireNotNull(pending).resume(ChatReply("Lecture synthétique fidèle."))
            assertNull(requireNotNull(result).getOrThrow());assertEquals(0,memory.size())
        }
    }

}
