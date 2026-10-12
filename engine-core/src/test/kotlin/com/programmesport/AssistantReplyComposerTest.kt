package com.programmesport

import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

/**
 * Non-regression for point 4 of the Galaxy report: the thread showed
 * "0 modification(s) proposée(s), sans enregistrement automatique" instead of an answer, and
 * the greeting appeared twice.
 */
class AssistantReplyComposerTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val now = 1_800_000_000_000L

    private fun interpretationOf(text: String) =
        AssistantInterpretation(AssistantIntake.parse(text, now, zone))

    @Test fun `the reply is a sentence, never the technical counter`() {
        val reply = AssistantReplyComposer.reply(interpretationOf("je veux un programme pour courir 23 km en 1 h 45"))
        assertFalse("this was the 0.33 bubble text", reply.contains("modification(s) proposée(s)"))
        assertTrue(reply.contains("23 km"))
        assertTrue(reply.contains("1 h 45"))
        assertTrue("the pace belongs in the answer itself", reply.contains("4:34/km"))
        assertTrue(reply.contains("feuille de route"))
    }

    @Test fun `the receipt keeps the technical wording, separately`() {
        val interpretation = interpretationOf("je veux un programme pour courir 23 km en 1 h 45")
        val receipt = AssistantReplyComposer.receipt(interpretation, 0, false)
        assertTrue(receipt.contains("1 modification(s) proposée(s)"))
        assertNotEquals(receipt, AssistantReplyComposer.reply(interpretation))
    }

    @Test fun `a greeting is emitted once and is not repeated by the composer`() {
        val greeting = AssistantIntake.greetingResponse("bonjour")
        val interpretation = AssistantInterpretation(
            AssistantProposal("bonjour", emptyList(), emptyList()),
            questions = listOf(greeting),
            explanation = greeting,
        )
        val reply = AssistantReplyComposer.reply(interpretation, greeting = greeting)
        assertEquals(greeting, reply)
        // The bubble renders the reply; questions must no longer repeat it underneath.
        assertEquals(1, listOf(reply).count { it == greeting })
    }

    @Test fun `model prose is preferred when it is a real sentence`() {
        val interpretation = AssistantInterpretation(
            AssistantProposal("x", emptyList(), emptyList()),
            explanation = "J'ai noté votre douleur au genou et adapté la séance du jour.",
        )
        assertEquals(
            "J'ai noté votre douleur au genou et adapté la séance du jour.",
            AssistantReplyComposer.reply(interpretation),
        )
    }

    @Test fun `a fallback notice is never used as the answer`() {
        val interpretation = AssistantInterpretation(
            AssistantIntake.parse("j'ai couru 8 km hier", now, zone),
            explanation = "Compréhension déterministe utilisée (modèle local indisponible ou différé).",
        )
        val reply = AssistantReplyComposer.reply(interpretation)
        assertFalse(reply.startsWith("Compréhension déterministe"))
        assertTrue(reply.contains("course"))
        assertTrue(reply.contains("8 km"))
    }

    @Test fun `an unmet requirement is explained in the answer instead of leaving a blank`() {
        val reply = AssistantReplyComposer.reply(interpretationOf("je veux un programme pour courir 23 km"))
        assertTrue(reply.contains("Temps cible non précisé"))
        assertTrue(reply.contains("Rien n'est enregistré"))
    }

    @Test fun `nothing understood still produces a usable sentence`() {
        val reply = AssistantReplyComposer.reply(interpretationOf("xyzzy"))
        assertTrue(reply.contains("ton texte est conservé") || reply.contains("Reformule"))
    }

    /** Reported after 0.34: the primary bubble kept saying "rien n'est enregistré" after the
     *  user had confirmed, while the receipt underneath, updated separately, already said the
     *  opposite — both shown about the same turn. */
    @Test fun `confirming swaps the awaiting-confirmation clause, not the whole answer`() {
        val answer = AssistantReplyComposer.reply(interpretationOf("je veux un programme pour courir 23 km en 1 h 45"))
        assertTrue(answer.endsWith(AssistantReplyComposer.AWAITING_CONFIRMATION))
        val confirmed = AssistantReplyComposer.confirmed(answer)
        assertFalse("the contradiction: must no longer claim nothing is saved", confirmed.contains("Rien n'est enregistré"))
        assertTrue("what was understood must survive the swap", confirmed.contains("23 km"))
        assertTrue(confirmed.contains("4:34/km"))
        assertTrue(confirmed.endsWith("C'est enregistré dans le journal local."))
    }

    @Test fun `confirming an answer with no awaiting clause leaves it untouched`() {
        // Nothing was understood: `describe` returns early without appending any closing clause.
        val reply = AssistantReplyComposer.reply(interpretationOf("xyzzy"))
        assertEquals(reply, AssistantReplyComposer.confirmed(reply))
    }
}

/** Point 1: the thread must say which engine answered, and why, in a checkable way. */
class AssistantEngineDiagnosisTest {
    @Test fun `every refusal maps to a distinct, named reason`() {
        val reasons = AssistantFallbackReason.entries
        assertEquals(reasons.size, reasons.map { AssistantEngineDiagnosis.label(it) }.distinct().size)
        assertTrue(reasons.all { AssistantEngineDiagnosis.explanation(it).isNotBlank() })
    }

