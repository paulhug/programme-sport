package com.programmesport.adaptive

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.programmesport.*
import java.time.ZoneId
import kotlinx.coroutines.launch

fun healthAutoStatus(status: HealthAutoStatus): String =
    when (status) {
        HealthAutoStatus.DISABLED -> "Lectures automatiques désactivées"
        HealthAutoStatus.READY -> "Prêt pour la prochaine lecture"
        HealthAutoStatus.READING -> "Lecture en cours"
        HealthAutoStatus.PREVIEW_READY -> "Données à vérifier"
        HealthAutoStatus.NO_CHANGES -> "Lecture terminée · aucun nouvel élément"
        HealthAutoStatus.NEEDS_REVIEW -> "Données en attente de ta vérification"
        HealthAutoStatus.PERMISSION_REQUIRED -> "Autorisation absente ou retirée"
        HealthAutoStatus.UNAVAILABLE -> "Service indisponible · reprise automatique ou manuelle"
        HealthAutoStatus.RETRY -> "Lecture interrompue · reprise progressive ou manuelle"
        HealthAutoStatus.INTERRUPTED -> "Lecture suspendue · reprise à la prochaine occasion"
    }

@Composable
fun HealthAutoSettings(controller: HealthAutoController, dismiss: () -> Unit) {
    val state by controller.preferences.state.collectAsStateWithLifecycle()
    val access by controller.access.collectAsStateWithLifecycle()
    val error by controller.error.collectAsStateWithLifecycle()
    val renderedGeneration=state.generation
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val launcher =
        rememberLauncherForActivityResult(
            PermissionController.createRequestPermissionResultContract()
        ) {
            scope.launch { controller.refresh() }
        }
    LaunchedEffect(controller) { controller.refresh() }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) scope.launch { controller.refresh() }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    HealthAutoContent(
        state,
        access,
        error,
        dismiss,
        save = { config ->
            scope.launch {
                try {
                    controller.configure(config,renderedGeneration)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    // `Throwable`, pas `Exception` : voir HealthAutoController.guarded.
                    if (com.programmesport.ScreenFailures.fatal(e)) throw e
                    controller.error.value =
                        "Réglages non enregistrés. Réessaie."
                }
            }
        },
        authorizeBackground = {
            try {
                launcher.launch(setOf(HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND))
            } catch (_: Exception) {
                controller.error.value =
                    "Autorisations indisponibles. Vérifie Health Connect dans les réglages Android."
            }
        },
        synchronize = { controller.readNow() },
        currentGeneration={controller.preferences.load().generation},
        sourceOwner=controller,
    )
}

