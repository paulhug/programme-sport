@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.programmesport.TestProtocol
import com.programmesport.TestResult
import com.programmesport.experience.programs.*

/*
 * Batteries de tests 2027 (Sport 54 ; décisions docs/contracts/ASSESSMENT-BATTERIES-EXPERIENCE-20261018.md) : la section
 * de Programmes, la page d'une batterie (état, prochaine épreuve avec repos, préparation et blocages, liste des épreuves,
 * bilan par épreuve), la feuille « Composer une batterie », le reçu (D6). Présentation pure de `Batteries` /
 * `BatteryForm` : les écritures sont des `BatteryIntent` que l'hôte traduit (Codex : journal + `AssessmentBatteryEngine`).
 * [Battery2027Prototype] les applique en mémoire et le dit à l'écran ; l'écran final ne porte pas ce bandeau.
 */

/** Ce que le prototype dit de lui-même, en tête de page. */
internal const val BATTERY_PROTOTYPE_FR = "Prototype : écritures en mémoire. « Préparer l'épreuve » n'ouvre pas encore le test guidé : " +
    "un résultat de démonstration est noté à sa place. Les blocages ne sont pas recalculés."

/** Ce que le prototype dit d'une navigation qu'il ne raccorde pas. */
internal fun batteryNotWiredFr(intent: BatteryIntent): String? = when (intent) {
    is BatteryIntent.OpenProgress -> "Non raccordé dans le prototype : Progrès, page du test."
    is BatteryIntent.FirstMarkers -> "Non raccordé dans le prototype : première prise de repères, dans Tests physiques."
    is BatteryIntent.Open -> "Non raccordé dans le prototype : " + when (intent.place) {
        BatteryPlace.CURRENT_SESSION -> "séance en cours."
        BatteryPlace.SETTINGS -> "réglages."
        BatteryPlace.EASY_PACE -> "allure facile, dans les préférences de course."
        BatteryPlace.EQUIPMENT -> "matériel."
        BatteryPlace.RUN_SESSIONS -> "séances de course."
    }
    else -> null
}

private val CardShape = RoundedCornerShape(18.dp)

/** Un lien sans marge : coins serrés, pour qu'à 200 % une ligne repliée ne soit pas rognée par la pilule du bouton. */
private val LinkShape = RoundedCornerShape(8.dp)

