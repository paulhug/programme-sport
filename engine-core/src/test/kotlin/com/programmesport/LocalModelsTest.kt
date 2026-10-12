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

    // ------------------------------------------------------------------------------------
    // Ce que la 0.40.0 a coûté : le candidat recommandé était le seul dépôt du lot derrière une
    // porte d'autorisation, et son téléchargement rendait HTTP 401 sur l'appareil. Les tests
    // ci-dessous fixent les règles qui rendent cette classe de défaut impossible à réintroduire.
    // ------------------------------------------------------------------------------------

    @Test fun `what is recommended first can always be installed`() {
        // La règle qui manquait. Proposer en premier essai un modèle que l'application ne peut
        // pas installer transforme l'écran d'accueil de l'Assistant en impasse.
        assertTrue(
            "Le modèle recommandé doit être installable : ${LocalModels.recommended.id}",
            LocalModels.recommended.installable,
        )
        LocalModels.all.filter { it.recommendedFirstTry }.forEach {
            assertTrue("${it.id} est recommandé sans être installable", it.installable)
        }
    }

    @Test fun `the recommendation falls back to the cheapest, never to the heaviest`() {
        // Ce test confondait deux règles, et la confusion aurait interdit de recommander un
        // modèle choisi pour sa compétence mesurée. Une recommandation EXPLICITE peut coûter plus
        // que le plus petit ; un REPLI, lui, doit aller au moins cher — il retombait sur
        // `default`, c'est-à-dire sur le plus lourd, donc retirer un drapeau faisait proposer
        // 3,66 Go au lieu de 345 Mo sans que personne l'ait décidé. On teste la branche de repli
        // sur un catalogue sans aucune carte marquée, ce qui est le seul moyen de l'exercer.
        val sansDrapeau = LocalModels.all.map { it.copy(recommendedFirstTry = false) }
        val repli = LocalModels.recommendedFrom(sansDrapeau)
        val plusPetit = sansDrapeau.filter { it.installable }.minByOrNull { it.approximateBytes }!!
        assertEquals("Le repli doit aller au moins cher", plusPetit.id, repli.id)
        assertTrue("Le repli ne doit jamais être le défaut lourd", repli.id != LocalModels.default.id)

        // Et la recommandation explicite reste libre de coûter plus, tant qu'elle est installable
        // et moins chère que le défaut.
        assertTrue(LocalModels.recommended.installable)
    }

    @Test fun `a repository behind an authorisation gate is never installable`() {
        // Mesuré le 2 octobre 2026 : litert-community/Gemma3-1B-IT rend 401 sur ses poids pour
        // une requête anonyme. Cette application n'utilise ni compte ni jeton, par choix — un
        // jeton dans l'APK serait un secret publié. Une entrée dont la licence annonce une porte
        // ne peut donc pas être proposée à l'installation.
        LocalModels.all.filter { it.licence.contains("gated", ignoreCase = true) }.forEach {
            assertFalse(
                "${it.id} annonce une porte d'autorisation et se dit pourtant installable",
                it.installable,
            )
        }
        assertFalse(
            "Gemma 3 1B rend 401 : il ne doit pas être installable",
            LocalModels.GEMMA_3_1B.installable,
        )
    }

    @Test fun `a blocked entry says what blocks it and what to do instead`() {
        // Un blocage sans issue est une explication, pas une réparation. Chaque entrée bloquée
        // nomme la cause ET une solution de rechange.
        LocalModels.blocked().forEach {
            assertTrue("${it.id} est bloqué sans explication", it.blocker.isNotBlank())
            assertTrue(
                "${it.id} explique le blocage sans dire quoi faire à la place",
                it.blocker.length > 40,
            )
        }
    }

    @Test fun `every installable file-based entry names a repository, a file and a host`() {
        // Un nom de fichier absent ou faux est ce qui rendait 404 sur Qwen 3 0.6B : le nom
        // déclaré avait été écrit d'après la convention d'un autre dépôt.
        LocalModels.all.filter { it.installable && it.runtime.requiresModelFile }.forEach {
            assertTrue("${it.id} sans dépôt", it.repository.isNotBlank())
            assertTrue("${it.id} sans nom de fichier", it.filename.isNotBlank())
            assertTrue("${it.id} sans hôte", it.host.isNotBlank())
            assertTrue(
                "${it.id} déclare un fichier qui n'est pas un .litertlm",
                it.filename.endsWith(".litertlm"),
            )
            assertTrue("${it.id} sans taille annoncée", it.approximateBytes > 0)
        }
    }

    @Test fun `no installable entry declares a hardware-specific build`() {
        // Les dépôts publient des variantes liées à un SoC (qualcomm, mediatek, tensor, intel) ou
        // au GPU. Elles ne tournent que sur ce matériel, et le moteur de cette version s'exécute
        // sur le processeur : en déclarer une transformerait le catalogue en devinette matérielle.
        // C'était le cas de Gemma 4 E2B, qui déclarait sa variante « -gpu ».
        val marqueurs = listOf("qualcomm", "mediatek", "mt69", "sm8", "tensor_g", "intel_",
            "-gpu", "_gpu", "-web", "qcs")
        LocalModels.all.filter { it.installable && it.runtime.requiresModelFile }.forEach { carte ->
            marqueurs.forEach { marqueur ->
                assertFalse(
                    "${carte.id} déclare ${carte.filename}, une variante matérielle",
                    carte.filename.contains(marqueur, ignoreCase = true),
                )
            }
        }
    }
}
