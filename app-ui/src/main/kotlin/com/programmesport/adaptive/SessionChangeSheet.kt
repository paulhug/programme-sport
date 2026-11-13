package com.programmesport.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.programmesport.OnDemandLocalFacts
import com.programmesport.Pack
import com.programmesport.Session
import com.programmesport.SessionFocus
import com.programmesport.RunSessionsOnDemand
import com.programmesport.MultisportOnDemand
import com.programmesport.SessionKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SessionChangeSheetContent(
    pack: Pack,
    facts: OnDemandLocalFacts,
    bodyweightOnly: Boolean,
    onClose: () -> Unit,
    onStart: (Session, SessionChangeView, (Boolean, String?) -> Unit) -> Unit,
    onEquipmentChoice: (Boolean) -> Unit = {},
    resting: Boolean = false,
    onRestToday: ((Boolean) -> Unit)? = null,
    now: () -> Long = { System.currentTimeMillis() },
    catalog: List<SessionChangeSport> = sessionChangeSports(),
    initialState: com.programmesport.OnDemandConversationState? = null,
    propose: suspend (Pack, OnDemandLocalFacts, Long, SessionKind, Int, Boolean) -> SessionChangeView = { p, f, n, k, m, b -> SessionChange.consult(p, f, n, k, m, b) },
) {
    val gestureCurrent = trainingGestureCurrent()
    val attached = remember { booleanArrayOf(true) }
    val latestFacts by rememberUpdatedState(facts)
    var sportId by remember { mutableStateOf(initialState?.kind?.sport) }
    var kindName by remember { mutableStateOf(initialState?.kind?.name) }
    var minutesText by remember { mutableStateOf(initialState?.minutes?.toString().orEmpty()) }
    var withoutGear by remember { mutableStateOf(if (initialState?.sessionEquipment?.isNotEmpty() == true) false else initialState?.fullEquipment?.let { !it } ?: bodyweightOnly) }
    var focus by remember { mutableStateOf(initialState?.focus) }
    var runKind by remember { mutableStateOf(initialState?.runKind) }
    var multisportKind by remember { mutableStateOf(initialState?.multisportKind) }
    var sessionGear by remember { mutableStateOf(initialState?.gymSetup == true || initialState?.sessionEquipment?.isNotEmpty() == true) }
    var otherGear by remember { mutableStateOf(false) }
    var selectedGear by remember { mutableStateOf(if (initialState?.sessionEquipment?.isNotEmpty() == true) initialState.sessionEquipment else if (initialState?.gymSetup == true) facts.storedEquipment.filter { it.confirmed }.map { it.id }.toSet() else emptySet<String>()) }
    var starting by remember { mutableStateOf(false) }
    var startedId by remember { mutableStateOf<String?>(null) }
    val controller = remember { SessionChangeController() }
    val scope = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }
    val sport = catalog.firstOrNull { it.id == sportId }
    val kind = sport?.kinds?.firstOrNull { it.name == kindName }
    val minutes = minutesText.toIntOrNull()
    LaunchedEffect(withoutGear) { onEquipmentChoice(withoutGear) }
    val fingerprint = sessionContextFingerprint(facts, withoutGear)
    var seenContext by remember { mutableStateOf(fingerprint) }

    fun dropPending() {
        job?.cancel()
        job = null
        controller.invalidate()
        starting = false
        startedId = null
    }

    fun launchDemand(selected: SessionDemand) {
        val token = controller.begin(selected)
        job?.cancel()
        // Publication sur le fil UI, y compris sous le banc Compose non confiné (même règle que computed).
        job = scope.launch(Dispatchers.Main.immediate) {
            try {
                val result = withContext(Dispatchers.Default) {
                    if (selected.sessionEquipmentIds != null || selected.excludedSports.isNotEmpty() || selected.focus != null || selected.runKind != null || selected.multisportKind != null) {
                        SessionChange.consult(pack, facts, now(), selected.kind, selected.minutes, selected.bodyweightOnly, selected.sessionEquipmentIds, selected.excludedSports, selected.focus, selected.runKind, selected.multisportKind)
                    } else propose(pack, facts, now(), selected.kind, selected.minutes, selected.bodyweightOnly)
                }
                controller.receive(token, selected, Result.success(result))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (thrown: Exception) {
                controller.receive(token, selected, Result.failure(thrown))
            }
        }
    }

    LaunchedEffect(Unit) {
        val initial = initialState
        val initialKind = initial?.kind
        val initialMinutes = initial?.minutes
        if (initialKind != null && initialMinutes != null) {
            launchDemand(SessionDemand(initialKind, initialMinutes, withoutGear,
                if (sessionGear) selectedGear else null, initial?.excludedSports.orEmpty(), initial?.focus, initial?.runKind, initial?.multisportKind))
        }
    }

    LaunchedEffect(fingerprint) {
        if (seenContext != fingerprint) {
            seenContext = fingerprint
            dropPending()
        }
    }
    DisposableEffect(Unit) {
        onDispose { attached[0] = false; job?.cancel(); controller.invalidate() }
    }

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            "Changer ma séance",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            "La consultation n'écrit rien. Seul « Commencer » engage une séance. Le programme et les objectifs restent.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text("Sport", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            catalog.forEach { item ->
                FilterChip(
                    selected = item.id == sportId,
                    onClick = {
                        if (!item.enabled) return@FilterChip
                        if (sportId != item.id) { focus = null; runKind = null; multisportKind = null }
                        sportId = item.id
                        kindName = item.kinds.singleOrNull()?.name
                        dropPending()
                    },
                    label = { Text(item.label) },
                    enabled = item.enabled,
                    modifier = Modifier.testTag("session-change-sport-${item.id}"),
                )
            }
        }
        catalog.filter { !it.enabled }.forEach { item ->
            Text(
                "${item.label} : ${item.disabledReason}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("session-change-disabled-${item.id}"),
            )
        }
        if (sport != null && sport.kinds.size > 1) {
            Text("Type", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                sport.kinds.forEach { candidate ->
                    FilterChip(
                        selected = candidate.name == kindName,
                        onClick = { kindName = candidate.name; dropPending() },
                        label = { Text(if(candidate in setOf(SessionKind.WALK,SessionKind.RUCK,SessionKind.HYROX)) sportName(candidate.sport) else candidate.label) },
                        modifier = Modifier.testTag("session-change-kind-${candidate.name}"),
                    )
                }
            }
        } else if (kind != null) {
            Text(
                "$SESSION_CHANGE_TYPE · ${kind.label}",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("session-change-kind-${kind.name}"),
            )
        }
        if (kind?.sport == "strength") {
            Text("Type de séance", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SessionFocus.entries.forEach { candidate ->
                    FilterChip(
                        selected = (focus ?: SessionFocus.FULL_BODY) == candidate,
                        onClick = { focus = candidate; dropPending() },
                        label = { Text(candidate.label) },
                        modifier = Modifier.testTag("session-change-focus-${candidate.name}"),
                    )
                }
            }
        }
        if (kind == SessionKind.RUN) {
            Text("Type de course", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                RunSessionsOnDemand.Kind.entries.forEach { candidate ->
                    FilterChip(
                        selected = (runKind ?: RunSessionsOnDemand.Kind.EASY) == candidate,
                        onClick = { runKind = candidate; dropPending() },
                        label = { Text(candidate.label) },
                        modifier = Modifier.testTag("session-change-run-${candidate.name}"),
                    )
                }
            }
        }
        if (kind in setOf(SessionKind.WALK, SessionKind.RUCK, SessionKind.BIKE, SessionKind.SWIM)) {
            Text("Type de séance", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MultisportOnDemand.MultisportSessionKind.entries.filter {
                    it != MultisportOnDemand.MultisportSessionKind.HILLY_WALK || kind in setOf(SessionKind.WALK, SessionKind.RUCK)
                }.forEach { candidate ->
                    FilterChip(selected = (multisportKind ?: MultisportOnDemand.MultisportSessionKind.ENDURANCE) == candidate,
                        onClick = { multisportKind = candidate; dropPending() }, label = { Text(candidate.label) },
                        modifier = Modifier.testTag("session-change-multi-${candidate.name}"))
                }
            }
        }
        Text("Durée disponible, de 10 à 180 minutes", style = MaterialTheme.typography.titleSmall)
        OutlinedTextField(
            value = minutesText,
            onValueChange = { raw ->
                val next = raw.filter { it.isDigit() }.take(3)
                if (next == minutesText) return@OutlinedTextField
                minutesText = next
                dropPending()
            },
            label = { Text("Minutes") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("session-change-minutes"),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            sessionChangeShortcuts.forEach { shortcut ->
                FilterChip(
                    selected = minutesText == shortcut.toString(),
                    onClick = {
                        if (minutesText == shortcut.toString()) return@FilterChip
                        minutesText = shortcut.toString()
                        dropPending()
                    },
                    label = { Text("$shortcut") },
                    modifier = Modifier.testTag("session-change-shortcut-$shortcut"),
                )
            }
        }
        Text("Matériel pour cette séance", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !withoutGear && !sessionGear,
                onClick = {
                    if (!withoutGear && !sessionGear) return@FilterChip
                    withoutGear = false
                    sessionGear = false
                    dropPending()
                },
                label = { Text("Avec mon matériel") },
                modifier = Modifier.testTag("session-change-gear-equipped"),
            )
            FilterChip(
                selected = withoutGear,
                onClick = {
                    if (withoutGear) return@FilterChip
                    withoutGear = true
                    sessionGear = false
                    dropPending()
                },
                label = { Text("Sans matériel") },
                modifier = Modifier.testTag("session-change-gear-bodyweight"),
            )
        }
        FilterChip(
            selected = sessionGear,
            onClick = { sessionGear = !sessionGear; withoutGear = false; dropPending() },
            label = { Text("Choisir le matériel sur place") },
            modifier = Modifier.testTag("session-change-gear-local"),
        )
        if (sessionGear) {
            Text("Coche uniquement les équipements disponibles pour cette séance. Le profil reste inchangé ; les charges seront saisies après réalisation.")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pack.equipment.filter { otherGear || it.id in selectedGear ||
                    it.id in setOf("lat_machine", "cable", "chest_press_machine", "leg_press_machine", "leg_curl_machine", "dumbbells", "bench", "pullbar", "bike", "pool")
                }.forEach { gear ->
                    FilterChip(
                        selected = gear.id in selectedGear,
                        onClick = {
                            selectedGear = if (gear.id in selectedGear) selectedGear - gear.id else selectedGear + gear.id
                            dropPending()
                        },
                        label = { Text(gear.name) },
                        modifier = Modifier.testTag("session-equipment-${gear.id}"),
                    )
                }
            }
        }
        if (sessionGear) TextButton(onClick = { otherGear = !otherGear }) {
            Text(if (otherGear) "Afficher le matériel courant" else "Afficher les autres équipements")
        }
        Text(
            if (sessionGear) "Seuls les équipements cochés sont confirmés pour cette séance."
            else if (withoutGear) "Séance au poids du corps : le moteur n'ajoute pas d'équipement."
            else "Le moteur utilise le matériel déjà confirmé. Une charge inconnue n'est pas remplacée par 0 kg.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val demand = if (kind != null && minutes != null) SessionDemand(kind, minutes, withoutGear, if (sessionGear) selectedGear else null, initialState?.excludedSports.orEmpty() - kind.sport, if (kind.sport == "strength") focus else null, if (kind == SessionKind.RUN) runKind else null, if (kind in setOf(SessionKind.WALK, SessionKind.RUCK, SessionKind.BIKE, SessionKind.SWIM)) multisportKind else null) else null
        Button(
            onClick = {
                val selected = demand ?: return@Button
                launchDemand(selected)
            },
            enabled = demand != null && !controller.preparing && !starting,
            modifier = Modifier.heightIn(min = 48.dp).testTag("session-change-consult"),
        ) { Text(if (controller.preparing) "Préparation…" else "Voir la séance") }

        controller.error?.let { message ->
            Text(message, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("session-change-error"))
        }
        val shown = controller.displayed
        if (shown != null && demand != null && shown.matchesDemand(demand)) {
            ProposalBlock(pack, shown)
            if (controller.canStart(demand) && startedId == null) {
                Button(
                    onClick = {
                        if (!attached[0] || !gestureCurrent() || latestFacts != facts || seenContext != fingerprint ||
                            controller.displayed !== shown || starting || startedId != null || !controller.canStart(demand)) return@Button
                        starting = true
                        val accepted = SessionChange.accept(shown, now())
                        val session = SessionChange.sessionToStart(accepted)
                        if (session == null) {
                            starting = false
                            controller.reportStartRefusal("Cette proposition ne peut pas démarrer. Rien n'est écrit.")
                            return@Button
                        }
                        startedId = session.id
                        onStart(session, shown) { ok, reason ->
                            starting = false
                            if (ok) onClose()
                            else {
                                startedId = null
                                controller.reportStartRefusal(reason ?: "Le départ est refusé. Rien n'est écrit.")
                            }
                        }
                    },
                    enabled = !starting,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("session-change-start"),
                ) { Text("Commencer") }
            }
        }
        TextButton(
            onClick = {
                shown?.let { SessionChange.refuse(it) }
                dropPending()
                onClose()
            },
            modifier = Modifier.testTag("session-change-keep"),
        ) { Text(if (shown == null) "Fermer sans créer de séance" else "Garder la séance prévue") }
        if (onRestToday != null) TextButton(
            onClick = {
                dropPending()
                onRestToday(!resting)
                onClose()
            },
            modifier = Modifier.testTag("session-change-rest"),
        ) { Text(if (resting) com.programmesport.experience.today.DayActions.REST_UNDO_FR else com.programmesport.experience.today.DayActions.REST_FR) }
    }
}

