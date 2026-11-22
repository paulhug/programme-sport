package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** These assertions inspect the exact request passed by the review to RouteController.calculate. */
class AssistantOutdoorLanguageTest {
    private val origin = GeoPoint(47.322, 5.041)
    private val pack = ContentPack.load()
    private fun world() = AssistantWorld(pack, Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings()), emptyList(), now = 1_000, zone = java.time.ZoneId.of("Europe/Paris"))
    private fun loop(text: String) = AssistantOutdoorRequests.resolve(text)!!.intent as AssistantExecutableIntent.Outdoor

    @Test fun accentedTravelWordsAreRemovedWithoutChangingNamedPlaces() {
        for ((word, mode) in listOf("à pied" to TravelMode.WALK, "à vélo" to TravelMode.BIKE,
            "en vélo" to TravelMode.BIKE, "en courant" to TravelMode.RUN)) {
            val request = AssistantItineraries.parse("Prépare un trajet depuis Saint-Malo vers Rennes $word")!!
            assertEquals("Saint-Malo", request.departure)
            assertEquals("Rennes", request.arrival)
            assertEquals(mode, request.travel)
            val text="Prépare un trajet depuis Saint-Malo vers Rennes $word"
            val args=buildJsonObject {
                put("operation","prepare_itinerary");put("quote",text);put("departure","Saint-Malo");put("arrival","Rennes")
                put("travel",when(mode){TravelMode.WALK->"walk";TravelMode.BIKE->"bike";TravelMode.RUN->"run"})
            }
            assertEquals(requireNotNull(AssistantIntentOrchestrator.resolve(text,world())?.actionBinding()),
                AssistantStructuredActions.resolve(args,text,world(),null)?.actionBinding())
        }
    }

    @Test fun easyIntensityAndRollingTerrainAreUnderstoodWithoutInventingAGuarantee() {
        for (text in listOf("Prépare une boucle tranquille de 8 km depuis Dijon", "Prépare une boucle de 8 km en endurance depuis Dijon")) {
            val words = AssistantOutdoorLanguage.parse(text, TravelMode.RUN)
            assertNull(text, words.problem)
            assertEquals(8000.0, words.distanceM!!, 0.0)
            assertEquals(RunMode.EASY, words.preferences.mode)
            assertTrue(words.preferences.easyIntensity)
            assertTrue(words.preferences.facts().any { it.contains("pas un relief") })
            assertFalse(words.remaining.contains("tranquille") || words.remaining.contains("endurance"))
        }
        for (text in listOf("Prépare une boucle vallonnée de 10 km depuis Dijon", "Prépare une boucle de 10 km avec du dénivelé depuis Dijon")) {
            val words = AssistantOutdoorLanguage.parse(text, TravelMode.RUN)
            assertNull(text, words.problem)
            assertEquals(RunMode.HILLS, words.preferences.mode)
            assertNull("No ascent figure is invented", words.preferences.desiredAscentM)
        }
        for (text in listOf("Prépare une boucle plate de 8 km depuis Dijon", "Prépare une boucle facile de 8 km depuis Dijon", "Prépare une boucle calme de 8 km depuis Dijon"))
            assertNotNull("Terrain or traffic promises stay refused: $text", AssistantOutdoorLanguage.parse(text, TravelMode.RUN).problem)
    }

    @Test fun distanceRoadAndExplicitPaceReachTheActualLoopRequest() {
        val intent = loop("Prépare une boucle de 8 km depuis Dijon à 6:30 min/km sur route")
        assertEquals("Dijon", intent.place)
        val request = intent.route(origin)
        assertEquals(origin, request.origin)
        assertEquals(RouteShape.GENERATED_LOOP, request.shape)
        assertEquals(RunMode.ROAD, request.mode)
        assertEquals(390, request.paceSecondsPerKm)
        assertEquals(8000.0, request.distanceM!!, 0.0)
        assertNull(request.durationSeconds)
        assertNull(request.speedKmh)
        assertEquals(8000.0, RouteMath.target(request), 0.0)
    }

    @Test fun aDurationRequiresARealEnteredPaceAndDoesNotBecomeAMaximumArrivalTime() {
        val text = "Prépare une boucle de quarante-cinq minutes depuis Dijon à 6 min/km"
        val request = loop(text).route(origin)
        assertNull(request.distanceM)
        assertEquals(2700, request.durationSeconds)
        assertEquals(360, request.paceSecondsPerKm)
        assertEquals(7500.0, RouteMath.target(request), 0.0)
        assertNull(AssistantOutdoorRequests.resolve("Prépare une boucle de 45 minutes depuis Dijon")!!.intent)
        assertNull(AssistantOutdoorRequests.resolve("Prépare une boucle de 45 minutes maximum depuis Dijon à 6 min/km")!!.intent)
        assertNull(AssistantOutdoorRequests.resolve("Prépare une boucle de 8 km et 45 minutes depuis Dijon à 6 min/km")!!.intent)
    }

    @Test fun bikeSpeedAndRoadProfileAreRealParametersWithNoInventedPedestrianPace() {
        val request = loop("Prépare une boucle de 40 km depuis Dijon à vélo à 20 km/h sur route").route(origin)
        assertEquals(TravelMode.BIKE, request.travel)
        assertEquals(RunMode.ROAD, request.mode)
        assertEquals(20.0, request.speedKmh!!, 0.0)
        assertNull(request.paceSecondsPerKm)
        assertNull(AssistantOutdoorRequests.resolve("Prépare une boucle de 40 km depuis Dijon à vélo à 6 min/km")!!.intent)
        assertNull(AssistantOutdoorRequests.resolve("Prépare une boucle de 8 km depuis Dijon à 20 km/h")!!.intent)
        assertNull(AssistantOutdoorRequests.resolve("Prépare une boucle de 8 km depuis Dijon à pied ou à vélo")!!.intent)
    }

    @Test fun anAscentTargetIsPassedToHillsAndNeverPresentedAsMeasuredOrGuaranteed() {
        val text = "Prépare une boucle de 8 km depuis Dijon avec 300 m de dénivelé"
        val resolution = AssistantOutdoorRequests.resolve(text)!!
        val request = (resolution.intent as AssistantExecutableIntent.Outdoor).route(origin)
        assertEquals(RunMode.HILLS, request.mode)
        assertEquals(300.0, request.desiredAscentM!!, 0.0)
        assertTrue(resolution.facts.any { it.contains("souhaité") && it.contains("inconnue") })
        assertNull(AssistantOutdoorRequests.resolve("Prépare une boucle de 8 km depuis Dijon sur route avec 300 m D+")!!.intent)
        assertNull(AssistantOutdoorRequests.resolve("Prépare un trajet depuis Dijon vers Quetigny avec 300 m D+")!!.intent)
        assertEquals(300.0, loop("Prépare une boucle de 8 km depuis Dijon avec D+ 300 m").preferences.desiredAscentM!!, 0.0)
    }

    @Test fun mandatoryStopsRemainOrderedAndRequireEveryActualGeocodedChoice() {
        val text = "Prépare un trajet depuis Dijon vers Quetigny via Longvic puis Sennecey-lès-Dijon à pied à 12 min/km"
        val parsed = (AssistantOutdoorRequests.resolve(text)!!.intent as AssistantExecutableIntent.Itinerary).request
        assertEquals(listOf("Dijon", "Longvic", "Sennecey-lès-Dijon", "Quetigny"), parsed.places)
        val departure = PlaceResult("Dijon choisi", origin)
        val arrival = PlaceResult("Quetigny choisie", GeoPoint(47.314, 5.108))
        val stops = listOf(PlaceResult("Longvic choisi", GeoPoint(47.288, 5.064)),
            PlaceResult("Sennecey choisi", GeoPoint(47.292, 5.104)))
        assertTrue(runCatching { parsed.route(departure, arrival) }.isFailure)
        val request = parsed.route(departure, arrival, stops)
        assertEquals(RouteShape.ORDERED, request.shape)
        assertEquals(720, request.paceSecondsPerKm)
        assertEquals((stops + arrival).map { it.point }, request.waypoints.map { it.point })
        assertEquals((stops + arrival).map { it.label }, request.waypoints.map { it.label })
        assertNull(request.distanceM)
        assertNull(request.durationSeconds)
        assertEquals(listOf(origin) + stops.map { it.point } + arrival.point, RouteItinerary.points(request))
    }

    @Test fun actualCircuitAndOutAndBackShapesReturnThroughTheRequiredPlaces() {
        val departure = PlaceResult("Dijon", origin)
        val destination = PlaceResult("Longvic", GeoPoint(47.288, 5.064))
        val circuit = AssistantItineraries.parse("Prépare un circuit depuis Dijon vers Longvic à pied")!!.route(departure, destination)
        assertEquals(RouteShape.CIRCUIT, circuit.shape)
        assertEquals(listOf(origin, destination.point, origin), RouteItinerary.points(circuit))
        val returning = AssistantItineraries.parse("Prépare un aller-retour depuis Dijon vers Longvic à pied")!!.route(departure, destination)
        assertEquals(RouteShape.OUT_AND_BACK, returning.shape)
        assertEquals(listOf(origin, destination.point, origin), RouteItinerary.points(returning))
    }

    @Test fun exclusionsUnsupportedTerrainAndHardLimitsCannotBecomeAnUnconstrainedRoute() {
        listOf("sans route nationale", "sans voitures", "sur gravier", "entièrement sur sentiers",
            "avec des toilettes", "avec une arrivée avant 18 h", "avec 200 m D+ maximum", "accessible en fauteuil", "demain", "si la météo le permet", "en 8 à 12 km").forEach { constraint ->
            val text = "Prépare une boucle de 8 km depuis Dijon $constraint"
            val resolution = AssistantOutdoorRequests.resolve(text)!!
            assertNull(text, resolution.intent)
            assertTrue(resolution.explanation.isNotBlank())
            val arguments = buildJsonObject { put("operation", "prepare_route"); put("quote", text) }
            assertNull(text, AssistantStructuredActions.resolve(arguments, text, world(), null)?.intent)
        }
        assertNull(AssistantOutdoorRequests.resolve("Ne prépare pas une boucle de 8 km depuis Dijon"))
        assertNull(AssistantOutdoorRequests.resolve("Pourquoi préparer une boucle de 8 km depuis Dijon ?"))
    }

    @Test fun nativeAndLocalPathsUseTheSameFullEvidenceAndRejectModeOrValueSubstitution() {
        val text = "Prépare une boucle de 8 km depuis Dijon en côtes avec 300 m D+ à 6 min/km"
        val local = AssistantOutdoorRequests.resolve(text)!!
        val arguments = buildJsonObject { put("operation", "prepare_route"); put("quote", text); put("place", "Dijon"); put("distance_km", 8) }
        val native = AssistantStructuredActions.resolve(arguments, text, world(), null)!!
        assertEquals(local.intent, native.intent)
        assertEquals(local.facts, native.facts)
        assertNull(AssistantStructuredActions.resolve(JsonObject(arguments + ("distance_km" to JsonPrimitive(9))), text, world(), null))
        assertNull(AssistantStructuredActions.resolve(JsonObject(arguments + ("travel" to JsonPrimitive("bike"))), text, world(), null))
    }
    @Test fun structuredItineraryKeepsEveryOriginalStopEvenWhenTheModelDoesNotRepeatThem() {
        val text = "Prépare un trajet depuis Dijon vers Quetigny via Longvic puis Sennecey-lès-Dijon à pied à 12 min/km"
        val local = AssistantOutdoorRequests.resolve(text)!!
        val arguments = buildJsonObject {
            put("operation", "prepare_itinerary"); put("quote", text)
            put("departure", "Dijon"); put("arrival", "Quetigny"); put("travel", "walk")
        }
        val native = AssistantStructuredActions.resolve(arguments, text, world(), null)!!
        assertEquals(local.actionBinding(), native.actionBinding())
        assertEquals(listOf("Longvic", "Sennecey-lès-Dijon"),
            (native.intent as AssistantExecutableIntent.Itinerary).request.stops)
        assertNull(AssistantStructuredActions.resolve(JsonObject(arguments + ("arrival" to JsonPrimitive("Paris"))), text, world(), null))
        assertNull(AssistantStructuredActions.resolve(JsonObject(arguments + ("waypoints" to JsonArray(emptyList()))), text, world(), null))
    }

    @Test fun aRefusedEndpointRequestCannotBeRelabelledAsALoop() {
        val text="Prépare un trajet de 8 km depuis Paris vers Lyon"
        val args=buildJsonObject {
            put("operation","prepare_route");put("quote",text);put("distance_km",8);put("place","Paris vers Lyon")
        }
        assertNull(AssistantStructuredActions.resolve(args,text,world(),null))
        assertNull(AssistantOutdoorRequests.resolve(text)?.intent)
    }

    @Test fun orderedPlacesNeverHideASeparateCommandOrCondition() {
        val base="Prépare un trajet depuis Dijon vers Quetigny via Longvic"
        val plain="$base puis Sennecey-lès-Dijon à pied"
        assertTrue(AssistantIntentOrchestrator.resolve(plain,world())?.intent is AssistantExecutableIntent.Itinerary)
        for(tail in listOf("mets cet objectif en pause", "ne mets pas cet objectif en pause",
            "pourquoi mettre cet objectif en pause", "si je confirme mets cet objectif en pause")) {
            val text="$base puis $tail"
            assertNull(text,AssistantIntentOrchestrator.resolve(text,world())?.intent)
            val args=buildJsonObject {put("operation","prepare_itinerary");put("quote",text)}
            assertNull(text,AssistantStructuredActions.resolve(args,text,world(),null)?.intent)
        }
    }

    @Test fun ascentAdmissionUsedByTheReviewRejectsUnknownBelowTargetAndWrongProfileResults() {
        val preferences = AssistantRoutePreferences(mode = RunMode.HILLS, desiredAscentM = 300.0)
        val route = RunningRoute("SYNTHETIC-ascent", "SYNTHETIC fixture", origin,
            listOf(origin, GeoPoint(47.33, 5.05), origin), 8000.0, 8000.0, null,
            mode = RunMode.HILLS, computedAt = 1)
        assertFalse(preferences.acceptsCalculated(route, TravelMode.RUN))
        assertFalse(preferences.acceptsCalculated(route.copy(ascentM = 299.0), TravelMode.RUN))
        assertTrue(preferences.acceptsCalculated(route.copy(ascentM = 300.0), TravelMode.RUN))
        assertFalse(preferences.acceptsCalculated(route.copy(ascentM = 400.0, mode = RunMode.ROAD), TravelMode.RUN))
        assertFalse(preferences.acceptsCalculated(route.copy(ascentM = 400.0, travel = TravelMode.BIKE), TravelMode.RUN))
    }

}
