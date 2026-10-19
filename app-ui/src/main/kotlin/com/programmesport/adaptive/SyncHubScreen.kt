package com.programmesport.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.*

/**
 * Centre de synchronisation : d'où viennent les données, et ce que la dernière tentative a
 * réellement produit.
 *
 * ## Les deux défauts corrigés au cycle 0.38
 *
 * **Une affirmation non mesurée.** « Dernière synchro » venait d'une variable locale de
 * l'écran, posée à l'heure courante dès la pression du bouton, et le message annonçait
 * « Synchronisation terminée avec succès » quel que soit le résultat — y compris quand rien
 * n'avait été lu faute d'autorisation, et y compris quand Health Connect était absent de
 * l'appareil. L'information disparaissait de surcroît à la fermeture de l'écran : rouvrir le
 * centre affichait « Prêt à synchroniser » une minute après. Ce que la tentative a produit
 * vient désormais de [SyncRuns.outcomeOf] — donc de ce qui a été observé — et vit dans le
 * journal, sous `sync_run`.
 *
 * Une actualisation ne peut pas produire [SyncRunOutcome.COMPLETED] : elle regarde, elle
 * n'importe pas. « Terminée » est réservé au moment où des éléments entrent réellement au
 * journal, après relecture, dans l'écran Health Connect.
 *
 * **Le poids visuel.** L'écran empilait des rectangles arrondis teintés de poids identique,
 * chacun avec son fond, son coin et son alpha : exactement ce que la recette appelait « une
 * succession de gros rectangles Material ». Il utilise maintenant les primitives communes
 * ([Panel], [Overline], [Metric], [GroupDivider]) et hiérarchise : ce qui est actif se lit
 * d'abord, la traçabilité chiffrée ensuite, l'inventaire des sources en dernier.
 */
