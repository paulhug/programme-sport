package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import com.programmesport.*

/** Same revision-checked repository commands as the model list, available in its detail. */
@Composable internal fun WorkoutTemplateRemoval(vm: AppModel,state: Snapshot,id: String?,busy: Boolean,deleted: (String)->Unit) {
    // Confirm the object and revision actually shown when deletion was requested.
    // A refresh must not silently replace that choice with a newer model.
    var removal by remember(id) { mutableStateOf<Pair<WorkoutTemplate,String>?>(null) }
    var undo by remember { mutableStateOf<Pair<WorkoutTemplate,String>?>(null) }
    LaunchedEffect(undo) { if (undo != null) { kotlinx.coroutines.delay(8_000); undo = null } }
    var error by remember(id) { mutableStateOf<String?>(null) }
    val template=state.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).firstOrNull { it.id==id }
    val revision=state.entries.firstOrNull { it.kind==WorkoutStudio.TEMPLATE && it.entity==id }?.id
    if(template!=null && revision!=null) {
        TextButton({removal=template to revision;error=null},enabled=!busy,modifier=Modifier.testTag("studio-detail-delete")) {Text("Supprimer ce modèle enregistré")}
    }
    removal?.let { (chosen, expectedRevision) ->
        Confirm("Supprimer ce modèle ?","${chosen.name}. Le modèle est retiré. Les séances réalisées et ton brouillon restent conservés.",
            "Supprimer le modèle",{removal=null},busy=busy) {
            vm.deleteWorkoutTemplate(chosen.id,expectedRevision,{error=it;removal=null}) { receipt ->
                undo=chosen to receipt;removal=null;deleted(chosen.id)
            }
        }
    }
    undo?.let { (removed,receipt) ->
        Text("Modèle supprimé ; ton brouillon reste une copie indépendante.")
        TextButton({vm.restoreWorkoutTemplate(removed,receipt,{error=it}) {undo=null;error=null}},enabled=!busy) {Text("Annuler la suppression du modèle")}
    }
    error?.let {Text(it,color=MaterialTheme.colorScheme.error)}
}

/**
 * Les modèles conservés, dans leur propre lieu du Studio : recherche, pages de dix, ouverture (qui remplace le brouillon
 * après confirmation), suppression confirmée et annulable. Le modèle ouvert dans l'atelier est marqué.
 */
