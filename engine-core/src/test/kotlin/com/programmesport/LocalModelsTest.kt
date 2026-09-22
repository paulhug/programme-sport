package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * Le catalogue est une donnée : ces tests fixent ce que l'application a le droit d'affirmer
 * d'une entrée, pour qu'ajouter un modèle reste un ajout de donnée et ne puisse pas devenir un
 * mensonge de provenance.
 */
class LocalModelsTest {

    @Test fun `a pinned digest and pinned trust go together, or neither`() {
        // Le garde-fou central. Une entrée qui se dit vérifiée sans empreinte, ou qui porte une
        // empreinte sans se dire vérifiée, ne peut pas exister.
        assertThrows(IllegalArgumentException::class.java) {
            LocalModels.GEMMA_E4B.copy(trust = ModelTrust.OBSERVED_AT_INSTALL)
        }
        assertThrows(IllegalArgumentException::class.java) {
            LocalModels.GEMMA_E2B.copy(trust = ModelTrust.PINNED)
        }
    }

    @Test fun `a digest that is not a sha256 is refused`() {
        assertThrows(IllegalArgumentException::class.java) {
            LocalModels.GEMMA_E4B.copy(sha256 = "pas-une-empreinte")
        }
    }

    @Test fun `the catalogue holds more than one model, and no longer one by construction`() {
        // Le fond de la décision produit : E4B n'est plus « le » modèle. Ce test échoue si un
        // cycle futur revient à un catalogue à une entrée.
        assertTrue(LocalModels.all.size >= 2)
        assertEquals(LocalModels.all.size, LocalModels.all.map { it.id }.distinct().size)
    }

    @Test fun `the default is the only entry the application can install unaided`() {
        assertEquals(ModelTrust.PINNED, LocalModels.default.trust)
        assertTrue(LocalModels.default.installable)
    }

    @Test fun `a smaller candidate exists in the engine already shipped`() {
        // « Au moins une alternative plus petite, réellement intégrable au benchmark. »
        val smaller = LocalModels.all
            .filter { it.runtime == LocalRuntimeKind.LITERT_LM && it.id != LocalModels.default.id }
        assertTrue("aucun candidat plus léger dans le moteur déjà embarqué", smaller.isNotEmpty())
        assertTrue(smaller.all { it.approximateBytes < LocalModels.default.approximateBytes })
        assertTrue("le candidat plus léger doit être installable", smaller.any { it.installable })
    }

    @Test fun `a runtime not compiled in is never presented as installable`() {
        val absent = LocalModels.all.filter { !it.runtime.compiledIn }
        assertTrue(absent.isNotEmpty())
        assertTrue(absent.none { it.installable })
        assertTrue("un candidat bloqué doit nommer son blocage", absent.all { it.blocker.isNotBlank() })
    }

    @Test fun `every blocked entry names what is missing`() {
        assertTrue(LocalModels.blocked().all { it.blocker.isNotBlank() })
        assertTrue(LocalModels.installable().isNotEmpty())
    }

    @Test fun `a downloadable model pins its host, repository and revision`() {
        LocalModels.all.filter { it.runtime.requiresModelFile && it.installable }.forEach {
            assertEquals("huggingface.co", it.host)
            assertTrue(it.repository.isNotBlank())
            assertTrue(it.revision.isNotBlank())
            assertTrue(it.filename.isNotBlank())
            assertEquals(
                "https://huggingface.co/${it.repository}/resolve/${it.revision}/${it.filename}",
                it.downloadUrl(),
            )
        }
    }

    @Test fun `a system model has nothing to download`() {
        assertNull(LocalModels.AICORE.downloadUrl())
        assertNull(LocalModels.AICORE.storageName("a".repeat(64)))
    }

    @Test fun `the storage name comes from the digest, never from the title`() {
        // Deux modèles installés ne doivent pas pouvoir se recouvrir, et un fichier ne doit pas
        // pouvoir être pris pour un autre parce que deux titres se ressemblent.
        val pinned = LocalModels.GEMMA_E4B
        assertEquals("${pinned.sha256}.litertlm", pinned.storageName(null))
        val observed = "b".repeat(64)
        assertEquals("$observed.litertlm", LocalModels.GEMMA_E2B.storageName(observed))
        // Sans empreinte constatée, un modèle non épinglé n'a pas encore de place sur le disque.
        assertNull(LocalModels.GEMMA_E2B.storageName(null))
    }

    @Test fun `an unverified entry never claims a verified provenance`() {
        val profile = LocalModels.profile(LocalModels.GEMMA_E2B)
        assertFalse(profile.verified)
        assertTrue(profile.provenance.contains("ne prétend pas l'avoir vérifiée"))
        assertTrue(LocalModels.profile(LocalModels.GEMMA_E4B).verified)
    }

    @Test fun `every suggested budget exists`() {
        LocalModels.all.forEach {
            assertEquals(it.suggestedBudgetId, InferenceBudgets.byId(it.suggestedBudgetId).id)
        }
    }

    @Test fun `an unknown identifier falls back to the default rather than throwing`() {
        // Un identifiant persisté peut survivre à la disparition de son modèle, après une mise
        // à jour. Un réglage périmé ne doit pas empêcher l'application de démarrer.
        assertEquals(LocalModels.default, LocalModels.byId("modele-disparu"))
        assertEquals(LocalModels.default, LocalModels.byId(null))
        assertEquals(LocalModels.GEMMA_E2B, LocalModels.byId("gemma4-e2b"))
    }
}