@Composable
fun SyncHubScreen(
    vm: AppModel,
    state: Snapshot,
    dismiss: () -> Unit,
    onOpenHealthConnect: () -> Unit,
    onOpenFileImport: () -> Unit,
    /**
     * Les traces GPX. Elles sont importables depuis toujours — dans le planificateur de
     * parcours, où personne venu chercher « importer un fichier » ne va regarder. Le centre
     * de synchronisation est l'endroit où l'on cherche un import ; l'y nommer coûte une
     * ligne et évite de conclure que la fonction n'existe pas.
     */
    onOpenRoutes: () -> Unit,
    onOpenSamsungHealth: (() -> Unit)? = null,
    onOpenHealthArchive: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    var isSyncing by remember { mutableStateOf(false) }
    var coverage by rememberSaveable { mutableStateOf(false) }
    var diagnostics by rememberSaveable { mutableStateOf(false) }
    if (coverage) {
        HealthDataCoverageScreen(
            dismiss = { coverage = false },
            archive = onOpenHealthArchive ?: onOpenHealthConnect,
            sources = { coverage = false; diagnostics = true },
        )
        return
    }
    // Recalculé à chaque nouvelle version du journal : consigner un compte rendu remplace
    // l'entrée de même identifiant, donc le NOMBRE d'entrées, lui, ne bouge pas.
    val now = remember(state, isSyncing) { System.currentTimeMillis() }

    // Même une actualisation d'ouverture passe par la frontière : `LaunchedEffect` lance dans
    // la portée de la composition, et une exception y ferme l'application aussi sûrement que
    // dans un `onClick`.
    LaunchedEffect(Unit) { runGuarded(vm, "l'ouverture du centre") { vm.health.refresh() } }

    val healthRun = SyncRuns.latest(state.syncRuns, "health_connect")
    // Synchronisation lisible (WC-G46-SYNC-01) : lecture → aperçu → confirmation → journal, et trois arrêts distincts.
    val importState by vm.health.state.collectAsState()
    val autoState by vm.healthAuto.preferences.state.collectAsState()
    val autoAccess by vm.healthAuto.access.collectAsState()
    val autoError by vm.healthAuto.error.collectAsState()
    LaunchedEffect(Unit) { runGuarded(vm, "l'état des lectures automatiques") { vm.healthAuto.refresh() } }
    val syncScene = remember(importState, autoState, autoAccess, autoError, now) {
        com.programmesport.experience.health.HealthSync.scene(
            healthSyncFacts(autoAccess ?: importState.access, autoState, importState.review != null, importState.busy, autoError, now))
    }

    Page(
        title = "Données et sources",
        subtitle = "Votre historique, relié à ses origines.",
    ) {
        Secondary("Retour", dismiss)
        HealthSyncOverview2027(syncScene,
            onPrimary = { action ->
                when (action) {
                    com.programmesport.experience.health.SyncAction.READ_NOW -> { vm.healthAuto.onVisible(); vm.healthAuto.readNow() }
                    com.programmesport.experience.health.SyncAction.RESUME ->
                        if (autoState.config.categories.isNotEmpty()) scope.launchGuarded(vm, "la reprise des lectures") {
                            vm.healthAuto.configure(autoState.config.copy(enabled = true))
                        } else onOpenHealthConnect()
                    else -> onOpenHealthConnect()
                }
            },
            onStop = { kind ->
                when (kind) {
                    com.programmesport.experience.health.StopKind.PAUSE -> scope.launchGuarded(vm, "la mise en pause") { vm.healthAuto.disable() }
                    com.programmesport.experience.health.StopKind.DISCONNECT -> scope.launchGuarded(vm, "le retrait de l'accès") {
                        vm.healthAuto.disable(); vm.health.disconnect()
                    }
                    // Effacer se fait dans Réglages, avec sa confirmation protégée : la scène le dit, aucun bouton ici.
                    com.programmesport.experience.health.StopKind.ERASE -> Unit
                }
            })
        GroupDivider()
        // L-CL-28 : chaque canal d'archive avec ses propres dates, lu dans l'archive locale (sans IPC fournisseur).
        HealthChannelsOverviewHost(listOfNotNull(
            com.programmesport.experience.health.BackfillChannel.SAMSUNG_DIRECT.takeIf { onOpenSamsungHealth != null },
            com.programmesport.experience.health.BackfillChannel.HEALTH_CONNECT.takeIf { onOpenHealthArchive != null },
        ), onOpen = { c -> if (c == com.programmesport.experience.health.BackfillChannel.SAMSUNG_DIRECT) onOpenSamsungHealth?.invoke() else onOpenHealthArchive?.invoke() })
        onOpenSamsungHealth?.let { WideButton("Samsung Health direct", onClick = it) }
        onOpenHealthArchive?.let { WideButton("Health Connect · archive multi-sources", onClick = it) }
        HealthDataCoverageEntry({ coverage = true })
        SignatureSurface(SignatureTone.CALM) {
            Overline("VOTRE JOURNAL SPORTIF")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Metric("${state.activities.size}", label = "Activités")
                Metric("${state.observations.size}", label = "Relevés")
                Metric("${state.tests.size}", label = "Tests")
            }
            Text("Le journal sportif et l’archive Santé se complètent. Le calendrier montre séparément les enregistrements reçus par chaque canal.", style = MaterialTheme.typography.bodyMedium)
        }
        SectionHeader("Faire entrer votre historique")
        ListRow("", "Importer une activité", "Un fichier TCX de votre montre ou de Strava", icon = SportIcons.Archive, onClick = onOpenFileImport)
        ListRow("", "Importer une trace GPX", "Un parcours à explorer avec Outdoor", icon = SportIcons.Routes, onClick = onOpenRoutes)
        TextButton(onClick = { diagnostics = !diagnostics }) { Text(if (diagnostics) "Masquer les outils de sources" else "Sources et diagnostic") }
        if (diagnostics) {
        if(onOpenSamsungHealth!=null || onOpenHealthArchive!=null)
            HealthArchiveOverview(null,null)

        Panel(elevated = true) {
            Overline("Health Connect · ancien import simplifié vers le journal")
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    SyncRuns.sentence(healthRun, now),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag("sync-last-run"),
                )
                if (isSyncing) CircularProgressIndicator(Modifier.size(22.dp))
            }
            WideButton(
                if (isSyncing) "Vérification en cours…" else "Vérifier maintenant",
                enabled = !isSyncing,
            ) {
                // `launchGuarded` plutôt que `scope.launch` : c'est ici que la bêta 0.38
                // fermait l'application. Voir [ScreenAction].
                scope.launchGuarded(vm, "la vérification") {
                    isSyncing = true
                    try {
                        // `null` = la lecture n'a pas eu lieu, une autre la tenait. Rien n'est
                        // consigné dans ce cas : un compte rendu écrit sans avoir regardé est
                        // une affirmation non mesurée, et « source indisponible » serait un
                        // diagnostic faux. On le dit, et on n'écrit rien.
                        val run = checkHealthConnect(vm)
                        // L'ancien compte rendu n'est pas écrasé, il descend d'un cran :
                        // une source qui échoue une fois sur deux doit rester lisible.
                        if (run != null) vm.recordSyncRun(SyncRuns.record(healthRun, run))
                        else vm.message.value =
                            "Une lecture est déjà en cours. Réessayez dans un instant ; " +
                                "le dernier compte rendu est conservé."
                    } finally {
                        isSyncing = false
                    }
                }
            }
            if (healthRun?.outcome == SyncRunOutcome.NEEDS_REVIEW)
                Secondary("Relire les ${healthRun.itemsSeen} changement(s)", onOpenHealthConnect)
            else Secondary("Ouvrir Health Connect", onOpenHealthConnect)
            Empty(
                "Vérifier lit ce que la source expose ; rien n'entre au journal avant votre relecture."
            )
            // « Un historique de synchro compréhensible », demandé par la recette. Une source
            // ne gardait que sa dernière tentative : une intégration qui échoue une fois sur
            // deux était donc indiscernable d'une intégration qui marche.
            val timeline = SyncRuns.timeline(healthRun, now)
            if (timeline.size > 1) {
                GroupDivider()
                Overline("Tentatives précédentes")
                timeline.drop(1).take(5).forEach {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("sync-history"),
                    )
                }
                if (timeline.size > 6) Empty("${timeline.size - 6} tentative(s) plus ancienne(s) conservée(s).")
            }
        }

        Panel("Ce que contient votre journal") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                Metric("${state.activities.size}", label = "Activités")
                Metric("${state.observations.size}", label = "Relevés")
                Metric("${state.tests.size}", label = "Tests")
            }
            GroupDivider()
            Overline("Origine")
            val manual = state.activities.count { a -> a.sources.any { it.origin == Origin.MANUAL } } +
                state.observations.count { it.source.origin == Origin.MANUAL }
            val imported = state.activities.count { a -> a.sources.any { it.origin == Origin.IMPORTED } } +
                state.observations.count { it.source.origin == Origin.IMPORTED }
            val fromHealth = state.activities.count { a ->
                a.sources.any { it.name.contains("health", ignoreCase = true) }
            } + state.observations.count { it.source.name.contains("health", ignoreCase = true) }
            Provenance("Health Connect", fromHealth)
            Provenance("Fichiers importés", imported)
            Provenance("Saisie manuelle", manual)
            Empty(
                "L'origine de chaque entrée est conservée. Une donnée inconnue n'est jamais transformée en mesure connue."
            )
        }

        Panel("Ajouter des données") {
            // TCX seulement, et le dire : l'écran d'import ne lit que ce format, et
            // l'ancienne carte annonçait « GPX / FIT » — les traces GPX sont des parcours,
            // traités par le planificateur, pas des activités réalisées.
            ListRow("", "Importer un fichier d'activité", "Fichier TCX exporté par une montre ou par Strava", icon = SportIcons.Archive, onClick = onOpenFileImport)
            ListRow("", "Health Connect", "Pas, sommeil, fréquence cardiaque et séances, par catégories", icon = SportIcons.Sync, onClick = onOpenHealthConnect)
            ListRow("", "Importer une trace GPX", "Un parcours à suivre, pas une activité réalisée · ouvre la carte", icon = SportIcons.Routes, onClick = onOpenRoutes)
        }

        // Cycle 0.37, point 4. « Non configuré » était vrai et inutile : une source bloquée par
        // un tiers et une source qui attend un geste de l'utilisateur ne sont pas la même
        // situation, et les confondre fait passer une intégration bloquée pour une intégration
        // inachevée. Le registre nomme le blocage exact et qui peut le lever.
        Panel("Toutes les sources") {
            Overline("Utilisables")
            ConnectorRegistry.usable().forEach { ConnectorLine(it, usable = true) }
            GroupDivider()
            Overline("En attente d'un élément extérieur")
            ConnectorRegistry.blockedExternally().forEach { ConnectorLine(it, usable = false) }
            // Listées, pas supprimées : quelqu'un qui cherche Strava doit trouver la décision
            // et sa raison, au lieu de conclure à un oubli et de la redemander au cycle suivant.
            if (ConnectorRegistry.retired().isNotEmpty()) {
                GroupDivider()
                Overline("Écartées par décision")
                ConnectorRegistry.retired().forEach { ConnectorLine(it, usable = false) }
            }
        }
        }
    }
}

