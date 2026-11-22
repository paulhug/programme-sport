package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalUriHandler
import com.programmesport.*

@Composable
fun KnowledgeScreen(dismiss:()->Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var domain by rememberSaveable { mutableStateOf("all") }
    val pack = remember { KnowledgePacks.embedded() }
    val uri = LocalUriHandler.current
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    var limit by rememberSaveable(query, domain) { mutableIntStateOf(30) }
    val document = pack.documents.firstOrNull { it.id == opened }
    if (document != null) {
        androidx.activity.compose.BackHandler { opened = null }
        Page(document.title, "${document.domain} · pack ${pack.version}") {
            Secondary("Revenir aux fiches") { opened = null }
            SignatureSurface(SignatureTone.CALM) {
                Overline("Connaissance documentée")
                Text(document.title, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                Text("Revue ${pack.reviewed} · disponible hors ligne", style = MaterialTheme.typography.bodyMedium)
            }
            Text(document.text, style = MaterialTheme.typography.bodyLarge)
            SectionHeader("Sources et limites")
            pack.references.filter { it.id in document.references }.forEach { source ->
                Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(source.source, style = MaterialTheme.typography.titleLarge)
                        Text("${source.evidence} · revue ${source.reviewed}", style = MaterialTheme.typography.bodySmall)
                        Text(source.limits, style = MaterialTheme.typography.bodyMedium)
                        source.url?.let { url -> Secondary("Consulter la référence") { uri.openUri(url) } }
                        Text("Publication : ${source.published} · ${source.licence}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        return
    }
    Page("Connaissances et sources", "Pack ${pack.version} · revue ${pack.reviewed} · disponible hors ligne") {
        Secondary("Retour",dismiss)
        SignatureSurface(SignatureTone.CALM) {
            Overline("Comprendre · explorer · apprendre")
            Text("Une base pour réfléchir.", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            Text("${pack.documents.size} fiches documentaires et repères sourcés. Leur lecture ne change pas les règles ni une séance en cours.",
                style = MaterialTheme.typography.bodyLarge)
        }
        Field("Rechercher dans les connaissances",query,{query=it.take(1000)})
        Choose("Domaine",domain,mapOf("all" to "Tous")+pack.documents.map {it.domain}.distinct().associateWith {it}) {domain=it}
        val hits=remember(pack,query,domain) {KnowledgePacks.search(pack,query,100).filter {domain=="all" || it.document.domain==domain}}
        if(hits.isEmpty()) Empty("Aucune fiche ne correspond à cette recherche.")
        hits.take(limit).forEach { hit -> key(hit.document.id) {
            Card(onClick = { opened = hit.document.id }, shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Overline(hit.document.domain)
                    Text(hit.document.title, style = MaterialTheme.typography.titleLarge)
                    Text(hit.document.text.take(140) + if (hit.document.text.length > 140) "…" else "", style = MaterialTheme.typography.bodyMedium)
                    TextButton({ opened = hit.document.id }) { Text("Lire la fiche et ses sources") }
                }
            }
        } }
        if (limit < hits.size) Secondary("Afficher 30 fiches de plus") { limit += 30 }
        Panel("Mises à jour contrôlées") {
            Empty("Les mises à jour documentaires nécessitent une signature d’éditeur approuvé et conservent une version de retour. Aucun canal distant n’est configuré pour le moment.")
            Empty("Les changements de règles d’entraînement passent par une version d’application validée, pas par ces fiches.")
        }
    }
}
