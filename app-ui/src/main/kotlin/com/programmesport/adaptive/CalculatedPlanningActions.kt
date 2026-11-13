package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** Proposals are derived, not stored plans: no delete or archive transaction. */
@Composable internal fun CalculatedPlanningActions(busy: Boolean, recalculate: () -> Unit) {
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text("Ta semaine proposée",style=MaterialTheme.typography.titleMedium)
        Text("Ces propositions suivent tes objectifs, tes disponibilités et tes séances réalisées. Elles restent distinctes des séances prévues que tu as confirmées. Recalculer peut donner les mêmes propositions si rien n’a changé.",style=MaterialTheme.typography.bodyMedium)
        OutlinedButton(recalculate,enabled=!busy,modifier=Modifier.fillMaxWidth().testTag("planning-recalculate")) {Text("Recalculer les propositions")}
        Text("Recalculer ne déplace aucune séance prévue. Ton journal de séances est conservé.",style=MaterialTheme.typography.bodySmall)
    }
}
