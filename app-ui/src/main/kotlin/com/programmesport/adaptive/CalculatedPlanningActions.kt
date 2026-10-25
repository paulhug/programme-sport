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
        Text("Votre semaine proposée",style=MaterialTheme.typography.titleMedium)
        Text("Ces propositions sont calculées depuis vos objectifs, votre temps disponible et vos séances réalisées. Il n’y a pas de plan enregistré à supprimer. Un nouveau calcul peut donner les mêmes propositions si rien n’a changé.",style=MaterialTheme.typography.bodyMedium)
        OutlinedButton(recalculate,enabled=!busy,modifier=Modifier.fillMaxWidth().testTag("planning-recalculate")) {Text("Recalculer les propositions")}
        Text("Archiver un programme le retire des listes courantes et permet de le retrouver. Supprimer le retire définitivement ; votre journal de séances est conservé.",style=MaterialTheme.typography.bodySmall)
    }
}