@Composable
fun HealthAutoContent(
    state: HealthAutoState,
    access: HealthAccess?,
    error: String?,
    dismiss: () -> Unit,
    save: (HealthAutoConfig) -> Unit,
    authorizeBackground: () -> Unit,
    synchronize: () -> Unit,
    currentGeneration:(()->String)?=null,
    sourceOwner:Any?=null,
) {
    val latestState by rememberUpdatedState(state)
    val gestures=rememberConsentSettingsGestures(sourceOwner to state.generation) {
        sourceOwner to (currentGeneration?.invoke() ?: latestState.generation)
    }
    val guardedSave=gestures.bind<HealthAutoConfig>(save)
    val guardedAuthorize=gestures.bind(authorizeBackground)
    val guardedSynchronize=gestures.bind(synchronize)
    var enabled by rememberSaveable(sourceOwner,state.generation) { mutableStateOf(state.config.enabled) }
    var background by rememberSaveable(sourceOwner,state.generation) { mutableStateOf(state.config.background) }
    var selected by
        rememberSaveable(sourceOwner,state.generation) {
            mutableStateOf(state.config.categories.map { it.name })
        }
    var days by rememberSaveable(sourceOwner,state.generation) { mutableStateOf(state.config.days.toString()) }
    var first by
        rememberSaveable(sourceOwner,state.generation) {
            mutableStateOf(state.config.windows.getOrNull(0).orEmpty())
        }
    var second by
        rememberSaveable(sourceOwner,state.generation) {
            mutableStateOf(state.config.windows.getOrNull(1).orEmpty())
        }
    var invalid by rememberSaveable(sourceOwner,state.generation) { mutableStateOf<String?>(null) }
    FormDialog("Synchronisation automatique", dismiss) {
        HealthSyncAutomaticSwitch(enabled, gestures.bind<Boolean> { checked ->
                enabled = checked
                save(state.config.copy(enabled = checked, categories = selected.map(HealthCategory::valueOf).toSet()))
            }, "auto-enabled")
        error?.let { HealthSourceState("La synchronisation n'a pas abouti", it, failure = true) }
        Disclosure("Réglages avancés", tag = "auto-advanced") {
        SectionHeader("Les données à relire")
        HealthCategory.entries.forEach { category ->
            HealthSourceChoice(category.title,
                if (category in access?.granted.orEmpty()) "Autorisé" else "À autoriser depuis Health Connect",
                category.name in selected, gestures.bind<Boolean> { checked -> selected = if (checked) selected + category.name else selected - category.name },
                tag = "auto-category-${category.name}")
        }
        SectionHeader("Ton rythme")
        Choose(
            "Période relue",
            days,
            linkedMapOf("7" to "7 jours", "14" to "14 jours", "28" to "28 jours"),
            onChange=gestures.bind<String> {days=it},
        )
        HealthSourceChoice("Permettre aussi les lectures en arrière-plan", "Accord distinct de la lecture à l’ouverture.", background, gestures.bind<Boolean> { background = it }, tag = "auto-background")
        Empty(
            when {
                access?.backgroundAvailable != true ->
                    "Lecture de fond indisponible sur cet appareil. La reprise dans l’application reste possible."
                access?.backgroundGranted != true ->
                    "L’autorisation Android de lecture en arrière-plan n’est pas accordée."
                else -> "Autorisation Android de lecture en arrière-plan accordée."
            }
        )
        if (
            state.config.enabled &&
                state.config.background &&
                access?.backgroundAvailable == true &&
                !access!!.backgroundGranted
        )
            OutlinedButton(onClick = guardedAuthorize) {
                Text("Autoriser la lecture en arrière-plan")
            }
        SectionHeader("Les moments de lecture")
        Text("Horaires quotidiens · heure locale", style = MaterialTheme.typography.bodyMedium)
        OutlinedTextField(
            first,
            gestures.repeated<String> { first = it },
            label = { Text("Premier horaire · HH:mm") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("auto-first"),
        )
        OutlinedTextField(
            second,
            gestures.repeated<String> { second = it },
            label = { Text("Second horaire · HH:mm") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("auto-second"),
        )
        Empty(
            "Exemples : 15:00 et 23:00. Efface un horaire pour le désactiver."
        )
        if (HealthAutoWork.allowed(state, access ?: HealthAccess(HealthAvailability.UNAVAILABLE))) {
            val now = System.currentTimeMillis()
            state.config.windows
                .map { nextHealthWindow(it, now, ZoneId.systemDefault().id) }
                .minOrNull()
                ?.let {
                    Empty("Prochaine lecture souhaitée : ${date(it)} · horaire approximatif")
                }
        }
        invalid?.let { HealthSourceState("Réglages à vérifier", it, failure = true) }
        Button(
            onClick = {
                val config =
                    HealthAutoConfig(
                        enabled,
                        background,
                        selected.map(HealthCategory::valueOf).toSet(),
                        days.toInt(),
                        listOf(first.trim(), second.trim()).filter { it.isNotEmpty() },
                    )
                try {
                    config.validate()
                    invalid = null
                    guardedSave(config)
                } catch (_: IllegalArgumentException) {
                    invalid =
                        "Choisis au moins une catégorie si tu actives les lectures, puis deux horaires distincts au format HH:mm, ou laisse-les vides."
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("auto-save"),
        ) {
            Text("Enregistrer ces réglages")
        }
        if (state.config.enabled) {
            OutlinedButton(
                onClick = guardedSynchronize,
                enabled = state.status != HealthAutoStatus.READING,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Synchroniser maintenant")
            }
            TextButton(onClick = { guardedSave(state.config.copy(enabled = false, background = false)) }) {
                Text("Désactiver les lectures automatiques")
            }
        }
        }
        TextButton(onClick = dismiss) { Text("Revenir à Health Connect") }
        Disclosure("Comment c’est calculé", tag = "auto-technical") {
            Text("Tes données de santé restent sur ce téléphone. Android peut retarder une lecture pour préserver la batterie ; les horaires sont approximatifs, sans alarme exacte.")
            Text("Avec ton accord, les lectures peuvent reprendre à l’ouverture, après une séance et au retour du réseau quand l’application est ouverte. Health Connect peut être lu hors connexion ; les nouvelles données dépendent des applications sources.")
            Text(healthAutoStatus(state.status), Modifier.testTag("health-auto-status"))
        state.lastAttempt?.let { Empty("Dernière tentative : ${date(it)}") }
        state.lastSuccess?.let {
            Empty("Dernière lecture complète réussie : ${date(it)}")
            Empty("Cette heure est celle de la lecture automatique. Elle ne confirme pas les mesures et ne date pas l’archive.")
        }
        if (state.pendingCount > 0)
            Empty(
                "${state.pendingCount} éléments en attente. Reviens à Health Connect pour vérifier l’aperçu et confirmer l’import."
            )
        error?.let { HealthSourceState("La dernière opération n’a pas abouti", it, failure = true) }
        Empty(
            "Les lectures préparent des données chiffrées sur cet appareil. Elles ne valident pas l’import et ne changent pas la séance en cours. Aucune donnée de santé n’est envoyée à un serveur."
        )
        }
    }
}
