package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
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
        WrappingChoice2027(context.variant == D35PushupSubmax.COACH_VARIANT, "Pompes au sol, sans lest", enabled, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("manual-pushup-variant-pushup")) { onChange(context.copy(variant = D35PushupSubmax.COACH_VARIANT)) }
        PushupConditionField2027(context.variant.takeUnless { it == D35PushupSubmax.COACH_VARIANT }.orEmpty(),
            "Autre variante utilisée", "manual-pushup-variant", enabled) {
            onChange(context.copy(variant = it.takeIf(String::isNotBlank)))
        }
        WrappingChoice2027(context.amplitude == D35PushupSubmax.COACH_AMPLITUDE, "Amplitude de la fiche des pompes au sol", enabled, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("manual-pushup-amplitude-catalogue")) { onChange(context.copy(amplitude = D35PushupSubmax.COACH_AMPLITUDE)) }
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

/** Une puce de choix dont le libellé passe à la ligne : lisible à 200 %, même sémantique sélectionnable qu'une puce. */
@Composable
private fun WrappingChoice2027(selected: Boolean, label: String, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(selected = selected, onClick = onClick, enabled = enabled, modifier = modifier,
        shape = MaterialTheme.shapes.medium, color = if (selected) colors.secondaryContainer else colors.surfaceContainerHigh) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        }
    }
}
