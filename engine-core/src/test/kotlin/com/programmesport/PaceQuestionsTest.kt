package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Les deux questions que la recette impose, et tout ce qui leur ressemble.
 *
 * La règle d'extensibilité de ce projet vaut ici comme ailleurs : la phrase signalée est un cas
 * de test, jamais la frontière de ce qui est reconnu. Ces cas portent donc autant sur les
 * formulations voisines que sur les deux originales.
 */
class PaceQuestionsTest {

    private fun answer(text: String) = PaceQuestions.resolve(text)

    @Test fun `la question d'allure de la recette`() {
        val a = requireNotNull(answer("Si je cours 5 km en 30 min, quelle est mon allure ?"))
        assertEquals(PaceQuestions.Conversion.PACE, a.kind)
        assertTrue("allure attendue 6:00/km — obtenu : ${a.sentence}", a.sentence.contains("6:00"))
        assertTrue("la vitesse aide à se situer — obtenu : ${a.sentence}", a.sentence.contains("10,0 km/h"))
    }

    @Test fun `la question de duree de la recette`() {
        val a = requireNotNull(answer("Combien de temps pour 15 km à 4:33/km ?"))
        assertEquals(PaceQuestions.Conversion.DURATION, a.kind)
        // 15 x 273 s = 4095 s = 1 h 08 min 15 s. C'est précisément le calcul qu'un petit
        // modèle de langage rate en rendant une phrase parfaitement bien formée.
        assertTrue("1 h 08 min 15 s attendu — obtenu : ${a.sentence}", a.sentence.contains("1 h 08"))
    }

    @Test fun `la distance se deduit d'une duree et d'une allure`() {
        val a = requireNotNull(answer("Quelle distance en 1h à 5:00/km ?"))
        assertEquals(PaceQuestions.Conversion.DISTANCE, a.kind)
        assertTrue("12 km attendus — obtenu : ${a.sentence}", a.sentence.contains("12 km"))
    }

    @Test fun `les formulations voisines resolvent pareil`() {
        assertEquals(PaceQuestions.Conversion.PACE, answer("10 km en 50 minutes, ça fait quelle allure ?")?.kind)
        assertEquals(PaceQuestions.Conversion.PACE, answer("à quelle allure je cours si je fais 1500 m en 6 min ?")?.kind)
        assertEquals(PaceQuestions.Conversion.DURATION, answer("combien de temps pour un semi à 5:30 par km ?")?.kind)
        assertEquals(PaceQuestions.Conversion.DURATION, answer("Je vise un marathon à 6 min/km, quel chrono ?")?.kind)
    }

    @Test fun `une heure composee est comprise`() {
        val a = requireNotNull(answer("Quelle est mon allure sur 21,1 km en 1h45 ?"))
        // 6300 s / 21,1 km = 298,6 s/km -> 4:59/km.
        assertTrue("4:59/km attendu — obtenu : ${a.sentence}", a.sentence.contains("4:59"))
    }

    @Test fun `un marathon nomme vaut sa distance officielle`() {
        val a = requireNotNull(answer("Combien de temps pour un marathon à 5:00/km ?"))
        // 42,195 x 300 s = 12658,5 s = 3 h 30 min 58 s.
        assertTrue("3 h 30 attendu — obtenu : ${a.sentence}", a.sentence.contains("3 h 30"))
    }

    /** Une allure contient un motif de durée. La lire comme une durée ferait répondre à côté. */
    @Test fun `une allure n'est pas lue comme une duree`() {
        val a = requireNotNull(answer("Combien de temps pour 15 km à 4:33/km ?"))
        assertEquals(PaceQuestions.Conversion.DURATION, a.kind)
        assertTrue(a.sentence.contains("4:33/km"))
    }

    @Test fun `une declaration n'est pas une question`() {
        assertNull(answer("J'ai couru 5 km en 30 min."))
        assertNull(answer("Séance du jour : 10 km à 5:00/km."))
    }

    @Test fun `une question sans les grandeurs necessaires ne repond pas`() {
        assertNull(answer("Quelle est mon allure ?"))
        assertNull(answer("Combien de temps pour 15 km ?"))
        assertNull(answer("Bonjour, comment vas-tu ?"))
        assertNull(answer("Quelle est la capitale de l'Italie ?"))
    }

    /** Ne jamais rendre un chiffre absurde plutôt que rien. */
    @Test fun `les valeurs invraisemblables sont refusees`() {
        assertNull(answer("Combien de temps pour 15 km à 45 min/km ?"))
        assertNull(answer("Quelle est mon allure sur 5 km en 2 s ?"))
    }

    /** Une conversion ne prédit rien : c'est la limite que ce produit s'impose. */
    @Test fun `aucune phrase ne promet une progression`() {
        listOf(
            "Si je cours 5 km en 30 min, quelle est mon allure ?",
            "Combien de temps pour 15 km à 4:33/km ?",
        ).forEach { question ->
            val sentence = requireNotNull(answer(question)).sentence
            listOf("vous atteindrez", "d'ici", "semaines", "progresser", "objectif sera").forEach { promise ->
                assertTrue(
                    "une conversion ne doit rien promettre : « $sentence »",
                    !sentence.contains(promise, ignoreCase = true),
                )
            }
        }
    }

    @Test
    fun `la notation des coureurs est comprise`() {
        listOf(
            "Si je cours 15 bornes à 4'33 du kilo, j'arrive en combien ?",
            "15 km à 4’33 le km, ça fait combien de temps ?",
            "Combien de temps pour 15 kilomètres à 4'33'' du km ?",
        ).forEach { q ->
            val a = PaceQuestions.resolve(q)
            assertEquals(q, PaceQuestions.Conversion.DURATION, a?.kind)
            assertTrue(q, a!!.sentence.contains("1 h 08 min 15 s"))
        }
    }
}
