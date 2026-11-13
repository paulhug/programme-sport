package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.programmesport.*
import java.util.UUID

/** Draft only: the canonical journal is updated once, on final confirmation. */
@Composable
internal fun GoalProgramComposer(
    state: Snapshot,
    pack: Pack,
    dismiss: () -> Unit,
    busy: Boolean = false,
    failure: String? = null,
    submit: ((ProgramComposerContinuity.Submission, (String) -> Unit, () -> Unit) -> Unit)? = null,
    onCreated: (String) -> Unit = {},
    onOpenExisting: (String) -> Unit = {},
    save: (GoalProgram, List<Goal>, Map<String, Goal?>) -> Unit,
) {
    val memory: CentralNavigationMemory = androidx.lifecycle.viewmodel.compose.viewModel()
    val owner = rememberVolatileEditorOwner(memory, "program-composer")
    VolatileUiStateHost(memory.editorUiState(owner)) {
        GoalProgramComposerContent(state, pack, { memory.releaseEditor(owner); dismiss() }, busy, failure,
            submit, { id -> onCreated(id); memory.releaseEditor(owner) },
            { id -> onOpenExisting(id); memory.releaseEditor(owner) }, save)
    }
}

@Composable
private fun GoalProgramComposerContent(
    state: Snapshot, pack: Pack, dismiss: () -> Unit, busy: Boolean, failure: String?,
    submit: ((ProgramComposerContinuity.Submission, (String) -> Unit, () -> Unit) -> Unit)?,
    onCreated: (String) -> Unit, onOpenExisting: (String) -> Unit,
    save: (GoalProgram, List<Goal>, Map<String, Goal?>) -> Unit,
) {
    val continuity = rememberSaveable { ProgramComposerContinuity() }
    val id = continuity.id
    val created = continuity.created
    val submitting = continuity.pending != null || continuity.committed != null
    val locked = busy || submitting
    val completed = continuity.committed
    val currentCreated by rememberUpdatedState(onCreated)
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val lifecycleState by lifecycle.currentStateFlow.collectAsState()
    LaunchedEffect(completed?.token, lifecycleState) {
        if (completed != null && lifecycleState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) && continuity.acknowledge(completed))
            currentCreated(completed.program.id)
    }
    LaunchedEffect(failure) { failure?.let { reason -> continuity.pending?.let { continuity.fail(it, reason) } } }
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var priority by rememberSaveable { mutableStateOf("1.0") }
    var deadline by rememberSaveable { mutableStateOf("") }
    val baseline = continuity.rows.mapNotNull { it.source }
    val goals = continuity.rows.map { it.value }
    val renderedRevision = continuity.revision
    val gestures = rememberConsentSettingsGestures(continuity to renderedRevision) { continuity to continuity.revision }
    var selection by rememberSaveable { mutableStateOf(setOf<String>()) }
    var editor by rememberSaveable { mutableStateOf<String?>(null) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var batch by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var discard by rememberSaveable { mutableStateOf(false) }
    var attachmentSearch by rememberSaveable { mutableStateOf("") }
    var attachmentLimit by rememberSaveable { mutableIntStateOf(20) }
    val protocols = remember(pack) { RunningGoals.protocols(pack) }
    var protocolId by rememberSaveable { mutableStateOf(protocols.firstOrNull()?.id.orEmpty()) }

    fun replace(values: List<Goal>) {
        gestures.bind {
            if (continuity.replace(renderedRevision, values)) {
                selection = selection.intersect(values.map { it.id }.toSet())
                error = null
            }
        }()
    }
    fun open(source: Goal?): ProgramComposerContinuity.Editor? {
        var result: ProgramComposerContinuity.Editor? = null
        gestures.bind { result = continuity.open(source, renderedRevision) }()
        return result
    }
    val close = gestures.bind {
        if (!locked && editor == null && !batch) {
            if (title.isNotBlank() || description.isNotBlank() || priority != "1.0" ||
                deadline.isNotBlank() || goals.isNotEmpty()) discard = true
            else dismiss()
        }
    }
    val parsedDeadline = runCatching { GoalDates.parse(deadline) }
    val draft = GoalProgram(
        id, title.trim(), description.trim().ifBlank { null },
        defaultPriority = priority.toDoubleOrNull(), defaultDeadline = parsedDeadline.getOrNull(),
        created = created, modified = created, goalOrder = goals.map { it.id },
    )
    val attachedIds = baseline.map { it.id }.toSet()
    val attachedCount = goals.count { it.id in attachedIds }
    val attachable = state.goals.filter { goal ->
        goal.programId == null && goals.none { it.id == goal.id } &&
            searchText(goal.name).contains(searchText(attachmentSearch))
    }

    val existing = state.goalPrograms.singleOrNull { it.id == id }
    val conflicts = continuity.conflicts(state.goals)
    FormDialog("Composer un programme", close, dismissEnabled = !locked && editor == null && !batch, actions = {
        (error ?: continuity.error ?: failure)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (locked) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(if (submitting) "Enregistrement du programme et de ses objectifs…"
                else "Une autre opération est en cours. Ton brouillon reste conservé.", style = MaterialTheme.typography.bodySmall)
        } else Text("${goals.size} objectif(s) · une confirmation pour enregistrer l’ensemble",
            style = MaterialTheme.typography.bodySmall)
        if (existing != null && !submitting) {
            Text("Un programme avec cette identité existe déjà. Ce brouillon ne sera pas réenregistré.")
            Secondary("Ouvrir le programme enregistré") { onOpenExisting(existing.id) }
        }
        if (conflicts.isNotEmpty()) Text("Une source a changé. Retire-la du brouillon puis rattache sa version actuelle pour la relire.", color = MaterialTheme.colorScheme.error)
        WideButton("Créer le programme et ses objectifs", !locked && editor == null && !batch && existing == null && conflicts.isEmpty(), onClick = gestures.bind {
            try {
                val program = draft.copy(title = title.trim(), description = description.trim().ifBlank { null },
                    defaultPriority = priority.toDoubleOrNull(), defaultDeadline = GoalDates.parse(deadline),
                    goalOrder = continuity.rows.map { it.value.id }, modified = System.currentTimeMillis())
                require(GoalPrograms.valid(program)) { "Vérifie le titre et les valeurs communes." }
                require(goals.isNotEmpty()) { "Ajoute au moins un objectif." }
                val ticket = continuity.begin(program, state.goals, renderedRevision)
                if (ticket != null) {
                    if (submit != null) submit(ticket, { continuity.fail(ticket, it) }, { continuity.complete(ticket) })
                    else save(ticket.program, ticket.goals, ticket.expected)
                }
            } catch (e: IllegalArgumentException) {
                val reason = e.message ?: "Vérifie les valeurs."
                continuity.pending?.let { continuity.fail(it, reason) }
                error = reason
            }
        })
    }) {
        if (locked) {
            Text("Valeurs confirmées · ${draft.title}", style = MaterialTheme.typography.titleLarge)
            goals.forEach { Text(it.name); ProgramDraftGoalFacts(it, pack, draft, parsedDeadline.isFailure) }
        } else {
        SignatureSurface(SignatureTone.WARM, Modifier.testTag("program-composer-v2")) {
            Overline("Ton prochain cap · brouillon")
            Text(title.trim().ifBlank { "Plusieurs objectifs. Une direction." }, style = MaterialTheme.typography.headlineLarge)
            Text("${goals.size} objectifs choisis", style = MaterialTheme.typography.titleLarge)
            Text("${goals.size - attachedCount} à créer · $attachedCount à rattacher")
            Text("Définis le cap, rassemble tes objectifs puis vérifie leurs valeurs. Le programme sera enregistré avec ta confirmation.",
                style = MaterialTheme.typography.bodyMedium)
        }

        SectionHeader("1 · Le cap")
        Field("Titre du programme", title, { title = it; error = null }, "Ex. : retrouver mon aisance en course")
        Field("Description facultative", description, { description = it; error = null },
            "Ce qui compte pour toi, les étapes et les contraintes", singleLine = false, maxLines = 8)
        SignatureSurface(SignatureTone.CALM) {
            Overline("Valeurs communes")
            Text("Un cadre pour tes objectifs", style = MaterialTheme.typography.titleLarge)
            Choose("Priorité commune", priority, priorityChoices) { priority = it; error = null }
            ProgramDateField("Échéance commune facultative", deadline, { deadline = it; error = null })
            Text("Chaque objectif peut suivre ce cadre ou conserver ses propres valeurs. La priorité et l’échéance effectivement utilisées figurent dans la revue ci-dessous.",
                style = MaterialTheme.typography.bodySmall)
        }

        SectionHeader("2 · Les objectifs")
        Panel("Créer pour ce programme") {
            Text("Choisis ce que tu veux suivre. Les cibles restent distinctes de tes performances enregistrées.",
                style = MaterialTheme.typography.bodyMedium)
            Secondary("Sport ou compétence libre") { if (open(null) != null) { editingId = null; editor = "custom" } }
            Secondary("Performance sur un exercice") { if (open(null) != null) { editingId = null; editor = "exercise" } }
            Secondary("Qualité physique") { if (open(null) != null) { editingId = null; editor = "general" } }
        }
        if (protocols.isNotEmpty()) Panel("Course et épreuves") {
            Choose("Épreuve de course", protocolId, protocols.associate { it.id to it.name }) { protocolId = it }
            Secondary("Objectif pour cette épreuve") { if (open(null) != null) { editingId = null; editor = "running" } }
            Secondary("Course sur une distance libre") { if (open(null) != null) { editingId = null; editor = "running-custom" } }
            Text("Distance, temps ou navettes : ces formulaires utilisent les objectifs de course du moteur. Définir une cible ne crée aucun résultat de test.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Panel("Rattacher un objectif enregistré") {
            Field("Rechercher un objectif à rattacher", attachmentSearch, { attachmentSearch = it; attachmentLimit = 20 },
                "Nom de l’objectif")
            Text("${attachable.size} objectif(s) disponible(s)", style = MaterialTheme.typography.labelLarge)
            if (attachable.isEmpty()) Empty(if (attachmentSearch.isBlank())
                "Les objectifs déjà rattachés à un programme ne figurent pas dans cette liste."
                else "Aucun objectif disponible ne correspond à cette recherche.")
            attachable.take(attachmentLimit).forEach { goal ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(programDraftTarget(goal, pack), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Secondary("Rattacher · ${goal.name}") {
                        gestures.bind { continuity.attach(goal) }()
                    }
                }
            }
            if (attachmentLimit < attachable.size) Secondary("Voir les objectifs suivants · ${attachable.size - attachmentLimit} restants") {
                attachmentLimit += 20
            }
        }

        SectionHeader("3 · Ordre et valeurs à confirmer")
        if (goals.isEmpty()) EmptyState(SportIcons.Goals, "Le programme prend forme ici",
            "Crée un objectif ou rattache un objectif existant. Tu pourras ensuite modifier l’ordre et les valeurs communes.")
        else {
            Secondary("Sélectionner tous les objectifs", gestures.bind { selection = goals.map { it.id }.toSet() })
            if (selection.isNotEmpty()) SignatureSurface(SignatureTone.CALM) {
                Text("${selection.size} objectifs sélectionnés", style = MaterialTheme.typography.titleMedium)
                Secondary("Valeurs communes pour ${selection.size} objectif(s)") {
                    replace(goals.map { if (it.id in selection) it.copy(inheritProgramPriority = true, inheritProgramDeadline = true) else it })
                }
                Secondary("Exceptions pour ${selection.size} objectif(s)", gestures.bind { batch = true })
                Secondary("Retirer la sélection du brouillon") { replace(goals.filterNot { it.id in selection }) }
                Secondary("Annuler la sélection", gestures.bind { selection = emptySet() })
            }
        }
        goals.forEachIndexed { index, goal ->
            Panel("${index + 1}. ${goal.name}") {
                val previous = baseline.find { it.id == goal.id }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(goal.id in selection,
                        gestures.repeated<Boolean> { checked -> selection = if (checked) selection + goal.id else selection - goal.id },
                        Modifier.semantics { contentDescription = "Sélectionner · ${goal.name}" })
                    Text(if (previous == null) "Objectif à créer" else "Objectif enregistré · à rattacher",
                        Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                }
                if (goal.id in conflicts) Text("Source modifiée ou retirée depuis le rattachement. Les valeurs affichées restent celles que tu as relues.", color = MaterialTheme.colorScheme.error)
                if (previous != null) {
                    Overline("Avant le rattachement")
                    if (previous.name != goal.name) Text(previous.name, style = MaterialTheme.typography.titleMedium)
                    ProgramDraftGoalFacts(previous, pack)
                    HorizontalDivider()
                    Overline("Dans ce programme")
                }
                ProgramDraftGoalFacts(goal, pack, draft, parsedDeadline.isFailure)
                if (com.programmesport.chemin.c6.AmbitionAdoption.isAmbition(goal)) CompositeProgramAxes2027(goal, state, pack,
                    programs = state.goalPrograms.filterNot { it.id == draft.id } + draft, draft = true)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton({ if (open(goal) != null) { editingId = goal.id; editor = "edit" } },
                        Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Modifier · ${goal.name}" }) { Text("Modifier") }
                    if (index > 0) OutlinedButton({ replace(goals.toMutableList().apply { add(index - 1, removeAt(index)) }) },
                        Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Monter · ${goal.name}" }) { Text("Monter") }
                    if (index < goals.lastIndex) OutlinedButton({ replace(goals.toMutableList().apply { add(index + 1, removeAt(index)) }) },
                        Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Descendre · ${goal.name}" }) { Text("Descendre") }
                    TextButton({ replace(goals.filterNot { it.id == goal.id }) },
                        Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Retirer · ${goal.name}" }) { Text("Retirer") }
                }
            }
        }
        if (goals.isNotEmpty()) SignatureSurface(SignatureTone.CALM) {
            Overline("Ta confirmation")
            Text(title.trim().ifBlank { "Le titre reste à renseigner" }, style = MaterialTheme.typography.titleLarge)
            draft.description?.let { Text(it) }
            Text("Priorité commune : ${ProgrammingPriority.from(draft.defaultPriority ?: 1.0).label}")
            Text("Échéance commune : " + when {
                parsedDeadline.isFailure -> "à vérifier"
                draft.defaultDeadline != null -> GoalDates.display(draft.defaultDeadline!!)
                else -> "aucune date choisie"
            })
            Text("L’ordre et les valeurs ci-dessus seront enregistrés ensemble. Les objectifs déjà enregistrés gardent leurs repères ; le rattachement ne valide aucune performance.",
                style = MaterialTheme.typography.bodyMedium)
        }
        }
    }
    val old = goals.find { it.id == editingId }
    val lease = continuity.editor
    val closeEditor: () -> Unit = { if (continuity.cancel(lease)) editor = null }
    val accept: (Goal) -> Unit = { goal ->
        if (continuity.accept(lease, goal, old == null && editor == "custom")) editor = null
    }

    CompositionLocalProvider(LocalGoalEditorPrograms provides (state.goalPrograms.filterNot { it.id == draft.id } + draft)) {
    when (editor) {
        "exercise" -> ExerciseGoalForm(null, pack, pack.equipment, closeEditor, accept)
        "general" -> GeneralGoalForm(null, pack, closeEditor, accept)
        "custom" -> FreeGoalForm(null, closeEditor, accept)
        "running" -> protocols.find { it.id == protocolId }?.let { RunningGoalForm(null, it, closeEditor, accept) }
        "running-custom" -> CustomRunningGoalForm(pack, closeEditor, accept)
        "edit" -> if (old != null) {
            if (com.programmesport.chemin.c6.AmbitionAdoption.isAmbition(old)) AmbitionProgramMetadataForm(old, closeEditor, save = accept)
            else if (old.metric.startsWith("custom_")) FreeGoalForm(old, closeEditor, accept)
            else GoalForm(old, pack, closeEditor, accept)
        }
    }
    }
    if (batch) GoalBatchDialog(draft, goals, selection, { batch = false }) { replace(it); batch = false }
    if (discard) Confirm("Abandonner le brouillon ?",
        "Le titre, la description, les valeurs communes, l’ordre et les ajouts non confirmés seront abandonnés. Les objectifs déjà enregistrés restent conservés.",
        "Abandonner", { discard = false }, dismiss)
}

private fun programDraftTarget(goal: Goal, pack: Pack): String {
    if (com.programmesport.chemin.c6.AmbitionAdoption.isAmbition(goal))
        return "Ambition confirmée · une source conservée avec toutes ses cibles exprimées"
    val target = goal.target ?: return "Cible qualitative · sans valeur imposée"
    val protocol = RunningGoals.protocol(pack, goal)
    return "Cible : " + if (protocol != null) runningGoalValue(protocol, target) else "${number(target)} ${goal.unit}".trim()
}

/** Show resolved values and their origin separately, including partial inheritance. */
@Composable
private fun ProgramDraftGoalFacts(goal: Goal, pack: Pack, program: GoalProgram? = null, invalidDeadline: Boolean = false) {
    val resolved = program?.let { GoalPrograms.resolve(it, goal) }
    val exercise = goal.exerciseTarget?.exercise?.let { id -> pack.exercises.find { it.id == id } }
    if (exercise != null) Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        ExerciseSketchPreview(exercise.id, Modifier.size(76.dp, 96.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(exercise.fr, style = MaterialTheme.typography.titleMedium)
            Text(programDraftTarget(goal, pack), style = MaterialTheme.typography.bodyLarge)
            Text(if (goal.exerciseTarget!!.perSide) "Performance par côté" else "Performance du mouvement",
                style = MaterialTheme.typography.bodySmall)
        }
    } else Text(programDraftTarget(goal, pack), style = MaterialTheme.typography.bodyLarge)
    if (com.programmesport.chemin.c6.AmbitionAdoption.isAmbition(goal)) {
        Text("Le rattachement conserve cette ambition, ses choix de pratique et son chemin relu. Il ne crée ni seconde ambition ni séance.", style = MaterialTheme.typography.bodySmall)
    }
    Text("Statut : ${goalLabel(goal.status)}", style = MaterialTheme.typography.bodyMedium)
    goal.lowerIsBetter?.let { Text(if (it) "Une valeur plus faible est meilleure" else "Une valeur plus élevée est meilleure",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    val priority = resolved?.priority ?: goal.priority
    Text("Priorité : ${ProgrammingPriority.from(priority).label}" +
        if (resolved == null) "" else if (resolved.priorityInherited) " · commune" else " · individuelle")
    val due = resolved?.deadline ?: if (resolved == null) goal.deadline else null
    Text("Échéance : " + when {
        resolved?.deadlineInherited == true && invalidDeadline -> "à vérifier"
        due != null -> GoalDates.display(due)
        else -> "aucune date choisie"
    } + if (resolved == null) "" else if (resolved.deadlineInherited) " · commune" else " · individuelle")
    goal.exerciseTarget?.let { spec ->
        Text("Conditions : ${spec.measure.label} · ${spec.load.label()}" +
            (spec.reps?.let { " · $it répétitions" } ?: "") +
            (spec.windowSeconds?.let { " · fenêtre $it s" } ?: ""), style = MaterialTheme.typography.bodySmall)
        spec.load.equipment?.let { id -> pack.equipment.find { it.id == id }?.let {
            Text("Matériel de référence : ${it.name}", style = MaterialTheme.typography.bodySmall)
        } }
    }
    goal.baseline?.let { value -> Text("Repère conservé : ${number(value)} ${goal.unit}" +
        (goal.baselineAt?.let { " · ${date(it)}" } ?: ""), style = MaterialTheme.typography.bodySmall) }
    goal.notes?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
}

@Composable
private fun FreeGoalForm(old: Goal?, dismiss: () -> Unit, save: (Goal) -> Unit) {
    val draftId = rememberSaveable { old?.id ?: UUID.randomUUID().toString() }
    val draftCreated = rememberSaveable { old?.created ?: System.currentTimeMillis() }
    var name by rememberSaveable { mutableStateOf(old?.name ?: "") }
    var target by rememberSaveable { mutableStateOf(old?.target?.toString() ?: "") }
    var unit by rememberSaveable { mutableStateOf(old?.unit ?: "") }
    var lower by rememberSaveable { mutableStateOf(old?.lowerIsBetter ?: false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var discard by rememberSaveable { mutableStateOf(false) }
    val close = {
        if (name != (old?.name ?: "") || target != (old?.target?.toString() ?: "") ||
            unit != (old?.unit ?: "") || lower != (old?.lowerIsBetter ?: false)) discard = true
        else dismiss()
    }
    FormDialog("Sport ou compétence libre", close, actions = {
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        WideButton(if (old == null) "Ajouter au brouillon" else "Mettre à jour le brouillon") {
            val value = target.replace(',', '.').toDoubleOrNull()
            if (name.isBlank() || target.isNotBlank() && (value == null || !value.isFinite() || value <= 0 || unit.isBlank())) { // V1.1 : une cible nulle n'est pas une cible
                error = "Indique un nom et, pour une cible chiffrée, une valeur positive et son unité."
            } else {
                val now = System.currentTimeMillis()
                val goal = old ?: Goal(draftId, name.trim(), null, "custom_progress", null, "", 1.0, null, GoalStatus.ACTIVE, draftCreated, now)
                save(goal.copy(name = name.trim(), target = value, unit = unit.trim(), lowerIsBetter = lower, modified = now))
            }
        }
    }) {
        SignatureSurface(SignatureTone.CALM) {
            Overline("Une intention personnelle")
            Text(name.trim().ifBlank { "Ce que tu veux développer" }, style = MaterialTheme.typography.headlineSmall)
            Text("Une activité, un sport ou une compétence. Définis ton propre repère, ou conserve une intention qualitative.")
        }
        SectionHeader("Ton objectif")
        Field("Sport, activité ou compétence", name, { name = it; error = null })
        Field("Cible facultative", target, { target = it; error = null }, keyboardType = KeyboardType.Decimal)
        Field("Unité libre", unit, { unit = it; error = null }, "Ex. : répétitions, minutes, sorties")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(lower, { lower = it })
            Text("Une valeur plus faible est meilleure", Modifier.weight(1f))
        }
        Empty("Sans cible, l’objectif reste qualitatif. Aucune performance ni prescription spécifique n’est inventée.")
    }
    if (discard) Confirm("Abandonner cet objectif ?", "Les valeurs non ajoutées au brouillon seront abandonnées.",
        "Abandonner", { discard = false }, dismiss)
}

/** A composite ambition has no single numeric unit or direction. Edit its place, not a fake measure. */
@Composable
internal fun AmbitionProgramMetadataForm(old: Goal, dismiss: () -> Unit,
    draftOnly: Boolean = true, save: (Goal) -> Unit) {
    val metadata = rememberGoalInheritedMetadata(old)
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var discard by rememberSaveable { mutableStateOf(false) }
    val close = { if (metadata.changed) discard = true else dismiss() }
    FormDialog(if (old.programId == null) "Réglages de l’ambition" else "Réglages de l’ambition dans ce programme", close, actions = {
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        WideButton(if (draftOnly) "Appliquer au brouillon" else "Enregistrer les réglages de l’ambition") {
            try { save(metadata.apply(old.copy(modified = System.currentTimeMillis()))) }
            catch (e: IllegalArgumentException) { error = e.message ?: "Vérifie la priorité et l’échéance." }
            catch (_: java.time.DateTimeException) { error = "Vérifie l’échéance." }
        }
    }) {
        Text(old.name, style = MaterialTheme.typography.titleLarge)
        Text("Cette ambition conserve toutes ses cibles et ses choix de pratique. Ici, tu règles seulement sa priorité et son échéance ; aucune mesure unique n’est demandée.")
        GoalInheritedMetadataNotice(metadata)
        Choose("Priorité", metadata.priority, priorityChoices) { metadata.choosePriority(it); error = null }
        Field("Échéance facultative", metadata.deadline, { metadata.editDeadline(it); error = null }, "JJ/MM/AAAA")
        Text(if (draftOnly) "Les réglages restent dans le brouillon jusqu’à la confirmation du programme."
            else "Seuls ces réglages seront enregistrés. Les cibles, les séances et les performances restent conservées.", style = MaterialTheme.typography.bodySmall)
    }
    if (discard) Confirm("Abandonner ces réglages ?", if (draftOnly) "L’ambition et le programme restent dans le brouillon avec leurs réglages précédents."
        else "Les réglages non enregistrés seront abandonnés. L’ambition garde ses valeurs enregistrées.",
        "Abandonner", { discard = false }, dismiss)
}
