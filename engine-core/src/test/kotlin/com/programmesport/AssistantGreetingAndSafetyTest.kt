package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class AssistantGreetingAndSafetyTest {

    private val now = 1_773_900_000_000L
    private val zone = ZoneId.of("Europe/Paris")

    @Test
    fun testBonjourProducesNoIssuesAndEmptyIntents() {
        val variations = listOf(
            "bonjour",
            "Bonjour",
            "bonjour !",
            "Bonjour !",
            "bonjour,",
            "  bonjour  ",
            "bonjour comment vas tu",
            "bonjour comment ça va ?"
        )
        for (greeting in variations) {
            assertTrue("Should be greeting: '$greeting'", AssistantIntake.isGreetingOrHelp(greeting))
            val proposal = AssistantIntake.parse(greeting, now, zone)
            assertTrue("Intents should be empty for greeting '$greeting', got: ${proposal.intents}", proposal.intents.isEmpty())
            assertTrue("Issues should be empty for greeting '$greeting', got: ${proposal.issues}", proposal.issues.isEmpty())
            val materialized = AssistantIntake.materialize(proposal, now, zone)
            assertTrue("Materialized should be empty for greeting '$greeting'", materialized.isEmpty())
        }
    }

    @Test
    fun testPoliteAndConversationalVariations() {
        val greetings = listOf(
            "salut",
            "Salut !",
            "coucou",
            "bonsoir",
            "hello",
            "hi",
            "hey",
            "merci",
            "merci beaucoup",
            "aide",
            "comment ça marche",
            "que peux-tu faire",
            "qui es-tu"
        )
        for (text in greetings) {
            assertTrue("Should be greeting or help: '$text'", AssistantIntake.isGreetingOrHelp(text))
            val proposal = AssistantIntake.parse(text, now, zone)
            assertTrue("Intents should be empty for '$text'", proposal.intents.isEmpty())
            assertTrue("Issues should be empty for '$text', got: ${proposal.issues}", proposal.issues.isEmpty())
            val reply = AssistantIntake.greetingResponse(text)
            assertTrue("Greeting response must not be blank for '$text'", reply.isNotBlank())
        }
    }

    @Test
    fun testMultiIntentComplexPrompt() {
        val complex = "sommeil médiocre + douleur épaule gauche + besoin d’une séance tractions"
        assertFalse("Complex prompt should not be treated as a simple greeting", AssistantIntake.isGreetingOrHelp(complex))
        val proposal = AssistantIntake.parse(complex, now, zone)

        // Pain should be recognized even without 'à l'
        val painIntents = proposal.intents.filterIsInstance<AssistantIntent.PainReport>()
        assertEquals("Should extract exactly 1 pain report", 1, painIntents.size)
        // Cycle 0.37: l'intention porte désormais la zone canonique de BodyLocation, et non le
        // mot brut de la phrase. La normalisation avait lieu plus tard, à la matérialisation ;
        // la faire ici garantit qu'une zone émise est toujours une zone connue du modèle
        // corporel — c'est ce qui empêche un fragment de phrase d'être pris pour une zone
        // lorsqu'une énumération est découpée (PainPhrases). Le libellé accentué reste celui
        // montré à l'utilisateur, via BodyLocation.zones.
        assertEquals("epaule", painIntents[0].zone)
        assertEquals("gauche", painIntents[0].side)

        // Planned strength session should be recognized
        val strengthIntents = proposal.intents.filterIsInstance<AssistantIntent.PlannedActivity>()
        assertEquals("Should extract exactly 1 planned strength activity", 1, strengthIntents.size)
        assertEquals("strength", strengthIntents[0].sport)

        // Must materialize without error
        val materialized = AssistantIntake.materialize(proposal, now, zone)
        assertFalse("Should materialize pain and activity", materialized.isEmpty())
    }

    @Test
    fun testPainReportWithoutPreposition() {
        // Zones et côtés canoniques : voir la note de testMultiIntentComplexPrompt. "droite"
        // se canonise en "droit", comme le faisait déjà canonicalPainSide à l'enregistrement.
        val cases = listOf(
            "douleur épaule gauche" to Pair("epaule", "gauche"),
            "douleur à l'épaule gauche" to Pair("epaule", "gauche"),
            "blessure genou droit" to Pair("genou", "droit"),
            "mal au dos" to Pair("dos", "unknown"),
            "douleur cheville droite 7/10" to Pair("cheville", "droit")
        )
        for ((input, expected) in cases) {
            val proposal = AssistantIntake.parse(input, now, zone)
            val pain = proposal.intents.filterIsInstance<AssistantIntent.PainReport>().firstOrNull()
            org.junit.Assert.assertNotNull("Should detect pain in '$input'", pain)
            assertEquals("Zone mismatch for '$input'", expected.first, pain!!.zone)
            assertEquals("Side mismatch for '$input'", expected.second, pain.side)
        }
    }

    @Test
    fun testRealWorldWorkoutsDoNotTriggerGreeting() {
        val sports = listOf(
            "j'ai couru 10 km rpe 7",
            "couru 5 km",
            "séance de musculation prévue demain",
            "masse grasse 14%",
            "mon objectif : courir un marathon"
        )
        for (query in sports) {
            assertFalse("'$query' must NOT be classified as greeting", AssistantIntake.isGreetingOrHelp(query))
            val proposal = AssistantIntake.parse(query, now, zone)
            assertFalse("Intents should be extracted for '$query'", proposal.intents.isEmpty())
        }
    }

    @Test
    fun testBoundaryAndSafetyInputs() {
        // Unknown input without greeting should have standard issue
        val unknown = "table chaise nuage"
        val proposalUnknown = AssistantIntake.parse(unknown, now, zone)
        assertTrue(proposalUnknown.intents.isEmpty())
        assertTrue(proposalUnknown.issues.contains("Aucune donnée structurée suffisamment fiable n’a été reconnue."))

        // Long text limit
        val longText = "bonjour ".repeat(400).take(4000)
        val proposalLong = AssistantIntake.parse(longText, now, zone)
        assertTrue(proposalLong.intents.isEmpty())
    }
}
