package com.programmesport.experience.search

import com.programmesport.experience.training.TrainingDemo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Sur le catalogue réel (`/base-fr.json`) et quelques objets personnels de DÉMONSTRATION. */
class GlobalSearchTest {
    private val pack = TrainingDemo.pack
    private val library = pack.exercises.map { SearchItem(SearchKind.EXERCISE, it.id, it.fr, it.en, aliases = listOf(it.en) + it.aliases) } +
        pack.equipment.map { SearchItem(SearchKind.EQUIPMENT, it.id, it.name, "Matériel") } +
        pack.templates.map { SearchItem(SearchKind.TEMPLATE, it.id, it.name, "${it.steps.size} étapes") } +
        pack.glossary.map { SearchItem(SearchKind.DEFINITION, it.id, it.term, it.definition, aliases = it.aliases, body = listOf(it.definition)) } +
        listOf(SearchItem(SearchKind.FEATURE, "tests", "Course et tests", "Luc Léger, Cooper, 5, 10, 15, 21, 30 et 42 km", body = listOf("Luc Léger, Cooper, 5, 10, 15, 21, 30 et 42 km")))
    private val personal = listOf(
        SearchItem(SearchKind.GOAL, "g1", "Faire 10 tractions strictes", "Objectif actif", at = 3),
        SearchItem(SearchKind.ACTIVITY, "a1", "Course à pied", "12 octobre · 42 min", at = 5),
        SearchItem(SearchKind.ROUTE, "r1", "Boucle des étangs", "8,4 km", at = 1),
    )
    private val all = library + personal

    @Test fun tractionFindsRealContentNotOnlyADestination() {
        val scene = GlobalSearch.scene("traction", all)
        assertEquals(SearchKind.EXERCISE, scene.groups.first().kind)
        val exercises = scene.groups.first().hits.map { it.item.id }
        assertTrue(exercises.toString(), "pullup" in exercises && "scap_pull" in exercises)
        assertTrue(scene.groups.any { it.kind == SearchKind.EQUIPMENT && it.hits.any { h -> h.item.titleFr == "Barre de traction" } })
        assertTrue(scene.groups.any { it.kind == SearchKind.TEMPLATE })
        assertTrue("Objectif personnel trouvé", scene.groups.any { it.kind == SearchKind.GOAL })
        assertTrue(scene.total > 8)
        assertEquals("${scene.total} résultats", scene.summaryFr)
        // Groupe tronqué : le reste est compté, jamais caché sans le dire.
        val ex = scene.groups.first()
        assertEquals(scene.groups.first().hits.size + ex.hidden, scene.total - scene.groups.drop(1).sumOf { it.hits.size + it.hidden })
    }

    @Test fun accentsTyposPluralsAndOtherNamesStillFind() {
        val typo = GlobalSearch.scene("développé coucher", all)
        val first = typo.groups.first().hits.first()
        assertTrue(first.item.titleFr, first.item.titleFr.startsWith("Développé couché"))
        assertEquals("orthographe proche", first.whyFr)
        assertEquals("Développé couché à la barre", typo.didYouMeanFr)
        val english = GlobalSearch.scene("pull-up", all).groups.first()
        assertEquals(SearchKind.EXERCISE, english.kind)
        assertEquals("pullup", english.hits.first().item.id)
        assertEquals("aussi appelé « Pull-up »", english.hits.first().whyFr)
        assertEquals(GlobalSearch.scene("TRACTIONS", all).total, GlobalSearch.scene("traction", all).total)
        assertEquals(GlobalSearch.scene("developpe couche", all).total, GlobalSearch.scene("développé couché", all).total)
        // Une transposition de lettres reste trouvée.
        assertTrue(GlobalSearch.scene("tractoin", all).groups.flatMap { it.hits }.any { it.item.id == "pullup" })
    }

    @Test fun descriptionsAnswerButCountLessThanNames() {
        val cooper = GlobalSearch.scene("cooper", all)
        val hit = cooper.groups.flatMap { it.hits }.single { it.item.id == "tests" }
        assertEquals("dans la description", hit.whyFr)
    }

    @Test fun personalDataIsSearchedOnlyInItsScopeAndNothingIsInvented() {
        val libraryOnly = GlobalSearch.scene("traction", all, SearchScope(personal = false))
        assertFalse(libraryOnly.groups.any { it.kind.personal })
        assertTrue(libraryOnly.scopeFr.contains("ne sont pas parcourus"))
        assertTrue(GlobalSearch.scene("étangs", all).groups.single().hits.single().item.id == "r1")
        val none = GlobalSearch.scene("zzkq", all)
        assertEquals(0, none.total)
        assertEquals("Aucun résultat pour « zzkq »", none.summaryFr)
        assertNull(none.didYouMeanFr)
        val empty = GlobalSearch.scene("  ", all)
        assertTrue("Une requête vide ne liste rien en vrac", empty.groups.isEmpty())
        // Tous les mots doivent répondre : « traction course » ne mélange pas deux recherches.
        assertEquals(0, GlobalSearch.scene("traction étangs", all).total)
    }
}
