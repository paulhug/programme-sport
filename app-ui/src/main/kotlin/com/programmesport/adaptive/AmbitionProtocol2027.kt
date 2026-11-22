@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.mapSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.programmesport.AmbitionProtocolChoice
import com.programmesport.experience.ambition.*

private val AmbitionConditionDraftSaver = mapSaver<Map<String, String?>>(
    save = { it },
    restore = { saved ->
        if (saved.values.any { it != null && it !is String }) null
        else saved.mapValues { (_, value) -> value as String? }
    },
)

/** Inline declaration editor. Saving conditions never rewrites a measured test or creates a session. */
@Composable
internal fun AmbitionProtocolQuestion2027(
    question: AmbitionProtocolQuestionScene,
    onConfigurationChange: (AmbitionProtocolChoice) -> Unit,
    onOpenTest: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    var protocolId by rememberSaveable(question.requirementId, question.selected) { mutableStateOf(question.selected?.protocolId) }
    var protocolVersion by rememberSaveable(question.requirementId, question.selected) { mutableStateOf(question.selected?.protocolVersion) }
    // Keep the entered conditions with their saved protocol/scope across recreation.
    // A changed canonical choice still replaces this draft; restoration never applies it.
    var fields by rememberSaveable(question.requirementId, question.selected, stateSaver = AmbitionConditionDraftSaver) {
        mutableStateOf(question.selected?.conditions.orEmpty())
    }
    var details by rememberSaveable(question.requirementId) { mutableStateOf(false) }
    var configurationScope by rememberSaveable(question.requirementId, question.selected) {
        mutableStateOf(question.selected?.conditions?.get("scope_id")?.takeIf { selectedScope ->
            question.configurationForms.any { it.scope == selectedScope }
        })
    }
    val selectedOption = question.options.singleOrNull { it.protocol.id == protocolId && it.protocol.version == protocolVersion }
    val protocolInputs = selectedOption?.fields.orEmpty().associate { field ->
        field.key to AmbitionConditionDraftInput.read(field, fields[field.key])
    }
    val declared = selectedOption?.takeIf { protocolInputs.values.all { it.errorFr == null } }?.let { option ->
        AmbitionProtocolChoice(question.requirementId, option.protocol.id, option.protocol.version,
            protocolInputs.mapValues { it.value.value })
    }
    val complete = declared != null && selectedOption != null && selectedOption.fields.all { field ->
        val value = protocolInputs[field.key]?.value
        !value.isNullOrBlank() && (field.options.isEmpty() || field.options.any { it.value == value })
    }
    Surface(modifier.fillMaxWidth().testTag("ambition-protocol-question-${question.requirementId}"),
        shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Préciser ${question.titleFr}", style = MaterialTheme.typography.titleMedium)
            Text(if (question.configurationForms.isNotEmpty()) "Précise les conditions de cette préparation. Ce sont des déclarations."
                else if (question.options.isEmpty() && question.declarationSupported) "Quelle déclaration veux-tu utiliser ?" else "Précise comment tu veux le mesurer.",
                Modifier.testTag("ambition-protocol-declaration"))
            TextButton({ details = !details }, Modifier.heightIn(min = 48.dp).testTag("ambition-protocol-why-${question.requirementId}")) {
                Text("Pourquoi je te le demande")
            }
            if (details) { Text(question.whyFr); Text(question.consequenceFr) }
            question.configurationForms.forEach { form ->
                OutlinedButton({
                    if (configurationScope != form.scope) fields = emptyMap()
                    configurationScope = form.scope; protocolId = null; protocolVersion = null
                }, Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .semantics { selected = configurationScope == form.scope }
                    .testTag("ambition-configuration-option-${question.requirementId}" +
                        if (question.configurationForms.size == 1) "" else "-${form.scope}")) {
                    Text(form.labelFr)
                }
                if (configurationScope == form.scope) {
                    val formInputs = form.fields.associate { field ->
                        field.key to AmbitionConditionDraftInput.read(field, fields[field.key])
                    }
                    val selectedBinding = form.bindingOptions.singleOrNull { binding ->
                        binding.conditions.all { (key, value) -> fields[key] == value }
                    }
                    if (form.bindingRequired) {
                        Text("Dans quelle sortie facile veux-tu porter ce sac ?", style = MaterialTheme.typography.labelLarge)
                        if (form.bindingOptions.isEmpty()) Text("Aucune sortie facile actuelle à choisir. Relis le chemin et la date d'échéance de cette ambition.")
                        form.bindingOptions.forEach { binding ->
                            OutlinedButton({ fields = fields + binding.conditions },
                                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    .semantics { selected = selectedBinding?.key == binding.key }
                                    .testTag("ambition-configuration-outing-${question.requirementId}-${binding.key}")) {
                                Text(binding.labelFr)
                            }
                        }
                    }
                    form.fields.forEach { field ->
                        Text(field.labelFr, style = MaterialTheme.typography.labelLarge)
                        if (field.options.isEmpty()) {
                            val input = formInputs.getValue(field.key)
                            OutlinedTextField(fields[field.key].orEmpty(),
                                { value -> fields = fields + (field.key to value) },
                                Modifier.fillMaxWidth().testTag("ambition-configuration-field-${question.requirementId}-${field.key}"),
                                label = { Text(field.labelFr) }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = if (field.key in AmbitionConditionDraftInput.decimalKeys) KeyboardType.Decimal else KeyboardType.Text),
                                isError = input.errorFr != null,
                                supportingText = input.errorFr?.let { { Text(it) } })
                            if (field.key in setOf("carried_kg", "duration_minutes")) TextButton({
                                fields = fields + (field.key to null)
                            }, Modifier.heightIn(min = 48.dp).testTag("ambition-configuration-unknown-${question.requirementId}-${field.key}")) {
                                Text("Je ne sais pas")
                            }
                        }
                        else FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            field.options.forEach { value ->
                                FilterChip(fields[field.key] == value.value, { fields = fields + (field.key to value.value) },
                                    { Text(value.labelFr) }, Modifier.heightIn(min = 48.dp)
                                        .testTag("ambition-configuration-condition-${question.requirementId}-${field.key}-${value.value}"))
                            }
                        }
                    }
                    Text(form.unknownsFr)
                    Text(question.consequenceFr, style = MaterialTheme.typography.bodySmall)
                    val completeForm = form.requiredKeys.all { !formInputs[it]?.value.isNullOrBlank() } &&
                        formInputs.values.all { it.errorFr == null } &&
                        (!form.bindingRequired || selectedBinding != null)
                    Button({
                        onConfigurationChange(AmbitionProtocolChoice(question.requirementId,
                            conditions = formInputs.mapValues { it.value.value } +
                                selectedBinding?.conditions.orEmpty() + ("scope_id" to form.scope)))
                    }, enabled = completeForm, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .testTag("ambition-configuration-save-${question.requirementId}")) { Text("Relire ces conditions déclarées") }
                }
            }
            if (question.declarationSupported) {
                Text("Déclaration enregistrée à utiliser", style = MaterialTheme.typography.labelLarge)
                Text("Choisis laquelle utiliser.")
                if (question.declarations.isEmpty()) Text("Je n’ai pas de déclaration enregistrée pour ce besoin.")
                question.declarations.forEach { source ->
                    OutlinedButton({
                        protocolId = null; protocolVersion = null; fields = emptyMap()
                        onConfigurationChange(AmbitionProtocolChoice(question.requirementId, declarationRef = source.reference))
                    }, Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .semantics { selected = question.selected?.declarationRef == source.reference }
                        .testTag("ambition-declaration-option-${question.requirementId}-${source.reference.id}-${source.reference.sourceRequirementId ?: "lesson"}")) {
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Utiliser · ${source.labelFr}")
                            if (source.detailFr.isNotBlank()) Text(source.detailFr)
                            Text(source.recordedAtFr, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            if (question.options.isNotEmpty()) Text("Test à utiliser", style = MaterialTheme.typography.labelLarge)
            question.options.forEach { option ->
                OutlinedButton({ protocolId = option.protocol.id; protocolVersion = option.protocol.version; fields = emptyMap(); configurationScope = null },
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { this.selected = selectedOption?.protocol?.id == option.protocol.id }
                        .testTag("ambition-protocol-option-${question.requirementId}-${option.protocol.id}")) {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(option.labelFr ?: option.protocol.name)
                    }
                }
            }
            selectedOption?.let { option ->
                Text("Choisi · ${option.labelFr ?: option.protocol.name}", Modifier.testTag("ambition-protocol-selected"))
                option.fields.forEach { field ->
                    Text(field.labelFr, style = MaterialTheme.typography.labelLarge)
                    if (field.options.isEmpty()) {
                        val input = protocolInputs.getValue(field.key)
                        OutlinedTextField(fields[field.key].orEmpty(), { value -> fields = fields + (field.key to value) },
                            Modifier.fillMaxWidth().testTag("ambition-protocol-field-${question.requirementId}-${field.key}"),
                            label = { Text(field.labelFr) }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = if (field.key in AmbitionConditionDraftInput.decimalKeys) KeyboardType.Decimal else KeyboardType.Text),
                            isError = input.errorFr != null,
                            supportingText = input.errorFr?.let { { Text(it) } })
                    } else FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        field.options.forEach { value ->
                            FilterChip(fields[field.key] == value.value, { fields = fields + (field.key to value.value) }, { Text(value.labelFr) },
                                Modifier.heightIn(min = 48.dp).testTag("ambition-protocol-condition-${question.requirementId}-${field.key}-${value.value}"))
                        }
                    }
                }
                Text(option.consequenceFr, style = MaterialTheme.typography.bodySmall)
                if (onOpenTest != null && option.measureLabelFr != null) OutlinedButton({ declared?.let(onConfigurationChange); onOpenTest(option.protocol.id) },
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ambition-protocol-measure-${question.requirementId}"), enabled = declared != null) {
                    Text(requireNotNull(option.measureLabelFr))
                }
            }
            if (question.options.isNotEmpty()) Button({ declared?.let(onConfigurationChange) }, enabled = complete,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ambition-protocol-save-${question.requirementId}")) {
                Text("Utiliser ces conditions déclarées")
            }
            TextButton({
                protocolId = null; protocolVersion = null; fields = emptyMap(); configurationScope = null
                onConfigurationChange(AmbitionProtocolChoice(question.requirementId))
            }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ambition-protocol-unknown-${question.requirementId}")) { Text("Je ne sais pas") }
            if (question.selected?.let { it.protocolId == null && it.declarationRef == null && it.conditions.isEmpty() } == true) Text("D'accord, on laisse ça inconnu. Rien n'est deviné.")
        }
    }
}
