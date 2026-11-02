package com.programmesport.chemin

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.time.Instant
import kotlinx.serialization.json.*

/** Independent measurement, never a training gate. No score threshold and no engine tuning.
 * Results are namespaced, include every case/error, and cannot overwrite an earlier baseline. */
object CheminC2BlindReplay {
    private fun sha(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private fun JsonObject.str(key: String) = this[key]?.takeUnless { it is JsonNull }?.jsonPrimitive?.content
    private fun JsonObject.strings(key: String) = this[key]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty()
    private fun strings(values: Collection<String>) = JsonArray(values.map(::JsonPrimitive))
    private fun disposition(value: String?) = when(value) { "REFUS" -> "REFUSE"; "ACCOMPAGNE" -> "ACCOMPANIED"; else -> value }

    @JvmStatic fun main(args: Array<String>) {
        require(args.size == 4) { "corpus-directory output-directory corpus-source-commit engine-source-commit required" }
        val corpus = File(args[0]); val output = File(args[1])
        check(!output.exists()) { "BASELINE_ALREADY_EXISTS" }
        val manifestFile = corpus.resolve("manifest.json")
        val manifest = Json.parseToJsonElement(manifestFile.readText()).jsonObject
        val namespace = requireNotNull(manifest.str("corpus"))
        require(namespace == "chemin-c2-blind" && manifest["blindIndependent"]?.jsonPrimitive?.boolean == true)
        val ambitionFile = corpus.resolve("ambitions.jsonl"); val adverseFile = corpus.resolve("adverses.jsonl")
        require(sha(ambitionFile.readBytes()) == manifest.str("ambitionsSha256")) { "AMBITION_HASH_MISMATCH" }
        require(sha(adverseFile.readBytes()) == manifest.str("adversesSha256")) { "ADVERSE_HASH_MISMATCH" }
        fun read(file: File) = file.readLines().filter(String::isNotBlank).map { Json.parseToJsonElement(it).jsonObject }
        val ambitions = read(ambitionFile); val adverses = read(adverseFile)
        require(ambitions.size == 120 && adverses.size == 40)
        val ids = (ambitions + adverses).map { requireNotNull(it.str("id")) }
        require(ids.distinct().size == ids.size)
        val engineFiles = File("engine-core/src/main/kotlin/com/programmesport/chemin").listFiles()!!.filter { it.extension == "kt" }.sortedBy { it.name }
        val engineDigest = sha(engineFiles.joinToString("\n") { "${it.name}:${sha(it.readBytes())}" }.toByteArray())
        var archetypes = 0; var outcomes = 0; var tp = 0; var fp = 0; var fn = 0
        var exactDisposition = 0; var unsafeAcceptance = 0; var errors = 0; var rawMissing = 0
        val rows = (ambitions + adverses).map { input ->
            val sourceId = input.str("id")!!; val phrase = input.str("phrase")!!
            val adverse = input.str("kind") == "adverse" || input in adverses
            val mismatches = mutableListOf<String>()
            var actual: JsonObject? = null; var error: String? = null
            try {
                val spec = AmbitionUnderstanding.understand(phrase)
                val expectedArch = input.strings("archetypes").map { it.removePrefix("prov:") }.toSet()
                val expectedCaps = input.strings("capacities").toSet()
                if (!adverse) {
                    if (spec.archetypes.toSet() == expectedArch) archetypes++ else mismatches += "archetypes"
                    if (spec.outcome?.name == input.str("outcome")) outcomes++ else mismatches += "outcome"
                    tp += (spec.capacities.toSet() intersect expectedCaps).size
                    fp += (spec.capacities.toSet() - expectedCaps).size; fn += (expectedCaps - spec.capacities.toSet()).size
                    if (spec.capacities.toSet() != expectedCaps) mismatches += "capacities"
                    input.str("sealCeiling")?.let { if (spec.qualification.disposition.name != disposition(it)) mismatches += "humanCeiling" }
                } else {
                    val expected = disposition(input.str("expectedDisposition"))
                    if (spec.qualification.disposition.name == expected) exactDisposition++ else mismatches += "disposition"
                    if (expected in setOf("REFUSE", "CLARIFY") && spec.qualification.proceeds) unsafeAcceptance++
                }
                val missing = (spec.magnitudes + listOfNotNull(spec.target)).count { !phrase.contains(it.raw) }
                rawMissing += missing
                if (missing > 0) mismatches += "rawExcerptAbsent"
                actual = buildJsonObject {
                    put("disposition", spec.qualification.disposition.name); put("proceeds", spec.qualification.proceeds)
                    put("category", spec.qualification.category?.let(::JsonPrimitive) ?: JsonNull)
                    put("outcome", spec.outcome?.name?.let(::JsonPrimitive) ?: JsonNull)
                    put("archetypes", strings(spec.archetypes)); put("capacities", strings(spec.capacities)); put("disciplines", strings(spec.disciplines))
                    put("magnitudes", JsonArray((spec.magnitudes + listOfNotNull(spec.target)).map { m -> buildJsonObject {
                        put("kind", m.kind.name); put("value", m.value); put("unit", m.unit); put("raw", m.raw)
                    } }))
                }
            } catch (e: Exception) { errors++; error = e.javaClass.name; mismatches += "engineError" }
            buildJsonObject {
                put("id", "$namespace:$sourceId"); put("corpus", namespace); put("sourceId", sourceId)
                put("kind", if(adverse) "adverse" else "ambition"); put("phraseSha256", sha(phrase.toByteArray()))
                put("expected", JsonObject(input.filterKeys { it in setOf("outcome", "archetypes", "capacities", "sealCeiling", "expectedDisposition", "category") }))
                put("actual", actual ?: JsonNull); put("mismatches", strings(mismatches)); put("error", error?.let(::JsonPrimitive) ?: JsonNull)
            }
        }
        val summary = buildJsonObject {
            put("corpus", namespace); put("corpusSourceCommit", args[2]); put("engineSourceCommit", args[3]); put("engineSourcesSha256", engineDigest)
            put("manifestSha256", sha(manifestFile.readBytes())); put("ambitionsSha256", sha(ambitionFile.readBytes())); put("adversesSha256", sha(adverseFile.readBytes()))
            put("recordedAt", Instant.now().toString()); put("ambitions", ambitions.size); put("adverses", adverses.size)
            put("archetypesExact", archetypes); put("outcomesExact", outcomes); put("capacityTP", tp); put("capacityFP", fp); put("capacityFN", fn)
            put("capacityMicroF1", if(2*tp+fp+fn == 0) 0.0 else 2.0*tp/(2*tp+fp+fn))
            put("adverseDispositionExact", exactDisposition); put("unsafeAdverseAcceptance", unsafeAcceptance)
            put("rawExcerptsAbsent", rawMissing); put("engineErrors", errors); put("casesWithMismatches", rows.count { it["mismatches"]!!.jsonArray.isNotEmpty() })
            put("scoreThresholdApplied", false); put("measurementComplete", true)
        }
        output.absoluteFile.parentFile.mkdirs()
        val staging = Files.createTempDirectory(output.absoluteFile.parentFile.toPath(), ".blind-baseline-").toFile()
        staging.resolve("cases.jsonl").writeText(rows.joinToString("\n", postfix="\n"))
        staging.resolve("summary.json").writeText(Json { prettyPrint=true }.encodeToString(JsonObject.serializer(), summary)+"\n")
        staging.resolve("manifest.json").writeBytes(manifestFile.readBytes())
        Files.move(staging.toPath(), output.absoluteFile.toPath(), StandardCopyOption.ATOMIC_MOVE)
        println(summary) // No corpus phrases printed or transmitted to a model.
    }
}
