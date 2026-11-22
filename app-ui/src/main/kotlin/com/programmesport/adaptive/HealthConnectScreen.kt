package com.programmesport.adaptive

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.programmesport.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.drop

fun healthSystemSettings(context: android.content.Context): android.content.Intent =
    HealthConnectClient.getHealthConnectManageDataIntent(context)

val healthPrivacy =
    listOf(
        "Tu choisis les catégories accessibles. La première lecture couvre 7, 14 ou 28 jours. Les lectures suivantes recherchent les changements ; pas et sommeil sont recalculés sur la période choisie. Les mises à jour des éléments déjà connus peuvent concerner des dates plus anciennes.",
        "Les données sélectionnées restent dans le journal privé de Programme Sport sur cet appareil. Elles servent à consulter ton historique et à tenir compte des activités réalisées. Les mesures contextuelles ne déterminent pas seules un entraînement.",
        "Aucune donnée Health Connect n’est envoyée à un serveur, à une IA ou à un annonceur. L’application ne demande ni écriture dans Health Connect ni route GPS. L’archive multi-sources propose séparément l’historique étendu, uniquement si tu le choisis. Les lectures automatiques sont facultatives ; l’ancien import propose aussi un accès en arrière-plan distinct.",
        "Les exports JSON et CSV demandés par toi peuvent contenir les données importées. Tu choisis leur destination. Une suppression locale est exclue des calculs mais reste dans l’audit jusqu’à l’effacement complet du journal.",
        "Tu peux retirer les autorisations dans Health Connect ou utiliser Déconnecter. Cela arrête l’accès ; les données déjà importées restent consultables et effaçables dans Programme Sport. La saisie manuelle reste disponible.",
        "Les changements en attente sont conservés chiffrés sur cet appareil pour reprendre après fermeture. Les suppressions signalées par Health Connect demandent ta vérification. Une séance associée ou corrigée manuellement est conservée. Si le suivi expire, la période choisie est relue sans déduire une suppression de la seule absence d’une mesure.",
    )

class HealthPrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = sportColors(isSystemInDarkTheme()), typography = SportTypography, shapes = SportShapes) {
                Surface {
                    Page("Données Health Connect", "Confidentialité et autorisations") {
                        SignatureSurface(SignatureTone.CALM) {
                            Overline("TES DONNÉES, TON ACCORD")
                            Text("Tu gardes la main", style = MaterialTheme.typography.headlineSmall)
                            Text("L’accès se choisit par catégorie. La lecture, la vérification et l’enregistrement restent des étapes distinctes.")
                        }
                        val titles = listOf("Ce que tu autorises", "Sur cet appareil", "Le réseau", "Tes exports", "Retirer l’accès", "Changements et reprises")
                        SectionHeader(titles.first())
                        Text(healthPrivacy.first())
                        Button(onClick = { finish() }, modifier = Modifier.fillMaxWidth()) { Text("Fermer") }
                        Disclosure("Comment c’est calculé", "health-privacy-calculation") {
                            healthPrivacy.drop(1).forEachIndexed { index, text -> SectionHeader(titles[index+1]); Text(text) }
                        }
                    }
                }
            }
        }
    }
}

/**
 * @param recordRun consigne ce que la confirmation a réellement fait entrer au journal.
 *   C'est le seul chemin qui produit [SyncRunOutcome.COMPLETED] : une simple actualisation
 *   regarde, elle n'importe pas. Voir [SyncHubScreen].
 * @param report où va un échec d'action. Sans lui, une exception levée dans l'un des
 *   `scope.launch` de cet écran remonterait au fil principal et fermerait l'application —
 *   c'est exactement ce que la bêta 0.38 faisait depuis le Centre de synchronisation, et
 *   `recordRun` est appelé ici par le même chemin. Voir [runGuarded].
 */
