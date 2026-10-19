package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.*
import java.text.Normalizer
import java.util.Locale

internal fun searchText(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .lowercase(Locale.ROOT)
        .replace('’', '\'')
        .trim()

@Composable
fun GlossaryScreen(pack: Pack, openExercise: (Exercise) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("all") }
    val uri = LocalUriHandler.current
    Page("Lexique des sports", "${pack.glossary.size} termes expliqués · consultables hors ligne") {
        SignatureSurface(SignatureTone.CALM) {
            Overline("COMPRENDRE LE LANGAGE DU GESTE")
            Text("Les mots pour progresser.", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            Text("Un terme, une explication claire, un exemple et le geste associé.", style = MaterialTheme.typography.bodyLarge)
        }
        Field(
            "Rechercher un terme ou une abréviation",
            query,
            { query = it },
            "Ex. : supination, antéversion, WOD, EMOM",
        )
        Choose(
            "Catégorie du lexique",
            category,
            linkedMapOf("all" to "Toutes les catégories") +
                pack.glossary.map { it.category }.distinct().associateWith { it },
        ) {
            category = it
        }
        val normalized = searchText(query)
        val terms =
            pack.glossary
                .filter { t ->
                    (category == "all" || category == t.category) &&
                        (normalized.isBlank() ||
                            searchText(
                                    (listOf(t.term, t.definition, t.example) + t.aliases)
                                        .joinToString(" ")
                                )
                                .contains(normalized))
                }
                .sortedBy { searchText(it.term) }
        Text(if (terms.size > 1) "${terms.size} termes" else "${terms.size} terme", style = MaterialTheme.typography.labelLarge)
        if (terms.isEmpty())
            Empty("Aucun terme trouvé. Essayez une autre orthographe ou catégorie.")
        var visibleCount by remember(query, category) { mutableIntStateOf(30) }
        terms.take(visibleCount).forEach { term -> key(term.id) {
            Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Overline(term.category)
                Text(term.term, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(term.definition, style = MaterialTheme.typography.bodyLarge)
                Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("EN PRATIQUE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text("Exemple : ${term.example}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                term.exercises.mapNotNull { id -> pack.exercises.find { it.id == id } }.forEach { exercise ->
                    TextButton({ openExercise(exercise) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Voir le geste : ${exercise.fr}") }
                }
                HorizontalDivider()
            }
        } }
        if (visibleCount < terms.size)
            Secondary("Afficher 30 termes de plus") { visibleCount += 30 }
        Panel("Références pour approfondir") {
            Text(
                "Définitions et exemples rédigés pour cette application. Le contexte et le standard de la séance précisent le sens d’une abréviation."
            )
            TextButton({
                uri.openUri("https://www.crossfit.com/essentials/crossfit-terms-explained")
            }) {
                Text("Terminologie CrossFit ↗")
            }
            TextButton({
                uri.openUri(
                    "https://openstax.org/books/anatomy-and-physiology-2e/pages/9-5-types-of-body-movements"
                )
            }) {
                Text("Mouvements articulaires · OpenStax ↗")
            }
        }
    }
}

@Composable
fun ExerciseVocabulary(e: Exercise) {
    val terms = remember(e.id) { ContentPack.load().glossary.filter { e.id in it.exercises } }
    var expanded by rememberSaveable(e.id) { mutableStateOf(false) }
    if (terms.isNotEmpty()) {
        TextButton(
            { expanded = true },
            Modifier.heightIn(min = 48.dp).testTag("exercise-vocabulary"),
        ) {
            Text("Comprendre les termes de cette fiche")
        }
        if (expanded)
            AlertDialog(
                onDismissRequest = { expanded = false },
                title = { Text("Mots utiles · ${e.fr}") },
                text = {
                    Column(
                        Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        terms.forEach { t ->
                            Text(t.term, style = MaterialTheme.typography.titleMedium)
                            Text(t.definition)
                            Text("Exemple : ${t.example}")
                        }
                    }
                },
                confirmButton = {
                    TextButton({ expanded = false }) { Text("Revenir au même endroit") }
                },
            )
    }
}
