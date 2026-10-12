package com.programmesport.place

import com.programmesport.place.PlaceIndexStore.Freshness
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

/** Packs d'index versionnés : installation atomique, empreintes, retour arrière, corruption, péremption, attribution. */
class PlaceIndexStoreTest {
    private val base = GeoNamesIndexTest.bytes("base"); private val fr = GeoNamesIndexTest.bytes("FR"); private val fj = GeoNamesIndexTest.bytes("FJ")
    private fun meta(pack: String, v: Int, b: ByteArray, date: String = "2026-10-11") =
        PackMeta(pack, v, PlaceIndexStore.sha256(b), b.size.toLong(), LocalDate.parse(date), "9c6c6ea1", "CC BY 4.0", PlaceIndexStore.GEONAMES_ATTRIBUTION_FR)
    private fun store() = PlaceIndexStore(Files.createTempDirectory("pis").toFile())
    private fun inst(s: PlaceIndexStore, b: ByteArray, m: PackMeta) = s.install(ByteArrayInputStream(b), m)

    @Test fun `packs par pays installes separement, recherche combinee, attribution`() {
        val s = store()
        listOf("base" to base, "FR" to fr, "FJ" to fj).forEach { (p, b) -> assertTrue(inst(s, b, meta(p, 1, b)) is Install.Installed) }
        val o = s.open()
        assertEquals(setOf("base", "FR", "FJ"), o.indexes.keys)
        assertTrue(o.attributionsFr.single().contains("CC BY 4.0"))
        val w = WorldPlaceSearch(o.indexes.values.toList())
        assertEquals("05026", w.search("Ceillac").groups.first().representative.communeCode)       // pack FR
        assertTrue(w.search("Taveuni").groups.any { it.representative.countryCode == "FJ" })        // pack FJ
        assertEquals("CH", w.search("Genève").groups.first().representative.countryCode)            // pack base
    }

    @Test fun `empreinte, taille, contenu illisible, version non plus recente - refus sans aucun changement`() {
        val s = store(); inst(s, fr, meta("FR", 2, fr)); val before = s.manifest()
        val bad = fr.copyOf().also { it[100] = (it[100] + 1).toByte() }
        assertTrue((inst(s, bad, meta("FR", 3, fr)) as Install.Rejected).reasonFr.contains("SHA-256"))
        assertTrue((inst(s, fr.copyOf(fr.size - 1), meta("FR", 3, fr)) as Install.Rejected).reasonFr.contains("Taille"))
        val junk = ByteArray(5000) { 7 }
        assertTrue((inst(s, junk, meta("FR", 3, junk)) as Install.Rejected).reasonFr.contains("illisible"))
        assertTrue(inst(s, fr, meta("FR", 2, fr)) is Install.Rejected)
        assertTrue(inst(s, fr, meta("FR", 1, fr)) is Install.Rejected)
        assertEquals(before, s.manifest())
        assertEquals(Health.OK, s.open().health["FR"])
    }

    @Test fun `ouverture projetee - memes reponses, et un index ouvert survit a la mise a jour puis la purge`() {
        val s = store()
        listOf("base" to base, "FR" to fr).forEach { (p, b) -> inst(s, b, meta(p, 1, b)) }
        val heap = WorldPlaceSearch(s.open().indexes.values.toList())
        val opened = s.open(mapped = true)
        assertTrue(opened.indexes.values.all { it.storage == "mapped" })
        val mapped = WorldPlaceSearch(opened.indexes.values.toList())
        listOf("Ceillac", "Genève", "Paris", "東京", "s").forEach { q -> assertEquals(q, heap.search(q).groups, mapped.search(q).groups) }
        // Deux mises à jour : la v1 projetée est supprimée du disque (purge) ; la projection ouverte reste lisible.
        inst(s, fr, meta("FR", 2, fr)); inst(s, fr, meta("FR", 3, fr))
        assertEquals("05026", mapped.search("Ceillac").groups.first().representative.communeCode)
        // Pack illisible mais d'empreinte correcte : refusé à l'installation sans charger l'index dans le tas.
        val junk = ByteArray(4096) { 7 }
        assertTrue(inst(s, junk, meta("FJ", 1, junk)) is Install.Rejected)
    }

    @Test fun `mise a jour puis retour arriere, purge des versions anciennes`() {
        val s = store(); val root = File(s.javaClass.getDeclaredField("root").apply { isAccessible = true }.get(s) as File, "packs/FR")
        inst(s, fr, meta("FR", 1, fr)); inst(s, fr, meta("FR", 2, fr)); inst(s, fr, meta("FR", 3, fr))
        assertEquals(setOf("2.gnx", "3.gnx"), root.list()!!.toSet())
        assertEquals(2, s.manifest()["FR"]!!.previous!!.version)
        assertTrue(s.rollback("FR")); assertEquals(2, s.manifest()["FR"]!!.active.version)
        assertFalse("une seule marche arrière", s.rollback("FR"))
        assertEquals(Health.OK, s.open().health["FR"])
    }

    @Test fun `corruption sur disque, fichier absent, manifeste temporaire orphelin - pack ecarte, autres utilisables`() {
        val s = store(); inst(s, base, meta("base", 1, base)); inst(s, fj, meta("FJ", 1, fj))
        val dir = s.javaClass.getDeclaredField("root").apply { isAccessible = true }.get(s) as File
        File(dir, "packs/FJ/1.gnx").let { f -> val b = f.readBytes(); b[b.size / 2] = (b[b.size / 2] + 1).toByte(); f.writeBytes(b) }
        File(dir, "manifest.json.tmp").writeText("{tronqué")   // écriture interrompue avant le renommage
        val o = s.open()
        assertEquals(Health.CORRUPT, o.health["FJ"]); assertEquals(Health.OK, o.health["base"])
        assertEquals(setOf("base"), o.indexes.keys); assertTrue(o.notesFr.single().contains("FJ"))
        assertFalse(File(dir, "manifest.json.tmp").exists())
        File(dir, "packs/base/1.gnx").delete()
        assertEquals(Health.MISSING, s.open().health["base"])
        File(dir, "manifest.json").writeText("pas du json")
        assertTrue("manifeste illisible = aucun pack, jamais d'exception", s.open().indexes.isEmpty())
    }

    @Test fun `peremption - catalogue plus recent, donnees anciennes, non installe`() {
        val s = store(); inst(s, fr, meta("FR", 4, fr, "2025-01-01"))
        assertEquals(Freshness.UPDATE_AVAILABLE, s.freshness("FR", 5, LocalDate.parse("2025-02-01")))
        assertEquals(Freshness.CURRENT, s.freshness("FR", 4, LocalDate.parse("2025-02-01")))
        assertEquals(Freshness.STALE, s.freshness("FR", null, LocalDate.parse("2026-10-11")))
        assertEquals(Freshness.NOT_INSTALLED, s.freshness("JP", 1, LocalDate.parse("2026-10-11")))
    }

    @Test fun `nom de pack hostile refuse`() {
        val s = store()
        assertTrue(runCatching { inst(s, fr, meta("../../etc", 1, fr)) }.isFailure)
    }
}