/** Programmes : « Batteries de tests », « Composer une batterie », puis une carte par batterie (rien ne disparaît). */
@Composable
internal fun BatteriesSection2027(section: BatteriesSection, onOpen: (String) -> Unit, onCompose: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().testTag("batteries"), verticalArrangement = Arrangement.spacedBy(Spacing.headingGap)) {
        LabelAndTrailing(Modifier.fillMaxWidth(), label = {
            Text(section.titleFr, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        }) {
            TextButton(onCompose, Modifier.heightIn(min = 48.dp).testTag("batteries-compose")) { Text(section.composeFr) }
        }
        Text(section.introFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        section.cards.forEach { c ->
            // Une carte qu'on touche fusionne ses textes : TalkBack lit « nom, état, prochaine épreuve » d'un trait.
            Surface(onClick = { onOpen(c.batteryId) }, shape = CardShape, color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("battery-card-${c.batteryId}")) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(c.titleFr, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(c.stateFr, style = MaterialTheme.typography.bodyMedium, color = stateColor(c.state), modifier = Modifier.testTag("battery-card-state-${c.batteryId}"))
                    c.detailFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
}

@Composable
private fun stateColor(s: BatteryState) = when (s) {
    BatteryState.IN_PROGRESS, BatteryState.RESUMED -> MaterialTheme.colorScheme.primary
    BatteryState.INTERRUPTED -> MaterialTheme.colorScheme.tertiary
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

/**
 * La page d'une batterie, dans cet ordre : en-tête et état, avis (interrompue, reprise, résultat supprimé), « Reprendre la
 * batterie », la prochaine épreuve en entier, « Les épreuves », « Bilan », puis « Interrompre » et « Arrêter ».
 * [onBack] : « Retour à Programmes ». [prototypeFr] (prototype seulement) dit ce qui n'est pas raccordé.
 */
@Composable
internal fun Battery2027(scene: BatteryScene, onIntent: (BatteryIntent) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier,
    prototypeFr: String? = null) {
    var stopping by remember(scene.batteryId) { mutableStateOf<BatteryAction?>(null) }
    Column(modifier.fillMaxWidth().testTag("battery"), verticalArrangement = Arrangement.spacedBy(Spacing.pageGap)) {
        TextButton(onBack, Modifier.heightIn(min = 48.dp).testTag("battery-back"), contentPadding = PaddingValues(horizontal = 0.dp), shape = LinkShape) {
            Icon(SportIcons.Back, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Retour à Programmes")
        }
        prototypeFr?.let {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.tertiaryContainer, modifier = Modifier.fillMaxWidth().testTag("battery-prototype")) {
                Text(it, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Overline(scene.overlineFr)
            FitText(scene.titleFr, MaterialTheme.typography.headlineMedium, Modifier.semantics { heading() }.testTag("battery-title"), fontWeight = FontWeight.Bold)
            Text(scene.stateFr, style = MaterialTheme.typography.titleMedium, color = stateColor(scene.state), modifier = Modifier.testTag("battery-state"))
            scene.noticeFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("battery-notice")) }
        }
        scene.primary?.let { a ->
            Button({ onIntent(a.intent) }, Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("battery-primary")) { Text(a.labelFr) }
        }
        scene.next?.let { NextTrial2027(it, scene.batteryId, onIntent) }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.headingGap)) {
            Heading("Les épreuves")
            scene.trials.forEach { TrialRow2027(it, onIntent) }
        }
        if (scene.reviews.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(Spacing.headingGap), modifier = Modifier.testTag("battery-bilan")) {
            Heading("Bilan")
            scene.reviews.forEach { TrialReview2027(it, onIntent) }
            scene.noScoreFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("battery-no-score")) }
        }
        if (scene.secondary.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            scene.secondary.forEach { a ->
                val stop = a.intent is BatteryIntent.Stop
                OutlinedButton({ if (a.confirm != null) stopping = a else onIntent(a.intent) },
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(if (stop) "battery-stop" else "battery-interrupt"),
                    colors = if (stop) ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error) else ButtonDefaults.outlinedButtonColors()) {
                    Text(a.labelFr)
                }
            }
        }
    }
    stopping?.let { a ->
        val q = a.confirm!!
        AlertDialog(onDismissRequest = { stopping = null }, title = { Text(q.titleFr) }, text = { Text(q.bodyFr) },
            confirmButton = { TextButton({ stopping = null; onIntent(a.intent) }, Modifier.heightIn(min = 48.dp).testTag("battery-stop-confirm")) { Text(q.confirmFr) } },
            dismissButton = { TextButton({ stopping = null }, Modifier.heightIn(min = 48.dp).testTag("battery-stop-keep")) { Text(q.cancelFr) } },
            shape = MaterialTheme.shapes.extraLarge, containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    }
}

@Composable
private fun Heading(text: String) = Text(text, Modifier.fillMaxWidth().semantics { heading() }, style = MaterialTheme.typography.titleMedium,
    fontWeight = FontWeight.SemiBold)

/** La prochaine épreuve : repos, préparation, blocages et leur action, puis « Préparer l'épreuve » (le test guidé). */
@Composable
private fun NextTrial2027(n: NextTrial, batteryId: String, onIntent: (BatteryIntent) -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(Spacing.panelCorner), color = c.surfaceVariant.copy(alpha = .45f), modifier = Modifier.fillMaxWidth().testTag("battery-next")) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Overline(n.positionFr)
                Text(n.nameFr, Modifier.semantics { heading() }.testTag("battery-next-name"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(n.measuresFr, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
            if (n.restFr != null || n.restStatusFr != null) Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.testTag("battery-next-rest")) {
                n.restFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                n.restStatusFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = c.primary,
                    modifier = Modifier.testTag("battery-next-rest-status")) }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.testTag("battery-next-preparation")) {
                Overline("Préparation")
                n.preparationFr.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
            n.blockers.forEachIndexed { i, b ->
                Surface(shape = RoundedCornerShape(12.dp), color = c.tertiaryContainer.copy(alpha = .6f), modifier = Modifier.fillMaxWidth().testTag("battery-blocker-$i")) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(b.textFr, style = MaterialTheme.typography.bodyMedium, color = c.onTertiaryContainer, modifier = Modifier.testTag("battery-blocker-text-$i"))
                        if (b.actionFr != null && b.action != null)
                            TextButton({ onIntent(b.action!!) }, Modifier.heightIn(min = 48.dp).testTag("battery-blocker-action-$i"),
                                contentPadding = PaddingValues(horizontal = 0.dp), shape = LinkShape) { Text(b.actionFr!!) }
                    }
                }
            }
            Button({ onIntent(BatteryIntent.Prepare(batteryId, n.itemId, n.protocolId)) }, Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("battery-prepare"),
                enabled = n.canStart) { Text(n.startFr) }
            Text(n.startNoteFr, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
    }
}

