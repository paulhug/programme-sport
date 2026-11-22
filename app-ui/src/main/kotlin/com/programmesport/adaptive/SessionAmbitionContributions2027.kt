package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.programmesport.experience.training.SessionContributionScene
import com.programmesport.experience.training.SessionContributionScenes
import com.programmesport.programme.SessionAmbitionContributions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** A current source comparison; this component never mutates a session or an ambition. */
@Composable internal fun SessionAmbitionContributions2027(vm: AppModel, state: Snapshot, activityId: String,
    source: ((SessionAmbitionContributions.Witness) -> Unit)? = null) {
    val epoch by vm.dataEpoch.collectAsStateWithLifecycle()
    var scene by remember(activityId,state.entries,epoch) {mutableStateOf<SessionContributionScene?>(null)}
    var error by remember(activityId,state.entries,epoch) {mutableStateOf<String?>(null)}
    LaunchedEffect(activityId,state.entries,epoch) {
        try {
            val reading=withContext(Dispatchers.Default) {vm.repo.sessionAmbitionContributions(activityId,vm.pack)}
            ensureActive()
            scene=SessionContributionScenes.read(reading)
        } catch(e:CancellationException) {throw e}
        catch(_:Exception) {error="Les sources du bilan doivent être relues avant de comparer les repères."}
    }
    if(error!=null) Panel("Contributions aux ambitions") {Text(requireNotNull(error))}
    scene?.takeIf {it.sections.isNotEmpty()}?.let { report ->
        Panel("Cette séance et tes ambitions") {
            Text(report.outcomeFr)
            report.sections.forEach { section ->
                Text(section.phraseFr,style=MaterialTheme.typography.titleSmall)
                section.contextFr.forEach {Text(it,style=MaterialTheme.typography.bodySmall)}
                section.rows.forEach { row ->
                    var expanded by rememberSaveable(activityId,section.id,row.key) {mutableStateOf(false)}
                    Spacer(Modifier.height(8.dp))
                    Text(row.titleFr,style=MaterialTheme.typography.titleSmall,
                        modifier=Modifier.testTag("session-ambition-${row.key}"))
                    row.declaredFr?.let {Text(it)}
                    Text(row.beforeFr);Text(row.afterFr);Text(row.statusFr)
                    TextButton({expanded=!expanded}) {Text(if(expanded) "Masquer les faits et sources" else "Faits et sources")}
                    if(expanded) {
                        row.factsFr.forEach {Text(it,style=MaterialTheme.typography.bodySmall)}
                        row.sources.forEach { witness ->
                            if(source!=null) TextButton({source(witness)}) {Text("Ouvrir la source enregistrée")}
                            else Text("Source enregistrée disponible dans le journal.",style=MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
