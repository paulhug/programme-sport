package com.programmesport.adaptive

import androidx.compose.runtime.rememberCoroutineScope

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.programmesport.*
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString

/**
 * Paramètres → Assistant / IA.
 *
 * Jusqu'à la 0.41, la gestion du modèle vivait DANS le fil de discussion : un panneau « Outils »
 * de cinq candidats, d'empreintes et de boutons s'ouvrait au-dessus de la conversation. La
 * directive du cycle 0.42 le dit : la conversation doit ressembler à un Assistant, pas à un écran
 * de réglage. Tout ce qui configure l'Assistant vit donc ici ; le fil n'en garde qu'un bandeau
 * compact quand aucun modèle ne peut répondre.
 */
@Composable
internal fun AssistantSettingsScreen(
    vm: AppModel,
    state: Snapshot,
    back: () -> Unit,
    openRawModelSmokeTest: () -> Unit,
) {
    val settings = state.settings
    val consentEpoch by vm.dataEpoch.collectAsState()
    val consentHead=state.consentSettingsHead()
    val consentGestures=rememberConsentSettingsGestures(Triple(vm,consentHead,consentEpoch)) {
        Triple(vm,vm.state.value.consentSettingsHead(),vm.dataEpoch.value)
    }
    // A current OFF gesture may revoke only this field on a newer head. The
    // repository enforces that exact exception; grants still require the head.
    val localAiGestures=rememberConsentSettingsGestures(vm to consentEpoch) {vm to vm.dataEpoch.value}
    fun update(change: Settings.() -> Settings) {
        vm.updateSettings(change)
    }
    val runtime = vm.localAssistant
    val stage by runtime.downloadStage.collectAsState()
    var installed by remember { mutableStateOf(runtime.installed()) }
    LaunchedEffect(stage) { installed = runtime.installed() }
    val importModel = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runtime.startImport(uri)
    }
    val importing = stage in setOf("downloading", "verifying", "resolving")
    val activeBackend by runtime.activeBackend.collectAsState()
    val backendNote by runtime.backendNote.collectAsState()

    Page(
        "Assistant / IA",
        "Ta conversation, sur ton téléphone.",
    ) {
        NanoSettingsPanel(vm.nanoAssistant, nanoPreparationWifi(LocalContext.current))

        SignatureSurface(SignatureTone.CALM) {
            Text("Conversation et accès", style = MaterialTheme.typography.titleLarge)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("IA locale", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (settings.localAssistantEnabled) "Assistant sur le téléphone activé ; il est vérifié à chaque utilisation"
                        else "Désactivée · aucun modèle du téléphone ne répond",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Switch(
                    checked = settings.localAssistantEnabled,
                    onCheckedChange = localAiGestures.bind<Boolean> { checked -> vm.updateConsentSettings(consentHead,consentEpoch) { copy(localAssistantEnabled = checked) } },
                    modifier = Modifier.testTag("assistant-settings-local-ai"),
                )
            }
            Empty("Désactiver l’IA locale laisse l’application et, si elle est autorisée, l’IA en ligne répondre. Quand elle est activée, Gemma (s’il est installé) puis Gemini Nano répondent d’abord en mode Auto.")
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    Text("Données santé locales", style=MaterialTheme.typography.titleMedium)
                    Text("Répondre à mes questions avec les archives santé", style=MaterialTheme.typography.bodyMedium)
                }
                Switch(settings.assistantHealthAccess,consentGestures.bind<Boolean> { checked->vm.updateConsentSettings(consentHead,consentEpoch) { copy(assistantHealthAccess=checked) } },
                    modifier=Modifier.testTag("assistant-settings-health-access"))
            }
            Empty("Uniquement à ta demande : période et familles utiles, calculées sur ce téléphone. Le modèle reçoit un résumé et ses références, jamais la base brute, les coordonnées GPS ou les commentaires source. Aucun envoi distant.")
        }

        SignatureSurface(SignatureTone.CALM) {
            AssistantAboutMeField(settings.assistantAboutMe) { text -> vm.updateSettings { copy(assistantAboutMe = text) } }
        }

        Disclosure("Modèles importés (facultatif)", "assistant-imported-models") {
            ModelManagerCard(
                vm = vm, installed = installed, analysing = importing,
                onInstallChange = { installed = it },
                onImportRequest = { importModel.launch(arrayOf("application/octet-stream", "*/*")) },
            )

            Panel("Performance sur cet appareil") {
                Text("Ajuster la fluidité", style=MaterialTheme.typography.headlineSmall)
                Text("Le choix automatique garde un repli CPU si le GPU ne répond pas correctement. Ces réglages ne changent pas tes données.", style=MaterialTheme.typography.bodyMedium, color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Panel("Processeur", elevated=true) {
                Choose(
                    "Processeur du modèle",
                    settings.assistantBackend,
                    linkedMapOf(
                        NativeInferenceEngine.BACKEND_AUTO to "Automatique (recommandé)",
                        NativeInferenceEngine.BACKEND_GPU to "Processeur graphique (GPU)",
                        NativeInferenceEngine.BACKEND_CPU to "Processeur central (CPU)",
                    ),
                ) { choice -> update { copy(assistantBackend = choice) } }
                Empty(
                    "Automatique essaie le GPU et le vérifie par une vraie réponse avant de s'en servir ; " +
                        "s'il échoue, le processeur central prend le relais, et ce GPU n'est plus retenté " +
                        "sur cet appareil tant que tu ne le demandes pas."
                )
                if (activeBackend.isNotBlank()) Empty("Dernière réponse servie par : $activeBackend")
                if (backendNote.isNotBlank()) Empty(backendNote)
                Secondary("Réessayer le GPU") {
                    runtime.resetGpu()
                    vm.message.value = "Le GPU sera essayé à nouveau au prochain message."
                }
            }

            Panel("Mémoire", elevated=true) {
                Choose(
                    "Profil mémoire du modèle",
                    settings.inferenceBudgetId,
                    InferenceBudgets.all.associate { it.id to it.title },
                ) { choice -> update { copy(inferenceBudgetId = choice) } }
                Empty(InferenceBudgets.byId(settings.inferenceBudgetId).description)
            }
        }

        CloudAssistantPanel(vm)

        if (settings.developerDiagnosticsEnabled) Panel("Diagnostics bêta") {
            Empty("Le test brut exécute le modèle seul, hors du pipeline de l'Assistant.")
            Secondary("Test brut du modèle", openRawModelSmokeTest)
        }
    }
}

