package com.programmesport.adaptive

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.programmesport.*
import java.time.LocalDate
import java.time.ZoneId

/** Identity and civil bounds only. Values are reread under the live consent at Send. */
internal data class AssistantScreenQuestion(
    val prompt: String,
    val selection: AssistantContextSelection? = null,
)

internal object AssistantScreenQuestions {
    fun program(id: String) = AssistantScreenQuestion("Explique ce programme, ses objectifs rattachés et leur état, sans créer de séance.",
        AssistantContextSelection("program", id))
    fun ambition(id: String) = AssistantScreenQuestion("Explique mon programme, mes repères et la prochaine étape.",
        AssistantContextSelection("goal", id))
    fun session(id: String) = AssistantScreenQuestion("Explique cette séance et la suite de mon programme.",
        AssistantContextSelection("session", id))
    fun route(id: String) = AssistantScreenQuestion("Explique ce parcours, sa distance et ce qui reste inconnu.",
        AssistantContextSelection("route", id))
    fun outdoor(savedRouteId: String?, linkedSessionId: String?): AssistantScreenQuestion = when {
        savedRouteId != null -> route(savedRouteId)
        linkedSessionId != null -> AssistantScreenQuestion("Explique la séance liée à cette sortie Outdoor et les choix possibles. Le tracé non enregistré et ma position ne sont pas joints.",
            AssistantContextSelection("session", linkedSessionId))
        else -> AssistantScreenQuestion("Aide-moi à préparer une sortie Outdoor. Aucun parcours enregistré ni position n’est joint à cette question ; demande les lieux et contraintes manquants.")
    }
    fun week(day: LocalDate, zone: ZoneId): AssistantScreenQuestion {
        val monday = day.minusDays((day.dayOfWeek.value - 1).toLong())
        return AssistantScreenQuestion("Fais le bilan de cette semaine et explique la suite.",
            AssistantContextSelection("period", from = monday.atStartOfDay(zone).toInstant().toEpochMilli(),
                until = monday.plusWeeks(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1))
    }
    val today = AssistantScreenQuestion("Explique ce que tu me conseilles aujourd’hui et pourquoi.")
    val health = AssistantScreenQuestion("Explique mes dernières mesures Santé, leurs sources et ce qui manque.")
    val backup = AssistantScreenQuestion("Aide-moi à exporter une sauvegarde chiffrée de mon journal.")
}

/** Screen privacy follows the selected canonical identity even before its first answer exists. */
internal fun privateAssistantScreenContext(selection: AssistantContextSelection?, state: Snapshot): Boolean = when (selection?.kind) {
    "health_metric" -> true
    "goal" -> state.goals.singleOrNull { it.id == selection.id }?.let(AssistantModelPrivacy::goalContainsHealth) == true
    "program" -> state.goalPrograms.singleOrNull { it.id == selection.id }?.let {
        AssistantModelPrivacy.modelPrograms(listOf(it), state.goals, false).isEmpty()
    } == true
    "activity" -> state.activities.singleOrNull { it.id == selection.id }?.let {
        !AssistantModelPrivacy.activityShareable(it, CanonicalActivityProvenance.fromCurrent(state.entries))
    } == true
    else -> false
}

@Composable
internal fun AssistantContextEntry(
    question: AssistantScreenQuestion,
    onAsk: (AssistantContextSelection?, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    TextButton(onClick = { onAsk(question.selection, question.prompt) },
        modifier = modifier.testTag("ask-assistant-context")) { Text("Demander à l’IA") }
}

@Composable
internal fun AssistantContextEntry(
    prompt: String,
    selection: AssistantContextSelection? = null,
    onAsk: (AssistantContextSelection?, String) -> Unit,
    modifier: Modifier = Modifier,
) = AssistantContextEntry(AssistantScreenQuestion(prompt, selection), onAsk, modifier)