@Composable
private fun TrialRow2027(r: TrialRow, onIntent: (BatteryIntent) -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().testTag("battery-trial-${r.itemId}")) {
        r.restFr?.let { Text(it, Modifier.padding(start = 34.dp, top = 8.dp, bottom = 2.dp), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
        // Une épreuve se lit d'un trait : « Épreuve 2, Tractions strictes MAX, Prochaine ».
        Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            Text("${r.position}", Modifier.width(22.dp).semantics { contentDescription = "Épreuve ${r.position}" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                color = if (r.state == TrialState.NEXT) c.primary else c.onSurfaceVariant)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(r.nameFr, style = MaterialTheme.typography.bodyLarge, fontWeight = if (r.state == TrialState.NEXT) FontWeight.Bold else FontWeight.Normal)
                Text(r.stateFr, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("battery-trial-state-${r.itemId}"), color = when (r.state) {
                    TrialState.DONE -> c.primary
                    TrialState.NEXT -> c.onSurface
                    TrialState.BLOCKED, TrialState.RESULT_DELETED, TrialState.NOT_IN_CATALOG -> c.tertiary
                    else -> c.onSurfaceVariant
                })
                r.noteFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
            }
        }
        r.action?.let { a ->
            TextButton({ onIntent(a.intent) }, Modifier.padding(start = 34.dp).heightIn(min = 48.dp).testTag("battery-trial-action-${r.itemId}"),
                contentPadding = PaddingValues(horizontal = 0.dp), shape = LinkShape) { Text(a.labelFr) }
        }
    }
}

@Composable
private fun TrialReview2027(r: TrialReview, onIntent: (BatteryIntent) -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(16.dp), color = c.surfaceVariant.copy(alpha = .3f), modifier = Modifier.fillMaxWidth().testTag("battery-review-${r.itemId}")) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("${r.position} · ${r.nameFr}", style = MaterialTheme.typography.titleSmall, color = c.onSurfaceVariant)
            r.valueFr?.let { Text(it, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("battery-review-value-${r.itemId}")) }
            r.missingFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("battery-review-missing-${r.itemId}")) }
            r.whenFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
            r.conditionsFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
            r.targetFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = if (r.targetMet == true) c.primary else c.onSurface,
                modifier = Modifier.testTag("battery-review-target-${r.itemId}")) }
            r.previousFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("battery-review-previous-${r.itemId}")) }
            r.correctedFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.tertiary, modifier = Modifier.testTag("battery-review-corrected-${r.itemId}")) }
            r.notedFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
            r.progressProtocolId?.let { id ->
                TextButton({ onIntent(BatteryIntent.OpenProgress(id)) }, Modifier.heightIn(min = 48.dp).testTag("battery-review-progress-${r.itemId}"),
                    contentPadding = PaddingValues(horizontal = 0.dp), shape = LinkShape) { Text("Voir dans Progrès") }
            }
        }
    }
}

/**
 * « Composer une batterie » : nom, épreuves choisies dans l'ordre (monter, descendre, retirer), repos avant chacune, cible
 * facultative ; les tests guidés à ajouter, en deux groupes. [check] non nul après un essai : erreurs champ par champ.
 */