    @Test fun `a typed unavailability keeps its reason instead of becoming UNKNOWN`() {
        val error = LocalInferenceUnavailable(AssistantFallbackReason.SYSTEM_MEMORY_LOW, "pas assez de mémoire")
        assertEquals(AssistantFallbackReason.SYSTEM_MEMORY_LOW, AssistantEngineDiagnosis.classify(error))
    }

    @Test fun `a rejected model answer is not reported as an engine failure`() {
        assertEquals(
            AssistantFallbackReason.MODEL_OUTPUT_REJECTED,
            AssistantEngineDiagnosis.classify(IllegalArgumentException("bad json")),
        )
    }

    @Test fun `the badge distinguishes the local model from the deterministic fallback`() {
        val local = AssistantEngineReport(AssistantEngine.LOCAL_MODEL, "gemma4-e4b", AssistantFallbackReason.NONE, latencyMs = 4200)
        // Le badge nomme le modele qui a repondu, depuis le catalogue : ecrit en dur, il
        // aurait affiche « Gemma » sous une reponse produite par un autre modele, alors que ce
        // badge existe pour qu'une recette puisse verifier QUI a repondu.
        assertTrue(AssistantEngineDiagnosis.badge(local).startsWith(LocalModels.default.title))
        assertTrue(AssistantEngineDiagnosis.badge(local).contains("local"))
        val lighter = local.copy(modelId = LocalModels.GEMMA_E2B.id)
        assertTrue(AssistantEngineDiagnosis.badge(lighter).startsWith(LocalModels.GEMMA_E2B.title))
        assertTrue(AssistantEngineDiagnosis.badge(local).contains("4,2 s"))

        val fallback = AssistantEngineReport(AssistantEngine.DETERMINISTIC, "gemma4-e4b", AssistantFallbackReason.SYSTEM_MEMORY_LOW)
        assertTrue(AssistantEngineDiagnosis.badge(fallback).contains("Repli déterministe"))
        assertTrue(AssistantEngineDiagnosis.badge(fallback).contains("mémoire insuffisante"))
    }

    @Test fun `a turn stores its report and still decodes turns written before this field existed`() {
        val old = """{"id":"t","conversation":"c","at":1,"userText":"u","answer":"a","model":"m"}"""
        val turn = Codec.json.decodeFromString<AssistantTurn>(old)
        assertEquals(AssistantEngine.DETERMINISTIC, turn.engineReport.engine)
        assertEquals("", turn.receipt)
    }
}

/**
 * « Un repli déterministe ne doit plus être présenté comme un Assistant conversationnel. »
 *
 * La phrase rendue jusqu'ici renvoyait la personne à sa formulation — « Reformulez » — alors
 * que la cause était connue et ailleurs : aucun modèle installé, ou IA locale désactivée.
 * Reformuler ne change rien, et le laisser croire fait perdre du temps sur la seule chose qui
 * ne peut pas être corrigée depuis la barre de saisie.
 */
class AssistantWithoutModelTest {

    private fun nothingUnderstood() = AssistantInterpretation(
        AssistantProposal("une phrase que le moteur ne sait pas lire", emptyList(),
            listOf(AssistantIntake.NOTHING_RECOGNISED)),
    )

    private fun understood() = AssistantInterpretation(
        AssistantProposal(
            "j'ai mal à l'épaule",
            listOf(AssistantIntent.PainReport("epaule", "gauche", null, System.currentTimeMillis())),
            emptyList(),
        ),
    )

    @Test fun `sans modele installe, la cause est nommee et l'action aussi`() {
        val sentence = AssistantReplyComposer.withoutModel(
            nothingUnderstood(), AssistantFallbackReason.MODEL_NOT_INSTALLED)
        assertTrue("la cause doit être nommée : $sentence", sentence.contains("n'est pas installé"))
        assertTrue("et l'action aussi : $sentence", sentence.contains("Paramètres → Assistant / IA"))
        assertTrue(
            "ne pas renvoyer à la formulation quand ce n'est pas elle : $sentence",
            !sentence.contains("Reformulez"),
        )
    }

    @Test fun `IA locale desactivee est une autre cause, et elle se lit`() {
        val sentence = AssistantReplyComposer.withoutModel(
            nothingUnderstood(), AssistantFallbackReason.LOCAL_MODEL_DISABLED)
        assertTrue(sentence.contains("désactivée"))
        assertTrue(sentence.contains("Paramètres"))
    }

    /** Le moteur qui a compris quelque chose n'a pas échoué : s'excuser serait faux. */
    @Test fun `quand le moteur a compris, il repond ce qu'il a compris`() {
        val sentence = AssistantReplyComposer.withoutModel(
            understood(), AssistantFallbackReason.MODEL_NOT_INSTALLED)
        assertEquals(AssistantReplyComposer.describe(understood()), sentence)
        assertTrue("aucune excuse sur un tour réussi : $sentence", !sentence.contains("rien pu tirer"))
    }

    /** Un délai dépassé ou un moteur interrompu ne sont pas cette famille-là. */
    @Test fun `les autres causes gardent la phrase d'origine`() {
        assertEquals(
            AssistantReplyComposer.describe(nothingUnderstood()),
            AssistantReplyComposer.withoutModel(nothingUnderstood(), AssistantFallbackReason.TIMEOUT),
        )
    }
}
