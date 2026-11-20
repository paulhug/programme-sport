package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** Outil calculer_itineraire : paramètre « nouveaute », « X % de rues nouvelles », jamais de coordonnées. Réponses simulées. */
class RouteToolNoveltyTest {
    private val start = GeoPoint(44.66, 6.65)
    private fun ring(bearing: Double, radius: Double) = listOf(
        start, RouteMath.destination(start, radius, bearing - 15), RouteMath.destination(start, radius * 1.2, bearing),
        RouteMath.destination(start, radius, bearing + 15), start)
    private val scales = listOf(1.05, 1.03, 1.0, 1.02, 0.965)
    private fun loopAt(i: Int) = ring(i * 72.0, 600.0 * scales[i])
    private fun ign(points: List<GeoPoint>): String {
        val length = points.zipWithNext().sumOf { RouteMath.distance(it.first, it.second) }
        val coords = points.joinToString(",") { "[${it.lon},${it.lat}]" }
        return """{"profile":"pedestrian","distance":$length,"distanceUnit":"meter","geometry":{"type":"LineString","coordinates":[$coords]},"portions":[{"steps":[{"distance":$length,"attributes":{"nature":"chemin"}}]}]}"""
    }
    private val km = loopAt(2).zipWithNext().sumOf { RouteMath.distance(it.first, it.second) } / 1000
    private val history = RouteNovelty.index(listOf(loopAt(1), loopAt(2), loopAt(3), loopAt(4).take(2)))

    private class Fixture(val tool: RouteTool, val controller: RouteController, val scope: CoroutineScope)
    private fun fixture(history: NoveltyIndex?): Fixture {
        var calls = 0
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val controller = RouteController(scope, RouteService { ign(loopAt(calls++ % 5)) })
        controller.noveltyHistory = { history }
        return Fixture(RouteTool(controller, geocode = { "Chez moi" to start }, timeoutMs = 10_000), controller, scope)
    }
    private fun args(vararg extra: Pair<String, JsonElement>) = buildJsonObject {
        put("depart", "Chez moi"); put("distance_km", JsonPrimitive(km)); put("pratique", "course")
        extra.forEach { (k, v) -> put(k, v) }
    }

    @Test fun theSchemaDeclaresTheBooleanNoveltyParameter() {
        val tool = fixture(null).tool
        val novelty = tool.spec.parameters["properties"]!!.jsonObject["nouveaute"]!!.jsonObject
        assertEquals("boolean", novelty["type"]!!.jsonPrimitive.content)
        assertEquals("true pour privilégier des rues jamais parcourues", novelty["description"]!!.jsonPrimitive.content)
        assertTrue("nouveaute reste facultatif", "nouveaute" !in tool.spec.parameters["required"]!!.jsonArray.map { it.jsonPrimitive.content })
    }

    @Test fun noveltyTruePassesDiscoverAndEachProposalGivesItsPercentageWithoutCoordinates() = runBlocking {
        val f = fixture(history)
        try {
            val out = f.tool.run(args("nouveaute" to JsonPrimitive(true)))
            val lines = out.text.lines().filter { it.matches(Regex("^\\d\\. .*")) }
            assertTrue(out.text, lines.isNotEmpty())
            assertTrue(out.text, lines.all { Regex(" · \\d{1,3} % de rues nouvelles").containsMatchIn(it) })
            // Le tri « Découvrir » est appliqué : la première proposition est la plus nouvelle.
            val percents = lines.map { Regex("(\\d{1,3}) % de rues nouvelles").find(it)!!.groupValues[1].toInt() }
            assertEquals(percents.max(), percents.first())
            assertTrue("une boucle vierge existe : $percents", percents.first() >= 90)
            assertFalse(out.text.contains("Nouveauté non évaluée"))
            // Jamais de coordonnées dans le texte rendu au modèle.
            assertFalse(out.text, Regex("\\b4[45][.,]\\d{3,}|\\b6[.,]\\d{3,}").containsMatchIn(out.text))
            // Les lectures sont aussi dans l'état du contrôleur (carte, planificateur).
            assertTrue(f.controller.state.value.noveltyReadings.isNotEmpty())
        } finally { f.scope.cancel() }
    }

    @Test fun withoutTheParameterTheClassicBehaviourAndNoPercentage() = runBlocking {
        for (extra in listOf(emptyArray(), arrayOf("nouveaute" to JsonPrimitive(false)))) {
            val f = fixture(history)
            try {
                val out = f.tool.run(args(*extra))
                assertFalse(out.text, out.text.contains("rues nouvelles"))
                assertTrue(f.controller.state.value.noveltyReadings.isEmpty())
                val gaps = f.controller.state.value.routes.map { kotlin.math.abs(it.distanceM - km * 1000) }
                assertEquals("ordre historique : écart de distance", gaps.sorted(), gaps)
            } finally { f.scope.cancel() }
        }
    }

    @Test fun noveltyWithoutAnyRecordedTraceSaysSoInsteadOfInventingAPercentage() = runBlocking {
        val f = fixture(null)
        try {
            val out = f.tool.run(args("nouveaute" to JsonPrimitive(true)))
            assertFalse(out.text, out.text.contains("% de rues nouvelles"))
            assertTrue(out.text, out.text.contains("Nouveauté non évaluée"))
            assertTrue(out.text, out.text.contains("non enregistrés"))
        } finally { f.scope.cancel() }
    }

    @Test fun theCallDoesNotChangeThePlannerSessionChoice() = runBlocking {
        val f = fixture(history)
        try {
            assertEquals(0.0, f.controller.noveltyPreference, 0.0)
            f.tool.run(args("nouveaute" to JsonPrimitive(true)))
            assertEquals("« Mes classiques » reste le choix de la session", 0.0, f.controller.noveltyPreference, 0.0)
        } finally { f.scope.cancel() }
    }

    @Test fun thePlannerPromptTellsTheModelWhenToAskForNovelty() {
        assertTrue(AssistantPlannerPrompt.TEXT.contains(
            "Si la personne veut changer, découvrir ou éviter ses parcours habituels, appelle calculer_itineraire avec nouveaute=true."))
    }
}
