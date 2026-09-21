package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * Le modèle local n'obéit pas toujours à « sans Markdown ni texte avant ou après ». Jusqu'à ce
 * cycle, chacune de ces réponses coûtait un tour entier : `decodeFromString` échouait et
 * l'Assistant retombait sur le moteur déterministe sans rien dire.
 */
class AssistantPlanEnvelopeTest {

    @Test fun `a fenced block is unwrapped`() {
        val raw = "```json\n{\"tools\":[],\"answer\":\"Bonjour.\"}\n```"
        val plan = AssistantOrchestrator.decode(raw)
        assertEquals("Bonjour.", plan.answer)
    }

    @Test fun `a preamble before the object does not lose the turn`() {
        val raw = "Voici ma réponse :\n{\"tools\":[],\"answer\":\"Paris.\"}"
        assertEquals("Paris.", AssistantOrchestrator.decode(raw).answer)
    }

    @Test fun `a closing brace inside a string does not close the object early`() {
        val raw = """{"tools":[],"answer":"Écrivez } pour fermer"}"""
        assertEquals("Écrivez } pour fermer", AssistantOrchestrator.decode(raw).answer)
    }

    @Test fun `an escaped quote does not confuse the balancing`() {
        val raw = """texte {"tools":[],"answer":"il a dit \"oui\" puis } est parti"} fin"""
        assertEquals("il a dit \"oui\" puis } est parti", AssistantOrchestrator.decode(raw).answer)
    }

    @Test fun `prose without any object yields no plan but keeps the sentence`() {
        val raw = "La capitale de la France est Paris."
        assertNull(AssistantOrchestrator.decodeOrNull(raw))
        assertEquals(raw, AssistantPlanEnvelope.prose(raw))
    }

    @Test fun `the prose around an object is what remains once the object is removed`() {
        val raw = "Voici : {\"tools\":[],\"answer\":\"ok\"} et rien d'autre."
        assertEquals("Voici : et rien d'autre.", AssistantPlanEnvelope.prose(raw))
    }

    @Test fun `tolerance stops at the envelope and never at the tool vocabulary`() {
        // Retrouver le JSON ne relâche aucun contrôle : un outil inconnu reste refusé, donc
        // aucune enveloppe mal formée ne peut servir de porte d'entrée.
        val raw = "```json\n{\"tools\":[{\"name\":\"delete_everything\",\"arguments\":{}}],\"answer\":\"\"}\n```"
        assertThrows(IllegalArgumentException::class.java) { AssistantOrchestrator.decode(raw) }
    }

    @Test fun `an unknown argument key is still refused inside a fenced block`() {
        val raw = "```\n{\"tools\":[{\"name\":\"report_pain\",\"arguments\":{\"zone\":\"genou\",\"secret\":\"x\"}}],\"answer\":\"\"}\n```"
        assertThrows(IllegalArgumentException::class.java) { AssistantOrchestrator.decode(raw) }
    }

    @Test fun `empty output produces neither plan nor prose`() {
        assertNull(AssistantOrchestrator.decodeOrNull("   "))
        assertNull(AssistantPlanEnvelope.prose("   "))
    }
}
