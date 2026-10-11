package com.programmesport.place

import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import org.junit.Assert.assertTrue
import org.junit.Test

/** Les trois contrôles Work tels quels (API v1 seulement) : rouges sur 241a983, verts après correctif. */
class GeoStoreRedTest {
    private val b = GeoNamesIndexTest.bytes("FJ")
    private fun meta(p: String, v: Int) = PlaceIndexStore.PackMeta(p, v, PlaceIndexStore.sha256(b), b.size.toLong(), LocalDate.parse("2026-10-11"), "synthetic", "CC BY 4.0", PlaceIndexStore.GEONAMES_ATTRIBUTION_FR)
    private fun w(m: PlaceIndexStore.PackMeta) = """{"pack":"${m.pack}","version":"${m.version}","sha256":"${m.sha256}","bytes":"${m.bytes}","dataDate":"2026-10-11","sourceSha256":"s","licence":"l","attributionFr":"a"}"""
    @Test fun `GEO-STORE-01`() { val r = Files.createTempDirectory("r1").toFile(); File(r, "manifest.json").writeText("{}")
        assertTrue(runCatching { PlaceIndexStore(r).open(mapped = true) }.isSuccess) }
    @Test fun `GEO-STORE-02`() { val r = Files.createTempDirectory("r2").toFile(); val s = PlaceIndexStore(r); s.install(ByteArrayInputStream(b), meta("fixture", 1))
        val f = File(r, "manifest.json"); f.writeText(f.readText().replace("\"packs\":{", "\"packs\":{\"broken\":{\"active\":{\"pack\":\"broken\"}},"))
        assertTrue(runCatching { s.open(mapped = true) }.getOrNull()?.indexes?.containsKey("fixture") == true) }
    @Test fun `GEO-STORE-03`() { val p = Files.createTempDirectory("r3").toFile(); val r = File(p, "a/store").apply { mkdirs() }
        val sentinel = File(p, "outside/99.gnx").apply { parentFile.mkdirs(); writeBytes(b) }
        File(r, "packs/safe").mkdirs(); File(r, "packs/safe/1.gnx").writeBytes(b)
        File(r, "manifest.json").writeText("""{"format":"programme-sport-place-index/1","packs":{"entry":{"active":${w(meta("../../../outside", 99))},"previous":${w(meta("safe", 1))}}}}""")
        runCatching { PlaceIndexStore(r).rollback("entry") }
        assertTrue("sentinelle supprimée hors du magasin", sentinel.isFile) }
}