@Composable
fun HealthConnectScreen(
    importer: HealthImporter,
    recordRun: suspend (SyncRun) -> Unit = {},
    report: (String, Throwable) -> Unit = { _, _ -> },
    dismiss: () -> Unit,
) {
    val state by importer.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val automatic = (context.applicationContext as SportApplication).healthAuto
    var automaticOpen by rememberSaveable { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var openingError by remember { mutableStateOf<String?>(null) }
    val launcher =
        rememberLauncherForActivityResult(
            PermissionController.createRequestPermissionResultContract()
        ) {
            scope.launchGuarded(report, "l'actualisation des autorisations") {
                importer.refresh()
                automatic.refresh()
            }
        }
    LaunchedEffect(importer) { runGuarded(report, "l'ouverture de Health Connect") { importer.refresh() } }
    LaunchedEffect(importer, automatic) {
        // Emitted after the shared read lock is released; the completed preview becomes visible.
        runGuarded(report, "l'actualisation de l'aperçu") {
            automatic.reader.completed.drop(1).collect { importer.refresh() }
        }
    }
    DisposableEffect(lifecycle, importer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME)
                scope.launchGuarded(report, "le retour sur l'écran") { importer.refresh() }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    if (automaticOpen) {
        HealthAutoSettings(automatic) {
            automaticOpen = false
            scope.launchGuarded(report, "l'actualisation") { importer.refresh() }
        }
        return
    }
    HealthConnectContent(
        state,
        dismiss,
        authorize = { categories ->
            try {
                launcher.launch(HealthPermissions.forCategories(categories))
            } catch (_: Exception) {
                openingError =
                    "Impossible d’ouvrir les autorisations. Vérifie la disponibilité de Health Connect dans les réglages Android."
            }
        },
        refresh = { scope.launchGuarded(report, "l'actualisation") { importer.refresh() } },
        read = { categories, days ->
            scope.launchGuarded(report, "la lecture") {
                importer.read(
                    categories,
                    HealthWindow.recent(
                        days,
                        System.currentTimeMillis(),
                        ZoneId.systemDefault().id,
                    ),
                )
            }
        },
        confirm = { choices ->
            val renderedPreview = state.review
            scope.launchGuarded(report, "la confirmation de l'import") {
                val before = renderedPreview
                val expected = before?.let { it.records.size + it.deletions.size } ?: 0
                importer.confirm(choices, renderedPreview)
                // Consigné seulement si la confirmation a tenu : l'importeur signale une erreur
                // dans son propre état, et un compte rendu « terminée » posé malgré elle
                // reproduirait exactement le défaut corrigé au Centre de synchronisation.
                val after = importer.state.value
                // Another reader may own the shared gate without this screen being busy.
                // A skipped confirmation made no attempt and must not create an import receipt.
                if (after.skipped) return@launchGuarded
                recordRun(
                    SyncRun(
                        connectorId = "health_connect",
                        at = System.currentTimeMillis(),
                        outcomeName = if (after.error) SyncRunOutcome.FAILED.name
                            else SyncRunOutcome.COMPLETED.name,
                        detail = if (after.error) "import interrompu ; le journal reste cohérent" else "",
                        itemsSeen = expected,
                    )
                )
            }
        },
        disconnect = {
            scope.launchGuarded(report, "le retrait de l'accès") {
                automatic.disable()
                importer.disconnect()
            }
        },
        discard = importer::discardPreview,
        settings = {
            try {
                val intent = healthSystemSettings(context)
                context.startActivity(intent)
            } catch (_: Exception) {
                openingError =
                    "Ouverture impossible. Recherche Health Connect dans les réglages Android."
            }
        },
        extraError = openingError,
        resetSync = { scope.launchGuarded(report, "la réinitialisation du suivi") { importer.resetSync() } },
        automaticSettings = { automaticOpen = true },
    )
}

@Composable
fun HealthConnectContent(
    state: HealthImportState,
    dismiss: () -> Unit,
    authorize: (Set<HealthCategory>) -> Unit,
    refresh: () -> Unit,
    read: (Set<HealthCategory>, Int) -> Unit,
    confirm: (Map<String, HealthImportChoice>) -> Unit,
    disconnect: () -> Unit,
    discard: () -> Unit,
    settings: () -> Unit,
    extraError: String? = null,
    resetSync: () -> Unit = {},
    automaticSettings: (() -> Unit)? = null,
) {
    var selected by rememberSaveable { mutableStateOf(HealthCategory.entries.map { it.name }) }
    var days by rememberSaveable { mutableStateOf("7") }
    val privacy = rememberSaveable { mutableStateOf(false) }
    var resetting by remember { mutableStateOf(false) }
    val categories = selected.map { HealthCategory.valueOf(it) }.toSet()
    val granted = state.access?.granted.orEmpty()
    val allowed = categories.intersect(granted)
    var choices by
        remember(state.review) {
            mutableStateOf(state.review?.let(HealthImport::defaults).orEmpty())
        }
    var visibleCount by remember(state.review) { mutableIntStateOf(30) }
    FormDialog("Health Connect", dismiss) {
        SignatureSurface(SignatureTone.CALM) {
            Overline("Import manuel facultatif")
            Text(if (state.review == null) "Retrouve tes données Santé" else "Tes données sont prêtes", style = MaterialTheme.typography.headlineSmall)
            Text("Choisis les données à ajouter à ton journal.", style = MaterialTheme.typography.bodyMedium)
            Text(
                when (state.access?.availability) {
                    HealthAvailability.AVAILABLE -> "Service disponible · ${granted.size} catégories autorisées"
                    HealthAvailability.UPDATE_REQUIRED -> "Le module Health Connect du système doit être mis à jour. Vérifie les mises à jour Android."
                    HealthAvailability.UNAVAILABLE -> "Health Connect indisponible sur cet appareil. La saisie manuelle reste disponible."
                    null -> "Vérification…"
                }, style = MaterialTheme.typography.labelLarge,
            )
        }
        automaticSettings?.let { open ->
            OutlinedButton(onClick = open, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
                Text("Lectures automatiques et horaires")
            }
        }
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth().testTag("health-busy"))
        state.message?.let {
            HealthSourceState(if (state.error) "Lecture à reprendre" else "État de la lecture", it,
                failure = state.error, retry = if (state.error && !state.busy) refresh else null,
                modifier = Modifier.testTag("health-message"))
        }
        extraError?.let { HealthSourceState("Accès à vérifier", it, failure = true, retry = if (!state.busy) refresh else null) }
        state.checkedAt?.let {
            Empty(
                "Lecture jusqu’au ${healthDate(it, state.window?.zone ?: ZoneId.systemDefault().id)}"
            )
        }
        if (state.access?.availability == HealthAvailability.AVAILABLE && state.review == null) {
            SectionHeader("Choisir les données à lire")
            HealthCategory.entries.forEach { category ->
                HealthSourceChoice(category.title, if (category in granted) "Autorisé" else "Non autorisé",
                    category.name in selected, { checked ->
                        selected = if (checked) selected + category.name else selected - category.name
                        discard()
                    }, enabled = !state.busy, tag = "health-type-${category.name}")
            }
            Button(
                onClick = { authorize(categories) },
                enabled = categories.isNotEmpty() && !state.busy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (categories.size == HealthCategory.entries.size) "Tout autoriser" else "Autoriser les catégories choisies")
            }
            if (!state.busy)
                Choose(
                    "Période",
                    days,
                    linkedMapOf("7" to "7 jours", "14" to "14 jours", "28" to "28 jours"),
                ) {
                    days = it
                    discard()
                }

            if (allowed.size < categories.size && allowed.isNotEmpty())
                Empty("Seules les ${allowed.size} catégories autorisées seront lues.")
            Button(
                onClick = { read(allowed, days.toInt()) },
                enabled = allowed.isNotEmpty() && !state.busy,
                modifier = Modifier.fillMaxWidth().testTag("health-read"),
            ) {
                Text(
                    if (state.resumable) "Actualiser les données et l’aperçu"
                    else "Lire et préparer l’aperçu"
                )
            }
        }
        state.review?.let { review ->
            HorizontalDivider()
            SectionHeader("Aperçu de l’import")

            Empty(state.categories.sortedBy { it.name }.joinToString { it.title })
            state.window?.let {
                Empty("${healthDate(it.from, it.zone, false)} → ${healthDate(it.until, it.zone)}")
            }
            if (state.resumable)
                Empty(
                    "La période ci-dessus concerne la lecture initiale. Des changements plus récents, des éléments déjà en attente et des corrections de données plus anciennes peuvent aussi apparaître."
                )
            TextButton(onClick = discard, enabled = !state.busy) {
                Text("Modifier la sélection ou la période")
            }
            val unchanged =
                review.items.count {
                    it.status in setOf(HealthImportStatus.UNCHANGED, HealthImportStatus.LINKED)
                }
            Empty(
                "${review.items.size} ${if (review.items.size == 1) "élément lu" else "éléments lus"} · $unchanged déjà présents ou associés · ${state.omitted} éléments écartés."
            )
            val conflicts =
                review.items.count {
                    it.status in
                        setOf(
                            HealthImportStatus.POSSIBLE_DUPLICATE,
                            HealthImportStatus.UPDATE_POSSIBLE_DUPLICATE,
                        )
                }
            if (conflicts > 0)
                Empty(
                    "$conflicts éléments ressemblent à une autre entrée : ils restent décochés tant que tu ne les choisis pas."
                )
            val actionable =
                review.items.filter {
                    it.status !in setOf(HealthImportStatus.UNCHANGED, HealthImportStatus.LINKED)
                }
            actionable.take(visibleCount).forEach { item ->
                val r = item.record
                val choice = choices[r.entity] ?: HealthImportChoice(HealthImportAction.SKIP)
                Panel {
                    Text(healthSummary(r.kind, r.payload), style = MaterialTheme.typography.titleMedium)
                    Text(
                        healthRecordDate(r.kind, r.payload),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.testTag("health-date-${r.entity}"),
                    )
                    Empty(healthSource(r.kind, r.payload))
                    if (r.kind == "activity")
                        Empty("Durée écoulée, pauses comprises. Distance et effort inconnus.")
                    when (item.status) {
                        HealthImportStatus.LINK_REMOVED ->
                            Empty(
                                "Source déjà associée à une ancienne version d’activité. Cet import ne la rétablit pas."
                            )
                        HealthImportStatus.DELETED ->
                            Empty(
                                if (
                                    item.local?.source?.startsWith(HealthSourcePriority.RETIRED) ==
                                        true
                                )
                                    "Copie remplacée par Samsung Health : conservée dans l’audit, exclue des calculs. Cet import ne la rétablit pas."
                                else "Supprimé localement : cet import ne le rétablira pas."
                            )
                        HealthImportStatus.SAMSUNG_PREFERRED,
                        HealthImportStatus.SAMSUNG_DUPLICATE -> {
                            val preferredInBatch =
                                review.items.any { it.record.entity == item.preferredEntity }
                            Empty(
                                if (item.status == HealthImportStatus.SAMSUNG_PREFERRED)
                                    "Samsung Health prioritaire · ${item.duplicateEntities.size} copie(s) reconnue(s)."
                                else
                                    "Copie d’une donnée Samsung Health · une seule donnée sera comptée."
                            )
                            item.existingMatches.forEach { match ->
                                Empty(
                                    "Journal : ${healthSummary(match.kind, match.payload)} · ${healthRecordDate(match.kind, match.payload)} · ${healthSource(match.kind, match.payload)}"
                                )
                            }
                            review.items
                                .filter {
                                    it.record.entity in item.similar &&
                                        item.existingMatches.none { e ->
                                            e.entity == it.record.entity
                                        }
                                }
                                .forEach { other ->
                                    Empty(
                                        "Même aperçu : ${healthSummary(other.record.kind, other.record.payload)} · ${healthSource(other.record.kind, other.record.payload)}"
                                    )
                                }
                            if (
                                item.status == HealthImportStatus.SAMSUNG_PREFERRED ||
                                    !preferredInBatch
                            ) {
                                Row {
                                    Checkbox(
                                        choice.action == HealthImportAction.PREFER_SAMSUNG,
                                        { checked ->
                                            var next =
                                                choices +
                                                    (r.entity to
                                                        HealthImportChoice(
                                                            if (checked)
                                                                HealthImportAction.PREFER_SAMSUNG
                                                            else HealthImportAction.SKIP
                                                        ))
                                            if (checked)
                                                item.duplicateEntities
                                                    .filter { it != r.entity }
                                                    .forEach {
                                                        next =
                                                            next +
                                                                (it to
                                                                    HealthImportChoice(
                                                                        HealthImportAction.SKIP
                                                                    ))
                                                    }
                                            choices = next
                                        },
                                        enabled = !state.busy,
                                        modifier = Modifier.testTag("health-prefer-${r.entity}"),
                                    )
                                    Text(
                                        "Conserver Samsung, écarter les copies des calculs",
                                        Modifier.padding(top = 10.dp),
                                    )
                                }
                            } else
                                Empty(
                                    "Le choix se fait sur la ligne Samsung de cet aperçu. Cette copie sera conservée dans l’audit si la priorité Samsung est confirmée."
                                )
                            TextButton(
                                onClick = {
                                    choices =
                                        choices.mapValues { (id, current) ->
                                            if (
                                                current.action ==
                                                    HealthImportAction.PREFER_SAMSUNG &&
                                                    review.items
                                                        .find { it.record.entity == id }
                                                        ?.preferredEntity == item.preferredEntity
                                            )
                                                HealthImportChoice(HealthImportAction.SKIP)
                                            else current
                                        } +
                                            (r.entity to
                                                HealthImportChoice(
                                                    HealthImportAction.KEEP_SEPARATE
                                                ))
                                },
                                enabled = !state.busy,
                                modifier = Modifier.testTag("health-separate-${r.entity}"),
                            ) {
                                Text(
                                    if (choice.action == HealthImportAction.KEEP_SEPARATE)
                                        "Donnée distincte choisie ✓"
                                    else "Il s’agit d’une donnée distincte : la conserver"
                                )
                            }
                            Empty(
                                "La confirmation conserve les faits bruts et la trace du remplacement dans l’audit. Aucun élément n’est effacé de Samsung ou de Health Connect."
                            )
                        }
                        else -> {
                            val action =
                                when (item.status) {
                                    HealthImportStatus.POSSIBLE_DUPLICATE,
                                    HealthImportStatus.UPDATE_POSSIBLE_DUPLICATE ->
                                        HealthImportAction.KEEP_SEPARATE
                                    HealthImportStatus.LOCAL_CHANGE ->
                                        HealthImportAction.REPLACE_LOCAL
                                    else -> HealthImportAction.IMPORT
                                }
                            val label =
                                when (item.status) {
                                    HealthImportStatus.POSSIBLE_DUPLICATE ->
                                        "Doublon possible · importer séparément"
                                    HealthImportStatus.UPDATE_POSSIBLE_DUPLICATE ->
                                        "Doublon possible · mettre à jour en conservant les autres"
                                    HealthImportStatus.LOCAL_CHANGE ->
                                        "Modification locale · remplacer par la source"
                                    HealthImportStatus.UPDATE -> "Mettre à jour depuis la source"
                                    else -> "Importer cet élément"
                                }
                            item.local
                                ?.takeUnless { it.deleted }
                                ?.let {
                                    Empty("Valeur locale : ${healthSummary(it.kind, it.payload)}")
                                }
                            if (item.similar.isNotEmpty()) {
                                item.existingMatches.forEach { match ->
                                    Empty(
                                        "Entrée proche : ${healthSummary(match.kind, match.payload)} · ${healthRecordDate(match.kind, match.payload)} · ${healthSource(match.kind, match.payload)}"
                                    )
                                }
                                val inBatch =
                                    review.items.filter { other ->
                                        other.record.entity in item.similar &&
                                            item.existingMatches.none {
                                                it.entity == other.record.entity
                                            }
                                    }
                                inBatch.forEach { other ->
                                    Empty(
                                        "Même aperçu : ${healthSummary(other.record.kind, other.record.payload)} · ${healthSource(other.record.kind, other.record.payload)}"
                                    )
                                }
                                Empty(
                                    "Une ressemblance n’est pas une certitude. Compare les horaires et les sources, notamment si Samsung Health et une autre application transmettent la même donnée."
                                )
                            }
                            Row {
                                Checkbox(
                                    choice.action == action,
                                    { checked ->
                                        choices =
                                            choices +
                                                (r.entity to
                                                    HealthImportChoice(
                                                        if (checked) action
                                                        else HealthImportAction.SKIP
                                                    ))
                                    },
                                    enabled = !state.busy,
                                    modifier = Modifier.testTag("health-select-${r.entity}"),
                                )
                                Text(label, modifier = Modifier.padding(top = 10.dp))
                            }
                            if (
                                r.kind == "activity" &&
                                    item.status == HealthImportStatus.POSSIBLE_DUPLICATE
                            ) {
                                item.existingMatches.forEach { match ->
                                    Empty(
                                        "Existante : ${healthSummary(match.kind, match.payload)} · ${healthRecordDate(match.kind, match.payload)}"
                                    )
                                    TextButton(
                                        onClick = {
                                            choices =
                                                choices +
                                                    (r.entity to
                                                        HealthImportChoice(
                                                            HealthImportAction.LINK,
                                                            match.entity,
                                                        ))
                                        },
                                        enabled = !state.busy,
                                    ) {
                                        Text(
                                            if (
                                                choice.action == HealthImportAction.LINK &&
                                                    choice.target == match.entity
                                            )
                                                "Activité existante choisie ✓"
                                            else "Associer à cette activité existante"
                                        )
                                    }
                                }
                                if (choice.action == HealthImportAction.LINK)
                                    TextButton(
                                        onClick = {
                                            choices =
                                                choices +
                                                    (r.entity to
                                                        HealthImportChoice(HealthImportAction.SKIP))
                                        },
                                        enabled = !state.busy,
                                    ) {
                                        Text("Ignorer cet élément")
                                    }
                            }
                        }
                    }
                }
            }
            if (visibleCount < actionable.size)
                TextButton(onClick = { visibleCount += 30 }) {
                    Text("Afficher 30 éléments de plus")
                }
            val deletions = review.deletionItems.filterNot { it.acknowledged }
            if (deletions.isNotEmpty()) {
                Text(
                    "Suppressions signalées par la source",
                    style = MaterialTheme.typography.titleMedium,
                )
                Empty(
                    "Seules les copies importées restées intactes peuvent être retirées ici. Les cases non cochées conservent la valeur locale. Le signalement et ton choix sont inscrits dans l’audit."
                )
                deletions.take(visibleCount).forEach { item ->
                    Panel {
                        Text(item.deletion.category.title)
                        Empty(
                            "Suppression détectée le ${healthDate(item.deletion.detectedAt, state.window?.zone ?: ZoneId.systemDefault().id)}. La source ne fournit pas l’heure de suppression."
                        )
                        item.related
                            .filterNot { it.deleted }
                            .forEach { local ->
                                Text(healthSummary(local.kind, local.payload))
                                Empty(healthRecordDate(local.kind, local.payload))
                            }
                        if (item.removable)
                            Row {
                                Checkbox(
                                    choices[item.entity]?.action ==
                                        HealthImportAction.REMOVE_SOURCE_COPY,
                                    { checked ->
                                        choices =
                                            choices +
                                                (item.entity to
                                                    HealthImportChoice(
                                                        if (checked)
                                                            HealthImportAction.REMOVE_SOURCE_COPY
                                                        else HealthImportAction.SKIP
                                                    ))
                                    },
                                    enabled = !state.busy,
                                    modifier = Modifier.testTag("health-delete-${item.entity}"),
                                )
                                Text(
                                    "Retirer cette copie importée du journal actif",
                                    Modifier.padding(top = 10.dp),
                                )
                            }
                        else
                            Empty(
                                "Aucune copie importée intacte à retirer. Toute activité associée ou correction locale est conservée."
                            )
                    }
                }
                if (visibleCount < deletions.size)
                    TextButton(onClick = { visibleCount += 30 }) {
                        Text("Afficher les suppressions suivantes")
                    }
            }
            val count = choices.values.count { it.action != HealthImportAction.SKIP }
            Button(
                onClick = { confirm(choices) },
                enabled = !state.busy && (count > 0 || state.resumable),
                modifier = Modifier.fillMaxWidth().testTag("health-confirm"),
            ) {
                Text(
                    if (state.resumable) "Confirmer la vérification ($count changements choisis)"
                    else "Confirmer l’import ($count)"
                )
            }

        }
        HorizontalDivider()
        SectionHeader("Accès et outils")
        if (state.resumable) {

            TextButton(onClick = { resetting = true }, enabled = !state.busy) {
                Text("Réinitialiser le suivi des imports")
            }
        }
        TextButton(onClick = refresh, enabled = !state.busy) {
            Text("Actualiser les autorisations")
        }
        if (state.access?.availability != HealthAvailability.UNAVAILABLE)
            TextButton(onClick = settings, enabled = !state.busy) {
                Text("Ouvrir les réglages Health Connect")
            }
        if (granted.isNotEmpty())
            TextButton(onClick = disconnect, enabled = !state.busy) {
                Text("Déconnecter Health Connect")
            }

        Disclosure("Comment c’est calculé", "health-connect-calculation", openState=privacy) {
            Text("La date de lecture ne date ni ta confirmation ni les mesures. La date de fin demandée est exclue de la période.")
            healthPrivacy.forEach { Text(it, style=MaterialTheme.typography.bodySmall) }
            Text("Période en jours calendaires locaux, aujourd’hui compris. Un total d’aujourd’hui reste partiel. Pas et sommeil : agrégats Health Connect ; une absence de mesure n’est jamais remplacée par zéro.")
            Text("Samsung Health est proposé en priorité pour les copies reconnues d’une même séance ou mesure cardiaque. Le poids garde ses sources de balance. Les rapprochements incertains et tes corrections restent à vérifier.")
            Text("Pour les pas et le sommeil, Samsung est retenu sur ses plages enregistrées ; les autres sources complètent les plages restantes via Health Connect. Les données ne sont jamais additionnées sur une même plage.")
            Text("Samsung est présélectionné pour les copies reconnues. Les autres doublons possibles restent décochés. Associer une source à une activité conserve son réalisé et évite de compter une seconde séance.")
            Text("La fermeture conserve les changements en attente. Confirmer termine cet aperçu, y compris les éléments laissés décochés. Les pas et le sommeil absents de la source ne deviennent jamais zéro ; leurs anciennes valeurs restent conservées.")
            Text("La déconnexion conserve les données déjà importées. La saisie manuelle reste accessible depuis le Profil et le journal.")
        }
    }
    if (resetting)
        AlertDialog(
            onDismissRequest = { resetting = false },
            title = { Text("Repartir d’une nouvelle lecture ?") },
            text = {
                Text(
                    "L’aperçu en attente et le suivi seront effacés. Le journal déjà confirmé sera conservé. La prochaine lecture reprendra la période choisie ; les suppressions anciennes ne pourront pas être reconstituées."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        resetting = false
                        resetSync()
                    }
                ) {
                    Text("Réinitialiser le suivi")
                }
            },
            dismissButton = { TextButton(onClick = { resetting = false }) { Text("Annuler") } },
        )
}