@Composable
internal fun WorkoutStudioLibrary(vm: AppModel, state: Snapshot, busy: Boolean, currentId: String?,
    open: (WorkoutDraft) -> Unit, deleted: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var page by rememberSaveable { mutableStateOf(0) }
    var removal by remember { mutableStateOf<Pair<WorkoutTemplate, String>?>(null) }
    var undo by remember { mutableStateOf<Pair<WorkoutTemplate, String>?>(null) }
    LaunchedEffect(undo) { if (undo != null) { kotlinx.coroutines.delay(8_000); undo = null } }
    var error by remember { mutableStateOf<String?>(null) }
    val templates = remember(state.entries, query) {
        state.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE)
            .filter { ContentSearch.matches(query, listOf(it.name, it.id)) }
            .sortedWith(compareBy<WorkoutTemplate> { it.name.lowercase(java.util.Locale.ROOT) }.thenBy { it.id })
    }
    undo?.let { (template, revision) ->
        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.inverseSurface, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Modèle supprimé. Les activités réalisées et le contenu du brouillon sont conservés.", color = MaterialTheme.colorScheme.inverseOnSurface,
                    style = MaterialTheme.typography.bodyMedium)
                TextButton({ vm.restoreWorkoutTemplate(template, revision, { error = it }) { undo = null; error = null } }, Modifier.heightIn(min = 48.dp), enabled = !busy) {
                    Text("Annuler la suppression du modèle", color = MaterialTheme.colorScheme.inversePrimary)
                }
            }
        }
    }
    Field("Rechercher mes modèles", query, { query = it.take(200); page = 0 })
    val lastPage = ((templates.size - 1).coerceAtLeast(0)) / 10
    val currentPage = page.coerceAtMost(lastPage)
    Text("${templates.size} ${if (templates.size == 1) "modèle" else "modèles"} · page ${currentPage + 1} sur ${lastPage + 1}", style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (templates.isEmpty()) Text(if (query.isBlank()) "Aucun modèle pour l'instant. Compose une séance puis « Enregistrer mon modèle »."
        else "Aucun modèle ne correspond à cette recherche.", style = MaterialTheme.typography.bodyMedium)
    templates.drop(currentPage * 10).take(10).forEach { t ->
        val revision = state.entries.first { it.kind == WorkoutStudio.TEMPLATE && it.entity == t.id }.id
        val moves = t.steps.count { it.exercise != WorkoutStudio.GUIDED_ANCHOR }
        val detail = listOfNotNull(
            moves.takeIf { it > 0 }?.let { if (it > 1) "$it mouvements" else "1 mouvement" },
            t.guided.size.takeIf { it > 0 }?.let { if (it > 1) "$it phases guidées" else "1 phase guidée" },
            t.blocks.size.takeIf { it > 0 }?.let { if (it > 1) "$it blocs" else "1 bloc" },
        ).ifEmpty { listOf("${t.steps.size} exercices") }.joinToString(" · ") + " · repère ${t.id.takeLast(6)}"
        val current = t.id == currentId
        Surface(shape = RoundedCornerShape(22.dp), color = if (current) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth().testTag("studio-template-${t.id}")) {
            Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(t.name, style = MaterialTheme.typography.titleMedium)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (current) Text("Ouvert dans l’atelier", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                ActionPair(start = {
                    // The same model may have a newer revision than the independent open draft.
                    // Reuse the existing replacement confirmation instead of hiding its reread path.
                    TextButton({
                        if (!busy) open(WorkoutDraft(templateId = t.id, templateRevision = revision,
                            name = t.name, calibration = t.calibration, steps = t.steps, blocks = t.blocks, guided = t.guided))
                    }, Modifier.heightIn(min = 48.dp).testTag("studio-open-${t.id}"), enabled = !busy) {
                        Text(if (current) "Relire le modèle enregistré" else "Ouvrir dans l’atelier")
                    }
                }, end = {
                    TextButton({ removal = t to revision; error = null }, enabled = !busy,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("studio-delete-${t.id}")
                        .semantics { contentDescription = "Supprimer le modèle ${t.name}" }) { Text("Supprimer") }
                })
            }
        }
    }
    ActionPair(start = {
        if (currentPage > 0) OutlinedButton({ page = currentPage - 1 }, Modifier.heightIn(min = 48.dp)) { Text("Modèles précédents") }
    }, end = {
        if (currentPage < lastPage) OutlinedButton({ page = currentPage + 1 }, Modifier.heightIn(min = 48.dp)) { Text("Modèles suivants") }
    })
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    removal?.let { (template, revision) ->
        Confirm("Supprimer ce modèle ?", "${template.name} · repère ${template.id.takeLast(6)}. Les séances réalisées restent dans le journal. Le brouillon ouvert garde ses exercices comme copie indépendante.",
            "Supprimer le modèle", { removal = null }, busy = busy) {
            vm.deleteWorkoutTemplate(template.id, revision, { error = it; removal = null }) {
                undo = template to it; removal = null; deleted(template.id)
            }
        }
    }
}

