package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Le nom de fichier d'un modèle est un fait extérieur que ce dépôt ne peut pas vérifier. Ces
 * cas décrivent donc ce que l'application fait quand ce fait ne correspond pas à ce qu'elle
 * croyait — et le premier d'entre eux est « rien de spécial », ce qui est le but.
 */
class RemoteModelListingTest {

    private val treeShape = """
        [
          {"type":"file","oid":"a","size":584417280,"path":"Gemma3-1B-IT_q4_ekv4096.litertlm"},
          {"type":"file","oid":"b","size":1048576,"path":"README.md"},
          {"type":"directory","oid":"c","path":"assets"}
        ]
    """.trimIndent()

    private val siblingsShape = """
        {"id":"litert-community/Gemma3-1B-IT","sha":"abc",
         "siblings":[{"rfilename":"README.md"},{"rfilename":"Gemma3-1B-IT_q4_ekv4096.litertlm"}]}
    """.trimIndent()

    @Test fun `un listing en arbre rend les fichiers avec leur taille`() {
        val files = RemoteModelListing.parse(treeShape)
        assertEquals(2, files.size)
        assertEquals(584_417_280L, files.first { it.extension == "litertlm" }.sizeBytes)
    }

    @Test fun `un repertoire n'est pas un fichier`() {
        assertTrue(RemoteModelListing.parse(treeShape).none { it.path == "assets" })
    }

    @Test fun `un listing en siblings est compris aussi, sans taille`() {
        val files = RemoteModelListing.parse(siblingsShape)
        assertEquals(2, files.size)
        assertEquals(0L, files.first { it.extension == "litertlm" }.sizeBytes)
    }

    @Test fun `un texte qui n'est pas un listing ne fait rien echouer`() {
        assertEquals(emptyList<RemoteModelFile>(), RemoteModelListing.parse("<html>404</html>"))
        assertEquals(emptyList<RemoteModelFile>(), RemoteModelListing.parse(""))
        assertEquals(emptyList<RemoteModelFile>(), RemoteModelListing.parse("{\"error\":\"not found\"}"))
    }

    @Test fun `le nom declare est choisi tel quel quand il existe`() {
        val files = RemoteModelListing.parse(treeShape)
        assertEquals(
            "Gemma3-1B-IT_q4_ekv4096.litertlm",
            RemoteModelListing.choose(files, "Gemma3-1B-IT_q4_ekv4096.litertlm", 584_417_280L)?.path,
        )
    }

    @Test fun `une difference de casse ne fait pas echouer une installation`() {
        val files = RemoteModelListing.parse(treeShape)
        assertEquals(
            "Gemma3-1B-IT_q4_ekv4096.litertlm",
            RemoteModelListing.choose(files, "gemma3-1b-it_q4_ekv4096.LITERTLM", 584_417_280L)?.path,
        )
    }

    @Test fun `un nom inconnu retombe sur le seul fichier de la bonne extension`() {
        val files = RemoteModelListing.parse(treeShape)
        assertEquals(
            "Gemma3-1B-IT_q4_ekv4096.litertlm",
            RemoteModelListing.choose(files, "un-nom-que-j-ai-invente.litertlm", 584_417_280L)?.path,
        )
    }

    /** Le cas qui décide de la valeur produit : un dépôt qui publie six quantifications. */
    @Test fun `entre plusieurs variantes, la taille annoncee designe la bonne`() {
        val files = listOf(
            RemoteModelFile("model_q8_ekv4096.litertlm", 2_040_000_000L),
            RemoteModelFile("model_q4_ekv1280.litertlm", 584_000_000L),
            RemoteModelFile("model_f32.litertlm", 4_000_000_000L),
        )
        assertEquals(
            "model_q4_ekv1280.litertlm",
            RemoteModelListing.choose(files, "absent.litertlm", 584_417_280L)?.path,
        )
    }

