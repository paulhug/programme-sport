package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class AppDestinationsTest {

    @Test fun `identifiers are unique and stable`() {
        // Figés : ce sont les clés du routage. En renommer une sans toucher au `when` de
        // MainActivity produisait, jusqu'à ce cycle, une entrée qui n'ouvre rien en silence.
        assertEquals(
            setOf(
                "coach", "assistant", "tests", "body", "sync", "goal-projects", "programs",
                "running-program", "equipment", "roadmap", "builder", "routes", "fiches", "progress",
                "profile", "settings", "assistant-settings", "health", "training", "exercises", "backup",
                "ambition-new", // V1.1 : « Créer un programme », routé par MainActivity
            ),
            AppDestinations.ids,
        )
    }

    @Test fun `every destination is nameable and described`() {
        AppDestinations.all.forEach {
            assertTrue(it.id, it.id.isNotBlank() && it.id.none { c -> c.isWhitespace() })
            assertTrue(it.id, it.title.length in 4..60)
            assertTrue(it.id, it.description.length in 20..120)
        }
    }

    @Test fun `settings is findable by the words a tester would actually type`() {
        // Retour de recette : « Paramètres doit être évident ». La recherche est la seconde
        // porte ; elle doit répondre à « réglages » et à « effacer », pas seulement au mot exact.
        val settings = AppDestinations.byId("settings")!!
        val text = MemoryQuery.tokens(AppDestinations.haystack(settings))
        listOf("reglages", "preferences", "effacer", "donnees").forEach {
            assertTrue("« $it » doit trouver les Paramètres", it in text)
        }
    }

    @Test fun `the words the search field itself suggests actually find something`() {
        // Le champ propose « Ex. : poids, Cooper, corps, sauvegarde » depuis toujours, et
        // « corps » ne trouvait rien : il n'est pas contenu dans « corporelle ».
        fun finds(query: String) = AppDestinations.all.any {
            AppDestinations.haystack(it).lowercase().contains(query)
        }
        listOf("corps", "poids", "cooper").forEach {
            assertTrue("« $it » doit trouver une destination", finds(it))
        }
    }

    @Test fun `an unknown identifier resolves to nothing rather than to something else`() {
        assertNull(AppDestinations.byId("carte-corporelle"))
        assertNull(AppDestinations.byId(""))
    }
}