@Composable
internal fun WorkoutStudioBlocks(steps: List<Step>, blocks: List<WorkoutBlock>, selected: List<String>,
    busy: Boolean, change: (List<Step>, List<WorkoutBlock>) -> Unit, select: (List<String>) -> Unit) {
    var name by rememberSaveable { mutableStateOf("Mon bloc") }
    var mode by rememberSaveable { mutableStateOf(WorkoutBlockMode.SEQUENTIAL.name) }
    var rounds by rememberSaveable { mutableStateOf("2") }
    var between by rememberSaveable { mutableStateOf("0") }
    var after by rememberSaveable { mutableStateOf("60") }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    StudioSection("Blocs et supersets", "Choisis les exercices avec « Grouper ». Un superset alterne les exercices à chaque passage. Il reste optionnel : choisis du matériel proche et disponible.") {}
    blocks.forEach { b ->
        StudioPanel("${b.name} · ${if (b.mode == WorkoutBlockMode.SUPERSET) "Superset" else "Bloc successif"} · ${b.steps.size} exercices", SportIcons.Programs) {
        if (b.mode == WorkoutBlockMode.SUPERSET) Text("Repos : ${b.betweenSeconds} s entre exercices, ${b.afterSeconds} s après chaque passage.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Secondary("Modifier le bloc ${b.name}") {
            if (!busy) {
                editing = b.id; name = b.name; mode = b.mode.name; between = b.betweenSeconds.toString()
                after = b.afterSeconds.toString(); rounds = steps.first { it.id == b.steps.first() }.sets.toString()
                select(b.steps)
            }
        }
        Secondary("Dissocier le bloc ${b.name}") {
            if (!busy) {
                change(steps, blocks.filterNot { it.id == b.id })
                if (editing == b.id) { editing = null; select(emptyList()) }
            }
        }
        }
    }
    if (selected.isNotEmpty()) StudioPanel(if (editing == null) "Nouveau bloc" else "Modifier le bloc", SportIcons.Edit, "studio-block-composer") {
        Text("${selected.size} exercices choisis ; ils seront rassemblés à la place du premier.")
        Field("Nom du bloc", name, { name = it.take(80) })
        Choose("Enchaînement du bloc", mode, mapOf(
            WorkoutBlockMode.SEQUENTIAL.name to "Toutes les séries de chaque exercice",
            WorkoutBlockMode.SUPERSET.name to "Alterner les exercices à chaque passage",
        )) { mode = it }
        if (mode == WorkoutBlockMode.SUPERSET.name) {
            Field("Passages du superset", rounds, { rounds = it }, keyboardType = KeyboardType.Number)
            Field("Repos entre exercices du superset (secondes)", between, { between = it }, keyboardType = KeyboardType.Number)
            Field("Repos après chaque passage (secondes)", after, { after = it }, keyboardType = KeyboardType.Number)
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        WideButton(if (editing == null) "Créer ce bloc" else "Enregistrer ce bloc", !busy) {
            try {
                val chosen = steps.filter { it.id in selected }
                require(chosen.size == selected.size && chosen.isNotEmpty()) { "Choisis les exercices du bloc." }
                require(blocks.filterNot { it.id == editing }.none { b -> b.steps.any { it in selected } }) {
                    "Dissocie d'abord le bloc existant."
                }
                val superset = mode == WorkoutBlockMode.SUPERSET.name
                val n = if (superset) requireNotNull(rounds.toIntOrNull()) else 1
                require(n in 1..20) { "Choisis de 1 à 20 passages." }
                val b = WorkoutBlock(editing ?: java.util.UUID.randomUUID().toString(), name.trim(), chosen.map { it.id },
                    WorkoutBlockMode.valueOf(mode), if (superset) between.toInt() else 0, if (superset) after.toInt() else 0)
                val members = chosen.map { if (superset) it.copy(sets = n) else it }
                val reordered = steps.flatMap { s ->
                    if (s.id == chosen.first().id) members else if (s.id in selected) emptyList() else listOf(s)
                }
                val next = blocks.filterNot { it.id == editing } + b
                require(WorkoutStudio.blocksValid(reordered, next)) {
                    "Un superset réunit 2 à 6 exercices de la même partie de séance. Repos : 0 à 3 600 secondes ; maximum 190 étapes après répétition."
                }
                change(reordered, next); select(emptyList()); editing = null; error = null
            } catch (e: Exception) { error = e.message ?: "Vérifie les paramètres du bloc." }
        }
        Secondary("Annuler la composition du bloc") { select(emptyList()); editing = null; error = null }
    }
}