@Composable
private fun ProposalBlock(pack: Pack, view: SessionChangeView) {
    if (view.blockers.isNotEmpty()) {
        Text(
            view.blockers.joinToString("\n\n"),
            modifier = Modifier.testTag("session-change-blockers"),
        )
    }
    val preview = SessionChange.preview(pack, view) ?: return
    Column(Modifier.testTag("session-change-preview"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(preview.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(preview.typeFr, style = MaterialTheme.typography.bodyMedium)
        Text(
            "${preview.estimatedMinutes} min",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.testTag("session-change-estimated"),
        )
        if (preview.estimatedMinutes != preview.requestedMinutes) {
            Text(
                "Budget demandé : ${preview.requestedMinutes} min. La durée ci-dessus est celle estimée par le moteur.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("session-change-budget"),
            )
        }
        preview.sections.forEach { section ->
            Text(section.labelFr, style = MaterialTheme.typography.titleSmall, modifier = Modifier.testTag("session-change-block-${section.block.name}"))
            section.steps.forEach { step ->
                Column(Modifier.fillMaxWidth().testTag("session-change-step-${step.id}"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        if (step.nameMissing) "${step.nameFr} — nom absent du catalogue" else step.nameFr,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(step.purposeFr, style = MaterialTheme.typography.bodyMedium)
                    step.lines.forEach { line ->
                        Text(line, style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(step.instructionFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Text(
            if (preview.equipment.isEmpty()) "Aucun matériel n'est demandé par les exercices de cette proposition."
            else "Matériel demandé : ${preview.equipment.joinToString()}.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.testTag("session-change-equipment"),
        )
        if (preview.adjustments.isNotEmpty()) {
            Text(preview.adjustments.joinToString("\n\n"), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("session-change-adjustments"))
        }
        if (preview.notices.isNotEmpty()) {
            Text(preview.notices.joinToString("\n\n"), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("session-change-notices"))
        }
    }
}