@Composable
fun ModelManagerCard(
    vm: AppModel,
    installed: Boolean,
    analysing: Boolean,
    onInstallChange: (Boolean) -> Unit,
    onImportRequest: () -> Unit
) {
    val runtime = vm.localAssistant
    val scope = rememberCoroutineScope()
    var confirming by remember { mutableStateOf(false) }
    var confirmationJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val downloaded by runtime.downloadBytes.collectAsState()
    val downloadStage by runtime.downloadStage.collectAsState()
    val pendingDigest by runtime.pendingDigest.collectAsState()
    val installError by runtime.installError.collectAsState()
    // Une seule source de vérité. Il y en avait deux : `chosenId`, tenue par cet écran, et
    // `runtime.card`, relue du disque. Dès que la sélection changeait ailleurs — la bannière
    // « essayer ce modèle » appelle aussi `select()` — le point « ● » marquait une ligne et le
    // bouton installait l'autre. C'est le défaut rapporté sur l'appareil.
    val model by runtime.selected.collectAsState()
    val evidence by runtime.runtimeEvidence.collectAsState()
    val availableSpace = remember(installed, model.id, downloadStage) { runtime.availableBytes() }
    val requiredSpace = remember(model.id, downloadStage, downloaded) { runtime.requiredBytes() }
    val hasEnoughSpace = availableSpace > (requiredSpace - downloaded + 256L * 1024 * 1024)
    val busy = downloadStage == "downloading" || downloadStage == "verifying" || downloadStage == "resolving"

    Panel("Modèle local") {
        // Le choix d'abord : c'est la décision de produit du cycle 0.39. E4B n'est plus « le »
        // modèle. Ce que la 0.39 oubliait, et que ce cycle ajoute : dire lequel est SUR
        // L'APPAREIL. Un sélecteur muet là-dessus transforme un choix en repli silencieux.
        SignatureSurface(SignatureTone.CALM, Modifier.testTag("model-selected-summary-v2")) {
            Overline("Modèle importé sélectionné")
            Text(model.title, style=MaterialTheme.typography.headlineSmall)
            Text(model.rationale, style=MaterialTheme.typography.bodyMedium)
            Text(
                when {
                    pendingDigest != null -> "Vérification personnelle attendue"
                    installed -> "Fichier présent sur ce téléphone"
                    busy -> "Installation en cours"
                    downloaded > 0 -> "Téléchargement à reprendre"
                    else -> "Installation nécessaire"
                },
                style=MaterialTheme.typography.labelLarge,
                color=MaterialTheme.colorScheme.primary,
            )
        }
        Text("Choisir un modèle", style=MaterialTheme.typography.titleMedium)
        // D-30 : le modèle du téléphone est facultatif ; hors ligne, le moteur et les fiches terrain répondent sans lui.
        Text("Facultatif. Sans réseau, l'application et les Fiches terrain fonctionnent sans modèle. Télécharge-le en Wi-Fi avant un voyage sans réseau (3,6 Go), et supprime-le au retour.",
            style=MaterialTheme.typography.bodyMedium, color=MaterialTheme.colorScheme.onSurfaceVariant, modifier=Modifier.testTag("assistant-local-optional"))
        // La carte « AICore » (étude ancienne) contredisait la ligne Gemini Nano : Nano a son propre bloc, en haut.
        com.programmesport.LocalModels.all.filter { it.runtime != com.programmesport.LocalRuntimeKind.ANDROID_AICORE }.forEach { candidate ->
            val current = candidate.id == model.id
            // `candidate.id` fait partie des clés : un `remember` dans une boucle est
            // mémorisé par position, ce qui ne tient que tant que la liste ne bouge pas. Le
            // catalogue est constant aujourd'hui ; en dépendre serait un piège pour le jour
            // où il ne le sera plus, et ce fichier existe justement parce que le catalogue
            // est devenu une donnée.
            val here = remember(candidate.id, model.id, downloadStage, installed) {
                runtime.installed(candidate)
            }
            val started = remember(candidate.id, model.id, downloadStage, downloaded) {
                runtime.partialBytes(candidate)
            }
            val detail = buildString {
                append(
                    when {
                        here -> "Sur cet appareil"
                        !candidate.installable -> "Non installable"
                        started > 0 -> "Commencé : ${humanBytes(started)} reçus"
                        else -> "À télécharger"
                    }
                )
                if (candidate.approximateBytes > 0) append(" · ${humanBytes(candidate.approximateBytes)}")
                append(" · ${candidate.trust.label}")
            }
            Surface(
                shape=RoundedCornerShape(22.dp),
                color=if(current) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                onClick = {
                    if (candidate.installable && !current) {
                        runtime.select(candidate)
                        val nowInstalled = runtime.installed()
                        onInstallChange(nowInstalled)
                        // Dire ce que le choix vient de faire. Basculer vers un modèle absent
                        // éteint l'Assistant conversationnel : c'est une conséquence, pas un
                        // détail, et elle doit être annoncée au moment où elle se produit.
                        vm.message.value = if (nowInstalled)
                            "${candidate.title} : fichier présent ; le moteur sera vérifié au prochain message."
                        else
                            "${candidate.title} n'est pas installé. Tant qu'il ne l'est pas, l'Assistant répond avec le moteur déterministe."
                    } else if (!candidate.installable) {
                        vm.message.value = candidate.blocker
                    }
                },
                modifier=Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(16.dp), horizontalArrangement=Arrangement.spacedBy(12.dp), verticalAlignment=Alignment.CenterVertically) {
                    Icon(SportIcons.Assistant, null, Modifier.size(24.dp), MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        Text(candidate.title, style=MaterialTheme.typography.titleMedium)
                        Text(detail, style=MaterialTheme.typography.bodySmall)
                        if(current) Text("Sélectionné", style=MaterialTheme.typography.labelMedium, color=MaterialTheme.colorScheme.primary)
                    }
                }
            }
            if (candidate.blocker.isNotBlank() && candidate.id == model.id) Empty(candidate.blocker)
        }
        GroupDivider()

        Overline("Installation et confiance")

        installError?.let { failure ->
            // Ce bloc est la réponse à dix bêtas de « Modèle non installé » sans suite. Il dit
            // ce qui a échoué, et il ne remplace pas le bouton : reprendre reste possible.
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.errorContainer,
            ) {
                Text(
                    failure,
                    modifier = Modifier.padding(16.dp).testTag("model-install-error"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }

        when {
            pendingDigest != null -> {
                // Le cœur du modèle de confiance « constatée ». L'application ne prétend pas
                // avoir vérifié cette empreinte : elle l'a calculée et vous demande de la
                // comparer. Rien n'est activé avant.
                Text(
                    "Fichier reçu, non activé. Compare cette empreinte à celle publiée par " +
                        "${model.repository} avant de l'accepter.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                SelectionContainer {
                    Text(
                        pendingDigest.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.testTag("model-pending-digest"),
                    )
                }
                if (confirming) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text("Vérification du fichier avant activation…")
                    Secondary("Annuler la vérification") { confirmationJob?.cancel() }
                }
                // Confirmation owns the model and digest that were actually displayed.
                val reviewedModel = model
                val reviewedDigest = pendingDigest.orEmpty()
                WideButton("L'empreinte correspond : activer ce modèle", enabled = !confirming && !busy) {
                    confirmationJob = scope.launchGuarded(vm, "l'activation du modèle") {
                        confirming = true
                        try {
                            if (runtime.confirmPendingDigest(reviewedModel.id, reviewedDigest)) {
                                onInstallChange(runtime.installed())
                                vm.message.value = "${reviewedModel.title} activé."
                            } else vm.message.value = "Le modèle ou son fichier a changé, est absent ou altéré. Relis l'empreinte ou reprends l'installation."
                        } finally { confirming = false }
                    }
                }
                if (!confirming && !busy) Secondary("Elle ne correspond pas : supprimer le fichier") {
                    runtime.rejectPendingDigest()
                    onInstallChange(false)
                    vm.message.value = "Fichier supprimé. Aucun modèle n'a été activé."
                }
            }

            installed -> {
                Column(Modifier.fillMaxWidth(), verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Column {
                        Text(
                            "${model.title} : fichier présent",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                            modifier = Modifier.testTag("model-installed"),
                        )
                        Text(
                            "${humanBytes(requiredSpace)} · ${model.trust.label} · exécuté dans un processus isolé",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            if (evidence.installationVerified) "Reçu SHA-256 actuel"
                            else "Vérification du fichier nécessaire avant inférence",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Text(evidence.statusFr(), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("model-runtime-evidence"))
                Empty("Inférence 100 % sur l'appareil. Tes messages et journaux ne quittent jamais ce téléphone.")
                if (busy) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(if (downloadStage == "verifying") "Vérification du fichier…" else "Réparation de l'installation…")
                    Secondary("Annuler la vérification ou la réparation", runtime::pauseInstall)
                } else Secondary("Vérifier ou réparer ce modèle", runtime::startInstall)
                Secondary("Supprimer ce modèle (libérer ${humanBytes(requiredSpace)})") {
                    if (runtime.deleteModel()) {
                        onInstallChange(false)
                        vm.message.value = "Modèle supprimé : ${humanBytes(requiredSpace)} libérés."
                    }
                }
            }

            else -> {
                val percent = if (requiredSpace > 0)
                    ((downloaded * 100) / requiredSpace).toInt().coerceIn(0, 100) else 0

                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (model.trust == com.programmesport.ModelTrust.PINNED)
                            "Stockage requis : ${humanBytes(requiredSpace)}"
                        else "Stockage annoncé : environ ${humanBytes(requiredSpace)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "Disponible : ${humanBytes(availableSpace)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasEnoughSpace) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                }

                if (!hasEnoughSpace) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            "Espace insuffisant pour installer le modèle. Libère au moins " +
                                "${humanBytes((requiredSpace - availableSpace).coerceAtLeast(0L) + 300L * 1024 * 1024)}.",
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }

                if (busy || downloaded > 0) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                when (downloadStage) {
                                    "resolving" -> "Lecture du dépôt…"
                                    "verifying" -> "Calcul de l'empreinte SHA-256…"
                                    "downloading" -> "Téléchargement : $percent %"
                                    else -> "Téléchargement suspendu : $percent %"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                                modifier = Modifier.testTag("model-download-stage"),
                            )
                            Text(
                                "${humanBytes(downloaded)} / ${humanBytes(requiredSpace)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (downloadStage == "verifying" || downloadStage == "resolving") {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        } else {
                            LinearProgressIndicator(
                                progress = { percent / 100f },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (busy) {
                            Button(
                                onClick = { runtime.pauseInstall() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Suspendre")
                            }
                        } else {
                            Button(
                                onClick = { if (hasEnoughSpace) runtime.startInstall() },
                                modifier = Modifier.weight(1f),
                                enabled = hasEnoughSpace
                            ) {
                                Text(if (downloaded > 0) "Reprendre le téléchargement" else "Démarrer le téléchargement")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                runtime.pauseInstall()
                                runtime.deleteModel()
                                onInstallChange(false)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Annuler & Effacer")
                        }
                    }
                } else {
                    WideButton(
                        text = "Télécharger ${model.title} (${humanBytes(requiredSpace)})",
                        enabled = hasEnoughSpace && !analysing && model.installable
                    ) { runtime.startInstall() }
                }

                Empty(
                    "Le téléchargement continue si tu quittes cet écran, et reprend là où il " +
                        "s'est arrêté s'il est interrompu."
                )

                Secondary("Importer un fichier .${model.filename.substringAfterLast('.', "bin")} déjà téléchargé") {
                    onImportRequest()
                }
                Empty(
                    if (model.trust == com.programmesport.ModelTrust.PINNED)
                        "Empreinte SHA-256 épinglée dans l'application : ${model.sha256?.take(10)}… " +
                            "Un fichier différent est refusé. Aucun compte requis."
                    else
                        "Empreinte non épinglée : elle sera calculée à la réception et te sera " +
                            "montrée pour comparaison avec celle publiée par ${model.repository}. " +
                            "Aucun compte requis."
                )
            }
        }
    }
}


/**
 * D-25 à D-27 — l'Assistant en ligne : Mistral (crédits de l'abonnement) pour la conversation courante, Claude pour les
 * tours exigeants. Chaque clé est collée une fois, chiffrée par le Keystore, jamais réaffichée ; chaque fournisseur a
 * son plafond et sa dépense du mois. Consentement Santé séparé : sans lui, aucune donnée de santé ne part en ligne.
 */
@Composable
private fun CloudAssistantPanel(vm: AppModel) {
    val mistralRevision=vm.cloudKeys.accessRevision()
    val claudeRevision=vm.claudeKeys.accessRevision()
    var anyKey by remember(mistralRevision,claudeRevision) { mutableStateOf(vm.cloudKeys.present() || vm.claudeKeys.present()) }
    val changes by vm.cloudPreferences.changes.collectAsState()
    val epoch by vm.dataEpoch.collectAsState()
    val policyRevision=remember(changes) {vm.cloudPreferences.accessRevision()}
    val enabled=vm.cloudPreferences.enabled
    val health=vm.cloudPreferences.healthConsent
    val gestures=rememberConsentSettingsGestures(listOf(vm,epoch,policyRevision,mistralRevision,claudeRevision)) {
        listOf(vm,vm.dataEpoch.value,vm.cloudPreferences.accessRevision(),vm.cloudKeys.accessRevision(),vm.claudeKeys.accessRevision())
    }
    // Recette S21+ : après l'enregistrement d'une première clé, l'interrupteur restait éteint et l'Assistant « sans IA »
    // sans explication. Enregistrer la première clé vaut demande d'activation ; la santé garde son consentement à part.
    fun keysChanged() {
        val had = anyKey
        anyKey = vm.cloudKeys.present() || vm.claudeKeys.present()
        if (!had && anyKey && !vm.cloudPreferences.enabled) vm.cloudPreferences.enabled = true
    }
    Panel("Assistant en ligne") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Mistral et Claude", style = MaterialTheme.typography.titleMedium)
                Text(when {
                    !anyKey -> "Ajoute au moins une clé pour l'activer"
                    enabled -> "Actif · repli sur le modèle du téléphone sans réseau ou aux plafonds"
                    else -> "Désactivé · l'Assistant reste sur le téléphone"
                }, style = MaterialTheme.typography.bodyMedium)
            }
            Switch(enabled && anyKey, gestures.bind<Boolean> { checked -> vm.cloudPreferences.enabled = checked }, enabled = anyKey,
                modifier = Modifier.testTag("assistant-cloud-enabled"))
        }
        Empty("La conversation courante passe par Mistral Large 4 (entreprise française, hébergement en Europe). Les questions qui demandent le plus de justesse (santé, plan, analyse de tes données, objectifs) passent par Claude Sonnet, puis Claude Haiku près du plafond. Les échanges partent en direct et chiffrés ; tes clés restent chiffrées sur ce téléphone.")
        ProviderBlock(gestures,"Mistral", "mistral", vm.cloudKeys, vm.cloudPreferences, vm.cloudBudget, listOf(10, 25, 30, 50), 30, { vm.pauseCloudProvider("mistral", it) }) { keysChanged() }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        ProviderBlock(gestures,"Claude", "anthropic", vm.claudeKeys, vm.cloudPreferences, vm.claudeBudget, listOf(2, 5, 10, 20), 2, { vm.pauseCloudProvider("anthropic", it) }) { keysChanged() }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Santé avec l'Assistant en ligne", style = MaterialTheme.typography.titleMedium)
                // Recette S21+ : le libellé restait « Désactivé » interrupteur coché ; il suit maintenant l'état réel.
                Text(if (health) "Activé : les données de santé utiles à ta question peuvent partir vers l'Assistant en ligne"
                    else "Désactivé : aucune donnée de santé ne part en ligne", style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag("assistant-cloud-health-state"))
            }
            Switch(health, gestures.bind<Boolean> { checked -> vm.cloudPreferences.healthConsent = checked }, modifier = Modifier.testTag("assistant-cloud-health"))
        }
        Empty("Au plafond de l'application pour un fournisseur, l'autre prend le relais, puis le modèle du téléphone jusqu'au mois suivant.")
        Empty("Pour une garantie côté fournisseur, règle aussi une limite de dépense dans ton compte Mistral et ton compte Anthropic.")
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        val weather by vm.dayWeatherHost.state.collectAsState()
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Météo du matin dans Jour", style = MaterialTheme.typography.titleMedium)
                Text("Position arrondie à environ 10 km, envoyée à Open-Meteo", style = MaterialTheme.typography.bodyMedium)
            }
            Switch(weather.consent, { on -> if (on) vm.dayWeatherHost.enable() else vm.dayWeatherHost.disable() }, modifier = Modifier.testTag("assistant-day-weather"))
        }
    }
}

