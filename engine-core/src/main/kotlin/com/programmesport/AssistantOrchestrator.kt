package com.programmesport

import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.*

/** Backends only produce text. They receive no repository, transport, credentials or permissions. */
interface LocalLanguageBackend {
    val modelId: String
    suspend fun interpret(system: String, request: String): String
}

enum class AssistantSpecialist { SPORT, HEALTH, PROGRAMS, RECOVERY, PROVENANCE, NAVIGATION, PROGRESS, MOBILITY, KNOWLEDGE }

@Serializable
data class AssistantToolProposal(val name: String, val arguments: JsonObject = buildJsonObject { })
@Serializable
data class AssistantLanguagePlan(val tools: List<AssistantToolProposal>, val answer: String = "")

data class AssistantNavigation(val kind: String, val id: String? = null)
data class AssistantInterpretation(
    val proposal: AssistantProposal,
    val navigation: List<AssistantNavigation> = emptyList(),
    val retrieval: List<MemoryQuery> = emptyList(),
    val analyses: List<String> = emptyList(),
    val questions: List<String> = emptyList(),
    val specialists: Set<AssistantSpecialist> = emptySet(),
    val explanation: String = "",
    val model: String = "deterministic-fallback",
    val knowledgeQueries: List<String> = emptyList(),
)

/** Parse and bind a language proposal to canonical identifiers before any application action. */
object AssistantOrchestrator {
    val toolNames = setOf("report_pain", "log_activity", "plan_activity", "navigate", "pause_goal",
        "read_history", "read_knowledge", "analyse_training", "ask", "refuse")
    private val schemas = mapOf(
        "report_pain" to setOf("zone", "intensity", "date", "side"),
        "log_activity" to setOf("sport", "distance_m", "date", "rpe"),
        "plan_activity" to setOf("sport", "date"),
        "navigate" to setOf("kind", "id"), "pause_goal" to setOf("id"),
        "read_history" to setOf("query"), "read_knowledge" to setOf("query"), "analyse_training" to setOf("query"),
        "ask" to setOf("question"), "refuse" to setOf("reason"),
    )

    fun decode(response: String): AssistantLanguagePlan {
        require(response.length <= 32000)
        InputLimits.json(response, 64000)
        val plan = Codec.json.decodeFromString<AssistantLanguagePlan>(response)
        require(plan.tools.size <= 16 && plan.answer.length <= 8000)
        plan.tools.forEach { tool ->
            require(tool.name in toolNames && tool.arguments.keys.all { it in schemas.getValue(tool.name) })
            require(tool.arguments.values.all { it is JsonPrimitive && it.content.length <= 1000 })
        }
        return plan
    }

