package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.input.KeyboardType
import com.programmesport.TempoInput

@Composable
fun RirTargetField(value: String, change: (String) -> Unit) {
    Field(
        "RIR cible · facultatif",
        value,
        change,
        "Un entier de 0 à 10 ; laisser vide si la cible est inconnue.",
        keyboardType = KeyboardType.Number,
    )
    Empty(
        "RIR = répétitions en réserve. Saisir 3 signifie viser une fin de série où environ 3 répétitions supplémentaires propres seraient encore possibles. 0 signifie aucune répétition en réserve."
    )
    val n = value.toIntOrNull()
    if (value.isNotBlank() && (n == null || n !in 0..10))
        Text(
            "Saisissez un seul entier : par exemple 3, sans unité ni intervalle.",
            color = MaterialTheme.colorScheme.error,
        )
    Empty(
        "C’est une cible avant l’exercice. Après la série, renseignez séparément ce que vous avez réellement ressenti ; cette estimation peut rester inconnue."
    )
}

@Composable
fun TempoFields(exercise: String, value: String, change: (String) -> Unit) {
    var help by rememberSaveable(exercise) { mutableStateOf(false) }
    Text("Tempo · rythme d’une répétition", style = MaterialTheme.typography.titleSmall)
    val parts = TempoInput.parts(value)
    if (parts != null) {
        val labels =
            listOf(
                "Retour contrôlé · secondes",
                "Pause après le retour · secondes",
                "Effort · secondes",
                "Pause après l’effort · secondes",
            )
        parts.forEachIndexed { index, part ->
            Field(
                labels[index],
                part,
                { text ->
                    change(parts.toMutableList().apply { set(index, text) }.joinToString(" / "))
                },
                keyboardType = KeyboardType.Decimal,
            )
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
