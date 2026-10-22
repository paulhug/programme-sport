package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import com.programmesport.*

@Composable
internal fun WorkoutStudioLibrary(vm: AppModel, state: Snapshot, busy: Boolean,
    open: (WorkoutDraft) -> Unit, deleted: (String) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var page by rememberSaveable { mutableStateOf(0) }
    var removal by remember { mutableStateOf<Pair<WorkoutTemplate, String>?>(null) }
    var undo by remember { mutableStateOf<Pair<WorkoutTemplate, String>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    Secondary(if (expanded) "Fermer la bibliothèque de modèles" else "Ouvrir la bibliothèque de modèles") { expanded = !expanded }
    if (!expanded) return
    val templates = remember(state.entries, query) {
        state.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE)
            .filter { ContentSearch.matches(query, listOf(it.name, it.id)) }
            .sortedWith(compareBy<WorkoutTemplate> { it.name.lowercase(java.util.Locale.ROOT) }.thenBy { it.id })
    }
    Field("Rechercher mes modèles", query, { query = it.take(200); page = 0 })
    val lastPage = ((templates.size - 1).coerceAtLeast(0)) / 10
    val currentPage = page.coerceAtMost(lastPage)
    Text("${templates.size} modèles · page ${currentPage + 1} sur ${lastPage + 1}")
    templates.drop(currentPage * 10).take(10).forEach { t ->
        val revision = state.entries.first { it.kind == WorkoutStudio.TEMPLATE && it.entity == t.id }.id
        FeatureTile(t.name, "${t.steps.size} exercices · repère ${t.id.takeLast(6)}") {
            if (!busy) open(WorkoutDraft(templateId = t.id, templateRevision = revision,
                name = t.name, calibration = t.calibration, steps = t.steps, blocks = t.blocks, guided = t.guided))
        }
        TextButton({ removal = t to revision }, enabled = !busy,
            modifier = Modifier.testTag("studio-delete-${t.id}")) { Text("Supprimer le modèle ${t.name}") }
    }
    if (currentPage > 0) Secondary("Modèles précédents") { page = currentPage - 1 }
    if (currentPage < lastPage) Secondary("Modèles suivants") { page = currentPage + 1 }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    undo?.let { (template, revision) ->
        Text("Modèle supprimé. Les activités réalisées et le contenu du brouillon sont conservés.")
        Secondary("Annuler la suppression du modèle") {
            if (!busy) vm.restoreWorkoutTemplate(template, revision, { error = it }) { undo = null; error = null }
        }
    }
    removal?.let { (template, revision) ->
        Confirm("Supprimer ce modèle ?", "${template.name} · repère ${template.id.takeLast(6)}. Les séances réalisées restent dans le journal. Le brouillon ouvert garde ses exercices comme copie indépendante.",
            "Supprimer le modèle", { removal = null }) {
            if (!busy) vm.deleteWorkoutTemplate(template.id, revision, { error = it; removal = null }) {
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
    SectionHeader("Blocs et supersets")
    Text("Choisissez les exercices avec « Grouper ». Un superset alterne les exercices à chaque passage. Il reste optionnel : choisissez du matériel proche et disponible.")
    blocks.forEach { b ->
        Text("${b.name} · ${if (b.mode == WorkoutBlockMode.SUPERSET) "Superset" else "Bloc successif"} · ${b.steps.size} exercices")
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
    if (selected.isNotEmpty()) {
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
                require(chosen.size == selected.size && chosen.isNotEmpty()) { "Choisissez les exercices du bloc." }
                require(blocks.filterNot { it.id == editing }.none { b -> b.steps.any { it in selected } }) {
                    "Dissociez d’abord le bloc existant."
                }
                val superset = mode == WorkoutBlockMode.SUPERSET.name
                val n = if (superset) requireNotNull(rounds.toIntOrNull()) else 1
                require(n in 1..20) { "Choisissez de 1 à 20 passages." }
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
            } catch (e: Exception) { error = e.message ?: "Vérifiez les paramètres du bloc." }
        }
        Secondary("Annuler la composition du bloc") { select(emptyList()); editing = null; error = null }
    }
}
