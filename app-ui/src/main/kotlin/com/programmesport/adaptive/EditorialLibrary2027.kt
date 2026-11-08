@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.programmesport.editorial.EditorialEntry
import com.programmesport.editorial.EditorialHistory
import com.programmesport.editorial.EditorialSearch
import com.programmesport.editorial.Slot
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * « Mes phrases » : ce qui a été montré (phrases du jour et titres de semaine), les favoris, et la
 * recherche dans l'une ou l'autre, ou dans toute la bibliothèque. Chaque ligne ouvre la fiche
 * complète (original, source, fiabilité, partage avec l'attribution). Une phrase retirée de la
 * bibliothèque reste listée comme telle, jamais remplacée.
 *
 * Les listes et la recherche sont calculées hors fil principal depuis l'instantané immuable du
 * journal (`ClaudeEditorialSnapshot`) ; aucune logique de sélection n'est montrée.
 */
private enum class LibraryScope(val labelFr: String) { HISTORY("Déjà vues"), FAVORITES("Favoris"), ALL("Toute la bibliothèque") }

private sealed interface LibraryRow {
    val key: String
    data class Phrase(override val key: String, val entry: EditorialEntry, val noteFr: String?) : LibraryRow
    data class Retired(override val key: String, val noteFr: String) : LibraryRow
}

private val DAY_FR = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH)

@Composable
internal fun EditorialLibraryDialog(editorial: TodayEditorial, favorites: Set<String>, toggleFavorite: (String) -> Unit, close: () -> Unit) {
    var scope by rememberSaveable { mutableStateOf(LibraryScope.HISTORY) }
    var sort by rememberSaveable { mutableStateOf(EditorialHistory.Sort.NEWEST) }
    var query by rememberSaveable { mutableStateOf("") }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    val search by produceState<EditorialSearch?>(null, editorial.corpus) { value = withContext(Dispatchers.Default) { EditorialSearch(editorial.corpus) } }
    val rows by produceState<List<LibraryRow>?>(null, scope, sort, query, search, editorial.store, favorites) {
        if (query.isNotBlank()) delay(150) // frappe en cours : une recherche par pause, pas par lettre
        value = withContext(Dispatchers.Default) { rows(editorial, search, scope, sort, query) }
    }

    Dialog(close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().testTag("editorial-library"), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().padding(horizontal = Spacing.pageMargin), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Mes phrases", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                    TextButton(close, Modifier.testTag("editorial-library-close")) { Text("Fermer") }
                }
                OutlinedTextField(query, { query = it.take(200) }, Modifier.fillMaxWidth().testTag("editorial-library-search"), singleLine = true,
                    label = { Text("Chercher un mot, un auteur, une œuvre") },
                    supportingText = { Text("Ex. : courage · auteur:sénèque · univers:\"star wars\" · \"expression exacte\"") })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LibraryScope.entries.forEach { s ->
                        FilterChip(scope == s, { scope = s }, label = { Text(s.labelFr) }, modifier = Modifier.testTag("editorial-library-scope-${s.name.lowercase()}"))
                    }
                }
                if (scope == LibraryScope.HISTORY && query.isBlank()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(EditorialHistory.Sort.NEWEST to "Récentes", EditorialHistory.Sort.OLDEST to "Anciennes",
                        EditorialHistory.Sort.AUTHOR to "Par auteur", EditorialHistory.Sort.WORK to "Par œuvre").forEach { (s, label) ->
                        FilterChip(sort == s, { sort = s }, label = { Text(label) })
                    }
                }
                when (val list = rows) {
                    null -> Reading2027("Lecture de la bibliothèque…", Modifier.padding(vertical = 24.dp), tag = "editorial-library-reading")
                    else -> if (list.isEmpty()) Text(emptyText(scope, query), Modifier.padding(vertical = 24.dp).testTag("editorial-library-empty"),
                        style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else LazyColumn(Modifier.fillMaxWidth().weight(1f).testTag("editorial-library-list"), verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)) {
                        items(list, key = { it.key }) { row -> LibraryRowView(row, favorites) { openId = it } }
                    }
                }
            }
        }
    }
    openId?.let { id -> editorial.corpus[id] }?.let { entry ->
        QuoteSheetDialog(entry, editorial, entry.id in favorites, onFavorite = { toggleFavorite(entry.id) }) { openId = null }
    }
}

private fun emptyText(scope: LibraryScope, query: String) = when {
    query.isNotBlank() -> "Aucune phrase ne correspond à cette recherche."
    scope == LibraryScope.HISTORY -> "Les phrases montrées dans Aujourd'hui apparaîtront ici, avec leur date."
    scope == LibraryScope.FAVORITES -> "Aucun favori pour l'instant. Appuie longuement sur une phrase, ou utilise l'étoile de sa fiche."
    else -> "La bibliothèque est vide."
}

private fun rows(editorial: TodayEditorial, search: EditorialSearch?, scope: LibraryScope, sort: EditorialHistory.Sort, query: String): List<LibraryRow> {
    val store = editorial.store
    if (query.isNotBlank()) {
        val engine = search ?: return emptyList()
        val target = when (scope) {
            LibraryScope.HISTORY -> EditorialSearch.Scope.history(store)
            LibraryScope.FAVORITES -> EditorialSearch.Scope.favorites(store)
            LibraryScope.ALL -> EditorialSearch.Scope.ALL
        }
        val shown = store.history().groupBy { it.entryId }
        return engine.search(query, target, limit = 200).map { hit ->
            LibraryRow.Phrase("s-${hit.entry.id}", hit.entry, shown[hit.entry.id]?.maxOf { it.day }?.let { "Vue le ${DAY_FR.format(LocalDate.parse(it))}" })
        }
    }
    return when (scope) {
        LibraryScope.HISTORY -> EditorialHistory.items(store, editorial.corpus, sort).map { item ->
            val note = "${if (item.shown.slot == Slot.WEEK_TITLE) "Titre de la semaine" else "Phrase du jour"} · ${DAY_FR.format(LocalDate.parse(item.shown.day))}"
            val key = "h-${item.shown.slot}-${item.shown.day}"
            item.entry?.let { LibraryRow.Phrase(key, it, note) } ?: LibraryRow.Retired(key, note)
        }
        LibraryScope.FAVORITES -> EditorialHistory.favorites(store, editorial.corpus).map { item ->
            val note = "Favori depuis le ${DAY_FR.format(LocalDate.parse(item.favorite.addedAt))}"
            item.entry?.let { LibraryRow.Phrase("f-${item.favorite.entryId}", it, note) } ?: LibraryRow.Retired("f-${item.favorite.entryId}", note)
        }
        LibraryScope.ALL -> editorial.corpus.entries.map { LibraryRow.Phrase("a-${it.id}", it, null) }
    }
}

@Composable
private fun LibraryRowView(row: LibraryRow, favorites: Set<String>, open: (String) -> Unit) {
    when (row) {
        is LibraryRow.Phrase -> Surface(onClick = { open(row.entry.id) }, shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "« ${row.entry.textFr} », ${row.entry.attributionFr}" }) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Text("« ${row.entry.textFr} »", Modifier.weight(1f), maxLines = 4, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic))
                    if (row.entry.id in favorites) Text("★", Modifier.padding(start = 8.dp), color = MaterialTheme.colorScheme.primary)
                }
                Text("— ${row.entry.attributionFr}", style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                row.noteFr?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        is LibraryRow.Retired -> Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLowest, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Phrase retirée de la bibliothèque", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(row.noteFr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

