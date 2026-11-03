package com.programmesport.adaptive

import com.programmesport.MapTileResponse
import java.io.File
import java.nio.file.Files
import java.util.Base64
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real bounded cache files and fresh instances, not native SDK pixels or process durability. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class MapLibreRasterContentCacheTest {
    private val url=MapLayer.OSM.url(8505,5831,14)
    private val image=Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aY1cAAAAASUVORK5CYII=")
    private fun fixture(block:(File)->Unit) {
        val root=Files.createTempDirectory("SYNTHETIC-raster-cache-").toFile()
        check(root.parentFile.canonicalFile==File(System.getProperty("java.io.tmpdir")).canonicalFile)
        check(!Files.isSymbolicLink(root.toPath()))
        try {block(root)} finally {root.deleteRecursively()}
    }
    private fun response(policy:String="max-age=60",age:Long=0)=MapTileResponse(200,image,etag="SYNTHETIC",
        cacheControl=policy,ageSeconds=age)

    @Test fun aFreshAuthorizedRepresentationSurvivesANewCacheInstanceWithoutKeepingTheUrlOrOwner()=fixture {root->
        val dir=File(root,"cache")
        val first=MapLibreRasterContentCache(dir,nowMillis={1000L})
        assertTrue(first.keep(url,response()))
        val again=MapLibreRasterContentCache(dir,nowMillis={1000L})
        val read=requireNotNull(again.read(url))
        assertArrayEquals(image,read.body)
        assertEquals("SYNTHETIC",read.etag)
        assertEquals(0,read.downloadedBytes)
        assertEquals("max-age=60",read.cacheControlForDelivery())
        val files=dir.listFiles()!!.toList()
        assertEquals(1,files.size)
        assertTrue(files.single().name.matches(Regex("[0-9a-f]{64}\\.tile")))
        val bytes=files.single().readBytes().toString(Charsets.ISO_8859_1)
        assertFalse(bytes.contains(url));assertFalse(bytes.contains("__ps_map_view"))
    }

    @Test fun theOriginalServerDeadlineAndAgeAreNotResetByReopenOrRead()=fixture {root->
        var now=10_000L
        val dir=File(root,"cache")
        assertTrue(MapLibreRasterContentCache(dir,nowMillis={now}).keep(url,response(age=58)))
        now=11_000L
        assertEquals("max-age=1",MapLibreRasterContentCache(dir,nowMillis={now}).read(url)!!.cacheControlForDelivery())
        now=12_000L
        assertNull(MapLibreRasterContentCache(dir,nowMillis={now}).read(url))
        now=10_000L
        val cache=MapLibreRasterContentCache(dir,nowMillis={now})
        assertTrue(cache.keep(url,response()))
        now=9_999L
        assertNull(cache.read(url))
    }

    @Test fun noStoreAmbiguousExpiredAndUnknownFreshnessRetireThePreviousCopy()=fixture {root->
        val cache=MapLibreRasterContentCache(File(root,"cache"),nowMillis={1000L})
        for(policy in listOf("no-store, max-age=60","no-cache, max-age=60","","max-age=60, max-age=120","max-age=9223372036854775807")) {
            assertTrue(cache.keep(url,response()))
            assertFalse(policy,cache.keep(url,response(policy)))
            assertNull(policy,cache.read(url))
        }
        assertTrue(cache.keep(url,response()))
        assertFalse(cache.keep(url,MapTileResponse(429,ByteArray(0),retryAfter="120")))
        assertNull(cache.read(url))
    }

    @Test fun corruptMisboundAndOverBudgetContentCannotBecomeAReadableTile()=fixture {root->
        val dir=File(root,"cache")
        val cache=MapLibreRasterContentCache(dir,maxBytes=4096,maxEntries=2,nowMillis={1000L})
        repeat(3) {x->assertTrue(cache.keep(MapLayer.OSM.url(8505+x,5831,14),response()))}
        assertTrue(dir.listFiles()!!.size<=2)
        assertTrue(dir.listFiles()!!.sumOf {it.length()}<=4096)
        val found=(0..2).map {MapLayer.OSM.url(8505+it,5831,14)}.first {cache.read(it)!=null}
        val key=java.security.MessageDigest.getInstance("SHA-256").digest(found.toByteArray())
            .joinToString("") {"%02x".format(it)}
        val file=File(dir,key+".tile")
        val bytes=file.readBytes();bytes[bytes.lastIndex]=(bytes.last().toInt() xor 1).toByte();file.writeBytes(bytes)
        assertNull(cache.read(found))
        assertFalse(cache.keep("https://synthetic.invalid/private?token=PRIVATE",response()))
        assertNull(cache.read("https://synthetic.invalid/private?token=PRIVATE"))
    }
}