@Composable
internal fun BatteryForm2027(draft: BatteryDraft, onDraft: (BatteryDraft) -> Unit, check: BatteryCheck?, protocols: List<TestProtocol>,
    onSubmit: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val byId = remember(protocols) { protocols.associateBy { it.id } }
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp).testTag("battery-form"), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        FitText(BatteryForm.TITLE_FR, MaterialTheme.typography.headlineSmall, Modifier.semantics { heading() }, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(draft.name, { onDraft(draft.copy(name = it)) }, Modifier.fillMaxWidth().testTag("battery-form-name"), label = { Text(BatteryForm.NAME_FR) },
            placeholder = { Text("Rentrée, sélection, bilan d'hiver…") }, singleLine = true, isError = check?.nameErrorFr != null,
            supportingText = check?.nameErrorFr?.let { { Text(it, Modifier.testTag("battery-form-name-error")) } })
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Overline(BatteryForm.TRIALS_FR)
            check?.trialsErrorFr?.let { Text(it, Modifier.testTag("battery-form-trials-error"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            draft.trials.forEachIndexed { i, t ->
                val p = byId[t.protocolId]
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f), modifier = Modifier.fillMaxWidth().testTag("battery-form-trial-$i")) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${i + 1} · ${p?.name ?: "Épreuve ${i + 1}"}", style = MaterialTheme.typography.titleMedium)
                        if (i == 0) Text(BatteryForm.FIRST_REST_FR, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        else Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Repos avant", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                BatteryForm.REST_CHOICES.forEach { m ->
                                    FilterChip(t.restMinutes == m, { onDraft(BatteryForm.edit(draft, i) { it.copy(restMinutes = m) }) }, { Text(BatteryForm.restChoiceFr(m)) },
                                        Modifier.heightIn(min = 48.dp).testTag("battery-form-rest-$i-$m"))
                                }
                            }
                            check?.restErrorsFr?.get(i)?.let { Text(it, Modifier.testTag("battery-form-rest-error-$i"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                        }
                        p?.let { pr ->
                            OutlinedTextField(t.targetText, { v -> onDraft(BatteryForm.edit(draft, i) { it.copy(targetText = v) }) }, Modifier.fillMaxWidth().testTag("battery-form-target-$i"),
                                label = { Text(BatteryForm.TARGET_FR) }, suffix = { Text(BatteryForm.targetUnitFr(pr)) }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = if (pr.guided?.mode == com.programmesport.BenchmarkMode.RUN_TIME) KeyboardType.Text else KeyboardType.Decimal),
                                isError = check?.targetErrorsFr?.get(i) != null,
                                supportingText = check?.targetErrorsFr?.get(i)?.let { { Text(it, Modifier.testTag("battery-form-target-error-$i")) } })
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (i > 0) TextButton({ onDraft(BatteryForm.move(draft, i, -1)) }, Modifier.heightIn(min = 48.dp).testTag("battery-form-up-$i")) { Text("Monter") }
                            if (i < draft.trials.lastIndex) TextButton({ onDraft(BatteryForm.move(draft, i, 1)) }, Modifier.heightIn(min = 48.dp).testTag("battery-form-down-$i")) { Text("Descendre") }
                            TextButton({ onDraft(BatteryForm.toggle(draft, t.protocolId)) }, Modifier.heightIn(min = 48.dp).testTag("battery-form-remove-$i")) { Text("Retirer") }
                        }
                    }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Overline(BatteryForm.PICK_FR)
            BatteryForm.picks(protocols).forEach { g ->
                Text(g.titleFr, style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    g.protocols.forEach { p ->
                        FilterChip(draft.trials.any { it.protocolId == p.id }, { onDraft(BatteryForm.toggle(draft, p.id)) }, { Text(p.name) },
                            Modifier.heightIn(min = 48.dp).testTag("battery-form-pick-${p.id}"))
                    }
                }
            }
        }
        Button(onSubmit, Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("battery-form-submit")) { Text(BatteryForm.SUBMIT_FR) }
        OutlinedButton(onClose, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("battery-form-close")) { Text("Fermer") }
    }
}

/** Ce que l'hôte du prototype montre. */
private sealed interface BatteryView {
    data object Section : BatteryView
    data class Open(val id: String) : BatteryView
}

/**
 * Hôte du PROTOTYPE : la section de Programmes, la page d'une batterie, la feuille de composition et les reçus, avec les
 * écritures appliquées EN MÉMOIRE (`BatteryPrototype.reduce`) — ce que [BATTERY_PROTOTYPE_FR] dit à l'écran.
 * « Préparer l'épreuve » note à la place du test guidé le résultat de démonstration que [demoResult] fournit (données de
 * test seulement) ; les navigations (Progrès, réglages, prise de repères) ne sont pas raccordées et le reçu le dit.
 * En produit, l'hôte Codex garde la même composition et remplace `write` par : journal, `AssessmentBatteryEngine.build`,
 * nouvel [BatteryInput2027] (CW-PROGRAMS-003). [newId] fournit les identifiants neufs.
 */
