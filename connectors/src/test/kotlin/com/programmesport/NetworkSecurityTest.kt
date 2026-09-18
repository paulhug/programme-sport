package com.programmesport

import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.CharacterCodingException
import java.nio.file.Files
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class NetworkSecurityTest {
    private class Response(private val status: Int, private val bytes: ByteArray) :
        HttpURLConnection(URL("https://brouter.de/brouter")) {
        override fun connect() = Unit

        override fun disconnect() = Unit

        override fun usingProxy() = false

        override fun getResponseCode() = status

        override fun getInputStream() = ByteArrayInputStream(bytes)
    }

    @Test
    fun unexpectedHostsPortsCredentialsAndSchemesAreRejectedBeforeAnyConnection() {
        val folder = Files.createTempDirectory("sport-network-security-").toFile()
        var opened = false
        try {
            for (url in
                listOf(
                    "http://brouter.de/brouter",
                    "file:///etc/passwd",
                    "https://127.0.0.1/",
                    "https://data.geopf.fr.attacker.invalid/",
                    "https://user:pass@brouter.de/",
                    "https://brouter.de:8443/",
                    "https://brouter.de/#token",
                    "https://data.geopf.fr\\@attacker.invalid/",
                    "https://data.geopf.fr\n/",
                )) {
                assertThrows(Exception::class.java) {
                    runBlocking {
                        MapHttp(folder) {
                                opened = true
                                Response(200, "{}".toByteArray())
                            }
                            .text(url)
                    }
                }
            }
            assertFalse(opened)
            assertTrue(folder.listFiles()!!.isEmpty())
            assertEquals(
                "brouter.de",
                MapNetworkPolicy.url("https://brouter.de:443/brouter?q=1").host,
            )
            assertEquals(
                "tile.openstreetmap.org",
                MapNetworkPolicy.url("https://tile.openstreetmap.org/1/1/1.png", tile = true).host,
            )
            assertThrows(IllegalArgumentException::class.java) {
                MapNetworkPolicy.url("https://brouter.de/brouter", tile = true)
            }
        } finally {
            folder.deleteRecursively()
        }
    }

    @Test
    fun redirectsAndInvalidUtf8AreNotAcceptedOrCached() = runBlocking {
        val folder = Files.createTempDirectory("sport-network-security-").toFile()
        try {
            val redirect = Response(302, "{}".toByteArray())
            assertThrows(IllegalStateException::class.java) {
                runBlocking { MapHttp(folder) { redirect }.text("https://brouter.de/brouter") }
            }
            assertFalse(redirect.instanceFollowRedirects)
            assertTrue(folder.listFiles()!!.isEmpty())
            val invalid = Response(200, byteArrayOf(0xc3.toByte(), 0x28))
            assertThrows(CharacterCodingException::class.java) {
                runBlocking { MapHttp(folder) { invalid }.text("https://brouter.de/brouter") }
            }
            assertTrue(folder.listFiles()!!.isEmpty())
        } finally {
            folder.deleteRecursively()
        }
    }

    @Test
    fun cachedContentCannotBypassTheNetworkSizeLimit() = runBlocking {
        val folder = Files.createTempDirectory("sport-network-security-").toFile()
        val url = "https://brouter.de/brouter"
        val key =
            MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).joinToString("") {
                "%02x".format(it)
            }
        java.io.File(folder, key).writeBytes(ByteArray(InputLimits.NETWORK_BYTES + 1))
        var opened = false
        try {
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking {
                    MapHttp(folder) {
                            opened = true
                            Response(200, "{}".toByteArray())
                        }
                        .text(url)
                }
            }
            assertFalse(opened)
        } finally {
            folder.deleteRecursively()
        }
    }
}
