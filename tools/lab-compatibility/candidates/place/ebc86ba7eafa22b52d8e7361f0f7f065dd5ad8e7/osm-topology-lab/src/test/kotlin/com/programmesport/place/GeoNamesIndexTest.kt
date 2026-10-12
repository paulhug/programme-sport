package com.programmesport.place

import com.programmesport.GeoPoint
import com.programmesport.place.PlaceSearch.Category
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Index GeoNames hors ligne sur la fixture dérivée (3 211 lieux réels : cas adverses choisis d'avance + 3 198 tirés au
 * hasard, graine fixe). GeoNames CC BY 4.0. Aucun accès réseau : l'index n'utilise que java.io.
 */
class GeoNamesIndexTest {
    companion object {
        private fun res(n: String) = javaClass.getResource("/geonames/$n")!!.readText().lineSequence()
        fun build(vararg packs: String): Pair<GeoNamesIndex, Int> {
            val bytes = ByteArrayOutputStream()
            GeoNamesIndex.build(packs.map { it to res("fixture-$it.tsv").filter { l -> l.isNotBlank() } }, GeoNamesIndex.adminNames(res("admin1.txt")),
                GeoNamesIndex.adminNames(res("admin2.txt")), GeoNamesIndex.countryNames(res("countryInfo.txt")), bytes)
            return GeoNamesIndex.load(ByteArrayInputStream(bytes.toByteArray())) to bytes.size()
        }
        fun bytes(vararg packs: String): ByteArray = ByteArrayOutputStream().also { b ->
            GeoNamesIndex.build(packs.map { it to res("fixture-$it.tsv").filter { l -> l.isNotBlank() } }, GeoNamesIndex.adminNames(res("admin1.txt")),
                GeoNamesIndex.adminNames(res("admin2.txt")), GeoNamesIndex.countryNames(res("countryInfo.txt")), b) }.toByteArray()
        val all by lazy { build("base", "FR", "FJ").first }
    }
    private fun g(q: String, idx: GeoNamesIndex = all, around: GeoPoint? = null) = PlaceSearch.group(q, idx.find(q, 15), around)
        .also { it.take(5).forEach { x -> println("GN « $q » → ${x.titleFr} — ${x.subtitleFr} [${x.representative.category} ${x.match}] ${x.representative.rawCategories.lastOrNull()}") } }

    @Test fun `Springfield et San Jose - homonymes conserves, lignes toutes distinctes`() {
        val s = g("Springfield"); assertTrue(s.size >= 5); assertEquals(s.size, s.map { it.subtitleFr }.toSet().size)
        val sj = g("San José"); assertTrue(sj.map { it.representative.countryCode }.toSet().size >= 3)
        assertEquals(sj.size, sj.map { it.subtitleFr }.toSet().size)
    }

    @Test fun `Geneve, Geneve, Genf - la ville suisse d'abord par population`() {
        listOf("Genève", "Geneve", "Genf").forEach { q -> val r = g(q).first(); assertEquals(q, "CH", r.representative.countryCode); assertEquals(Category.COMMUNE, r.representative.category) }
    }

    @Test fun `ecritures non latines et translitterations - donnees GeoNames`() {
        assertEquals("JP", g("東京").first().representative.countryCode)
        listOf("Москва", "Moskva", "Moscou").forEach { q -> val r = g(q).first(); assertEquals(q, "RU", r.representative.countryCode); assertTrue(r.representative.sourceScore!! > 1e7) }
        assertEquals("GR", g("Αθήνα").first().representative.countryCode)
        assertTrue("nom trouvé conservé", all.find("東京").first().rawCategories.any { it.contains("東京") })
    }

    @Test fun `antimeridien, haute latitude, sud, minuscules, introuvable`() {
        assertEquals("FJ", g("Suva").first().representative.countryCode)
        val tav = all.find("Taveuni").first { it.category == Category.LOCALITY }
        assertTrue(tav.point.lon < -179.9); assertEquals(PlaceSearch.Precision.LOCALITY, tav.precision)
        assertTrue(g("Longyearbyen").first().representative.point.lat > 78)
        assertEquals("AR", g("Ushuaia").first().representative.countryCode)
        assertTrue(all.find("xyzzyqwv").isEmpty())
        // Ceillac (≈ 300 hab.) : absent de la base mondiale (cities500), présent avec le pack régional FR.
        assertTrue(build("base").first.find("Ceillac").isEmpty())
        val c = all.find("Ceillac")
        assertEquals("doublon interne P.PPL/A.ADM4 retiré sur admin4 explicite", 1, c.size)
        assertEquals("05026", c.single().communeCode); assertEquals("05026", c.single().explicitIds["insee"])
    }

    @Test fun `prefixe local et filtre pays`() {
        assertTrue(all.find("gene", 30).any { it.countryCode == "CH" && it.name == "Geneva" })
        assertTrue(all.find("москв").any { it.countryCode == "RU" })
        assertTrue(all.find("Paris", 30, countryCode = "US").all { it.countryCode == "US" })
    }

