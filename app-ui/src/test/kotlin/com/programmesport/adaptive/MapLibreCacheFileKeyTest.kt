package com.programmesport.adaptive

import java.io.File
import java.security.MessageDigest
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test

/** Filename compatibility is a disk-cache contract, not a new URL/viewport record. No Android/JNI or I/O. */
class MapLibreCacheFileKeyTest {
    private val directory=File("SYNTHETIC-cache-file-contract")
    private fun file(key:ByteArray):File {
        val cache=MapLibreRasterContentCache(directory,nowMillis={1000L})
        return MapLibreRasterContentCache::class.java.getDeclaredMethod("file",ByteArray::class.java)
            .apply {isAccessible=true}.invoke(cache,key) as File
    }
    @Test fun everyUnsignedByteAndSignedBoundaryKeepsTheHistoricalTwoDigitLowercaseEncoding() {
        for(offset in 0..255) {
            val bytes=ByteArray(32) {(it+offset).toByte()}
            val historical=bytes.joinToString("") {String.format(Locale.ROOT,"%02x",it)}+".tile"
            assertEquals(File(directory,historical),file(bytes))
            assertTrue(file(bytes).name.matches(Regex("[0-9a-f]{64}\\.tile")))
        }
    }
    @Test fun zeroPaddingAndExistingSha256FilenamesRemainExact() {
        assertEquals("00".repeat(32)+".tile",file(ByteArray(32)).name)
        assertEquals("ff".repeat(32)+".tile",file(ByteArray(32){(-1).toByte()}).name)
        assertEquals("00017f80ff"+"00".repeat(27)+".tile",file(byteArrayOf(0,1,127,(-128).toByte(),(-1).toByte())+ByteArray(27)).name)
        val hash=MessageDigest.getInstance("SHA-256").digest("abc".toByteArray(Charsets.UTF_8))
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad.tile",file(hash).name)
    }
}
