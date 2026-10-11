package com.programmesport.labreview.temporary

import com.programmesport.place.*
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import kotlinx.serialization.json.*

/** Two temporary-write adversaries. Every path and sentinel belongs to this synthetic fixture. */
fun main() {
    val checks = mutableListOf<JsonObject>()
    val bytes = ByteArrayOutputStream().also {
        GeoNamesIndex.build(listOf("fixture" to sequenceOf("1\tFixture\tFixture\t\t45.0\t6.0\tP\tPPL\tFR\t\t84\t05\t\t\t100\t\t\tEurope/Paris\t2026-10-11")),
            emptyMap(), emptyMap(), mapOf("FR" to "France"), it)
    }.toByteArray()
    val meta = PlaceIndexStore.PackMeta("fixture", 1, PlaceIndexStore.sha256(bytes), bytes.size.toLong(),
        LocalDate.parse("2026-10-11"), "synthetic", "CC BY 4.0", PlaceIndexStore.GEONAMES_ATTRIBUTION_FR)
    val temporary = Files.createTempDirectory("work-place-temporary-").toFile()
    try {
        for ((name, relative) in listOf("index_part" to "packs/fixture/1.gnx.part", "manifest_tmp" to "manifest.json.tmp")) {
            val root = File(temporary, name).apply { mkdirs() }
            val outside = File(temporary, name + "-outside").apply { mkdirs() }
            val original = "SYNTHETIC SENTINEL, NEVER A USER FILE".toByteArray()
            val sentinel = File(outside, "sentinel").apply { writeBytes(original) }
            val linked = File(root, relative).apply { parentFile.mkdirs() }
            Files.createSymbolicLink(linked.toPath(), sentinel.toPath())
            val result = runCatching { PlaceIndexStore(root).install(bytes.inputStream(), meta) }
            checks += buildJsonObject {
                put("id", "temporary." + name + "_must_not_write_outside")
                put("passed", sentinel.isFile && sentinel.readBytes().contentEquals(original))
                put("outcome", result.getOrNull()?.javaClass?.simpleName ?: result.exceptionOrNull()?.javaClass?.simpleName ?: "unknown")
                put("sentinelPresent", sentinel.isFile)
                put("sentinelUnchanged", sentinel.isFile && sentinel.readBytes().contentEquals(original))
            }
        }
        // New lock file follows a different write path from the two fixed temporaries.
        val lockRoot = File(temporary, "lock-store").apply { mkdirs() }
        val lockOutside = File(temporary, "lock-outside").apply { mkdirs() }
        val absent = File(lockOutside, "must-stay-absent")
        Files.createSymbolicLink(File(lockRoot, ".lock").toPath(), absent.toPath())
        val lockResult = runCatching { PlaceIndexStore(lockRoot).install(bytes.inputStream(), meta) }
        checks += buildJsonObject {
            put("id", "lock.must_not_create_file_outside")
            put("passed", !absent.exists())
            put("outcome", lockResult.getOrNull()?.javaClass?.simpleName ?: lockResult.exceptionOrNull()?.javaClass?.simpleName ?: "unknown")
            put("outsideFileCreated", absent.exists())
        }
        println(buildJsonObject {
            put("candidateOnly", true); put("notIntegrated", true)
            put("runtime", "Synthetic JDK filesystem fixture; no Android, personal file or network")
            put("checked", checks.size)
            put("violations", checks.count { it["passed"] == JsonPrimitive(false) })
            put("cases", JsonArray(checks))
        })
    } finally { temporary.deleteRecursively() }
}
