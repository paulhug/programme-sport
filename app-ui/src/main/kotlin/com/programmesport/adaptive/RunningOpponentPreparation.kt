package com.programmesport.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.programmesport.RunningOpponent
import com.programmesport.RunningOpponentEngine
import com.programmesport.outing.OutdoorKind
import com.programmesport.outing.OutingMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

/** UI draft only. It becomes a journal choice only after the existing recorder has started. */
@Serializable
internal data class RunningOpponentPreparation(
    val mode: String = "NONE",
    val metres: String = "",
    val minutes: String = "",
    val referenceId: String? = null,
) {
    fun selection(recordingId: String): RunningOpponent? = when(mode) {
        "NONE" -> null
        "REFERENCE" -> RunningOpponent(recordingId,referenceId=referenceId)
        "TARGET" -> RunningOpponent(recordingId,metres.replace(',','.').toDoubleOrNull(),
            minutes.replace(',','.').toDoubleOrNull()?.takeIf { it.isFinite() && it in 1.0..1440.0 }?.let { (it*60).toInt() })
        else -> null
    }
    val valid: Boolean get() = mode=="NONE" || mode in setOf("TARGET","REFERENCE") &&
        selection("preparation")?.let(RunningOpponentEngine::valid)==true
}

@Composable
internal fun RunningOpponentPreparationForm(
    runtime: OutdoorRecordingRuntime,
    draft: RunningOpponentPreparation,
    change: (RunningOpponentPreparation) -> Unit,
) {
    var references by remember { mutableStateOf<List<OutingMetadata>>(emptyList()) }
    var unavailable by remember { mutableStateOf(false) }
    LaunchedEffect(runtime,draft.mode) {
        if(draft.mode=="REFERENCE") {
            val result=withContext(Dispatchers.IO) {
                runCatching { runtime.store.ids().mapNotNull { runtime.store.metadata(it) }
                    .filter { it.kind==OutdoorKind.RUN }.sortedByDescending { it.consentedAt }.take(30) }
            }
            references=result.getOrDefault(emptyList())
            unavailable=result.isFailure
        }
    }
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text("Préparer un duel de course")
        Text("Choisissez avant de partir. Le départ et les pauses restent ceux de cet enregistrement GPS ; aucune mesure ne commence pendant cette préparation.")
        listOf("NONE" to "Sans duel","TARGET" to "Cible chronométrique","REFERENCE" to "Performance précédente").forEach { (mode,label) ->
            FilterChip(draft.mode==mode,{change(draft.copy(mode=mode))},label={Text(label)})
        }
        if(draft.mode=="TARGET") {
            Field("Objectif de distance (mètres)",draft.metres,{change(draft.copy(metres=it.take(200)))},keyboardType=KeyboardType.Decimal)
            Field("Objectif de temps (minutes)",draft.minutes,{change(draft.copy(minutes=it.take(200)))},keyboardType=KeyboardType.Decimal)
            Text("Cible personnelle, sans prescription du coach : distance 100 à 100 000 m, durée 1 minute à 24 heures, plage de saisie 2 à 60 min/km.")
        }
        if(draft.mode=="REFERENCE") {
            Text("Le parcours mesuré et la précision seront revérifiés pendant la course. Une référence absente, interrompue ou différente ne donne aucun écart.")
            if(unavailable) Text("Lecture des traces impossible. Choisissez une cible ou partez sans duel.")
            else if(references.isEmpty()) Text("Aucune trace de course disponible.")
            references.forEach { ref ->
                FilterChip(draft.referenceId==ref.id,{change(draft.copy(referenceId=ref.id))},
                    modifier=Modifier.testTag("opponent-preparation-reference-${ref.id}"),
                    label={Text("${ref.title} · ${date(ref.consentedAt)} · ${ref.id.takeLast(6)}")})
            }
        }
    }
}
