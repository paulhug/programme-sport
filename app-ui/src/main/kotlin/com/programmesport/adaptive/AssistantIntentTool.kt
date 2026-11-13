package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.serialization.json.*

/** Native tool contract used by the already selected, consented backend; preview only. */
internal class AssistantIntentTool(private val original: String, private val world: AssistantWorld,
    private val selected: AssistantContextSelection?) : ExternalTool {
    override fun requiresHealthAccess(arguments: JsonObject): Boolean {
        val operation = (arguments["operation"] as? JsonPrimitive)?.contentOrNull
        if (operation in setOf("prepare_week", "shorten_session", "shorten_live_session", "prepare_next_session", "replace_exercise", "lighten_session", "move_activity")) return true
        if (operation in setOf("pause_program", "resume_program", "edit_program_metadata")) {
            val program = AssistantProgramRequests.program(AssistantProgramRequests.identityText(original), world, selected,
                (arguments["program_id"] as? JsonPrimitive)?.contentOrNull) ?: return false
            return AssistantProgramChanges.privateProgram(program, world.goals)
        }
        if (operation != "adjust_goal_target") return false
        val goal = AssistantDurableRequests.goal(original, world, selected,
            (arguments["goal_id"] as? JsonPrimitive)?.contentOrNull) ?: return false
        return AssistantModelPrivacy.goalContainsHealth(goal)
    }
    override val spec = ToolSpec("preparer_action_app",
        "Comprend une demande libre et prépare une action réelle de l'application à vérifier : programme choisi (pause, reprise, métadonnées explicites), séance courte, remplacement d'exercice, allègement en cours, semaine, ambition, Outdoor, Santé, export ou repos. Jamais d'écriture. quote cite exactement la demande, les nombres/lieux doivent y figurer.",
        buildJsonObject {
            put("type", "object")
            putJsonObject("properties") {
                putJsonObject("operation") { put("type", "string"); put("enum", JsonArray(listOf("prepare_week", "pause_program", "resume_program", "edit_program_metadata", "pause_goal", "complete_goal",
                    "adjust_goal_target", "move_activity", "extend_goal_deadline", "shorten_session", "shorten_live_session", "prepare_next_session", "replace_exercise", "lighten_session", "prepare_route", "prepare_itinerary", "open_backup", "open_assistant_settings", "open_health_permissions", "open_health", "rest_today").map { JsonPrimitive(it) })) }
                listOf("quote", "goal_id", "activity_id", "program_id", "date", "target", "replacement", "signal", "budget_basis", "place", "departure", "arrival", "travel").forEach { key ->
                    putJsonObject(key) { put("type", "string") }
                }
                putJsonObject("minutes") { put("type", "integer") }
                putJsonObject("distance_km") { put("type", "number") }
                putJsonObject("target_value") { put("type", "number") }
            }
            put("required", JsonArray(listOf(JsonPrimitive("operation"), JsonPrimitive("quote"))))
            put("additionalProperties", false)
        })

    override suspend fun run(arguments: JsonObject): ToolOutput {
        val resolution = AssistantStructuredActions.resolve(arguments, original, world, selected)
            ?: return ToolOutput("La demande ne justifie pas ces paramètres. Demande une précision ; aucune action n'est préparée ni exécutée.")
        return ToolOutput((resolution.facts + resolution.explanation).joinToString("\n"),
            listOfNotNull(AssistantStructuredActions.action(arguments, resolution)) + resolution.followUps)
    }
}
