package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.programmesport.*
import kotlinx.serialization.encodeToString

/** Settings are grouped by the decision made here, with advanced details behind real routes. */
@Composable
fun SettingsScreen(
    vm: AppModel, state: Snapshot, dismiss: () -> Unit,
    openAssistantSettings: () -> Unit, openRawModelSmokeTest: () -> Unit,
    openGoals: () -> Unit, openPrograms: () -> Unit, openSync: () -> Unit,
    openDiagnostics: () -> Unit, openAdvancedPreferences: () -> Unit,
    openBackup: () -> Unit, openCsvExport: () -> Unit, openRestore: () -> Unit,
    openReset: () -> Unit, openDataManagement: () -> Unit,
) {
    val settings = state.settings
    fun update(change: Settings.() -> Settings) {
        vm.save("settings", "preferences", Codec.json.encodeToString(settings.change()))
    }
    Page("Paramètres", "Votre expérience, vos choix, vos données.") {
        Secondary("Retour", dismiss)
        SignatureSurface(SignatureTone.CALM) {
            Overline("VOTRE PROGRAMME SPORT")
            Text("À votre façon.", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            Text("Une application personnelle, sur votre téléphone. Les réglages suivent votre rythme.",
                style = MaterialTheme.typography.bodyLarge)
            Choose("Thème", settings.theme,
                linkedMapOf("system" to "Système", "light" to "Clair", "dark" to "Sombre")) { choice -> update { copy(theme = choice) } }
        }
        SectionHeader("Assistant et conversations")
        SettingsGroup {
            SettingsToggle(
                title = if (settings.localAssistantEnabled) "IA locale activée" else "IA locale désactivée · réponses du moteur seul",
                detail = "Le modèle répond sur cet appareil. Vous choisissez quand il est utilisé.",
                checked = settings.localAssistantEnabled,
                modifier = Modifier.testTag("settings-local-ai"),
            ) { checked -> update { copy(localAssistantEnabled = checked) } }
            HorizontalDivider()
            ListRow("", "Ouvrir les réglages de l'Assistant", "Modèle, processeur et mémoire", icon = SportIcons.Assistant,
                onClick = openAssistantSettings)
        }
        SectionHeader("Connexions et données")
        SettingsGroup {
            ListRow("", "Ouvrir la synchronisation", "Samsung Health, Health Connect et imports", icon = SportIcons.Sync, onClick = openSync)
            HorizontalDivider()
            ListRow("", "Ouvrir la gestion des données", "Ce qui est enregistré, sauvegardes et effacement", icon = SportIcons.Archive,
                onClick = openDataManagement)
        }
        SectionHeader("Votre entraînement")
        SettingsGroup {
            ListRow("", "Gérer les objectifs", "Priorités, échéances et mesures", icon = SportIcons.Goals, onClick = openGoals)
            HorizontalDivider()
            ListRow("", "Gérer les programmes d'objectifs", "Ensemble, pause, archive et modification", icon = SportIcons.Programs,
                onClick = openPrograms)
            HorizontalDivider()
            ListRow("", "Préférences avancées · disponibilités, allure, niveau de détail", "Personnaliser les propositions du moteur",
                icon = SportIcons.Settings, onClick = openAdvancedPreferences)
        }
        SectionHeader("Diagnostics bêta")
        SettingsGroup {
            SettingsToggle(
                title = if (settings.developerDiagnosticsEnabled) "Mode développeur actif" else "Mode développeur désactivé · interface normale",
                detail = "Expose les moteurs et mesures techniques dans les écrans. Les diagnostics restent accessibles ici.",
                checked = settings.developerDiagnosticsEnabled,
                modifier = Modifier.testTag("settings-developer-diagnostics"),
            ) { checked -> update { copy(developerDiagnosticsEnabled = checked) } }
            if (settings.developerDiagnosticsEnabled) {
                HorizontalDivider()
                SettingsToggle(
                    title = if (settings.assistantDiagnosticsVisible) "Badge moteur affiché sous chaque réponse" else "Badge moteur replié dans « Détail »",
                    detail = "Affichage des informations du tour dans l’Assistant.",
                    checked = settings.assistantDiagnosticsVisible,
                    modifier = Modifier.testTag("settings-diagnostics-visible"),
                ) { checked -> update { copy(assistantDiagnosticsVisible = checked) } }
            }
            HorizontalDivider()
            ListRow("", "Test brut du modèle · diagnostic isolé", "Une vérification indépendante du fil", icon = SportIcons.Tests,
                onClick = openRawModelSmokeTest)
            ListRow("", "Informations de diagnostic", "Version et état de l’appareil", icon = SportIcons.Settings, onClick = openDiagnostics)
        }
        if (BuildConfig.PRIVATE_RECIPE) {
            val context = LocalContext.current
            val capture by RecipeCapture.allowed.collectAsState()
            SectionHeader("Version privée de recette")
            SettingsGroup {
                SettingsToggle(
                    title = if (capture) "Captures d'écran autorisées" else "Captures d'écran protégées",
                    detail = "Uniquement sur cette APK privée. Le verrouillage de l'application les bloque encore. La version publique, le chiffrement, les permissions et les exports ne changent pas.",
                    checked = capture,
                    modifier = Modifier.testTag("settings-recipe-capture"),
                ) { RecipeCapture.set(context, it) }
            }
            if (capture) Text(
                "Captures autorisées sur cette version privée, y compris Santé. Elles se referment dès que l'application est verrouillée.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("settings-recipe-capture-notice"),
            )
        }
        Text(RecipeIdentity.label, style = MaterialTheme.typography.titleSmall)
        Text("Moteur ${Versions.ENGINE} · pack ${vm.pack.version} · paramètres ${vm.pack.policy.version}.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Application native hors ligne. Aucune donnée envoyée hors de l’appareil sans action explicite.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
private fun SettingsToggle(title: String, detail: String, checked: Boolean, modifier: Modifier, changed: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = changed, modifier = modifier)
    }
}
