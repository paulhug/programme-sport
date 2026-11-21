package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.experience.training.LiveEditChoices
import com.programmesport.experience.training.LiveReviewSources
import java.util.UUID
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

@Composable
fun LiveSessionEditor(
    vm: AppModel,
    session: Session,
    // Entraînement 2027 : l'adaptation s'ouvre depuis l'étape concernée (« Remplacer », « Retirer »)
    // ou depuis les outils (« Ajouter un exercice », « Changer l'ordre »), déjà positionnée.
    initialKind: PlanEditKind = PlanEditKind.REPLACE,
    initialTarget: String? = null,
    isCurrent: () -> Boolean = { true },
    dismiss: () -> Unit,
) {
    val receiptKind = "editor"
    val receipt = rememberLiveSheetReceipt(vm, session, receiptKind)
    val latestSession by rememberUpdatedState(session)
    val attached = remember { booleanArrayOf(true) }
    DisposableEffect(Unit) { onDispose { attached[0] = false } }
    val gestureCurrent = trainingGestureCurrent()
    fun owned() = attached[0] && latestSession.id == session.id && isCurrent()
    fun current() = owned() && gestureCurrent()
    fun closeNow() { if (current() && !vm.busy.value && !receipt.pending) { receipt.retire(); attached[0] = false; dismiss() } }
    LaunchedEffect(receipt.saved) {
        if (receipt.saved && owned() && receipt.belongs(session, receiptKind)) { receipt.retire(); attached[0] = false; dismiss() }
    }
    val original = receipt.source
    val originalStamp = remember(original) { LiveReviewSources.stamp(original) }
    val sourceStamp = rememberSaveable(original.id) { originalStamp }
    val snapshot by vm.state.collectAsState()
    val busy by vm.busy.collectAsState()
    val choiceClock = remember(original, snapshot.entries) { vm.activeSession.runtime.clock.now() }
    val options = remember(original, choiceClock) { LiveEditChoices.options(original, choiceClock) }
    val sourceChanged = !receipt.belongs(session, receiptKind) || !LiveReviewSources.matches(original, sourceStamp, session, snapshot.sessions.singleOrNull { it.id == original.id })
    fun sourceBound() = owned() && receipt.belongs(latestSession, receiptKind) && LiveReviewSources.matches(original, sourceStamp, latestSession,
        vm.state.value.sessions.singleOrNull { it.id == original.id })
    fun sourceCurrent() = current() && sourceBound()
    var mode by rememberSaveable { mutableStateOf((initialKind.takeIf { it in options.kinds } ?: options.kinds.firstOrNull() ?: initialKind).name) }
    val kind = PlanEditKind.valueOf(mode)
    val targets = options.targets(kind)
    var targetId by rememberSaveable {
        mutableStateOf(
            if (initialTarget != null) targets.find { it.id == initialTarget }?.id.orEmpty()
            else targets.find { it.id == original.current }?.id ?: targets.firstOrNull()?.id.orEmpty()
        )
    }
    var selected by rememberSaveable {
        mutableStateOf(targets.find { it.id == targetId }?.exercise.orEmpty())
    }
    var search by rememberSaveable { mutableStateOf("") }
    var sets by rememberSaveable { mutableStateOf("") }
    var reps by rememberSaveable { mutableStateOf("") }
    var seconds by rememberSaveable { mutableStateOf("") }
    var distance by rememberSaveable { mutableStateOf("") }
    var rest by rememberSaveable { mutableStateOf("") }
    var rir by rememberSaveable { mutableStateOf("") }
    var tempo by rememberSaveable { mutableStateOf("") }
    var pace by rememberSaveable { mutableStateOf("") }
    var paceHigh by rememberSaveable { mutableStateOf("") }
    var loadId by rememberSaveable { mutableStateOf("") }
    var equipmentBinding by rememberSaveable { mutableStateOf("") }
    fun equipmentStamp(id: String, input: Input): String? = if (id == "body") "body" else input.equipment.firstOrNull { it.id == id }?.let {
        AssistantGateway.digest(Codec.json.encodeToString(it).toByteArray(Charsets.UTF_8))
    }
    var kg by rememberSaveable { mutableStateOf("") }
    var band by rememberSaveable { mutableStateOf("") }
    var includeWarmup by rememberSaveable(selected, targetId) { mutableStateOf(false) }
    var warmKg by rememberSaveable(selected, targetId, loadId) { mutableStateOf("") }
    var block by rememberSaveable { mutableStateOf(Block.MAIN.name) }
    var order by rememberSaveable { mutableStateOf(original.plan.steps.map { it.id }) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var draftChanged by rememberSaveable { mutableStateOf(false) }
    var discard by rememberSaveable { mutableStateOf(false) }
    var detailsId by rememberSaveable { mutableStateOf<String?>(null) }
    var showSources by rememberSaveable { mutableStateOf(false) }
    var operation by remember { mutableStateOf<String?>(null) }
    var review by remember(snapshot.entries) { mutableStateOf<LiveEditReview?>(null) }
    var finalSession by remember(snapshot.entries) { mutableStateOf<Session?>(null) }
    val latestReview by rememberUpdatedState(review)
    var suggestionJson by rememberSaveable { mutableStateOf("") }
    var explanation by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var missing by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var generation by remember { mutableIntStateOf(0) }
    var pendingProposal by rememberSaveable {
        mutableStateOf(sets.isBlank() && selected.isNotBlank())
    }
    val trace =
        remember(suggestionJson) {
            suggestionJson
                .takeIf { it.isNotBlank() }
                ?.let { Codec.json.decodeFromString<SuggestionTrace>(it) }
        }
    val target = targets.find { it.id == targetId }
    val renderedTargetId = targetId
    val renderedSelected = selected
    fun editableDraft() = sourceCurrent() && !vm.busy.value && !receipt.pending && mode == kind.name &&
        targetId == renderedTargetId && selected == renderedSelected
    fun name(id: String) = vm.pack.exercises.find { it.id == id }?.fr ?: id
    fun manualChange() {
        draftChanged = true
        review = null
        finalSession = null
        error = null
        generation++
        pendingProposal = false
    }
    fun changeDraft(edit: () -> Unit) { if (editableDraft()) { manualChange(); edit() } }
    fun clearProposal() {
        draftChanged = true
        review = null
        finalSession = null
        showSources = false
        generation++
        pendingProposal = true
        suggestionJson = ""
        explanation = emptyList()
        missing = emptyList()
        sets = ""
        reps = ""
        seconds = ""
        distance = ""
        rest = ""
        rir = ""
        tempo = ""
        pace = ""
        paceHigh = ""
        loadId = ""
        equipmentBinding = ""
        kg = ""
        band = ""
        error = null
    }
    fun requestProposal() {
        if (!sourceCurrent() || busy || selected.isBlank() || kind !in options.kinds) return
        pendingProposal = false
        operation = "Préparation des valeurs proposées…"
        val request = ++generation
        val key = "$mode|$targetId|$selected|$block"
        vm.suggestLiveEdit(
            original,
            PlanEditKind.valueOf(mode),
            selected,
            targetId,
            Block.valueOf(block),
            { if (owned() && request == generation) { error = it; operation = null } },
        ) { result ->
            if (sourceBound() && request == generation && key == "$mode|$targetId|$selected|$block") {
                operation = null
                suggestionJson = result.trace?.let { Codec.json.encodeToString(it) }.orEmpty()
                explanation = result.explanation
                missing = result.missing
                result.values?.let { v ->
                    sets = v.sets.toString()
                    reps = v.reps?.toString().orEmpty()
                    seconds = v.seconds?.toString().orEmpty()
                    distance = v.distanceM?.toString().orEmpty()
                    rest = v.rest.toString()
                    rir = v.rir?.toString().orEmpty()
                    tempo = v.tempo.orEmpty()
                    pace = v.paceLow?.let(PaceInput::minutesText).orEmpty()
                    paceHigh = v.paceHigh?.let(PaceInput::minutesText).orEmpty()
                    loadId =
                        v.load
                            ?.let { if (it.kind == LoadKind.BODYWEIGHT) "body" else it.equipment }
                            .orEmpty()
                    val inventory = vm.state.value.input(vm.pack)
                    equipmentBinding = if (v.load?.kind == LoadKind.BODYWEIGHT) "body" else
                        v.load?.let { load -> inventory.equipment.firstOrNull { it.id == load.equipment && it.allows(load) } }
                            ?.let { equipmentStamp(it.id, inventory) }.orEmpty()
                    kg = v.load?.kg?.toString().orEmpty()
                    band = v.load?.band.orEmpty()
                }
            }
        }
    }
    LaunchedEffect(busy, mode, selected, targetId, block, pendingProposal) {
        if (
            pendingProposal &&
                !busy &&
                selected.isNotBlank() &&
                mode in setOf(PlanEditKind.ADD.name, PlanEditKind.REPLACE.name)
        )
            requestProposal()
    }

    fun verify() {
        if (!sourceCurrent() || busy) return
        try {
            require(kind in options.kinds) { "Cette opération n’est plus disponible. Choisis une autre adaptation de la suite." }
            require(kind !in setOf(PlanEditKind.REPLACE, PlanEditKind.REMOVE) || target != null) {
                "Choisis une étape encore modifiable ; les prescriptions retirées restent accessibles dans l’historique."
            }
            var step =
                if (kind in setOf(PlanEditKind.ADD, PlanEditKind.REPLACE)) {
                    val e =
                        requireNotNull(vm.pack.exercises.find { it.id == selected }) {
                            "Choisis un mouvement"
                        }
                    val n = sets.toIntOrNull()
                    val r = reps.takeIf { it.isNotBlank() }?.toInt()
                    val t = seconds.takeIf { it.isNotBlank() }?.toInt()
                    val d = distance.takeIf { it.isNotBlank() }?.let(::decimal)
                    require(
                        n != null &&
                            n in 1..20 &&
                            listOfNotNull(r, t, d).isNotEmpty() &&
                            listOfNotNull(r?.toDouble(), t?.toDouble(), d).all {
                                it.isFinite() && it > 0
                            }
                    ) {
                        "Saisis 1 à 20 séries et au moins une dose positive : répétitions, durée ou distance. Chaque valeur renseignée doit être positive."
                    }
                    require(distance.isBlank() || d != null)
                    val pause = rest.toIntOrNull()
                    require(pause != null && pause in 0..86400) {
                        "Indique le repos en secondes"
                    }
                    val margin =
                        rir.takeIf { it.isNotBlank() }
                            ?.let { value ->
                                requireNotNull(value.toIntOrNull()) {
                                    "RIR cible : saisis un seul entier de 0 à 10, par exemple 3."
                                }
                            }
                    require(margin == null || margin in 0..10) {
                        "RIR cible : un entier de 0 à 10, ou vide si inconnu."
                    }
                    require(TempoInput.valid(tempo)) {
                        "Complète les durées du tempo ou saisis une consigne de rythme."
                    }
                    val inv =
                        snapshot.input(vm.pack).equipment.find {
                            it.id == loadId && it.confirmed && it.id in e.equipment
                        }
                    require(equipmentBinding.isNotBlank() && equipmentBinding == equipmentStamp(loadId, snapshot.input(vm.pack))) {
                        "Le matériel ou sa convention a changé. Ton brouillon est gardé : rechoisis le matériel, puis renseigne sa charge avant de vérifier."
                    }
                    val load =
                        if (loadId == "body") Load(LoadKind.BODYWEIGHT)
                        else {
                            requireNotNull(inv) { "Choisis le matériel confirmé" }
                            Load(
                                    inv.kind,
                                    if (inv.kind == LoadKind.BAND) null
                                    else requireNotNull(decimal(kg)),
                                    inv.id,
                                    inv.tare,
                                    band.takeIf { it.isNotBlank() },
                                )
                                .also { require(inv.allows(it)) }
                        }
                    val perKm =
                        if (e.type == "run")
                            requireNotNull(PaceInput.parseMinutes(pace)) {
                                "Indique l’allure en minutes/km"
                            }
                        else null
                    val slowPace =
                        if (e.type == "run") {
                            if (paceHigh.isBlank()) perKm
                            else
                                requireNotNull(PaceInput.parseMinutes(paceHigh)) {
                                    "Vérifie la limite lente en minutes/km"
                                }
                        } else null
                    require(perKm == null || slowPace != null && slowPace >= perKm) {
                        "La limite lente doit être au moins égale à l’allure en minutes/km."
                    }
                    Step(
                        UUID.randomUUID().toString(),
                        e.id,
                        if (kind == PlanEditKind.REPLACE) requireNotNull(target).block
                        else Block.valueOf(block),
                        n,
                        r,
                        t,
                        d,
                        load,
                        pause,
                        tempo.takeIf { it.isNotBlank() },
                        margin,
                        e.unilateral,
                        perKm,
                        slowPace,
                        e.technique.execution,
                        "Adaptation choisie en séance ; seul le réalisé sera compté.",
                        hard =
                            LiveSessionEditing.demanding(
                                e,
                                margin,
                                perKm,
                                snapshot.settings.easyPace,
                            ),
                        dependsOn =
                            if (kind == PlanEditKind.REPLACE)
                                SpecificWarmup.remainingPrerequisites(
                                    original,
                                    requireNotNull(target),
                                )
                            else emptySet(),
                        suggestion = trace?.takeIf { it.exercise == e.id },
                    )
                } else null
            val preparation =
                if (includeWarmup && step != null) {
                    val main = requireNotNull(step)
                    val load =
                        if (main.load.kind == LoadKind.BODYWEIGHT) main.load
                        else
                            main.load.copy(
                                kg =
                                    requireNotNull(decimal(warmKg)) {
                                        "Indique la charge d’échauffement choisie."
                                    }
                            )
                    SpecificWarmup.create(
                            vm.pack,
                            main,
                            load,
                            UUID.randomUUID().toString(),
                            snapshot.input(vm.pack).equipment,
                        )
                        .also {
                            step = main.copy(dependsOn = main.dependsOn + it.id)
                        }
                } else null
            val edit =
                PlanEdit(
                    kind,
                    if (kind in setOf(PlanEditKind.REPLACE, PlanEditKind.REMOVE))
                        requireNotNull(target).id
                    else null,
                    step,
                    if (kind == PlanEditKind.REORDER) order else emptyList(),
                    preparation = preparation,
                )
            draftChanged = true
            operation = "Vérification de la dose, du matériel et des contraintes…"
            val request = ++generation
            vm.reviewLiveEdit(original, edit, {
                if (owned() && request == generation) { error = it; operation = null }
            }) {
                if (sourceBound() && request == generation) {
                    runCatching { LiveEditChoices.project(vm.pack, vm.state.value.input(vm.pack), original, it.edit,
                        vm.activeSession.runtime.clock.now()) }.onSuccess { projected ->
                        finalSession = projected
                        review = it
                        error = null
                    }.onFailure { failure -> error = failure.message ?: "La proposition a changé : vérifie à nouveau ses valeurs." }
                    operation = null
                }
            }
        } catch (e: Exception) {
            operation = null
            error = e.message ?: "Vérifie les champs de l’adaptation"
        }
    }
    val close = {
        if (!busy && !receipt.pending && current()) {
            if (draftChanged || review != null) discard = true else closeNow()
        }
    }
    FormDialog("Adapter la séance en cours", close, actions = {
        (receipt.error ?: error)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (busy || receipt.pending) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(operation ?: "Opération en cours…", style = MaterialTheme.typography.bodySmall)
        }
        val checked = review
        if (checked != null) {
            WideButton("Appliquer à la suite de la séance", !busy && !receipt.pending && !sourceChanged && finalSession != null, Modifier.testTag("live-edit-apply")) {
                if (sourceCurrent() && latestReview === checked && finalSession != null && !vm.busy.value) {
                    operation = "Enregistrement de l’adaptation…"
                    receipt.begin()?.let { attempt -> vm.applyLiveEdit(checked,
                        { receipt.failed(attempt, it) }, { receipt.saved(attempt) }) }
                }
            }
            TextButton({ if (!busy && current()) { review = null; finalSession = null; error = null } }, enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Revenir aux choix") }
        } else {
            Text("Vérifie le travail à venir avant de l’appliquer.", style = MaterialTheme.typography.bodySmall)
            WideButton("Vérifier l’adaptation", !busy && !sourceChanged && kind in options.kinds &&
                (kind !in setOf(PlanEditKind.REPLACE, PlanEditKind.REMOVE) || target != null) &&
                (kind != PlanEditKind.REORDER || order != original.plan.steps.map { it.id }), Modifier.testTag("live-edit-check")) { verify() }
        }
    }) {
        if (sourceChanged && !receipt.pending && !receipt.saved) Text("La séance conservée a changé. Relis le plan et les séries conservées avant de préparer une nouvelle adaptation.",
            color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("live-edit-source-changed"))
        val checked = review
        if (checked != null) {
            SignatureSurface(SignatureTone.WARM, Modifier.testTag("live-edit-review-v2")) {
                Overline("Ta confirmation")
                Text(liveEditTitle(checked.edit.kind), style = MaterialTheme.typography.headlineLarge)
                Text("${original.actual.size} résultats déjà enregistrés", style = MaterialTheme.typography.titleLarge)
                Text("La confirmation adapte le travail à venir et inscrit une seule action dans le journal. Aucune série supplémentaire n’est validée.")
            }
            val before = original.plan.steps.find { it.id == checked.edit.target }
            before?.let { step ->
                LiveEditStepCard("Avant · prescription prévue", step, vm.pack,
                    original.plan.steps, original.actual.count { it.step == step.id }) { detailsId = step.exercise }
            }
            checked.edit.preparation?.let { warm ->
                LiveEditStepCard("Après · préparation spécifique", warm, vm.pack,
                    original.plan.steps + listOfNotNull(checked.edit.step, warm)) { detailsId = warm.exercise }
            }
            checked.edit.step?.let { step ->
                LiveEditStepCard("Après · prescription à confirmer", step, vm.pack,
                    original.plan.steps + listOfNotNull(checked.edit.preparation, step)) { detailsId = step.exercise }
            }
            if (checked.edit.kind == PlanEditKind.REMOVE) SignatureSurface(SignatureTone.CALM) {
                Overline("Après")
                Text("La suite de cet exercice sera retirée", style = MaterialTheme.typography.titleLarge)
                Text("Les séries déjà enregistrées restent dans ta séance. Les séries abandonnées ne deviennent pas des résultats.")
            }
            if (checked.edit.kind == PlanEditKind.REORDER) {
                SectionHeader("Avant · ordre prévu")
                original.plan.steps.forEachIndexed { index, step ->
                    Text("${index + 1}. ${name(step.exercise)} · ${blockLabel(step.block)}")
                }
                SectionHeader("Après · ordre à confirmer")
                checked.edit.order.forEachIndexed { index, id ->
                    val step = original.plan.steps.first { it.id == id }
                    LiveEditStepCard("${index + 1}. ${name(step.exercise)}", step, vm.pack, original.plan.steps,
                        original.actual.count { it.step == step.id }) { detailsId = step.exercise }
                }
            }
            finalSession?.let { projected ->
                SectionHeader("Plan final complet")
                Column(Modifier.testTag("live-edit-final-plan"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    projected.plan.steps.forEach { step ->
                        val status = when (step.id) {
                            in projected.retired -> "Prescription retirée · historique conservé"
                            in projected.done -> "Étape terminée"
                            in projected.skipped -> "Étape passée"
                            projected.current -> "Étape en cours après confirmation"
                            else -> "Suite prescrite"
                        }
                        Text("${name(step.exercise)} · ${blockLabel(step.block)} · ${step.label()} · $status")
                    }
                }
            }
            SignatureSurface(SignatureTone.CALM) {
                Overline("Vérifications et effets")
                checked.summary.forEach { Text(it) }
                Text("Les saisies non validées de l’exercice courant seront à ressaisir si tu changes d’étape. L’adaptation peut être annulée avant une autre action de séance.",
                    style = MaterialTheme.typography.bodySmall)
            }
        } else {
            SignatureSurface(SignatureTone.WARM, Modifier.testTag("live-session-editor-v2")) {
                Overline("Séance en cours · ${com.programmesport.SessionTitlePresentation.title(original.plan.name)}")
                Text("Adapter la suite.", style = MaterialTheme.typography.headlineLarge)
                Text("${original.actual.size} résultats enregistrés · ${targets.size} étapes de travail modifiables",
                    style = MaterialTheme.typography.titleMedium)
                Text("Choisis l’adaptation utile aujourd’hui. Tes résultats restent conservés ; seuls les efforts réellement effectués seront comptés.")
            }
            SectionHeader("1 · Ton intention")
            Choose("Modification", mode, linkedMapOf(
                PlanEditKind.REPLACE.name to "Modifier ou remplacer un exercice",
                PlanEditKind.ADD.name to "Ajouter un exercice",
                PlanEditKind.REMOVE.name to "Retirer la suite d’un exercice",
                PlanEditKind.REORDER.name to "Changer l’ordre",
            ).filterKeys { PlanEditKind.valueOf(it) in options.kinds }) {
                if (editableDraft()) {
                    mode = it
                    val nextTargets = options.targets(PlanEditKind.valueOf(it))
                    targetId = nextTargets.firstOrNull { t -> t.id == targetId }?.id ?: nextTargets.firstOrNull()?.id.orEmpty()
                    clearProposal()
                    selected = if (it == PlanEditKind.REPLACE.name) nextTargets.find { t -> t.id == targetId }?.exercise.orEmpty() else ""
                }
            }
            if (options.kinds.isEmpty()) EmptyState(SportIcons.Today, "Aucune adaptation disponible",
                "Le moteur conserve les étapes déjà réalisées, retirées et leurs prérequis. Reviens à la séance pour corriger une mesure ou préparer la suite.")
            if (kind in setOf(PlanEditKind.REPLACE, PlanEditKind.REMOVE)) {
                if (initialTarget != null && targetId.isBlank()) Text(
                    "L’étape demandée n’est plus modifiable. Elle reste dans l’historique pour corriger ses mesures. Choisis explicitement une étape encore à effectuer.",
                    modifier = Modifier.testTag("live-edit-target-unavailable"), style = MaterialTheme.typography.bodySmall)
                Choose("Étape à adapter", targetId,
                    (if (targetId.isBlank()) mapOf("" to "Choisir une étape encore à effectuer") else emptyMap()) + targets.associate { step -> step.id to "${original.plan.steps.indexOf(step) + 1}. ${name(step.exercise)} · ${blockLabel(step.block)} · ${step.sets - original.actual.count { r -> r.step == step.id }} série(s) restante(s)" }) {
                    if (editableDraft() && targets.any { t -> t.id == it }) {
                        targetId = it
                        clearProposal()
                        if (mode == PlanEditKind.REPLACE.name) selected = targets.find { t -> t.id == it }?.exercise.orEmpty()
                    }
                }
                target?.let { step ->
                    LiveEditStepCard("Actuellement prévu", step, vm.pack, original.plan.steps,
                        original.actual.count { it.step == step.id }) { detailsId = step.exercise }
                } ?: EmptyState(SportIcons.Today, "Aucune étape de travail à adapter",
                    "Le travail déjà réalisé ou retiré reste conservé. Tu peux choisir une autre intention.")
            }
            if (kind == PlanEditKind.REORDER) {
                val fixed = original.done + original.skipped + original.retired + original.actual.map { it.step }
                val validOrder = order.size == original.plan.steps.size && order.toSet() == original.plan.steps.map { it.id }.toSet()
                val shownOrder = if (validOrder) order else original.plan.steps.map { it.id }
                val canAdjustOrder = !busy || review == null && operation?.startsWith("Vérification") == true
                SignatureSurface(SignatureTone.CALM) {
                    Text("Un ordre qui te convient", style = MaterialTheme.typography.titleLarge)
                    Text("Déplace les étapes à venir. Les étapes déjà réalisées ou retirées restent à leur place. La vérification contrôle aussi les prérequis et les préparations.")
                }
                if (order != original.plan.steps.map { it.id }) TextButton({
                    if (editableDraft()) { manualChange(); order = original.plan.steps.map { it.id } }
                }, modifier = Modifier.testTag("live-edit-reset-order")) { Text("Rétablir l’ordre conservé") }
                shownOrder.forEachIndexed { index, id ->
                    val step = original.plan.steps.first { it.id == id }
                    Panel("${index + 1}. ${name(step.exercise)}") {
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            ExerciseSketchPreview(step.exercise, Modifier.size(64.dp, 82.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(blockLabel(step.block), style = MaterialTheme.typography.labelLarge)
                                Text(step.label(), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (id in fixed) Text("Réalisé ou retiré · position conservée", style = MaterialTheme.typography.labelLarge)
                        else FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedButton({
                                if (sourceCurrent() && !receipt.pending && canAdjustOrder && order == shownOrder) LiveEditChoices.draftOrder(original, shownOrder, id, -1, choiceClock)?.let { manualChange(); order = it }
                            }, enabled = canAdjustOrder && !sourceChanged && LiveEditChoices.draftOrder(original, shownOrder, id, -1, choiceClock) != null,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("move-up-$id")) { Text("Monter") }
                            OutlinedButton({
                                if (sourceCurrent() && !receipt.pending && canAdjustOrder && order == shownOrder) LiveEditChoices.draftOrder(original, shownOrder, id, 1, choiceClock)?.let { manualChange(); order = it }
                            }, enabled = canAdjustOrder && !sourceChanged && LiveEditChoices.draftOrder(original, shownOrder, id, 1, choiceClock) != null,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("move-down-$id")) { Text("Descendre") }
                        }
                    }
                }
            }
            if (kind in setOf(PlanEditKind.ADD, PlanEditKind.REPLACE)) {
                SectionHeader("2 · Le mouvement")
                Field("Chercher un mouvement", search, { if (editableDraft()) { search = it; draftChanged = true } }, "Nom, alias ou mouvement")
                val matches = vm.pack.exercises.filter {
                    it.id == selected || search.isBlank() ||
                        (listOf(it.fr, it.en) + it.aliases).any { alias -> searchText(alias).contains(searchText(search)) }
                }
                Choose("Nouveau mouvement", selected, matches.associate { it.id to it.fr }) { if (editableDraft()) { selected = it; clearProposal() } }
                if (matches.isEmpty()) Empty("Aucun mouvement ne correspond à cette recherche.")
                val e = vm.pack.exercises.find { it.id == selected }
                if (e != null) {
                    SignatureSurface(SignatureTone.CALM) {
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            ExerciseSketchPreview(e.id, Modifier.size(84.dp, 108.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Overline("Mouvement choisi")
                                Text(e.fr, style = MaterialTheme.typography.titleLarge)
                                Text(if (e.unilateral) "Quantités par côté" else "Quantités du mouvement", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        Text(e.technique.setup)
                        Text(e.technique.safety, style = MaterialTheme.typography.bodySmall)
                        Secondary("Voir le geste et ses repères") { detailsId = e.id }
                    }
                    if (kind == PlanEditKind.ADD) Choose("Bloc", block, mapOf(
                        Block.MAIN.name to "Travail principal", Block.CORE.name to "Tronc", Block.MOBILITY.name to "Mobilité",
                    )) { if (editableDraft()) { block = it; clearProposal() } }
                    Panel("Point de départ proposé") {
                        trace?.let {
                            Text(liveSuggestionBasis(it.basis), style = MaterialTheme.typography.titleMedium)
                            Text("Proposition du ${date(it.at)}", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (explanation.isEmpty()) Empty("Les valeurs se préparent à partir de cette séance, de tes repères et des protocoles disponibles pour ce mouvement.")
                        explanation.forEach { Text(it) }
                        missing.forEach { Empty("À renseigner : $it") }
                        if (trace != null) Text("Les champs reprennent ce point de départ et restent modifiables. La vérification utilise tes valeurs finales.",
                            style = MaterialTheme.typography.bodySmall)
                        WideButton("Proposer des valeurs", !busy) { draftChanged = true; requestProposal() }
                        Text("Une nouvelle proposition remplace les champs lorsqu’une dose peut être établie. La charge d’un autre exercice n’est jamais transférée automatiquement.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        trace?.let { t ->
                            TextButton({ showSources = !showSources }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                Text(if (showSources) "Refermer les sources" else "Sources de la proposition")
                            }
                            if (showSources) Column(Modifier.testTag("live-proposal-diagnostic"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Sources et diagnostic", style = MaterialTheme.typography.titleSmall)
                                Text("Origine : ${t.basis} · moteur ${t.engine}", style = MaterialTheme.typography.bodySmall)
                                t.sources.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                                val values = t.proposed
                                Text("Dose proposée : ${values.sets} × " + listOfNotNull(
                                    values.reps?.let { "$it répétitions" }, values.seconds?.let { HumanDuration.seconds(it.toLong(), HumanDuration.Precision.SECONDS) },
                                    values.distanceM?.let { "${number(it)} m" }).joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                                Text("Charge proposée : ${values.load?.label() ?: "à renseigner"} · repos ${HumanDuration.seconds(values.rest.toLong(), HumanDuration.Precision.SPORT_REST)}",
                                    style = MaterialTheme.typography.bodySmall)
                                values.tempo?.let { Text("Tempo proposé : $it", style = MaterialTheme.typography.bodySmall) }
                                values.rir?.let { Text("RIR proposé : $it", style = MaterialTheme.typography.bodySmall) }
                                values.paceLow?.let { Text("Allure proposée : ${pace(it)} à ${pace(values.paceHigh ?: it)}",
                                    style = MaterialTheme.typography.bodySmall) }
                            }
                        }
                    }
                    SectionHeader("3 · La dose à vérifier")
                    Text("Indique au moins une dose. Tu peux combiner répétitions, durée et distance si ta prescription l’exige ; toutes les valeurs renseignées seront vérifiées.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Field("Séries à effectuer", sets, { value -> changeDraft { sets = value } }, keyboardType = KeyboardType.Number)
                    Field("Répétitions" + if (e.unilateral) " par côté" else "", reps, { value -> changeDraft { reps = value } }, keyboardType = KeyboardType.Number)
                    Field("Durée en secondes" + if (e.unilateral) " par côté" else "", seconds, { value -> changeDraft { seconds = value } }, keyboardType = KeyboardType.Number)
                    Field("Distance en mètres", distance, { value -> changeDraft { distance = value } }, keyboardType = KeyboardType.Decimal)
                    Field("Repos en secondes", rest, { value -> changeDraft { rest = value } }, keyboardType = KeyboardType.Number)
                    if (reps.isNotBlank() || tempo.isNotBlank()) TempoFields(e.id, tempo) { value -> changeDraft { tempo = value } }
                    RirTargetField(rir) { value -> changeDraft { rir = value } }
                    if (e.type == "run") {
                        Field("Allure en minutes/km", pace, { value -> changeDraft { pace = value } }, keyboardType = KeyboardType.Decimal)
                        Field("Limite lente en minutes/km · facultative", paceHigh, { value -> changeDraft { paceHigh = value } },
                            "Vide = même allure ; par exemple 6,5", KeyboardType.Decimal)
                    }
                    SectionHeader("4 · Matériel et préparation")
                    val loaded = e.equipment.any { id -> vm.pack.equipment.any { it.id == id && it.kind != LoadKind.BODYWEIGHT } }
                    val equipment = snapshot.input(vm.pack).equipment.filter {
                        it.confirmed && it.id in e.equipment && it.kind != LoadKind.BODYWEIGHT
                    }
                    Choose("Matériel et convention de charge", loadId,
                        (if (!loaded) mapOf("body" to "Poids du corps") else emptyMap()) + equipment.associate { it.id to it.name }) {
                        if (editableDraft()) {
                            manualChange(); loadId = it; equipmentBinding = equipmentStamp(it, snapshot.input(vm.pack)).orEmpty()
                            kg = ""; band = ""; warmKg = ""
                        }
                    }
                    if (loadId.isNotBlank() && equipmentBinding != equipmentStamp(loadId, snapshot.input(vm.pack))) Text(
                        "Le matériel ou sa convention a changé. Tes valeurs restent dans le brouillon ; rechoisis le matériel puis renseigne sa charge.",
                        modifier = Modifier.testTag("live-edit-equipment-changed"), color = MaterialTheme.colorScheme.error)
                    val inventory = equipment.find { it.id == loadId }
                    if (inventory?.kind == LoadKind.BAND) Choose("Élastique confirmé", band, inventory.bands.associateWith { it }) {
                        value -> changeDraft { band = value }
                    } else if (inventory != null) EquipmentLoadField("Charge disponible", kg, inventory) { value -> changeDraft { kg = value } }
                    val canPrepare = SpecificWarmup.eligible(vm.pack, selected, reps.toIntOrNull(), rir.toIntOrNull()) && seconds.isBlank() && distance.isBlank()
                    SignatureSurface(SignatureTone.CALM) {
                        Overline("Préparer ce mouvement")
                        if (canPrepare || includeWarmup) {
                            FilterChip(includeWarmup, { changeDraft { includeWarmup = !includeWarmup } },
                                label = { Text("Ajouter un échauffement spécifique") }, modifier = Modifier.testTag("live-specific-warmup"))
                            Text("1 série de 4 répétitions faciles · tempo 2 / 1 / 2", style = MaterialTheme.typography.titleMedium)
                            Text("Le protocole de repères place cette préparation avant l’exercice. Elle reste séparée du travail et ne valide rien automatiquement.",
                                style = MaterialTheme.typography.bodySmall)
                            if (includeWarmup && inventory != null) EquipmentLoadField("Charge d’échauffement choisie", warmKg, inventory, decimal(kg)) {
                                value -> changeDraft { warmKg = value }
                            }
                            if (includeWarmup) Text("En l’ajoutant, tu confirmes pouvoir réaliser facilement ces 4 répétitions à la difficulté choisie. Sinon, choisis une variante plus accessible.",
                                style = MaterialTheme.typography.bodySmall)
                        } else Text("Le protocole court concerne 22 mouvements contrôlés : 4 à 10 répétitions et RIR cible au moins 4. Les efforts lourds, explosifs ou complexes nécessitent une préparation dédiée.",
                            style = MaterialTheme.typography.bodySmall)
                    }
                    if (loaded && equipment.isEmpty()) EmptyState(SportIcons.Edit, "Matériel à confirmer",
                        "Confirme d’abord le matériel et ses charges dans Exercices → Matériel. La vérification t’indiquera ce qui manque.")
                } else EmptyState(SportIcons.Search, "Choisis ton mouvement", "Sélectionne un exercice pour consulter son geste, ses repères et une proposition de dose.")
            }
        }
    }
    detailsId?.let { id -> vm.pack.exercises.find { it.id == id }?.let { exercise ->
        Dialog(onDismissRequest = { detailsId = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxWidth().fillMaxHeight(.94f).padding(12.dp), shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerLow) {
                ExerciseDetailScreen(exercise, "Revenir à l’adaptation") { detailsId = null }
            }
        }
    } }
    if (discard) Confirm("Abandonner l’adaptation ?", "Les choix encore en brouillon seront oubliés. Les changements déjà inscrits et les séries enregistrées restent dans la séance.",
        "Abandonner", { discard = false }, ::closeNow)
}

private fun liveEditTitle(kind: PlanEditKind): String = when (kind) {
    PlanEditKind.ADD -> "Un exercice en plus."
    PlanEditKind.REPLACE -> "Une nouvelle suite."
    PlanEditKind.REMOVE -> "Alléger la suite."
    PlanEditKind.REORDER -> "Un nouvel ordre."
}

private fun liveSuggestionBasis(basis: String): String = when (basis) {
    "current-plan" -> "La prescription de cette séance"
    "recorded-reference" -> "Un repère réellement enregistré"
    "embedded-protocol" -> "Un protocole du programme embarqué"
    "calibration-protocol" -> "Le parcours de prise de repères"
    else -> "Les repères disponibles pour ce mouvement"
}

@Composable
private fun LiveEditStepCard(title: String, step: Step, pack: Pack, related: List<Step>,
    recordedCount: Int? = null, details: () -> Unit) {
    Panel(title) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            ExerciseSketchPreview(step.exercise, Modifier.size(76.dp, 98.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(pack.exercises.find { it.id == step.exercise }?.fr ?: "Exercice conservé", style = MaterialTheme.typography.titleLarge)
                Text(blockLabel(step.block), style = MaterialTheme.typography.labelLarge)
                Text("${step.sets} × " + listOfNotNull(step.reps?.let { "$it répétitions" },
                    step.seconds?.let { HumanDuration.seconds(it.toLong(), HumanDuration.Precision.SECONDS) }, step.distanceM?.let { "${number(it)} m" }).joinToString(" · ") +
                    if (step.perSide) " par côté" else "", style = MaterialTheme.typography.titleMedium)
            }
        }
        Text("Charge : ${step.load.label()}")
        step.load.equipment?.let { id -> pack.equipment.find { it.id == id }?.let { Text("Matériel : ${it.name}") } }
        Text("Repos : ${HumanDuration.seconds(step.rest.toLong(), HumanDuration.Precision.SPORT_REST)}")
        step.tempo?.let { Text("Tempo : $it") }
        Text(step.rir?.let { "RIR cible : $it" } ?: "RIR cible : non renseigné")
        step.paceLow?.let { Text("Allure : ${pace(it)} à ${pace(step.paceHigh ?: it)}") }
        if (step.hard) Text("Effort exigeant · soumis au contrôle des contraintes", style = MaterialTheme.typography.bodySmall)
        recordedCount?.let { Text("${if (it <= 1) "$it série enregistrée" else "$it séries enregistrées"} · ${(step.sets - it).coerceAtLeast(0).let { r -> if (r <= 1) "$r prévue restante" else "$r prévues restantes" }}",
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
        if (step.dependsOn.isNotEmpty()) Text("Prérequis : " + step.dependsOn.map { id ->
            related.find { it.id == id }?.let { prerequisite -> pack.exercises.find { it.id == prerequisite.exercise }?.fr }
                ?: "préparation conservée"
        }.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
        Text(step.instruction, style = MaterialTheme.typography.bodyMedium)
        Text(step.purpose, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Secondary("Voir le geste et ses repères", details)
    }
}