@Composable
internal fun Battery2027Prototype(
    initial: List<BatteryInput2027>,
    demoResult: (itemId: String) -> TestResult?,
    newId: () -> String,
    onWrite: (BatteryIntent) -> Unit = {},
    openFirst: Boolean = false,
) {
    var batteries by remember { mutableStateOf(initial) }
    var view by remember { mutableStateOf<BatteryView>(if (openFirst && initial.isNotEmpty()) BatteryView.Open(initial.first().report.battery.id) else BatteryView.Section) }
    var before by remember { mutableStateOf<List<BatteryInput2027>?>(null) }
    var receipt by remember { mutableStateOf<Pair<String, BatteryIntent?>?>(null) }
    var receiptKey by remember { mutableIntStateOf(0) }
    var composing by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf(BatteryDraft()) }
    var attempted by remember { mutableStateOf(false) }
    val protocols = initial.firstOrNull()?.protocols.orEmpty()

    fun show(text: String, undo: BatteryIntent?) { receipt = text to undo; receiptKey++ }
    fun write(intent: BatteryIntent) {
        onWrite(intent)
        batteryNotWiredFr(intent)?.let { show(it, null); return }
        val id = when (intent) {
            is BatteryIntent.Prepare -> intent.batteryId; is BatteryIntent.Interrupt -> intent.batteryId; is BatteryIntent.Resume -> intent.batteryId
            is BatteryIntent.Stop -> intent.batteryId; is BatteryIntent.RemoveTrial -> intent.batteryId; else -> null
        } ?: return
        val old = batteries.firstOrNull { it.report.battery.id == id } ?: return
        val result = (intent as? BatteryIntent.Prepare)?.let { demoResult(it.itemId) }
        val next = BatteryPrototype.reduce(old, intent, result)
        before = batteries
        batteries = batteries.map { if (it.report.battery.id == id) next else it }
        BatteryPrototype.receipt(old, next, intent)?.let { (text, undoable) -> show(text, if (undoable) intent else null) }
    }
    fun undo() {
        val of = receipt?.second ?: return
        before?.let { batteries = it }
        before = null
        if (of is BatteryIntent.Create) view = BatteryView.Section
        onWrite(BatteryIntent.Undo(of))
        show("Modification annulée", null)
    }

    Box(Modifier.fillMaxSize()) {
        when (val v = view) {
            BatteryView.Section -> Page("Programmes", "Ce que vous suivez, ce que vous pouvez commencer.") {
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.tertiaryContainer, modifier = Modifier.fillMaxWidth().testTag("battery-prototype")) {
                    Text(BATTERY_PROTOTYPE_FR, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer)
                }
                BatteriesSection2027(Batteries.section(batteries), onOpen = { view = BatteryView.Open(it) },
                    onCompose = { draft = BatteryDraft(); attempted = false; composing = true })
                if (receipt != null) Spacer(Modifier.height(80.dp))
            }
            is BatteryView.Open -> batteries.firstOrNull { it.report.battery.id == v.id }?.let { input ->
                Page("") {
                    Battery2027(Batteries.scene(input), ::write, onBack = { view = BatteryView.Section }, prototypeFr = BATTERY_PROTOTYPE_FR)
                    if (receipt != null) Spacer(Modifier.height(80.dp))
                }
            }
        }
        receipt?.let { (text, undo) ->
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface, shadowElevation = 6.dp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = Spacing.pageMargin, vertical = 12.dp).widthIn(max = 720.dp)) {
                Receipt2027(text, undo = undo?.let { { undo() } }, key = receiptKey, tag = "battery-receipt")
            }
        }
    }
    if (composing) ModalBottomSheet(onDismissRequest = { composing = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            BatteryForm2027(draft, { draft = it }, if (attempted) BatteryForm.check(draft, protocols) else null, protocols, onSubmit = {
                attempted = true
                if (BatteryForm.check(draft, protocols).ok) {
                    val id = newId()
                    val battery = BatteryForm.build(draft, protocols, id, { i -> "$id-$i" }, initial.firstOrNull()?.now ?: 0L)
                    val intent = BatteryIntent.Create(battery)
                    onWrite(intent)
                    before = batteries
                    batteries = batteries + BatteryPrototype.created(battery, batteries.firstOrNull() ?: return@BatteryForm2027)
                    composing = false
                    view = BatteryView.Open(id)
                    show("Batterie créée", intent)
                }
            }, onClose = { composing = false })
        }
    }
}
