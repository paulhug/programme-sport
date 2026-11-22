@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.chemin.c5.D35CanonicalDeclarations
import com.programmesport.experience.actions.*

/** Explicit source management inside the existing Atelier; neither measurement nor ambition creation. */
@Composable
internal fun AmbitionDeclarations2027(records: List<AmbitionDeclarationRecord>, reading: Boolean,
    action: ActionView?, notice: String?, enabled: Boolean,
    onPrepare: (String, String, Map<String, String>, String?) -> Unit,
    onDelete: (String) -> Unit, onConfirm: () -> Unit, onDismiss: () -> Unit, onUndo: () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var sourceId by rememberSaveable { mutableStateOf<String?>(null) }
    var label by rememberSaveable { mutableStateOf("") }
    var scopeId by rememberSaveable { mutableStateOf<String?>(null) }
    var sequence by rememberSaveable { mutableStateOf("") }
    var repetitions by rememberSaveable { mutableStateOf("") }
    var autonomous by rememberSaveable { mutableStateOf<String?>(null) }
    var supervised by rememberSaveable { mutableStateOf<String?>(null) }
    var pool by rememberSaveable { mutableStateOf("") }
    var focus by rememberSaveable { mutableStateOf<String?>(null) }
    val writing = action?.phase == ActionPhase.WRITING
    val canEdit = enabled && !writing
    LaunchedEffect(action?.phase) { if (action?.phase == ActionPhase.DONE) editing = false }
    val kinds = linkedMapOf(D35CanonicalDeclarations.HYROX to "Enchaînement personnel HYROX",
        D35CanonicalDeclarations.BRICK to "Enchaînement multisport personnel",
        D35CanonicalDeclarations.BURPEE to "Station de burpees",
        D35CanonicalDeclarations.SCHOOL to "Pratique en piscine surveillée")
    val phases = linkedMapOf("run" to "Course", "burpee" to "Burpees", "reverse_lunge" to "Fentes arrière",
        "pushup" to "Pompes", "step_up" to "Montées de marche", "wall_ball" to "Wall-ball",
        "kb_swing" to "Balancements de kettlebell", "farmer" to "Marche du fermier", "sled_push" to "Poussée de traîneau")
    fun open(record: AmbitionDeclarationRecord?) {
        onDismiss(); expanded = true; editing = true; sourceId = record?.id
        label = record?.configuration?.phrase.orEmpty()
        val fields = record?.configuration?.choices?.singleOrNull()?.conditions.orEmpty()
        scopeId = fields["scope_id"]; sequence = fields["sequence"].orEmpty(); repetitions = fields["repetitions"].orEmpty()
        autonomous = fields["autonomous"]; supervised = fields["supervised"]; pool = fields["pool_length_m"].orEmpty(); focus = fields["swim_focus"]
    }
    Column(Modifier.fillMaxWidth().testTag("ambition-declarations"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TextButton({ expanded = !expanded }, enabled = canEdit, modifier = Modifier.heightIn(min = 48.dp).testTag("ambition-declarations-toggle")) {
            Text(if (expanded) "Fermer mes déclarations" else "Mes déclarations d’enchaînement")
        }
        if (expanded) {
            Text("Décris ce que tu souhaites préparer. Ce sont tes conditions déclarées, sans mesure ni niveau déduit. Tu choisiras ensuite quelle déclaration utiliser pour ton ambition.")
            if (reading) Text("Lecture des déclarations…")
            records.forEach { record ->
                Column(Modifier.fillMaxWidth().testTag("ambition-declaration-${record.id}")) {
                    Text(record.configuration.phrase, style = MaterialTheme.typography.titleSmall)
                    if (record.needsReview) Text("Le catalogue a changé : cette déclaration doit être relue.")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton({ open(record) }, enabled = canEdit, modifier = Modifier.heightIn(min = 48.dp).testTag("ambition-declaration-edit-${record.id}")
                            .semantics { contentDescription = "Modifier la déclaration ${record.configuration.phrase}" }) { Text("Modifier") }
                        TextButton({ editing = false; onDelete(record.id) }, enabled = canEdit,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("ambition-declaration-delete-${record.id}")
                                .semantics { contentDescription = "Supprimer la déclaration ${record.configuration.phrase}" }) { Text("Supprimer") }
                    }
                }
            }
            OutlinedButton({ open(null) }, enabled = canEdit, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ambition-declaration-new")) { Text("Créer une déclaration") }
            if (editing) {
                OutlinedTextField(label, { onDismiss(); label = it }, enabled = canEdit, label = { Text("Nom de ta déclaration") },
                    modifier = Modifier.fillMaxWidth().testTag("ambition-declaration-label"))
                kinds.forEach { (id, name) ->
                    FilterChip(scopeId == id, { onDismiss(); scopeId = id; sequence = ""; repetitions = ""; autonomous = null; supervised = null; pool = ""; focus = null },
                        { Text(name) }, enabled = canEdit, modifier = Modifier.heightIn(min = 48.dp).testTag("ambition-declaration-kind-${id.substringAfter(':')}"))
                }
                when (scopeId) {
                    D35CanonicalDeclarations.BRICK -> listOf("bike→run" to "Vélo puis course", "swim→bike" to "Natation puis vélo", "run→bike" to "Course puis vélo").forEach { (value, name) ->
                        FilterChip(sequence == value, { onDismiss(); sequence = value }, { Text(name) }, enabled = canEdit,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("ambition-declaration-sequence-$value"))
                    }
                    D35CanonicalDeclarations.HYROX -> {
                        Text(sequence.split('→').filter { it.isNotEmpty() }.joinToString(" puis ") { phases[it] ?: it }.ifEmpty { "Choisis l’ordre de ton enchaînement." })
                        phases.forEach { (value, name) -> OutlinedButton({ onDismiss(); sequence = (sequence.split('→').filter { it.isNotEmpty() } + value).joinToString("→") },
                            enabled = canEdit && sequence.split('→').size < 16, modifier = Modifier.heightIn(min = 48.dp)) { Text("Ajouter : $name") } }
                        TextButton({ onDismiss(); sequence = sequence.substringBeforeLast('→', "") }, enabled = canEdit, modifier = Modifier.heightIn(min = 48.dp)) { Text("Retirer la dernière étape") }
                    }
                    D35CanonicalDeclarations.BURPEE -> OutlinedTextField(repetitions, { onDismiss(); repetitions = it }, enabled = canEdit,
                        label = { Text("Nombre de burpees déclaré") }, modifier = Modifier.fillMaxWidth().testTag("ambition-declaration-repetitions"))
                    D35CanonicalDeclarations.SCHOOL -> {
                        Text("Déclares-tu pratiquer de façon autonome ? Cela ne certifie pas ton niveau.")
                        FlowRow { listOf("true" to "Oui", "false" to "Non").forEach { (v, n) -> FilterChip(autonomous == v, { onDismiss(); autonomous = v }, { Text(n) }, enabled = canEdit,
                            modifier = Modifier.semantics { contentDescription = "Pratique autonome : $n" }) } }
                        Text("Le bassin sera-t-il surveillé ?")
                        FlowRow { listOf("true" to "Oui", "false" to "Non").forEach { (v, n) -> FilterChip(supervised == v, { onDismiss(); supervised = v }, { Text(n) }, enabled = canEdit,
                            modifier = Modifier.semantics { contentDescription = "Bassin surveillé : $n" }) } }
                        OutlinedTextField(pool, { onDismiss(); pool = it }, enabled = canEdit, label = { Text("Longueur du bassin en mètres") }, modifier = Modifier.fillMaxWidth())
                        SwimSchool.focuses.forEach { (value, name) -> FilterChip(focus == value, { onDismiss(); focus = value }, { Text(name) }, enabled = canEdit) }
                    }
                }
                Button({
                    val selected = scopeId ?: return@Button
                    val fields = when (selected) {
                        D35CanonicalDeclarations.HYROX, D35CanonicalDeclarations.BRICK -> mapOf("sequence" to sequence)
                        D35CanonicalDeclarations.BURPEE -> mapOf("repetitions" to repetitions)
                        else -> mapOf("autonomous" to autonomous.orEmpty(), "supervised" to supervised.orEmpty(),
                            "pool_length_m" to pool, "swim_focus" to focus.orEmpty())
                    }
                    onPrepare(label, selected, fields, sourceId)
                }, enabled = canEdit && label.isNotBlank() && scopeId != null,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ambition-declaration-prepare")) { Text("Relire cette déclaration avant enregistrement") }
                TextButton({ if (canEdit) { onDismiss(); editing = false } }, enabled = canEdit,
                    modifier = Modifier.heightIn(min = 48.dp)) { Text("Fermer le formulaire sans enregistrer") }
            }
            notice?.let { Text(it, Modifier.testTag("ambition-declaration-notice")) }
            action?.let { ActionCard2027(it, onConfirm, onDismiss, onUndo, confirmEnabled = enabled,
                modifier = Modifier.testTag("ambition-declaration-action")) }
        }
    }
}
