package com.programmesport.adaptive

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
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
    openRawModelSmokeTest: () -> Unit,
    openGoals: () -> Unit,
    openPrograms: () -> Unit,
    openSync: () -> Unit,
    openDiagnostics: () -> Unit,
    openAdvancedPreferences: () -> Unit,
    openBackup: () -> Unit,
    openCsvExport: () -> Unit,
    openRestore: () -> Unit,
    openReset: () -> Unit,
    openDataManagement: () -> Unit,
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
                    modifier = Modifier.testTag("settings-local-ai"),
                )
                Text(
                    if (settings.localAssistantEnabled) "IA locale activée" else "IA locale désactivée · réponses déterministes",
                    Modifier.padding(start = 12.dp),
                )
            }
            Empty("Le moteur déterministe reste la source de vérité dans les deux cas ; désactiver n'arrête que les tentatives du modèle local.")
            Choose(
                "Profil mémoire du modèle",
                settings.inferenceBudgetId,
                InferenceBudgets.all.associate { it.id to it.title },
            ) { choice -> update { copy(inferenceBudgetId = choice) } }
            Empty(InferenceBudgets.byId(settings.inferenceBudgetId).description)
            Secondary("Ouvrir l'Assistant · outils et modèle", openAssistantTools)
        }

        Panel("Intégrations et synchronisation") {
            Empty("Health Connect, activités au format TCX, traces GPX pour les parcours, provenance des données.")
            WideButton("Ouvrir la synchronisation", onClick = openSync)
        }

        // Sauvegarde, export, effacement sélectif et remise à zéro vivent désormais dans un
        // écran qui dit ce qui est stocké et combien, au lieu de six liens dont le dernier —
        // « Réinitialiser toutes les données locales » — était un simple TextButton en bas de
        // panneau. La recette 0.37 déclare cet écran bloquant : voir DataManagementScreen.
        Panel("Gestion des données") {
            WideButton("Ouvrir la gestion des données", onClick = openDataManagement)
            Empty("Ce qui est enregistré sur cet appareil, sauvegardes, effacement par catégorie et remise à zéro.")
            Secondary("Gérer les objectifs", openGoals)
            Secondary("Gérer les programmes d'objectifs", openPrograms)
            Secondary("Préférences avancées · disponibilités, allure, niveau de détail", openAdvancedPreferences)
        }

        // Two levels, as the 0.36 recette asked: the normal interface stays human, and the
        // engine/runtime/memory detail lives behind an explicit developer mode instead of
        // leaking into the screens everyone uses.
        Panel("Diagnostics bêta") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(
                    checked = settings.developerDiagnosticsEnabled,
                    onCheckedChange = { checked -> update { copy(developerDiagnosticsEnabled = checked) } },
                    modifier = Modifier.testTag("settings-developer-diagnostics"),
                )
                Text(
                    if (settings.developerDiagnosticsEnabled) "Mode développeur actif"
                    else "Mode développeur désactivé · interface normale",
                    Modifier.padding(start = 12.dp),
                )
            }
            Empty(
                "Activé, il expose moteurs, raisons de repli, mémoire, runtime, journaux et mesures " +
                    "dans les écrans normaux. Désactivé, ces détails restent disponibles ici."
            )
            if (settings.developerDiagnosticsEnabled) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = settings.assistantDiagnosticsVisible,
                        onCheckedChange = { checked -> update { copy(assistantDiagnosticsVisible = checked) } },
                        modifier = Modifier.testTag("settings-diagnostics-visible"),
                    )
                    Text(
                        if (settings.assistantDiagnosticsVisible) "Badge moteur affiché sous chaque réponse"
                        else "Badge moteur replié dans « Détail »",
                        Modifier.padding(start = 12.dp),
                    )
                }
            }
            WideButton("Test brut du modèle · diagnostic isolé", onClick = openRawModelSmokeTest)
            Secondary("Informations de diagnostic", openDiagnostics)
        }

        Panel("Informations") {
            Text("Programme Sport · essai ${BuildConfig.VERSION_NAME}")
            Empty("Moteur ${Versions.ENGINE} · pack ${vm.pack.version} · paramètres ${vm.pack.policy.version}.")
            Empty("Application native hors ligne, local-first. Aucune donnée envoyée hors de l'appareil sans action explicite.")
        }
    }
}
