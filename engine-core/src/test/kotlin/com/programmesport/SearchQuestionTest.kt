package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class SearchQuestionTest {
    @Test fun questionsGoToTheAssistantAndKeywordsStaySearches() {
        listOf("quand ai-je couru plus de 20 km ?", "Combien de séances ce mois-ci", "mes records de traction cette année",
            "Montre-moi mes sorties trail", "Quel est mon meilleur 10 km").forEach { assertTrue(it, SearchQuestion.isQuestion(it)) }
        listOf("traction", "développé couché", "Cooper", "sommeil ?", "gainage planche latérale").forEach { assertFalse(it, SearchQuestion.isQuestion(it)) }
    }
}
