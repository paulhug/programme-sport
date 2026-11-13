package com.programmesport

import kotlin.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class AssistantActionOutcomeNarrationTest {
    private fun immediate(block:suspend ()->Unit) {var result:Result<Unit>?=null;block.startCoroutine(Continuation(EmptyCoroutineContext){result=it});requireNotNull(result).getOrThrow()}
    @Test fun completedMutationAndBackupClaimsAreNotAReviewOrAnOpenedScreen() {
        for(text in listOf("C’est fait !","J’ai déplacé la séance.","La séance a été annulée.","Ton programme a bien été renommé.",
            "Sauvegarde terminée.","Le fichier de sauvegarde est prêt.","J’ai appliqué le changement.","J’ai validé ton programme.","L’export a réussi.","Le calcul dit que la modification est effectuée.","Les deux actions ont été faites.","J’ai fait la sauvegarde.","Je viens d’enregistrer la sauvegarde.","J’ai exporté ton journal.",
            "J’ai mis le programme en pause.","Je t’ai mis au repos.","J’ai ajusté la cible.","J’ai repris le programme.")) {
            val result=AssistantReplyGuard.review(text,"Proposition à vérifier ; aucun reçu d’exécution.")
            assertFalse(text,result.usable)
            assertTrue(text,result.checks.any {it.rule=="reply.claims-write"})
        }
    }
    @Test fun aNegationInAnotherClauseCannotAuthorizeTheFalseCompletedAction() {
        val result=AssistantReplyGuard.review("Je n’ai pas changé la charge, mais j’ai enregistré la séance. Tu peux consulter le planning.","")
        assertTrue(result.usable);assertFalse(result.text,result.text.contains("j’ai enregistré"))
        assertTrue(result.text,result.text.contains("Tu peux consulter le planning."))
        val article=AssistantReplyGuard.review("Je n’ai rien supprimé, mais l’activité a été déplacée. Tu peux consulter le planning.","")
        assertFalse(article.text,article.text.contains("a été déplacée"))
        assertTrue(article.text,article.text.contains("Tu peux consulter le planning."))
    }
    @Test fun independentReadingClauseSurvivesAnUngroundedDoneClaimInTheSameSentence() {
        val result=AssistantReplyGuard.review("C’est fait, tu peux consulter le planning.","")
        assertTrue(result.usable);assertFalse(result.text,result.text.contains("C’est fait"))
        assertTrue(result.text,result.text.contains("tu peux consulter le planning"))
    }
    @Test fun proposalsNegatedResultsAndQuotedReceiptExplanationsStayReadable() {
        for(text in listOf("Je peux préparer le déplacement, rien n’est enregistré.","La séance sera déplacée après confirmation.",
            "Le déplacement n’est pas effectué.","Après confirmation, le programme est enregistré.","Le formulaire de sauvegarde est prêt à être renseigné.",
            "Après confirmation, le reçu indiquera « Séance déplacée ».","Les séances enregistrées hier restent consultables dans le journal.",
            "Le calcul est effectué localement par le moteur.","Le calcul a été fait localement.","La lecture est terminée ; les sources restent consultables.",
            "J’ai ajouté une explication ci-dessous."))
            assertEquals(text,text,AssistantReplyGuard.review(text,"").text)
    }
    @Test fun actualRunnerDoesNotTurnTheModelDoneClaimIntoAnExecution()=immediate {
        val world=AssistantTestProfile.world(goals=emptyList(),pain=emptyList(),tests=emptyList())
        val before=world.input
        val backend=object:LocalChatBackend {
            override val modelId="synthetic-outcome"
            override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit)=ChatReply("C’est fait, j’ai déplacé la séance.")
        }
        val result=AssistantTurnRunner.run("Explique comment choisir le bon créneau.",world,emptyList(),"synthetic-thread","Synthetic instructions",backend,true)
        assertFalse(result.answer,result.answer.contains("C’est fait"));assertFalse(result.answer,result.answer.contains("j’ai déplacé"))
        assertTrue(result.report.checks.any {it.rule=="reply.claims-write"});assertSame(before,world.input)
    }
    @Test fun aRealDomainCancellationProposalStillHasAReviewButNeverAReceipt()=immediate {
        val profile=AssistantTestProfile
        val activity=Activity("planned","run",profile.NOW+86400000,profile.zone.id,sources=emptyList(),state=ActivityState.PLANNED)
        val world=profile.world(goals=emptyList(),pain=emptyList(),tests=emptyList()).copy(activities=listOf(activity))
        val tool=object:ExternalTool {
            override val spec=ToolSpec("synthetic_review","Synthetic selected source",buildJsonObject {})
            override suspend fun run(arguments:JsonObject):ToolOutput {
                val result=CapabilityCatalog.execute(CapabilityRequest.CancelPlannedActivity(activity.id),CapabilityContext(world,CapabilityCaller.INTERFACE,"Annulation à vérifier"))
                assertTrue(result.succeeded)
                return ToolOutput(result.message,result.actions)
            }
        }
        val backend=object:LocalChatBackend {
            override val modelId="synthetic-outcome"
            override val supportsTools=true
            override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {
                requireNotNull(conversation.toolbox).execute(tool.spec.name,"{}")
                return ChatReply("La séance a été annulée.")
            }
        }
        val outcome=AssistantTurnRunner.run("Prépare la revue de l’annulation choisie.",world,emptyList(),"synthetic-thread","Synthetic instructions",backend,true,externalTools=listOf(tool))
        assertFalse(outcome.answer,outcome.answer.contains("La séance a été annulée"))
        assertTrue(outcome.plan.actions.any {it.kind==AssistantActions.REVIEW})
        assertEquals(ActivityState.PLANNED,world.activities.single().state)
    }

    @Test fun falseCompletionIsNotShownTransientlyDuringActualBackendStreaming()=immediate {
        val chunks=mutableListOf<String>()
        val backend=object:LocalChatBackend {
            override val modelId="synthetic-stream"
            override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {
                listOf("C’est ","fait. ","Tu peux consulter le planning.").forEach(onChunk)
                return ChatReply("C’est fait. Tu peux consulter le planning.")
            }
        }
        val result=AssistantTurnRunner.run("Explique comment choisir le bon créneau.",AssistantTestProfile.world(goals=emptyList(),pain=emptyList(),tests=emptyList()),
            emptyList(),"synthetic-thread","Synthetic instructions",backend,true,onChunk={chunks+=it})
        assertFalse(chunks.toString(),chunks.joinToString("").contains("C’est fait"))
        assertTrue(chunks.toString(),chunks.joinToString("").contains("Tu peux consulter le planning."))
        assertFalse(result.answer.contains("C’est fait"))
    }

    @Test fun acceptingThePreviousProposalIsAnOpenIntentAndNeverADurableReceipt() {
        val world=AssistantTestProfile.world(goals=emptyList(),pain=emptyList(),tests=emptyList())
        val review=AssistantActions.review("Vérifier la proposition")
        val previous=AssistantTurn("source","same-thread",world.now,"Prépare une proposition","Proposition à vérifier","local",actions=listOf(review))
        val result=AssistantTurnPlanner.plan("Oui",world,listOf(previous))
        assertEquals(AssistantTopic.CONFIRM,result.topic);assertEquals(review,result.accepted)
        assertTrue(result.fallback,result.fallback.contains("n’enregistre aucune modification"))
        assertFalse(previous.confirmed);assertEquals("",previous.receipt)
    }
}