    @Test fun `fusion - identifiants explicites seulement, categorie compatible`() {
        val osm = OsmGeocoding.fromNominatim(javaClass.getResource("/geocoding-osm/nominatim-paris-extratags.json")!!.readText())
        val m = PlaceMerge.merge("Paris", emptyList(), osm, geonames = all.find("Paris", 15))
        val paris = m.groups.first { g -> g.members.any { it.explicitIds["wikidata"] == "Q90" && it.source.startsWith("GeoNames") } }
        assertTrue("GeoNames + OSM réunis par Q90", paris.members.any { it.source.startsWith("OpenStreetMap") })
        assertTrue("le département OSM (Q90 aussi) reste à part", paris.members.none { it.category == Category.ADMIN_AREA })
        assertTrue("département et arrondissement OSM jamais réunis", m.groups.none { g -> g.members.mapNotNull { it.explicitIds["wikidata"] }.toSet().size > 1 })
        val ign = PlaceSearch.fromIgnSearch(javaClass.getResource("/geocoding/search-ceillac.json")!!.readText())
        val c = PlaceMerge.merge("Ceillac", ign, OsmGeocoding.fromNominatim(javaClass.getResource("/geocoding-osm/nominatim-ceillac.json")!!.readText()), geonames = all.find("Ceillac"))
        val commune = c.groups.filter { it.titleFr == "Ceillac" && it.representative.category == Category.COMMUNE }
        println("GN fusion Ceillac : ${commune.map { g -> g.members.map { it.source } }} doublons ${c.possibleDuplicates.map { it.noteFr }}")
        assertTrue(commune.any { g -> g.members.map { it.source.substringBefore(' ') }.toSet() == setOf("IGN", "GeoNames") })
        assertTrue("OSM sans identifiant : ligne à part, doublon possible", c.possibleDuplicates.isNotEmpty())
        assertTrue(c.attributionsFr.containsAll(listOf(GeoNamesIndex.ATTRIBUTION, OsmGeocoding.ATTRIBUTION)))
    }

    @Test fun `placement - un centre GeoNames n'est jamais confirmable sans placement manuel`() {
        val gs = g("Longyearbyen")
        var s = PlacementFlow.reduce(PlacementFlow.State(), PlacementFlow.Event.Results("Longyearbyen", gs)).state
        s = PlacementFlow.reduce(s, PlacementFlow.Event.Select(gs.first().id)).state
        assertEquals(gs.first().representative.point, s.mapCenter)
        assertNotNull(PlacementFlow.reduce(s, PlacementFlow.Event.Confirm).refusalFr)
        s = PlacementFlow.reduce(s, PlacementFlow.Event.Place(GeoPoint(78.2232, 15.6267))).state
        assertEquals(PlacementFlow.Basis.USER_PLACED, PlacementFlow.reduce(s, PlacementFlow.Event.Confirm).state.confirmed!!.basis)
    }

    @Test fun `format - relecture fidele, fichier altere refuse, chaque lieu retrouvable par son nom`() {
        val (idx, size) = build("base", "FR", "FJ")
        println("GN fixture : ${idx.size} lieux, ${idx.keyCount} clés, $size octets")
        try { GeoNamesIndex.load(ByteArrayInputStream(ByteArray(64))); fail() } catch (_: IllegalArgumentException) {}
        val names = javaClass.getResource("/geonames/fixture-base.tsv")!!.readText().lines().filter { it.isNotBlank() }.map { it.split('\t') }
        names.forEach { c -> assertTrue(c[1], idx.search(c[1], 2000, scanCap = 200_000).any { h -> idx.geonameId(h.place) == c[0].toInt() }) }
        assertFalse(File("src/main/kotlin/com/programmesport/place/GeoNamesIndex.kt").readText().contains("java.net"))
        assertNull(idx.find("").firstOrNull())
    }
}

/** Variante fichier projeté : réponses identiques à la variante tas, fichiers abîmés refusés. */
class GeoNamesMappedIndexTest {
    private val f = java.io.File.createTempFile("gnx", ".gnx").apply { deleteOnExit(); writeBytes(GeoNamesIndexTest.bytes("base", "FR", "FJ")) }
    @Test fun `projection - memes reponses que le tas sur les cas adverses`() {
        val m = GeoNamesIndex.map(f); val h = GeoNamesIndexTest.all
        org.junit.Assert.assertEquals("mapped", m.storage); org.junit.Assert.assertEquals(h.size, m.size); org.junit.Assert.assertEquals(h.keyCount, m.keyCount)
        listOf("Springfield", "San José", "Genève", "Geneve", "Genf", "東京", "Москва", "Moskva", "Αθήνα", "Suva", "Taveuni", "Longyearbyen", "Ushuaia",
            "Ceillac", "Paris", "Bombay", "s", "", "xyzzyqwv").forEach { q ->
            org.junit.Assert.assertEquals(q, h.find(q), m.find(q)); org.junit.Assert.assertEquals(q, h.find(q, countryCode = "FR"), m.find(q, countryCode = "FR")) }
    }
    @Test fun `projection - fichier tronque ou etranger refuse`() {
        val b = f.readBytes()
        listOf(b.copyOf(b.size - 3), b.copyOf(100), ByteArray(64), b + byteArrayOf(0)).forEach { bad ->
            val t = java.io.File.createTempFile("gnxbad", ".gnx").apply { deleteOnExit(); writeBytes(bad) }
            try { GeoNamesIndex.map(t); org.junit.Assert.fail("accepté : ${bad.size}") } catch (_: IllegalArgumentException) {}
        }
    }
}
