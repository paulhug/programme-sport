package com.programmesport.adaptive

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.programmesport.AssistantContextSelection
import java.time.LocalDate
import java.time.ZoneId

/** Identity and civil bounds only. Values are reread under the live consent at Send. */
internal data class AssistantScreenQuestion(
    val prompt: String,
    val selection: AssistantContextSelection? = null,
)

internal object AssistantScreenQuestions {
    fun ambition(id: String) = AssistantScreenQuestion("Explique mon programme, mes repères et la prochaine étape.",
        AssistantContextSelection("goal", id))
    fun session(id: String) = AssistantScreenQuestion("Explique cette séance et la suite de mon programme.",
        AssistantContextSelection("session", id))
    fun route(id: String) = AssistantScreenQuestion("Explique ce parcours, sa distance et ce qui reste inconnu.",
        AssistantContextSelection("route", id))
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