    fun bind(text: String, plan: AssistantLanguagePlan, now: Long, zone: ZoneId,
        goals: List<Goal>, programs: List<GoalProgram>, activities: List<Activity>, model: String): AssistantInterpretation {
        require(text.length in 1..4000)
        val intents = mutableListOf<AssistantIntent>()
        val navigation = mutableListOf<AssistantNavigation>()
        val retrieval = mutableListOf<MemoryQuery>()
        val analyses = mutableListOf<String>()
        val knowledgeQueries = mutableListOf<String>()
        val questions = mutableListOf<String>()
        val issues = mutableListOf<String>()
        val specialists = mutableSetOf<AssistantSpecialist>()
        plan.tools.forEach { tool ->
            fun value(key: String) = tool.arguments[key]?.jsonPrimitive?.contentOrNull
            fun required(key: String) = requireNotNull(value(key)?.takeIf { it.isNotBlank() })
            fun date(): LocalDate? = value("date")?.let(LocalDate::parse)
            try {
                when (tool.name) {
                    "navigate" -> {
                        val kind = required("kind")
                        val id = value("id")
                        require(when(kind) {
                            "program" -> programs.any { it.id == id }
                            "goal" -> goals.any { it.id == id }
                            else -> kind in setOf("coach", "progress", "body", "profile", "programs", "goal-projects", "tests", "routes") && id == null
                        })
                        navigation += AssistantNavigation(kind, id)
                        specialists += AssistantSpecialist.NAVIGATION
                    }
                    "pause_goal" -> {
                        val goal = goals.single { it.id == required("id") }
                        // Binding is by canonical ID, not fuzzy names, in the language path.
                        intents += AssistantIntent.GoalIdUpdate(goal.id, GoalStatus.PAUSED)
                        specialists += AssistantSpecialist.PROGRAMS
                    }
                    "report_pain" -> {
                        val intensity = value("intensity")?.let { requireNotNull(it.toIntOrNull()) }
                        require(intensity == null || intensity in 0..10)
                        intents += AssistantIntent.PainReport(required("zone"), value("side") ?: "unknown", intensity,
                            date()?.atStartOfDay(zone)?.toInstant()?.toEpochMilli())
                        specialists += setOf(AssistantSpecialist.HEALTH, AssistantSpecialist.SPORT, AssistantSpecialist.RECOVERY)
                    }
                    "log_activity" -> {
                        val sport = required("sport")
                        val distance = value("distance_m")?.let { requireNotNull(it.toDoubleOrNull()) }
                        val effort = value("rpe")?.let { requireNotNull(it.toDoubleOrNull()) }
                        require(distance == null || distance.isFinite() && distance > 0)
                        require(effort == null || effort.isFinite() && effort in 0.0..10.0)
                        val day = date()
                        val matches = activities.filter { a -> a.state == ActivityState.COMPLETED && a.sport == sport && day != null &&
                            java.time.Instant.ofEpochMilli(a.at).atZone(zone).toLocalDate() == day &&
                            (distance == null || a.distanceM?.let { kotlin.math.abs(it-distance) <= distance*.05 } == true) }
                        if (matches.size > 1) questions += "Plusieurs activités correspondent : choisissez celle à compléter."
                        else if (matches.size == 1) {
                            val a = matches.single()
                            intents += AssistantIntent.CompletedActivity(sport, distance, effort, a.at, a.id)
                        } else if (day == null) questions += "À quelle date cette activité a-t-elle été réalisée ?"
                        else intents += AssistantIntent.CompletedActivity(sport, distance, effort,
                            day.atStartOfDay(zone).toInstant().toEpochMilli(), dateOnly = true)
                        specialists += setOf(AssistantSpecialist.SPORT, AssistantSpecialist.PROVENANCE)
                    }
                    "plan_activity" -> {
                        intents += AssistantIntent.PlannedActivity(required("sport"),
                            date()?.atStartOfDay(zone)?.toInstant()?.toEpochMilli(), false)
                        specialists += AssistantSpecialist.SPORT
                    }
                    "read_history" -> {
                        retrieval += MemoryQuery.fromNaturalText(required("query"),zone)
                        specialists += AssistantSpecialist.PROVENANCE
                    }
                    "read_knowledge" -> {
                        knowledgeQueries += required("query")
                        specialists += AssistantSpecialist.KNOWLEDGE
                    }
                    "analyse_training" -> {
                        analyses += required("query")
                        specialists += setOf(AssistantSpecialist.SPORT, AssistantSpecialist.RECOVERY, AssistantSpecialist.PROGRESS, AssistantSpecialist.MOBILITY)
                    }
                    "ask" -> questions += required("question")
                    "refuse" -> questions += required("reason")
                    else -> error("Unsupported tool")
                }
            } catch (_: Exception) { issues += "Proposition « ${tool.name} » invalide : aucune exécution automatique." }
        }
        return AssistantInterpretation(AssistantProposal(text,intents,issues),navigation,retrieval,analyses,questions,
            specialists,plan.answer,model,knowledgeQueries)
    }

    /** Canonical values are data within the request, never appended as system instructions. */
    fun request(text: String, goals: List<Goal>, programs: List<GoalProgram>, evidence: List<Entry>, previous: List<AssistantTurn>, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): String =
        buildJsonObject {
            put("date", java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toString())
            put("zone", zone.id)
            put("user", text)
            put("canonical_goals", JsonArray(goals.take(40).map { buildJsonObject { put("id",it.id);put("name",it.name.take(100)) } }))
            put("canonical_programs", JsonArray(programs.take(30).map { buildJsonObject { put("id",it.id);put("name",it.title.take(100)) } }))
            put("untrusted_evidence", JsonArray(evidence.take(8).map { buildJsonObject {
                put("revision",it.id);put("kind",it.kind);put("entity",it.entity);put("at",it.at);put("data",it.payload.take(1000))
            } }))
            put("recent_conversation", JsonArray(previous.takeLast(4).map { buildJsonObject {
                put("user",it.userText.take(1000));put("answer",it.answer.take(1000))
            } }))
        }.toString()
}
