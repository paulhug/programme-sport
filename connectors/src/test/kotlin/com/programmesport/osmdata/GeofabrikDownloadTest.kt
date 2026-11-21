package com.programmesport.osmdata

import com.programmesport.MapChannel
import com.programmesport.MapNetworkPolicy
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class GeofabrikDownloadTest {
    @get:Rule val tmp = TemporaryFolder()
    private val region = OsmRegionCatalog.byId("europe/france/corse")!!
    private val payload = ByteArray(300_000) { (it % 251).toByte() }
    private val md5 = java.security.MessageDigest.getInstance("MD5").digest(payload).joinToString("") { "%02x".format(it) }
    private val ranges = mutableListOf<String?>()

    private inner class Wire(url: URL) : HttpURLConnection(url) {
        private fun from() = getRequestProperty("Range")?.removePrefix("bytes=")?.removeSuffix("-")?.toInt() ?: 0
        override fun getResponseCode(): Int = if (url.path.endsWith(".md5")) 200 else if (getRequestProperty("Range") != null) 206 else 200
        override fun getInputStream() = if (url.path.endsWith(".md5")) ByteArrayInputStream("$md5  corse-latest.osm.pbf\n".toByteArray()) else {
            ranges += getRequestProperty("Range")
            ByteArrayInputStream(payload.copyOfRange(from(), payload.size))
        }
        override fun getHeaderField(name: String?): String? =
            if (name == "Content-Length" && !url.path.endsWith(".md5")) (payload.size - from()).toString() else null
        override fun connect() {}
        override fun disconnect() {}
        override fun usingProxy() = false
        override fun getOutputStream() = ByteArrayOutputStream()
    }

    @Test fun onlyCatalogExtractsArePermitted() {
        assertEquals(OsmModules.HOST, MapNetworkPolicy.url(region.pbfUrl, MapChannel.OSM_EXTRACT).host)
        assertEquals(OsmModules.HOST, MapNetworkPolicy.url(region.md5Url, MapChannel.OSM_EXTRACT).host)
        for (bad in listOf("https://download.geofabrik.de/europe/france/inconnue-latest.osm.pbf", "https://download.geofabrik.de/index-v1.json",
            "https://example.org/europe/france/corse-latest.osm.pbf", "https://download.geofabrik.de/europe/france/corse-latest.osm.pbf?x=1"))
            assertThrows(bad, IllegalArgumentException::class.java) { MapNetworkPolicy.url(bad, MapChannel.OSM_EXTRACT) }
        for (r in OsmRegionCatalog.ALL) MapNetworkPolicy.url(r.pbfUrl, MapChannel.OSM_EXTRACT)
    }

    @Test fun aPartialFileResumesWithRangeAndIsCheckedByMd5(): Unit = runBlocking {
        val partial = tmp.newFile("corse.part").apply { writeBytes(payload.copyOfRange(0, 100_000)) }
        val r = GeofabrikDownload(open = { Wire(it) }, sleep = {}).fetch(region, partial) { _, _ -> } as GeofabrikDownload.Result.Done
        assertEquals(listOf<String?>("bytes=100000-"), ranges)
        assertEquals(md5, r.md5)
        assertArrayEquals(payload, partial.readBytes())
    }

    @Test fun aWrongSumDeletesTheFile(): Unit = runBlocking {
        val partial = tmp.newFile("corse2.part").apply { writeBytes(ByteArray(10) { 7 }) } // préfixe faux : la somme finale diffère
        val r = GeofabrikDownload(open = { Wire(it) }, sleep = {}).fetch(region, partial) { _, _ -> }
        assertTrue(r is GeofabrikDownload.Result.Failed)
        assertFalse(partial.exists())
    }

    @Test fun aFullPhoneIsNeverFilledAndKeepsItsPartial(): Unit = runBlocking {
        val partial = tmp.newFile("corse3.part").apply { writeBytes(payload.copyOfRange(0, 1000)) }
        val r = GeofabrikDownload(open = { Wire(it) }, sleep = {}, freeBytes = { GeofabrikDownload.HEADROOM_BYTES }).fetch(region, partial) { _, _ -> }
        r as GeofabrikDownload.Result.Failed
        assertFalse(r.retryable); assertTrue(r.reasonFr, r.reasonFr.contains("place libre"))
        assertEquals(1000L, partial.length())
    }

    @Test fun aRangeRefusedAfterRepublicationRestartsFromZero(): Unit = runBlocking {
        val partial = tmp.newFile("corse4.part").apply { writeBytes(payload) }
        val r = GeofabrikDownload(open = { object : HttpURLConnection(it) {
            override fun getResponseCode() = if (url.path.endsWith(".md5")) 200 else 416
            override fun getInputStream() = ByteArrayInputStream("$md5  x\n".toByteArray())
            override fun connect() {}; override fun disconnect() {}; override fun usingProxy() = false
        } }, sleep = {}).fetch(region, partial) { _, _ -> }
        assertTrue((r as GeofabrikDownload.Result.Failed).retryable)
        assertFalse(partial.exists())
    }

    @Test fun theLatestRedirectToADatedExtractIsFollowedAndRechecked(): Unit = runBlocking {
        val partial = File(tmp.root, "corse5.part")
        val seen = mutableListOf<String>()
        val r = GeofabrikDownload(open = { u -> seen += u.path
            if (u.path.endsWith("-latest.osm.pbf")) object : HttpURLConnection(u) {
                override fun getResponseCode() = 301
                override fun getHeaderField(name: String?) = if (name == "Location") "/europe/france/corse-251120.osm.pbf" else null
                override fun connect() {}; override fun disconnect() {}; override fun usingProxy() = false
            } else Wire(u) }, sleep = {}, freeBytes = { Long.MAX_VALUE }).fetch(region, partial) { _, _ -> }
        assertTrue(r.toString(), r is GeofabrikDownload.Result.Done)
        assertTrue(seen.toString(), "/europe/france/corse-251120.osm.pbf" in seen)
    }

    @Test fun aRedirectOutsideTheCatalogIsRefused(): Unit = runBlocking {
        val partial = File(tmp.root, "corse6.part")
        val r = GeofabrikDownload(open = { u ->
            if (u.path.endsWith("-latest.osm.pbf")) object : HttpURLConnection(u) {
                override fun getResponseCode() = 302
                override fun getHeaderField(name: String?) = if (name == "Location") "https://example.org/corse.osm.pbf" else null
                override fun connect() {}; override fun disconnect() {}; override fun usingProxy() = false
            } else Wire(u) }, sleep = {}, freeBytes = { Long.MAX_VALUE }).fetch(region, partial) { _, _ -> }
        r as GeofabrikDownload.Result.Failed
        assertFalse(r.retryable); assertTrue(r.reasonFr, r.reasonFr.contains("example.org"))
    }

    @Test fun the2026NestedLayoutAndTheWorldCatalogAreAdmitted() {
        for (ok in listOf("https://download.geofabrik.de/europe/andorra/andorra-latest.osm.pbf.md5",
            "https://download.geofabrik.de/europe/france/corse/corse-latest.osm.pbf",
            "https://download.geofabrik.de/north-america/us/california-latest.osm.pbf"))
            MapNetworkPolicy.url(ok, MapChannel.OSM_EXTRACT)
        for (bad in listOf("https://download.geofabrik.de/europe/andorra/corse-latest.osm.pbf",
            "https://download.geofabrik.de/europe/atlantis/atlantis-latest.osm.pbf"))
            assertThrows(bad, IllegalArgumentException::class.java) { MapNetworkPolicy.url(bad, MapChannel.OSM_EXTRACT) }
        assertTrue(OsmRegionCatalog.ALL.map { it.groupFr }.toSet().containsAll(setOf("Asie", "Afrique", "Amérique du Nord", "Océanie")))
        assertEquals(OsmRegionCatalog.ALL.size, OsmRegionCatalog.ALL.map { it.id }.toSet().size)
    }
}
