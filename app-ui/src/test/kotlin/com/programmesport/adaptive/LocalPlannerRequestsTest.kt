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
}