@Composable
private fun ProviderBlock(gestures:ConsentSettingsGestures.Lease,name: String, tag: String, keys: EncryptedCloudKeyStore, prefs: CloudAssistantPreferences, ledger: CloudBudgetLedger, caps: List<Int>, defaultCap: Int, pause: (Boolean) -> Unit, changed: () -> Unit) {
    var hasKey by remember { mutableStateOf(keys.present()) }
    var draft by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var budget by remember { mutableStateOf(runCatching { ledger.snapshot() }.getOrNull()) }
    val running=!prefs.paused(tag)
    fun euros(micros: Long) = "%.2f €".format(java.util.Locale.FRANCE, micros / 1_000_000.0)
    Text(name, style = MaterialTheme.typography.titleSmall)
    if (!hasKey) {
        OutlinedTextField(draft, { draft = it.trim(); error = null }, Modifier.fillMaxWidth().testTag("assistant-cloud-key-$tag"),
            label = { Text("Clé d'API $name") }, singleLine = true,
            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        Secondary("Enregistrer la clé $name") {
            runCatching { keys.save(draft) }.onSuccess {
                draft = ""; hasKey = true
                // Un plafond nul bloquerait tout : on part du plafond par défaut de ce fournisseur.
                runCatching { if (ledger.snapshot().ceilingMicros == 0L) ledger.setCeiling(defaultCap * 1_000_000L) }
                budget = runCatching { ledger.snapshot() }.getOrNull(); changed()
            }.onFailure { error = "Cette clé ne semble pas valide." }
        }
    } else {
        // L'arrêt d'un seul fournisseur : sa clé reste, l'autre puis le téléphone répondent à sa place.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (running) "$name répond" else "$name à l'arrêt", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Switch(running, gestures.bind<Boolean> { on -> pause(!on); changed() }, modifier = Modifier.testTag("assistant-cloud-run-$tag"))
        }
        // D10 : vérification gratuite (liste des modèles), résultat précis à l'écran.
        val scope = rememberCoroutineScope()
        var checking by remember { mutableStateOf(false) }
        var check by remember { mutableStateOf<CloudKeyCheck.Result?>(null) }
        Secondary(if (checking) "Vérification…" else "Vérifier la connexion $name") {
            if (!checking) { checking = true; check = null
                scope.launch {
                    val key = keys.read()
                    check = if (key == null) CloudKeyCheck.Result(CloudKeyCheck.Verdict.KEY_REFUSED, "Clé $name illisible sur ce téléphone : enregistre-la à nouveau.")
                        else if (tag == "mistral") CloudKeyCheck.mistral(key, prefs.model) else CloudKeyCheck.claude(key)
                    checking = false
                }
            }
        }
        check?.let { Text(it.messageFr, Modifier.testTag("assistant-cloud-check-$tag"), style = MaterialTheme.typography.bodySmall,
            color = if (it.verdict == CloudKeyCheck.Verdict.OK) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error) }
        Secondary("Retirer la clé $name") {
            // A running tool round can still hold the key in memory: stop that provider first.
            pause(true)
            keys.clear()
            hasKey = false
            changed()
        }
    }
    val state = budget
    if (state != null && hasKey) {
        Text("Plafond de l'application : ${euros(state.ceilingMicros)} ce mois-ci", style = MaterialTheme.typography.bodyMedium)
        Text("Ce mois-ci : ${euros(state.spentMicros)} sur ${euros(state.ceilingMicros)}", style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.testTag("assistant-cloud-spent-$tag"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            caps.forEach { cap ->
                FilterChip(state.ceilingMicros == cap * 1_000_000L, {
                    runCatching { ledger.setCeiling(cap * 1_000_000L) }; budget = runCatching { ledger.snapshot() }.getOrNull()
                }, { Text("$cap €") })
            }
        }
    }
}

/** The same controls used in Settings, independently testable without a native AICore client. */
@Composable
internal fun NanoSettingsPanel(backend: NanoAssistant, wifi: kotlinx.coroutines.flow.Flow<Boolean>) {
    val scope = rememberCoroutineScope()
        val nano by backend.availability.collectAsState()
        val nanoPreparation by backend.preparation.collectAsState()
        var checkingNano by remember { mutableStateOf(false) }
        SignatureSurface(SignatureTone.CALM) {
            Text("Gemini Nano sur cet appareil", style = MaterialTheme.typography.titleMedium)
            Text(nanoAvailabilityFr(nano, nanoPreparation.active), Modifier.testTag("nano-availability"))
            Text("Le moteur et les fiches terrain restent disponibles sans modèle. Aucun téléchargement n'est lancé par cette vérification.")
            Text("Lecture et analyse libres · toute écriture reste à confirmer", style = MaterialTheme.typography.labelLarge)
            OutlinedButton(onClick = { scope.launch {
                checkingNano = true
                try { backend.refresh() } finally { checkingNano = false }
            } }, enabled = !checkingNano && !nanoPreparation.active, modifier = Modifier.testTag("nano-check")) {
                Text(if (checkingNano) "Vérification…" else "Vérifier la disponibilité")
            }
            if (nano == NanoAssistant.Availability.DOWNLOADABLE || nanoPreparation.error != null && nano != NanoAssistant.Availability.AVAILABLE) {
                Text("Le téléchargement ne commence qu'à ta demande, sur un réseau Wi-Fi validé.")
                Button(onClick = { scope.launch { backend.prepare(wifi) } },
                    enabled = !checkingNano && !nanoPreparation.active, modifier = Modifier.testTag("nano-prepare")) {
                    Text("Préparer Gemini Nano")
                }
            }
            if (nanoPreparation.active) {
                LinearProgressIndicator(Modifier.fillMaxWidth().testTag("nano-progress"))
                Text(nanoPreparation.total?.takeIf { it > 0 }?.let {
                    "${nanoPreparation.downloaded / 1_000_000} / ${it / 1_000_000} Mo reçus"
                } ?: "Préparation en cours · ${nanoPreparation.downloaded / 1_000_000} Mo reçus")
            }
            nanoPreparation.error?.let { Text(it, Modifier.testTag("nano-preparation-error")) }
        }
}

/** Only facts reported by the Nano service; imported model files have a separate lifecycle. */
internal fun nanoAvailabilityFr(availability: NanoAssistant.Availability, preparing: Boolean): String = when {
    preparing || availability == NanoAssistant.Availability.DOWNLOADING -> "Installation en cours"
    availability == NanoAssistant.Availability.AVAILABLE -> "Disponible"
    availability == NanoAssistant.Availability.DOWNLOADABLE -> "À installer"
    availability == NanoAssistant.Availability.UNKNOWN -> "Disponibilité à vérifier"
    availability == NanoAssistant.Availability.ERROR -> "Vérification indisponible"
    else -> "Indisponible"
}

/** « Ce que l'assistant doit savoir de moi » : texte libre, borné, enregistré avec les réglages (chiffrés). */
@Composable
internal fun AssistantAboutMeField(saved: String, save: (String) -> Unit) {
    var draft by androidx.compose.runtime.saveable.rememberSaveable(saved) { mutableStateOf(saved) }
    Text("Ce que l'assistant doit savoir de moi", style = MaterialTheme.typography.titleMedium)
    androidx.compose.material3.OutlinedTextField(draft, { draft = it.take(Settings.ABOUT_ME_MAX) },
        Modifier.fillMaxWidth().heightIn(min = 120.dp).testTag("assistant-about-me"),
        placeholder = { Text("Matériel : vélo gravel, tente, filtre\nPréférences : sentiers plutôt que bitume, pas avant 7 h\nContraintes : genou fragile, 1 h max en semaine\nRéponses courtes",
            style = MaterialTheme.typography.bodySmall) },
        supportingText = { Text("${draft.length} / ${Settings.ABOUT_ME_MAX}", modifier = Modifier.testTag("assistant-about-me-count")) },
        minLines = 4)
    Empty("Lu par l'IA du téléphone et l'IA en ligne pour adapter ses réponses. Jamais repris dans le journal, les rapports ni les notifications.")
    if (draft != saved) Secondary("Enregistrer") { save(draft.trim()) }
}
