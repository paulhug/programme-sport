package com.programmesport.adaptive

import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.*
import org.junit.Test

/** Recette du 19/11 avec le modèle du téléphone : ces demandes passent par les outils, sans modèle. */
class LocalPlannerRequestsTest {
    private fun arg(c: LocalPlannerRequests.Call, k: String) = c.arguments[k]?.jsonPrimitive?.content

    @Test fun tenKilometresFromMyPositionIsARouteFromThePhonePosition() {
        val c = LocalPlannerRequests.parse("Propose-moi 10 km depuis ma position")!!
        assertEquals("calculer_itineraire", c.tool); assertEquals("ma position", arg(c, "depart")); assertEquals("10.0", arg(c, "distance_km"))
        val home = LocalPlannerRequests.parse("Une boucle vélo de 40 km depuis chez moi")!!
        assertEquals("ma position", arg(home, "depart")); assertEquals("velo", arg(home, "pratique"))
        assertEquals("Annecy", arg(LocalPlannerRequests.parse("Un parcours de 45 min depuis Annecy")!!, "depart"))
    }

    @Test fun aPlaceForIntervalsIsATrackNearby() {
        val c = LocalPlannerRequests.parse("Trouve-moi un lieu pour du fractionné")!!
        assertEquals("trouver_lieux", c.tool); assertEquals("piste", arg(c, "categorie")); assertEquals("ma position", arg(c, "autour_de"))
        assertEquals("Lille", arg(LocalPlannerRequests.parse("Où faire du fractionné à Lille ?")!!, "autour_de"))
    }

    @Test fun trekRequestsGoToThePlanner() {
        val c = LocalPlannerRequests.parse("trek Ceillac")!!
        assertEquals("preparer_trek", c.tool); assertEquals("randonnee", arg(c, "pratique"))
        val full = LocalPlannerRequests.parse("Trek de Ceillac à Briançon en 3 jours")!!
        assertEquals("Ceillac", arg(full, "depart")); assertEquals("Briançon en 3 jours".substringBefore(" en"), arg(full, "arrivee")?.substringBefore(" en"))
        assertEquals("3", arg(full, "jours"))
    }

    @Test fun journalStatementsAndQuestionsStayWithTheJournal() {
        assertNull(LocalPlannerRequests.parse("J'ai couru 10 km ce matin"))
        assertNull(LocalPlannerRequests.parse("Ajoute une sortie de 10 km"))
        assertNull(LocalPlannerRequests.parse("Comment va ma forme ?"))
    }

    @Test fun modelInstructionsAreRemovedFromTheVisibleAnswer() {
        val t = "Parcours calculés depuis ta position :\n1. 10,1 km\nDemandé : 10,0 km. Compare et dis-le si l'écart est grand."
        assertEquals("Parcours calculés depuis ta position :\n1. 10,1 km", LocalPlannerRequests.answerFr(t))
    }

    @Test fun positionIsReadOnlyWhenTheRequestNamesIt() {
        assertTrue(LocalPlannerRequests.mentionsHere("Un parcours de 10 km autour de moi"))
        assertTrue(LocalPlannerRequests.mentionsHere("des agrès près de chez moi"))
        assertFalse(LocalPlannerRequests.mentionsHere("Une boucle de 10 km depuis Annecy"))
    }

    @Test fun shortFollowUpsReuseThePreviousRequest() {
        val first = LocalPlannerRequests.parse("Un parcours de 10 km depuis Annecy")!!
        val bike = LocalPlannerRequests.followUp("et en vélo ?", first)!!
        assertEquals("velo", arg(bike, "pratique")); assertEquals("Annecy", arg(bike, "depart")); assertEquals("10.0", arg(bike, "distance_km"))
        assertEquals("7.0", arg(LocalPlannerRequests.followUp("plus court", first)!!, "distance_km"))
        val timed = LocalPlannerRequests.followUp("et en 45 min ?", first)!!
        assertEquals("45.0", arg(timed, "duree_min")); assertNull(timed.arguments["distance_km"])
        assertEquals("Chamonix", arg(LocalPlannerRequests.followUp("et depuis Chamonix ?", first)!!, "depart"))
        assertNull("une vraie nouvelle question n'est pas une relance", LocalPlannerRequests.followUp("Comment va ma récupération ?", first))
        assertNull(LocalPlannerRequests.followUp("et en vélo ?", null))
    }

    @Test fun theOneTapFollowUpPhrasesReuseThisRoute() {
        val first = LocalPlannerRequests.parse("Un parcours de 10 km depuis Annecy")!!
        assertEquals("7.0", arg(LocalPlannerRequests.followUp("Propose une variante plus courte de ce parcours.", first)!!, "distance_km"))
        assertEquals("14.0", arg(LocalPlannerRequests.followUp("Propose une variante plus longue de ce parcours.", first)!!, "distance_km"))
        assertEquals("velo", arg(LocalPlannerRequests.followUp("Propose la même chose à vélo.", first)!!, "pratique"))
        val trek = LocalPlannerRequests.Call("preparer_trek", kotlinx.serialization.json.buildJsonObject {
            put("depart", kotlinx.serialization.json.JsonPrimitive("Ceillac")); put("arrivee", kotlinx.serialization.json.JsonPrimitive("Briançon"))
            put("km_par_jour", kotlinx.serialization.json.JsonPrimitive(20)) })
        assertEquals("15.0", arg(LocalPlannerRequests.followUp("Refais ce trek avec des étapes plus courtes.", trek)!!, "km_par_jour"))
        for (t in listOf("Propose une variante plus courte de ce parcours.", "Propose la même chose à vélo.", "Donne la météo de chaque étape de ce trek.",
            "Quelle météo pour faire ce parcours aujourd'hui ?")) assertTrue(t, LocalPlannerRequests.refersToPrevious(t))
        assertFalse(LocalPlannerRequests.refersToPrevious("Comment va ma récupération ?"))
    }

    @Test fun aRequestWithoutPlaceReusesThePlaceAlreadyGivenInTheThread() {
        val before = LocalPlannerRequests.parse("Un parcours de 10 km depuis Annecy")!!
        val now = LocalPlannerRequests.parse("Un parcours de 15 km en trail")!!
        assertEquals("Annecy", arg(LocalPlannerRequests.withThreadPlace(now, "Un parcours de 15 km en trail", before), "depart"))
        val here = LocalPlannerRequests.parse("15 km depuis ma position")!!
        assertEquals("ma position", arg(LocalPlannerRequests.withThreadPlace(here, "15 km depuis ma position", before), "depart"))
        assertEquals("Chamonix", arg(LocalPlannerRequests.withThreadPlace(LocalPlannerRequests.parse("Une boucle de 8 km depuis Chamonix")!!,
            "Une boucle de 8 km depuis Chamonix", before), "depart"))
    }
}
