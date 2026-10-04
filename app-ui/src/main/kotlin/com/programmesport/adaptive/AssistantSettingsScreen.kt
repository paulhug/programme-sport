package com.programmesport.adaptive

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
    val scope = rememberCoroutineScope()
    val settings = state.settings
    fun update(change: Settings.() -> Settings) {
        vm.save("settings", "preferences", Codec.json.encodeToString(settings.change()))
    }
    val runtime = vm.localAssistant
    val stage by runtime.downloadStage.collectAsState()
    var installed by remember { mutableStateOf(runtime.installed()) }
    LaunchedEffect(stage) { installed = runtime.installed() }
    var importing by remember { mutableStateOf(false) }
    val importModel = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            importing = true
            try { runtime.importModel(uri) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { vm.message.value = "Modèle non installé : vérifiez le fichier et l’espace libre." }
            finally { importing = false; installed = runtime.installed() }
        }
    }
    val activeBackend by runtime.activeBackend.collectAsState()
    val backendNote by runtime.backendNote.collectAsState()

    Page(
        "Assistant / IA",
        "Le modèle local converse ; le moteur de l'application calcule. Rien ne quitte ce téléphone.",
    ) {
        Secondary("Retour", back)

        Panel("IA locale") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(
                    checked = settings.localAssistantEnabled,
                    onCheckedChange = { checked -> update { copy(localAssistantEnabled = checked) } },
                    modifier = Modifier.testTag("assistant-settings-local-ai"),
                )
                Text(
                    if (settings.localAssistantEnabled) "Le modèle local répond dans l'Assistant"
                    else "Désactivée · l'Assistant répond avec le moteur seul",
                    Modifier.padding(start = 12.dp),
                )
            }
            Empty("Désactivée, l'Assistant calcule toujours juste, mais ne converse plus.")
        }

        Panel("Données santé locales") {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Switch(settings.assistantHealthAccess,{ checked->update { copy(assistantHealthAccess=checked) } },
                    modifier=Modifier.testTag("assistant-settings-health-access"))
                Text("Répondre à mes questions avec les archives santé",Modifier.padding(start=12.dp))
            }
            Empty("Uniquement à votre demande : période et familles utiles, calculées sur ce téléphone. Le modèle reçoit un résumé et ses références, jamais la base brute, les coordonnées GPS ou les commentaires source. Aucun envoi distant.")
        }

        ModelManagerCard(
            vm = vm, installed = installed, analysing = importing,
            onInstallChange = { installed = it },
            onImportRequest = { importModel.launch(arrayOf("application/octet-stream", "*/*")) },
        )

        Panel("Processeur") {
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
                    "sur cet appareil tant que vous ne le demandez pas."
            )
            if (activeBackend.isNotBlank()) Empty("Dernière réponse servie par : $activeBackend")
            if (backendNote.isNotBlank()) Empty(backendNote)
            Secondary("Réessayer le GPU") {
                runtime.resetGpu()
                vm.message.value = "Le GPU sera essayé à nouveau au prochain message."
            }
        }

        Panel("Mémoire") {
            Choose(
                "Profil mémoire du modèle",
                settings.inferenceBudgetId,
                InferenceBudgets.all.associate { it.id to it.title },
            ) { choice -> update { copy(inferenceBudgetId = choice) } }
            Empty(InferenceBudgets.byId(settings.inferenceBudgetId).description)
        }

        CloudBudgetPanel()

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
    val downloaded by runtime.downloadBytes.collectAsState()
    val downloadStage by runtime.downloadStage.collectAsState()
    val pendingDigest by runtime.pendingDigest.collectAsState()
    val installError by runtime.installError.collectAsState()
    // Une seule source de vérité. Il y en avait deux : `chosenId`, tenue par cet écran, et
    // `runtime.card`, relue du disque. Dès que la sélection changeait ailleurs — la bannière
    // « essayer ce modèle » appelle aussi `select()` — le point « ● » marquait une ligne et le
    // bouton installait l'autre. C'est le défaut rapporté sur l'appareil.
    val model by runtime.selected.collectAsState()
    val availableSpace = remember(installed, model.id, downloadStage) { runtime.availableBytes() }
    val requiredSpace = remember(model.id, downloadStage, downloaded) { runtime.requiredBytes() }
    val hasEnoughSpace = availableSpace > (requiredSpace - downloaded + 256L * 1024 * 1024)
    val busy = downloadStage == "downloading" || downloadStage == "verifying" || downloadStage == "resolving"

    Panel("Modèle local") {
        // Le choix d'abord : c'est la décision de produit du cycle 0.39. E4B n'est plus « le »
        // modèle. Ce que la 0.39 oubliait, et que ce cycle ajoute : dire lequel est SUR
        // L'APPAREIL. Un sélecteur muet là-dessus transforme un choix en repli silencieux.
        Overline("Modèle utilisé")
        com.programmesport.LocalModels.all.forEach { candidate ->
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
            ListRow(
                if (current) "●" else if (here) "·" else "",
                candidate.title,
                detail,
                icon = SportIcons.Assistant,
                onClick = {
                    if (candidate.installable && !current) {
                        runtime.select(candidate)
                        val nowInstalled = runtime.installed()
                        onInstallChange(nowInstalled)
                        // Dire ce que le choix vient de faire. Basculer vers un modèle absent
                        // éteint l'Assistant conversationnel : c'est une conséquence, pas un
                        // détail, et elle doit être annoncée au moment où elle se produit.
                        vm.message.value = if (nowInstalled)
                            "${candidate.title} est sur cet appareil : l'Assistant l'utilise dès le prochain message."
                        else
                            "${candidate.title} n'est pas installé. Tant qu'il ne l'est pas, l'Assistant répond avec le moteur déterministe."
                    } else if (!candidate.installable) {
                        vm.message.value = candidate.blocker
                    }
                },
            )
            if (candidate.blocker.isNotBlank() && candidate.id == model.id) Empty(candidate.blocker)
        }
        GroupDivider()

        Overline(model.title)
        Empty(model.rationale)

        installError?.let { failure ->
            // Ce bloc est la réponse à dix bêtas de « Modèle non installé » sans suite. Il dit
            // ce qui a échoué, et il ne remplace pas le bouton : reprendre reste possible.
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.errorContainer,
            ) {
                Text(
                    failure,
                    modifier = Modifier.padding(10.dp).testTag("model-install-error"),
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
                    "Fichier reçu, non activé. Comparez cette empreinte à celle publiée par " +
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
                WideButton("L'empreinte correspond : activer ce modèle") {
                    if (runtime.confirmPendingDigest()) {
                        onInstallChange(runtime.installed())
                        vm.message.value = "${model.title} activé."
                    } else {
                        vm.message.value = "Le fichier en attente n'est plus lisible. Relancez le téléchargement."
                    }
                }
                Secondary("Elle ne correspond pas : supprimer le fichier") {
                    runtime.rejectPendingDigest()
                    onInstallChange(false)
                    vm.message.value = "Fichier supprimé. Aucun modèle n'a été activé."
                }
            }

            installed -> {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${model.title} installé",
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
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            if (model.trust == com.programmesport.ModelTrust.PINNED) "SHA-256 vérifié"
                            else "SHA-256 confirmé par vous",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Empty("Inférence 100 % sur l'appareil. Vos messages et journaux ne quittent jamais ce téléphone.")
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

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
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
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            "Espace insuffisant pour installer le modèle. Libérez au moins " +
                                "${humanBytes((requiredSpace - availableSpace).coerceAtLeast(0L) + 300L * 1024 * 1024)}.",
                            modifier = Modifier.padding(8.dp),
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
                    "Le téléchargement continue si vous quittez cet écran, et reprend là où il " +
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
                        "Empreinte non épinglée : elle sera calculée à la réception et vous sera " +
                            "montrée pour comparaison avec celle publiée par ${model.repository}. " +
                            "Aucun compte requis."
                )
            }
        }
    }
}


@Composable
private fun CloudBudgetPanel() {
    Panel("Relais Cloud IA") {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Aucun relais distant dans cette version",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                )
                Text(
                    "Inférence entièrement sur cet appareil",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Text(
                    "Local",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp).testTag("cloud-state"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Empty(
            "Vos messages, votre journal et vos mesures ne quittent jamais ce téléphone. " +
                "La synchronisation santé n'active jamais de relais distant."
        )
        GroupDivider()
        Overline("Ce qui est prêt")
        Empty(
            "Le portail d'autorisations, le registre de dépense chiffré, la réservation des " +
                "coûts et le consentement explicite pour les données de santé sont écrits et " +
                "testés. Ils attendent un transport, pas l'inverse."
        )
        Overline("Ce qui manque")
        Empty(
            "Un fournisseur, un point de terminaison autorisé et des identifiants — trois " +
                "choses que seule une décision de votre part peut apporter. Aucun réglage de " +
                "cet écran ne peut les remplacer : c'est pourquoi le plafond de dépense n'y " +
                "est plus réglable tant qu'aucune dépense n'est possible."
        )
    }
}

