package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.programmesport.*

/*
 * Paramètres (D-15, 30/10) : un seul endroit pour ce qui règle l'application et ce qui la rend personnelle.
 * Il réunit les anciens « Paramètres » et « Votre profil », qui se recouvraient (sauvegardes, diagnostics, version)
 * et cachaient le verrouillage derrière la recherche. Les écrans internes (Assistant, gestion des données,
 * synchronisation, préférences) sont ouverts tels quels ; aucune capacité n'est retirée.
 */
@Composable
fun SettingsScreen(
    vm: AppModel, state: Snapshot, dismiss: () -> Unit,
    openAssistantSettings: () -> Unit, openRawModelSmokeTest: () -> Unit,
    openGoals: () -> Unit, openPrograms: () -> Unit, openSync: () -> Unit,
    openDiagnostics: () -> Unit, openAdvancedPreferences: () -> Unit,
    openBackup: () -> Unit, openCsvExport: () -> Unit, openRestore: () -> Unit,
    openReset: () -> Unit, openDataManagement: () -> Unit,
    openBody: (() -> Unit)? = null, openMeasure: (() -> Unit)? = null,
    newPain: (() -> Unit)? = null, editPain: ((Pain) -> Unit)? = null,
    restoreTrace: (() -> Unit)? = null,
) {
    val settings = state.settings
    val consentEpoch by vm.dataEpoch.collectAsState()
    val consentHead=state.consentSettingsHead()
    val consentGestures=rememberConsentSettingsGestures(vm to consentEpoch) {vm to vm.dataEpoch.value}
    fun update(change: Settings.() -> Settings) {
        vm.updateSettings(change)
    }
    var activityImportOpen by rememberSaveable { mutableStateOf(false) }
    if (activityImportOpen) { ActivityFileImportScreen(vm) { activityImportOpen = false }; return }
    var knowledgeOpen by rememberSaveable { mutableStateOf(false) }
    if (knowledgeOpen) { KnowledgeScreen { knowledgeOpen = false }; return }
    var deletingPain by rememberSaveable { mutableStateOf<String?>(null) }

    Page("Paramètres", "Ton application, tes repères, tes données.") {
        SettingsHero()

        SettingsGroup {
            ListRow("", "Sauvegarde et restauration", "Journal et Santé réunis, avec un seul mot de passe",
                icon = SportIcons.Archive, modifier = Modifier.testTag("settings-backup"), onClick = openBackup)
        }

        SectionHeader("Ton entraînement")
        SettingsGroup {
            ListRow("", "Préférences et disponibilités", "Jours, durées, allure facile et niveau de détail des propositions",
                icon = SportIcons.Settings, modifier = Modifier.testTag("settings-preferences"), onClick = openAdvancedPreferences)
            HorizontalDivider(Modifier.padding(start = 56.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
            ListRow("", "Objectifs", "Priorités, échéances et mesures", icon = SportIcons.Goals, onClick = openGoals)
            HorizontalDivider(Modifier.padding(start = 56.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
            ListRow("", "Gérer les programmes d'objectifs", "Ensemble, pause, archive et modification", icon = SportIcons.Programs,
                onClick = openPrograms)
        }

        if (openBody != null || openMeasure != null || newPain != null) {
            SectionHeader("Ton corps")
            SettingsGroup {
                openBody?.let { ListRow("", "Carte corporelle", "Ton corps, tes douleurs et tes restrictions", icon = SportIcons.Body, onClick = it) }
                openMeasure?.let {
                    HorizontalDivider(Modifier.padding(start = 56.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
                    ListRow("", "Ajouter une mesure", "Garder une trace datée", icon = SportIcons.Progress, onClick = it)
                }
                newPain?.let {
                    HorizontalDivider(Modifier.padding(start = 56.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
                    ListRow("", "Signaler une douleur ou restriction", "Localiser et décrire ton ressenti", icon = SportIcons.Body,
                        modifier = Modifier.testTag("settings-new-pain"), onClick = it)
                }
            }
            if (state.pain.isNotEmpty()) PainList(state.pain, editPain) { deletingPain = it }
        }

        SectionHeader("Assistant")
        SettingsGroup {
            SettingsToggle(
                title = "IA locale",
                detail = if (settings.localAssistantEnabled) "Le modèle répond sur cet appareil. Tu choisis quand il est utilisé." else "Désactivée : les réponses viennent du moteur seul.",
                checked = settings.localAssistantEnabled,
                modifier = Modifier.testTag("settings-local-ai"),
                changed=consentGestures.bind<Boolean> { checked -> vm.updateConsentSettings(consentHead,consentEpoch) { copy(localAssistantEnabled = checked) } },
            )
            HorizontalDivider(Modifier.padding(start = 56.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
            ListRow("", "Ouvrir les réglages de l'Assistant", "Modèle, processeur, mémoire et accès Santé", icon = SportIcons.Assistant,
                onClick = openAssistantSettings)
        }

        SectionHeader("Carte")
        var mapBackground by rememberMapBackgroundPreference()
        SettingsGroup {
            SettingsToggle("Fond de carte en ligne", "Charger la carte depuis internet.", mapBackground,
                modifier = Modifier.testTag("map-background-switch")) { mapBackground = it }
        }

        SectionHeader("Confidentialité")
        AppLockSettingsPanel()

        SectionHeader("Données et connexions")
        SettingsGroup {
            ListRow("", "Synchronisation", "Samsung Health, Health Connect et imports", icon = SportIcons.Sync, onClick = openSync)
            HorizontalDivider(Modifier.padding(start = 56.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
            ListRow("", "Ouvrir la gestion des données", "Ce qui est enregistré, sauvegardes, restauration et effacement",
                icon = SportIcons.Archive, onClick = openDataManagement)
            HorizontalDivider(Modifier.padding(start = 56.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
            ListRow("", "Importer une activité TCX", "Strava ou autre export local, avec aperçu", icon = SportIcons.Sync,
                modifier = Modifier.testTag("settings-import-tcx")) { activityImportOpen = true }
            restoreTrace?.let {
                HorizontalDivider(Modifier.padding(start = 56.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
                ListRow("", "Restaurer une trace GPS", "Un fichier .psoutdoor, restauré dans Outdoor", icon = SportIcons.Archive,
                    modifier = Modifier.testTag("profile-restore-trace"), onClick = it)
            }
        }

        SectionHeader("Affichage")
        SettingsGroup {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Choose("Thème", settings.theme,
                    linkedMapOf("system" to "Système", "light" to "Clair", "dark" to "Sombre")) { choice -> update { copy(theme = choice) } }
            }
        }

        SectionHeader("Comprendre")
        SettingsGroup {
            ListRow("", "Connaissances et sources", "Les règles de l'application, leurs sources et leurs limites", icon = SportIcons.Library,
                modifier = Modifier.testTag("settings-knowledge")) { knowledgeOpen = true }
        }

        SectionHeader("Avancé")
        SettingsGroup {
            SettingsToggle(
                title = "Mode développeur",
                detail = "Montre les moteurs et les mesures techniques dans les écrans. Les diagnostics restent accessibles ici.",
                checked = settings.developerDiagnosticsEnabled,
                modifier = Modifier.testTag("settings-developer-diagnostics"),
            ) { checked -> update { copy(developerDiagnosticsEnabled = checked) } }
            if (settings.developerDiagnosticsEnabled) {
                HorizontalDivider(Modifier.padding(start = 56.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
                SettingsToggle(
                    title = "Badge moteur sous chaque réponse",
                    detail = "Affichage des informations du tour dans l’Assistant.",
                    checked = settings.assistantDiagnosticsVisible,
                    modifier = Modifier.testTag("settings-diagnostics-visible"),
                ) { checked -> update { copy(assistantDiagnosticsVisible = checked) } }
            }
            HorizontalDivider(Modifier.padding(start = 56.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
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
        Text("Application native hors ligne. Aucune donnée ne quitte l’appareil sans un geste explicite de ta part.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    deletingPain?.let { id -> Confirm(
        "Supprimer ce signalement ?",
        "La donnée reste dans le journal pour la provenance, mais disparaît de cet écran et des calculs.",
        "Supprimer le signalement",
        { deletingPain = null },
    ) { vm.delete("pain", id); deletingPain = null } }
}

/** Le héros des Paramètres : un seul, dans la lumière de Jour, sans chiffre ni état inventé. */
@Composable
private fun SettingsHero() {
    val u = universe(Universe.TODAY)
    Surface(shape = RoundedCornerShape(32.dp), color = Color.Transparent,
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.testTag("settings-hero")) {
        HeroBackground(u) {
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Ton programme sport", style = SportType.overline, color = u.onHeroMuted)
                Text("À ta façon.", style = MaterialTheme.typography.headlineMedium, color = u.onHero)
                Text("Une application personnelle, sur ton téléphone. Tout ce qui te concerne y reste.",
                    style = MaterialTheme.typography.bodyMedium, color = u.onHeroMuted)
            }
        }
    }
}

/** Les douleurs et restrictions déclarées, chacune modifiable et supprimable (reprise de l'ancien profil). */
@Composable
private fun PainList(pains: List<Pain>, edit: ((Pain) -> Unit)?, delete: (String) -> Unit) {
    SettingsGroup {
        Text("Douleurs et restrictions", style = MaterialTheme.typography.titleMedium)
        pains.sortedByDescending { it.at }.forEachIndexed { i, p ->
            if (i > 0) HorizontalDivider()
            Column(Modifier.fillMaxWidth().testTag("settings-pain-${p.id}"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${BodyLocation.label(p)} · ${p.intensity?.let { "$it/10" } ?: "Intensité inconnue"} · " +
                    when (p.status) { "resolved" -> "résolue"; "recovering" -> "en amélioration"; else -> "active" },
                    style = MaterialTheme.typography.bodyMedium)
                Text("Signalée le ${date(p.at)} · ${p.context}", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                p.reviewAt?.let { at ->
                    val due = p.status != "resolved" && at <= System.currentTimeMillis()
                    Text((if (due) "À réévaluer depuis le " else "Réévaluation prévue le ") + date(at), style = MaterialTheme.typography.bodySmall)
                    if (due) Text("Fais le point sur ce signalement ; ses restrictions restent inchangées.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    edit?.let { TextButton({ it(p) }) { Text("Modifier") } }
                    TextButton({ delete(p.id) }) { Text("Supprimer") }
                }
            }
        }
    }
}

@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    // Un groupe One UI : une seule carte, ses lignes à plat dedans (jamais une carte dans une carte).
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()) {
        androidx.compose.runtime.CompositionLocalProvider(LocalListRowFlat provides true) {
            Column(Modifier.padding(horizontal = 4.dp, vertical = 4.dp), content = content)
        }
    }
}

@Composable
private fun SettingsToggle(title: String, detail: String, checked: Boolean, modifier: Modifier, changed: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = changed, modifier = modifier)
    }
}
