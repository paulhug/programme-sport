package com.programmesport.adaptive

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.programmesport.*
import kotlinx.coroutines.launch

@Composable
fun SyncHubScreen(
    vm: AppModel,
    state: Snapshot,
    dismiss: () -> Unit,
    onOpenHealthConnect: () -> Unit,
    onOpenFileImport: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val healthState by vm.health.state.collectAsStateWithLifecycle()
    var isSyncing by remember { mutableStateOf(false) }
    var syncFeedback by remember { mutableStateOf<String?>(null) }
    var lastSyncTimestamp by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(Unit) {
        vm.health.refresh()
    }

    Page(
        title = "Centre de Synchronisation",
        subtitle = "Centralisez et synchronisez vos données sport et santé locales sans aucun transfert cloud."
    ) {
        Secondary("Retour", dismiss)

        // Main Action Card: Synchroniser maintenant
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Synchronisation globale",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        val lastSyncText = lastSyncTimestamp?.let { "Dernière synchro : ${GoalDates.display(it)}" }
                            ?: "Prêt à synchroniser"
                        Text(
                            text = lastSyncText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                    if (isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Button(
                    onClick = {
                        scope.launch {
                            isSyncing = true
                            syncFeedback = null
                            try {
                                vm.health.refresh()
                                lastSyncTimestamp = System.currentTimeMillis()
                                syncFeedback = "Synchronisation terminée avec succès."
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                syncFeedback = "Synchronisation interrompue : vérifiez les autorisations."
                            } finally {
                                isSyncing = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    enabled = !isSyncing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(if (isSyncing) "Synchronisation en cours…" else "Synchroniser maintenant")
                }

                syncFeedback?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        // Active Sources Overview
        Panel("Sources de données actives") {
            // Source 1: Health Connect
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Health Connect (Montres & Capteurs)", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                        Text(if (healthState.access?.availability == HealthAvailability.AVAILABLE) "Disponible" else "Non détecté", style = MaterialTheme.typography.labelSmall)
                    }
                    Text(
                        "Activités, fréquence cardiaque, pas et sommeil importés directement depuis le système Android.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onOpenHealthConnect) {
                            Text("Gérer Health Connect")
                        }
                    }
                }
            }

            // Source 2: Fichiers d'activités (GPX, FIT, TCX)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Fichiers d'activités (GPX / FIT)", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                        Text("${state.activities.size} activité(s)", style = MaterialTheme.typography.labelSmall)
                    }
                    Text(
                        "Importez vos traces GPS et enregistrements de capteurs bruts sans intermédiaire.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onOpenFileImport) {
                            Text("Importer un fichier")
                        }
                    }
                }
            }

            // Source 3: Saisies manuelles
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Saisies manuelles & Tests", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                        Text("${state.observations.size} relevé(s)", style = MaterialTheme.typography.labelSmall)
                    }
                    Text(
                        "Relevés de repères, tests de performance, douleurs et bilans saisis dans l'application.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Cycle 0.37, point 4. "Non configuré" était vrai et inutile : une source bloquée par
        // un tiers et une source qui attend un geste de l'utilisateur ne sont pas la même
        // situation, et les confondre fait passer une intégration bloquée pour une
        // intégration inachevée. Le registre nomme le blocage exact et qui peut le lever.
        Panel("Toutes les sources de données") {
            Overline("Utilisables")
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.panelGap)) {
                ConnectorRegistry.usable().forEach { connector ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(connector.title, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                connector.readiness.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            connector.capability,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (connector.blocker.isNotBlank()) Text(
                            connector.blocker,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            GroupDivider()
            Overline("En attente d'un élément extérieur")
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.panelGap)) {
                ConnectorRegistry.blockedExternally().forEach { connector ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(connector.title, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                connector.readiness.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            connector.blocker,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Data Provenance Breakdown
        Panel("Traçabilité et intégrité des données") {
            val manualCount = state.activities.count { it.sources.any { s -> s.origin == Origin.MANUAL } } +
                state.observations.count { it.source.origin == Origin.MANUAL }
            val healthCount = state.activities.count { it.sources.any { s -> s.name.contains("health", ignoreCase = true) } } +
                state.observations.count { it.source.name.contains("health", ignoreCase = true) }
            val importCount = state.activities.count { it.sources.any { s -> s.origin == Origin.IMPORTED } } +
                state.observations.count { it.source.origin == Origin.IMPORTED }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Origine Health Connect :", style = MaterialTheme.typography.bodySmall)
                Text("$healthCount entrée(s)", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Origine Fichiers importés :", style = MaterialTheme.typography.bodySmall)
                Text("$importCount entrée(s)", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Origine Saisie manuelle :", style = MaterialTheme.typography.bodySmall)
                Text("$manualCount entrée(s)", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            ) {
                Text(
                    text = "Garantie locale : Vos données de santé et de performance restent cloisonnées sur cet appareil. Elles ne sont jamais partagées, ni transmises à des modèles d'IA distants.",
                    modifier = Modifier.padding(10.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
    }
}
