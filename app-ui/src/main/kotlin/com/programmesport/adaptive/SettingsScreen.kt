package com.programmesport.adaptive

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.programmesport.*
import kotlinx.serialization.encodeToString

/**
 * A real, extensible Paramètres screen, one tap from "Plus".
 *
 * Until this screen existed, every setting lived three levels deep — Plus → Profil →
 * Préférences — a regression introduced by the 0.34.0 navigation rework (Profil used to be a
 * bottom-bar tab). Reported again in the 0.34 Galaxy recette (point 3). Sections below are
 * deliberately named for what they hold, not for the screen that used to hold them, so a future
 * setting has an obvious home: extend the matching panel, or add a new one.
 */
@Composable
fun SettingsScreen(
    vm: AppModel,
    state: Snapshot,
    dismiss: () -> Unit,
    openAssistantTools: () -> Unit,
    openGoals: () -> Unit,
    openPrograms: () -> Unit,
    openSync: () -> Unit,
    openDiagnostics: () -> Unit,
    openAdvancedPreferences: () -> Unit,
    openBackup: () -> Unit,
    openCsvExport: () -> Unit,
    openRestore: () -> Unit,
    openReset: () -> Unit,
) {
    val settings = state.settings
    fun update(change: Settings.() -> Settings) {
        vm.save("settings", "preferences", Codec.json.encodeToString(settings.change()))
    }
    Page("Paramètres", "Apparence, Assistant, intégrations, données et diagnostics.") {
        Secondary("Retour", dismiss)

        Panel("Apparence") {
            Choose(
                "Thème",
                settings.theme,
                linkedMapOf("system" to "Système", "light" to "Clair", "dark" to "Sombre"),
            ) { choice -> update { copy(theme = choice) } }
            Empty("Indépendant du thème du téléphone : Clair ou Sombre s'applique même s'il contredit le système.")
        }

        Panel("Assistant et IA") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(
                    checked = settings.localAssistantEnabled,
                    onCheckedChange = { checked -> update { copy(localAssistantEnabled = checked) } },
                )
                Text(
                    if (settings.localAssistantEnabled) "IA locale activée" else "IA locale désactivée",
                    Modifier.padding(start = 12.dp),
                )
            }
            Empty(
                if (settings.localAssistantEnabled)
                    "Le modèle local est tenté quand il est installé. En cas d'échec, le moteur déterministe répond toujours, sans jamais laisser la conversation sans réponse."
                else
                    "Aucune tentative de démarrage du modèle local : le moteur déterministe répond seul. Réactivez à tout moment sans réinstaller le modèle."
            )
            Empty("Le moteur déterministe reste la source de vérité pour tous les calculs sportifs, que l'IA locale soit activée ou non.")
            Secondary("Ouvrir l'Assistant · outils et modèle", openAssistantTools)
        }

        Panel("Intégrations et synchronisation") {
            Empty("Health Connect, imports GPX/FIT/TCX/Strava, provenance des données.")
            WideButton("Ouvrir la synchronisation", onClick = openSync)
            Connectors.status.forEach { c -> Text("${c.title} · ${c.message}", style = MaterialTheme.typography.bodySmall) }
        }

        Panel("Gestion des données") {
            Empty("Objectifs et programmes : modifier, mettre en pause, archiver ou supprimer, avec confirmation avant destruction.")
            WideButton("Gérer les objectifs", onClick = openGoals)
            Secondary("Gérer les programmes d'objectifs", openPrograms)
            Empty("Disponibilités par sport, allure facile, niveau de détail affiché.")
            Secondary("Préférences avancées", openAdvancedPreferences)
            Empty(
                "La sauvegarde chiffrée protège vos données personnelles et de santé avec un mot de passe que vous seul détenez ; sans lui, elle est irrécupérable."
            )
            Secondary("Créer une sauvegarde chiffrée", openBackup)
            Secondary("Exporter un CSV non chiffré", openCsvExport)
            Secondary("Vérifier et restaurer une sauvegarde", openRestore)
            Empty(
                "Avant d'entrer vos véritables données : supprimez individuellement un objectif ou un programme de test ci-dessus, ou réinitialisez tout ci-dessous."
            )
            TextButton(openReset) { Text("Réinitialiser toutes les données locales") }
        }

        Panel("Diagnostics bêta") {
            Empty("Informations techniques utiles pendant la bêta : moteur ayant répondu, latence, état mémoire.")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(
                    checked = settings.assistantDiagnosticsVisible,
                    onCheckedChange = { checked -> update { copy(assistantDiagnosticsVisible = checked) } },
                )
                Text(
                    if (settings.assistantDiagnosticsVisible) "Badge moteur affiché sous chaque réponse"
                    else "Badge moteur masqué, repliable dans « Détail »",
                    Modifier.padding(start = 12.dp),
                )
            }
            Secondary("Informations de diagnostic", openDiagnostics)
        }

        Panel("Informations") {
            Text("Programme Sport · essai ${BuildConfig.VERSION_NAME}")
            Empty("Moteur ${Versions.ENGINE} · pack ${vm.pack.version} · paramètres ${vm.pack.policy.version}.")
            Empty("Application native hors ligne, local-first. Aucune donnée envoyée hors de l'appareil sans action explicite.")
        }
    }
}
