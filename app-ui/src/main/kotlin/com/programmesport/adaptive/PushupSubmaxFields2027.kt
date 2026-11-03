package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.programmesport.ManualProtocolConditions
import com.programmesport.chemin.c5.D35PushupSubmax

/** Fields of the existing manual protocol only. No selected variant, amplitude, margin or numeric RIR default. */
@Composable
internal fun PushupSubmaxFields2027(context: ManualProtocolConditions, enabled: Boolean,
    onChange: (ManualProtocolConditions) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Décris les conditions réellement utilisées. Ce relevé ne donne pas ton maximum.")
        Text("Choisis la fiche utilisée, ou décris tes autres conditions. Les autres variantes restent des repères personnels.")
        FilterChip(context.variant == D35PushupSubmax.COACH_VARIANT,
            { onChange(context.copy(variant = D35PushupSubmax.COACH_VARIANT)) },
            { Text("Pompes au sol, sans lest") }, enabled = enabled,
            modifier = Modifier.heightIn(min = 48.dp).testTag("manual-pushup-variant-pushup"))
        PushupConditionField2027(context.variant.takeUnless { it == D35PushupSubmax.COACH_VARIANT }.orEmpty(),
            "Autre variante utilisée", "manual-pushup-variant", enabled) {
            onChange(context.copy(variant = it.takeIf(String::isNotBlank)))
        }
        FilterChip(context.amplitude == D35PushupSubmax.COACH_AMPLITUDE,
            { onChange(context.copy(amplitude = D35PushupSubmax.COACH_AMPLITUDE)) },
            { Text("Amplitude de la fiche des pompes au sol") }, enabled = enabled,
            modifier = Modifier.heightIn(min = 48.dp).testTag("manual-pushup-amplitude-catalogue"))
        PushupConditionField2027(context.amplitude.takeUnless { it == D35PushupSubmax.COACH_AMPLITUDE }.orEmpty(),
            "Autre amplitude et repère utilisés", "manual-pushup-amplitude", enabled) {
            onChange(context.copy(amplitude = it.takeIf(String::isNotBlank)))
        }
        PushupConditionField2027(context.margin.orEmpty(), "Marge conservée, avec tes mots", "manual-pushup-margin", enabled) {
            onChange(context.copy(margin = it.takeIf(String::isNotBlank)))
        }
    }
}

/** Keep the full label outside the field's single-line decoration at large font sizes. */
@Composable
private fun PushupConditionField2027(value: String, label: String, tag: String, enabled: Boolean,
    onChange: (String) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, Modifier.fillMaxWidth())
        OutlinedTextField(value, onChange, Modifier.fillMaxWidth().testTag(tag)
            .semantics { contentDescription = label }, enabled = enabled, singleLine = true)
    }
}
