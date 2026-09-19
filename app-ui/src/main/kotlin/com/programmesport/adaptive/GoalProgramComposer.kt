package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.programmesport.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import java.util.UUID

/** Draft only: the canonical journal is updated once, on final confirmation. */
@Composable
internal fun GoalProgramComposer(state: Snapshot, pack: Pack, dismiss: () -> Unit,
    save: (GoalProgram, List<Goal>, Map<String, Goal?>) -> Unit) {
    val id = rememberSaveable { UUID.randomUUID().toString() }
    val created = rememberSaveable { System.currentTimeMillis() }
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var priority by rememberSaveable { mutableStateOf("1.0") }
    var deadline by rememberSaveable { mutableStateOf("") }
    var encoded by rememberSaveable { mutableStateOf("[]") }
    var baselineEncoded by rememberSaveable { mutableStateOf("[]") }
    val baseline = remember(baselineEncoded) { Codec.json.decodeFromString<List<Goal>>(baselineEncoded) }
    val goals = remember(encoded) { Codec.json.decodeFromString<List<Goal>>(encoded) }
    fun replace(values: List<Goal>) { encoded = Codec.json.encodeToString(values) }
    var selection by rememberSaveable { mutableStateOf(setOf<String>()) }
    var editor by rememberSaveable { mutableStateOf<String?>(null) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var batch by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var discard by rememberSaveable { mutableStateOf(false) }
    val close = { if (title.isNotBlank() || goals.isNotEmpty()) discard = true else dismiss() }
    FormDialog("Composer un programme", close, actions = {
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Text("${goals.size} objectif(s) · brouillon")
        WideButton("Créer le programme et ses objectifs") {
            try {
                val program = GoalProgram(id, title.trim(), description.trim().ifBlank { null },
                    defaultPriority = priority.toDoubleOrNull(), defaultDeadline = GoalDates.parse(deadline),
                    created = created, modified = System.currentTimeMillis(), goalOrder = goals.map { it.id })
                require(GoalPrograms.valid(program)) { "Vérifiez le titre et les valeurs communes." }
                require(goals.isNotEmpty()) { "Ajoutez au moins un objectif." }
                val current = state.goals.associateBy { it.id }
                require(goals.none { current[it.id]?.programId?.let { p -> p != id } == true }) {
                    "Un objectif appartient maintenant à un autre programme. Retirez-le du brouillon."
                }
                save(program, goals, goals.associate { goal -> goal.id to baseline.find { it.id==goal.id } })
            } catch (e: IllegalArgumentException) { error = e.message ?: "Vérifiez les valeurs." }
        }
    }) {
        Field("Titre du programme", title, { title = it })
        Field("Description facultative", description, { description = it })
        Choose("Priorité commune", priority, linkedMapOf("0.5" to "FAIBLE", "1.0" to "MOYENNE", "1.5" to "HAUTE")) { priority = it }
        ProgramDateField("Échéance commune facultative", deadline, { deadline = it })
        Text("Ajouter des objectifs", style = MaterialTheme.typography.titleMedium)
        Secondary("Sport ou compétence libre") { editingId = null; editor = "custom" }
        Secondary("Performance sur un exercice") { editingId = null; editor = "exercise" }
        Secondary("Qualité physique") { editingId = null; editor = "general" }
        state.goals.filter { it.programId == null && goals.none { g -> g.id == it.id } }.forEach { goal ->
            Secondary("Rattacher · ${goal.name}") {
                baselineEncoded = Codec.json.encodeToString(baseline.filterNot { it.id==goal.id } + goal)
                replace(goals + goal.copy(programId = id, modified = System.currentTimeMillis()))
            }
        }
        if (goals.isNotEmpty()) {
            Secondary("Sélectionner tous les objectifs") { selection = goals.map { it.id }.toSet() }
            if (selection.isNotEmpty()) {
                Secondary("Valeurs communes pour ${selection.size} objectif(s)") {
                    replace(goals.map { if (it.id in selection) it.copy(inheritProgramPriority = true, inheritProgramDeadline = true) else it })
                }
                Secondary("Exceptions pour ${selection.size} objectif(s)") { batch = true }
                Secondary("Retirer la sélection du brouillon") { replace(goals.filterNot { it.id in selection }); selection = emptySet() }
            }
        }
        goals.forEachIndexed { index, goal ->
            Panel("${index + 1}. ${goal.name}") {
                Row {
                    Checkbox(goal.id in selection, { checked -> selection = if (checked) selection + goal.id else selection - goal.id })
                    Text(if (goal.inheritProgramPriority && goal.inheritProgramDeadline) "Valeurs communes" else "Valeurs individuelles")
                }
                FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({editingId=goal.id;editor="edit"},Modifier.heightIn(min=48.dp).semantics {contentDescription="Modifier · ${goal.name}"}) {Text("Modifier")}
                    if(index>0) OutlinedButton({replace(goals.toMutableList().apply {add(index-1,removeAt(index))})},
                        Modifier.heightIn(min=48.dp).semantics {contentDescription="Monter · ${goal.name}"}) {Text("↑")}
                    if(index<goals.lastIndex) OutlinedButton({replace(goals.toMutableList().apply {add(index+1,removeAt(index))})},
                        Modifier.heightIn(min=48.dp).semantics {contentDescription="Descendre · ${goal.name}"}) {Text("↓")}
                    TextButton({replace(goals.filterNot {it.id==goal.id});selection=selection-goal.id},
                        Modifier.heightIn(min=48.dp).semantics {contentDescription="Retirer · ${goal.name}"}) {Text("Retirer")}
                }
            }
        }
    }
    val old = goals.find { it.id == editingId }
    val accept: (Goal) -> Unit = { goal ->
        // The free form has no date/priority controls. Other forms expose explicit
        // individual choices, which must never be silently replaced by defaults.
        val useCommon = old == null && editor == "custom"
        val child = goal.copy(programId = id,
            inheritProgramPriority = if (useCommon) true else goal.inheritProgramPriority,
            inheritProgramDeadline = if (useCommon) true else goal.inheritProgramDeadline)
        replace(if (old == null) goals + child else goals.map { if (it.id == child.id) child else it })
        editor = null
    }
    when (editor) {
        "exercise" -> ExerciseGoalForm(null, pack, pack.equipment, { editor = null }, accept)
        "general" -> GeneralGoalForm(null, pack, { editor = null }, accept)
        "custom" -> FreeGoalForm(null, { editor = null }, accept)
        "edit" -> if (old != null) {
            if (old.metric.startsWith("custom_")) FreeGoalForm(old, { editor = null }, accept)
            else GoalForm(old, pack, { editor = null }, accept)
        }
    }
    if (batch) GoalBatchDialog(GoalProgram(id, title, created = created, modified = created), goals, selection, { batch = false }) {
        replace(it); batch = false
    }
    if (discard) Confirm("Abandonner le brouillon ?", "Les objectifs existants restent conservés. Les ajouts non validés seront abandonnés.",
        "Abandonner", { discard = false }, dismiss)
}