    @Test fun `sans taille annoncee, le choix reste stable plutot qu'arbitraire`() {
        val files = listOf(
            RemoteModelFile("b.litertlm", 0L),
            RemoteModelFile("a.litertlm", 0L),
        )
        assertEquals("a.litertlm", RemoteModelListing.choose(files, "absent.litertlm", 0L)?.path)
    }

    @Test fun `aucun fichier de la bonne extension ne se devine pas`() {
        val files = listOf(RemoteModelFile("README.md", 10L), RemoteModelFile("config.json", 20L))
        assertNull(RemoteModelListing.choose(files, "modele.litertlm", 500_000_000L))
        assertNull(RemoteModelListing.choose(emptyList(), "modele.litertlm", 500_000_000L))
    }

    /** Une carte de catalogue sans nom de fichier n'a rien à résoudre : ne rien inventer. */
    @Test fun `un nom declare sans extension ne choisit rien`() {
        val files = RemoteModelListing.parse(treeShape)
        assertNull(RemoteModelListing.choose(files, "", 1L))
    }

    // ------------------------------------------------------------------------------------
    // L'empreinte publiee par le depot. Mesure du 2 octobre 2026 : l'API rend, pour chaque
    // fichier LFS, un bloc `lfs: {sha256, size, pointerSize}`. La lire permet de verifier
    // AUTOMATIQUEMENT, au lieu de demander a quelqu'un de comparer 64 caracteres sur un
    // telephone — ce qui n'etait pas une verification.
    // ------------------------------------------------------------------------------------

    @Test fun `the digest published next to a file is read`() {
        val reel = """
            {"siblings":[
              {"rfilename":"Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm","size":344671744,
               "lfs":{"sha256":"03e7da1eb1108b50dffaa9bb52cc7bcbad2eb0c66ca990267f480c1e545d2856",
                      "size":344671744,"pointerSize":135}}
            ]}
        """.trimIndent()
        val fichier = RemoteModelListing.parse(reel).single()
        assertEquals(344671744L, fichier.sizeBytes)
        assertEquals(
            "03e7da1eb1108b50dffaa9bb52cc7bcbad2eb0c66ca990267f480c1e545d2856",
            fichier.sha256,
        )
    }

    @Test fun `an oid carrying its algorithm prefix is accepted`() {
        // L'arbre rend `oid`, parfois prefixe. Choisir un seul nom au hasard couterait une
        // empreinte perdue et une confirmation inutile demandee a l'utilisateur.
        val arbre = """
            [{"type":"file","path":"m.litertlm","size":10,
              "lfs":{"oid":"sha256:03E7DA1EB1108B50DFFAA9BB52CC7BCBAD2EB0C66CA990267F480C1E545D2856"}}]
        """.trimIndent()
        assertEquals(
            "03e7da1eb1108b50dffaa9bb52cc7bcbad2eb0c66ca990267f480c1e545d2856",
            RemoteModelListing.parse(arbre).single().sha256,
        )
    }

    @Test fun `anything that is not a sha256 is ignored rather than trusted`() {
        // Une valeur trop courte, trop longue ou non hexadecimale n'est pas une empreinte. La
        // retenir ferait echouer toutes les installations avec un message d'integrite faux.
        listOf("", "abc", "zz" + "0".repeat(62), "0".repeat(63), "0".repeat(65)).forEach { valeur ->
            val texte = """[{"type":"file","path":"m.litertlm","lfs":{"sha256":"$valeur"}}]"""
            assertNull(
                "« $valeur » ne doit pas être pris pour une empreinte",
                RemoteModelListing.parse(texte).single().sha256,
            )
        }
    }

    @Test fun `a listing without any digest still yields the file`() {
        // Tous les depots ne publient pas d'empreinte. L'absence doit laisser l'installation
        // possible, avec la confirmation manuelle en repli — jamais la bloquer.
        val sans = """[{"type":"file","path":"m.litertlm","size":7}]"""
        val fichier = RemoteModelListing.parse(sans).single()
        assertEquals("m.litertlm", fichier.path)
        assertNull(fichier.sha256)
    }
}
