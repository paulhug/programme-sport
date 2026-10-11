package com.programmesport.place

import com.programmesport.place.PlaceIndexStore.Health
import com.programmesport.place.PlaceIndexStore.Install
import com.programmesport.place.PlaceIndexStore.PackMeta
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contre-exemples Work GEO-STORE-01/02/03 (PR #3 commentaire 6112272087 ; fixture Work tools/lab-compatibility/PlaceCounterexamples.kt
 * @ 9a11dd6), repris, plus chemins hostiles, liens symboliques et interruptions.
 */
class PlaceIndexStoreSecurityTest {
    private val bytes = GeoNamesIndexTest.bytes("FJ")
    private fun meta(pack: String, v: Int) = PackMeta(pack, v, PlaceIndexStore.sha256(bytes), bytes.size.toLong(), LocalDate.parse("2026-10-11"), "synthetic", "CC BY 4.0", PlaceIndexStore.GEONAMES_ATTRIBUTION_FR)
    private fun wire(m: PackMeta) = """{"pack":"${m.pack}","version":"${m.version}","sha256":"${m.sha256}","bytes":"${m.bytes}","dataDate":"${m.dataDate}","sourceSha256":"x","licence":"CC BY 4.0","attributionFr":"${m.attributionFr}"}"""
    private fun tmp() = Files.createTempDirectory("pis-sec").toFile()

    @Test fun `GEO-STORE-01 - schema invalide - aucune exception, refus honnete, manifeste intact`() {
        listOf("{}", "[]", "pas du json", """{"format":"autre/9","packs":{}}""", """{"format":"programme-sport-place-index/1","packs":[]}""", "").forEach { txt ->
            val root = tmp(); File(root, "manifest.json").writeText(txt)
            val s = PlaceIndexStore(root)
            val o = s.open(mapped = true)
            assertTrue(txt, o.indexes.isEmpty() && o.notesFr.any { "Manifeste des index illisible" in it })
            assertTrue(txt, s.install(ByteArrayInputStream(bytes), meta("FJ", 1)) is Install.Rejected)
            assertEquals("manifeste non écrasé", txt, File(root, "manifest.json").readText())
            assertFalse(s.rollback("FJ"))
        }
    }

