package com.programmesport.labreview.place

import com.programmesport.place.*
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import kotlinx.serialization.json.*

/** Synthetic local storage adversaries only. No network or real user file is touched. */
fun main() {
    val checks=mutableListOf<JsonObject>()
    fun record(id:String,passed:Boolean,observed:String) {
        checks+=buildJsonObject {put("id",id);put("passed",passed);put("observed",observed)}
    }
    val bytes=ByteArrayOutputStream().also {
        GeoNamesIndex.build(listOf("fixture" to sequenceOf("1\tFixture\tFixture\t\t45.0\t6.0\tP\tPPL\tFR\t\t84\t05\t\t\t100\t\t\tEurope/Paris\t2026-10-11")),
            emptyMap(),emptyMap(),mapOf("FR" to "France"),it)
    }.toByteArray()
    fun meta(pack:String,version:Int)=PlaceIndexStore.PackMeta(pack,version,PlaceIndexStore.sha256(bytes),bytes.size.toLong(),
        LocalDate.parse("2026-10-11"),"synthetic","CC BY 4.0",PlaceIndexStore.GEONAMES_ATTRIBUTION_FR)
    val temporary=Files.createTempDirectory("work-place-review-").toFile()
    try {
        fun root(name:String)=File(temporary,name).apply {mkdirs()}
        val validRoot=root("valid")
        val valid=PlaceIndexStore(validRoot)
        record("control.install_and_reopen",valid.install(bytes.inputStream(),meta("fixture",1)) is PlaceIndexStore.Install.Installed &&
            valid.open(mapped=true).health["fixture"]==PlaceIndexStore.Health.OK,"Valid GNX installed and opened mapped")
        val unknownRoot=root("unknown-schema")
        File(unknownRoot,"manifest.json").writeText("{}")
        val unknown=runCatching {PlaceIndexStore(unknownRoot).open(mapped=true)}
        record("manifest.invalid_schema_does_not_crash",unknown.isSuccess,unknown.exceptionOrNull()?.javaClass?.name?:"returned without exception")

        val damagedRoot=root("damaged-entry")
        val damaged=PlaceIndexStore(damagedRoot)
        damaged.install(bytes.inputStream(),meta("fixture",1))
        val original=Json.parseToJsonElement(File(damagedRoot,"manifest.json").readText()).jsonObject
        val packs=JsonObject(original.getValue("packs").jsonObject+("broken" to buildJsonObject {put("active",buildJsonObject {put("pack","broken")})}))
        File(damagedRoot,"manifest.json").writeText(JsonObject(original+("packs" to packs)).toString())
        val damagedOpen=runCatching {damaged.open(mapped=true)}
        record("manifest.bad_entry_keeps_healthy_pack",damagedOpen.getOrNull()?.indexes?.containsKey("fixture")==true,
            damagedOpen.exceptionOrNull()?.javaClass?.name?:damagedOpen.getOrNull()?.health.toString())

        val escapeRoot=root("escape")
        File(escapeRoot,"packs/safe").mkdirs()
        File(escapeRoot,"packs/safe/1.gnx").writeBytes(bytes)
        val outside=File(temporary,"outside").apply {mkdirs()}
        val sentinel=File(outside,"99.gnx").apply {writeText("SYNTHETIC SENTINEL, NEVER A USER FILE")}
        fun wire(value:PlaceIndexStore.PackMeta)=buildJsonObject {
            put("pack",value.pack);put("version",value.version.toString());put("sha256",value.sha256);put("bytes",value.bytes.toString())
            put("dataDate",value.dataDate.toString());put("sourceSha256",value.sourceSha256);put("licence",value.licence);put("attributionFr",value.attributionFr)
        }
        File(escapeRoot,"manifest.json").writeText(buildJsonObject {
            put("format","programme-sport-place-index/1")
            put("packs",buildJsonObject {put("entry",buildJsonObject {put("active",wire(meta("../../outside",99)));put("previous",wire(meta("safe",1)))})})
        }.toString())
        val rollback=runCatching {PlaceIndexStore(escapeRoot).rollback("entry")}
        record("manifest.path_escape_must_not_delete_outside",sentinel.isFile,
            "rollback="+rollback.getOrNull()+", sentinelPresent="+sentinel.isFile+", exception="+rollback.exceptionOrNull()?.javaClass?.simpleName)
        println(buildJsonObject {
            put("candidateOnly",true);put("notIntegrated",true)
            put("runtime","Synthetic local JDK17 storage; no Android/physical/Galaxy")
            put("checked",checks.size);put("violations",checks.count {it["passed"]==JsonPrimitive(false)})
            put("cases",JsonArray(checks))
        })
    } finally {temporary.deleteRecursively()}
}