@Composable
private fun FreeGoalForm(old: Goal?, dismiss: () -> Unit, save: (Goal) -> Unit) {
    var name by rememberSaveable { mutableStateOf(old?.name ?: "") }
    var target by rememberSaveable { mutableStateOf(old?.target?.toString() ?: "") }
    var unit by rememberSaveable { mutableStateOf(old?.unit ?: "") }
    var lower by rememberSaveable { mutableStateOf(old?.lowerIsBetter ?: false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    FormDialog("Sport ou compétence libre", dismiss, actions = {
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        WideButton("Ajouter au brouillon") {
            val value = target.replace(',', '.').toDoubleOrNull()
            if (name.isBlank() || target.isNotBlank() && (value == null || !value.isFinite() || value < 0 || unit.isBlank())) {
                error = "Indiquez un nom et, pour une cible chiffrée, une valeur positive et son unité."
            } else {
                val now = System.currentTimeMillis()
                val goal = old ?: Goal(UUID.randomUUID().toString(), name.trim(), null, "custom_progress", null, "", 1.0, null, GoalStatus.ACTIVE, now, now)
                save(goal.copy(name = name.trim(), target = value, unit = unit.trim(), lowerIsBetter = lower, modified = now))
            }
        }
    }) {
        Field("Sport, activité ou compétence", name, { name = it })
        Field("Cible facultative", target, { target = it })
        Field("Unité libre", unit, { unit = it })
        Row { Checkbox(lower, { lower = it }); Text("Une valeur plus faible est meilleure") }
        Empty("Sans cible, l’objectif reste qualitatif. Aucune performance ni prescription spécifique n’est inventée.")
    }
}
