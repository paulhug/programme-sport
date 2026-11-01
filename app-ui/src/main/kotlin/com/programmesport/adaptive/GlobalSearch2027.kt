@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.programmesport.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.programmesport.experience.search.SearchGroup
import com.programmesport.experience.search.SearchHit
import com.programmesport.experience.search.SearchKind
import com.programmesport.experience.search.SearchScene

/**
 * Recherche globale 2027 (WC-G46-SEARCH-01) : un seul champ retrouve les vrais contenus —
 * exercices, matériel, séances types, programmes, objectifs, séances faites, activités, parcours,
 * lexique — et les fonctions de l'application. Présentation pure : la scène vient du moteur
 * `experience.search.GlobalSearch` ; chaque résultat ouvre son objet canonique (l'hôte décide où).
 *
 * Sans requête : suggestions et toutes les fonctions, rangées par univers (l'ancien « Trouver une
 * fonction » n'est pas perdu). Le lexique s'ouvre sur place : une définition n'a pas d'autre page.
 */
@Composable
internal fun GlobalSearch2027(
    query: String,
    onQuery: (String) -> Unit,
    scene: SearchScene,
    personal: Boolean,
    onPersonal: (Boolean) -> Unit,
    expand: (SearchKind) -> Unit,
    open: (SearchHit) -> Unit,
    dismiss: () -> Unit,
    thumbnail: (@Composable (SearchHit) -> Unit)? = null,
    browse: @Composable ColumnScope.() -> Unit = {},
    /** IA-6 : une question en langage naturel se confie à l'Assistant (null : pas d'Assistant ici). */
    askAssistant: ((String) -> Unit)? = null,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    var openDefinition by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().testTag("global-search")) {
        Row(Modifier.fillMaxWidth().padding(start = Spacing.pageMargin, end = 4.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { FitText("Rechercher", MaterialTheme.typography.headlineSmall, Modifier.semantics { heading() }, fontWeight = FontWeight.SemiBold) }
            TextButton(dismiss, Modifier.testTag("global-search-close")) { Text("Fermer") }
        }
        Column(Modifier.padding(horizontal = Spacing.pageMargin), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.focusRequester(focus)) {
                Field("Que cherchez-vous ?", query, onQuery, "Exercice, matériel, objectif, parcours, fonction…")
            }
            // Texte agrandi : le compte passe sous le filtre au lieu de se couper en syllabes.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                FilterChip(personal, { onPersonal(!personal) }, label = { Text("Mes données") }, modifier = Modifier.testTag("global-search-personal"))
                Text(scene.summaryFr, Modifier.align(Alignment.CenterVertically).semantics { liveRegion = LiveRegionMode.Polite }.testTag("global-search-summary"),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 6,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).imePadding()
            .padding(horizontal = Spacing.pageMargin).padding(top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            if (query.isBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Overline("Essayer")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("traction", "développé couché", "gainage", "haltères", "Cooper", "sommeil", "sauvegarde").forEach { s ->
                            AssistChip({ onQuery(s) }, label = { Text(s) })
                        }
                    }
                }
                browse()
            } else {
                if (askAssistant != null && com.programmesport.SearchQuestion.isQuestion(query)) {
                    FilledTonalButton({ askAssistant(query.trim()) }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("global-search-ask")) {
                        Text("Demander à l'Assistant : « ${query.trim().take(80)} »")
                    }
                }
                scene.didYouMeanFr?.let { guess ->
                    TextButton({ onQuery(guess) }, Modifier.testTag("global-search-did-you-mean")) { Text("Vouliez-vous dire « $guess » ?") }
                }
                scene.groups.forEach { group -> ResultGroup(group, openDefinition, { openDefinition = if (openDefinition == it) null else it }, expand, open, thumbnail) }
                if (scene.groups.isEmpty()) Text("Essayez un autre mot, le nom anglais d'un exercice, ou retirez un mot.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(scene.scopeFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("global-search-scope"))
        }
    }
}

private fun icon(kind: SearchKind): ImageVector = when (kind) {
    SearchKind.EXERCISE -> SportIcons.Library
    SearchKind.EQUIPMENT -> SportIcons.Tests
    SearchKind.TEMPLATE, SearchKind.PROGRAM -> SportIcons.Programs
    SearchKind.GOAL -> SportIcons.Goals
    SearchKind.SESSION -> SportIcons.Today
    SearchKind.ACTIVITY -> SportIcons.Progress
    SearchKind.ROUTE -> SportIcons.Routes
    SearchKind.DEFINITION -> SportIcons.Search
    SearchKind.FEATURE -> SportIcons.ChevronForward
}

@Composable
private fun ResultGroup(group: SearchGroup, openDefinition: String?, toggleDefinition: (String) -> Unit, expand: (SearchKind) -> Unit,
    open: (SearchHit) -> Unit, thumbnail: (@Composable (SearchHit) -> Unit)?) {
    Column(Modifier.testTag("global-search-group-${group.kind.name.lowercase()}"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val count = group.hits.size + group.hidden
        Text("${group.titleFr.uppercase(java.util.Locale.FRENCH)} · $count", style = SportType.overline, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() })
        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(vertical = 4.dp)) {
                group.hits.forEachIndexed { i, hit ->
                    if (i > 0) HorizontalDivider(Modifier.padding(start = 64.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
                    val definition = hit.item.kind == SearchKind.DEFINITION
                    ResultRow(hit, definition && openDefinition == hit.item.id, thumbnail) { if (definition) toggleDefinition(hit.item.id) else open(hit) }
                }
                if (group.hidden > 0) TextButton({ expand(group.kind) }, Modifier.padding(start = 52.dp).testTag("global-search-more-${group.kind.name.lowercase()}")) {
                    Text("Voir les $count ${group.titleFr.lowercase(java.util.Locale.FRENCH).removePrefix("mes ")}")
                }
            }
        }
    }
}

@Composable
private fun ResultRow(hit: SearchHit, expanded: Boolean, thumbnail: (@Composable (SearchHit) -> Unit)?, onClick: () -> Unit) {
    val item = hit.item
    val title = buildAnnotatedString {
        val r = hit.highlight
        if (r == null || r.last >= item.titleFr.length) append(item.titleFr)
        else {
            append(item.titleFr.substring(0, r.first))
            withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) { append(item.titleFr.substring(r.first, r.last + 1)) }
            append(item.titleFr.substring(r.last + 1))
        }
    }
    Surface(onClick = onClick, color = androidx.compose.ui.graphics.Color.Transparent, shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription = listOfNotNull(item.kind.oneFr, item.titleFr, item.subtitleFr.takeIf { it.isNotBlank() }, hit.whyFr).joinToString(", ")
        }.testTag("global-search-hit-${item.kind.name.lowercase()}-${item.id}")) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = .10f), CircleShape), contentAlignment = Alignment.Center) {
                if (thumbnail != null && item.kind == SearchKind.EXERCISE) thumbnail(hit)
                else Icon(icon(item.kind), null, Modifier.size(20.dp), MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (item.subtitleFr.isNotBlank()) Text(item.subtitleFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (expanded) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis)
                hit.whyFr?.let { Text(it, style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}