private fun healthSummary(kind: String, payload: String): String =
    if (kind == "activity") {
        val a = Codec.json.decodeFromString<Activity>(payload)
        "${sports[a.sport] ?: "Autre activité"} · ${a.duration?.let { HumanDuration.seconds(it) } ?: "Durée inconnue"}"
    } else {
        val o = Codec.json.decodeFromString<Observation>(payload)
        "${metrics[o.metric]?.first ?: o.metric} : ${number(o.value)} ${o.unit}"
    }

private fun healthSource(kind: String, payload: String): String =
    if (kind == "activity")
        Codec.json.decodeFromString<Activity>(payload).sources.joinToString { it.name }
    else Codec.json.decodeFromString<Observation>(payload).source.name

private fun healthDate(at: Long, zone: String, includeZone: Boolean = true): String {
    val parsed = runCatching { ZoneId.of(zone) }.getOrNull()
    val actual = parsed ?: ZoneId.of("UTC")
    val label = if (parsed == null) "UTC (fuseau source inconnu)" else zone
    return DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm", Locale.FRANCE)
        .format(Instant.ofEpochMilli(at).atZone(actual)) + if (includeZone) " · $label" else ""
}

private fun healthRecordDate(kind: String, payload: String): String =
    if (kind == "activity")
        Codec.json.decodeFromString<Activity>(payload).let { healthDate(it.at, it.zone) }
    else Codec.json.decodeFromString<Observation>(payload).let { healthDate(it.at, it.zone) }