/**
 * Regarde ce que Health Connect expose, et rend le compte rendu de ce qui a été observé.
 *
 * Séparé de la composition pour une raison de fond, pas de style : c'est ici que se décide ce
 * que l'application affirme à la personne. Un bloc noyé dans un `onClick` de vingt lignes est
 * précisément la forme sous laquelle « Synchronisation terminée avec succès » avait pu être
 * écrit sans que rien ne soit lu.
 *
 * Ne produit jamais [SyncRunOutcome.COMPLETED] : actualiser regarde, cela n'importe rien. Voir
 * [SyncRuns.outcomeOf].
 */
private suspend fun checkHealthConnect(vm: AppModel): SyncRun? {
    var failure: String? = null
    val outcome = try {
        vm.health.refresh()
        val state = vm.health.state.value
        // La lecture n'a pas eu lieu : ne rien affirmer. Voir HealthImportState.skipped.
        if (state.skipped) return null
        val access = state.access
        val review = state.review
        SyncRuns.outcomeOf(
            available = access?.availability == HealthAvailability.AVAILABLE,
            granted = access?.granted.orEmpty().isNotEmpty(),
            pendingChanges = review?.let { it.records.size + it.deletions.size } ?: 0,
            // L'importeur absorbe lui-meme les exceptions du fournisseur : il pose son
            // indicateur d'echec et rend la main normalement. Sans le lire, une source qui
            // leve une exception etait consignee « source indisponible » — un diagnostic
            // faux, et le genre d'affirmation non mesuree que le cycle 0.38 a corrigee
            // ailleurs. L'indicateur est fiable depuis qu'une actualisation reussie l'efface.
            failed = state.error,
        )
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (error: Throwable) {
        // `Throwable`, pas `Exception`. Un fournisseur Health Connect absent, périmé ou
        // désactivé se manifeste par une `NoClassDefFoundError` ou une
        // `ExceptionInInitializerError` — des `Error`, qu'un `catch (e: Exception)` laisse
        // passer. L'échec doit produire un compte rendu, pas une fermeture.
        if (ScreenFailures.fatal(error)) throw error
        failure = ScreenFailures.label(error)
        SyncRunOutcome.FAILED
    }
    val review = runCatching { vm.health.state.value.review }.getOrNull()
    return SyncRun(
        connectorId = "health_connect",
        at = System.currentTimeMillis(),
        outcomeName = outcome.name,
        detail = when (outcome) {
            SyncRunOutcome.REFUSED ->
                "aucune catégorie autorisée ; ouvrez Health Connect pour en accorder une"
            SyncRunOutcome.UNAVAILABLE -> "Health Connect n'est pas disponible sur cet appareil"
            SyncRunOutcome.FAILED ->
                failure?.let { "la source n'a pas répondu ($it) ; le journal local n'est pas affecté" }
                    ?: "la source n'a pas répondu ; le journal local n'est pas affecté. Réessayez ; " +
                        "vos données restent disponibles hors connexion."
            else -> ""
        },
        itemsSeen = review?.let { it.records.size + it.deletions.size } ?: 0,
    )
}

/** Une origine et son nombre d'entrées, alignés pour être comparés d'un regard. */
@Composable
private fun Provenance(label: String, count: Int) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(
            "$count",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Une source du registre : son nom, son état, ce qu'elle fait, et — si elle ne le fait pas —
 * ce qui manque exactement.
 */
@Composable
private fun ConnectorLine(connector: ConnectorDescriptor, usable: Boolean) {
    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(Spacing.rowGap)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(connector.title, style = MaterialTheme.typography.bodyLarge)
            Text(
                connector.readiness.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (usable) Text(
            connector.capability,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (connector.blocker.isNotBlank()) Text(
            connector.blocker,
            style = MaterialTheme.typography.bodySmall,
            color = if (usable) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Les mêmes faits que le centre de synchronisation. [com.programmesport.experience.health.SyncFacts.confirmedAt]
 * n'est pas déduit d'une lecture : une date de confirmation absente reste absente.
 */
internal fun healthSyncFacts(
    access: HealthAccess?,
    auto: HealthAutoState,
    manualReview: Boolean,
    readingNow: Boolean,
    error: String?,
    now: Long,
): com.programmesport.experience.health.SyncFacts {
    val zone = java.time.ZoneId.systemDefault()
    return com.programmesport.experience.health.SyncFacts(
        availability = when (access?.availability) {
            HealthAvailability.AVAILABLE -> com.programmesport.experience.health.SyncAvailability.AVAILABLE
            HealthAvailability.UPDATE_REQUIRED -> com.programmesport.experience.health.SyncAvailability.UPDATE_REQUIRED
            else -> com.programmesport.experience.health.SyncAvailability.UNAVAILABLE
        },
        categories = HealthCategory.entries.map { c ->
            com.programmesport.experience.health.SyncCategory(c.title, c in auto.config.categories, c in access?.granted.orEmpty())
        },
        autoEnabled = auto.config.enabled,
        autoStatus = auto.status,
        backgroundWanted = auto.config.background,
        backgroundAvailable = access?.backgroundAvailable == true,
        backgroundGranted = access?.backgroundGranted == true,
        lastAttempt = auto.lastAttempt,
        lastSuccess = auto.lastSuccess,
        pending = auto.pendingCount,
        manualReview = manualReview,
        readingNow = readingNow,
        nextWindow = auto.config.windows.takeIf { auto.config.enabled }?.map { nextHealthWindow(it, now, zone.id) }?.minOrNull(),
        error = error,
        now = now,
        zone = zone,
    )
}