    @Test fun `GEO-STORE-02 - entree invalide isolee, pack sain et attribution conserves`() {
        val root = tmp(); val s = PlaceIndexStore(root)
        assertTrue(s.install(ByteArrayInputStream(bytes), meta("fixture", 1)) is Install.Installed)
        val good = File(root, "manifest.json").readText()
        listOf("""{"active":{"pack":"broken"}}""", """"chaine"""", """{"active":${wire(meta("autre", 1))}}""", """{"active":${wire(meta("broken", 1)).replace(meta("x",1).sha256, "zz")}}""").forEach { bad ->
            File(root, "manifest.json").writeText(good.replace("\"packs\":{", "\"packs\":{\"broken\":$bad,"))
            val o = s.open(mapped = true)
            assertEquals(bad, Health.OK, o.health["fixture"]); assertEquals(Health.INVALID_ENTRY, o.health["broken"])
            assertTrue(o.attributionsFr.isNotEmpty()); assertTrue(o.notesFr.any { "invalide « broken »" in it })
        }
        // Une installation ultérieure conserve l'entrée invalide telle quelle (preuve), sans la « réparer ».
        assertTrue(s.install(ByteArrayInputStream(bytes), meta("FJ", 1)) is Install.Installed)
        assertTrue(File(root, "manifest.json").readText().contains("\"broken\""))
        assertTrue(s.install(ByteArrayInputStream(bytes), meta("broken", 2)) is Install.Rejected)
    }

    @Test fun `GEO-STORE-03 - manifeste altere - aucune operation hors du magasin`() {
        val parent = tmp(); val root = File(parent, "store").apply { mkdirs() }
        val outside = File(parent, "outside").apply { mkdirs() }; val sentinel = File(outside, "99.gnx").apply { writeBytes(bytes) }
        File(root, "packs/safe").mkdirs(); File(root, "packs/safe/1.gnx").writeBytes(bytes)
        listOf("../../outside", "../outside", "/abs/outside", "safe/../../../outside", "..", "").forEach { evil ->
            val m = meta("safe", 1)
            File(root, "manifest.json").writeText("""{"format":"programme-sport-place-index/1","packs":{"entry":{"active":${wire(meta("x", 99)).replace("\"pack\":\"x\"", "\"pack\":\"$evil\"")},"previous":${wire(m)}}}}""")
            val s = PlaceIndexStore(root)
            assertFalse(evil, s.rollback("entry")); assertTrue(evil, sentinel.isFile)
            assertEquals(Health.INVALID_ENTRY, s.open().health["entry"]); assertTrue(sentinel.isFile)
        }
    }

    @Test fun `liens symboliques - dossier ou fichier de pack lie hors du magasin refuse, rien supprime dehors`() {
        val parent = tmp(); val root = File(parent, "store"); val outside = File(parent, "outside").apply { mkdirs() }
        val sentinel = File(outside, "1.gnx").apply { writeBytes(bytes) }
        File(root, "packs").mkdirs(); Files.createSymbolicLink(File(root, "packs/FJ").toPath(), outside.toPath())
        val s = PlaceIndexStore(root)
        assertTrue(s.install(ByteArrayInputStream(bytes), meta("FJ", 2)) is Install.Rejected)
        assertTrue(sentinel.isFile); assertFalse(File(outside, "2.gnx").exists())
        // Manifeste pointant vers FJ/1 (lien) : entrée invalide, jamais ouverte ni supprimée.
        File(root, "manifest.json").writeText("""{"format":"programme-sport-place-index/1","packs":{"FJ":{"active":${wire(meta("FJ", 1))}}}}""")
        assertEquals(Health.INVALID_ENTRY, s.open().health["FJ"]); assertTrue(sentinel.isFile)
        // Fichier de pack lui-même lié.
        val root2 = File(parent, "store2"); File(root2, "packs/BA").mkdirs()
        Files.createSymbolicLink(File(root2, "packs/BA/1.gnx").toPath(), sentinel.toPath())
        File(root2, "manifest.json").writeText("""{"format":"programme-sport-place-index/1","packs":{"BA":{"active":${wire(meta("BA", 2))},"previous":${wire(meta("BA", 1))}}}}""")
        val s2 = PlaceIndexStore(root2)
        assertFalse(s2.rollback("BA")); assertTrue(sentinel.isFile)
    }

    @Test fun `interruptions - installation coupee puis retour arriere coupe - etat coherent`() {
        val root = tmp(); val s = PlaceIndexStore(root)
        assertTrue(s.install(ByteArrayInputStream(bytes), meta("FJ", 1)) is Install.Installed)
        val before = File(root, "manifest.json").readText()
        // Installation interrompue avant bascule : .part et manifeste temporaire orphelins.
        File(root, "packs/FJ/2.gnx.part").writeBytes(bytes.copyOf(100)); File(root, "manifest.json.tmp").writeText("{")
        val o = s.open(mapped = true)
        assertEquals(Health.OK, o.health["FJ"]); assertFalse(File(root, "packs/FJ/2.gnx.part").exists()); assertEquals(before, File(root, "manifest.json").readText())
        // Flux coupé en plein transfert : refus, rien ne change.
        val cut = object : java.io.InputStream() { var n = 0; override fun read(): Int = if (n++ < 500) 1 else throw java.io.IOException("coupure") }
        try { s.install(cut, meta("FJ", 2)) } catch (_: java.io.IOException) {}
        assertEquals(before, File(root, "manifest.json").readText()); assertFalse(File(root, "packs/FJ/2.gnx.part").exists())
        // Retour arrière interrompu après écriture du manifeste (ancien actif encore présent) : ouverture saine.
        assertTrue(s.install(ByteArrayInputStream(bytes), meta("FJ", 2)) is Install.Installed)
        assertTrue(s.rollback("FJ")); File(root, "packs/FJ/2.gnx").writeBytes(bytes)   // orphelin simulé
        assertEquals(Health.OK, s.open().health["FJ"]); assertEquals(1, s.manifest()["FJ"]!!.active.version)
    }

    @Test fun `controle positif - parcours nominal inchange`() {
        val s = PlaceIndexStore(tmp())
        assertTrue(s.install(ByteArrayInputStream(bytes), meta("FJ", 1)) is Install.Installed)
        assertTrue(s.install(ByteArrayInputStream(bytes), meta("FJ", 2)) is Install.Installed)
        assertTrue(s.rollback("FJ")); assertEquals(Health.OK, s.open(mapped = true).health["FJ"])
        assertTrue(s.readManifest().invalidEntries.isEmpty())
    }
}
