package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.programmesport.EffortScale
import com.programmesport.TempoInput

@Composable
fun RirTargetField(value: String, change: (String) -> Unit) {
    var help by rememberSaveable { mutableStateOf(false) }
    Text("La marge visée", style = MaterialTheme.typography.titleMedium)
    Field(
        "RIR cible · facultatif",
        value,
        change,
        "Un entier de 0 à 10 ; laisser vide si la cible est inconnue.",
        keyboardType = KeyboardType.Number,
    )
    Text("Une cible avant la série. Le ressenti réel est saisi après.", style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    val n = value.toIntOrNull()
    if (value.isNotBlank() && (n == null || n !in 0..10))
        Text(
            "Saisissez un seul entier : par exemple 3, sans unité ni intervalle.",
            color = MaterialTheme.colorScheme.error,
        )
    TextButton({ help = !help }, Modifier.testTag("rir-target-help")) { Text(if (help) "Masquer l’explication du RIR" else "Que signifie cette marge (RIR) ?") }
    if (help) {
        Empty("RIR = répétitions en réserve. Saisir 3 signifie viser une fin de série où environ 3 répétitions supplémentaires propres seraient encore possibles. 0 signifie aucune répétition en réserve.")
        Empty("C’est une cible avant l’exercice. Après la série, renseignez séparément ce que vous avez réellement ressenti ; cette estimation peut rester inconnue.")
    }
}

@Composable
fun TempoFields(exercise: String, value: String, change: (String) -> Unit) {
    var help by rememberSaveable(exercise) { mutableStateOf(false) }
    var phase by rememberSaveable(exercise) { mutableIntStateOf(0) }
    Text("Tempo · rythme d’une répétition", style = MaterialTheme.typography.titleMedium)
    val parts = TempoInput.parts(value)
    if (parts != null) {
        val labels =
            listOf(
                "Retour contrôlé · secondes",
                "Pause après le retour · secondes",
                "Effort · secondes",
                "Pause après l’effort · secondes",
            )
        val selected = phase.coerceIn(parts.indices)
        val phaseNames = listOf("Retour", "Pause", "Effort", "Pause finale")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            parts.forEachIndexed { index, part ->
                FilterChip(selected == index, { phase = index }, label = {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${index + 1} · ${phaseNames[index]}", style = MaterialTheme.typography.labelMedium)
                        Text(if (part.isBlank()) "Non renseigné" else if (part.equals("X", true)) "Rapide maîtrisé" else "$part s",
                            style = MaterialTheme.typography.titleMedium)
                    }
                }, modifier = Modifier.testTag("tempo-phase-$index"))
            }
        }
        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val part = parts[selected]
                Field(
                    labels[selected],
                    part,
                    { text -> change(parts.toMutableList().apply { set(selected, text) }.joinToString(" / ")) },
                    keyboardType = KeyboardType.Decimal,
                )
                Text("Touchez une phase pour la modifier. Les autres valeurs restent conservées.", style = MaterialTheme.typography.bodySmall)
            }
        }
        Empty(
            "Renseignez les secondes de chaque phase. 0 = aucune pause. Ces durées ne sont pas le repos entre les séries."
        )
        Secondary("Utiliser une consigne de rythme") { change("Contrôlé") }
    } else {
        Field("Consigne de rythme", value, change, "Conserver une consigne adaptée au mouvement.")
        Secondary("Saisir les secondes par phase") { change("") }
    }
    if (!TempoInput.valid(value))
        Text(
            "Complétez chaque phase par une durée positive ou nulle ; au moins une phase doit durer plus de 0 s.",
            color = MaterialTheme.colorScheme.error,
        )
    TextButton({ help = !help }) {
        Text(if (help) "Masquer l’explication du tempo" else "Comment lire ce tempo ?")
    }
    if (help) {
        Text(TempoInput.example(exercise))
        Empty(
            "L’ordre de notation est retour contrôlé, pause, effort, puis éventuellement une pause après l’effort. Un mouvement peut commencer par l’effort : l’ordre des chiffres reste le même. Une notation à 4 chiffres conserve sa quatrième phase."
        )
        Empty(
            "X à la place de la durée de l’effort signifie une intention rapide, avec maîtrise technique. Ne l’ajoutez pas si cette consigne n’est pas adaptée au mouvement."
        )
    }
}

/**
 * Aide contextuelle de l'effort ressenti, repliée par défaut.
 *
 * Point 7 de la recette : « L'application explique déjà le RIR. Le RPE doit être expliqué de
 * la même manière. » Trois lettres nues dans une dizaine d'écrans n'expliquent rien, et rien
 * ne disait où chaque échelle s'applique. Le texte vit dans [EffortScale], donc au même
 * endroit que la relation entre les deux : un écran ne peut plus l'expliquer autrement qu'un
 * autre.
 */
@Composable
fun EffortHelp(anchor: String = "effort") {
    var open by rememberSaveable(anchor) { mutableStateOf(false) }
    TextButton({ open = !open }, Modifier.testTag("effort-help-$anchor")) {
        Text(if (open) "Masquer l'explication de l'effort ressenti" else "Qu'est-ce que l'effort ressenti (RPE) ?")
    }
    if (open) {
        EffortScale.rpeExplanation.forEach { Empty(it) }
        EffortScale.correspondence.forEach { (rpe, meaning) ->
            Text("RPE ${rpe.toInt()} — $meaning", style = MaterialTheme.typography.bodySmall)
        }
    }
}

/**
 * Champ d'effort ressenti d'une série de musculation, saisi une seule fois.
 *
 * L'écran demandait le RIR réel **puis** le RPE réel, l'un après l'autre, alors qu'ils
 * décrivent la même fin de série. Quand le RIR est renseigné, le RPE n'est plus demandé : sa
 * valeur équivalente est affichée, explicitement marquée comme déduite.
 *
 * Elle n'est pas enregistrée pour autant : le champ `rpe` du résultat reste vide, et le
 * moteur applique la même relation à la lecture ([EffortScale.effort]). Écrire une valeur
 * déduite à la place d'une valeur déclarée ferait d'une donnée inconnue une mesure connue,
 * ce que la règle de provenance du projet interdit.
 */
@Composable
fun SetEffortFields(
    rir: String,
    onRir: (String) -> Unit,
    rpe: String,
    onRpe: (String) -> Unit,
    repsExpected: Boolean,
) {
    if (repsExpected) {
        Text("Votre ressenti après la série", style = MaterialTheme.typography.titleMedium)
        Field(
            "${EffortScale.RIR_LABEL} · facultatif (0–10)", rir, onRir, "Inconnu si vide",
            KeyboardType.Decimal,
        )
        Empty(
            "Après cette série, combien de répétitions propres auriez-vous encore pu faire ? " +
                "Saisir 3 signifie environ 3 de plus ; 0 signifie aucune. Laissez vide si vous " +
                "ne savez pas. La cible n'est pas recopiée ici."
        )
    }
    val declaredRir = rir.trim().toIntOrNull()?.takeIf { it in 0..EffortScale.MAXIMUM_MEANINGFUL_RIR }
    if (repsExpected && declaredRir != null && rpe.isBlank()) {
        Empty(EffortScale.derivedLabel(declaredRir))
        Secondary("Saisir un effort ressenti différent") { onRpe(EffortScale.rpeFromRir(declaredRir).toInt().toString()) }
    } else {
        Field(
            "${EffortScale.RPE_LABEL} · facultatif (0–10)", rpe, onRpe, "Inconnu si vide",
            KeyboardType.Decimal,
        )
    }
    EffortHelp(if (repsExpected) "serie" else "duree")
}
