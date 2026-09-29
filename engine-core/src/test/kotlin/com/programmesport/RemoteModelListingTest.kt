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
}
