package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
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
        OutlinedTextField(context.variant.takeUnless { it == D35PushupSubmax.COACH_VARIANT }.orEmpty(),
            { onChange(context.copy(variant = it.takeIf(String::isNotBlank))) },
            Modifier.fillMaxWidth().testTag("manual-pushup-variant"), enabled = enabled,
            label = { Text("Autre variante utilisée") }, singleLine = true)
        FilterChip(context.amplitude == D35PushupSubmax.COACH_AMPLITUDE,
            { onChange(context.copy(amplitude = D35PushupSubmax.COACH_AMPLITUDE)) },
            { Text("Amplitude de la fiche des pompes au sol") }, enabled = enabled,
            modifier = Modifier.heightIn(min = 48.dp).testTag("manual-pushup-amplitude-catalogue"))
        OutlinedTextField(context.amplitude.takeUnless { it == D35PushupSubmax.COACH_AMPLITUDE }.orEmpty(),
            { onChange(context.copy(amplitude = it.takeIf(String::isNotBlank))) },
            Modifier.fillMaxWidth().testTag("manual-pushup-amplitude"), enabled = enabled,
            label = { Text("Autre amplitude et repère utilisés") }, singleLine = true)
        OutlinedTextField(context.margin.orEmpty(), { onChange(context.copy(margin = it.takeIf(String::isNotBlank))) },
            Modifier.fillMaxWidth().testTag("manual-pushup-margin"), enabled = enabled,
            label = { Text("Marge conservée, avec tes mots") }, singleLine = true)
    }
}
