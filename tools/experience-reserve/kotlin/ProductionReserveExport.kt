package com.programmesport.production

import com.programmesport.*
import com.programmesport.anatomy.*
import com.programmesport.healtharchive.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import java.io.File
import java.security.MessageDigest

object ProductionReserveExport {
    private fun hash(file: File)=MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") {"%02x".format(it)}
    private val json=Json {encodeDefaults=true}
    fun scenarios(): JsonObject = buildJsonObject {
        put("schema",1);put("synthetic",true);put("status","PREPARATION_WORK_NON_NORMATIVE")
        put("clock",ProductionScenarios.now.toString());put("zone",ProductionScenarios.zone.id)
        put("sessions",Codec.json.encodeToJsonElement(ProductionScenarios.sessions()))
        val programs=ProductionScenarios.programs()
        put("programs",Codec.json.encodeToJsonElement(programs.programs));put("goals",Codec.json.encodeToJsonElement(programs.goals))
        put("history",Codec.json.encodeToJsonElement(ProductionScenarios.history()))
        put("health",Codec.json.encodeToJsonElement(ProductionScenarios.health()))
        put("outdoor",buildJsonObject {put("route",Codec.json.encodeToJsonElement(ProductionScenarios.outdoor().route));put("offline","OUTDATED")})
        put("assistant",Codec.json.encodeToJsonElement(ProductionScenarios.assistant()))
        put("conversation",buildJsonObject {
            val conversation=ProductionScenarios.conversation()
            put("key",conversation.key);put("preface",conversation.preface);put("turnCount",conversation.turnCount)
            put("replay",JsonArray(conversation.replay.map {(question,answer)->buildJsonObject {put("question",question);put("answer",answer)}}))
        })
    }
    fun anatomy(): JsonObject {
        val anatomy=AnatomyV2.default
        return buildJsonObject {
            put("schema",1);put("status","SOURCE_FACTS_NOT_PEDAGOGICAL_APPROVAL");put("taxonomyVersion",ANATOMY_TAXONOMY_VERSION)
            put("exercises",JsonArray(ProductionScenarios.pack.exercises.sortedBy {it.id}.map { exercise ->buildJsonObject {
                put("exercise_id",exercise.id)
                val entry=anatomy.exercises[exercise.id]
                put("mapped",entry!=null)
                entry?.let { e ->
                    put("pattern",e.pattern.name)
                    put("joints",JsonArray(e.joints.sortedBy {it.value}.map {id->buildJsonObject {
                        put("id",id.value);put("labelFr",anatomy.taxonomy[id].labelFr);put("laterality",anatomy.taxonomy[id].laterality.name)
                    }}))
                    put("muscles",JsonArray(e.muscles.entries.sortedBy {it.key.value}.map {(id,role)->buildJsonObject {
                        put("id",id.value);put("labelFr",anatomy.taxonomy[id].labelFr);put("role",role.name)
                    }}))
                }
            }}))
        }
    }
    @JvmStatic fun main(args: Array<String>) {
        require(args.size==2)
        val root=File(args[0]).canonicalFile
        val output=File(args[1]).canonicalFile
        require(output!=root && !(output.invariantSeparatorsPath+"/").contains("/src/main/")) {"Product output refused"}
        // Source receipt is tied to this export, never copied from a stale inventory.
        val sourcePaths=(listOf("domain-model","content","anatomy-v2","engine-core","experience-2027").flatMap { module ->
            File(root,"$module/src/main").walkTopDown().filter {it.isFile}.toList()+File(root,"$module/build.gradle.kts")
        } + File(root,"tools/experience-reserve/kotlin").walkTopDown().filter {it.isFile && it.extension=="kt"}.toList() +
            listOf(File(root,"tools/experience-reserve/reserve.init.gradle"),File(root,"experience-2027/src/test/kotlin/com/programmesport/experience/training/TrainingDemo.kt")))
            .distinct().sortedBy {it.relativeTo(root).invariantSeparatorsPath}
        val manifest=buildJsonObject {sourcePaths.forEach {put(it.relativeTo(root).invariantSeparatorsPath,hash(it))}}
        output.mkdirs()
        File(output,"scenarios.json").writeText(json.encodeToString(JsonObject.serializer(),scenarios())+"\n")
        File(output,"anatomy-links.json").writeText(json.encodeToString(JsonObject.serializer(),anatomy())+"\n")
        File(output,"source-manifest.json").writeText(json.encodeToString(JsonObject.serializer(),manifest)+"\n")
        File(output,"export-receipt.json").writeText(json.encodeToString(JsonObject.serializer(),buildJsonObject {
            put("schema",1);put("synthetic",true);put("validation","executed JVM export; no device or pedagogy approval")
            put("artifacts",buildJsonObject {listOf("scenarios.json","anatomy-links.json","source-manifest.json").forEach {put(it,hash(File(output,it)))}})
        })+"\n")
        println("Exported: 201 anatomy links, session story, programs/history, health, outdoor, assistant. SYNTHETIC / TOOL ONLY.")
    }
}
